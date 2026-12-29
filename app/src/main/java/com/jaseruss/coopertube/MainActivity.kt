package com.jaseruss.coopertube

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.jaseruss.coopertube.ui.home.HomeScreen
import com.jaseruss.coopertube.ui.home.HomeViewModel
import com.jaseruss.coopertube.ui.theme.CooperTubeTheme

class MainActivity : ComponentActivity() {
    private val homeViewModel: HomeViewModel by viewModels { HomeViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CooperTubeTheme {
                HomeScreen(homeViewModel)
            }
        }
    }
}
