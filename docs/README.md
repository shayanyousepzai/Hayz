# Hayz — source of truth

**New session? Read this file, then [DECISIONS.md](DECISIONS.md).**

**Current state (2026-12-01):** planning documents 01 to 09 are **approved** (D-035, D-039), and the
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
    maps navigation. Covered by 29 unit test files in `android/app/src/test/`.
- **Not yet tested on a real phone (D-045):** earlier steps and actions were checked on an Android
  emulator and via unit tests on the computer; the full app—including Urdu, Arabic and Hindi layout,
  live speech-to-text, text-to-speech, spoken yes/no confirmation and real phone actions—still needs
  end-to-end testing on the owner's phone.
- **Not built yet:** reminders (validated in backend `schemas.py`, not yet scheduled/notified on
  Android), the **Memory** screen and saved-memory storage, the rest of the offline command router
  beyond `asksToRemember`, and the wake phrase (`"huss-huss-huss"`, waiting on its phone test per
  D-040).
- **Other active work on GitHub:** Draft PR `#15` (*"Add Hayz for iPhone"*, branch `ios-app` by
  `hamzakhanbuilds`) is open for a separate `ios/` app.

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
