// Saved memory and lists stay on this phone and are never sent to the AI (D-013, D-024, D-026).
// Only the Memory screen and the phone's own "remember …" command make a memory, never the AI
// (docs/03-AI-AND-MEMORY.md §5). Lists are made by voice or on the Lists screen.
// Mirrors android/.../memory/Memories.kt and lists/Lists.kt.

import Foundation

/// The longest one memory may be.
let maxMemoryChars = 1_000

/// `updatedAt` is when it was saved or last changed, in milliseconds since 1970.
struct Memory: Codable, Equatable, Identifiable {
    let id: Int
    let text: String
    let createdAt: Int64
    let updatedAt: Int64
}

/// Where memories are kept: on the phone only.
protocol MemoryStore {
    /// Every memory, the one last changed first.
    func all() throws -> [Memory]
    /// Saves a new memory and returns its number.
    func insert(_ text: String, at: Int64) throws -> Int
    func update(_ id: Int, text: String, at: Int64) throws
    func delete(_ id: Int) throws
    func deleteAll() throws
}

enum ItemProblem: Equatable { case unreadable, notSaved, notDeleted }

/// `memories` is nil until they have been read.
struct MemoryState: Equatable {
    var memories: [Memory]? = nil
    var problem: ItemProblem? = nil
}

/// The words of a memory without surrounding spaces, or nil if they are empty or too long.
func usableMemory(_ text: String) -> String? {
    let words = tidied(text)
    return !words.isEmpty && characters(words) <= maxMemoryChars ? words : nil
}

@MainActor
final class Memories {
    private let store: MemoryStore
    private let clock: () -> Int64
    private let onChange: (MemoryState) -> Void

    private(set) var state = MemoryState() {
        didSet { onChange(state) }
    }

    init(store: MemoryStore, clock: @escaping () -> Int64, onChange: @escaping (MemoryState) -> Void = { _ in }) {
        self.store = store
        self.clock = clock
        self.onChange = onChange
    }

    func refresh() { read(problem: nil) }

    /// Saves a memory. Its number, or nil if it is empty, too long or could not be saved.
    @discardableResult
    func add(_ text: String) -> Int? {
        guard let words = usableMemory(text) else { return nil }
        let id = try? store.insert(words, at: clock())
        read(problem: id == nil ? .notSaved : nil)
        return id
    }

    @discardableResult
    func edit(_ id: Int, _ text: String) -> Bool {
        guard let words = usableMemory(text) else { return false }
        return change(.notSaved) { try store.update(id, text: words, at: clock()) }
    }

    @discardableResult
    func delete(_ id: Int) -> Bool { change(.notDeleted) { try store.delete(id) } }

    @discardableResult
    func deleteAll() -> Bool { change(.notDeleted) { try store.deleteAll() } }

    /// The memories about `topic`, read on the phone. Nil if they could not be read.
    func about(_ topic: String) -> [Memory]? { (try? store.all()).map { matching($0, topic) } }

    private func change(_ failure: ItemProblem, _ call: () throws -> Void) -> Bool {
        let done = (try? call()) != nil
        read(problem: done ? nil : failure)
        return done
    }

    private func read(problem: ItemProblem?) {
        if let found = try? store.all() {
            state = MemoryState(memories: found, problem: problem)
        } else {
            state = MemoryState(memories: state.memories, problem: problem ?? .unreadable)
        }
    }
}

// Small words that say nothing about what a memory is about.
private let smallWords: Set<String> = [
    "a", "an", "the", "my", "me", "i", "is", "are", "was", "of", "to", "in", "on", "at", "for", "and",
    "or", "it", "that", "this", "about", "what", "where", "do", "you", "your", "did", "remember",
]

private let wordBreak = Pattern(#"[^\p{L}\p{N}]+"#)

/// The words that carry meaning, for finding things.
func meaningfulWords(_ text: String) -> Set<String> {
    Set(wordBreak.replacing(in: text.lowercased(), with: " ").split(separator: " ").map(String.init)
        .filter { !$0.isEmpty && !smallWords.contains($0) })
}

/// True for the same word or two forms of one ("parking" and "parked" share "park").
private func alike(_ a: String, _ b: String) -> Bool {
    if a == b { return true }
    let common = zip(a, b).prefix { $0 == $1 }.count
    return common >= 4 && common * 10 >= min(a.count, b.count) * 6
}

/// The items that share a meaningful word, or a form of one, with `query`. An empty query finds nothing.
func matchingBy<T>(_ items: [T], _ query: String, _ text: (T) -> String) -> [T] {
    let wanted = meaningfulWords(query)
    if wanted.isEmpty { return [] }
    return items.filter { item in
        let words = meaningfulWords(text(item))
        return wanted.contains { want in words.contains { alike($0, want) } }
    }
}

func matching(_ memories: [Memory], _ topic: String) -> [Memory] { matchingBy(memories, topic) { $0.text } }

private let secretWords = Pattern(#"\b(password|passcode|passwd|pwd|pin|otp|cvv|cvc|security code|secret code|login code)\b"#)
// 13 to 19 digits, maybe split by spaces or dashes: the length of a payment card number.
private let cardNumber = Pattern(#"(?:\d[ -]?){12,18}\d"#)

/// True if the words look like a password or a card number, which is better not saved (§5).
func looksSecret(_ text: String) -> Bool {
    if secretWords.found(in: text) { return true }
    return cardNumber.all(in: text).contains { match in
        passesLuhn(String(text[match.start..<match.end].filter(\.isASCII).filter(\.isNumber)))
    }
}

/// The check every payment card number passes, so a long phone or order number is not mistaken for one.
private func passesLuhn(_ digits: String) -> Bool {
    if !(13...19).contains(digits.count) { return false }
    var sum = 0
    for (index, character) in digits.reversed().enumerated() {
        guard var digit = character.wholeNumberValue else { return false }
        if index % 2 == 1 {
            digit *= 2
            if digit > 9 { digit -= 9 }
        }
        sum += digit
    }
    return sum % 10 == 0
}

// MARK: - Lists

/// The longest one item may be.
let maxListItemChars = 200

/// One thing on a list. `done` once it has been ticked off; it stays until done items are cleared.
struct ListItem: Codable, Equatable, Identifiable {
    let id: Int
    let list: String
    let text: String
    var done: Bool
    let createdAt: Int64
}

/// Where list items are kept: on the phone only.
protocol ListStore {
    /// Every item, list by list, oldest first.
    func all() throws -> [ListItem]
    func insert(_ list: String, text: String, createdAt: Int64) throws -> Int
    func setDone(_ id: Int, _ done: Bool) throws
    func delete(_ id: Int) throws
    /// Removes the ticked-off items of one list.
    func deleteDone(_ list: String) throws
    /// Removes one whole list.
    func deleteList(_ list: String) throws
    func deleteAll() throws
}

/// `items` is nil until they have been read.
struct ListsState: Equatable {
    var items: [ListItem]? = nil
    var problem: ItemProblem? = nil

    /// The names of the lists, in the order they were started.
    var names: [String] {
        var seen: Set<String> = []
        return (items ?? []).map(\.list).filter { seen.insert($0).inserted }
    }

    func itemsOf(_ list: String) -> [ListItem] { (items ?? []).filter { $0.list == list } }
}

/// An item's words, or nil if empty or too long.
func usableListItem(_ text: String) -> String? {
    let words = trimmed(text, " .,")
    return !words.isEmpty && characters(words) <= maxListItemChars ? words : nil
}

/// Items that match `words`, for ticking off: the exact one first, otherwise those containing them.
func matchingItems(_ items: [ListItem], _ words: String) -> [ListItem] {
    let wanted = tidied(words).lowercased()
    if wanted.isEmpty { return [] }
    let open = items.filter { !$0.done }
    let exact = open.filter { $0.text.lowercased() == wanted }
    return exact.isEmpty ? open.filter { $0.text.lowercased().contains(wanted) } : exact
}

@MainActor
final class Lists {
    private let store: ListStore
    private let clock: () -> Int64
    private let onChange: (ListsState) -> Void

    private(set) var state = ListsState() {
        didSet { onChange(state) }
    }

    init(store: ListStore, clock: @escaping () -> Int64, onChange: @escaping (ListsState) -> Void = { _ in }) {
        self.store = store
        self.clock = clock
        self.onChange = onChange
    }

    func refresh() { read(nil) }

    /// Adds items to a list and returns their numbers, or nil if nothing could be added.
    @discardableResult
    func add(_ list: String, _ texts: [String]) -> [Int]? {
        guard let name = usableListName(list) else { return nil }
        let words = texts.compactMap(usableListItem)
        if words.isEmpty { return nil }
        let ids = words.compactMap { try? store.insert(name, text: $0, createdAt: clock()) }
        read(ids.count < words.count ? .notSaved : nil)
        return ids.isEmpty ? nil : ids
    }

    /// Ticks an item off, or back on.
    @discardableResult
    func setDone(_ id: Int, _ done: Bool) -> Bool { change { try store.setDone(id, done) } }

    @discardableResult
    func delete(_ id: Int) -> Bool { change { try store.delete(id) } }

    @discardableResult
    func clearDone(_ list: String) -> Bool { change { try store.deleteDone(list) } }

    @discardableResult
    func deleteList(_ list: String) -> Bool { change { try store.deleteList(list) } }

    @discardableResult
    func deleteAll() -> Bool { change { try store.deleteAll() } }

    private func change(_ call: () throws -> Void) -> Bool {
        let done = (try? call()) != nil
        read(done ? nil : .notDeleted)
        return done
    }

    private func read(_ problem: ItemProblem?) {
        if let found = try? store.all() {
            state = ListsState(items: found, problem: problem)
        } else {
            state = ListsState(items: state.items, problem: problem ?? .unreadable)
        }
    }
}
