# 02 · Home & Free Talk

**Figma Section:** [`02 · Home`](https://www.figma.com/design/9ERB1VeMLPgQLUSyfQdsMG/ZunoAI-V2?node-id=2032-2367) (`2032:2367`)

---

## 1. Overview

Home is the learner's starting point every time they open Zuno. It centers on **Zuno Free Talk**—a calm, audio-only **Horizon** glow and hybrid text/multimodal coach in the learner's own language or target language—plus quick access to the sidebar menu, notifications, streaks, and recent sessions.

Unlike **AI Friends** (`Messages` — persona-driven companions like Sofía or Mateo for target-language social chat & video calls), **Topics** (`03 · Topics` — structured 5-lesson drills & evaluation), and **Roleplays** (`04 · Roleplays` — 90%+ in-character goal simulations), **Home Free Talk** is always **Zuno** (neutral, native-first, zero setup, no grading).

---

## 2. User Flow

```text
Home (1 · Active)
  ├── Hold or tap Horizon glow
  │     ├── Mic not allowed ─► Mic Permission Dialog (8) ─► Allow / Not now
  │     └── Mic allowed ─────► Connecting (6b) ─► Listening (6a) ─► Speaking (6 No Captions / 7 Captions)
  │                                                                  ├── Tap disabled Camera ─► Audio-only Hint (6c)
  │                                                                  ├── Tap word ─────────────► Tap Word Lookup (7a)
  │                                                                  └── End ──────────────────► Session Recap & Key Phrases (7b)
  ├── Tap "Type instead" ────► Empty & Starters (4a) ─► Bilingual Chat (4)
  │                              ├── Ask pronunciation ────► Pronunciation Card (4c)
  │                              └── Attach photo / PDF ───► Multimodal Q&A + Topic/Roleplay Bridge (4b)
  ├── Tap Menu (top-left) ───► Sidebar Drawer (5)
  │                              ├── Tap Bell ────────► Notifications (5a / 5b Empty)
  │                              ├── Practice / Social ► Topics, Roleplays, Vocab, Scheduled, Chats, Live Rooms, Community, Progress
  │                              ├── Recent sessions ──► Reopen past Free Talk / Roleplay / Topic
  │                              └── Upgrade / Settings / + New session
  ├── Tap Streak pill ───────► Progress
  └── Tap Language pill ─────► Learning Language settings
```

---

## 3. Screens & States

| Screen | Figma Node | What It Shows | Key Actions |
| :--- | :--- | :--- | :--- |
| **Home · 1 · Active** | `7365:20293` | Top bar (menu, streak pill, language/level pill), animated Horizon glow, native-first prompt (*"Hey Noah, ask or practice anything"*), *"Hold the glow to talk"*, *"Type instead"* | Hold or tap glow to talk, tap **Type instead**, open Menu, tap Streak or Language pill |
| **Home · 4 · Type Instead → Free Talk** | `2054:3142` | `Top Bar · Free Talk` (**Zuno** badge + *"Free Talk · Spanish B1"*), native question without feedback pill, bilingual Zuno reply (**Listen** & **0.75×**), learner Spanish practice turn with naturalness pill, composer (*"Ask anything, or practice in Spanish…"*) | Ask in native language, switch to Spanish, listen, replay slow, attach files, start voice call |
| **Home · 4a · Type Instead — Empty & Starters** | `11336:13672` | `Top Bar · Free Talk` (**Zuno**), centered Zuno mark, *"Ask anything, or practice Spanish"*, 5 utility starter chips (*How do I say…*, *Pronounce a word*, *Check my sentence*, *Snap a menu / photo*, *Just chat in Spanish*) | Tap any starter chip, type a question, attach photo/PDF, or tap mic |
| **Home · 4b · Multimodal — Photo & Escalate** | `11336:13760` | Uploaded Spanish menu photo (`Context Status: Read menu photo · 4 items found`), Zuno reply answering in English with quoted Spanish phrase, and **Start Café Roleplay** / **Turn into Topic** bridge chips | Attach photos/PDFs, listen/replay slow, escalate into a structured Topic or Roleplay |
| **Home · 4c · Pronunciation Coach (Text)** | `11336:13855` | Question (*"How do you pronounce ‘ferrocarril’?"*), mouth/tongue tip, `Pronunciation Card` (`fe · rro · ca · RRIL` syllables + **Listen** / **0.75×** / **Try saying it**), and **Save “ferrocarril”** bookmark chip | Hear natural or `0.75×` slow audio, practice aloud, save word to Vocabulary |
| **Home · 5 · Sidebar Drawer** | `3077:14390` | Profile card + notification bell; **Practice** (`Free Talk`, `Topics`, `Roleplays`, `Vocabulary`, `Scheduled`); **Live & social** (`Messages`, `Live rooms`, `Community & Partners`, `Progress`); **Recent sessions** (*Asking for the check · Free Talk · Now*); **Zuno Pro** banner; **Settings** & **+ New session** | Jump to any destination, resume a recent session, open notifications, start a new Free Talk |
| **Home · 5a · Notifications** | `7424:14044` | Filter pills (`All`, `Messages`, `Updates`, `Announcements`), grouped by **Today** and **Earlier** (Zuno 2.5 updates, peer messages, live room invites, Zuno 2.0 voice announcement, streak milestones) | Filter notifications, tap to jump to update/chat/room, open notification settings |
| **Home · 5b · Notifications — Empty** | `7424:14139` | Empty state explaining what will appear here | Tap **Notification settings** or switch filters |
| **Home · 6b · Connecting** | `11015:14576` | Full-screen Horizon glow with *"Connecting…"* while starting a live voice call | Wait briefly or end call |
| **Home · 6a · Listening** | `11015:14525` | Full-screen glow in **No captions** mode showing *"Listening…"* | Speak naturally |
| **Home · 6 · Speaking (No captions)** | `7383:13309` | Full-screen glow showing *"Speak anytime to interrupt"* | Interrupt by speaking, toggle captions on, mute, or end call |
| **Home · 6c · Tap Video → Audio-only Hint** | `11068:13511` | Disabled camera icon in call controls; tapping it shows hint pill *"Audio-only on Home · Video in Messages & Lessons"* | Continue audio call or switch to Chats / Lessons for video |
| **Home · 7 · Speaking (Captions)** | `2738:13222` | `Top Bar · Free Talk Call` (**Zuno** badge + *"Free Talk · 00:42"*), spoken bubbles (`Zuno · Free Talk`) with **Translate** & **0.75×**, *"Zuno speaking · Speak to interrupt"* pill, and audio-only call controls (**Mic**, **Video off**, **End**, **Speaker**, **Captions**) | Read captions, translate/replay turns, tap words, mute, toggle speaker/captions, **End** |
| **Home · 7a · Tap Word Lookup** | `11336:13969` | Captions view with open `Word Lookup Popover` (`cuenta · n. (f.)`, Saved toggle, **Listen**, **0.75×**, **More examples**) during an active voice call (if the learner wants to type instead, they tap **End** and continue in text chat) | Look up & bookmark words mid-call, hear slow/normal audio, or **End** to continue in text mode |
| **Home · 7b · End Call → Session Recap** | `11336:14082` | Returned Free Talk transcript with compact `Voice call · 02:18 · Ended` card (**Recap**), `Key Phrases Card` with 1-tap **Save** / **Save all**, and **Turn into Topic** / **Practice in Roleplay** chips (no grading) | Save phrases to Vocabulary, continue by text, or escalate into Topic / Roleplay |
| **Home · 8 · Mic Blocked → Dialog** | `2044:2943` | Modal prompt: *"Allow microphone access?"* explaining Zuno needs the mic to hear and correct pronunciation | **Allow** or **Not now** |

---

## 4. How It Works

- **Zuno Brand Identity (No AI Friend Personas on Home):**
  - Free Talk always presents **Zuno** (using `Logo/Mark` in the Top Bar and `Zuno` / `Zuno · Free Talk` sender labels)—never Sofía, Mateo, or other social AI Friend personas from `Messages`.
  - Free Talk threads live in Home History and Sidebar `Recent sessions`, keeping `Messages` (`All | AI Friends | People`) focused strictly on AI Friend and peer conversations.
- **Audio-only on Home (`6c`):** Live voice calls launched directly from Home are strictly **audio-only**—video/camera is disabled. Tapping the disabled camera button surfaces the hint *"Audio-only on Home · Video in Messages & Lessons"*.
  - With **Captions Off (`6`, `6a`, `6b`)**, the screen displays the animated Horizon glow (*Connecting…*, *Listening…*, *Speak anytime to interrupt*).
  - With **Captions On (`7`, `7a`)**, the call header displays the **Zuno** badge alongside live conversation captions and tap-to-lookup word popovers. Free Talk voice calls have no mid-call write mode; learners who prefer typing tap **End** to return to the Free Talk text chat (`4` / `7b`).
- **Hold-to-talk & Tap-to-talk:**
  - Holding the Horizon glow captures speech immediately and lets the learner slide up to cancel before releasing.
  - A quick tap opens a live two-way Free Talk voice call (`6b` → `6a` → `6` / `7`).
- **Bilingual, non-judgmental coaching (`4`, `4a`–`4c`):**
  - Starts in the learner's own language (unless **Teach in target language** is enabled) so beginners and intermediate learners can ask *"How do I say…?"* or *"How do you pronounce…?"* comfortably.
  - Switches smoothly into the target language whenever the learner speaks or writes in it.
  - Only shows grammar/phrasing feedback pills (`4`) when the learner actually writes or attempts the target language—never nitpicking questions asked in their native language.
- **Multimodal Q&A & Smart Hub Escalation (`4b`, `7b`):**
  - Learners can snap or attach real-world photos (menus, signs, screenshots) or PDFs to ask questions and learn contextual vocabulary.
  - When a learner explores a situation (e.g., ordering food from a menu), Zuno can offer 1-tap **Turn into Topic** or **Start Roleplay** chips to transition directly into structured practice.
- **Lightweight Post-Call Recap (`7b`) — No Evaluation Screen:**
  - Ending a voice call with ≥ 1 turn saves the transcript and surfaces a compact `Voice call · Ended` summary plus a **Key phrases** card with 1-tap **Save to Vocabulary** (never a Topic-style evaluation/mastery score). If 0 turns were spoken, the app returns straight to Home.
- **Live badges in Sidebar:** The drawer displays real-time counts at a glance (e.g., `14 due` on Vocabulary, next time on Scheduled, `2 unread` on Chats, `2 active` on Live rooms, `12 online` on Community, `#5` on Progress, and an unread dot on the Notifications bell).

---

## 5. Edge Cases & Empty / Error States

- **Microphone denied (`Home · 8`):** Tapping or holding the glow without mic permission opens the friendly permission dialog; choosing **Not now** keeps the user on Home where **Type instead** (`4a`) still works.
- **Slide-up cancel:** Dragging upward while holding the glow switches the prompt to *"Release to cancel"* and discards the recording on release.
- **Zero-turn call exit:** Ending a Free Talk voice call before any speech is exchanged returns directly to `Home · 1` without creating an empty thread.
- **No notifications (`Home · 5b`):** Displays a clean caught-up message with a **Notification settings** shortcut.
- **Ongoing call system notification:** During an active call, ongoing call controls (`Mute`, `Speaker`, `End`) live exclusively in the device's system notification drawer and lock screen—not as an in-app widget on Home or other pages. Tapping the top-left Back arrow during a Home voice call ends the call.
