// The whole app: which screen is showing, how they connect, and the cat's mood.
// Mirrors android/.../ui/PaApp.kt and the four view models.

import SwiftUI
import Observation
import UIKit

/// Which line of the Profile screen is open.
enum ProfileLine { case appearance, voice, privacy, connection }

enum HistoryProblem { case unreadable, notOpened, notDeleted }

/// What waits for the AI notice to be accepted: the draft, a message to send again, or a photo question.
enum NoticeWaiting: Equatable { case draft, message(Int), photo(question: String, jpeg: Data) }

/// What the newest answer from the phone offers: Undo for something just saved, or Delete and Keep
/// for "delete …" (docs/04-ANDROID-PERMISSIONS.md §3).
enum LocalOffer: Equatable {
    case canUndo(messageId: Int, Undo)
    case canDelete(messageId: Int, [FoundItem])

    var messageId: Int {
        switch self {
        case let .canUndo(id, _), let .canDelete(id, _): return id
        }
    }
}

/// Starts a message that was sent with a photo, so the chat and the AI both see that there was one.
let photoPrefix = "Photo:"

/// Which suggestion card: when its message was said, the message, and its place under it.
struct CardPlace: Hashable {
    let saidAt: Int64
    let messageId: Int
    let index: Int
}

func nowMillis() -> Int64 { Int64(Date().timeIntervalSince1970 * 1000) }

@MainActor
@Observable
final class AppModel {
    // Screens
    var backStack = BackStack()
    /// What is typed but not sent. Home and Chat share it, so nothing typed gets lost between them.
    var draft = "" { didSet { if draft != oldValue { wake() } } }
    var profileOpen: ProfileLine? = nil
    var profileAdvanced = false
    /// How the app looks. Kept apart from the other settings, as on Android: Delete all data leaves it.
    var appearance = Appearance.of(UserDefaults.standard.string(forKey: "appearance")) {
        didSet { UserDefaults.standard.set(appearance.rawValue, forKey: "appearance") }
    }

    // The connection
    private(set) var info: ConnectionInfo
    private(set) var health = HealthState.notChecked
    private(set) var setupProgress = SetupProgress.waiting
    private(set) var notice: DisconnectResult? = nil
    var addressRejected = false
    private(set) var deleted: DeletedAll? = nil
    /// True while a setting is being changed or deleted, so a button cannot be pressed twice.
    private(set) var working = false

    // Chats and notes
    private(set) var chat = ChatState()
    private(set) var history: [ChatSummary]? = nil
    private(set) var historyProblem: HistoryProblem? = nil
    private(set) var notes = NotesState()
    private(set) var reminderList = RemindersState()
    private(set) var memoryList = MemoryState()
    private(set) var lists = ListsState()
    /// Undo, or Delete and Keep, under the phone's newest answer. Forgotten when the app closes.
    private(set) var offer: LocalOffer? = nil
    /// Whether Hayz may show reminder alerts; nil until known.
    private(set) var alertsAllowed: Bool? = nil
    /// "Hey Z" while Hayz is open (D-057).
    private(set) var handsFree = false
    /// The weather city, for Profile.
    private(set) var weatherCity: String? = nil
    private(set) var signIn = SignInState()
    private var lookups: [CardPlace: Lookup] = [:]
    private var busy: Set<CardPlace> = []
    /// Suggestions older than this were made before the app was restarted, and have expired.
    let startedAt = nowMillis()
    /// True while the app can be seen. Nothing is opened from behind another app.
    private(set) var inView = true

    // Voice
    private(set) var voice = VoiceState()
    /// Words that came from the microphone, so that their answer is read aloud.
    private var spoken: String? = nil

    private(set) var resting = false
    /// Whether the AI notice is on screen, and what is sent if it is accepted.
    var noticeShown = false
    private(set) var waitingForNotice: NoticeWaiting? = nil

    @ObservationIgnored private let link: ConnectionRepository
    @ObservationIgnored private var session: ChatSession!
    @ObservationIgnored private var noteBook: Notes!
    @ObservationIgnored private var reminderBook: Reminders!
    @ObservationIgnored private var memoryBook: Memories!
    @ObservationIgnored private var listBook: Lists!
    @ObservationIgnored private let small: FileSmallSettings
    @ObservationIgnored private var weatherService: WeatherService!
    @ObservationIgnored private let alarms: PhoneAlarms?
    @ObservationIgnored private let spotter: WakeSpotter?
    @ObservationIgnored private let firebase: FirebaseAuth?
    @ObservationIgnored private let google = GoogleSignIn()
    /// A question the phone asked, waiting for the next message (for example "What time?").
    @ObservationIgnored private var pending: Pending? = nil
    @ObservationIgnored private var talker: Voice!
    @ObservationIgnored private let permissions: VoicePermissions
    @ObservationIgnored private var checkTask: Task<Void, Never>? = nil
    @ObservationIgnored private var restTask: Task<Void, Never>? = nil

    init(folder: URL, box: SecretBox, ears: Ears, mouth: Mouth, permissions: VoicePermissions,
         server: ServerAPI = ServerClient(), chatApi: ChatAPI = ChatClient(), alarms: PhoneAlarms? = nil,
         spotter: WakeSpotter? = nil, firebase: FirebaseConfig? = nil) {
        let link = ConnectionRepository(store: FileConnectionStore(folder: folder), box: box, api: server)
        self.link = link
        self.permissions = permissions
        self.info = link.info()
        self.small = FileSmallSettings(folder: folder)
        self.alarms = alarms
        self.spotter = spotter
        self.firebase = firebase.map { FirebaseAuth(config: $0) }
        let sender = ChatSender(
            api: chatApi, credentials: { link.credentials() }, keyRejected: { link.keyRejected($0) },
            now: { clientTimeNow() }, newId: { UUID().uuidString.lowercased() }, aiOn: { link.aiOn() })
        session = ChatSession(store: FileChatStore(folder: folder), deliver: { await sender.send($0) },
                              clock: nowMillis, onChange: { [weak self] in self?.chat = $0; self?.wake() })
        noteBook = Notes(store: FileNoteStore(folder: folder), clock: nowMillis, onChange: { [weak self] in self?.notes = $0 })
        reminderBook = Reminders(store: FileReminderStore(folder: folder), alarms: (alarms as ReminderAlarms?) ?? NoAlarms(),
                                 clock: nowMillis,
                                 onChange: { [weak self] in self?.reminderList = $0 })
        memoryBook = Memories(store: FileMemoryStore(folder: folder), clock: nowMillis,
                              onChange: { [weak self] in self?.memoryList = $0 })
        listBook = Lists(store: FileListStore(folder: folder), clock: nowMillis, onChange: { [weak self] in self?.lists = $0 })
        weatherService = WeatherService(settings: small, online: { link.aiOn() })
        handsFree = small.read().handsFree
        weatherCity = small.read().place?.label
        alarms?.onAlert = { [weak self] id in _ = self?.reminderBook.due(id) }
        spotter?.onWake = { [weak self] in self?.woken() }
        talker = Voice(ears: ears, mouth: mouth, heard: { [weak self] in self?.heard($0) },
                       onChange: { [weak self] new in
                           guard let self else { return }
                           let changed = self.voice.listening != new.listening || self.voice.speaking != new.speaking
                           self.voice = new
                           if changed {
                               self.wake()
                               self.updateSpotting()
                           }
                       })
        session.load()
        wake()
        reminderBook.restore()
        // The first time the app is ever opened, Setup opens by itself.
        if !info.welcomed {
            try? link.markWelcomed()
            info = link.info()
            openSetup()
        }
    }

    // MARK: - What the screens show

    var status: LinkStatus { linkStatus(setUp: info.setUp, health: health, aiOn: info.aiOn) }

    var mood: CatMood {
        var failure = chat.latestFailure
        // "Setup needed" is out of date once the phone has been set up again, and "AI is off" once
        // it is on again.
        if (failure == .notSetUp && info.setUp) || (failure == .aiOff && info.aiOn) { failure = nil }
        return catMood(health, resting: resting, thinking: chat.waitingFor != nil, failure: failure,
                       aiOff: !info.aiOn, listening: voice.listening, speaking: voice.speaking)
    }

    /// A touch, typing, changing screen, a reply or coming back to the app wakes the cat.
    func wake() {
        if resting { resting = false }
        restTask?.cancel()
        restTask = Task { [weak self] in
            try? await Task.sleep(nanoseconds: UInt64(restAfterSeconds * 1_000_000_000))
            if !Task.isCancelled { self?.resting = true }
        }
    }

    // MARK: - Moving between screens

    private func show(_ next: BackStack) {
        if next == backStack { return }
        backStack = next
        wake()
        // A message about disconnecting has been read once the user is back on Home.
        if next.current == .home {
            notice = nil
            deleted = nil
            addressRejected = false
        }
        // The microphone closes on leaving Home and Chat, and an old voice problem is forgotten.
        if next.current != .home && next.current != .chat { talker.cancel() }
        talker.clearProblem()
        updateSpotting()
        switch next.current {
        case .history: history = session.history(); noteHistoryRead()
        case .notes: noteBook.refresh()
        case .reminders:
            reminderBook.refresh()
            Task { alertsAllowed = await alarms?.allowed() }
        case .memory: memoryBook.refresh()
        case .lists: listBook.refresh()
        case .settings:
            // Connection starts open until the phone is set up.
            if profileOpen == nil && (!info.setUp || notice != nil) { profileOpen = .connection }
        default: break
        }
    }

    func open(_ screen: Screen) {
        slideFrom = nil
        show(backStack.open(screen))
    }

    func back() {
        slideFrom = nil
        show(backStack.back())
    }

    /// The side the next page slides in from, when moving between tabs (D-064); nil fades.
    private(set) var slideFrom: Edge? = nil

    /// A tab starts a fresh trail from Home, so Back always leads there.
    func openTab(_ screen: Screen) {
        let order: [Screen] = [.home, .history, .tools, .settings]
        if let from = order.firstIndex(of: backStack.current), let to = order.firstIndex(of: screen), from != to {
            slideFrom = to > from ? .trailing : .leading
        } else {
            slideFrom = nil
        }
        if screen == .history { historyProblem = nil }
        if screen == .settings { profileOpen = nil; profileAdvanced = false }
        show(BackStack().open(screen))
    }

    func goHome() {
        slideFrom = nil
        show(BackStack())
    }

    /// Signing in with Google or email where the app has a Firebase project (D-066), otherwise the
    /// one-time pairing code for your own server.
    func openSetup() {
        if firebase != nil {
            if !signIn.working { signIn = SignInState() }
            open(.signIn)
        } else {
            openPairing()
        }
    }

    func openPairing() {
        if setupProgress != .connecting { setupProgress = .waiting }
        open(.setup)
    }

    /// True when this build can sign in with Google or email.
    var canSignIn: Bool { firebase != nil }
    var canUseGoogle: Bool { firebase?.config.hasGoogle ?? false }

    /// An iPhone cannot reach the computer by cable, so Setup offers the address straight away.
    func openAddress() {
        openTab(.settings)
        profileOpen = .connection
        profileAdvanced = true
    }

    /// The orb in the middle of the bottom bar: talk, or whatever has to happen first.
    func orb() {
        if !info.setUp {
            openSetup()
        } else if !info.aiOn {
            openTab(.settings)
        } else {
            if backStack.current != .home { show(BackStack().open(.chat)) }
            mic()
        }
    }

    // MARK: - The app coming and going

    func cameBack() {
        inView = true
        talker.comeBack()
        info = link.info()
        wake()
        // Alerts that went off while Hayz was closed are caught up, and the rest scheduled again.
        reminderBook.restore()
        // The connection is checked when the app is opened or returned to, not constantly.
        check()
        updateSpotting()
    }

    /// Hidden, the app neither listens nor talks.
    func left() {
        inView = false
        talker.leave()
        updateSpotting()
    }

    // MARK: - Sending

    /// Nothing goes to the AI before the user has read what happens to it. A message that stays on
    /// the phone needs no notice.
    func sendDraft() {
        if info.aiNoticeSeen || asksToRemember(draft) || handledOnPhone(draft) {
            sendNow()
        } else if !tidied(draft).isEmpty {
            ask(.draft)
        }
    }

    /// True if the phone handles `typed` itself, so nothing is sent and no AI notice is needed.
    func handledOnPhone(_ typed: String) -> Bool { route(typed, now: Date(), pending: pending) != nil }

    func sendFromHome() {
        sendDraft()
        open(.chat)
    }

    // Sends what is typed; it stays in the box if it cannot be sent yet.
    private func sendNow() {
        talker.stopSpeaking()
        let aloud = draft == spoken && info.readAloud
        if handleOnPhone(draft, aloud: aloud) {
            draft = ""
            spoken = nil
            return
        }
        // Anything else drops a question the phone asked, and any Undo under an older answer.
        pending = nil
        if let next = session.send(draft) {
            offer = nil
            draft = ""
            spoken = nil
            deliver(next, aloud: aloud)
        }
    }

    /// Asks the AI about a photo (D-061). The photo goes with this one message only and is never
    /// saved; the chat keeps "Photo:" and the question. False if nothing was sent.
    @discardableResult
    func sendPhoto(_ question: String, jpeg: Data) -> Bool {
        let words = tidied(question)
        if words.isEmpty || !info.aiOn { return false }
        if !info.aiNoticeSeen {
            ask(.photo(question: words, jpeg: jpeg))
            return true
        }
        pending = nil
        guard let next = session.send("\(photoPrefix) \(words)", photo: jpeg) else { return false }
        offer = nil
        show(BackStack().open(.chat))
        deliver(next, aloud: false)
        return true
    }

    func retry(_ id: Int) {
        if !info.aiNoticeSeen {
            ask(.message(id))
        } else if let next = session.retry(id) {
            deliver(next, aloud: false)
        }
    }

    private func ask(_ waiting: NoticeWaiting) {
        waitingForNotice = waiting
        noticeShown = true
    }

    func acceptNotice() {
        guard let waiting = waitingForNotice else { return }
        waitingForNotice = nil
        noticeShown = false
        try? link.acceptAiNotice()
        info = link.info()
        // Even if it could not be remembered, it was just accepted.
        switch waiting {
        case .draft: sendNow()
        case let .message(id): if let next = session.retry(id) { deliver(next, aloud: false) }
        case let .photo(question, jpeg): sendPhoto(question, jpeg: jpeg)
        }
    }

    private func deliver(_ next: ChatState, aloud: Bool) {
        Task {
            guard let result = await session.deliver(next) else { return }
            // A reply that arrives while History is showing changes the list.
            if backStack.current == .history { readHistory() }
            switch result {
            case .reply:
                let reply = chat.messages.last
                if let reply { await openAtOnce(reply) }
                if aloud, let reply { await readAloud(reply) }
            case .failed:
                // The key may have been refused: ask again whether the server is there and knows us.
                info = link.info()
                checkAgain()
            }
        }
    }

    func newChat() {
        talker.stopSpeaking()
        if session.newChat() {
            pending = nil
            offer = nil
        }
    }

    // MARK: - Suggestions

    private func place(_ messageId: Int, _ index: Int) -> CardPlace {
        CardPlace(saidAt: chat.messages.first { $0.id == messageId }?.createdAt ?? 0, messageId: messageId, index: index)
    }

    func lookup(_ messageId: Int, _ index: Int) -> Lookup? { lookups[place(messageId, index)] }

    func isBusy(_ messageId: Int, _ index: Int) -> Bool { busy.contains(place(messageId, index)) }

    @discardableResult
    func find(_ messageId: Int, _ index: Int) async -> Lookup? {
        let place = place(messageId, index)
        guard let name = chat.suggestion(messageId, index)?.args["name"] else { return nil }
        let found = await PhoneContacts.find(name)
        lookups[place] = found
        return found
    }

    /// A tap on a card settles it, so any spoken question about it stops.
    private func quiet() {
        talker.cancel()
        talker.stopSpeaking()
    }

    func allowContacts(_ messageId: Int, _ index: Int) {
        quiet()
        Task {
            await PhoneContacts.askPermission()
            await find(messageId, index)
        }
    }

    /// You picked one of several people or numbers.
    func choose(_ messageId: Int, _ index: Int, _ contact: Contact) {
        quiet()
        lookups[place(messageId, index)] = .found([contact])
    }

    func yes(_ messageId: Int, _ index: Int) {
        quiet()
        Task { await answerSuggestion(messageId, index, yes: true) }
    }

    func no(_ messageId: Int, _ index: Int) {
        quiet()
        Task { await answerSuggestion(messageId, index, yes: false) }
    }

    private func answerSuggestion(_ messageId: Int, _ index: Int, yes: Bool) async {
        let place = place(messageId, index)
        await session.answerSuggestion(messageId, index) { suggestion in
            if !yes { return .dismissed }
            // Checked again now: a time may have passed while the card was waiting.
            guard let action = phoneAction(of: suggestion, now: Date()), iPhoneTools.contains(suggestion.tool)
            else { return .failed }
            busy.insert(place)
            defer { busy.remove(place) }
            let runner = ActionRunner(saveNote: { [noteBook] in noteBook!.add($0) },
                                      saveReminder: { [reminderBook] text, at in reminderBook!.add(text, at: millisOf(at)) != nil })
            return await runner.run(action, contact: lookups[place]?.single)
        }
    }

    /// Opens the app or map a reply just asked for. Only the first one, so two never fight.
    private func openAtOnce(_ reply: ChatMessage) async {
        guard inView, let index = reply.suggestions.firstIndex(where: { runsAtOnce($0.tool) }) else { return }
        await answerSuggestion(reply.id, index, yes: true)
    }

    /// A spoken "no" stops everything the same reply asked for (FR-18).
    private func dismissRest(_ messageId: Int) async {
        let count = chat.messages.first { $0.id == messageId }?.suggestions.count ?? 0
        for index in 0..<count { await answerSuggestion(messageId, index, yes: false) }
    }

    // MARK: - Voice

    func mic() {
        if voice.listening {
            talker.cancel()
            return
        }
        Task {
            let allowed = await permissions.request()
            // The question can take a while: only listen if the user is still where they asked.
            guard backStack.current == .home || backStack.current == .chat else { return }
            if allowed {
                talker.listen(info.voiceLanguage)
            } else {
                talker.refused()
            }
        }
    }

    func stopSpeaking() { talker.stopSpeaking() }

    func setLanguage(_ language: VoiceLanguage) {
        talker.clearProblem()
        work { try link.setVoiceLanguage(language) }
    }

    /// Words just heard go into the message box, and are sent if nothing else was being typed.
    private func heard(_ words: String) {
        let next = takeSpoken(draft, words)
        draft = next.draft
        if next.send {
            spoken = next.draft
            sendDraft()
            open(.chat)
        }
    }

    /// The answer to a spoken message is read aloud. If it needs a yes, that is asked aloud (D-034).
    private func readAloud(_ reply: ChatMessage) async {
        guard let index = firstToAsk(reply.suggestions, now: Date()),
              let action = phoneAction(of: reply.suggestions[index], now: Date()) else {
            talker.answer(reply.text, info.voiceLanguage)
            return
        }
        let found = action.contactName == nil ? nil : await find(reply.id, index)
        let ask = askFor(action, found)
        let words = Words.spoken(ask, reply.suggestions[index])
        if case .confirm = ask, inView {
            talker.confirm(words, info.voiceLanguage) { [weak self] answer in
                guard let self else { return }
                Task {
                    if answer == .yes {
                        await self.answerSuggestion(reply.id, index, yes: true)
                    } else {
                        await self.dismissRest(reply.id)
                        self.talker.answer(Words.sayCancelled, self.info.voiceLanguage)
                    }
                }
            }
        } else {
            talker.answer(words, info.voiceLanguage)
        }
    }

    // MARK: - History and notes

    private func noteHistoryRead() {
        if history == nil {
            historyProblem = .unreadable
        } else if historyProblem == .unreadable {
            historyProblem = nil
        }
    }

    private func readHistory() {
        if let read = session.history() {
            history = read
            if historyProblem == .unreadable { historyProblem = nil }
        } else {
            historyProblem = .unreadable
        }
    }

    func openChat(_ id: Int) {
        talker.stopSpeaking()
        let showing = chat.conversationId
        if session.open(id) {
            // Undo and questions belong to the chat they were asked in.
            if id != showing {
                offer = nil
                pending = nil
            }
            historyProblem = nil
            open(.chat)
        } else {
            historyProblem = .notOpened
            readHistory()
        }
    }

    func deleteChat(_ id: Int) {
        talker.stopSpeaking()
        historyProblem = session.delete(id) ? nil : .notDeleted
        afterDeleting()
    }

    func deleteAllChats() {
        talker.stopSpeaking()
        historyProblem = session.deleteAll() ? nil : .notDeleted
        afterDeleting()
    }

    private func afterDeleting() {
        // The chat showing may be the one deleted; message numbers start again in the next one.
        if let offer, !chat.messages.contains(where: { $0.id == offer.messageId }) {
            self.offer = nil
            pending = nil
        }
        readHistory()
    }

    func saveNote(_ id: Int?, _ text: String) {
        if let id { noteBook.edit(id, text) } else { noteBook.add(text) }
    }

    func deleteNote(_ id: Int) { noteBook.delete(id) }

    func deleteAllNotes() { noteBook.deleteAll() }

    // MARK: - The connection

    /// Asks the server if it is there, unless AI is off or a check is already running.
    func check() {
        if checkTask != nil { return }
        info = link.info()
        if !info.aiOn {
            health = .notChecked
            return
        }
        health = .checking
        checkTask = Task { [weak self] in
            let answer = await self?.link.checkServer()
            guard let self, !Task.isCancelled else { return }
            switch answer ?? nil {
            case true?: self.health = .online
            case false?: self.health = .offline
            case nil: self.health = .notChecked
            }
            self.checkTask = nil
        }
    }

    /// Drops a running check, whose answer may be out of date, and asks again.
    func checkAgain() {
        stopChecking()
        check()
    }

    private func stopChecking() {
        checkTask?.cancel()
        checkTask = nil
    }

    func setUp(_ code: String) {
        if setupProgress == .connecting { return }
        setupProgress = .connecting
        Task {
            let result = await link.setUp(code)
            info = link.info()
            switch result {
            case let .connected(firstTime): setupProgress = firstTime ? .connectedFirst : .connected
            case .badCode: setupProgress = .badCode
            case .unreachable: setupProgress = .unreachable
            case .failed: setupProgress = .failed
            }
            if case .connected = result { notice = nil }
            wake()
            checkAgain()
        }
    }

    private func work(_ change: () throws -> Void) {
        if working { return }
        // If the phone could not save the change, what is really saved is shown.
        try? change()
        info = link.info()
    }

    private func workSlowly(_ change: @escaping @MainActor () async throws -> Void) {
        if working { return }
        working = true
        Task {
            try? await change()
            info = link.info()
            working = false
        }
    }

    func disconnect() {
        workSlowly { [self] in
            deleted = nil
            firebase?.signOut()
            signIn = SignInState()
            notice = try await link.disconnect()
        }
    }

    func setAi(_ on: Bool) {
        if working { return }
        // An answer still on its way is no longer wanted.
        stopChecking()
        health = .notChecked
        work { try link.setAi(on) }
        checkAgain()
    }

    func setReadAloud(_ on: Bool) {
        if !on { talker.stopSpeaking() }
        work { try link.setReadAloud(on) }
    }

    func deleteEverything() {
        talker.stopSpeaking()
        workSlowly { [self] in
            stopChecking()
            health = .notChecked
            let result = await deleteAllData(
                chats: { let done = session.deleteAll(); readHistory(); return done },
                notes: { noteBook.deleteAll() },
                others: {
                    let gone = [reminderBook.deleteAll(), memoryBook.deleteAll(), listBook.deleteAll(), small.forget()]
                    offer = nil
                    pending = nil
                    handsFree = false
                    weatherCity = nil
                    updateSpotting()
                    return !gone.contains(false)
                },
                connection: { try await link.forgetEverything() })
            firebase?.signOut()
            signIn = SignInState()
            notice = nil
            addressRejected = false
            setupProgress = .waiting
            info = link.info()
            deleted = result
            if result.complete { draft = "" }
            checkAgain()
        }
    }

    func changeAddress(_ input: String) {
        workSlowly { [self] in
            let change = try await link.changeAddress(input)
            addressRejected = change == .invalid
            if case let .changed(disconnected) = change {
                notice = disconnected
                info = link.info()
                health = .notChecked
                deleted = nil
                // Setup needs the network, so it does not open by itself while AI is off.
                if info.aiOn { openSetup() }
                checkAgain()
            }
        }
    }
}

// MARK: - Commands handled on the phone

extension AppModel {
    /// Handles a command on the phone (docs/02-FEATURES.md §1): the command and its answer are shown
    /// as "local only" and nothing is sent. False if `typed` is not a command, or cannot be shown now.
    fileprivate func handleOnPhone(_ typed: String, aloud: Bool) -> Bool {
        let now = Date()
        guard let command = route(typed, now: now, pending: pending), session.canTakeLocal(typed) else { return false }
        pending = nil
        offer = nil
        Task {
            let reply = await handle(command, now: now, phone: self)
            guard session.addLocal(typed, reply: reply.text, suggestions: reply.suggestion.map { [$0] } ?? []),
                  let answer = chat.messages.last else { return }
            pending = reply.pending
            if let undo = reply.undo {
                offer = .canUndo(messageId: answer.id, undo)
            } else if !reply.toDelete.isEmpty {
                offer = .canDelete(messageId: answer.id, reply.toDelete)
            }
            if backStack.current != .chat { show(BackStack().open(.chat)) }
            if let screen = reply.open { openLocal(screen) }
            if aloud {
                if answer.suggestions.isEmpty { talker.answer(answer.text, info.voiceLanguage) } else { await readAloud(answer) }
            }
        }
        return true
    }

    private func openLocal(_ screen: LocalScreen) {
        switch screen {
        case .notes: open(.notes)
        case .reminders: open(.reminders)
        case .memory: open(.memory)
        case .lists: open(.lists)
        case .photo: open(.photo)
        case .settings:
            openTab(.settings)
            profileOpen = .privacy
        }
    }

    /// Undoes what the phone's newest answer saved.
    func undo() {
        guard case let .canUndo(_, undo)? = offer else { return }
        offer = nil
        let done: Bool
        switch undo.kind {
        case .note: done = noteBook.delete(undo.id)
        case .reminder: done = reminderBook.delete(undo.id)
        case .memory: done = memoryBook.delete(undo.id)
        case .listItem:
            done = undo.untick ? undo.ids.allSatisfy { listBook.setDone($0, false) } : undo.ids.allSatisfy { listBook.delete($0) }
        }
        session.addLocalReply(undoneText(undo.kind, done: done, untick: undo.untick))
    }

    /// The answer to "Delete these?": yes deletes them, otherwise they are kept.
    func answerDelete(_ yes: Bool) {
        guard case let .canDelete(_, items)? = offer else { return }
        offer = nil
        if !yes {
            session.addLocalReply(deletedText(0, failed: 0))
            return
        }
        var failed = 0
        for item in items {
            let done: Bool
            switch item.kind {
            case .note: done = noteBook.delete(item.id)
            case .reminder: done = reminderBook.delete(item.id)
            case .memory: done = memoryBook.delete(item.id)
            case .listItem: done = listBook.delete(item.id)
            }
            if !done { failed += 1 }
        }
        session.addLocalReply(deletedText(items.count - failed, failed: failed))
    }

    // MARK: Reminders, memory and lists screens

    func askForAlerts() {
        Task {
            guard let alarms else { return }
            if await alarms.undecided() {
                alertsAllowed = await alarms.ask()
            } else if let url = URL(string: UIApplication.openSettingsURLString) {
                // After a refusal only the phone's settings can change it.
                _ = await UIApplication.shared.open(url)
            }
        }
    }

    func deleteReminder(_ id: Int) { reminderBook.delete(id) }

    func clearPastReminders() { for reminder in reminderList.past { reminderBook.delete(reminder.id) } }

    @discardableResult
    func saveMemory(_ id: Int?, _ text: String) -> Bool {
        if let id { return memoryBook.edit(id, text) }
        return memoryBook.add(text) != nil
    }

    func deleteMemory(_ id: Int) { memoryBook.delete(id) }

    func deleteAllMemories() { memoryBook.deleteAll() }

    func addToList(_ list: String, _ text: String) { listBook.add(list, splitItems(text)) }

    func tick(_ item: ListItem) { listBook.setDone(item.id, !item.done) }

    func deleteListItem(_ id: Int) { listBook.delete(id) }

    func clearDone(_ list: String) { listBook.clearDone(list) }

    func deleteList(_ list: String) { listBook.deleteList(list) }

    // MARK: Hands-free

    var handsFreeAvailable: Bool { spotter != nil && WakeSpotter.available }

    func setHandsFree(_ on: Bool) {
        if on {
            Task {
                let allowed = await permissions.request()
                handsFree = allowed && handsFreeAvailable
                small.update { $0.handsFree = handsFree }
                if !allowed { talker.refused() }
                updateSpotting()
            }
        } else {
            handsFree = false
            small.update { $0.handsFree = false }
            updateSpotting()
        }
    }

    /// Spotting runs only while hands-free is on, Hayz is on screen, and Hayz itself is not using the
    /// microphone or talking.
    func updateSpotting() {
        guard let spotter else { return }
        let busy = voice.listening || voice.speaking || backStack.current == .photo || backStack.current == .signIn
        if shouldSpot(handsFreeOn: handsFree, micAllowed: permissions.granted, inView: inView, hayzUsingMic: busy) {
            spotter.start()
        } else {
            spotter.stop()
        }
    }

    /// "Hey Z" was heard: Hayz listens, as if the orb were tapped.
    private func woken() {
        guard inView else { return }
        UIImpactFeedbackGenerator(style: .light).impactOccurred()
        orb()
    }

    // MARK: Signing in (D-066)

    func signInWithEmail(_ email: String, _ password: String, create: Bool) {
        guard let firebase, !signIn.working else { return }
        signIn = SignInState(progress: .waiting, email: tidied(email), working: true)
        Task {
            let outcome = create ? await firebase.createAccount(email, password) : await firebase.withEmail(email, password)
            await finishSignIn(outcome)
        }
    }

    func signInWithGoogle() {
        guard let firebase, !signIn.working else { return }
        signIn = SignInState(progress: .waiting, working: true)
        Task {
            switch await google.signIn(firebase.config) {
            case let .success(token): await finishSignIn(await firebase.withGoogle(idToken: token))
            case .failure(.cancelled): await finishSignIn(.cancelled)
            case .failure(.notSetUp): await finishSignIn(.notSetUp)
            case .failure(.offline): await finishSignIn(.offline)
            case .failure(.failed): await finishSignIn(.failed)
            }
        }
    }

    func checkVerified() {
        guard let firebase, !signIn.working else { return }
        signIn.working = true
        Task { await finishSignIn(await firebase.checkVerified()) }
    }

    func sendVerificationAgain() {
        guard let firebase, !signIn.working else { return }
        signIn.working = true
        Task { await finishSignIn(await firebase.sendVerificationAgain()) }
    }

    func resetPassword(_ email: String) {
        guard let firebase, !signIn.working else { return }
        signIn = SignInState(progress: .waiting, email: tidied(email), working: true)
        Task { await finishSignIn(await firebase.resetPassword(email)) }
    }

    private func finishSignIn(_ outcome: AuthOutcome) async {
        guard case let .proof(idToken) = outcome else {
            var next = signIn
            next.working = false
            next.progress = outcome.progress
            if case let .verifyEmail(email) = outcome, !email.isEmpty { next.email = email }
            signIn = next
            return
        }
        let result = await link.signIn(idToken)
        info = link.info()
        firebase?.signOut()
        var next = signIn
        next.working = false
        switch result {
        case let .connected(firstTime):
            next.progress = firstTime ? .doneFirst : .done
            notice = nil
        case .badCode: next.progress = .refused
        case .unreachable: next.progress = .unreachable
        case .failed: next.progress = .failed
        }
        signIn = next
        wake()
        checkAgain()
    }
}

// MARK: - What the phone does for its own commands. Nothing here reaches the network but the weather.

extension AppModel: PhoneSide {
    func run(_ action: PhoneAction) async -> ActionStatus {
        await ActionRunner(saveNote: { [noteBook] in noteBook!.add($0) }).run(action, contact: nil)
    }

    func addNote(_ text: String) -> Int? {
        guard noteBook.add(text) else { return nil }
        return notes.notes?.max { $0.id < $1.id }?.id
    }

    func addReminder(_ text: String, at: Int64, repeatKind: Repeat) -> Int? {
        let id = reminderBook.add(text, at: at, repeatKind: repeatKind)
        // The first reminder asks whether Hayz may show alerts.
        if id != nil { Task { if await alarms?.undecided() == true { alertsAllowed = await alarms?.ask() } } }
        return id
    }

    func addMemory(_ text: String) -> Int? { memoryBook.add(text) }

    func memoriesAbout(_ topic: String) -> [Memory]? { memoryBook.about(topic) }

    func find(_ words: String, kind: ItemKind?, all: Bool) -> [FoundItem]? {
        func include(_ wanted: ItemKind) -> Bool { kind == nil || kind == wanted }
        var found: [FoundItem] = []
        if include(.note) {
            noteBook.refresh()
            guard let list = notes.notes else { return nil }
            found += (all ? list : matchingBy(list, words) { $0.text }).map { FoundItem(kind: .note, id: $0.id, text: $0.text) }
        }
        if include(.reminder) {
            reminderBook.refresh()
            guard reminderList.reminders != nil else { return nil }
            let upcoming = reminderList.upcoming
            found += (all ? upcoming : matchingBy(upcoming, words) { $0.text })
                .map { FoundItem(kind: .reminder, id: $0.id, text: $0.text, at: $0.at) }
        }
        if include(.memory) {
            memoryBook.refresh()
            guard let list = memoryList.memories else { return nil }
            found += (all ? list : matchingBy(list, words) { $0.text }).map { FoundItem(kind: .memory, id: $0.id, text: $0.text) }
        }
        return found
    }

    func notificationsAllowed() async -> Bool {
        guard let alarms else { return true }
        // Not asked yet: the question comes straight after, so it is not a warning yet.
        if await alarms.undecided() { return true }
        return await alarms.allowed()
    }

    func control(_ control: PhoneControl) async -> ControlResult { await PhoneControls.run(control) }

    func addListItems(_ list: String, _ items: [String]) -> [Int]? { listBook.add(list, items) }

    func listItems() -> [ListItem]? {
        listBook.refresh()
        return lists.items
    }

    func tickListItems(_ ids: [Int]) -> Bool { ids.allSatisfy { listBook.setDone($0, true) } }

    func briefFacts(_ now: Date, zone: TimeZone) -> BriefFacts? {
        reminderBook.refresh()
        noteBook.refresh()
        listBook.refresh()
        guard reminderList.reminders != nil, let items = lists.items else { return nil }
        let cal = calendar(zone)
        var counts: [(list: String, count: Int)] = []
        for item in items where !item.done {
            if let place = counts.firstIndex(where: { $0.list == item.list }) {
                counts[place].count += 1
            } else {
                counts.append((item.list, 1))
            }
        }
        return BriefFacts(
            reminders: reminderList.upcoming.filter { cal.isDate(dateOf($0.at), inSameDayAs: now) }
                .map { TodayReminder(text: $0.text, at: $0.at) },
            openItems: counts,
            newestNote: notes.notes?.max { $0.updatedAt < $1.updatedAt }?.text)
    }

    func weather() async -> WeatherAnswer { await weatherService.today() }

    func setCity(_ city: String) async -> CityAnswer {
        let answer = await weatherService.setCity(city)
        weatherCity = small.read().place?.label
        return answer
    }
}
