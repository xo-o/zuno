import asyncio
import unittest
from unittest.mock import AsyncMock

import sys
import os
sys.path.insert(0, os.path.dirname(__file__))

from lesson_flow import LessonOrchestrator, _compute_blank_lengths
from voices import ElevenLabsSynthesizer, create_elevenlabs_tts


class LessonFlowTest(unittest.TestCase):
    def _make_orch(self):
        events = []

        async def _broadcast(ev):
            events.append(ev)

        synth = ElevenLabsSynthesizer(api_key="test-key", tutor_id="sofia")
        tts = create_elevenlabs_tts(synthesizer=synth)
        meta = {
            "lessonId": "les_1",
            "lessonTitle": "Elige el autobús adecuado",
            "nativeLanguage": "en",
            "targetLanguage": "es",
            "targetLanguageName": "Spanish",
            "nativeLanguageName": "English",
            "level": "B1",
            "curriculum": {
                "targetPhrases": [
                    {
                        "id": "p1",
                        "setupNative": "To politely ask if this bus goes downtown, say:",
                        "phrase": "Disculpe, ¿este autobús va al centro?",
                        "translation": "Excuse me, does this bus go downtown?",
                        "focusWord": "autobús",
                        "syllables": "au · to · BÚS",
                        "pronunciationCue": "Stress final syllable",
                        "chunks": ["va al centro", "este autobús"],
                    }
                ],
                "buildingBlocks": [
                    {
                        "promptNative": "Now ask if this bus goes to the train station.",
                        "newWord": "la estación",
                        "meaning": "train station",
                        "stemHint": "¿Este autobús…?",
                        "expectedTarget": "¿Este autobús va a la estación?",
                    }
                ],
                "recallPrompts": [
                    {
                        "situationNative": "The doors open. Ask the driver which bus goes downtown.",
                        "firstWordHint": "Disculpe, ¿qué…",
                        "expectedTargets": ["Disculpe, ¿este autobús va al centro?"],
                    }
                ],
                "roleplay": {
                    "aiRole": "Bus driver",
                    "setting": "Bus terminal",
                    "goals": [
                        {"id": "goal_1", "label": "Ask route", "description": "Ask if this bus goes downtown"},
                        {"id": "goal_2", "label": "Ask stops", "description": "Ask how many stops to downtown"},
                    ],
                },
            },
        }
        return LessonOrchestrator(meta=meta, tts=tts, synthesizer=synth, broadcast=_broadcast), events

    def test_compute_blank_lengths(self):
        lengths = _compute_blank_lengths("Disculpe, ¿este autobús va al centro?")
        self.assertEqual(lengths, [8, 4, 7, 2, 2])

    def test_roleplay_goals_payload_tracks_completion(self):
        orch, _ = self._make_orch()
        initial = orch._roleplay_goals_payload()
        self.assertEqual(len(initial), 2)
        self.assertTrue(initial[0]["current"])
        self.assertFalse(initial[0]["completed"])
        self.assertFalse(initial[1]["current"])

        orch.completed_goal_ids.add("goal_1")
        after = orch._roleplay_goals_payload()
        self.assertTrue(after[0]["completed"])
        self.assertFalse(after[0]["current"])
        self.assertTrue(after[1]["current"])

    def test_teach_model_speaks_bilingual_prompt_in_single_call(self):
        orch, _ = self._make_orch()
        orch._speak = AsyncMock()

        async def _run():
            await orch.start()

        asyncio.run(_run())
        orch._speak.assert_awaited_once()
        spoken_arg = orch._speak.call_args.args[0]
        self.assertIn("To politely ask if this bus goes downtown, say:", spoken_arg)
        self.assertIn("Disculpe, ¿este autobús va al centro?", spoken_arg)
        self.assertEqual(orch.stage, "shadow_drill")

    def test_intent_classification_and_unified_question_reply(self):
        orch, events = self._make_orch()
        orch.stage = "shadow_drill"
        orch._quick_llm_json = AsyncMock(side_effect=[
            {"intent": "question"},
            {"answer": "‘Centro’ means downtown, as in va al centro."},
        ])
        orch._speak = AsyncMock()

        async def _run():
            await orch.handle_structured_user_turn("What does centro mean?", 0.95)

        asyncio.run(_run())
        self.assertEqual(orch.phrase_retries, 0)
        self.assertEqual(len(orch.pronunciation_scores), 0)
        orch._speak.assert_awaited_once()
        turn_events = [e for e in events if e.get("type") == "lesson_turn"]
        self.assertEqual(len(turn_events), 2)
        self.assertEqual(turn_events[0]["speaker"], "user")
        self.assertEqual(turn_events[1]["speaker"], "agent")
        self.assertIn("downtown", turn_events[1]["text"])

    def test_wrong_script_transcript_rejected_as_noise(self):
        from lesson_flow import score_pronunciation

        score, is_noise = score_pronunciation("חוך חביובין רטלי", "How have you been lately?", "lately", 0.9)
        self.assertEqual(score, 0)
        self.assertTrue(is_noise)

        score_ok, is_noise_ok = score_pronunciation("How have you been lately?", "How have you been lately?", "lately", 0.95)
        self.assertGreaterEqual(score_ok, 90)
        self.assertFalse(is_noise_ok)

    def test_streaming_agent_caption_emits_turn_then_updates(self):
        orch, events = self._make_orch()
        orch.caption_streaming_active = True

        async def _run():
            await orch.on_agent_caption("seg-1", "Excuse", False)
            await orch.on_agent_caption("seg-1", "Excuse me, does this bus", False)
            await orch.on_agent_caption("seg-1", "Excuse me, does this bus go downtown?", True)

        asyncio.run(_run())
        turns = [e for e in events if e.get("type") == "lesson_turn"]
        updates = [e for e in events if e.get("type") == "lesson_turn_update"]
        self.assertEqual(len(turns), 1)
        self.assertEqual(turns[0]["id"], "seg-1")
        self.assertFalse(turns[0]["isFinal"])
        self.assertEqual(len(updates), 2)
        self.assertFalse(updates[0]["isFinal"])
        self.assertTrue(updates[1]["isFinal"])
        self.assertEqual(updates[1]["text"], "Excuse me, does this bus go downtown?")

    def test_writing_grader_diacritic_tolerant_and_keyboard_tip(self):
        from writing_grader import grade_written_target, mask_word_in_text

        g = grade_written_target(
            "Disculpe, este autobus va al centro",
            ["Disculpe, ¿este autobús va al centro?"],
            "es",
            keyboard_tip_eligible=True,
        )
        self.assertTrue(g.passed)
        self.assertTrue(g.diacritic_only)
        self.assertTrue(g.show_keyboard_tip)
        self.assertGreaterEqual(g.score, 90)
        self.assertIn("autobús", g.polished_text)

        # CJK non-space script support
        g_ja = grade_written_target("すみません", ["すみません"], "ja")
        self.assertTrue(g_ja.passed)
        self.assertEqual(g_ja.score, 100)

        # UC-05 word spoiler masking
        masked, ranges = mask_word_in_text("“¿Este autobús pasa por la estación?”", "estación")
        self.assertIn("[••••••]", masked)
        self.assertNotIn("estación", masked)
        self.assertEqual(len(ranges), 1)

    def test_uc01_dictation_hides_text_then_reveals_on_submit(self):
        orch, events = self._make_orch()
        orch.dictation_items = [
            {
                "id": "dict_1",
                "promptNative": "Listen carefully, then type the exact sentence you heard.",
                "audioText": "Disculpe, ¿este autobús va al centro?",
                "translation": "Excuse me, does this bus go downtown?",
                "focusWord": "autobús",
            }
        ]
        orch._speak = AsyncMock()

        async def _run():
            await orch._enter_dictation(0)
            # Audio prompt bubble must hide text
            audio_turns = [e for e in events if e.get("type") == "lesson_turn" and e.get("modality") == "audio_prompt"]
            self.assertEqual(len(audio_turns), 1)
            self.assertTrue(audio_turns[0]["textHidden"])
            self.assertEqual(audio_turns[0]["text"], "")
            # Submit diacritic-free answer
            await orch.handle_text_turn("c-1", "Disculpe, este autobus va al centro", "typed")

        asyncio.run(_run())
        evals = [e for e in events if e.get("type") == "writing_eval"]
        self.assertEqual(len(evals), 1)
        self.assertTrue(evals[0]["passed"])
        self.assertTrue(evals[0]["diacriticOnly"])
        self.assertTrue(evals[0]["showKeyboardTip"])
        # Audio prompt was revealed via lesson_turn_update
        reveal_updates = [e for e in events if e.get("type") == "lesson_turn_update" and e.get("textHidden") is False]
        self.assertEqual(len(reveal_updates), 1)
        self.assertIn("autobús", reveal_updates[0]["text"])

    def test_uc05_speak_to_write_lock_in_masks_prior_bubble(self):
        orch, events = self._make_orch()
        orch.target_phrases[0]["lockInWord"] = {"target": "autobús", "meaningNative": "bus"}
        orch.stage = "shadow_drill"
        orch._speak = AsyncMock()

        async def _run():
            await orch.handle_structured_user_turn("Disculpe, ¿este autobús va al centro?", 0.96)
            self.assertEqual(orch.stage, "lock_in")
            # Prior user spoken bubble must be masked
            mask_updates = [e for e in events if e.get("type") == "lesson_turn_update" and "[••••••]" in str(e.get("text", ""))]
            self.assertEqual(len(mask_updates), 1)
            # Now submit typed recall without accent -> still passes
            await orch.handle_text_turn("c-lock", "autobus", "typed")

        asyncio.run(_run())
        self.assertIn("p1", orch.lock_in_completed_ids)
        self.assertEqual(len(orch.writing_scores), 1)
        self.assertGreaterEqual(orch.writing_scores[0], 90)

    def test_uc12_consecutive_noise_triggers_adaptive_text_fallback_with_no_penalty(self):
        orch, events = self._make_orch()
        orch.stage = "shadow_drill"
        orch._speak = AsyncMock()

        async def _run():
            await orch.handle_structured_user_turn("", 0.1)
            await orch.handle_structured_user_turn("...", 0.1)

        asyncio.run(_run())
        self.assertEqual(orch.phrase_retries, 0)
        alerts = [e for e in events if e.get("type") == "audio_alert"]
        self.assertEqual(len(alerts), 1)
        self.assertEqual(alerts[0]["kind"], "noise_detected")

    def test_uc13_pause_checkpoint_and_resume_restores_stage_and_scores(self):
        orch, events = self._make_orch()
        orch.stage = "active_recall"
        orch.recall_idx = 0
        orch.pronunciation_scores = [91]
        orch.writing_scores = [88]
        orch.spoken_turns_count = 3
        orch.written_turns_count = 2
        orch._speak = AsyncMock()

        async def _run():
            await orch.handle_client_action("pause_session")

        asyncio.run(_run())
        cp_events = [e for e in events if e.get("type") == "lesson_checkpoint"]
        self.assertEqual(len(cp_events), 1)
        self.assertEqual(cp_events[0]["stageNumber"], 3)

        # Resume in a fresh orchestrator from checkpoint payload
        cp_payload = orch.build_checkpoint_payload(status="paused")
        resumed_meta = {**orch.meta, "checkpoint": cp_payload}
        resumed_events = []

        async def _b2(ev):
            resumed_events.append(ev)

        resumed = LessonOrchestrator(meta=resumed_meta, tts=orch.tts, synthesizer=orch.synthesizer, broadcast=_b2)
        resumed._speak = AsyncMock()
        asyncio.run(resumed.start())
        self.assertEqual(resumed.stage, "active_recall")
        self.assertEqual(resumed.pronunciation_scores, [91])
        self.assertEqual(resumed.writing_scores, [88])

    def test_translate_action_targets_exact_turn_id_without_rescue_penalty(self):
        orch, events = self._make_orch()
        orch._quick_llm_json = AsyncMock(return_value={"translation": "Excuse me, does this bus go downtown?"})
        orch.last_tutor_turn_id = "turn-latest"

        async def _run():
            await orch.handle_client_action(
                "translate",
                '{"turnId": "turn-older", "text": "Disculpe, ¿este autobús va al centro?"}',
            )

        asyncio.run(_run())
        self.assertEqual(orch.rescue_count, 0)
        updates = [e for e in events if e.get("type") == "lesson_turn_update"]
        self.assertEqual(len(updates), 1)
        self.assertEqual(updates[0]["id"], "turn-older")
        self.assertIn("downtown", updates[0]["translation"])

    def test_partial_finish_early_emits_speaking_and_writing_scores(self):
        orch, events = self._make_orch()
        orch.pronunciation_scores = [92]
        orch.writing_scores = [86]
        orch.spoken_turns_count = 4
        orch.written_turns_count = 3

        asyncio.run(orch.handle_client_action("finish_early"))
        comp = [e for e in events if e.get("type") == "lesson_complete"]
        self.assertEqual(len(comp), 1)
        ev = comp[0]["evaluation"]
        self.assertTrue(ev["partial"])
        self.assertEqual(ev["speakingScore"], 92)
        self.assertEqual(ev["writingScore"], 86)


if __name__ == "__main__":
    unittest.main()
