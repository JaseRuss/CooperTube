package com.jaseruss.coopertube.ui

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.jaseruss.coopertube.ui.home.HomeScreen
import com.jaseruss.coopertube.ui.home.HomeViewModel
import com.jaseruss.coopertube.ui.player.PlayerScreen
import com.jaseruss.coopertube.ui.player.PlayerViewModel

@Composable
fun CooperTubeNavigation() {
    val navController = rememberNavController()
    NavHost(navController, startDestination = "home") {
        composable("home") {
            HomeScreen(
                viewModel = viewModel(factory = HomeViewModel.Factory),
                onPlay = { navController.navigate("player/$it") },
                onManage = {},
            )
        }
        composable("player/{videoId}") { entry ->
            val videoId = checkNotNull(entry.arguments?.getString("videoId"))
            PlayerScreen(
                videoId = videoId,
                viewModel = viewModel(factory = PlayerViewModel.factory(videoId)),
                // Replaces this video, so Back always leads home
                onPlay = { navController.navigate("player/$it") { popUpTo("home") } },
                onBack = { navController.popBackStack("home", inclusive = false) },
            )
        }
    }
}
