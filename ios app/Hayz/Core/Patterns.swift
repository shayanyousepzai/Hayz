// A small wrapper around NSRegularExpression, so the command patterns copied from the Android app
// read the same way here. Kotlin's `matchEntire` is `whole`, `matches` is `fits`.

import Foundation

struct Pattern {
    let expression: NSRegularExpression
    /// The names of the pattern's groups. Asking NSRegularExpression for a name it does not have
    /// crashes, so a group is only looked up when its name is here.
    let names: Set<String>
    private let entire: NSRegularExpression

    init(_ text: String, ignoreCase: Bool = true) {
        let options: NSRegularExpression.Options = ignoreCase ? [.caseInsensitive] : []
        // A mistake in a fixed pattern is a programming error and is caught by the tests.
        expression = try! NSRegularExpression(pattern: text, options: options)
        entire = try! NSRegularExpression(pattern: "\\A(?:\(text))\\z", options: options)
        let finder = try! NSRegularExpression(pattern: #"\(\?<([A-Za-z][A-Za-z0-9]*)>"#)
        names = Set(finder.matches(in: text, range: NSRange(text.startIndex..., in: text)).compactMap { found in
            Range(found.range(at: 1), in: text).map { String(text[$0]) }
        })
    }

    /// The match of the whole text, or nil.
    func whole(_ text: String) -> Match? {
        entire.firstMatch(in: text, range: NSRange(text.startIndex..., in: text)).map { Match(text: text, result: $0, names: names) }
    }

    func fits(_ text: String) -> Bool { whole(text) != nil }

    /// Whether the pattern is found anywhere in the text.
    func found(in text: String) -> Bool {
        expression.firstMatch(in: text, range: NSRange(text.startIndex..., in: text)) != nil
    }

    func all(in text: String) -> [Match] {
        expression.matches(in: text, range: NSRange(text.startIndex..., in: text)).map { Match(text: text, result: $0, names: names) }
    }

    func first(in text: String) -> Match? {
        expression.firstMatch(in: text, range: NSRange(text.startIndex..., in: text)).map { Match(text: text, result: $0, names: names) }
    }

    func replacing(in text: String, with template: String) -> String {
        expression.stringByReplacingMatches(in: text, range: NSRange(text.startIndex..., in: text), withTemplate: template)
    }
}

struct Match {
    let text: String
    let result: NSTextCheckingResult
    let names: Set<String>

    /// The named group, trimmed, or nil if it is missing, empty or not in the pattern.
    func group(_ name: String) -> String? {
        guard names.contains(name), let range = Range(result.range(withName: name), in: text) else { return nil }
        let value = text[range].trimmingCharacters(in: .whitespacesAndNewlines)
        return value.isEmpty ? nil : value
    }

    /// The named group exactly as written, or nil.
    func raw(_ name: String) -> String? {
        guard names.contains(name), let range = Range(result.range(withName: name), in: text) else { return nil }
        return String(text[range])
    }

    /// The first of these groups that is there.
    func group(_ first: String, _ others: String...) -> String? {
        ([first] + others).lazy.compactMap { self.group($0) }.first
    }

    var start: String.Index { Range(result.range, in: text)?.lowerBound ?? text.startIndex }
    var end: String.Index { Range(result.range, in: text)?.upperBound ?? text.endIndex }
}

/// Trims the given characters from both ends, like Kotlin's `trim(' ', '.')`.
func trimmed(_ text: String, _ characters: String) -> String {
    text.trimmingCharacters(in: CharacterSet(charactersIn: characters))
}
