# ZunoAI — Free Talk Bilingual Coach & Pronunciation Flow Specification

**Related Specs:**
- [`docs/features/02-home-and-free-talk.md`](./features/02-home-and-free-talk.md) — Visual screen inventory & learner flow (`02 · Home`)
- [`docs/ROLEPLAY_VOICE_FLOW_SPEC.md`](./ROLEPLAY_VOICE_FLOW_SPEC.md) — 90/10 target-first Roleplay voice practice
- [`docs/VOICE_LESSON_FLOW_SPEC.md`](./VOICE_LESSON_FLOW_SPEC.md) — 5-stage Topic Lesson voice curriculum (`03a`–`03f`)
- [`docs/TOPICS_AND_ROLEPLAYS_FLOW_SPEC.md`](./TOPICS_AND_ROLEPLAYS_FLOW_SPEC.md) — Topics & Roleplays library and community sharing

**Target Stack:** Android (`Kotlin / Jetpack Compose` + `VoiceSessionViewModel` + `ZunoViewModel`), Backend (`Node.js / Hono / Drizzle / Gemini`), Voice Worker (`Python LiveKit Agents` in `voice-agent/agent.py`, `bilingual.py`, `voices.py`)

---

## 1. Product Positioning & Mode Separation

| Mode | Identity & Surface | Primary Language | Secondary Language | Pedagogical Contract & Scope |
| :--- | :--- | :--- | :--- | :--- |
| **Free Talk** (`Home` Horizon / `Type instead` / Sidebar `New session`) | **Zuno** (`Logo/Mark` badge, audio-only Horizon, no persona picker) | **User language (`nativeLanguage`)** *(unless `"Teach in target"` is enabled)* | **Target language (`targetLanguage`)** dynamically on demand or when spoken by the learner | Relaxed, zero-setup personal AI language coach: discuss any topic, ask *"how do I say / pronounce X?"*, explore grammar/culture or uploaded photos/PDFs, look up words mid-call, switch fluidly into target-language practice, and escalate into Topics or Roleplays. **No mastery grading or AI Friend persona.** |
| **AI Friends** (`05 · Messages` → `AI Friends`) | **Named Companions** (Sofía, Mateo, Valeria, etc.) | **90%+ Target language** | On-demand `Translate`, `Explain`, `💡 Ideas`, `Rescue` | Persistent social thread alongside real `People`. Supports video calls (`13`/`14`), voice notes (tapping the right-side voice waves icon when the input is empty; replaced by **Send** once text/files are entered), and `Call Notes` sheets. |
| **Topics** (`03 · Topics`) | **Zuno Guided Curriculum** | Bilingual framing → Target phrase drills | User language prompts | Deterministic 5-stage curriculum (`Teach → Shadow → Build → Recall → Mini-Roleplay`) ending in an Evaluation screen. |
| **Roleplays** (`04 · Roleplays`) | **In-Character Simulator** (`aiRole` ↔ `userRole`) | **90%+ Target language** in character | User language coach aside only when requested | Open-ended real-world scene simulation with 3 mission goals and Rescue chips. |

### Navigation & History Separation Rules
- **No Sofía / AI Friend Identity on Home:** Free Talk never uses an AI Friend's photo, name (`"Sofía"`), or social chat header. Top bars use `Top Bar · Free Talk` / `Top Bar · Free Talk Call` with Zuno's `Logo/Mark` badge, `"Zuno"` / `"Free Talk"`, and `"Zuno speaking"` status indicators (while voice synthesis still honors the learner's selected `tutorVoice` setting).
- **Thread Scoping (`Home` vs. `Messages`):** Free Talk threads live in Home History and Sidebar `Recent sessions`, keeping `Messages` (`All | AI Friends | People`) focused strictly on persona-based AI Friend chats and 1:1 human learner conversations.
- **Lazy Draft Opening & Learner-First Text Chat:** Both Home `Type instead` Free Talk and `Chats → AI Friends` open instantaneously (`0 ms`) as local UUID drafts with **no unsolicited AI opening message**; threads persist atomically on the learner's first message, voice note, or live call, preventing ghost empty threads when navigating back.

---

## 2. Live Voice Free Talk (`voice-agent/agent.py` & `POST /api/livekit/token`)

### 2.1 Mode & `conversationKind` Routing
- `POST /api/livekit/token` (`backend/src/index.ts`) emits `mode: "conversation"` together with `conversationKind: context.kind` (`"freetalk"` | `"levelcheck"` | `"lesson"`).
- `ConversationalAgent` activates **bilingual user-language-first Free Talk** (`is_free_talk = True`) whenever:
  - `conversationKind == "freetalk"`,
  - `teachInTarget == False`, and
  - `nativeLanguage != targetLanguage`.
- `levelcheck` and `peer_partner` remain target-language-first (`is_free_talk = False`).

### 2.2 Spoken Behavior & Pronunciation Coaching
1. **Warm User-Language Greeting (`on_enter`):**
   - Fresh Home / Free Talk calls greet the learner in **1 concise sentence in `nativeLanguage`** (`<lang code="{native}">...</lang>`), inviting them to talk about any topic, practice `targetLanguageName`, or ask how to say or pronounce anything.
   - Calls resumed from an existing Free Talk chat continue seamlessly from the recent history in whichever language the learner was using.
2. **Open Topics & Fluid Code-Switching:**
   - Default speech uses `<lang code="{native}">...</lang>` (`sonic-3.6` user locale, e.g. `en-US`, `en-GB`).
   - Every `targetLanguage` word, phrase, or example is wrapped in `<lang code="{target}">...</lang>` (`sonic-3.6` regional target locale, e.g. `es-MX`, `es-ES`, `fr-FR`, `ja-JP`, `ko-KR`) using the **exact same Cartesia voice identity** (`Ariana` / `Mariana` / `Carson`).
   - Whenever the learner speaks in `targetLanguage` or asks to practice in `targetLanguage`, Zuno mirrors and converses in `<lang code="{target}">...</lang>`, switching back smoothly to `<lang code="{native}">...</lang>` whenever the learner switches or asks a question.
3. **Pronunciation & *"How Do I Pronounce…"* Flow:**
   - When the learner asks how to pronounce a `targetLanguage` word or phrase:
     1. **Sound/Stress Tip (`nativeLanguage`):** 1 concise sentence explaining key stress or mouth placement in `<lang code="{native}">...</lang>`.
     2. **Natural Speed Model (`targetLanguage`):** `<lang code="{target}">...</lang>` at normal `1.0×` speed.
     3. **Slow Clarity Model (`targetLanguage`, `0.76×`):** `<lang code="{target}" speed="slow">...</lang>` separated cleanly by a `200ms` prosodic breath, followed by an invitation to try saying it.
     4. **Zero Faux-Phonetic Spellings:** Prompts explicitly forbid English phonetic respellings (such as *"reh-free-heh-rah-dor"*), ensuring Cartesia `sonic-3.6` synthesizes authentic target-language phonemes.
4. **In-Call Captions Actions (`Home · 7` & `7a`):**
   - **Audio-Only Enforcement (`Home · 6c`):** Camera/video is disabled on Home Free Talk; tapping the disabled camera control shows *"Audio-only on Home · Video in Messages & Lessons"*.
   - **Bidirectional `Translate` & `0.75×` (`listen_slow`):** Tapping **`Translate`** detects the clause's language and translates `targetLanguage ↔ nativeLanguage` automatically. Tapping **`0.75×`** replays the turn through `BilingualCartesiaSynthesizer` at `0.76×` speed.
   - **Tap-Any-Word Lookup (`Home · 7a`):** Tapping a target-language word in Captions opens `Word Lookup Popover` with definition, contextual example, `Listen` / `0.75×`, and 1-tap `Save` to Vocabulary. Free Talk calls have no mid-call write mode — if the learner wants to type instead, they tap **End** and continue in text mode (`Home · 4` / `7b`).
5. **Post-Call Continuity & Session Recap (`Home · 7b`):**
   - Ending a call with ≥ 1 turn saves the transcript to the Free Talk thread and surfaces a compact `Voice call · Ended` summary card plus a `Key Phrases Card` with 1-tap `Save to Vocabulary` (and optional `Turn into Topic` / `Practice in Roleplay` chips). Free Talk never shows a Topic-style Evaluation / mastery grade screen.
   - Ending a call with 0 turns pops directly back to `Home · 1`.

### 2.3 Multilingual STT & Non-`multi` Language Pair Fallback
- **Nova-3 Multilingual (`language="multi"`):** Used automatically whenever both `nativeLanguage` and `targetLanguage` belong to `NOVA3_MULTI_LANGS` (`en, es, fr, de, hi, ru, pt, ja, it, nl`), recognizing both languages and mid-sentence code-switching simultaneously.
- **Non-`multi` Language Pairs (e.g., `en` + `ko`, `zh`, `ar`, `tr`, `pl`, `sv`, `id`, `vi`):**
  - Initializes Deepgram `nova-3` in **`nativeLanguage`** (instead of `targetLanguage`) so user-language Free Talk works immediately without transcription garbling.
  - Exposes `@function_tool set_listening_language(language_code)` on `ConversationalAgent` so when the learner switches to practicing or pronouncing `targetLanguage`, Zuno updates `stt.update_options(language=...)` dynamically in-place.

---

## 3. Bilingual Tag & Clause Segmentation (`voice-agent/bilingual.py` & `backend/src/lib/bilingual-tts.ts`)

1. **`<lang>` Speed Attribute Support:**
   - Supports `<lang code="es">...</lang>`, `<lang code="es" speed="slow">...</lang>` (`0.76×`), `<lang code="es" speed="0.8">...</lang>`, `<lang="es">...</lang>`, and `[es]...[/es]`.
   - `strip_lang_tags()`, `strip_lang_tags_stream()`, and Android `VoiceSessionViewModel.stripVoiceTags()` strip all `<lang ...>` attributes across arbitrary streaming token splits so UI captions and stored transcripts contain clean plain text.
2. **Symmetric `detect_clause_language()`:**
   - When `default_lang == native_lang` (Free Talk), untagged sentences stay in `native_lang` unless unmistakable `target_lang` script, diacritics (`¿¡ñßç…`), or function-word dominance (`target_score >= 2 && native_score == 0`) is present — preventing shared loanwords/articles (`"a"`, `"no"`, `"me"`, `"de"`) from flipping user-language sentences to `target_lang`.
   - Double-quoted target words/phrases inside untagged user-language sentences (e.g., `In Spain people say "vale" for okay.`) automatically split and voice `"vale"` in `target_lang` while keeping surrounding English glosses (`literally means "little coffee"`) in `native_lang`.

---

## 4. Text & Multimodal Free Talk (`backend/src/lib/tutor.ts`, `conversations.ts`, `routes/tts.ts`)

1. **User-Language-First Text Replies (`tutorSystem` & `generateReply`):**
   - Replies in `nativeLanguage` by default (putting `targetLanguage` words/examples in double quotes), and switches to `targetLanguage` whenever the learner writes in `targetLanguage` or asks to practice.
   - Fresh `Type instead` sessions (`Home · 4a`) display Zuno's mark, bilingual invitation, and utility starter chips (`How do I say…`, `Pronounce a word`, `Check my sentence`, `Snap a menu / photo`, `Just chat in Spanish`).
   - For pronunciation questions in text chat (`Home · 4c`), formats stressed syllables in `ALL CAPS` separated by ` · ` (e.g. `fe · rro · ca · RRIL`), renders `Pronunciation Card` with mouth/sound cue in `nativeLanguage`, **`Listen`**, **`0.75×`**, **`Try saying it`**, and a **`Save`** bookmark chip.
2. **Multimodal Context & Smart Hub Escalation (`Home · 4b`):**
   - Supports attaching photos (menus, street signs, screenshots) and PDFs via `+` (`Context Status` pill + contextual answer).
   - When the learner practices or asks about a reusable real-world scenario, Free Talk can surface inline bridge actions (**`Turn into Topic`** / **`Start Roleplay`**) that seed `POST /api/topics/builder/turn` or `POST /api/roleplays/builder/turn` with the current conversation context.
3. **Conditional `feedback`, `translation`, and `title`:**
   - `feedback`: Populated **only** when the learner wrote or attempted `targetLanguage` in their message; returns `""` (`null` in `message.feedback`) when the learner wrote purely in `nativeLanguage`, avoiding artificial corrections on user-language questions.
   - `translation`: Returns `""` (`null` in DB) when the assistant reply is already primarily in `nativeLanguage`, and provides a natural `nativeLanguage` translation when the assistant replies in `targetLanguage`.
   - `title`: Auto-titles new Free Talk threads in `nativeLanguage` (2–4 words, e.g., `"Asking for the check"`, `"Pronouncing rolling R"`).
4. **`POST /api/tts/preview` (`defaultLanguage`):**
   - Accepts optional `defaultLanguage` (set to `appLanguage.code` by Android `ChatScreen` when listening to Free Talk messages) so mixed user-language + quoted target-language bubbles voice each span in its exact regional `sonic-3.6` locale.

---

## 5. Android UX Details (`ZunoApp.kt`, `ChatScreen.kt`, `VoiceModeScreen.kt`)

- **Zuno Free Talk Header & Sender Identity:** Free Talk threads display Zuno (`Logo/Mark` badge + `"Zuno"` / `"Free Talk · {Language} {Level}"`) rather than an AI Friend persona (`Sofía`), keeping Home Free Talk cleanly separated from `Chats → AI Friends`.
- **Bilingual Composer Invitation:** `ChatScreen` displays localized `free_talk_composer_placeholder` (*"Ask anything, or practice in {Language}…"*) for Free Talk threads (while keeping target-language placeholders on AI Friend chats, Roleplays, Lessons, and Level Checks).
- **Free Talk Live Coach Prompts (`POST /api/messages/coach-prompts` with `mode = "freetalk"`):** Provides tappable pronunciation/practice cards tailored to open Free Talk sessions, while `mode = "peer"` preserves 100% target-language partner prompts for 1:1 Peer Calls.
