// Chats, notes and settings, kept as files on the phone only and left out of backups.
// Android keeps the same facts in Room and DataStore.

import Foundation

/// The folder the app keeps its data in. Made if needed, and kept out of phone backups.
func dataFolder(_ folder: URL) throws -> URL {
    try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
    var marked = folder
    var values = URLResourceValues()
    values.isExcludedFromBackup = true
    try marked.setResourceValues(values)
    return folder
}

/// One JSON file. A file that exists but cannot be read is an error, so it is never overwritten.
private struct JSONFile<Value: Codable> {
    let url: URL

    func read() throws -> Value? {
        if !FileManager.default.fileExists(atPath: url.path) { return nil }
        return try JSONDecoder().decode(Value.self, from: Data(contentsOf: url))
    }

    func write(_ value: Value) throws {
        _ = try dataFolder(url.deletingLastPathComponent())
        var options: Data.WritingOptions = [.atomic]
        #if os(iOS)
        options.insert(.completeFileProtectionUntilFirstUserAuthentication)
        #endif
        try JSONEncoder().encode(value).write(to: url, options: options)
    }

    func remove() throws {
        if FileManager.default.fileExists(atPath: url.path) { try FileManager.default.removeItem(at: url) }
    }
}

// MARK: - Settings

final class FileConnectionStore: ConnectionStore {
    private let file: JSONFile<SavedConnection>

    init(folder: URL) { file = JSONFile(url: folder.appendingPathComponent("connection.json")) }

    // Damaged settings start again from the defaults; the phone then simply needs setting up.
    func read() -> SavedConnection { ((try? file.read()) ?? nil) ?? SavedConnection() }

    func write(_ saved: SavedConnection) throws { try file.write(saved) }
}

// MARK: - Chats

private let savedFailures: [(ChatFailure, String)] = [
    (.unreachable, "unreachable"), (.aiNotAnswering, "ai_not_answering"), (.quota, "quota"), (.blocked, "blocked"),
    (.notSetUp, "not_set_up"), (.other, "other"), (.interrupted, "interrupted"), (.aiOff, "ai_off"),
    (.keptOnPhone, "kept_on_phone"),
]

struct StoredMessage: Codable {
    let id: Int
    let role: Role
    let text: String
    /// True for turns handled on the phone, which are never sent to the AI.
    let localOnly: Bool
    let createdAt: Int64
    let suggestions: [Suggestion]
    let failure: String?
    /// True for a command handled on the phone and its answer. Missing in chats saved before.
    var local: Bool? = nil
}

struct StoredChat: Codable {
    var id: Int
    var provider: String?
    var messages: [StoredMessage]

    var updatedAt: Int64 { messages.map(\.createdAt).max() ?? 0 }
}

func toStored(_ chat: ChatState) -> StoredChat {
    StoredChat(id: chat.conversationId, provider: chat.provider, messages: chat.messages.map { message in
        // If the app closes now, a message still waiting will have had no reply.
        let failure = message.id == chat.waitingFor ? .interrupted : message.failure
        // "Try again in 48 seconds" would be wrong tomorrow, so that wait is not kept.
        let name = failure.map { found in savedFailures.first { $0.0 == found }?.1 ?? "interrupted" }
        return StoredMessage(
            id: message.id, role: message.role, text: message.text, localOnly: message.failure == .keptOnPhone,
            createdAt: message.createdAt, suggestions: message.suggestions, failure: name, local: message.local)
    })
}

func fromStored(_ chat: StoredChat) -> ChatState {
    ChatState(messages: chat.messages.map { row in
        let failure: ChatFailure?
        if row.localOnly {
            // Whatever else was saved, a phone-only message must never become sendable.
            failure = .keptOnPhone
        } else {
            failure = row.failure.map { name in savedFailures.first { $0.1 == name }?.0 ?? .interrupted }
        }
        return ChatMessage(id: row.id, role: row.role, text: row.text, suggestions: row.suggestions,
                           failure: failure, createdAt: row.createdAt, local: row.local ?? false)
    }, provider: chat.provider, conversationId: chat.id)
}

private struct ChatBook: Codable {
    var lastId = 0
    var chats: [StoredChat] = []
}

final class FileChatStore: ChatStore {
    private let file: JSONFile<ChatBook>

    init(folder: URL) { file = JSONFile(url: folder.appendingPathComponent("chats.json")) }

    private func book() throws -> ChatBook { try file.read() ?? ChatBook() }

    private func newestFirst(_ chats: [StoredChat]) -> [StoredChat] {
        chats.sorted { ($0.updatedAt, $0.id) > ($1.updatedAt, $1.id) }
    }

    func latest() throws -> ChatState? { try newestFirst(book().chats).first.map(fromStored) }

    func save(_ chat: ChatState) throws -> Int {
        var all = try book()
        var row = toStored(chat)
        if row.id == 0 {
            all.lastId += 1
            row.id = all.lastId
        }
        all.chats.removeAll { $0.id == row.id }
        all.chats.append(row)
        try file.write(all)
        return row.id
    }

    func list() throws -> [ChatSummary] {
        try newestFirst(book().chats).map {
            ChatSummary(id: $0.id, updatedAt: $0.updatedAt, firstText: String(($0.messages.first?.text ?? "").prefix(200)))
        }
    }

    func chat(_ id: Int) throws -> ChatState? { try book().chats.first { $0.id == id }.map(fromStored) }

    func delete(_ id: Int) throws {
        var all = try book()
        all.chats.removeAll { $0.id == id }
        try file.write(all)
    }

    // Removes the file, so this works even when it cannot be read.
    func deleteAll() throws { try file.remove() }
}

// MARK: - Notes

private struct NoteBook: Codable {
    var lastId = 0
    var notes: [Note] = []
}

final class FileNoteStore: NoteStore {
    private let file: JSONFile<NoteBook>

    init(folder: URL) { file = JSONFile(url: folder.appendingPathComponent("notes.json")) }

    private func book() throws -> NoteBook { try file.read() ?? NoteBook() }

    func all() throws -> [Note] { try book().notes.sorted { ($0.updatedAt, $0.id) > ($1.updatedAt, $1.id) } }

    func insert(_ text: String, at: Int64) throws {
        var all = try book()
        all.lastId += 1
        all.notes.append(Note(id: all.lastId, text: text, updatedAt: at))
        try file.write(all)
    }

    func update(_ id: Int, text: String, at: Int64) throws {
        var all = try book()
        guard let place = all.notes.firstIndex(where: { $0.id == id }) else { return }
        all.notes[place] = Note(id: id, text: text, updatedAt: at)
        try file.write(all)
    }

    func delete(_ id: Int) throws {
        var all = try book()
        all.notes.removeAll { $0.id == id }
        try file.write(all)
    }

    func deleteAll() throws { try file.remove() }
}

// MARK: - Reminders, memories and lists

private struct ReminderBook: Codable {
    var lastId = 0
    var reminders: [Reminder] = []
}

final class FileReminderStore: ReminderStore {
    private let file: JSONFile<ReminderBook>

    init(folder: URL) { file = JSONFile(url: folder.appendingPathComponent("reminders.json")) }

    private func book() throws -> ReminderBook { try file.read() ?? ReminderBook() }

    private func change(_ id: Int, _ edit: (inout Reminder) -> Void) throws {
        var all = try book()
        guard let place = all.reminders.firstIndex(where: { $0.id == id }) else { return }
        edit(&all.reminders[place])
        try file.write(all)
    }

    func all() throws -> [Reminder] { try book().reminders.sorted { ($0.at, $0.id) < ($1.at, $1.id) } }

    func insert(_ text: String, at: Int64, createdAt: Int64, repeatKind: Repeat) throws -> Int {
        var all = try book()
        all.lastId += 1
        all.reminders.append(Reminder(id: all.lastId, text: text, at: at, createdAt: createdAt, repeatKind: repeatKind))
        try file.write(all)
        return all.lastId
    }

    func markShown(_ id: Int, at: Int64) throws { try change(id) { $0.shownAt = at } }

    func moveTo(_ id: Int, at: Int64) throws { try change(id) { $0.at = at } }

    func delete(_ id: Int) throws {
        var all = try book()
        all.reminders.removeAll { $0.id == id }
        try file.write(all)
    }

    func deleteAll() throws { try file.remove() }
}

private struct MemoryBook: Codable {
    var lastId = 0
    var memories: [Memory] = []
}

final class FileMemoryStore: MemoryStore {
    private let file: JSONFile<MemoryBook>

    init(folder: URL) { file = JSONFile(url: folder.appendingPathComponent("memories.json")) }

    private func book() throws -> MemoryBook { try file.read() ?? MemoryBook() }

    func all() throws -> [Memory] { try book().memories.sorted { ($0.updatedAt, $0.id) > ($1.updatedAt, $1.id) } }

    func insert(_ text: String, at: Int64) throws -> Int {
        var all = try book()
        all.lastId += 1
        all.memories.append(Memory(id: all.lastId, text: text, createdAt: at, updatedAt: at))
        try file.write(all)
        return all.lastId
    }

    func update(_ id: Int, text: String, at: Int64) throws {
        var all = try book()
        guard let place = all.memories.firstIndex(where: { $0.id == id }) else { return }
        all.memories[place] = Memory(id: id, text: text, createdAt: all.memories[place].createdAt, updatedAt: at)
        try file.write(all)
    }

    func delete(_ id: Int) throws {
        var all = try book()
        all.memories.removeAll { $0.id == id }
        try file.write(all)
    }

    func deleteAll() throws { try file.remove() }
}

private struct ListBook: Codable {
    var lastId = 0
    var items: [ListItem] = []
}

final class FileListStore: ListStore {
    private let file: JSONFile<ListBook>

    init(folder: URL) { file = JSONFile(url: folder.appendingPathComponent("lists.json")) }

    private func book() throws -> ListBook { try file.read() ?? ListBook() }

    private func keep(_ change: (inout ListBook) -> Void) throws {
        var all = try book()
        change(&all)
        try file.write(all)
    }

    func all() throws -> [ListItem] { try book().items.sorted { ($0.createdAt, $0.id) < ($1.createdAt, $1.id) } }

    func insert(_ list: String, text: String, createdAt: Int64) throws -> Int {
        var all = try book()
        all.lastId += 1
        all.items.append(ListItem(id: all.lastId, list: list, text: text, done: false, createdAt: createdAt))
        try file.write(all)
        return all.lastId
    }

    func setDone(_ id: Int, _ done: Bool) throws {
        try keep { book in
            if let place = book.items.firstIndex(where: { $0.id == id }) { book.items[place].done = done }
        }
    }

    func delete(_ id: Int) throws { try keep { $0.items.removeAll { $0.id == id } } }

    func deleteDone(_ list: String) throws { try keep { $0.items.removeAll { $0.list == list && $0.done } } }

    func deleteList(_ list: String) throws { try keep { $0.items.removeAll { $0.list == list } } }

    func deleteAll() throws { try file.remove() }
}

// MARK: - Small settings

/// The weather city and the hands-free switch, in their own small file. Delete all data removes it.
struct SmallSettings: Codable, Equatable {
    /// The place the weather is for: its name, then its position (D-060).
    var place: Place? = nil
    /// "Hey Z" while Hayz is open on screen (D-057).
    var handsFree = false
}

final class FileSmallSettings {
    private let file: JSONFile<SmallSettings>

    init(folder: URL) { file = JSONFile(url: folder.appendingPathComponent("settings.json")) }

    // Damaged settings start again from the defaults.
    func read() -> SmallSettings { ((try? file.read()) ?? nil) ?? SmallSettings() }

    func write(_ settings: SmallSettings) throws { try file.write(settings) }

    func update(_ change: (inout SmallSettings) -> Void) {
        var settings = read()
        change(&settings)
        try? write(settings)
    }

    func forget() -> Bool { (try? file.remove()) != nil }
}
