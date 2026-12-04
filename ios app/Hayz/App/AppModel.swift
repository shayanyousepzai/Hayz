// The whole app: which screen is showing, how they connect, and the cat's mood.
// Mirrors android/.../ui/PaApp.kt and the four view models.

import SwiftUI
import Observation

/// Which line of the Profile screen is open.
enum ProfileLine { case appearance, voice, privacy, connection }

enum HistoryProblem { case unreadable, notOpened, notDeleted }

/// What waits for the AI notice to be accepted: the draft, or a message to send again.
enum NoticeWaiting: Equatable { case draft, message(Int) }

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
    @ObservationIgnored private var talker: Voice!
    @ObservationIgnored private let permissions: VoicePermissions
    @ObservationIgnored private var checkTask: Task<Void, Never>? = nil
    @ObservationIgnored private var restTask: Task<Void, Never>? = nil

    init(folder: URL, box: SecretBox, ears: Ears, mouth: Mouth, permissions: VoicePermissions,
         server: ServerAPI = ServerClient(), chatApi: ChatAPI = ChatClient()) {
        let link = ConnectionRepository(store: FileConnectionStore(folder: folder), box: box, api: server)
        self.link = link
        self.permissions = permissions
        self.info = link.info()
        let sender = ChatSender(
            api: chatApi, credentials: { link.credentials() }, keyRejected: { link.keyRejected($0) },
            now: { clientTimeNow() }, newId: { UUID().uuidString.lowercased() }, aiOn: { link.aiOn() })
        session = ChatSession(store: FileChatStore(folder: folder), deliver: { await sender.send($0) },
                              clock: nowMillis, onChange: { [weak self] in self?.chat = $0; self?.wake() })
        noteBook = Notes(store: FileNoteStore(folder: folder), clock: nowMillis, onChange: { [weak self] in self?.notes = $0 })
        talker = Voice(ears: ears, mouth: mouth, heard: { [weak self] in self?.heard($0) },
                       onChange: { [weak self] new in
                           guard let self else { return }
                           let changed = self.voice.listening != new.listening || self.voice.speaking != new.speaking
                           self.voice = new
                           if changed { self.wake() }
                       })
        session.load()
        wake()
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
        switch next.current {
        case .history: history = session.history(); noteHistoryRead()
        case .notes: noteBook.refresh()
        case .settings:
            // Connection starts open until the phone is set up.
            if profileOpen == nil && (!info.setUp || notice != nil) { profileOpen = .connection }
        default: break
        }
    }

    func open(_ screen: Screen) { show(backStack.open(screen)) }

    func back() { show(backStack.back()) }

    /// A tab starts a fresh trail from Home, so Back always leads there.
    func openTab(_ screen: Screen) {
        if screen == .history { historyProblem = nil }
        if screen == .settings { profileOpen = nil; profileAdvanced = false }
        show(BackStack().open(screen))
    }

    func goHome() { show(BackStack()) }

    func openSetup() {
        if setupProgress != .connecting { setupProgress = .waiting }
        open(.setup)
    }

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
        // The connection is checked when the app is opened or returned to, not constantly.
        check()
    }

    /// Hidden, the app neither listens nor talks.
    func left() {
        inView = false
        talker.leave()
    }

    // MARK: - Sending

    /// Nothing goes to the AI before the user has read what happens to it. A message that stays on
    /// the phone needs no notice.
    func sendDraft() {
        if info.aiNoticeSeen || asksToRemember(draft) {
            sendNow()
        } else if !tidied(draft).isEmpty {
            ask(.draft)
        }
    }

    func sendFromHome() {
        sendDraft()
        open(.chat)
    }

    // Sends what is typed; it stays in the box if it cannot be sent yet.
    private func sendNow() {
        talker.stopSpeaking()
        let aloud = draft == spoken && info.readAloud
        if let next = session.send(draft) {
            draft = ""
            spoken = nil
            deliver(next, aloud: aloud)
        }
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
        session.newChat()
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
            let runner = ActionRunner(saveNote: { [noteBook] in noteBook!.add($0) })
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
        if session.open(id) {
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
        readHistory()
    }

    func deleteAllChats() {
        talker.stopSpeaking()
        historyProblem = session.deleteAll() ? nil : .notDeleted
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
                connection: { try await link.forgetEverything() })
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
