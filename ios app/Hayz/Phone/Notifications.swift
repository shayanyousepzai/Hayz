// Reminder alerts through the iPhone's own notifications. The iPhone shows them at their time even
// when Hayz is closed, so nothing needs to wake the app. A repeating reminder uses the phone's own
// repeating alerts: every day, each weekday (five alerts, Monday to Friday), or every week.
// An iPhone keeps at most 64 alerts waiting for one app.
// Mirrors android/.../reminders/PhoneReminders.kt.

import Foundation
import UserNotifications

private let prefix = "reminder-"

/// Every alert name a reminder may use: one, or one per weekday.
private func names(_ id: Int) -> [String] { ["\(prefix)\(id)"] + (2...6).map { "\(prefix)\(id)-\($0)" } }

/// The reminder an alert belongs to.
func reminderId(of name: String) -> Int? {
    guard name.hasPrefix(prefix) else { return nil }
    return Int(name.dropFirst(prefix.count).split(separator: "-").first ?? "")
}

@MainActor
final class PhoneAlarms: NSObject, ReminderAlarms, UNUserNotificationCenterDelegate {
    private let center = UNUserNotificationCenter.current()
    /// Told when an alert goes off while Hayz is open, or is tapped.
    var onAlert: ((Int) -> Void)?

    override init() {
        super.init()
        center.delegate = self
    }

    func schedule(_ reminder: Reminder) {
        cancel(reminder.id)
        let content = UNMutableNotificationContent()
        content.title = "Reminder"
        content.body = reminder.text
        content.sound = .default
        let cal = Calendar.current
        let when = dateOf(reminder.at)
        var requests: [UNNotificationRequest] = []
        switch reminder.repeatKind {
        case .none:
            let parts = cal.dateComponents([.year, .month, .day, .hour, .minute, .second], from: when)
            requests = [UNNotificationRequest(identifier: names(reminder.id)[0], content: content,
                                              trigger: UNCalendarNotificationTrigger(dateMatching: parts, repeats: false))]
        case .daily:
            let parts = cal.dateComponents([.hour, .minute], from: when)
            requests = [UNNotificationRequest(identifier: names(reminder.id)[0], content: content,
                                              trigger: UNCalendarNotificationTrigger(dateMatching: parts, repeats: true))]
        case .weekly:
            let parts = cal.dateComponents([.weekday, .hour, .minute], from: when)
            requests = [UNNotificationRequest(identifier: names(reminder.id)[0], content: content,
                                              trigger: UNCalendarNotificationTrigger(dateMatching: parts, repeats: true))]
        case .weekdays:
            // Monday (2) to Friday (6).
            requests = (2...6).map { weekday in
                var parts = cal.dateComponents([.hour, .minute], from: when)
                parts.weekday = weekday
                return UNNotificationRequest(identifier: "\(prefix)\(reminder.id)-\(weekday)", content: content,
                                             trigger: UNCalendarNotificationTrigger(dateMatching: parts, repeats: true))
            }
        }
        for request in requests { center.add(request) }
    }

    func cancel(_ id: Int) {
        center.removePendingNotificationRequests(withIdentifiers: names(id))
        center.removeDeliveredNotifications(withIdentifiers: names(id))
    }

    /// Asks once whether Hayz may show alerts. False if it may not.
    func ask() async -> Bool {
        (try? await center.requestAuthorization(options: [.alert, .sound, .badge])) ?? false
    }

    func allowed() async -> Bool {
        let settings = await center.notificationSettings()
        switch settings.authorizationStatus {
        case .authorized, .provisional, .ephemeral: return true
        default: return false
        }
    }

    /// Whether the phone has not been asked yet.
    func undecided() async -> Bool { await center.notificationSettings().authorizationStatus == .notDetermined }

    // An alert that goes off while Hayz is open is still shown.
    nonisolated func userNotificationCenter(_ center: UNUserNotificationCenter, willPresent notification: UNNotification,
                                            withCompletionHandler done: @escaping (UNNotificationPresentationOptions) -> Void) {
        let name = notification.request.identifier
        Task { @MainActor in if let id = reminderId(of: name) { self.onAlert?(id) } }
        done([.banner, .sound, .list])
    }

    nonisolated func userNotificationCenter(_ center: UNUserNotificationCenter, didReceive response: UNNotificationResponse,
                                            withCompletionHandler done: @escaping () -> Void) {
        let name = response.notification.request.identifier
        Task { @MainActor in if let id = reminderId(of: name) { self.onAlert?(id) } }
        done()
    }
}
