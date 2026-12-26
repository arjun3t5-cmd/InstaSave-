package com.example.data.repository

import com.example.data.download.ReelDownloadEngine
import com.example.data.local.ReelDownloadDao
import com.example.data.local.ReelDownloadEntity
import com.example.data.model.DownloadProgressUpdate
import com.example.data.model.DownloadStatus
import com.example.data.model.MediaType
import com.example.data.model.ResolvedReel
import com.example.util.Formatters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

class ReelDownloadRepository(
    private val dao: ReelDownloadDao,
    private val engine: ReelDownloadEngine
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<Long, Job>()

    private val _progressMap = MutableStateFlow<Map<Long, DownloadProgressUpdate>>(emptyMap())
    val progressMap: StateFlow<Map<Long, DownloadProgressUpdate>> = _progressMap.asStateFlow()

    val allDownloads: Flow<List<ReelDownloadEntity>> = dao.observeAll()
    val activeDownloads: Flow<List<ReelDownloadEntity>> = dao.observeActive()

    fun observeById(id: Long): Flow<ReelDownloadEntity?> = dao.observeById(id)

    suspend fun findExisting(shortcode: String?, mediaType: MediaType): ReelDownloadEntity? {
        if (shortcode.isNullOrBlank()) return null
        return dao.findCompletedByShortcode(shortcode, mediaType.name)
    }

    suspend fun enqueueVideo(reel: ResolvedReel, wifiOnly: Boolean): Long {
        val videoUrl = reel.videoUrl ?: error("No video URL available")
        val ext = when {
            reel.mimeType.contains("webm", ignoreCase = true) -> "webm"
            reel.mimeType.contains("quicktime", ignoreCase = true) -> "mov"
            else -> "mp4"
        }
        val baseName = Formatters.sanitizeFileName(
            reel.shortcode ?: reel.title,
            fallback = "reel"
        )
        val fileName = "ReelVault_${baseName}_${System.currentTimeMillis() % 100000}.$ext"

        val entity = ReelDownloadEntity(
            sourceUrl = reel.sourceUrl,
            downloadUrl = videoUrl,
            shortcode = reel.shortcode,
            title = reel.title,
            caption = reel.caption,
            authorHandle = reel.authorHandle,
            thumbnailUrl = reel.thumbnailUrl,
            localThumbPath = null,
            mediaUri = null,
            fileName = fileName,
            mimeType = reel.mimeType.ifBlank { "video/mp4" },
            mediaType = MediaType.VIDEO.name,
            qualityLabel = reel.qualityLabel,
            fileSizeBytes = reel.fileSizeBytes ?: 0L,
            downloadedBytes = 0L,
            durationMs = reel.durationMs ?: 0L,
            width = reel.width ?: 0,
            height = reel.height ?: 0,
            status = DownloadStatus.QUEUED.name
        )
        val id = dao.insert(entity)
        startJob(entity.copy(id = id), wifiOnly)
        return id
    }

    suspend fun enqueueCover(
        sourceUrl: String,
        shortcode: String?,
        title: String,
        caption: String,
        authorHandle: String,
        thumbnailUrl: String,
        wifiOnly: Boolean
    ): Long {
        val baseName = Formatters.sanitizeFileName(shortcode ?: title, fallback = "cover")
        val fileName = "ReelVault_cover_${baseName}_${System.currentTimeMillis() % 100000}.jpg"
        val entity = ReelDownloadEntity(
            sourceUrl = sourceUrl,
            downloadUrl = thumbnailUrl,
            shortcode = shortcode,
            title = title,
            caption = caption,
            authorHandle = authorHandle,
            thumbnailUrl = thumbnailUrl,
            localThumbPath = null,
            mediaUri = null,
            fileName = fileName,
            mimeType = "image/jpeg",
            mediaType = MediaType.IMAGE.name,
            qualityLabel = "COVER JPG",
            status = DownloadStatus.QUEUED.name
        )
        val id = dao.insert(entity)
        startJob(entity.copy(id = id), wifiOnly)
        return id
    }

    suspend fun retry(id: Long, wifiOnly: Boolean) {
        val entity = dao.getById(id) ?: return
        val reset = entity.copy(
            status = DownloadStatus.QUEUED.name,
            errorMessage = null,
            downloadedBytes = 0L
        )
        dao.update(reset)
        startJob(reset, wifiOnly)
    }

    fun cancel(id: Long) {
        activeJobs.remove(id)?.cancel()
        scope.launch {
            dao.updateStatus(id, DownloadStatus.CANCELLED.name, "Cancelled by user")
            _progressMap.update { it - id }
        }
    }

    suspend fun setFavorite(id: Long, favorite: Boolean) {
        dao.setFavorite(id, favorite)
    }

    suspend fun delete(entity: ReelDownloadEntity, deleteMediaFile: Boolean) {
        activeJobs.remove(entity.id)?.cancel()
        _progressMap.update { it - entity.id }
        if (deleteMediaFile) {
            engine.deleteMediaUri(entity.mediaUri)
        }
        engine.deleteLocalThumb(entity.localThumbPath)
        dao.deleteById(entity.id)
    }

    suspend fun clearInactiveFailures() {
        dao.clearInactiveFailures()
    }

    private fun startJob(entity: ReelDownloadEntity, wifiOnly: Boolean) {
        activeJobs[entity.id]?.cancel()
        val job = scope.launch {
            try {
                dao.updateStatus(entity.id, DownloadStatus.DOWNLOADING.name, null)
                val info = engine.download(entity, wifiOnly) { update ->
                    _progressMap.update { it + (update.id to update) }
                }
                dao.update(
                    entity.copy(
                        mediaUri = info.mediaUri,
                        fileSizeBytes = info.totalBytes,
                        downloadedBytes = info.totalBytes,
                        durationMs = if (info.durationMs > 0L) info.durationMs else entity.durationMs,
                        width = if (info.width > 0) info.width else entity.width,
                        height = if (info.height > 0) info.height else entity.height,
                        localThumbPath = info.localThumbPath,
                        status = DownloadStatus.COMPLETED.name,
                        errorMessage = null,
                        completedAt = System.currentTimeMillis()
                    )
                )
            } catch (_: CancellationException) {
                dao.updateStatus(entity.id, DownloadStatus.CANCELLED.name, "Cancelled by user")
            } catch (e: Exception) {
                dao.updateStatus(
                    entity.id,
                    DownloadStatus.FAILED.name,
                    e.localizedMessage ?: "Download failed."
                )
            } finally {
                activeJobs.remove(entity.id)
                _progressMap.update { it - entity.id }
            }
        }
        activeJobs[entity.id] = job
    }
}
