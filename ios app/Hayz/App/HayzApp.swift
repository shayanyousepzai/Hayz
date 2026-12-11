// Where the app starts.

import SwiftUI
import UIKit

@main
struct HayzApp: App {
    @State private var model = HayzApp.makeModel()

    private static func makeModel() -> AppModel {
        #if HAYZ_PREVIEW
        if let preview = Preview.model() { return preview }
        #endif
        let folder = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
            .appendingPathComponent("Hayz")
        return AppModel(folder: folder, box: KeychainBox(), ears: PhoneEars(), mouth: PhoneMouth(),
                        permissions: PhoneVoicePermissions(), alarms: PhoneAlarms(), spotter: WakeSpotter(),
                        firebase: firebaseConfig())
    }

    /// The Firebase project from the GoogleService-Info.plist built into the app, if there is one.
    /// Without it, the app offers the one-time pairing code instead (D-066).
    private static func firebaseConfig() -> FirebaseConfig? {
        guard let url = Bundle.main.url(forResource: "GoogleService-Info", withExtension: "plist"),
              let data = try? Data(contentsOf: url),
              let plist = (try? PropertyListSerialization.propertyList(from: data, format: nil)) as? [String: Any]
        else { return nil }
        return FirebaseConfig(plist)
    }

    var body: some Scene {
        WindowGroup {
            RootView(model: model)
            #if HAYZ_PREVIEW
                .task { await Preview.walkThrough(model) }
            #endif
        }
    }
}

struct RootView: View {
    @Environment(\.colorScheme) private var scheme
    @Environment(\.scenePhase) private var phase
    @Bindable var model: AppModel
    @State private var keyboardUp = false
    @Environment(\.accessibilityReduceMotion) private var still

    private var pageTransition: AnyTransition {
        guard let edge = model.slideFrom, !still else { return .opacity }
        return .asymmetric(insertion: .move(edge: edge).combined(with: .opacity), removal: .opacity)
    }

    var body: some View {
        let brand = scheme == .dark ? Brand.dark : Brand.light
        screens
            // One bar for all four screens, so its pill can slide from one to the next.
            .overlay(alignment: .bottom) {
                if hasBottomBar(model.backStack.current) && !keyboardUp && !(model.voice.listening && !model.voice.confirming) {
                    BottomBar(model: model)
                        .padding(.horizontal, 22)
                        .padding(.bottom, barLift)
                        .ignoresSafeArea(.container, edges: .bottom)
                }
            }
            .environment(\.brand, brand)
            .tint(brand.text)
            // Screen words are English, so screens stay left to right even on an Urdu or Arabic phone.
            .environment(\.layoutDirection, .leftToRight)
            .simultaneousGesture(TapGesture().onEnded { model.wake() })
            // A swipe from the left edge goes back, as elsewhere on an iPhone.
            .simultaneousGesture(DragGesture(minimumDistance: 30).onEnded { drag in
                if drag.startLocation.x < 24, drag.translation.width > 80,
                   abs(drag.translation.height) < 60, !model.voice.listening {
                    model.back()
                }
            })
            .onReceive(NotificationCenter.default.publisher(for: UIResponder.keyboardWillShowNotification)) { _ in
                keyboardUp = true
            }
            .onReceive(NotificationCenter.default.publisher(for: UIResponder.keyboardWillHideNotification)) { _ in
                keyboardUp = false
            }
            .onAppear { useAppearance(model.appearance) }
            .onChange(of: model.appearance) { _, new in useAppearance(new) }
            .onChange(of: phase, initial: true) { _, new in
                if new == .active { model.cameBack() }
                if new == .background { model.left() }
            }
            .alert("Before you chat", isPresented: $model.noticeShown) {
                Button("I understand") { model.acceptNotice() }
                Button("Not now", role: .cancel) {}
            } message: {
                Text(Words.aiNotice)
            }
    }

    /// Set on the window, so alerts, sheets and the clock follow too.
    private func useAppearance(_ appearance: Appearance) {
        let style: UIUserInterfaceStyle
        switch appearance {
        case .light: style = .light
        case .dark: style = .dark
        case .system: style = .unspecified
        }
        for case let scene as UIWindowScene in UIApplication.shared.connectedScenes {
            for window in scene.windows { window.overrideUserInterfaceStyle = style }
        }
    }

    @ViewBuilder private var screens: some View {
        // While listening, the orb takes the whole screen. A spoken yes keeps the card in view.
        if model.voice.listening && !model.voice.confirming {
            ListeningScreen(model: model)
        } else {
            Group {
                switch model.backStack.current {
                case .home: HomeScreen(model: model, keyboardUp: keyboardUp)
                case .chat: ChatScreen(model: model)
                case .history: HistoryScreen(model: model)
                case .notes: NotesScreen(model: model)
                case .tools: ToolsScreen(model: model)
                case .settings: ProfileScreen(model: model, keyboardUp: keyboardUp)
                case .setup: SetupScreen(model: model)
                case .reminders: RemindersScreen(model: model)
                case .memory: MemoryScreen(model: model)
                case .lists: ListsScreen(model: model)
                case .photo: PhotoScreen(model: model)
                case .signIn: SignInScreen(model: model)
                }
            }
            .id(model.backStack.current)
            // Pages slide in from the side of their tab; other screens fade (D-064).
            .transition(pageTransition)
            .animation(still ? nil : .spring(response: 0.38, dampingFraction: 0.86), value: model.backStack.current)
        }
    }
}
