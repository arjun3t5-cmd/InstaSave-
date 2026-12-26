package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ReelDownloadEntity
import com.example.data.model.DownloadProgressUpdate
import com.example.data.model.ExtractionResult
import com.example.data.model.MediaType
import com.example.data.model.ResolvedReel
import com.example.ui.components.GradientActionButton
import com.example.ui.components.MetadataPill
import com.example.ui.components.ReelArtworkThumbnail
import com.example.ui.components.StudioCard
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.SuccessMint
import com.example.util.Formatters

@Composable
fun ReelPreviewCard(
    reel: ResolvedReel,
    alreadySavedId: Long?,
    onDownloadVideo: () -> Unit,
    onSaveCover: () -> Unit,
    onCopyCaption: () -> Unit,
    onOpenOriginal: () -> Unit,
    onOpenSaved: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var captionExpanded by remember(reel.sourceUrl) { mutableStateOf(false) }
    val isVideo = reel.videoUrl != null

    StudioCard(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize()
            .testTag("reel_preview_card"),
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .width(96.dp)
                        .aspectRatio(3f / 4f)
                        .clip(RoundedCornerShape(14.dp))
                ) {
                    ReelArtworkThumbnail(
                        localPath = null,
                        remoteUrl = reel.thumbnailUrl,
                        isVideo = isVideo,
                        contentDescription = stringResource(R.string.cd_reel_thumbnail),
                        modifier = Modifier.matchParentSize()
                    )
                    MetadataPill(
                        text = reel.qualityLabel,
                        containerColor = Color.Black.copy(alpha = 0.72f),
                        contentColor = Color.White,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(6.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = reel.authorHandle,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (alreadySavedId != null) {
                            MetadataPill(
                                text = "SAVED",
                                containerColor = SuccessMint.copy(alpha = 0.16f),
                                contentColor = SuccessMint
                            )
                        }
                    }

                    Text(
                        text = reel.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MetadataPill(
                            text = if (isVideo) "MP4" else "JPG",
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                        if (reel.fileSizeBytes != null && reel.fileSizeBytes > 0L) {
                            MetadataPill(text = Formatters.formatBytes(reel.fileSizeBytes))
                        }
                        if (reel.width != null && reel.height != null) {
                            MetadataPill(text = "${reel.width}×${reel.height}")
                        }
                    }
                }
            }

            if (reel.caption.isNotBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = reel.caption,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = if (captionExpanded) 10 else 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { captionExpanded = !captionExpanded }
                        .padding(vertical = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            GradientActionButton(
                text = if (isVideo) stringResource(R.string.action_download_video) else stringResource(R.string.action_save_cover),
                icon = Icons.Rounded.Download,
                onClick = onDownloadVideo,
                modifier = Modifier.fillMaxWidth(),
                testTag = "preview_download_button"
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isVideo && reel.thumbnailUrl != null) {
                    FilledTonalButton(
                        onClick = onSaveCover,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("save_cover_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Cover", maxLines = 1)
                    }
                }
                if (reel.caption.isNotBlank()) {
                    FilledTonalButton(
                        onClick = onCopyCaption,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("copy_caption_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Caption", maxLines = 1)
                    }
                }
                OutlinedButton(
                    onClick = if (alreadySavedId != null) {
                        { onOpenSaved(alreadySavedId) }
                    } else {
                        onOpenOriginal
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (alreadySavedId != null) "Play" else "Open", maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun ExtractionErrorCard(
    error: ExtractionResult.Error,
    onRetry: () -> Unit,
    onOpenOriginal: () -> Unit,
    onSaveFallbackCover: () -> Unit,
    modifier: Modifier = Modifier
) {
    StudioCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("extraction_error_card"),
        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
        borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.18f),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Text(
                    text = error.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = error.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            AnimatedVisibility(visible = error.thumbnailFallbackUrl != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ReelArtworkThumbnail(
                        localPath = null,
                        remoteUrl = error.thumbnailFallbackUrl,
                        isVideo = false,
                        contentDescription = stringResource(R.string.cd_reel_thumbnail),
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Cover image available",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        error.authorFallback?.let {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    TextButton(onClick = onSaveFallbackCover) {
                        Text("Save")
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (error.canOpenOriginal) {
                GradientActionButton(
                    text = stringResource(R.string.action_open_browser),
                    icon = Icons.Rounded.OpenInNew,
                    onClick = onOpenOriginal,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "error_open_browser_button"
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            FilledTonalButton(
                onClick = onRetry,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.action_retry))
            }
        }
    }
}

@Composable
fun ActiveDownloadCard(
    item: ReelDownloadEntity,
    progress: DownloadProgressUpdate?,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val downloaded = progress?.downloadedBytes ?: item.downloadedBytes
    val total = progress?.totalBytes ?: item.fileSizeBytes
    val speed = progress?.speedBytesPerSec ?: 0L
    val fractionTarget = if (total > 0L) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
    val animatedProgress by animateFloatAsState(targetValue = fractionTarget, label = "dl_progress")

    StudioCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ReelArtworkThumbnail(
                localPath = item.localThumbPath,
                remoteUrl = item.thumbnailUrl,
                isVideo = item.type == MediaType.VIDEO,
                contentDescription = stringResource(R.string.cd_reel_thumbnail),
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(12.dp))
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                if (total > 0L) {
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(99.dp)),
                        color = CoralPrimary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        strokeCap = StrokeCap.Round
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(99.dp)),
                        color = CoralPrimary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        strokeCap = StrokeCap.Round
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val bytesLabel = if (total > 0L) {
                        "${Formatters.formatBytes(downloaded)} / ${Formatters.formatBytes(total)}"
                    } else {
                        "${Formatters.formatBytes(downloaded)}…"
                    }
                    Text(
                        text = bytesLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val rightLabel = buildString {
                        if (total > 0L) append("${(fractionTarget * 100).toInt()}%")
                        val speedText = Formatters.formatSpeed(speed)
                        if (speedText.isNotEmpty()) {
                            if (isNotEmpty()) append(" · ")
                            append(speedText)
                        }
                    }
                    Text(
                        text = rightLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            IconButton(
                onClick = onCancel,
                modifier = Modifier.testTag("cancel_download_button_${item.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.action_cancel),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun HeroBackdropOverlay(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.background(
            Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF0E0E14).copy(alpha = 0.62f),
                    Color(0xFF0E0E14).copy(alpha = 0.78f),
                    Color(0xFF0E0E14).copy(alpha = 0.94f)
                )
            )
        )
    )
}
