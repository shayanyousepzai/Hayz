package com.projectx.pa

import com.projectx.pa.ui.theme.savedAppearance
import com.projectx.pa.ui.theme.useAppearance
import android.animation.ValueAnimator
import android.graphics.Color
import android.content.Intent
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
import com.projectx.pa.heard.MessagesViewModel
import com.projectx.pa.lists.ListsViewModel
import com.projectx.pa.notes.NotesViewModel
import com.projectx.pa.reminders.RemindersViewModel
import com.projectx.pa.ui.PaApp
import com.projectx.pa.ui.theme.PaTheme
import com.projectx.pa.voice.VoiceViewModel
import com.projectx.pa.wake.EXTRA_WAKE
import com.projectx.pa.wake.WakeGate
import com.projectx.pa.wake.WakeService
import com.projectx.pa.wake.startWakeListener

class MainActivity : ComponentActivity() {
    private val link: ConnectionViewModel by viewModels()
    private val chat: ChatViewModel by viewModels()
    private val voice: VoiceViewModel by viewModels()
    private val notes: NotesViewModel by viewModels()
    private val reminders: RemindersViewModel by viewModels()
    private val memory: MemoryViewModel by viewModels()
    private val lists: ListsViewModel by viewModels()
    private val messages: MessagesViewModel by viewModels()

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
                    lists = lists,
                    messages = messages,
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
        WakeGate.appVisible = true
        // Hands-free may only start its microphone while Hayz is open (D-040).
        startWakeListener(this)
        answerWake(intent)
        inView = true
        chat.inView = true
        voice.comeBack()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        answerWake(intent)
    }

    /** Opened from the "Hey Z" notification: the microphone opens at once. */
    private fun answerWake(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_WAKE, false) != true) return
        intent.removeExtra(EXTRA_WAKE)
        WakeService.clearHeard(this)
        WakeGate.wake()
    }

    override fun onStop() {
        WakeGate.appVisible = false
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
