package com.zuno.ai

import android.graphics.Bitmap
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zuno.ai.data.CoachNote
import com.zuno.ai.data.DiscoverCourseLesson
import com.zuno.ai.data.DiscoverCourse
import com.zuno.ai.data.LessonCardUi
import com.zuno.ai.data.LessonEvaluation
import com.zuno.ai.data.LessonPillUi
import com.zuno.ai.data.LessonStageKind
import com.zuno.ai.data.LessonStageUi
import com.zuno.ai.data.LessonState
import com.zuno.ai.data.LessonTurnUi
import com.zuno.ai.data.PhraseResult
import com.zuno.ai.data.PronunciationEvalUi
import com.zuno.ai.data.RecallPromptUi
import com.zuno.ai.data.RoleplayGoalUi
import com.zuno.ai.data.CourseDetail
import com.zuno.ai.data.CourseLesson
import com.zuno.ai.data.CourseStatus
import com.zuno.ai.data.CourseSummary
import com.zuno.ai.ui.screens.CommunityCoursePreviewScreen
import com.zuno.ai.ui.screens.LessonEvaluationScreen
import com.zuno.ai.ui.screens.CourseScreen
import com.zuno.ai.ui.screens.VoiceCallStatus
import com.zuno.ai.ui.screens.VoiceModeScreen
import com.zuno.ai.ui.theme.ZunoTheme
import com.zuno.ai.viewmodel.Loadable
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

@RunWith(AndroidJUnit4::class)
class CourseVoiceLessonUiTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    private fun screenshotDir(): File =
        File(instrumentation.targetContext.filesDir, "topics_lesson_verify")

    private fun saveScreenshot(name: String) {
        Thread.sleep(400)
        val dir = screenshotDir().apply { mkdirs() }
        val file = File(dir, "$name.png")
        val bmp = instrumentation.uiAutomation.takeScreenshot()
            ?: throw AssertionError("Failed to capture $name")
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
        bmp.recycle()
    }

    private fun collectTexts(node: AccessibilityNodeInfo?, out: MutableList<String>) {
        if (node == null) return
        node.text?.toString()?.takeIf { it.isNotBlank() }?.let(out::add)
        node.contentDescription?.toString()?.takeIf { it.isNotBlank() }?.let(out::add)
        for (i in 0 until node.childCount) collectTexts(node.getChild(i), out)
    }

    private fun findNodeByText(node: AccessibilityNodeInfo?, expected: String): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.text?.toString() == expected || node.contentDescription?.toString() == expected) return node
        for (i in 0 until node.childCount) {
            findNodeByText(node.getChild(i), expected)?.let { return it }
        }
        return null
    }

    private fun clickNodeByText(expected: String) {
        var node = findNodeByText(instrumentation.uiAutomation.rootInActiveWindow, expected)
            ?: throw AssertionError("Could not find node '$expected' to click")
        while (!node.isClickable && node.parent != null) {
            node = node.parent
        }
        node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    private fun waitForText(expected: String, substring: Boolean = false, timeoutMs: Long = 10_000L) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val texts = mutableListOf<String>()
            collectTexts(instrumentation.uiAutomation.rootInActiveWindow, texts)
            val matched = if (substring) texts.any { it.contains(expected) } else texts.any { it == expected }
            if (matched) return
            Thread.sleep(100)
        }
        val texts = mutableListOf<String>()
        collectTexts(instrumentation.uiAutomation.rootInActiveWindow, texts)
        throw AssertionError("Timed out waiting for '$expected'. Visible: $texts")
    }

    private data class LessonTestSnapshot(
        val status: VoiceCallStatus,
        val elapsedMs: Long,
        val tutorLine: String,
        val stage: LessonStageUi,
        val turns: List<LessonTurnUi>,
        val eval: PronunciationEvalUi?,
    )

    @Test
    fun verifyTopicVoiceLessonStagesAndEvaluation() {
        var step by mutableStateOf("03a_teach")
        var pausedFromAppSwitch by mutableStateOf(false)
        var silentEndCount by mutableStateOf(0)
        var savedPhrases by mutableStateOf(setOf("¿Este autobús va al centro?"))

        val teachCard = LessonCardUi.TeachCard(
            setupPrompt = "Polite way to ask if this bus goes downtown",
            phrase = "Disculpe, ¿este autobús va al centro?",
            translation = "Excuse me, does this bus go downtown?",
            focusWord = "autobús",
            syllables = "au · to · BÚS",
            cue = "Stress “-BÚS”",
            chunks = listOf("va al centro", "este autobús"),
            goalLabel = "Ask route",
        )

        val evaluation = LessonEvaluation(
            lessonId = "les-3",
            courseId = "t-bus",
            lessonPosition = 3,
            totalLessons = 5,
            lessonTitle = "Elige el autobús adecuado",
            durationSec = 300,
            pronunciationScore = 91,
            goalsCompleted = 5,
            goalsTotal = 5,
            fluencyLabel = "Natural",
            coachNotes = listOf(
                CoachNote(
                    category = "Roleplay recast · Natural phrasing",
                    correction = "“Voy en el cinco” → “Tomo la línea cinco”",
                    ttsSampleText = "Tomo la línea cinco",
                    kind = "grammar",
                ),
                CoachNote(
                    category = "Pronunciation · Stress",
                    correction = "au·to·BÚS — stress the final syllable",
                    ttsSampleText = "autobús",
                    kind = "pronunciation",
                ),
            ),
            phraseResults = listOf(
                PhraseResult("¿Este autobús va al centro?", "mastered"),
                PhraseResult("¿Cuántas paradas son?", "mastered"),
                PhraseResult("¿Pasa por la estación?", "practice"),
            ),
            nextLessonId = "les-4",
        )

        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
                    navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
                )
                activity.window.setBackgroundDrawableResource(R.color.background)
                activity.setContent {
                    ZunoTheme {
                        if (step == "04_evaluation") {
                            LessonEvaluationScreen(
                                evaluation = evaluation,
                                lessonTitleFallback = evaluation.lessonTitle,
                                lessonPositionFallback = 3,
                                totalLessonsFallback = 5,
                                busy = false,
                                savedPhrases = savedPhrases,
                                onToggleSavePhrase = { phrase ->
                                    savedPhrases = if (phrase in savedPhrases) savedPhrases - phrase else savedPhrases + phrase
                                },
                                onSaveAllPhrases = { phrases ->
                                    savedPhrases = savedPhrases + phrases
                                },
                                onPlaySample = {},
                                onNextLesson = {},
                                onPracticeAgain = {},
                                onBackToCourse = {},
                                onRetryLoad = {},
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            val (status, elapsedMs, tutorLine, stageObj, turnsList, evalObj) = when (step) {
                                "03a_teach" -> LessonTestSnapshot(
                                    status = VoiceCallStatus.Speaking,
                                    elapsedMs = 18_000L,
                                    tutorLine = teachCard.phrase,
                                    stage = LessonStageUi(
                                        stage = LessonStageKind.TeachModel,
                                        stageNumber = 1,
                                        totalStages = 4,
                                        pill = LessonPillUi("book-open", "Learn", "Phrase 1 of 3", "Stress: -BÚS"),
                                        card = teachCard,
                                        recallPrompt = null,
                                        rescueChips = emptyList(),
                                    ),
                                    turns = listOf(
                                        LessonTurnUi("t1", isUser = false, senderLabel = "ZunoAI · Speaking", text = teachCard.phrase, translation = teachCard.translation, actions = listOf("listen_normal", "listen_slow")),
                                    ),
                                    eval = null,
                                )
                                "03b_shadow" -> LessonTestSnapshot(
                                    status = VoiceCallStatus.Listening,
                                    elapsedMs = 34_000L,
                                    tutorLine = teachCard.phrase,
                                    stage = LessonStageUi(
                                        stage = LessonStageKind.ShadowDrill,
                                        stageNumber = 1,
                                        totalStages = 4,
                                        pill = LessonPillUi("waveform", "Shadow", "Pronunciation drill", "Say aloud or tap chunk"),
                                        card = teachCard,
                                        recallPrompt = null,
                                        rescueChips = emptyList(),
                                    ),
                                    turns = listOf(
                                        LessonTurnUi("t1", isUser = false, senderLabel = "ZunoAI", text = "Your turn — say it aloud or tap a chunk to hear it slowly.", actions = emptyList()),
                                        LessonTurnUi("u1", isUser = true, senderLabel = "You · 88% match", text = "“Disculpe, ¿este autobús va al centro?”"),
                                    ),
                                    eval = PronunciationEvalUi(88, false, "autobús", "Stress “-BÚS”", true),
                                )
                                "03c_build" -> LessonTestSnapshot(
                                    status = VoiceCallStatus.Listening,
                                    elapsedMs = 85_000L,
                                    tutorLine = "Now ask if this bus goes to the train station.",
                                    stage = LessonStageUi(
                                        stage = LessonStageKind.BuildingBlocks,
                                        stageNumber = 2,
                                        totalStages = 4,
                                        pill = LessonPillUi("sparkles", "Build", "Pattern swap", "Say aloud"),
                                        card = LessonCardUi.ScaffoldCard("Now ask if this bus goes to the train station.", "la estación", "train station", "¿Este autobús va a ______?"),
                                        recallPrompt = null,
                                        rescueChips = listOf("hint", "reveal", "slow"),
                                    ),
                                    turns = listOf(
                                        LessonTurnUi("t2", isUser = false, senderLabel = "ZunoAI", text = "Nice! Now swap the destination: ask if this bus goes to the train station.", actions = listOf("hint", "reveal")),
                                        LessonTurnUi("u2", isUser = true, senderLabel = "You · Spoken", text = "“¿Este autobús va a la estación?”"),
                                    ),
                                    eval = null,
                                )
                                "uc03_cloze" -> LessonTestSnapshot(
                                    status = VoiceCallStatus.Listening,
                                    elapsedMs = 120_000L,
                                    tutorLine = "Tap the missing phrase — or say the full question aloud:",
                                    stage = LessonStageUi(
                                        stage = LessonStageKind.BuildingBlocks,
                                        stageNumber = 2,
                                        totalStages = 4,
                                        pill = LessonPillUi("sparkles", "Build", "Fill the gap", "Preposition"),
                                        card = LessonCardUi.ClozeCard(
                                            prompt = "Tap the missing phrase — or say the full question aloud:",
                                            template = "“Disculpe, ¿este autobús ______ la estación?”",
                                            translation = "Excuse me, does this bus pass by the station?",
                                            options = listOf("pasa por", "va en", "llega con"),
                                        ),
                                        recallPrompt = null,
                                        rescueChips = listOf("hint", "reveal"),
                                    ),
                                    turns = listOf(
                                        LessonTurnUi("t_cloze", isUser = false, senderLabel = "ZunoAI", text = "Tap the missing phrase — or say the full question aloud:", actions = emptyList()),
                                    ),
                                    eval = null,
                                )
                                "uc04_scramble" -> LessonTestSnapshot(
                                    status = VoiceCallStatus.Muted,
                                    elapsedMs = 135_000L,
                                    tutorLine = "Build the question in natural order — tap the tiles in order:",
                                    stage = LessonStageUi(
                                        stage = LessonStageKind.BuildingBlocks,
                                        stageNumber = 2,
                                        totalStages = 4,
                                        inputMode = "write_required",
                                        pill = LessonPillUi("sparkles", "Syntax", "Word order", "Tap tiles in order"),
                                        card = LessonCardUi.WordOrderCard(
                                            prompt = "Build the question in natural order — tap the tiles in order:",
                                            template = "¿Este autobús ______ ______?",
                                            tiles = listOf("va", "al centro", "pasa", "por"),
                                        ),
                                        recallPrompt = null,
                                        rescueChips = listOf("hint", "reveal"),
                                    ),
                                    turns = listOf(
                                        LessonTurnUi("t_scram", isUser = false, senderLabel = "ZunoAI", text = "Build the question in natural order — tap the tiles in order:", actions = emptyList()),
                                    ),
                                    eval = null,
                                )
                                "03d_recall" -> LessonTestSnapshot(
                                    status = VoiceCallStatus.Listening,
                                    elapsedMs = 150_000L,
                                    tutorLine = "The doors open. Ask the driver which bus goes downtown.",
                                    stage = LessonStageUi(
                                        stage = LessonStageKind.ActiveRecall,
                                        stageNumber = 3,
                                        totalStages = 4,
                                        pill = LessonPillUi("rotate-ccw", "Recall", "From memory", "Target hidden"),
                                        card = null,
                                        recallPrompt = RecallPromptUi("Say in Spanish", "The doors open. Ask the driver which bus goes downtown.", listOf(5, 4, 6)),
                                        rescueChips = listOf("first_word", "reveal", "slow"),
                                    ),
                                    turns = listOf(
                                        LessonTurnUi("t3", isUser = false, senderLabel = "ZunoAI", text = "The doors open. Ask the driver which bus goes downtown.", actions = listOf("first_word", "reveal")),
                                    ),
                                    eval = null,
                                )
                                "03e_roleplay_tutor" -> LessonTestSnapshot(
                                    status = VoiceCallStatus.Speaking,
                                    elapsedMs = 220_000L,
                                    tutorLine = "“No, este va hacia el norte. Toma la línea cinco enfrente.”",
                                    stage = LessonStageUi(
                                        stage = LessonStageKind.Roleplay,
                                        stageNumber = 4,
                                        totalStages = 4,
                                        pill = LessonPillUi("users", "Bus driver", "Goal 1 of 2 · Ask route", "Speak in character"),
                                        card = null,
                                        recallPrompt = null,
                                        rescueChips = listOf("hint", "translate", "slow"),
                                        roleplayGoals = listOf(
                                            RoleplayGoalUi("goal_1", 1, "Ask route", "Ask if this bus goes downtown", "¿Disculpe, este autobús va al centro?", completed = false, current = true),
                                            RoleplayGoalUi("goal_2", 2, "Ask stops", "Ask how many stops to downtown", "¿Cuántas paradas son hasta el centro?", completed = false, current = false),
                                        ),
                                    ),
                                    turns = listOf(
                                        LessonTurnUi("rp1", isUser = false, senderLabel = "Bus driver · ZunoAI · Speaking", text = "“No, este va hacia el norte. Toma la línea cinco enfrente.”", actions = listOf("translate", "listen_slow")),
                                    ),
                                    eval = null,
                                )
                                else -> LessonTestSnapshot(
                                    status = VoiceCallStatus.Listening,
                                    elapsedMs = 252_000L,
                                    tutorLine = "“No, este va hacia el norte. Toma la línea cinco enfrente.”",
                                    stage = LessonStageUi(
                                        stage = LessonStageKind.Roleplay,
                                        stageNumber = 4,
                                        totalStages = 4,
                                        pill = LessonPillUi("users", "Bus driver", "Goal 2 of 2 · Ask stops", "Speak in character"),
                                        card = null,
                                        recallPrompt = null,
                                        rescueChips = listOf("hint", "translate", "slow"),
                                        roleplayGoals = listOf(
                                            RoleplayGoalUi("goal_1", 1, "Route", "Ask if this bus goes downtown", "¿Disculpe, este autobús va al centro?", completed = true, current = false),
                                            RoleplayGoalUi("goal_2", 2, "Ask stops", "Ask how many stops to downtown", "¿Cuántas paradas son hasta el centro?", completed = false, current = true),
                                        ),
                                    ),
                                    turns = listOf(
                                        LessonTurnUi("rp1", isUser = false, senderLabel = "Bus driver · ZunoAI", text = "“No, este va hacia el norte. Toma la línea cinco enfrente.”", actions = listOf("translate", "hint")),
                                        LessonTurnUi("rp2", isUser = true, senderLabel = "You · Speaking (Goal 2 of 2)", text = "“Gracias, ¿cuántas paradas son?”"),
                                    ),
                                    eval = null,
                                )
                            }
                            VoiceModeScreen(
                                status = status,
                                level = { 0.35f },
                                startedAtMillis = System.currentTimeMillis() - elapsedMs,
                                tutorLine = tutorLine,
                                isMuted = status == VoiceCallStatus.Muted,
                                menu = emptyList(),
                                isLessonMode = true,
                                lessonPosition = 3,
                                lessonTitle = "Taking the bus",
                                lessonTutorName = "ZunoAI",
                                lessonStage = stageObj,
                                lessonTurns = turnsList,
                                pronunciationEval = evalObj,
                                initialLessonPaused = pausedFromAppSwitch,
                                onEnd = { silentEndCount++ },
                                onInterrupt = {},
                                onToggleMute = {},
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }

            val ctx = instrumentation.targetContext
            val hintLabel = ctx.getString(R.string.lesson_bubble_hint)
            val checkLabel = ctx.getString(R.string.lesson_comp_check)
            val undoLabel = ctx.getString(R.string.lesson_comp_undo)
            val doneLabel = ctx.getString(R.string.lesson_eval_stage_done)
            val practicedLabel = ctx.getString(R.string.lesson_eval_practiced_phrases)

            waitForText("Learn · Phrase 1 of 3")
            waitForText("Disculpe, ¿este autobús va al centro?")
            val root0 = instrumentation.uiAutomation.rootInActiveWindow
            val hint0 = findNodeByText(root0, hintLabel)
            assertNotNull("Expected 3-action bottom bar Hint button", hint0)
            assertFalse("Hint must be disabled on TeachModel", hint0!!.isEnabled)
            assertNull("Camera button must be omitted from Course Session", findNodeByText(root0, "Toggle camera"))
            assertNull("Speaker button must be omitted from Course Session", findNodeByText(root0, "Toggle speaker"))
            assertNull("Manual Keyboard toggle must be omitted from Course Session", findNodeByText(root0, "Show keyboard"))
            saveScreenshot("03a_teach")

            step = "03b_shadow"
            waitForText("Shadow · Pronunciation drill")
            waitForText("va al centro")
            val hintB = findNodeByText(instrumentation.uiAutomation.rootInActiveWindow, hintLabel)
            assertNotNull(hintB)
            assertFalse("Hint must be disabled on ShadowDrill", hintB!!.isEnabled)
            saveScreenshot("03b_shadow")

            step = "03c_build"
            waitForText("Build · Pattern swap")
            waitForText("la estación", substring = true)
            val rootC = instrumentation.uiAutomation.rootInActiveWindow
            val textsC = mutableListOf<String>()
            collectTexts(rootC, textsC)
            assertTrue("Should have only 1 Hint control (bottom bar), got: ${textsC.filter { it == hintLabel }}", textsC.count { it == hintLabel } == 1)
            val hintC = findNodeByText(rootC, hintLabel)
            assertNotNull(hintC)
            assertTrue("Hint must be enabled on BuildingBlocks", hintC!!.isEnabled)
            saveScreenshot("03c_build")

            step = "uc03_cloze"
            waitForText("Build · Fill the gap")
            waitForText("pasa por")
            saveScreenshot("uc03_cloze_1")
            clickNodeByText("pasa por")
            waitForText(checkLabel)
            saveScreenshot("uc03_cloze_2")

            step = "uc04_scramble"
            waitForText("Syntax · Word order")
            waitForText("al centro")
            saveScreenshot("uc04_scramble_1")
            clickNodeByText("va")
            Thread.sleep(200)
            clickNodeByText("al centro")
            waitForText(checkLabel)
            waitForText(undoLabel)
            saveScreenshot("uc04_scramble_2")

            step = "03d_recall"
            waitForText("Recall · From memory")
            waitForText("Target hidden")
            val rootD = instrumentation.uiAutomation.rootInActiveWindow
            val textsD = mutableListOf<String>()
            collectTexts(rootD, textsD)
            assertTrue("Should not duplicate First word chip when bottom Hint is present", textsD.none { it == "First word" })
            val hintD = findNodeByText(rootD, hintLabel)
            assertNotNull(hintD)
            assertTrue("Hint must be enabled on ActiveRecall", hintD!!.isEnabled)
            saveScreenshot("03d_recall")

            // End button silently finishes the session without showing the pause modal
            val beforeEnd = silentEndCount
            clickNodeByText(ctx.getString(R.string.voice_end_call))
            Thread.sleep(200)
            assertTrue("End button must silently finish session", silentEndCount == beforeEnd + 1)
            assertNull(
                "Pause modal must not appear on End tap",
                findNodeByText(instrumentation.uiAutomation.rootInActiveWindow, ctx.getString(R.string.lesson_comp_paused_title)),
            )

            // UC-13 · 2 · Switching away from app triggers Lesson paused modal -> Continue
            pausedFromAppSwitch = true
            waitForText(ctx.getString(R.string.lesson_comp_paused_title))
            waitForText(ctx.getString(R.string.lesson_comp_continue))
            waitForText(ctx.getString(R.string.lesson_comp_exit_lesson))
            saveScreenshot("uc13_pause_modal")
            clickNodeByText(ctx.getString(R.string.lesson_comp_continue))
            pausedFromAppSwitch = false
            Thread.sleep(250)
            waitForText("Recall · From memory")

            step = "03e_roleplay_tutor"
            waitForText("1. Ask route")
            val hintE = findNodeByText(instrumentation.uiAutomation.rootInActiveWindow, hintLabel)
            assertNotNull(hintE)
            assertTrue("Hint must be enabled on Roleplay", hintE!!.isEnabled)
            saveScreenshot("03e_roleplay_tutor")

            step = "03f_roleplay_user"
            waitForText("✓ 1. Route")
            waitForText("2. Ask stops")
            saveScreenshot("03f_roleplay_user")

            step = "04_evaluation"
            waitForText("Elige el autobús adecuado")
            waitForText(doneLabel)
            waitForText("4/4")
            waitForText(practicedLabel)
            saveScreenshot("04_evaluation")
        }
    }

    @Test
    fun verifyCourseDetailAndPreviewScreens() {
        var screen by mutableStateOf("02_topic_detail")
        val lessons = listOf(
            CourseLesson("l1", 1, "Vocabulario básico", "Basic vocabulary", "Learn core words", LessonState.Done, null),
            CourseLesson("l2", 2, "Pedir ayuda a locales", "Ask locals for help", "Ask politely", LessonState.Done, null),
            CourseLesson("l3", 3, "Elige el autobús adecuado", "Pick the right bus", "Confirm route", LessonState.Current, null),
            CourseLesson("l4", 4, "Nombra tu destino exacto", "Name your destination", "State stop", LessonState.Upcoming, null),
            CourseLesson("l5", 5, "Saber dónde bajarse", "Know where to get off", "Ask stops", LessonState.Upcoming, null),
        )
        val detail = CourseDetail(
            summary = CourseSummary(
                id = "t1",
                title = "Encuentra la parada de autobús",
                translation = "Find the bus stop",
                completedLessons = 2,
                totalLessons = 5,
                progress = 40,
                status = CourseStatus.InProgress,
                estimatedMinutesLeft = 15,
            ),
            lessons = lessons,
            modeSummary = "Speaking & Writing",
        )
        val preview = DiscoverCourse(
            id = "d1",
            title = "Café y tapas en Madrid",
            translation = "Ordering coffee & tapas naturally",
            language = "es",
            category = "food",
            level = "B1",
            sourceKind = "community",
            authorHandle = "@carlos.v",
            learnersCount = 142,
            totalLessons = 5,
            shareUrl = "https://heyzuno.app/c/cafe-madrid",
            alreadySaved = false,
            lessons = listOf(
                DiscoverCourseLesson(1, "Pedir un café con leche", "Order coffee", "Order coffee"),
                DiscoverCourseLesson(2, "Elegir leche y tamaño", "Milk and size", "Milk and size"),
                DiscoverCourseLesson(3, "Pedir tapas para compartir", "Order tapas", "Order tapas"),
                DiscoverCourseLesson(4, "Preguntar por ingredientes", "Ask ingredients", "Ask ingredients"),
                DiscoverCourseLesson(5, "Pedir la cuenta al camarero", "Ask for bill", "Ask for bill"),
            ),
        )

        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
                    navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
                )
                activity.window.setBackgroundDrawableResource(R.color.background)
                activity.setContent {
                    ZunoTheme {
                        if (screen == "02_topic_detail") {
                            CourseScreen(
                                course = detail,
                                busy = false,
                                menu = emptyList(),
                                onBack = {},
                                onRetry = {},
                                onStartLesson = {},
                                onOpenEvaluation = {},
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            CommunityCoursePreviewScreen(
                                preview = Loadable(items = preview),
                                busy = false,
                                onBack = {},
                                onRetry = {},
                                onAddOrOpen = {},
                                onShare = {},
                                onReport = {},
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }

            waitForText("Encuentra la parada de autobús")
            waitForText("Continue Lesson 3")
            saveScreenshot("02_topic_detail")

            screen = "09_topic_preview"
            waitForText("Café y tapas en Madrid")
            waitForText("Add to Courses")
            saveScreenshot("09_topic_preview")
        }
    }
}
