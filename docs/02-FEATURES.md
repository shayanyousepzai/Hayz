# 02 — Functional Feature Specification

**Status:** Approved 2026-11-28 · Requirements: [01-PRD.md](01-PRD.md)

## 1. How a request flows
1. You type, tap the mic and speak, or (if hands-free is on, D-040) say the wake phrase.
2. The phone checks its **offline command list** first.
3. Match → handled on the phone. Nothing is sent. The turn is marked `local only`.
4. No match, AI on, backend reachable → recent AI turns are sent.
5. No match and offline → say so and show what still works.

## 2. Screens
The screens stage follows [09-SCREEN-PLAN.md](09-SCREEN-PLAN.md) (D-039).

| Screen | Contents |
|--------|----------|
| Setup | First time only: connect the phone to the backend (pairing) |
| Home | Cat, greeting, mic button, text box, upcoming reminders |
| Conversation | Messages, "on phone" or "AI" label, action cards, stop-speaking button |
| History | Past conversations, delete one or all |
| Notes | List, add, edit, delete |
| Reminders | Upcoming and past, cancel |
| Memory | Every saved item with date; edit, delete, delete all |
| Settings | Pairing, AI on/off, speech on/off, privacy notice, delete all data |

## 3. Offline commands (English first, D-015)

Languages (D-014): English, Urdu, Hindi, Hinglish, Arabic. A request in another language that matches
no offline command goes to the AI. **Exception (D-013):** the "remember …" phrases are recognised on
the phone in all five languages, so a memory request is not sent to the cloud as ordinary chat.
Phrase matching can miss unusual wording, so the privacy notice says the Memory screen is the sure
way to save something private.

A language choice sits beside the mic. Spoken input or replies that your phone does not support are
shown as unavailable, and typing still works.

| ID | You say or type | Result | Confirm? |
|----|-----------------|--------|----------|
| OC-01 | "what time is it" / "what's the date" | Shows and speaks it | No |
| OC-02 | "open <app>" | Opens it, or asks which | No |
| OC-03 | "set an alarm for 6:30 am" | Alarm in clock app | No |
| OC-04 | "set a timer for 10 minutes" | Timer in clock app | No |
| OC-05 | "note <text>" | Saves a note | No (Undo) |
| OC-06 | "show my notes" | Notes screen | No |
| OC-07 | "remind me to <text> at <time> [tomorrow]" | Reminder | No (Undo) |
| OC-08 | "show my reminders" | Reminders screen | No |
| OC-09 | "remember <fact>" | Saves a memory | No (Undo) |
| OC-10 | "what do you remember" | Memory screen | No |
| OC-11 | "delete …" / "forget …" | Shows matching items | **Yes** |
| OC-12 | "help" | Lists commands | No |
| OC-13 | "call <name>" | Phone call | **Spoken yes** |
| OC-14 | "text <name> <message>" | SMS | **Spoken yes** |
| OC-15 | "whatsapp <name> <message>" | Opens chat with text ready (WhatsApp itself needs internet to send) | You tap Send (D-018) |
| OC-16 | "turn on the torch", "volume up", "mute", "set the volume to 40%", "put my phone on silent / vibrate", "turn off silent mode" | Changes it on the phone (D-060) | No. Silent may first ask for Do Not Disturb access |
| OC-17 | "how much battery", "is my phone charging" | Says the battery level | No |
| OC-18 | "turn on wifi", "turn bluetooth off" | Opens its panel; Android lets only you switch it | No |
| OC-19 | "play music", "pause", "next song", "previous track" | Presses that button on whatever is playing | No |
| OC-20 | "remind me every day / every weekday / every Monday at <time> to <text>" | Repeating reminder | No (Undo) |
| OC-21 | "add <items> to my <name> list", "what's on my <name> list", "remove <item> from my <name> list", "clear my <name> list", "show my lists" | Lists on the phone (D-060) | Clearing a list: **Yes** |
| OC-22 | "good morning", "brief me" | Morning brief (D-060) | No |
| OC-23 | "what's the weather", "my weather city is <city>" | Weather from Open-Meteo; only the city is sent, and only with AI on | No |
| OC-24 | "ask about a photo" | Opens the camera or photo picker (D-061) | The question is sent only when you tap Ask |
| OC-25 | "read my messages" | Reads out the messages kept from the apps you picked, then clears them (D-062) | No |

Rules: a missing or ambiguous time is asked for, never guessed. A time already past today means
tomorrow, and the reply says "tomorrow". Text that only partly matches is not executed.

## 4. Features

| ID | Feature | Normal path | If it goes wrong |
|----|---------|-------------|------------------|
| F-01 | Chat | Message → thinking → reply | Timeout, quota or offline message with Retry |
| F-02 | Voice input | Tap → listening → text → run | Permission refused: explain, keep typing. Nothing heard: ask again once |
| F-03 | Voice output | Reply spoken; tap to stop | No voice installed: text only, say why |
| F-04 | Open apps | Match installed app names | Not found: say so. Several: choose |
| F-05 | Alarms, timers | Send to clock app | No clock app responds: report it |
| F-06 | Notes | Stored on phone | Empty note rejected |
| F-07 | Reminders | Stored, scheduled, notified | Notifications refused: warn that you will not be alerted |
| F-08 | Memory | Explicit "remember" or Memory screen only | The AI cannot write or read memory (D-013, D-026) |
| F-09 | History | Saved on phone | Delete is confirmed |
| F-10 | AI actions | A proposed change shows a card with exact details → yes or no, spoken or tapped → result. Opening an app or Maps runs directly | Invalid request is rejected and shown as "couldn't do that" |
| F-11 | Pairing | Enter code shown by the backend | Wrong or expired code: request a new one |
| F-12 | Calendar draft (Should) | Opens calendar prefilled | No calendar app: report |
| F-13 | Navigation (Should) | Opens Maps | No maps app: show the text |
| F-14 | Calls and SMS | "Call Ali, number ending 42?" → "yes" → calls | No match: say so. Several: ask which. Permission refused: open dialer or messaging app instead |
| F-15 | Spoken confirmation (D-034) | Question spoken and shown → microphone opens → clear yes runs it | "No", silence or doubt: cancel and say so |
| F-16 | WhatsApp message | Opens the chat with text ready | Not installed or no number: say so |
| F-17 | Slang | Understood in AI chat | Unsure of meaning: ask. Offline commands accept only listed phrases |
| F-18 | Hands-free (Should, D-040) | Switched on: say "Hey Z" (D-057) → listening panel → run | Phrase missed or hands-free off: tap the mic |
| F-19 | Lists (D-060) | Add, read, tick off and clear by voice; Lists screen | Unreadable: say so |
| F-20 | Morning brief and weather (D-060) | "Good morning" → date, weather, today's reminders, lists, newest note | No city, AI off or no answer from the weather service: the rest of the brief still comes, and it says why |
| F-21 | Ask about a photo (D-061) | Take or pick → question → AI answer | Photo unreadable: try another. AI off or not set up: Profile or Setup opens |
| F-22 | Read messages aloud (D-062) | Allow access, pick apps → "read my messages" | Off or no access: the Messages screen opens |

## 5. Mascot states (D-003; art in `branding/`)
| State | Shown when |
|-------|-----------|
| Idle | Waiting |
| Listening | Microphone is open |
| Thinking | Waiting for the AI |
| Speaking | Reply being spoken |
| Working | An action is running |
| Success | The phone confirmed an action |
| Error | Something failed |
| Offline | Backend or internet unreachable |
| Sleeping | AI turned off, or long inactivity |
| Excited | First successful pairing |

The cat never carries information alone: each state also has text. Reduced-motion setting shows a
still pose.

## 6. Acceptance
Each feature is accepted when its PRD requirement passes on your phone and its failure column has
been tried.
