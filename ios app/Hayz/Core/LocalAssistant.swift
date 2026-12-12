// Carrying out a command the phone understood, and the words of its reply. Replies are in English,
// like the other offline command words (D-015), and short and calm (D-030). Nothing here is sent.
// Mirrors android/.../commands/LocalAssistant.kt and ListReplies.kt, with the iPhone's own limits.

import Foundation

/// A screen a command opens.
enum LocalScreen: Equatable { case notes, reminders, memory, settings, lists, photo }

/// One note, reminder, memory or list item found for "delete …".
struct FoundItem: Equatable {
    let kind: ItemKind
    let id: Int
    let text: String
    var at: Int64? = nil
}

/// What can be undone straight after it was made. `more` holds other items made by the same command;
/// `untick` is true when list items were ticked off, so Undo puts them back instead of deleting them.
struct Undo: Equatable {
    let kind: ItemKind
    let id: Int
    var more: [Int] = []
    var untick = false

    var ids: [Int] { [id] + more }
}

/// The phone's answer to a command. `suggestion` is a call or message card, which still needs your
/// yes (D-016). `toDelete` is deleted only if you tap Delete (D-029). `pending` waits for its answer.
struct LocalReply: Equatable {
    let text: String
    var suggestion: Suggestion? = nil
    var undo: Undo? = nil
    var open: LocalScreen? = nil
    var toDelete: [FoundItem] = []
    var pending: Pending? = nil
}

/// What came of a control.
enum ControlResult: Equatable {
    case done
    /// The battery, as a percentage, and whether it is charging.
    case batteryLevel(percent: Int, charging: Bool)
    /// An iPhone does not let an app do this.
    case notAllowed
    case noTorch
    case failed
}

/// What the phone can do for a command. Each returns nil or false if it could not.
@MainActor
protocol PhoneSide {
    /// Sets an alarm or timer, or opens an app.
    func run(_ action: PhoneAction) async -> ActionStatus
    func addNote(_ text: String) -> Int?
    func addReminder(_ text: String, at: Int64, repeatKind: Repeat) -> Int?
    func addMemory(_ text: String) -> Int?
    func memoriesAbout(_ topic: String) -> [Memory]?
    /// The notes, upcoming reminders and memories that match, or every one of a kind for `all`.
    func find(_ words: String, kind: ItemKind?, all: Bool) -> [FoundItem]?
    /// False if Hayz may not show notifications, so a reminder would go unseen.
    func notificationsAllowed() async -> Bool
    func control(_ control: PhoneControl) async -> ControlResult
    func addListItems(_ list: String, _ items: [String]) -> [Int]?
    func listItems() -> [ListItem]?
    func tickListItems(_ ids: [Int]) -> Bool
    /// Reminders due today, the newest note and open list items, for the brief. Nil if unreadable.
    func briefFacts(_ now: Date, zone: TimeZone) -> BriefFacts?
    func weather() async -> WeatherAnswer
    func setCity(_ city: String) async -> CityAnswer
}

private let maxListed = 5
private let maxRead = 10

private func english(_ shape: String, _ zone: TimeZone) -> DateFormatter {
    let format = DateFormatter()
    format.locale = Locale(identifier: "en_US_POSIX")
    format.timeZone = zone
    format.dateFormat = shape
    format.amSymbol = "AM"
    format.pmSymbol = "PM"
    return format
}

/// "6:00 PM today", "9:00 AM tomorrow", or "8:00 AM on Sat 6 Dec".
func whenWords(_ at: Date, now: Date, zone: TimeZone) -> String {
    english("h:mm a", zone).string(from: at) + " " + dayWords(at, now: now, zone: zone)
}

/// "today", "tomorrow" or "on Sat 6 Dec".
func dayWords(_ at: Date, now: Date, zone: TimeZone) -> String {
    let cal = calendar(zone)
    if cal.isDate(at, inSameDayAs: now) { return "today" }
    if let tomorrow = cal.date(byAdding: .day, value: 1, to: now), cal.isDate(at, inSameDayAs: tomorrow) { return "tomorrow" }
    return "on " + english("EEE d MMM", zone).string(from: at)
}

func durationWords(_ seconds: Int) -> String {
    [(seconds / 3600, "hour"), (seconds % 3600 / 60, "minute"), (seconds % 60, "second")]
        .filter { $0.0 > 0 }
        .map { "\($0.0) \($0.1)\($0.0 == 1 ? "" : "s")" }
        .joined(separator: " ")
}

/// "6:30 AM".
func clockWords(hour: Int, minute: Int) -> String {
    let period = hour < 12 ? "AM" : "PM"
    let twelve = hour % 12 == 0 ? 12 : hour % 12
    return String(format: "%d:%02d %@", twelve, minute, period)
}

private func quoted(_ items: [String]) -> String {
    switch items.count {
    case 0: return ""
    case 1: return items[0]
    case 2: return "\(items[0]) and \(items[1])"
    default: return items.dropLast().joined(separator: ", ") + " and " + items[items.count - 1]
    }
}

/// Carries out `command` and says what happened.
@MainActor
func handle(_ command: LocalCommand, now: Date, zone: TimeZone = .current, phone: PhoneSide) async -> LocalReply {
    switch command {
    case .tellTime: return LocalReply(text: "It’s \(english("h:mm a", zone).string(from: now)).")
    case .tellDate: return LocalReply(text: "It’s \(english("EEEE, d MMMM yyyy", zone).string(from: now)).")
    case .help: return LocalReply(text: helpText)
    case .neverMind: return LocalReply(text: "Okay, dropped it.")
    case .deleteEverything:
        return LocalReply(text: "Delete all data is in Profile, under Privacy & Security. It always needs a tap there.", open: .settings)
    case .showNotes: return LocalReply(text: "Here are your notes.", open: .notes)
    case .showReminders: return LocalReply(text: "Here are your reminders.", open: .reminders)
    case .showMemories: return LocalReply(text: "Here’s what you asked me to remember. It stays on this phone.", open: .memory)
    case let .ask(pending): return LocalReply(text: question(pending), pending: pending)
    case let .openApp(name):
        let words: String
        switch await phone.run(.openApp(name: name)) {
        case .done: words = "Opening \(name)."
        case .notFound: words = "On iPhone, Hayz can open only some apps, and \(name) isn’t one of them."
        case .several: words = "More than one app matches \(name). Try its full name."
        default: words = "That didn’t work. \(name) didn’t open."
        }
        return LocalReply(text: words)
    case let .alarm(hour, minute):
        let status = await phone.run(.alarm(hour: hour, minute: minute, label: nil))
        return LocalReply(text: clockText(status, "Alarm set for \(clockWords(hour: hour, minute: minute))"))
    case let .timer(seconds):
        let status = await phone.run(.timer(seconds: seconds, label: nil))
        return LocalReply(text: clockText(status, "Timer set for \(durationWords(seconds))"))
    case let .note(text): return note(text, phone)
    case let .remind(text, moment, repeatSaid): return await remind(text, moment, repeatSaid, now, zone, phone)
    case let .remember(fact): return remember(fact, phone)
    case let .recall(topic): return recallText(topic, phone)
    case let .delete(words, kind, all): return deletion(words, kind, all, phone, now, zone)
    case let .call(name):
        return LocalReply(text: "Check who it’s for, then say or tap yes.",
                          suggestion: Suggestion(tool: "call_contact", args: ["name": name]))
    case let .text(name, body):
        return LocalReply(text: "Check the message, then say or tap yes. The message opens ready, and you tap Send.",
                          suggestion: Suggestion(tool: "send_sms", args: ["name": name, "body": body]))
    case let .whatsApp(name, body):
        return LocalReply(text: "Check the message. WhatsApp opens with it ready, and you tap Send there.",
                          suggestion: Suggestion(tool: "whatsapp_message", args: ["name": name, "body": body]))
    case let .control(control): return LocalReply(text: controlText(control, await phone.control(control)))
    case let .listAdd(list, items): return listAdd(list, items, phone)
    case let .listRead(list): return listRead(list, phone)
    case let .listTick(list, item): return listTick(list, item, phone)
    case let .listClear(list): return listClear(list, phone)
    case .showLists: return LocalReply(text: "Here are your lists. They stay on this phone.", open: .lists)
    case .brief:
        let weather = await phone.weather()
        return LocalReply(text: briefText(now, zone: zone, facts: phone.briefFacts(now, zone: zone), weather: weather))
    case .weather: return LocalReply(text: weatherText(await phone.weather()))
    case let .setCity(city): return LocalReply(text: cityText(await phone.setCity(city), asked: city))
    case .askPhoto:
        return LocalReply(
            text: "Take or pick a photo, then ask about it. The photo and your question go to Google, like chat, and the photo isn’t kept.",
            open: .photo)
    case .readNotifications:
        return LocalReply(text: "An iPhone doesn’t let apps read other apps’ notifications, so Hayz can’t read your messages aloud here.")
    }
}

private func clockText(_ status: ActionStatus, _ what: String) -> String {
    switch status {
    case .done: return "\(what). It rings even on silent; you can stop it from the lock screen."
    case .noApp: return "Alarms and timers need iOS 26 or newer on iPhone."
    case .dismissed: return "Hayz isn’t allowed to set alarms. You can allow it in the phone’s Settings, under Hayz."
    default: return "That didn’t work. The alarm wasn’t set."
    }
}

private func question(_ pending: Pending) -> String {
    switch pending {
    case .reminderTime: return "What time should I remind you?"
    case let .reminderAmPm(_, hour, _, _, _): return "Is that \(hour) am or \(hour) pm?"
    case .alarmTime: return "What time should the alarm go off?"
    case let .alarmAmPm(hour, _): return "Is that \(hour) am or \(hour) pm?"
    case .timerLength: return "For how long?"
    case .memoryText: return "What should I remember? It stays on this phone."
    case .noteText: return "What should the note say?"
    }
}

@MainActor
private func note(_ text: String, _ phone: PhoneSide) -> LocalReply {
    if !fitsInANote(text) { return LocalReply(text: "That’s too long for one note (\(maxNoteChars) characters at most).") }
    guard let id = phone.addNote(text) else { return LocalReply(text: "That note couldn’t be saved. Try again.") }
    return LocalReply(text: "Saved in your notes.", undo: Undo(kind: .note, id: id))
}

@MainActor
private func remind(_ text: String, _ moment: Moment, _ repeatSaid: RepeatSaid?, _ now: Date, _ zone: TimeZone,
                    _ phone: PhoneSide) async -> LocalReply {
    guard let words = usableReminder(text) else {
        return LocalReply(text: "That’s too long for a reminder (\(maxReminderChars) characters at most).")
    }
    let kind = repeatSaid?.repeatKind ?? .none
    guard let id = phone.addReminder(words, at: millisOf(moment.at), repeatKind: kind) else {
        return LocalReply(text: "That reminder couldn’t be set. Try again.")
    }
    var lines: [String]
    if let every = repeatWords(kind, first: moment.at, zone: zone) {
        lines = ["Reminder set \(every) at \(english("h:mm a", zone).string(from: moment.at)), starting \(dayWords(moment.at, now: now, zone: zone)): \(words)."]
    } else {
        lines = ["Reminder set for \(whenWords(moment.at, now: now, zone: zone)): \(words)."]
    }
    if await !phone.notificationsAllowed() {
        lines.append("Notifications are off for Hayz, so you won’t be alerted. Allow them on the Reminders screen.")
    }
    return LocalReply(text: lines.joined(separator: " "), undo: Undo(kind: .reminder, id: id))
}

@MainActor
private func remember(_ fact: String, _ phone: PhoneSide) -> LocalReply {
    guard let words = usableMemory(fact) else {
        return LocalReply(text: tidied(fact).isEmpty ? "Nothing to remember."
                          : "That’s too long to remember (\(maxMemoryChars) characters at most).")
    }
    // §5: a password or card number is better not saved, so a spoken or typed one is not.
    if looksSecret(words) {
        return LocalReply(text: "That looks like a password or card number, so I didn’t save it. If you’re sure, add it on the Memory screen.")
    }
    guard let id = phone.addMemory(words) else { return LocalReply(text: "That couldn’t be saved. Try again.") }
    return LocalReply(text: "Saved to memory: \(words)\nIt stays on this phone and is never sent to the AI.",
                      undo: Undo(kind: .memory, id: id))
}

@MainActor
private func recallText(_ topic: String, _ phone: PhoneSide) -> LocalReply {
    guard let found = phone.memoriesAbout(topic) else { return LocalReply(text: "Your memories couldn’t be read.") }
    if found.isEmpty { return LocalReply(text: "Nothing saved about \(topic).") }
    let lines = found.prefix(maxListed).map { "• \($0.text)" }.joined(separator: "\n")
    let more = found.count > maxListed ? "\nAnd \(found.count - maxListed) more on the Memory screen." : ""
    return LocalReply(text: "You asked me to remember:\n\(lines)\(more)")
}

private func kindWord(_ kind: ItemKind) -> String {
    switch kind {
    case .note: return "Note"
    case .reminder: return "Reminder"
    case .memory: return "Memory"
    case .listItem: return "Item"
    }
}

private func itemLine(_ item: FoundItem, _ now: Date, _ zone: TimeZone) -> String {
    let time = item.at.map { " (" + whenWords(dateOf($0), now: now, zone: zone) + ")" } ?? ""
    return "• \(kindWord(item.kind)): \(firstLine(item.text))\(time)"
}

@MainActor
private func deletion(_ words: String, _ kind: ItemKind?, _ all: Bool, _ phone: PhoneSide, _ now: Date,
                      _ zone: TimeZone) -> LocalReply {
    guard let found = phone.find(words, kind: kind, all: all) else {
        return LocalReply(text: "Your saved items couldn’t be read.")
    }
    if found.isEmpty {
        let what: String
        switch kind {
        case .note?: what = "notes"
        case .reminder?: what = "upcoming reminders"
        case .memory?: what = "memories"
        case .listItem?: what = "list items"
        case nil: what = "notes, reminders or memories"
        }
        return LocalReply(text: all ? "There are no \(what)." : "No \(what) match “\(words)”.")
    }
    let lines = found.prefix(maxListed).map { itemLine($0, now, zone) }.joined(separator: "\n")
    let more = found.count > maxListed ? "\nAnd \(found.count - maxListed) more." : ""
    let ask = found.count == 1 ? "Delete this? It can’t be undone." : "Delete these \(found.count)? It can’t be undone."
    return LocalReply(text: "\(ask)\n\(lines)\(more)", toDelete: found)
}

@MainActor
private func listAdd(_ list: String, _ items: [String], _ phone: PhoneSide) -> LocalReply {
    guard let ids = phone.addListItems(list, items), let first = ids.first else {
        return LocalReply(text: "That couldn’t be added. Each item can be \(maxListItemChars) characters at most.")
    }
    return LocalReply(text: "Added \(quoted(Array(items.prefix(ids.count)))) to your \(list) list.",
                      undo: Undo(kind: .listItem, id: first, more: Array(ids.dropFirst())))
}

@MainActor
private func listRead(_ list: String, _ phone: PhoneSide) -> LocalReply {
    guard let items = phone.listItems() else { return LocalReply(text: "Your lists couldn’t be read.") }
    let open = items.filter { $0.list == list && !$0.done }
    if open.isEmpty { return LocalReply(text: "Your \(list) list is empty.") }
    let lines = open.prefix(maxRead).map { "• \($0.text)" }.joined(separator: "\n")
    let more = open.count > maxRead ? "\nAnd \(open.count - maxRead) more on the Lists screen." : ""
    let count = open.count == 1 ? "1 thing" : "\(open.count) things"
    return LocalReply(text: "Your \(list) list has \(count):\n\(lines)\(more)")
}

@MainActor
private func listTick(_ list: String, _ item: String, _ phone: PhoneSide) -> LocalReply {
    guard let items = phone.listItems() else { return LocalReply(text: "Your lists couldn’t be read.") }
    let found = matchingItems(items.filter { $0.list == list }, item)
    if found.isEmpty { return LocalReply(text: "“\(item)” isn’t on your \(list) list.") }
    if found.count > 1 { return LocalReply(text: "More than one item matches: \(quoted(found.map(\.text))). Say the whole item.") }
    if !phone.tickListItems(found.map(\.id)) { return LocalReply(text: "That couldn’t be ticked off. Try on the Lists screen.") }
    return LocalReply(text: "Ticked \(found[0].text) off your \(list) list.",
                      undo: Undo(kind: .listItem, id: found[0].id, untick: true))
}

@MainActor
private func listClear(_ list: String, _ phone: PhoneSide) -> LocalReply {
    guard let items = phone.listItems() else { return LocalReply(text: "Your lists couldn’t be read.") }
    let found = items.filter { $0.list == list }.map { FoundItem(kind: .listItem, id: $0.id, text: $0.text) }
    if found.isEmpty { return LocalReply(text: "Your \(list) list is already empty.") }
    let shown = found.prefix(maxRead).map { "• \($0.text)" }.joined(separator: "\n")
    let more = found.count > maxRead ? "\nAnd \(found.count - maxRead) more." : ""
    let ask = found.count == 1 ? "Delete the 1 item on your \(list) list?" : "Delete all \(found.count) items on your \(list) list?"
    return LocalReply(text: "\(ask) It can’t be undone.\n\(shown)\(more)", toDelete: found)
}

/// The phone's answer once a control was tried, with what an iPhone allows.
func controlText(_ control: PhoneControl, _ result: ControlResult) -> String {
    switch result {
    case let .batteryLevel(percent, charging): return "The battery is at \(percent)%" + (charging ? ", and charging." : ".")
    case .noTorch: return "This phone has no torch I can use."
    case .notAllowed:
        switch control {
        case .volume: return "An iPhone doesn’t let apps change the volume. Use the side buttons or Control Centre."
        case .ringer: return "An iPhone doesn’t let apps switch silent mode. Use the switch or Action button on the side, or Control Centre."
        case .bluetooth: return "An iPhone only lets you switch Bluetooth yourself, in Control Centre or Settings."
        case .wifi: return "An iPhone only lets you switch Wi-Fi yourself, in Control Centre or Settings."
        default: return "An iPhone doesn’t let apps do that."
        }
    case .failed:
        switch control {
        case .torch: return "The torch couldn’t be switched. The camera may be in use."
        case .media: return "The Music app didn’t answer. On iPhone, Hayz can only work Apple’s Music app."
        case .battery: return "This phone didn’t say how much battery is left."
        default: return "That didn’t work on this phone."
        }
    case .done:
        switch control {
        case let .torch(on): return on ? "Torch on." : "Torch off."
        // The phone can't tell whether the music app acted on the button, so the reply doesn't claim it.
        case let .media(key):
            switch key {
            case .play: return "Asked the Music app to play."
            case .pause: return "Asked the Music app to pause."
            case .next: return "Asked the Music app for the next track."
            case .previous: return "Asked the Music app for the previous track."
            }
        default: return "Done."
        }
    }
}

/// The reply after Undo.
func undoneText(_ kind: ItemKind, done: Bool, untick: Bool = false) -> String {
    if !done { return "That couldn’t be undone. You can change it on its screen." }
    switch kind {
    case .note: return "Undone. The note is gone."
    case .reminder: return "Undone. The reminder is cancelled."
    case .memory: return "Undone. That memory is gone."
    case .listItem: return untick ? "Undone. It’s back on the list." : "Undone. Taken off the list."
    }
}

/// The reply after "delete …" was answered.
func deletedText(_ count: Int, failed: Int) -> String {
    if count == 0 && failed == 0 { return "Kept. Nothing was deleted." }
    if failed > 0 { return "\(failed) couldn’t be deleted. Try again on its screen." }
    return count == 1 ? "Deleted." : "Deleted all \(count)."
}

let helpText = """
    Things I can do on this phone, even offline:
    • “What time is it” or “what’s the date”
    • “Open YouTube”
    • “Set an alarm for 6:30 am” or “set a timer for 10 minutes”
    • “Note buy milk” or “show my notes”
    • “Remind me to call Mum at 6 pm tomorrow” or “show my reminders”
    • “Remind me every Monday at 9 am to pay rent”
    • “Remember I parked on level 3” or “what do you remember about parking”
    • “Add milk and eggs to my shopping list” or “what’s on my shopping list”
    • “Good morning” for your brief, or “what’s the weather”
    • “Torch on”, “battery”, “play music” or “next song”
    • “Delete the note about milk” or “forget parking”
    • “Call Ali”, “text Ali saying I’m late”, “WhatsApp Sara saying hi”
    Anything else goes to the AI when it’s on.
    """
