package com.projectx.pa

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.projectx.pa.health.HealthViewModel
import com.projectx.pa.ui.PaApp
import com.projectx.pa.ui.theme.PaTheme

class MainActivity : ComponentActivity() {
    private val health: HealthViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The screen is always dark for now, so the phone's clock and battery icons stay light.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            PaTheme {
                PaApp(connection = health.state, onCheckConnection = health::check)
            }
        }
    }

    // The connection is checked when the app is opened or returned to, not constantly.
    override fun onResume() {
        super.onResume()
        health.check()
    }
}
