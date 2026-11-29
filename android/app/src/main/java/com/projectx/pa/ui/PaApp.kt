package com.projectx.pa.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.platform.LocalContext
import com.projectx.pa.chat.ChatFailure
import com.projectx.pa.chat.ChatViewModel
import com.projectx.pa.chat.asksToRemember
import com.projectx.pa.connection.ConnectionViewModel
import com.projectx.pa.connection.SetupProgress
import com.projectx.pa.health.HealthState
import com.projectx.pa.notes.NotesViewModel
import com.projectx.pa.ui.cat.REST_AFTER_MS
import com.projectx.pa.ui.cat.catMood
import com.projectx.pa.ui.chat.AiNoticeDialog
import com.projectx.pa.ui.chat.ChatScreen
import com.projectx.pa.ui.common.SignalScreen
import com.projectx.pa.ui.history.HistoryScreen
import com.projectx.pa.ui.home.HomeScreen
import com.projectx.pa.ui.navigation.BackStack
import com.projectx.pa.ui.navigation.Screen
import com.projectx.pa.ui.notes.NotesScreen
import com.projectx.pa.ui.settings.ConnectionActions
import com.projectx.pa.ui.settings.SettingsScreen
import com.projectx.pa.ui.setup.SetupScreen
import com.projectx.pa.ui.voice.VoiceUi
import com.projectx.pa.voice.VoiceLanguage
import com.projectx.pa.voice.VoiceViewModel
import com.projectx.pa.voice.takeSpoken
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
    link: ConnectionViewModel,
    chat: ChatViewModel,
    voice: VoiceViewModel,
    notes: NotesViewModel,
    inView: Boolean,
    animationsOn: Boolean,
    timesOpened: Int,
) {
    var backStack by rememberSaveable(stateSaver = BackStackSaver) { mutableStateOf(BackStack()) }
    // What is typed but not sent. Home and Chat share it, so nothing typed gets lost between them.
    var draft by rememberSaveable { mutableStateOf("") }

    var touches by remember { mutableIntStateOf(0) }
    var resting by remember { mutableStateOf(false) }
    // A touch, typing, changing screen, a reply or coming back to the app wakes the cat.
    LaunchedEffect(touches, draft, backStack, timesOpened, chat.state, voice.state) {
        resting = false
        delay(REST_AFTER_MS)
        resting = true
    }
    val mood = catMood(
        link.health,
        resting,
        thinking = chat.state.waitingFor != null,
        // "Setup needed" is out of date once the phone has been set up again, and "AI is off" once
        // it is on again.
        failure = chat.state.latestFailure.takeUnless {
            (it == ChatFailure.NotSetUp && link.info?.setUp == true) ||
                (it == ChatFailure.AiOff && link.info?.aiOn == true)
        },
        aiOff = link.info?.aiOn == false,
        listening = voice.state.listening,
        speaking = voice.state.speaking,
    )
    val catMoves = inView && animationsOn

    // After a message that got no reply, ask again whether the server is there and still knows us.
    LaunchedEffect(chat.failures) {
        if (chat.failures > 0) link.checkAgain()
    }
    // What waits for the AI notice to be accepted: the draft, a message to send again, or nothing.
    var waitingForNotice by rememberSaveable { mutableStateOf<Long?>(null) }
    val noticeSeen = link.info?.aiNoticeSeen == true
    val language = link.info?.voiceLanguage ?: VoiceLanguage.ENGLISH
    // Words that came from the microphone, so that their answer is read aloud.
    var spoken by rememberSaveable { mutableStateOf<String?>(null) }
    // Sends what is typed; it stays in the box if it cannot be sent yet.
    val sendNow = {
        voice.stopSpeaking()
        val aloud = draft == spoken && link.info?.readAloud == true
        val answerIn = language
        val sent = chat.send(draft) { reply -> if (aloud) voice.answer(reply, answerIn) }
        if (sent) {
            draft = ""
            spoken = null
        }
    }
    // Nothing goes to the AI before the user has read what happens to it.
    val sendDraft = {
        // A message that stays on the phone needs no notice.
        if (noticeSeen || asksToRemember(draft)) {
            sendNow()
        } else if (draft.isNotBlank()) {
            waitingForNotice = THE_DRAFT
        }
    }
    val retry = { id: Long -> if (noticeSeen) chat.retry(id) else waitingForNotice = id }

    val openSettings = { backStack = backStack.open(Screen.SETTINGS) }
    val openSetup = {
        link.startSetup()
        backStack = backStack.open(Screen.SETUP)
    }
    // Setup opens by itself the first time, and after the server address changes.
    LaunchedEffect(link.setupWanted) {
        if (link.setupWanted) {
            openSetup()
            link.setupOpened()
        }
    }
    // A message about disconnecting has been read once the user is back on Home.
    LaunchedEffect(backStack) {
        if (backStack.current == Screen.HOME) link.clearNotice()
    }

    // Words just heard go into the message box, and are sent if nothing else was being typed.
    LaunchedEffect(voice.heard) {
        val words = voice.heard ?: return@LaunchedEffect
        voice.taken()
        val next = takeSpoken(draft, words)
        draft = next.draft
        if (next.send) {
            spoken = next.draft
            sendDraft()
            backStack = backStack.open(Screen.CHAT)
        }
    }
    // The microphone closes on leaving Home and Chat, and an old voice problem is forgotten.
    LaunchedEffect(backStack.current) {
        if (backStack.current != Screen.HOME && backStack.current != Screen.CHAT) voice.cancel()
        voice.clearProblem()
    }
    val context = LocalContext.current
    val askForMicrophone = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) voice.listen(language) else voice.refused()
    }
    val voiceUi = VoiceUi(
        state = voice.state,
        language = language,
        onMic = {
            val allowed = context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
            when {
                voice.state.listening -> voice.cancel()
                allowed -> voice.listen(language)
                else -> askForMicrophone.launch(Manifest.permission.RECORD_AUDIO)
            }
        },
        onStopSpeaking = voice::stopSpeaking,
        onLanguage = {
            voice.clearProblem()
            link.setVoiceLanguage(it)
        },
        onPhoneSettings = { openAppSettings(context) },
    )

    val back = { backStack = backStack.back() }
    // On Home the phone's back gesture leaves the app, as usual.
    BackHandler(enabled = backStack.canGoBack, onBack = back)

    // Reading the phone's settings takes a moment. Show the empty background until then.
    val info = link.info
    if (info == null) {
        SignalScreen {}
        return
    }

    Box(Modifier.fillMaxSize().onAnyTouch { touches++ }) {
        when (backStack.current) {
            Screen.HOME -> HomeScreen(
                status = link.status,
                mood = mood,
                catMoves = catMoves,
                draft = draft,
                canSend = chat.state.waitingFor == null,
                onDraftChange = { draft = it },
                onSend = {
                    sendDraft()
                    backStack = backStack.open(Screen.CHAT)
                },
                onSetUp = openSetup,
                onHistory = {
                    chat.clearHistoryProblem()
                    backStack = backStack.open(Screen.HISTORY)
                },
                onNotes = { backStack = backStack.open(Screen.NOTES) },
                onSettings = openSettings,
                voice = voiceUi,
            )
            Screen.CHAT -> ChatScreen(
                chat = chat.state,
                setUp = info.setUp,
                aiOn = info.aiOn,
                mood = mood,
                catMoves = catMoves,
                draft = draft,
                onDraftChange = { draft = it },
                onSend = sendDraft,
                onRetry = retry,
                onNewChat = {
                    voice.stopSpeaking()
                    chat.newChat()
                },
                onSetUp = openSetup,
                onSettings = openSettings,
                onBack = back,
                voice = voiceUi,
                liveSince = chat.startedAt,
                onSuggestion = chat::answerSuggestion,
            )
            Screen.HISTORY -> {
                // Read when History opens, and again if a reply arrives while it is showing.
                LaunchedEffect(chat.state) { chat.refreshHistory() }
                HistoryScreen(
                    chats = chat.history,
                    currentId = chat.state.conversationId,
                    waiting = chat.state.waitingFor != null,
                    problem = chat.historyProblem,
                    mood = mood,
                    catMoves = catMoves,
                    onOpen = { id ->
                        voice.stopSpeaking()
                        chat.open(id) { backStack = backStack.open(Screen.CHAT) }
                    },
                    onDelete = { id ->
                        voice.stopSpeaking()
                        chat.delete(id)
                    },
                    onDeleteAll = {
                        voice.stopSpeaking()
                        chat.deleteAll()
                    },
                    onBack = back,
                )
            }
            Screen.NOTES -> {
                // Read afresh each time, because a note may have been added from a chat.
                LaunchedEffect(Unit) { notes.refresh() }
                NotesScreen(
                    state = notes.state,
                    mood = mood,
                    catMoves = catMoves,
                    onSave = notes::save,
                    onDelete = notes::delete,
                    onDeleteAll = notes::deleteAll,
                    onBack = back,
                )
            }
            Screen.SETTINGS -> SettingsScreen(
                status = link.status,
                setUp = info.setUp,
                aiOn = info.aiOn,
                address = info.address,
                checking = link.health == HealthState.CHECKING,
                // A code on its way to the server must not arrive after everything was deleted.
                working = link.working || link.setupProgress == SetupProgress.CONNECTING,
                notice = link.notice,
                addressRejected = link.addressRejected,
                deleted = link.deleted,
                onAiChange = link::setAi,
                readAloud = info.readAloud,
                onReadAloudChange = {
                    if (!it) voice.stopSpeaking()
                    link.setReadAloud(it)
                },
                onDeleteAll = {
                    voice.stopSpeaking()
                    link.deleteEverything(chat::eraseChats, notes::eraseNotes) { draft = "" }
                },
                actions = ConnectionActions(
                    check = link::check,
                    setUp = openSetup,
                    disconnect = link::disconnect,
                    saveAddress = link::changeAddress,
                    addressEdited = link::addressEdited,
                ),
                onBack = back,
            )
            Screen.SETUP -> SetupScreen(
                progress = link.setupProgress,
                setUp = info.setUp,
                notice = link.notice,
                catMoves = catMoves,
                onConnect = link::setUp,
                onClose = back,
            )
        }
    }

    waitingForNotice?.let { waiting ->
        AiNoticeDialog(
            onAccept = {
                waitingForNotice = null
                link.acceptAiNotice()
                if (waiting == THE_DRAFT) sendNow() else chat.retry(waiting)
            },
            onDismiss = { waitingForNotice = null },
        )
    }
}

/** Opens the phone's page for this app, where the microphone can be allowed. */
private fun openAppSettings(context: Context) {
    val page = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
    try {
        context.startActivity(page)
    } catch (_: ActivityNotFoundException) {
        // A phone without that page: the words on screen still say what to do.
    }
}

/** Stands for "send what is typed" among the message numbers, which start at 1. */
private const val THE_DRAFT = 0L

/** Notices every touch without taking it away from the buttons underneath. */
private fun Modifier.onAnyTouch(action: () -> Unit) = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            if (awaitPointerEvent(PointerEventPass.Initial).type == PointerEventType.Press) action()
        }
    }
}
