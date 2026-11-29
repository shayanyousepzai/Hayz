// History and Notes. Mirrors android/.../ui/history/HistoryScreen.kt and ui/notes/NotesScreen.kt.

import SwiftUI

/// One line of a list: tap it to open, with Delete at the end.
private struct ListLine: View {
    @Environment(\.brand) private var brand
    let title: String
    let date: String
    let lines: Int
    let openLabel: String
    let deleteLabel: String
    var canOpen = true
    let onOpen: () -> Void
    let onDelete: () -> Void

    var body: some View {
        HStack(spacing: 4) {
            Button(action: onOpen) {
                VStack(alignment: .leading, spacing: 4) {
                    Text(title).font(Face.bodyLarge).lineLimit(lines).multilineTextAlignment(.leading)
                        .foregroundStyle(canOpen ? brand.text : brand.textMuted)
                    Text(date).font(Face.bodySmall).foregroundStyle(brand.textMuted)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.leading, 20).padding(.vertical, 14)
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .disabled(!canOpen)
            .accessibilityHint(openLabel)
            LinkButton(title: "Delete", action: onDelete)
                .padding(.trailing, 10)
                .accessibilityLabel(deleteLabel)
        }
        .glass(RoundedRectangle(cornerRadius: 24, style: .continuous))
    }
}

/// Past chats, newest first. Deleting asks first.
struct HistoryScreen: View {
    @Environment(\.brand) private var brand
    let model: AppModel
    @State private var deleting: ChatSummary? = nil
    @State private var deletingAll = false

    var body: some View {
        let chats = model.history
        let waiting = model.chat.waitingFor != nil
        ScreenBase(underBar: true) {
            BackBar(title: "History", onBack: { model.back() }) {
                if chats?.isEmpty == false { LinkButton(title: "Delete all") { deletingAll = true } }
            }
            if let problem = model.historyProblem { note(words(problem), brand.warning) }
            if waiting && chats?.isEmpty == false {
                note("Waiting for a reply. Other chats can be opened once it arrives.", brand.textMuted)
            }
            if let chats, !chats.isEmpty {
                ScrollView {
                    LazyVStack(spacing: 12) {
                        ForEach(chats) { chat in
                            ListLine(
                                title: chat.title, date: Words.date(chat.updatedAt), lines: 1, openLabel: "Open chat",
                                deleteLabel: "Delete chat: \(chat.title)",
                                canOpen: !waiting || chat.id == model.chat.conversationId,
                                onOpen: { model.openChat(chat.id) }, onDelete: { deleting = chat })
                        }
                    }
                    .padding(.vertical, 12)
                    .padding(.horizontal, glowRoom)
                }
                .padding(.horizontal, -glowRoom)
                .scrollIndicators(.hidden)
            } else if chats != nil {
                ScrollingBody {
                    CatHero(mood: model.mood, size: 132)
                    EmptyNote(title: "No chats yet", hint: "What you say to Hayz is listed here.")
                }
            } else {
                Spacer()
            }
        }
        .contentMargins(.bottom, barRoom, for: .scrollContent)
        .alert("Delete this chat?", isPresented: Binding(get: { deleting != nil }, set: { if !$0 { deleting = nil } }),
               presenting: deleting) { chat in
            Button("Delete", role: .destructive) { model.deleteChat(chat.id) }
            Button("Cancel", role: .cancel) {}
        } message: { chat in
            // The marks keep someone's own words from reordering the sentence around them.
            Text("“\u{2068}\(chat.title)\u{2069}” will be removed from this phone. This can’t be undone.")
        }
        .alert("Delete all chats?", isPresented: $deletingAll) {
            Button("Delete all", role: .destructive) { model.deleteAllChats() }
            Button("Cancel", role: .cancel) {}
        } message: {
            Text("Every saved chat will be removed from this phone. This can’t be undone.")
        }
    }

    private func note(_ words: String, _ color: Color) -> some View {
        Text(words).font(Face.bodyMedium).foregroundStyle(color).multilineTextAlignment(.center)
            .frame(maxWidth: .infinity).padding(.vertical, 4)
    }

    private func words(_ problem: HistoryProblem) -> String {
        switch problem {
        case .unreadable: return "Saved chats couldn’t be read."
        case .notOpened: return "That chat couldn’t be opened."
        case .notDeleted: return "That couldn’t be deleted. Try again."
        }
    }
}

/// A note being written or changed. `id` nil is a new one.
private struct Editing: Identifiable {
    let note: Note?
    var id: Int { note?.id ?? 0 }
}

/// Your notes, the one last changed first. Tapping one changes it. Deleting asks first.
struct NotesScreen: View {
    @Environment(\.brand) private var brand
    let model: AppModel
    @State private var editing: Editing? = nil
    @State private var deleting: Note? = nil
    @State private var deletingAll = false

    var body: some View {
        let notes = model.notes.notes
        ScreenBase {
            BackBar(title: "Notes", onBack: { model.back() }) {
                if notes?.isEmpty == false { LinkButton(title: "Delete all") { deletingAll = true } }
            }
            if let problem = model.notes.problem {
                Text(words(problem)).font(Face.bodyMedium).foregroundStyle(brand.warning).padding(.vertical, 4)
            }
            if let notes, !notes.isEmpty {
                ScrollView {
                    LazyVStack(spacing: 12) {
                        ForEach(notes) { note in
                            ListLine(
                                title: note.text, date: Words.date(note.updatedAt), lines: 4, openLabel: "Change note",
                                deleteLabel: "Delete note: \(note.text.prefix(60))",
                                onOpen: { editing = Editing(note: note) }, onDelete: { deleting = note })
                        }
                    }
                    .padding(.vertical, 12)
                    .padding(.horizontal, glowRoom)
                }
                .padding(.horizontal, -glowRoom)
                .scrollIndicators(.hidden)
            } else {
                ScrollingBody {
                    if notes != nil {
                        CatHero(mood: model.mood, size: 132)
                        EmptyNote(title: "No notes yet",
                                  hint: "Write one here, or ask Hayz to take a note. Notes stay on this phone.")
                    }
                }
            }
            MainButton(title: "New note") { editing = Editing(note: nil) }
        }
        .sheet(item: $editing) { item in
            NoteEditor(title: item.note == nil ? "New note" : "Change note", start: item.note?.text ?? "") {
                model.saveNote(item.note?.id, $0)
            }
        }
        .alert("Delete this note?", isPresented: Binding(get: { deleting != nil }, set: { if !$0 { deleting = nil } }),
               presenting: deleting) { note in
            Button("Delete", role: .destructive) { model.deleteNote(note.id) }
            Button("Cancel", role: .cancel) {}
        } message: { _ in
            Text("It will be removed from this phone. This can’t be undone.")
        }
        .alert("Delete all notes?", isPresented: $deletingAll) {
            Button("Delete all", role: .destructive) { model.deleteAllNotes() }
            Button("Cancel", role: .cancel) {}
        } message: {
            Text("Every note will be removed from this phone. This can’t be undone.")
        }
    }

    private func words(_ problem: NoteProblem) -> String {
        switch problem {
        case .unreadable: return "Notes couldn’t be read."
        case .notSaved: return "That note couldn’t be saved. Try again."
        case .notDeleted: return "That couldn’t be deleted. Try again."
        }
    }
}

/// Writing or changing a note. An empty or overlong note cannot be saved.
private struct NoteEditor: View {
    @Environment(\.brand) private var brand
    @Environment(\.dismiss) private var dismiss
    let title: String
    let onSave: (String) -> Void
    @State private var text: String
    @FocusState private var focused: Bool

    init(title: String, start: String, onSave: @escaping (String) -> Void) {
        self.title = title
        self.onSave = onSave
        _text = State(initialValue: start)
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                LinkButton(title: "Cancel") { dismiss() }
                Spacer()
                Text(title).font(Face.titleMedium)
                Spacer()
                LinkButton(title: "Save") {
                    onSave(text)
                    dismiss()
                }
                .disabled(!fitsInANote(text) || tidied(text).isEmpty)
            }
            TextEditor(text: $text)
                .font(Face.bodyLarge)
                .scrollContentBackground(.hidden)
                .padding(10)
                .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(brand.surfaceAlt))
                .focused($focused)
                .accessibilityLabel("Write a note")
            if !fitsInANote(text) {
                Text("Too long for one note.").font(Face.bodySmall).foregroundStyle(brand.error)
            }
        }
        .padding(20)
        .foregroundStyle(brand.text)
        .background(brand.solid.ignoresSafeArea())
        // A swipe must not throw away what was typed.
        .interactiveDismissDisabled()
        .onAppear { focused = true }
    }
}
