// Memory is not built yet and the free AI may keep what it is sent, so a request to remember
// something is recognised here and never leaves the phone (D-013, D-015, D-046). Matching words can
// miss unusual wording, and the privacy note says so.
// The patterns are copied from android/.../chat/MemoryPhrases.kt. Change both together.

import Foundation

private func pattern(_ text: String) -> NSRegularExpression {
    // A mistake in a fixed pattern is a programming error and is caught by the tests.
    try! NSRegularExpression(pattern: text)
}

// "remember ..." at the start, after the usual polite or calling words.
private let englishAtStart = pattern(
    #"^[^\p{L}\p{N}]*(?:(?:hey|hi|ok|okay)[\s,]+)?(?:(?:hayz|haze|hays|hayes|p\.?\s?a)\b\.?[\s,]*)?"#
        + #"(?:(?:please|pls|plz|kindly|just|can you|could you|will you|would you)[\s,]+)*"#
        + #"(?:remember|rmbr|don'?t forget|do not forget|never forget|memori[sz]e|"#
        + #"what do you remember|do you remember)\b"#)

// "..., remember this" after something else.
private let englishLater = pattern(
    #"(?:[.,;:!?\n]|\band\b|\bplease\b)\s*(?:remember|don'?t forget)\s+(?:this|that|it|these)\b"#)

// In Hinglish, Urdu and Hindi the words often come last, so they count anywhere.
private let hinglish = pattern(#"ya+d\s*rakh"#)
private let urdu = pattern("\u{06CC}\u{0627}\u{062F}\\s*\u{0631}\u{06A9}\u{06BE}")
private let hindi = pattern("\u{092F}\u{093E}\u{0926}\\s*\u{0930}\u{0916}")

// "تذكر" (remember) or "لا تنس" (don't forget) at the start, but not "تذكرة" (a ticket).
private let arabic = pattern(
    #"^[^\p{L}]*(?:(?:من فضلك|رجاء|ارجوك|أرجوك|لو سمحت|هل)\s+)*"#
        + #"(?:تذكر(?:ي|وا|ن)?|تتذكر(?:ي|ين)?|لا تنس(?:ى|ي|وا)?)(?!\p{L})"#)

// Arabic marks around letters, and the stretching line, do not change a word.
private let arabicMarks = pattern("[\u{064B}-\u{065F}\u{0670}\u{0640}]")

private func found(_ expression: NSRegularExpression, in text: String) -> Bool {
    expression.firstMatch(in: text, range: NSRange(text.startIndex..., in: text)) != nil
}

/// Swaps single characters without treating a letter and its marks as one.
private func swapped(_ text: String, _ map: [Unicode.Scalar: Unicode.Scalar]) -> String {
    String(String.UnicodeScalarView(text.unicodeScalars.map { map[$0] ?? $0 }))
}

/// The same letters typed on an Arabic keyboard, turned into the Urdu ones.
private func asUrdu(_ text: String) -> String {
    swapped(text, ["\u{064A}": "\u{06CC}", "\u{0643}": "\u{06A9}", "\u{0647}": "\u{06BE}", "\u{06C1}": "\u{06BE}"])
}

/// Whether the message asks the assistant to remember something, or asks what it remembers.
func asksToRemember(_ message: String) -> Bool {
    let lowered = swapped(message.lowercased(), ["\u{2019}": "'"])
    let text = arabicMarks.stringByReplacingMatches(
        in: lowered, range: NSRange(lowered.startIndex..., in: lowered), withTemplate: "")
    return found(englishAtStart, in: text) || found(englishLater, in: text) || found(hinglish, in: text)
        || found(urdu, in: asUrdu(text)) || found(hindi, in: text) || found(arabic, in: text)
}
