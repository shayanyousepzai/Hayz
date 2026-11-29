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
                        permissions: PhoneVoicePermissions())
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
            switch model.backStack.current {
            case .home: HomeScreen(model: model, keyboardUp: keyboardUp)
            case .chat: ChatScreen(model: model)
            case .history: HistoryScreen(model: model)
            case .notes: NotesScreen(model: model)
            case .tools: ToolsScreen(model: model)
            case .settings: ProfileScreen(model: model, keyboardUp: keyboardUp)
            case .setup: SetupScreen(model: model)
            }
        }
    }
}
