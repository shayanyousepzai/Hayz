package com.projectx.pa.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import com.projectx.pa.health.HealthState
import com.projectx.pa.ui.cat.REST_AFTER_MS
import com.projectx.pa.ui.cat.catMood
import com.projectx.pa.ui.chat.ChatScreen
import com.projectx.pa.ui.history.HistoryScreen
import com.projectx.pa.ui.home.HomeScreen
import com.projectx.pa.ui.navigation.BackStack
import com.projectx.pa.ui.navigation.Screen
import com.projectx.pa.ui.settings.SettingsScreen
import kotlinx.coroutines.delay

private val BackStackSaver = listSaver<BackStack, String>(
    save = { it.save() },
    restore = { BackStack.restore(it) },
)

/**
 * The whole app: which screen is showing, how they connect, and the cat's mood.
 *
 * @param inView false while the app is hidden, so the cat stops moving.
 * @param animationsOn the phone's setting; when false the cat stands still.
 * @param timesOpened goes up each time the app is returned to, which wakes the cat.
 */
@Composable
fun PaApp(
    connection: HealthState,
    onCheckConnection: () -> Unit,
    inView: Boolean,
    animationsOn: Boolean,
    timesOpened: Int,
) {
    var backStack by rememberSaveable(stateSaver = BackStackSaver) { mutableStateOf(BackStack()) }
    // What is typed but not sent. Home and Chat share it, so nothing typed gets lost between them.
    var draft by rememberSaveable { mutableStateOf("") }

    var touches by remember { mutableIntStateOf(0) }
    var resting by remember { mutableStateOf(false) }
    // A touch, typing, changing screen or coming back to the app wakes the cat and restarts the wait.
    LaunchedEffect(touches, draft, backStack, timesOpened) {
        resting = false
        delay(REST_AFTER_MS)
        resting = true
    }
    val mood = catMood(connection, resting)
    val catMoves = inView && animationsOn

    val back = { backStack = backStack.back() }
    // On Home the phone's back gesture leaves the app, as usual.
    BackHandler(enabled = backStack.canGoBack, onBack = back)

    Box(Modifier.fillMaxSize().onAnyTouch { touches++ }) {
        when (backStack.current) {
            Screen.HOME -> HomeScreen(
                connection = connection,
                mood = mood,
                catMoves = catMoves,
                draft = draft,
                onDraftChange = { draft = it },
                onSend = { backStack = backStack.open(Screen.CHAT) },
                onHistory = { backStack = backStack.open(Screen.HISTORY) },
                onSettings = { backStack = backStack.open(Screen.SETTINGS) },
            )
            Screen.CHAT -> ChatScreen(mood, catMoves, draft = draft, onDraftChange = { draft = it }, onBack = back)
            Screen.HISTORY -> HistoryScreen(mood, catMoves, onBack = back)
            Screen.SETTINGS -> SettingsScreen(connection, onCheckConnection, onBack = back)
        }
    }
}

/** Notices every touch without taking it away from the buttons underneath. */
private fun Modifier.onAnyTouch(action: () -> Unit) = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            if (awaitPointerEvent(PointerEventPass.Initial).type == PointerEventType.Press) action()
        }
    }
}
