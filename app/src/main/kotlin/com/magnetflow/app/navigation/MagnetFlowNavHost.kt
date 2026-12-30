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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.magnetflow.feature.home.HomeScreen
import com.magnetflow.feature.search.SearchEntryScreen
import com.magnetflow.feature.search.SearchResultsScreen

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

    Box(modifier = modifier.fillMaxSize()) {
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
            composable<LibraryRoute> { backStackEntry ->
                val route = backStackEntry.toRoute<LibraryRoute>()
                PlaceholderScreen("片库 (tab=${route.initialTab})")
            }
            composable<SourcesRoute> {
                PlaceholderScreen("搜索源")
            }
            composable<SettingsRoute> {
                PlaceholderScreen("设置")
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
                PlaceholderScreen("Detail: ${route.infoHash}")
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
                PlaceholderScreen("Player: ${route.infoHash} #${route.fileIndex}")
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
                PlaceholderScreen("Viewer: ${route.infoHash} #${route.startIndex}")
            }
        }

        if (activeTopTab != null) {
            MagnetBottomNavBar(
                activeTab = activeTopTab,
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
}

@Composable
private fun PlaceholderScreen(label: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text = label)
    }
}
