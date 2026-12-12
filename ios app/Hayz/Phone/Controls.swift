// Phone settings and music by voice, as far as an iPhone allows an app: the torch, the battery, and
// play, pause and skip in Apple's Music app. An iPhone keeps the volume, silent mode, Wi-Fi and
// Bluetooth for you alone, so those answers say where to find them.
// Mirrors android/.../control/PhoneSettings.kt.

import AVFoundation
import MediaPlayer
import UIKit

@MainActor
enum PhoneControls {
    static func run(_ control: PhoneControl) async -> ControlResult {
        switch control {
        case let .torch(on): return torch(on)
        case .battery: return battery()
        case let .media(key): return await media(key)
        case .volume, .ringer, .wifi, .bluetooth: return .notAllowed
        }
    }

    private static func torch(_ on: Bool) -> ControlResult {
        guard let camera = AVCaptureDevice.default(for: .video), camera.hasTorch else { return .noTorch }
        do {
            try camera.lockForConfiguration()
            defer { camera.unlockForConfiguration() }
            if on {
                try camera.setTorchModeOn(level: AVCaptureDevice.maxAvailableTorchLevel)
            } else {
                camera.torchMode = .off
            }
            return .done
        } catch {
            return .failed
        }
    }

    private static func battery() -> ControlResult {
        let device = UIDevice.current
        device.isBatteryMonitoringEnabled = true
        let level = device.batteryLevel
        guard level >= 0 else { return .failed }
        let charging = device.batteryState == .charging || device.batteryState == .full
        return .batteryLevel(percent: Int((level * 100).rounded()), charging: charging)
    }

    /// Apple's Music app is the only player an iPhone lets another app work.
    private static func media(_ key: MediaKey) async -> ControlResult {
        if MPMediaLibrary.authorizationStatus() == .notDetermined {
            _ = await withCheckedContinuation { answer in
                MPMediaLibrary.requestAuthorization { status in answer.resume(returning: status) }
            }
        }
        let player = MPMusicPlayerController.systemMusicPlayer
        switch key {
        case .play: player.play()
        case .pause: player.pause()
        case .next: player.skipToNextItem()
        case .previous: player.skipToPreviousItem()
        }
        return .done
    }
}
