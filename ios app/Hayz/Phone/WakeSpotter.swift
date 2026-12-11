// Listens for "Hey Z" while Hayz is open on screen and hands-free is on (D-057). It uses only the
// speech recognition that runs on the iPhone itself, so the sound never leaves the phone; where the
// phone has none for English, hands-free is not offered. An iPhone lets an app use the microphone in
// the background only while it is recording for you, so Hayz spots the phrase only while it is open.
// Mirrors android/.../wake/WakeSpotter.kt, which uses an on-phone keyword spotter instead.

import AVFoundation
@preconcurrency import Speech

@MainActor
final class WakeSpotter {
    private var engine: AVAudioEngine?
    private var request: SFSpeechAudioBufferRecognitionRequest?
    private var task: SFSpeechRecognitionTask?
    private var restart: Task<Void, Never>?
    private var round = 0
    private var lastWake: Int64?
    /// Told when the phrase is heard.
    var onWake: (() -> Void)?

    /// The English listener that works on the phone itself, or nil if there is none.
    static func recognizer() -> SFSpeechRecognizer? {
        for tag in ["en-IN", "en-US", "en-GB"] {
            if let found = SFSpeechRecognizer(locale: Locale(identifier: tag)), found.supportsOnDeviceRecognition { return found }
        }
        return nil
    }

    static var available: Bool { recognizer() != nil }

    var running: Bool { engine != nil }

    func start() {
        if running { return }
        guard let recognizer = Self.recognizer(), recognizer.isAvailable else { return }
        round += 1
        let mine = round
        do {
            let audio = AVAudioSession.sharedInstance()
            try audio.setCategory(.playAndRecord, mode: .measurement, options: [.mixWithOthers, .defaultToSpeaker, .allowBluetooth])
            try audio.setActive(true)
            let engine = AVAudioEngine()
            let input = engine.inputNode
            let format = input.outputFormat(forBus: 0)
            guard format.sampleRate > 0, format.channelCount > 0 else { return }
            let request = SFSpeechAudioBufferRecognitionRequest()
            request.shouldReportPartialResults = true
            // Never sent anywhere: if the phone cannot do it itself, nothing is heard at all.
            request.requiresOnDeviceRecognition = true
            request.contextualStrings = ["Hey Z", "Hayz"]
            Self.feed(input, format, into: request)
            self.engine = engine
            self.request = request
            engine.prepare()
            try engine.start()
            task = recognizer.recognitionTask(with: request) { @Sendable [weak self] result, error in
                let words = result?.bestTranscription.formattedString ?? ""
                let ended = error != nil || (result?.isFinal ?? false)
                DispatchQueue.main.async {
                    MainActor.assumeIsolated {
                        guard let self, mine == self.round else { return }
                        if heardWakePhrase(words) {
                            let now = millisOf(Date())
                            if isNewWake(now: now, last: self.lastWake) {
                                self.lastWake = now
                                self.stop()
                                self.onWake?()
                            }
                        } else if ended {
                            self.again()
                        }
                    }
                }
            }
            // A recognition runs about a minute at most, so it starts afresh before that.
            restart = Task { [weak self] in
                try? await Task.sleep(nanoseconds: 50_000_000_000)
                guard !Task.isCancelled, let self, mine == self.round else { return }
                self.again()
            }
        } catch {
            stop()
        }
    }

    /// Starts listening afresh after a short wait, so a listener that keeps failing cannot spin.
    private func again() {
        stop()
        let mine = round
        restart = Task { [weak self] in
            try? await Task.sleep(nanoseconds: 1_000_000_000)
            guard !Task.isCancelled, let self, mine == self.round else { return }
            self.start()
        }
    }

    func stop() {
        round += 1
        restart?.cancel()
        restart = nil
        task?.cancel()
        task = nil
        request?.endAudio()
        request = nil
        if let engine {
            engine.inputNode.removeTap(onBus: 0)
            engine.stop()
            self.engine = nil
        }
    }

    private nonisolated static func feed(_ input: AVAudioInputNode, _ format: AVAudioFormat,
                                         into request: SFSpeechAudioBufferRecognitionRequest) {
        input.installTap(onBus: 0, bufferSize: 1024, format: format) { buffer, _ in request.append(buffer) }
    }
}
