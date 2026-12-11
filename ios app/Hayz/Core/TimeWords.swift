// Times and lengths of time as people type them, in English (D-015), and "every day", "every
// weekday" and "every Monday" in a reminder. A time that is missing or could mean two things is
// asked for, never guessed (docs/02-FEATURES.md §3).
// Mirrors android/.../commands/TimeWords.kt, RepeatWords.kt and reminders/Repeat.kt.

import Foundation

/// Which day a time was said for. `any` means no day was said.
enum Day: Equatable { case any, today, tomorrow }

/// What some words say about when.
enum TimeWords: Equatable {
    /// A clock time, for example "6:30 pm" or "18:30".
    case exact(hour: Int, minute: Int, day: Day)
    /// A clock time from 1 to 12 with no am or pm, for example "at 6".
    case ambiguous(hour: Int, minute: Int, day: Day)
    /// "in 10 minutes".
    case after(seconds: Int)
    /// A day with no time, for example "tomorrow".
    case noTime(day: Day)
}

/// A time pinned to the calendar. `tomorrow` is true if it falls on another day than today.
struct Moment: Equatable {
    let at: Date
    let tomorrow: Bool
}

/// A Gregorian calendar in the given zone.
func calendar(_ zone: TimeZone) -> Calendar {
    var found = Calendar(identifier: .gregorian)
    found.timeZone = zone
    found.locale = Locale(identifier: "en_US_POSIX")
    return found
}

private let dayWords = "today|tomorrow|tmrw|tmr|tonight"
private let partWords = "in the morning|this morning|in the afternoon|this afternoon|in the evening|"
    + "this evening|at night|tonight"

private let clockPattern = Pattern(
    #"^(?:(?<d1>"# + dayWords + #")\s+)?(?:(?<at>at|by|around)\s+)?"#
        + #"(?:(?<h>\d{1,2})(?:[:.](?<m>\d{2}))?\s*(?<ap>a\.?\s?m\.?|p\.?\s?m\.?)?(?:\s*o'?clock)?|(?<word>noon|midday|midnight))"#
        + #"(?:\s+(?<part>"# + partWords + #"))?(?:\s+(?<d2>"# + dayWords + #"))?$"#)
private let dayOnly = Pattern(#"^(?<d>"# + dayWords + #")$"#)
private let relative = Pattern(#"^in\s+(?<span>.+)$"#)
// "1 hour 30 minutes", "an hour and a half", "half an hour", "90 seconds", "10 min".
private let spanPart = Pattern(#"^(?<n>\d+|an?|one|half an?|a half)\s*(?<unit>hours?|hrs?|h|minutes?|mins?|m|seconds?|secs?|s)\b"#)
private let andAHalf = Pattern(#"^and a half\b"#)
private let joining = Pattern(#"^(and|,)\s*"#)
private let spaces = Pattern(#"\s+"#)

private func clean(_ words: String) -> String {
    let lowered = words.lowercased().replacingOccurrences(of: "’", with: "'")
    return spaces.replacing(in: trimmed(tidied(lowered), ".,!? "), with: " ")
}

private func dayOf(_ word: String?) -> Day {
    switch word {
    case nil: return .any
    case "today"?, "tonight"?: return .today
    default: return .tomorrow
    }
}

/// How many seconds some words say, for example "10 minutes" or "an hour and a half", or nil if
/// they say something else. Nothing but the length may be in the words.
func secondsIn(_ words: String) -> Int? {
    var rest = clean(words)
    var total = 0.0
    var found = false
    while !rest.isEmpty {
        if let match = spanPart.first(in: rest) {
            let amount: Double
            switch match.raw("n") ?? "" {
            case "a", "an", "one": amount = 1
            case "half a", "half an", "a half": amount = 0.5
            case let number: guard let value = Double(number) else { return nil }; amount = value
            }
            let unit = match.raw("unit") ?? ""
            total += amount * (unit.hasPrefix("h") ? 3600 : unit.hasPrefix("m") ? 60 : 1)
            found = true
            rest = tidied(String(rest[match.end...]))
        } else if found, let half = andAHalf.first(in: rest) {
            // "and a half" after an hour.
            total += 1800
            rest = tidied(String(rest[half.end...]))
        } else {
            // The joining "and".
            guard found, let and = joining.first(in: rest) else { return nil }
            rest = tidied(String(rest[and.end...]))
        }
    }
    // Far beyond any timer, so a huge number cannot overflow.
    guard found, total >= 1, total < 1e9 else { return nil }
    return Int(total)
}

/// What `words` say about when, or nil if they are not only a time.
func timeIn(_ words: String) -> TimeWords? {
    let text = clean(words)
    if text.isEmpty { return nil }
    if let match = dayOnly.whole(text) { return .noTime(day: dayOf(match.group("d"))) }
    if let match = relative.whole(text) {
        return match.group("span").flatMap(secondsIn).map { .after(seconds: $0) }
    }
    guard let match = clockPattern.whole(text) else { return nil }
    let d1 = match.group("d1"), d2 = match.group("d2")
    if d1 != nil && d2 != nil { return nil }
    let part = match.group("part")
    let dayWord = d1 ?? d2 ?? (part == "tonight" ? part : nil)
    let day = dayOf(dayWord)
    let evening = (part.map { $0.contains("afternoon") || $0.contains("evening") || $0 == "tonight" } ?? false)
        || dayWord == "tonight"
    let night = part == "at night"
    let morning = part?.contains("morning") ?? false

    switch match.group("word") {
    case "noon"?, "midday"?: return .exact(hour: 12, minute: 0, day: day)
    case "midnight"?: return .exact(hour: 0, minute: 0, day: day)
    default: break
    }
    guard let hourText = match.group("h"), let hour = Int(hourText) else { return nil }
    let minuteText = match.group("m")
    let minute = minuteText.flatMap { Int($0) } ?? 0
    if minute > 59 { return nil }
    let ap = match.group("ap")?.first
    // A bare number such as "2" is only a time after "at", or with minutes or am/pm.
    if match.group("at") == nil && minuteText == nil && ap == nil && part == nil { return nil }

    if let ap {
        if !(1...12).contains(hour) { return nil }
        return .exact(hour: ap == "p" ? hour % 12 + 12 : hour % 12, minute: minute, day: day)
    }
    if hour > 23 { return nil }
    if hour == 0 || hour >= 13 { return morning ? nil : .exact(hour: hour, minute: minute, day: day) }
    // "06:30" is written the 24-hour way.
    if hourText.count == 2 && hourText.hasPrefix("0") && minuteText != nil { return .exact(hour: hour, minute: minute, day: day) }
    if morning { return .exact(hour: hour % 12, minute: minute, day: day) }
    if night { return .exact(hour: hour == 12 ? 0 : hour <= 4 ? hour : hour % 12 + 12, minute: minute, day: day) }
    if evening { return .exact(hour: hour % 12 + 12, minute: minute, day: day) }
    return .ambiguous(hour: hour, minute: minute, day: day)
}

/// The clock time on a day, in the calendar's zone. A time skipped by a clock change moves on.
private func at(_ hour: Int, _ minute: Int, on day: Date, _ cal: Calendar) -> Date {
    cal.date(bySettingHour: hour, minute: minute, second: 0, of: day) ?? day
}

/// The next moment a clock time happens, from `now`. A time already past today means tomorrow, and
/// says so (docs/02-FEATURES.md §3).
func nextMoment(hour: Int, minute: Int, day: Day, now: Date, zone: TimeZone) -> Moment {
    let cal = calendar(zone)
    let today = cal.startOfDay(for: now)
    let date = day == .tomorrow ? cal.date(byAdding: .day, value: 1, to: today)! : today
    var when = at(hour, minute, on: date, cal)
    if when <= now { when = at(hour, minute, on: cal.date(byAdding: .day, value: 1, to: date)!, cal) }
    return Moment(at: when, tomorrow: !cal.isDate(when, inSameDayAs: now))
}

/// The moment "in 10 minutes" means, from `now`.
func momentAfter(seconds: Int, now: Date, zone: TimeZone) -> Moment {
    let when = now.addingTimeInterval(Double(seconds))
    return Moment(at: when, tomorrow: !calendar(zone).isDate(when, inSameDayAs: now))
}

/// Ambiguous "6" turned into 6 am or 6 pm, by the answer to "am or pm?".
func choose(hour: Int, minute: Int, day: Day, pm: Bool) -> TimeWords {
    .exact(hour: pm ? hour % 12 + 12 : hour % 12, minute: minute, day: day)
}

// MARK: - Repeating

/// How often a reminder comes back. The number is what is saved, so it never changes. A weekly
/// reminder comes back on the same day of the week as its first time.
enum Repeat: Int, Codable, Equatable {
    case none = 0, daily = 1, weekdays = 2, weekly = 3

    /// A number this version does not know is read as "once", so nothing repeats by mistake.
    static func of(_ code: Int) -> Repeat { Repeat(rawValue: code) ?? .none }
}

/// A repeat said in a reminder. `weekday` is the Calendar weekday (1 is Sunday) a weekly one is on,
/// or nil to start on the next good day. `pm` is true for "every evening", false for "every morning".
struct RepeatSaid: Equatable {
    let repeatKind: Repeat
    var weekday: Int? = nil
    var pm: Bool? = nil
}

private let weekdayNames = ["sunday", "monday", "tuesday", "wednesday", "thursday", "friday", "saturday"]
private let dayNames = weekdayNames.joined(separator: "|")

private let repeatPattern = Pattern(
    #"(?:^|\s)(?<words>(?:every|each)\s+(?<every>day|morning|evening|night|weekday|working day|week|"# + dayNames + #")|"#
        + #"everyday|daily|weekly|(?:on\s+)?weekdays|on\s+(?<on>"# + dayNames + #")s)(?=\s|$)"#)

private func weekday(_ name: String) -> Int? { weekdayNames.firstIndex(of: name.lowercased()).map { $0 + 1 } }

/// The words without their repeat, and the repeat; nil if no repeat was said. A repeat counts only
/// at the start, at the end, or just before the time, so "check the daily report at 5" is a one-off.
func repeatIn(_ words: String) -> (rest: String, said: RepeatSaid)? {
    guard let match = repeatPattern.all(in: words).first(where: { found in
        let before = words[..<found.start]
        let tail = tidied(String(words[found.end...]))
        return tidied(String(before)).isEmpty || tail.isEmpty || timeIn(tail) != nil
    }) else { return nil }
    let every = match.group("every")?.lowercased()
    let on = match.group("on")?.lowercased()
    let said: RepeatSaid
    if let on {
        said = RepeatSaid(repeatKind: .weekly, weekday: weekday(on))
    } else if let every {
        switch every {
        case "day": said = RepeatSaid(repeatKind: .daily)
        case "morning": said = RepeatSaid(repeatKind: .daily, pm: false)
        case "evening", "night": said = RepeatSaid(repeatKind: .daily, pm: true)
        case "weekday", "working day": said = RepeatSaid(repeatKind: .weekdays)
        case "week": said = RepeatSaid(repeatKind: .weekly)
        default: said = RepeatSaid(repeatKind: .weekly, weekday: weekday(every))
        }
    } else {
        var whole = (match.group("words") ?? "").lowercased()
        if whole.hasPrefix("on ") { whole.removeFirst(3) }
        switch tidied(whole) {
        case "weekly": said = RepeatSaid(repeatKind: .weekly)
        case "weekdays": said = RepeatSaid(repeatKind: .weekdays)
        default: said = RepeatSaid(repeatKind: .daily)
        }
    }
    let rest = String(words[..<match.start]) + " " + String(words[match.end...])
    return (trimmed(spaces.replacing(in: rest, with: " "), " ,"), said)
}

private func isWeekend(_ date: Date, _ cal: Calendar) -> Bool {
    let day = cal.component(.weekday, from: date)
    return day == 1 || day == 7
}

/// The first time a repeating reminder goes off: the next good day at its clock time.
func firstRepeat(hour: Int, minute: Int, said: RepeatSaid, now: Date, zone: TimeZone) -> Moment {
    let cal = calendar(zone)
    var date = cal.startOfDay(for: now)
    if let wanted = said.weekday {
        let today = cal.component(.weekday, from: date)
        date = cal.date(byAdding: .day, value: (wanted - today + 7) % 7, to: date)!
    }
    for _ in 0..<8 {
        let when = at(hour, minute, on: date, cal)
        let fits = said.repeatKind != .weekdays || !isWeekend(date, cal)
        if fits && when > now { return Moment(at: when, tomorrow: !cal.isDate(when, inSameDayAs: now)) }
        date = cal.date(byAdding: .day, value: said.weekday != nil ? 7 : 1, to: date)!
    }
    return nextMoment(hour: hour, minute: minute, day: .any, now: now, zone: zone)
}

/// The next time a repeating reminder goes off after `now`, keeping its clock time in `zone`, or
/// nil for one that does not repeat.
func nextRepeat(_ first: Date, _ kind: Repeat, now: Date, zone: TimeZone) -> Date? {
    if kind == .none { return nil }
    let cal = calendar(zone)
    let hour = cal.component(.hour, from: first), minute = cal.component(.minute, from: first)
    let firstWeekday = cal.component(.weekday, from: first)
    var date = cal.startOfDay(for: first)
    let today = cal.startOfDay(for: now)
    // Far behind (the phone was off for weeks): start from a week ago instead of stepping day by day.
    let weekAgo = cal.date(byAdding: .day, value: -7, to: today)!
    if date < weekAgo { date = weekAgo }
    // At most a year of days is looked at; every rule matches within a week.
    for _ in 0..<400 {
        date = cal.date(byAdding: .day, value: 1, to: date)!
        let fits: Bool
        switch kind {
        case .daily: fits = true
        case .weekdays: fits = !isWeekend(date, cal)
        case .weekly: fits = cal.component(.weekday, from: date) == firstWeekday
        case .none: fits = false
        }
        let next = at(hour, minute, on: date, cal)
        if fits && next > now { return next }
    }
    return nil
}

/// "every day", "every weekday", "every Monday": how a repeat is said in a reply.
func repeatWords(_ kind: Repeat, first: Date, zone: TimeZone) -> String? {
    switch kind {
    case .none: return nil
    case .daily: return "every day"
    case .weekdays: return "every weekday"
    case .weekly:
        let index = calendar(zone).component(.weekday, from: first) - 1
        return "every " + weekdayNames[index].capitalized
    }
}
