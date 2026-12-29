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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute

private val StandardEasing = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)

@Composable
fun MagnetFlowNavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    NavHost(
        navController = navController,
        startDestination = HomeRoute,
        modifier = modifier.fillMaxSize(),
        enterTransition = { fadeIn(tween(180)) },
        exitTransition = { fadeOut(tween(160)) },
    ) {
        composable<HomeRoute> {
            PlaceholderScreen("Home")
        }
        composable<LibraryRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<LibraryRoute>()
            PlaceholderScreen("Library (tab=${route.initialTab})")
        }
        composable<SourcesRoute> {
            PlaceholderScreen("Sources")
        }
        composable<SettingsRoute> {
            PlaceholderScreen("Settings")
        }
        composable<SearchEntryRoute>(
            enterTransition = {
                slideInHorizontally(tween(220, easing = StandardEasing)) { it / 4 } + fadeIn(tween(200))
            },
            popExitTransition = {
                slideOutHorizontally(tween(200, easing = StandardEasing)) { it / 4 } + fadeOut(tween(160))
            },
        ) {
            PlaceholderScreen("Search Entry")
        }
        composable<SearchResultsRoute>(
            enterTransition = {
                slideInHorizontally(tween(220, easing = StandardEasing)) { it } + fadeIn(tween(180))
            },
            popExitTransition = {
                slideOutHorizontally(tween(200, easing = StandardEasing)) { it } + fadeOut(tween(160))
            },
        ) { backStackEntry ->
            val route = backStackEntry.toRoute<SearchResultsRoute>()
            PlaceholderScreen("Results: ${route.query}")
        }
        composable<MagnetDetailRoute>(
            enterTransition = {
                slideInHorizontally(tween(240, easing = StandardEasing)) { it } + fadeIn(tween(180))
            },
            popExitTransition = {
                slideOutHorizontally(tween(220, easing = StandardEasing)) { it } + fadeOut(tween(160))
            },
        ) { backStackEntry ->
            val route = backStackEntry.toRoute<MagnetDetailRoute>()
            PlaceholderScreen("Detail: ${route.infoHash}")
        }
        composable<VideoPlayerRoute>(
            enterTransition = {
                slideInHorizontally(tween(240, easing = StandardEasing)) { it } + fadeIn(tween(180))
            },
            popExitTransition = {
                slideOutHorizontally(tween(220, easing = StandardEasing)) { it } + fadeOut(tween(160))
            },
        ) { backStackEntry ->
            val route = backStackEntry.toRoute<VideoPlayerRoute>()
            PlaceholderScreen("Player: ${route.infoHash} #${route.fileIndex}")
        }
        composable<ImageViewerRoute>(
            enterTransition = {
                scaleIn(tween(220, easing = StandardEasing), initialScale = 0.94f) + fadeIn(tween(200))
            },
            popExitTransition = {
                scaleOut(tween(200, easing = StandardEasing), targetScale = 0.94f) + fadeOut(tween(160))
            },
        ) { backStackEntry ->
            val route = backStackEntry.toRoute<ImageViewerRoute>()
            PlaceholderScreen("Viewer: ${route.infoHash} #${route.startIndex}")
        }
    }
}

@Composable
private fun PlaceholderScreen(label: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text = label)
    }
}
