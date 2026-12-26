package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ReelDownloadEntity
import com.example.data.model.DownloadProgressUpdate
import com.example.data.model.DownloadStatus
import com.example.data.model.MediaType
import com.example.ui.FetchUiState
import com.example.ui.SaveUiState
import com.example.ui.components.DrawableArtBanner
import com.example.ui.components.GradientActionButton
import com.example.ui.components.MetadataPill
import com.example.ui.components.ReelArtworkThumbnail
import com.example.ui.components.StudioCard
import com.example.ui.theme.BrandGradient
import com.example.ui.util.ShareUtils
import com.example.util.Formatters

@Composable
fun SaveScreen(
    saveState: SaveUiState,
    activeDownloads: List<ReelDownloadEntity>,
    recentCompleted: List<ReelDownloadEntity>,
    progressMap: Map<Long, DownloadProgressUpdate>,
    onUrlChanged: (String) -> Unit,
    onClearUrl: () -> Unit,
    onFetchReel: () -> Unit,
    onUseClipboardLink: () -> Unit,
    onDismissClipboard: () -> Unit,
    onDownloadPreviewVideo: (com.example.data.model.ResolvedReel) -> Unit,
    onDownloadPreviewCover: (com.example.data.model.ResolvedReel) -> Unit,
    onDownloadErrorCover: (com.example.data.model.ExtractionResult.Error) -> Unit,
    onCancelDownload: (Long) -> Unit,
    onOpenPlayer: (Long) -> Unit,
    onOpenBrowser: (String) -> Unit,
    onSeeAllVault: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val clipboardManager = LocalClipboardManager.current
    val urlFocusRequester = remember { FocusRequester() }

    val handlePasteFromClipboard: () -> Unit = {
        val raw = ShareUtils.readClipboardText(context)
            ?: runCatching { clipboardManager.getText()?.text }.getOrNull()
                ?.replace(Regex("\\s+"), " ")
                ?.trim()
                ?.takeIf { it.isNotBlank() }

        if (raw.isNullOrBlank()) {
            runCatching { urlFocusRequester.requestFocus() }
            keyboardController?.show()
            onShowMessage("Clipboard is empty. Long-press in the box, type a link, or tap Browser.")
        } else {
            val extractedUrl = com.example.data.network.ReelUrlParser.extractFirstUrl(raw) ?: raw
            onUrlChanged(extractedUrl)
            focusManager.clearFocus()
            onShowMessage("Link pasted! Tap Download Video.")
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top branded header
            item(key = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(BrandGradient),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    if (activeDownloads.isNotEmpty()) {
                        MetadataPill(
                            text = "${activeDownloads.size} ACTIVE",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    } else {
                        MetadataPill(
                            text = "HD MP4",
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Clipboard detection banner
            item(key = "clipboard_banner") {
                AnimatedVisibility(
                    visible = saveState.detectedClipboardUrl != null,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    saveState.detectedClipboardUrl?.let { clipUrl ->
                        StudioCard(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentPaste,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.clipboard_detected_label),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = clipUrl,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                TextButton(
                                    onClick = onUseClipboardLink,
                                    colors = ButtonDefaults.textButtonColors(
                                        contentColor = MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier.testTag("use_clipboard_button")
                                ) {
                                    Text(stringResource(R.string.clipboard_use_action))
                                }
                                IconButton(onClick = onDismissClipboard) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.action_clear),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Hero Downloader Studio Card
            item(key = "hero_card") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(26.dp))
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant,
                            RoundedCornerShape(26.dp)
                        )
                ) {
                    DrawableArtBanner(
                        resId = R.drawable.img_hero_studio_1798309521713,
                        contentDescription = stringResource(R.string.cd_hero_backdrop),
                        modifier = Modifier.matchParentSize()
                    )
                    HeroBackdropOverlay(modifier = Modifier.matchParentSize())

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        MetadataPill(
                            text = stringResource(R.string.hero_kicker),
                            containerColor = Color.White.copy(alpha = 0.12f),
                            contentColor = Color(0xFFFFB28A)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.hero_title),
                            style = MaterialTheme.typography.displaySmall,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.hero_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFD1D1E0)
                        )
                        Spacer(modifier = Modifier.height(18.dp))

                        OutlinedTextField(
                            value = saveState.urlInput,
                            onValueChange = onUrlChanged,
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.url_input_placeholder),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Link,
                                    contentDescription = null,
                                    tint = Color(0xFFAFAFC7)
                                )
                            },
                            trailingIcon = {
                                if (saveState.urlInput.isNotEmpty()) {
                                    IconButton(
                                        onClick = onClearUrl,
                                        modifier = Modifier.testTag("clear_url_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.action_clear),
                                            tint = Color(0xFFD1D1E0)
                                        )
                                    }
                                } else {
                                    IconButton(
                                        onClick = handlePasteFromClipboard,
                                        modifier = Modifier.testTag("paste_url_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentPaste,
                                            contentDescription = stringResource(R.string.action_paste),
                                            tint = Color(0xFFFFB28A)
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Text,
                                autoCorrectEnabled = false,
                                imeAction = ImeAction.Search
                            ),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    focusManager.clearFocus()
                                    onFetchReel()
                                }
                            ),
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Color(0xFF171722).copy(alpha = 0.92f),
                                unfocusedContainerColor = Color(0xFF14141E).copy(alpha = 0.88f),
                                focusedBorderColor = Color(0xFFFF4F66),
                                unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedPlaceholderColor = Color(0xFF9898B2),
                                unfocusedPlaceholderColor = Color(0xFF8C8CA6),
                                cursorColor = Color(0xFFFF4F66)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(urlFocusRequester)
                                .testTag("url_input_field")
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FilledTonalButton(
                                onClick = handlePasteFromClipboard,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = Color.White.copy(alpha = 0.14f),
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("paste_link_labeled_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentPaste,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.action_paste),
                                    maxLines = 1
                                )
                            }
                            OutlinedButton(
                                onClick = { onOpenBrowser(saveState.urlInput) },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("open_browser_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Language,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.action_browser_short),
                                    maxLines = 1
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        GradientActionButton(
                            text = if (saveState.fetchState is FetchUiState.Loading) {
                                stringResource(R.string.action_fetching)
                            } else {
                                stringResource(R.string.action_fetch_reel)
                            },
                            icon = Icons.Rounded.Download,
                            isLoading = saveState.fetchState is FetchUiState.Loading,
                            onClick = {
                                focusManager.clearFocus()
                                onFetchReel()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "fetch_reel_button"
                        )
                    }
                }
            }

            // Extraction Result Preview or Error Card
            item(key = "fetch_result") {
                when (val state = saveState.fetchState) {
                    is FetchUiState.Preview -> {
                        ReelPreviewCard(
                            reel = state.reel,
                            alreadySavedId = state.alreadySavedId,
                            onDownloadVideo = { onDownloadPreviewVideo(state.reel) },
                            onSaveCover = { onDownloadPreviewCover(state.reel) },
                            onCopyCaption = {
                                ShareUtils.copyToClipboard(context, "Caption", state.reel.caption)
                                onShowMessage("Caption copied to clipboard")
                            },
                            onOpenOriginal = {
                                ShareUtils.openExternalUrl(context, state.reel.sourceUrl)
                            },
                            onOpenSaved = onOpenPlayer
                        )
                    }

                    is FetchUiState.Error -> {
                        ExtractionErrorCard(
                            error = state.error,
                            onRetry = onFetchReel,
                            onOpenOriginal = {
                                onOpenBrowser(state.error.sourceUrl)
                            },
                            onSaveFallbackCover = { onDownloadErrorCover(state.error) }
                        )
                    }

                    else -> Unit
                }
            }

            // Active Download Queue
            if (activeDownloads.isNotEmpty()) {
                item(key = "queue_header") {
                    Text(
                        text = stringResource(R.string.active_queue_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                items(activeDownloads, key = { "active_${it.id}" }) { item ->
                    ActiveDownloadCard(
                        item = item,
                        progress = progressMap[item.id],
                        onCancel = { onCancelDownload(item.id) }
                    )
                }
            }

            // Recent Saves Strip
            if (recentCompleted.isNotEmpty()) {
                item(key = "recent_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.recent_saves_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        TextButton(onClick = onSeeAllVault) {
                            Text(stringResource(R.string.see_all))
                        }
                    }
                }
                item(key = "recent_strip") {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(recentCompleted.take(8), key = { "recent_${it.id}" }) { item ->
                            RecentReelTile(
                                item = item,
                                onClick = {
                                    if (item.downloadStatus == DownloadStatus.COMPLETED) {
                                        onOpenPlayer(item.id)
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // How It Works 3-step studio strip
            item(key = "how_it_works") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.how_it_works_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StepMiniCard(
                            number = "01",
                            icon = Icons.Rounded.AutoAwesome,
                            title = stringResource(R.string.step_one_title),
                            desc = stringResource(R.string.step_one_desc),
                            modifier = Modifier.weight(1f)
                        )
                        StepMiniCard(
                            number = "02",
                            icon = Icons.Rounded.Visibility,
                            title = stringResource(R.string.step_two_title),
                            desc = stringResource(R.string.step_two_desc),
                            modifier = Modifier.weight(1f)
                        )
                        StepMiniCard(
                            number = "03",
                            icon = Icons.Rounded.DownloadDone,
                            title = stringResource(R.string.step_three_title),
                            desc = stringResource(R.string.step_three_desc),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentReelTile(
    item: ReelDownloadEntity,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(116.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(9f / 14f)
                .clip(RoundedCornerShape(16.dp))
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant,
                    RoundedCornerShape(16.dp)
                )
        ) {
            ReelArtworkThumbnail(
                localPath = item.localThumbPath,
                remoteUrl = item.thumbnailUrl,
                isVideo = item.type == MediaType.VIDEO,
                contentDescription = stringResource(R.string.cd_reel_thumbnail),
                modifier = Modifier.fillMaxSize()
            )
            if (item.type == MediaType.VIDEO) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.52f),
                    modifier = Modifier
                        .size(32.dp)
                        .align(Alignment.Center)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
            if (item.durationMs > 0L) {
                MetadataPill(
                    text = Formatters.formatDuration(item.durationMs),
                    containerColor = Color.Black.copy(alpha = 0.68f),
                    contentColor = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = item.authorHandle,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = Formatters.formatBytes(item.fileSizeBytes),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun StepMiniCard(
    number: String,
    icon: ImageVector,
    title: String,
    desc: String,
    modifier: Modifier = Modifier
) {
    StudioCard(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = number,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = desc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3
            )
        }
    }
}
