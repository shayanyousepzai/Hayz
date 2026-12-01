# 01 — Product Requirements Document

**Status:** Approved 2026-11-28 · **Version:** 1.0 · **Date:** 2026-11-28

## 1. Summary
Hayz (earlier working names "P.A." and "ProjectX") is a personal assistant on your Android phone with a cat mascot (updated to the reference-picture cat in D-052). You
type, tap-to-talk or, if you switch it on, say a wake phrase (D-040); it answers, remembers what you ask it to, and does a small set of phone tasks,
asking first when it matters. Basic commands work without internet.

## 2. Problem
Chat apps answer questions but do not act on the phone, and give little control over what is
remembered. Built-in assistants act but cannot be shaped or learned from. This project is also how
the owner learns to build a real product.

## 3. User
One user: the owner (D-001), a computer science student with an Android 14+ phone. Later audience:
people watching a portfolio demo.

## 4. Example requests
Examples of what you might ask once the app works. They are not a routine and nothing is preset.
1. "Wake me at 6:30." → alarm set, works offline.
2. "Remind me to submit the assignment tomorrow at 9." → reminder notification.
3. "Note: buy a data cable." → saved note.
4. "Open WhatsApp." → app opens.
5. "Explain normalisation in simple words." then "Give an example." → AI follows the context.
6. "Remember I park on level 3." → saved on the phone; visible and deletable.
7. "Take me to the railway station." → Maps opens with the destination.

## 5. Version 1 scope (D-022)

| Must | Should (if Must is solid) | Later | Not planned for v1 |
|------|---------------------------|-------|--------------------|
| Text chat with AI in the D-014 languages | Calendar event (you press save) | Claude adapter | Listening you have not switched on |
| Tap-to-talk and spoken replies | Navigation to a place | Read and summarise calendar | Screen reading, AccessibilityService |
| Offline commands | Wake phrase, if the phone test passes (D-040) | Hosted backend (needed before release, D-041) | Calls or messages without your yes |
| Calls and SMS after a spoken yes (D-016) | | | |
| WhatsApp message ready, you tap Send (D-018) | | | |
| Gen Z slang understood (D-017) | | | |
| Open apps | Up to 3 actions from one request | Offline commands and screen text beyond English (D-015) | Payments or purchases |
| Alarms and timers | | Ollama | Accounts, public store release |
| Notes and reminders | | | Controlling other apps |
| Memory you can view, edit, delete | | | |
| Conversation history and settings | | | |
| Confirmations; mascot states | | | |

## 6. Functional requirements

| ID | Requirement | Priority | Accepted when |
|----|-------------|----------|---------------|
| FR-01 | Send a text message and receive an AI reply | Must | A reply or a clear error appears within 30 s |
| FR-02 | Follow-up questions use recent conversation | Must | 4 of 5 scripted follow-ups are answered in context |
| FR-03 | Tap to talk in a chosen language; see the text heard before or as it is used | Must | In each language your phone supports, 8 of 10 clear requests are recognised in a quiet room; unsupported ones are shown as unavailable |
| FR-04 | Speak replies; can be stopped and turned off | Must | Stop silences it within 1 s |
| FR-05 | Run offline commands | Must | Every command in [02-FEATURES.md](02-FEATURES.md) §3 works in airplane mode using typed input |
| FR-06 | Open an installed app by name | Must | Opens the right app, or lists choices if unclear |
| FR-07 | Set alarms and timers | Must | Appears in the phone's clock app with the right time |
| FR-08 | Create, view, edit, delete notes | Must | Survives app restart |
| FR-09 | Create, view, cancel reminders | Must | Notification arrives, also after a phone restart; lateness is explained if exact access is off |
| FR-10 | Save, view, edit, delete memories; delete all | Must | Deleted items are gone from storage and never sent anywhere |
| FR-11 | View and delete conversation history | Must | Same as above |
| FR-12 | Confirm actions per [04](04-ANDROID-PERMISSIONS.md) §3 | Must | No confirmed-class action runs after Cancel |
| FR-13 | Show the cat state that matches what is happening | Must | All ten states have a trigger |
| FR-14 | Settings: pair or unpair, AI on/off, speech on/off, privacy notice | Must | With AI off, no network request is made |
| FR-15 | Create a calendar event draft | Should | Calendar app opens prefilled |
| FR-16 | Start navigation | Should | Maps opens with the destination |
| FR-17 | Call a contact or send an SMS after a spoken yes | Must | Name and message are read back; "yes" acts once; "no", silence or unclear speech does nothing; several matching contacts are asked about |
| FR-18 | Run up to 3 actions from one request, each shown first | Should | Cancel stops the remaining actions |
| FR-19 | Chat in English, Urdu, Hindi, Hinglish and Arabic (D-014); replies use the same language and script | Must | 4 of 5 test messages per language are answered correctly in that language and script |
| FR-20 | Prepare a WhatsApp message to a contact | Must | The right chat opens with the text ready; you tap Send (D-018); the assistant never claims it was sent |
| FR-21 | Understand Gen Z slang | Must | 8 of 10 slang test requests are understood |
| FR-22 | When switched on, start talking by saying the wake phrase (D-040) | Should | Passes the test on your phone; when switched off, the microphone is not used for it |

## 7. Non-functional requirements

| ID | Requirement | Check |
|----|-------------|-------|
| NFR-01 | ₹0 cost to build and run v1, apart from your phone plan's call and SMS charges | No paid service enabled |
| NFR-02 | No provider API key in the app or Git | Secret scan of repository and APK |
| NFR-03 | Offline command responds within 1 s | Timed on your phone |
| NFR-04 | Works with the backend off, with a clear offline message | Airplane-mode test |
| NFR-05 | Microphone only while you are talking or, if hands-free is on, to spot the wake phrase on the phone (D-040); always with a visible indicator | Manual test and permission log |
| NFR-06 | Plain-language privacy notice before the first AI message | Manual test |
| NFR-07 | No crash during 7 days of your own use | Use log |
| NFR-08 | Readable text, labelled buttons, 48 dp touch targets, light and dark | Accessibility check |
| NFR-09 | Urdu and Arabic (right-to-left), Devanagari and mixed-direction messages display correctly | Visual test with sample messages |

## 8. Success measures
- **Useful:** after release you use it on at least 5 days of a week, for at least 3 Must tasks.
- **Honest:** it never says an action happened unless the phone confirmed it.
- **Learning:** you can explain how a message travels from the screen to the AI and back.

## 9. Privacy in plain words
Offline commands, notes, reminders and memory stay on the phone. A message that needs AI goes to your
backend and then to Google. On the free tier Google may use it to improve products and people may
review it, so **do not type secrets or sensitive personal details**. Voice recognition may use the
speech provider's servers. With hands-free on (D-040), listening for the wake phrase stays on the
phone.

## 10. Challenged ideas
| Idea | Why not in v1 |
|------|---------------|
| WhatsApp sends by itself | No supported way found for a personal app; screen automation is sensitive, breaks easily and risks the account |
| "Hey Hayz" always listening | Left out on 2026-11-28 (background microphone limits, battery, covert monitoring). Changed by D-040: a wake phrase is allowed on conditions, after a phone test |
| See and control any app | Needs sensitive access; easy to misuse |
| Free, private and cloud-smart memory together | Free tier and private data do not mix |
| Offline AI chat on this setup | Not realistic alongside development on 7.8 GB RAM |

## 11. Open items
Approved 2026-11-28 (D-035). All proposals are decided ([DECISIONS.md](DECISIONS.md), D-013 to D-034).
Questions needed by later blocks are in [OPEN-QUESTIONS.md](OPEN-QUESTIONS.md).
