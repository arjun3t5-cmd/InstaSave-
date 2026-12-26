package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.UserPreferences
import com.example.data.model.ThemeMode
import com.example.ui.components.MetadataPill
import com.example.ui.components.StudioCard
import com.example.ui.theme.SuccessMint
import com.example.util.Formatters

@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    completedCount: Int,
    failedCount: Int,
    totalBytes: Long,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetAutoClipboard: (Boolean) -> Unit,
    onSetWifiOnly: (Boolean) -> Unit,
    onSaveResolverUrl: (String) -> Boolean,
    onClearFailures: () -> Unit,
    modifier: Modifier = Modifier
) {
    var resolverDraft by remember { mutableStateOf(preferences.customResolverUrl) }
    LaunchedEffect(preferences.customResolverUrl) {
        if (resolverDraft != preferences.customResolverUrl) {
            resolverDraft = preferences.customResolverUrl
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            // Appearance Section
            item {
                SectionHeader(
                    icon = Icons.Rounded.Palette,
                    title = stringResource(R.string.settings_appearance)
                )
                Spacer(modifier = Modifier.height(8.dp))
                StudioCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val options = listOf(
                            ThemeMode.DARK to R.string.settings_theme_dark,
                            ThemeMode.LIGHT to R.string.settings_theme_light,
                            ThemeMode.SYSTEM to R.string.settings_theme_system
                        )
                        options.forEach { (mode, labelRes) ->
                            val selected = preferences.themeMode == mode
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onSetThemeMode(mode) }
                                    .testTag("theme_option_${mode.name.lowercase()}"),
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainer
                                },
                                border = if (selected) {
                                    BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                                } else {
                                    null
                                }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp, horizontal = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = when (mode) {
                                            ThemeMode.DARK -> "Obsidian"
                                            ThemeMode.LIGHT -> "Pearl"
                                            ThemeMode.SYSTEM -> "System"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Downloads & Storage Section
            item {
                SectionHeader(
                    icon = Icons.Rounded.Folder,
                    title = stringResource(R.string.settings_downloads)
                )
                Spacer(modifier = Modifier.height(8.dp))
                StudioCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Column {
                        ToggleRow(
                            icon = Icons.Rounded.ContentPaste,
                            title = stringResource(R.string.settings_clipboard_title),
                            subtitle = stringResource(R.string.settings_clipboard_desc),
                            checked = preferences.autoDetectClipboard,
                            onCheckedChange = onSetAutoClipboard,
                            testTag = "toggle_auto_clipboard"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        ToggleRow(
                            icon = Icons.Rounded.Wifi,
                            title = stringResource(R.string.settings_wifi_title),
                            subtitle = stringResource(R.string.settings_wifi_desc),
                            checked = preferences.wifiOnlyDownloads,
                            onCheckedChange = onSetWifiOnly,
                            testTag = "toggle_wifi_only"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.settings_storage_label),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "$completedCount items · ${Formatters.formatBytes(totalBytes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            MetadataPill(text = stringResource(R.string.settings_storage_value))
                        }
                        if (failedCount > 0) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onClearFailures)
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CleaningServices,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "${stringResource(R.string.settings_clear_failed)} ($failedCount)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }

            // Advanced Custom Resolver
            item {
                SectionHeader(
                    icon = Icons.Rounded.Tune,
                    title = stringResource(R.string.settings_advanced)
                )
                Spacer(modifier = Modifier.height(8.dp))
                StudioCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = stringResource(R.string.settings_resolver_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.settings_resolver_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = resolverDraft,
                            onValueChange = { resolverDraft = it },
                            placeholder = { Text("https://api.example.com/resolve") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("custom_resolver_input")
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (preferences.customResolverUrl.isNotBlank() || resolverDraft.isNotBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        resolverDraft = ""
                                        onSaveResolverUrl("")
                                    },
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(stringResource(R.string.action_clear))
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            FilledTonalButton(
                                onClick = { onSaveResolverUrl(resolverDraft) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("save_resolver_button")
                            ) {
                                Text("Save")
                            }
                        }
                    }
                }
            }

            // About & Responsibility
            item {
                SectionHeader(
                    icon = Icons.Rounded.Info,
                    title = stringResource(R.string.settings_about)
                )
                Spacer(modifier = Modifier.height(8.dp))
                StudioCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Security,
                                contentDescription = null,
                                tint = SuccessMint,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.settings_privacy_badge),
                                style = MaterialTheme.typography.labelMedium,
                                color = SuccessMint
                            )
                        }
                        Text(
                            text = stringResource(R.string.settings_copyright_notice),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "ReelVault · v1.0",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(icon: ImageVector, title: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun ToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
