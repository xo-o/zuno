package com.zuno.ai.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.zuno.ai.R
import com.zuno.ai.data.HeatmapDay
import com.zuno.ai.data.ProgressDailyGoal
import com.zuno.ai.data.ProgressOverview
import com.zuno.ai.ui.components.ZunoButton
import com.zuno.ai.ui.components.ZunoButtonSize
import com.zuno.ai.ui.components.ZunoCefrStepper
import com.zuno.ai.ui.components.ZunoDailyGoalRow
import com.zuno.ai.ui.components.ZunoIcon
import com.zuno.ai.ui.components.ZunoLoadState
import com.zuno.ai.ui.components.ZunoSectionTopBar
import com.zuno.ai.ui.theme.ZunoColors
import com.zuno.ai.ui.theme.ZunoGlassHairline
import com.zuno.ai.ui.theme.ZunoGlassVerticalHairline
import com.zuno.ai.ui.theme.ZunoRadius
import com.zuno.ai.ui.theme.ZunoSpace
import com.zuno.ai.ui.theme.ZunoType
import com.zuno.ai.ui.theme.zunoCanvasBackground
import com.zuno.ai.ui.theme.zunoGlassSubtle
import com.zuno.ai.ui.theme.zunoLayout
import com.zuno.ai.viewmodel.Loadable
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val CefrOrder = listOf("A1", "A2", "B1", "B2", "C1", "C2")

/**
 * `13 · Progress` (`3127:14332` 13.1 · Progress).
 */
@Composable
fun ProgressScreen(
    languageName: String,
    level: String,
    streakDays: Int,
    progress: Loadable<ProgressOverview> = Loadable(),
    onRetry: () -> Unit = {},
    onBack: () -> Unit,
    onStartDrill: () -> Unit,
    onLogGoal: ((ProgressDailyGoal) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val data = progress.items
    val effectiveLevel = data?.level ?: level
    val effectiveStreak = data?.streakDays ?: streakDays
    val levelIndex = CefrOrder.indexOf(effectiveLevel).coerceAtLeast(0)
    val nextLevel = CefrOrder.getOrNull(levelIndex + 1)

    Column(
        modifier = modifier
            .fillMaxSize()
            .zunoCanvasBackground()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        ZunoSectionTopBar(
            title = stringResource(R.string.drawer_progress),
            onBack = onBack,
            showSearch = false,
            showAdd = false,
        )

        if (data == null) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                ZunoLoadState(error = progress.error, onRetry = onRetry)
            }
            return
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = zunoLayout.screenPaddingH, end = zunoLayout.screenPaddingH, top = ZunoSpace.s8, bottom = ZunoSpace.s32),
            verticalArrangement = Arrangement.spacedBy(ZunoSpace.s20),
        ) {
            // CEFR level + stepper + 3 summary metrics
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .zunoGlassSubtle(RoundedCornerShape(ZunoRadius.xxxl), fillColor = ZunoColors.SurfaceDefault)
                    .padding(ZunoSpace.s16),
                verticalArrangement = Arrangement.spacedBy(ZunoSpace.s14),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("$languageName · $effectiveLevel", style = ZunoType.BodyMediumStrong, color = ZunoColors.TextPrimary)
                    Text(
                        text = if (nextLevel != null) {
                            stringResource(R.string.progress_to_next_level, data.cefrProgressPercent, nextLevel)
                        } else {
                            stringResource(R.string.progress_top_level)
                        },
                        style = ZunoType.FootnoteStrong,
                        color = ZunoColors.TextSuccess,
                    )
                }

                ZunoCefrStepper(
                    levels = CefrOrder,
                    currentIndex = levelIndex,
                )

                ZunoGlassHairline()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ProgressMetricCell(
                        stringResource(R.string.progress_days_short, effectiveStreak),
                        stringResource(R.string.progress_metric_streak),
                        Modifier.weight(1f),
                    )
                    ZunoGlassVerticalHairline(28.dp)
                    ProgressMetricCell(
                        stringResource(R.string.progress_minutes_short, data.totalSpokenMinutes),
                        stringResource(R.string.progress_metric_spoken),
                        Modifier.weight(1f),
                    )
                    ZunoGlassVerticalHairline(28.dp)
                    ProgressMetricCell(
                        data.wordsCount.toString(),
                        stringResource(R.string.progress_metric_words),
                        Modifier.weight(1f),
                    )
                }
            }

            // Daily goals
            if (data.dailyGoals.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(ZunoSpace.s10)) {
                    ProgressSectionHeader(
                        stringResource(R.string.progress_section_daily_goals),
                        stringResource(R.string.progress_resets_in_hours, data.hoursUntilReset),
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .zunoGlassSubtle(RoundedCornerShape(ZunoRadius.xxxl), fillColor = ZunoColors.SurfaceDefault)
                            .padding(horizontal = ZunoSpace.s16, vertical = ZunoSpace.s4),
                    ) {
                        data.dailyGoals.forEachIndexed { idx, goal ->
                            if (idx > 0) ZunoGlassHairline()
                            val completed = goal.current >= goal.target
                            ZunoDailyGoalRow(
                                title = goal.title,
                                valueLabel = goal.valueLabel,
                                completed = completed,
                                completedPillLabel = "${goal.target}${goal.unit}",
                                onLogClick = onLogGoal?.let { cb -> { cb(goal) } } ?: onStartDrill,
                            )
                        }
                    }
                }
            }

            // Skill balance + Hexagonal gradient radar chart
            Column(verticalArrangement = Arrangement.spacedBy(ZunoSpace.s10)) {
                ProgressSectionHeader(
                    stringResource(R.string.progress_section_skill_balance),
                    stringResource(R.string.progress_last_30_days),
                )
                if (data.skills.hasData) {
                    val s = data.skills
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .zunoGlassSubtle(RoundedCornerShape(ZunoRadius.xxxl), fillColor = ZunoColors.SurfaceDefault)
                            .padding(ZunoSpace.s16),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
                    ) {
                        SkillLabel(stringResource(R.string.progress_skill_pronunciation), highlight = s.focusArea == "Pronunciation")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(ZunoSpace.s24),
                                horizontalAlignment = Alignment.Start,
                            ) {
                                SkillLabel(stringResource(R.string.progress_skill_word_stress), highlight = s.focusArea == "Word stress")
                                SkillLabel(stringResource(R.string.courses_cat_grammar), highlight = s.focusArea == "Grammar")
                            }
                            SkillRadarChart(
                                values = listOf(
                                    s.pronunciation / 100f,
                                    s.listening / 100f,
                                    s.vocabulary / 100f,
                                    s.fluency / 100f,
                                    s.grammar / 100f,
                                    s.wordStress / 100f,
                                ),
                                modifier = Modifier.size(144.dp),
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(ZunoSpace.s24),
                                horizontalAlignment = Alignment.End,
                            ) {
                                SkillLabel(stringResource(R.string.progress_skill_listening), highlight = s.focusArea == "Listening", alignEnd = true)
                                SkillLabel(stringResource(R.string.drawer_vocabulary), highlight = s.focusArea == "Vocabulary", alignEnd = true)
                            }
                        }
                        SkillLabel(stringResource(R.string.progress_skill_fluency), highlight = s.focusArea == "Fluency")
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .zunoGlassSubtle(RoundedCornerShape(ZunoRadius.xxxl), fillColor = ZunoColors.SurfaceDefault)
                            .padding(ZunoSpace.s16),
                        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
                    ) {
                        Text(stringResource(R.string.progress_no_skills_title), style = ZunoType.BodyMediumStrong, color = ZunoColors.TextPrimary)
                        Text(
                            text = stringResource(R.string.progress_no_skills_body),
                            style = ZunoType.FootnoteRegular,
                            color = ZunoColors.TextTertiary,
                        )
                    }
                }
            }

            // Recommended Drill card
            val drillTint = ZunoColors.Coral400
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .zunoGlassSubtle(RoundedCornerShape(ZunoRadius.xxl), fillColor = ZunoColors.SurfaceDefault)
                    .padding(ZunoSpace.s14),
                horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s12),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(ZunoRadius.md))
                        .background(ZunoColors.CoralAlpha12),
                    contentAlignment = Alignment.Center,
                ) {
                    ZunoIcon(R.drawable.zuno_ic_t_volume, 16.dp, tint = drillTint)
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(ZunoSpace.s2),
                ) {
                    val focusLabel = if (data.skills.hasData && data.skills.focusArea != null && data.skills.focusScore != null) {
                        val localizedFocus = when (data.skills.focusArea) {
                            "Pronunciation" -> stringResource(R.string.progress_skill_pronunciation)
                            "Word stress" -> stringResource(R.string.progress_skill_word_stress)
                            "Grammar" -> stringResource(R.string.courses_cat_grammar)
                            "Listening" -> stringResource(R.string.progress_skill_listening)
                            "Vocabulary" -> stringResource(R.string.drawer_vocabulary)
                            "Fluency" -> stringResource(R.string.progress_skill_fluency)
                            else -> data.skills.focusArea
                        }
                        stringResource(R.string.progress_drill_focus_label, localizedFocus, data.skills.focusScore)
                    } else {
                        stringResource(R.string.progress_drill_warmup_label)
                    }
                    val drillTitle = when (data.skills.focusArea) {
                        "Word stress" -> stringResource(R.string.progress_drill_word_stress)
                        "Grammar" -> stringResource(R.string.progress_drill_grammar)
                        "Fluency" -> stringResource(R.string.progress_drill_fluency)
                        "Vocabulary" -> stringResource(R.string.progress_drill_vocabulary)
                        "Listening" -> stringResource(R.string.progress_drill_listening)
                        else -> stringResource(R.string.progress_drill_default)
                    }
                    Text(focusLabel, style = ZunoType.FootnoteRegular, color = ZunoColors.TextSecondary)
                    Text(drillTitle, style = ZunoType.BodyMediumStrong, color = ZunoColors.TextPrimary)
                }
                ZunoButton(
                    label = stringResource(R.string.progress_drill_cta),
                    onClick = onStartDrill,
                    size = ZunoButtonSize.Small,
                )
            }

            // Speaking & consistency
            val activeDaysLabel = pluralStringResource(
                R.plurals.progress_active_days,
                data.activeDaysLast12Weeks,
                data.activeDaysLast12Weeks,
            )
            Column(verticalArrangement = Arrangement.spacedBy(ZunoSpace.s10)) {
                ProgressSectionHeader(stringResource(R.string.progress_section_speaking_consistency), activeDaysLabel)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .zunoGlassSubtle(RoundedCornerShape(ZunoRadius.xxxl), fillColor = ZunoColors.SurfaceDefault)
                        .padding(ZunoSpace.s16),
                    verticalArrangement = Arrangement.spacedBy(ZunoSpace.s16),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(ZunoSpace.s2)) {
                            Text(stringResource(R.string.progress_speaking_this_week), style = ZunoType.FootnoteRegular, color = ZunoColors.TextSecondary)
                            Text(stringResource(R.string.progress_xp_value, data.weeklyXp), style = ZunoType.TitleMedium, color = ZunoColors.TextPrimary)
                        }
                        Text(stringResource(R.string.progress_avg_min_per_day, data.avgMinutesPerDay), style = ZunoType.FootnoteRegular, color = ZunoColors.TextTertiary)
                    }

                    val maxActivity = (data.weeklyBars.maxOfOrNull { maxOf(it.minutes, if (it.xp > 0) 1 else 0) } ?: 0).coerceAtLeast(1)
                    val highlightIndex = data.weeklyBars.indexOfFirst { it.isToday }.coerceAtLeast(0)
                    WeeklyBarChart(
                        bars = data.weeklyBars.map { day ->
                            val value = if (day.minutes > 0) day.minutes.toFloat() else if (day.xp > 0) 0.5f else 0f
                            day.dayLabel to (value / maxActivity.toFloat()).coerceIn(0f, 1f)
                        },
                        highlightIndex = highlightIndex,
                    )

                    ZunoGlassHairline()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(stringResource(R.string.progress_last_12_weeks), style = ZunoType.FootnoteStrong, color = ZunoColors.TextSecondary)
                        Text(activeDaysLabel, style = ZunoType.FootnoteRegular, color = ZunoColors.TextTertiary)
                    }

                    ConsistencyHeatmap(days = data.heatmapDays)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = data.heatmapMonths.joinToString(" · "),
                            style = ZunoType.Micro,
                            color = ZunoColors.TextTertiary,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(stringResource(R.string.progress_heatmap_less), style = ZunoType.Micro, color = ZunoColors.TextTertiary)
                            listOf(
                                ZunoColors.SurfaceSubtle,
                                ZunoColors.SurfaceStrong,
                                ZunoColors.SurfaceStronger,
                                ZunoColors.SurfaceInverse,
                            ).forEach { cellColor ->
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(cellColor),
                                )
                            }
                            Text(stringResource(R.string.progress_heatmap_more), style = ZunoType.Micro, color = ZunoColors.TextTertiary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProgressSectionHeader(title: String, trailing: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = ZunoType.LabelSmall, color = ZunoColors.TextSecondary)
        Text(trailing, style = ZunoType.FootnoteRegular, color = ZunoColors.TextTertiary)
    }
}

@Composable
private fun ProgressMetricCell(value: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s2),
    ) {
        Text(value, style = ZunoType.BodyMediumStrong, color = ZunoColors.TextPrimary)
        Text(label, style = ZunoType.FootnoteRegular, color = ZunoColors.TextTertiary)
    }
}

@Composable
private fun SkillLabel(title: String, highlight: Boolean, alignEnd: Boolean = false) {
    Text(
        text = title,
        style = if (highlight) ZunoType.FootnoteStrong else ZunoType.FootnoteRegular,
        color = if (highlight) ZunoColors.TextPrimary else ZunoColors.TextSecondary,
        textAlign = if (alignEnd) TextAlign.End else TextAlign.Center,
    )
}

@Composable
private fun SkillRadarChart(values: List<Float>, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val maxR = minOf(cx, cy) * 0.88f
        val sides = values.size.coerceAtLeast(3)

        fun pointAt(index: Int, fraction: Float): Offset {
            val angle = (-PI / 2.0) + (2.0 * PI * index / sides)
            return Offset(
                x = cx + (maxR * fraction * cos(angle)).toFloat(),
                y = cy + (maxR * fraction * sin(angle)).toFloat(),
            )
        }

        val rings = listOf(0.33f, 0.66f, 1.0f)
        rings.forEachIndexed { idx, ring ->
            val path = Path()
            for (i in 0 until sides) {
                val p = pointAt(i, ring)
                if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
            }
            path.close()
            drawPath(
                path = path,
                color = if (idx == rings.lastIndex) ZunoColors.BorderDefault else ZunoColors.BorderSubtle,
                style = Stroke(width = 1.dp.toPx()),
            )
        }

        for (i in 0 until sides) {
            drawLine(
                color = ZunoColors.BorderSubtle,
                start = Offset(cx, cy),
                end = pointAt(i, 1f),
                strokeWidth = 1.dp.toPx(),
            )
        }

        val dataPath = Path()
        values.forEachIndexed { idx, v ->
            val p = pointAt(idx, v.coerceIn(0.15f, 1f))
            if (idx == 0) dataPath.moveTo(p.x, p.y) else dataPath.lineTo(p.x, p.y)
        }
        dataPath.close()

        val coral = ZunoColors.Coral400
        val amber = ZunoColors.Amber400
        val emerald = ZunoColors.Emerald400
        val start = Offset(cx - maxR * 0.35f, cy - maxR * 0.85f)
        val end = Offset(cx + maxR * 0.55f, cy + maxR * 0.85f)

        val fillBrush = Brush.linearGradient(
            0f to coral.copy(alpha = 0.18f),
            0.44f to amber.copy(alpha = 0.13f),
            0.85f to emerald.copy(alpha = 0.16f),
            start = start,
            end = end,
        )
        val strokeBrush = Brush.linearGradient(
            0f to coral,
            0.44f to amber,
            0.85f to emerald,
            start = start,
            end = end,
        )
        drawPath(dataPath, brush = fillBrush)
        drawPath(dataPath, brush = strokeBrush, style = Stroke(width = 1.75.dp.toPx()))
    }
}

@Composable
private fun WeeklyBarChart(bars: List<Pair<String, Float>>, highlightIndex: Int) {
    Row(
        modifier = Modifier.fillMaxWidth().height(92.dp),
        horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s10),
        verticalAlignment = Alignment.Bottom,
    ) {
        bars.forEachIndexed { idx, (day, fraction) ->
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
            ) {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    val heightDp = if (fraction <= 0.01f) 6.dp else (64f * fraction.coerceIn(0.14f, 1f)).dp
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.75f)
                            .height(heightDp)
                            .clip(RoundedCornerShape(ZunoRadius.sm))
                            .background(
                                when {
                                    idx == highlightIndex && fraction > 0.01f -> ZunoColors.SurfaceInverse
                                    fraction > 0.01f -> ZunoColors.SurfaceStrong
                                    else -> ZunoColors.SurfaceSubtle
                                },
                            ),
                    )
                }
                Text(
                    text = day,
                    style = ZunoType.Micro,
                    color = if (idx == highlightIndex) ZunoColors.TextPrimary else ZunoColors.TextTertiary,
                )
            }
        }
    }
}

@Composable
private fun ConsistencyHeatmap(days: List<HeatmapDay>) {
    // 12 columns (weeks) x 7 rows (Mon..Sun) or padded 84-day grid
    val cols = 12
    val rows = 7
    val levels = listOf(
        ZunoColors.SurfaceSubtle,
        ZunoColors.SurfaceStrong,
        ZunoColors.SurfaceStronger,
        ZunoColors.SurfaceInverse,
    )
    val totalCells = cols * rows
    val padded = if (days.size >= totalCells) {
        days.takeLast(totalCells)
    } else {
        List(totalCells - days.size) { HeatmapDay("", 0, 0) } + days
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        for (r in 0 until rows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                for (c in 0 until cols) {
                    val cell = padded[c * rows + r]
                    val levelIdx = cell.level.coerceIn(0, levels.lastIndex)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(14.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(levels[levelIdx]),
                    )
                }
            }
        }
    }
}
