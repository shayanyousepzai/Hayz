// Asking about a photo (D-061) and signing in with Google or email (D-066).
// Mirrors android/.../ui/photo/PhotoAsk.kt and ui/signin/SignInScreen.kt.

import PhotosUI
import SwiftUI
import UIKit

/// Take or pick a photo, type a question, and the photo goes to the AI with that one message. It is
/// made smaller on the phone, sent once, and never saved.
struct PhotoScreen: View {
    @Environment(\.brand) private var brand
    let model: AppModel
    @State private var picked: PhotosPickerItem? = nil
    @State private var image: UIImage? = nil
    @State private var jpeg: Data? = nil
    @State private var question = ""
    @State private var camera = false
    @State private var problem: String? = nil

    var body: some View {
        ScreenBase {
            BackBar(title: "Ask about a photo") { model.back() }
            ScrollingBody {
                if let image {
                    Image(uiImage: image).resizable().scaledToFit()
                        .frame(maxHeight: 320)
                        .clipShape(RoundedRectangle(cornerRadius: 22, style: .continuous))
                        .accessibilityLabel("The photo to ask about")
                } else {
                    CatHero(mood: model.mood, size: 120)
                }
                Text("The photo and your question go to Google, like chat. The photo is made smaller on this phone, sent once and never saved.")
                    .font(Face.bodyMedium).foregroundStyle(brand.textMuted).multilineTextAlignment(.center)
                if let problem { Text(problem).font(Face.bodyMedium).foregroundStyle(brand.warning) }
                HStack(spacing: 12) {
                    if CameraPicker.available { GlassButton(title: "Take a photo") { camera = true } }
                    PhotosPicker(selection: $picked, matching: .images) {
                        Text("Pick a photo").font(Face.labelLarge).foregroundStyle(brand.text)
                            .frame(maxWidth: .infinity, minHeight: 52)
                            .glass(Capsule())
                    }
                }
            }
            if !model.info.aiOn {
                AiOffNote { model.open(.settings) }
            } else if jpeg != nil {
                MessageBox(text: $question, hint: "What do you want to know?", canSend: model.chat.waitingFor == nil) {
                    if let jpeg, model.sendPhoto(question, jpeg: jpeg) {
                        question = ""
                        self.jpeg = nil
                        image = nil
                    }
                }
            }
        }
        .onChange(of: picked) { _, item in
            guard let item else { return }
            Task {
                let data = try? await item.loadTransferable(type: Data.self)
                use(data.flatMap(UIImage.init(data:)))
                picked = nil
            }
        }
        .fullScreenCover(isPresented: $camera) {
            CameraPicker { photo in
                camera = false
                if let photo { use(photo) }
            }
            .ignoresSafeArea()
        }
    }

    private func use(_ photo: UIImage?) {
        guard let photo, let prepared = preparePhoto(photo) else {
            problem = "That photo couldn’t be used. Try another one."
            return
        }
        problem = nil
        image = UIImage(data: prepared)
        jpeg = prepared
    }
}

/// Signing in with Google or with an email address. Firebase keeps the passwords; Hayz never stores one.
struct SignInScreen: View {
    @Environment(\.brand) private var brand
    let model: AppModel
    @State private var email = ""
    @State private var password = ""
    @FocusState private var focused: Bool

    var body: some View {
        let state = model.signIn
        ScreenBase {
            BackBar(title: "Sign in") { model.back() }
            ScrollingBody {
                CatHero(mood: model.mood, size: state.done ? 176 : 110)
                if state.done {
                    Text(state.progress == .doneFirst ? "You’re signed in. Welcome to Hayz." : "You’re signed in.")
                        .font(Face.bodyLarge)
                } else if state.progress == .verifyEmail {
                    verify(state)
                } else {
                    Text("Sign in to use Hayz. Your chats, notes and reminders stay on this phone.")
                        .font(Face.bodyLarge).multilineTextAlignment(.center)
                    if let words = message(state.progress) {
                        Text(words).font(Face.bodyMedium).foregroundStyle(brand.warning).multilineTextAlignment(.center)
                    }
                    if model.canUseGoogle {
                        MainButton(title: "Continue with Google") { model.signInWithGoogle() }.disabled(state.working)
                        Text("or use your email").font(Face.bodyMedium).foregroundStyle(brand.textMuted)
                    }
                    GlassCard {
                        field("Email", text: $email, secure: false)
                        field("Password", text: $password, secure: true)
                        Text("At least \(minPasswordLength) characters.").font(Face.bodySmall).foregroundStyle(brand.textMuted)
                        GlassButton(title: state.working ? "One moment…" : "Sign in with email") { go(create: false) }
                            .disabled(!ready || state.working)
                        HStack {
                            LinkButton(title: "Create account") { go(create: true) }.disabled(!ready || state.working)
                            Spacer()
                            LinkButton(title: "Forgot password?") { model.resetPassword(email) }
                                .disabled(!looksLikeEmail(email) || state.working)
                        }
                    }
                    LinkButton(title: "Use a pairing code instead") { model.openPairing() }
                }
            }
            if state.done { MainButton(title: "Done") { model.goHome() } }
        }
    }

    private var ready: Bool { looksLikeEmail(email) && password.count >= minPasswordLength }

    private func go(create: Bool) {
        focused = false
        model.signInWithEmail(email, password, create: create)
        password = ""
    }

    @ViewBuilder private func verify(_ state: SignInState) -> some View {
        Text("Check your email").font(Face.headlineSmall)
        Text("We sent a link to \(state.email). Open it, then come back and tap I’ve verified. It may be in your spam folder.")
            .font(Face.bodyLarge).multilineTextAlignment(.center)
        MainButton(title: state.working ? "One moment…" : "I’ve verified") { model.checkVerified() }.disabled(state.working)
        GlassButton(title: "Send the link again") { model.sendVerificationAgain() }.disabled(state.working)
    }

    private func field(_ label: String, text: Binding<String>, secure: Bool) -> some View {
        Group {
            if secure {
                SecureField(label, text: text).textContentType(.password)
            } else {
                TextField(label, text: text).textContentType(.emailAddress).keyboardType(.emailAddress)
                    .textInputAutocapitalization(.never).autocorrectionDisabled()
            }
        }
        .font(Face.bodyLarge)
        .focused($focused)
        .padding(14)
        .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(brand.surfaceAlt))
        .accessibilityLabel(label)
    }

    private func message(_ progress: SignInProgress) -> String? {
        switch progress {
        case .waiting, .verifyEmail, .doneFirst, .done: return nil
        case .resetSent: return "If that email has an account, a link to choose a new password is on its way."
        case .cancelled: return "Sign-in was cancelled."
        case .wrongDetails: return "That email and password don’t match. Try again, or tap Forgot password."
        case .noAccount: return "There’s no account with that email yet. Tap Create account."
        case .emailTaken: return "That email already has an account. Sign in instead."
        case .weakPassword: return "Choose a longer password."
        case .noGoogleAccount: return "Sign in to a Google account first, or use your email."
        case .tooManyTries: return "Too many tries. Wait a few minutes and try again."
        case .offline: return "The phone is offline. Connect to the internet and try again."
        case .notSetUp: return "Sign-in isn’t set up in this version of the app yet. You can connect with a pairing code."
        case .refused: return "The server didn’t accept this sign-in. Try again, or ask the owner of Hayz."
        case .unreachable: return "Hayz’s server isn’t answering. Check your internet and try again."
        case .failed: return "Sign-in didn’t work. Please try again."
        }
    }
}
