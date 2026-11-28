# 09 — Screen plan

**Status:** Proposed, waiting for the owner's yes. Nothing here is built yet. · **Date:** 2026-11-29

## 1. The goal and this stage
**Where this is heading:** you say a wake phrase and P.A. listens and answers, much like "Ok Google".
Setup happens once and you do not see it in daily use.

**What this stage gives you:** you can chat with the **practice AI** (a pretend one) from your phone.
The cat shows what is going on, chats are still there after a restart, you can delete them, and the
app says clearly when it cannot be reached.

**Not in this stage:** the real AI, voice and hands-free, doing things on the phone (timers, calls and
so on), notes, reminders and the memory screen. They come later.

**Where the server runs** (your choice, 2026-11-29): the **server** is the program that passes your
messages to the AI. It runs on your computer for now and moves online before release.

## 2. Hands-free, like "Ok Google"

### How it would feel
```
You are anywhere on the phone and say "huss-huss-huss"
   └─▶ a small panel slides up, the cat is listening
        └─▶ it shows what it heard, answers or asks for your yes, then closes
```

### Your wake phrase: "huss-huss-huss" (your choice)
It has not been tried in any listening software yet. Published
[advice on wake phrases](https://picovoice.ai/docs/tips/choosing-a-wake-word/) says to use at least
six speech sounds, with plenty of variety. Applying that, this is my judgement:

| Point | What it means for you |
|-------|-----------------------|
| Long enough | Saying it three times gives it enough sounds. That helps |
| Little variety | It is only three sounds repeated, so it is easier to confuse with other things |
| Soft, hissy sounds | The "h" and "s" are close to breathing, whispering, a fan or running water. It may be missed in noise or from across the room |
| Wakes by mistake | Talk that sounds close, such as "hush" or the name "Hussain", might set it off |
| Counting to three | Said very fast or slowly, it may be missed. It might also wake after only two |
| Spelling | "Huss" is not an English dictionary word, so the software may need several spellings tried |

**How we find out:** in the phone test, say it 20 times in a quiet room and 20 times with a TV on,
then leave it listening for a normal day. My suggested pass mark: it hears at least 18 of the 20
quiet tries and wakes by mistake no more than once that day. If it fails, the first thing to try is a
different sound in front, such as "Hey huss-huss". You decide.

### What Android allows (checked 2026-11-29, not yet tried on your phone)
| What you want | Possible? | In plain words |
|---------------|-----------|----------------|
| P.A. replaces Google as the phone's assistant | Yes | You choose it once in the phone's Settings. An app cannot ask with a pop-up. Only one assistant can be chosen at a time |
| It hears you while you use other apps | Yes, as the chosen assistant | Ordinary apps cannot start using the microphone from the background. The assistant app can |
| Saying "Ok Google" | No | That is Google's phrase. P.A. needs its own |
| Listening that uses as little battery as Google's | No | The low-power listening feature is reserved for built-in system apps. P.A. would use the main processor. The battery cost is unknown until tested |
| Free software that spots the phrase | Likely | [sherpa-onnx](https://k2-fsa.github.io/sherpa/onnx/kws/index.html) accepts your own phrase without training and its code is free to use; the licence of the speech model file it needs is still to be checked. The ready-made phrase models of [openWakeWord](https://github.com/dscripka/openWakeWord) are for non-commercial use only |
| Working with the screen off, after a restart, and with OnePlus battery saving | Not known | Needs a test on your phone |

Expect Android's green microphone dot while it listens, and expect it not to hear you during calls.
Both need the same test. Sources:
[background microphone rules](https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start),
[assistant role](https://android.googlesource.com/platform/packages/modules/Permission/+/refs/heads/main/PermissionController/res/xml/roles.xml),
[low-power listening code](https://android.googlesource.com/platform/frameworks/base/+/master/core/java/android/service/voice/VoiceInteractionService.java).

### Safety rules I propose
- Off until you switch it on, with an off switch that is easy to find.
- The phrase is spotted on the phone. Nothing is recorded or sent before it is heard.
- Calls and messages still need an unlocked phone and your spoken yes.
- No screen reading. Tap-to-talk keeps working.

### This changes rules you approved earlier
Version 1 currently says **no wake word**, **tap to talk only**, microphone **only while you are
talking**, and **no background microphone** (see the [decision log](DECISIONS.md) and the
[requirements](01-PRD.md) and [permission](04-ANDROID-PERMISSIONS.md) documents). Nothing changes
until you say yes. Then I add a new decision and update those documents.

### When
1. Finish the screens (this stage).
2. A short throwaway test on your phone: does it hear the phrase (also with the screen off), how
   often does it wake by mistake, and what does a day cost in battery? You decide whether to carry on.
3. Tap-to-talk and spoken replies (the voice stage).
4. Hands-free: wake phrase, assistant choice and the slide-up panel.

Until the server is online, AI answers still need your computer.

## 3. One-time setup and the server

### Setup
- The first time the app opens, **Setup** connects it to your server: run one command on the computer
  and type the code it shows (8 letters and numbers; the app adds the dash). This is what the other
  documents call **pairing**: telling your server which phone is yours.
- After that, no daily screen mentions it. It returns only if the connection key stops working.
- You can **Skip for now**; Home then shows **Finish setup**.
- A wrong or old code asks you to make a new one. A server that cannot be reached is reported.
  Success shows the excited cat and "All set".
- Setting up this phone signs out any phone set up before.
- The secret key is stored locked (encrypted) on the phone and is never shown.
- When hands-free is built, Setup also asks for the microphone, helps you choose P.A. as your
  assistant and, if the test shows it is needed, relaxes battery saving for it.

### Moving online later
- The app keeps the server's address in **one setting** (Settings, Connection, Advanced). Moving
  online means changing that, not rebuilding the screens.
- Any address other than the local testing one must be secure (`https`).
- Changing the address disconnects and asks for Setup again, so your key is never sent elsewhere.
- Typing a code is the sign-in for now. How the phone signs in once the server is online is decided
  then. Until then the approved rule stays: one phone with a secret key.
- Before release we still choose where to host it, run a security check, and ask for your yes if it
  costs money (the plan so far is to spend nothing).

## 4. How the screens connect

```
First time only:  SETUP ──▶ HOME

HOME ── type a message ──▶ CHAT
  ├── History button ───▶ HISTORY ── tap a chat ──▶ CHAT
  └── Settings button ──▶ SETTINGS ── Set up again ──▶ SETUP
```

The back button always returns to the screen you came from. There is no bar of tabs along the bottom.

## 5. What each screen shows

The look is **Signal** ([design note](../branding/screen-designs/DESIGN-LOOK.md),
[preview](../branding/screen-designs/premium-look-preview.html)): deep dark background, electric blue
and cyan glow, glass-like cards, the black cat in a light halo. The sketches below show layout only.

### Home
```
 P.A.                 ● ONLINE
        ( cat in halo )
      "Hello. What's up?"
 [History]            [Settings]
 [ Message P.A.        ➤ ]  (mic)
```
- The corner label says **Online**, **Offline**, **Setup needed** or **AI off**.
- Setup not done: a **Finish setup** button replaces the message box.
- The mic button is dimmed and says voice comes later.
- Sending from Home opens Chat and continues your latest chat.

### Chat
```
 ←  Chat   PRACTICE AI    [New chat]
 ( small cat )  Thinking…
                 [ your message ]
 [ reply ]
 [ Suggestion: 5-minute timer
   Phone actions come later ]
 [ Message P.A.               ➤ ]
```
- Your messages on the right in blue, replies on the left in glass cards.
- While waiting, the cat thinks and you cannot send a second message.
- A suggested action shows its details only. There is **no Yes button**, because the app cannot do it
  yet and must never look as if it did.
- A message can be up to 4,000 characters. A counter appears near the limit.

If something goes wrong, your message stays on screen with one of these:

| Problem | What you see |
|---------|--------------|
| Server cannot be reached | "Can't reach P.A.'s server." **Retry** |
| AI down, or no answer after 30 seconds | "The AI isn't answering." **Retry** |
| Free limit used up | "Free limit reached. Try later." |
| AI refuses the message | "I can't help with that one." |
| Too many messages | "Too many messages. Try again in … " |
| Connection key no longer works | "P.A. needs to be set up again." **Set up** |
| Anything else | "Something went wrong." **Retry** |

### History
- A list of past chats: the first line of each and its date. Tap one to read or continue it.
- Delete one chat, or **Delete all**. Both ask first.
- Empty: the cat and "No chats yet".

### Settings
| Item | What it does |
|------|--------------|
| Connection | Shows connected or not. **Check connection** (takes over from today's Say hello button), **Set up again**, **Disconnect**, and **Advanced** with the server address |
| AI on/off | Off means the app sends nothing at all over the network, and the cat sleeps |
| Privacy note | Plain words: in this stage messages go only to your own computer, and the server keeps no message text |
| Delete all data | Needs a tap to confirm. Removes chats and settings and disconnects |

While AI is off, Check connection and Set up are dimmed. If you disconnect (or delete all data) while
the server cannot be reached or AI is off, the phone only forgets its key, and the app tells you to
also sign the phone out on the server. Voice and hands-free settings appear when they are built.

### The cat
All ten poses are put into the app. In this stage six of them have a moment to appear:

| Pose | When | Words under it |
|------|------|----------------|
| Idle | Waiting | "Ready" |
| Thinking | Waiting for a reply | "Thinking…" |
| Error | Something failed | What failed |
| Offline | Server cannot be reached | "I'm offline" |
| Sleeping | AI off, or untouched for 2 minutes | "Sleeping" |
| Excited | The first time setup succeeds | "All set" |

If two fit at once, the first of these wins: sleeping because AI is off, thinking, excited, error,
offline, sleeping because untouched (a touch wakes it), idle. Listening and Speaking arrive with
voice. Working and Success arrive when the app can do things. The cat is never redrawn, and every
pose has words so the picture is never the only clue.

## 6. Ways to order the work

| Way | Good | Bad |
|-----|------|-----|
| **A. Get chat working early (recommended)** | Each step shows something new on the phone; problems surface early | Chats are not saved until a step later |
| B. Follow the [roadmap](07-ROADMAP.md) order exactly | No change to approved documents | It lists chat before pairing, but the server refuses chat from a phone that is not set up |
| C. Draw every screen first, connect later | Looks finished quickly | Looks finished when nothing works |

## 7. Build order (way A)

Each step is its own pull request that you try on your phone and merge before the next one starts.

| Step | We build | You check on the phone |
|------|----------|------------------------|
| 1 | Home, Chat, History and Settings as simple screens; the connection label; Check connection | Move between screens and back; Online and Offline still work |
| 2 | The cat and its poses | The cat appears, with words, and stays still if phone animations are off |
| 3 | Setup, Disconnect and the server address setting | Set up with a real code; try a wrong one; disconnect |
| 4 | Chat with the practice AI, errors and suggestion cards | Send messages; stop the server and see Retry |
| 5 | Saving chats on the phone; New chat | Close and reopen the app; chats are still there |
| 6 | History | Open, delete one, delete all |
| 7 | AI on/off, privacy note, Delete all data | Each one does what it says |
| 8 | Dimmed mic button; Urdu, Arabic and Hindi text; large text and screen reader check | Right-to-left messages read correctly |

**The stage is done when** you chat with the practice AI on your phone, chats survive a restart,
delete works, and being offline is shown clearly.

**While testing**, the app reaches the server only when your computer is on, the server is running,
and the phone is linked by cable or Wireless debugging ([how](../android/README.md)).

## 8. Choices I made (say if you disagree)
- Screen words are in English for now. Messages can be in any of your five languages.
- Home has no shortcut tiles (timer, call, message, notes) and no list of reminders yet, although the
  preview shows tiles. They appear when they work.
- The connection is checked when you open or return to the app and after a failed message, not
  constantly.
- The phone stops waiting for a reply after 30 seconds, as the requirements say. The server can
  currently keep trying for up to a minute, so the phone sets its own limit.
- If you leave Chat while it is thinking, the reply is still there when you come back.

## 9. Questions only you can answer

| # | Question | My suggestion |
|---|----------|---------------|
| 1 | May version 1 listen for a wake phrase? This changes your earlier "no wake word" rule | Yes, if the test on your phone goes well, and with an off switch |
| 2 | Is the build order above all right? It puts setup before chat, and saving chats after it, which differs from the approved roadmap | Yes. I then record this, and the server choice, in the decision log |
| 3 | Which letters (fonts)? The app and the preview use Space Grotesk and IBM Plex; two other sets are in the [brand guide](../branding/guidelines/brand-guidelines.html) | Keep the current ones. Check Urdu, Arabic and Hindi on your phone in step 8 |
| 4 | Light mode now or later? Version 1 requires it before release | Later, so this stage stays dark only |
| 5 | Should the cat move? | Yes, using the movements already in the brand files, and still when your phone's animations are off |

## 10. Notes for whoever builds it
- Open a fresh connection for every request, as the health check does: a reused one can look alive
  after the link to the server is gone.
- Send only what the server accepts: at most the newest 20 messages and 12,000 characters, body
  under 64 KB, last message from the user, phone time with its offset, a new request id each time.
  Count characters, not UTF-16 units. Never send an empty or failed message as history.
- Keep the server address in one place. Plain `http` stays limited to `127.0.0.1` in test builds.
  Drop the token when the address changes.
- Add storage for chats (Room) and settings (DataStore) only in the steps that need them. Backup stays
  off. All screen words go in string resources and layouts use start/end.
- Never log message text, the pairing code or the token.
- Hands-free, later and only after approval: a `VoiceInteractionService` the owner selects in system
  settings. Request none of the extra permissions the assistant role can unlock (SMS or call-log
  reading, drawing over apps) beyond what an approved feature needs, and use no screen content.
