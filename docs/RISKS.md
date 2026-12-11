# Risks and verified facts

## Risks

| ID | Risk | Level | Handling |
|----|------|-------|----------|
| R-01 | Laptop below Android Studio's minimum CPU (i5-6300U); 7.8 GB RAM | High | Backend first needs only Python. Try Studio at the end of Block 1; real phone, no emulator; close Docker and Ollama |
| R-02 | About 10.5 GB free disk | High | Free space before Android setup. The owner decides what to remove |
| R-03 | Mascot originality. The brand README and a saved note record that the owner drew the reference (2026-11-28); no trademark or similarity search done | Medium for release | Keep the original drawing as evidence; search before any commercial release |
| R-04 | Backend first means no visible app for a while | Medium | Every task ends with something you can run and see |
| R-05 | Free tiers, limits and terms change | Medium | Provider layer; offline commands; re-check before Block 3 |
| R-06 | Python 3.14 is new; a package may not support it | Medium | Check in task B1-T01; fall back to an older Python if needed |
| R-07 | AI works only while the laptop backend runs and the phone can reach it | Accepted for v1 | USB `adb reverse`; hosting later |
| R-08 | Windows 10 no longer gets normal security updates | Medium | Check update status in the setup checklist |
| R-09 | The Desktop is one Git repository with unrelated staged files | Medium | Separate repository `Hayz` (local folder `projects/PROJECTX` or `projects/Hayz`) |
| R-10 | Android developer verification affects app installs from 2026-09-30 in some regions, wider in 2027. Effect on USB installs not confirmed | Low now | Check before installing; a free limited-distribution account is offered for students and hobbyists |
| R-11 | Android speech recognition may send audio to remote servers | Medium | Prefer on-device recognition if the phone has it; tell the user |
| R-12 | Android 14 denies exact-alarm access by default | Low | Ask for the access; otherwise use inexact reminders and say so |
| R-13 | The feature list comes from the brief, not from observed daily use | Low | Owner approved the list (D-022); adjust after real use |
| R-14 | Scope too large for one beginner | High | Must/Should/Later priorities; finish one block before the next |
| R-16 | Spoken yes can call or text the wrong person, or cost money | High | D-034 safeguards; threats T-20 to T-23; test with your own numbers |
| R-17 | WhatsApp without pressing Send has no supported route found, and its terms prohibit auto-messaging | High | Handled: one tap on Send (D-018) |
| R-18 | Wake phrase (D-040, now "Hey Z" by D-057): a short two-word phrase may wake by mistake on close sounds such as "hey see", "hazy" or "Hey Siri", and may be missed in noise; battery cost and screen-off behaviour are unknown | High | Test on the phone before building; off switch; any change of phrase needs the owner's yes |
| R-15 | Five languages multiply testing; voice support per language is unchecked; brand fonts may not cover Arabic or Devanagari | High | Depth levels in D-015; check the phone before promising voice; choose fallback fonts (Q-07) |

## Verified facts (checked 2026-11-28)

**Laptop:** i5-6300U (2 cores, 4 threads), 7.8 GB RAM (0.7 GB free when first checked), 128 GB SSD,
C: 10.5–10.8 GB free, Windows 10.

**Installed:** Git, Python 3.14 (`py -m pip` works), Node 24, Ollama with llama3.2, Docker, VS Code.
**Not found:** Android Studio, Android SDK, JDK, adb, GitHub CLI.

**Android Studio minimum** ([source](https://developer.android.com/studio/install)): 64-bit Windows 10;
8 GB RAM (16 GB with emulator); 8 GB free disk (16 GB with emulator); CPU newer than 2017, for
example 8th-generation i5; U-series not recommended.

**Exact alarms** ([source](https://developer.android.com/about/versions/14/changes/schedule-exact-alarms)):
`SCHEDULE_EXACT_ALARM` is denied by default for most newly installed apps; `USE_EXACT_ALARM` is for
calendar and alarm clock apps.

**Intents** ([source](https://developer.android.com/guide/components/intents-common)): alarms and timers
need the `SET_ALARM` permission and may skip the clock app's screen; `ACTION_DIAL` needs no permission
and the user taps Call.

**Background microphone** ([source](https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start)):
a microphone foreground service cannot normally be created while the app is in the background.

**Speech** ([source](https://developer.android.com/reference/android/speech/SpeechRecognizer)): audio is
likely streamed to servers; not for continuous recognition; on-device recognizer exists from API 31.

**Gemini** ([pricing](https://ai.google.dev/gemini-api/docs/pricing),
[terms](https://ai.google.dev/gemini-api/terms), effective 2026-03-23,
[regions](https://ai.google.dev/gemini-api/docs/available-regions)): free tier exists; free content is
used to improve Google products and may be human-reviewed; do not send sensitive or personal data;
18 or older; use only in listed regions. Free-tier rate limits for text models were not found on the
public page, so check them in AI Studio.

**WhatsApp** ([terms](https://www.whatsapp.com/legal/terms-of-service), effective 2021-01-04;
[click to chat](https://faq.whatsapp.com/5913398998672934)): the terms list "auto-messaging" among
impermissible communications; a click-to-chat link can prefill the message box. Whether one
user-approved automated send would breach the terms has not been determined.

**Developer verification** ([source](https://developer.android.com/developer-verification)): user
protections start 2026-09-30 for apps from participating stores in select regions, with a wider rollout
in 2027; a free limited-distribution account covers up to 20 devices. The page did not say exactly how
USB (`adb`) installs are affected.
