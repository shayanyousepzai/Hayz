// Hands-free "Hey Z" (D-057). An iPhone lets an app listen only while it is open on screen, and Hayz
// spots the phrase only with speech recognition that runs on the phone itself, so nothing is recorded
// or sent before it (D-040). Mirrors android/.../wake/WakePhrase.kt.

import Foundation

/// Two wakes closer together than this are one (the phrase can be heard twice as it ends).
let wakeGapMillis: Int64 = 3_000

// "Hey Z" as the phone's speech recognition writes it: "hey z", "hey zee", "hey zed", and the name.
private let wakePattern = Pattern(#"(?:^|[^\p{L}])(?:hey|hay)[\s,.!-]*(?:z|zee|zed|zedd|zeta|hayz|haze|hays)(?=$|[^\p{L}])"#)

/// True when the words heard hold the wake phrase.
func heardWakePhrase(_ words: String) -> Bool { wakePattern.found(in: words.lowercased()) }

/// True when the phrase is not an echo of the last one.
func isNewWake(now: Int64, last: Int64?) -> Bool { last.map { now - $0 >= wakeGapMillis } ?? true }

/// Whether the phone should be spotting the phrase right now: only when you switched hands-free on
/// and allowed the microphone, while Hayz is on screen, and never while Hayz itself is listening or
/// talking, so it cannot wake itself or take the microphone from you.
func shouldSpot(handsFreeOn: Bool, micAllowed: Bool, inView: Bool, hayzUsingMic: Bool) -> Bool {
    handsFreeOn && micAllowed && inView && !hayzUsingMic
}
