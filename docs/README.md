# Hayz — source of truth

**New session? Read this file, then [DECISIONS.md](DECISIONS.md).**

**Current state (2026-12-11):** planning documents 01 to 09 are **approved** (D-035, D-039), and the
project is named **Hayz** (D-049, D-056; earlier working names were **P.A.** and **ProjectX**).

- **Backend ([`backend/README.md`](../backend/README.md)) — complete:** FastAPI server with
  `/v1/health`, `/v1/pair`, `/v1/unpair` and `/v1/chat`, SQLite pairing and per-device rate/daily
  limits, tool schemas and validator (10 allowed tools, capped at 3 per reply, D-026), fake
  provider and Google Gemini free-tier provider (D-046, default `gemini-3.5-flash-lite`), and
  `Quiet Cat` instructions where the assistant introduces itself as **Hayz**. Covered by 9 pytest
  files in `backend/tests/`.
- **Android app ([`android/README.md`](../android/README.md)) — screens, AI, voice and actions built:**
  - **UI, look and mascot (2026-11-29 to 2026-11-30, D-048 to D-055):** rebuilt into **Home**,
    **Chat**, **Listening**, **History**, **Tools**, **Notes**, **Setup** and **Profile** (Settings),
    with a bottom bar (Home, History, voice orb, Tools, Profile). Uses translucent glowing glass
    panes with no purple, softened dark-mode glow (D-055), an **Appearance** choice in Profile
    (`Light` by default, `Dark`, or `System`, D-053), and the still cat mascot and launcher icon cut
    from the owner's reference picture (D-052, replacing the pixel cat).
  - **AI and privacy (D-046):** talks to the backend (Practice AI or Gemini), shows the privacy
    notice before the first message, and blocks "remember …" requests locally on the phone in
    English, Hinglish, Urdu, Hindi and Arabic (`MemoryPhrases.kt`).
  - **Voice and phone actions:** tap-to-talk speech recognition, spoken replies, spoken yes/no
    confirmation (D-016, D-034), and phone actions for timers, alarms, calendar drafts, notes (in
    their own Room database `NoteDatabase`), phone calls, SMS, WhatsApp drafts, opening apps and
    maps navigation. Covered by unit tests in `android/app/src/test/`.
  - **Reminders, Memory and offline commands (2026-12-04, roadmap Block 3 T01–T02, Block 4 T05–T06):**
    reminders are saved on the phone, go off through `AlarmManager` with a notification, and are
    scheduled again after a restart, an app update or a clock change (a reminder missed while the
    phone was off is shown late, marked "Missed"). A **Reminders** screen lists upcoming and past ones,
    with Cancel and Clear past (both ask first). The AI's `create_reminder` card now works after your
    yes. A **Memory** screen lists every saved memory with its date (add, change, delete one, delete
    all); memories stay in their own database on the phone and are never sent to the AI (D-013,
    D-024, D-026). The **offline command list** (OC-01 to OC-15 in `02-FEATURES.md`) is checked before
    anything is sent: a match is handled on the phone, marked "On this phone · not sent", and never
    sent to the AI. Both screens are reached from **Tools**, and **Delete all data** now also removes
    reminders and memories.
- **Not yet tested on a real phone (D-045):** earlier steps and actions were checked on an Android
  emulator and via unit tests on the computer; the full app—including Urdu, Arabic and Hindi layout,
  live speech-to-text, text-to-speech, spoken yes/no confirmation and real phone actions—still needs
  end-to-end testing on the owner's phone.
- **Hands-free "Hey Z" (2026-12-11, D-057, D-058):** off until switched on in **Profile → Voice →
  Hands-free**. While on, a notification says Hayz is listening for "Hey Z", with a Stop button. The
  microphone feeds the on-phone keyword spotter [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx)
  in memory; nothing is recorded or sent. "Hey zee" and "hey zed" both wake it. With Hayz on screen
  the microphone opens at once; otherwise a notification opens Hayz, straight away where the phone
  allows it and otherwise with a tap. The spotter pauses while Hayz itself listens or talks. Built
  without a phone test (D-058), so how often it misses or wakes by mistake is not known yet.
- **Not built yet:** choosing Hayz as the phone's assistant (so "Hey Z" opens it over any app
  without a notification) and starting hands-free again after the phone restarts; Android lets the
  microphone start in the background only from an open app, so open Hayz once after a restart.
- **Stronger voice (2026-12-11, D-057):** the listener waits through short pauses, may switch between
  the five languages mid-sentence, expects words such as "Hayz", and keeps the words shown on screen if
  it ends without finished words (these never count as a spoken yes, D-034). Replies use the best
  installed voice for each language, never one that sends the text over the internet, lower music
  while Hayz talks, and skip links and emoji.
- **Not yet checked with the Android build tools (2026-12-04):** the reminders, Memory and
  offline-command work was written in a cloud session that could not download the Android build
  tools. Its logic is covered by plain-Kotlin unit tests that were run there; the screens and the
  Android parts still need `gradlew testDebugUnitTest` and `installDebug` on the owner's PC, and then
  the phone test (D-045).
- **iPhone app ([`ios app/README.md`](../ios%20app/README.md)):** PR `#15` (*"Add Hayz for iPhone"*) was
  merged into `main` on 2026-12-04. On 2026-12-11 it was brought up to the Android app's features
  (reminders with repeats, Memory, lists, morning brief, ask about a photo, phone and music controls,
  "Hey Z" while open, Google and email sign-in on the Cloudflare server, the Mist look), except where
  an iPhone does not allow it; the README lists those. GitHub builds it and runs its tests on a Mac
  (`.github/workflows/ios.yml`), but it has not been tried on an iPhone yet. Sign-in needs the
  owner's `GoogleService-Info.plist` from Firebase (steps in its README).

Choices made while building reminders, memory and offline commands (not new decisions):
offline command replies are in English, like the commands (D-015); "remind me" with no time asks
"What time?", and an hour from 1 to 12 with no am/pm asks "am or pm?", and the next message answers;
a time already past today means tomorrow and the reply says so; a reminder missed while the phone was
off is shown as soon as it can be; "remember …" that looks like a password or card number is not
saved by command (the Memory screen warns but lets you choose); a "remember …" message the phone
cannot turn into a memory is still kept on the phone unsent; "delete …" and "forget …" list what
matches and ask Delete or Keep; "delete all data" by command only opens Profile, where it needs a
tap (D-034); note, reminder and memory commands show Undo under the answer until the next message;
call, text and WhatsApp commands use the same card and spoken yes as the AI's suggestions (D-016,
D-034); reminders can be made by command or by the AI's card, not typed on the Reminders screen;
Home keeps the reference layout (D-050), so upcoming reminders are on the Reminders screen rather than
Home; with AI switched off the message box stays hidden as before, so offline commands work when AI
is on but the server is unreachable.

Choices made while building voice and actions (not new decisions): only answers to spoken messages
are read aloud; words spoken into an empty box are sent at once; a spoken yes is asked for only the
first action of a reply, and a spoken no cancels all of that reply's actions; notes have their own
database; the AI is told only that a card was shown for an earlier request, not its details or
outcome (D-026).

**Choices made while building Block 1** (in the merged pull requests; not new decisions):
pairing a new phone signs out the old one; wrong pairing guesses count against the one active code;
the daily request limit resets at midnight UTC; when the AI suggests more than 3 actions the first 3
valid ones are kept; calendar events must start in the future; AI failures return HTTP 503
(unavailable, quota) or 422 (blocked).

| Document | What it answers | Status |
|----------|-----------------|--------|
| [00-BRIEF.md](00-BRIEF.md) | The original instructions (verbatim, historical names kept) | Reference |
| [01-PRD.md](01-PRD.md) | What are we building? | Approved |
| [02-FEATURES.md](02-FEATURES.md) | How does each feature behave? | Approved |
| [03-AI-AND-MEMORY.md](03-AI-AND-MEMORY.md) | How does the AI behave and remember? | Approved |
| [04-ANDROID-PERMISSIONS.md](04-ANDROID-PERMISSIONS.md) | What may the app do on the phone? | Approved |
| [05-ARCHITECTURE.md](05-ARCHITECTURE.md) | How do the parts connect? | Approved |
| [06-THREAT-MODEL.md](06-THREAT-MODEL.md) | What can go wrong? | Approved |
| [07-ROADMAP.md](07-ROADMAP.md) | What do we build, in what order? | Approved |
| [08-ENVIRONMENT-CHECKLIST.md](08-ENVIRONMENT-CHECKLIST.md) | Are the laptop and phone ready? | Approved |
| [09-SCREEN-PLAN.md](09-SCREEN-PLAN.md) | Original screen blueprint (UI look & layout updated by D-048–D-055) | Approved |
| [DECISIONS.md](DECISIONS.md) | What is decided? | Live |
| [OPEN-QUESTIONS.md](OPEN-QUESTIONS.md) | What is still open? | Live |
| [RISKS.md](RISKS.md) | Risks and checked facts | Live |

## Reading order for a first review (easy)
PRD → decisions → open questions → the rest.

## Approval record
All proposals were decided on 2026-11-28:

| Group | Proposals | How to review |
|-------|-----------|---------------|
| A. Changes your brief or sets scope | P-01, P-03, P-08, P-10 | **Approved 2026-11-28** (D-019 to D-022) |
| B. Limits what the assistant can do | P-04, P-05, P-07, P-12 (P-09 rejected; P-17 approved) | **Approved 2026-11-28** (D-023 to D-026) |
| C. Defaults | P-02, P-06, P-11, P-13, P-14, P-15, P-16, P-18 | **Approved 2026-11-28** (D-027 to D-034) |

D-013, D-024 and D-026 together mean **the AI cannot use your memories, notes or calendar in v1**.

The documents were approved the same day (D-035). Any later change needs the owner's approval and a
new entry in DECISIONS.md.

Later approvals on 2026-11-29 to 2026-12-01: the screen plan, the wake phrase on conditions, the
backend moving online before release, fonts, light mode timing, cat movement, real Gemini wiring,
the glowing glass UI, the Hayz rename, the reference-picture cat mascot, appearance choice, softer
dark-mode glow, and renaming all ProjectX / P.A. documentation references to Hayz (D-039 to D-056).

## Words used
**Backend:** the Python program that holds the AI key. **Provider:** an AI service such as Gemini.
**Tool or action:** one thing the assistant may do. **Token:** the secret that identifies your phone.
**APK:** the installable app file. **Prompt injection:** text that tries to trick the AI into obeying it.
