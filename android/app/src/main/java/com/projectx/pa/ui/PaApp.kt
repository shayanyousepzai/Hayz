package com.projectx.pa.ui

import android.app.Activity
import com.projectx.pa.ui.tools.ToolsScreen
import com.projectx.pa.ui.common.BottomBar
import com.projectx.pa.ui.common.BottomBarSpace
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import com.projectx.pa.ui.voice.ListeningScreen
import android.Manifest
import android.app.KeyguardManager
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
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.platform.LocalResources
import com.projectx.pa.R
import com.projectx.pa.wake.WakeGate
import com.projectx.pa.wake.handsFreeOn
import com.projectx.pa.wake.setHandsFree
import com.projectx.pa.actions.Ask
import com.projectx.pa.actions.PhoneAction
import com.projectx.pa.actions.askFor
import com.projectx.pa.actions.firstToAsk
import com.projectx.pa.actions.phoneActionOf
import com.projectx.pa.chat.ChatFailure
import com.projectx.pa.chat.ChatViewModel
import com.projectx.pa.chat.asksToRemember
import com.projectx.pa.connection.ConnectionViewModel
import com.projectx.pa.connection.SetupProgress
import com.projectx.pa.health.HealthState
import com.projectx.pa.commands.LocalScreen
import com.projectx.pa.chat.LocalOffer
import com.projectx.pa.memory.MemoryViewModel
import com.projectx.pa.chat.PHOTO_PREFIX
import com.projectx.pa.heard.HeardListener
import com.projectx.pa.heard.MessagesViewModel
import com.projectx.pa.lists.ListsViewModel
import com.projectx.pa.photo.cameraTarget
import com.projectx.pa.photo.forgetCameraPhotos
import com.projectx.pa.photo.preparePhoto
import com.projectx.pa.ui.heard.MessagesScreen
import com.projectx.pa.ui.lists.ListsScreen
import com.projectx.pa.ui.photo.PhotoAsk
import com.projectx.pa.ui.photo.PhotoStep
import android.content.ComponentName
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.projectx.pa.notes.NotesViewModel
import com.projectx.pa.reminders.RemindersViewModel
import com.projectx.pa.reminders.notificationsAllowed
import com.projectx.pa.ui.chat.OfferUi
import com.projectx.pa.ui.memory.MemoryScreen
import com.projectx.pa.ui.reminders.RemindersScreen
import com.projectx.pa.ui.cat.REST_AFTER_MS
import com.projectx.pa.ui.cat.catMood
import com.projectx.pa.ui.chat.AiNoticeDialog
import com.projectx.pa.ui.chat.CardActions
import com.projectx.pa.ui.chat.ChatScreen
import com.projectx.pa.ui.chat.spokenText
import com.projectx.pa.ui.common.SignalScreen
import com.projectx.pa.ui.history.HistoryScreen
import com.projectx.pa.ui.home.HomeScreen
import com.projectx.pa.ui.navigation.BackStack
import com.projectx.pa.ui.navigation.Screen
import com.projectx.pa.ui.notes.NotesScreen
import com.projectx.pa.ui.settings.ConnectionActions
import com.projectx.pa.ui.settings.SettingsScreen
import com.projectx.pa.ui.setup.SetupScreen
import com.projectx.pa.ui.signin.SignInActions
import com.projectx.pa.ui.signin.SignInScreen
import com.projectx.pa.auth.FirebaseSignIn
import com.projectx.pa.ui.voice.VoiceUi
import com.projectx.pa.voice.SpokenAnswer
import com.projectx.pa.voice.Verdict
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
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PaApp(
    link: ConnectionViewModel,
    chat: ChatViewModel,
    voice: VoiceViewModel,
    notes: NotesViewModel,
    reminders: RemindersViewModel,
    memory: MemoryViewModel,
    lists: ListsViewModel,
    messages: MessagesViewModel,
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
        val sent = chat.send(draft) { reply -> if (aloud) voice.toRead = reply }
        if (sent) {
            draft = ""
            spoken = null
        }
    }
    // Nothing goes to the AI before the user has read what happens to it.
    val sendDraft = {
        // A message that stays on the phone, or a command the phone handles itself, needs no notice.
        if (noticeSeen || asksToRemember(draft) || chat.handledOnPhone(draft)) {
            sendNow()
        } else if (draft.isNotBlank()) {
            waitingForNotice = THE_DRAFT
        }
    }
    val retry = { id: Long -> if (noticeSeen) chat.retry(id) else waitingForNotice = id }

    val openSettings = { backStack = backStack.open(Screen.SETTINGS) }
    val openPairing = {
        link.startSetup()
        backStack = backStack.open(Screen.SETUP)
    }
    // Signing in with Google or email comes first; the pairing code is one tap away (D-066).
    val openSetup = {
        if (FirebaseSignIn.configured) {
            link.startSignIn()
            backStack = backStack.open(Screen.SIGN_IN)
        } else {
            openPairing()
        }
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
    // The first reminders ask to show notifications; without them a reminder goes unseen (F-07).
    val askForNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        reminders.checkPermissions()
    }
    // Android stops showing its question once it has been refused, so after one ask the button on
    // the Reminders screen opens the phone's settings instead.
    var askedNotifications by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(chat.remindersMade) {
        if (chat.remindersMade > 0 && !askedNotifications && !notificationsAllowed(context)) {
            askedNotifications = true
            askForNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    // Coming back from the phone's settings may have changed what reminders are allowed.
    LaunchedEffect(timesOpened) { reminders.checkPermissions() }
    val askForMicrophone = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) voice.listen(language) else voice.refused()
    }
    // "Hey Z" was heard (D-057): the microphone opens as if the button had been tapped.
    val wakes by WakeGate.wanted.collectAsState()
    LaunchedEffect(wakes) {
        if (!voice.takeWake(wakes)) return@LaunchedEffect
        val allowed = context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (allowed && !voice.state.listening) voice.listen(language)
    }

    // Hands-free needs the microphone, and its notification is how you can always see it is on.
    var handsFree by remember { mutableStateOf(handsFreeOn(context)) }
    val turnOnHandsFree = {
        setHandsFree(context, true)
        handsFree = true
    }
    val askNoticeForHandsFree = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        turnOnHandsFree()
    }
    val askMicForHandsFree = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        when {
            !allowed -> voice.refused()
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED ->
                turnOnHandsFree()
            else -> askNoticeForHandsFree.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    val onHandsFreeChange = { on: Boolean ->
        if (!on) {
            setHandsFree(context, false)
            handsFree = false
        } else {
            askMicForHandsFree.launch(Manifest.permission.RECORD_AUDIO)
        }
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

    // A call, text or contact search asks for its permission the first time it is needed.
    var allowing by rememberSaveable { mutableStateOf<String?>(null) }
    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        val parts = allowing?.split(":") ?: return@rememberLauncherForActivityResult
        allowing = null
        val messageId = parts[0].toLong()
        val index = parts[1].toInt()
        // Refused, a call or text is still handed to the dialler or messaging app.
        if (parts[2] == "find") chat.find(messageId, index) else chat.answerSuggestion(messageId, index, true)
    }
    val doIt = { messageId: Long, index: Int ->
        val needed = when (chat.state.suggestion(messageId, index)?.tool) {
            "call_contact" -> Manifest.permission.CALL_PHONE
            "send_sms" -> Manifest.permission.SEND_SMS
            else -> null
        }
        if (needed == null || context.checkSelfPermission(needed) == PackageManager.PERMISSION_GRANTED) {
            chat.answerSuggestion(messageId, index, true)
        } else {
            allowing = "$messageId:$index:do"
            askPermission.launch(needed)
        }
    }
    // A tap on a card settles it, so any spoken question about it stops.
    val quiet = {
        voice.cancel()
        voice.stopSpeaking()
    }
    val resources = LocalResources.current

    // The answer to a spoken message is read aloud. If it needs a yes, that is asked aloud (D-034).
    LaunchedEffect(voice.toRead) {
        val reply = voice.toRead ?: return@LaunchedEffect
        val now = System.currentTimeMillis()
        val index = firstToAsk(reply.suggestions, now)
        val suggestion = index?.let { reply.suggestions[it] }
        val action = suggestion?.let { phoneActionOf(it, now) }
        if (index == null || suggestion == null || action == null) {
            voice.answer(reply.text, language)
        } else {
            val lookup = if (action is PhoneAction.ToContact) chat.lookUp(reply.id, index) else null
            val ask = askFor(action, lookup)
            val words = spokenText(ask, suggestion, resources)
            // A yes is only heard with the phone unlocked; otherwise the buttons remain.
            val locked = context.getSystemService(KeyguardManager::class.java).isKeyguardLocked
            if (ask is Ask.Confirm && !locked) {
                voice.confirm(words, language) { voice.verdict = Verdict(reply.id, index, it) }
            } else {
                voice.answer(words, language)
            }
        }
        voice.toRead = null
    }
    LaunchedEffect(voice.verdict) {
        val verdict = voice.verdict ?: return@LaunchedEffect
        voice.verdict = null
        if (verdict.answer == SpokenAnswer.YES) {
            doIt(verdict.messageId, verdict.index)
        } else {
            chat.dismissRest(verdict.messageId)
            voice.answer(resources.getString(R.string.say_cancelled), language)
        }
    }

    // Asking about a photo (D-061): the camera or the photo picker, then a question.
    var photoStep by remember { mutableStateOf<PhotoStep?>(null) }
    var photoQuestion by rememberSaveable { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val photoTaken = { uri: Uri? ->
        if (uri == null) {
            photoStep = PhotoStep.Choose
        } else {
            photoStep = PhotoStep.Reading
            scope.launch {
                val jpeg = preparePhoto(context, uri)
                // The camera's own copy is not kept.
                forgetCameraPhotos(context)
                photoStep = if (jpeg == null) PhotoStep.Unreadable else PhotoStep.Ready(jpeg)
            }
        }
    }
    var cameraUri by remember { mutableStateOf<Uri?>(null) }
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        photoTaken(if (saved) cameraUri else null)
    }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { photoTaken(it) }
    val sendPhotoNow = {
        val ready = photoStep as? PhotoStep.Ready
        if (ready != null) {
            voice.stopSpeaking()
            val question = photoQuestion.ifBlank { resources.getString(R.string.photo_default_question) }
            if (chat.sendPhoto(question, ready.jpeg)) {
                photoStep = null
                photoQuestion = ""
                backStack = backStack.open(Screen.CHAT)
            }
        }
    }

    val back = { backStack = backStack.back() }
    // On Home the phone's back gesture leaves the app, as usual.
    BackHandler(enabled = backStack.canGoBack, onBack = back)

    // Reading the phone's settings takes a moment. Show the empty background until then.
    val info = link.info
    if (info == null) {
        SignalScreen {}
        return
    }

    // A tab starts a fresh trail from Home, so Back always leads there.
    val openTab = { screen: Screen ->
        if (screen == Screen.HISTORY) chat.clearHistoryProblem()
        backStack = BackStack().open(screen)
    }
    // The orb in the middle of the bottom bar: talk, or whatever has to happen first.
    val orb = {
        when {
            !info.setUp -> openSetup()
            !info.aiOn -> openTab(Screen.SETTINGS)
            else -> {
                if (backStack.current != Screen.HOME) backStack = BackStack().open(Screen.CHAT)
                voiceUi.onMic()
            }
        }
    }
    // The bottom bar floats over the pages (drawn once, below), so a thumb can slide along it from
    // page to page. Each page only keeps its foot clear for it (D-064).
    val bottomBar = @Composable { BottomBarSpace() }

    // A photo question needs the AI: set up first, and switched on.
    val askAboutPhoto = {
        when {
            !info.setUp -> openSetup()
            !info.aiOn -> openTab(Screen.SETTINGS)
            else -> {
                photoStep = PhotoStep.Choose
            }
        }
    }

    // A command such as "show my reminders" opens its screen.
    LaunchedEffect(chat.wanted) {
        val wanted = chat.wanted ?: return@LaunchedEffect
        chat.screenOpened()
        if (wanted == LocalScreen.PHOTO) {
            askAboutPhoto()
        } else {
            backStack = backStack.open(
                when (wanted) {
                    LocalScreen.NOTES -> Screen.NOTES
                    LocalScreen.REMINDERS -> Screen.REMINDERS
                    LocalScreen.MEMORY -> Screen.MEMORY
                    LocalScreen.SETTINGS -> Screen.SETTINGS
                    LocalScreen.LISTS -> Screen.LISTS
                    LocalScreen.MESSAGES, LocalScreen.PHOTO -> Screen.MESSAGES
                },
            )
        }
    }

    Box(Modifier.fillMaxSize().onAnyTouch { touches++ }) {
        // While listening, the orb takes the whole screen. A spoken yes keeps the card in view.
        if (voice.state.listening && !voice.state.confirming) {
            ListeningScreen(voiceUi)
        } else AnimatedContent(
            targetState = backStack.current,
            transitionSpec = { pageChange(initialState, targetState) },
            label = "page",
        ) { shown -> when (shown) {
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
                onNotes = { backStack = backStack.open(Screen.NOTES) },
                onTools = { openTab(Screen.TOOLS) },
                onSettings = openSettings,
                voice = voiceUi,
                bottomBar = bottomBar,
            )
            Screen.TOOLS -> ToolsScreen(
                onWords = {
                    if (draft.isBlank()) draft = it
                    backStack = BackStack()
                },
                onNotes = { backStack = backStack.open(Screen.NOTES) },
                onReminders = { backStack = backStack.open(Screen.REMINDERS) },
                onMemory = { backStack = backStack.open(Screen.MEMORY) },
                onLists = { backStack = backStack.open(Screen.LISTS) },
                onPhoto = askAboutPhoto,
                onMessages = { backStack = backStack.open(Screen.MESSAGES) },
                onBack = back,
                bottomBar = bottomBar,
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
                status = link.status,
                onHistory = { openTab(Screen.HISTORY) },
                voice = voiceUi,
                liveSince = chat.startedAt,
                offer = when (val offer = chat.offer) {
                    null -> null
                    is LocalOffer.CanUndo -> OfferUi(offer.messageId, undo = chat::undo)
                    is LocalOffer.CanDelete -> OfferUi(
                        offer.messageId,
                        delete = { chat.answerDelete(yes = true) },
                        keep = { chat.answerDelete(yes = false) },
                    )
                },
                cardActions = { messageId, index ->
                    CardActions(
                        lookup = chat.lookupFor(messageId, index),
                        busy = chat.isBusy(messageId, index),
                        find = { chat.find(messageId, index) },
                        allowContacts = {
                            quiet()
                            allowing = "$messageId:$index:find"
                            askPermission.launch(Manifest.permission.READ_CONTACTS)
                        },
                        choose = {
                            quiet()
                            chat.choose(messageId, index, it)
                        },
                        yes = {
                            quiet()
                            doIt(messageId, index)
                        },
                        no = {
                            quiet()
                            chat.answerSuggestion(messageId, index, false)
                        },
                    )
                },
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
                    bottomBar = bottomBar,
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
            Screen.REMINDERS -> {
                // Read afresh each time, because a reminder may have been made or shown meanwhile.
                LaunchedEffect(Unit) { reminders.refresh() }
                RemindersScreen(
                    state = reminders.state,
                    canNotify = reminders.canNotify,
                    onTime = reminders.onTime,
                    mood = mood,
                    catMoves = catMoves,
                    onAllowNotifications = {
                        if (!askedNotifications) {
                            askedNotifications = true
                            askForNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            openNotificationSettings(context)
                        }
                    },
                    onAllowOnTime = { openExactAlarmSettings(context) },
                    onDelete = reminders::delete,
                    onDeletePast = reminders::deletePast,
                    onBack = back,
                )
            }
            Screen.MEMORY -> {
                LaunchedEffect(Unit) { memory.refresh() }
                MemoryScreen(
                    state = memory.state,
                    mood = mood,
                    catMoves = catMoves,
                    onSave = memory::save,
                    onDelete = memory::delete,
                    onDeleteAll = memory::deleteAll,
                    onBack = back,
                )
            }
            Screen.LISTS -> {
                // Read afresh each time, because an item may have been added from a chat.
                LaunchedEffect(Unit) { lists.refresh() }
                ListsScreen(
                    state = lists.state,
                    onAdd = lists::add,
                    onTick = lists::setDone,
                    onDelete = lists::delete,
                    onClearDone = lists::clearDone,
                    onDeleteList = lists::deleteList,
                    onBack = back,
                )
            }
            Screen.MESSAGES -> {
                // Coming back from the phone's settings may have changed the access.
                LaunchedEffect(timesOpened) { messages.refresh() }
                MessagesScreen(
                    on = messages.on,
                    accessAllowed = messages.accessAllowed,
                    apps = messages.apps,
                    picked = messages.picked,
                    waiting = messages.waiting,
                    onSwitch = messages::switch,
                    onAllowAccess = { openListenerSettings(context) },
                    onPick = messages::pick,
                    onClear = messages::clear,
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
                    link.deleteEverything(
                        chat::eraseChats,
                        notes::eraseNotes,
                        reminders::eraseReminders,
                        // Memories, and with them the other things kept on the phone: lists, the
                        // weather city and the message choices.
                        {
                            val memoriesGone = memory.eraseMemories()
                            val listsGone = lists.eraseLists()
                            chat.eraseExtras()
                            messages.erase()
                            memoriesGone && listsGone
                        },
                    ) { draft = "" }
                },
                actions = ConnectionActions(
                    check = link::check,
                    setUp = openSetup,
                    disconnect = link::disconnect,
                    saveAddress = link::changeAddress,
                    addressEdited = link::addressEdited,
                ),
                language = language,
                onLanguage = voiceUi.onLanguage,
                handsFree = handsFree,
                onHandsFreeChange = onHandsFreeChange,
                bottomBar = bottomBar,
            )
            Screen.SIGN_IN -> SignInScreen(
                state = link.signIn,
                available = FirebaseSignIn.configured,
                actions = SignInActions(
                    google = { (context as? Activity)?.let(link::signInWithGoogle) },
                    email = link::signInWithEmail,
                    create = link::createAccount,
                    reset = link::resetPassword,
                    checkVerified = link::checkVerified,
                    sendAgain = link::sendVerificationAgain,
                    usePairingCode = openPairing,
                ),
                onClose = back,
            )
            Screen.SETUP -> SetupScreen(
                progress = link.setupProgress,
                setUp = info.setUp,
                notice = link.notice,
                catMoves = catMoves,
                onConnect = link::setUp,
                onClose = back,
            )
        } }
        val keyboardOpen = WindowInsets.isImeVisible
        val listening = voice.state.listening && !voice.state.confirming
        if (backStack.current in TAB_PAGES && !listening && !keyboardOpen) {
            BottomBar(
                current = backStack.current,
                onOpen = openTab,
                onOrb = orb,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                    .padding(start = 16.dp, end = 16.dp, bottom = 6.dp),
            )
        }
    }

    photoStep?.let { step ->
        PhotoAsk(
            step = step,
            question = photoQuestion,
            onQuestionChange = { photoQuestion = it },
            onTake = {
                val (_, uri) = cameraTarget(context)
                cameraUri = uri
                try {
                    takePhoto.launch(uri)
                } catch (_: ActivityNotFoundException) {
                    photoStep = PhotoStep.Unreadable
                }
            },
            onChoose = {
                pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onAsk = {
                if (noticeSeen) {
                    sendPhotoNow()
                } else {
                    waitingForNotice = THE_PHOTO
                }
            },
            onCancel = {
                photoStep = null
                photoQuestion = ""
                forgetCameraPhotos(context)
            },
        )
    }

    waitingForNotice?.let { waiting ->
        AiNoticeDialog(
            onAccept = {
                waitingForNotice = null
                link.acceptAiNotice()
                when (waiting) {
                    THE_DRAFT -> sendNow()
                    THE_PHOTO -> sendPhotoNow()
                    else -> chat.retry(waiting)
                }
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

/** Opens the phone's notification settings for this app. */
private fun openNotificationSettings(context: Context) {
    val page = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    try {
        context.startActivity(page)
    } catch (_: ActivityNotFoundException) {
        openAppSettings(context)
    }
}

/** Opens the phone's page where reminders can be allowed to go off on the minute (§4.3). */
private fun openExactAlarmSettings(context: Context) {
    val page = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.fromParts("package", context.packageName, null))
    try {
        context.startActivity(page)
    } catch (_: ActivityNotFoundException) {
        openAppSettings(context)
    }
}

/** Stands for "send what is typed" among the message numbers, which start at 1. */
private const val THE_DRAFT = 0L

/** Stands for "ask about the photo" among the message numbers. */
private const val THE_PHOTO = -1L

/** Opens the phone's page where Hayz can be allowed to see notifications (D-062). */
private fun openListenerSettings(context: Context) {
    val page = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
        .putExtra(
            Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
            ComponentName(context, HeardListener::class.java).flattenToString(),
        )
    try {
        context.startActivity(page)
    } catch (_: ActivityNotFoundException) {
        try {
            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        } catch (_: ActivityNotFoundException) {
            openAppSettings(context)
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

/** The pages the bottom bar moves between, in the bar's order. */
private val TAB_PAGES = listOf(Screen.HOME, Screen.HISTORY, Screen.TOOLS, Screen.SETTINGS)

/**
 * How one page gives way to the next (D-064): between bottom-bar pages the new page slides in from the
 * side of its tab, so sliding a thumb along the bar feels like moving along a row; anything else fades.
 */
private fun pageChange(from: Screen, to: Screen): ContentTransform {
    val a = TAB_PAGES.indexOf(from)
    val b = TAB_PAGES.indexOf(to)
    return if (a >= 0 && b >= 0 && a != b) {
        val way = if (b > a) 1 else -1
        (slideInHorizontally(tween(260)) { it * way / 4 } + fadeIn(tween(220))) togetherWith
            (slideOutHorizontally(tween(260)) { -it * way / 4 } + fadeOut(tween(160)))
    } else {
        fadeIn(tween(200)) togetherWith fadeOut(tween(140))
    }
}
