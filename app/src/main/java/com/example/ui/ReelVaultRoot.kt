package com.example.ui

import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.data.model.DownloadStatus
import com.example.ui.screens.PlayerScreen
import com.example.ui.screens.SaveScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.screens.WebReelExtractorScreen
import com.example.ui.util.ShareUtils

object NavRoutes {
    const val ROUTE_SAVE = "save"
    const val ROUTE_VAULT = "vault"
    const val ROUTE_SETTINGS = "settings"
    const val ROUTE_PLAYER = "player/{itemId}"
    const val ROUTE_BROWSER = "browser?url={url}"

    fun playerRoute(itemId: Long): String = "player/$itemId"
    fun browserRoute(url: String): String = "browser?url=${Uri.encode(url)}"
}

private data class TopLevelTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val TOP_LEVEL_TABS = listOf(
    TopLevelTab(
        route = NavRoutes.ROUTE_SAVE,
        labelRes = R.string.nav_save,
        selectedIcon = Icons.Rounded.Download,
        unselectedIcon = Icons.Outlined.Download,
        testTag = "nav_tab_save"
    ),
    TopLevelTab(
        route = NavRoutes.ROUTE_VAULT,
        labelRes = R.string.nav_vault,
        selectedIcon = Icons.Rounded.VideoLibrary,
        unselectedIcon = Icons.Outlined.VideoLibrary,
        testTag = "nav_tab_vault"
    ),
    TopLevelTab(
        route = NavRoutes.ROUTE_SETTINGS,
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_tab_settings"
    )
)

@Composable
fun ReelVaultRoot(
    viewModel: MainViewModel,
    sharedTextSignal: Pair<Long, String>?,
    clipboardFocusTick: Int,
    onSharedTextConsumed: () -> Unit
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val allDownloads by viewModel.allDownloads.collectAsStateWithLifecycle()
    val activeDownloads by viewModel.activeDownloads.collectAsStateWithLifecycle()
    val progressMap by viewModel.progressMap.collectAsStateWithLifecycle()
    val saveUiState by viewModel.saveState.collectAsStateWithLifecycle()
    val vaultState by viewModel.vaultState.collectAsStateWithLifecycle()

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: NavRoutes.ROUTE_SAVE
    val isFullScreenRoute = currentRoute.startsWith("player/") || currentRoute.startsWith("browser")

    LaunchedEffect(Unit) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(clipboardFocusTick, preferences.autoDetectClipboard) {
        if (clipboardFocusTick > 0 && preferences.autoDetectClipboard) {
            viewModel.onClipboardChecked(ShareUtils.readClipboardText(context))
        }
    }

    LaunchedEffect(sharedTextSignal) {
        val text = sharedTextSignal?.second ?: return@LaunchedEffect
        viewModel.handleIncomingSharedText(text)
        navController.navigate(NavRoutes.ROUTE_SAVE) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
        }
        onSharedTextConsumed()
    }

    androidx.compose.runtime.DisposableEffect(lifecycleOwner, preferences.autoDetectClipboard) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && preferences.autoDetectClipboard) {
                viewModel.onClipboardChecked(ShareUtils.readClipboardText(context))
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val completedItems = remember(allDownloads) {
        allDownloads.filter { it.downloadStatus == DownloadStatus.COMPLETED }
    }
    val failedCount = remember(allDownloads) {
        allDownloads.count {
            it.downloadStatus == DownloadStatus.FAILED ||
                it.downloadStatus == DownloadStatus.CANCELLED
        }
    }
    val totalSavedBytes = remember(completedItems) {
        completedItems.sumOf { it.fileSizeBytes }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail && !isFullScreenRoute) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        tonalElevation = 0.dp
                    ) {
                        TOP_LEVEL_TABS.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    TabIconWithBadge(
                                        tab = tab,
                                        selected = selected,
                                        activeCount = activeDownloads.size
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (isFullScreenRoute) Modifier else Modifier.padding(innerPadding)
                    )
            ) {
                if (useRail && !isFullScreenRoute) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                    ) {
                        Spacer(modifier = Modifier.weight(1f))
                        TOP_LEVEL_TABS.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    TabIconWithBadge(
                                        tab = tab,
                                        selected = selected,
                                        activeCount = activeDownloads.size
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = NavRoutes.ROUTE_SAVE,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        composable(NavRoutes.ROUTE_SAVE) {
                            SaveScreen(
                                saveState = saveUiState,
                                activeDownloads = activeDownloads,
                                recentCompleted = completedItems,
                                progressMap = progressMap,
                                onUrlChanged = viewModel::onUrlInputChanged,
                                onClearUrl = viewModel::clearUrlInput,
                                onFetchReel = { viewModel.fetchReel(autoDownload = true) },
                                onUseClipboardLink = { viewModel.useClipboardLink(autoFetch = true) },
                                onDismissClipboard = viewModel::dismissClipboardBanner,
                                onDownloadPreviewVideo = viewModel::downloadPreviewVideo,
                                onDownloadPreviewCover = viewModel::downloadPreviewCover,
                                onDownloadErrorCover = viewModel::downloadErrorFallbackCover,
                                onCancelDownload = viewModel::cancelDownload,
                                onOpenPlayer = { id ->
                                    navController.navigate(NavRoutes.playerRoute(id))
                                },
                                onOpenBrowser = { url ->
                                    navController.navigate(NavRoutes.browserRoute(url))
                                },
                                onSeeAllVault = { navigateToTab(NavRoutes.ROUTE_VAULT) },
                                onShowMessage = viewModel::showMessage
                            )
                        }

                        composable(NavRoutes.ROUTE_VAULT) {
                            VaultScreen(
                                downloads = allDownloads,
                                vaultState = vaultState,
                                onSearchChanged = viewModel::updateVaultSearch,
                                onFilterChanged = viewModel::updateVaultFilter,
                                onToggleLayout = viewModel::toggleVaultLayout,
                                onOpenPlayer = { id ->
                                    navController.navigate(NavRoutes.playerRoute(id))
                                },
                                onToggleFavorite = viewModel::toggleFavorite,
                                onRetry = viewModel::retryDownload,
                                onDelete = viewModel::deleteDownload,
                                onNavigateToSave = { navigateToTab(NavRoutes.ROUTE_SAVE) },
                                onShowMessage = viewModel::showMessage
                            )
                        }

                        composable(NavRoutes.ROUTE_SETTINGS) {
                            SettingsScreen(
                                preferences = preferences,
                                completedCount = completedItems.size,
                                failedCount = failedCount,
                                totalBytes = totalSavedBytes,
                                onSetThemeMode = viewModel::setThemeMode,
                                onSetAutoClipboard = viewModel::setAutoDetectClipboard,
                                onSetWifiOnly = viewModel::setWifiOnlyDownloads,
                                onSaveResolverUrl = viewModel::setCustomResolverUrl,
                                onClearFailures = viewModel::clearInactiveFailures
                            )
                        }

                        composable(
                            route = NavRoutes.ROUTE_PLAYER,
                            arguments = listOf(navArgument("itemId") { type = NavType.LongType })
                        ) { entry ->
                            val itemId = entry.arguments?.getLong("itemId") ?: -1L
                            val targetItem = allDownloads.firstOrNull { it.id == itemId }
                            PlayerScreen(
                                item = targetItem,
                                onBack = { navController.popBackStack() },
                                onToggleFavorite = viewModel::toggleFavorite,
                                onShowMessage = viewModel::showMessage
                            )
                        }

                        composable(
                            route = NavRoutes.ROUTE_BROWSER,
                            arguments = listOf(
                                navArgument("url") {
                                    type = NavType.StringType
                                    defaultValue = ""
                                }
                            )
                        ) { entry ->
                            val rawUrl = entry.arguments?.getString("url").orEmpty()
                            WebReelExtractorScreen(
                                initialUrl = Uri.decode(rawUrl),
                                onBack = { navController.popBackStack() },
                                onDownloadCaptured = { reel ->
                                    viewModel.onBrowserVideoCaptured(reel)
                                    navController.popBackStack()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabIconWithBadge(
    tab: TopLevelTab,
    selected: Boolean,
    activeCount: Int
) {
    val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
    val showActiveBadge = tab.route == NavRoutes.ROUTE_SAVE && activeCount > 0

    if (showActiveBadge) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Text(activeCount.toString())
                }
            }
        ) {
            Icon(icon, contentDescription = null)
        }
    } else if (tab.route == NavRoutes.ROUTE_VAULT && activeCount > 0) {
        BadgedBox(badge = { Badge() }) {
            Icon(icon, contentDescription = null)
        }
    } else {
        Icon(icon, contentDescription = null)
    }
}
