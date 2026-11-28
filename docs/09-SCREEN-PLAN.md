# 09 — Screen plan

**Status:** Proposed, waiting for the owner's yes. Nothing here is built yet. · **Date:** 2026-11-29

## 1. What this stage gives you
You can chat with the **practice AI** (the pretend one on your computer) from your phone. The cat
shows what is going on, your chats are still there after a restart, you can delete them, and the app
says clearly when it cannot reach the computer.

**Not in this stage:** the real AI, voice, doing things on the phone (timers, calls and so on), notes,
reminders and the memory screen. They come in later stages.

## 2. How the screens connect

```
Open the app
     |
   HOME ── type a message ──────────▶ CHAT
     |
     ├── History button ───▶ HISTORY ── tap a chat ──▶ CHAT
     ├── Settings button ──▶ SETTINGS ── Pair ───────▶ PAIR
     └── Not paired yet ───▶ PAIR ── success ────────▶ back where you were
```

The back button always returns to the screen you came from. There is no bar of tabs along the bottom.

## 3. What each screen shows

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
- The corner label says **Online**, **Offline**, **Not paired** or **AI off**.
- Not paired yet: a **Pair with your computer** button replaces the message box.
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
| Computer cannot be reached | "Can't reach your computer." **Retry** |
| AI down, or no answer after 30 seconds | "The AI isn't answering." **Retry** |
| Free limit used up | "Free limit reached. Try later." |
| AI refuses the message | "I can't help with that one." |
| Too many messages | "Too many messages. Try again in … " |
| Phone no longer paired | "This phone is no longer paired." **Pair again** |
| Anything else | "Something went wrong." **Retry** |

### Pair
- Short steps: run the pairing command on your computer, then type the code it shows (8 letters and
  numbers). The app adds the dash.
- Wrong or old code: it asks you to make a new one. Computer not reachable: it says so.
- Success: the excited cat and "Paired".
- Pairing this phone signs out any phone paired before.
- The secret key the computer gives back is stored locked (encrypted) on the phone and is never shown.

### History
- A list of past chats: the first line of each and its date. Tap one to read or continue it.
- Delete one chat, or **Delete all**. Both ask first.
- Empty: the cat and "No chats yet".

### Settings
| Item | What it does |
|------|--------------|
| Computer | Shows paired or not. **Check connection** (takes over from today's Say hello button), **Pair**, **Unpair** |
| AI on/off | Off means the app sends nothing at all over the network, and the cat sleeps |
| Privacy note | Plain words: in this stage messages go only to your own computer; your computer keeps no message text |
| Delete all data | Needs a tap to confirm. Removes chats and settings and unpairs the phone |

While AI is off, Check connection and Pair are dimmed. If you unpair (or delete all data) while the
computer cannot be reached or AI is off, the phone only forgets its key, and the app tells you to
also sign the phone out on the computer. Voice settings appear when voice is built.

### The cat
All ten poses are put into the app. In this stage six of them have a moment to appear:

| Pose | When | Words under it |
|------|------|----------------|
| Idle | Waiting | "Ready" |
| Thinking | Waiting for a reply | "Thinking…" |
| Error | Something failed | What failed |
| Offline | Computer cannot be reached | "I'm offline" |
| Sleeping | AI off, or untouched for 2 minutes | "Sleeping" |
| Excited | The first time you pair | "Paired" |

If two fit at once, the first of these wins: sleeping because AI is off, thinking, excited, error,
offline, sleeping because untouched (a touch wakes it), idle. Listening and Speaking arrive with
voice. Working and Success arrive when the app can do things. The cat is never redrawn, and every
pose has words so the picture is never the only clue.

## 4. Ways to order the work

| Way | Good | Bad |
|-----|------|-----|
| **A. Get chat working early (recommended)** | Each step shows something new on the phone; problems surface early | Chats are not saved until a step later |
| B. Follow the [roadmap](07-ROADMAP.md) order exactly | No change to approved documents | It lists chat before pairing, but the computer refuses chat from an unpaired phone |
| C. Draw every screen first, connect later | Looks finished quickly | Looks finished when nothing works |

## 5. Build order (way A)

Each step is its own pull request that you try on your phone and merge before the next one starts.

| Step | We build | You check on the phone |
|------|----------|------------------------|
| 1 | Home, Chat, History and Settings as simple screens; the connection label; Check connection | Move between screens and back; Online and Offline still work |
| 2 | The cat and its poses | The cat appears, with words, and stays still if phone animations are off |
| 3 | Pair screen and Unpair | Pair with a real code; try a wrong one; unpair |
| 4 | Chat with the practice AI, errors and suggestion cards | Send messages; stop the computer program and see Retry |
| 5 | Saving chats on the phone; New chat | Close and reopen the app; chats are still there |
| 6 | History | Open, delete one, delete all |
| 7 | AI on/off, privacy note, Delete all data | Each one does what it says |
| 8 | Dimmed mic button; Urdu, Arabic and Hindi text; large text and screen reader check | Right-to-left messages read correctly |

**The stage is done when** you chat with the practice AI on your phone, chats survive a restart,
delete works, and being offline is shown clearly.

**While testing**, the app reaches your computer only when the computer is on, its program is running,
and the phone is linked by cable or Wireless debugging
([how](../android/README.md)). Using it away from the computer is a later decision.

## 6. Choices I made (say if you disagree)
- Screen words are in English for now. Messages can be in any of your five languages.
- Home has no shortcut tiles (timer, call, message, notes) and no list of reminders yet, although the
  preview shows tiles. They appear when they work.
- The connection is checked when you open or return to the app and after a failed message, not
  constantly.
- The phone stops waiting for a reply after 30 seconds, as the requirements say. The computer can
  currently keep trying for up to a minute, so the phone sets its own limit.
- If you leave Chat while it is thinking, the reply is still there when you come back.

## 7. Questions only you can answer

| # | Question | My suggestion |
|---|----------|---------------|
| 1 | Is the build order above all right? It puts pairing before chat, and saving chats after it, which differs from the approved roadmap | Yes. I then record the change in the decision log |
| 2 | Which letters (fonts)? The app and the preview use Space Grotesk and IBM Plex; two other sets are in the [brand guide](../branding/guidelines/brand-guidelines.html) | Keep the current ones. Check Urdu, Arabic and Hindi on your phone in step 8 |
| 3 | Light mode now or later? Version 1 requires it before release | Later, so this stage stays dark only |
| 4 | Should the cat move? | Yes, using the movements already in the brand files, and still when your phone's animations are off |

## 8. Notes for whoever builds it
- Open a fresh connection for every request, as the health check does: a reused one can look alive
  after the link to the computer is gone.
- Send only what the computer accepts: at most the newest 20 messages and 12,000 characters, body
  under 64 KB, last message from the user, phone time with its offset, a new request id each time.
  Count characters, not UTF-16 units. Never send an empty or failed message as history.
- Add storage for chats (Room) and settings (DataStore) only in the steps that need them. Backup stays
  off. All screen words go in string resources and layouts use start/end.
- Never log message text, the pairing code or the token.
- Plain-`http` stays limited to `127.0.0.1` in test builds.
