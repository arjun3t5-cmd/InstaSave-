package com.example.data.model

enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    COMPLETED,
    FAILED,
    CANCELLED
}

enum class MediaType {
    VIDEO,
    IMAGE
}

enum class ThemeMode {
    DARK,
    LIGHT,
    SYSTEM
}

data class ResolvedReel(
    val sourceUrl: String,
    val shortcode: String?,
    val title: String,
    val caption: String,
    val authorHandle: String,
    val videoUrl: String?,
    val thumbnailUrl: String?,
    val mimeType: String,
    val fileSizeBytes: Long?,
    val width: Int?,
    val height: Int?,
    val durationMs: Long?,
    val qualityLabel: String,
    val isDirectMedia: Boolean = false
)

sealed class ExtractionResult {
    data class Success(val reel: ResolvedReel) : ExtractionResult()
    data class Error(
        val title: String,
        val message: String,
        val sourceUrl: String,
        val thumbnailFallbackUrl: String? = null,
        val authorFallback: String? = null,
        val captionFallback: String? = null,
        val canOpenOriginal: Boolean = true
    ) : ExtractionResult()
}

data class DownloadProgressUpdate(
    val id: Long,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val speedBytesPerSec: Long
)
