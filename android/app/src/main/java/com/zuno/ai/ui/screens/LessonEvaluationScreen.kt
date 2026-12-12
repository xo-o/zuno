package com.zuno.ai.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.zuno.ai.R
import com.zuno.ai.data.CoachNote
import com.zuno.ai.data.LessonEvaluation
import com.zuno.ai.data.PhraseResult
import com.zuno.ai.data.normalizeVocabPhraseKey
import com.zuno.ai.ui.components.LessonSentenceStyle
import com.zuno.ai.ui.components.ZunoButton
import com.zuno.ai.ui.components.ZunoButtonSize
import com.zuno.ai.ui.components.ZunoButtonVariant
import com.zuno.ai.ui.components.ZunoTopicSessionTopBar
import com.zuno.ai.ui.components.ZunoIcon
import com.zuno.ai.ui.components.ZunoIconButton
import com.zuno.ai.ui.components.ZunoIconButtonSize
import com.zuno.ai.ui.components.ZunoIconButtonStyle
import com.zuno.ai.ui.components.ZunoListGroup
import com.zuno.ai.ui.components.ZunoLoadState
import com.zuno.ai.ui.components.ZunoMenuAction
import com.zuno.ai.ui.components.ZunoOverflowMenu
import com.zuno.ai.ui.components.ZunoSectionHeader
import com.zuno.ai.ui.theme.ZunoColors
import com.zuno.ai.ui.theme.ZunoGlassHairline
import com.zuno.ai.ui.theme.ZunoRadius
import com.zuno.ai.ui.theme.ZunoSpace
import com.zuno.ai.ui.theme.ZunoType
import com.zuno.ai.ui.theme.zunoCanvasBackground
import com.zuno.ai.ui.theme.zunoGlassSubtle
import com.zuno.ai.ui.theme.zunoLayout
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 04 · Lesson complete — Evaluation (Figma `2421:8995`).
 * Displays speaking metrics, tappable Coach Note cards (recasts & stress cues),
 * Practiced Phrases (`Mastered` vs. `Practice`) with Cartesia audio playback, and Next/Back CTAs.
 */
@Composable
fun LessonEvaluationScreen(
    evaluation: LessonEvaluation?,
    lessonTitleFallback: String,
    lessonPositionFallback: Int,
    totalLessonsFallback: Int,
    busy: Boolean,
    savedPhrases: Set<String> = emptySet(),
    onToggleSavePhrase: (String) -> Unit = {},
    onSaveAllPhrases: (List<String>) -> Unit = {},
    onPlaySample: (String) -> Unit,
    onNextLesson: (String) -> Unit,
    onPracticeAgain: () -> Unit,
    onBackToCourse: () -> Unit,
    onRetryLoad: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBackToCourse)

    val position = evaluation?.lessonPosition?.takeIf { it > 0 } ?: lessonPositionFallback
    val total = evaluation?.totalLessons?.takeIf { it > 0 } ?: totalLessonsFallback

    Column(
        modifier = modifier
            .fillMaxSize()
            .zunoCanvasBackground()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        val topBarTitle = evaluation?.lessonTitle?.ifBlank { null } ?: lessonTitleFallback.ifBlank { stringResource(R.string.lesson_eval_title, position, total) }
        val durationSec = evaluation?.durationSec ?: 0
        val topBarElapsed = if (durationSec > 0) "%02d:%02d".format(durationSec / 60, durationSec % 60) else ""
        ZunoTopicSessionTopBar(
            title = topBarTitle,
            elapsed = topBarElapsed,
            stageName = stringResource(R.string.lesson_eval_stage_done),
            stageProgress = "4/4",
            onBack = onBackToCourse,
            trailing = {
                ZunoOverflowMenu(
                    actions = listOf(
                        ZunoMenuAction(
                            label = stringResource(R.string.lesson_eval_practice_again),
                            icon = R.drawable.zuno_ic_t_rotate_ccw,
                            onClick = onPracticeAgain,
                        ),
                    ),
                    size = ZunoIconButtonSize.Large,
                )
            },
        )

        if (evaluation == null) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                ZunoLoadState(error = null, onRetry = onRetryLoad)
            }
            return@Column
        }

        val minutes = max(1, (evaluation.durationSec / 60.0).roundToInt())
        val title = evaluation.lessonTitle.ifBlank { lessonTitleFallback }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = zunoLayout.screenPaddingH, end = zunoLayout.screenPaddingH, top = ZunoSpace.s14, bottom = ZunoSpace.s16),
            verticalArrangement = Arrangement.spacedBy(ZunoSpace.s16),
        ) {
            // Summary + 3x Eval Stat cards
            Column(verticalArrangement = Arrangement.spacedBy(ZunoSpace.s14)) {
                Column(verticalArrangement = Arrangement.spacedBy(ZunoSpace.s6)) {
                    val isQuietComplete = !evaluation.partial &&
                        evaluation.spokenTurnsCount == 0 &&
                        evaluation.writingScore != null
                    Text(
                        text = when {
                            evaluation.partial -> stringResource(R.string.lesson_eval_partial_summary, minutes)
                            isQuietComplete -> stringResource(R.string.lesson_eval_quiet_complete, minutes)
                            else -> stringResource(R.string.lesson_eval_complete_summary, minutes)
                        },
                        style = ZunoType.FootnoteStrong,
                        color = ZunoColors.TextTertiary,
                    )
                    Text(
                        text = title,
                        style = LessonSentenceStyle,
                        color = ZunoColors.TextPrimary,
                    )
                }

                val speakingDisplay = evaluation.speakingScore?.let { stringResource(R.string.home_percent, it) }
                    ?: if (evaluation.spokenTurnsCount > 0 || evaluation.writingScore == null) {
                        stringResource(R.string.home_percent, evaluation.pronunciationScore)
                    } else {
                        "—"
                    }
                val writingDisplay = evaluation.writingScore?.let { stringResource(R.string.home_percent, it) } ?: "—"

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
                ) {
                    EvalStatCard(
                        value = speakingDisplay,
                        label = stringResource(R.string.voice_status_speaking),
                        modifier = Modifier.weight(1f),
                    )
                    EvalStatCard(
                        value = writingDisplay,
                        label = stringResource(R.string.lesson_eval_stat_writing),
                        modifier = Modifier.weight(1f),
                    )
                    EvalStatCard(
                        value = stringResource(R.string.lesson_eval_goals_value, evaluation.goalsCompleted, evaluation.goalsTotal),
                        label = stringResource(R.string.settings_learn_goals),
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Coach feedback
            if (evaluation.coachNotes.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8)) {
                    ZunoSectionHeader(title = stringResource(R.string.lesson_eval_coach_feedback))
                    evaluation.coachNotes.forEach { note ->
                        CoachNoteCard(
                            note = note,
                            onClick = {
                                val sample = note.ttsSampleText.ifBlank { note.correction }
                                onPlaySample(sample)
                            },
                        )
                    }
                }
            }

            // Practiced phrases
            if (evaluation.phraseResults.isNotEmpty()) {
                val allSaved = evaluation.phraseResults.all { normalizeVocabPhraseKey(it.phrase) in savedPhrases }
                Column(verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ZunoSectionHeader(
                            title = stringResource(R.string.lesson_eval_practiced_phrases),
                            modifier = Modifier.weight(1f),
                        )
                        ZunoIconButton(
                            icon = if (allSaved) R.drawable.zuno_ic_t_check_circle else R.drawable.zuno_ic_bookmark,
                            onClick = { onSaveAllPhrases(evaluation.phraseResults.map { it.phrase }) },
                            style = ZunoIconButtonStyle.Ghost,
                            size = ZunoIconButtonSize.Small,
                            tint = if (allSaved) ZunoColors.StatusSpeaking else ZunoColors.IconPrimary,
                            contentDescription = stringResource(R.string.courses_eval_save_all),
                        )
                    }
                    ZunoListGroup {
                        evaluation.phraseResults.forEachIndexed { index, item ->
                            if (index > 0) ZunoGlassHairline()
                            val isSaved = normalizeVocabPhraseKey(item.phrase) in savedPhrases
                            PhraseRow(
                                item = item,
                                saved = isSaved,
                                onListen = { onPlaySample(item.phrase) },
                                onToggleSave = { onToggleSavePhrase(item.phrase) },
                            )
                        }
                    }
                }
            }
        }

        // Bottom Actions
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = zunoLayout.screenPaddingH, end = zunoLayout.screenPaddingH, top = ZunoSpace.s8, bottom = ZunoSpace.s12),
            verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
        ) {
            val nextId = evaluation.nextLessonId
            if (evaluation.partial) {
                ZunoButton(
                    label = stringResource(R.string.lesson_eval_resume_lesson),
                    onClick = { if (!busy) onPracticeAgain() },
                    variant = ZunoButtonVariant.Primary,
                    size = ZunoButtonSize.Large,
                    loading = busy,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else if (nextId != null) {
                ZunoButton(
                    label = stringResource(R.string.lesson_eval_next_lesson),
                    onClick = { if (!busy) onNextLesson(nextId) },
                    variant = ZunoButtonVariant.Primary,
                    size = ZunoButtonSize.Large,
                    loading = busy,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                ZunoButton(
                    label = stringResource(R.string.lesson_eval_practice_again),
                    onClick = { if (!busy) onPracticeAgain() },
                    variant = ZunoButtonVariant.Primary,
                    size = ZunoButtonSize.Large,
                    loading = busy,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            ZunoButton(
                label = stringResource(R.string.chat_menu_back_to_course),
                onClick = onBackToCourse,
                variant = ZunoButtonVariant.Ghost,
                size = ZunoButtonSize.Large,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun EvalStatCard(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(ZunoRadius.xl)
    Column(
        modifier = modifier
            .zunoGlassSubtle(shape)
            .padding(horizontal = ZunoSpace.s14, vertical = ZunoSpace.s12),
        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s4),
    ) {
        Text(
            text = value,
            style = ZunoType.Headline,
            color = ZunoColors.TextPrimary,
            maxLines = 1,
        )
        Text(
            text = label,
            style = ZunoType.FootnoteRegular,
            color = ZunoColors.TextTertiary,
            maxLines = 1,
        )
    }
}

@Composable
private fun CoachNoteCard(
    note: CoachNote,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(ZunoRadius.xl)
    val categoryIcon = when (note.kind) {
        "pronunciation", "speaking" -> R.drawable.zuno_ic_waveform
        "writing" -> R.drawable.zuno_ic_keyboard
        else -> R.drawable.zuno_ic_sparkles
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .zunoGlassSubtle(shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = ZunoSpace.s14, vertical = ZunoSpace.s12),
        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                ZunoIcon(categoryIcon, 14.dp, tint = ZunoColors.IconSecondary)
                Text(
                    text = note.category,
                    style = ZunoType.FootnoteStrong,
                    color = ZunoColors.TextTertiary,
                    maxLines = 1,
                )
            }
            ZunoIcon(R.drawable.zuno_ic_volume_secondary, 14.dp)
        }
        Text(
            text = note.correction,
            style = ZunoType.LabelMedium,
            color = ZunoColors.TextPrimary,
        )
    }
}

@Composable
private fun PhraseRow(
    item: PhraseResult,
    saved: Boolean,
    onListen: () -> Unit,
    onToggleSave: () -> Unit,
) {
    val isMastered = item.isMastered
    val saveDesc = stringResource(
        if (saved) R.string.courses_eval_saved_phrase else R.string.courses_eval_save_phrase,
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onListen)
            .padding(horizontal = ZunoSpace.s14, vertical = ZunoSpace.s14),
        horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s10),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .then(
                    if (isMastered) {
                        Modifier
                            .background(ZunoColors.SurfaceSuccessSubtle)
                            .border(1.dp, ZunoColors.BorderSuccessSubtle, CircleShape)
                    } else {
                        Modifier
                            .background(ZunoColors.SurfaceStrong)
                            .border(1.dp, ZunoColors.BorderDefault, CircleShape)
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (isMastered) {
                ZunoIcon(R.drawable.zuno_ic_t_check, 13.dp, tint = ZunoColors.IconSuccess)
            } else {
                ZunoIcon(R.drawable.zuno_ic_t_repeat, 13.dp, tint = ZunoColors.IconSecondary)
            }
        }

        Text(
            text = item.phrase,
            style = ZunoType.LabelMedium,
            color = ZunoColors.TextPrimary,
            modifier = Modifier.weight(1f),
        )

        val baseStatus = stringResource(
            if (isMastered) R.string.vocab_eval_mastered else R.string.lesson_eval_status_practice,
        )
        val statusLabel = when (item.modality) {
            "spoken" -> stringResource(R.string.lesson_eval_modality_spoken, baseStatus)
            "written" -> stringResource(R.string.lesson_eval_modality_written, baseStatus)
            "both" -> stringResource(R.string.lesson_eval_modality_both, baseStatus)
            else -> baseStatus
        }

        Text(
            text = statusLabel,
            style = ZunoType.FootnoteStrong,
            color = if (isMastered) ZunoColors.TextSuccess else ZunoColors.TextSecondary,
        )

        ZunoIcon(R.drawable.zuno_ic_volume_secondary, 16.dp)

        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onToggleSave)
                .semantics { contentDescription = saveDesc },
            contentAlignment = Alignment.Center,
        ) {
            ZunoIcon(
                icon = if (saved) R.drawable.zuno_ic_t_check_circle else R.drawable.zuno_ic_bookmark,
                size = 16.dp,
                tint = if (saved) ZunoColors.StatusSpeaking else ZunoColors.IconSecondary,
            )
        }
    }
}
