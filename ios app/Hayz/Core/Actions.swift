// Checking what the AI suggests before anything is done, and who a call or message is for.
// Mirrors android/.../actions/PhoneAction.kt, CardState.kt, Asking.kt, AppMatch.kt and
// contacts/ContactMatch.kt.

import Foundation

/// Something the phone can do, with every detail already checked.
enum PhoneAction: Equatable {
    case timer(seconds: Int, label: String?)
    case alarm(hour: Int, minute: Int, label: String?)
    case openApp(name: String)
    case directions(destination: String)
    /// Kept by Hayz itself, on the phone.
    case note(text: String)
    case call(name: String)
    case textMessage(name: String, body: String)
    case whatsApp(name: String, body: String)
    case calendarEvent(title: String, start: Date, end: Date, location: String?)
    /// Kept by Hayz itself, on the phone, with an alert at its time.
    case reminder(text: String, at: Date)

    /// The person a call or message is for.
    var contactName: String? {
        switch self {
        case let .call(name), let .textMessage(name, _), let .whatsApp(name, _): return name
        default: return nil
        }
    }
}

// The details each tool may carry (docs/03-AI-AND-MEMORY.md §3). Anything else is refused.
private let allowedArguments: [String: Set<String>] = [
    "set_timer": ["seconds", "label"],
    "set_alarm": ["hour", "minute", "label"],
    "open_app": ["name"],
    "open_navigation": ["destination"],
    "create_calendar_event": ["title", "start", "end", "location"],
    "create_note": ["text"],
    "create_reminder": ["text", "at"],
    "call_contact": ["name"],
    "send_sms": ["name", "body"],
    "whatsapp_message": ["name", "body"],
]

/// What an iPhone app can carry out. Timers and alarms need iOS 26 (AlarmKit); on older phones the
/// card says so when you answer it.
let iPhoneTools: Set<String> = Set(allowedArguments.keys)

/// The action a suggestion asks for, or nil if it cannot be run: not built yet, a detail missing,
/// extra or out of range, or a time that has passed.
func phoneAction(of suggestion: Suggestion, now: Date) -> PhoneAction? {
    guard let allowed = allowedArguments[suggestion.tool] else { return nil }
    let args = suggestion.args
    if !Set(args.keys).isSubset(of: allowed) { return nil }

    func whole(_ name: String, _ range: ClosedRange<Int>) -> Int? {
        args[name].flatMap { Int($0) }.flatMap { range.contains($0) ? $0 : nil }
    }
    func words(_ name: String, _ most: Int) -> String? {
        guard let text = args[name].map(tidied), !text.isEmpty, characters(text) <= most else { return nil }
        return text
    }
    // A detail that may be left out must still be a good one if it is there.
    func badOptional(_ name: String, _ most: Int) -> Bool { args[name] != nil && words(name, most) == nil }

    switch suggestion.tool {
    case "set_timer":
        guard let seconds = whole("seconds", 1...86_400), !badOptional("label", 80) else { return nil }
        return .timer(seconds: seconds, label: words("label", 80))
    case "set_alarm":
        guard let hour = whole("hour", 0...23), let minute = whole("minute", 0...59), !badOptional("label", 80)
        else { return nil }
        return .alarm(hour: hour, minute: minute, label: words("label", 80))
    case "open_app": return words("name", 60).map { .openApp(name: $0) }
    case "open_navigation": return words("destination", 200).map { .directions(destination: $0) }
    case "create_note": return words("text", maxNoteChars).map { .note(text: $0) }
    case "create_reminder":
        guard let text = words("text", maxReminderChars), let at = args["at"].flatMap(parseOffsetTime), at > now
        else { return nil }
        return .reminder(text: text, at: at)
    case "call_contact": return words("name", 80).map { .call(name: $0) }
    case "send_sms":
        guard let name = words("name", 80), let body = words("body", 500) else { return nil }
        return .textMessage(name: name, body: body)
    case "whatsapp_message":
        guard let name = words("name", 80), let body = words("body", 1_000) else { return nil }
        return .whatsApp(name: name, body: body)
    default:
        guard let title = words("title", 200),
              let start = args["start"].flatMap(parseOffsetTime), let end = args["end"].flatMap(parseOffsetTime),
              start > now, end > start, !badOptional("location", 200) else { return nil }
        return .calendarEvent(title: title, start: start, end: end, location: words("location", 200))
    }
}

/// What a suggestion's card offers.
enum CardState: Equatable {
    case ask
    /// Never answered, and the app has been restarted since.
    case expired
    case notBuilt
    /// A detail is missing or wrong, or its time has passed.
    case unusable
    case answered(ActionStatus)
}

/// `live` is true if the suggestion arrived since the app was started.
func cardState(_ suggestion: Suggestion, live: Bool, now: Date, canRun: Set<String> = iPhoneTools) -> CardState {
    if suggestion.status != .waiting { return .answered(suggestion.status) }
    if !canRun.contains(suggestion.tool) { return .notBuilt }
    if !live { return .expired }
    return phoneAction(of: suggestion, now: now) == nil ? .unusable : .ask
}

/// Opening an app or the map changes nothing, so it happens without a question (F-10).
func runsAtOnce(_ tool: String) -> Bool { tool == "open_app" || tool == "open_navigation" }

// MARK: - People

/// One phone number of one person. `kind` is for example "Mobile".
struct Contact: Equatable, Hashable {
    let name: String
    let number: String
    let kind: String?
}

enum Lookup: Equatable {
    /// Hayz may not read the contacts.
    case noPermission
    /// Everyone the name may mean; empty if nobody.
    case found([Contact])

    var single: Contact? {
        if case let .found(people) = self, people.count == 1 { return people[0] }
        return nil
    }
}

private func nameWords(_ name: String) -> [String] {
    name.lowercased()
        .replacingOccurrences(of: #"[^\p{L}\p{M}\p{N}]+"#, with: " ", options: .regularExpression)
        .split(separator: " ").map(String.init)
}

private func digitsOf(_ number: String) -> String {
    String(number.compactMap { $0.wholeNumberValue.map { Character(String($0)) } })
}

/// Who a spoken or typed name may mean. People named exactly that come first; failing that, everyone
/// with all those words in their name; failing that, with words starting that way. Nobody is guessed.
func matchContacts(_ wanted: String, _ all: [Contact]) -> [Contact] {
    let asked = nameWords(wanted)
    if asked.isEmpty { return [] }
    var found = all.filter { nameWords($0.name) == asked }
    if found.isEmpty {
        found = all.filter { contact in asked.allSatisfy { nameWords(contact.name).contains($0) } }
    }
    if found.isEmpty {
        found = all.filter { contact in
            asked.allSatisfy { part in nameWords(contact.name).contains { $0.hasPrefix(part) } }
        }
    }
    // The same line however it is written: the last ten digits.
    var seen: Set<String> = []
    return found.filter { seen.insert(String(digitsOf($0.number).suffix(10))).inserted }
}

/// The last two digits, read back so the right number is confirmed (D-034).
func numberEnding(_ number: String) -> String { String(digitsOf(number).suffix(2)) }

/// The number with its country code as digits only, for WhatsApp. An iPhone app cannot safely guess
/// a missing country code, so a number without "+" or "00" gives nil.
func internationalDigits(_ number: String) -> String? {
    let text = tidied(number)
    var digits = digitsOf(text)
    if text.hasPrefix("+") {
        // Nothing to add.
    } else if digits.hasPrefix("00") {
        digits.removeFirst(2)
    } else {
        return nil
    }
    return digits.isEmpty ? nil : digits
}

// MARK: - Apps

enum AppMatch: Equatable {
    case one(String)
    case several
    case none
}

/// Only letters, marks and digits, in small letters, so "You Tube" means YouTube.
private func plainName(_ name: String) -> String {
    name.lowercased().replacingOccurrences(of: #"[^\p{L}\p{M}\p{Nd}]+"#, with: "", options: .regularExpression)
}

/// An app with exactly this name, or else the only one whose name starts with it. Never a guess.
func matchApp(_ name: String, _ labels: [String]) -> AppMatch {
    let wanted = plainName(name)
    if wanted.isEmpty { return .none }
    var found = labels.filter { plainName($0) == wanted }
    if found.isEmpty { found = labels.filter { plainName($0).hasPrefix(wanted) } }
    switch found.count {
    case 0: return .none
    case 1: return .one(found[0])
    default: return .several
    }
}

/// An iPhone app cannot list the other apps, so Hayz knows how to open only these.
let openableApps: [(name: String, link: String)] = [
    ("YouTube", "youtube://"), ("Spotify", "spotify://"), ("WhatsApp", "whatsapp://"),
    ("Instagram", "instagram://"), ("Facebook", "fb://"), ("Telegram", "tg://"), ("Snapchat", "snapchat://"),
    ("Netflix", "nflx://"), ("X", "twitter://"), ("Gmail", "googlegmail://"), ("Google Maps", "comgooglemaps://"),
    ("Maps", "maps://"), ("Calendar", "calshow://"), ("Music", "music://"), ("Photos", "photos-redirect://"),
    ("Messages", "sms:"), ("Mail", "message://"),
]

// MARK: - Saying it aloud

/// What to say aloud about a suggestion that came from a spoken request.
enum Ask: Equatable {
    /// Read it back and listen for a yes.
    case confirm(PhoneAction, Contact?)
    /// More than one person or number fits: they are chosen on the screen.
    case several
    case nobody(String)
    case needsContacts
}

/// The first suggestion that waits for a yes, or nil if none does.
func firstToAsk(_ suggestions: [Suggestion], now: Date) -> Int? {
    suggestions.firstIndex { !runsAtOnce($0.tool) && cardState($0, live: true, now: now) == .ask }
}

/// A call or message is confirmed only once exactly one number is known (FR-17).
func askFor(_ action: PhoneAction, _ lookup: Lookup?) -> Ask {
    guard let name = action.contactName else { return .confirm(action, nil) }
    guard case let .found(people)? = lookup else { return .needsContacts }
    switch people.count {
    case 0: return .nobody(name)
    case 1: return .confirm(action, people[0])
    default: return .several
    }
}
