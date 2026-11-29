// Writing, changing and deleting notes. They stay on the phone.
// Mirrors android/.../notes/Notes.kt.

import Foundation

/// The longest a note may be, the same as the server allows.
let maxNoteChars = 2_000

struct Note: Codable, Equatable, Identifiable {
    let id: Int
    let text: String
    /// When it was written or last changed, in milliseconds since 1970.
    let updatedAt: Int64
}

protocol NoteStore {
    /// Every note, the one last changed first.
    func all() throws -> [Note]
    func insert(_ text: String, at: Int64) throws
    func update(_ id: Int, text: String, at: Int64) throws
    func delete(_ id: Int) throws
    func deleteAll() throws
}

enum NoteProblem: Equatable { case unreadable, notSaved, notDeleted }

/// `notes` is nil until they have been read.
struct NotesState: Equatable {
    var notes: [Note]? = nil
    var problem: NoteProblem? = nil
}

func fitsInANote(_ text: String) -> Bool { characters(tidied(text)) <= maxNoteChars }

@MainActor
final class Notes {
    private let store: NoteStore
    private let clock: () -> Int64
    private let onChange: (NotesState) -> Void

    private(set) var state = NotesState() {
        didSet { onChange(state) }
    }

    init(store: NoteStore, clock: @escaping () -> Int64, onChange: @escaping (NotesState) -> Void) {
        self.store = store
        self.clock = clock
        self.onChange = onChange
    }

    func refresh() { read(problem: nil) }

    @discardableResult
    func add(_ text: String) -> Bool {
        guard let words = usable(text) else { return false }
        return change(.notSaved) { try store.insert(words, at: clock()) }
    }

    @discardableResult
    func edit(_ id: Int, _ text: String) -> Bool {
        guard let words = usable(text) else { return false }
        return change(.notSaved) { try store.update(id, text: words, at: clock()) }
    }

    @discardableResult
    func delete(_ id: Int) -> Bool { change(.notDeleted) { try store.delete(id) } }

    @discardableResult
    func deleteAll() -> Bool { change(.notDeleted) { try store.deleteAll() } }

    private func usable(_ text: String) -> String? {
        let words = tidied(text)
        return !words.isEmpty && fitsInANote(words) ? words : nil
    }

    private func change(_ failure: NoteProblem, _ call: () throws -> Void) -> Bool {
        var done = true
        do { try call() } catch { done = false }
        read(problem: done ? nil : failure)
        return done
    }

    private func read(problem: NoteProblem?) {
        if let found = try? store.all() {
            state = NotesState(notes: found, problem: problem)
        } else {
            state = NotesState(notes: state.notes, problem: problem ?? .unreadable)
        }
    }
}
