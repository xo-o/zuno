package com.zuno.ai.data

import android.content.Context
import com.zuno.ai.BuildConfig
import com.zuno.ai.R
import org.json.JSONObject

// ── App Version, Release Notes & Update Catalog ──────────────────────────────

enum class ReleaseHighlightCategory { New, Improved, Fixed }

data class AppReleaseHighlight(
    val category: ReleaseHighlightCategory,
    val title: String,
    val description: String,
)

data class AppReleaseNote(
    val version: String,
    val versionCode: Int,
    val dateLabel: String,
    val summary: String,
    val highlights: List<AppReleaseHighlight>,
)

enum class AppUpdateCheckOutcome { UpdateAvailable, UpToDate, Failed }

data class AppUpdateInfo(
    val latestVersion: String,
    val latestVersionCode: Int,
    val required: Boolean,
    val summary: String,
    val releaseNotes: AppReleaseNote,
    val storeUrl: String = PLAY_STORE_HTTPS_URL,
    val releases: List<AppReleaseNote> = emptyList(),
) {
    val hasUpdate: Boolean
        get() = AppReleaseCatalog.hasNewerVersion(
            currentVersionCode = BuildConfig.VERSION_CODE,
            currentVersionName = BuildConfig.VERSION_NAME,
            latestVersionCode = latestVersionCode,
            latestVersionName = latestVersion,
        )

    companion object {
        const val PLAY_STORE_HTTPS_URL = "https://play.google.com/store/apps/details?id=${BuildConfig.APPLICATION_ID}"
        const val PLAY_STORE_MARKET_URL = "market://details?id=${BuildConfig.APPLICATION_ID}"
    }
}

object AppUpdateResolver {
    fun resolve(
        playStatus: PlayStoreUpdateStatus,
        backendInfo: AppUpdateInfo?,
        currentVersionCode: Int = BuildConfig.VERSION_CODE,
        currentVersionName: String = BuildConfig.VERSION_NAME,
    ): Pair<AppUpdateCheckOutcome, AppUpdateInfo?> {
        // 1. Google Play confirmed an update on this user's exact track (internal/alpha/beta/production).
        val playCode = playStatus.availableVersionCode
        if (playStatus.playReachable && playStatus.updateAvailable && playCode != null && playCode > currentVersionCode) {
            val matchedRelease = backendInfo?.releases?.firstOrNull { it.versionCode == playCode }
                ?: backendInfo?.releaseNotes?.takeIf { it.versionCode == playCode }
            val resolvedVersion = matchedRelease?.version
                ?: backendInfo?.latestVersion?.takeIf { backendInfo.latestVersionCode == playCode }
                ?: "v$playCode"
            val resolvedSummary = matchedRelease?.summary
                ?: backendInfo?.summary
                ?: "A new update is available on Google Play."
            val resolvedNote = matchedRelease ?: AppReleaseNote(
                version = resolvedVersion,
                versionCode = playCode,
                dateLabel = backendInfo?.releaseNotes?.dateLabel ?: "Today",
                summary = resolvedSummary,
                highlights = backendInfo?.releaseNotes?.highlights
                    ?: AppReleaseCatalog.bundledReleases(currentVersionName, currentVersionCode).first().highlights,
            )
            val merged = AppUpdateInfo(
                latestVersion = resolvedVersion,
                latestVersionCode = playCode,
                required = backendInfo?.required == true,
                summary = resolvedSummary,
                releaseNotes = resolvedNote,
                storeUrl = backendInfo?.storeUrl ?: AppUpdateInfo.PLAY_STORE_HTTPS_URL,
                releases = backendInfo?.releases.orEmpty(),
            )
            return AppUpdateCheckOutcome.UpdateAvailable to merged
        }

        // 2. Google Play is reachable and explicitly reports NO update for this user's track.
        if (playStatus.playReachable && !playStatus.updateAvailable) {
            if (backendInfo != null && backendInfo.required) {
                return AppUpdateCheckOutcome.UpdateAvailable to backendInfo
            }
            // Keep fresh release history for "What's New", without showing a false optional update banner.
            val currentCatalogInfo = backendInfo?.copy(
                latestVersion = currentVersionName,
                latestVersionCode = currentVersionCode,
                required = false,
            )
            return AppUpdateCheckOutcome.UpToDate to currentCatalogInfo
        }

        // 3. Google Play isn't reachable (e.g., sideloaded/debug APK): rely on backend /api/app/version.
        if (backendInfo == null) {
            return AppUpdateCheckOutcome.Failed to null
        }
        val backendHasUpdate = AppReleaseCatalog.hasNewerVersion(
            currentVersionCode = currentVersionCode,
            currentVersionName = currentVersionName,
            latestVersionCode = backendInfo.latestVersionCode,
            latestVersionName = backendInfo.latestVersion,
        )
        return (if (backendHasUpdate) AppUpdateCheckOutcome.UpdateAvailable else AppUpdateCheckOutcome.UpToDate) to backendInfo
    }
}

object AppReleaseCatalog {
    /** Bundled release notes fallback when offline or before the first version check completes. */
    fun bundledReleases(
        currentVersionName: String = BuildConfig.VERSION_NAME,
        currentVersionCode: Int = BuildConfig.VERSION_CODE,
    ): List<AppReleaseNote> = listOf(
        AppReleaseNote(
            version = currentVersionName,
            versionCode = currentVersionCode,
            dateLabel = "Dec 12, 2026",
            summary = "Smoother ZunoAI Home orb transitions, multi-line chat typing, full-context Free Talk resume, and smarter Ideas suggestions.",
            highlights = listOf(
                AppReleaseHighlight(
                    category = ReleaseHighlightCategory.Improved,
                    title = "Seamless Home orb & voice transitions",
                    description = "Pressing the Home orb immediately morphs into the connecting state and smoothly transitions into your Zuno voice call when held.",
                ),
                AppReleaseHighlight(
                    category = ReleaseHighlightCategory.Improved,
                    title = "Multi-line chat keyboard",
                    description = "Press Enter on your keyboard to insert line breaks across every chat, and send messages only when you tap the Send button.",
                ),
                AppReleaseHighlight(
                    category = ReleaseHighlightCategory.Fixed,
                    title = "Free Talk resume with full context",
                    description = "Continuing a recent Free Talk session from the sidebar now opens your chat and Zuno Voice Orb while remembering your previous conversation.",
                ),
                AppReleaseHighlight(
                    category = ReleaseHighlightCategory.Improved,
                    title = "History-aware Ideas tips",
                    description = "Ideas now adapts to your recent conversation and offers natural greetings and icebreakers when starting a fresh chat.",
                ),
            ),
        ),
        AppReleaseNote(
            version = "1.0.19",
            versionCode = 21,
            dateLabel = "Dec 12, 2026",
            summary = "Clearer navigation across ZunoAI: Topics are now Courses, Chats is now Messages, and Free Talk & Notifications are cleaner.",
            highlights = listOf(
                AppReleaseHighlight(
                    category = ReleaseHighlightCategory.Improved,
                    title = "Topics are now Courses",
                    description = "Guided learning paths now use Courses consistently across the sidebar, library, and session screens.",
                ),
                AppReleaseHighlight(
                    category = ReleaseHighlightCategory.Improved,
                    title = "Chats is now Messages",
                    description = "Your messaging hub is now Messages with a unified All tab alongside AI Friends and People.",
                ),
                AppReleaseHighlight(
                    category = ReleaseHighlightCategory.Improved,
                    title = "Cleaner Free Talk & Notifications",
                    description = "Consistent Free Talk naming, a shorter New session button in the drawer, and a simpler Notifications header.",
                ),
            ),
        ),
        AppReleaseNote(
            version = "1.0.18",
            versionCode = 20,
            dateLabel = "Dec 11, 2026",
            summary = "Redesigned interactive Topic lessons guided by ZunoAI, smarter app-switch pause & replay, and cleaner discovery.",
            highlights = listOf(
                AppReleaseHighlight(
                    category = ReleaseHighlightCategory.New,
                    title = "Redesigned Topic sessions",
                    description = "Clearer step-by-step speaking, listening, and writing prompts led by ZunoAI so you always know what to do next.",
                ),
                AppReleaseHighlight(
                    category = ReleaseHighlightCategory.Improved,
                    title = "Smart pause & replay on app switch",
                    description = "Switching apps mid-lesson pauses automatically, and tapping Continue replays the current phrase so you never lose your place.",
                ),
                AppReleaseHighlight(
                    category = ReleaseHighlightCategory.Improved,
                    title = "Streamlined Topics & Roleplays browse",
                    description = "Cleaner full-width search and refined lesson detail cards for faster navigation.",
                ),
            ),
        ),
        AppReleaseNote(
            version = "1.0.17",
            versionCode = 19,
            dateLabel = "Dec 11, 2026",
            summary = "9 new global UI languages including Chinese & Arabic (with full RTL layout), plus rock-solid app language persistence.",
            highlights = listOf(
                AppReleaseHighlight(
                    category = ReleaseHighlightCategory.New,
                    title = "9 new global UI languages",
                    description = "Full app menus and notifications in Chinese, Hindi, Arabic, Russian, Indonesian, Japanese, Korean, Turkish, and Vietnamese.",
                ),
                AppReleaseHighlight(
                    category = ReleaseHighlightCategory.New,
                    title = "Right-to-left (RTL) layout for Arabic",
                    description = "Switching to Arabic now mirrors navigation, rows, and directional icons cleanly across the app.",
                ),
                AppReleaseHighlight(
                    category = ReleaseHighlightCategory.Fixed,
                    title = "App language now persists reliably",
                    description = "Your selected app language stays saved across restarts and Play Store installs, with accurate device-language matching on Android 13+.",
                ),
            ),
        ),
        AppReleaseNote(
            version = "1.0.16",
            versionCode = 18,
            dateLabel = "Dec 11, 2026",
            summary = "Native Google Play in-app updates, live What's New release history, and reliable update status checks.",
            highlights = listOf(
                AppReleaseHighlight(
                    category = ReleaseHighlightCategory.New,
                    title = "In-app Google Play updates",
                    description = "Update ZunoAI right from Settings → About with automatic detection for your Play track.",
                ),
                AppReleaseHighlight(
                    category = ReleaseHighlightCategory.Improved,
                    title = "Live What's New release notes",
                    description = "Always see the latest release highlights and version history directly from ZunoAI.",
                ),
                AppReleaseHighlight(
                    category = ReleaseHighlightCategory.Fixed,
                    title = "Accurate update check status",
                    description = "Clearly distinguishes connection issues from being up to date when checking for new versions.",
                ),
            ),
        ),
        AppReleaseNote(
            version = "1.0.15",
            versionCode = 17,
            dateLabel = "Dec 11, 2026",
            summary = "Clearer voice calls with noise cancellation, smarter turn detection, and voice note silence detection.",
            highlights = listOf(
                AppReleaseHighlight(
                    category = ReleaseHighlightCategory.New,
                    title = "Studio-grade noise cancellation",
                    description = "Background noise filtering and hardware echo cancellation keep your voice crisp in busy spaces.",
                ),
                AppReleaseHighlight(
                    category = ReleaseHighlightCategory.Improved,
                    title = "Smarter turn detection & audio routing",
                    description = "More natural pauses across all 20 languages, smoother speaker/headset switching, and synced mute states.",
                ),
                AppReleaseHighlight(
                    category = ReleaseHighlightCategory.Fixed,
                    title = "Voice note silence detection",
                    description = "Detects silent recordings locally and gives clear feedback when no speech is captured.",
                ),
            ),
        ),
        AppReleaseNote(
            version = "1.0.14",
            versionCode = 16,
            dateLabel = "Dec 11, 2026",
            summary = "Faster 500ms hold-to-call from Home, top-20 global languages, and consistent explanation language settings.",
            highlights = listOf(
                AppReleaseHighlight(
                    category = ReleaseHighlightCategory.Improved,
                    title = "Instant 500ms hold-to-call",
                    description = "Press and hold the Home voice orb for half a second to jump straight into a call.",
                ),
                AppReleaseHighlight(
                    category = ReleaseHighlightCategory.New,
                    title = "Top 20 global languages",
                    description = "Choose from 20 supported languages with dedicated ElevenLabs voices and per-language explanation settings.",
                ),
            ),
        ),
    )

    fun compareVersionNames(a: String, b: String): Int {
        val partsA = a.trim().removePrefix("v").split('.').map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val partsB = b.trim().removePrefix("v").split('.').map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val maxLen = maxOf(partsA.size, partsB.size)
        for (i in 0 until maxLen) {
            val va = partsA.getOrElse(i) { 0 }
            val vb = partsB.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }

    fun hasNewerVersion(
        currentVersionCode: Int,
        currentVersionName: String,
        latestVersionCode: Int,
        latestVersionName: String,
    ): Boolean = latestVersionCode > currentVersionCode || compareVersionNames(latestVersionName, currentVersionName) > 0
}

internal fun JSONObject.toAppUpdateInfoOrNull(
    currentVersionCode: Int = BuildConfig.VERSION_CODE,
    currentVersionName: String = BuildConfig.VERSION_NAME,
): AppUpdateInfo? {
    val latestVersion = optString("latestVersion").ifBlank { return null }
    val latestCode = optInt("latestVersionCode", currentVersionCode)
    val required = optBoolean("required", false) || optInt("minSupportedVersionCode", 0) > currentVersionCode
    val summary = optString("summary").ifBlank {
        "Faster voice replies, new roleplays, and reliability improvements."
    }
    val dateLabel = optString("releasedAtLabel").ifBlank { "Today" }
    val highlightsArr = optJSONArray("highlights")
    val highlights = if (highlightsArr != null) {
        List(highlightsArr.length()) { idx ->
            val obj = highlightsArr.optJSONObject(idx)
            val cat = when (obj?.optString("category")?.lowercase()) {
                "improved" -> ReleaseHighlightCategory.Improved
                "fixed" -> ReleaseHighlightCategory.Fixed
                else -> ReleaseHighlightCategory.New
            }
            AppReleaseHighlight(
                category = cat,
                title = obj?.optString("title").orEmpty(),
                description = obj?.optString("description").orEmpty(),
            )
        }.filter { it.title.isNotBlank() }
    } else {
        emptyList()
    }
    val note = AppReleaseNote(
        version = latestVersion,
        versionCode = latestCode,
        dateLabel = dateLabel,
        summary = summary,
        highlights = highlights.ifEmpty {
            AppReleaseCatalog.bundledReleases(currentVersionName, currentVersionCode).first().highlights
        },
    )
    val releasesArr = optJSONArray("releases")
    val parsedReleases = if (releasesArr != null) {
        List(releasesArr.length()) { idx ->
            val obj = releasesArr.optJSONObject(idx) ?: return@List null
            val ver = obj.optString("version").ifBlank { return@List null }
            val code = obj.optInt("versionCode", 0)
            val relHighlightsArr = obj.optJSONArray("highlights")
            val relHighlights = if (relHighlightsArr != null) {
                List(relHighlightsArr.length()) { hIdx ->
                    val hObj = relHighlightsArr.optJSONObject(hIdx)
                    val hCat = when (hObj?.optString("category")?.lowercase()) {
                        "improved" -> ReleaseHighlightCategory.Improved
                        "fixed" -> ReleaseHighlightCategory.Fixed
                        else -> ReleaseHighlightCategory.New
                    }
                    AppReleaseHighlight(
                        category = hCat,
                        title = hObj?.optString("title").orEmpty(),
                        description = hObj?.optString("description").orEmpty(),
                    )
                }.filter { it.title.isNotBlank() }
            } else {
                emptyList()
            }
            AppReleaseNote(
                version = ver,
                versionCode = code,
                dateLabel = obj.optString("dateLabel").ifBlank { "Today" },
                summary = obj.optString("summary").orEmpty(),
                highlights = relHighlights,
            )
        }.filterNotNull()
    } else {
        emptyList()
    }
    return AppUpdateInfo(
        latestVersion = latestVersion,
        latestVersionCode = latestCode,
        required = required,
        summary = summary,
        releaseNotes = note,
        storeUrl = optString("storeUrl").ifBlank { AppUpdateInfo.PLAY_STORE_HTTPS_URL },
        releases = parsedReleases,
    )
}

// ── System Notifications Center (`Home · 5a`, `Home · 5b`) ───────────────────

enum class NotificationFilter { All, Messages, Updates, Announcements }

enum class SystemNotificationKind {
    AppUpdate,
    UserMessage,
    LiveRoomInvite,
    Announcement,
    StreakMilestone,
    ScheduledSession,
}

data class SystemNotificationItem(
    val id: String,
    val kind: SystemNotificationKind,
    val filter: NotificationFilter,
    val title: String,
    val preview: String,
    val meta: String,
    val isToday: Boolean,
    val unread: Boolean,
    val timestampMillis: Long = 0L,
    val avatarInitial: String? = null,
    val avatarUrl: String? = null,
    val badgeText: String? = null,
    val pillText: String? = null,
    val actionLabel: String? = null,
    val peerConversationId: String? = null,
    val partnerId: String? = null,
    val roomId: String? = null,
    val scheduleId: String? = null,
    val releaseVersion: String? = null,
)

fun formatRelativeNotificationTime(
    timestampMillis: Long,
    nowMillis: Long = System.currentTimeMillis(),
    context: Context? = null,
): String {
    if (timestampMillis <= 0L) return context?.getString(R.string.notif_time_recently) ?: "Recently"
    val diffSec = ((nowMillis - timestampMillis) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60L -> context?.getString(R.string.notif_time_just_now) ?: "Just now"
        diffSec < 3600L -> {
            val mins = diffSec / 60L
            context?.getString(R.string.notif_time_minutes_ago, mins) ?: "${mins}m ago"
        }
        diffSec < 86_400L -> {
            val hours = diffSec / 3600L
            context?.getString(R.string.notif_time_hours_ago, hours) ?: "${hours}h ago"
        }
        diffSec < 7 * 86_400L -> {
            val days = diffSec / 86_400L
            context?.getString(R.string.notif_time_days_ago, days) ?: "${days}d ago"
        }
        else -> context?.getString(R.string.notif_time_earlier) ?: "Earlier"
    }
}

fun buildSystemNotificationItems(
    profile: Profile?,
    messagesOverview: MessagesOverview?,
    liveRooms: LiveRoomsBrowse?,
    schedules: List<Schedule>,
    appUpdateInfo: AppUpdateInfo?,
    pushNotifications: List<SystemNotificationItem>,
    readIds: Set<String>,
    nowMillis: Long = System.currentTimeMillis(),
    context: Context? = null,
): List<SystemNotificationItem> {
    val items = mutableListOf<SystemNotificationItem>()
    val seenIds = mutableSetOf<String>()

    fun s(resId: Int, fallback: String, vararg args: Any): String =
        context?.getString(resId, *args) ?: fallback

    fun addItem(item: SystemNotificationItem) {
        if (seenIds.add(item.id)) {
            items += item.copy(unread = item.unread && item.id !in readIds)
        }
    }

    // 1. App update hero item (when newer version is available)
    if (appUpdateInfo != null && appUpdateInfo.hasUpdate) {
        val ver = appUpdateInfo.latestVersion
        val todayLabel = s(R.string.notif_time_today, "Today")
        addItem(
            SystemNotificationItem(
                id = "app_update:${appUpdateInfo.latestVersionCode}",
                kind = SystemNotificationKind.AppUpdate,
                filter = NotificationFilter.Updates,
                title = s(R.string.notif_app_update_title, "ZunoAI $ver is ready to update.", ver),
                preview = appUpdateInfo.summary,
                meta = s(R.string.notif_app_update_meta, "App update · v$ver · $todayLabel", ver, todayLabel),
                isToday = true,
                unread = true,
                timestampMillis = nowMillis,
                badgeText = s(R.string.notif_app_update_badge, "ZunoAI $ver", ver),
                pillText = s(R.string.notif_app_update_whats_new, "What's new in v$ver", ver),
                actionLabel = s(R.string.notif_app_update_action, "Update"),
                releaseVersion = ver,
            ),
        )
    }

    // 2. Live incoming push events recorded during session
    pushNotifications.forEach { addItem(it) }

    // 3. Peer messages from unified chats overview
    messagesOverview?.conversations
        ?.filter { it.kind == UnifiedChatKind.Peer }
        ?.sortedByDescending { it.updatedAtMillis }
        ?.take(6)
        ?.forEach { chat ->
            val rel = formatRelativeNotificationTime(chat.updatedAtMillis, nowMillis, context)
            val ageMs = (nowMillis - chat.updatedAtMillis).coerceAtLeast(0L)
            addItem(
                SystemNotificationItem(
                    id = "peer_msg:${chat.peerConversationId ?: chat.id}",
                    kind = SystemNotificationKind.UserMessage,
                    filter = NotificationFilter.Messages,
                    title = s(R.string.notif_peer_msg_title, "${chat.title} sent you a message", chat.title),
                    preview = chat.snippet.ifBlank { s(R.string.notif_peer_msg_fallback, "Tap to reply in 1:1 chat") },
                    meta = s(R.string.notif_peer_msg_meta, "Message · $rel", rel),
                    isToday = ageMs < 86_400_000L,
                    unread = chat.unread,
                    timestampMillis = chat.updatedAtMillis,
                    avatarInitial = chat.avatarInitial,
                    avatarUrl = chat.avatarUrl,
                    peerConversationId = chat.peerConversationId ?: chat.id,
                    partnerId = chat.partnerId,
                ),
            )
        }

    // 4. Active live rooms / invites
    val activeRooms = buildList {
        liveRooms?.featured?.takeIf { it.isLive && it.members.isNotEmpty() }?.let { add(it) }
        liveRooms?.rooms?.filter { it.isLive || it.members.isNotEmpty() }?.forEach { add(it) }
    }.distinctBy { it.id }.take(3)

    activeRooms.forEach { room ->
        val host = room.hostName.ifBlank { "Zuno" }
        val activeCount = room.members.size.coerceAtLeast(1)
        val firstMember = room.members.firstOrNull { !it.isYou } ?: room.members.firstOrNull()
        addItem(
            SystemNotificationItem(
                id = "live_room:${room.id}",
                kind = SystemNotificationKind.LiveRoomInvite,
                filter = NotificationFilter.Messages,
                title = s(R.string.notif_live_room_title, "$host invited you to a room", host),
                preview = s(R.string.notif_live_room_preview, "${room.title} · $activeCount active", room.title, activeCount),
                meta = s(R.string.notif_live_room_meta, "Live room · Active now"),
                isToday = true,
                unread = true,
                timestampMillis = nowMillis - 15 * 60_000L,
                avatarInitial = firstMember?.initial ?: host.take(1).uppercase(),
                avatarUrl = firstMember?.imageUrl,
                roomId = room.id,
            ),
        )
    }

    // 5. Upcoming scheduled practice session
    schedules.filter { it.active }
        .minByOrNull { it.nextRunAtMillis ?: Long.MAX_VALUE }
        ?.let { next ->
            addItem(
                SystemNotificationItem(
                    id = "schedule:${next.id}",
                    kind = SystemNotificationKind.ScheduledSession,
                    filter = NotificationFilter.Updates,
                    title = s(R.string.notif_scheduled_title, "Scheduled · ${next.title}", next.title),
                    preview = next.meta.ifBlank { s(R.string.notif_scheduled_fallback, "Practice session reminder") },
                    meta = s(R.string.notif_scheduled_meta, "Scheduled · ${next.timeOfDay}", next.timeOfDay),
                    isToday = true,
                    unread = false,
                    timestampMillis = nowMillis - 2 * 3_600_000L,
                    scheduleId = next.id,
                ),
            )
        }

    // 6. Earlier product announcement (Zuno natural voice)
    addItem(
        SystemNotificationItem(
            id = "announcement:zuno_2_0",
            kind = SystemNotificationKind.Announcement,
            filter = NotificationFilter.Announcements,
            title = s(R.string.notif_announcement_zuno2_title, "Meet Zuno 2.0 natural voice"),
            preview = s(R.string.notif_announcement_zuno2_preview, "Richer accents & real-time pronunciation feedback across 35 languages."),
            meta = s(R.string.notif_announcement_meta, "Announcement · v${BuildConfig.VERSION_NAME}", BuildConfig.VERSION_NAME),
            isToday = false,
            unread = false,
            badgeText = "Zuno 2.0",
        ),
    )

    // 7. Streak milestone in Earlier
    val streak = profile?.stats?.streakDays ?: 0
    if (streak > 0) {
        val lang = profile?.language ?: LearningLanguages.Spanish
        val langName = if (context != null) lang.displayName(context) else lang.englishName
        val lvl = profile?.level ?: "B1"
        addItem(
            SystemNotificationItem(
                id = "milestone:streak_$streak",
                kind = SystemNotificationKind.StreakMilestone,
                filter = NotificationFilter.Updates,
                title = s(R.string.notif_streak_title, "$streak-day streak milestone", streak),
                preview = s(R.string.notif_streak_preview, "Keep your $langName $lvl streak going tonight.", langName, lvl),
                meta = s(R.string.notif_streak_meta, "Progress · Active streak"),
                isToday = false,
                unread = false,
            ),
        )
    }

    return items
}
