package com.zuno.ai.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoursesModelsTest {

    @Test
    fun parseLessonStage_readsActiveRecallBlanksAndRoleplayGoals() {
        val recallJson = JSONObject(
            """
            {
              "type": "lesson_stage",
              "stage": "active_recall",
              "pill": {
                "icon": "rotate-ccw",
                "role": "Recall",
                "goal": "Speak from memory",
                "contextNote": "Target hidden"
              },
              "card": null,
              "recallPrompt": {
                "eyebrow": "Say in Spanish",
                "cue": "The doors open. Ask the driver which bus goes downtown.",
                "blankLengths": [5, 4, 6]
              },
              "rescueChips": ["first_word", "reveal", "slow"]
            }
            """.trimIndent(),
        )
        val recallStage = recallJson.toLessonStageUi()
        assertEquals(LessonStageKind.ActiveRecall, recallStage.stage)
        assertEquals("Target hidden", recallStage.pill.contextNote)
        assertEquals(listOf(5, 4, 6), recallStage.recallPrompt?.blankLengths)

        val roleplayJson = JSONObject(
            """
            {
              "type": "lesson_stage",
              "stage": "roleplay",
              "pill": {
                "icon": "users",
                "role": "Bus driver",
                "goal": "Goal 2 of 2 · Ask stops"
              },
              "card": null,
              "recallPrompt": null,
              "roleplayGoals": [
                {
                  "id": "goal_1",
                  "index": 1,
                  "label": "Ask route",
                  "description": "Ask if this bus goes downtown",
                  "samplePhrase": "¿Disculpe, este autobús va al centro?",
                  "completed": true,
                  "current": false
                },
                {
                  "id": "goal_2",
                  "index": 2,
                  "label": "Ask stops",
                  "description": "Ask how many stops to downtown",
                  "samplePhrase": "¿Cuántas paradas son hasta el centro?",
                  "completed": false,
                  "current": true
                }
              ],
              "rescueChips": ["hint", "translate", "slow"]
            }
            """.trimIndent(),
        )
        val rpStage = roleplayJson.toLessonStageUi()
        assertEquals(LessonStageKind.Roleplay, rpStage.stage)
        assertEquals(2, rpStage.roleplayGoals.size)
        assertTrue(rpStage.roleplayGoals[0].completed)
        assertFalse(rpStage.roleplayGoals[0].current)
        assertFalse(rpStage.roleplayGoals[1].completed)
        assertTrue(rpStage.roleplayGoals[1].current)
        assertEquals("¿Cuántas paradas son hasta el centro?", rpStage.roleplayGoals[1].samplePhrase)
    }

    @Test
    fun parseLessonTurn_handlesOptionalTranslationAndActions() {
        val turnJson = JSONObject(
            """
            {
              "id": "agent-1",
              "speaker": "agent",
              "senderLabel": "Sofía · Speaking",
              "text": "Disculpe, ¿este autobús va al centro?",
              "translation": "Excuse me, does this bus go downtown?",
              "actions": ["listen_normal", "listen_slow"]
            }
            """.trimIndent(),
        )
        val turn = turnJson.toLessonTurnUi()
        assertFalse(turn.isUser)
        assertEquals("Sofía · Speaking", turn.senderLabel)
        assertEquals("Excuse me, does this bus go downtown?", turn.translation)
        assertEquals(listOf("listen_normal", "listen_slow"), turn.actions)

        val userTurn = JSONObject(
            """
            {
              "id": "user-1",
              "speaker": "user",
              "senderLabel": "You · 88% match",
              "text": "“Disculpe, ¿este autobús va al centro?”"
            }
            """.trimIndent(),
        ).toLessonTurnUi()
        assertTrue(userTurn.isUser)
        assertNull(userTurn.translation)
        assertEquals("You · 88% match", userTurn.senderLabel)
    }

    @Test
    fun parseHybridStages_dictationClozeWordOrderAndWritingEval() {
        val dictStage = JSONObject(
            """
            {
              "type": "lesson_stage",
              "seq": 4,
              "stage": "dictation",
              "stageNumber": 1,
              "totalStages": 4,
              "stageLabel": "Stage 1 · Learn & Listen",
              "progressPct": 25,
              "inputMode": "write_required",
              "pill": { "icon": "keyboard", "role": "Listen & Write", "goal": "Dictation", "contextNote": "Exact spelling" },
              "card": { "kind": "dictation_card", "prompt": "Listen carefully.", "placeholder": "Type what Sofía said…", "audioDurationSec": 4.2 },
              "composer": { "visible": true, "autoFocus": true, "placeholder": "Type what Sofía said…", "submitLabel": "Send" },
              "rescueChips": ["listen_normal", "listen_slow", "reveal_text"]
            }
            """.trimIndent(),
        ).toLessonStageUi()
        assertEquals(LessonStageKind.Dictation, dictStage.stage)
        assertEquals("write_required", dictStage.inputMode)
        assertTrue(dictStage.card is LessonCardUi.DictationCard)
        assertEquals(true, dictStage.composer?.visible)

        val clozeStage = JSONObject(
            """
            {
              "stage": "building_blocks",
              "pill": { "icon": "sparkles", "role": "Build", "goal": "Fill the gap" },
              "card": {
                "kind": "cloze_card",
                "prompt": "Complete the question.",
                "template": "Disculpe, ¿este autobús ______ la estación?",
                "translation": "Excuse me, does this bus pass by the station?",
                "options": ["pasa por", "va en", "llega con"]
              }
            }
            """.trimIndent(),
        ).toLessonStageUi()
        val clozeCard = clozeStage.card as LessonCardUi.ClozeCard
        assertEquals(3, clozeCard.options.size)
        assertEquals("pasa por", clozeCard.options[0])

        val evalUi = JSONObject(
            """
            {
              "score": 92,
              "passed": true,
              "diacriticOnly": true,
              "polishedText": "Disculpe, ¿este autobús va al centro?",
              "feedbackText": "Great ear!",
              "showKeyboardTip": true,
              "diffs": [{"text": "autobús", "status": "diacritic"}]
            }
            """.trimIndent(),
        ).toWritingEvalUi()
        assertTrue(evalUi.passed)
        assertTrue(evalUi.diacriticOnly)
        assertTrue(evalUi.showKeyboardTip)
        assertEquals("diacritic", evalUi.diffs[0].status)
    }

    @Test
    fun parseLessonEvaluation_andPausedTopicCheckpoint() {
        val ev = JSONObject(
            """
            {
              "id": "ev1",
              "sessionId": "s1",
              "lessonId": "l3",
              "durationSec": 260,
              "pronunciationScore": 91,
              "speakingScore": 91,
              "writingScore": 88,
              "spokenTurnsCount": 5,
              "writtenTurnsCount": 4,
              "partial": true,
              "goalsCompleted": 3,
              "goalsTotal": 5,
              "fluencyLabel": "Natural",
              "coachNotes": [{"category": "Writing · Spelling", "correction": "autobus -> autobús", "ttsSampleText": "autobús", "kind": "writing"}],
              "phraseResults": [{"phrase": "¿Este autobús va al centro?", "status": "mastered", "modality": "both"}]
            }
            """.trimIndent(),
        ).toLessonEvaluation("l3")
        assertEquals(91, ev.speakingScore)
        assertEquals(88, ev.writingScore)
        assertTrue(ev.partial)
        assertEquals("both", ev.phraseResults[0].modality)

        val detail = JSONObject(
            """
            {
              "id": "t1",
              "title": "Encuentra la parada",
              "translation": "Find the bus stop",
              "totalLessons": 2,
              "completedLessons": 0,
              "status": "in_progress",
              "modeSummary": "Speaking & Writing",
              "lessons": [
                {
                  "id": "l1",
                  "position": 1,
                  "title": "Elige el autobús",
                  "translation": "Pick the bus",
                  "objective": "Ask route",
                  "status": "paused",
                  "checkpoint": {
                    "stage": "active_recall",
                    "stageNumber": 3,
                    "totalStages": 4,
                    "stageLabel": "Stage 3 · Active Recall",
                    "progressPct": 50,
                    "elapsedSec": 140,
                    "quietMode": false
                  }
                }
              ]
            }
            """.trimIndent(),
        ).toCourseDetail()
        assertEquals("Speaking & Writing", detail.modeSummary)
        assertEquals(LessonState.Paused, detail.lessons[0].state)
        assertEquals(3, detail.lessons[0].checkpoint?.stageNumber)
        assertEquals("l1", detail.nextLesson?.id)
    }
}
