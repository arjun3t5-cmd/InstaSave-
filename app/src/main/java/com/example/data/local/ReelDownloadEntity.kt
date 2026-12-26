package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.DownloadStatus
import com.example.data.model.MediaType

@Entity(tableName = "reel_downloads")
data class ReelDownloadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sourceUrl: String,
    val downloadUrl: String,
    val shortcode: String?,
    val title: String,
    val caption: String,
    val authorHandle: String,
    val thumbnailUrl: String?,
    val localThumbPath: String?,
    val mediaUri: String?,
    val fileName: String,
    val mimeType: String,
    val mediaType: String = MediaType.VIDEO.name,
    val qualityLabel: String,
    val fileSizeBytes: Long = 0L,
    val downloadedBytes: Long = 0L,
    val durationMs: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val status: String = DownloadStatus.QUEUED.name,
    val errorMessage: String? = null,
    val isFavorite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null
) {
    val downloadStatus: DownloadStatus
        get() = runCatching { DownloadStatus.valueOf(status) }.getOrDefault(DownloadStatus.FAILED)

    val type: MediaType
        get() = runCatching { MediaType.valueOf(mediaType) }.getOrDefault(MediaType.VIDEO)
}
