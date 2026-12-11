package com.projectx.pa

import com.projectx.pa.ui.theme.savedAppearance
import com.projectx.pa.ui.theme.useAppearance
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
import com.projectx.pa.chat.ChatViewModel
import com.projectx.pa.connection.ConnectionViewModel
import com.projectx.pa.memory.MemoryViewModel
import com.projectx.pa.notes.NotesViewModel
import com.projectx.pa.reminders.RemindersViewModel
import com.projectx.pa.ui.PaApp
import com.projectx.pa.ui.theme.PaTheme
import com.projectx.pa.voice.VoiceViewModel

class MainActivity : ComponentActivity() {
    private val link: ConnectionViewModel by viewModels()
    private val chat: ChatViewModel by viewModels()
    private val voice: VoiceViewModel by viewModels()
    private val notes: NotesViewModel by viewModels()
    private val reminders: RemindersViewModel by viewModels()
    private val memory: MemoryViewModel by viewModels()

    private var inView by mutableStateOf(false)
    private var animationsOn by mutableStateOf(true)
    private var timesOpened by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        useAppearance(this, savedAppearance(this))
        // The clock and battery icons follow the app's light or dark appearance, like the screens.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        setContent {
            PaTheme {
                PaApp(
                    link = link,
                    chat = chat,
                    voice = voice,
                    notes = notes,
                    reminders = reminders,
                    memory = memory,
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
        chat.inView = true
        voice.comeBack()
    }

    override fun onStop() {
        inView = false
        chat.inView = false
        // Hidden, the app neither listens nor talks. Turning the phone is not hiding it.
        if (!isChangingConfigurations) voice.leave()
        super.onStop()
    }

    // The connection is checked when the app is opened or returned to, not constantly.
    override fun onResume() {
        super.onResume()
        link.check()
        // The phone's "remove animations" setting may have changed while we were away.
        animationsOn = ValueAnimator.areAnimatorsEnabled()
        timesOpened++
    }
}
