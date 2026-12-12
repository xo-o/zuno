package com.zuno.ai.ui.screens

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.zuno.ai.R
import com.zuno.ai.data.LearningLanguage
import com.zuno.ai.data.LearningLanguages
import com.zuno.ai.data.RecentSession
import com.zuno.ai.data.UiSoundEffects
import kotlinx.coroutines.delay
import com.zuno.ai.ui.components.ContinueSessionUi
import com.zuno.ai.ui.components.SharedVoiceOrbController
import com.zuno.ai.ui.components.VoiceOrbState
import com.zuno.ai.ui.components.ZunoSidebarHomeTopBar
import com.zuno.ai.ui.components.ZunoVoiceOrb
import com.zuno.ai.ui.theme.ZunoColors
import com.zuno.ai.ui.theme.ZunoSpace
import com.zuno.ai.ui.theme.ZunoTheme
import com.zuno.ai.ui.theme.ZunoType
import com.zuno.ai.ui.theme.zunoLayout
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.min

/** Greeting copy for Home header, Horizon prompt, and composer placeholder. */
data class HomeCopy(
    val shortGreeting: String,
    val languageName: String,
    val placeholder: String,
    val fullGreeting: String = shortGreeting,
    val speechTag: String = "es-419",
    val firstName: String = "",
) {
    companion object {
        fun forLanguage(
            language: LearningLanguage,
            firstName: String,
            accent: String? = null,
            context: Context? = null,
        ): HomeCopy {
            val cleanName = firstName.trim()
            val nativePrompt = if (context != null) {
                if (cleanName.isNotEmpty()) {
                    context.getString(R.string.home_greeting_named, cleanName)
                } else {
                    context.getString(R.string.home_greeting_unnamed)
                }
            } else {
                if (cleanName.isNotEmpty()) {
                    "Hey $cleanName, ask or practice anything"
                } else {
                    "Ask or practice anything"
                }
            }
            return HomeCopy(
                shortGreeting = language.shortGreeting(firstName),
                languageName = if (context != null) language.displayName(context) else language.englishName,
                placeholder = language.placeholder,
                fullGreeting = nativePrompt,
                speechTag = language.speechTag(accent),
                firstName = cleanName,
            )
        }
    }
}

private enum class OrbHoldPhase {
    Idle,
    Holding,
    Starting,
}

private const val ORB_HOLD_START_MS = 500L

/**
 * `02 · Home` (`7365:20293` Home · 1 · Active — Continue with Zuno,
 * `11801:198420` 02b · Home — Orb Hold-to-Talk UX, & `3077:14390` Home · 5 · Sidebar Drawer).
 */
@Composable
fun HomeScreen(
    copy: HomeCopy,
    userName: String,
    userInitial: String,
    userImage: String?,
    streakDays: Int,
    dailyGoalMinutesDone: Int,
    dailyGoalTargetMinutes: Int,
    level: String,
    showUpgrade: Boolean,
    continueSession: ContinueSessionUi?,
    recentSessions: List<RecentSession> = emptyList(),
    vocabDueCount: Int = 0,
    nextRoleplayTitle: String? = null,
    unreadMessagesCount: Int = 0,
    unreadNotificationsCount: Int = 0,
    activeLiveRoomsCount: Int = 0,
    partnersOnlineCount: Int = 0,
    scheduledTimeLabel: String? = null,
    leagueRank: Int? = null,
    micGranted: () -> Boolean = { true },
    onRequestMicForTalk: (onGranted: () -> Unit) -> Unit = { it() },
    onStreakClick: () -> Unit,
    onLanguageClick: () -> Unit = {},
    onAvatarClick: () -> Unit,
    onNotificationsClick: () -> Unit = onAvatarClick,
    onDailyGoalContinue: () -> Unit,
    onOpenCourses: () -> Unit,
    onOpenMessages: () -> Unit,
    onOpenPartners: () -> Unit = onOpenMessages,
    onOpenLiveRooms: () -> Unit = onOpenMessages,
    onOpenVocabulary: () -> Unit = {},
    onOpenProgress: () -> Unit = onStreakClick,
    onOpenRoleplays: () -> Unit,
    onOpenScheduled: () -> Unit,
    onOpenSettings: () -> Unit,
    onStartHomeVoice: () -> Unit,
    onStartFreeTalk: () -> Unit,
    onStartFreeTalkWithText: (String) -> Unit = { onStartFreeTalk() },
    onNewChat: () -> Unit = onStartFreeTalk,
    onOpenConversation: (String) -> Unit,
    onOpenRecentSession: (RecentSession) -> Unit = { onOpenConversation(it.conversationId ?: it.id) },
    onUpgrade: () -> Unit,
    onComingSoon: (String) -> Unit = {},
    ongoingCallBanner: (@Composable () -> Unit)? = null,
    sharedOrbController: SharedVoiceOrbController? = null,
    isOrbOwner: Boolean = true,
    modifier: Modifier = Modifier,
    initialDrawerOpen: Boolean = false,
) {
    val context = LocalContext.current
    val drawerState = rememberDrawerState(if (initialDrawerOpen) DrawerValue.Open else DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }

    val closeAndRun: (() -> Unit) -> Unit = { action ->
        scope.launch {
            drawerState.close()
            action()
        }
    }

    val haptic = LocalHapticFeedback.current

    // Minimal hold-to-call orb state (no immediate mic recording on touch)
    var holdPhase by remember { mutableStateOf(OrbHoldPhase.Idle) }

    val latestOnStartVoice by rememberUpdatedState(onStartHomeVoice)
    val latestMicGranted by rememberUpdatedState(micGranted)
    val latestRequestMic by rememberUpdatedState(onRequestMicForTalk)

    LaunchedEffect(Unit) {
        UiSoundEffects.preload(context)
    }

    LaunchedEffect(holdPhase) {
        if (holdPhase == OrbHoldPhase.Starting) {
            delay(2500L)
            holdPhase = OrbHoldPhase.Idle
        }
    }

    fun triggerVoiceCall() {
        holdPhase = OrbHoldPhase.Starting
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        UiSoundEffects.playHorizonSweep(context)
        if (latestMicGranted()) {
            latestOnStartVoice()
        } else {
            latestRequestMic { latestOnStartVoice() }
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        scrimColor = ZunoColors.BgScrim,
        drawerContent = {
            AppDrawer(
                userName = userName.ifBlank { userInitial },
                userDetail = "${copy.languageName} · $level · ${stringResource(R.string.home_streak_days_short, streakDays)}",
                userImage = userImage,
                showUpgrade = showUpgrade,
                activeDestination = DrawerDestination.FreeTalk,
                sessions = recentSessions,
                selectedSessionId = continueSession?.conversationId,
                vocabDueCount = vocabDueCount,
                scheduledTimeLabel = scheduledTimeLabel,
                unreadMessagesCount = unreadMessagesCount,
                unreadNotificationsCount = unreadNotificationsCount,
                activeLiveRoomsCount = activeLiveRoomsCount,
                partnersOnlineCount = partnersOnlineCount,
                leagueRank = leagueRank,
                onProfile = { closeAndRun(onAvatarClick) },
                onNotifications = { closeAndRun(onNotificationsClick) },
                onDestination = { destination ->
                    closeAndRun {
                        when (destination) {
                            DrawerDestination.FreeTalk -> Unit
                            DrawerDestination.Courses -> onOpenCourses()
                            DrawerDestination.Roleplays -> onOpenRoleplays()
                            DrawerDestination.Vocabulary -> onOpenVocabulary()
                            DrawerDestination.Scheduled -> onOpenScheduled()
                            DrawerDestination.Messages -> onOpenMessages()
                            DrawerDestination.LiveRooms -> onOpenLiveRooms()
                            DrawerDestination.Community -> onOpenPartners()
                            DrawerDestination.Progress -> onOpenProgress()
                        }
                    }
                },
                onSearchSessions = { closeAndRun(onOpenMessages) },
                onSession = { session -> closeAndRun { onOpenRecentSession(session) } },
                onUpgrade = { closeAndRun(onUpgrade) },
                onSettings = { closeAndRun(onOpenSettings) },
                onNewChat = { closeAndRun(onNewChat) },
            )
        },
        modifier = modifier.fillMaxSize(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(if (sharedOrbController != null) Color.Transparent else ZunoColors.BgCanvas)
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ZunoSidebarHomeTopBar(
                streakDays = streakDays,
                languageLabel = "${copy.languageName} · $level",
                onMenuClick = { scope.launch { drawerState.open() } },
                onStreakClick = onStreakClick,
                onLanguageClick = onLanguageClick,
            )

            ongoingCallBanner?.let { banner ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = ZunoSpace.s16, vertical = ZunoSpace.s6),
                ) {
                    banner()
                }
            }

            Spacer(Modifier.height(if (ongoingCallBanner != null) ZunoSpace.s12 else ZunoSpace.s24))

            // Voice Orb (`7365:20293` & `11801:198420` 02b · Home — Orb Hold-to-Talk UX)
            val holdLabel = stringResource(R.string.home_hold_glow_to_talk)
            val connectingLabel = stringResource(R.string.voice_connecting)
            val startingCallLabel = stringResource(R.string.home_starting_call)
            val orbState = when (holdPhase) {
                OrbHoldPhase.Idle -> VoiceOrbState.Idle
                OrbHoldPhase.Holding, OrbHoldPhase.Starting -> VoiceOrbState.Connecting
            }
            val orbScale by animateFloatAsState(
                targetValue = when (holdPhase) {
                    OrbHoldPhase.Idle -> 1f
                    OrbHoldPhase.Holding -> 1.045f
                    OrbHoldPhase.Starting -> 1.085f
                },
                animationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
                label = "homeOrbHoldScale",
            )
            var orbAnchor by remember { mutableStateOf<Pair<Offset, Float>?>(null) }
            if (sharedOrbController != null && isOrbOwner) {
                SideEffect {
                    orbAnchor?.let { (center, sizePx) ->
                        sharedOrbController.updateAnchor(center, sizePx)
                    }
                    sharedOrbController.orbState = orbState
                    sharedOrbController.scaleMultiplier = orbScale
                    sharedOrbController.isMuted = false
                    sharedOrbController.audioLevel = null
                    sharedOrbController.isVisible = true
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = zunoLayout.screenPaddingH),
                contentAlignment = Alignment.Center,
            ) {
                val captionText = when (holdPhase) {
                    OrbHoldPhase.Idle -> holdLabel
                    OrbHoldPhase.Holding -> connectingLabel
                    OrbHoldPhase.Starting -> startingCallLabel
                }
                val captionColor by animateColorAsState(
                    targetValue = when (holdPhase) {
                        OrbHoldPhase.Idle -> ZunoColors.TextSecondary
                        OrbHoldPhase.Holding, OrbHoldPhase.Starting -> ZunoColors.TextPrimary
                    },
                    animationSpec = tween(durationMillis = 220),
                    label = "homePromptCaptionColor",
                )
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(188.dp)
                            .onGloballyPositioned { coords ->
                                val pos = coords.positionInRoot()
                                val center = Offset(
                                    pos.x + coords.size.width / 2f,
                                    pos.y + coords.size.height / 2f,
                                )
                                val sizePx = min(coords.size.width, coords.size.height).toFloat()
                                orbAnchor = center to sizePx
                                if (sharedOrbController != null && isOrbOwner) {
                                    sharedOrbController.updateAnchor(center, sizePx)
                                }
                            }
                            .then(
                                if (sharedOrbController == null) {
                                    Modifier.graphicsLayer {
                                        scaleX = orbScale
                                        scaleY = orbScale
                                    }
                                } else {
                                    Modifier
                                },
                            )
                            .semantics {
                                contentDescription = holdLabel
                                onClick(label = startingCallLabel) {
                                    triggerVoiceCall()
                                    true
                                }
                            }
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val centerX = size.width / 2f
                                    val centerY = size.height / 2f
                                    val radius = size.width / 2f
                                    val downDist = hypot(
                                        (down.position.x - centerX).toDouble(),
                                        (down.position.y - centerY).toDouble(),
                                    ).toFloat()
                                    if (downDist > radius + 8.dp.toPx()) {
                                        return@awaitEachGesture
                                    }

                                    if (holdPhase == OrbHoldPhase.Idle) {
                                        holdPhase = OrbHoldPhase.Holding
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }

                                    var holdCompleted = false
                                    val holdJob = scope.launch {
                                        delay(ORB_HOLD_START_MS)
                                        holdCompleted = true
                                        triggerVoiceCall()
                                    }

                                    try {
                                        val maxDrift = radius + 32.dp.toPx()
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val change = event.changes.firstOrNull { it.id == down.id }
                                                ?: event.changes.firstOrNull()
                                            if (change == null || !change.pressed) break
                                            val dist = hypot(
                                                (change.position.x - centerX).toDouble(),
                                                (change.position.y - centerY).toDouble(),
                                            ).toFloat()
                                            if (dist > maxDrift) break
                                        }
                                    } finally {
                                        holdJob.cancel()
                                        if (!holdCompleted) {
                                            holdPhase = OrbHoldPhase.Idle
                                        }
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (sharedOrbController == null) {
                            ZunoVoiceOrb(
                                state = orbState,
                                size = 188.dp,
                            )
                        }
                    }
                    Spacer(Modifier.height(ZunoSpace.s24))
                    AnimatedContent(
                        targetState = captionText,
                        transitionSpec = {
                            fadeIn(tween(260)) togetherWith fadeOut(tween(220))
                        },
                        label = "homePromptCaption",
                    ) { labelText ->
                        Text(
                            text = labelText,
                            style = ZunoType.FootnoteStrong,
                            color = captionColor,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                        )
                    }
                    Spacer(Modifier.height(ZunoSpace.s8))
                    val localizedGreeting = if (copy.firstName.isNotBlank()) {
                        stringResource(R.string.home_greeting_named, copy.firstName)
                    } else {
                        stringResource(R.string.home_greeting_unnamed)
                    }
                    Text(
                        text = localizedGreeting,
                        style = ZunoType.TitleLarge,
                        color = ZunoColors.TextPrimary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.widthIn(max = 288.dp),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .padding(top = ZunoSpace.s12, bottom = ZunoSpace.s16)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onStartFreeTalk)
                    .padding(horizontal = ZunoSpace.s20, vertical = ZunoSpace.s12),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.home_type_instead),
                    style = ZunoType.LabelSmall,
                    color = ZunoColors.TextSecondary,
                )
            }
        }
    }
}

@Preview(backgroundColor = 0xFF121212, showBackground = true, widthDp = 402, heightDp = 874)
@Composable
private fun HomeScreenActivePreview() {
    ZunoTheme {
        HomeScreen(
            copy = HomeCopy.forLanguage(LearningLanguages.Spanish, "Noah"),
            userName = "Noah Carter",
            userInitial = "N",
            userImage = null,
            streakDays = 22,
            dailyGoalMinutesDone = 8,
            dailyGoalTargetMinutes = 15,
            level = "B1",
            showUpgrade = true,
            continueSession = ContinueSessionUi(
                conversationId = "conv-1",
                title = "At the café",
                subtitle = "Spanish B1 · 2h ago",
            ),
            onStreakClick = {},
            onAvatarClick = {},
            onDailyGoalContinue = {},
            onOpenCourses = {},
            onOpenMessages = {},
            onOpenRoleplays = {},
            onOpenScheduled = {},
            onOpenSettings = {},
            onStartHomeVoice = {},
            onStartFreeTalk = {},
            onOpenConversation = {},
            onUpgrade = {},
            onComingSoon = {},
        )
    }
}
