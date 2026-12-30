package com.magnetflow.app.navigation

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.magnetflow.core.designsystem.glass.LocalMagnetSheetHost
import com.magnetflow.core.designsystem.glass.MagnetGlassSheetHostOverlay
import com.magnetflow.core.designsystem.glass.MagnetSheetHostState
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

private val StandardEasing = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)

@Composable
fun MagnetFlowNavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination

    val activeTopTab = when {
        destination?.hasRoute<HomeRoute>() == true -> MagnetTopTab.HOME
        destination?.hasRoute<LibraryRoute>() == true -> MagnetTopTab.LIBRARY
        destination?.hasRoute<SourcesRoute>() == true -> MagnetTopTab.SOURCES
        destination?.hasRoute<SettingsRoute>() == true -> MagnetTopTab.SETTINGS
        else -> null
    }

    val navHazeState = rememberHazeState()
    val sheetHazeState = rememberHazeState()
    val sheetHostState = remember { MagnetSheetHostState() }

    CompositionLocalProvider(LocalMagnetSheetHost provides sheetHostState) {
        Box(modifier = modifier.fillMaxSize()) {
            // Everything inside this Box (screen content + bottom bar) is blurred by modal sheets
            Box(modifier = Modifier.fillMaxSize().hazeSource(sheetHazeState)) {
                // Screen content inside this Box is blurred by the sibling MagnetBottomNavBar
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
                                onOpenLibrary = {
                                    navController.navigate(LibraryRoute(initialTab = 0)) {
                                        popUpTo<HomeRoute> { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                            )
                        }
                        composable<LibraryRoute> { entry ->
                            val route = entry.toRoute<LibraryRoute>()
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

                if (activeTopTab != null) {
                    MagnetBottomNavBar(
                        activeTab = activeTopTab,
                        hazeState = navHazeState,
                        onTabSelected = { tab ->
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
                        },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }

            // Root-level modal sheet overlay rendered ABOVE MagnetBottomNavBar with real Haze blur
            MagnetGlassSheetHostOverlay(
                hostState = sheetHostState,
                hazeState = sheetHazeState,
            )
        }
    }
}
