// Reminders, kept on the phone only. Making, cancelling and catching up on them
// (docs/02-FEATURES.md F-07). A reminder is saved first and then scheduled, so one the phone forgot
// can always be scheduled again from storage.
// Mirrors android/.../reminders/Reminders.kt.

import Foundation

/// The longest a reminder may be, the same as the server allows (docs/03-AI-AND-MEMORY.md §3).
let maxReminderChars = 200

/// One reminder. Times are milliseconds since 1970. `shownAt` is set once its alert has gone off;
/// a repeating one is never marked shown: it moves on to its next time instead.
struct Reminder: Codable, Equatable, Identifiable {
    let id: Int
    let text: String
    var at: Int64
    let createdAt: Int64
    var shownAt: Int64? = nil
    var repeatKind: Repeat = .none

    var upcoming: Bool { shownAt == nil }
}

/// Where reminders are kept: on the phone only.
protocol ReminderStore {
    /// Every reminder, the soonest first.
    func all() throws -> [Reminder]
    /// Saves a new reminder and returns its number.
    func insert(_ text: String, at: Int64, createdAt: Int64, repeatKind: Repeat) throws -> Int
    func markShown(_ id: Int, at: Int64) throws
    /// Moves a repeating reminder on to its next time.
    func moveTo(_ id: Int, at: Int64) throws
    func delete(_ id: Int) throws
    func deleteAll() throws
}

/// Asks the phone to alert you when a reminder is due.
@MainActor
protocol ReminderAlarms {
    func schedule(_ reminder: Reminder)
    func cancel(_ id: Int)
}

/// For places with no alerts, such as the tests.
struct NoAlarms: ReminderAlarms {
    func schedule(_ reminder: Reminder) {}
    func cancel(_ id: Int) {}
}

enum ReminderProblem: Equatable { case unreadable, notSaved, notDeleted }

/// `reminders` is nil until they have been read.
struct RemindersState: Equatable {
    var reminders: [Reminder]? = nil
    var problem: ReminderProblem? = nil

    var upcoming: [Reminder] { (reminders ?? []).filter(\.upcoming) }

    /// Shown ones, the latest first.
    var past: [Reminder] { (reminders ?? []).filter { !$0.upcoming }.sorted { $0.at > $1.at } }
}

/// The words of a reminder without surrounding spaces, or nil if they are empty or too long.
func usableReminder(_ text: String) -> String? {
    let words = tidied(text)
    return !words.isEmpty && characters(words) <= maxReminderChars ? words : nil
}

func millisOf(_ date: Date) -> Int64 { Int64((date.timeIntervalSince1970 * 1000).rounded()) }
func dateOf(_ millis: Int64) -> Date { Date(timeIntervalSince1970: Double(millis) / 1000) }

@MainActor
final class Reminders {
    private let store: ReminderStore
    private let alarms: ReminderAlarms
    private let clock: () -> Int64
    private let zone: () -> TimeZone
    private let onChange: (RemindersState) -> Void

    private(set) var state = RemindersState() {
        didSet { onChange(state) }
    }

    init(store: ReminderStore, alarms: ReminderAlarms, clock: @escaping () -> Int64,
         zone: @escaping () -> TimeZone = { .current }, onChange: @escaping (RemindersState) -> Void = { _ in }) {
        self.store = store
        self.alarms = alarms
        self.clock = clock
        self.zone = zone
        self.onChange = onChange
    }

    func refresh() { read(problem: nil) }

    /// Saves a reminder and schedules it. Its number, or nil if the words are empty or too long, the
    /// time has passed, or it could not be saved.
    @discardableResult
    func add(_ text: String, at: Int64, repeatKind: Repeat = .none) -> Int? {
        guard let words = usableReminder(text), at > clock() else { return nil }
        let id = try? store.insert(words, at: at, createdAt: clock(), repeatKind: repeatKind)
        if let id { alarms.schedule(Reminder(id: id, text: words, at: at, createdAt: clock(), repeatKind: repeatKind)) }
        read(problem: id == nil ? .notSaved : nil)
        return id
    }

    /// Cancels an upcoming reminder, or removes a past one, for good.
    @discardableResult
    func delete(_ id: Int) -> Bool {
        alarms.cancel(id)
        let done = (try? store.delete(id)) != nil
        read(problem: done ? nil : .notDeleted)
        return done
    }

    /// Removes every reminder and cancels those still to come.
    @discardableResult
    func deleteAll() -> Bool {
        for reminder in ((try? store.all()) ?? []) where reminder.upcoming { alarms.cancel(reminder.id) }
        let done = (try? store.deleteAll()) != nil
        read(problem: done ? nil : .notDeleted)
        return done
    }

    /// A reminder's alert just went off while Hayz was open. Returns it, or nil if it was cancelled
    /// or already shown. A one-off is marked shown; a repeating one moves on to its next time.
    @discardableResult
    func due(_ id: Int) -> Reminder? {
        guard let reminder = ((try? store.all()) ?? []).first(where: { $0.id == id }), reminder.upcoming else { return nil }
        moveOn(reminder, clock())
        read(problem: nil)
        return reminder
    }

    /// When Hayz opens: every reminder still to come is scheduled again, and those whose time has
    /// passed are caught up. The iPhone itself already showed their alerts, so they are returned only
    /// so the screen can say so.
    @discardableResult
    func restore() -> [Reminder] {
        let now = clock()
        let upcoming = ((try? store.all()) ?? []).filter(\.upcoming)
        let missed = upcoming.filter { $0.at <= now }
        for reminder in upcoming where reminder.at > now { alarms.schedule(reminder) }
        // A repeating one that was missed moves on once, however many times it was missed.
        for reminder in missed { moveOn(reminder, now) }
        read(problem: nil)
        return missed
    }

    private func moveOn(_ reminder: Reminder, _ now: Int64) {
        if let next = nextRepeat(dateOf(reminder.at), reminder.repeatKind, now: dateOf(now), zone: zone()) {
            try? store.moveTo(reminder.id, at: millisOf(next))
            var moved = reminder
            moved.at = millisOf(next)
            alarms.schedule(moved)
        } else {
            try? store.markShown(reminder.id, at: now)
        }
    }

    private func read(problem: ReminderProblem?) {
        if let found = try? store.all() {
            state = RemindersState(reminders: found, problem: problem)
        } else {
            state = RemindersState(reminders: state.reminders, problem: problem ?? .unreadable)
        }
    }
}
