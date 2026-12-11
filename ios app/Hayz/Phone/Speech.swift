// The iPhone's own speech-to-text and text-to-speech. Listening is tap-to-talk only.
// Mirrors android/.../voice/AndroidEars.kt and AndroidMouth.kt.

import AVFoundation
@preconcurrency import Speech

/// Asking to use the microphone and speech recognition.
@MainActor
protocol VoicePermissions {
    func request() async -> Bool
    /// True once both have been allowed, without asking.
    var granted: Bool { get }
}

extension VoicePermissions {
    var granted: Bool { false }
}

@MainActor
struct PhoneVoicePermissions: VoicePermissions {
    var granted: Bool {
        SFSpeechRecognizer.authorizationStatus() == .authorized && AVAudioApplication.shared.recordPermission == .granted
    }

    func request() async -> Bool {
        let speech = await withCheckedContinuation { answer in
            SFSpeechRecognizer.requestAuthorization { @Sendable status in answer.resume(returning: status == .authorized) }
        }
        if !speech { return false }
        return await AVAudioApplication.requestRecordPermission()
    }
}

// An iPhone does not say when someone has stopped talking, so Hayz waits for a pause.
private let waitForFirstWord: Double = 6
private let pauseThatEnds: Double = 1.6

@MainActor
final class PhoneEars: Ears {
    private var engine: AVAudioEngine?
    private var request: SFSpeechAudioBufferRecognitionRequest?
    private var task: SFSpeechRecognitionTask?
    private var timer: Task<Void, Never>?
    private var round = 0
    private var words = ""

    /// The listener for the language, or one for the same language in another country.
    private func recognizer(for language: VoiceLanguage) -> SFSpeechRecognizer? {
        let supported = SFSpeechRecognizer.supportedLocales().map { $0.identifier.replacingOccurrences(of: "_", with: "-") }
        let family = language.tag.prefix(3)
        guard let tag = supported.first(where: { $0 == language.tag })
            ?? supported.filter({ $0.hasPrefix(family) }).sorted().first else { return nil }
        return SFSpeechRecognizer(locale: Locale(identifier: tag))
    }

    func listen(_ language: VoiceLanguage, on: @escaping @MainActor (EarEvent) -> Void) {
        stop()
        guard let recognizer = recognizer(for: language) else { return on(.failed(.noLanguage)) }
        guard recognizer.isAvailable else { return on(.failed(.needsInternet)) }
        // The listener that works on the phone is preferred.
        start(recognizer, onPhone: recognizer.supportsOnDeviceRecognition, on: on)
    }

    private func start(_ recognizer: SFSpeechRecognizer, onPhone: Bool, on: @escaping @MainActor (EarEvent) -> Void) {
        stop()
        let mine = round
        do {
            let audio = AVAudioSession.sharedInstance()
            try audio.setCategory(.playAndRecord, mode: .measurement, options: [.duckOthers, .defaultToSpeaker])
            try audio.setActive(true, options: .notifyOthersOnDeactivation)
            let engine = AVAudioEngine()
            let input = engine.inputNode
            let format = input.outputFormat(forBus: 0)
            // With no working microphone, listening to it would crash the app.
            guard format.sampleRate > 0, format.channelCount > 0 else { return on(.failed(.failed)) }
            let request = SFSpeechAudioBufferRecognitionRequest()
            request.shouldReportPartialResults = true
            request.requiresOnDeviceRecognition = onPhone
            Self.feed(input, format, into: request)
            self.engine = engine
            self.request = request
            engine.prepare()
            try engine.start()
            task = recognizer.recognitionTask(with: request) { @Sendable [weak self] result, error in
                let text = result?.bestTranscription.formattedString
                let final = result?.isFinal ?? false
                let problem = error.map { ($0 as NSError) }.map { (domain: $0.domain, code: $0.code) }
                DispatchQueue.main.async {
                    MainActor.assumeIsolated {
                        guard let self, mine == self.round else { return }
                        if let text, !text.isEmpty {
                            self.words = text
                            if final { return self.finish(on) }
                            on(.partial(text))
                            // News may have closed the microphone.
                            if mine == self.round { self.wait(pauseThatEnds, on) }
                        }
                        guard let problem else { return }
                        if !self.words.isEmpty { return self.finish(on) }
                        // 1110 is Apple's number for "no speech was heard".
                        if problem.code == 1110 { return on(.failed(.notHeard)) }
                        if onPhone { return self.start(recognizer, onPhone: false, on: on) }
                        on(.failed(problem.domain == NSURLErrorDomain ? .needsInternet : .failed))
                    }
                }
            }
            on(.ready(onPhone: onPhone))
            if mine == round { wait(waitForFirstWord, on) }
        } catch {
            stop()
            on(.failed(.failed))
        }
    }

    // Kept apart from the screen's thread: the sound arrives on the audio thread.
    private nonisolated static func feed(_ input: AVAudioInputNode, _ format: AVAudioFormat,
                                         into request: SFSpeechAudioBufferRecognitionRequest) {
        input.installTap(onBus: 0, bufferSize: 1024, format: format) { buffer, _ in request.append(buffer) }
    }

    private func wait(_ seconds: Double, _ on: @escaping @MainActor (EarEvent) -> Void) {
        timer?.cancel()
        let mine = round
        timer = Task { [weak self] in
            try? await Task.sleep(nanoseconds: UInt64(seconds * 1_000_000_000))
            guard !Task.isCancelled, let self, mine == self.round else { return }
            self.finish(on)
        }
    }

    /// Hands over what was heard; empty means nothing was.
    private func finish(_ on: @MainActor (EarEvent) -> Void) {
        let heard = words
        stop()
        on(.heard(heard))
    }

    func stop() {
        round += 1
        words = ""
        timer?.cancel()
        timer = nil
        task?.cancel()
        task = nil
        request?.endAudio()
        request = nil
        if let engine {
            engine.inputNode.removeTap(onBus: 0)
            engine.stop()
            self.engine = nil
            try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
        }
    }
}

@MainActor
final class PhoneMouth: NSObject, Mouth, AVSpeechSynthesizerDelegate {
    private let speaker = AVSpeechSynthesizer()
    private var saying: ObjectIdentifier?
    private var report: (@MainActor (MouthEvent) -> Void)?

    override init() {
        super.init()
        speaker.delegate = self
    }

    func say(_ text: String, tag: String, on: @escaping @MainActor (MouthEvent) -> Void) {
        stop()
        let family = tag.prefix(3)
        guard let voice = AVSpeechSynthesisVoice(language: tag)
            ?? AVSpeechSynthesisVoice.speechVoices().first(where: { $0.language.hasPrefix(family) })
        else { return on(.noVoice) }
        let audio = AVAudioSession.sharedInstance()
        try? audio.setCategory(.playback, mode: .spokenAudio, options: [.duckOthers])
        try? audio.setActive(true)
        let utterance = AVSpeechUtterance(string: text)
        utterance.voice = voice
        // The speed and height of the voice (docs/03-AI-AND-MEMORY.md §7).
        utterance.rate = AVSpeechUtteranceDefaultSpeechRate * 0.98
        utterance.pitchMultiplier = 1.0
        saying = ObjectIdentifier(utterance)
        report = on
        speaker.speak(utterance)
    }

    func stop() {
        saying = nil
        report = nil
        if speaker.isSpeaking { speaker.stopSpeaking(at: .immediate) }
    }

    nonisolated func speechSynthesizer(_ synthesizer: AVSpeechSynthesizer, didFinish utterance: AVSpeechUtterance) {
        let done = ObjectIdentifier(utterance)
        DispatchQueue.main.async {
            MainActor.assumeIsolated {
                guard done == self.saying, let report = self.report else { return }
                self.saying = nil
                self.report = nil
                try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
                report(.finished)
            }
        }
    }
}
