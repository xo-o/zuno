# 05 · Messages (AI Friends & People)

**Figma Sections:** [`05 · Messages`](https://www.figma.com/design/9ERB1VeMLPgQLUSyfQdsMG/ZunoAI-V2?node-id=2837-24615) (`2837:24615`) · [`AI Friend Chat` Page](https://www.figma.com/design/9ERB1VeMLPgQLUSyfQdsMG/ZunoAI-V2?node-id=11088-13921) (`00` `11088:13921`, `01` `11203:3051`, `02` `11203:3521`, `03` `11203:4051`, `04` `11203:4325`)

---

## 1. Overview

Chats is the unified messaging and calling hub for both **AI Friends** (6 distinct AI personalities for target-language-first social chat and video calls) and **People** (saved language partners and learners currently **Open to speak**). Learners can text, send voice notes (tapping the right-side **Voice waves** button when the composer is empty to start recording; typing text or attaching files switches that slot exclusively to **Send** so both never appear together), make video/voice calls, toggle captions during live calls, manage partners, and handle call invites cleanly whether in or out of the app. (Open-ended, native-first **Free Talk** with Zuno lives on **Home** rather than in `Messages`.)

---

## 2. User Flow

```text
Chats Hub
  ├── Conversations tab (1) ──► Unified list (Pinned + Recent AI & Peer threads)
  ├── AI Friends tab (2) ─────► Tap personality ─► AI Friend Profile Sheet (10) ─► Active Chat (12)
  │                                                                                  └── Call ─► Video Call (13 Captions / 14 Avatar Only)
  ├── People tab (3) ─────────► Saved Partners + "Open to speak" learners
  │                               └── Tap person ─► Member Profile Sheet (11) ─► Member Chat (15)
  │                                                                                ├── Overflow / Add Partner (16)
  │                                                                                └── Call Invite ─► Waiting (18) ─► 1:1 Call (19 / 20)
  │                                                                                                     └── Missed / Notification (17)
  ├── Search (4 / 5) ─────────► Filter across Conversations, AI Friends & People
  └── Tap "+" ────────────────► New Chat Sheet (9) — Quick-start AI Friends or People
```

---

## 3. Screens & States

| Screen | Figma Node | What It Shows | Key Actions |
| :--- | :--- | :--- | :--- |
| **1 · Conversations** | `2842:14971` | Unified inbox grouped into **Pinned** and **Recent** across AI Friends and People | Open chat, search, tap `+` |
| **2 · AI Friends** | `2842:15221` | 6 AI personalities (*Sofía · Warm*, *Mateo · Energetic*, *Valeria · Patient*, *Claire · Crisp*, *Lucas · Thoughtful*, *Ethan · Relaxed*), each with a single **Chat** action | Instant chat open (0 ms lazy draft) or view profile (calling is triggered from the individual chat's top-right call icon) |
| **3 · People** | `2875:16785` | **Partners** (saved) at top, followed by learners currently **Open to speak**, each with a single **Chat** action | Open chat or view profile (calling is triggered from the individual chat's top-right call icon) |
| **4 / 5 · Search** | `2875:17055` / `2876:16618` | Live search across Conversations, AI Friends, and People; empty state when nothing matches | Filter or clear search |
| **6 · Empty — Conversations** | `3091:14336` | *"Start a conversation"* with quick-start avatar row and online people link | Tap an AI friend or browse people online |
| **7 / 8 · People Empty States** | `2869:16035` / `2869:15882` | `7`: no saved partners yet (shows Open to speak only); `8`: no people available | Browse or adjust filters |
| **9 · New Chat Sheet** | `2842:15430` | Quick-start bottom sheet with search, AI Friends strip, Partners, and Open to speak | Pick anyone to message |
| **10 · AI Friend Profile Sheet** | `2869:15727` (`00a` `11202:14125`) | Compact profile sheet with 48px avatar, name, role + level (`AI Friend · Spanish B1`), close button, summary card (personality bio + divider + pace & topic metadata), and equal 2-up **Talk** / **Message** pill actions | Start voice/live call (**Talk**) or open instant chat (**Message**) |
| **11 · Member Profile Sheet** | `2842:16082` | Compact profile sheet with 48px avatar, name, live **Open to speak** status + level (`Open to speak · Spanish B2`), close button, summary card (native language, streak & sessions + divider + interests), and **Talk** / **Message** / **Add partner** pill actions | Invite to call (**Talk**), open chat (**Message**), or toggle **Add partner** |
| **12 · AI Friend — Active Chat** | `2842:15912` | Instant-open target-language text thread (learner initiates first; no unsolicited AI opening message), on-request translations, slow `0.75×` playback, standalone tappable glossary-to-Vocabulary cards, and inline call summary card (*Video call · 03:42 · Ended · 2 coaching tips*) + auto text follow-up | Send first message or pick topic chip, reply, listen / translate / explain, tap **Notes**, start voice or video call |
| **12b · AI Friend Chat Page (`AF-01`–`AF-10`)** | `11088:13921` (`00`) · `11203:3051` (`01`) · `11203:3521` (`02`) · `11203:4051` (`03`) · `11203:4325` (`04`) | Dedicated **`AI Friend Chat`** page structured in `Initial → User Interacting → System Response` step flows (`00` Core Flow, `01` Translation `AF-01`, Tap-a-Word `AF-02`, **How it works** Explain Sheet `AF-03`, `02` Live Hint / Praise / Gentle Recast `AF-04`, 90/10 Native Rescue `AF-05`, Clarification Card `AF-06`, `03` Tabbed `💡 Ideas` Coach Card `AF-07`, Pronunciation Card & AAC Voice Note Evaluation `AF-08`, `04` Attachment Context `AF-09`, Call Continuity & Call Notes `AF-10`) | Tap words, toggle Translate/Ideas, open How it works, record pronunciation voice note |
| **12c · AI Friend — Call Notes Sheet** | `11078:13380` | Bottom sheet opened from **Notes** on a call summary card: shows real **Coaching tips** (1–3 takeaways) and **Phrases from this call** with 1-tap audio + Save to Vocabulary | Review coaching tips, listen, save phrases |
| **12d · AI Friend — New Chat (Tap Chat)** | `11468:14069` | Minimal 0 ms lazy-draft empty chat when tapping **Chat** on an AI Friend (`Sofía` · `New chat · B1`): top bar, single `Today · 9:41 AM` divider, open canvas, and `Composer · AI Friend` (`State=Empty`) | Type, tap `Ideas`, record voice note, or tap Call |
| **13 · AI Friend — Call (Captions)** | `2847:15551` | Active AI Friend call with **AI Friend + learner avatars** in top bar, live transcript bubbles, turn status pill, and coach card (**Video** button muted/disabled while Captions mode is active) | Speak, toggle captions/mute/speaker, **End** |
| **14 · AI Friend — Video Call (No Captions)** | `7353:15475` | Full-screen stacked two-tile view: **AI Friend's animated avatar/video** on top (`AI Tutor · Sofía`) and **learner's live camera** on bottom | Practice face-to-face without transcript overlay |
| **14b · AI Friend — Voice Call (User Camera Off)** | `11076:13324` | Full-screen stacked two-tile view: **AI Friend's animated avatar/video** on top (`AI Tutor · Sofía`) and **learner's avatar placeholder** (`Noah (You)`) on bottom | Voice practice with AI Friend talking avatar while user camera is off |
| **15 · Member Chat + Invite Card** | `2842:15989` | 1:1 text chat with *"Lucía is open to speak now"* quick call-invite card | Send message, tap to start 1:1 voice practice |
| **15b · Member Chat — New Chat (Tap Chat)** | `11468:14078` | Minimal empty 1:1 chat when tapping **Chat** on a person in `People` (`Lucía M.` · `Open · Spanish B1`): `Member Top Bar`, single `Today · 9:41 AM` divider, open canvas, and `Composer · Type mode` (`Input=Empty`) | Send first message, record voice note, or tap Call |
| **16 · Member Chat — Overflow & Partner Added** | `2876:16944` | Chat overflow menu (Add/Remove Partner, Mute, Block, Report) + confirmation toast | Manage partner relationship |
| **17 · Call Invite — Notification & Missed** | `2876:16836` | System call invite notification with **Join** / **Decline**, and missed-invite card in chat | Join call, decline, or call back |
| **18 · Call Room — Waiting for Partner** | `2862:15675` | 2-up tiles showing dimmed **partner avatar** (*Waiting to join*) and **learner avatar** (or live camera if turned on), plus *"Calling Lucía M…"* and icebreaker prompts | Wait, ping partner, toggle camera/mute, or cancel |
| **19 · Member Call — Voice Mode (Captions)** | `2847:15674` | Active 1:1 call with **both participants' avatars** in the top bar, live transcript bubbles, turn status pill, and coach card | Speak, translate/replay, toggle camera/captions/mute/speaker, end call |
| **20 · Member Call — Voice Mode (No Captions)** | `7353:15600` | Full-screen stacked two-tile view showing **both participants' avatars** (with speaking highlight & mic status), or **live camera video** for any participant whose camera is enabled | Talk hands-free or toggle video per participant |

---

## 4. How It Works

- **Instant Lazy Thread Creation & Learner-First Messaging (AI Friends):**
  - Tapping **Chat** on **AI Friends (`2`)**, **Message** on the **AI Friend Profile Sheet (`10`)**, or picking an AI Friend in **New Chat (`9`)** opens the chat screen immediately in **0 ms** using a client-generated UUID draft — **no blocking network request and no unsolicited AI opening message**.
  - Newly opened AI Friend chats display a lightweight local intro state with the friend's avatar, specialty, and instant starter topic chips. The learner sends the first message (or voice note, or starts a live call).
- **Mutually Exclusive Composer Input Modes (Text vs. Voice):**
  - **Empty input (`State=Empty`):** Displays the right-side **Voice waves** icon (`Icon/audio-lines`). Tapping it switches the composer into **Voice Recording** mode (`Standby` → `Live` waveform, with `✕` cancel and send).
  - **Typed text or attachments (`State=Typed` / `Photo Draft`):** Replaces the voice waves icon with the **Send** (`↑`) button so voice recording and send never appear simultaneously.
  - Persistence happens atomically in a **single HTTP roundtrip** on the learner's first action (`POST /api/conversations/:id/messages` or `POST /api/conversations/:id/voice-note` with `createIfMissing`, or fast `POST /api/conversations` when starting a live call).
  - If the learner backs out before sending anything, the local draft is discarded cleanly — **no empty/ghost AI Friend threads** are written to the database or shown in **Conversations (`1`)**.
- **Avatars vs. Video in AI Friend Calls (`13`, `14`, `14b`):**
  - **Voice-Only (Camera Off, `14b`):** Displays the chosen **AI Friend's live, lip-synced animated avatar** (*Sofía*, *Mateo*, *Valeria*, *Claire*, *Lucas*, or *Ethan*) on the top tile (`AI Tutor`) alongside the **learner's avatar placeholder** (`Noah (You)`) on the bottom tile when Captions are Off (distinct from Home's audio-only Horizon glow), or both the AI Friend + learner avatars in the call header when Captions are On (`13`).
  - **Video Enabled (Camera On):** Because AI Friends are AI characters rather than webcam callers, turning video on displays that **AI Friend's live, lip-synced animated avatar/video** alongside the **learner's live camera feed** (falling back to the learner's **avatar** if the learner's camera isn't active) in the full-screen stacked two-tile layout with Captions Off (`14`). When **Captions are On (`13`)**, video is muted/disabled and both avatars appear in the top bar above the live transcript.
- **Avatars vs. Video in 1:1 Peer Calls (`18`–`20`):**
  - **Waiting (`18`):** The invited partner appears as a dimmed **avatar** until they join, while the caller's tile shows their **avatar** (or live camera if toggled on).
  - **Voice-Only (Cameras Off):** Always displays **both participants' avatars**—in the top call bar when Captions are On (`19`), and as full-screen stacked participant avatar tiles with speaking halos when Captions are Off (`20`).
  - **Video Enabled:** Each participant tile independently switches from their **avatar** to their **live camera video** when their camera is on, while anyone with their camera off continues showing their **avatar**.
- **Smart notifications:** Push notifications for peer messages and call invites appear only when the learner is **not** actively inside that exact chat. If they are already viewing that chat, new messages and call cards appear live without buzzing them.
- **Per-chat mute:** Muting a peer conversation stops push notifications for both messages and call invites from that thread.
- **Open to speak & Privacy:** Learners control whether they appear under **Open to speak**, whether partners can send 1:1 call invites, and who can message them in **Account → Privacy & visibility**.
- **Ended call summaries:** When a voice or video call with an AI friend ends, a summary card appears in the chat thread (`Video call · 03:42 · Ended`) and offers to save useful phrases from the call into Vocabulary.

---

## 5. Edge Cases & Empty / Error States

- **Declined or missed call invite (`17`):** If the host ends the call before the partner joins, or the partner taps **Decline**, the active invite turns into a **Missed invite** card inside the chat so either person can retry later.
- **No conversations yet (`6`):** Displays a 5-avatar quick-start row so a new learner can start talking in one tap.
- **No search results (`5`):** Shows a clean empty state prompting the user to adjust their query.
- **Blocked learners:** Blocked users cannot message or send call invites and are hidden from active discovery.
