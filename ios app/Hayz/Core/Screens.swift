// Which screen is showing, and what the cat says.
// Mirrors android/.../ui/navigation/BackStack.kt and ui/cat/CatMood.kt.

import Foundation

/// The screens of the app (docs/09-SCREEN-PLAN.md §4).
enum Screen: Equatable { case home, chat, history, notes, tools, settings, setup, reminders, memory, lists, photo, signIn }

/// The trail of screens opened from Home. Back always returns to the one before.
struct BackStack: Equatable {
    private var screens: [Screen] = [.home]

    var current: Screen { screens.last ?? .home }
    var canGoBack: Bool { screens.count > 1 }

    /// Opening the screen already showing does nothing, so a double tap opens it once.
    func open(_ screen: Screen) -> BackStack {
        if screen == current { return self }
        var next = self
        next.screens.append(screen)
        return next
    }

    func back() -> BackStack {
        if !canGoBack { return self }
        var next = self
        next.screens.removeLast()
        return next
    }
}

/// Light, dark, or whatever the phone is set to (D-053).
enum Appearance: String, CaseIterable, Equatable {
    case light = "LIGHT", dark = "DARK", system = "SYSTEM"

    /// Dark until another is chosen: the Mist look is made for it (D-059).
    static func of(_ name: String?) -> Appearance { name.flatMap(Appearance.init(rawValue:)) ?? .dark }

    var words: String {
        switch self {
        case .light: return "Light"
        case .dark: return "Dark"
        case .system: return "System"
        }
    }
}

/// How long without a touch before the cat sleeps.
let restAfterSeconds: Double = 120

enum Pose: Equatable { case idle, listening, thinking, speaking, error, sleeping, excited, offline }

/// What the cat is doing and the words that go with it.
struct CatMood: Equatable {
    let pose: Pose
    let words: String
}

func setupMood(_ progress: SetupProgress) -> CatMood {
    switch progress {
    case .waiting: return CatMood(pose: .idle, words: "Ready")
    case .connecting: return CatMood(pose: .idle, words: "Connecting…")
    case .badCode: return CatMood(pose: .error, words: "Wrong or old code")
    case .unreachable: return CatMood(pose: .error, words: "Can’t reach your server")
    case .failed: return CatMood(pose: .error, words: "That didn’t work")
    case .connectedFirst: return CatMood(pose: .excited, words: "All set")
    case .connected: return CatMood(pose: .idle, words: "All set")
    }
}

/// When more than one thing is true, the first of these wins: sleeping because AI is off,
/// listening, thinking, error, speaking, offline, sleeping because untouched, ready.
func catMood(_ connection: HealthState, resting: Bool, thinking: Bool = false, failure: ChatFailure? = nil,
             aiOff: Bool = false, listening: Bool = false, speaking: Bool = false) -> CatMood {
    if aiOff { return CatMood(pose: .sleeping, words: "Sleeping") }
    if listening { return CatMood(pose: .listening, words: "Listening…") }
    if thinking { return CatMood(pose: .thinking, words: "Thinking…") }
    // A message kept on the phone is not something that went wrong.
    if let failure, failure != .keptOnPhone { return CatMood(pose: .error, words: catWords(failure)) }
    if speaking { return CatMood(pose: .speaking, words: "Speaking") }
    if connection == .offline { return CatMood(pose: .offline, words: "I’m offline") }
    if resting { return CatMood(pose: .sleeping, words: "Sleeping") }
    return CatMood(pose: .idle, words: "Ready")
}

private func catWords(_ failure: ChatFailure) -> String {
    switch failure {
    case .unreachable: return "Can’t reach your server"
    case .aiNotAnswering: return "The AI isn’t answering"
    case .quota: return "Free limit reached"
    case .blocked: return "Can’t help with that"
    case .tooMany: return "Too many messages"
    case .notSetUp: return "Setup needed"
    case .other, .interrupted, .aiOff, .keptOnPhone: return "That didn’t work"
    }
}
