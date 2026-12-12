package com.zuno.ai.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zuno.ai.R
import com.zuno.ai.data.DiscoverRoleplay
import com.zuno.ai.data.DiscoverCourse
import com.zuno.ai.data.LessonState
import com.zuno.ai.data.CourseDetail
import com.zuno.ai.data.CourseLesson
import com.zuno.ai.data.CourseStatus
import com.zuno.ai.ui.components.LessonStatus
import com.zuno.ai.ui.components.ZunoBackTitleTopBar
import com.zuno.ai.ui.components.ZunoButton
import com.zuno.ai.ui.components.ZunoButtonSize
import com.zuno.ai.ui.components.ZunoButtonVariant
import com.zuno.ai.ui.components.ZunoChip
import com.zuno.ai.ui.components.ZunoDialog
import com.zuno.ai.ui.components.ZunoIconButtonSize
import com.zuno.ai.ui.components.ZunoLessonRow
import com.zuno.ai.ui.components.ZunoListGroup
import com.zuno.ai.ui.components.ZunoLoadState
import com.zuno.ai.ui.components.ZunoMenuAction
import com.zuno.ai.ui.components.ZunoOverflowMenu
import com.zuno.ai.ui.components.ZunoTopicUpNextCard
import com.zuno.ai.ui.theme.ZunoColors
import com.zuno.ai.ui.theme.ZunoRadius
import com.zuno.ai.ui.theme.ZunoSpace
import com.zuno.ai.ui.theme.ZunoType
import com.zuno.ai.ui.theme.zunoCanvasBackground
import com.zuno.ai.ui.theme.zunoGlassSubtle
import com.zuno.ai.ui.theme.zunoLayout
import com.zuno.ai.viewmodel.Loadable

/**
 * 02 · Topic — In progress & 05 · Topic — Updated (Figma `2677:27375` & `2677:27421`).
 * Displays the flat Topic Hero (`Title`, `Translation`, `{done} of {total} lessons · {min} min left [· Public]`,
 * primary `Continue` CTA) and the 5-lesson learning path.
 */
@Composable
fun CourseScreen(
    course: CourseDetail?,
    busy: Boolean,
    menu: List<ZunoMenuAction>,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onStartLesson: (CourseLesson) -> Unit,
    onOpenEvaluation: (CourseLesson) -> Unit,
    modifier: Modifier = Modifier,
) {
    var jumpAheadLesson by remember { mutableStateOf<CourseLesson?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .zunoCanvasBackground()
            .statusBarsPadding(),
    ) {
        ZunoBackTitleTopBar(
            title = stringResource(R.string.schedule_kind_course),
            onBack = onBack,
            trailing = if (course != null && menu.isNotEmpty()) {
                { ZunoOverflowMenu(actions = menu, size = ZunoIconButtonSize.Large) }
            } else {
                null
            },
        )
        if (course == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                ZunoLoadState(error = null, onRetry = onRetry)
            }
            return@Column
        }

        val upNextLesson = course.nextLesson ?: course.lessons.firstOrNull()
        val summary = course.summary

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = zunoLayout.screenPaddingH, end = zunoLayout.screenPaddingH, top = ZunoSpace.s8, bottom = ZunoSpace.s24),
            verticalArrangement = Arrangement.spacedBy(ZunoSpace.s24),
        ) {
            TopicHero(course = course)

            if (course.lessons.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8)) {
                    Text(
                        text = stringResource(
                            R.string.course_ui_lessons_done_header,
                            summary.completedLessons,
                            summary.totalLessons,
                        ),
                        style = ZunoType.LabelSmall,
                        color = ZunoColors.TextTertiary,
                    )
                    ZunoListGroup {
                        course.lessons.forEachIndexed { index, lesson ->
                            val isUpNext = summary.status != CourseStatus.Completed && lesson.id == upNextLesson?.id
                            val rowStatus = when {
                                lesson.state == LessonState.Done -> LessonStatus.Done
                                isUpNext || lesson.state == LessonState.Paused || lesson.state == LessonState.Current -> LessonStatus.Current
                                else -> LessonStatus.Upcoming
                            }
                            val rowMeta = when {
                                lesson.state == LessonState.Done -> stringResource(R.string.lesson_eval_stage_done)
                                isUpNext -> stringResource(R.string.course_ui_up_next_min, 5)
                                else -> stringResource(R.string.courses_lesson_est_min)
                            }
                            ZunoLessonRow(
                                number = lesson.position,
                                title = lesson.title,
                                status = rowStatus,
                                meta = rowMeta,
                                showDivider = index > 0,
                                onClick = {
                                    if (!busy) {
                                        when (lesson.state) {
                                            LessonState.Paused, LessonState.Current -> onStartLesson(lesson)
                                            LessonState.Done -> onOpenEvaluation(lesson)
                                            LessonState.Upcoming -> if (isUpNext) onStartLesson(lesson) else jumpAheadLesson = lesson
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }

        if (upNextLesson != null) {
            val ctaLabel = when {
                summary.status == CourseStatus.Completed ->
                    stringResource(R.string.course_ui_review_lesson_n, upNextLesson.position)
                summary.status == CourseStatus.NotStarted ->
                    stringResource(R.string.course_ui_start_lesson_n, upNextLesson.position)
                else ->
                    stringResource(R.string.course_ui_continue_lesson_n, upNextLesson.position)
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ZunoColors.BgCanvas)
                    .navigationBarsPadding(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(ZunoColors.BorderSubtle),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = zunoLayout.screenPaddingH, vertical = ZunoSpace.s12),
                ) {
                    ZunoButton(
                        label = ctaLabel,
                        onClick = { if (!busy) onStartLesson(upNextLesson) },
                        variant = ZunoButtonVariant.Primary,
                        size = ZunoButtonSize.Large,
                        loading = busy,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }

    jumpAheadLesson?.let { target ->
        ZunoDialog(
            title = stringResource(R.string.course_ui_jump_ahead_title, target.position),
            body = stringResource(R.string.course_ui_jump_ahead_body, target.title),
            confirmLabel = stringResource(R.string.course_ui_start_lesson),
            onConfirm = {
                jumpAheadLesson = null
                onStartLesson(target)
            },
            onDismiss = { jumpAheadLesson = null },
        )
    }
}

@Composable
private fun TopicHero(course: CourseDetail) {
    val summary = course.summary
    val baseMeta = when (summary.status) {
        CourseStatus.Completed -> stringResource(R.string.course_ui_completed_meta, summary.totalLessons, course.modeSummary)
        else -> stringResource(R.string.course_ui_progress_meta, summary.completedLessons, summary.totalLessons, summary.estimatedMinutesLeft, course.modeSummary)
    }
    val metaText = if (summary.isPublic) {
        "$baseMeta · ${stringResource(R.string.courses_public_badge)}"
    } else {
        baseMeta
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = ZunoSpace.s8),
        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
    ) {
        Text(
            text = summary.title,
            style = ZunoType.Display,
            color = ZunoColors.TextPrimary,
        )
        Text(
            text = summary.translation,
            style = ZunoType.BodyMedium,
            color = ZunoColors.TextSecondary,
        )
        Text(
            text = metaText,
            style = ZunoType.BodySmall,
            color = ZunoColors.TextTertiary,
        )
    }
}

// ── 09 · Topics — Community Preview (`2998:13198`, `7210:11885`, `7210:11928`) ──

@Composable
fun CommunityCoursePreviewScreen(
    preview: Loadable<DiscoverCourse>,
    busy: Boolean,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onAddOrOpen: (DiscoverCourse) -> Unit,
    onShare: (DiscoverCourse) -> Unit,
    onReport: (DiscoverCourse) -> Unit,
    onCopyLink: (DiscoverCourse) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val item = preview.items
    Column(
        modifier = modifier
            .fillMaxSize()
            .zunoCanvasBackground()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        ZunoBackTitleTopBar(
            title = stringResource(R.string.schedule_kind_course),
            onBack = onBack,
            trailing = if (item != null) {
                {
                    ZunoOverflowMenu(
                        actions = buildList {
                            add(
                                ZunoMenuAction(
                                    label = stringResource(
                                        if (item.alreadySaved) R.string.courses_preview_open_cta else R.string.courses_preview_menu_add,
                                    ),
                                    icon = if (item.alreadySaved) R.drawable.zuno_ic_t_play_circle else R.drawable.zuno_ic_plus,
                                    onClick = { if (!busy) onAddOrOpen(item) },
                                ),
                            )
                            add(
                                ZunoMenuAction(
                                    label = stringResource(R.string.share_action),
                                    icon = R.drawable.zuno_ic_t_share,
                                    onClick = { onShare(item) },
                                ),
                            )
                            add(
                                ZunoMenuAction(
                                    label = stringResource(R.string.share_copy_link),
                                    icon = R.drawable.zuno_ic_t_link,
                                    onClick = { onCopyLink(item) },
                                ),
                            )
                            if (!item.isOfficial) {
                                add(
                                    ZunoMenuAction(
                                        label = stringResource(R.string.courses_preview_menu_report),
                                        icon = R.drawable.zuno_ic_t_flag,
                                        destructive = true,
                                        dividerBefore = true,
                                        onClick = { onReport(item) },
                                    ),
                                )
                            }
                        },
                        size = ZunoIconButtonSize.Large,
                    )
                }
            } else {
                null
            },
        )

        if (item == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                ZunoLoadState(error = preview.error, onRetry = onRetry)
            }
            return@Column
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = zunoLayout.screenPaddingH, end = zunoLayout.screenPaddingH, top = ZunoSpace.s8, bottom = ZunoSpace.s24),
            verticalArrangement = Arrangement.spacedBy(ZunoSpace.s24),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = ZunoSpace.s8),
                verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
            ) {
                Text(item.title, style = ZunoType.Display, color = ZunoColors.TextPrimary)
                Text(item.translation, style = ZunoType.BodyMedium, color = ZunoColors.TextSecondary)
                val attribution = if (item.isOfficial) {
                    "${stringResource(R.string.courses_official_badge)} · ${stringResource(R.string.onboarding_lessons_count, item.totalLessons)} · ${item.level}"
                } else {
                    stringResource(
                        R.string.courses_preview_by_author,
                        item.authorHandle ?: "@learner",
                        item.totalLessons,
                        item.learnersCount,
                    )
                }
                Text(attribution, style = ZunoType.BodySmall, color = ZunoColors.TextTertiary)
            }

            Column(verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8)) {
                Text(
                    text = stringResource(R.string.courses_lessons_label),
                    style = ZunoType.LabelSmall,
                    color = ZunoColors.TextTertiary,
                )
                ZunoListGroup {
                    val previewBadge = stringResource(R.string.courses_preview_row_badge)
                    item.lessons.forEachIndexed { index, lesson ->
                        val isSavedFirst = item.alreadySaved && index == 0
                        val rowStatus = if (isSavedFirst) LessonStatus.Current else LessonStatus.Upcoming
                        val rowMeta = when {
                            isSavedFirst -> stringResource(R.string.course_ui_up_next_min, lesson.estimatedMinutes)
                            item.alreadySaved -> stringResource(R.string.course_ui_est_min, lesson.estimatedMinutes)
                            else -> previewBadge
                        }
                        ZunoLessonRow(
                            number = lesson.position,
                            title = lesson.title,
                            status = rowStatus,
                            meta = rowMeta,
                            showDivider = index > 0,
                            onClick = { if (!busy) onAddOrOpen(item) },
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(ZunoColors.BgCanvas),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(ZunoColors.BorderSubtle),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = zunoLayout.screenPaddingH, vertical = ZunoSpace.s12),
            ) {
                ZunoButton(
                    label = stringResource(
                        if (item.alreadySaved) R.string.courses_preview_start_button else R.string.courses_preview_add_button,
                    ),
                    onClick = { if (!busy) onAddOrOpen(item) },
                    variant = ZunoButtonVariant.Primary,
                    size = ZunoButtonSize.Large,
                    loading = busy,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

// ── Roleplays · 6, 12, 13 · Community Preview (`2999:13467`, `7210:12308`, `7210:12358`) ──

@Composable
fun CommunityRoleplayPreviewScreen(
    preview: Loadable<DiscoverRoleplay>,
    languageName: String,
    busy: Boolean,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onStartLive: (DiscoverRoleplay) -> Unit,
    onSave: (DiscoverRoleplay) -> Unit,
    onShare: (DiscoverRoleplay) -> Unit,
    onReport: (DiscoverRoleplay) -> Unit,
    onCopyLink: (DiscoverRoleplay) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val item = preview.items
    Column(
        modifier = modifier
            .fillMaxSize()
            .zunoCanvasBackground()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        ZunoBackTitleTopBar(
            title = stringResource(R.string.roleplays_preview_title),
            onBack = onBack,
            trailing = if (item != null) {
                {
                    ZunoOverflowMenu(
                        actions = buildList {
                            add(
                                ZunoMenuAction(
                                    label = stringResource(
                                        if (item.alreadySaved) R.string.roleplays_preview_start_cta else R.string.roleplays_preview_menu_add,
                                    ),
                                    icon = if (item.alreadySaved) R.drawable.zuno_ic_t_audio_lines else R.drawable.zuno_ic_plus,
                                    onClick = {
                                        if (!busy) {
                                            if (item.alreadySaved) onStartLive(item) else onSave(item)
                                        }
                                    },
                                ),
                            )
                            add(
                                ZunoMenuAction(
                                    label = stringResource(R.string.share_action),
                                    icon = R.drawable.zuno_ic_t_share,
                                    onClick = { onShare(item) },
                                ),
                            )
                            add(
                                ZunoMenuAction(
                                    label = stringResource(R.string.share_copy_link),
                                    icon = R.drawable.zuno_ic_t_link,
                                    onClick = { onCopyLink(item) },
                                ),
                            )
                            if (!item.isOfficial) {
                                add(
                                    ZunoMenuAction(
                                        label = stringResource(R.string.roleplays_preview_menu_report),
                                        icon = R.drawable.zuno_ic_t_flag,
                                        destructive = true,
                                        dividerBefore = true,
                                        onClick = { onReport(item) },
                                    ),
                                )
                            }
                        },
                        size = ZunoIconButtonSize.Large,
                    )
                }
            } else {
                null
            },
        )

        if (item == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                ZunoLoadState(error = preview.error, onRetry = onRetry)
            }
            return@Column
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = zunoLayout.screenPaddingH, end = zunoLayout.screenPaddingH, top = ZunoSpace.s12, bottom = ZunoSpace.s24),
            verticalArrangement = Arrangement.spacedBy(ZunoSpace.s16),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(ZunoSpace.s6)) {
                Row(horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6)) {
                    ZunoChip(
                        label = "${stringResource(R.string.courses_public_badge)} · ${item.level}",
                        selected = true,
                        onClick = {},
                    )
                    ZunoChip(
                        label = stringResource(R.string.roleplays_practiced_count, item.practicedCount),
                        onClick = {},
                    )
                }
                Spacer(Modifier.height(ZunoSpace.s2))
                Text(item.title, style = ZunoType.TitleLarge, color = ZunoColors.TextPrimary)
                val creatorLine = if (item.isOfficial) {
                    stringResource(R.string.roleplays_preview_created_by_zuno, languageName)
                } else {
                    stringResource(R.string.roleplays_preview_created_by, item.authorHandle ?: "@learner", languageName)
                }
                Text(creatorLine, style = ZunoType.BodySmall, color = ZunoColors.TextSecondary)
            }

            val cardShape = RoundedCornerShape(ZunoRadius.xxl)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .zunoGlassSubtle(cardShape, fillColor = ZunoColors.SurfaceDefault)
                    .padding(horizontal = ZunoSpace.s16, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
            ) {
                Text(
                    text = stringResource(R.string.roleplays_preview_scenario_label),
                    style = ZunoType.Micro,
                    color = ZunoColors.TextTertiary,
                )
                Text(
                    text = item.setting.ifBlank { item.scenario },
                    style = ZunoType.BodyMedium,
                    color = ZunoColors.TextPrimary,
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .zunoGlassSubtle(cardShape)
                    .padding(horizontal = ZunoSpace.s16, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.roleplays_preview_your_role), style = ZunoType.BodySmall, color = ZunoColors.TextSecondary)
                    Text(item.userRole, style = ZunoType.BodyMediumStrong, color = ZunoColors.TextPrimary)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.roleplays_preview_sofia_role), style = ZunoType.BodySmall, color = ZunoColors.TextSecondary)
                    Text(item.aiRole, style = ZunoType.BodyMediumStrong, color = ZunoColors.TextPrimary)
                }
            }

            ZunoTopicUpNextCard(
                eyebrow = if (item.alreadySaved) {
                    stringResource(R.string.roleplays_preview_saved_eyebrow)
                } else {
                    stringResource(R.string.roleplays_preview_card_eyebrow)
                },
                title = if (item.alreadySaved) {
                    stringResource(R.string.roleplays_preview_saved_title)
                } else {
                    stringResource(R.string.courses_preview_card_title)
                },
                actionLabel = stringResource(
                    if (item.alreadySaved) R.string.courses_preview_start_button else R.string.roleplays_preview_add_button,
                ),
                busy = busy,
                onAction = {
                    if (item.alreadySaved) onStartLive(item) else onSave(item)
                },
            )
        }
    }
}
