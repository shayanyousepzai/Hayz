// Listening and speaking. The microphone is open only between `listen` and the words arriving, and
// the app never listens while it is talking, so it cannot hear itself.
// Mirrors android/.../voice/Voice.kt, VoiceLanguage.kt, Spoken.kt, SpokenAnswer.kt and SpeechText.kt.

import Foundation

/// The languages you can speak in (D-014).
enum VoiceLanguage: String, CaseIterable, Equatable {
    case english = "ENGLISH", hindi = "HINDI", hinglish = "HINGLISH", urdu = "URDU", arabic = "ARABIC"

    /// What the phone's speech software calls it. Hinglish uses the Indian English listener.
    var tag: String {
        switch self {
        case .english, .hinglish: return "en-IN"
        case .hindi: return "hi-IN"
        case .urdu: return "ur-IN"
        case .arabic: return "ar-SA"
        }
    }

    /// The language saved under `name`, or English if there is none.
    static func of(_ name: String?) -> VoiceLanguage { name.flatMap(VoiceLanguage.init(rawValue:)) ?? .english }
}

enum VoiceProblem: Equatable {
    case notHeard, noPermission, noListener, noLanguage, needsInternet, noVoice, failed
}

/// What happens while the phone listens.
enum EarEvent: Equatable {
    /// The microphone is open. `onPhone` is false when the sound may be sent to Apple's servers.
    case ready(onPhone: Bool)
    /// The words so far. They may still change.
    case partial(String)
    case heard(String)
    case failed(VoiceProblem)
}

/// The phone's speech-to-text.
@MainActor
protocol Ears: AnyObject {
    func listen(_ language: VoiceLanguage, on: @escaping @MainActor (EarEvent) -> Void)
    func stop()
}

enum MouthEvent: Equatable { case finished, noVoice }

/// The phone's text-to-speech.
@MainActor
protocol Mouth: AnyObject {
    func say(_ text: String, tag: String, on: @escaping @MainActor (MouthEvent) -> Void)
    func stop()
}

struct VoiceState: Equatable {
    var listening = false
    /// The words so far, while listening.
    var heard = ""
    /// True when nothing was heard and the phone is listening once more.
    var secondTry = false
    var speaking = false
    var problem: VoiceProblem? = nil
    /// Whether speech is turned into words on the phone itself; nil until known.
    var onPhone: Bool? = nil
    /// True while the microphone waits for a yes or no.
    var confirming = false
}

@MainActor
final class Voice {
    private let ears: Ears
    private let mouth: Mouth
    private let heard: (String) -> Void
    private let onChange: (VoiceState) -> Void

    private(set) var state = VoiceState() {
        didSet { onChange(state) }
    }

    // Count the rounds, so that news about an earlier one is ignored.
    private var listenRound = 0
    private var speakRound = 0
    // True while the app is hidden: it then neither listens nor talks.
    private var away = false
    // Who waits for a yes or no, while the microphone is open for one.
    private var answerTo: ((SpokenAnswer) -> Void)?

    init(ears: Ears, mouth: Mouth, heard: @escaping (String) -> Void, onChange: @escaping (VoiceState) -> Void) {
        self.ears = ears
        self.mouth = mouth
        self.heard = heard
        self.onChange = onChange
    }

    func listen(_ language: VoiceLanguage) {
        if away || state.listening { return }
        stopSpeaking()
        answerTo = nil
        state = VoiceState(listening: true)
        openEars(language)
    }

    /// Asks `question` aloud and then listens once for a yes or no (D-034). Silence and doubt come
    /// back as `.unclear`. There is no answer at all if the question cannot be spoken, is stopped,
    /// or the app is left: the buttons remain for that.
    func confirm(_ question: String, _ language: VoiceLanguage, onAnswer: @escaping (SpokenAnswer) -> Void) {
        if away { return }
        cancel()
        say(question, language) { [weak self] in
            guard let self else { return }
            self.answerTo = onAnswer
            self.state = VoiceState(listening: true, confirming: true)
            self.openEars(language)
        }
    }

    /// Closes the microphone and throws away what was heard.
    func cancel() {
        if !state.listening { return }
        closeEars()
        answerTo = nil
        state = VoiceState()
    }

    /// The user said no to the microphone.
    func refused() {
        stopSpeaking()
        state = VoiceState(problem: .noPermission)
    }

    /// Reads an answer aloud, unless the microphone is open or the app is hidden.
    func answer(_ text: String, _ chosen: VoiceLanguage) { say(text, chosen) {} }

    private func say(_ text: String, _ chosen: VoiceLanguage, finished: @escaping () -> Void) {
        if away || state.listening { return }
        let words = readable(text)
        if words.isEmpty { return }
        stopSpeaking()
        speakRound += 1
        let round = speakRound
        state = VoiceState(speaking: true)
        mouth.say(words, tag: speechTag(for: words, chosen: chosen)) { [weak self] event in
            guard let self, round == self.speakRound else { return }
            self.state = VoiceState(problem: event == .noVoice ? .noVoice : nil)
            if event == .finished { finished() }
        }
    }

    func stopSpeaking() {
        if !state.speaking { return }
        speakRound += 1
        mouth.stop()
        state.speaking = false
    }

    /// The app is being hidden.
    func leave() {
        away = true
        cancel()
        stopSpeaking()
    }

    func comeBack() { away = false }

    func clearProblem() {
        if state.problem != nil { state.problem = nil }
    }

    private func openEars(_ language: VoiceLanguage) {
        listenRound += 1
        let round = listenRound
        ears.listen(language) { [weak self] event in
            guard let self, round == self.listenRound else { return }
            self.on(event, language)
        }
    }

    private func closeEars() {
        listenRound += 1
        ears.stop()
    }

    private func on(_ event: EarEvent, _ language: VoiceLanguage) {
        switch event {
        case let .ready(onPhone): state.onPhone = onPhone
        case let .partial(text): state.heard = text
        case let .heard(text):
            let words = tidied(text)
            if words.isEmpty {
                failed(.notHeard, language)
            } else {
                closeEars()
                state = VoiceState()
                let waiting = answerTo
                answerTo = nil
                if let waiting { waiting(spokenAnswer(words)) } else { heard(words) }
            }
        case let .failed(problem): failed(problem, language)
        }
    }

    // Nothing heard is worth one more go (docs/02-FEATURES.md F-02).
    private func failed(_ problem: VoiceProblem, _ language: VoiceLanguage) {
        closeEars()
        if let waiting = answerTo {
            // No second go at a yes: silence or trouble cancels.
            answerTo = nil
            state = VoiceState()
            waiting(.unclear)
        } else if problem == .notHeard && !state.secondTry {
            state = VoiceState(listening: true, secondTry: true)
            openEars(language)
        } else {
            state = VoiceState(problem: problem)
        }
    }
}

// MARK: - Words heard

struct Spoken: Equatable {
    let draft: String
    let send: Bool
}

/// Words spoken into an empty box are sent at once. If something was being typed, they are added to
/// it and nothing is sent, so nothing typed is lost.
func takeSpoken(_ draft: String, _ heard: String) -> Spoken {
    if tidied(draft).isEmpty { return Spoken(draft: heard, send: true) }
    var start = draft
    while let last = start.last, last.isWhitespace { start.removeLast() }
    return Spoken(draft: "\(start) \(heard)", send: false)
}

/// What was said to a yes-or-no question. Only a clear yes is a yes (D-034).
enum SpokenAnswer: Equatable { case yes, no, unclear }

// The whole of what was said must be one of these; anything more or less is doubt.
private let yesWords: Set<String> = [
    "yes", "yes please", "yeah", "yep", "haan", "haan ji", "ji haan",
    "हाँ", "हां", "जी हाँ", "जी हां", "ہاں", "جی ہاں", "نعم",
]
private let noWords: Set<String> = [
    "no", "no thanks", "nope", "cancel", "stop", "nahi", "nahin",
    "नहीं", "जी नहीं", "نہیں", "جی نہیں", "لا",
]

func spokenAnswer(_ heard: String) -> SpokenAnswer {
    let said = heard.lowercased()
        .replacingOccurrences(of: #"[^\p{L}\p{M}]+"#, with: " ", options: .regularExpression)
        .trimmingCharacters(in: .whitespaces)
    if yesWords.contains(said) { return .yes }
    if noWords.contains(said) { return .no }
    return .unclear
}

// MARK: - Words to say

/// Letters Urdu uses and Arabic does not, and the other way round.
private let urduLetters = Set("ٹڈڑںھہۂۃیےۓپچژگک".unicodeScalars)
private let arabicLetters = Set("ةيكىأإه".unicodeScalars)

/// The answer as it should sound: without the marks that make text bold or a list, with a link read
/// as its words (or as "a link"), and without emoji, none of which should be read out.
func readable(_ text: String) -> String {
    let spoken = text.components(separatedBy: .newlines).map { line in
        withoutEmoji(line
            .replacingOccurrences(of: #"^\s*(#{1,6}|[*\-•])\s+"#, with: "", options: .regularExpression)
            .replacingOccurrences(of: #"\*\*|__|`"#, with: "", options: .regularExpression)
            .replacingOccurrences(of: #"(?<![\w*])\*(\S(?:[^*]*\S)?)\*(?![\w*])"#, with: "$1", options: .regularExpression)
            .replacingOccurrences(of: #"\[([^\]]+)]\((?:https?://|www\.)[^)\s]*\)"#, with: "$1", options: .regularExpression)
            .replacingOccurrences(of: #"(?:https?://|www\.)\S+"#, with: "a link", options: .regularExpression))
    }.joined(separator: " ")
    return tidied(spoken.replacingOccurrences(of: #"\s{2,}"#, with: " ", options: .regularExpression))
}

/// The text without emoji and the joining marks that build them.
private func withoutEmoji(_ text: String) -> String {
    String(String.UnicodeScalarView(text.unicodeScalars.filter { scalar in
        let point = scalar.value
        let emoji = (0x1F000...0x1FAFF).contains(point) || (0x2600...0x27BF).contains(point)
            || (0x2300...0x23FF).contains(point) || (0x2B50...0x2B55).contains(point)
            || (0xE0020...0xE007F).contains(point) || point == 0x200D || point == 0xFE0F || point == 0x20E3
        return !emoji
    }))
}

/// Which voice should read `text`, judged by the letters used most. `chosen` decides only when the
/// letters give no clue.
func speechTag(for text: String, chosen: VoiceLanguage) -> String {
    var latin = 0, devanagari = 0, arabic = 0
    for scalar in text.unicodeScalars {
        switch scalar.value {
        case 0x41...0x5A, 0x61...0x7A: latin += 1
        case 0xC0...0x24F where scalar.properties.isAlphabetic: latin += 1
        case 0x900...0x97F: devanagari += 1
        case 0x600...0x6FF, 0x750...0x77F, 0x8A0...0x8FF, 0xFB50...0xFDFF, 0xFE70...0xFEFF:
            if scalar.properties.isAlphabetic { arabic += 1 }
        default: break
        }
    }
    let most = max(latin, devanagari, arabic)
    if most == 0 { return chosen.tag }
    if most == devanagari { return VoiceLanguage.hindi.tag }
    if most != arabic { return VoiceLanguage.english.tag }
    let urdu = text.unicodeScalars.filter { urduLetters.contains($0) }.count
    let other = text.unicodeScalars.filter { arabicLetters.contains($0) }.count
    if urdu > 0 && urdu >= other { return VoiceLanguage.urdu.tag }
    if other > 0 { return VoiceLanguage.arabic.tag }
    return chosen == .urdu ? VoiceLanguage.urdu.tag : VoiceLanguage.arabic.tag
}
