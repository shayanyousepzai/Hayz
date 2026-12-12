// The whole screen while the microphone is open for a message.
// Mirrors android/.../ui/voice/ListeningScreen.kt and Orb.kt (the Mist orb, D-059).

import SwiftUI

struct ListeningScreen: View {
    @Environment(\.brand) private var brand
    let model: AppModel

    var body: some View {
        let state = model.voice
        ScreenBase {
            HStack {
                Spacer()
                RoundButton(icon: "xmark", label: "Stop listening") { model.mic() }
            }
            ScrollingBody {
                Text(state.secondTry ? "I didn’t catch that. Say it again." : "Listening…")
                    .font(Face.headlineMedium).multilineTextAlignment(.center)
                // The words as they are heard, or the invitation to speak.
                Text(state.heard.isEmpty ? "Speak now" : state.heard)
                    .font(Face.titleMedium).foregroundStyle(brand.textMuted)
                    .multilineTextAlignment(.center).lineLimit(4).truncationMode(.head)
                Orb(size: 240)
                VoiceWave()
                if let onPhone = state.onPhone {
                    Text(onPhone ? "Your voice is turned into words on this phone."
                         : "The phone’s speech service may send the sound over the internet.")
                        .font(Face.bodyMedium).foregroundStyle(brand.textMuted).multilineTextAlignment(.center)
                }
            }
            Button { model.mic() } label: {
                HStack(spacing: 10) {
                    Image(systemName: "stop.fill")
                    Text("Tap to stop").font(Face.labelLarge)
                }
                .padding(.horizontal, 24).frame(minHeight: 52)
                .glass(Capsule()).contentShape(Capsule())
            }
            .buttonStyle(.plain)
        }
    }
}

// The Mist orb (D-059): a turning metal ring with a dark heart, under a warm-to-cool beam.
private let warm = Color(argb: 0xFFFFD678)
private let lime = Color(argb: 0xFFE3F0A0)
private let cool = Color(argb: 0xFF8CDCF0)
private let steel = Color(argb: 0xFF8D9A93)
private let deepSteel = Color(argb: 0xFF5F6B65)

/// The voice orb: a soft halo, a polished metal ring that turns while listening, a dark heart with
/// five sound bars. Still when the phone asks for less movement.
struct Orb: View {
    @Environment(\.accessibilityReduceMotion) private var still
    @Environment(\.brand) private var brand
    let size: CGFloat
    var active = true

    var body: some View {
        // The halo is fainter on the dark screen.
        let halo = brand.dark ? 0.28 : 0.7
        let moving = active && !still
        return TimelineView(.animation(paused: !moving)) { time in
            let turn = moving ? time.date.timeIntervalSinceReferenceDate.truncatingRemainder(dividingBy: 2.6) / 2.6 : 0
            Canvas { context, canvas in
                let centre = CGPoint(x: canvas.width / 2, y: canvas.height / 2)
                let full = min(canvas.width, canvas.height) / 2
                let breath = sin(turn * 2 * .pi)
                let ring = full * (0.72 + 0.02 * breath)
                let heart = ring * 0.8
                func circle(_ radius: CGFloat, at point: CGPoint? = nil) -> Path {
                    let middle = point ?? centre
                    return Path(ellipseIn: CGRect(x: middle.x - radius, y: middle.y - radius, width: radius * 2, height: radius * 2))
                }
                context.fill(circle(full), with: .radialGradient(
                    Gradient(stops: [.init(color: Color(argb: 0xFFE6F5EB).opacity(halo), location: 0.5),
                                     .init(color: .white.opacity(0), location: 1)]),
                    center: centre, startRadius: 0, endRadius: full))
                context.fill(circle(ring), with: .conicGradient(
                    Gradient(colors: [.white, steel, Color(argb: 0xFFF4F7F5), deepSteel, .white]),
                    center: centre, angle: .degrees(turn * 360)))
                let light = CGPoint(x: centre.x - heart * 0.2, y: centre.y - heart * 0.3)
                context.fill(circle(heart), with: .radialGradient(
                    Gradient(stops: [.init(color: Color(argb: 0xFF3A403D), location: 0), .init(color: Color(argb: 0xFF121413), location: 0.7),
                                     .init(color: Color(argb: 0xFF0B0C0C), location: 1)]),
                    center: light, startRadius: 0, endRadius: heart * 1.3))
                // Five sound bars in the heart, taller in the middle, gently moving while listening.
                let bar = heart * 0.11
                for (index, share) in [0.25, 0.55, 0.9, 0.55, 0.25].enumerated() {
                    let wobble = moving ? 0.85 + 0.15 * sin((turn * 2 + Double(index) / 5) * 2 * .pi) : 1
                    let half = heart * 0.42 * share * wobble
                    let x = centre.x + CGFloat(index - 2) * bar * 2.1
                    var line = Path()
                    line.move(to: CGPoint(x: x, y: centre.y - half))
                    line.addLine(to: CGPoint(x: x, y: centre.y + half))
                    context.stroke(line, with: .color(Color(argb: 0xFFF4FCFF)), style: StrokeStyle(lineWidth: bar, lineCap: .round))
                }
            }
        }
        .frame(width: size, height: size)
        .accessibilityHidden(true)
    }
}

/// Flowing lines under the orb. Decoration only: it does not measure how loud you are.
private struct VoiceWave: View {
    @Environment(\.accessibilityReduceMotion) private var still

    var body: some View {
        TimelineView(.animation(paused: still)) { time in
            let turn = still ? 0 : time.date.timeIntervalSinceReferenceDate.truncatingRemainder(dividingBy: 1.8) / 1.8
            Canvas { context, size in
                for (line, color) in [warm, lime, cool].enumerated() {
                    var path = Path()
                    for step in 0...60 {
                        let x = Double(step) / 60
                        // Flat at both ends, widest in the middle.
                        let reach = sin(x * .pi) * size.height * (0.45 - Double(line) * 0.09)
                        let y = size.height / 2 + reach * sin((x * (2 + Double(line) * 0.7) + turn + Double(line) / 3) * 2 * .pi)
                        let point = CGPoint(x: x * size.width, y: y)
                        if step == 0 { path.move(to: point) } else { path.addLine(to: point) }
                    }
                    context.stroke(path, with: .color(color.opacity(0.8)), lineWidth: 2)
                }
            }
        }
        .frame(height: 72)
        .accessibilityHidden(true)
    }
}
