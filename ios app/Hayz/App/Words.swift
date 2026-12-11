// Words built from facts. Most screen words sit next to where they are shown; they are the same as
// android/app/src/main/res/values/strings.xml except where an iPhone behaves differently.

import Foundation

enum Words {
    static func language(_ language: VoiceLanguage) -> String {
        switch language {
        case .english: return "English"
        case .hindi: return "Hindi"
        case .hinglish: return "Hinglish"
        case .urdu: return "Urdu"
        case .arabic: return "Arabic"
        }
    }

    static func status(_ status: LinkStatus) -> String {
        switch status {
        case .notChecked: return "Not checked"
        case .checking: return "Checking…"
        case .online: return "Online"
        case .offline: return "Offline"
        case .setupNeeded: return "Setup needed"
        case .aiOff: return "AI off"
        }
    }

    static func wait(_ wait: Wait) -> String {
        let unit: String
        switch wait.unit {
        case .seconds: unit = "second"
        case .minutes: unit = "minute"
        case .hours: unit = "hour"
        }
        return "\(wait.amount) \(unit)\(wait.amount == 1 ? "" : "s")"
    }

    static func failure(_ failure: ChatFailure) -> String {
        switch failure {
        case .unreachable: return "Can’t reach Hayz’s server."
        case .aiNotAnswering: return "The AI isn’t answering."
        case .quota: return "Free limit reached. Try later."
        case .blocked: return "I can’t help with that one."
        case let .tooMany(seconds): return "Too many messages. Try again in \(wait(waitFor(seconds)))."
        case .notSetUp: return "Hayz needs to be set up again."
        case .other: return "Something went wrong."
        case .interrupted: return "No reply arrived."
        case .aiOff: return "AI is off."
        case .keptOnPhone: return "Kept on your phone, not sent to the AI. It wasn’t saved as a memory: start with “remember”, or add it on the Memory screen."
        }
    }

    static func detail(_ detail: Detail) -> String {
        switch detail {
        case let .words(text): return text
        case let .duration(hours, minutes, seconds):
            return [Wait(amount: hours, unit: .hours), Wait(amount: minutes, unit: .minutes), Wait(amount: seconds, unit: .seconds)]
                .filter { $0.amount > 0 }.map(wait).joined(separator: " ")
        }
    }

    static func tool(_ name: String) -> String {
        switch name {
        case "open_app": return "Open app"
        case "set_alarm": return "Alarm"
        case "set_timer": return "Timer"
        case "create_reminder": return "Reminder"
        case "create_note": return "Note"
        case "open_navigation": return "Directions"
        case "create_calendar_event": return "Calendar event"
        case "call_contact": return "Phone call"
        case "send_sms": return "Text message"
        default: return "WhatsApp message"
        }
    }

    static func notBuilt(_ tool: String) -> String {
        "Hayz can’t do this yet."
    }

    static func result(_ status: ActionStatus, tool: String) -> String {
        switch status {
        case .done:
            switch tool {
            case "create_note": return "Saved in your notes."
            case "send_sms": return "Sent."
            case "create_calendar_event": return "Saved in your calendar."
            case "create_reminder": return "Reminder set. It’s on the Reminders screen."
            case "set_alarm": return "Alarm set. It rings even on silent."
            case "set_timer": return "Timer started. It rings even on silent."
            default: return "Handed to your phone. Check the app that opened."
            }
        case .handed:
            return tool == "call_contact"
                ? "Passed to your iPhone. Tap Call if it asks. Hayz can’t tell whether the call was made."
                : "Opened with the message ready. Tap Send there. Hayz can’t tell whether it was sent."
        case .unconfirmed: return "The phone didn’t confirm it was sent. Check your messages app."
        case .noNumber: return "WhatsApp needs this number with its country code. Add it in your contacts."
        case .dismissed: return "You said no. Nothing was done."
        case .noApp:
            return tool == "set_timer" || tool == "set_alarm"
                ? "Alarms and timers need iOS 26 or newer on iPhone."
                : "No app on this phone can do that."
        case .notFound: return "On iPhone, Hayz can open only some apps, and that isn’t one of them."
        case .several: return "More than one app matches. Ask again with its full name."
        case .failed, .waiting: return "That didn’t work."
        }
    }

    static func contact(_ contact: Contact) -> String {
        let who = [contact.name, contact.kind].compactMap { $0 }.joined(separator: ", ")
        return "\(who), number ending \(numberEnding(contact.number))"
    }

    static let sayCancelled = "Cancelled."

    /// What is said aloud about a suggestion. A question reads back everything that would happen:
    /// for a call or message the name, the end of the number and the whole message (D-034).
    static func spoken(_ ask: Ask, _ suggestion: Suggestion) -> String {
        switch ask {
        case .several: return "I found more than one. Choose on the screen."
        case .needsContacts: return "I need your contacts first. Tap Allow on the screen."
        case let .nobody(name): return "I found nobody called \(name) in your contacts."
        case let .confirm(action, contact):
            if let contact {
                // Read one by one, "4 2", so it is not heard as "forty-two".
                let ending = numberEnding(contact.number).map(String.init).joined(separator: " ")
                switch action {
                case .call:
                    return "Call \(contact.name), number ending \(ending)? Say yes or no."
                case let .textMessage(_, body):
                    return "Get a text ready for \(contact.name), number ending \(ending), saying: \(body). You tap Send. Say yes or no."
                case let .whatsApp(_, body):
                    return "Open WhatsApp for \(contact.name), number ending \(ending), saying: \(body). Say yes or no."
                default: break
                }
            }
            let details = detailsOf(suggestion).map(detail).joined(separator: ", ")
            return "\(tool(suggestion.tool)): \(details). Say yes or no."
        }
    }

    static func voiceProblem(_ problem: VoiceProblem, _ chosen: VoiceLanguage) -> String {
        switch problem {
        case .notHeard: return "I didn’t hear anything. Tap the microphone to try again."
        case .noPermission: return "Hayz isn’t allowed to use the microphone and speech recognition. You can keep typing, or allow them in the phone’s settings."
        case .noListener: return "This phone has no speech-to-text. You can keep typing."
        case .noLanguage: return "This phone can’t listen in \(language(chosen)). Choose another language, or type."
        case .needsInternet: return "Listening needs the internet right now. Check it, or type."
        case .noVoice: return "This phone has no voice for that language, so the answer is only shown."
        case .failed: return "Listening didn’t work. Try again, or type."
        }
    }

    static func date(_ millis: Int64) -> String {
        let format = DateFormatter()
        format.setLocalizedDateFormatFromTemplate("d MMM j:mm")
        return format.string(from: Date(timeIntervalSince1970: Double(millis) / 1000))
    }

    static func greeting(hour: Int) -> String {
        switch hour {
        case 5...11: return "Good morning!"
        case 12...16: return "Good afternoon!"
        default: return "Good evening!"
        }
    }

    static let aiNotice = "When the real AI is on, your computer passes your messages to Google’s Gemini AI. On the free version Google may use what you send to improve its products, and people may read it.\n\nDon’t type passwords, card or ID numbers, or anything private. Messages asking me to remember something stay on your phone, though unusual wording can slip through. If you speak, your phone’s speech service may send the sound over the internet to turn it into words. You must be 18 or older."
}
