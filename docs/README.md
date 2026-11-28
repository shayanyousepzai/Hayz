# Project P.A. — source of truth

**New session? Read this file, then [DECISIONS.md](DECISIONS.md).**

**Current state (2026-11-28):** planning is complete and **all documents are approved** (D-035).
The **backend works end to end with the fake provider**: Block 1 tasks B1-T01 to B1-T09 are done
(pairing, limits, provider layer, tool validator, chat). How to run it:
[`backend/README.md`](../backend/README.md). The first Android app (B1-T10) is written and builds:
[`android/README.md`](../android/README.md).

**Next step:** finish B1-T10 in [07-ROADMAP.md](07-ROADMAP.md) by checking the app on the owner's
phone: **Say hello** shows ONLINE, and OFFLINE with the cable unplugged.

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

## Words used
**Backend:** the Python program that holds the AI key. **Provider:** an AI service such as Gemini.
**Tool or action:** one thing the assistant may do. **Token:** the secret that identifies your phone.
**APK:** the installable app file. **Prompt injection:** text that tries to trick the AI into obeying it.
