// Profile: voice, privacy and the connection. Mirrors android/.../ui/settings/SettingsScreen.kt.

import SwiftUI

struct ProfileScreen: View {
    @Environment(\.brand) private var brand
    @Bindable var model: AppModel
    let keyboardUp: Bool
    @State private var typed = ""
    @State private var confirmingDisconnect = false
    @State private var confirmingDelete = false

    private var version: String {
        "Hayz v" + (Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? "")
    }

    var body: some View {
        ScreenBase(underBar: !keyboardUp) {
            ScrollingBody {
                CatAvatar(size: 88)
                Text("Hayz").font(Face.headlineSmall).accessibilityAddTraits(.isHeader)
                GlassCard(padding: 12, gap: 2) {
                    line("sun.max", "Appearance", .appearance, value: model.appearance.words)
                    if model.profileOpen == .appearance { appearanceChoices }
                    line("waveform", "Voice & Language", .voice, value: Words.language(model.info.voiceLanguage))
                    if model.profileOpen == .voice { voiceCards }
                    line("lock", "Privacy & Security", .privacy, hint: "AI switch, your data and delete")
                    if model.profileOpen == .privacy {
                        aiCard
                        privacyCard
                        deleteCard
                    }
                    line("gearshape", "Connection", .connection)
                    if model.profileOpen == .connection { connectionCard }
                }
                Text(version).font(Face.bodySmall).foregroundStyle(brand.textMuted)
                // Signing out is disconnecting this phone from your server; it asks first.
                if model.info.setUp {
                    Button { confirmingDisconnect = true } label: {
                        Label("Log Out", systemImage: "rectangle.portrait.and.arrow.right")
                            .font(Face.labelLarge).foregroundStyle(brand.error)
                            .frame(maxWidth: .infinity, minHeight: 52)
                            .glass(RoundedRectangle(cornerRadius: 24, style: .continuous))
                            .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .disabled(model.working)
                }
            }
            .contentMargins(.bottom, keyboardUp ? 0 : barRoom, for: .scrollContent)
        }
        .onAppear { typed = model.info.address }
        .onChange(of: model.info.address) { _, new in typed = new }
        .alert("Log out of Hayz?", isPresented: $confirmingDisconnect) {
            Button("Log out", role: .destructive) { model.disconnect() }
            Button("Cancel", role: .cancel) {}
        } message: {
            Text(model.canSignIn ? "You will need to sign in again. Your chats and notes stay on this phone."
                 : "You will need a new code to connect again.")
        }
        .alert("Delete all data?", isPresented: $confirmingDelete) {
            Button("Delete everything", role: .destructive) { model.deleteEverything() }
            Button("Cancel", role: .cancel) {}
        } message: {
            Text("Every saved chat, note, reminder, memory and list, and your settings, will be removed, and this phone will be signed out. This can’t be undone.")
        }
    }

    /// One line of the list. The whole line can be tapped.
    private func line(_ icon: String, _ title: String, _ which: ProfileLine, hint: String? = nil, value: String? = nil) -> some View {
        Button { model.profileOpen = model.profileOpen == which ? nil : which } label: {
            HStack(spacing: 12) {
                Image(systemName: icon).frame(width: 40, height: 40).glass(Circle())
                VStack(alignment: .leading, spacing: 0) {
                    Text(title).font(Face.titleSmall)
                    if let hint { Text(hint).font(Face.bodySmall).foregroundStyle(brand.textMuted) }
                }
                Spacer(minLength: 4)
                if let value { Text(value).font(Face.bodySmall).foregroundStyle(brand.textMuted) }
                Image(systemName: model.profileOpen == which ? "chevron.down" : "chevron.right")
                    .font(.system(size: 13, weight: .semibold))
            }
            .padding(.horizontal, 4).padding(.vertical, 2)
            .frame(minHeight: 50)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }

    private var appearanceChoices: some View {
        ForEach(Appearance.allCases, id: \.self) { choice in
            let chosen = model.appearance == choice
            Button { model.appearance = choice } label: {
                HStack(spacing: 12) {
                    Image(systemName: chosen ? "largecircle.fill.circle" : "circle")
                    Text(choice.words).font(Face.bodyLarge)
                    Spacer()
                }
                .padding(.leading, 52)
                .frame(minHeight: 48)
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityAddTraits(chosen ? .isSelected : [])
        }
    }

    @ViewBuilder private var voiceCards: some View {
        Menu {
            ForEach(VoiceLanguage.allCases, id: \.self) { language in
                Button(Words.language(language)) { model.setLanguage(language) }
            }
        } label: {
            Text("\(Words.language(model.info.voiceLanguage)) ▾").font(Face.labelLarge).foregroundStyle(brand.text)
                .frame(minHeight: 44).padding(.horizontal, 8)
        }
        .accessibilityLabel("Language you speak: \(Words.language(model.info.voiceLanguage)). Change")
        switchCard("Read answers aloud",
                   model.info.readAloud ? "On. Answers to what you say are spoken." : "Off. Answers are only shown.",
                   on: model.info.readAloud) { model.setReadAloud($0) }
        if model.handsFreeAvailable {
            switchCard("Hands-free",
                       model.handsFree
                           ? "On. Say “Hey Z” to talk while Hayz is open. It is spotted on this iPhone; nothing is recorded or sent."
                           : "Off. Tap the microphone to talk.",
                       on: model.handsFree) { model.setHandsFree($0) }
        } else {
            Text("Hands-free “Hey Z” needs speech recognition that works on the iPhone itself, which this phone doesn’t have, so tap the microphone to talk.")
                .font(Face.bodyMedium).foregroundStyle(brand.textMuted).padding(.horizontal, 4)
        }
        Text(model.weatherCity.map { "Weather city: \($0). Say “my weather city is …” to change it." }
             ?? "For the weather and your morning brief, say “my weather city is …”.")
            .font(Face.bodyMedium).foregroundStyle(brand.textMuted).padding(.horizontal, 4)
    }

    private func switchCard(_ title: String, _ hint: String, on: Bool, change: @escaping (Bool) -> Void) -> some View {
        GlassCard {
            Toggle(isOn: Binding(get: { on }, set: change)) {
                VStack(alignment: .leading, spacing: 4) {
                    Text(title).font(Face.titleMedium)
                    Text(hint).font(Face.bodyLarge).foregroundStyle(brand.textMuted)
                }
            }
            .tint(brand.success)
            .disabled(model.working)
        }
    }

    private var aiCard: some View {
        switchCard("AI", model.info.aiOn ? "On. Messages are sent to your server." : "Off. The app sends nothing over the network.",
                   on: model.info.aiOn) { model.setAi($0) }
    }

    private var privacyCard: some View {
        let address = model.info.address
        let lines = [
            address == onlineServerAddress
                ? "Your messages go to Hayz’s online server, which passes them to Google’s Gemini AI. A photo you ask about goes the same way and isn’t kept."
                : "Your messages go to the server address you set: \(address). When the real AI is on there, it passes them to Google’s Gemini AI.",
            "On Google’s free version, what you send may be used to improve its products and read by people, so don’t type anything private.",
            "Messages asking Hayz to remember something are not sent, though unusual wording can slip through.",
            "When you speak, your phone’s speech software turns your voice into words. Where it can’t do that on the phone, it may send the sound over the internet. Hayz keeps no recording.",
            "Hayz reads your contacts on this phone, only to find a number. They are never sent to the AI or your server. Calls and texts may cost money on your phone plan.",
            "The server keeps no message text.",
            "Your chats, notes, reminders, memories and lists are saved on this phone until you delete them. They are left out of phone backups. Notes, reminders, memories and lists are never sent to the AI.",
            "Commands such as “remind me”, “add milk to my list” or “torch on” are handled on this phone and never sent.",
            "For the weather, only your city's name, and then its position, go to Open-Meteo, a free weather service, and only while AI is on.",
            "If you sign in with Google or email, Google's Firebase checks who you are; Hayz never sees or keeps your password.",
            "Hands-free listens for “Hey Z” only while Hayz is open on screen, using the iPhone's own speech recognition. Nothing is recorded or sent before it.",
        ]
        return GlassCard {
            Text("Privacy").font(Face.titleMedium).accessibilityAddTraits(.isHeader)
            ForEach(lines, id: \.self) { Text($0).font(Face.bodyLarge).foregroundStyle(brand.textMuted) }
        }
    }

    private var deleteCard: some View {
        GlassCard {
            Text("Your data").font(Face.titleMedium).accessibilityAddTraits(.isHeader)
            Text("Removes your chats, notes, reminders, memories, lists and settings, and signs this phone out.")
                .font(Face.bodyLarge).foregroundStyle(brand.textMuted)
            if let deleted = model.deleted {
                Text(deleted.complete ? "All data deleted." : "Not everything could be deleted. Try again.")
                    .font(Face.bodyLarge).foregroundStyle(deleted.complete ? brand.text : brand.warning)
                if !model.info.aiOn { Text("AI stays off.").font(Face.bodyLarge) }
                if deleted.connection == .onlyForgotten { DisconnectNotice(result: .onlyForgotten) }
            }
            GlassButton(title: "Delete all data") { confirmingDelete = true }.disabled(model.working)
        }
    }

    private var connectionText: (title: String, hint: String) {
        switch model.status {
        case .notChecked: return ("Not checked yet", "Press Check connection.")
        case .checking: return ("Checking…", "Waiting for an answer.")
        case .online: return ("Connected", "Your phone can reach Hayz’s server.")
        case .offline: return ("Can’t reach Hayz’s server", "Check that the server is running and that the address under Advanced is one this iPhone can reach, then try again.")
        case .setupNeeded: return ("Not signed in", model.canSignIn ? "Sign in with Google or your email." : "Connect this phone to your server with a one-time code.")
        case .aiOff: return ("AI is off", "Nothing is sent from this phone. Turn AI on to use your server.")
        }
    }

    private var connectionCard: some View {
        let idle = model.info.aiOn && !model.working && model.setupProgress != .connecting
        let canCheck = idle && model.health != .checking
        return GlassCard {
            HStack {
                Text("Connection").font(Face.titleMedium).accessibilityAddTraits(.isHeader)
                Spacer()
                StatusChip(status: model.status)
            }
            Text(connectionText.title).font(Face.headlineSmall)
            Text(connectionText.hint).font(Face.bodyLarge).foregroundStyle(brand.textMuted)
            if let notice = model.notice { DisconnectNotice(result: notice) }
            if model.info.setUp {
                MainButton(title: "Check connection") { model.check() }.disabled(!canCheck)
                GlassButton(title: model.canSignIn ? "Sign in again" : "Set up again") { model.openSetup() }.disabled(!idle)
            } else {
                MainButton(title: model.canSignIn ? "Sign in" : "Set up") { model.openSetup() }.disabled(!idle)
                GlassButton(title: "Check connection") { model.check() }.disabled(!canCheck)
            }
            LinkButton(title: model.profileAdvanced ? "Hide advanced" : "Advanced") { model.profileAdvanced.toggle() }
            if model.profileAdvanced {
                Text("Server address").font(Face.labelMedium)
                TextField("Server address", text: $typed)
                    .font(Face.bodyLarge)
                    .keyboardType(.URL)
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
                    .padding(14)
                    .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(brand.surfaceAlt))
                    .onChange(of: typed) { _, new in if new != model.info.address { model.addressRejected = false } }
                Text(model.addressRejected
                     ? "Use an address that starts with https://, or the testing address http://127.0.0.1:8000."
                     : "Changing this disconnects the phone, then Setup opens again.")
                    .font(Face.bodySmall).foregroundStyle(model.addressRejected ? brand.error : brand.textMuted)
                GlassButton(title: "Save address") { model.changeAddress(typed) }
                    .disabled(model.working || tidied(typed) == model.info.address)
            }
        }
    }
}
