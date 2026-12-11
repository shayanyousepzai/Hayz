// The phone's own command list (docs/02-FEATURES.md §1 and §3). It is checked before anything is
// sent: a match is handled on the phone, nothing is sent, and the turn is marked "local only".
// Commands are in English first (D-015); the "remember" phrases work in all five languages.
// Text that only partly matches is not run: it goes to the AI as usual.
// Mirrors android/.../commands/OfflineRouter.kt, MoreCommands.kt and PhoneControls.kt. Change both together.

import Foundation

/// Something a memory, note or reminder search can be narrowed to.
enum ItemKind: String, Codable, Equatable { case note, reminder, memory, listItem }

/// A setting or player button the phone can work itself.
enum PhoneControl: Equatable {
    case torch(on: Bool)
    /// `percent` is only used for `.set`. Volume means the media volume.
    case volume(VolumeChange, percent: Int = 0)
    case ringer(RingerMode)
    case battery
    case wifi
    case bluetooth
    /// A button on whatever is playing music.
    case media(MediaKey)
}

enum VolumeChange: Equatable { case up, down, max, mute, unmute, set }
enum RingerMode: Equatable { case silent, vibrate, ring }
enum MediaKey: Equatable { case play, pause, next, previous }

/// A command the phone understood.
enum LocalCommand: Equatable {
    case tellTime, tellDate, help
    case openApp(String)
    case alarm(hour: Int, minute: Int)
    case timer(seconds: Int)
    case note(String)
    case showNotes
    case remind(text: String, moment: Moment, repeatSaid: RepeatSaid?)
    case showReminders
    case remember(String)
    case showMemories
    case recall(String)
    /// Shows what matches and asks before anything is deleted (OC-11). `all` matches every item.
    case delete(words: String, kind: ItemKind?, all: Bool)
    /// "Delete all data" always needs a tap in Profile (D-034).
    case deleteEverything
    case call(String)
    case text(name: String, body: String)
    case whatsApp(name: String, body: String)
    /// A setting or the music player, worked on the phone.
    case control(PhoneControl)
    case listAdd(list: String, items: [String])
    case listRead(String)
    case showLists
    /// Ticks an item off a list.
    case listTick(list: String, item: String)
    /// Shows a list's items and asks before deleting them.
    case listClear(String)
    /// The morning brief: the date, the weather, today's reminders, lists and newest note.
    case brief
    case weather
    /// The city the weather is for. Only its name is sent, to the weather service.
    case setCity(String)
    /// Opens the camera or photo picker, to ask the AI about a photo.
    case askPhoto
    /// Reading other apps' messages aloud. An iPhone does not allow it; the reply says so.
    case readNotifications
    /// A detail is missing; the reply asks for it and `pending` waits for the answer.
    case ask(Pending)
    /// "Never mind" while a question was waiting.
    case neverMind
}

/// A question the phone asked, waiting for its answer in the next message.
enum Pending: Equatable {
    /// "Remind me to …" with no time: "What time?"
    case reminderTime(text: String, day: Day, repeatSaid: RepeatSaid?)
    /// "Remind me … at 6": "6 am or 6 pm?"
    case reminderAmPm(text: String, hour: Int, minute: Int, day: Day, repeatSaid: RepeatSaid?)
    /// "Set an alarm" with no time.
    case alarmTime
    /// "Set an alarm for 6": "6 am or 6 pm?"
    case alarmAmPm(hour: Int, minute: Int)
    /// "Set a timer" with no length: "For how long?"
    case timerLength
    /// "Remember" with nothing after it: "What should I remember?"
    case memoryText
    /// "Take a note" with nothing after it.
    case noteText
}

// Calling and polite words before a command, and polite words or marks after it.
private let lead = Pattern(
    #"^[^\p{L}\p{N}]*(?:(?:hey|hi|ok|okay)[\s,]+)?(?:(?:hayz|haze|hays|hayes)\b\.?[\s,]*)?"#
        + #"(?:(?:please|pls|plz|kindly|just|can you|could you|will you|would you)[\s,]+)*"#)
private let tail = Pattern(#"[\s,]*(?:please|pls|plz|thanks|thank you)?[\s.!?,۔،।؟]*$"#)
private let spaces = Pattern(#"\s+"#)

private let timeAsk = Pattern(#"^(?:what(?:'s| is) the time|what time is it(?: now)?|time|the time|tell me the time|current time)$"#)
private let dateAsk = Pattern(
    #"^(?:what(?:'s| is) (?:the date|today'?s date|the day)(?: today)?|what day is (?:it|today)(?: today)?|today'?s date|the date|date)$"#)
private let helpAsk = Pattern(#"^(?:help|commands|what can you do|what can i say|what do you do)$"#)

private let showNotes = Pattern(#"^(?:show|open|see|list|view)?\s*(?:me\s+)?(?:all\s+)?(?:my\s+)?notes$"#)
private let showReminders = Pattern(
    #"^(?:(?:show|open|see|list|view)\s+(?:me\s+)?(?:all\s+)?(?:my\s+)?reminders|my reminders|reminders|what are my reminders)$"#)
private let showMemories = Pattern(
    #"^(?:(?:show|open|see|list|view)\s+(?:me\s+)?(?:all\s+)?(?:my\s+)?(?:memory|memories)|my memories|memories|"#
        + #"what do you remember(?: about me)?|what have you remembered|what do you know about me)$"#)
private let recall = Pattern(#"^(?:what do you remember about|do you remember|what did i (?:ask you to )?remember about)\s+(?<topic>.+?)\??$"#)

private let notePattern = Pattern(
    #"^(?:(?:take|make|add|write|save)\s+(?:a\s+)?note|note(?:\s+down)?|write\s+down|jot\s+down)"#
        + #"(?:\s*(?::|,|-)\s*|\s+(?:that|saying)\s+|\s+)(?<text>.+)$"#)
private let noteEmpty = Pattern(#"^(?:take|make|add|write)\s+(?:a\s+)?note$"#)

private let rememberEnglish = Pattern(
    #"^(?:remember|rmbr|memori[sz]e|don'?t forget|do not forget|never forget)(?:\s+that\b|\s*:)?\s*(?<fact>.*)$"#)
private let rememberLater = Pattern(#"^(?<fact>.+?)[\s,;.!-]*(?:and\s+|please\s+)?(?:remember|don'?t forget)\s+(?:this|that|it)$"#)
private let rememberHinglish = Pattern(#"^(?:ya+d\s*rakh\w*)\s+(?:ki|ke|k)?\s*(?<fact>.+)$"#)
private let rememberHinglishEnd = Pattern(#"^(?<fact>.+?)[\s,]*(?:ye|yeh|isko|is ko|ise)?\s*ya+d\s*rakh\w*$"#)
private let rememberUrdu = Pattern(#"^(?:یاد\s*رکھ\S*)\s+(?:کہ\s+|کے\s+)?(?<fact>.+)$"#, ignoreCase: false)
private let rememberUrduEnd = Pattern(#"^(?<fact>.+?)[\s،,]*(?:یہ\s+|اسے\s+)?یاد\s*رکھ\S*$"#, ignoreCase: false)
private let rememberHindi = Pattern(#"^(?:याद\s*रख\S*)\s+(?:कि\s+|की\s+)?(?<fact>.+)$"#, ignoreCase: false)
private let rememberHindiEnd = Pattern(#"^(?<fact>.+?)[\s,]*(?:यह\s+|ये\s+|इसे\s+)?याद\s*रख\S*$"#, ignoreCase: false)
private let rememberArabic = Pattern(
    #"^(?:(?:من فضلك|رجاء|ارجوك|أرجوك|لو سمحت)\s+)*(?:تذكر(?:ي|وا|ن)?|لا تنس(?:ى|ي|وا)?)(?!\p{L})\s*(?:أن\s+|ان\s+)?(?<fact>.*)$"#,
    ignoreCase: false)

private let remind = Pattern(#"^(?:remind me|set (?:a |me a )?reminder|add (?:a )?reminder|make (?:a )?reminder|reminder)\b[\s:,]*(?<rest>.*)$"#)
private let remindJoin = Pattern(#"^(?:to|about|that|for)\s+(?<text>.+)$"#)
private let remindTimeFirst = Pattern(#"^(?<time>.+?)\s+(?:to|about|that)\s+(?<text>.+)$"#)

private let alarmPattern = Pattern(
    #"^(?:set|make|add|create)?\s*(?:an?\s+)?alarm(?:\s+(?:for|at))?\s*(?<time>.*)$|^wake me(?:\s+up)?\s*(?<time2>.*)$"#)
private let timerPattern = Pattern(
    #"^(?:(?:set|start|make|add|create)\s+)?(?:an?\s+)?timer(?:\s+for)?\s*(?<span>.*)$|"#
        + #"^(?:(?:set|start)\s+)?(?:an?\s+)?(?<span2>\d+[\s-]*(?:hours?|hrs?|minutes?|mins?|seconds?|secs?))\s+timer$"#)

private let deleteAllData = Pattern(#"^(?:delete|erase|wipe|remove)\s+(?:all\s+(?:my\s+)?data|everything|all my data)$"#)
private let deletePattern = Pattern(
    #"^(?<verb>delete|remove|erase|cancel)\s+(?:the\s+|my\s+|a\s+)?(?:(?<all>all)\s+(?:my\s+|the\s+)?)?"#
        + #"(?:(?<kind>notes?|reminders?|memory|memories)\b)?\s*(?:about|saying|called|for|to|that)?\s*(?<words>.*)$"#)
private let forget = Pattern(#"^forget\s+(?:about\s+)?(?:that\s+)?(?<words>.+)$"#)
private let neverMind = Pattern(#"^(?:never ?mind|nevermind|cancel|forget it|stop|no)$"#)

private let openPattern = Pattern(#"^(?:open|launch)\s+(?:the\s+)?(?<app>.+?)(?:\s+app)?$"#)

private let callPattern = Pattern(#"^(?:call|phone|ring|dial)\s+(?<name>[\p{L}][\p{L}\p{M}'. -]*)$"#)
private let textPattern = Pattern(
    #"^(?:text|sms|send (?:an? )?(?:text|sms)(?: message)? to)\s+(?<name>[\p{L}][\p{L}\p{M}'. -]*?)\s*(?::|,|\bsaying\b|\bthat\b)\s*(?<body>.+)$"#)
private let whatsAppPattern = Pattern(
    #"^(?:whatsapp|send (?:a )?whatsapp(?: message)? to|message)\s+(?<name>[\p{L}][\p{L}\p{M}'. -]*?)"#
        + #"(?:\s+on whatsapp)?\s*(?::|,|\bsaying\b|\bthat\b)\s*(?<body>.+)$"#)

private let maxName = 80
private let maxApp = 60
private let maxSms = 500
private let maxWhatsApp = 1_000

/// The command in `typed`, or nil if the phone does not know it and it goes to the AI.
func route(_ typed: String, now: Date, zone: TimeZone = .current, pending: Pending? = nil) -> LocalCommand? {
    let text = spaces.replacing(in: tidied(typed).replacingOccurrences(of: "’", with: "'"), with: " ")
    if text.isEmpty { return nil }
    if let pending, let found = answer(text, pending, now, zone) { return found }
    let core = tidied(tail.replacing(in: lead.replacing(in: text, with: ""), with: ""))
    if core.isEmpty { return nil }
    return memoryCommand(core) ?? everyOther(core, now, zone)
}

/// The "remember" commands, in all five languages (D-015).
private func memoryCommand(_ core: String) -> LocalCommand? {
    if showMemories.fits(core) { return .showMemories }
    if let match = recall.whole(core) { return match.group("topic").map { .recall($0) } }
    if let english = rememberEnglish.whole(core) {
        let fact = english.group("fact").map { trimmed($0, " .,:") } ?? ""
        return fact.isEmpty ? .ask(.memoryText) : .remember(fact)
    }
    for pattern in [rememberLater, rememberHinglish, rememberHinglishEnd, rememberUrdu, rememberUrduEnd,
                    rememberHindi, rememberHindiEnd, rememberArabic] {
        guard let match = pattern.whole(core) else { continue }
        let fact = match.group("fact").map { trimmed($0, " .,،:۔।") } ?? ""
        return fact.isEmpty ? .ask(.memoryText) : .remember(fact)
    }
    return nil
}

private func everyOther(_ core: String, _ now: Date, _ zone: TimeZone) -> LocalCommand? {
    if timeAsk.fits(core) { return .tellTime }
    if dateAsk.fits(core) { return .tellDate }
    if helpAsk.fits(core) { return .help }
    if showNotes.fits(core) { return .showNotes }
    if showReminders.fits(core) { return .showReminders }
    if noteEmpty.fits(core) { return .ask(.noteText) }
    if deleteAllData.fits(core) { return .deleteEverything }
    if let more = moreCommand(core) { return more }
    if let match = remind.whole(core) { return reminder(match.group("rest") ?? "", now, zone) }
    if let match = timerPattern.whole(core) {
        guard let span = match.group("span", "span2") else { return .ask(.timerLength) }
        return secondsIn(span).flatMap { (1...86_400).contains($0) ? .timer(seconds: $0) : nil }
    }
    if let match = alarmPattern.whole(core) {
        guard let words = match.group("time", "time2") else { return .ask(.alarmTime) }
        return alarm(words)
    }
    if let match = notePattern.whole(core) { return match.group("text").map { .note($0) } }
    if let match = deletePattern.whole(core), let found = deletion(match) { return found }
    if let match = forget.whole(core) { return match.group("words").map { .delete(words: $0, kind: .memory, all: false) } }
    // Calls and messages come before "open", and need a whole match (OC-13 to OC-15).
    if let match = whatsAppPattern.whole(core), let found = contactMessage(match, maxWhatsApp) {
        return .whatsApp(name: found.name, body: found.body)
    }
    if let match = textPattern.whole(core), let found = contactMessage(match, maxSms) {
        return .text(name: found.name, body: found.body)
    }
    if let match = callPattern.whole(core) {
        guard let name = match.group("name").map({ trimmed($0, " .") }), characters(name) <= maxName,
              name.lowercased() != "me", !name.lowercased().hasPrefix("me ") else { return nil }
        return .call(name)
    }
    if let match = openPattern.whole(core) {
        guard let app = match.group("app") else { return nil }
        switch app.lowercased() {
        case "notes", "my notes": return .showNotes
        case "reminders", "my reminders": return .showReminders
        case "memory", "memories", "my memories": return .showMemories
        default: return characters(app) <= maxApp ? .openApp(app) : nil
        }
    }
    return nil
}

private func deletion(_ match: Match) -> LocalCommand? {
    let kind: ItemKind?
    switch match.group("kind")?.lowercased().prefix(4) {
    case "note"?: kind = .note
    case "remi"?: kind = .reminder
    case "memo"?: kind = .memory
    default: kind = nil
    }
    let all = match.group("all") != nil
    let words = match.group("words") ?? ""
    // "Cancel" is only about reminders here; "cancel my subscription" is for the AI.
    if match.group("verb")?.lowercased() == "cancel" && kind != .reminder { return nil }
    if all && kind != nil && words.isEmpty { return .delete(words: "", kind: kind, all: true) }
    if !words.isEmpty && (kind != nil || !all) { return .delete(words: words, kind: kind, all: false) }
    return nil
}

private func contactMessage(_ match: Match, _ maxBody: Int) -> (name: String, body: String)? {
    guard let name = match.group("name").map({ trimmed($0, " .") }), let body = match.group("body"),
          characters(name) <= maxName, characters(body) <= maxBody else { return nil }
    return (name, body)
}

// "for 6" has lost its "at", which a bare number needs to be a time.
private func alarm(_ words: String) -> LocalCommand? {
    switch timeIn(words) ?? timeIn("at \(words)") {
    case let .exact(hour, minute, _)?: return .alarm(hour: hour, minute: minute)
    case let .ambiguous(hour, minute, _)?: return .ask(.alarmAmPm(hour: hour, minute: minute))
    case .noTime?: return .ask(.alarmTime)
    // The clock takes a time of day; "in 10 minutes" is a timer.
    case .after?, nil: return nil
    }
}

/// "remind me to <text> at <time> [tomorrow]", "remind me at <time> to <text>", and the like.
private func reminder(_ said: String, _ now: Date, _ zone: TimeZone) -> LocalCommand? {
    if said.isEmpty { return nil }
    // "every day", "every Monday": taken out first, so the rest reads like a one-off reminder.
    let found = repeatIn(said)
    let rest = found?.rest ?? said
    let repeatSaid = found?.said
    if rest.isEmpty { return nil }
    // The time first: "remind me tomorrow at 6 to call mum".
    if let match = remindTimeFirst.whole(rest), let time = timeIn(match.group("time") ?? ""), let text = match.group("text") {
        return reminderAt(text, time, now, zone, repeatSaid: repeatSaid)
    }
    // Only a repeat came before "to": "remind me every day to stretch at 6 pm".
    guard let words = remindJoin.whole(rest)?.group("text") else { return nil }
    // The time last: the longest ending of the words that is only a time.
    let parts = words.split(separator: " ", omittingEmptySubsequences: false).map(String.init)
    if parts.count > 1 {
        for i in 1..<parts.count {
            guard let time = timeIn(parts[i...].joined(separator: " ")) else { continue }
            let text = parts[..<i].joined(separator: " ")
            var start = text
            while let last = start.last, last == "," || last == " " { start.removeLast() }
            return reminderAt(start, time, now, zone, repeatSaid: repeatSaid)
        }
    }
    return .ask(.reminderTime(text: trimmed(words, " .,"), day: .any, repeatSaid: repeatSaid))
}

private func reminderAt(_ text: String, _ time: TimeWords, _ now: Date, _ zone: TimeZone, day: Day = .any,
                        repeatSaid: RepeatSaid? = nil) -> LocalCommand {
    var sure = time
    // "every morning at 8" says am, "every evening at 7" says pm.
    if case let .ambiguous(hour, minute, saidDay) = time, let pm = repeatSaid?.pm {
        sure = choose(hour: hour, minute: minute, day: saidDay, pm: pm)
    }
    switch sure {
    case let .exact(hour, minute, saidDay):
        if let repeatSaid {
            return .remind(text: text, moment: firstRepeat(hour: hour, minute: minute, said: repeatSaid, now: now, zone: zone),
                           repeatSaid: repeatSaid)
        }
        let when = nextMoment(hour: hour, minute: minute, day: saidDay == .any ? day : saidDay, now: now, zone: zone)
        return .remind(text: text, moment: when, repeatSaid: nil)
    case let .after(seconds):
        // "every day in 10 minutes" has no clock time to come back to.
        if repeatSaid != nil { return .ask(.reminderTime(text: text, day: .any, repeatSaid: repeatSaid)) }
        return .remind(text: text, moment: momentAfter(seconds: seconds, now: now, zone: zone), repeatSaid: nil)
    case let .ambiguous(hour, minute, saidDay):
        return .ask(.reminderAmPm(text: text, hour: hour, minute: minute, day: saidDay == .any ? day : saidDay,
                                  repeatSaid: repeatSaid))
    case let .noTime(saidDay):
        return .ask(.reminderTime(text: text, day: saidDay == .any ? day : saidDay, repeatSaid: repeatSaid))
    }
}

private let amWords = Pattern(#"^(?:am|a\.m\.?|morning|in the morning)$"#)
private let pmWords = Pattern(#"^(?:pm|p\.m\.?|evening|in the evening|afternoon|in the afternoon|night|at night|tonight)$"#)

/// The answer to a question the phone asked, or nil if `text` does not answer it.
private func answer(_ text: String, _ pending: Pending, _ now: Date, _ zone: TimeZone) -> LocalCommand? {
    let core = tidied(tail.replacing(in: lead.replacing(in: text, with: ""), with: ""))
    if neverMind.fits(core) { return .neverMind }
    let pm: Bool? = amWords.fits(core) ? false : pmWords.fits(core) ? true : nil
    switch pending {
    case let .reminderAmPm(words, hour, minute, day, repeatSaid):
        if let pm { return reminderAt(words, choose(hour: hour, minute: minute, day: day, pm: pm), now, zone, repeatSaid: repeatSaid) }
        guard let time = timeIn(core) else { return nil }
        if case .noTime = time { return nil }
        return reminderAt(words, time, now, zone, day: day, repeatSaid: repeatSaid)
    case let .reminderTime(words, day, repeatSaid):
        return timeIn(core).map { reminderAt(words, $0, now, zone, day: day, repeatSaid: repeatSaid) }
    case let .alarmAmPm(hour, minute):
        if let pm, case let .exact(h, m, _) = choose(hour: hour, minute: minute, day: .any, pm: pm) {
            return .alarm(hour: h, minute: m)
        }
        return timeIn(core) == nil ? nil : alarm(core)
    case .alarmTime:
        return timeIn(core) == nil ? nil : alarm(core)
    case .timerLength:
        var span = core
        if span.lowercased().hasPrefix("for ") { span.removeFirst(4) }
        return secondsIn(tidied(span)).flatMap { (1...86_400).contains($0) ? .timer(seconds: $0) : nil }
    // Whatever comes next is what to save; "never mind" was handled above.
    case .memoryText: return .remember(core)
    case .noteText: return .note(core)
    }
}

// MARK: - Lists, the brief, the weather, a photo and messages

/// The list used when none is named ("add milk to my list").
let defaultList = "to-do"
/// The longest a list's name may be.
let maxListNameChars = 40

/// A list's name as it is kept: lower case, without "list" at the end, with "todo" and "to do" as
/// "to-do". Nil if it is empty or too long.
func usableListName(_ name: String) -> String? {
    var clean = tidied(name).lowercased()
    if clean.hasSuffix(" list") { clean.removeLast(5) }
    clean = spaces.replacing(in: tidied(clean), with: " ")
    if ["todo", "to do", "to-do", "todos"].contains(clean) { clean = defaultList }
    return !clean.isEmpty && clean.count <= maxListNameChars ? clean : nil
}

private let itemSplit = Pattern(#"\s*,\s*(?:and\s+)?|\s+and\s+|\s*&\s*"#)

/// "milk, eggs and bread" as three items.
func splitItems(_ words: String) -> [String] {
    let marked = itemSplit.replacing(in: words, with: "\u{1F}")
    return marked.split(separator: "\u{1F}").map { trimmed(String($0), " .") }.filter { !$0.isEmpty }
}

// A list's name: one to four words, for example "shopping" or "to do".
private func listName(_ n: Int) -> String { #"(?:(?<name"# + "\(n)" + #">[\p{L}\p{N}'&-]+(?:\s+[\p{L}\p{N}'&-]+){0,3}?)\s+)?"# }
private let the = #"(?:the\s+|my\s+|our\s+)?"#

private let listAdd = Pattern(#"^(?:add|put|write)\s+(?<items>.+?)\s+(?:to|on|onto|in|into)\s+"# + the + listName(1) + "list$")
private let listRead = Pattern(
    #"^(?:what'?s|what is|whats|anything)\s+on\s+"# + the + listName(1) + "list$|"
        + #"^(?:show|read|open|see|view|check|tell me)\s+(?:me\s+)?(?:out\s+)?"# + the + listName(2) + "list$")
private let showLists = Pattern(#"^(?:(?:show|open|see|view)\s+(?:me\s+)?(?:all\s+)?(?:my\s+)?lists|my lists|lists)$"#)
private let listTick = Pattern(
    #"^(?:remove|delete|take|cross|tick|check|strike)(?:\s+off)?\s+(?<item>.+?)\s+(?:off\s+|from\s+|off of\s+|on\s+)"#
        + the + listName(1) + "list$")
private let listClear = Pattern(#"^(?:clear|empty|delete|wipe|erase)\s+"# + the + listName(1) + "list$")

private let briefAsk = Pattern(
    #"^(?:good morning|morning|gm|morning brief|my brief|brief me|daily brief|my day|"#
        + #"what'?s (?:on )?my day(?: look like)?|what does my day look like|what'?s happening today|plan for today|"#
        + #"what'?s (?:the )?plan (?:for )?today)$"#)
private let weatherAsk = Pattern(
    #"^(?:weather|the weather|weather today|today'?s weather|what'?s the weather(?: like)?(?: today)?|"#
        + #"how'?s the weather(?: today)?|what is the weather(?: like)?(?: today)?|weather forecast|forecast|"#
        + #"will it rain(?: today)?|is it going to rain(?: today)?)$"#)
private let setCity = Pattern(
    #"^(?:my (?:weather )?city is|set (?:my )?(?:weather )?city to|change (?:my )?(?:weather )?city to|"#
        + #"(?:set )?(?:the )?weather city(?: is| to)?)\s+(?<city>[\p{L}][\p{L}\p{M}' .,-]{1,59})$"#)
private let setCityUse = Pattern(#"^use\s+(?<city>.+?)\s+for (?:the )?weather$"#)
private let photoAsk = Pattern(
    #"^(?:ask about (?:a |this |my )?(?:photo|picture|pic|image)|look at (?:this|a|my) (?:photo|picture|pic|image)|"#
        + #"(?:take|send|attach|share) (?:a )?(?:photo|picture|pic)|what'?s in (?:this|my|a) (?:photo|picture|pic|image)|"#
        + #"scan (?:this|a) (?:photo|picture|page|document)|read (?:this|a) (?:photo|picture|page|sign))$"#)
private let notificationsAsk = Pattern(
    #"^(?:(?:read|check|show)\s+(?:me\s+)?(?:my\s+)?(?:new\s+)?(?:notifications|messages|texts)(?:\s+(?:out|aloud))?|"#
        + #"(?:any|do i have any)\s+(?:new\s+)?(?:notifications|messages|texts)|what did i miss|"#
        + #"read (?:out )?my (?:new )?(?:notifications|messages)(?: aloud| out)?)$"#)

/// The list a command names; "my list" means `defaultList`. Nil for a name that can't be used.
private func listOf(_ match: Match) -> String? { usableListName(match.group("name1", "name2") ?? defaultList) }

/// The command in `core`, or nil. Checked before the older commands, so "remove milk from my list" is a list.
func moreCommand(_ core: String) -> LocalCommand? {
    if let control = controlIn(core) { return .control(control) }
    if showLists.fits(core) { return .showLists }
    if let match = listAdd.whole(core) {
        guard let list = listOf(match) else { return nil }
        let items = splitItems(match.group("items") ?? "")
        return items.isEmpty ? nil : .listAdd(list: list, items: items)
    }
    if let match = listTick.whole(core) {
        guard let list = listOf(match) else { return nil }
        return match.group("item").map { .listTick(list: list, item: $0) }
    }
    if let match = listClear.whole(core) { return listOf(match).map { .listClear($0) } }
    if let match = listRead.whole(core) { return listOf(match).map { .listRead($0) } }
    if briefAsk.fits(core) { return .brief }
    if weatherAsk.fits(core) { return .weather }
    if let match = setCityUse.whole(core) ?? setCity.whole(core) {
        let city = match.group("city").map { trimmed($0, " .,") } ?? ""
        return city.isEmpty ? nil : .setCity(city)
    }
    if photoAsk.fits(core) { return .askPhoto }
    if notificationsAsk.fits(core) { return .readNotifications }
    return nil
}

// MARK: - Phone controls

private let light = #"(?:torch|flash ?light|flash)"#
private let theMy = #"(?:the\s+|my\s+)?"#
private let torch = Pattern(
    #"^(?:turn|switch|put)\s+(?<on>on|off)\s+"# + theMy + light + #"$|^(?:turn|switch)\s+"# + theMy + light
        + #"\s+(?<on2>on|off)$|^"# + light + #"\s+(?<on3>on|off)$"#)
private let volume = Pattern(
    #"^(?:turn\s+(?:the\s+)?volume\s+(?<d1>up|down)|volume\s+(?<d2>up|down)|turn\s+it\s+(?<d3>up|down)|"#
        + #"(?:make\s+it\s+)?(?<loud>louder)|(?:make\s+it\s+)?(?<quiet>quieter|softer))$"#)
private let volumeMax = Pattern(#"^(?:max(?:imum)?\s+volume|full\s+volume|(?:turn\s+|set\s+)?(?:the\s+)?volume\s+(?:up\s+)?(?:to\s+)?(?:max|maximum|full))$"#)
private let volumeSet = Pattern(#"^(?:set|turn|put)\s+(?:the\s+)?volume\s+(?:to|at)\s+(?<n>\d{1,3})\s*(?:%|percent|per cent)?$"#)
private let mute = Pattern(#"^(?<verb>mute|unmute)(?:\s+(?:the\s+)?(?:volume|sound|music|media|audio))?$"#)

private let phoneTo = #"(?:put|set|switch|turn)\s+"# + theMy + #"(?:phone\s+)?(?:on|to|into)\s+"#
private let silent = Pattern(
    #"^(?:(?:turn|switch)\s+on\s+)?silent(?:\s+mode)?$|^"# + phoneTo + #"silent(?:\s+mode)?$|^silence\s+"# + theMy
        + #"(?:phone)$|^go\s+silent$"#)
private let vibrate = Pattern(#"^(?:(?:turn|switch)\s+on\s+)?vibrat(?:e|ion)(?:\s+mode)?$|^"# + phoneTo + #"vibrat(?:e|ion)(?:\s+mode)?$"#)
private let ring = Pattern(
    #"^(?:turn|switch)\s+off\s+(?:silent|vibrat(?:e|ion))(?:\s+mode)?$|^(?:ring|ringer|normal|sound)\s+mode$|"#
        + #"^(?:turn|switch)\s+(?:the\s+)?ringer\s+on$|^(?:put|set|switch|turn)\s+"# + theMy
        + #"(?:phone\s+)?(?:on|to|back to|back on)\s+(?:ring|normal|sound)(?:\s+mode)?$|"#
        + #"^unsilence(?:\s+"# + theMy + #"(?:phone))?$"#)
private let battery = Pattern(
    #"^(?:battery|battery (?:level|status|percentage|left)|how much battery(?: (?:do i have(?: left)?|is left|left|have i got))?|"#
        + #"what'?s my battery(?: level| at| percentage)?|what is my battery(?: level| at)?|how'?s my battery|"#
        + #"is my phone charging|is the phone charging|am i charging)$"#)
private let wifi = Pattern(#"^(?:(?:turn|switch)\s+(?:on|off)\s+(?:the\s+)?wi-?fi|(?:turn|switch)\s+(?:the\s+)?wi-?fi\s+(?:on|off)|wi-?fi(?:\s+(?:on|off|settings))?|open\s+wi-?fi(?:\s+settings)?)$"#)
private let bluetooth = Pattern(
    #"^(?:(?:turn|switch)\s+(?:on|off)\s+(?:the\s+)?bluetooth|(?:turn|switch)\s+(?:the\s+)?bluetooth\s+(?:on|off)|bluetooth(?:\s+(?:on|off|settings))?|open\s+bluetooth(?:\s+settings)?)$"#)

private let playing = #"(?:music|song|songs|track|podcast|audio|video|playback)"#
private let play = Pattern(#"^(?:play|resume|continue|unpause)(?:\s+(?:the\s+|my\s+)?"# + playing + #")?$|^(?:start|resume)\s+(?:the\s+|my\s+)?"# + playing + "$")
private let pause = Pattern(#"^pause(?:\s+(?:the\s+|my\s+|this\s+)?"# + playing + #")?$|^stop\s+(?:the\s+|my\s+|this\s+)?"# + playing + "$")
private let next = Pattern(#"^(?:next|skip)(?:\s+(?:the\s+|this\s+)?(?:song|track|one))?$|^(?:play\s+)?(?:the\s+)?next\s+(?:song|track)$"#)
private let previous = Pattern(#"^(?:previous|go back(?:\s+a)?\s+(?:song|track))$|^(?:play\s+)?(?:the\s+)?(?:previous|last)\s+(?:song|track)$"#)

/// The control in `core` (the words without "hey Hayz", "please" and the like), or nil.
func controlIn(_ core: String) -> PhoneControl? {
    if let match = torch.whole(core) { return .torch(on: match.group("on", "on2", "on3")?.lowercased() == "on") }
    if let match = volume.whole(core) {
        let up = match.group("d1", "d2", "d3")?.lowercased() == "up" || match.group("loud") != nil
        return .volume(up ? .up : .down)
    }
    if volumeMax.fits(core) { return .volume(.max) }
    if let match = volumeSet.whole(core) {
        guard let percent = match.group("n").flatMap({ Int($0) }), (0...100).contains(percent) else { return nil }
        return .volume(.set, percent: percent)
    }
    if let match = mute.whole(core) { return .volume(match.group("verb")?.lowercased() == "mute" ? .mute : .unmute) }
    if silent.fits(core) { return .ringer(.silent) }
    if vibrate.fits(core) { return .ringer(.vibrate) }
    if ring.fits(core) { return .ringer(.ring) }
    if battery.fits(core) { return .battery }
    if wifi.fits(core) { return .wifi }
    if bluetooth.fits(core) { return .bluetooth }
    if play.fits(core) { return .media(.play) }
    if pause.fits(core) { return .media(.pause) }
    if next.fits(core) { return .media(.next) }
    if previous.fits(core) { return .media(.previous) }
    return nil
}
