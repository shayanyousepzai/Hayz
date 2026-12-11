// The current chat and its suggestion cards.
// Mirrors android/.../ui/chat/ChatScreen.kt, MessageList.kt and SuggestionCard.kt.

import SwiftUI
import UIKit

struct ChatScreen: View {
    @Environment(\.brand) private var brand
    @Bindable var model: AppModel

    var body: some View {
        ScreenBase {
            header
            // The cat speaks up when it is doing something or something went wrong.
            if model.mood.pose != .idle {
                HStack(spacing: 8) {
                    Cat(width: 88)
                    Text(model.mood.words).font(Face.bodyLarge).foregroundStyle(brand.textMuted)
                }
                .frame(maxWidth: .infinity)
                .padding(.top, 8)
            }
            if model.chat.messages.isEmpty {
                ScrollingBody {
                    EmptyNote(title: "Say something", hint: "Don’t type anything private. Chats are saved on this phone.")
                }
            } else {
                MessageList(model: model)
            }
            if model.chat.unsaved {
                Text("This chat couldn’t be saved on the phone.")
                    .font(Face.bodyMedium).foregroundStyle(brand.warning).padding(.bottom, 8)
            }
            // One message at a time: wait for the reply first.
            if model.info.aiOn {
                Composer(model: model)
            } else {
                AiOffNote { model.open(.settings) }
            }
        }
    }

    private var header: some View {
        HStack(spacing: 10) {
            // The face is also the way back.
            Button { model.back() } label: { CatAvatar(size: 52) }
                .buttonStyle(.plain)
                .accessibilityLabel("Back")
            VStack(alignment: .leading, spacing: 2) {
                Text("Hayz").font(Face.titleLarge).accessibilityAddTraits(.isHeader)
                HStack(spacing: 6) {
                    StatusDot(status: model.status)
                    // Says who answered, once someone has. "fake" is the practice AI.
                    Text(Words.status(model.status) + (model.chat.provider == "fake" ? " · Practice AI" : ""))
                        .font(Face.bodySmall).foregroundStyle(brand.textMuted)
                }
            }
            Spacer(minLength: 0)
            if model.info.aiOn { RoundButton(icon: "waveform", label: "Speak") { model.mic() } }
            Menu {
                Button("New chat") { model.newChat() }
                    // Nothing to start over from an empty chat, and a reply on its way stays on screen.
                    .disabled(model.chat.messages.isEmpty || model.chat.waitingFor != nil)
                Button("History") { model.openTab(.history) }
                Button("Profile") { model.open(.settings) }
            } label: {
                Image(systemName: "ellipsis").font(.system(size: 18, weight: .medium))
                    .foregroundStyle(brand.text)
                    .frame(width: 44, height: 44).glass(Circle()).contentShape(Circle())
            }
            .accessibilityLabel("More")
        }
    }
}

/// The conversation, newest at the bottom, staying there as messages arrive.
private struct MessageList: View {
    let model: AppModel

    var body: some View {
        ScrollViewReader { scroller in
            ScrollView {
                VStack(spacing: 12) {
                    ForEach(model.chat.messages) { message in
                        MessageItem(model: model, message: message, newest: message.id == model.chat.messages.last?.id)
                    }
                    Color.clear.frame(height: 1).id("end")
                }
                .padding(.vertical, 12)
                .padding(.horizontal, glowRoom)
            }
            .padding(.horizontal, -glowRoom)
            .scrollIndicators(.hidden)
            .scrollDismissesKeyboard(.interactively)
            .defaultScrollAnchor(.bottom)
            .onChange(of: model.chat.messages) { _, _ in
                withAnimation { scroller.scrollTo("end", anchor: .bottom) }
            }
            .onReceive(NotificationCenter.default.publisher(for: UIResponder.keyboardDidShowNotification)) { _ in
                withAnimation { scroller.scrollTo("end", anchor: .bottom) }
            }
        }
    }
}

private struct MessageItem: View {
    @Environment(\.brand) private var brand
    let model: AppModel
    let message: ChatMessage
    let newest: Bool
    @State private var copied = false

    private var mine: Bool { message.role == .user }

    var body: some View {
        VStack(alignment: mine ? .trailing : .leading, spacing: 8) {
            if !message.text.isEmpty {
                if mine {
                    bubble
                } else {
                    HStack(alignment: .top, spacing: 8) {
                        CatAvatar(size: 40)
                        bubble
                    }
                    if newest {
                        Button {
                            UIPasteboard.general.string = message.text
                            copied = true
                        } label: {
                            Image(systemName: copied ? "checkmark" : "doc.on.doc").foregroundStyle(brand.textMuted)
                                .frame(width: 44, height: 36)
                        }
                        .buttonStyle(.plain)
                        .padding(.leading, 48)
                        .accessibilityLabel("Copy")
                    }
                }
            }
            if message.local && !mine {
                Text("On this phone · not sent").font(Face.labelSmall).foregroundStyle(brand.textMuted)
                    .padding(.leading, 48)
            }
            ForEach(message.suggestions.indices, id: \.self) { index in
                SuggestionCard(model: model, message: message, index: index)
            }
            // Undo for something just saved, or Delete and Keep for "delete …", under the newest answer.
            if let offer = model.offer, offer.messageId == message.id {
                HStack(spacing: 10) {
                    switch offer {
                    case .canUndo:
                        GlassButton(title: "Undo") { model.undo() }
                    case .canDelete:
                        GlassButton(title: "Delete") { model.answerDelete(true) }
                        GlassButton(title: "Keep") { model.answerDelete(false) }
                    }
                }
                .padding(.leading, 48)
            }
            if let failure = message.failure {
                Text(Words.failure(failure)).font(Face.bodyMedium)
                    .foregroundStyle(failure == .keptOnPhone ? brand.textMuted : brand.warning)
                    .multilineTextAlignment(mine ? .trailing : .leading)
                if canRetry(failure, setUp: model.info.setUp, aiOn: model.info.aiOn) {
                    LinkButton(title: "Retry") { model.retry(message.id) }
                } else if failure == .notSetUp && model.info.aiOn {
                    LinkButton(title: "Set up") { model.openSetup() }
                }
            }
        }
        .frame(maxWidth: .infinity, alignment: mine ? .trailing : .leading)
        // Space on the other side shows at a glance who is speaking.
        .padding(.leading, mine ? 56 : 0)
        .padding(.trailing, mine ? 0 : 24)
    }

    /// Both sides speak in glass bubbles; yours are tinted and sit on the right.
    private var bubble: some View {
        Text(message.text).font(Face.bodyLarge).textSelection(.enabled)
            .padding(.horizontal, 16).padding(.vertical, 11)
            .glass(UnevenRoundedRectangle(topLeadingRadius: 22, bottomLeadingRadius: 22,
                                          bottomTrailingRadius: mine ? 6 : 22, topTrailingRadius: 22),
                   tint: mine ? brand.surfaceAlt : .clear)
            .accessibilityLabel("\(mine ? "You said" : "Hayz said"): \(message.text)")
    }
}

private let contactTools: Set<String> = ["call_contact", "send_sms", "whatsapp_message"]

/// What the AI proposes, with every detail, and your yes or no. Nothing happens without the yes,
/// except opening an app or the map. For a call or message, the person and the end of the number
/// are shown first (D-034).
private struct SuggestionCard: View {
    @Environment(\.brand) private var brand
    let model: AppModel
    let message: ChatMessage
    let index: Int

    var body: some View {
        let suggestion = message.suggestions[index]
        GlassCard {
            Text("Suggestion: \(Words.tool(suggestion.tool))").font(Face.titleMedium)
            ForEach(Array(detailsOf(suggestion).enumerated()), id: \.offset) { _, detail in
                Text(Words.detail(detail)).font(Face.bodyLarge)
            }
            switch cardState(suggestion, live: message.createdAt >= model.startedAt, now: Date()) {
            case .ask:
                if model.isBusy(message.id, index) {
                    note("Working on it…")
                } else if contactTools.contains(suggestion.tool) {
                    forSomeone
                } else {
                    yesOrNo
                }
            case .expired: note("This has expired. Ask again if you still want it.")
            case .notBuilt: note(Words.notBuilt(suggestion.tool))
            case .unusable: note("This can’t be done: a detail is missing or its time has passed.")
            case let .answered(status): note(Words.result(status, tool: suggestion.tool))
            }
        }
    }

    @ViewBuilder private var forSomeone: some View {
        switch model.lookup(message.id, index) {
        case nil:
            note("Looking in your contacts…").task { await model.find(message.id, index) }
        case .noPermission?:
            note("Hayz needs your contacts to find the number. They stay on this phone.")
            MainButton(title: "Allow contacts") { model.allowContacts(message.id, index) }
            refuse
        case let .found(people)?:
            if people.isEmpty {
                note("Nobody by that name was found in your contacts.")
                GlassButton(title: "Look again") { Task { await model.find(message.id, index) } }
                refuse
            } else if people.count == 1 {
                Text(Words.contact(people[0])).font(Face.bodyLarge)
                yesOrNo
            } else {
                note("Which one?")
                ForEach(people, id: \.self) { contact in
                    GlassButton(title: Words.contact(contact)) { model.choose(message.id, index, contact) }
                }
                refuse
            }
        }
    }

    @ViewBuilder private var yesOrNo: some View {
        MainButton(title: "Do it") { model.yes(message.id, index) }
        refuse
    }

    private var refuse: some View {
        GlassButton(title: "No thanks") { model.no(message.id, index) }
    }

    private func note(_ words: String) -> some View {
        Text(words).font(Face.bodyMedium).foregroundStyle(brand.textMuted)
    }
}
