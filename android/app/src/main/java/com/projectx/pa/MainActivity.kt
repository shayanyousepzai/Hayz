package com.projectx.pa

import android.animation.ValueAnimator
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.projectx.pa.health.HealthViewModel
import com.projectx.pa.ui.PaApp
import com.projectx.pa.ui.theme.PaTheme

class MainActivity : ComponentActivity() {
    private val health: HealthViewModel by viewModels()

    private var inView by mutableStateOf(false)
    private var animationsOn by mutableStateOf(true)
    private var timesOpened by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The screen is always dark for now, so the phone's clock and battery icons stay light.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            PaTheme {
                PaApp(
                    connection = health.state,
                    onCheckConnection = health::check,
                    inView = inView,
                    animationsOn = animationsOn,
                    timesOpened = timesOpened,
                )
            }
        }
    }

    // The cat only moves while the app can be seen.
    override fun onStart() {
        super.onStart()
        inView = true
    }

    override fun onStop() {
        inView = false
        super.onStop()
    }

    // The connection is checked when the app is opened or returned to, not constantly.
    override fun onResume() {
        super.onResume()
        health.check()
        // The phone's "remove animations" setting may have changed while we were away.
        animationsOn = ValueAnimator.areAnimatorsEnabled()
        timesOpened++
    }
}
