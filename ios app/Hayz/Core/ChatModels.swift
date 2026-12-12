// The chat on the screen. Plain Foundation, so it is tested on a computer.
// Mirrors android/.../chat/ChatModels.kt, ChatState.kt and ChatText.kt.

import Foundation

enum Role: String, Codable { case user = "USER", assistant = "ASSISTANT" }

/// One message as the server wants it. `photo` is a JPEG sent with the newest message only (D-061).
struct Turn: Equatable {
    let role: Role
    let text: String
    var photo: Data? = nil
}

/// What became of a suggestion. `waiting` until you answer. `handed`: another app is ready and you
/// press the last button there.
enum ActionStatus: String, Codable, CaseIterable {
    case waiting = "WAITING", done = "DONE", handed = "HANDED", unconfirmed = "UNCONFIRMED"
    case dismissed = "DISMISSED", noApp = "NO_APP", notFound = "NOT_FOUND", several = "SEVERAL"
    case noNumber = "NO_NUMBER", failed = "FAILED"
}

/// Something the AI proposes the phone could do. Nothing runs without the phone checking it again.
struct Suggestion: Equatable, Codable {
    let tool: String
    let args: [String: String]
    var status: ActionStatus = .waiting
}

/// Why a message got no reply (docs/09-SCREEN-PLAN.md §5).
enum ChatFailure: Equatable {
    case unreachable, aiNotAnswering, quota, blocked
    case tooMany(retryAfterSeconds: Int)
    case notSetUp, other
    /// The app closed before a reply came.
    case interrupted
    /// The AI switch is off, so nothing was sent.
    case aiOff
    /// A request to remember something. It stays on the phone and is never sent (D-046).
    case keptOnPhone
}

/// One message on the screen. `createdAt` is milliseconds since 1970. `local` is true for a command
/// handled on the phone and its answer ("local only", docs/02-FEATURES.md §1): they are never sent to
/// the AI. `photo` is a JPEG to ask about (D-061), kept only in memory while it is being sent.
struct ChatMessage: Equatable, Identifiable {
    let id: Int
    let role: Role
    var text: String
    var suggestions: [Suggestion] = []
    var failure: ChatFailure? = nil
    var createdAt: Int64 = 0
    var local = false
    var photo: Data? = nil
}

enum ChatResult: Equatable {
    case reply(text: String, suggestions: [Suggestion], provider: String)
    case failed(ChatFailure)
}

/// - waitingFor: the message a reply is awaited for.
/// - conversationId: its number in the phone's storage, or 0 before it is first saved.
/// - latestFailure: a failure that has just happened, for the cat.
struct ChatState: Equatable {
    var messages: [ChatMessage] = []
    var waitingFor: Int? = nil
    var provider: String? = nil
    var conversationId: Int = 0
    var latestFailure: ChatFailure? = nil
    var unsaved = false

    private var nextId: Int { (messages.map(\.id).max() ?? 0) + 1 }

    /// Adds what the user wrote and starts waiting, unless it must stay on the phone.
    /// Nil if it cannot be sent now.
    func withNewMessage(_ typed: String, at: Int64 = 0, photo: Data? = nil) -> ChatState? {
        let text = tidied(typed)
        if waitingFor != nil || text.isEmpty || !fitsInOneMessage(text) { return nil }
        // A question about a photo is for the AI even if it says "remember".
        let kept: ChatFailure? = photo == nil && asksToRemember(text) ? .keptOnPhone : nil
        let message = ChatMessage(id: nextId, role: .user, text: text, failure: kept, createdAt: at, photo: photo)
        var next = self
        next.messages.append(message)
        next.waitingFor = kept == nil ? message.id : nil
        next.latestFailure = kept
        return next
    }

    /// Adds a command handled on the phone and the phone's answer, both "local only". Nil if the
    /// message cannot be added now.
    func withLocalExchange(_ typed: String, reply: String, suggestions: [Suggestion], at: Int64 = 0) -> ChatState? {
        let text = tidied(typed)
        if waitingFor != nil || text.isEmpty || !fitsInOneMessage(text) { return nil }
        let asked = ChatMessage(id: nextId, role: .user, text: text, createdAt: at, local: true)
        let answer = ChatMessage(id: asked.id + 1, role: .assistant, text: reply, suggestions: suggestions,
                                 createdAt: at, local: true)
        var next = self
        next.messages += [asked, answer]
        next.latestFailure = nil
        return next
    }

    /// Adds a further answer from the phone, for example after Undo.
    func withLocalReply(_ reply: String, at: Int64 = 0) -> ChatState {
        var next = self
        next.messages.append(ChatMessage(id: nextId, role: .assistant, text: reply, createdAt: at, local: true))
        return next
    }

    func suggestion(_ messageId: Int, _ index: Int) -> Suggestion? {
        guard let message = messages.first(where: { $0.id == messageId }),
              message.suggestions.indices.contains(index) else { return nil }
        return message.suggestions[index]
    }

    /// Records what became of one suggestion.
    func answeredSuggestion(_ messageId: Int, _ index: Int, _ status: ActionStatus) -> ChatState {
        var next = self
        if let m = next.messages.firstIndex(where: { $0.id == messageId }),
           next.messages[m].suggestions.indices.contains(index) {
            next.messages[m].suggestions[index].status = status
        }
        return next
    }

    /// Sends a failed message again, as the newest one.
    func retrying(_ id: Int, at: Int64 = 0) -> ChatState? {
        guard waitingFor == nil,
              var again = messages.first(where: { $0.id == id && $0.failure != nil }),
              again.failure != .keptOnPhone else { return nil }
        again.failure = nil
        again.createdAt = at
        var next = self
        next.messages.removeAll { $0.id == id }
        next.messages.append(again)
        next.waitingFor = id
        next.latestFailure = nil
        return next
    }

    func answered(_ id: Int, _ result: ChatResult, at: Int64 = 0) -> ChatState {
        if waitingFor != id { return self }
        var next = self
        next.waitingFor = nil
        switch result {
        case let .reply(text, suggestions, provider):
            // Answered, a photo is let go: it is only kept while it may still need sending again.
            if let m = next.messages.firstIndex(where: { $0.id == id }) { next.messages[m].photo = nil }
            next.messages.append(
                ChatMessage(id: nextId, role: .assistant, text: text, suggestions: suggestions, createdAt: at))
            next.provider = provider
        case let .failed(failure):
            if let m = next.messages.firstIndex(where: { $0.id == id }) { next.messages[m].failure = failure }
            next.latestFailure = failure
        }
        return next
    }
}

/// Whether a Retry button can help with this failure. Never while AI is off.
func canRetry(_ failure: ChatFailure, setUp: Bool, aiOn: Bool = true) -> Bool {
    guard aiOn else { return false }
    switch failure {
    case .quota, .blocked, .keptOnPhone: return false
    case .notSetUp: return setUp
    default: return true
    }
}

// MARK: - Turning chat facts into what the screen shows

let maxMessageChars = 4000
private let counterFrom = 3500

func tidied(_ text: String) -> String { text.trimmingCharacters(in: .whitespacesAndNewlines) }

/// The server counts characters, so an emoji is one.
func characters(_ text: String) -> Int { text.unicodeScalars.count }

func fitsInOneMessage(_ typed: String) -> Bool { characters(tidied(typed)) <= maxMessageChars }

private func grouped(_ number: Int) -> String {
    let format = NumberFormatter()
    format.locale = Locale(identifier: "en_US")
    format.numberStyle = .decimal
    return format.string(from: NSNumber(value: number)) ?? "\(number)"
}

/// "3,500 / 4,000" when a message is getting long, otherwise nil.
func counterFor(_ typed: String) -> String? {
    let count = characters(tidied(typed))
    return count < counterFrom ? nil : "\(grouped(count)) / \(grouped(maxMessageChars))"
}

enum WaitUnit: Equatable { case seconds, minutes, hours }

struct Wait: Equatable {
    let amount: Int
    let unit: WaitUnit
}

/// How long to wait, rounded up so trying then really works.
func waitFor(_ seconds: Int) -> Wait {
    if seconds < 60 { return Wait(amount: seconds, unit: .seconds) }
    if seconds < 3600 { return Wait(amount: (seconds + 59) / 60, unit: .minutes) }
    return Wait(amount: (seconds / 3600) + (seconds % 3600 == 0 ? 0 : 1), unit: .hours)
}

/// One line of a suggestion card.
enum Detail: Equatable {
    case words(String)
    case duration(hours: Int, minutes: Int, seconds: Int)
}

/// An ISO 8601 time with its offset, or nil.
func parseOffsetTime(_ text: String) -> Date? {
    let pattern = #"^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}(:\d{2}(\.\d{1,9})?)?(Z|[+-]\d{2}(:?\d{2})?(:\d{2})?)$"#
    guard text.range(of: pattern, options: .regularExpression) != nil else { return nil }
    let withoutFraction = text.replacingOccurrences(of: #"\.\d+"#, with: "", options: .regularExpression)
    let format = DateFormatter()
    format.locale = Locale(identifier: "en_US_POSIX")
    format.isLenient = false
    for shape in ["yyyy-MM-dd'T'HH:mm:ssXXXXX", "yyyy-MM-dd'T'HH:mmXXXXX", "yyyy-MM-dd'T'HH:mm:ssX", "yyyy-MM-dd'T'HH:mmX"] {
        format.dateFormat = shape
        if let date = format.date(from: withoutFraction) { return date }
    }
    return nil
}

/// The time as it was written (in its own offset), for example "4 Dec 2026, 15:00".
private func readableTime(_ text: String) -> String {
    guard parseOffsetTime(text) != nil else { return text }
    let parser = DateFormatter()
    parser.locale = Locale(identifier: "en_US_POSIX")
    parser.timeZone = TimeZone(identifier: "UTC")
    parser.dateFormat = "yyyy-MM-dd'T'HH:mm"
    guard let local = parser.date(from: String(text.prefix(16))) else { return text }
    parser.dateFormat = "d MMM yyyy, HH:mm"
    return parser.string(from: local)
}

/// Everything the AI proposed, so nothing about a suggestion is hidden.
func detailsOf(_ suggestion: Suggestion) -> [Detail] {
    let args = suggestion.args
    var clock: [Detail] = []
    if suggestion.tool == "set_alarm", let hour = args["hour"].flatMap({ Int($0) }),
       let minute = args["minute"].flatMap({ Int($0) }) {
        clock = [.words(String(format: "%02d:%02d", hour, minute))]
    }
    // A fixed order, because a dictionary has none.
    let order = ["name", "title", "text", "body", "destination", "seconds", "hour", "minute", "start", "end", "at", "location", "label"]
    let rest = args.keys
        .filter { clock.isEmpty || ($0 != "hour" && $0 != "minute") }
        .sorted { (order.firstIndex(of: $0) ?? order.count, $0) < (order.firstIndex(of: $1) ?? order.count, $1) }
        .map { name -> Detail in
            let value = args[name] ?? ""
            if name == "seconds", let seconds = Int(value) {
                return .duration(hours: seconds / 3600, minutes: seconds % 3600 / 60, seconds: seconds % 60)
            }
            if ["at", "start", "end"].contains(name) { return .words(readableTime(value)) }
            return .words(value)
        }
    return clock + rest
}
