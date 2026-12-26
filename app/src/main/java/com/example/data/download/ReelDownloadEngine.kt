package com.example.data.download

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.data.local.ReelDownloadEntity
import com.example.data.model.DownloadProgressUpdate
import com.example.data.model.MediaType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream
import kotlin.coroutines.coroutineContext

data class CompletedMediaInfo(
    val mediaUri: String,
    val totalBytes: Long,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val localThumbPath: String?
)

class ReelDownloadEngine(
    private val context: Context,
    private val client: OkHttpClient
) {

    companion object {
        private const val BUFFER_SIZE = 16 * 1024
        private const val PROGRESS_INTERVAL_MS = 120L
        private const val RELATIVE_VIDEO_DIR = "Movies/ReelVault"
        private const val RELATIVE_IMAGE_DIR = "Pictures/ReelVault"
    }

    fun isOnWifiOrUnmetered(): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    suspend fun download(
        entity: ReelDownloadEntity,
        wifiOnly: Boolean,
        onProgress: (DownloadProgressUpdate) -> Unit
    ): CompletedMediaInfo = withContext(Dispatchers.IO) {
        if (wifiOnly && !isOnWifiOrUnmetered()) {
            throw IOException("Wi-Fi only mode is enabled. Connect to Wi-Fi or turn it off in Settings.")
        }

        val isVideo = entity.type == MediaType.VIDEO
        val requestBuilder = Request.Builder()
            .url(entity.downloadUrl)
            .header(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
            )
            .header("Accept", "*/*")

        if (entity.downloadUrl.contains("instagram", ignoreCase = true) ||
            entity.downloadUrl.contains("fbcdn.net", ignoreCase = true)
        ) {
            requestBuilder.header("Referer", "https://www.instagram.com/")
            requestBuilder.header("Origin", "https://www.instagram.com")
            runCatching {
                android.webkit.CookieManager.getInstance().getCookie(entity.downloadUrl)
            }.getOrNull()?.takeIf { it.isNotBlank() }?.let { cookies ->
                requestBuilder.header("Cookie", cookies)
            }
        }
        val request = requestBuilder.build()

        var targetUri: Uri? = null
        var legacyFile: File? = null

        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("Server returned HTTP ${response.code}.")
                }
                val body = response.body ?: throw IOException("Empty response from server.")
                val totalBytes = body.contentLength().coerceAtLeast(entity.fileSizeBytes)

                val (uri, outputStream, fileRef) = createOutputTarget(
                    fileName = entity.fileName,
                    mimeType = entity.mimeType,
                    isVideo = isVideo
                )
                targetUri = uri
                legacyFile = fileRef

                var downloaded = 0L
                var lastEmitTime = System.currentTimeMillis()
                var lastEmitBytes = 0L

                outputStream.use { out ->
                    body.byteStream().use { input ->
                        val buffer = ByteArray(BUFFER_SIZE)
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            out.write(buffer, 0, read)
                            downloaded += read

                            val now = System.currentTimeMillis()
                            val elapsed = now - lastEmitTime
                            if (elapsed >= PROGRESS_INTERVAL_MS) {
                                val speed = ((downloaded - lastEmitBytes) * 1000L) / elapsed.coerceAtLeast(1L)
                                onProgress(
                                    DownloadProgressUpdate(
                                        id = entity.id,
                                        downloadedBytes = downloaded,
                                        totalBytes = totalBytes.coerceAtLeast(downloaded),
                                        speedBytesPerSec = speed
                                    )
                                )
                                lastEmitTime = now
                                lastEmitBytes = downloaded
                            }
                        }
                        out.flush()
                    }
                }

                // Mark MediaStore item ready for Gallery indexing
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val readyValues = ContentValues().apply {
                        put(MediaStore.MediaColumns.IS_PENDING, 0)
                    }
                    context.contentResolver.update(uri, readyValues, null, null)
                }

                val finalTotal = downloaded.coerceAtLeast(totalBytes)
                onProgress(
                    DownloadProgressUpdate(
                        id = entity.id,
                        downloadedBytes = downloaded,
                        totalBytes = finalTotal,
                        speedBytesPerSec = 0L
                    )
                )

                val metadata = if (isVideo) {
                    extractVideoMetadata(uri, entity.id)
                } else {
                    saveImageThumbnail(uri, entity.id)
                }

                CompletedMediaInfo(
                    mediaUri = uri.toString(),
                    totalBytes = downloaded,
                    durationMs = metadata.durationMs,
                    width = metadata.width,
                    height = metadata.height,
                    localThumbPath = metadata.thumbPath
                )
            }
        } catch (ce: CancellationException) {
            cleanupTarget(targetUri, legacyFile)
            throw ce
        } catch (e: Exception) {
            cleanupTarget(targetUri, legacyFile)
            throw e
        }
    }

    fun deleteMediaUri(uriString: String?) {
        if (uriString.isNullOrBlank()) return
        runCatching {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "content") {
                context.contentResolver.delete(uri, null, null)
            } else if (uri.scheme == "file" && uri.path != null) {
                File(uri.path!!).delete()
            }
        }
    }

    fun deleteLocalThumb(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching { File(path).delete() }
    }

    private data class OutputTarget(
        val uri: Uri,
        val stream: OutputStream,
        val legacyFile: File?
    )

    private fun createOutputTarget(
        fileName: String,
        mimeType: String,
        isVideo: Boolean
    ): OutputTarget {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val collection = if (isVideo) {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            }
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(
                    MediaStore.MediaColumns.RELATIVE_PATH,
                    if (isVideo) RELATIVE_VIDEO_DIR else RELATIVE_IMAGE_DIR
                )
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = context.contentResolver.insert(collection, values)
                ?: throw IOException("Could not create MediaStore entry for saving.")
            val stream = context.contentResolver.openOutputStream(uri)
                ?: throw IOException("Could not open MediaStore output stream.")
            return OutputTarget(uri, stream, null)
        } else {
            val dirType = if (isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES
            val baseDir = context.getExternalFilesDir(dirType) ?: context.filesDir
            val folder = File(baseDir, "ReelVault").apply { mkdirs() }
            val file = File(folder, fileName)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            return OutputTarget(uri, FileOutputStream(file), file)
        }
    }

    private fun cleanupTarget(uri: Uri?, legacyFile: File?) {
        runCatching {
            if (legacyFile != null && legacyFile.exists()) {
                legacyFile.delete()
            } else if (uri != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                context.contentResolver.delete(uri, null, null)
            }
        }
    }

    private data class ExtractedMeta(
        val durationMs: Long = 0L,
        val width: Int = 0,
        val height: Int = 0,
        val thumbPath: String? = null
    )

    private fun extractVideoMetadata(uri: Uri, downloadId: Long): ExtractedMeta {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val duration = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val width = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 0
            val height = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 0
            val frame = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            val thumbPath = frame?.let { saveThumbBitmap(it, downloadId) }
            frame?.recycle()
            ExtractedMeta(duration, width, height, thumbPath)
        } catch (_: Exception) {
            ExtractedMeta()
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun saveImageThumbnail(uri: Uri, downloadId: Long): ExtractedMeta {
        return try {
            val thumbsDir = File(context.cacheDir, "thumbs").apply { mkdirs() }
            val thumbFile = File(thumbsDir, "thumb_$downloadId.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(thumbFile).use { output ->
                    input.copyTo(output)
                }
            }
            ExtractedMeta(thumbPath = thumbFile.absolutePath.takeIf { thumbFile.exists() && thumbFile.length() > 0L })
        } catch (_: Exception) {
            ExtractedMeta()
        }
    }

    private fun saveThumbBitmap(bitmap: Bitmap, downloadId: Long): String? {
        return runCatching {
            val thumbsDir = File(context.cacheDir, "thumbs").apply { mkdirs() }
            val thumbFile = File(thumbsDir, "thumb_$downloadId.jpg")
            FileOutputStream(thumbFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
            }
            thumbFile.absolutePath
        }.getOrNull()
    }
}
