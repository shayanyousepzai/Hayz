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
            createdAt: message.createdAt, suggestions: message.suggestions, failure: name)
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
                           failure: failure, createdAt: row.createdAt)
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
