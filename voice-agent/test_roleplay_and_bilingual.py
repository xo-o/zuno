import asyncio
import os
import sys
import unittest
from unittest.mock import AsyncMock

sys.path.insert(0, os.path.dirname(__file__))

from bilingual import (
    clean_text_for_tts,
    detect_clause_language,
    iter_streaming_sentences,
    strip_lang_tags,
    strip_lang_tags_stream,
    strip_romanization,
)
from roleplay_flow import RoleplayOrchestrator
from voices import (
    ElevenLabsSynthesizer,
    TUTOR_CATALOG,
    create_elevenlabs_tts,
    resolve_elevenlabs_voice,
    resolve_tutor_name,
    stream_llm_tts,
)


class ElevenLabsAndRoleplayTest(unittest.TestCase):
    def test_strip_legacy_lang_tags_and_romanization(self):
        self.assertEqual(
            strip_lang_tags('<lang code="en">Sure, that means bill.</lang> <lang code="es">¿Te traigo la cuenta?</lang>'),
            "Sure, that means bill. ¿Te traigo la cuenta?",
        )
        self.assertEqual(
            strip_lang_tags("[en]Try saying:[/en] [es]Un café con leche[/es]"),
            "Try saying: Un café con leche",
        )
        self.assertEqual(
            strip_romanization("こんにちは (konnichiwa)"),
            "こんにちは",
        )
        self.assertEqual(
            strip_romanization("নমস্কার (nomoshkar)"),
            "নমস্কার",
        )
        self.assertEqual(
            strip_romanization("Καλημέρα (kalimera)"),
            "Καλημέρα",
        )
        self.assertEqual(
            clean_text_for_tts("Hola, how are you? Estoy bien"),
            "Hola, how are you? Estoy bien",
        )

    def test_strip_lang_tags_stream_across_chunk_boundaries(self):
        deltas = [
            "<lang",
            ' code="en">',
            "Sure, ",
            "that means check.</la",
            "ng> <lang code=",
            '"es">¿La cuenta?</lang>',
        ]

        async def _run():
            async def _gen():
                for d in deltas:
                    yield d

            out = []
            async for chunk in strip_lang_tags_stream(_gen()):
                out.append(chunk)
            return "".join(out)

        result = asyncio.run(_run())
        self.assertEqual(result, "Sure, that means check. ¿La cuenta?")

    def test_mixed_language_utterance_synthesizes_in_single_pass_without_dual_speak(self):
        synth = ElevenLabsSynthesizer(api_key="test-key", tutor_id="sofia")
        calls: list[tuple[str, float]] = []

        async def _fake_stream_pcm(text: str, speed: float = 1.0):
            calls.append((text, speed))
            yield b"\x00\x01" * 960  # 40ms of 24kHz mono PCM

        synth.stream_pcm_chunks = _fake_stream_pcm  # type: ignore[method-assign]

        async def _run():
            async def _tokens():
                # Short mixed greeting merges into a single unified ElevenLabs synthesis call
                for tok in ["Hola, ", "how are you? ", "Estoy bien."]:
                    yield tok

            frames = []
            async for fr in stream_llm_tts(synth, _tokens(), speed=1.0):
                frames.append(fr)
            return frames

        frames = asyncio.run(_run())
        self.assertTrue(len(frames) > 0)
        self.assertEqual(len(calls), 1)
        self.assertEqual(calls[0][0], "Hola, how are you? Estoy bien.")

    def test_streaming_sentences_keeps_inline_quotes_intact(self):
        async def _run():
            async def _tokens():
                yield 'Try asking the barista: "¿Tienen leche de avena?" '
                yield "Then listen for their reply."

            out = []
            async for s in iter_streaming_sentences(_tokens()):
                out.append(s)
            return out

        sentences = asyncio.run(_run())
        self.assertEqual(len(sentences), 2)
        self.assertEqual(sentences[0], 'Try asking the barista: "¿Tienen leche de avena?"')
        self.assertEqual(sentences[1], "Then listen for their reply.")

    def test_roleplay_orchestrator_goals_and_rescue_actions(self):
        events = []

        async def _broadcast(ev):
            events.append(ev)

        synth = ElevenLabsSynthesizer(api_key="test-key", tutor_id="sofia")
        tts = create_elevenlabs_tts(synthesizer=synth)
        meta = {
            "mode": "roleplay",
            "roleplayId": "rp_1",
            "conversationId": "conv_1",
            "nativeLanguage": "en",
            "nativeLanguageName": "English",
            "targetLanguage": "es",
            "targetLanguageName": "Spanish",
            "varietyName": "Latin America Spanish",
            "level": "B1",
            "roleplay": {
                "id": "rp_1",
                "title": "Ordering at a café",
                "scenario": "Ordering coffee and handling out-of-stock milk",
                "userRole": "Customer",
                "aiRole": "Barista",
                "setting": "Busy morning café in Mexico City.",
                "goals": [
                    {"id": "goal_1", "label": "Order coffee", "description": "Order a drink politely", "samplePhrase": "¿Me das un café con leche, por favor?"},
                    {"id": "goal_2", "label": "Ask alternative", "description": "Ask for another milk option", "samplePhrase": "¿Tienen leche de almendra?"},
                ],
            },
        }
        orch = RoleplayOrchestrator(meta=meta, tts=tts, synthesizer=synth, broadcast=_broadcast)
        orch._quick_llm_json = AsyncMock(side_effect=[
            {"suggestion": "¿Tienen leche de almendra?", "translation": "Do you have almond milk?"},
            {"translation": "Hi! What can I get for you today?"},
        ])

        async def _run():
            await orch.broadcast_stage()
            await orch.emit_turn(
                speaker="agent",
                sender_label=orch.sender_role_label,
                text="¡Hola! ¿Qué te sirvo hoy?",
                actions=["translate", "listen_slow"],
            )
            msg = await orch.on_goal_completed("goal_1", "Yo quiero cafe", "Me gustaría un café")
            self.assertNotIn("<lang", msg)
            await orch.handle_client_action("hint")
            await orch.handle_client_action("translate")

        asyncio.run(_run())
        stage_events = [e for e in events if e.get("type") == "lesson_stage"]
        self.assertEqual(len(stage_events), 2)
        self.assertTrue(stage_events[1]["roleplayGoals"][0]["completed"])
        self.assertTrue(stage_events[1]["roleplayGoals"][1]["current"])

        rescue_events = [e for e in events if e.get("type") == "rescue_payload"]
        actions = [e.get("action") for e in rescue_events]
        self.assertIn("recast", actions)
        self.assertIn("hint", actions)
        self.assertIn("translate", actions)

    def test_free_talk_user_language_default_and_clean_instructions(self):
        from unittest.mock import patch
        from agent import ConversationalAgent, can_use_multi_stt, create_stt
        import livekit.plugins.elevenlabs as elevenlabs

        self.assertEqual(
            detect_clause_language("No problem, tell me about a trip!", "en", "es", "en"),
            "en",
        )
        self.assertEqual(
            detect_clause_language("¡Claro! ¿Cómo estás hoy?", "en", "es", "en"),
            "es",
        )
        with patch.dict(os.environ, {"ELEVENLABS_API_KEY": "test-eleven-key"}, clear=False):
            self.assertTrue(can_use_multi_stt("es", "en"))
            self.assertTrue(can_use_multi_stt("ko", "en"))
            stt_engine = create_stt("en", native_language="es", multilingual=True)
            self.assertIsInstance(stt_engine, elevenlabs.STT)
            self.assertEqual(stt_engine._opts.model_id, "scribe_v2_realtime")
            self.assertEqual(stt_engine._opts.language_code.language, "en")
            self.assertEqual([l.language for l in stt_engine._opts.secondary_languages], ["es"])

        with patch.dict(os.environ, {"ELEVENLABS_API_KEY": "", "ELEVEN_API_KEY": ""}, clear=False):
            self.assertTrue(can_use_multi_stt("es", "en"))
            self.assertFalse(can_use_multi_stt("ko", "en"))

        fake_stt = unittest.mock.MagicMock()
        agent = ConversationalAgent(
            stt=fake_stt,
            language="ko",
            target_language_name="Korean",
            native_language="en",
            native_language_name="English",
            conversation_kind="freetalk",
            teach_in_target=False,
            multi_stt_active=False,
        )
        self.assertTrue(agent.is_free_talk)
        self.assertEqual(agent.default_spoken_lang, "en")
        self.assertNotIn('<lang code="', agent.instructions)
        asyncio.run(agent.set_listening_language("ko"))
        fake_stt.update_options.assert_called_with(language="ko")

    def test_live_caption_text_output_streams_and_flushes(self):
        from agent import LiveCaptionTextOutput

        captured = []

        async def _on_caption(seg_id, text, is_final):
            captured.append((seg_id, text, is_final))

        async def _run():
            out = LiveCaptionTextOutput(on_caption=_on_caption)
            await out.capture_text("<lang code=\"es\">Hola</lang>")
            await out.capture_text(" amigo")
            out.flush()
            await asyncio.sleep(0.01)
            self.assertTrue(out.was_streamed("Hola amigo"))

        asyncio.run(_run())
        self.assertEqual(len(captured), 3)
        self.assertEqual(captured[0][1], "Hola")
        self.assertFalse(captured[0][2])
        self.assertEqual(captured[1][1], "Hola amigo")
        self.assertFalse(captured[1][2])
        self.assertEqual(captured[2][1], "Hola amigo")
        self.assertTrue(captured[2][2])
        self.assertEqual(captured[0][0], captured[2][0])

    def test_tutor_catalog_six_elevenlabs_tutors_1_to_1_mapping(self):
        self.assertEqual(len(TUTOR_CATALOG), 6)
        voice_ids = {spec["voice_id"] for spec in TUTOR_CATALOG.values()}
        self.assertEqual(len(voice_ids), 6)
        self.assertEqual(resolve_tutor_name("sofia"), "Sofía")
        self.assertEqual(resolve_tutor_name("lucas"), "Lucas")
        self.assertEqual(resolve_tutor_name("ethan"), "Ethan")
        self.assertEqual(resolve_tutor_name("claire"), "Claire")
        self.assertEqual(resolve_tutor_name("elena"), "Sofía")
        self.assertEqual(
            resolve_elevenlabs_voice(tutor_id="sofia"),
            "DODLEQrClDo8wCz460ld",
        )
        self.assertEqual(
            resolve_elevenlabs_voice(tutor_id="lucas"),
            "cjVigY5qzO86Huf0OWal",
        )

    def test_cefr_level_calibration_in_free_talk_and_roleplay(self):
        from agent import ConversationalAgent
        from roleplay_flow import RoleplayAgent

        a1_agent = ConversationalAgent(
            language="es",
            target_language_name="Spanish",
            native_language="en",
            native_language_name="English",
            level="A1",
            conversation_kind="freetalk",
            teach_in_target=False,
        )
        self.assertIn("CEFR A1 (Beginner)", a1_agent.instructions)

        c1_agent = ConversationalAgent(
            language="es",
            target_language_name="Spanish",
            native_language="en",
            native_language_name="English",
            level="C1",
            conversation_kind="freetalk",
            teach_in_target=True,
        )
        self.assertIn("CEFR C1 (Advanced)", c1_agent.instructions)

        async def _noop(ev):
            pass

        synth = ElevenLabsSynthesizer(api_key="test-key", tutor_id="sofia")
        tts = create_elevenlabs_tts(synthesizer=synth)
        orch_a1 = RoleplayOrchestrator(
            meta={
                "level": "A1",
                "targetLanguage": "es",
                "targetLanguageName": "Spanish",
                "nativeLanguage": "en",
                "nativeLanguageName": "English",
                "roleplay": {
                    "id": "rp-1",
                    "title": "Ordering coffee",
                    "scenario": "Order a coffee",
                    "userRole": "Customer",
                    "aiRole": "Barista",
                    "setting": "A friendly neighborhood café.",
                },
            },
            tts=tts,
            synthesizer=synth,
            broadcast=_noop,
        )
        rp_agent = RoleplayAgent(orchestrator=orch_a1, tts=tts, stt=None)
        self.assertIn("CEFR A1 (Beginner)", rp_agent.instructions)
        self.assertIn("LEVEL-APPROPRIATE REALISM", rp_agent.instructions)

    def test_ai_friend_target_first_rescue_and_cefr_endpointing(self):
        from agent import ConversationalAgent, cefr_endpointing_params

        # Endpointing scales patiently for beginners and snappily for B2+
        self.assertEqual(cefr_endpointing_params("A1", True), (1.20, 0.70))
        self.assertEqual(cefr_endpointing_params("A2", True), (0.95, 0.60))
        self.assertEqual(cefr_endpointing_params("B1", True), (0.75, 0.50))
        self.assertEqual(cefr_endpointing_params("B2", True), (0.55, 0.45))
        self.assertEqual(cefr_endpointing_params("C1", True), (0.55, 0.45))
        self.assertEqual(cefr_endpointing_params("A1", False), (1.6, 0.70))

        # AI Friend A1 with teach_in_target=False MUST still be target-language-first with 90/10 rescue
        a1_friend = ConversationalAgent(
            language="ja",
            target_language_name="Japanese",
            native_language="en",
            native_language_name="English",
            level="A1",
            conversation_kind="freetalk",
            is_ai_friend=True,
            teach_in_target=False,
            tutor_id="mateo",
            tutor_name="Mateo",
        )
        self.assertFalse(a1_friend.is_free_talk)
        self.assertEqual(a1_friend.default_spoken_lang, "ja")
        self.assertIn("90/10 BEGINNER RESCUE", a1_friend.instructions)
        self.assertNotIn("USER-LANGUAGE DEFAULT", a1_friend.instructions)
        self.assertNotIn("under 140 characters", a1_friend.instructions)

        # AI Friend B1 uses 95/5 target-first flow
        b1_friend = ConversationalAgent(
            language="pl",
            target_language_name="Polish",
            native_language="en",
            native_language_name="English",
            level="B1",
            conversation_kind="freetalk",
            is_ai_friend=True,
            teach_in_target=False,
            tutor_id="sofia",
            tutor_name="Sofía",
        )
        self.assertFalse(b1_friend.is_free_talk)
        self.assertIn("95/5 TARGET-FIRST FLOW", b1_friend.instructions)

        # AI Friend C1 with explicit Immersion (explanation_language == target) uses 100% immersion
        c1_friend_immersion = ConversationalAgent(
            language="fr",
            target_language_name="French",
            native_language="en",
            native_language_name="English",
            explanation_language="fr",
            explanation_language_name="French",
            level="C1",
            conversation_kind="freetalk",
            is_ai_friend=True,
            tutor_id="claire",
            tutor_name="Claire",
        )
        self.assertIn("IMMERSION RULE: Stay 100% in French", c1_friend_immersion.instructions)

        # AI Friend C1 with explicit non-target teaching language respects it (no silent C1 override)
        c1_friend_spanish_explain = ConversationalAgent(
            language="fr",
            target_language_name="French",
            native_language="en",
            native_language_name="English",
            explanation_language="es",
            explanation_language_name="Spanish",
            level="C1",
            conversation_kind="freetalk",
            is_ai_friend=True,
            tutor_id="claire",
            tutor_name="Claire",
        )
        self.assertIn("95/5 TARGET-FIRST FLOW", c1_friend_spanish_explain.instructions)
        self.assertIn("1-sentence Spanish aside", c1_friend_spanish_explain.instructions)

        # Home Free Talk with 3rd teaching language (App=English, Target=Japanese, Explanations=Spanish)
        home_ja_via_es = ConversationalAgent(
            language="ja",
            target_language_name="Japanese",
            native_language="en",
            native_language_name="English",
            explanation_language="es",
            explanation_language_name="Spanish",
            level="A2",
            conversation_kind="freetalk",
            is_ai_friend=False,
            tutor_id="zuno",
            tutor_name="Zuno",
        )
        self.assertTrue(home_ja_via_es.is_free_talk)
        self.assertEqual(home_ja_via_es.default_spoken_lang, "es")
        self.assertIn("Speak in Spanish by default", home_ja_via_es.instructions)

    def test_home_free_talk_zuno_identity_and_mid_call_text_turn(self):
        from agent import ConversationalAgent

        events = []

        async def _broadcast(payload):
            events.append(payload)

        class _FakeSession:
            def __init__(self):
                self.interrupted = False
                self.reply_inputs = []

            def interrupt(self):
                self.interrupted = True

            def generate_reply(self, user_input=None, instructions=None):
                self.reply_inputs.append(user_input)

        agent = ConversationalAgent(
            language="es",
            target_language_name="Spanish",
            native_language="en",
            native_language_name="English",
            level="B1",
            conversation_kind="freetalk",
            is_ai_friend=False,
            teach_in_target=False,
            tutor_id="sofia",
            tutor_name="Sofía",
            broadcast=_broadcast,
        )
        self.assertIn("You are Zuno,", agent.instructions)
        self.assertNotIn("You are Sofía", agent.instructions)

        fake_session = _FakeSession()
        agent._activity = type("_Act", (), {"session": fake_session})()
        # LiveKit Agent.session property reads from _activity.session
        asyncio.run(agent.set_input_mode(mode="quiet", mic_muted=True))
        self.assertTrue(agent.quiet_mode)
        asyncio.run(agent.handle_text_turn("How do I ask for the check?"))
        self.assertTrue(fake_session.interrupted)
        self.assertEqual(fake_session.reply_inputs, ["How do I ask for the check?"])
        self.assertEqual(len(events), 1)
        self.assertEqual(events[0]["speaker"], "user")
        self.assertEqual(events[0]["modality"], "written")
        self.assertEqual(events[0]["text"], "How do I ask for the check?")

    def test_conversational_agent_hydrates_chat_ctx_on_resume(self):
        from agent import ConversationalAgent

        agent = ConversationalAgent(
            language="es",
            target_language_name="Spanish",
            native_language="en",
            native_language_name="English",
            level="B1",
            conversation_kind="freetalk",
            is_ai_friend=False,
            teach_in_target=False,
            tutor_id="zuno",
            tutor_name="Zuno",
            resume=True,
            history_messages=[
                {"role": "user", "text": "How do I order coffee in Madrid?"},
                {"role": "assistant", "text": "Say 'Un café con leche, por favor.'"},
                {"role": "user", "text": ""},
            ],
        )
        msgs = [
            (m.role, m.text_content)
            for m in agent.chat_ctx.items
            if getattr(m, "role", None) in ("user", "assistant")
        ]
        self.assertEqual(
            msgs,
            [
                ("user", "How do I order coffee in Madrid?"),
                ("assistant", "Say 'Un café con leche, por favor.'"),
            ],
        )


if __name__ == "__main__":
    unittest.main()
