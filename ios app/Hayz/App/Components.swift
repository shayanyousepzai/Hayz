// Pieces of the glass look shared by the screens.
// Mirrors android/.../ui/common/SignalComponents.kt, Pieces.kt and ui/cat/Cat.kt.

import SwiftUI
import UIKit

extension View {
    /// A pane of glowing glass: light around it, a see-through sheen that is brightest at the top, a
    /// soft shine just inside and a bright rim. `tint` colours it a little.
    func glass<S: InsettableShape>(_ shape: S, tint: Color = .clear) -> some View {
        modifier(Glass(shape: shape, tint: tint))
    }
}

private struct Glass<S: InsettableShape>: ViewModifier {
    @Environment(\.brand) private var brand
    let shape: S
    let tint: Color

    func body(content: Content) -> some View {
        content
            .background { pane.allowsHitTesting(false) }
    }

    private var pane: some View {
        ZStack {
            // The light stays outside the pane, so it does not cloud what shows through.
            shape.stroke(brand.glow, lineWidth: 12).blur(radius: 5)
                .mask {
                    Rectangle().padding(-24)
                        .overlay { shape.blendMode(.destinationOut) }
                        .compositingGroup()
                }
            shape.fill(LinearGradient(
                stops: [.init(color: brand.glassTop, location: 0), .init(color: brand.glassLow, location: 0.5),
                        .init(color: brand.surface, location: 1)],
                startPoint: .top, endPoint: UnitPoint(x: 0.65, y: 1)))
            shape.fill(tint)
            shape.stroke(brand.glow.opacity(0.7), lineWidth: 9).blur(radius: 3.5).clipShape(shape)
            shape.strokeBorder(
                LinearGradient(colors: [brand.edge, brand.edgeFaint, brand.edge],
                               startPoint: .topLeading, endPoint: .bottomTrailing),
                lineWidth: 1.5)
        }
    }
}

/// The soft shapes behind the glass, which are what makes the panes look see-through.
private struct Backdrop: View {
    @Environment(\.brand) private var brand

    // Where each shape sits, as shares of the screen's width and height, and how big it is.
    private let spots: [(Double, Double, Double)] = [
        (0.15, 0.04, 0.34), (0.95, 0.22, 0.30), (0.0, 0.42, 0.28),
        (0.75, 0.54, 0.32), (0.12, 0.74, 0.27), (0.92, 0.92, 0.30),
    ]

    var body: some View {
        Canvas { context, size in
            context.fill(Path(CGRect(origin: .zero, size: size)), with: .color(brand.background))
            for (index, spot) in spots.enumerated() {
                let colour = brand.glows[index]
                let centre = CGPoint(x: size.width * spot.0, y: size.height * spot.1)
                let radius = max(size.width, size.height) * spot.2
                let circle = Path(ellipseIn: CGRect(x: centre.x - radius, y: centre.y - radius,
                                                    width: radius * 2, height: radius * 2))
                context.fill(circle, with: .radialGradient(
                    Gradient(stops: [.init(color: colour, location: 0), .init(color: colour.opacity(0.85), location: 0.5),
                                     .init(color: colour.opacity(0), location: 1)]),
                    center: centre, startRadius: 0, endRadius: radius))
            }
        }
        .ignoresSafeArea()
        .accessibilityHidden(true)
    }
}

/// Room at the sides of a scrolling area, so the light around the panes is not cut off.
let glowRoom: CGFloat = 8

/// The base of every screen.
struct ScreenBase<Content: View>: View {
    @Environment(\.brand) private var brand
    /// True where the floating bar is: the screen then runs on underneath it.
    var underBar = false
    @ViewBuilder let content: Content

    var body: some View {
        VStack(spacing: 0) { content }
            .padding(.horizontal, 20)
            .padding(.top, 12)
            .padding(.bottom, underBar ? 0 : 12)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
            .foregroundStyle(brand.text)
            .background(Backdrop())
    }
}

/// The middle of a screen: takes the spare height, centres what is in it and scrolls if too tall.
struct ScrollingBody<Content: View>: View {
    @ViewBuilder let content: Content

    var body: some View {
        GeometryReader { space in
            ScrollView {
                VStack(spacing: 16) { content }
                    .padding(.vertical, 16)
                    .padding(.horizontal, glowRoom)
                    .frame(maxWidth: .infinity, minHeight: space.size.height)
            }
            .scrollIndicators(.hidden)
            .scrollDismissesKeyboard(.interactively)
        }
        .padding(.horizontal, -glowRoom)
    }
}

struct RoundButton: View {
    @Environment(\.brand) private var brand
    let icon: String
    let label: String
    var action: () -> Void

    var body: some View {
        Button(action: action) {
            Image(systemName: icon).font(.system(size: 18, weight: .medium))
                .foregroundStyle(brand.text)
                .frame(width: 44, height: 44)
                .glass(Circle())
                .contentShape(Circle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(label)
    }
}

/// Back arrow and screen name, with room for buttons at the other end.
struct BackBar<Trailing: View>: View {
    let title: String
    let onBack: () -> Void
    @ViewBuilder var trailing: Trailing

    var body: some View {
        HStack(spacing: 10) {
            RoundButton(icon: "chevron.left", label: "Back", action: onBack)
            Text(title).font(Face.titleLarge).accessibilityAddTraits(.isHeader)
            Spacer(minLength: 8)
            trailing
        }
    }
}

extension BackBar where Trailing == EmptyView {
    init(title: String, onBack: @escaping () -> Void) {
        self.init(title: title, onBack: onBack) { EmptyView() }
    }
}

/// A plain text button, for second choices.
struct LinkButton: View {
    @Environment(\.brand) private var brand
    @Environment(\.isEnabled) private var enabled
    let title: String
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(title).font(Face.labelLarge).foregroundStyle(enabled ? brand.text : brand.textMuted)
                .frame(minHeight: 44).padding(.horizontal, 6).contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }
}

/// A quiet button.
struct GlassButton: View {
    @Environment(\.brand) private var brand
    @Environment(\.isEnabled) private var enabled
    let title: String
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(title).font(Face.labelLarge).multilineTextAlignment(.center)
                .foregroundStyle(enabled ? brand.text : brand.textMuted)
                .padding(.horizontal, 20).padding(.vertical, 8)
                .frame(maxWidth: .infinity, minHeight: 52)
                .glass(Capsule())
                .contentShape(Capsule())
        }
        .buttonStyle(.plain)
    }
}

/// The main button of a screen: solid graphite (white in dark mode). One per screen.
struct MainButton: View {
    @Environment(\.brand) private var brand
    @Environment(\.isEnabled) private var enabled
    let title: String
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(title).font(Face.labelLarge)
                .foregroundStyle(enabled ? brand.onPrimary : brand.textMuted)
                .padding(.horizontal, 20).padding(.vertical, 8)
                .frame(maxWidth: .infinity, minHeight: 52)
                .background(Capsule().fill(enabled ? brand.primary : brand.surfaceAlt))
                .contentShape(Capsule())
        }
        .buttonStyle(.plain)
    }
}

struct GlassCard<Content: View>: View {
    var padding: CGFloat = 20
    var gap: CGFloat = 12
    @ViewBuilder let content: Content

    var body: some View {
        VStack(alignment: .leading, spacing: gap) { content }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(padding)
            .glass(RoundedRectangle(cornerRadius: 26, style: .continuous))
    }
}

/// A small centred message for a screen that has nothing to list yet.
struct EmptyNote: View {
    @Environment(\.brand) private var brand
    let title: String
    let hint: String

    var body: some View {
        Text(title).font(Face.headlineSmall).multilineTextAlignment(.center)
        Text(hint).font(Face.bodyLarge).foregroundStyle(brand.textMuted).multilineTextAlignment(.center)
    }
}

struct StatusDot: View {
    @Environment(\.brand) private var brand
    let status: LinkStatus

    var body: some View {
        Circle().fill(color).frame(width: 7, height: 7).accessibilityHidden(true)
    }

    private var color: Color {
        switch status {
        case .notChecked, .aiOff: return brand.textMuted
        case .checking, .setupNeeded: return brand.warning
        case .online: return brand.success
        case .offline: return brand.error
        }
    }
}

/// ONLINE, OFFLINE and so on. The words carry the meaning; the dot only supports them.
struct StatusChip: View {
    @Environment(\.brand) private var brand
    let status: LinkStatus

    var body: some View {
        HStack(spacing: 6) {
            StatusDot(status: status)
            Text(Words.status(status)).font(Face.labelMedium).foregroundStyle(brand.textMuted)
        }
        .padding(.horizontal, 10).padding(.vertical, 5)
        .glass(Capsule())
        .accessibilityElement(children: .combine)
    }
}

/// Stands where the message box would be while AI is off, because nothing can be sent.
struct AiOffNote: View {
    let onSettings: () -> Void

    var body: some View {
        GlassCard {
            Text("AI is off. Nothing is sent from this phone.").font(Face.bodyLarge)
            GlassButton(title: "Open Settings", action: onSettings)
        }
    }
}

struct DisconnectNotice: View {
    @Environment(\.brand) private var brand
    let result: DisconnectResult

    var body: some View {
        Text(result == .onlyForgotten
             ? "This phone forgot its key, but the server could not be told. Also sign the phone out on the computer: run “app.cli devices”, then “app.cli revoke” with its number."
             : "Disconnected.")
            .font(Face.bodyLarge)
            .foregroundStyle(result == .onlyForgotten ? brand.warning : brand.text)
    }
}

/// Where a message is typed. A counter appears as the message nears the server's limit.
struct MessageBox: View {
    @Environment(\.brand) private var brand
    @Binding var text: String
    let hint: String
    var searchIcon = false
    let canSend: Bool
    /// With nothing typed, a microphone stands where the send button would be.
    var mic: (() -> Void)? = nil
    var listening = false
    let onSend: () -> Void
    @FocusState private var focused: Bool

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            HStack(spacing: 10) {
                if searchIcon {
                    Image(systemName: "magnifyingglass").foregroundStyle(brand.textMuted).accessibilityHidden(true)
                }
                TextField("", text: $text, prompt: Text(hint).foregroundColor(brand.textMuted), axis: .vertical)
                    .font(Face.bodyLarge)
                    .lineLimit(1...4)
                    .focused($focused)
                    .tint(brand.text)
                    .accessibilityLabel(hint)
                trailing
            }
            .padding(.leading, 18).padding(.trailing, 6).padding(.vertical, 6)
            .frame(minHeight: 56)
            .glass(RoundedRectangle(cornerRadius: 28, style: .continuous))
            .overlay(
                RoundedRectangle(cornerRadius: 28, style: .continuous)
                    .strokeBorder(fitsInOneMessage(text) ? .clear : brand.error, lineWidth: 1.5)
                    .allowsHitTesting(false))
            if let counter = counterFor(text) {
                Text(counter).font(Face.bodySmall)
                    .foregroundStyle(fitsInOneMessage(text) ? brand.textMuted : brand.error)
                    .padding(.leading, 18)
            }
        }
        // Far above what can be sent, so a huge paste cannot overload the app.
        .onChange(of: text) { _, new in
            if new.count > 20_000 { text = String(new.prefix(20_000)) }
        }
    }

    @ViewBuilder private var trailing: some View {
        if let mic, tidied(text).isEmpty {
            Button(action: mic) {
                Image(systemName: "mic").font(.system(size: 18))
                    .frame(width: 44, height: 44)
                    .background(Circle().fill(brand.surfaceAlt))
            }
            .buttonStyle(.plain)
            .disabled(!(canSend || listening))
            .accessibilityLabel(listening ? "Stop listening" : "Speak")
        } else {
            let ready = canSend && fitsInOneMessage(text) && !tidied(text).isEmpty
            Button {
                // Puts the keyboard away so the reply can be seen.
                focused = false
                onSend()
            } label: {
                Image(systemName: "arrow.up").font(.system(size: 18, weight: .semibold))
                    .foregroundStyle(brand.text.opacity(ready ? 1 : 0.4))
                    .frame(width: 44, height: 44)
                    .glass(Circle())
                    .contentShape(Circle())
            }
            .buttonStyle(.plain)
            .disabled(!ready)
            .accessibilityLabel("Send")
        }
    }
}

/// What is being heard, a way to stop the talking, or what went wrong, above the message box.
struct Composer: View {
    @Environment(\.brand) private var brand
    @Environment(\.openURL) private var openURL
    @Bindable var model: AppModel
    var home = false

    var body: some View {
        VStack(spacing: 8) {
            voicePanel
            MessageBox(
                text: $model.draft, hint: home ? "Ask anything…" : "Type a message…", searchIcon: home,
                canSend: model.chat.waitingFor == nil, mic: home ? { model.mic() } : nil,
                listening: model.voice.listening,
                onSend: { if home { model.sendFromHome() } else { model.sendDraft() } })
        }
    }

    @ViewBuilder private var voicePanel: some View {
        let state = model.voice
        if state.listening {
            GlassCard {
                Text(state.confirming ? "Say yes or no" : state.secondTry ? "I didn’t catch that. Say it again." : "Listening…")
                    .font(Face.titleMedium)
                if !state.heard.isEmpty {
                    Text(state.heard).font(Face.bodyLarge).lineLimit(3).truncationMode(.head)
                }
                if let onPhone = state.onPhone {
                    Text(onPhone ? "Your voice is turned into words on this phone."
                         : "The phone’s speech service may send the sound over the internet.")
                        .font(Face.bodyMedium).foregroundStyle(brand.textMuted)
                }
                if state.confirming { GlassButton(title: "Stop listening") { model.mic() } }
            }
        } else if state.speaking {
            GlassButton(title: "Stop speaking") { model.stopSpeaking() }
        } else if let problem = state.problem {
            Text(Words.voiceProblem(problem, model.info.voiceLanguage))
                .font(Face.bodyMedium).foregroundStyle(brand.warning)
                .frame(maxWidth: .infinity, alignment: .leading)
            if problem == .noPermission {
                GlassButton(title: "Open phone settings") {
                    if let url = URL(string: UIApplication.openSettingsURLString) { openURL(url) }
                }
            }
        }
    }
}

/// The cat's face in a pale blue-grey circle.
struct CatAvatar: View {
    @Environment(\.brand) private var brand
    let size: CGFloat

    var body: some View {
        picture("cat_ref_head.png").resizable().scaledToFill()
            .frame(width: size, height: size)
            // Greyer on the dark screen, still pale enough to show a black cat.
            .background(LinearGradient(
                colors: brand.dark ? [Color(argb: 0xFF8F9BA4), Color(argb: 0xFF66727C)]
                    : [Color(argb: 0xFFDCE7EE), Color(argb: 0xFFB7CCDB)],
                startPoint: .top, endPoint: .bottom))
            .clipShape(Circle())
            .overlay(Circle().strokeBorder(.white.opacity(brand.dark ? 0.25 : 1), lineWidth: 1.5))
            .glass(Circle())
            .accessibilityHidden(true)
    }
}

/// The cat from the owner's reference picture (D-052). It is one still picture: the words beside it
/// say what is going on, so a screen reader skips it.
struct Cat: View {
    @Environment(\.brand) private var brand
    let width: CGFloat

    var body: some View {
        ZStack {
            // Dark backgrounds get the pale outline, so the black cat can be seen.
            if brand.dark { picture("cat_ref_rim.png").resizable().opacity(0.3) }
            picture("cat_ref.png").resizable()
        }
        .frame(width: width, height: width * 455 / 835)
        .accessibilityHidden(true)
    }
}

/// The large cat on its own, with its words underneath.
struct CatHero: View {
    @Environment(\.brand) private var brand
    let mood: CatMood
    var size: CGFloat = 176

    var body: some View {
        VStack(spacing: 10) {
            Cat(width: size * 1.3)
            Text(mood.words).font(Face.bodyMedium).foregroundStyle(brand.textMuted)
        }
    }
}

/// One place in the bottom bar. The middle one talks instead of opening a screen.
private struct BarItem {
    let label: String
    let icon: String
    let chosenIcon: String
    let screen: Screen?
}

private let barItems = [
    BarItem(label: "Home", icon: "house", chosenIcon: "house.fill", screen: .home),
    BarItem(label: "History", icon: "clock", chosenIcon: "clock.fill", screen: .history),
    BarItem(label: "Talk to Hayz", icon: "mic", chosenIcon: "mic.fill", screen: nil),
    BarItem(label: "Tools", icon: "square.grid.2x2", chosenIcon: "square.grid.2x2.fill", screen: .tools),
    BarItem(label: "Profile", icon: "", chosenIcon: "", screen: .settings),
]

/// The screens that show the bottom bar.
func hasBottomBar(_ screen: Screen) -> Bool { barItems.contains { $0.screen == screen } }

private let barHeight: CGFloat = 62
/// How far the bar floats above the bottom edge of the screen.
let barLift: CGFloat = 21
/// Room a scrolling screen leaves under its last line, so it can be scrolled clear of the bar.
let barRoom: CGFloat = 76

/// Home, History, the microphone, Tools and Profile, in a floating glass bar of icons: a soft pill
/// marks where you are and slides along, also under your finger (the owner's reference picture).
struct BottomBar: View {
    @Environment(\.brand) private var brand
    let model: AppModel
    /// Where the finger is while it slides along the bar.
    @State private var finger: CGFloat? = nil

    // The first and last icons sit this far in from the ends.
    private let end: CGFloat = 43
    private let pill = CGSize(width: 76, height: 50)

    private var chosen: Int? { barItems.firstIndex { $0.screen == model.backStack.current } }

    var body: some View {
        GeometryReader { space in
            let step = (space.size.width - end * 2) / CGFloat(barItems.count - 1)
            let place = { (index: Int) in end + step * CGFloat(index) }
            let nearest = { (x: CGFloat) in
                min(max(Int(((x - end) / step).rounded()), 0), barItems.count - 1)
            }
            let pillAt = finger.map { min(max($0, end), space.size.width - end) } ?? chosen.map(place)
            ZStack {
                if let pillAt {
                    Capsule().fill(brand.text.opacity(0.11))
                        .frame(width: pill.width, height: pill.height)
                        .position(x: pillAt, y: barHeight / 2)
                }
                ForEach(barItems.indices, id: \.self) { index in
                    let item = barItems[index]
                    let on = finger.map { nearest($0) == index } ?? (chosen == index)
                    icon(item, on: on)
                        .frame(width: step, height: barHeight)
                        .contentShape(Rectangle())
                        .position(x: place(index), y: barHeight / 2)
                        .accessibilityElement()
                        .accessibilityLabel(item.label)
                        .accessibilityAddTraits(chosen == index ? [.isButton, .isSelected] : .isButton)
                        .accessibilityAction { press(item) }
                }
            }
            .frame(width: space.size.width, height: barHeight)
            .contentShape(Capsule())
            .gesture(DragGesture(minimumDistance: 0)
                // A tap moves nothing; only a slide drags the pill along.
                .onChanged { drag in
                    if finger != nil || abs(drag.translation.width) > 8 { finger = drag.location.x }
                }
                .onEnded { drag in
                    let index = nearest(drag.location.x)
                    let inside = drag.location.y > -30 && drag.location.y < barHeight + 30
                    finger = nil
                    if inside { press(barItems[index]) }
                })
            .animation(.spring(response: 0.35, dampingFraction: 0.78), value: chosen)
            .animation(.interactiveSpring(), value: finger)
        }
        .frame(height: barHeight)
        .barGlass()
    }

    @ViewBuilder private func icon(_ item: BarItem, on: Bool) -> some View {
        if item.screen == .settings {
            // Where the reference shows your picture, Hayz shows its cat.
            CatFace(size: 28)
                .overlay(Circle().strokeBorder(brand.text, lineWidth: on ? 1.5 : 0).padding(-2.5))
        } else {
            Image(systemName: on ? item.chosenIcon : item.icon)
                .font(.system(size: 23, weight: .medium))
                .foregroundStyle(brand.text)
        }
    }

    private func press(_ item: BarItem) {
        model.wake()
        if let screen = item.screen { model.openTab(screen) } else { model.orb() }
    }
}

/// The small round cat of the bottom bar, without the glass around it.
private struct CatFace: View {
    let size: CGFloat

    var body: some View {
        picture("cat_ref_head.png").resizable().scaledToFill()
            .frame(width: size, height: size)
            .background(Color(argb: 0xFFCBDAE5))
            .clipShape(Circle())
    }
}

private extension View {
    /// Apple's own liquid glass where the iPhone has it (iOS 26 and newer), a blur before that.
    @ViewBuilder func barGlass() -> some View {
        if #available(iOS 26.0, *) {
            glassEffect(.regular.interactive(), in: Capsule())
        } else {
            background(.ultraThinMaterial, in: Capsule())
                .overlay(Capsule().strokeBorder(.white.opacity(0.5), lineWidth: 1).allowsHitTesting(false))
        }
    }
}
