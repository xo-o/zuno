# 03 · Topics & Guided Lessons

**Figma Sections:**
- [`03 · Topics`](https://www.figma.com/design/9ERB1VeMLPgQLUSyfQdsMG/ZunoAI-V2?node-id=2677-27327) (`2677:27327`) — Library, Syllabus, Evaluation & Community
- [`Topic Session`](https://www.figma.com/design/9ERB1VeMLPgQLUSyfQdsMG/ZunoAI-V2?node-id=11178-1695) (`11178:1695`) — Core Lesson Flow (`03a`–`03f`) & Speaking/Writing Use Cases (`UC-01`–`UC-14`)

---

## 1. Overview

Topics organize structured **Speaking & Writing** practice into **5-lesson mini-courses** (~5 minutes per lesson). Learners keep a clean personal library of their own or saved community topics, create custom topics through a natural chat with Zuno (optionally uploading PDFs or photos mid-chat), browse Zuno Official and community-shared topics, and complete interactive hybrid Topic sessions with mid-lesson pause/resume and tap-a-word vocabulary lookup.

---

## 2. User Flow

```text
Topics List (01) or Empty (06)
  ├── Tap "+" ─► Add Choice Sheet (07)
  │                ├── Create a new topic ─► Chat Builder Greeting (10a) ─► Draft Ready (10b)
  │                │                            ├── Tap card ─► Draft Details Modal (19)
  │                │                            └── Create topic ─► Topic Settings (10c) ─► Start Lesson 1
  │                └── Find community topics ─► Browse Community (08) ─► Preview (09)
  │                                               ├── + Add to my Topics ─► Added (16)
  │                                               ├── ⋮ Overflow (15) ─► Report (17) ─► Report Sent (18)
  │                                               └── No search results (12) ─► + Create "<query>"
  └── Tap a Topic ─► Topic Detail (02)
                       ├── ⋮ Menu ─► Share & Visibility (11) / Overflow (13 Owner, 14 Saved)
                       └── Continue / Tap Lesson ─► 5-Stage Voice Lesson:
                             03a Teach & Model ─► 03b Shadow ─► 03c Build ─► 03d Active Recall ─► 03e/03f Mini-Roleplay
                             (or 03g No Captions Avatar Only)
                                  │
                                  ▼
                       04 Lesson Complete — Evaluation (save phrases to Vocabulary) ─► 05 Topic Updated
```

---

## 3. Screens & States

### Library, Discovery & Creation
| Screen | Figma Node | What It Shows | Key Actions |
| :--- | :--- | :--- | :--- |
| **01 · Topics — List** | `2677:27365` | Personal list of created and saved topics only, with progress and `Public` indicator | Open topic, search, tap `+` |
| **06 · Topics — Empty** | `2998:12928` | Empty state (*"No topics yet"*) with centered **Explore** CTA and `+` in top bar | Tap **Explore** or `+` |
| **07 · Add Choice Sheet** | `3001:13792` | Bottom sheet with **Create a new topic** and **Find community topics** | Choose create or browse |
| **08 · Browse Community** | `3092:13920` | `Explore topics` search, category tabs (`All`, `Travel`, `Food`, `Work`, `Daily life`), **Zuno official** & **Community topics** | Search, filter by category, open preview |
| **12 · Browse Empty** | `3092:14013` | *"No topics for “astrophysics”"* empty state | Tap **Create “<query>”** |
| **09 / 15 / 16 · Community Preview** | `2998:13198` / `7210:11885` / `7210:11928` | Creator handle, learner count, 5-lesson syllabus; `⋮` overflow (Add, Share, Copy link, Report); card flips to **Start** + toast when added (`16`) | Add to my Topics, Start, Share, Report |
| **17 / 18 · Report Topic** | `7210:11967` / `7210:12048` | Reason picker + optional description; `18` closes sheet with confirmation toast | Submit report |
| **10a · Chat Builder (Greeting)** | `3007:13787` | Zuno greets first with starter topic chips and `+` attachment composer | Chat, tap chip, or attach PDF/photo |
| **10b · Chat Builder (Draft Ready)** | `3005:13754` | Inline **DRAFT TOPIC · 5 LESSONS** card (*Madrid Trip Essentials*) | **Refine**, inspect **Details**, or **Create topic** |
| **19 · Draft Details Modal** | `7226:12547` | Full title, summary description, and numbered 5-lesson syllabus before creating | Review lessons, **Create topic** |
| **10c · Topic Settings** | `3007:13865` | Post-creation details (`Title`, `Category`, `Level`), visibility (`Only me` vs. `Public`), share link (`heyzuno.app/t/...`), and delete | Edit details, set visibility, share/copy link, delete topic |
| **02 / 05 · Topic Detail** | `2677:27375` / `2677:27421` | Progress header, current lesson CTA, full 5-lesson syllabus (`05` advances to next lesson after completion) | Continue lesson, tap any lesson, open `⋮` menu |
| **11 / 13 / 14 · Share & Overflow** | `2998:13327` / `3018:13926` / `3018:13969` | Visibility & share sheet (`11`); Owner overflow (`13`: Start next, Schedule, Pin, Share when public, Settings, Delete); Saved overflow (`14`: includes Report & Remove, no Settings) | Manage, schedule, share, report, or remove |

### Interactive Topic Session & Evaluation
| Screen | Figma Node | What It Shows | Key Actions |
| :--- | :--- | :--- | :--- |
| **03a · Teach & Model** | `2677:27447` | Framing prompt + model phrase card + non-button stress guide (`au · to · BÚS`) + next-step cue | Listen, tap `0.75×` |
| **03b · Shadow & Pronunciation** | `2677:27468` | Pronunciation feedback pill + tappable audio chunks + `Next →` | Repeat aloud, tap chunks, or type |
| **03c · Building Blocks** | `2677:27492` | Pattern template + labeled new vocab audio chip (`la estación`) — plus Cloze (`UC-03`), Word-Order (`UC-04`), and Register Rewrite (`UC-06`) | Speak, tap tiles, or type |
| **03d · Active Recall** | `2677:27518` | Target phrase hidden as labeled blank tiles + `Type answer` button | Speak or type from memory, or tap **Hint** in bottom controls / **Reveal** |
| **03e / 03f · Mini-Roleplay** | `2677:27548` / `2677:27574` | In-character exchange with sequential goal tracker (`Goal 1` → `Goal 2`) and optional written exact detail (`UC-07`) | Complete roleplay goals by voice or text, or tap **Hint** in bottom controls |
| **UC-01–UC-16 · Hybrid Use Cases** | `11178:1695` | Dictation & comprehension (text hidden), Cloze, Word-Order, Speak→Write Lock-In, Register Rewrite, Quiet Mode, Native Rescue, Tap-a-Word Lookup, Quick Repair, Noise Fallback, Pause/Resume, Reconnect, Mic-Skipped Quiet Start, and Auto-Keyboard on Input Tap | Full speaking + writing modality switching without duplicated inline hints |
| **04 · Lesson Complete — Evaluation** | `2677:27395` | Completion or partial summary (~5 min), `Speaking %` / `Writing %` / `Goals`, playable Speaking & Writing Coach Notes, and modality-tagged **Practiced phrases** with persisted 1-tap bookmarking (**Save** / **Save all**) | Save phrases to Vocabulary, continue or resume |

---

## 4. How It Works

- **Hybrid Controls in Topic Sessions:** Captions and interactive Coach Cards are always active (no avatar-only `03g` flow). Bottom navigation (`Call Controls`) shows 3 actions: `Mic` (mute/unmute), `End` (end call / open Pause Sheet), and `Hint` (enabled only on turns where suggestions/clues apply; disabled at `25%` opacity otherwise). Video, captions, extra volume, and manual keyboard toggle icons are removed — tapping any inline text input opens the native OS keyboard automatically.
- **Language-Agnostic Writing:** Native OS keyboard/IME with diacritic-tolerant grading and a 1-time OS keyboard settings tip when accents are missed (`UC-05`).
- **Pause, Resume & Reconnect:** Tapping `End` or `Back` opens the 3-action Pause Sheet (`Save & continue later`, `Finish & see summary`, `Keep practicing`). Network drops show a non-destructive `Reconnect` banner without discarding state.
- **One-tap Vocabulary capture:** Learners can tap any word mid-lesson (`UC-10`) or bookmark practiced phrases on `04 · Evaluation` to persist straight to their Vocabulary SRS deck.

---

## 5. Edge Cases & Empty / Error States

- **Empty library (`06`):** Replaces search with a clear empty state and **Explore** CTA; `+` remains in the top bar.
- **No community search match (`12`):** Offers a 1-tap **Create “<query>”** button that opens the Chat Builder pre-seeded with the user's search term.
- **Saved vs. Owned menus (`13` vs. `14`):** Saved community topics cannot have their settings edited and show **Report** + **Remove** instead of **Topic settings** + **Delete**.
- **Private topic sharing:** **Share** is hidden from the owner overflow menu while visibility is set to `Only me`.
