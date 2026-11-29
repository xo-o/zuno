package com.zuno.ai.data

import com.zuno.ai.ui.components.extractWordWithRangeAtOffset
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiFriendModelsTest {

    @Test
    fun parsesLearningCardsVoiceNoteAndFeedbackKind() {
        val msg = JSONObject(
            """
            {
              "id": "m1",
              "role": "assistant",
              "kind": "text",
              "text": "¡Buena palabra!",
              "translation": "Good word!",
              "metadata": {
                "learningCard": {
                  "type": "pronunciation",
                  "targetWord": "ferrocarril",
                  "syllables": [
                    {"text": "fe", "stressed": false},
                    {"text": "rro", "stressed": false},
                    {"text": "ca", "stressed": false},
                    {"text": "RRIL", "stressed": true}
                  ],
                  "cue": "Roll the double r (rr) cleanly."
                }
              }
            }
            """.trimIndent(),
        ).toMessage()

        val card = msg.learningCard as? AiFriendLearningCard.Pronunciation
        assertNotNull(card)
        assertEquals("ferrocarril", card!!.targetWord)
        assertEquals(4, card.syllables.size)
        assertTrue(card.syllables.last().stressed)

        val vnMsg = JSONObject(
            """
            {
              "id": "m2",
              "role": "user",
              "kind": "voice_note",
              "text": "ferrocarril",
              "feedback": "Great rolled rr and stress on -RRIL!",
              "metadata": {
                "feedbackKind": "praise",
                "voiceNote": {
                  "audioUrl": "https://r2.example/vn.m4a",
                  "durationSec": 4,
                  "waveform": [0.2, 0.7, 0.9],
                  "targetWord": "ferrocarril",
                  "score": 94
                }
              }
            }
            """.trimIndent(),
        ).toMessage()

        assertEquals("voice_note", vnMsg.kind)
        assertEquals("praise", vnMsg.feedbackKind)
        assertEquals(4, vnMsg.voiceNote?.durationSec)
        assertEquals(3, vnMsg.voiceNote?.waveform?.size)
    }

    @Test
    fun parsesStructuredExplanationAndWordLookupV2() {
        val explain = JSONObject(
            """
            {
              "sentenceSegments": [
                {"text": "¿Prefieres ", "highlight": false},
                {"text": "un café tranquilo", "highlight": true}
              ],
              "translation": "Do you prefer a quiet coffee?",
              "keyPhrases": [
                {"phrase": "un café tranquilo", "meaning": "a quiet coffee", "alreadySaved": true}
              ],
              "patterns": [
                {
                  "parts": [
                    {"text": "¿Prefieres", "isSlot": false},
                    {"text": "something", "isSlot": true}
                  ],
                  "explanation": "Ask what someone prefers."
                }
              ]
            }
            """.trimIndent(),
        ).toStructuredExplanation()

        assertNotNull(explain)
        assertEquals(2, explain!!.sentenceSegments.size)
        assertTrue(explain.keyPhrases.first().alreadySaved)
        assertTrue(explain.patterns.first().parts[1].isSlot)

        val lookup = JSONObject(
            """
            {
              "word": "tranquilo",
              "lemma": "tranquilo",
              "partOfSpeech": "adj.",
              "translation": "calm, quiet, relaxed",
              "grammarNote": "agrees with masculine café",
              "inflectionNote": "Feminine: tranquila · una tarde tranquila",
              "exampleSentence": "Un café tranquilo.",
              "exampleTranslation": "A quiet coffee.",
              "moreExamples": [
                {"sentence": "Es un barrio tranquilo.", "translation": "It's a quiet neighborhood."}
              ],
              "alreadySaved": false
            }
            """.trimIndent(),
        ).toWordLookupResult()

        assertEquals("agrees with masculine café", lookup.grammarNote)
        assertEquals(1, lookup.moreExamples.size)
        assertEquals("un café tranquilo", normalizeVocabPhraseKey("“Un café tranquilo”"))

        val hit = extractWordWithRangeAtOffset("¿Prefieres un café tranquilo o salir?", 22)
        assertEquals("tranquilo", hit?.first)
        assertEquals(19..27, hit?.second)
    }
}
