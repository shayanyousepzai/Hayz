// Sending a message, keeping the current chat saved, and the saved ones.
// Mirrors android/.../chat/ChatSender.kt and ChatSession.kt.

import Foundation

/// How long the phone waits for a reply before giving up (requirement FR-01).
let replyTimeoutSeconds: Double = 30

@MainActor
struct ChatSender {
    let api: ChatAPI
    let credentials: () -> Credentials?
    let keyRejected: (String) -> Void
    let now: () -> String
    let newId: () -> String
    let aiOn: () -> Bool
    var timeout: Double = replyTimeoutSeconds

    func send(_ messages: [ChatMessage]) async -> ChatResult {
        // Checked here too, so that with AI off no screen can send anything by mistake.
        if !aiOn() { return .failed(.aiOff) }
        guard let who = credentials() else { return .failed(.notSetUp) }
        let turns = historyToSend(messages)
        let time = now()
        let id = newId()
        let api = self.api
        let limit = timeout
        let result = await withTaskGroup(of: ChatResult.self) { group -> ChatResult in
            group.addTask {
                await api.send(who.address, token: who.token, turns: turns, clientTime: time, requestId: id)
            }
            group.addTask {
                try? await Task.sleep(nanoseconds: UInt64(limit * 1_000_000_000))
                return .failed(.aiNotAnswering)
            }
            let first = await group.next() ?? .failed(.other)
            group.cancelAll()
            return first
        }
        if result == .failed(.notSetUp) { keyRejected(who.token) }
        return result
    }
}

/// The phone's own time with its offset, so "at 6" means the user's 6.
func clientTimeNow(_ date: Date = Date(), zone: TimeZone = .current) -> String {
    let format = DateFormatter()
    format.locale = Locale(identifier: "en_US_POSIX")
    format.timeZone = zone
    format.dateFormat = "yyyy-MM-dd'T'HH:mm:ssxxx"
    return format.string(from: date)
}

/// One saved chat as History lists it.
struct ChatSummary: Equatable, Identifiable {
    let id: Int
    let updatedAt: Int64
    let firstText: String

    /// The first line of what was said first.
    var title: String { tidied(tidied(firstText).components(separatedBy: .newlines).first ?? "") }
}

/// Where chats are kept.
protocol ChatStore {
    /// The chat something was last said in, or nil if there is none.
    func latest() throws -> ChatState?
    /// Saves a whole chat and returns its number. A number of 0 makes a new one.
    func save(_ chat: ChatState) throws -> Int
    func list() throws -> [ChatSummary]
    func chat(_ id: Int) throws -> ChatState?
    func delete(_ id: Int) throws
    func deleteAll() throws
}

/// The current chat, keeping it saved, and the saved ones. All calls come from the screen's thread.
@MainActor
final class ChatSession {
    private let store: ChatStore
    private let deliverMessages: ([ChatMessage]) async -> ChatResult
    private let clock: () -> Int64
    private let onChange: (ChatState) -> Void

    private(set) var state = ChatState() {
        didSet { onChange(state) }
    }

    private var loaded = false
    // Counts the chats shown, so a reply that arrives late cannot touch a newer chat.
    private var chat = 0
    // The suggestions being carried out right now, as message and place under it.
    private var running: Set<[Int]> = []

    init(store: ChatStore, deliver: @escaping ([ChatMessage]) async -> ChatResult,
         clock: @escaping () -> Int64, onChange: @escaping (ChatState) -> Void) {
        self.store = store
        self.deliverMessages = deliver
        self.clock = clock
        self.onChange = onChange
    }

    /// Brings back the latest chat. Nothing can be sent before this has finished.
    func load() {
        if loaded { return }
        // Unreadable storage must not stop the app: it starts with an empty chat.
        if let saved = (try? store.latest()) ?? nil { state = saved }
        loaded = true
    }

    /// Puts the message on screen. Returns what to pass to `deliver`, or nil if nothing can be sent.
    func send(_ typed: String, photo: Data? = nil) -> ChatState? { begin(state.withNewMessage(typed, at: clock(), photo: photo)) }

    /// True if a command can be shown now.
    func canTakeLocal(_ typed: String) -> Bool { loaded && state.withLocalExchange(typed, reply: "", suggestions: []) != nil }

    /// Shows a command handled on the phone and its answer, and saves them. False if it cannot now.
    @discardableResult
    func addLocal(_ typed: String, reply: String, suggestions: [Suggestion]) -> Bool {
        guard loaded, let next = state.withLocalExchange(typed, reply: reply, suggestions: suggestions, at: clock()) else { return false }
        state = next
        save()
        return true
    }

    /// Adds a further answer from the phone, for example after Undo.
    func addLocalReply(_ reply: String) {
        if !loaded { return }
        state = state.withLocalReply(reply, at: clock())
        save()
    }

    func retry(_ id: Int) -> ChatState? { begin(state.retrying(id, at: clock())) }

    private func begin(_ next: ChatState?) -> ChatState? {
        guard loaded, let next else { return nil }
        state = next
        // Saved straight away, so the message survives the app closing while it is on its way.
        save()
        return state
    }

    /// Sends the message and saves what came back. Nil if there is nothing to show: the message stays
    /// on the phone, or its chat was deleted meanwhile.
    func deliver(_ next: ChatState) async -> ChatResult? {
        let shown = chat
        // A chat deleted before its message left is not sent at all.
        guard let id = next.waitingFor, state.waitingFor == id else { return nil }
        let result = await deliverMessages(next.messages)
        // The chat was deleted while the reply was on its way, so the reply has nowhere to go.
        if shown != chat { return nil }
        state = state.answered(id, result, at: clock())
        save()
        return result
    }

    /// Answers a suggestion once: `run` does it, or turns it down, and says what happened. Nothing
    /// happens if it was already answered or is being carried out.
    func answerSuggestion(_ messageId: Int, _ index: Int, run: (Suggestion) async -> ActionStatus) async {
        guard let waiting = state.suggestion(messageId, index), waiting.status == .waiting else { return }
        let place = [messageId, index]
        if !running.insert(place).inserted { return }
        let shown = chat
        let status = await run(waiting)
        running.remove(place)
        // The chat was deleted meanwhile, so there is nothing left to note it on.
        if shown != chat { return }
        state = state.answeredSuggestion(messageId, index, status)
        save()
    }

    /// Starts an empty chat; the old one stays saved. Not while a reply or an action is awaited.
    @discardableResult
    func newChat() -> Bool {
        if !loaded || state.waitingFor != nil || !running.isEmpty || state.messages.isEmpty { return false }
        chat += 1
        state = ChatState()
        return true
    }

    /// The saved chats for History, or nil if they cannot be read.
    func history() -> [ChatSummary]? { try? store.list() }

    /// Shows a saved chat. False if it cannot be read, or if another chat still awaits its reply.
    func open(_ id: Int) -> Bool {
        if !loaded { return false }
        // Already showing: reading it again would lose what has not been saved yet.
        if id == state.conversationId { return true }
        guard let saved = (try? store.chat(id)) ?? nil, state.waitingFor == nil, running.isEmpty else { return false }
        chat += 1
        state = saved
        return true
    }

    /// Removes one saved chat for good. False if the phone could not do it.
    func delete(_ id: Int) -> Bool {
        do { try store.delete(id) } catch { return false }
        if state.conversationId == id { leaveDeletedChat() }
        return true
    }

    /// Removes every chat for good, including the one showing. False if the phone could not.
    func deleteAll() -> Bool {
        do { try store.deleteAll() } catch { return false }
        leaveDeletedChat()
        return true
    }

    private func leaveDeletedChat() {
        chat += 1
        state = ChatState()
    }

    private func save() {
        if state.messages.isEmpty { return }
        do {
            let number = try store.save(state)
            state.conversationId = number
            state.unsaved = false
        } catch {
            state.unsaved = true
        }
    }
}
