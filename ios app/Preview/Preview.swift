// Only compiled by ../preview.sh, never into the iPhone app. Runs the real app on this Mac, walks
// through its screens against a local server with the pretend AI, and saves a picture of each.

#if HAYZ_PREVIEW
import SwiftUI
import UIKit

private final class PreviewBox: SecretBox {
    private var items: [String: String] = [:]
    func seal(_ secret: String) throws -> String {
        let name = UUID().uuidString
        items[name] = secret
        return name
    }
    func open(_ sealed: String) -> String? { items[sealed] }
    func discard(_ sealed: String) { items[sealed] = nil }
}

/// Pretends to hear a few words and keeps listening, so the Listening screen can be pictured.
private final class PreviewEars: Ears {
    func listen(_ language: VoiceLanguage, on: @escaping @MainActor (EarEvent) -> Void) {
        on(.ready(onPhone: true))
        on(.partial("what is on my plan today"))
    }
    func stop() {}
}

private final class PreviewMouth: Mouth {
    func say(_ text: String, tag: String, on: @escaping @MainActor (MouthEvent) -> Void) { on(.finished) }
    func stop() {}
}

private struct PreviewPermissions: VoicePermissions {
    func request() async -> Bool { true }
}

@MainActor
enum Preview {
    private static var environment: [String: String] { ProcessInfo.processInfo.environment }
    private static var shots = 0
    private static var problems: [String] = []

    static func model() -> AppModel? {
        guard let out = environment["HAYZ_SHOTS"] else { return nil }
        let folder = URL(fileURLWithPath: out).appendingPathComponent("data")
        try? FileManager.default.removeItem(at: folder)
        return AppModel(folder: folder, box: PreviewBox(), ears: PreviewEars(), mouth: PreviewMouth(),
                        permissions: PreviewPermissions())
    }

    private static var window: UIWindow? {
        UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }.first?.windows.first
    }

    private static func pause(_ seconds: Double = 1.2) async {
        try? await Task.sleep(nanoseconds: UInt64(seconds * 1_000_000_000))
    }

    private static func expect(_ condition: Bool, _ what: String) {
        print("\(condition ? "ok  " : "FAIL") \(what)")
        if !condition { problems.append(what) }
    }

    private static func picture(_ name: String) async {
        await pause()
        guard let window, let out = environment["HAYZ_SHOTS"] else { return }
        shots += 1
        let format = UIGraphicsImageRendererFormat()
        format.scale = 2
        let image = UIGraphicsImageRenderer(bounds: window.bounds, format: format).image { _ in
            window.drawHierarchy(in: window.bounds, afterScreenUpdates: true)
        }
        let file = String(format: "%02d-%@.png", shots, name)
        try? image.pngData()?.write(to: URL(fileURLWithPath: out).appendingPathComponent(file))
    }

    static func walkThrough(_ model: AppModel) async {
        guard environment["HAYZ_SHOTS"] != nil, let address = environment["HAYZ_SERVER"],
              let code = environment["HAYZ_CODE"] else { return }
        if let scene = window?.windowScene {
            scene.sizeRestrictions?.minimumSize = CGSize(width: 393, height: 852)
            scene.sizeRestrictions?.maximumSize = CGSize(width: 393, height: 852)
        }
        model.appearance = .light
        await pause(2)
        expect(window?.traitCollection.userInterfaceStyle == .light, "light by default or when chosen")
        expect(model.backStack.current == .setup, "first start opens Setup")
        model.changeAddress(address)
        await pause()
        await picture("setup")
        model.setUp(cleanCode(code))
        await pause(2)
        expect(model.info.setUp && model.setupProgress == .connectedFirst, "paired with the server")
        await picture("setup-done")
        model.goHome()
        await pause()
        expect(model.status == .online, "online")
        expect(!model.voice.listening && model.backStack.current == .home, "Home stays Home, not listening")
        await picture("home-light")
        expect(!model.voice.listening, "still not listening after the picture")
        model.draft = "Set a timer for 5 minutes"
        model.sendFromHome()
        await pause()
        let notice = window?.rootViewController?.presentedViewController as? UIAlertController
        expect(notice?.title == "Before you chat" && model.chat.messages.isEmpty,
               "the AI notice shows first and nothing is sent yet")
        // Pressing the button closes the notice, then runs it.
        model.noticeShown = false
        model.acceptNotice()
        await pause(2)
        expect(model.chat.messages.count == 2, "a reply arrived")
        expect(model.chat.provider == "fake", "from the pretend AI")
        await picture("chat-light")
        model.draft = "remember my locker is 14"
        model.sendDraft()
        await pause()
        expect(model.chat.messages.last?.failure == .keptOnPhone, "memory request kept on the phone")
        await picture("chat-kept-on-phone")
        model.openTab(.history)
        await picture("history")
        model.goHome()
        model.saveNote(nil, "Buy milk and eggs")
        model.saveNote(nil, "याद नहीं: دودھ لانا ہے")
        model.open(.notes)
        await picture("notes")
        model.openTab(.tools)
        await picture("tools")
        model.openTab(.settings)
        model.profileOpen = .connection
        model.profileAdvanced = true
        await picture("profile-connection")
        model.profileAdvanced = false
        model.profileOpen = .privacy
        await picture("profile-privacy")
        model.profileOpen = .appearance
        await picture("profile-appearance")
        model.goHome()
        model.mic()
        await pause()
        expect(model.voice.listening, "listening")
        await picture("listening-light")
        model.appearance = .dark
        await picture("listening-dark")
        expect(window?.traitCollection.userInterfaceStyle == .dark, "dark when chosen")
        model.mic()
        await picture("home-dark")
        model.openTab(.history)
        await pause(0.5)
        if let first = model.history?.first { model.openChat(first.id) }
        await picture("chat-dark")
        model.openTab(.settings)
        await picture("profile-dark")
        model.setAi(false)
        model.goHome()
        await picture("home-ai-off-dark")
        model.setAi(true)
        await pause()
        model.deleteEverything()
        await pause(2)
        expect(!model.info.setUp && model.deleted?.complete == true, "delete all data")
        model.appearance = .light
        print("\(shots) pictures, \(problems.count) problems")
        exit(problems.isEmpty ? 0 : 1)
    }
}
#endif
