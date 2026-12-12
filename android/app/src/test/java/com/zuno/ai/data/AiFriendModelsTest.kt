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

        val card = msg.learningCard as? ChatLearningCard.Pronunciation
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

    @Test
    fun parsesFreeTalkPracticeBridgeCallSummaryAndTypingHintAnnotations() {
        val summary = JSONObject(
            """
            {
              "id": "m-call-1",
              "role": "assistant",
              "kind": "call_summary",
              "text": "Voice call · 02:18 · Ended",
              "metadata": {
                "durationSec": 138,
                "isVideo": false,
                "isFreeTalk": true,
                "coachingTips": [
                  {
                    "segments": [
                      {"text": "¿Me pones", "highlight": false},
                      {"text": "un café…", "highlight": true},
                      {"text": "?", "highlight": false}
                    ],
                    "explanation": "Natural phrasing — warmer and more idiomatic."
                  }
                ],
                "phrases": [
                  {"phrase": "la cuenta", "translation": "the check / bill"}
                ],
                "practiceBridge": [
                  {"kind": "course", "label": "Turn into Course", "seedPrompt": "Ordering food and asking for the check in Spain"},
                  {"kind": "roleplay", "label": "Start Café Roleplay", "seedPrompt": "Order breakfast at a café in Madrid"}
                ]
              }
            }
            """.trimIndent(),
        ).toMessage()

        assertTrue(summary.callIsFreeTalk)
        assertEquals(1, summary.callCoachingTips.size)
        assertEquals("un café…", summary.callCoachingTips[0].segments[1].text)
        assertTrue(summary.callCoachingTips[0].segments[1].highlight)
        assertEquals("Natural phrasing — warmer and more idiomatic.", summary.callCoachingTips[0].explanation)
        assertEquals(1, summary.callPhrases.size)
        assertEquals(2, summary.practiceBridge.size)
        assertEquals("course", summary.practiceBridge[0].kind)
        assertEquals("Start Café Roleplay", summary.practiceBridge[1].label)

        val discoverCourse = JSONObject(
            """
            {
              "id": "topic-comm-1",
              "title": "Café y tapas en Madrid",
              "translation": "Ordering coffee & tapas naturally",
              "alreadySaved": true,
              "savedCourseId": "saved-1",
              "lessons": [
                {"position": 1, "title": "Pedir un café con leche", "translation": "Order a latte", "objective": "Order coffee", "estimatedMinutes": 4}
              ]
            }
            """.trimIndent(),
        ).toDiscoverCourse()
        assertTrue(discoverCourse.alreadySaved)
        assertEquals(4, discoverCourse.lessons[0].estimatedMinutes)

        val hintResult = JSONObject(
            """
            {
              "hint": "“Quiero” needs an i · “café caliente”",
              "annotations": [
                {"start": 0, "end": 5, "original": "Quero", "suggestion": "Quiero", "kind": "spelling", "explanation": "needs an i"},
                {"start": 10, "end": 23, "original": "caliente café", "suggestion": "café caliente", "kind": "order", "explanation": "adjective goes after noun"}
              ]
            }
            """.trimIndent(),
        ).toTypingHintResult()

        assertEquals(2, hintResult.annotations.size)
        assertEquals("Quiero", hintResult.annotations[0].suggestion)
        assertEquals("order", hintResult.annotations[1].kind)
    }
}
