// The shapes of POST /v1/chat (docs/05-ARCHITECTURE.md §5) and the server's size limits (§6).
// Mirrors android/.../chat/ChatJson.kt and History.kt.

import Foundation

/// The only actions version 1 knows (AI spec §3). Anything else is dropped.
let knownTools: Set<String> = [
    "open_app", "set_alarm", "set_timer", "create_reminder", "create_note", "open_navigation",
    "create_calendar_event", "call_contact", "send_sms", "whatsapp_message",
]
private let maxSuggestions = 3

private let maxTurns = 20
private let maxTotalChars = 12_000
private let maxBodyBytes = 64 * 1024

// Longer than any real value, so the size check holds for whatever time and id are sent.
private let longestTime = "0000-00-00T00:00:00.000000000+00:00"
private let longestId = "00000000-0000-0000-0000-000000000000"

func chatRequestBody(_ turns: [Turn], clientTime: String, requestId: String) -> Data {
    var body: [String: Any] = [
        "messages": turns.map { ["role": $0.role == .user ? "user" : "assistant", "text": $0.text] },
        "client_time": clientTime,
        "request_id": requestId,
    ]
    // The newest message's photo, if it has one (D-061).
    if let photo = turns.last?.photo {
        body["image"] = ["mime_type": "image/jpeg", "data": photo.base64EncodedString()]
    }
    return (try? JSONSerialization.data(withJSONObject: body, options: [.sortedKeys, .withoutEscapingSlashes])) ?? Data()
}

/// A JSON value written as the plain text an action detail is kept as.
private func plain(_ value: Any) -> String {
    if let text = value as? String { return text }
    if let number = value as? NSNumber {
        if CFGetTypeID(number) == CFBooleanGetTypeID() { return number.boolValue ? "true" : "false" }
        return number.stringValue
    }
    let data = try? JSONSerialization.data(withJSONObject: value, options: [.sortedKeys])
    return data.flatMap { String(data: $0, encoding: .utf8) } ?? ""
}

/// A good answer, or nil if it is not the shape the server promises. The server cannot say that
/// something was already done: every suggestion starts as waiting.
func parseReply(_ body: Data) -> ChatResult? {
    guard let root = (try? JSONSerialization.jsonObject(with: body)) as? [String: Any],
          let text = root["reply"] as? String,
          let provider = root["provider"] as? String,
          let actions = root["actions"] as? [Any] else { return nil }
    let suggestions: [Suggestion] = actions.compactMap { action in
        guard let fields = action as? [String: Any],
              let tool = fields["tool"] as? String, knownTools.contains(tool),
              let args = fields["args"] as? [String: Any] else { return nil }
        return Suggestion(tool: tool, args: args.filter { !($0.value is NSNull) }.mapValues(plain))
    }
    return .reply(text: text, suggestions: Array(suggestions.prefix(maxSuggestions)), provider: provider)
}

/// Why the server refused, from its status and error code.
func parseRefusal(status: Int, body: Data) -> ChatFailure {
    let root = (try? JSONSerialization.jsonObject(with: body)) as? [String: Any]
    let error = root?["error"] as? [String: Any]
    switch error?["code"] as? String {
    case "provider_unavailable": return .aiNotAnswering
    case "provider_quota": return .quota
    case "provider_blocked": return .blocked
    default: break
    }
    switch status {
    case 401: return .notSetUp
    case 429:
        let wait = (error?["retry_after"] as? NSNumber)?.intValue
        return .tooMany(retryAfterSeconds: wait.map { max($0, 1) } ?? 60)
    default: return .other
    }
}

private func cut(_ text: String) -> String {
    if characters(text) <= maxMessageChars { return text }
    return String(String.UnicodeScalarView(text.unicodeScalars.prefix(maxMessageChars)))
}

/// Stands for a reply that was only a card. Without it the AI sees its earlier requests unanswered
/// and proposes them again. It carries no details and not what became of them (D-026).
private func cardNote(_ message: ChatMessage) -> String {
    if message.suggestions.isEmpty { return "" }
    let tools = message.suggestions.map(\.tool).joined(separator: ", ")
    return "[Card shown for: \(tools). That request is dealt with.]"
}

/// What to send with a message: the newest turns that fit every limit, oldest first. Messages that
/// failed and empty replies are left out, and the newest message is always kept.
func historyToSend(_ messages: [ChatMessage]) -> [Turn] {
    // Failed messages, and everything handled on the phone, are never sent (docs/03 §4).
    let usable: [Turn] = messages.filter { $0.failure == nil && !$0.local }.compactMap { message in
        let text = message.text.isEmpty ? cardNote(message) : message.text
        return text.isEmpty ? nil : Turn(role: message.role, text: cut(text))
    }.suffix(maxTurns)

    var total = 0
    var count = 0
    for turn in usable.reversed() {
        total += characters(turn.text)
        if total > maxTotalChars { break }
        count += 1
    }
    var kept = Array(usable.suffix(count))
    while kept.count > 1,
          chatRequestBody(kept, clientTime: longestTime, requestId: longestId).count > maxBodyBytes {
        kept.removeFirst()
    }
    // A photo goes with the newest message only, and is left out of the size check above: the server
    // takes larger requests when they carry a photo (D-061).
    if let last = messages.last, last.role == .user, last.failure == nil, !last.local, let photo = last.photo,
       !kept.isEmpty {
        kept[kept.count - 1].photo = photo
    }
    return kept
}
