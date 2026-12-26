package com.example.ui.screens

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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ReelDownloadEntity
import com.example.data.model.DownloadStatus
import com.example.data.model.MediaType
import com.example.ui.VaultFilter
import com.example.ui.VaultUiState
import com.example.ui.components.DrawableArtBanner
import com.example.ui.components.GradientActionButton
import com.example.ui.components.MetadataPill
import com.example.ui.components.ReelArtworkThumbnail
import com.example.ui.components.StudioCard
import com.example.ui.theme.CoralPrimary
import com.example.ui.util.ShareUtils
import com.example.util.Formatters

@Composable
fun VaultScreen(
    downloads: List<ReelDownloadEntity>,
    vaultState: VaultUiState,
    onSearchChanged: (String) -> Unit,
    onFilterChanged: (VaultFilter) -> Unit,
    onToggleLayout: () -> Unit,
    onOpenPlayer: (Long) -> Unit,
    onToggleFavorite: (ReelDownloadEntity) -> Unit,
    onRetry: (Long) -> Unit,
    onDelete: (ReelDownloadEntity, Boolean) -> Unit,
    onNavigateToSave: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var pendingDelete by remember { mutableStateOf<ReelDownloadEntity?>(null) }
    var deleteFileChecked by remember { mutableStateOf(true) }

    val filtered = remember(downloads, vaultState.searchQuery, vaultState.filter) {
        val query = vaultState.searchQuery.trim().lowercase()
        downloads.filter { item ->
            val passesFilter = when (vaultState.filter) {
                VaultFilter.ALL -> true
                VaultFilter.VIDEOS -> item.type == MediaType.VIDEO
                VaultFilter.COVERS -> item.type == MediaType.IMAGE
                VaultFilter.FAVORITES -> item.isFavorite
            }
            val passesSearch = query.isEmpty() ||
                item.title.lowercase().contains(query) ||
                item.caption.lowercase().contains(query) ||
                item.authorHandle.lowercase().contains(query) ||
                item.fileName.lowercase().contains(query) ||
                (item.shortcode?.lowercase()?.contains(query) == true)
            passesFilter && passesSearch
        }
    }

    val totalSavedBytes = remember(downloads) {
        downloads.filter { it.downloadStatus == DownloadStatus.COMPLETED }
            .sumOf { it.fileSizeBytes }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .widthIn(max = 900.dp)
                .fillMaxSize()
                .align(Alignment.TopCenter)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.vault_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (downloads.isNotEmpty()) {
                        Text(
                            text = "${downloads.count { it.downloadStatus == DownloadStatus.COMPLETED }} saved · ${Formatters.formatBytes(totalSavedBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = onToggleLayout,
                    modifier = Modifier.testTag("vault_layout_toggle")
                ) {
                    Icon(
                        imageVector = if (vaultState.isGridLayout) {
                            Icons.AutoMirrored.Rounded.ViewList
                        } else {
                            Icons.Rounded.GridView
                        },
                        contentDescription = stringResource(R.string.cd_toggle_layout),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Search bar
            OutlinedTextField(
                value = vaultState.searchQuery,
                onValueChange = onSearchChanged,
                placeholder = { Text(stringResource(R.string.vault_search_hint), maxLines = 1) },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null)
                },
                trailingIcon = {
                    if (vaultState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChanged("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_clear))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vault_search_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Filter chips
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                val options = listOf(
                    VaultFilter.ALL to R.string.filter_all,
                    VaultFilter.VIDEOS to R.string.filter_videos,
                    VaultFilter.COVERS to R.string.filter_covers,
                    VaultFilter.FAVORITES to R.string.filter_favorites
                )
                items(options) { (filter, labelRes) ->
                    val selected = vaultState.filter == filter
                    FilterChip(
                        selected = selected,
                        onClick = { onFilterChanged(filter) },
                        label = { Text(stringResource(labelRes)) },
                        shape = RoundedCornerShape(12.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag("vault_filter_${filter.name.lowercase()}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Content or empty states
            if (downloads.isEmpty()) {
                EmptyVaultView(
                    isFilteredEmpty = false,
                    onCtaClick = onNavigateToSave,
                    modifier = Modifier.weight(1f)
                )
            } else if (filtered.isEmpty()) {
                EmptyVaultView(
                    isFilteredEmpty = true,
                    onCtaClick = {
                        onSearchChanged("")
                        onFilterChanged(VaultFilter.ALL)
                    },
                    modifier = Modifier.weight(1f)
                )
            } else if (vaultState.isGridLayout) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 152.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(filtered, key = { it.id }) { item ->
                        VaultGridCard(
                            item = item,
                            onOpen = {
                                if (item.downloadStatus == DownloadStatus.COMPLETED) {
                                    onOpenPlayer(item.id)
                                } else if (item.downloadStatus == DownloadStatus.FAILED ||
                                    item.downloadStatus == DownloadStatus.CANCELLED
                                ) {
                                    onRetry(item.id)
                                }
                            },
                            onToggleFavorite = { onToggleFavorite(item) },
                            onShare = {
                                if (!ShareUtils.shareMedia(context, item.mediaUri, item.mimeType, item.caption)) {
                                    onShowMessage("Media file is not available to share")
                                }
                            },
                            onCopyCaption = {
                                ShareUtils.copyToClipboard(context, "Caption", item.caption)
                                onShowMessage("Caption copied")
                            },
                            onCopyLink = {
                                ShareUtils.copyToClipboard(context, "Link", item.sourceUrl)
                                onShowMessage("Source link copied")
                            },
                            onRetry = { onRetry(item.id) },
                            onDeleteClick = {
                                deleteFileChecked = item.downloadStatus == DownloadStatus.COMPLETED
                                pendingDelete = item
                            }
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(filtered, key = { it.id }) { item ->
                        VaultListRow(
                            item = item,
                            onOpen = {
                                if (item.downloadStatus == DownloadStatus.COMPLETED) {
                                    onOpenPlayer(item.id)
                                } else if (item.downloadStatus == DownloadStatus.FAILED ||
                                    item.downloadStatus == DownloadStatus.CANCELLED
                                ) {
                                    onRetry(item.id)
                                }
                            },
                            onToggleFavorite = { onToggleFavorite(item) },
                            onShare = {
                                if (!ShareUtils.shareMedia(context, item.mediaUri, item.mimeType, item.caption)) {
                                    onShowMessage("Media file is not available to share")
                                }
                            },
                            onCopyCaption = {
                                ShareUtils.copyToClipboard(context, "Caption", item.caption)
                                onShowMessage("Caption copied")
                            },
                            onCopyLink = {
                                ShareUtils.copyToClipboard(context, "Link", item.sourceUrl)
                                onShowMessage("Source link copied")
                            },
                            onRetry = { onRetry(item.id) },
                            onDeleteClick = {
                                deleteFileChecked = item.downloadStatus == DownloadStatus.COMPLETED
                                pendingDelete = item
                            }
                        )
                    }
                }
            }
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.delete_dialog_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.delete_dialog_message))
                    if (target.mediaUri != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { deleteFileChecked = !deleteFileChecked }
                                .padding(vertical = 4.dp)
                        ) {
                            Checkbox(
                                checked = deleteFileChecked,
                                onCheckedChange = { deleteFileChecked = it }
                            )
                            Text(
                                text = stringResource(R.string.delete_file_option),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDelete(target, deleteFileChecked && target.mediaUri != null)
                        pendingDelete = null
                    }
                ) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun VaultGridCard(
    item: ReelDownloadEntity,
    onOpen: () -> Unit,
    onToggleFavorite: () -> Unit,
    onShare: () -> Unit,
    onCopyCaption: () -> Unit,
    onCopyLink: () -> Unit,
    onRetry: () -> Unit,
    onDeleteClick: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val status = item.downloadStatus

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(9f / 14f)
            .clip(RoundedCornerShape(20.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
            .clickable(onClick = onOpen)
            .testTag("vault_grid_card_${item.id}")
    ) {
        ReelArtworkThumbnail(
            localPath = item.localThumbPath,
            remoteUrl = item.thumbnailUrl,
            isVideo = item.type == MediaType.VIDEO,
            contentDescription = stringResource(R.string.cd_reel_thumbnail),
            modifier = Modifier.fillMaxSize()
        )

        // Bottom readability scrim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.45f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.85f)
                    )
                )
        )

        // Top actions
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (item.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = stringResource(R.string.action_favorite),
                    tint = if (item.isFavorite) CoralPrimary else Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(20.dp)
                )
            }

            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.cd_more_options),
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
                VaultItemDropdown(
                    expanded = menuExpanded,
                    item = item,
                    onDismiss = { menuExpanded = false },
                    onShare = onShare,
                    onCopyCaption = onCopyCaption,
                    onCopyLink = onCopyLink,
                    onRetry = onRetry,
                    onDeleteClick = onDeleteClick
                )
            }
        }

        // Center play/status icon
        if (item.type == MediaType.VIDEO && status == DownloadStatus.COMPLETED) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.48f),
                modifier = Modifier
                    .size(44.dp)
                    .align(Alignment.Center)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        } else if (status == DownloadStatus.FAILED || status == DownloadStatus.CANCELLED) {
            MetadataPill(
                text = if (status == DownloadStatus.FAILED) "FAILED · RETRY" else "CANCELLED",
                containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.9f),
                contentColor = Color.White,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        // Bottom info
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomStart)
                .padding(12.dp)
        ) {
            Text(
                text = item.authorHandle,
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (item.fileSizeBytes > 0L) Formatters.formatBytes(item.fileSizeBytes) else item.qualityLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.78f)
                )
                if (item.durationMs > 0L) {
                    Text(
                        text = Formatters.formatDuration(item.durationMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun VaultListRow(
    item: ReelDownloadEntity,
    onOpen: () -> Unit,
    onToggleFavorite: () -> Unit,
    onShare: () -> Unit,
    onCopyCaption: () -> Unit,
    onCopyLink: () -> Unit,
    onRetry: () -> Unit,
    onDeleteClick: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    StudioCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .testTag("vault_list_row_${item.id}"),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(62.dp)
                    .aspectRatio(3f / 4f)
                    .clip(RoundedCornerShape(12.dp))
            ) {
                ReelArtworkThumbnail(
                    localPath = item.localThumbPath,
                    remoteUrl = item.thumbnailUrl,
                    isVideo = item.type == MediaType.VIDEO,
                    contentDescription = stringResource(R.string.cd_reel_thumbnail),
                    modifier = Modifier.fillMaxSize()
                )
                if (item.durationMs > 0L) {
                    MetadataPill(
                        text = Formatters.formatDuration(item.durationMs),
                        containerColor = Color.Black.copy(alpha = 0.74f),
                        contentColor = Color.White,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(3.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${item.authorHandle} · ${Formatters.formatRelativeDate(item.createdAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MetadataPill(text = if (item.type == MediaType.VIDEO) "MP4" else "JPG")
                    if (item.fileSizeBytes > 0L) {
                        MetadataPill(text = Formatters.formatBytes(item.fileSizeBytes))
                    }
                    if (item.downloadStatus != DownloadStatus.COMPLETED) {
                        MetadataPill(
                            text = item.downloadStatus.name,
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (item.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = stringResource(R.string.action_favorite),
                    tint = if (item.isFavorite) CoralPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }

            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.cd_more_options),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                VaultItemDropdown(
                    expanded = menuExpanded,
                    item = item,
                    onDismiss = { menuExpanded = false },
                    onShare = onShare,
                    onCopyCaption = onCopyCaption,
                    onCopyLink = onCopyLink,
                    onRetry = onRetry,
                    onDeleteClick = onDeleteClick
                )
            }
        }
    }
}

@Composable
private fun VaultItemDropdown(
    expanded: Boolean,
    item: ReelDownloadEntity,
    onDismiss: () -> Unit,
    onShare: () -> Unit,
    onCopyCaption: () -> Unit,
    onCopyLink: () -> Unit,
    onRetry: () -> Unit,
    onDeleteClick: () -> Unit
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        if (item.downloadStatus == DownloadStatus.COMPLETED) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_share)) },
                leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                onClick = {
                    onDismiss()
                    onShare()
                }
            )
        } else if (item.downloadStatus == DownloadStatus.FAILED ||
            item.downloadStatus == DownloadStatus.CANCELLED
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_retry)) },
                leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null) },
                onClick = {
                    onDismiss()
                    onRetry()
                }
            )
        }
        if (item.caption.isNotBlank()) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_copy_caption)) },
                leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                onClick = {
                    onDismiss()
                    onCopyCaption()
                }
            )
        }
        DropdownMenuItem(
            text = { Text(stringResource(R.string.action_copy_link)) },
            leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null) },
            onClick = {
                onDismiss()
                onCopyLink()
            }
        )
        DropdownMenuItem(
            text = {
                Text(
                    stringResource(R.string.action_delete),
                    color = MaterialTheme.colorScheme.error
                )
            },
            leadingIcon = {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            onClick = {
                onDismiss()
                onDeleteClick()
            }
        )
    }
}

@Composable
private fun EmptyVaultView(
    isFilteredEmpty: Boolean,
    onCtaClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (!isFilteredEmpty) {
            DrawableArtBanner(
                resId = R.drawable.img_empty_vault_1798309520948,
                contentDescription = stringResource(R.string.cd_empty_vault),
                modifier = Modifier
                    .size(180.dp)
                    .clip(RoundedCornerShape(32.dp))
            )
            Spacer(modifier = Modifier.height(20.dp))
        }
        Text(
            text = stringResource(
                if (isFilteredEmpty) R.string.empty_filter_title else R.string.empty_vault_title
            ),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(
                if (isFilteredEmpty) R.string.empty_filter_subtitle else R.string.empty_vault_subtitle
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(20.dp))
        GradientActionButton(
            text = if (isFilteredEmpty) "Reset Filters" else stringResource(R.string.empty_vault_cta),
            onClick = onCtaClick,
            testTag = "empty_vault_cta_button"
        )
    }
}
