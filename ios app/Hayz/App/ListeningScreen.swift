// The whole screen while the microphone is open for a message.
// Mirrors android/.../ui/voice/ListeningScreen.kt and Orb.kt.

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
                ZStack {
                    Orb(size: 240)
                    Image(systemName: "mic").font(.system(size: 52, weight: .light))
                        .foregroundStyle(Color(argb: 0xFF1C1C1E))
                }
                .accessibilityHidden(true)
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

private let ice = Color(argb: 0xFF9FD8F5)
private let mint = Color(argb: 0xFFC4F1E8)
private let silver = Color(argb: 0xFFB9C2CC)

/// The glowing voice orb: soft rings, a white heart and a bright turning rim. Still when the
/// phone asks for less movement.
private struct Orb: View {
    @Environment(\.accessibilityReduceMotion) private var still
    @Environment(\.brand) private var brand
    let size: CGFloat

    var body: some View {
        // The white halo is much fainter on the dark screen.
        let halo = brand.dark ? 0.22 : 0.85
        return TimelineView(.animation(paused: still)) { time in
            let turn = still ? 0 : time.date.timeIntervalSinceReferenceDate.truncatingRemainder(dividingBy: 2.6) / 2.6
            Canvas { context, canvas in
                let centre = CGPoint(x: canvas.width / 2, y: canvas.height / 2)
                let full = min(canvas.width, canvas.height) / 2
                let breath = sin(turn * 2 * .pi)
                let core = full * (0.66 + 0.025 * breath)
                func circle(_ radius: CGFloat) -> Path {
                    Path(ellipseIn: CGRect(x: centre.x - radius, y: centre.y - radius, width: radius * 2, height: radius * 2))
                }
                context.fill(circle(full), with: .radialGradient(
                    Gradient(stops: [.init(color: .white.opacity(halo), location: 0.55),
                                     .init(color: .white.opacity(0), location: 1)]),
                    center: centre, startRadius: 0, endRadius: full))
                for ring in [(1.0, 0.14), (0.86 + 0.02 * breath, 0.24)] {
                    context.fill(circle(full * ring.0), with: .color(silver.opacity(ring.1)))
                    context.stroke(circle(full * ring.0 - 1), with: .color(.white.opacity(0.7)), lineWidth: 1)
                }
                context.fill(circle(core), with: .radialGradient(
                    Gradient(stops: [.init(color: .white, location: 0), .init(color: Color(argb: 0xFFF1F8FD), location: 0.6),
                                     .init(color: Color(argb: 0xFFC5DDEC), location: 1)]),
                    center: centre, startRadius: 0, endRadius: core))
                context.stroke(circle(core), with: .conicGradient(
                    Gradient(colors: [.white, ice, .white, mint, silver, .white]),
                    center: centre, angle: .degrees(turn * 360)), lineWidth: 5)
            }
        }
        .frame(width: size, height: size)
    }
}

/// Flowing lines under the orb. Decoration only: it does not measure how loud you are.
private struct VoiceWave: View {
    @Environment(\.accessibilityReduceMotion) private var still

    var body: some View {
        TimelineView(.animation(paused: still)) { time in
            let turn = still ? 0 : time.date.timeIntervalSinceReferenceDate.truncatingRemainder(dividingBy: 1.8) / 1.8
            Canvas { context, size in
                for (line, color) in [ice, silver, mint].enumerated() {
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
