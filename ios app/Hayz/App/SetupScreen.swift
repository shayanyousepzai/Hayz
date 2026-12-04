// Connects the phone to the server with a one-time code.
// Mirrors android/.../ui/setup/SetupScreen.kt.

import SwiftUI

private func withDash(_ code: String) -> String {
    code.count > 4 ? "\(code.prefix(4))-\(code.dropFirst(4))" : code
}

struct SetupScreen: View {
    @Environment(\.brand) private var brand
    let model: AppModel
    @State private var typed = ""
    @FocusState private var focused: Bool

    var body: some View {
        let progress = model.setupProgress
        let done = progress == .connected || progress == .connectedFirst
        let code = cleanCode(typed)
        let canConnect = code.count == pairingCodeLength && progress != .connecting
        ScreenBase {
            BackBar(title: "Setup") { model.back() }
            ScrollingBody {
                CatHero(mood: setupMood(progress), size: done ? 176 : 110)
                if done {
                    Text("Your phone is connected.").font(Face.bodyLarge)
                } else {
                    Text(hint(progress)).font(Face.bodyLarge).multilineTextAlignment(.center)
                    if model.notice == .onlyForgotten { DisconnectNotice(result: .onlyForgotten) }
                    GlassCard {
                        Text("1. On your computer, with the server running, open the backend folder and run:")
                            .font(Face.bodyMedium)
                        Text(verbatim: ".\\.venv\\Scripts\\python.exe -m app.cli pair").font(Face.mono).textSelection(.enabled)
                        Text("2. Type the code it shows.").font(Face.bodyMedium)
                        TextField("Code", text: $typed)
                            .font(Face.monoLarge)
                            .textInputAutocapitalization(.characters)
                            .autocorrectionDisabled()
                            .keyboardType(.asciiCapable)
                            .submitLabel(.done)
                            .focused($focused)
                            .padding(14)
                            .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(brand.surfaceAlt))
                            .onChange(of: typed) { _, new in
                                let tidy = withDash(cleanCode(new))
                                if tidy != new { typed = tidy }
                            }
                            .onSubmit { if canConnect { connect(code) } }
                    }
                    Text("Setting up this phone signs out any phone set up before.")
                        .font(Face.bodyMedium).foregroundStyle(brand.textMuted).multilineTextAlignment(.center)
                    Text("Server address: \(model.info.address)")
                        .font(Face.bodySmall).foregroundStyle(brand.textMuted).multilineTextAlignment(.center)
                    LinkButton(title: "Change server address") { model.openAddress() }
                    if !model.info.setUp { LinkButton(title: "Skip for now") { model.back() } }
                }
            }
            // Below the scrolling part, so it stays in view above the keyboard.
            if done {
                MainButton(title: "Done") { model.back() }
            } else {
                MainButton(title: progress == .connecting ? "Connecting…" : "Connect") { connect(code) }
                    .disabled(!canConnect)
            }
        }
    }

    private func connect(_ code: String) {
        focused = false // puts the keyboard away so the result can be seen
        model.setUp(code)
    }

    private func hint(_ progress: SetupProgress) -> String {
        switch progress {
        case .badCode: return "Make a new code on the computer and try again. Each code works once, for 10 minutes."
        case .unreachable: return "Check that the server is running and that the server address is one this iPhone can reach, then try again."
        case .failed: return "Try again with a new code."
        default: return "Connect this phone to your server. You only do this once."
        }
    }
}
