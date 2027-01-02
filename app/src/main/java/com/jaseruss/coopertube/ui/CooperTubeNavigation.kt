package com.jaseruss.coopertube.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.LocalActivity
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.jaseruss.coopertube.CooperTubeApp
import com.jaseruss.coopertube.data.local.AppSettings
import com.jaseruss.coopertube.data.update.UpdateState
import com.jaseruss.coopertube.ui.home.HomeScreen
import com.jaseruss.coopertube.ui.home.HomeViewModel
import com.jaseruss.coopertube.ui.kid.KidTheme
import com.jaseruss.coopertube.ui.kid.KidThemed
import com.jaseruss.coopertube.ui.manage.ManageScreen
import com.jaseruss.coopertube.ui.manage.ManageViewModel
import com.jaseruss.coopertube.ui.player.FullscreenMode
import com.jaseruss.coopertube.ui.player.PlayerScreen
import com.jaseruss.coopertube.ui.player.PlayerViewModel
import com.jaseruss.coopertube.ui.setup.PinDialog
import com.jaseruss.coopertube.ui.setup.SetupScreen
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
fun CooperTubeNavigation() {
    val container = (LocalContext.current.applicationContext as CooperTubeApp).container
    val pinGate = container.pinGate
    val savedSettings by produceState<AppSettings?>(null) { value = container.settings.settings.first() }
    // Nothing is shown until the settings have been read, so the wrong theme never flashes past
    val firstSettings = savedSettings ?: return
    val settings by container.settings.settings.collectAsStateWithLifecycle(firstSettings)
    val theme = KidTheme.named(settings.theme)
    val scope = rememberCoroutineScope()
    val navController = rememberNavController()
    // Kept here and not with the video, so that it stays on when the next one starts
    var isFullscreen by rememberSaveable { mutableStateOf(false) }
    if (isFullscreen) FullscreenMode()

    val route = navController.currentBackStackEntryAsState().value?.destination?.route
    val isKidPage = route == "home" || route?.startsWith("player/") == true
    SystemBarIcons(isDarkPage = if (isKidPage) theme.isDark else isSystemInDarkTheme())

    NavHost(navController, startDestination = if (firstSettings.isSetupComplete) "home" else "setup") {
        composable("setup") {
            SetupScreen(pinGate, onDone = {
                navController.navigate("home") { popUpTo("setup") { inclusive = true } }
            })
        }
        composable("home") {
            LaunchedEffect(Unit) { isFullscreen = false }
            var isAskingPin by remember { mutableStateOf(false) }
            val update by container.updater.state.collectAsStateWithLifecycle()
            KidThemed(theme) {
                HomeScreen(
                    viewModel = viewModel(factory = HomeViewModel.Factory),
                    isUpdateWaiting = (update as? UpdateState.Ready)?.needsAdult == true,
                    onPlay = { videoId, fromFavourites ->
                        navController.navigate("player/$videoId?favourites=$fromFavourites")
                    },
                    onPickTheme = { picked -> scope.launch { container.settings.setTheme(picked.name) } },
                    onManage = { isAskingPin = true },
                )
            }
            if (isAskingPin) {
                PinDialog(
                    pinGate = pinGate,
                    onUnlocked = {
                        isAskingPin = false
                        navController.navigate("manage")
                    },
                    onDismiss = { isAskingPin = false },
                )
            }
        }
        composable("manage") {
            fun leave() {
                pinGate.lock()
                navController.popBackStack("home", inclusive = false)
            }
            // Android can bring this page back after closing the app, and then it has to be locked
            var isUnlocked by remember { mutableStateOf(pinGate.isUnlocked) }
            LifecycleStartEffect(Unit) {
                pinGate.onAppReturned()
                isUnlocked = pinGate.isUnlocked
                onStopOrDispose { pinGate.onAppLeft() }
            }
            if (isUnlocked) {
                ManageScreen(viewModel(factory = ManageViewModel.Factory), onBack = ::leave)
            } else {
                LaunchedEffect(Unit) { leave() }
            }
        }
        composable(
            "player/{videoId}?favourites={favourites}",
            arguments = listOf(navArgument("favourites") { type = NavType.BoolType }),
        ) { entry ->
            val arguments = checkNotNull(entry.arguments)
            val videoId = checkNotNull(arguments.getString("videoId"))
            val fromFavourites = arguments.getBoolean("favourites")
            KidThemed(theme) {
                PlayerScreen(
                    videoId = videoId,
                    viewModel = viewModel(factory = PlayerViewModel.factory(videoId, fromFavourites)),
                    isFullscreen = isFullscreen,
                    onFullscreenChange = { isFullscreen = it },
                    // Replaces this video, so Back always leads home
                    onPlay = { navController.navigate("player/$it?favourites=$fromFavourites") { popUpTo("home") } },
                    onBack = { navController.popBackStack("home", inclusive = false) },
                )
            }
        }
    }
}

/** A theme can be dark while the device is light, and then Android's own choice for the clock can't be read. */
@Composable
private fun SystemBarIcons(isDarkPage: Boolean) {
    val window = LocalActivity.current?.window ?: return
    SideEffect {
        WindowCompat.getInsetsController(window, window.decorView).run {
            isAppearanceLightStatusBars = !isDarkPage
            isAppearanceLightNavigationBars = !isDarkPage
        }
    }
}
