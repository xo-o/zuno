import asyncio
import os
import unittest
from unittest.mock import AsyncMock, patch

from audio_hygiene import (
    is_non_speech_noise,
    script_matches_expected,
    strip_audio_event_tags,
)


class TestAudioHygiene(unittest.TestCase):
    def test_strip_audio_event_tags(self):
        self.assertEqual(strip_audio_event_tags("(coughing)"), "")
        self.assertEqual(strip_audio_event_tags("[music]"), "")
        self.assertEqual(strip_audio_event_tags("(background noise) Hola"), "Hola")
        self.assertEqual(strip_audio_event_tags("Buenos días (laughter)"), "Buenos días")

    def test_non_speech_tags_rejected(self):
        self.assertTrue(is_non_speech_noise("(coughing)", expected_lang="es"))
        self.assertTrue(is_non_speech_noise("[background noise]", expected_lang="en"))
        self.assertTrue(is_non_speech_noise("...", expected_lang="en"))
        self.assertTrue(is_non_speech_noise("uh", expected_lang="en", confidence=0.4))
        self.assertFalse(is_non_speech_noise("Hola, ¿cómo estás?", expected_lang="es", confidence=0.9))

    def test_script_matching_multilingual(self):
        # Wrong-script hallucinations rejected for both Latin and non-Latin targets
        self.assertFalse(script_matches_expected("חוך חביובין", ["en"]))
        self.assertFalse(script_matches_expected("Привет мир", ["ja"]))
        self.assertFalse(script_matches_expected("مرحبا", ["ko"]))
        # Valid scripts accepted
        self.assertTrue(script_matches_expected("こんにちは", ["ja"]))
        self.assertTrue(script_matches_expected("東京に行きます", ["ja"]))
        self.assertTrue(script_matches_expected("안녕하세요", ["ko"]))
        self.assertTrue(script_matches_expected("مرحبا كيف حالك", ["ar"]))
        self.assertTrue(script_matches_expected("नमस्ते", ["hi"]))
        self.assertTrue(script_matches_expected("Привет", ["ru"]))
        # Bilingual secondary language accepted
        self.assertTrue(script_matches_expected("How do you say coffee?", ["ja", "en"]))

    def test_score_pronunciation_non_latin_and_audio_events(self):
        from lesson_flow import score_pronunciation

        score, is_noise = score_pronunciation("(coughing)", "Hola", "Hola", None, lang="es")
        self.assertEqual(score, 0)
        self.assertTrue(is_noise)

        score_ja, is_noise_ja = score_pronunciation("Привет", "こんにちは", "こんにちは", None, lang="ja")
        self.assertEqual(score_ja, 0)
        self.assertTrue(is_noise_ja)

        score_ja_ok, is_noise_ja_ok = score_pronunciation("こんにちは", "こんにちは", "こんにちは", None, lang="ja")
        self.assertGreaterEqual(score_ja_ok, 85)
        self.assertFalse(is_noise_ja_ok)

    def test_noise_alert_cooldown_prevents_spam(self):
        from lesson_flow import LessonOrchestrator

        events = []

        async def _broadcast(ev):
            events.append(ev)

        orch = LessonOrchestrator(
            meta={"targetLanguage": "es", "nativeLanguage": "en", "curriculum": {"targetPhrases": []}},
            tts=None,
            synthesizer=None,
            broadcast=_broadcast,
        )
        orch._speak = AsyncMock()

        async def _run():
            await orch._handle_noise_input("hola")
            await orch._handle_noise_input("hola")  # triggers audio_alert #1
            await orch._handle_noise_input("hola")
            await orch._handle_noise_input("hola")  # within 30s cooldown -> should NOT spam alert

        asyncio.run(_run())
        alerts = [e for e in events if e.get("type") == "audio_alert"]
        self.assertEqual(len(alerts), 1)

    def test_create_stt_disables_audio_events_and_wires_keyterms(self):
        import agent

        terms = agent.extract_session_keyterms({
            "curriculum": {
                "targetPhrases": [
                    {"focusWord": "madrugada", "phrase": "Me levanto de madrugada"},
                    {"focusWord": "madrugada", "phrase": "Me levanto de madrugada"},
                ]
            }
        })
        self.assertEqual(terms, ["madrugada", "Me levanto de madrugada"])

        with patch.dict(os.environ, {"ELEVENLABS_API_KEY": "test-key"}, clear=False):
            with patch.object(agent.elevenlabs, "STT") as mock_el_stt:
                agent.create_stt("es", native_language="en", multilingual=True, keyterms=terms)
                mock_el_stt.assert_called_once()
                kwargs = mock_el_stt.call_args.kwargs
                self.assertIs(kwargs["tag_audio_events"], False)
                self.assertEqual(kwargs["keyterms"], terms)


if __name__ == "__main__":
    unittest.main()
