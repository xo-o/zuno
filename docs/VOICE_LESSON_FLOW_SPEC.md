# ZunoAI — Hybrid Topic Session Flow Specification (Speaking & Writing)

**Figma Source of Truth:**
- **Topic Session (`00` Core Flow + `01`–`04` Use Cases `UC-01`–`UC-14`):** [`Topic Session`](https://www.figma.com/design/9ERB1VeMLPgQLUSyfQdsMG/ZunoAI-V2?node-id=11178-1695) (`11178:1695`)
- **Topics Library, Syllabus & Evaluation (`01`, `02`, `04`, `05`, `06`):** [`03 · Topics`](https://www.figma.com/design/9ERB1VeMLPgQLUSyfQdsMG/ZunoAI-V2?node-id=2677-27327) (`2677:27327`)

**Target Stack:** Android (`Kotlin / Jetpack Compose` + `VoiceSessionViewModel` + `VoiceLessonRouteHost`), Backend (`Node.js / Hono / Drizzle` in `backend/src/routes/lessons.ts`), Voice Worker (`Python LiveKit Agents` in `voice-agent/agent.py`, `lesson_flow.py`, `writing_grader.py`, `backend_client.py`)

---

## 1. System Overview & 4-Stage Hybrid State Machine

Every Topic Session (~5 minutes) supports **Speaking & Writing** seamlessly in a single LiveKit session. Captions and interactive Coach Cards are always active (the legacy `03g` avatar-only no-captions flow has been removed), video is not shown, and the bottom navigation bar (`Call Controls`) provides 3 focused actions: **Mute** (`Mic` / `Mic Muted`), **End**, and **Hint** (enabled only when hints/clues are applicable for the current turn, disabled otherwise). Video, captions, extra volume, and manual keyboard toggle icons are omitted from Topic Session bottom controls; tapping any inline text input opens the native OS keyboard automatically (with no custom accent bar).

```text
[01 Topics List] ──► [02 Topic Detail · Speaking & Writing]
                           │ (Start / Continue / Resume Stage N)
                           ▼
  Stage 1 · Learn & Listen:
    03a Teach & Model ──► 03b Shadow & Pronunciation ──► UC-01 Listen & Type (Dictation, text hidden)
                                                      ──► UC-02 Listening Comprehension (audio clip, text hidden)
                           ▼
  Stage 2 · Build & Write:
    03c Building Blocks (Pattern Swap / UC-03 Cloze / UC-04 Word-Order / UC-06 Register Rewrite)
    + UC-05 Speak → Write Lock-In (masks prior spoken bubble word to prevent spoilers + 1-time OS keyboard tip)
                           ▼
  Stage 3 · Active Recall:
    03d Active Recall (Target hidden, labeled blank hints, speak or tap Type answer)
                           ▼
  Stage 4 · Roleplay & Polish:
    03e Roleplay Goal 1 ──► 03f Roleplay Goal 2 (+ UC-07 Written Exact Detail, UC-11 Quick Error Repair)
                           ▼
  [04 Evaluation (Speaking %, Writing %, Goals, Coach Feedback, Modality-Tagged Phrases)]
                           ▼
                 [05 Topic Updated]
```

**Dynamic cross-cutting flows (supported in every stage):**
- **UC-08 · Quiet / Commute Mode:** Mic starts or switches muted; Sofía continues speaking aloud while learner replies by text. Shadow drills automatically adapt to typed practice without nagging to unmute.
- **UC-09 · Native Rescue:** Learner speaks or types a question in their native language; tutor replies with natural target phrase + translation + `Listen` / `0.75×` / `Save` without incrementing retries or `rescue_count`.
- **UC-10 · Tap-a-Word Lookup:** Tapping any word in a tutor bubble opens an inline lookup card (`POST /api/vocabulary/lookup`, cached) with contextual meaning, example, `Listen` / `0.75×` (pausing LiveKit mic during preview), and 1-tap `Save` to Vocabulary SRS.
- **UC-11 · Quick Error Repair:** High-value grammar/contraction slip triggers a focused 1-turn repair card (`a + el → al`) solvable by voice or text.
- **UC-12 · Adaptive Fallback (Noise / Mic Issue):** Two consecutive noisy/low-confidence STT inputs trigger `audio_alert` with zero retry penalty and 1-tap `Type this turn`.
- **UC-13 · Mid-Lesson Pause & Resume:** Tapping `End` or `Back` opens the 3-action Pause Sheet (`Save & continue later`, `Finish & see summary` [partial], `Keep practicing`). Progress checkpoints persist to `lesson_session_checkpoint` via both signed agent callbacks and client REST fallback.
- **UC-14 · Reconnect & Network Recovery:** Transient WebRTC drops show a non-destructive `Reconnecting…` / `Connection paused` banner and recover via `sync_state` (or 1-tap `Reconnect` with `resume = true`) without popping the lesson screen.

---

## 2. Database & API Contract (`backend/`)

### 2.1 Schema (`backend/src/db/app-schema.ts`, `backend/src/db/index.ts`)
- **`topic_lesson.curriculum` (v2 JSONB):** Extends `targetPhrases[]` (`lockInWord`), `buildingBlocks[]` (`exerciseType`, `clozeTemplate`, `options`, `tiles`, `registerOpeners`), `roleplay.goals[]` (`preferredModality: "any" | "speak" | "write"`), and adds `dictationItems[]` and `listeningChecks[]`.
- **`lesson_session_checkpoint` table:** Unique on `(userId, lessonId)`; stores `status` (`active | paused | completed`), `stage`, `stageNumber`, `totalStages`, `stageLabel`, `progressPct`, `elapsedSec`, `quietMode`, `stateSnapshot`, and `recentTurns`.
- **`lesson_evaluation` extensions:** `sessionId` (unique nullable for idempotent agent+client dual-write), `speakingScore`, `writingScore`, `spokenTurnsCount`, `writtenTurnsCount`, `partial`, widened `coachNotes[].kind` (`speaking | writing | grammar | pronunciation`), and `phraseResults[].modality` (`spoken | written | both`).
- **`user_profile.keyboardTipDismissedAt`:** Tracks 1-time dismissal of the OS keyboard tip (`UC-05`).
- **`user_daily_activity.writtenSec`:** Tracks written/quiet practice seconds alongside `spokenSec` for XP and streaks.
- **`vocab_phrase.normalizedPhrase`:** Indexed normalized key for case/quote-insensitive deduplication.

### 2.2 HTTP Endpoints
- `POST /api/lessons/:lessonId/session` — Body `{ quietMode?, resume?, startFresh? }` → returns `{ sessionId, token, url, room, conversationId, topicId, lessonId, position, totalLessons, lessonTitle, lessonTranslation, quietMode, keyboardTipDismissed, curriculum, checkpoint }`.
- `PUT /api/lessons/:lessonId/checkpoint` — Persists mid-lesson paused checkpoint from client (`UC-13`).
- `POST /api/lessons/:lessonId/complete` — Idempotent on `sessionId`; supports `partial: boolean` (partial summaries save evaluation + award XP without marking `completedAt` so the lesson remains resumable).
- `POST /api/internal/agent/lesson-checkpoint` & `POST /api/internal/agent/lesson-complete` — Signed (`X-Agent-Secret`) callbacks called by `voice-agent/backend_client.py` on stage transitions, disconnect, and completion.
- `POST /api/vocabulary/lookup` — Rate-limited, LRU-cached contextual dictionary lookup returning `{ word, lemma, partOfSpeech, translation, exampleSentence, exampleTranslation, syllableStress, alreadySaved, savedVocabId }`.
- `POST /api/tts/preview` — LRU-cached WAV preview supporting `slow: true` (`0.75×`), numeric `speed` (`0.70..1.20`), and explicit `language_code` hints for isolated 1–2 word lookups.

---

## 3. LiveKit Reliable Data Channel Protocol v2

### Client → Agent
- `lesson_text_turn`: `{ clientTurnId, text, source: "typed" | "tile" | "cloze" | "quiet" | "fallback" }`
- `lesson_action`: `{ action: "listen_normal" | "listen_slow" | "play_chunk" | "hint" | "first_word" | "reveal" | "reveal_text" | "translate" | "next_step" | "switch_to_text" | "retry_speaking" | "dismiss_keyboard_tip" | "pause_session" | "finish_early", payload? }`
- `set_input_mode`: `{ mode: "hybrid" | "quiet", micMuted: boolean, speakerMuted?: boolean }`
- `sync_state`: `{ lastSeq: number }`
- `interrupt`: `{}`

*(LiveKit SDK default `lk.chat` text input is explicitly disabled for `mode == "lesson"` in `voice-agent/agent.py` so typed inputs never bypass `LessonOrchestrator`.)*

### Agent → Client
- `lesson_stage`: `{ seq, stage, stageNumber, totalStages, stageLabel, progressPct, inputMode, quietMode, pill, card, recallPrompt, roleplayGoals?, composer?, rescueChips }`
- `lesson_turn` / `lesson_turn_update`: `{ seq, id, speaker, senderLabel, text, translation?, modality, score?, textHidden, audioDurationSec?, wordLookupEnabled, feedbackBanner?, actions, isFinal }`
- `pronunciation_eval`: `{ score, passed, focusWord, feedbackText, showChunks }`
- `writing_eval`: `{ score, passed, diacriticOnly, polishedText, feedbackText, diffs[], showKeyboardTip }`
- `audio_alert`: `{ seq, kind: "noise_detected", message, actions[] }`
- `lesson_checkpoint`: `{ seq, stage, stageNumber, totalStages, stageLabel, progressPct, summaryText }`
- `rescue_payload`: `{ action, text, turnId? }`
- `lesson_complete`: `{ seq, lessonId, evaluation: { sessionId, durationSec, pronunciationScore, speakingScore, writingScore, spokenTurnsCount, writtenTurnsCount, partial, goalsCompleted, goalsTotal, fluencyLabel, coachNotes[], phraseResults[] } }`

---

## 4. Language-Agnostic Grading (`voice-agent/writing_grader.py`)

No custom accent bar is shown above the composer; learners use native OS keyboards/IMEs:
1. Exact normalized match → `100%`, pass.
2. Diacritic/punctuation-tolerant match → `90–95%`, pass (`diacriticOnly = true`, shows polished target + triggers 1-time OS keyboard tip if accents were missed and `!keyboardTipDismissed`).
3. Language-aware grapheme/token Levenshtein similarity (CJK/Thai character-safe) + token diff spans.
4. Gemini JSON semantic judge for comprehension (`UC-02`), register rewrite (`UC-06`), roleplay written details (`UC-07`), and quick repair (`UC-11`).
