# 04 — Android Capability and Permission Matrix

**Status:** Approved 2026-11-28 · Target: Android 14+ (D-004, D-028)

Sources for the key limits are in [RISKS.md](RISKS.md). Rows marked † come from general platform
knowledge and must be confirmed in official documentation in the task that builds them.

## 1. Words
- **Normal permission:** granted at install. **Runtime permission:** Android asks you.
- **Special access:** you switch it on in system settings.
- **Intent:** asking another app to do something.

## 2. Matrix
| Capability | How | Permission or declaration | Asked when | If refused | v1 |
|------------|-----|---------------------------|-----------|------------|----|
| Talk to backend | HTTPS (debug: local) | `INTERNET` (normal) † | Install | — | Must |
| Voice input | `SpeechRecognizer` | `RECORD_AUDIO` (runtime); `<queries>` for `RecognitionService` | First mic tap | Typing only | Must |
| Wake phrase (D-040, "Hey Z" D-057) | Foreground service of type microphone with a visible notification and Stop button; sherpa-onnx keyword spotter on the phone. The assistant choice (`VoiceInteractionService`) is not built yet | `RECORD_AUDIO` (runtime), `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MICROPHONE`, `POST_NOTIFICATIONS`, `USE_FULL_SCREEN_INTENT` (to open Hayz when heard) | When you switch hands-free on | Tap to talk | Should |
| Spoken replies | `TextToSpeech` | `<queries>` for the speech engine † | — | Text only | Must |
| Open apps | Launcher intent | `<queries>` for launcher activities † | — | — | Must |
| Alarm, timer | `ACTION_SET_ALARM`, `ACTION_SET_TIMER` | `SET_ALARM` (normal) | Install | — | Must |
| Reminder alert | Notification | `POST_NOTIFICATIONS` (runtime) † | First reminder | Warn: no alerts | Must |
| On-time reminders | `AlarmManager` | `SCHEDULE_EXACT_ALARM` (special access, off by default) | First reminder | Inexact timing, with a notice | Must |
| Reminders after restart | Reschedule on boot | `RECEIVE_BOOT_COMPLETED` (normal) † | Install | — | Must |
| Calendar draft | `ACTION_INSERT` | None | — | — | Should |
| Navigation | `ACTION_VIEW` map link | None | — | — | Should |
| Find a contact | Contacts provider, on the phone only | `READ_CONTACTS` (runtime) † | First call or message by name | Say the number, or use the contacts app | Must |
| Phone call | `ACTION_CALL` | `CALL_PHONE` (runtime) | First call | Open dialer (`ACTION_DIAL`); you tap Call | Must |
| Send SMS | `SmsManager` † | `SEND_SMS` (runtime) † | First SMS | Open messaging app; you tap Send | Must |
| WhatsApp message | Click-to-chat link with prefilled text | None † | — | Say WhatsApp is unavailable | Must (D-018) |
| Email draft | `ACTION_SENDTO` | None | — | — | Later |
| Read calendar | Calendar provider | `READ_CALENDAR` † | — | — | Later |

**Never in v1:** `READ_SMS`, call logs, AccessibilityService, screen capture, draw-over-apps,
background microphone (except to spot the wake phrase, D-040), location, all-files access. SMS permissions are tightly restricted on Google
Play †, so revisit D-016 before any public release.

## 3. Confirmation rules (D-029, D-034)
**Consequential** means: sends or shares data outside the phone, deletes or overwrites, costs money,
is hard to undo, or is a change proposed by the AI.

| Level | Rule | Examples |
|-------|------|----------|
| 0 Run | No change to data | Time, show notes, open app, open Maps |
| 1 Run with Undo | Your own direct offline command, easy to undo | Note, reminder, memory |
| 1 Run, shown | Direct command handed to the clock app | Alarm, timer |
| 2 Confirm | AI-proposed change | AI creates alarm, timer, note, reminder |
| 2 Confirm | Any deletion | Delete note, memory, history, all data |
| 2 Spoken yes | Contacting another person (D-016) | Phone call, SMS |
| 3 Hand over | Another app makes you press the final button | WhatsApp (D-018), save event |
| 4 Refuse | Out of scope or unsafe | Pay, install apps, change security settings |

A confirmation shows and, for voice, speaks the exact action and values. It expires if the app
restarts, and one yes or tap approves one action. Spoken confirmation rules are in D-034; if speech is
unavailable, buttons are used. "Delete all data" always needs a tap.

## 4. Platform limits that shape the product
1. A microphone service normally cannot be started from the background, so voice starts from the
   visible app. The app chosen as the phone's assistant is an exception, used only for the wake phrase
   (D-040).
2. The speech recognizer is not meant for continuous listening.
3. Exact alarms are off by default.
4. Plain `http` is blocked by default †. A debug-only rule allows the local backend; release builds use
   HTTPS only.
5. Phone makers may stop background apps to save battery †. Test reminders on your phone.
6. Check developer verification rules before installing outside USB debugging (R-10).

## 5. Test for each row
Grant, refuse, and revoke in settings; the app must explain and keep working each time.
