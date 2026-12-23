package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ThemeMode
import com.example.data.model.WebAppEntity
import com.example.ui.components.AddEditAppSheet
import com.example.ui.components.AppOptionsSheet
import com.example.ui.screens.CatalogScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SessionsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WebAppContainerScreen
import com.example.ui.theme.NuvemHubTheme
import com.example.ui.viewmodel.HubTab
import com.example.ui.viewmodel.HubViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: HubViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val preferences by viewModel.preferences.collectAsStateWithLifecycle()
            NuvemHubTheme(themeMode = ThemeMode.fromName(preferences.themeMode)) {
                NuvemHubApp(viewModel = viewModel)
            }
        }
    }
}

private data class HubNavItem(
    val tab: HubTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val navItems = listOf(
    HubNavItem(HubTab.HOME, R.string.nav_home, Icons.Rounded.Apps, Icons.Outlined.Apps),
    HubNavItem(HubTab.CATALOG, R.string.nav_catalog, Icons.Rounded.Explore, Icons.Outlined.Explore),
    HubNavItem(HubTab.SESSIONS, R.string.nav_sessions, Icons.Rounded.Layers, Icons.Outlined.Layers),
    HubNavItem(HubTab.SETTINGS, R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings)
)

@Composable
private fun NuvemHubApp(viewModel: HubViewModel) {
    val allApps by viewModel.allApps.collectAsStateWithLifecycle()
    val filteredApps by viewModel.filteredApps.collectAsStateWithLifecycle()
    val pinnedApps by viewModel.pinnedApps.collectAsStateWithLifecycle()
    val activeSessions by viewModel.activeSessions.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val sortOrder by viewModel.sortOrder.collectAsStateWithLifecycle()
    val runningApp by viewModel.runningApp.collectAsStateWithLifecycle()
    val cacheSizeBytes by viewModel.cacheSizeBytes.collectAsStateWithLifecycle()
    val showAddSheet by viewModel.showAddSheet.collectAsStateWithLifecycle()
    val editingApp by viewModel.editingApp.collectAsStateWithLifecycle()

    var optionsTargetApp by remember { mutableStateOf<WebAppEntity?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    val activeSessionIds = remember(activeSessions) {
        activeSessions.map { it.appId }.toSet()
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Back handler on non-home tabs returns cleanly to Home
    BackHandler(enabled = runningApp == null && selectedTab != HubTab.HOME) {
        viewModel.selectTab(HubTab.HOME)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 600.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                floatingActionButton = {
                    if (runningApp == null && (selectedTab == HubTab.HOME || selectedTab == HubTab.CATALOG)) {
                        ExtendedFloatingActionButton(
                            onClick = { viewModel.openAddSheet() },
                            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                            text = { Text(stringResource(R.string.action_add_app)) },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.testTag("fab_add_app")
                        )
                    }
                },
                bottomBar = {
                    if (!useNavRail && runningApp == null) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            navItems.forEach { item ->
                                val selected = selectedTab == item.tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(item.tab) },
                                    icon = {
                                        if (item.tab == HubTab.SESSIONS && activeSessions.isNotEmpty()) {
                                            BadgedBox(
                                                badge = {
                                                    Badge { Text(activeSessions.size.toString()) }
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                    contentDescription = stringResource(item.labelRes)
                                                )
                                            }
                                        } else {
                                            Icon(
                                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = stringResource(item.labelRes)
                                            )
                                        }
                                    },
                                    label = { Text(stringResource(item.labelRes)) },
                                    modifier = Modifier.testTag("nav_${item.tab.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavRail && runningApp == null) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                        ) {
                            navItems.forEach { item ->
                                val selected = selectedTab == item.tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(item.tab) },
                                    icon = {
                                        if (item.tab == HubTab.SESSIONS && activeSessions.isNotEmpty()) {
                                            BadgedBox(
                                                badge = {
                                                    Badge { Text(activeSessions.size.toString()) }
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                    contentDescription = stringResource(item.labelRes)
                                                )
                                            }
                                        } else {
                                            Icon(
                                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = stringResource(item.labelRes)
                                            )
                                        }
                                    },
                                    label = { Text(stringResource(item.labelRes)) },
                                    modifier = Modifier.testTag("rail_${item.tab.name.lowercase()}")
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        when (selectedTab) {
                            HubTab.HOME -> HomeScreen(
                                apps = filteredApps,
                                pinnedApps = pinnedApps,
                                activeSessionIds = activeSessionIds,
                                searchQuery = searchQuery,
                                selectedFilter = selectedFilter,
                                sortOrder = sortOrder,
                                totalInstalledCount = allApps.size,
                                onSearchChange = viewModel::updateSearchQuery,
                                onSelectFilter = viewModel::selectFilter,
                                onCycleSortOrder = viewModel::cycleSortOrder,
                                onLaunchApp = viewModel::launchApp,
                                onOpenOptions = { optionsTargetApp = it },
                                onOpenAdd = viewModel::openAddSheet,
                                onGoToCatalog = { viewModel.selectTab(HubTab.CATALOG) },
                                onGoToSessions = { viewModel.selectTab(HubTab.SESSIONS) }
                            )

                            HubTab.CATALOG -> CatalogScreen(
                                installedApps = allApps,
                                onAddOrOpenEntry = viewModel::addOrOpenCatalogEntry,
                                onOpenCustomUrlSheet = viewModel::openAddSheet
                            )

                            HubTab.SESSIONS -> SessionsScreen(
                                sessions = activeSessions,
                                keepAppsAlive = preferences.keepAppsAlive,
                                onResumeSession = { appId ->
                                    allApps.firstOrNull { it.id == appId }?.let(viewModel::launchApp)
                                },
                                onReloadSession = { appId -> viewModel.containerPool.reload(appId) },
                                onCloseSession = viewModel::closeRunningAppCompletely,
                                onCloseAll = viewModel::closeAllSessions,
                                onGoToHome = { viewModel.selectTab(HubTab.HOME) }
                            )

                            HubTab.SETTINGS -> SettingsScreen(
                                preferences = preferences,
                                cacheSizeBytes = cacheSizeBytes,
                                installedAppsCount = allApps.size,
                                activeSessionsCount = activeSessions.size,
                                onSetKeepAppsAlive = viewModel::setKeepAppsAlive,
                                onSetBlockPopups = viewModel::setBlockPopups,
                                onSetDefaultDesktopMode = viewModel::setDefaultDesktopMode,
                                onSetLockExternalLinks = viewModel::setLockExternalLinks,
                                onSetThemeMode = viewModel::setThemeMode,
                                onClearCache = viewModel::clearCache,
                                onClearAllSessions = viewModel::clearCookiesAndSessions
                            )
                        }
                    }
                }
            }
        }

        // Fullscreen OS-like In-App Runtime Container Overlay
        AnimatedVisibility(
            visible = runningApp != null,
            enter = slideInVertically(initialOffsetY = { it / 8 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 8 }) + fadeOut()
        ) {
            runningApp?.let { activeApp ->
                val syncedApp = allApps.firstOrNull { it.id == activeApp.id } ?: activeApp
                val sessionInfo = activeSessions.firstOrNull { it.appId == syncedApp.id }
                WebAppContainerScreen(
                    app = syncedApp,
                    sessionInfo = sessionInfo,
                    containerPool = viewModel.containerPool,
                    blockPopups = preferences.blockPopups,
                    globalLockToDomain = preferences.lockExternalLinks,
                    onMinimize = viewModel::minimizeRunningApp,
                    onCloseSession = { viewModel.closeRunningAppCompletely(syncedApp.id) },
                    onTogglePin = { viewModel.togglePinned(syncedApp) },
                    onToggleDesktopMode = { viewModel.toggleAppDesktopMode(syncedApp) },
                    onClearAppCache = { viewModel.clearAppData(syncedApp) }
                )
            }
        }

        // Add / Edit App Bottom Sheet
        if (showAddSheet) {
            AddEditAppSheet(
                editingApp = editingApp,
                defaultDesktopMode = preferences.defaultDesktopMode,
                defaultLockToDomain = preferences.lockExternalLinks,
                onDismiss = viewModel::dismissAddEditSheet,
                onSave = viewModel::saveAppFromSheet
            )
        }

        // Long-press App Options Sheet
        optionsTargetApp?.let { target ->
            val current = allApps.firstOrNull { it.id == target.id } ?: target
            AppOptionsSheet(
                app = current,
                isActiveSession = current.id in activeSessionIds,
                onDismiss = { optionsTargetApp = null },
                onOpen = { viewModel.launchApp(current) },
                onTogglePin = { viewModel.togglePinned(current) },
                onToggleDesktop = { viewModel.toggleAppDesktopMode(current) },
                onClearCache = { viewModel.clearAppData(current) },
                onEdit = { viewModel.openEditSheet(current) },
                onCloseSession = { viewModel.closeRunningAppCompletely(current.id) },
                onRemove = { viewModel.removeApp(current) }
            )
        }
    }
}
