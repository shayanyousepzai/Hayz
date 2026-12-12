// Alarms and timers through Apple's AlarmKit (iOS 26 and newer). They ring like the Clock app's
// own, even on silent, and are stopped from the lock screen. A timer is an alarm at a fixed moment,
// so no countdown on the lock screen is needed. Older iPhones cannot do this, and the card says so.

import Foundation
import SwiftUI
#if canImport(AlarmKit)
import AlarmKit
#endif

#if canImport(AlarmKit)
@available(iOS 26.0, *)
struct HayzAlarm: AlarmMetadata {}
#endif

@MainActor
enum PhoneClock {
    /// `.done` once set, `.noApp` on an iPhone without AlarmKit, `.dismissed` when not allowed.
    static func alarm(hour: Int, minute: Int, label: String?) async -> ActionStatus {
        #if canImport(AlarmKit)
        if #available(iOS 26.0, *) {
            let time = Alarm.Schedule.Relative.Time(hour: hour, minute: minute)
            let schedule = Alarm.Schedule.relative(Alarm.Schedule.Relative(time: time, repeats: .never))
            return await set(schedule, title: label ?? "Alarm")
        }
        #endif
        return .noApp
    }

    static func timer(seconds: Int, label: String?) async -> ActionStatus {
        #if canImport(AlarmKit)
        if #available(iOS 26.0, *) {
            return await set(.fixed(Date().addingTimeInterval(Double(seconds))), title: label ?? "Timer done")
        }
        #endif
        return .noApp
    }

    #if canImport(AlarmKit)
    @available(iOS 26.0, *)
    private static func set(_ schedule: Alarm.Schedule, title: String) async -> ActionStatus {
        let manager = AlarmManager.shared
        if manager.authorizationState == .notDetermined {
            _ = try? await manager.requestAuthorization()
        }
        guard manager.authorizationState == .authorized else { return .dismissed }
        let stop = AlarmButton(text: "Stop", textColor: .white, systemImageName: "stop.circle")
        let alert = AlarmPresentation.Alert(title: LocalizedStringResource(stringLiteral: title), stopButton: stop,
                                            secondaryButton: nil, secondaryButtonBehavior: nil)
        let attributes = AlarmAttributes<HayzAlarm>(presentation: AlarmPresentation(alert: alert), metadata: HayzAlarm(),
                                                    tintColor: Color(red: 0.89, green: 0.94, blue: 0.63))
        let configuration = AlarmManager.AlarmConfiguration<HayzAlarm>(
            countdownDuration: nil, schedule: schedule, attributes: attributes, stopIntent: nil, secondaryIntent: nil,
            sound: .default)
        do {
            _ = try await manager.schedule(id: UUID(), configuration: configuration)
            return .done
        } catch {
            return .failed
        }
    }
    #endif
}
