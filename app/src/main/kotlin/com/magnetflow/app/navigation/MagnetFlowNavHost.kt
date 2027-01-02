package com.magnetflow.app.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.style.TextOverflow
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
import com.magnetflow.core.designsystem.glass.MagnetGlassBottomSheet
import com.magnetflow.core.designsystem.glass.MagnetGlassSheetHostOverlay
import com.magnetflow.core.designsystem.glass.MagnetSheetHostState
import com.magnetflow.core.designsystem.theme.MagnetPredictiveBackSurface
import com.magnetflow.core.designsystem.theme.MagnetTheme
import com.magnetflow.core.model.ClipboardMonitor
import com.magnetflow.core.model.MagnetNavPayloadStore
import com.magnetflow.core.model.NavBarStyle
import com.magnetflow.core.model.ThemeMode
import com.magnetflow.feature.detail.MagnetDetailScreen
import com.magnetflow.feature.home.HomeScreen
import com.magnetflow.feature.library.LibraryScreen
import com.magnetflow.feature.player.VideoPlayerScreen
import com.magnetflow.feature.search.SearchEntryScreen
import com.magnetflow.feature.search.SearchResultsScreen
import com.magnetflow.feature.settings.SettingsScreen
import com.magnetflow.feature.sources.SourceDetailScreen
import com.magnetflow.feature.sources.SourceVerifyScreen
import com.magnetflow.feature.sources.SourcesScreen
import com.magnetflow.feature.viewer.ImageViewerScreen
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.launch

private val PredictiveEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

@Composable
fun MagnetFlowNavHost(
    currentThemeMode: ThemeMode = ThemeMode.FOLLOW_SYSTEM,
    navBarStyle: NavBarStyle = NavBarStyle.FLOATING_PILL,
    predictiveBackEnabled: Boolean = true,
    onSetThemeMode: suspend (ThemeMode) -> Unit = {},
    clipboardPrompt: ClipboardMonitor.DetectedMagnet? = null,
    onDismissClipboard: () -> Unit = {},
    onOpenClipboardMagnet: (ClipboardMonitor.DetectedMagnet) -> Unit = {},
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    val windowLayout = LocalMagnetWindowLayout.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val isImmersiveFullRoute = destination?.hasRoute<VideoPlayerRoute>() == true ||
        destination?.hasRoute<ImageViewerRoute>() == true ||
        destination?.hasRoute<SourceVerifyRoute>() == true

    val activeTopTab = when {
        destination?.hasRoute<HomeRoute>() == true -> MagnetTopTab.HOME
        destination?.hasRoute<LibraryRoute>() == true -> MagnetTopTab.LIBRARY
        destination?.hasRoute<SourcesRoute>() == true ||
            destination?.hasRoute<SourceDetailRoute>() == true -> MagnetTopTab.SOURCES
        destination?.hasRoute<SettingsRoute>() == true ||
            destination?.hasRoute<SettingsSubRoute>() == true -> MagnetTopTab.SETTINGS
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

    fun navigateToDetail(infoHash: String, magnetUri: String) {
        MagnetNavPayloadStore.put(infoHash = infoHash, magnetUri = magnetUri)
        navController.navigate(MagnetDetailRoute(infoHash = infoHash.trim().lowercase()))
    }

    val isCurrentlyDark = MagnetTheme.colors.isDark
    fun cycleThemeMode() {
        val next = if (isCurrentlyDark) ThemeMode.LIGHT else ThemeMode.DARK
        scope.launch { onSetThemeMode(next) }
    }

    // 0dp full-screen flat slide: top page stays alpha=1f (ZERO fadeOut), underlying page parallaxes -25%
    val slideEnter = if (predictiveBackEnabled) {
        slideInHorizontally(tween(260, easing = PredictiveEasing)) { it }
    } else {
        fadeIn(tween(120))
    }
    val slideExit = if (predictiveBackEnabled) {
        slideOutHorizontally(tween(260, easing = PredictiveEasing)) { (-it * 0.25f).toInt() }
    } else {
        fadeOut(tween(100))
    }
    val popEnter = if (predictiveBackEnabled) {
        slideInHorizontally(tween(240, easing = PredictiveEasing)) { (-it * 0.25f).toInt() }
    } else {
        fadeIn(tween(120))
    }
    val popExit = if (predictiveBackEnabled) {
        slideOutHorizontally(tween(240, easing = PredictiveEasing)) { it }
    } else {
        fadeOut(tween(100))
    }
    val predictiveEnter: AnimatedContentTransitionScope<androidx.navigation.NavBackStackEntry>.(Int) -> androidx.compose.animation.EnterTransition = { swipeEdge ->
        if (predictiveBackEnabled) {
            slideInHorizontally(tween(240, easing = PredictiveEasing)) { if (swipeEdge == 0) (-it * 0.14f).toInt() else (it * 0.14f).toInt() } +
                fadeIn(tween(200), initialAlpha = 0.92f)
        } else {
            fadeIn(tween(100))
        }
    }
    val predictiveExit: AnimatedContentTransitionScope<androidx.navigation.NavBackStackEntry>.(Int) -> androidx.compose.animation.ExitTransition = { swipeEdge ->
        if (predictiveBackEnabled) {
            slideOutHorizontally(tween(240, easing = PredictiveEasing)) { if (swipeEdge == 0) (it * 0.22f).toInt() else (-it * 0.22f).toInt() }
        } else {
            fadeOut(tween(100))
        }
    }

    // FIX Haze 2.0 self-reference: hazeSource ONLY wraps the NavHost content Box;
    // MagnetBottomNavBar is a SIBLING overlay so live blur renders crisply (never 100% transparent).
    val appHazeState = rememberHazeState()
    val sheetHostState = remember { MagnetSheetHostState() }
    val shouldCaptureHaze = showBottomBar || sheetHostState.hasVisibleSheet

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
                    // hazeSource wraps ONLY NavHost content, NEVER MagnetBottomNavBar
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (shouldCaptureHaze) Modifier.hazeSource(appHazeState) else Modifier),
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = HomeRoute,
                            modifier = Modifier.fillMaxSize(),
                            enterTransition = { fadeIn(tween(140)) },
                            exitTransition = { fadeOut(tween(120)) },
                            popEnterTransition = { fadeIn(tween(140)) },
                            popExitTransition = { fadeOut(tween(120)) },
                            predictivePopEnterTransition = predictiveEnter,
                            predictivePopExitTransition = predictiveExit,
                        ) {
                            composable<HomeRoute> {
                                HomeScreen(
                                    onOpenSearchEntry = { navController.navigate(SearchEntryRoute) },
                                    onOpenDetail = ::navigateToDetail,
                                    onOpenPlayer = { infoHash, fileIndex ->
                                        navController.navigate(VideoPlayerRoute(infoHash = infoHash, fileIndex = fileIndex))
                                    },
                                    onOpenLibrary = { navigateTopTab(MagnetTopTab.LIBRARY) },
                                    onOpenLibraryHistory = {
                                        navController.navigate(LibraryRoute(initialTab = 2)) {
                                            popUpTo<HomeRoute> { saveState = true }
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenSources = { navigateTopTab(MagnetTopTab.SOURCES) },
                                    onToggleTheme = ::cycleThemeMode,
                                    isDarkTheme = MagnetTheme.colors.isDark,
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
                                                onOpenDetail = { hash, uri ->
                                                    MagnetNavPayloadStore.put(hash, uri)
                                                    selectedDetail = hash to uri
                                                },
                                                onOpenPlayer = { hash, idx ->
                                                    navController.navigate(VideoPlayerRoute(infoHash = hash, fileIndex = idx))
                                                },
                                                onToggleTheme = ::cycleThemeMode,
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
                                        onOpenDetail = ::navigateToDetail,
                                        onOpenPlayer = { infoHash, fileIndex ->
                                            navController.navigate(VideoPlayerRoute(infoHash = infoHash, fileIndex = fileIndex))
                                        },
                                        onToggleTheme = ::cycleThemeMode,
                                    )
                                }
                            }
                            composable<SourcesRoute> {
                                SourcesScreen(
                                    onOpenSourceDetail = { sourceId ->
                                        navController.navigate(SourceDetailRoute(sourceId = sourceId))
                                    },
                                    onOpenSourceVerify = { sourceId ->
                                        navController.navigate(SourceVerifyRoute(sourceId = sourceId))
                                    },
                                )
                            }
                            composable<SourceDetailRoute>(
                                enterTransition = { slideEnter },
                                exitTransition = { slideExit },
                                popEnterTransition = { popEnter },
                                popExitTransition = { popExit },
                            ) { entry ->
                                val route = entry.toRoute<SourceDetailRoute>()
                                MagnetPredictiveBackSurface(scope = this, enabled = predictiveBackEnabled) {
                                    SourceDetailScreen(
                                        sourceId = route.sourceId,
                                        onBack = { navController.popBackStack() },
                                        onRerunSearch = { query ->
                                            navController.navigate(SearchResultsRoute.create(query))
                                        },
                                        onOpenVerify = { sourceId ->
                                            navController.navigate(SourceVerifyRoute(sourceId = sourceId))
                                        },
                                    )
                                }
                            }
                            composable<SourceVerifyRoute>(
                                enterTransition = { slideEnter },
                                exitTransition = { slideExit },
                                popEnterTransition = { popEnter },
                                popExitTransition = { popExit },
                            ) { entry ->
                                val route = entry.toRoute<SourceVerifyRoute>()
                                MagnetPredictiveBackSurface(scope = this, enabled = predictiveBackEnabled) {
                                    SourceVerifyScreen(
                                        sourceId = route.sourceId,
                                        onBack = { navController.popBackStack() },
                                        onVerified = { navController.popBackStack() },
                                    )
                                }
                            }
                            composable<SettingsRoute> {
                                SettingsScreen(
                                    onNavigateSubSection = { section ->
                                        navController.navigate(SettingsSubRoute(section = section))
                                    },
                                    onToggleTheme = ::cycleThemeMode,
                                )
                            }
                            composable<SettingsSubRoute>(
                                enterTransition = { slideEnter },
                                exitTransition = { slideExit },
                                popEnterTransition = { popEnter },
                                popExitTransition = { popExit },
                            ) { entry ->
                                val route = entry.toRoute<SettingsSubRoute>()
                                MagnetPredictiveBackSurface(scope = this, enabled = predictiveBackEnabled) {
                                    SettingsScreen(
                                        subSection = route.section,
                                        onBack = { navController.popBackStack() },
                                    )
                                }
                            }
                            composable<SearchEntryRoute>(
                                enterTransition = { slideEnter },
                                exitTransition = { slideExit },
                                popEnterTransition = { popEnter },
                                popExitTransition = { popExit },
                            ) {
                                MagnetPredictiveBackSurface(scope = this, enabled = predictiveBackEnabled) {
                                    SearchEntryScreen(
                                        onBack = { navController.popBackStack() },
                                        onRunSearch = { query ->
                                            navController.navigate(SearchResultsRoute.create(query)) {
                                                popUpTo<SearchEntryRoute> { inclusive = true }
                                            }
                                        },
                                        onOpenMagnet = ::navigateToDetail,
                                    )
                                }
                            }
                            composable<SearchResultsRoute>(
                                enterTransition = { slideEnter },
                                exitTransition = { slideExit },
                                popEnterTransition = { popEnter },
                                popExitTransition = { popExit },
                            ) { entry ->
                                val route = entry.toRoute<SearchResultsRoute>()
                                val decodedQuery = route.decodeQuery()
                                MagnetPredictiveBackSurface(scope = this, enabled = predictiveBackEnabled) {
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
                                                    query = decodedQuery,
                                                    onBack = { navController.popBackStack() },
                                                    onEditQuery = {
                                                        navController.navigate(SearchEntryRoute) {
                                                            popUpTo<SearchResultsRoute> { inclusive = true }
                                                        }
                                                    },
                                                    onOpenDetail = { hash, uri ->
                                                        MagnetNavPayloadStore.put(hash, uri)
                                                        selectedDetail = hash to uri
                                                    },
                                                    onOpenSourceDetail = { sid ->
                                                        navController.navigate(SourceDetailRoute(sourceId = sid))
                                                    },
                                                    onOpenSourceVerify = { sid ->
                                                        navController.navigate(SourceVerifyRoute(sourceId = sid))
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
                                            query = decodedQuery,
                                            onBack = { navController.popBackStack() },
                                            onEditQuery = {
                                                navController.navigate(SearchEntryRoute) {
                                                    popUpTo<SearchResultsRoute> { inclusive = true }
                                                }
                                            },
                                            onOpenDetail = ::navigateToDetail,
                                            onOpenSourceDetail = { sid ->
                                                navController.navigate(SourceDetailRoute(sourceId = sid))
                                            },
                                            onOpenSourceVerify = { sid ->
                                                navController.navigate(SourceVerifyRoute(sourceId = sid))
                                            },
                                        )
                                    }
                                }
                            }
                            composable<MagnetDetailRoute>(
                                enterTransition = { slideEnter },
                                exitTransition = { slideExit },
                                popEnterTransition = { popEnter },
                                popExitTransition = { popExit },
                            ) { entry ->
                                val route = entry.toRoute<MagnetDetailRoute>()
                                val magnetUri = MagnetNavPayloadStore.getMagnetUri(route.infoHash)
                                MagnetPredictiveBackSurface(scope = this, enabled = predictiveBackEnabled) {
                                    MagnetDetailScreen(
                                        infoHash = route.infoHash,
                                        magnetUri = magnetUri,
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
                            }
                            composable<VideoPlayerRoute>(
                                enterTransition = { slideEnter },
                                exitTransition = { slideExit },
                                popEnterTransition = { popEnter },
                                popExitTransition = { popExit },
                            ) { entry ->
                                val route = entry.toRoute<VideoPlayerRoute>()
                                MagnetPredictiveBackSurface(scope = this, enabled = predictiveBackEnabled) {
                                    VideoPlayerScreen(
                                        infoHash = route.infoHash,
                                        fileIndex = route.fileIndex,
                                        onBack = { navController.popBackStack() },
                                    )
                                }
                            }
                            composable<ImageViewerRoute>(
                                enterTransition = { fadeIn(tween(220)) },
                                exitTransition = { fadeOut(tween(180)) },
                                popEnterTransition = { fadeIn(tween(180)) },
                                popExitTransition = { fadeOut(tween(180)) },
                            ) { entry ->
                                val route = entry.toRoute<ImageViewerRoute>()
                                MagnetPredictiveBackSurface(scope = this, enabled = predictiveBackEnabled) {
                                    ImageViewerScreen(
                                        infoHash = route.infoHash,
                                        startIndex = route.startIndex,
                                        onBack = { navController.popBackStack() },
                                    )
                                }
                            }
                        }
                    }

                    // When predictiveBackEnabled is OFF, consume back BEFORE NavHost's internal PredictiveBackHandler
                    BackHandler(
                        enabled = !predictiveBackEnabled &&
                            !isImmersiveFullRoute &&
                            !sheetHostState.hasVisibleSheet &&
                            navController.previousBackStackEntry != null,
                    ) {
                        navController.popBackStack()
                    }

                    // Sibling overlay outside hazeSource so Haze 2.0 blurs the NavHost cleanly!
                    if (showBottomBar && activeTopTab != null) {
                        MagnetBottomNavBar(
                            activeTab = activeTopTab,
                            hazeState = appHazeState,
                            navBarStyle = navBarStyle,
                            onTabSelected = ::navigateTopTab,
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                    }
                }
            }

            // Global clipboard magnet detection sheet (rendered with root Haze blur)
            MagnetGlassBottomSheet(
                visible = clipboardPrompt != null,
                onDismissRequest = onDismissClipboard,
            ) {
                if (clipboardPrompt != null) {
                    val colors = MagnetTheme.colors
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "检测到剪贴板磁力链接",
                            color = colors.inkPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.bgRecessed)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Text(
                                text = clipboardPrompt.magnetUri,
                                color = colors.inkSecondary,
                                fontSize = 12.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .clip(CircleShape)
                                    .background(colors.bgRecessed)
                                    .clickable(onClick = onDismissClipboard),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "忽略",
                                    color = colors.inkSecondary,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .clip(CircleShape)
                                    .background(colors.actionBg)
                                    .clickable { onOpenClipboardMagnet(clipboardPrompt) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "查看详情",
                                    color = colors.actionFg,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }

            // Root-level modal sheet overlay rendered ABOVE both nav bar & side rail with real Haze blur
            MagnetGlassSheetHostOverlay(
                hostState = sheetHostState,
                hazeState = if (shouldCaptureHaze) appHazeState else null,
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
