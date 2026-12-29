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
}
