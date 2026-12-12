import asyncio
import json
import logging
import os
import re
import time
import unicodedata
from typing import Any, Callable, Coroutine

from google import genai
from google.genai import types
from livekit.agents import Agent, AgentSession, StopResponse, function_tool, llm

from audio_hygiene import (
    is_non_speech_noise,
    script_matches_expected,
    strip_audio_event_tags,
)
from backend_client import BackendLessonClient
from bilingual import (
    ensure_terminal_punct,
    strip_lang_tags,
    strip_lang_tags_stream,
    strip_parenthetical_notes,
)
from voices import (
    ElevenLabsSynthesizer,
    ElevenLabsTTS,
    resolve_tutor_name,
    stream_llm_tts,
    synthesize_speech,
)
from writing_grader import (
    WritingGrade,
    grade_cloze_response,
    grade_written_target,
    levenshtein as _levenshtein,
    mask_word_in_text,
    tokenize_language_aware,
)

logger = logging.getLogger("voice-agent.lesson")

NATIVE_QUESTION_CUES = (
    "what does", "what is", "what's", "what means", "mean in", "meaning of",
    "how do i", "how do you", "how to say", "why is", "why do", "can you explain",
    "explain", "translate", "help me", "i don't understand", "didn't catch",
    "que significa", "qué significa", "como se dice", "cómo se dice",
    "que es ", "qué es ", "por qué", "por que ", "quiere decir",
    "no entiendo", "no entendí", "traduce", "ayuda",
)
REPEAT_CUES = ("repeat", "say that again", "one more time", "say it again", "repite", "otra vez")
SLOW_CUES = ("slower", "slow down", "slowly", "more slowly", "más lento", "despacio")
HINT_CUES = ("give me a hint", "hint", "first word", "a clue", "pista")


def _has_latin_letters(text: str) -> bool:
    return any("a" <= ch.lower() <= "z" for ch in unicodedata.normalize("NFD", text or ""))


def _compute_blank_lengths(phrase: str) -> list[int]:
    words = [re.sub(r"[^\w]", "", w) for w in (phrase or "").split()]
    lengths = [max(2, min(8, len(w))) for w in words if w]
    return lengths[:8] if lengths else [5, 4, 6]


def _normalize_tokens(text: str, lang: str = "es") -> list[str]:
    return tokenize_language_aware(text, lang=lang, strip_marks=True)


def score_pronunciation(
    spoken: str,
    expected_phrase: str,
    focus_word: str,
    stt_confidence: float | None = None,
    lang: str = "es",
) -> tuple[int, bool]:
    """
    Computes 0–100 pronunciation score (language-aware for both Latin and non-space scripts):
      - 60% normalized token/character Levenshtein match against expected_phrase
      - 40% focusWord accuracy + STT confidence
    Returns (score, is_noise_or_empty).
    """
    cleaned_spoken = strip_audio_event_tags(spoken)
    spoken_tokens = _normalize_tokens(cleaned_spoken, lang)
    if not spoken_tokens:
        return 0, True
    if _has_latin_letters(expected_phrase) and not _has_latin_letters(cleaned_spoken):
        return 0, True
    if not script_matches_expected(cleaned_spoken, [lang]):
        return 0, True
    if is_non_speech_noise(cleaned_spoken, expected_lang=lang, confidence=stt_confidence):
        return 0, True

    expected_tokens = _normalize_tokens(expected_phrase, lang)
    focus_tokens = _normalize_tokens(focus_word, lang)

    if not expected_tokens:
        return 90, False

    tok_dist = _levenshtein(spoken_tokens, expected_tokens)
    tok_sim = max(0.0, 1.0 - tok_dist / max(len(spoken_tokens), len(expected_tokens)))

    spoken_str = " ".join(spoken_tokens)
    expected_str = " ".join(expected_tokens)
    char_dist = _levenshtein(spoken_str, expected_str)
    char_sim = max(0.0, 1.0 - char_dist / max(len(spoken_str), len(expected_str), 1))

    phrase_match = 0.55 * char_sim + 0.45 * tok_sim

    focus_str = " ".join(focus_tokens)
    if focus_str and focus_str in spoken_str:
        focus_sim = 1.0
    elif focus_tokens:
        best = 0.0
        window = len(focus_tokens)
        for idx in range(max(1, len(spoken_tokens) - window + 1)):
            candidate = " ".join(spoken_tokens[idx : idx + window])
            d = _levenshtein(candidate, focus_str)
            best = max(best, max(0.0, 1.0 - d / max(len(candidate), len(focus_str), 1)))
        focus_sim = best
    else:
        focus_sim = phrase_match

    conf = stt_confidence if (stt_confidence is not None and stt_confidence > 0) else max(0.50, phrase_match)
    focus_component = 0.65 * focus_sim + 0.35 * min(1.0, conf)

    raw_score = (0.60 * phrase_match + 0.40 * focus_component) * 100.0
    score = int(round(max(12.0, min(99.0, raw_score))))
    return score, False


PRAISE_BY_LANG: dict[str, str] = {
    "es": "¡Muy bien!",
    "fr": "Très bien !",
    "de": "Sehr gut!",
    "it": "Molto bene!",
    "pt": "Muito bem!",
    "ja": "いいですね！",
    "ko": "아주 좋아요!",
    "zh": "非常好！",
    "nl": "Heel goed!",
    "pl": "Bardzo dobrze!",
    "ru": "Отлично!",
    "tr": "Çok iyi!",
    "sv": "Mycket bra!",
    "ar": "ممتاز!",
    "hi": "बहुत बढ़िया!",
    "en": "Nice work!",
}


class LessonOrchestrator:
    """Drives the Hybrid Speaking & Writing Course Session state machine (03a–03f + UC-01–UC-13)."""

    def __init__(
        self,
        *,
        meta: dict[str, Any],
        tts: ElevenLabsTTS,
        synthesizer: ElevenLabsSynthesizer | None = None,
        broadcast: Callable[[dict[str, Any]], Coroutine[Any, Any, None]],
        backend_client: BackendLessonClient | None = None,
    ) -> None:
        self.meta = meta
        self.tts = tts
        self.broadcast = broadcast
        self.backend_client = backend_client or BackendLessonClient()
        self.session: AgentSession | None = None
        self.agent: "LessonAgent | None" = None

        self.session_id: str = str(meta.get("sessionId") or "")
        self.user_id: str = str(meta.get("userId") or "")
        self.lesson_id: str = str(meta.get("lessonId") or "")
        self.course_id: str = str(meta.get("courseId") or "")
        self.conversation_id: str = str(meta.get("conversationId") or "")
        self.lesson_title: str = str(meta.get("lessonTitle") or "")
        self.tutor_name: str = str(meta.get("tutorName") or "ZunoAI")
        self.native_lang: str = str(meta.get("nativeLanguage") or "en")
        self.target_lang: str = str(meta.get("targetLanguage") or meta.get("language") or "es")
        self.target_lang_name: str = str(meta.get("targetLanguageName") or self.target_lang.upper())
        self.native_lang_name: str = str(meta.get("nativeLanguageName") or "English")
        self.level: str = str(meta.get("level") or "B1")
        raw_teach_in_target = bool(meta.get("teachInTarget", False))
        self.explanation_lang: str = str(
            meta.get("explanationLanguage") or (self.target_lang if raw_teach_in_target else self.native_lang)
        )
        self.explanation_lang_name: str = str(
            meta.get("explanationLanguageName") or (self.target_lang_name if raw_teach_in_target else self.native_lang_name)
        )
        self.teach_in_target: bool = (
            self.explanation_lang.lower().split("-")[0] == self.target_lang.lower().split("-")[0]
        )
        self.quiet_mode: bool = bool(meta.get("quietMode", False))
        self.speaker_muted: bool = False
        self.keyboard_tip_dismissed: bool = bool(meta.get("keyboardTipDismissed", False))
        self.curriculum: dict[str, Any] = meta.get("curriculum") or {}

        self.target_phrases: list[dict[str, Any]] = list(self.curriculum.get("targetPhrases") or [])
        self.dictation_items: list[dict[str, Any]] = list(self.curriculum.get("dictationItems") or [])
        self.listening_checks: list[dict[str, Any]] = list(self.curriculum.get("listeningChecks") or [])
        self.building_blocks: list[dict[str, Any]] = list(self.curriculum.get("buildingBlocks") or [])
        self.recall_prompts: list[dict[str, Any]] = list(self.curriculum.get("recallPrompts") or [])
        self.roleplay_cfg: dict[str, Any] = dict(self.curriculum.get("roleplay") or {})
        self.roleplay_goals: list[dict[str, Any]] = list(self.roleplay_cfg.get("goals") or [])

        # Stage & cursors
        self.stage: str = "teach_model"
        self.phrase_idx: int = 0
        self.phrase_retries: int = 0
        self.dictation_idx: int = 0
        self.dictation_retries: int = 0
        self.listening_idx: int = 0
        self.listening_retries: int = 0
        self.block_idx: int = 0
        self.block_retries: int = 0
        self.recall_idx: int = 0
        self.recall_retries: int = 0
        self.lock_in_completed_ids: set[str] = set()
        self._active_lock_in: dict[str, Any] | None = None
        self._active_repair: dict[str, Any] | None = None
        self._pending_audio_prompt_turn_id: str | None = None
        self._pending_audio_prompt_text: str = ""
        self._last_user_spoken_turn_id: str = ""
        self._last_user_spoken_text: str = ""
        self._consecutive_noise_count: int = 0
        self._last_noise_alert_at: float = 0.0

        self.completed_goal_ids: set[str] = set()
        self.roleplay_turns: int = 0
        self.wrapping_up: bool = False
        self.completed: bool = False
        self.paused: bool = False

        # Metrics & evaluation accumulators
        self.started_at: float = time.time()
        self._elapsed_offset_sec: int = 0
        self.pronunciation_scores: list[int] = []
        self.writing_scores: list[int] = []
        self.spoken_turns_count: int = 0
        self.written_turns_count: int = 0
        self.lowest_focus: tuple[int, dict[str, Any]] | None = None
        self.revealed_phrases: set[str] = set()
        self.rescue_count: int = 0
        self.phrase_results: dict[str, dict[str, str]] = {}
        self.recast_notes: list[dict[str, str]] = []
        self.writing_notes: list[dict[str, str]] = []

        # Live turn & event sequencing (for sync_state reconnect & checkpoints)
        self.last_tutor_line: str = ""
        self.last_tutor_turn_id: str = ""
        self._turn_seq: int = 0
        self._event_seq: int = 0
        self.last_prompt_text: str = ""
        self.caption_streaming_active: bool = False
        self.suppress_caption: bool = False
        self._streamed_turn_ids: set[str] = set()
        self._active_caption_meta: dict[str, Any] = {}
        self._seen_client_turn_ids: set[str] = set()
        self._turn_history: list[dict[str, Any]] = []
        self._last_stage_event: dict[str, Any] | None = None
        self._translation_cache: dict[str, str] = {}
        self._last_roleplay_user_turn_id: str = ""
        self._last_roleplay_user_modality: str = "spoken"

        self.synthesizer = (
            synthesizer
            or getattr(tts, "synthesizer", None)
            or ElevenLabsSynthesizer(
                voice_id=meta.get("voice"),
                tutor_voice=meta.get("tutorVoice"),
                tutor_id=meta.get("tutorId"),
            )
        )
        self._speech_lock = asyncio.Lock()
        self._genai_client: genai.Client | None = None

        # Restore checkpoint if resuming (UC-13)
        self._resume_checkpoint: dict[str, Any] | None = meta.get("checkpoint") or None
        if isinstance(self._resume_checkpoint, dict):
            self._hydrate_from_checkpoint(self._resume_checkpoint)

    # ── Sequencing, Progress & Checkpoints ───────────────────────────────────

    def _next_seq(self) -> int:
        self._event_seq += 1
        return self._event_seq

    def _next_turn_id(self, prefix: str = "les") -> str:
        self._turn_seq += 1
        return f"{prefix}-{self._turn_seq}-{int(time.time() * 1000)}"

    def _stage_progress(self) -> tuple[int, int, str, int]:
        """Returns (stageNumber 1..4, totalStages=4, stageLabel, progressPct 0..100)."""
        stage = self.stage
        if stage in ("teach_model", "shadow_drill", "dictation", "listening_check", "lock_in"):
            total_s1 = max(1, len(self.target_phrases) + len(self.dictation_items) + len(self.listening_checks))
            done_s1 = self.phrase_idx + self.dictation_idx + self.listening_idx
            pct = min(25, int(round((done_s1 / total_s1) * 25)))
            return 1, 4, "Stage 1 · Learn & Listen", pct
        if stage in ("building_blocks", "register_rewrite"):
            total_s2 = max(1, len(self.building_blocks))
            pct = 25 + min(25, int(round((self.block_idx / total_s2) * 25)))
            return 2, 4, "Stage 2 · Build & Write", pct
        if stage == "active_recall":
            total_s3 = max(1, len(self.recall_prompts))
            pct = 50 + min(25, int(round((self.recall_idx / total_s3) * 25)))
            return 3, 4, "Stage 3 · Active Recall", pct
        total_g = max(1, len(self.roleplay_goals))
        pct = 75 + min(25, int(round((len(self.completed_goal_ids) / total_g) * 25)))
        return 4, 4, "Stage 4 · Roleplay", min(99 if not self.completed else 100, pct)

    def _elapsed_sec(self) -> int:
        return self._elapsed_offset_sec + max(0, int(round(time.time() - self.started_at)))

    def _record_phrase_result(self, phrase: str, status: str, modality: str) -> None:
        if not phrase:
            return
        existing = self.phrase_results.get(phrase)
        if not existing:
            self.phrase_results[phrase] = {"status": status, "modality": modality}
            return
        prev_mod = existing.get("modality", modality)
        merged_mod = prev_mod if prev_mod == modality else "both"
        merged_status = "practice" if (existing.get("status") == "practice" or status == "practice") else "mastered"
        self.phrase_results[phrase] = {"status": merged_status, "modality": merged_mod}

    def _record_turn_history(self, turn_payload: dict[str, Any]) -> None:
        tid = turn_payload.get("id")
        if not tid:
            return
        compact = {
            "id": tid,
            "speaker": turn_payload.get("speaker", "agent"),
            "senderLabel": turn_payload.get("senderLabel", ""),
            "text": turn_payload.get("text", ""),
            "translation": turn_payload.get("translation"),
            "modality": turn_payload.get("modality"),
            "score": turn_payload.get("score"),
            "textHidden": bool(turn_payload.get("textHidden", False)),
            "audioDurationSec": turn_payload.get("audioDurationSec"),
            "actions": list(turn_payload.get("actions") or []),
            "isFinal": bool(turn_payload.get("isFinal", True)),
        }
        for idx, existing in enumerate(self._turn_history):
            if existing.get("id") == tid:
                self._turn_history[idx] = compact
                return
        self._turn_history.append(compact)
        if len(self._turn_history) > 20:
            self._turn_history = self._turn_history[-20:]

    def _patch_turn_history(self, turn_id: str, patch: dict[str, Any]) -> None:
        for existing in self._turn_history:
            if existing.get("id") == turn_id:
                for k in ("senderLabel", "text", "translation", "textHidden", "isFinal", "score", "modality"):
                    if k in patch and patch[k] is not None:
                        existing[k] = patch[k]
                return

    def _hydrate_from_checkpoint(self, cp: dict[str, Any]) -> None:
        snap = cp.get("stateSnapshot") or {}
        self.stage = str(cp.get("stage") or "teach_model")
        self._elapsed_offset_sec = int(cp.get("elapsedSec") or 0)
        if "quietMode" in cp:
            self.quiet_mode = bool(cp.get("quietMode"))
        self.phrase_idx = int(snap.get("phraseIdx") or 0)
        self.dictation_idx = int(snap.get("dictationIdx") or 0)
        self.listening_idx = int(snap.get("listeningIdx") or 0)
        self.block_idx = int(snap.get("blockIdx") or 0)
        self.recall_idx = int(snap.get("recallIdx") or 0)
        self.completed_goal_ids = set(snap.get("completedGoalIds") or [])
        self.roleplay_turns = int(snap.get("roleplayTurns") or 0)
        self.pronunciation_scores = [int(x) for x in (snap.get("speakingScores") or [])]
        self.writing_scores = [int(x) for x in (snap.get("writingScores") or [])]
        self.spoken_turns_count = int(snap.get("spokenTurnsCount") or 0)
        self.written_turns_count = int(snap.get("writtenTurnsCount") or 0)
        self.rescue_count = int(snap.get("rescueCount") or 0)
        self.lock_in_completed_ids = set(snap.get("lockInCompletedIds") or [])
        self.recast_notes = list(snap.get("recastNotes") or [])
        pr_raw = snap.get("phraseResults") or {}
        for k, v in pr_raw.items():
            if isinstance(v, dict):
                self.phrase_results[k] = {
                    "status": str(v.get("status") or "mastered"),
                    "modality": str(v.get("modality") or "spoken"),
                }
            elif isinstance(v, str):
                self.phrase_results[k] = {"status": v, "modality": "spoken"}
        self._turn_history = list(cp.get("recentTurns") or [])[-16:]

    def build_checkpoint_payload(self, status: str = "paused") -> dict[str, Any]:
        stage_num, total_stages, stage_label, progress_pct = self._stage_progress()
        return {
            "userId": self.user_id,
            "lessonId": self.lesson_id,
            "conversationId": self.conversation_id or None,
            "status": status,
            "stage": self.stage,
            "stageNumber": stage_num,
            "totalStages": total_stages,
            "stageLabel": stage_label,
            "progressPct": progress_pct,
            "elapsedSec": self._elapsed_sec(),
            "quietMode": self.quiet_mode,
            "stateSnapshot": {
                "phraseIdx": self.phrase_idx,
                "dictationIdx": self.dictation_idx,
                "listeningIdx": self.listening_idx,
                "blockIdx": self.block_idx,
                "recallIdx": self.recall_idx,
                "completedGoalIds": sorted(self.completed_goal_ids),
                "roleplayTurns": self.roleplay_turns,
                "quietMode": self.quiet_mode,
                "speakingScores": self.pronunciation_scores,
                "writingScores": self.writing_scores,
                "spokenTurnsCount": self.spoken_turns_count,
                "writtenTurnsCount": self.written_turns_count,
                "phraseResults": self.phrase_results,
                "recastNotes": self.recast_notes,
                "rescueCount": self.rescue_count,
                "lockInCompletedIds": sorted(self.lock_in_completed_ids),
                "lastSeq": self._event_seq,
            },
            "recentTurns": self._turn_history[-16:],
        }

    async def persist_checkpoint(self, status: str = "active") -> None:
        if status != "completed":
            return
        if not self.user_id or not self.lesson_id or self.completed:
            return
        payload = self.build_checkpoint_payload(status=status)
        if self.backend_client.enabled:
            asyncio.create_task(self.backend_client.save_checkpoint(payload))

    def _quiet_quick_replies(self) -> list[str]:
        """UC-08 · Short contextual starter chips shown inside Quiet Mode above the composer."""
        replies: list[str] = []
        if self.stage in ("teach_model", "shadow_drill") and self.phrase_idx < len(self.target_phrases):
            item = self.target_phrases[self.phrase_idx]
            phrase = str(item.get("phrase") or "").strip()
            if phrase:
                replies.append(phrase)
            for ch in (item.get("chunks") or []):
                clean = str(ch).strip()
                if clean and clean not in replies:
                    replies.append(clean)
                    break
        elif self.stage == "roleplay":
            active = self._current_roleplay_goal()
            if active:
                for p in self.target_phrases:
                    txt = str(p.get("phrase") or "").strip()
                    if txt and txt not in replies:
                        replies.append(txt)
                    if len(replies) >= 2:
                        break
        elif self.stage in ("building_blocks", "register_rewrite") and self.block_idx < len(self.building_blocks):
            item = self.building_blocks[self.block_idx]
            nw = str(item.get("newWord") or "").strip()
            if nw:
                replies.append(nw)
        return replies[:2]

    @staticmethod
    def _format_stress_label(syllables: str, focus_word: str) -> str:
        parts = [p.strip() for p in (syllables or "").split("·") if p.strip()]
        if len(parts) > 1:
            for idx, part in enumerate(parts):
                letters = "".join(ch for ch in part if ch.isalpha())
                if letters and letters.isupper():
                    prefix = "-" if idx > 0 else ""
                    suffix = "-" if idx < len(parts) - 1 else ""
                    return f"Stress: {prefix}{part}{suffix}"
        return f"Stress: {focus_word}" if focus_word else ""

    async def _broadcast_stage(self, stage_payload: dict[str, Any]) -> None:
        stage_num, total_stages, stage_label, progress_pct = self._stage_progress()
        quick_replies = stage_payload.get("quickReplies")
        if quick_replies is None and self.quiet_mode:
            quick_replies = self._quiet_quick_replies()
        enriched = {
            **stage_payload,
            "type": "lesson_stage",
            "seq": self._next_seq(),
            "stageNumber": stage_num,
            "totalStages": total_stages,
            "stageLabel": stage_label,
            "progressPct": progress_pct,
            "quietMode": self.quiet_mode,
            **({"quickReplies": quick_replies} if quick_replies else {}),
        }
        self._last_stage_event = enriched
        await self.broadcast(enriched)
        await self.persist_checkpoint(status="active")

    async def _emit_lesson_turn(
        self,
        *,
        speaker: str,
        sender_label: str,
        text: str,
        translation: str | None = None,
        actions: list[str] | None = None,
        turn_id: str | None = None,
        is_final: bool = True,
        modality: str | None = None,
        score: int | None = None,
        text_hidden: bool = False,
        audio_duration_sec: float | None = None,
        word_lookup_enabled: bool = True,
        feedback_banner: dict[str, str] | None = None,
    ) -> str:
        tid = turn_id or self._next_turn_id("agent" if speaker == "agent" else "user")
        if speaker == "agent":
            self.last_tutor_turn_id = tid
        payload: dict[str, Any] = {
            "type": "lesson_turn",
            "seq": self._next_seq(),
            "id": tid,
            "speaker": speaker,
            "senderLabel": sender_label,
            "text": text,
            "translation": translation,
            "actions": actions or [],
            "isFinal": is_final,
            "modality": modality or ("spoken" if speaker == "user" else "spoken"),
            "textHidden": text_hidden,
            "wordLookupEnabled": word_lookup_enabled and (speaker == "agent") and (not text_hidden),
        }
        if score is not None:
            payload["score"] = score
        if audio_duration_sec is not None:
            payload["audioDurationSec"] = audio_duration_sec
        if feedback_banner is not None:
            payload["feedbackBanner"] = feedback_banner
        self._record_turn_history(payload)
        await self.broadcast(payload)
        return tid

    async def _emit_turn_update(self, turn_id: str, **fields: Any) -> None:
        payload: dict[str, Any] = {"type": "lesson_turn_update", "seq": self._next_seq(), "id": turn_id}
        payload.update({k: v for k, v in fields.items() if v is not None})
        self._patch_turn_history(turn_id, payload)
        await self.broadcast(payload)

    async def on_agent_caption(self, segment_id: str, text: str, is_final: bool) -> None:
        if self.suppress_caption:
            return
        clean = strip_lang_tags(text).strip()
        if not clean:
            return
        if self.stage == "roleplay":
            ai_role = self.roleplay_cfg.get("aiRole") or self.tutor_name
            base_label = f"{ai_role} · {self.tutor_name}" if self.tutor_name.lower() not in ai_role.lower() else ai_role
            actions = ["listen_normal", "translate"]
            translation = None
        else:
            base_label = self.tutor_name
            meta = self._active_caption_meta or {}
            actions = list(meta.get("actions") or ["listen_normal", "listen_slow"])
            translation = meta.get("translation") if is_final else None

        sender_label = base_label if is_final else f"{base_label} · Speaking"
        if segment_id not in self._streamed_turn_ids:
            self._streamed_turn_ids.add(segment_id)
            self.last_tutor_turn_id = segment_id
            if self.stage == "roleplay":
                self.last_tutor_line = clean
            payload = {
                "type": "lesson_turn",
                "seq": self._next_seq(),
                "id": segment_id,
                "speaker": "agent",
                "senderLabel": sender_label,
                "text": clean,
                "translation": translation,
                "actions": actions,
                "isFinal": is_final,
                "modality": "spoken",
                "textHidden": False,
                "wordLookupEnabled": True,
            }
            self._record_turn_history(payload)
            await self.broadcast(payload)
        else:
            if self.stage == "roleplay" or is_final:
                self.last_tutor_line = clean
            await self._emit_turn_update(
                segment_id,
                senderLabel=sender_label,
                text=clean,
                translation=translation,
                isFinal=is_final,
            )

        if is_final:
            self._active_caption_meta = {}

    async def broadcast_state_snapshot(self, last_seq: int = 0) -> None:
        """Handles `sync_state` after transient WebRTC reconnection so client never misses a beat."""
        if self._last_stage_event is not None:
            await self.broadcast(self._last_stage_event)
        for turn in self._turn_history[-12:]:
            await self.broadcast({
                "type": "lesson_turn",
                "seq": self._next_seq(),
                **turn,
            })

    async def set_input_mode(self, mode: str, mic_muted: bool, speaker_muted: bool | None = None) -> None:
        """Handles UC-08 Quiet / Commute Mode switches cleanly mid-lesson."""
        was_quiet = self.quiet_mode
        self.quiet_mode = (mode == "quiet") or bool(mic_muted and mode == "quiet")
        if speaker_muted is not None:
            self.speaker_muted = bool(speaker_muted)
        if self.quiet_mode != was_quiet and self._last_stage_event is not None:
            updated = dict(self._last_stage_event)
            updated["quietMode"] = self.quiet_mode
            if self.quiet_mode:
                updated["inputMode"] = "quiet"
                updated["quickReplies"] = self._quiet_quick_replies()
                updated["composer"] = updated.get("composer") or {
                    "visible": True,
                    "autoFocus": False,
                    "placeholder": "Reply by text while muted…",
                    "submitLabel": "Send",
                }
            else:
                updated.pop("quickReplies", None)
            await self._broadcast_stage(updated)

    def _roleplay_goals_payload(self) -> list[dict[str, Any]]:
        goals = self.roleplay_goals or [{"id": "goal_1", "label": "Complete task", "description": "Complete the conversation"}]
        first_incomplete_found = False
        result: list[dict[str, Any]] = []
        for idx, g in enumerate(goals):
            gid = str(g.get("id") or f"goal_{idx + 1}")
            done = gid in self.completed_goal_ids
            is_current = False
            if not done and not first_incomplete_found:
                is_current = True
                first_incomplete_found = True
            sample = ""
            if idx < len(self.target_phrases):
                sample = str(self.target_phrases[idx].get("phrase") or "")
            elif self.target_phrases:
                sample = str(self.target_phrases[-1].get("phrase") or "")
            result.append({
                "id": gid,
                "index": idx + 1,
                "label": str(g.get("label") or f"Goal {idx + 1}"),
                "description": str(g.get("description") or g.get("label") or ""),
                "samplePhrase": sample,
                "preferredModality": str(g.get("preferredModality") or "any"),
                "completed": done,
                "current": is_current,
            })
        return result

    def _current_roleplay_goal(self) -> dict[str, Any] | None:
        for g in self.roleplay_goals:
            if g.get("id") not in self.completed_goal_ids:
                return g
        return None

    def _current_goal_progress(self) -> tuple[int, int]:
        total = max(1, len(self.roleplay_goals))
        done = len(self.completed_goal_ids)
        return min(total, done + 1), total

    @property
    def model_speed(self) -> float:
        return 0.92 if self.level in ("A1", "A2") else 1.0

    def _genai(self) -> genai.Client:
        if self._genai_client is None:
            api_key = os.environ.get("GEMINI_API_KEY") or os.environ.get("GOOGLE_API_KEY")
            self._genai_client = genai.Client(
                api_key=api_key,
                http_options=types.HttpOptions(api_version="v1beta"),
            )
        return self._genai_client

    async def _quick_llm_json(self, prompt: str) -> dict[str, Any]:
        def _call() -> dict[str, Any]:
            resp = self._genai().models.generate_content(
                model="gemini-2.5-flash",
                contents=prompt,
                config=types.GenerateContentConfig(
                    temperature=0.1,
                    response_mime_type="application/json",
                ),
            )
            return json.loads(resp.text or "{}")

        try:
            return await asyncio.to_thread(_call)
        except Exception as e:
            logger.warning(f"Quick LLM check fallback: {e}")
            return {}

    async def _speak(
        self,
        text: str,
        *,
        display_text: str | None = None,
        speed: float = 1.0,
        allow_interruptions: bool = True,
        record_as_tutor_line: bool = False,
        mask_caption: bool = False,
    ) -> None:
        """Synthesizes an utterance via ElevenLabs; suppresses LiveCaptionTextOutput when mask_caption=True."""
        spoken_text = strip_lang_tags(text).strip()
        if not self.session or not spoken_text:
            return
        async with self._speech_lock:
            clean_display = strip_lang_tags(display_text or spoken_text).strip()
            self.last_prompt_text = spoken_text

            if record_as_tutor_line and not mask_caption:
                self.last_tutor_line = clean_display
                await self.broadcast({
                    "type": "transcript",
                    "speaker": "agent",
                    "text": clean_display,
                    "is_final": True,
                })

            prev_suppress = self.suppress_caption
            if mask_caption:
                self.suppress_caption = True
            try:
                audio_stream = synthesize_speech(self.synthesizer, spoken_text, speed=speed)
                handle = self.session.say(
                    "" if mask_caption else clean_display,
                    audio=audio_stream,
                    allow_interruptions=allow_interruptions,
                    add_to_chat_ctx=False,
                )
                try:
                    await handle.wait_for_playout()
                except Exception as e:
                    logger.debug(f"Speech interrupted or cancelled: {e}")
            finally:
                self.suppress_caption = prev_suppress

    def _set_endpointing_delay(self, delay_sec: float) -> None:
        if not self.session:
            return
        try:
            if hasattr(self.session, "_opts") and hasattr(self.session._opts, "min_endpointing_delay"):
                # Slightly wider pause for A1/A2 learners
                boost = 0.25 if self.level == "A1" else (0.15 if self.level == "A2" else 0.0)
                self.session._opts.min_endpointing_delay = delay_sec + boost
        except Exception:
            pass

    def _teach_card_payload(self, item: dict[str, Any], include_setup: bool = True, goal_label: str = "") -> dict[str, Any]:
        return {
            "kind": "teach_card",
            "setupPrompt": item.get("setupNative", "") if include_setup else "",
            "phrase": item.get("phrase", ""),
            "translation": item.get("translation", ""),
            "focusWord": item.get("focusWord", ""),
            "syllables": item.get("syllables", ""),
            "cue": item.get("pronunciationCue", ""),
            "chunks": item.get("chunks") or [],
            "goalLabel": goal_label,
        }

    # ── Stage Entry & Progression ────────────────────────────────────────────

    async def start(self) -> None:
        if self._resume_checkpoint:
            # Replay restored turns cleanly so Android conversation view hydrates immediately
            for turn in self._turn_history[-8:]:
                await self.broadcast({"type": "lesson_turn", "seq": self._next_seq(), **turn})
            target_stage = self.stage
            self._resume_checkpoint = None
            if target_stage == "roleplay":
                await self._enter_roleplay(is_resume=True)
                return
            if target_stage == "active_recall" and self.recall_idx < len(self.recall_prompts):
                await self._enter_active_recall(self.recall_idx)
                return
            if target_stage in ("building_blocks", "register_rewrite") and self.block_idx < len(self.building_blocks):
                await self._enter_building_blocks(self.block_idx)
                return
            if target_stage == "listening_check" and self.listening_idx < len(self.listening_checks):
                await self._enter_listening_check(self.listening_idx)
                return
            if target_stage == "dictation" and self.dictation_idx < len(self.dictation_items):
                await self._enter_dictation(self.dictation_idx)
                return
            if self.phrase_idx < len(self.target_phrases):
                # Always re-speak the phrase before expecting the learner to repeat
                await self._enter_teach_model(self.phrase_idx)
                return

        if self.target_phrases:
            await self._enter_teach_model(0)
        elif self.dictation_items:
            await self._enter_dictation(0)
        elif self.building_blocks:
            await self._enter_building_blocks(0)
        elif self.recall_prompts:
            await self._enter_active_recall(0)
        else:
            await self._enter_roleplay()

    async def _enter_teach_model(self, idx: int) -> None:
        self.stage = "teach_model"
        self.phrase_idx = idx
        self.phrase_retries = 0
        self._set_endpointing_delay(0.6)

        item = self.target_phrases[idx]
        total = len(self.target_phrases)
        setup = item.get("setupNative") or f"First, listen to phrase {idx + 1}:"
        phrase = item.get("phrase", "")
        translation = item.get("translation", "")
        focus_word = item.get("focusWord", "")
        syllables = str(item.get("syllables") or "")
        stress_note = self._format_stress_label(syllables, focus_word) or (item.get("pronunciationCue") or "")

        await self._broadcast_stage({
            "stage": "teach_model",
            "inputMode": "quiet" if self.quiet_mode else "speak_or_type",
            "pill": {
                "icon": "book-open",
                "role": "Learn",
                "goal": f"Phrase {idx + 1} of {total}",
                "contextNote": stress_note,
            },
            "card": self._teach_card_payload(item, include_setup=True, goal_label=stress_note),
            "recallPrompt": None,
            "composer": None,
            "rescueChips": [],
        })
        if not self.teach_in_target and setup:
            await self._emit_lesson_turn(
                speaker="agent",
                sender_label=f"{self.tutor_name} · Speaking",
                text=setup,
                actions=[],
                word_lookup_enabled=False,
            )
        await self._emit_lesson_turn(
            speaker="agent",
            sender_label=self.tutor_name if (not self.teach_in_target and setup) else f"{self.tutor_name} · Speaking",
            text=f"“{phrase}”",
            translation=None if self.teach_in_target else translation,
            actions=["listen_normal", "listen_slow"],
            word_lookup_enabled=True,
        )

        spoken = f"{setup} {phrase}".strip() if (not self.teach_in_target and setup) else phrase
        await self._speak(spoken, display_text=spoken, speed=self.model_speed, mask_caption=True)

        if self.stage == "teach_model" and self.phrase_idx == idx and not self.completed and not self.paused:
            await self._enter_shadow_drill(idx)

    async def _enter_shadow_drill(self, idx: int) -> None:
        self.stage = "shadow_drill"
        self.phrase_idx = idx
        self._set_endpointing_delay(0.8)
        item = self.target_phrases[idx]
        focus_word = item.get("focusWord", "")
        stress_note = "Type to practice" if self.quiet_mode else "Say aloud or tap chunk"

        await self._broadcast_stage({
            "stage": "shadow_drill",
            "inputMode": "quiet" if self.quiet_mode else "speak_or_type",
            "pill": {
                "icon": "waveform",
                "role": "Shadow",
                "goal": "Pronunciation drill" if not self.quiet_mode else "Quiet practice",
                "contextNote": stress_note,
            },
            "card": self._teach_card_payload(item, include_setup=False, goal_label=stress_note),
            "recallPrompt": None,
            "composer": {
                "visible": self.quiet_mode,
                "autoFocus": False,
                "placeholder": "Type the phrase to practice…",
                "submitLabel": "Send",
            },
            "rescueChips": ["next_step"],
        })
        if self.last_tutor_turn_id:
            await self._emit_turn_update(self.last_tutor_turn_id, senderLabel=self.tutor_name)
        if not self.teach_in_target:
            cue_text = (
                "Your turn — type the phrase below to practice."
                if self.quiet_mode
                else "Your turn — say it aloud or tap a chunk to hear it slowly."
            )
            await self._emit_lesson_turn(
                speaker="agent",
                sender_label=self.tutor_name,
                text=cue_text,
                actions=[],
                word_lookup_enabled=False,
            )

    async def _advance_after_phrase(self) -> None:
        next_idx = self.phrase_idx + 1
        # After Phrase 1, interleave 1 Listen & Type Dictation drill (UC-01) if present
        if self.phrase_idx == 0 and self.dictation_idx < len(self.dictation_items):
            await self._enter_dictation(self.dictation_idx)
            return
        if next_idx < len(self.target_phrases):
            await self._enter_teach_model(next_idx)
        elif self.listening_idx < len(self.listening_checks):
            await self._enter_listening_check(self.listening_idx)
        elif self.building_blocks:
            await self._enter_building_blocks(0)
        elif self.recall_prompts:
            await self._enter_active_recall(0)
        else:
            await self._enter_roleplay()

    async def _enter_dictation(self, idx: int) -> None:
        """UC-01 · Listen & Type (Dictation Drill): audio prompt with text hidden until submit or Reveal text."""
        self.stage = "dictation"
        self.dictation_idx = idx
        self.dictation_retries = 0
        self._set_endpointing_delay(1.2)

        item = self.dictation_items[idx]
        audio_text = str(item.get("audioText") or "")
        prompt_native = str(item.get("promptNative") or "Listen carefully, then type the exact sentence you heard.")
        est_duration = max(2.0, round(len(audio_text.split()) * 0.45, 1))
        self._pending_audio_prompt_text = audio_text

        await self._broadcast_stage({
            "stage": "dictation",
            "inputMode": "write_required",
            "pill": {
                "icon": "keyboard",
                "role": "Listen & Write",
                "goal": "Dictation",
                "contextNote": "Exact spelling",
            },
            "card": {
                "kind": "dictation_card",
                "prompt": prompt_native,
                "placeholder": f"Type what {self.tutor_name} said…",
                "audioDurationSec": est_duration,
            },
            "recallPrompt": None,
            "composer": {
                "visible": True,
                "autoFocus": True,
                "placeholder": f"Type what {self.tutor_name} said…",
                "submitLabel": "Send",
            },
            "rescueChips": ["listen_normal", "listen_slow", "reveal_text"],
        })

        # Emit audio-only masked bubble (ZERO spoiler over the wire!)
        self._pending_audio_prompt_turn_id = await self._emit_lesson_turn(
            speaker="agent",
            sender_label=f"{self.tutor_name} · Audio prompt (text hidden)",
            text="",
            modality="audio_prompt",
            text_hidden=True,
            audio_duration_sec=est_duration,
            actions=["listen_normal", "listen_slow", "reveal_text"],
            word_lookup_enabled=False,
        )
        await self._emit_lesson_turn(
            speaker="agent",
            sender_label=self.tutor_name,
            text=prompt_native,
            actions=[],
            word_lookup_enabled=False,
        )

        # Play audio WITHOUT emitting caption text
        await self._speak(audio_text, speed=self.model_speed, mask_caption=True)

    async def _advance_after_dictation(self) -> None:
        self.dictation_idx += 1
        next_phrase = self.phrase_idx + 1
        if next_phrase < len(self.target_phrases):
            await self._enter_teach_model(next_phrase)
        elif self.listening_idx < len(self.listening_checks):
            await self._enter_listening_check(self.listening_idx)
        elif self.building_blocks:
            await self._enter_building_blocks(0)
        elif self.recall_prompts:
            await self._enter_active_recall(0)
        else:
            await self._enter_roleplay()

    async def _enter_listening_check(self, idx: int) -> None:
        """UC-02 · Listening Comprehension -> Short Written Answer."""
        self.stage = "listening_check"
        self.listening_idx = idx
        self.listening_retries = 0
        self._set_endpointing_delay(1.4)

        item = self.listening_checks[idx]
        clip_text = str(item.get("clipText") or "")
        speaker_role = str(item.get("speakerRole") or self.tutor_name)
        question_native = str(item.get("questionNative") or "Write a short answer based on what you heard.")
        est_duration = max(2.5, round(len(clip_text.split()) * 0.45, 1))
        self._pending_audio_prompt_text = clip_text

        await self._broadcast_stage({
            "stage": "listening_check",
            "inputMode": "write_required",
            "pill": {
                "icon": "volume",
                "role": "Listening check",
                "goal": "Comprehension",
                "contextNote": "From audio",
            },
            "card": {
                "kind": "listening_check_card",
                "speakerRole": speaker_role,
                "question": question_native,
                "placeholder": f"Type your answer in {self.target_lang_name}…",
                "audioDurationSec": est_duration,
            },
            "recallPrompt": None,
            "composer": {
                "visible": True,
                "autoFocus": True,
                "placeholder": f"Type your answer in {self.target_lang_name}…",
                "submitLabel": "Send",
            },
            "rescueChips": ["listen_normal", "listen_slow", "hint", "reveal_text"],
        })

        self._pending_audio_prompt_turn_id = await self._emit_lesson_turn(
            speaker="agent",
            sender_label=f"{speaker_role} · Audio clip (text hidden)",
            text="",
            modality="audio_prompt",
            text_hidden=True,
            audio_duration_sec=est_duration,
            actions=["listen_normal", "listen_slow", "reveal_text"],
            word_lookup_enabled=False,
        )
        await self._emit_lesson_turn(
            speaker="agent",
            sender_label=self.tutor_name,
            text=question_native,
            actions=["hint"],
            word_lookup_enabled=False,
        )

        await self._speak(clip_text, speed=self.model_speed, mask_caption=True)

    async def _advance_after_listening_check(self) -> None:
        self.listening_idx += 1
        if self.listening_idx < len(self.listening_checks):
            await self._enter_listening_check(self.listening_idx)
        elif self.building_blocks:
            await self._enter_building_blocks(0)
        elif self.recall_prompts:
            await self._enter_active_recall(0)
        else:
            await self._enter_roleplay()

    async def _enter_lock_in(self, phrase_item: dict[str, Any]) -> None:
        """UC-05 · Speak -> Write Lock-In (masks word in prior spoken bubble, asks user to write from memory)."""
        lock_in = phrase_item.get("lockInWord") or {}
        target_word = str(lock_in.get("target") or "").strip()
        meaning_native = str(lock_in.get("meaningNative") or "").strip()
        if not target_word:
            await self._advance_after_phrase()
            return

        self.stage = "lock_in"
        self._active_lock_in = {
            "phrase_id": phrase_item.get("id") or phrase_item.get("phrase"),
            "target": target_word,
            "meaning": meaning_native,
            "retries": 0,
        }

        # Dynamically mask the target word in the learner's previous spoken bubble to eliminate spoilers!
        if self._last_user_spoken_turn_id and self._last_user_spoken_text:
            masked_text, masked_ranges = mask_word_in_text(self._last_user_spoken_text, target_word)
            if masked_ranges:
                await self._emit_turn_update(
                    self._last_user_spoken_turn_id,
                    text=masked_text,
                    maskedRanges=masked_ranges,
                )

        prompt_text = (
            f'Spot-on pronunciation! Quick lock-in: write the {self.target_lang_name} word for “{meaning_native}”.'
            if meaning_native
            else f"Spot-on pronunciation! Quick lock-in: write the key word from memory."
        )
        placeholder = f'Type “{meaning_native}” in {self.target_lang_name}…' if meaning_native else "Type the word from memory…"

        await self._broadcast_stage({
            "stage": "lock_in",
            "inputMode": "write_required",
            "pill": {
                "icon": "keyboard",
                "role": "Lock-in",
                "goal": "Recall spelling",
                "contextNote": "From memory",
            },
            "card": {
                "kind": "lock_in_card",
                "meaningNative": meaning_native,
                "prompt": prompt_text,
                "placeholder": placeholder,
            },
            "recallPrompt": None,
            "composer": {
                "visible": True,
                "autoFocus": True,
                "placeholder": placeholder,
                "submitLabel": "Send",
            },
            "rescueChips": ["listen_normal", "hint"],
        })
        await self._emit_lesson_turn(
            speaker="agent",
            sender_label=self.tutor_name,
            text=prompt_text,
            actions=[],
            word_lookup_enabled=False,
        )
        await self._speak(prompt_text, speed=1.0, mask_caption=True)

    async def _enter_building_blocks(self, idx: int) -> None:
        """03c Pattern Swap + UC-03 Cloze + UC-04 Word-Order + UC-06 Register Rewrite."""
        item = self.building_blocks[idx]
        ex_type = str(item.get("exerciseType") or "pattern_swap")
        self.stage = "register_rewrite" if ex_type == "register_rewrite" else "building_blocks"
        self.block_idx = idx
        self.block_retries = 0
        self._set_endpointing_delay(1.4)

        prompt_native = item.get("promptNative", "")
        new_word = item.get("newWord", "")
        meaning = item.get("meaning", "")
        clean_meaning = strip_parenthetical_notes(meaning) or meaning
        stem_hint = item.get("stemHint", "")

        if ex_type == "cloze" and item.get("options"):
            card = {
                "kind": "cloze_card",
                "prompt": prompt_native,
                "template": item.get("clozeTemplate") or stem_hint,
                "translation": item.get("clozeTranslation") or "",
                "options": list(item.get("options") or []),
            }
            pill = {"icon": "sparkles", "role": "Build", "goal": "Fill the gap", "contextNote": "Preposition"}
            composer = {
                "visible": self.quiet_mode,
                "autoFocus": False,
                "placeholder": "Or type the missing words…",
                "submitLabel": "Send",
            }
            input_mode = "quiet" if self.quiet_mode else "speak_or_type"
        elif ex_type == "word_order" and item.get("tiles"):
            card = {
                "kind": "word_order_card",
                "prompt": prompt_native,
                "template": item.get("clozeTemplate") or stem_hint,
                "tiles": list(item.get("tiles") or []),
            }
            pill = {"icon": "sparkles", "role": "Syntax", "goal": "Word order", "contextNote": "Tap tiles in order"}
            composer = {
                "visible": self.quiet_mode,
                "autoFocus": False,
                "placeholder": "Or type the full sentence…",
                "submitLabel": "Send",
            }
            input_mode = "write_required"
        elif ex_type == "register_rewrite":
            openers = list(item.get("registerOpeners") or [])
            card = {
                "kind": "register_rewrite_card",
                "prompt": prompt_native,
                "openers": openers,
            }
            pill = {"icon": "sparkles", "role": "Register", "goal": "Casual → Polite", "contextNote": "Add opener"}
            composer = {
                "visible": True,
                "autoFocus": True,
                "placeholder": f"Rewrite politely in {self.target_lang_name}…",
                "submitLabel": "Send",
                "starterChips": openers,
            }
            input_mode = "write_required"
        else:
            card = {
                "kind": "scaffold_card",
                "prompt": prompt_native,
                "newWord": new_word,
                "meaning": clean_meaning,
                "stemHint": stem_hint,
            }
            pill = {"icon": "sparkles", "role": "Build", "goal": "Pattern swap", "contextNote": "Say aloud"}
            composer = {
                "visible": self.quiet_mode,
                "autoFocus": False,
                "placeholder": f"Type your {self.target_lang_name} sentence…",
                "submitLabel": "Send",
            }
            input_mode = "quiet" if self.quiet_mode else "speak_or_type"

        await self._broadcast_stage({
            "stage": self.stage,
            "inputMode": input_mode,
            "pill": pill,
            "card": card,
            "recallPrompt": None,
            "composer": composer,
            "rescueChips": ["hint", "reveal", "slow"],
        })
        if self.caption_streaming_active:
            self._active_caption_meta = {"actions": ["hint", "reveal"]}
        else:
            await self._emit_lesson_turn(
                speaker="agent",
                sender_label=self.tutor_name,
                text=prompt_native,
                actions=["hint", "reveal"],
            )

        if ex_type == "pattern_swap" and not self.teach_in_target and clean_meaning and new_word:
            clean_prompt = ensure_terminal_punct(prompt_native)
            await self._speak(
                f"{clean_prompt} Here is the word for {clean_meaning}: {new_word}.",
                display_text=f"{clean_prompt} The word for {clean_meaning} is {new_word}.",
                speed=self.model_speed,
            )
        else:
            await self._speak(prompt_native, speed=1.0)

    async def _advance_after_block(self) -> None:
        next_idx = self.block_idx + 1
        if next_idx < len(self.building_blocks):
            await self._enter_building_blocks(next_idx)
        elif self.recall_prompts:
            await self._enter_active_recall(0)
        else:
            await self._enter_roleplay()

    async def _enter_active_recall(self, idx: int) -> None:
        self.stage = "active_recall"
        self.recall_idx = idx
        self.recall_retries = 0
        self._set_endpointing_delay(1.4)

        item = self.recall_prompts[idx]
        cue = ensure_terminal_punct(item.get("situationNative", ""))
        targets = item.get("expectedTargets") or []
        blank_lengths = _compute_blank_lengths(targets[0] if targets else "")

        await self._broadcast_stage({
            "stage": "active_recall",
            "inputMode": "quiet" if self.quiet_mode else "speak_or_type",
            "pill": {
                "icon": "rotate-ccw",
                "role": "Recall",
                "goal": "From memory",
                "contextNote": "Target hidden",
            },
            "card": None,
            "recallPrompt": {
                "eyebrow": f"Speak or type in {self.target_lang_name}",
                "cue": cue,
                "blankLengths": blank_lengths,
            },
            "composer": {
                "visible": self.quiet_mode,
                "autoFocus": False,
                "placeholder": f"Type from memory in {self.target_lang_name}…",
                "submitLabel": "Send",
            },
            "rescueChips": ["first_word", "reveal", "slow"],
        })
        if self.caption_streaming_active:
            self._active_caption_meta = {"actions": ["first_word", "reveal"]}
        else:
            await self._emit_lesson_turn(
                speaker="agent",
                sender_label=self.tutor_name,
                text=cue,
                actions=["first_word", "reveal"],
            )

        await self._speak(cue, speed=1.0)

    async def _advance_after_recall(self) -> None:
        next_idx = self.recall_idx + 1
        if next_idx < len(self.recall_prompts):
            await self._enter_active_recall(next_idx)
        else:
            await self._enter_roleplay()

    async def _enter_roleplay(self, *, is_resume: bool = False) -> None:
        self.stage = "roleplay"
        self._set_endpointing_delay(1.0)

        ai_role = self.roleplay_cfg.get("aiRole") or "Conversation partner"
        active_goal = self._current_roleplay_goal() or {"id": "goal_1", "label": "Complete task", "preferredModality": "any"}
        goal_num, total_goals = self._current_goal_progress()
        pref_mod = str(active_goal.get("preferredModality") or "any")
        write_goal = pref_mod == "write" or self.quiet_mode

        await self._broadcast_stage({
            "stage": "roleplay",
            "inputMode": "write_required" if pref_mod == "write" else ("quiet" if self.quiet_mode else "speak_or_type"),
            "pill": {
                "icon": "users",
                "role": ai_role,
                "goal": f"Goal {goal_num} of {total_goals} · {active_goal.get('label', '')}".strip(" ·"),
                "contextNote": "Type detail" if pref_mod == "write" else ("Quiet mode" if self.quiet_mode else "Speak in character"),
            },
            "card": None,
            "recallPrompt": None,
            "roleplayGoals": self._roleplay_goals_payload(),
            "composer": {
                "visible": write_goal,
                "autoFocus": pref_mod == "write",
                "placeholder": "Type exact detail…" if pref_mod == "write" else f"Reply in {self.target_lang_name}…",
                "submitLabel": "Send",
            },
            "rescueChips": ["hint", "translate", "slow"],
        })

        if self.session and self.agent:
            await self.agent.activate_roleplay_instructions()
            if is_resume:
                self.session.generate_reply(
                    instructions=(
                        f"Welcome the learner back briefly and continue the roleplay in {self.target_lang_name} as '{ai_role}'. "
                        f"Invite them toward their active goal: '{active_goal.get('description', active_goal.get('label', ''))}'."
                    )
                )
            else:
                self.session.generate_reply(
                    instructions=(
                        f"Start the roleplay scene in {self.target_lang_name} as '{ai_role}'. "
                        f"Speak 1–2 short natural sentences in character to open the conversation and invite Goal {goal_num} "
                        f"('{active_goal.get('description', active_goal.get('label', ''))}'). Do NOT mark Goal 1 complete yet."
                    )
                )

    # ── Unified Input Handlers (Spoken & Written) ────────────────────────────

    async def handle_text_turn(self, client_turn_id: str, text: str, source: str = "typed") -> None:
        """Handles typed answers, cloze/syntax tiles, quiet mode replies, native questions, and roleplay text."""
        if self.completed or self.wrapping_up:
            return
        clean = (text or "").strip()
        if not clean:
            return
        if client_turn_id and client_turn_id in self._seen_client_turn_ids:
            return
        if client_turn_id:
            self._seen_client_turn_ids.add(client_turn_id)

        if self.session:
            try:
                self.session.interrupt()
            except Exception:
                pass

        self._consecutive_noise_count = 0

        if self.stage == "teach_model":
            self.stage = "shadow_drill"

        # Check native rescue question in EVERY stage including roleplay (UC-09)
        intent = await self._classify_learner_intent(clean)
        if intent == "question":
            await self._answer_bilingual_question(clean, modality="written")
            return

        if self.stage == "roleplay":
            await self._handle_roleplay_text_turn(clean, source)
            return

        await self._route_structured_turn(clean, modality="written", confidence=1.0, source=source)

    async def handle_structured_user_turn(self, transcript: str, confidence: float | None) -> None:
        if self.completed or self.wrapping_up:
            return
        if self.stage == "teach_model":
            self.stage = "shadow_drill"

        intent = await self._classify_learner_intent(transcript)
        if intent == "repeat":
            await self.handle_client_action("listen_normal")
            return
        if intent == "slow":
            await self.handle_client_action("listen_slow")
            return
        if intent == "hint":
            action = "first_word" if self.stage == "active_recall" else "hint"
            await self.handle_client_action(action)
            return
        if intent == "question":
            await self._answer_bilingual_question(transcript, modality="spoken")
            return

        await self._route_structured_turn(transcript, modality="spoken", confidence=confidence, source="spoken")

    async def _route_structured_turn(
        self,
        text: str,
        *,
        modality: str,
        confidence: float | None,
        source: str,
    ) -> None:
        if self.stage == "shadow_drill":
            await self._handle_shadow_turn(text, confidence, modality=modality)
        elif self.stage == "dictation":
            await self._handle_dictation_turn(text, modality=modality)
        elif self.stage == "listening_check":
            await self._handle_listening_check_turn(text, modality=modality)
        elif self.stage == "lock_in":
            await self._handle_lock_in_turn(text)
        elif self.stage in ("building_blocks", "register_rewrite"):
            await self._handle_building_blocks_turn(text, confidence, modality=modality, source=source)
        elif self.stage == "active_recall":
            await self._handle_recall_turn(text, confidence, modality=modality)
        elif self.stage == "quick_repair":
            await self._handle_quick_repair_turn(text, modality=modality)

    async def _handle_noise_input(self, focus_word: str = "") -> None:
        """UC-12 · Adaptive Fallback: zero penalty on noisy/unclear audio; after 2 consecutive hits suggest text."""
        self._consecutive_noise_count += 1
        now = time.time()
        if self._consecutive_noise_count >= 2 and (now - self._last_noise_alert_at) >= 30.0:
            self._consecutive_noise_count = 0
            self._last_noise_alert_at = now
            await self.broadcast({
                "type": "audio_alert",
                "seq": self._next_seq(),
                "kind": "noise_detected",
                "message": "Background noise detected — audio was unclear",
                "actions": ["switch_to_text", "listen_slow", "retry_speaking"],
            })
            tip = "No worries if you're somewhere noisy — switch this turn to text or slow it down."
            await self._emit_lesson_turn(
                speaker="agent",
                sender_label=self.tutor_name,
                text=tip,
                actions=[],
                word_lookup_enabled=False,
            )
            await self._speak(tip, speed=1.0, mask_caption=True)
            return

        await self.broadcast({
            "type": "pronunciation_eval",
            "score": 0,
            "passed": False,
            "focusWord": focus_word,
            "feedbackText": "Background noise detected — try speaking closer or switch to text",
            "showChunks": False,
        })

    # ── Stage Evaluators ─────────────────────────────────────────────────────

    async def _classify_learner_intent(self, transcript: str) -> str:
        low = transcript.strip().lower()
        if not low:
            return "attempt"
        if any(cue in low for cue in REPEAT_CUES):
            return "repeat"
        if any(cue in low for cue in SLOW_CUES):
            return "slow"
        if any(cue in low for cue in HINT_CUES):
            return "hint"
        if not self.teach_in_target:
            looks_like_question = (
                any(cue in low for cue in NATIVE_QUESTION_CUES)
                or (
                    "?" in low
                    and any(
                        w in low.split()
                        for w in (
                            "what", "why", "how", "when", "does", "do", "is", "can", "mean", "means",
                            "qué", "que", "cómo", "como", "por", "cuál", "cual", "quién", "quien", "dónde", "donde",
                        )
                    )
                )
            )
            if looks_like_question:
                res = await self._quick_llm_json(
                    f"The learner is in a {self.target_lang_name} lesson (teaching language: {self.explanation_lang_name}). "
                    f"Current target phrase: '{self._current_target_phrase()}'. "
                    f"Learner said: '{transcript}'. "
                    'Is this a question/request to the tutor in their teaching language, or an attempt at the target phrase? '
                    'Return JSON: {"intent": "question" | "attempt"}'
                )
                if str(res.get("intent") or "").lower() == "question":
                    return "question"
        return "attempt"

    async def _answer_bilingual_question(self, question_text: str, *, modality: str = "spoken") -> None:
        """UC-09 · Native Rescue: answers without incrementing retries or rescue_count, offers phrase + stress + Save."""
        await self._emit_lesson_turn(
            speaker="user",
            sender_label="You · Typed" if modality == "written" else "You",
            text=question_text,
            modality=modality,
        )
        current_target = self._current_target_phrase()
        res = await self._quick_llm_json(
            f"You are {self.tutor_name}, a warm bilingual {self.target_lang_name} tutor teaching in {self.explanation_lang_name} "
            f"(level {self.level}). Current lesson prompt/phrase: '{current_target}'. "
            f"Learner asked: '{question_text}'. "
            f"Give a concise 1-sentence answer in {self.explanation_lang_name} AND if they asked how to say something, "
            f"provide the natural {self.target_lang_name} phrase, its {self.explanation_lang_name} translation, and stressed focus syllable breakdown. "
            'Return JSON: {"answer": string, "suggestedPhrase": string, "translation": string, "syllables": string}'
        )
        answer = str(res.get("answer") or "").strip()
        suggested = str(res.get("suggestedPhrase") or "").strip()
        translation = str(res.get("translation") or "").strip() or None
        syllables = str(res.get("syllables") or "").strip()
        if not answer:
            answer = f"Here is how that sounds: {current_target}" if current_target else "Let's try together."

        actions = ["listen_normal", "listen_slow", "save_phrase"] if suggested else (["listen_normal", "listen_slow"] if current_target else [])
        await self._emit_lesson_turn(
            speaker="agent",
            sender_label=self.tutor_name,
            text=answer,
            translation=translation,
            actions=actions,
        )
        if suggested:
            focus_word = suggested.split()[-1].strip(".,!?¿¡\"'«»") if suggested.split() else suggested
            stress_label = self._format_stress_label(syllables, focus_word)
            await self.broadcast({
                "type": "rescue_payload",
                "action": "native_rescue",
                "text": suggested,
                "phrase": suggested,
                "translation": translation or "",
                "syllables": syllables,
                "focusWord": focus_word,
                "stressLabel": stress_label,
            })
        await self._speak(answer, display_text=answer, speed=1.0, mask_caption=True)

    async def _handle_shadow_turn(self, transcript: str, confidence: float | None, *, modality: str = "spoken") -> None:
        item = self.target_phrases[self.phrase_idx]
        phrase = item.get("phrase", "")
        focus_word = item.get("focusWord", "")

        if modality == "written":
            self.written_turns_count += 1
            grade = grade_written_target(
                transcript,
                [phrase],
                self.target_lang,
                keyboard_tip_eligible=not self.keyboard_tip_dismissed,
            )
            self.writing_scores.append(grade.score)
            await self._emit_lesson_turn(
                speaker="user",
                sender_label=f"You · Written · {grade.score}%",
                text=transcript,
                modality="written",
                score=grade.score,
                feedback_banner={"text": grade.feedback_text, "tone": "positive" if grade.passed else "tip"},
            )
            await self.broadcast(grade.to_event_payload())
            if grade.diacritic_only:
                self.writing_notes.append({
                    "category": "Writing · Spelling & punctuation",
                    "correction": f"“{transcript}” → “{grade.polished_text}”",
                    "ttsSampleText": grade.polished_text,
                    "kind": "writing",
                })
            if grade.passed or self.phrase_retries >= 2:
                status = "mastered" if (grade.passed and phrase not in self.revealed_phrases) else "practice"
                self._record_phrase_result(phrase, status, "written")
                praise = PRAISE_BY_LANG.get(self.target_lang, PRAISE_BY_LANG["en"])
                await self._speak(praise, speed=1.0, mask_caption=True)
                await asyncio.sleep(0.25)
                await self._advance_after_phrase()
            else:
                self.phrase_retries += 1
            return

        score, is_noise = score_pronunciation(transcript, phrase, focus_word, confidence, self.target_lang)
        if is_noise:
            await self._handle_noise_input(focus_word)
            return

        self._consecutive_noise_count = 0
        self.spoken_turns_count += 1
        spoken_tokens = _normalize_tokens(transcript, self.target_lang)
        focus_tokens = _normalize_tokens(focus_word, self.target_lang)
        focus_sim = 1.0 if (focus_tokens and " ".join(focus_tokens) in " ".join(spoken_tokens)) else 0.0

        self.pronunciation_scores.append(score)
        if self.lowest_focus is None or score < self.lowest_focus[0]:
            self.lowest_focus = (score, item)

        turn_id = await self._emit_lesson_turn(
            speaker="user",
            sender_label=f"You · {score}% spoken",
            text=f"“{transcript}”",
            modality="spoken",
            score=score,
        )
        self._last_user_spoken_turn_id = turn_id
        self._last_user_spoken_text = f"“{transcript}”"

        if score >= 85:
            status = "practice" if phrase in self.revealed_phrases else "mastered"
            self._record_phrase_result(phrase, status, "spoken")
            await self.broadcast({
                "type": "pronunciation_eval",
                "score": score,
                "passed": True,
                "focusWord": focus_word,
                "feedbackText": f"{score}% match · Natural pronunciation",
                "showChunks": False,
            })
            # UC-05 · Trigger Speak -> Write Lock-In once per lesson when lockInWord is configured
            phrase_key = str(item.get("id") or phrase)
            if item.get("lockInWord") and phrase_key not in self.lock_in_completed_ids and len(self.lock_in_completed_ids) < 1:
                await self._enter_lock_in(item)
                return

            praise = PRAISE_BY_LANG.get(self.target_lang, PRAISE_BY_LANG["en"])
            await self._speak(praise, speed=1.0)
            await asyncio.sleep(0.35)
            await self._advance_after_phrase()
            return

        if focus_tokens and len(spoken_tokens) <= len(focus_tokens) + 1 and (focus_sim >= 0.85 or score >= 35):
            feedback_msg = f"Great pronunciation on '{focus_word}'! Now say the full sentence."
            await self.broadcast({
                "type": "pronunciation_eval",
                "score": max(score, 78),
                "passed": False,
                "focusWord": focus_word,
                "feedbackText": feedback_msg,
                "showChunks": True,
            })
            if not self.teach_in_target:
                await self._speak(
                    f"Nice pronunciation on that word! Now say the full sentence: {phrase}",
                    speed=self.model_speed,
                )
            else:
                await self._speak(phrase, speed=self.model_speed)
            return

        self.phrase_retries += 1
        if self.phrase_retries == 1:
            await self.broadcast({
                "type": "pronunciation_eval",
                "score": score,
                "passed": False,
                "focusWord": focus_word,
                "feedbackText": f"{score}% match · Great rhythm, stress “{focus_word}” once more",
                "showChunks": True,
            })
            if not self.teach_in_target:
                await self._speak(
                    f"Almost! Listen closely to the key word, then try the whole sentence: {focus_word}. {phrase}",
                    display_text=f"Almost! Listen to '{focus_word}', then try: {phrase}",
                    speed=self.model_speed,
                )
            else:
                await self._speak(f"{focus_word}. {phrase}", speed=self.model_speed)
            return

        if self.phrase_retries == 2:
            await self.broadcast({
                "type": "pronunciation_eval",
                "score": score,
                "passed": False,
                "focusWord": focus_word,
                "feedbackText": f"{score}% match · Listen to the full sentence",
                "showChunks": True,
            })
            if not self.teach_in_target:
                await self._speak(
                    f"Listen once more to the full phrase: {phrase}",
                    display_text=f"Listen once more: {phrase}",
                    speed=self.model_speed,
                )
            else:
                await self._speak(phrase, speed=self.model_speed)
            return

        self._record_phrase_result(phrase, "practice", "spoken")
        await self.broadcast({
            "type": "pronunciation_eval",
            "score": score,
            "passed": True,
            "focusWord": focus_word,
            "feedbackText": f"{score}% match · Saved for spaced practice",
            "showChunks": False,
        })
        if not self.teach_in_target:
            await self._speak("Good effort, let's keep moving.", speed=1.0)
        await asyncio.sleep(0.3)
        await self._advance_after_phrase()

    async def _handle_dictation_turn(self, text: str, *, modality: str = "written") -> None:
        item = self.dictation_items[self.dictation_idx]
        expected = str(item.get("audioText") or "")
        translation = str(item.get("translation") or "")
        self.written_turns_count += 1

        grade = grade_written_target(
            text,
            [expected],
            self.target_lang,
            keyboard_tip_eligible=not self.keyboard_tip_dismissed,
        )
        self.writing_scores.append(grade.score)
        await self.broadcast(grade.to_event_payload())

        if grade.diacritic_only:
            self.writing_notes.append({
                "category": "Writing · Spelling & punctuation",
                "correction": f"“{text}” → “{grade.polished_text}”",
                "ttsSampleText": grade.polished_text,
                "kind": "writing",
            })

        await self._emit_lesson_turn(
            speaker="user",
            sender_label=f"You · Written · {grade.score}%",
            text=text,
            modality="written",
            score=grade.score,
            feedback_banner={"text": grade.feedback_text, "tone": "positive" if grade.passed else "tip"},
        )

        if grade.passed or self.dictation_retries >= 1:
            # Reveal the previously masked audio prompt cleanly!
            if self._pending_audio_prompt_turn_id:
                await self._emit_turn_update(
                    self._pending_audio_prompt_turn_id,
                    senderLabel=self.tutor_name,
                    text=expected,
                    translation=translation or None,
                    textHidden=False,
                )
            self._record_phrase_result(expected, "mastered" if grade.passed else "practice", "written")
            praise = PRAISE_BY_LANG.get(self.target_lang, PRAISE_BY_LANG["en"])
            await self._speak(praise, speed=1.0, mask_caption=True)
            if grade.passed and grade.diacritic_only:
                # Pause so the learner can inspect the diacritic diff card and tap Next →
                return
            await asyncio.sleep(0.35)
            await self._advance_after_dictation()
            return

        self.dictation_retries += 1
        await self._speak(expected, speed=0.75, mask_caption=True)

    async def _handle_listening_check_turn(self, text: str, *, modality: str = "written") -> None:
        item = self.listening_checks[self.listening_idx]
        clip_text = str(item.get("clipText") or "")
        clip_translation = str(item.get("clipTranslation") or "")
        speaker_role = str(item.get("speakerRole") or self.tutor_name)
        expected_answers = list(item.get("expectedAnswers") or [])
        key_phrase = str(item.get("keyPhrase") or "")

        if modality == "written":
            self.written_turns_count += 1
        else:
            self.spoken_turns_count += 1

        grade = grade_written_target(text, expected_answers, self.target_lang, pass_threshold=78)
        passed = grade.passed
        feedback = grade.feedback_text
        if not passed:
            check = await self._quick_llm_json(
                f"Target language: {self.target_lang_name}. Audio clip: '{clip_text}'. "
                f"Question: '{item.get('questionNative', '')}'. Accepted answers: {json.dumps(expected_answers, ensure_ascii=False)}. "
                f"Learner wrote: '{text}'. Does the learner demonstrate correct comprehension? "
                'Return JSON: {"accepted": boolean, "shortFeedback": string}'
            )
            passed = bool(check.get("accepted", False))
            if passed:
                grade = WritingGrade(
                    score=max(grade.score, 90),
                    passed=True,
                    diacritic_only=False,
                    polished_text=expected_answers[0] if expected_answers else text,
                    feedback_text=str(check.get("shortFeedback") or (f"Spot-on! “{key_phrase}”" if key_phrase else "Spot-on comprehension!")),
                )
                feedback = grade.feedback_text

        self.writing_scores.append(grade.score)
        await self.broadcast(grade.to_event_payload())
        await self._emit_lesson_turn(
            speaker="user",
            sender_label="You · Written" if modality == "written" else "You · Spoken",
            text=text,
            modality=modality,
            score=grade.score,
            feedback_banner={"text": feedback, "tone": "positive" if passed else "tip"},
        )

        if passed or self.listening_retries >= 1:
            if self._pending_audio_prompt_turn_id:
                await self._emit_turn_update(
                    self._pending_audio_prompt_turn_id,
                    senderLabel=f"{speaker_role} · Clip revealed",
                    text=f"“{clip_text}”",
                    translation=clip_translation or None,
                    textHidden=False,
                )
            await self._broadcast_stage({
                "stage": "listening_check",
                "inputMode": "quiet" if self.quiet_mode else "speak_or_type",
                "pill": {
                    "icon": "volume",
                    "role": "Comprehension",
                    "goal": "Complete",
                    "contextNote": "Next: Speak",
                },
                "card": {
                    "kind": "transition_card",
                    "title": "Comprehension · Complete",
                    "badge": "Next: Speak",
                    "primaryAction": "next_step",
                    "primaryLabel": "Continue",
                    "primaryIcon": "mic",
                    "secondaryAction": "listen_normal",
                    "secondaryLabel": "Listen clip",
                    "secondaryIcon": "volume",
                },
                "recallPrompt": None,
                "composer": None,
                "rescueChips": [],
            })
            praise = PRAISE_BY_LANG.get(self.target_lang, PRAISE_BY_LANG["en"])
            await self._speak(praise, speed=1.0, mask_caption=True)
            await asyncio.sleep(0.45)
            await self._advance_after_listening_check()
            return

        self.listening_retries += 1
        hint_msg = str(item.get("hintNative") or "Listen once more closely at 0.75× speed.")
        await self._emit_lesson_turn(
            speaker="agent",
            sender_label=self.tutor_name,
            text=hint_msg,
            actions=["listen_slow", "reveal_text"],
            word_lookup_enabled=False,
        )
        await self._speak(clip_text, speed=0.75, mask_caption=True)

    async def _handle_lock_in_turn(self, text: str) -> None:
        info = self._active_lock_in
        if not info:
            await self._advance_after_phrase()
            return
        target = info["target"]
        self.written_turns_count += 1
        grade = grade_written_target(
            text,
            [target],
            self.target_lang,
            keyboard_tip_eligible=not self.keyboard_tip_dismissed,
        )
        self.writing_scores.append(grade.score)
        await self.broadcast(grade.to_event_payload())
        await self._emit_lesson_turn(
            speaker="user",
            sender_label="You · Written",
            text=text,
            modality="written",
            score=grade.score,
            feedback_banner={"text": grade.feedback_text, "tone": "positive" if grade.passed else "tip"},
        )
        if grade.diacritic_only:
            self.writing_notes.append({
                "category": "Writing · Spelling & punctuation",
                "correction": f"“{text}” → “{grade.polished_text}”",
                "ttsSampleText": grade.polished_text,
                "kind": "writing",
            })

        if grade.passed or info["retries"] >= 1:
            self.lock_in_completed_ids.add(str(info["phrase_id"]))
            self._record_phrase_result(target, "mastered" if grade.passed else "practice", "written")
            self._active_lock_in = None
            praise = PRAISE_BY_LANG.get(self.target_lang, PRAISE_BY_LANG["en"])
            await self._speak(f"{praise} That locks it in.", speed=1.0, mask_caption=True)
            if grade.passed and grade.diacritic_only:
                # Pause so the learner can inspect the diacritic diff / 1-time keyboard tip and tap Next →
                return
            await asyncio.sleep(0.3)
            await self._advance_after_phrase()
            return

        info["retries"] += 1
        await self._speak(target, speed=0.85, mask_caption=True)

    async def _handle_building_blocks_turn(
        self,
        transcript: str,
        confidence: float | None,
        *,
        modality: str = "spoken",
        source: str = "spoken",
    ) -> None:
        item = self.building_blocks[self.block_idx]
        ex_type = str(item.get("exerciseType") or "pattern_swap")
        expected = str(item.get("expectedTarget") or "")
        new_word = str(item.get("newWord") or "")

        if modality == "spoken":
            score, is_noise = score_pronunciation(transcript, expected, new_word, confidence, self.target_lang)
            if is_noise:
                await self._handle_noise_input(new_word)
                return
            self._consecutive_noise_count = 0
            self.spoken_turns_count += 1
            passed = score >= 76
            grade: WritingGrade | None = None
        else:
            self.written_turns_count += 1
            if ex_type == "cloze":
                grade = grade_cloze_response(
                    transcript,
                    expected_gap=new_word,
                    expected_full=expected,
                    lang=self.target_lang,
                    keyboard_tip_eligible=not self.keyboard_tip_dismissed,
                )
            else:
                grade = grade_written_target(
                    transcript,
                    [expected],
                    self.target_lang,
                    pass_threshold=80,
                    keyboard_tip_eligible=not self.keyboard_tip_dismissed,
                )
            score = grade.score
            passed = grade.passed

        hint = ""
        if not passed:
            extra_rule = (
                "Check that the learner used a polite formal register opener and natural politeness."
                if ex_type == "register_rewrite"
                else f"Expected sentence: '{expected}' (must include '{new_word}' or natural equivalent)."
            )
            check = await self._quick_llm_json(
                f"Target language: {self.target_lang_name}. Task: '{item.get('promptNative', '')}'. {extra_rule} "
                f"Learner replied: '{transcript}'. "
                'Return JSON: {"accepted": boolean, "shortHint": string, "repairRule": string, "fixPhrase": string}'
            )
            passed = bool(check.get("accepted", False))
            hint = str(check.get("shortHint") or "")

            # UC-11 Quick Error Repair if a clean grammar/contraction slip is identified on first try
            repair_rule = str(check.get("repairRule") or "").strip()
            fix_phrase = str(check.get("fixPhrase") or "").strip()
            if not passed and repair_rule and fix_phrase and self.block_retries == 0:
                await self._enter_quick_repair(
                    user_text=transcript,
                    modality=modality,
                    rule_badge=repair_rule,
                    explanation=hint or f"Quick fix: {repair_rule}",
                    fix_phrase=fix_phrase,
                    return_stage=self.stage,
                )
                return

        if passed:
            if modality == "written":
                self.writing_scores.append(max(score, 88))
                if grade:
                    grade.passed = True
                    grade.score = max(grade.score, 88)
                    await self.broadcast(grade.to_event_payload())
            else:
                self.pronunciation_scores.append(max(score, 85))

            status = "practice" if expected in self.revealed_phrases else "mastered"
            self._record_phrase_result(expected, status, modality)
            feedback_msg = (
                grade.feedback_text
                if (grade and grade.feedback_text)
                else (f'Spot-on pattern! “{new_word}” = {item.get("meaning", "")}' if new_word else "Spot-on!")
            )
            await self._emit_lesson_turn(
                speaker="user",
                sender_label="You · Written" if modality == "written" else "You · Spoken",
                text=transcript if modality == "written" else f"“{transcript}”",
                modality=modality,
                score=score,
                feedback_banner={"text": feedback_msg, "tone": "positive"},
            )
            ex_type = str(item.get("exerciseType") or "pattern_swap")
            if ex_type == "word_order":
                await self._broadcast_stage({
                    "stage": self.stage,
                    "inputMode": "quiet" if self.quiet_mode else "speak_or_type",
                    "pill": {"icon": "sparkles", "role": "Fluency", "goal": "Speak once", "contextNote": "Target cadence"},
                    "card": {
                        "kind": "transition_card",
                        "title": "Fluency · Speak once",
                        "badge": "Target cadence",
                        "primaryAction": "listen_normal",
                        "primaryLabel": "Hear model",
                        "primaryIcon": "volume",
                        "secondaryAction": "hint",
                        "secondaryLabel": "Hint",
                        "secondaryIcon": "lightbulb",
                    },
                    "recallPrompt": None,
                    "composer": None,
                    "rescueChips": [],
                })
            elif ex_type == "register_rewrite":
                await self._broadcast_stage({
                    "stage": self.stage,
                    "inputMode": "quiet" if self.quiet_mode else "speak_or_type",
                    "pill": {"icon": "sparkles", "role": "Register", "goal": "Upgraded", "contextNote": "Next turn"},
                    "card": {
                        "kind": "transition_card",
                        "title": "Register · Upgraded",
                        "badge": "Next turn",
                        "primaryAction": "next_step",
                        "primaryLabel": "Continue roleplay",
                        "primaryIcon": "mic",
                    },
                    "recallPrompt": None,
                    "composer": None,
                    "rescueChips": [],
                })
            praise = PRAISE_BY_LANG.get(self.target_lang, PRAISE_BY_LANG["en"])
            await self._speak(f"{praise} {expected}", speed=1.0)
            await asyncio.sleep(0.45)
            await self._advance_after_block()
            return

        if modality == "written" and grade:
            await self.broadcast(grade.to_event_payload())
        await self._emit_lesson_turn(
            speaker="user",
            sender_label="You · Written" if modality == "written" else "You · Spoken",
            text=transcript if modality == "written" else f"“{transcript}”",
            modality=modality,
            score=score,
        )
        self.block_retries += 1
        if self.block_retries <= 1:
            if not self.teach_in_target and item.get("stemHint") and new_word:
                stem_clean = item.get("stemHint", "").rstrip("….").strip()
                await self._speak(
                    f"Almost! Start with this pattern and add the new word: {stem_clean}, {new_word}.",
                    display_text=f"Try combining: {stem_clean}… {new_word}",
                    speed=0.92,
                )
            else:
                tip = hint or f"Try combining {item.get('stemHint', '')} with {new_word}."
                await self._speak(tip, speed=1.0)
            return

        self._record_phrase_result(expected, "practice", modality)
        await self._speak(expected, speed=0.92)
        await asyncio.sleep(0.3)
        await self._advance_after_block()

    async def _enter_quick_repair(
        self,
        *,
        user_text: str,
        modality: str,
        rule_badge: str,
        explanation: str,
        fix_phrase: str,
        return_stage: str,
    ) -> None:
        """UC-11 · Quick Error Repair (Speak or Type the Fix)."""
        self.stage = "quick_repair"
        self._active_repair = {
            "fix_phrase": fix_phrase,
            "rule_badge": rule_badge,
            "return_stage": return_stage,
        }
        await self._emit_lesson_turn(
            speaker="user",
            sender_label="You · Written" if modality == "written" else "You · Spoken",
            text=user_text if modality == "written" else f"“{user_text}”",
            modality=modality,
            feedback_banner={"text": explanation, "tone": "tip"},
        )
        await self._broadcast_stage({
            "stage": "quick_repair",
            "inputMode": "quiet" if self.quiet_mode else "speak_or_type",
            "pill": {
                "icon": "sparkles",
                "role": "Quick repair",
                "goal": "Say or type the fix",
                "contextNote": rule_badge,
            },
            "card": {
                "kind": "quick_repair_card",
                "ruleBadge": rule_badge,
                "explanation": explanation,
                "fixPhrase": fix_phrase,
            },
            "recallPrompt": None,
            "composer": {
                "visible": True,
                "autoFocus": self.quiet_mode,
                "placeholder": "Or type the fixed sentence…",
                "submitLabel": "Send",
            },
            "rescueChips": ["listen_normal", "next_step"],
        })
        prompt = "Almost perfect — say or type the fixed phrase once to continue."
        await self._emit_lesson_turn(
            speaker="agent",
            sender_label=self.tutor_name,
            text=prompt,
            actions=["listen_normal"],
            word_lookup_enabled=False,
        )
        await self._speak(prompt, speed=1.0, mask_caption=True)

    async def _handle_quick_repair_turn(self, text: str, *, modality: str) -> None:
        info = self._active_repair
        if not info:
            await self._advance_after_block()
            return
        fix_phrase = info["fix_phrase"]
        grade = grade_written_target(text, [fix_phrase], self.target_lang, pass_threshold=78)
        if modality == "written":
            self.written_turns_count += 1
            self.writing_scores.append(grade.score)
            await self.broadcast(grade.to_event_payload())
        else:
            self.spoken_turns_count += 1
            self.pronunciation_scores.append(grade.score)

        await self._emit_lesson_turn(
            speaker="user",
            sender_label="You · Fixed",
            text=text,
            modality=modality,
            score=grade.score,
            feedback_banner={"text": f'Nailed it! “{fix_phrase}”', "tone": "positive"},
        )
        self.recast_notes.append({
            "user_said": info["rule_badge"],
            "natural_form": fix_phrase,
            "kind": "writing" if modality == "written" else "speaking",
        })
        return_stage = info["return_stage"]
        self._active_repair = None
        self.stage = return_stage
        await self._advance_after_block()

    async def _handle_recall_turn(
        self,
        transcript: str,
        confidence: float | None,
        *,
        modality: str = "spoken",
    ) -> None:
        item = self.recall_prompts[self.recall_idx]
        targets = item.get("expectedTargets") or []
        primary_target = targets[0] if targets else ""

        if modality == "spoken":
            best_score = 0
            is_noise = True
            for t in targets or [""]:
                sc, noise = score_pronunciation(transcript, t, "", confidence, self.target_lang)
                if not noise:
                    is_noise = False
                    best_score = max(best_score, sc)
            if is_noise:
                await self._handle_noise_input("")
                return
            self._consecutive_noise_count = 0
            self.spoken_turns_count += 1
            passed = best_score >= 78
            grade = None
        else:
            self.written_turns_count += 1
            grade = grade_written_target(
                transcript,
                targets,
                self.target_lang,
                pass_threshold=80,
                keyboard_tip_eligible=not self.keyboard_tip_dismissed,
            )
            best_score = grade.score
            passed = grade.passed

        if not passed:
            check = await self._quick_llm_json(
                f"Target language: {self.target_lang_name}. Situation: '{item.get('situationNative', '')}'. "
                f"Reference answers: {json.dumps(targets, ensure_ascii=False)}. "
                f"Learner replied: '{transcript}'. Accept any natural, grammatically understandable synonym in {self.target_lang_name}. "
                'Return JSON: {"accepted": boolean}'
            )
            passed = bool(check.get("accepted", False))

        if passed:
            if modality == "written":
                self.writing_scores.append(max(best_score, 88))
                if grade:
                    grade.passed = True
                    grade.score = max(grade.score, 88)
                    await self.broadcast(grade.to_event_payload())
            else:
                self.pronunciation_scores.append(max(best_score, 86))

            await self._emit_lesson_turn(
                speaker="user",
                sender_label="You · Written recall" if modality == "written" else "You · Spoken recall",
                text=transcript if modality == "written" else f"“{transcript}”",
                modality=modality,
                score=best_score,
            )
            if primary_target:
                status = "practice" if primary_target in self.revealed_phrases else "mastered"
                self._record_phrase_result(primary_target, status, modality)
            praise = PRAISE_BY_LANG.get(self.target_lang, PRAISE_BY_LANG["en"])
            confirm = f"{praise} {primary_target}".strip()
            await self._speak(confirm, speed=1.0)
            await asyncio.sleep(0.35)
            await self._advance_after_recall()
            return

        if modality == "written" and grade:
            await self.broadcast(grade.to_event_payload())
        await self._emit_lesson_turn(
            speaker="user",
            sender_label="You · Written recall" if modality == "written" else "You · Spoken recall",
            text=transcript if modality == "written" else f"“{transcript}”",
            modality=modality,
            score=best_score,
        )
        self.recall_retries += 1
        if self.recall_retries <= 1:
            first_word = item.get("firstWordHint") or (primary_target.split(" ")[0] + "…" if primary_target else "")
            await self.broadcast({
                "type": "rescue_payload",
                "action": "first_word",
                "text": f"Start with: {first_word}",
            })
            first_word_clean = first_word.rstrip("….").strip()
            if not self.teach_in_target and first_word_clean:
                await self._speak(
                    f"Start your sentence like this: {first_word_clean}.",
                    display_text=f"Start with: {first_word_clean}…",
                    speed=0.92,
                )
            else:
                await self._speak(f"{first_word_clean}.", speed=0.90)
            return

        if primary_target:
            self._record_phrase_result(primary_target, "practice", modality)
            await self._speak(primary_target, speed=0.92)
        await asyncio.sleep(0.35)
        await self._advance_after_recall()

    async def _handle_roleplay_text_turn(self, text: str, source: str) -> None:
        """UC-07 / UC-08 / UC-12 · Handles written turns inside Roleplay via LiveKit LLM reply."""
        self.written_turns_count += 1
        self.writing_scores.append(92)
        goal_num, total_goals = self._current_goal_progress()
        label = (
            "You · Quiet mode"
            if self.quiet_mode
            else ("You · Switched to text" if source == "fallback" else f"You · Written (Goal {goal_num} of {total_goals})")
        )
        self._last_roleplay_user_modality = "quiet" if self.quiet_mode else "written"
        self._last_roleplay_user_turn_id = await self._emit_lesson_turn(
            speaker="user",
            sender_label=label,
            text=text,
            modality=self._last_roleplay_user_modality,
        )
        self.roleplay_turns += 1
        if self.roleplay_turns >= 6 and not self.wrapping_up:
            for g in self.roleplay_goals:
                if g.get("id"):
                    self.completed_goal_ids.add(g["id"])
            self.wrapping_up = True
            asyncio.create_task(self._finish_lesson_after_turn())
        if self.session:
            self.session.generate_reply(user_input=text)

    # ── Roleplay Goal Tracking & Wrap-Up ─────────────────────────────────────

    async def on_roleplay_goal_marked(
        self,
        goal_id: str,
        user_said: str = "",
        natural_recast: str = "",
    ) -> str:
        valid_ids = {g.get("id") for g in self.roleplay_goals if g.get("id")}
        marked_idx = 1
        if goal_id in valid_ids:
            self.completed_goal_ids.add(goal_id)
            for idx, g in enumerate(self.roleplay_goals):
                if g.get("id") == goal_id:
                    marked_idx = idx + 1
                    break
        elif self.roleplay_goals:
            for idx, g in enumerate(self.roleplay_goals):
                gid = g.get("id")
                if gid and gid not in self.completed_goal_ids:
                    self.completed_goal_ids.add(gid)
                    marked_idx = idx + 1
                    break

        if self._last_roleplay_user_turn_id:
            mod_tag = "Quiet mode" if self._last_roleplay_user_modality == "quiet" else (
                "Written" if self._last_roleplay_user_modality == "written" else "Spoken"
            )
            await self._emit_turn_update(
                self._last_roleplay_user_turn_id,
                senderLabel=f"You · {mod_tag} (Goal {marked_idx} ✓)",
            )

        if user_said.strip() and natural_recast.strip() and user_said.strip().lower() != natural_recast.strip().lower():
            self.recast_notes.append({
                "user_said": user_said.strip(),
                "natural_form": natural_recast.strip(),
                "kind": "speaking",
            })

        remaining = [g for g in self.roleplay_goals if g.get("id") not in self.completed_goal_ids]
        total_goals = max(1, len(self.roleplay_goals))
        ai_role = self.roleplay_cfg.get("aiRole") or "Conversation partner"

        if remaining:
            next_goal = remaining[0]
            done_count = total_goals - len(remaining)
            goal_num = min(total_goals, done_count + 1)
            pref_mod = str(next_goal.get("preferredModality") or "any")
            await self._broadcast_stage({
                "stage": "roleplay",
                "inputMode": "write_required" if pref_mod == "write" else ("quiet" if self.quiet_mode else "speak_or_type"),
                "pill": {
                    "icon": "users",
                    "role": ai_role,
                    "goal": f"Goal {goal_num} of {total_goals} · {next_goal.get('label', '')}".strip(" ·"),
                    "contextNote": "Type detail" if pref_mod == "write" else ("Quiet mode" if self.quiet_mode else "Speak in character"),
                },
                "card": None,
                "recallPrompt": None,
                "roleplayGoals": self._roleplay_goals_payload(),
                "composer": {
                    "visible": pref_mod == "write" or self.quiet_mode,
                    "autoFocus": pref_mod == "write",
                    "placeholder": "Type street or exact detail…" if pref_mod == "write" else f"Reply in {self.target_lang_name}…",
                    "submitLabel": "Send",
                },
                "rescueChips": ["hint", "translate", "slow"],
            })
            modality_hint = (
                " Ask the learner to write down the exact detail (like street name, address, or spelling)."
                if pref_mod == "write"
                else ""
            )
            return (
                f"Goal marked complete. Stay in character as {ai_role} in {self.target_lang_name} "
                f"(1–2 short sentences) to prompt '{next_goal.get('description', next_goal.get('label', ''))}'.{modality_hint}"
            )

        await self._broadcast_stage({
            "stage": "roleplay",
            "inputMode": "quiet" if self.quiet_mode else "speak_or_type",
            "pill": {
                "icon": "users",
                "role": ai_role,
                "goal": f"Goal {total_goals} of {total_goals} · Complete",
            },
            "card": None,
            "recallPrompt": None,
            "roleplayGoals": self._roleplay_goals_payload(),
            "composer": None,
            "rescueChips": ["hint", "translate", "slow"],
        })

        if not self.wrapping_up:
            self.wrapping_up = True
            asyncio.create_task(self._finish_lesson_after_turn())
        return (
            f"All roleplay goals are now complete! Give one warm, natural closing sentence in character in {self.target_lang_name}."
        )

    async def _finish_lesson_after_turn(self) -> None:
        await asyncio.sleep(2.0)
        wait_loops = 0
        while self.session and "speaking" in str(getattr(self.session, "agent_state", "")).lower() and wait_loops < 20:
            await asyncio.sleep(0.35)
            wait_loops += 1

        if self.completed or self.paused:
            return

        if self.recast_notes and not self.teach_in_target:
            top_recast = self.recast_notes[0]
            await self._speak(
                f"Great job finishing the scene! Here is a natural way to phrase that: {top_recast['natural_form']}",
                display_text=f"Great job finishing the scene! One quick native tip: {top_recast['natural_form']}",
                speed=0.95,
            )
            await asyncio.sleep(0.35)

        await self.emit_lesson_complete(partial=False)

    async def emit_lesson_complete(self, *, partial: bool = False) -> None:
        if self.completed:
            return
        self.completed = True

        duration_sec = max(20, self._elapsed_sec())
        speaking_score: int | None = (
            int(round(sum(self.pronunciation_scores) / len(self.pronunciation_scores)))
            if self.pronunciation_scores
            else None
        )
        writing_score: int | None = (
            int(round(sum(self.writing_scores) / len(self.writing_scores)))
            if self.writing_scores
            else None
        )
        combined_score = (
            int(round((speaking_score + writing_score) / 2))
            if (speaking_score is not None and writing_score is not None)
            else (speaking_score if speaking_score is not None else (writing_score if writing_score is not None else 90))
        )

        phrase_goals = len(self.target_phrases)
        rp_goals = len(self.roleplay_goals)
        goals_total = max(1, phrase_goals + rp_goals)
        completed_phrases = min(phrase_goals, self.phrase_idx + (0 if partial else phrase_goals))
        goals_completed = (
            min(goals_total, completed_phrases + len(self.completed_goal_ids))
            if partial
            else min(goals_total, phrase_goals + len(self.completed_goal_ids) or goals_total)
        )

        if self.rescue_count == 0 and combined_score >= 90:
            fluency_label = "Natural"
        elif self.rescue_count <= 2 and combined_score >= 80:
            fluency_label = "Steady"
        else:
            fluency_label = "Developing"

        coach_notes: list[dict[str, str]] = []
        if self.recast_notes:
            rec = self.recast_notes[0]
            coach_notes.append({
                "category": "Speaking · Stress & phrasing",
                "correction": f"“{rec['user_said']}” → “{rec['natural_form']}”",
                "ttsSampleText": rec["natural_form"],
                "kind": "speaking",
            })
        if self.writing_notes:
            coach_notes.append(self.writing_notes[0])

        if len(coach_notes) < 2:
            focus_item = self.lowest_focus[1] if self.lowest_focus else (self.target_phrases[0] if self.target_phrases else None)
            if focus_item:
                syllables = focus_item.get("syllables", "")
                cue = focus_item.get("pronunciationCue", "")
                focus_word = focus_item.get("focusWord") or focus_item.get("phrase", "")
                cue_formatted = cue[0].lower() + cue[1:] if cue else "check stress"
                coach_notes.append({
                    "category": "Speaking · Stress & pronunciation",
                    "correction": f"{syllables} — {cue_formatted}" if syllables else cue,
                    "ttsSampleText": focus_word,
                    "kind": "speaking",
                })

        phrase_results_list: list[dict[str, str]] = []
        seen: set[str] = set()
        for tp in self.target_phrases:
            p = tp.get("phrase", "")
            if p and p not in seen:
                seen.add(p)
                rec = self.phrase_results.get(p)
                phrase_results_list.append({
                    "phrase": p,
                    "status": rec["status"] if rec else ("practice" if partial else "mastered"),
                    "modality": rec["modality"] if rec else ("written" if self.quiet_mode else "spoken"),
                })
        for phrase_key, rec in self.phrase_results.items():
            if phrase_key and phrase_key not in seen and len(phrase_results_list) < 6:
                seen.add(phrase_key)
                phrase_results_list.append({
                    "phrase": phrase_key,
                    "status": rec["status"],
                    "modality": rec["modality"],
                })

        evaluation_payload = {
            "sessionId": self.session_id or None,
            "conversationId": self.conversation_id or None,
            "durationSec": duration_sec,
            "pronunciationScore": speaking_score if speaking_score is not None else combined_score,
            "speakingScore": speaking_score,
            "writingScore": writing_score,
            "spokenTurnsCount": self.spoken_turns_count,
            "writtenTurnsCount": self.written_turns_count,
            "partial": partial,
            "goalsCompleted": goals_completed,
            "goalsTotal": goals_total,
            "fluencyLabel": fluency_label,
            "coachNotes": coach_notes[:3],
            "phraseResults": phrase_results_list,
        }

        if self.backend_client.enabled and self.user_id and self.lesson_id:
            await self.backend_client.save_completion({
                "userId": self.user_id,
                "lessonId": self.lesson_id,
                **{k: v for k, v in evaluation_payload.items() if v is not None},
            })

        await self.broadcast({
            "type": "lesson_complete",
            "seq": self._next_seq(),
            "lessonId": self.lesson_id,
            "evaluation": evaluation_payload,
        })

    # ── Client Rescue, Pause & Card Actions ──────────────────────────────────

    async def handle_client_action(self, action: str, payload: str | None = None) -> None:
        if self.completed:
            return
        if self.session:
            try:
                self.session.interrupt()
            except Exception:
                pass

        if action == "pause_session":
            self.paused = True
            return

        if action == "resume_session":
            if not self.paused:
                return
            self.paused = False
            if self.stage in ("teach_model", "shadow_drill") and self.phrase_idx < len(self.target_phrases):
                await self._enter_teach_model(self.phrase_idx)
            elif self.stage == "listening_check" and self.listening_idx < len(self.listening_checks):
                await self._enter_listening_check(self.listening_idx)
            elif self.stage == "dictation" and self.dictation_idx < len(self.dictation_items):
                await self._enter_dictation(self.dictation_idx)
            return

        if action == "finish_early":
            await self.emit_lesson_complete(partial=True)
            return

        if action == "dismiss_keyboard_tip":
            self.keyboard_tip_dismissed = True
            return

        if action == "switch_to_text":
            self._consecutive_noise_count = 0
            await self.set_input_mode("quiet", mic_muted=True)
            return

        if action == "retry_speaking":
            self._consecutive_noise_count = 0
            await self.set_input_mode("hybrid", mic_muted=False)
            return

        if action == "next_step":
            if self.stage in ("teach_model", "shadow_drill"):
                await self._advance_after_phrase()
            elif self.stage == "dictation":
                await self._advance_after_dictation()
            elif self.stage == "listening_check":
                await self._advance_after_listening_check()
            elif self.stage == "lock_in":
                self._active_lock_in = None
                await self._advance_after_phrase()
            elif self.stage in ("building_blocks", "register_rewrite", "quick_repair"):
                self._active_repair = None
                await self._advance_after_block()
            elif self.stage == "active_recall":
                await self._advance_after_recall()
            return

        if action == "listen_normal":
            if self.stage in ("dictation", "listening_check") and self._pending_audio_prompt_text:
                await self._speak(self._pending_audio_prompt_text, speed=1.0, mask_caption=True)
                return
            if self.stage == "lock_in" and self._active_lock_in:
                await self._speak(self._active_lock_in["target"], speed=0.92, mask_caption=True)
                return
            if self.stage == "quick_repair" and self._active_repair:
                await self._speak(self._active_repair["fix_phrase"], speed=0.95, mask_caption=True)
                return
            target = self._current_target_phrase()
            phrase = (
                target
                if (self.stage in ("teach_model", "shadow_drill") and target and (not payload or target in payload))
                else (payload or target or self.last_tutor_line)
            )
            if phrase:
                await self._speak(phrase, speed=1.0, mask_caption=True)
            return

        if action in ("listen_slow", "slow"):
            if self.stage in ("dictation", "listening_check") and self._pending_audio_prompt_text:
                await self._speak(self._pending_audio_prompt_text, speed=0.75, mask_caption=True)
                return
            if self.stage in ("teach_model", "shadow_drill"):
                target = self._current_target_phrase()
                phrase = target if (target and (not payload or target in payload)) else (payload or target)
                if phrase:
                    await self._speak(phrase, speed=0.75, mask_caption=True)
            elif self.stage == "roleplay" and (payload or self.last_tutor_line):
                await self._speak(payload or self.last_tutor_line, speed=0.75, mask_caption=True)
            elif self.last_prompt_text:
                await self._speak(self.last_prompt_text, speed=0.75, mask_caption=True)
            return

        if action == "play_chunk" and payload:
            await self._speak(payload, speed=0.88, mask_caption=True)
            return

        if action == "reveal_text":
            if self.stage == "dictation" and self.dictation_idx < len(self.dictation_items):
                item = self.dictation_items[self.dictation_idx]
                txt = str(item.get("audioText") or "")
                self.revealed_phrases.add(txt)
                if self._pending_audio_prompt_turn_id:
                    await self._emit_turn_update(
                        self._pending_audio_prompt_turn_id,
                        senderLabel=f"{self.tutor_name} · Text revealed",
                        text=txt,
                        translation=item.get("translation") or None,
                        textHidden=False,
                    )
            elif self.stage == "listening_check" and self.listening_idx < len(self.listening_checks):
                item = self.listening_checks[self.listening_idx]
                txt = str(item.get("clipText") or "")
                if self._pending_audio_prompt_turn_id:
                    await self._emit_turn_update(
                        self._pending_audio_prompt_turn_id,
                        senderLabel=f"{item.get('speakerRole') or self.tutor_name} · Clip revealed",
                        text=f"“{txt}”",
                        translation=item.get("clipTranslation") or None,
                        textHidden=False,
                    )
            return

        # Translate NEVER penalizes rescue_count and targets the exact turnId from JSON payload
        if action == "translate":
            target_turn_id = self.last_tutor_turn_id
            raw_line = self.last_tutor_line
            if payload:
                try:
                    parsed = json.loads(payload)
                    if isinstance(parsed, dict):
                        target_turn_id = str(parsed.get("turnId") or target_turn_id)
                        raw_line = str(parsed.get("text") or raw_line)
                    else:
                        raw_line = payload
                except Exception:
                    raw_line = payload
            line_to_translate = strip_lang_tags(raw_line).strip()
            if not line_to_translate:
                return
            cached = self._translation_cache.get(line_to_translate)
            if cached:
                translation = cached
            else:
                res = await self._quick_llm_json(
                    f"Translate this {self.target_lang_name} line naturally into {self.native_lang_name}: "
                    f"'{line_to_translate}'. Return JSON: {{\"translation\": string}}"
                )
                translation = str(res.get("translation") or "")
                if translation:
                    self._translation_cache[line_to_translate] = translation
            if translation:
                await self.broadcast({
                    "type": "rescue_payload",
                    "action": "translate",
                    "text": translation,
                    "turnId": target_turn_id,
                })
                if target_turn_id:
                    await self._emit_turn_update(target_turn_id, translation=translation)
            return

        self.rescue_count += 1

        if action == "first_word":
            if self.stage == "active_recall" and self.recall_idx < len(self.recall_prompts):
                item = self.recall_prompts[self.recall_idx]
                hint = item.get("firstWordHint") or ""
                await self.broadcast({
                    "type": "rescue_payload",
                    "action": "first_word",
                    "text": f"Start with: {hint}",
                })
                hint_clean = hint.rstrip("….").strip()
                if hint_clean:
                    await self._speak(f"{hint_clean}.", speed=0.88, mask_caption=True)
            return

        if action == "hint":
            if self.stage == "listening_check" and self.listening_idx < len(self.listening_checks):
                hint_txt = str(self.listening_checks[self.listening_idx].get("hintNative") or "Listen for the key detail.")
                await self.broadcast({"type": "rescue_payload", "action": "hint", "text": hint_txt})
            elif self.stage == "lock_in" and self._active_lock_in:
                word = self._active_lock_in["target"]
                await self.broadcast({"type": "rescue_payload", "action": "hint", "text": f"Starts with: {word[:2]}…"})
            elif self.stage in ("building_blocks", "register_rewrite") and self.block_idx < len(self.building_blocks):
                item = self.building_blocks[self.block_idx]
                expected = item.get("expectedTarget", "")
                words = expected.split()
                connector = " ".join(words[: min(4, len(words))]) + "…"
                await self.broadcast({"type": "rescue_payload", "action": "hint", "text": f"Use: {connector}"})
                conn_clean = connector.rstrip("….").strip()
                if conn_clean:
                    await self._speak(f"{conn_clean}.", speed=0.88, mask_caption=True)
            elif self.stage == "roleplay":
                remaining = [g for g in self.roleplay_goals if g.get("id") not in self.completed_goal_ids]
                goal_desc = remaining[0].get("description", remaining[0].get("label", "")) if remaining else "Wrap up politely"
                res = await self._quick_llm_json(
                    f"Give a 1-sentence {self.target_lang_name} reply suggestion for a {self.level} learner "
                    f"whose goal is '{goal_desc}' in response to '{self.last_tutor_line}'. "
                    'Return JSON: {"suggestion": string}'
                )
                suggestion = str(res.get("suggestion") or (self.target_phrases[-1]["phrase"] if self.target_phrases else ""))
                if suggestion:
                    await self.broadcast({"type": "rescue_payload", "action": "hint", "text": f"Try: {suggestion}"})
            return

        if action == "reveal":
            target = self._current_target_phrase()
            if target:
                self.revealed_phrases.add(target)
                self._record_phrase_result(target, "practice", "written" if self.quiet_mode else "spoken")
                await self.broadcast({"type": "rescue_payload", "action": "reveal", "text": target})
                if not self.speaker_muted:
                    await self._speak(target, speed=0.88, mask_caption=True)
            return

    def _current_target_phrase(self) -> str:
        if self.stage in ("teach_model", "shadow_drill") and self.phrase_idx < len(self.target_phrases):
            return self.target_phrases[self.phrase_idx].get("phrase", "")
        if self.stage == "dictation" and self.dictation_idx < len(self.dictation_items):
            return self.dictation_items[self.dictation_idx].get("audioText", "")
        if self.stage == "lock_in" and self._active_lock_in:
            return self._active_lock_in.get("target", "")
        if self.stage in ("building_blocks", "register_rewrite") and self.block_idx < len(self.building_blocks):
            return self.building_blocks[self.block_idx].get("expectedTarget", "")
        if self.stage == "active_recall" and self.recall_idx < len(self.recall_prompts):
            targets = self.recall_prompts[self.recall_idx].get("expectedTargets") or []
            return targets[0] if targets else ""
        return ""

    async def aclose(self) -> None:
        await self.backend_client.aclose()


class LessonAgent(Agent):
    """LiveKit Agent driving structured hybrid stages and LLM tool-assisted Roleplay."""

    def __init__(
        self,
        *,
        orchestrator: LessonOrchestrator,
        tts: ElevenLabsTTS,
        stt: Any,
    ) -> None:
        self.orchestrator = orchestrator
        orchestrator.agent = self
        super().__init__(
            instructions=self._build_roleplay_instructions(),
            tts=tts,
            stt=stt,
        )

    def _build_roleplay_instructions(self) -> str:
        orch = self.orchestrator
        ai_role = orch.roleplay_cfg.get("aiRole") or "Local speaker"
        setting = orch.roleplay_cfg.get("setting") or orch.lesson_title
        goals_desc = "\n".join(
            f"- {g.get('id')}: {g.get('label')} — {g.get('description', '')}"
            + (" [ask the learner to write the exact detail]" if g.get("preferredModality") == "write" else "")
            for g in orch.roleplay_goals
        )
        return (
            f"You are playing the role of '{ai_role}' in a live Speaking & Writing {orch.target_lang_name} roleplay "
            f"(learner CEFR level: {orch.level}, native language: {orch.native_lang_name}).\n"
            f"Scene & setting: {setting}\n"
            f"Learner goals to complete in order:\n{goals_desc}\n\n"
            "STRICT RULES:\n"
            f"1. Speak in {orch.target_lang_name} in 1–2 short, natural conversational sentences (under 140 chars).\n"
            f"2. The learner may reply by voice OR by text (quiet mode). Treat typed replies seamlessly without asking them to unmute.\n"
            f"3. If the learner explicitly asks a question in {orch.native_lang_name} (e.g. 'how do I say…?'), "
            f"briefly answer and model the {orch.target_lang_name} phrase naturally, then continue in character.\n"
            "4. Implicit recasting: if the learner makes a small phrasing slip, naturally echo the idiomatic form and record it via `mark_roleplay_goal_complete`.\n"
            "5. Include one realistic detail or mild curveball (e.g., bus number, street, platform, price, or stop count).\n"
            "6. Whenever the learner satisfies a goal, IMMEDIATELY call `mark_roleplay_goal_complete` with that `goal_id`.\n"
            "7. NEVER output XML tags (<lang>), markdown, asterisks, bullets, emojis, or stage directions."
        )

    async def transcription_node(self, text, model_settings):
        async for chunk in strip_lang_tags_stream(text):
            yield chunk

    async def tts_node(self, text, model_settings):
        orch = self.orchestrator
        async for frame in stream_llm_tts(
            orch.synthesizer,
            text,
            speed=orch.model_speed,
        ):
            yield frame

    async def activate_roleplay_instructions(self) -> None:
        await self.update_instructions(self._build_roleplay_instructions())

    async def on_enter(self) -> None:
        self.orchestrator.session = self.session
        asyncio.create_task(self.orchestrator.start())

    async def on_user_turn_completed(
        self, turn_ctx: llm.ChatContext, new_message: llm.ChatMessage
    ) -> None:
        orch = self.orchestrator
        orch.session = self.session
        text = (new_message.text_content or "").strip()
        confidence = getattr(new_message, "transcript_confidence", None)

        if orch.completed or orch.wrapping_up or orch.paused:
            raise StopResponse()

        # In Quiet Mode or Write-Required stages, ignore accidental background mic audio
        if orch.quiet_mode:
            raise StopResponse()

        current_rp_goal = orch._current_roleplay_goal() if orch.stage == "roleplay" else None
        is_write_only_stage = (
            orch.stage in ("dictation", "listening_check", "lock_in", "register_rewrite")
            or (orch.stage == "roleplay" and current_rp_goal is not None and str(current_rp_goal.get("preferredModality") or "any") == "write")
        )
        if is_write_only_stage:
            raise StopResponse()

        if orch.stage != "roleplay":
            asyncio.create_task(orch.handle_structured_user_turn(text, confidence))
            raise StopResponse()

        cleaned_rp = strip_audio_event_tags(text)
        if is_non_speech_noise(
            cleaned_rp,
            expected_lang=orch.target_lang,
            secondary_lang=orch.explanation_lang,
            confidence=confidence,
        ):
            raise StopResponse()

        if cleaned_rp:
            text = cleaned_rp
            # Check UC-09 Native Rescue in roleplay before running LLM
            intent = await orch._classify_learner_intent(text)
            if intent == "question":
                asyncio.create_task(orch._answer_bilingual_question(text, modality="spoken"))
                raise StopResponse()

            orch.spoken_turns_count += 1
            orch.pronunciation_scores.append(90)
            goal_num, total_goals = orch._current_goal_progress()

            async def _record_spoken_rp_turn() -> None:
                orch._last_roleplay_user_modality = "spoken"
                orch._last_roleplay_user_turn_id = await orch._emit_lesson_turn(
                    speaker="user",
                    sender_label=f"You · Spoken (Goal {goal_num} of {total_goals})",
                    text=f"“{text}”",
                    modality="spoken",
                )

            asyncio.create_task(_record_spoken_rp_turn())

        orch.roleplay_turns += 1
        if orch.roleplay_turns >= 6 and not orch.wrapping_up:
            for g in orch.roleplay_goals:
                if g.get("id"):
                    orch.completed_goal_ids.add(g["id"])
            orch.wrapping_up = True
            asyncio.create_task(orch._finish_lesson_after_turn())

    @function_tool
    async def mark_roleplay_goal_complete(
        self,
        goal_id: str,
        user_said: str = "",
        natural_recast: str = "",
    ) -> str:
        """Call as soon as the learner achieves one of the roleplay goals.

        Args:
            goal_id: Exact ID of the completed goal (e.g. 'goal_1' or 'goal_2').
            user_said: Optional exact learner phrase if it could be phrased more naturally.
            natural_recast: Optional more idiomatic target-language phrasing of what the learner meant.
        """
        return await self.orchestrator.on_roleplay_goal_marked(
            goal_id=goal_id,
            user_said=user_said,
            natural_recast=natural_recast,
        )
