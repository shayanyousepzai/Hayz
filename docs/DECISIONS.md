# Decision log

**Rules**
1. Status is `Finalized`, `Direction` (agreed, to be validated), `Proposed` (not yet approved),
   `Rejected` or `Superseded`.
2. A Finalized entry is never rewritten. A change needs the owner's approval, a **new** entry, and
   `Superseded by D-xxx` in the old entry's status.
3. A Proposed entry becomes Finalized only when the owner approves it. Record the date.

## Finalized

| ID | Date | Decision | Source |
|----|------|----------|--------|
| D-001 | 2026-11-28 | Version 1 is for the owner first; portfolio demo later; public release is outside v1 | Owner's answer |
| D-002 | 2026-11-28 | Build the backend first (chosen over the recommended phone-first order) | Owner's answer |
| D-003 | 2026-11-28 | Mascot is the flat black silhouette pixel cat with its ten poses (`branding/source/poses.py`) | Owner's answer; brand README |
| D-004 | 2026-11-28 | The target phone runs Android 14 or newer | Owner's answer |
| D-005 | 2026-11-28 | Initial development budget is ₹0 | Brief §1, §9 |
| D-006 | 2026-11-28 | Never replace or redesign the mascot | Brief §3 |
| D-007 | 2026-11-28 | The security principles in brief §5 apply from the start | Brief §5 |
| D-008 | 2026-11-28 | Task workflow with testing and approval gates; no implementation before planning is approved | Brief §8, §10 |
| D-013 | 2026-11-28 | In version 1, saved memory stays only on the phone and is never sent to a cloud AI | Owner's answer to Q-03 |
| D-014 | 2026-11-28 | Version 1 languages: English, Urdu, Hindi, Hinglish and Arabic. How deep support goes per language is in D-015 | Owner's answer to Q-02 (English kept from the earlier drafts) |
| D-015 | 2026-11-28 | Version 1 language depth: chat in all five; voice in each where the phone supports it; offline commands and screen text in English first, except the "remember" phrases, which work in all five | Owner approved P-17 |
| D-016 | 2026-11-28 | Version 1 makes phone calls and sends SMS itself after asking aloud and hearing the owner say yes; no button press needed | Owner's request |
| D-017 | 2026-11-28 | The assistant understands Gen Z slang | Owner's request |
| D-018 | 2026-11-28 | WhatsApp in version 1: the assistant opens the chat with the message ready and the owner taps Send | Owner's answer to Q-13 |
| D-019 | 2026-11-28 | The phone owns conversations and memory; the backend database holds only pairing and usage limits. Changes brief §4 | Owner approved P-01 |
| D-020 | 2026-11-28 | Block 1 uses a fake provider; Gemini is the first real one; a Claude adapter is later and optional. Narrows brief Block 3 | Owner approved P-03 |
| D-021 | 2026-11-28 | The CLAWD PDF is superseded; the name stays "P.A." (prototype "ProjectX") | Owner approved P-08. **Name part superseded by D-049 and D-056** |
| D-022 | 2026-11-28 | Version 1 scope. **Must:** chat, voice, offline commands, open apps, alarms and timers, notes and reminders, memory, history and settings, calls and SMS, WhatsApp, Gen Z slang, confirmations, mascot states. **Should:** calendar event, navigation, up to 3 actions per request. Everything else waits | Owner approved P-10 |
| D-023 | 2026-11-28 | Ollama (local AI model) is out of version 1 | Owner approved P-04 |
| D-024 | 2026-11-28 | Stored memory, notes and other private tool data are never sent to Gemini's free tier | Owner approved P-05 |
| D-025 | 2026-11-28 | No wake word, screen reading or AccessibilityService in version 1; no call or message without the owner's yes | Owner approved P-07. **Wake word part superseded by D-040** |
| D-026 | 2026-11-28 | Tool results are never sent back to the AI; at most 3 actions per request; no agent loop | Owner approved P-12 |
| D-027 | 2026-11-28 | One paired device with a secret token; no accounts or passwords | Owner approved P-02 |
| D-028 | 2026-11-28 | Minimum Android version 14 for version 1 | Owner approved P-06 |
| D-029 | 2026-11-28 | Any change proposed by the AI needs the owner's yes; deleting always needs confirmation | Owner approved P-11 |
| D-030 | 2026-11-28 | Personality "Quiet Cat": calm, brief, dry wit; no cat puns | Owner approved P-13 |
| D-031 | 2026-11-28 | History and memory stay on the phone until the owner deletes them | Owner approved P-14 |
| D-032 | 2026-11-28 | The backend uses Python's built-in `sqlite3`, no ORM | Owner approved P-15 |
| D-033 | 2026-11-28 | Push-to-talk using Android's built-in speech recognition and text-to-speech | Owner approved P-16. **Push-to-talk as the only way to start is superseded by D-040** |
| D-034 | 2026-11-28 | Spoken-yes safeguards: read back the name and number ending (and the whole message); only a clear yes counts; silence or doubt cancels; listen only after the question ends, with the app open and phone unlocked; one yes, one action; buttons remain as an option; "delete all data" still needs a tap | Owner approved P-18 |
| D-035 | 2026-11-28 | Planning documents 01 to 08 are approved as the blueprint. Implementation may begin, one task at a time (D-008) | Owner: "Approve all" |
| D-036 | 2026-11-28 | The technical direction D-009 to D-012 is final, as validated in 05-ARCHITECTURE | Owner: "Approve all" |
| D-037 | 2026-11-28 | Roadmap depth: Block 1 detailed now; Blocks 2–5 outlined and detailed before each starts | Owner: "Approve all" (Q-10) |
| D-038 | 2026-11-28 | App look is "Signal": dark-first, glowing, techy. Electric blue and cyan glow on deep ink, black cat in a light halo. Details in [branding/screen-designs/DESIGN-LOOK.md](../branding/screen-designs/DESIGN-LOOK.md). Light mode comes later. Covers colour only; typography and motion stay open (Q-07) | Owner: "Signal is cool, so make it final." **Superseded by D-047** |
| D-039 | 2026-11-29 | The screen plan [09-SCREEN-PLAN.md](09-SCREEN-PLAN.md) is approved as the blueprint for the app screens (Block 2). Its build order replaces the Block 2 task order in the roadmap: setup (pairing) comes before chat, and saving chats after it | Owner: "yes to all" |
| D-040 | 2026-11-29 | Version 1 may listen for the wake phrase "huss-huss-huss" (**phrase changed to "Hey Z" by D-057; built without the phone test by D-058**) and be chosen as the phone's assistant, as a Should item. It is built only if a test on the owner's phone goes well. It is off until switched on and easy to switch off; the phrase is spotted on the phone and nothing is recorded or sent before it; tap-to-talk stays; no screen reading; calls and messages still need an unlocked phone and the spoken yes (D-034). Changes the wake word part of D-025 and the push-to-talk limit of D-033 | Owner chose the phrase, then "yes to all" |
| D-041 | 2026-11-29 | The backend runs on the owner's PC for now and moves online before release. The app keeps the server address in one setting. One-time pairing (D-027) is the sign-in until a later decision | Owner chose "gtx now, online later" |
| D-042 | 2026-11-29 | Fonts are type set A: Space Grotesk, IBM Plex Sans, IBM Plex Mono and Silkscreen | Owner: "yes to all" |
| D-043 | 2026-11-29 | The screens stage is dark only. Light mode is made later, before release | Owner: "yes to all". **Superseded by D-047** (the calm look follows the phone's light or dark setting) |
| D-044 | 2026-11-29 | The cat moves using the frames and timings in `branding/mascot/`, and stays still when the phone's animations are off | Owner: "yes to all" |
| D-045 | 2026-11-29 | The owner tests on the phone once the app is complete, not after each build step. Until then each step is checked on the computer with tests and builds, and nothing is reported as working on a phone. Changes the phone check after each step in 09-SCREEN-PLAN (D-039) and the per-task check in D-008. The wake phrase phone test (D-040) is not changed | Owner: "we can test on phone once the app is complete" |
| D-046 | 2026-11-29 | The real AI (Gemini, free tier) is switched on before Memory and the offline command router are built. Until then the phone recognises requests to remember, in all five languages, and does not send them; the app shows where messages go before the first one is sent. Changes the Block 3 order rule in 07-ROADMAP (tasks T01 to T03 before Gemini). D-013 and D-024 still hold | Owner chose "A" |
| D-047 | 2026-11-29 | App look is "Calm": warm paper and ink, flat surfaces, no glow, gradients or glass; your messages in a soft bubble, replies as plain text; ink buttons; colour only for meaning. It follows the phone's light or dark setting. Fonts stay as D-042. Details in [branding/screen-designs/DESIGN-LOOK.md](../branding/screen-designs/DESIGN-LOOK.md). Replaces D-038 and D-043 | Owner: "redesign it from scratch… premium… human touch… remove the AI slop". **Superseded by D-048** |
| D-048 | 2026-11-29 | App look is "Glass": see-through panes over soft light, white in light mode and black in dark mode, following the phone's setting. A glowing voice orb and a full-screen listening view, inspired by Siri and Google Assistant. Home gets suggestion tiles and a bottom bar. Fonts (D-042) and the cat are unchanged | Owner asked, with a reference picture |
| D-049 | 2026-11-29 | The app and the assistant are called **Hayz** (was "P.A."). The package id, the project name and the cat are unchanged | Owner: "change its name to hayz". **Project-name part superseded by D-056; cat part superseded by D-052** |
| D-050 | 2026-11-29 | The screens follow the owner's reference picture: Home, Chat, Listening and Profile, with a bottom bar (Home, History, orb, Tools, Profile). Parts with no feature behind them (premium, notifications, help, attach, rate and redo an answer) say "Coming soon". "Your Day" opens the calendar app; nothing reads the calendar | Owner: "just make it exactly like the reference" |
| D-051 | 2026-11-29 | White translucent glass (black glass in dark mode) with a white, Siri-like voice orb. No purple anywhere. Filler is removed: premium, notifications, help, attach, rate and redo, emojis and marketing lines. Replaces those parts of D-050 | Owner: "cut the ai slop ... cut the purple color from everywhere" |
| D-052 | 2026-11-29 | The mascot is now the cat in the owner's reference picture, cut from it without redrawing, also used for the app icon. It is a still picture; words show the state. Replaces the pixel cat and its moving poses (D-044) | Owner: "make the mascot like the reference exactly like it" |
| D-053 | 2026-11-29 | Profile has an Appearance choice: Light (the starting one), Dark or System. Android applies it to the app alone | Owner: "build the light mode and update the app"; their phone is set to dark |
| D-054 | 2026-11-29 | Glass panes glow: light around them, a see-through sheen, a shine inside and a bright rim, over soft white and blue-grey shapes. Still no purple | Owner: "i want translucent glowy white with glassmorphism !!! not basic white" |
| D-055 | 2026-11-30 | In dark mode the white glow, rims, orb and cat outline are much softer. Light mode is unchanged | Owner: "in dark mode the white is glowing too much" |
| D-056 | 2026-12-01 | Project and documentation references are renamed from "ProjectX" and "P.A." to **Hayz** (`docs/README.md` source of truth, `CLAUDE.md`, docs and READMEs). Internal code identifiers (`com.projectx.pa`, `PaApp`, `PA_*` env prefix, `projectx.db`) stay unchanged until a dedicated code refactor | Owner: "update the source of truth on my github repo named as hayz it was earlier named projectx or p.a so rename all that to hayz" |
| D-057 | 2026-12-11 | The wake phrase is **"Hey Z"** instead of "huss-huss-huss". Everything else in D-040 stays: it is off until switched on, spotted on the phone with nothing recorded or sent before it, built only if the phone test goes well, and calls and messages still need the spoken yes (D-034). Listening and speaking also get stronger within D-033: the phone's own speech tools wait through short pauses, may switch between your five languages, keep half-heard words, and replies use the best installed voice | Owner: "change the wakeup phase to "hey z" no huss huss huss anymore and make its voice assistant so strong , to catch voice and to speak well as well" |
| D-058 | 2026-12-11 | Phone tests are skipped: the wake phrase is built without its phone test, and work is not held for a test on the owner's phone. Each change is still checked by the unit tests and the GitHub build. Changes the "built only if a test on the owner's phone goes well" part of D-040 and the phone test in D-045 | Owner: "ignore l the phone tests" |
| D-059 | 2026-12-11 | App look is **"Mist"**: a dark, smoky screen with a grey-green haze from the top and a thin beam of light, frosted panes, white pill buttons, a pale lime highlight, thin IBM Plex Sans titles and a metal-ring voice orb. Dark is now the starting appearance; Light, Dark and System stay in Profile (D-053). The logo and app icon become **"Wave Z"** (a Z whose middle stroke is a voice wave, with the wordmark "hayz"). The cat stays the mascot in the app and on notifications. Details in [branding/screen-designs/DESIGN-LOOK.md](../branding/screen-designs/DESIGN-LOOK.md). Replaces D-048, D-051, D-054 and D-055, the starting-appearance part of D-053 and the app-icon part of D-052 | Owner picked "Build Mist" with the Wave Z logo after sharing a reference design |
| D-060 | 2026-12-11 | New offline commands, handled on the phone and never sent: the torch, media volume, silent, vibrate and ring modes, the battery, the Wi-Fi and Bluetooth panels (Android lets only you switch those), and play, pause, next and previous for whatever is playing. Reminders can repeat every day, every weekday, or weekly on a named day. **Lists** ("add milk to my shopping list") are kept on the phone like notes, with a Lists screen. A **morning brief** ("good morning") gives the date, the weather, today's reminders, open list items and the newest note. The weather comes from Open-Meteo (free, no key): only the city name, then its position, is sent, and only while the AI switch is on (FR-14). Silent mode asks for Do Not Disturb access the first time on phones that need it | Owner picked these on 11 Dec 2026 from a ranked list of ideas: "Morning brief, Ask about a photo, Phone controls, Music controls, Repeating reminders, Lists, Read notifications aloud" |
| D-061 | 2026-12-11 | **Ask about a photo**: take or pick a photo (Tools, or "ask about a photo"), type a question, and the photo goes to the AI with that one message. It is made smaller on the phone (1280 pixels, under 900 KB), sent once, and never saved on the phone or the server; the chat keeps "Photo:" and the question. A camera photo is written to the app's cache only for that moment. The server accepts one JPEG, PNG or WebP photo of up to 1 MB with the newest message, so `/v1/chat` alone takes bodies up to 1.5 MB; every other address keeps 64 KB. The screen says the photo goes to Google, like chat | Same pick as D-060 |
| D-062 | 2026-12-11 | **Reading messages aloud** is phone only: switched on in Tools → Messages, after you allow Android's notification access for Hayz and pick the apps. Hayz keeps up to 30 waiting messages in memory only (never on disk), reads them out on "read my messages", then clears them. Nothing from a notification is ever sent to the AI or anywhere else. Replies use the existing text and WhatsApp commands, with their yes | Owner: "Phone only" (11 Dec 2026), when asked how private it should be |
| D-063 | 2026-12-11 | The logo and app icon become **"Ear wave"**: a glowing voice line that rises into the cat's two ears, with the wordmark "hayz". It replaces the Wave Z logo from D-059; the rest of the Mist look stays. The cat stays the mascot in the app and on notifications. Details in [branding/screen-designs/DESIGN-LOOK.md](../branding/screen-designs/DESIGN-LOOK.md) | Owner asked for a new icon, turned down a star as too like Gemini, and picked "Ear wave" |
| D-064 | 2026-12-11 | The bottom bar floats low on the screen, where the thumb rests, over the Home, History, Tools and Profile pages. A thumb can slide along it: a light pill follows the thumb and the page changes as it passes each tab, with a small tick; passing over the orb does nothing and tapping it still talks. Pages slide in from the side of their tab, and other screens fade. Taps on tabs work as before | Owner: "the navigation bar should be where the thumb sits ... i can slide my thumb through the nav bar and it will change the pages" |

## Direction (finalized by D-036 on 2026-11-28; see [05-ARCHITECTURE.md](05-ARCHITECTURE.md))

| ID | Direction | Source |
|----|-----------|--------|
| D-009 | Android app ↔ FastAPI backend ↔ provider layer ↔ AI providers; no permanent provider dependence | Brief §3 |
| D-010 | Kotlin, Jetpack Compose, Material 3; Python and FastAPI | Brief §3 |
| D-011 | SQLite on the backend, Room on Android | Brief §3 |
| D-012 | Git and GitHub; Android Studio and Claude Code | Brief §3 |

## Proposals (history; all decided on 2026-11-28)

| ID | Proposal | Why | Cost of saying yes |
|----|----------|-----|--------------------|
| P-01 | **Approved 2026-11-28, now D-019:** Phone owns conversations and memory; backend DB holds only pairing and usage limits. **Changes brief §4**, which the brief itself labels "proposed" | One copy of your data; less to leak | Losing the phone loses the data unless exported |
| P-02 | **Approved 2026-11-28, now D-027:** One paired device with a secret token; no accounts or passwords | You are the only user | Accounts must be built later for a public product |
| P-03 | **Approved 2026-11-28, now D-020:** Block 1 uses a fake provider; Gemini first; Claude adapter later and optional. **Narrows brief Block 3** | Free, repeatable tests; Claude API is paid | Claude not in v1 |
| P-04 | **Approved 2026-11-28, now D-023:** Ollama is out of v1 | 7.8 GB RAM | No offline AI chat |
| P-05 | **Approved 2026-11-28, now D-024:** Stored memory, notes and other private tool data never go to Gemini's free tier | Free content trains Google products and may be human-reviewed | AI chat cannot use what you asked it to remember |
| P-06 | **Approved 2026-11-28, now D-028:** Minimum Android version 14 | Only your phone can be tested | Older phones unsupported |
| P-07 | **Approved 2026-11-28, now D-025:** No wake word, screen reading or AccessibilityService in v1; no call or message without your yes (reworded 2026-11-28 to fit D-016) | Hard, sensitive or against §5 | You tap to start talking |
| P-08 | **Approved 2026-11-28, now D-021:** The CLAWD PDF is superseded; name stays "P.A." (prototype ProjectX) | Final name still open; "Clawd" risks confusion with Claude branding | Naming decided later |
| P-09 | **Rejected 2026-11-28** (replaced by D-014): English only in v1 | One language to test for commands and voice | No Hindi/Hinglish yet |
| P-10 | **Approved 2026-11-28, now D-022:** v1 scope as listed in [01-PRD.md](01-PRD.md) §5 | Useful and buildable | Later items wait |
| P-11 | **Approved 2026-11-28, now D-029:** Any change proposed by the AI needs your yes; deleting always needs confirmation | AI output cannot be fully trusted | One extra step |
| P-12 | **Approved 2026-11-28, now D-026:** Tool results are never sent back to the AI; at most 3 actions per request, no agent loop | Blocks most injection and privacy leaks | AI cannot summarise your calendar or notes in v1 |
| P-13 | **Approved 2026-11-28, now D-030:** Personality "Quiet Cat": calm, brief, dry wit; no cat puns | Matches the brand proposal | — |
| P-14 | **Approved 2026-11-28, now D-031:** History and memory stay on the phone until you delete them | Simple and predictable | You manage clean-up |
| P-15 | **Approved 2026-11-28, now D-032:** Backend uses Python's built-in `sqlite3`, no ORM | Three small tables; fewer packages | More hand-written SQL |
| P-16 | **Approved 2026-11-28, now D-033:** Push-to-talk using Android's built-in speech recognition and text-to-speech | Free, no extra model | Quality depends on your phone; audio may go to the speech service's servers |
| P-17 | **Approved 2026-11-28, now D-015:** Chat in all five languages; voice in each where your phone supports it; offline commands and screen text in English first, except the "remember" phrases, which work in all five | Offline phrases and translations are the most work per language | Other-language commands need the AI (online) until added |
| P-18 | **Approved 2026-11-28, now D-034:** Safeguards for spoken yes: read back the name and number ending (and the whole message); only a clear yes counts; silence or doubt cancels; listen only after the question ends, with the app open and phone unlocked; one yes, one action; buttons remain as an option; "delete all data" still needs a tap | A misheard word could call or text the wrong person | Slightly longer exchange |
