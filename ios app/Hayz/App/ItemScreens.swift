// Reminders, Memory and Lists. Everything on them stays on this phone and is never sent to the AI.
// Mirrors android/.../ui/reminders/RemindersScreen.kt, ui/memory/MemoryScreen.kt and ui/lists/ListsScreen.kt.

import SwiftUI

private func when(_ millis: Int64) -> String {
    let format = DateFormatter()
    format.setLocalizedDateFormatFromTemplate("EEE d MMM j:mm")
    return format.string(from: dateOf(millis))
}

private func problemWords(_ problem: ItemProblem) -> String {
    switch problem {
    case .unreadable: return "These couldn’t be read."
    case .notSaved: return "That couldn’t be saved. Try again."
    case .notDeleted: return "That couldn’t be deleted. Try again."
    }
}

/// Upcoming and past reminders. Reminders are made by voice, by typing a command, or from the AI's
/// card, not typed here (as on Android). Cancelling asks first.
struct RemindersScreen: View {
    @Environment(\.brand) private var brand
    let model: AppModel
    @State private var cancelling: Reminder? = nil
    @State private var clearingPast = false

    var body: some View {
        let state = model.reminderList
        ScreenBase {
            BackBar(title: "Reminders", onBack: { model.back() }) {
                if !state.past.isEmpty { LinkButton(title: "Clear past") { clearingPast = true } }
            }
            if let problem = state.problem {
                Text(problem == .unreadable ? "Reminders couldn’t be read." : problem == .notSaved
                     ? "That reminder couldn’t be saved. Try again." : "That couldn’t be deleted. Try again.")
                    .font(Face.bodyMedium).foregroundStyle(brand.warning).padding(.vertical, 4)
            }
            if model.alertsAllowed == false {
                GlassCard(padding: 14, gap: 8) {
                    Text("Notifications are off for Hayz, so you won’t be alerted when a reminder is due.")
                        .font(Face.bodyMedium)
                    GlassButton(title: "Allow notifications") { model.askForAlerts() }
                }
                .padding(.top, 8)
            }
            if let reminders = state.reminders, !reminders.isEmpty {
                ScrollView {
                    LazyVStack(alignment: .leading, spacing: 12) {
                        Text("Upcoming").font(Face.titleMedium).padding(.top, 4)
                        if state.upcoming.isEmpty {
                            Text("Nothing coming up.").font(Face.bodyMedium).foregroundStyle(brand.textMuted)
                        }
                        ForEach(state.upcoming) { reminder in
                            line(reminder, upcoming: true)
                        }
                        if !state.past.isEmpty {
                            Text("Past").font(Face.titleMedium).padding(.top, 8)
                            ForEach(state.past) { reminder in line(reminder, upcoming: false) }
                        }
                    }
                    .padding(.vertical, 12)
                    .padding(.horizontal, glowRoom)
                }
                .padding(.horizontal, -glowRoom)
                .scrollIndicators(.hidden)
            } else {
                ScrollingBody {
                    if state.reminders != nil {
                        CatHero(mood: model.mood, size: 132)
                        EmptyNote(title: "No reminders yet",
                                  hint: "Say or type “remind me to call Mum at 6 pm”. Reminders stay on this phone.")
                    }
                }
            }
        }
        .alert(cancelling?.upcoming == true ? "Cancel this reminder?" : "Delete this reminder?",
               isPresented: Binding(get: { cancelling != nil }, set: { if !$0 { cancelling = nil } }),
               presenting: cancelling) { reminder in
            Button(reminder.upcoming ? "Cancel reminder" : "Delete", role: .destructive) { model.deleteReminder(reminder.id) }
            Button("Keep", role: .cancel) {}
        } message: { _ in
            Text("It will be removed from this phone. This can’t be undone.")
        }
        .alert("Clear past reminders?", isPresented: $clearingPast) {
            Button("Clear past", role: .destructive) { model.clearPastReminders() }
            Button("Keep", role: .cancel) {}
        } message: {
            Text("Reminders that have already gone off will be removed from this phone. Upcoming ones stay.")
        }
    }

    private func line(_ reminder: Reminder, upcoming: Bool) -> some View {
        let every = repeatWords(reminder.repeatKind, first: dateOf(reminder.at), zone: .current)
        let date = (every.map { "\($0.prefix(1).uppercased())\($0.dropFirst()) · next " } ?? "") + when(reminder.at)
        return ListLine(title: reminder.text, date: date, lines: 3, openLabel: "Reminder",
                        deleteLabel: "\(upcoming ? "Cancel" : "Delete") reminder: \(reminder.text)", canOpen: false,
                        onOpen: {}, onDelete: { cancelling = reminder })
    }
}

/// What you asked Hayz to remember. Saved only on this phone and never sent to the AI.
struct MemoryScreen: View {
    @Environment(\.brand) private var brand
    let model: AppModel
    @State private var editing: EditingItem? = nil
    @State private var deleting: Memory? = nil
    @State private var deletingAll = false

    var body: some View {
        let memories = model.memoryList.memories
        ScreenBase {
            BackBar(title: "Memory", onBack: { model.back() }) {
                if memories?.isEmpty == false { LinkButton(title: "Delete all") { deletingAll = true } }
            }
            Text("Saved only on this phone. Never sent to the AI.")
                .font(Face.bodyMedium).foregroundStyle(brand.textMuted).frame(maxWidth: .infinity, alignment: .leading)
            if let problem = model.memoryList.problem {
                Text(problemWords(problem)).font(Face.bodyMedium).foregroundStyle(brand.warning).padding(.vertical, 4)
            }
            if let memories, !memories.isEmpty {
                ScrollView {
                    LazyVStack(spacing: 12) {
                        ForEach(memories) { memory in
                            ListLine(title: memory.text, date: Words.date(memory.updatedAt), lines: 4, openLabel: "Change memory",
                                     deleteLabel: "Delete memory: \(memory.text.prefix(60))",
                                     onOpen: { editing = EditingItem(id: memory.id, text: memory.text) },
                                     onDelete: { deleting = memory })
                        }
                    }
                    .padding(.vertical, 12)
                    .padding(.horizontal, glowRoom)
                }
                .padding(.horizontal, -glowRoom)
                .scrollIndicators(.hidden)
            } else {
                ScrollingBody {
                    if memories != nil {
                        CatHero(mood: model.mood, size: 132)
                        EmptyNote(title: "Nothing saved yet", hint: "Say “remember I parked on level 3”, or add something here.")
                    }
                }
            }
            MainButton(title: "Add a memory") { editing = EditingItem(id: nil, text: "") }
        }
        .sheet(item: $editing) { item in
            ItemEditor(title: item.id == nil ? "New memory" : "Change memory", hint: "Something to remember",
                       start: item.text, limit: maxMemoryChars, tooLong: "Too long for one memory.",
                       warning: { looksSecret($0) ? "This looks like a password or card number. It’s safer not to save it." : nil }) {
                model.saveMemory(item.id, $0)
            }
        }
        .alert("Delete this memory?", isPresented: Binding(get: { deleting != nil }, set: { if !$0 { deleting = nil } }),
               presenting: deleting) { memory in
            Button("Delete", role: .destructive) { model.deleteMemory(memory.id) }
            Button("Cancel", role: .cancel) {}
        } message: { _ in
            Text("It will be removed from this phone. This can’t be undone.")
        }
        .alert("Delete all memories?", isPresented: $deletingAll) {
            Button("Delete all", role: .destructive) { model.deleteAllMemories() }
            Button("Cancel", role: .cancel) {}
        } message: {
            Text("Every memory will be removed from this phone. This can’t be undone.")
        }
    }
}

/// Lists such as "shopping" or "to-do". Tap an item to tick it off; ticked items stay until cleared.
struct ListsScreen: View {
    @Environment(\.brand) private var brand
    let model: AppModel
    @State private var chosen: String? = nil
    @State private var typed = ""
    @State private var deletingList: String? = nil

    var body: some View {
        let state = model.lists
        let names = state.names
        let list = chosen.flatMap { names.contains($0) ? $0 : nil } ?? names.first ?? defaultList
        ScreenBase {
            BackBar(title: "Lists", onBack: { model.back() }) {
                if names.contains(list) { LinkButton(title: "Delete list") { deletingList = list } }
            }
            Text("Kept only on this phone. Never sent to the AI.")
                .font(Face.bodyMedium).foregroundStyle(brand.textMuted).frame(maxWidth: .infinity, alignment: .leading)
            if names.count > 1 {
                ScrollView(.horizontal) {
                    HStack(spacing: 8) {
                        ForEach(names, id: \.self) { name in
                            Button { chosen = name } label: {
                                Text(name.capitalized).font(Face.labelLarge)
                                    .foregroundStyle(name == list ? brand.accent : brand.text)
                                    .padding(.horizontal, 16).frame(minHeight: 40)
                                    .glass(Capsule())
                                    .contentShape(Capsule())
                            }
                            .buttonStyle(.plain)
                        }
                    }
                    .padding(.vertical, 8).padding(.horizontal, glowRoom)
                }
                .padding(.horizontal, -glowRoom)
                .scrollIndicators(.hidden)
            }
            if let problem = state.problem {
                Text(problemWords(problem)).font(Face.bodyMedium).foregroundStyle(brand.warning).padding(.vertical, 4)
            }
            let items = state.itemsOf(list)
            if !items.isEmpty {
                ScrollView {
                    LazyVStack(spacing: 10) {
                        ForEach(items) { item in row(item) }
                        if items.contains(where: \.done) {
                            LinkButton(title: "Clear ticked items") { model.clearDone(list) }
                        }
                    }
                    .padding(.vertical, 12)
                    .padding(.horizontal, glowRoom)
                }
                .padding(.horizontal, -glowRoom)
                .scrollIndicators(.hidden)
            } else {
                ScrollingBody {
                    if state.items != nil {
                        CatHero(mood: model.mood, size: 132)
                        EmptyNote(title: "Nothing on your \(list) list",
                                  hint: "Add something here, or say “add milk and eggs to my shopping list”.")
                    }
                }
            }
            MessageBox(text: $typed, hint: "Add to \(list)…", canSend: true) {
                model.addToList(list, typed)
                typed = ""
            }
        }
        .alert("Delete this list?", isPresented: Binding(get: { deletingList != nil }, set: { if !$0 { deletingList = nil } }),
               presenting: deletingList) { name in
            Button("Delete list", role: .destructive) { model.deleteList(name) }
            Button("Cancel", role: .cancel) {}
        } message: { name in
            Text("Every item on your \(name) list will be removed from this phone. This can’t be undone.")
        }
    }

    private func row(_ item: ListItem) -> some View {
        HStack(spacing: 4) {
            Button { model.tick(item) } label: {
                HStack(spacing: 12) {
                    Image(systemName: item.done ? "checkmark.circle.fill" : "circle")
                        .font(.system(size: 20)).foregroundStyle(item.done ? brand.accent : brand.textMuted)
                    Text(item.text).font(Face.bodyLarge).strikethrough(item.done)
                        .foregroundStyle(item.done ? brand.textMuted : brand.text)
                        .frame(maxWidth: .infinity, alignment: .leading)
                }
                .padding(.leading, 16).padding(.vertical, 12)
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityLabel("\(item.text), \(item.done ? "ticked off" : "to do")")
            .accessibilityHint(item.done ? "Put back on the list" : "Tick off")
            LinkButton(title: "Delete") { model.deleteListItem(item.id) }
                .padding(.trailing, 10)
                .accessibilityLabel("Delete \(item.text)")
        }
        .glass(RoundedRectangle(cornerRadius: 22, style: .continuous))
    }
}

/// Something being written or changed. `id` nil is a new one.
struct EditingItem: Identifiable {
    let id: Int?
    let text: String
    var key: Int { id ?? 0 }
}

/// Writing or changing a short text. An empty or overlong one cannot be saved; `warning` may say why
/// it is better not to.
struct ItemEditor: View {
    @Environment(\.brand) private var brand
    @Environment(\.dismiss) private var dismiss
    let title: String
    let hint: String
    let limit: Int
    let tooLong: String
    let warning: (String) -> String?
    let onSave: (String) -> Void
    @State private var text: String
    @FocusState private var focused: Bool

    init(title: String, hint: String, start: String, limit: Int, tooLong: String,
         warning: @escaping (String) -> String? = { _ in nil }, onSave: @escaping (String) -> Void) {
        self.title = title
        self.hint = hint
        self.limit = limit
        self.tooLong = tooLong
        self.warning = warning
        self.onSave = onSave
        _text = State(initialValue: start)
    }

    private var fits: Bool { characters(tidied(text)) <= limit }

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
                .disabled(!fits || tidied(text).isEmpty)
            }
            TextEditor(text: $text)
                .font(Face.bodyLarge)
                .scrollContentBackground(.hidden)
                .padding(10)
                .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(brand.surfaceAlt))
                .focused($focused)
                .accessibilityLabel(hint)
            if !fits {
                Text(tooLong).font(Face.bodySmall).foregroundStyle(brand.error)
            } else if let warning = warning(text) {
                Text(warning).font(Face.bodySmall).foregroundStyle(brand.warning)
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
