# Project hayz — source of truth

**New session? Read this file, then [DECISIONS.md](DECISIONS.md).**

**Current state (2026-11-29):** documents 01 to 09 are **approved** (D-035, D-039). **Block 1 is done.** The
backend works end to end with the fake provider (pairing, limits, provider layer, tool validator,
chat): [`backend/README.md`](../backend/README.md). The first Android app was checked on the owner's
phone, online and offline, and merged: [`android/README.md`](../android/README.md).

**Next step:** all 8 steps of the build order in [09-SCREEN-PLAN.md](09-SCREEN-PLAN.md) are done
(screens, cat, Setup, chat with the practice AI, saved chats, History, AI on/off with the privacy note
and Delete all data, and the languages and accessibility pass). Their tests pass and they were checked
on an Android emulator on the computer, **not yet on a phone**. Next the owner tests the complete app
on the phone (D-045), including how Urdu, Arabic and Hindi look there. Screen reader support was
checked by listing what each button offers a screen reader, not by listening to one.

**Real AI (D-046):** the backend can answer with Google's Gemini (free tier), set in
`backend/.env`. The app shows where messages go before the first one, and keeps requests to remember
on the phone. Memory itself and the offline commands are not built.

**Voice and phone actions (2026-11-29):** tap-to-talk and spoken replies; after your yes (tapped, or
spoken for a spoken request) timers, alarms, calendar drafts, notes, calls, text messages and
WhatsApp drafts; opening apps and maps. Their tests pass and the screens were checked on the Android
emulator. The emulator has no speech-to-text, so **listening, speaking and the spoken yes are not yet
tried**, and nothing here is yet tried on a phone. Not built: reminders, and the wake phrase (its
phone test comes first, D-040).

Choices made while building these (not new decisions): only answers to spoken messages are read aloud;
words spoken into an empty box are sent at once; a spoken yes is asked for only the first action of a
reply, and a spoken no cancels all of that reply's actions; notes have their own database; the AI is
told only that a card was shown for an earlier request, not its details or outcome (D-026).

**Choices made while building Block 1** (in the merged pull requests; not new decisions):
pairing a new phone signs out the old one; wrong pairing guesses count against the one active code;
the daily request limit resets at midnight UTC; when the AI suggests more than 3 actions the first 3
valid ones are kept; calendar events must start in the future; AI failures return HTTP 503
(unavailable, quota) or 422 (blocked).

| Document | What it answers | Status |
|----------|-----------------|--------|
| [00-BRIEF.md](00-BRIEF.md) | The original instructions | Reference |
| [01-PRD.md](01-PRD.md) | What are we building? | Approved |
| [02-FEATURES.md](02-FEATURES.md) | How does each feature behave? | Approved |
| [03-AI-AND-MEMORY.md](03-AI-AND-MEMORY.md) | How does the AI behave and remember? | Approved |
| [04-ANDROID-PERMISSIONS.md](04-ANDROID-PERMISSIONS.md) | What may the app do on the phone? | Approved |
| [05-ARCHITECTURE.md](05-ARCHITECTURE.md) | How do the parts connect? | Approved |
| [06-THREAT-MODEL.md](06-THREAT-MODEL.md) | What can go wrong? | Approved |
| [07-ROADMAP.md](07-ROADMAP.md) | What do we build, in what order? | Approved |
| [08-ENVIRONMENT-CHECKLIST.md](08-ENVIRONMENT-CHECKLIST.md) | Are the laptop and phone ready? | Approved |
| [09-SCREEN-PLAN.md](09-SCREEN-PLAN.md) | What do the app screens show, and in what order are they built? | Approved |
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

Later approvals on 2026-11-29: the screen plan, the wake phrase on conditions, the backend moving
online before release, fonts, light mode timing and cat movement (D-039 to D-044).

## Words used
**Backend:** the Python program that holds the AI key. **Provider:** an AI service such as Gemini.
**Tool or action:** one thing the assistant may do. **Token:** the secret that identifies your phone.
**APK:** the installable app file. **Prompt injection:** text that tries to trick the AI into obeying it.
