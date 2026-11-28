package com.projectx.pa.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.projectx.pa.health.HealthState
import com.projectx.pa.ui.chat.ChatScreen
import com.projectx.pa.ui.history.HistoryScreen
import com.projectx.pa.ui.home.HomeScreen
import com.projectx.pa.ui.navigation.BackStack
import com.projectx.pa.ui.navigation.Screen
import com.projectx.pa.ui.settings.SettingsScreen

private val BackStackSaver = listSaver<BackStack, String>(
    save = { it.save() },
    restore = { BackStack.restore(it) },
)

/** The whole app: which screen is showing, and how they connect. */
@Composable
fun PaApp(connection: HealthState, onCheckConnection: () -> Unit) {
    var backStack by rememberSaveable(stateSaver = BackStackSaver) { mutableStateOf(BackStack()) }
    // What is typed but not sent. Home and Chat share it, so nothing typed gets lost between them.
    var draft by rememberSaveable { mutableStateOf("") }

    val back = { backStack = backStack.back() }
    // On Home the phone's back gesture leaves the app, as usual.
    BackHandler(enabled = backStack.canGoBack, onBack = back)

    when (backStack.current) {
        Screen.HOME -> HomeScreen(
            connection = connection,
            draft = draft,
            onDraftChange = { draft = it },
            onSend = { backStack = backStack.open(Screen.CHAT) },
            onHistory = { backStack = backStack.open(Screen.HISTORY) },
            onSettings = { backStack = backStack.open(Screen.SETTINGS) },
        )
        Screen.CHAT -> ChatScreen(draft = draft, onDraftChange = { draft = it }, onBack = back)
        Screen.HISTORY -> HistoryScreen(onBack = back)
        Screen.SETTINGS -> SettingsScreen(connection, onCheckConnection, onBack = back)
    }
}
