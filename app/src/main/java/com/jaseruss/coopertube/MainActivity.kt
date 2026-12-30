package com.jaseruss.coopertube

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.jaseruss.coopertube.ui.CooperTubeNavigation
import com.jaseruss.coopertube.ui.theme.CooperTubeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CooperTubeTheme {
                CooperTubeNavigation()
            }
        }
    }

    private val updater get() = (application as CooperTubeApp).container.updater

    override fun onStart() {
        super.onStart()
        updater.onAppOpened()
    }

    override fun onStop() {
        super.onStop()
        updater.onAppLeft()
    }
}
