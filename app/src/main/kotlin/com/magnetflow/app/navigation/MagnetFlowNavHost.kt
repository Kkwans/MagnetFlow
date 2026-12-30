package com.magnetflow.app.navigation

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.magnetflow.core.designsystem.adaptive.LocalMagnetWindowLayout
import com.magnetflow.core.designsystem.adaptive.MagnetSplitPaneSpec
import com.magnetflow.core.designsystem.adaptive.MagnetSplitWorkspace
import com.magnetflow.core.designsystem.adaptive.MagnetTabletLayoutStore
import com.magnetflow.core.designsystem.adaptive.rememberMagnetSplitWorkspaceState
import com.magnetflow.core.designsystem.glass.LocalMagnetSheetHost
import com.magnetflow.core.designsystem.glass.MagnetGlassSheetHostOverlay
import com.magnetflow.core.designsystem.glass.MagnetSheetHostState
import com.magnetflow.core.designsystem.theme.MagnetTheme
import com.magnetflow.core.model.ThemeMode
import com.magnetflow.feature.detail.MagnetDetailScreen
import com.magnetflow.feature.home.HomeScreen
import com.magnetflow.feature.library.LibraryScreen
import com.magnetflow.feature.player.VideoPlayerScreen
import com.magnetflow.feature.search.SearchEntryScreen
import com.magnetflow.feature.search.SearchResultsScreen
import com.magnetflow.feature.settings.SettingsScreen
import com.magnetflow.feature.sources.SourcesScreen
import com.magnetflow.feature.viewer.ImageViewerScreen
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.launch

private val StandardEasing = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)

@Composable
fun MagnetFlowNavHost(
    currentThemeMode: ThemeMode = ThemeMode.FOLLOW_SYSTEM,
    onSetThemeMode: suspend (ThemeMode) -> Unit = {},
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    val windowLayout = LocalMagnetWindowLayout.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val isImmersiveFullRoute = destination?.hasRoute<VideoPlayerRoute>() == true ||
        destination?.hasRoute<ImageViewerRoute>() == true

    val activeTopTab = when {
        destination?.hasRoute<HomeRoute>() == true -> MagnetTopTab.HOME
        destination?.hasRoute<LibraryRoute>() == true -> MagnetTopTab.LIBRARY
        destination?.hasRoute<SourcesRoute>() == true -> MagnetTopTab.SOURCES
        destination?.hasRoute<SettingsRoute>() == true -> MagnetTopTab.SETTINGS
        destination?.hasRoute<SearchEntryRoute>() == true ||
            destination?.hasRoute<SearchResultsRoute>() == true -> MagnetTopTab.HOME
        else -> null
    }

    val useSideRail = windowLayout.useNavigationRail && !isImmersiveFullRoute
    val showBottomBar = !windowLayout.useNavigationRail && when {
        destination?.hasRoute<HomeRoute>() == true -> true
        destination?.hasRoute<LibraryRoute>() == true -> true
        destination?.hasRoute<SourcesRoute>() == true -> true
        destination?.hasRoute<SettingsRoute>() == true -> true
        else -> false
    }

    val canToggleSidebar = windowLayout.isExpanded || windowLayout.isLarge
    var sidebarExpanded by remember(windowLayout.windowClass) {
        mutableStateOf(
            if (canToggleSidebar) {
                MagnetTabletLayoutStore.readSidebarExpanded(
                    context = context,
                    defaultExpanded = windowLayout.useExpandedSidebarDefault,
                )
            } else {
                false
            },
        )
    }

    fun navigateTopTab(tab: MagnetTopTab) {
        val target: Any = when (tab) {
            MagnetTopTab.HOME -> HomeRoute
            MagnetTopTab.LIBRARY -> LibraryRoute()
            MagnetTopTab.SOURCES -> SourcesRoute
            MagnetTopTab.SETTINGS -> SettingsRoute
        }
        navController.navigate(target) {
            popUpTo<HomeRoute> { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun cycleThemeMode() {
        val next = when (currentThemeMode) {
            ThemeMode.FOLLOW_SYSTEM -> ThemeMode.LIGHT
            ThemeMode.LIGHT -> ThemeMode.DARK
            ThemeMode.DARK -> ThemeMode.FOLLOW_SYSTEM
        }
        scope.launch { onSetThemeMode(next) }
    }

    val navHazeState = rememberHazeState()
    val sheetHazeState = rememberHazeState()
    val sheetHostState = remember { MagnetSheetHostState() }

    CompositionLocalProvider(LocalMagnetSheetHost provides sheetHostState) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .magnetHardwareShortcuts(
                    onSearch = {
                        if (!isImmersiveFullRoute) {
                            navController.navigate(SearchEntryRoute) { launchSingleTop = true }
                        }
                    },
                    onBack = {
                        if (navController.previousBackStackEntry != null) {
                            navController.popBackStack()
                        }
                    },
                ),
        ) {
            // Everything inside this Box (content + rail/bottom bar) is blurred by modal glass sheets
            Box(modifier = Modifier.fillMaxSize().hazeSource(sheetHazeState)) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (useSideRail) {
                        val selectedTab = activeTopTab ?: MagnetTopTab.HOME
                        if (sidebarExpanded && canToggleSidebar) {
                            MagnetExpandedSidebar(
                                activeTab = selectedTab,
                                onCollapse = {
                                    sidebarExpanded = false
                                    MagnetTabletLayoutStore.saveSidebarExpanded(context, false)
                                },
                                onTabSelected = ::navigateTopTab,
                                onOpenSearch = {
                                    navController.navigate(SearchEntryRoute) { launchSingleTop = true }
                                },
                                onOpenDownloads = {
                                    navController.navigate(LibraryRoute(initialTab = 1)) {
                                        popUpTo<HomeRoute> { saveState = true }
                                        launchSingleTop = true
                                    }
                                },
                                currentThemeMode = currentThemeMode,
                                onSelectThemeMode = { mode -> scope.launch { onSetThemeMode(mode) } },
                            )
                        } else {
                            MagnetNavigationRail(
                                activeTab = selectedTab,
                                canToggleExpand = canToggleSidebar,
                                onToggleExpand = {
                                    sidebarExpanded = true
                                    MagnetTabletLayoutStore.saveSidebarExpanded(context, true)
                                },
                                onTabSelected = ::navigateTopTab,
                                onOpenSearch = {
                                    navController.navigate(SearchEntryRoute) { launchSingleTop = true }
                                },
                                currentThemeMode = currentThemeMode,
                                onCycleTheme = ::cycleThemeMode,
                            )
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        Box(modifier = Modifier.fillMaxSize().hazeSource(navHazeState)) {
                            NavHost(
                                navController = navController,
                                startDestination = HomeRoute,
                                modifier = Modifier.fillMaxSize(),
                                enterTransition = { fadeIn(tween(180)) },
                                exitTransition = { fadeOut(tween(160)) },
                            ) {
                                composable<HomeRoute> {
                                    HomeScreen(
                                        onOpenSearchEntry = { navController.navigate(SearchEntryRoute) },
                                        onOpenDetail = { infoHash, magnetUri ->
                                            navController.navigate(MagnetDetailRoute(infoHash = infoHash, magnetUri = magnetUri))
                                        },
                                        onOpenPlayer = { infoHash, fileIndex ->
                                            navController.navigate(VideoPlayerRoute(infoHash = infoHash, fileIndex = fileIndex))
                                        },
                                        onOpenLibrary = { navigateTopTab(MagnetTopTab.LIBRARY) },
                                    )
                                }
                                composable<LibraryRoute> { entry ->
                                    val route = entry.toRoute<LibraryRoute>()
                                    if (windowLayout.useDualPane) {
                                        val splitState = rememberMagnetSplitWorkspaceState(
                                            sceneKey = "library",
                                            spec = MagnetSplitPaneSpec(defaultRatio = 0.42f, minLeftDp = 320f, minRightDp = 360f),
                                        )
                                        var selectedDetail by remember { mutableStateOf<Pair<String, String>?>(null) }
                                        MagnetSplitWorkspace(
                                            state = splitState,
                                            listPane = {
                                                LibraryScreen(
                                                    initialTab = route.initialTab,
                                                    onOpenDetail = { hash, uri -> selectedDetail = hash to uri },
                                                    onOpenPlayer = { hash, idx ->
                                                        navController.navigate(VideoPlayerRoute(infoHash = hash, fileIndex = idx))
                                                    },
                                                )
                                            },
                                            detailPane = {
                                                val sel = selectedDetail
                                                if (sel != null) {
                                                    MagnetDetailScreen(
                                                        infoHash = sel.first,
                                                        magnetUri = sel.second,
                                                        embeddedInSplitPane = true,
                                                        onBack = { selectedDetail = null },
                                                        onOpenVideoPlayer = { hash, idx ->
                                                            navController.navigate(VideoPlayerRoute(infoHash = hash, fileIndex = idx))
                                                        },
                                                        onOpenImageViewer = { hash, start ->
                                                            navController.navigate(ImageViewerRoute(infoHash = hash, startIndex = start))
                                                        },
                                                        onOpenDownloads = {
                                                            navController.navigate(LibraryRoute(initialTab = 1)) {
                                                                launchSingleTop = true
                                                            }
                                                        },
                                                    )
                                                } else {
                                                    SplitDetailPlaceholder("选择左侧资源查看详情与文件树")
                                                }
                                            },
                                        )
                                    } else {
                                        LibraryScreen(
                                            initialTab = route.initialTab,
                                            onOpenDetail = { infoHash, magnetUri ->
                                                navController.navigate(MagnetDetailRoute(infoHash = infoHash, magnetUri = magnetUri))
                                            },
                                            onOpenPlayer = { infoHash, fileIndex ->
                                                navController.navigate(VideoPlayerRoute(infoHash = infoHash, fileIndex = fileIndex))
                                            },
                                        )
                                    }
                                }
                                composable<SourcesRoute> {
                                    SourcesScreen()
                                }
                                composable<SettingsRoute> {
                                    SettingsScreen()
                                }
                                composable<SearchEntryRoute>(
                                    enterTransition = {
                                        slideInHorizontally(tween(220, easing = StandardEasing)) { it / 4 } + fadeIn(tween(200))
                                    },
                                    popExitTransition = {
                                        slideOutHorizontally(tween(200, easing = StandardEasing)) { it / 4 } + fadeOut(tween(160))
                                    },
                                ) {
                                    SearchEntryScreen(
                                        onBack = { navController.popBackStack() },
                                        onRunSearch = { query ->
                                            navController.navigate(SearchResultsRoute(query = query)) {
                                                popUpTo<SearchEntryRoute> { inclusive = true }
                                            }
                                        },
                                        onOpenMagnet = { infoHash, magnetUri ->
                                            navController.navigate(MagnetDetailRoute(infoHash = infoHash, magnetUri = magnetUri))
                                        },
                                    )
                                }
                                composable<SearchResultsRoute>(
                                    enterTransition = {
                                        slideInHorizontally(tween(220, easing = StandardEasing)) { it } + fadeIn(tween(180))
                                    },
                                    popExitTransition = {
                                        slideOutHorizontally(tween(200, easing = StandardEasing)) { it } + fadeOut(tween(160))
                                    },
                                ) { entry ->
                                    val route = entry.toRoute<SearchResultsRoute>()
                                    if (windowLayout.useDualPane) {
                                        val splitState = rememberMagnetSplitWorkspaceState(
                                            sceneKey = "search_results",
                                            spec = MagnetSplitPaneSpec(defaultRatio = 0.45f, minLeftDp = 340f, minRightDp = 360f),
                                        )
                                        var selectedDetail by remember { mutableStateOf<Pair<String, String>?>(null) }
                                        MagnetSplitWorkspace(
                                            state = splitState,
                                            listPane = {
                                                SearchResultsScreen(
                                                    query = route.query,
                                                    onBack = { navController.popBackStack() },
                                                    onEditQuery = {
                                                        navController.navigate(SearchEntryRoute) {
                                                            popUpTo<SearchResultsRoute> { inclusive = true }
                                                        }
                                                    },
                                                    onOpenDetail = { hash, uri -> selectedDetail = hash to uri },
                                                )
                                            },
                                            detailPane = {
                                                val sel = selectedDetail
                                                if (sel != null) {
                                                    MagnetDetailScreen(
                                                        infoHash = sel.first,
                                                        magnetUri = sel.second,
                                                        embeddedInSplitPane = true,
                                                        onBack = { selectedDetail = null },
                                                        onOpenVideoPlayer = { hash, idx ->
                                                            navController.navigate(VideoPlayerRoute(infoHash = hash, fileIndex = idx))
                                                        },
                                                        onOpenImageViewer = { hash, start ->
                                                            navController.navigate(ImageViewerRoute(infoHash = hash, startIndex = start))
                                                        },
                                                        onOpenDownloads = {
                                                            navController.navigate(LibraryRoute(initialTab = 1)) {
                                                                popUpTo<HomeRoute> { saveState = true }
                                                                launchSingleTop = true
                                                            }
                                                        },
                                                    )
                                                } else {
                                                    SplitDetailPlaceholder("选择左侧磁力资源查看详情与在线播放")
                                                }
                                            },
                                        )
                                    } else {
                                        SearchResultsScreen(
                                            query = route.query,
                                            onBack = { navController.popBackStack() },
                                            onEditQuery = {
                                                navController.navigate(SearchEntryRoute) {
                                                    popUpTo<SearchResultsRoute> { inclusive = true }
                                                }
                                            },
                                            onOpenDetail = { infoHash, magnetUri ->
                                                navController.navigate(MagnetDetailRoute(infoHash = infoHash, magnetUri = magnetUri))
                                            },
                                        )
                                    }
                                }
                                composable<MagnetDetailRoute>(
                                    enterTransition = {
                                        slideInHorizontally(tween(240, easing = StandardEasing)) { it } + fadeIn(tween(180))
                                    },
                                    popExitTransition = {
                                        slideOutHorizontally(tween(220, easing = StandardEasing)) { it } + fadeOut(tween(160))
                                    },
                                ) { entry ->
                                    val route = entry.toRoute<MagnetDetailRoute>()
                                    MagnetDetailScreen(
                                        infoHash = route.infoHash,
                                        magnetUri = route.magnetUri,
                                        onBack = { navController.popBackStack() },
                                        onOpenVideoPlayer = { hash, idx ->
                                            navController.navigate(VideoPlayerRoute(infoHash = hash, fileIndex = idx))
                                        },
                                        onOpenImageViewer = { hash, start ->
                                            navController.navigate(ImageViewerRoute(infoHash = hash, startIndex = start))
                                        },
                                        onOpenDownloads = {
                                            navController.navigate(LibraryRoute(initialTab = 1)) {
                                                popUpTo<HomeRoute> { saveState = true }
                                                launchSingleTop = true
                                            }
                                        },
                                    )
                                }
                                composable<VideoPlayerRoute>(
                                    enterTransition = {
                                        slideInHorizontally(tween(240, easing = StandardEasing)) { it } + fadeIn(tween(180))
                                    },
                                    popExitTransition = {
                                        slideOutHorizontally(tween(220, easing = StandardEasing)) { it } + fadeOut(tween(160))
                                    },
                                ) { entry ->
                                    val route = entry.toRoute<VideoPlayerRoute>()
                                    VideoPlayerScreen(
                                        infoHash = route.infoHash,
                                        fileIndex = route.fileIndex,
                                        onBack = { navController.popBackStack() },
                                    )
                                }
                                composable<ImageViewerRoute>(
                                    enterTransition = {
                                        scaleIn(tween(220, easing = StandardEasing), initialScale = 0.94f) + fadeIn(tween(200))
                                    },
                                    popExitTransition = {
                                        scaleOut(tween(200, easing = StandardEasing), targetScale = 0.94f) + fadeOut(tween(160))
                                    },
                                ) { entry ->
                                    val route = entry.toRoute<ImageViewerRoute>()
                                    ImageViewerScreen(
                                        infoHash = route.infoHash,
                                        startIndex = route.startIndex,
                                        onBack = { navController.popBackStack() },
                                    )
                                }
                            }
                        }

                        if (showBottomBar && activeTopTab != null) {
                            MagnetBottomNavBar(
                                activeTab = activeTopTab,
                                hazeState = navHazeState,
                                onTabSelected = ::navigateTopTab,
                                modifier = Modifier.align(Alignment.BottomCenter),
                            )
                        }
                    }
                }
            }

            // Root-level modal sheet overlay rendered ABOVE both nav bar & side rail with real Haze blur
            MagnetGlassSheetHostOverlay(
                hostState = sheetHostState,
                hazeState = sheetHazeState,
            )
        }
    }
}

@Composable
private fun SplitDetailPlaceholder(message: String) {
    val colors = MagnetTheme.colors
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgCanvas)
            .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.bgRecessed),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Layers,
                    contentDescription = null,
                    tint = colors.inkMuted,
                    modifier = Modifier.size(26.dp),
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = message,
                color = colors.inkSecondary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}
