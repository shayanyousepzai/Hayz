// Carrying out a checked action on the iPhone, and looking people up.
// Mirrors android/.../actions/ActionRunner.kt and contacts/PhoneContacts.kt. An iPhone never lets
// an app send a text or place a call by itself: you always press the last button.

import Contacts
import EventKit
import EventKitUI
import MessageUI
import UIKit

/// The screen on top, where a system sheet can be shown.
@MainActor
private func topScreen() -> UIViewController? {
    let scene = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }
        .first { $0.activationState == .foregroundActive }
    var top = scene?.windows.first { $0.isKeyWindow }?.rootViewController
    while let next = top?.presentedViewController, !next.isBeingDismissed { top = next }
    return top
}

private func escaped(_ text: String) -> String {
    var allowed = CharacterSet.alphanumerics
    allowed.insert(charactersIn: "-._~")
    return text.addingPercentEncoding(withAllowedCharacters: allowed) ?? ""
}

@MainActor
struct ActionRunner {
    /// False if the note could not be saved.
    let saveNote: (String) -> Bool
    /// False if the reminder could not be saved and scheduled.
    var saveReminder: (String, Date) -> Bool = { _, _ in false }

    /// `contact` is who a call or message is for. Without one, it is not done.
    func run(_ action: PhoneAction, contact: Contact?) async -> ActionStatus {
        switch action {
        case let .note(text):
            return saveNote(text) ? .done : .failed
        case let .openApp(name):
            switch matchApp(name, openableApps.map(\.name)) {
            case .none: return .notFound
            case .several: return .several
            case let .one(found):
                guard let link = openableApps.first(where: { $0.name == found })?.link else { return .notFound }
                return await open(link) ? .done : .noApp
            }
        case let .directions(destination):
            return await open("https://maps.apple.com/?q=\(escaped(destination))") ? .done : .noApp
        case .call:
            guard let contact else { return .failed }
            // A "#" in a number must not be read as the end of the address.
            let number = contact.number.filter { "+0123456789*#".contains($0) }
                .replacingOccurrences(of: "#", with: "%23")
            return await open("tel:\(number)") ? .handed : .noApp
        case let .textMessage(_, body):
            guard let contact else { return .failed }
            return await TextSheet.show(to: contact.number, body: body)
        case let .whatsApp(_, body):
            guard let contact else { return .failed }
            guard let digits = internationalDigits(contact.number) else { return .noNumber }
            return await open("whatsapp://send?phone=\(digits)&text=\(escaped(body))") ? .handed : .noApp
        case let .calendarEvent(title, start, end, location):
            return await EventSheet.show(title: title, start: start, end: end, location: location)
        case let .reminder(text, at):
            return saveReminder(text, at) ? .done : .failed
        case let .timer(seconds, label):
            return await PhoneClock.timer(seconds: seconds, label: label)
        case let .alarm(hour, minute, label):
            return await PhoneClock.alarm(hour: hour, minute: minute, label: label)
        }
    }

    private func open(_ link: String) async -> Bool {
        guard let url = URL(string: link) else { return false }
        return await UIApplication.shared.open(url)
    }
}

/// The iPhone's own message sheet. It says whether you sent the text.
@MainActor
private final class TextSheet: NSObject, MFMessageComposeViewControllerDelegate {
    private static var current: TextSheet?
    private var answer: CheckedContinuation<ActionStatus, Never>?

    static func show(to number: String, body: String) async -> ActionStatus {
        guard MFMessageComposeViewController.canSendText() else { return .noApp }
        guard current == nil, let screen = topScreen() else { return .failed }
        let sheet = TextSheet()
        current = sheet
        let compose = MFMessageComposeViewController()
        compose.recipients = [number]
        compose.body = body
        compose.messageComposeDelegate = sheet
        return await withCheckedContinuation { answer in
            sheet.answer = answer
            screen.present(compose, animated: true)
        }
    }

    nonisolated func messageComposeViewController(_ controller: MFMessageComposeViewController,
                                                  didFinishWith result: MessageComposeResult) {
        MainActor.assumeIsolated {
            controller.dismiss(animated: true)
            let status: ActionStatus
            switch result {
            case .sent: status = .done
            case .cancelled: status = .dismissed
            default: status = .failed
            }
            answer?.resume(returning: status)
            answer = nil
            TextSheet.current = nil
        }
    }
}

/// A draft in the iPhone's own calendar sheet: nothing is saved until you press Add.
@MainActor
private final class EventSheet: NSObject, EKEventEditViewDelegate {
    private static var current: EventSheet?
    private var answer: CheckedContinuation<ActionStatus, Never>?

    static func show(title: String, start: Date, end: Date, location: String?) async -> ActionStatus {
        guard current == nil, let screen = topScreen() else { return .failed }
        let sheet = EventSheet()
        current = sheet
        let store = EKEventStore()
        let event = EKEvent(eventStore: store)
        event.title = title
        event.startDate = start
        event.endDate = end
        event.location = location
        let editor = EKEventEditViewController()
        editor.eventStore = store
        editor.event = event
        editor.editViewDelegate = sheet
        return await withCheckedContinuation { answer in
            sheet.answer = answer
            screen.present(editor, animated: true)
        }
    }

    nonisolated func eventEditViewController(_ controller: EKEventEditViewController,
                                             didCompleteWith action: EKEventEditViewAction) {
        MainActor.assumeIsolated {
            controller.dismiss(animated: true)
            answer?.resume(returning: action == .saved ? .done : .dismissed)
            answer = nil
            EventSheet.current = nil
        }
    }
}

/// Looks people up in the phone's contacts. They are read on the phone, kept nowhere and never
/// sent anywhere.
enum PhoneContacts {
    private static var allowed: Bool {
        let status = CNContactStore.authorizationStatus(for: .contacts)
        if #available(iOS 18.0, *), status == .limited { return true }
        return status == .authorized
    }

    /// Asks once. After a refusal only the phone's settings can change it, so they are opened.
    @MainActor
    static func askPermission() async {
        if CNContactStore.authorizationStatus(for: .contacts) == .notDetermined {
            _ = try? await CNContactStore().requestAccess(for: .contacts)
        } else if !allowed, let url = URL(string: UIApplication.openSettingsURLString) {
            _ = await UIApplication.shared.open(url)
        }
    }

    static func find(_ name: String) async -> Lookup {
        if !allowed { return .noPermission }
        return await Task.detached { .found(matchContacts(name, readAll())) }.value
    }

    // Contacts that cannot be read count as none found.
    private static func readAll() -> [Contact] {
        let keys: [CNKeyDescriptor] = [
            CNContactFormatter.descriptorForRequiredKeys(for: .fullName),
            CNContactPhoneNumbersKey as CNKeyDescriptor,
        ]
        var found: [Contact] = []
        try? CNContactStore().enumerateContacts(with: CNContactFetchRequest(keysToFetch: keys)) { person, _ in
            guard let name = CNContactFormatter.string(from: person, style: .fullName) else { return }
            for number in person.phoneNumbers {
                let kind = number.label.map { CNLabeledValue<NSString>.localizedString(forLabel: $0) }
                found.append(Contact(name: name, number: number.value.stringValue, kind: kind))
            }
        }
        return found
    }
}
