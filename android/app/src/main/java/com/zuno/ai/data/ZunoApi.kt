package com.zuno.ai.data

import android.content.Context
import androidx.annotation.StringRes
import com.zuno.ai.BuildConfig
import com.zuno.ai.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/** User-facing API failure. [unauthorized] means the session is gone and the user must sign in again. */
class ApiException(message: String, val unauthorized: Boolean = false) : Exception(message)

/** Client for the Zuno app API (`/api/...`), authenticated with the Better Auth bearer token. */
class ZunoApi(
    private val tokenProvider: () -> String?,
    baseUrl: String = BuildConfig.AUTH_BASE_URL,
    private val appContext: Context? = null,
) {
    private val apiUrl = "${baseUrl.trimEnd('/')}/api"

    private fun str(@StringRes id: Int, fallback: String, vararg args: Any): String =
        appContext?.let { AppLanguagePrefs.localizedContext(it).getString(id, *args) } ?: fallback

    private fun Request.Builder.withAcceptLanguage(): Request.Builder {
        val tag = appContext?.let { AppLanguagePrefs.activeLanguageTag(it) }
            ?: java.util.Locale.getDefault().toLanguageTag()
        return header("Accept-Language", tag)
    }

    suspend fun profile(): Profile = get("/me").toProfile()

    suspend fun progress(): ProgressOverview = get("/me/progress").toProgressOverview()

    suspend fun heartbeatPresence(status: String = "online") {
        send("POST", "/me/presence", JSONObject().put("status", status))
    }

    suspend fun communityLeague(): LeagueOverview = get("/community/league").toLeagueOverview()

    /** PATCH /me with any of: name, targetLanguage, nativeLanguage, level, accent and preference fields. */
    suspend fun updateProfile(fields: Map<String, Any>): Profile {
        val body = JSONObject()
        fields.forEach { (key, value) -> body.put(key, value) }
        return send("PATCH", "/me", body).toProfile()
    }

    suspend fun parseOnboardingTurn(
        step: String,
        answer: String,
        chips: List<String> = emptyList(),
        targetLanguage: String? = null,
        nativeLanguage: String? = null,
    ): OnboardingTurnResult {
        val body = JSONObject()
            .put("step", step)
            .put("answer", answer)
            .put("chips", JSONArray(chips))
        targetLanguage?.takeIf { it.isNotBlank() }?.let { body.put("targetLanguage", it) }
        nativeLanguage?.takeIf { it.isNotBlank() }?.let { body.put("nativeLanguage", it) }
        return send("POST", "/me/onboarding/turn", body).toOnboardingTurnResult()
    }

    suspend fun completeOnboarding(
        name: String?,
        targetLanguage: String,
        nativeLanguage: String,
        accent: String?,
        level: String,
        focus: String,
        interests: List<String>,
        goalNote: String?,
    ): OnboardingCompleteResult {
        val body = JSONObject()
            .put("targetLanguage", targetLanguage)
            .put("nativeLanguage", nativeLanguage)
            .put("level", level)
            .put("focus", focus)
            .put("interests", JSONArray(interests))
        name?.trim()?.takeIf { it.isNotEmpty() }?.let { body.put("name", it) }
        accent?.takeIf { it.isNotBlank() }?.let { body.put("accent", it) }
        goalNote?.trim()?.takeIf { it.isNotEmpty() }?.let { body.put("goalNote", it) }
        return send("POST", "/me/onboarding", body).toOnboardingCompleteResult()
    }

    suspend fun languages(): List<LearningLanguage> =
        execute(Request.Builder().url("$apiUrl/languages").withAcceptLanguage().get().build()).listOf("languages").map { it.toLearningLanguage() }

    suspend fun notificationPrefs(): NotificationPrefs = get("/me/notifications").getJSONObject("notifications").toNotificationPrefs()

    suspend fun updateNotificationPrefs(fields: Map<String, Any>): NotificationPrefs {
        val body = JSONObject()
        fields.forEach { (key, value) -> body.put(key, value) }
        return send("PATCH", "/me/notifications", body).getJSONObject("notifications").toNotificationPrefs()
    }

    /** Change photo: presigned upload, PUT the bytes, then confirm. Returns the new photo URL. */
    suspend fun uploadAvatar(file: java.io.File, mimeType: String): String? {
        val ticket = send("POST", "/me/avatar", JSONObject().put("mimeType", mimeType).put("sizeBytes", file.length()))
        val key = ticket.getString("key")
        withContext(Dispatchers.IO) {
            val request = Request.Builder().url(ticket.getString("uploadUrl")).put(file.asRequestBody(mimeType.toMediaType())).build()
            val response = try {
                uploadClient.newCall(request).execute()
            } catch (_: IOException) {
                throw ApiException(str(R.string.api_error_upload_connection, "Upload failed. Check your connection."))
            }
            response.use { if (!it.isSuccessful) throw ApiException(str(R.string.api_error_upload_code, "Upload failed (${it.code}).", it.code)) }
        }
        val user = send("POST", "/me/avatar/complete", JSONObject().put("key", key)).getJSONObject("user")
        return if (user.isNull("image")) null else user.optString("image")
    }

    suspend fun deleteAccount() {
        send("DELETE", "/me")
    }

    // Push devices

    suspend fun registerDevice(pushToken: String, timezone: String, appLanguage: String) {
        send(
            "POST",
            "/devices",
            JSONObject().put("pushToken", pushToken).put("platform", "android").put("timezone", timezone).put("appLanguage", appLanguage),
        )
    }

    suspend fun unregisterDevice(pushToken: String, token: String?) {
        val request = Request.Builder()
            .url("$apiUrl/devices/${java.net.URLEncoder.encode(pushToken, "UTF-8")}")
            .header("Authorization", "Bearer ${token ?: throw ApiException(str(R.string.api_error_not_signed_in, "Not signed in"), unauthorized = true)}")
            .withAcceptLanguage()
            .delete()
            .build()
        execute(request)
    }

    suspend fun recentSessions(): List<RecentSession> =
        get("/conversations/recent").listOf("sessions").map { it.toRecentSession() }

    // Topics

    suspend fun courses(): List<CourseSummary> = get("/courses").listOf("courses").map { it.toCourseSummary() }

    suspend fun createCourse(
        prompt: String,
        attachmentIds: List<String> = emptyList(),
        parts: List<String> = emptyList(),
        recommendationId: String? = null,
        draft: CourseDraft? = null,
    ): CourseDetail {
        val body = JSONObject()
            .put("prompt", prompt)
            .put("attachmentIds", JSONArray(attachmentIds))
            .put("parts", JSONArray(parts))
        recommendationId?.takeIf { it.isNotBlank() }?.let { body.put("recommendationId", it) }
        draft?.let { body.put("draft", it.toJson()) }
        return send("POST", "/courses", body).getJSONObject("course").toCourseDetail()
    }

    suspend fun discoverCourses(category: String = "all", query: String = "", level: String = "all"): DiscoverCoursesResult {
        val encodedQ = java.net.URLEncoder.encode(query, "UTF-8")
        val encodedCat = java.net.URLEncoder.encode(category, "UTF-8")
        val encodedLevel = java.net.URLEncoder.encode(level, "UTF-8")
        val json = get("/courses/discover?category=$encodedCat&q=$encodedQ&level=$encodedLevel")
        return DiscoverCoursesResult(
            official = json.listOf("official").map { it.toDiscoverCourse() },
            community = json.listOf("community").map { it.toDiscoverCourse() },
        )
    }

    suspend fun discoverCourse(idOrToken: String): DiscoverCourse {
        val encoded = java.net.URLEncoder.encode(idOrToken, "UTF-8")
        return get("/courses/discover/$encoded").getJSONObject("course").toDiscoverCourse()
    }

    suspend fun courseBuilderTurn(
        turns: List<Pair<String, String>>,
        attachmentIds: List<String> = emptyList(),
    ): CourseBuilderTurnResult {
        val turnsArray = JSONArray().apply {
            turns.forEach { (role, text) ->
                put(JSONObject().put("role", role).put("text", text))
            }
        }
        val body = JSONObject()
            .put("turns", turnsArray)
            .put("attachmentIds", JSONArray(attachmentIds))
        return send("POST", "/courses/builder/turn", body).toCourseBuilderTurnResult()
    }

    suspend fun saveCourse(id: String): CourseDetail =
        send("POST", "/courses/$id/save").getJSONObject("course").toCourseDetail()

    suspend fun setCoursePinned(id: String, pinned: Boolean): CourseDetail =
        send("PATCH", "/courses/$id", JSONObject().put("pinned", pinned)).getJSONObject("course").toCourseDetail()

    suspend fun updateCourse(id: String, title: String? = null, category: String? = null): CourseDetail {
        val body = JSONObject()
        title?.takeIf { it.isNotBlank() }?.let { body.put("title", it.trim()) }
        category?.takeIf { it.isNotBlank() }?.let { body.put("category", it) }
        return send("PATCH", "/courses/$id", body).getJSONObject("course").toCourseDetail()
    }

    suspend fun setCourseShare(id: String, public: Boolean): CourseShareResult =
        send("PUT", "/courses/$id/share", JSONObject().put("visibility", if (public) "public" else "private")).let {
            CourseShareResult(
                public = it.optString("visibility") == "public",
                shareUrl = if (it.isNull("shareUrl")) null else it.optString("shareUrl"),
                learnersCount = it.optInt("learnersCount", 0),
                course = it.getJSONObject("course").toCourseDetail(),
            )
        }

    suspend fun reportCourse(id: String, reason: ReportReason, details: String) {
        val body = JSONObject().put("reason", reason.code)
        if (details.isNotBlank()) body.put("details", details.trim())
        send("POST", "/courses/$id/report", body)
    }

    /** Sub-topics found in learning material, for the learner to include or skip. */
    suspend fun analyzeMaterial(prompt: String, attachmentIds: List<String>): List<MaterialPart> =
        send(
            "POST",
            "/courses/analyze",
            JSONObject().put("prompt", prompt).put("attachmentIds", JSONArray(attachmentIds)),
        ).listOf("parts").map { MaterialPart(it.optString("label"), it.optBoolean("suggested")) }

    suspend fun course(id: String): CourseDetail = get("/courses/$id").getJSONObject("course").toCourseDetail()

    suspend fun deleteCourse(id: String) {
        send("DELETE", "/courses/$id")
    }

    suspend fun resetCourse(id: String): CourseDetail =
        send("POST", "/courses/$id/reset").getJSONObject("course").toCourseDetail()

    suspend fun startLessonSession(
        lessonId: String,
        quietMode: Boolean = false,
        resume: Boolean = true,
        startFresh: Boolean = false,
    ): LessonSessionTicket =
        send(
            "POST",
            "/lessons/$lessonId/session",
            JSONObject()
                .put("quietMode", quietMode)
                .put("resume", resume)
                .put("startFresh", startFresh),
        ).toLessonSessionTicket()

    suspend fun saveLessonCheckpoint(
        lessonId: String,
        conversationId: String?,
        stage: String,
        stageNumber: Int,
        totalStages: Int,
        stageLabel: String,
        progressPct: Int,
        elapsedSec: Int,
        quietMode: Boolean,
    ): CourseDetail? {
        val body = JSONObject().apply {
            conversationId?.let { put("conversationId", it) }
            put("status", "paused")
            put("stage", stage)
            put("stageNumber", stageNumber)
            put("totalStages", totalStages)
            put("stageLabel", stageLabel)
            put("progressPct", progressPct)
            put("elapsedSec", elapsedSec)
            put("quietMode", quietMode)
        }
        val json = send("PUT", "/lessons/$lessonId/checkpoint", body)
        return json.optJSONObject("course")?.toCourseDetail()
    }

    suspend fun dismissKeyboardTip() {
        send("PATCH", "/me", JSONObject().put("keyboardTipDismissed", true))
    }

    suspend fun completeLessonEvaluation(
        lessonId: String,
        conversationId: String?,
        evaluation: LessonEvaluation,
    ): CompleteLessonResult {
        val json = send("POST", "/lessons/$lessonId/complete", evaluation.toRequestBody(conversationId))
        val nextId = if (json.isNull("nextLessonId")) null else json.optString("nextLessonId").takeIf { it.isNotBlank() }
        val savedEval = json.getJSONObject("evaluation").toLessonEvaluation(lessonId)
        val topicDetail = json.optJSONObject("course")?.toCourseDetail()
        return CompleteLessonResult(savedEval, topicDetail, nextId)
    }

    suspend fun lessonEvaluation(lessonId: String): LessonEvaluation {
        val json = get("/lessons/$lessonId/evaluation")
        return json.getJSONObject("evaluation").toLessonEvaluation(lessonId)
    }

    suspend fun ttsPreview(
        text: String,
        language: String? = null,
        nativeLanguage: String? = null,
        defaultLanguage: String? = null,
        voiceKey: String? = null,
        slow: Boolean = false,
    ): ByteArray =
        withContext(Dispatchers.IO) {
            val body = JSONObject().put("text", text).put("slow", slow)
            language?.takeIf { it.isNotBlank() }?.let { body.put("language", it) }
            nativeLanguage?.takeIf { it.isNotBlank() }?.let { body.put("nativeLanguage", it) }
            defaultLanguage?.takeIf { it.isNotBlank() }?.let { body.put("defaultLanguage", it) }
            voiceKey?.takeIf { it.isNotBlank() }?.let { vk ->
                if (vk in TutorIds) body.put("tutorId", vk) else body.put("tutorVoice", vk)
            }
            val req = request("/tts/preview").post(body.toString().toRequestBody(JSON)).build()
            val response = try {
                client.newCall(req).execute()
            } catch (_: IOException) {
                throw ApiException(str(R.string.api_error_connection, "Can't reach Zuno. Check your connection and try again."))
            }
            response.use {
                when {
                    it.code == 401 -> throw ApiException(str(R.string.api_error_session_expired, "Your session has expired. Please sign in again."), unauthorized = true)
                    !it.isSuccessful -> throw ApiException(str(R.string.api_error_voice_preview_unavailable, "Voice preview unavailable (${it.code}).", it.code))
                    else -> it.body?.bytes() ?: ByteArray(0)
                }
            }
        }

    suspend fun ttsFriendSample(tutorId: String): ByteArray =
        withContext(Dispatchers.IO) {
            val body = JSONObject().put("tutorId", tutorId)
            val req = request("/tts/friend-sample").post(body.toString().toRequestBody(JSON)).build()
            val response = try {
                client.newCall(req).execute()
            } catch (_: IOException) {
                throw ApiException(str(R.string.api_error_connection, "Can't reach Zuno. Check your connection and try again."))
            }
            response.use {
                when {
                    it.code == 401 -> throw ApiException(str(R.string.api_error_session_expired, "Your session has expired. Please sign in again."), unauthorized = true)
                    !it.isSuccessful -> throw ApiException(str(R.string.api_error_voice_sample_unavailable, "Voice sample unavailable (${it.code}).", it.code))
                    else -> it.body?.bytes() ?: ByteArray(0)
                }
            }
        }

    // Roleplays

    suspend fun roleplays(): List<Roleplay> = get("/roleplays").listOf("roleplays").map { it.toRoleplay() }

    suspend fun roleplay(id: String): Roleplay = get("/roleplays/$id").getJSONObject("roleplay").toRoleplay()

    suspend fun discoverRoleplays(category: String = "all", query: String = "", level: String = "all"): DiscoverRoleplaysResult {
        val encodedQ = java.net.URLEncoder.encode(query, "UTF-8")
        val encodedCat = java.net.URLEncoder.encode(category, "UTF-8")
        val encodedLevel = java.net.URLEncoder.encode(level, "UTF-8")
        val json = get("/roleplays/discover?category=$encodedCat&q=$encodedQ&level=$encodedLevel")
        return DiscoverRoleplaysResult(
            official = json.listOf("official").map { it.toDiscoverRoleplay() },
            community = json.listOf("community").map { it.toDiscoverRoleplay() },
        )
    }

    suspend fun discoverRoleplay(idOrToken: String): DiscoverRoleplay {
        val encoded = java.net.URLEncoder.encode(idOrToken, "UTF-8")
        return get("/roleplays/discover/$encoded").getJSONObject("roleplay").toDiscoverRoleplay()
    }

    suspend fun roleplayBuilderTurn(
        turns: List<Pair<String, String>>,
        attachmentIds: List<String> = emptyList(),
    ): RoleplayBuilderTurnResult {
        val turnsArray = JSONArray().apply {
            turns.forEach { (role, text) ->
                put(JSONObject().put("role", role).put("text", text))
            }
        }
        val body = JSONObject()
            .put("turns", turnsArray)
            .put("attachmentIds", JSONArray(attachmentIds))
        return send("POST", "/roleplays/builder/turn", body).toRoleplayBuilderTurnResult()
    }

    suspend fun createRoleplay(scenario: String, userRole: String, aiRole: String): ConversationThread {
        val body = JSONObject().put("scenario", scenario)
        if (userRole.isNotBlank()) body.put("userRole", userRole)
        if (aiRole.isNotBlank()) body.put("aiRole", aiRole)
        return send("POST", "/roleplays", body).toThread()
    }

    suspend fun createRoleplayDraft(
        scenario: String,
        draft: RoleplayDraft? = null,
        attachmentIds: List<String> = emptyList(),
    ): Roleplay {
        val body = JSONObject()
            .put("scenario", scenario)
            .put("attachmentIds", JSONArray(attachmentIds))
            .put("skipInitialRun", true)
        draft?.let { body.put("draft", it.toJson()) }
        return send("POST", "/roleplays", body).getJSONObject("roleplay").toRoleplay()
    }

    suspend fun saveRoleplay(id: String): Roleplay =
        send("POST", "/roleplays/$id/save").getJSONObject("roleplay").toRoleplay()

    suspend fun setRoleplayPinned(id: String, pinned: Boolean): Roleplay =
        send("PATCH", "/roleplays/$id", JSONObject().put("pinned", pinned)).getJSONObject("roleplay").toRoleplay()

    suspend fun updateRoleplay(
        id: String,
        title: String? = null,
        category: String? = null,
        userRole: String? = null,
        aiRole: String? = null,
    ): Roleplay {
        val body = JSONObject()
        title?.takeIf { it.isNotBlank() }?.let { body.put("title", it.trim()) }
        category?.takeIf { it.isNotBlank() }?.let { body.put("category", it) }
        userRole?.takeIf { it.isNotBlank() }?.let { body.put("userRole", it.trim()) }
        aiRole?.takeIf { it.isNotBlank() }?.let { body.put("aiRole", it.trim()) }
        return send("PATCH", "/roleplays/$id", body).getJSONObject("roleplay").toRoleplay()
    }

    suspend fun setRoleplayShare(id: String, public: Boolean): RoleplayShareResult =
        send("PUT", "/roleplays/$id/share", JSONObject().put("visibility", if (public) "public" else "private")).let {
            RoleplayShareResult(
                public = it.optString("visibility") == "public",
                shareUrl = if (it.isNull("shareUrl")) null else it.optString("shareUrl"),
                practicedCount = it.optInt("practicedCount", 0),
                roleplay = it.getJSONObject("roleplay").toRoleplay(),
            )
        }

    suspend fun reportRoleplay(id: String, reason: ReportReason, details: String) {
        val body = JSONObject().put("reason", reason.code)
        if (details.isNotBlank()) body.put("details", details.trim())
        send("POST", "/roleplays/$id/report", body)
    }

    suspend fun openRoleplay(id: String): ConversationThread = send("POST", "/roleplays/$id/open").toThread()

    suspend fun restartRoleplay(id: String): ConversationThread = send("POST", "/roleplays/$id/restart").toThread()

    suspend fun startRoleplaySession(id: String, restart: Boolean = false): RoleplaySessionTicket =
        send("POST", "/roleplays/$id/session", JSONObject().put("restart", restart)).toRoleplaySessionTicket()

    suspend fun deleteRoleplay(id: String) {
        send("DELETE", "/roleplays/$id")
    }

    // Conversations

    suspend fun createFreeTalk(
        id: String? = null,
        levelCheck: Boolean = false,
        tutorId: String? = null,
    ): ConversationThread {
        val body = JSONObject()
            .put("levelCheck", levelCheck)
        if (!id.isNullOrBlank()) body.put("id", id)
        if (!tutorId.isNullOrBlank()) body.put("tutorId", tutorId)
        return send("POST", "/conversations", body).toThread()
    }

    suspend fun renameConversation(id: String, title: String): Conversation =
        send("PATCH", "/conversations/$id", JSONObject().put("title", title)).getJSONObject("conversation").toConversation()

    suspend fun setPinned(id: String, pinned: Boolean): Conversation =
        send("PATCH", "/conversations/$id", JSONObject().put("pinned", pinned)).getJSONObject("conversation").toConversation()

    suspend fun setShare(id: String, public: Boolean): ShareResult =
        send("PUT", "/conversations/$id/share", JSONObject().put("visibility", if (public) "public" else "private")).let {
            ShareResult(it.optString("visibility") == "public", if (it.isNull("shareUrl")) null else it.optString("shareUrl"))
        }

    suspend fun reportConversation(id: String, reason: ReportReason, details: String) {
        val body = JSONObject().put("reason", reason.code)
        if (details.isNotBlank()) body.put("details", details.trim())
        send("POST", "/conversations/$id/report", body)
    }

    /** "Remind me to continue" on the server (push). Returns the reminder id. */
    suspend fun createReminder(conversationId: String, atMillis: Long): String =
        send("POST", "/conversations/$conversationId/reminders", JSONObject().put("remindAt", java.time.Instant.ofEpochMilli(atMillis).toString()))
            .getString("id")

    suspend fun cancelReminder(id: String) {
        send("DELETE", "/reminders/$id")
    }

    // Schedules

    suspend fun schedules(): List<Schedule> = get("/schedules").listOf("schedules").map { it.toSchedule() }

    suspend fun scheduleTargets(): ScheduleTargets = get("/schedules/targets").toScheduleTargets()

    suspend fun createSchedule(draft: ScheduleDraft): Schedule =
        send("POST", "/schedules", draft.toJson(includeTarget = true)).getJSONObject("schedule").toSchedule()

    suspend fun updateSchedule(id: String, draft: ScheduleDraft): Schedule =
        send("PATCH", "/schedules/$id", draft.toJson(includeTarget = false)).getJSONObject("schedule").toSchedule()

    suspend fun deleteSchedule(id: String) {
        send("DELETE", "/schedules/$id")
    }

    suspend fun skipNextSchedule(id: String): Schedule =
        send("POST", "/schedules/$id/skip-next").getJSONObject("schedule").toSchedule()

    suspend fun snoozeSchedule(id: String, minutes: Int = 10) {
        send("POST", "/schedules/$id/snooze", JSONObject().put("minutes", minutes))
    }

    suspend fun startSchedule(id: String): ConversationThread = send("POST", "/schedules/$id/start").toThread()

    private fun ScheduleDraft.toJson(includeTarget: Boolean): JSONObject {
        val body = JSONObject()
        if (includeTarget) {
            body.put("targetKind", if (isRoleplay) "roleplay" else "course")
            body.put(if (isRoleplay) "roleplayId" else "courseId", targetId)
        }
        body.put("repeat", repeat.code)
            .put("timeOfDay", timeOfDay)
            .put("timezone", timezone)
            .put("durationMin", durationMin)
            .put("active", active)
            .put("remindBeforeMin", remindBeforeMin ?: JSONObject.NULL)
            .put("notifyEmail", notifyEmail)
        when (repeat) {
            ScheduleRepeat.Once -> body.put("date", date)
            ScheduleRepeat.Weekly -> body.put("weekdays", JSONArray(weekdays))
            ScheduleRepeat.Monthly -> body.put("monthDay", monthDay)
            else -> Unit
        }
        return body
    }

    suspend fun conversation(id: String): ConversationThread = get("/conversations/$id").toThread()

    suspend fun deleteConversation(id: String) {
        send("DELETE", "/conversations/$id")
    }

    suspend fun sendMessage(
        conversationId: String,
        text: String,
        viaVoice: Boolean = false,
        attachmentIds: List<String> = emptyList(),
        createIfMissing: Boolean = false,
        tutorId: String? = null,
    ): SendResult {
        val body = JSONObject()
            .put("text", text)
            .put("viaVoice", viaVoice)
            .put("attachmentIds", JSONArray(attachmentIds))
        if (createIfMissing) {
            val createObj = JSONObject()
            if (!tutorId.isNullOrBlank()) createObj.put("tutorId", tutorId) else createObj.put("tutorId", JSONObject.NULL)
            body.put("createIfMissing", createObj)
        }
        return send(
            "POST",
            "/conversations/$conversationId/messages",
            body,
        ).toSendResult()
    }

    // Attachments: create → PUT bytes to R2 → complete → poll until ready

    suspend fun createUpload(file: PreparedFile): UploadTicket {
        val body = JSONObject()
            .put("fileName", file.name)
            .put("mimeType", file.mimeType)
            .put("sizeBytes", file.file.length())
        file.width?.let { body.put("width", it) }
        file.height?.let { body.put("height", it) }
        return send("POST", "/attachments", body).toUploadTicket()
    }

    /** Streams [file] straight to the presigned R2 URL, reporting progress in 0..1. */
    suspend fun uploadToStorage(ticket: UploadTicket, file: PreparedFile, onProgress: (Float) -> Unit) =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url(ticket.uploadUrl)
                .put(ProgressRequestBody(file.file, file.mimeType.toMediaType(), onProgress))
                .build()
            val response = try {
                uploadClient.newCall(request).execute()
            } catch (e: IOException) {
                if (e is java.io.InterruptedIOException && !currentCoroutineContext().isActive) throw e
                throw ApiException(str(R.string.api_error_upload_connection, "Upload failed. Check your connection."))
            }
            response.use { if (!it.isSuccessful) throw ApiException(str(R.string.api_error_upload_code, "Upload failed (${it.code}).", it.code)) }
        }

    /** Shares an article or YouTube link; the server reads it in the background like a file. */
    suspend fun createLink(url: String): Attachment =
        send("POST", "/attachments/link", JSONObject().put("url", url)).getJSONObject("attachment").toAttachment()

    suspend fun completeUpload(id: String): Attachment =
        send("POST", "/attachments/$id/complete").getJSONObject("attachment").toAttachment()

    suspend fun attachment(id: String): Attachment = get("/attachments/$id").getJSONObject("attachment").toAttachment()

    suspend fun deleteAttachment(id: String) {
        send("DELETE", "/attachments/$id")
    }

    suspend fun saveTranscript(conversationId: String, turns: List<Pair<Boolean, String>>): List<Message> {
        val array = JSONArray()
        turns.forEach { (isUser, text) ->
            array.put(JSONObject().put("role", if (isUser) "user" else "assistant").put("text", text))
        }
        return send("POST", "/conversations/$conversationId/transcript", JSONObject().put("turns", array))
            .listOf("messages").map { it.toMessage() }
    }

    suspend fun saveCallSummary(
        conversationId: String,
        durationSec: Int,
        isVideo: Boolean,
        turns: List<Pair<Boolean, String>> = emptyList(),
    ): CallSummarySaveResult {
        val body = JSONObject()
            .put("durationSec", durationSec)
            .put("isVideo", isVideo)
        if (turns.isNotEmpty()) {
            val array = JSONArray()
            turns.forEach { (isUser, text) ->
                array.put(JSONObject().put("role", if (isUser) "user" else "assistant").put("text", text))
            }
            body.put("turns", array)
        }
        val res = send("POST", "/conversations/$conversationId/call-summary", body)
        val title = if (res.isNull("title")) null else res.optString("title").takeIf { it.isNotBlank() }
        val followUp = res.optJSONObject("followUpMessage")?.toMessage()
        return CallSummarySaveResult(
            summaryMessage = res.getJSONObject("message").toMessage(),
            followUpMessage = followUp,
            title = title,
        )
    }

    suspend fun sendVoiceNote(
        conversationId: String,
        audioFile: File,
        durationSec: Int,
        waveform: List<Float>,
        targetWord: String? = null,
        pronunciationCue: String? = null,
        createIfMissing: Boolean = false,
        tutorId: String? = null,
    ): VoiceNoteUploadResult {
        val builder = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart(
                "audio",
                audioFile.name,
                audioFile.asRequestBody("audio/mp4".toMediaType()),
            )
            .addFormDataPart("durationSec", durationSec.toString())
            .addFormDataPart("waveform", JSONArray(waveform.map { it.toDouble() }).toString())
        targetWord?.takeIf { it.isNotBlank() }?.let { builder.addFormDataPart("targetWord", it) }
        pronunciationCue?.takeIf { it.isNotBlank() }?.let { builder.addFormDataPart("pronunciationCue", it) }
        if (createIfMissing) {
            builder.addFormDataPart("createIfMissing", "true")
            tutorId?.takeIf { it.isNotBlank() }?.let { builder.addFormDataPart("tutorId", it) }
        }
        val res = execute(request("/conversations/$conversationId/voice-note").post(builder.build()).build())
        return VoiceNoteUploadResult(
            userMessage = res.getJSONObject("userMessage").toMessage(),
            score = res.optInt("score", 0),
            passed = res.optBoolean("passed", false),
            conversation = res.optJSONObject("conversation")?.toConversation(),
        )
    }

    // Unified Chats, Peer Messaging & 1:1 Call Rooms

    suspend fun messagesOverview(): MessagesOverview = get("/messages/overview").toMessagesOverview()

    suspend fun setOpenToSpeak(openToSpeak: Boolean): Boolean =
        send("PATCH", "/messages/open-to-speak", JSONObject().put("openToSpeak", openToSpeak)).optBoolean("openToSpeak", openToSpeak)

    suspend fun addPartner(partnerId: String) {
        send("POST", "/messages/partners/$partnerId")
    }

    suspend fun removePartner(partnerId: String) {
        send("DELETE", "/messages/partners/$partnerId")
    }

    suspend fun openPeerChat(partnerId: String): PeerConversationThread =
        send("POST", "/messages/people/$partnerId/open").toPeerConversationThread()

    suspend fun peerChat(conversationId: String): PeerConversationThread =
        get("/messages/people/$conversationId").toPeerConversationThread()

    suspend fun markPeerChatRead(conversationId: String) {
        send("POST", "/messages/people/$conversationId/read")
    }

    suspend fun sendPeerMessage(
        conversationId: String,
        text: String,
        attachmentIds: List<String> = emptyList(),
    ): PeerMessage {
        val body = JSONObject().put("text", text)
        if (attachmentIds.isNotEmpty()) {
            body.put("attachmentIds", JSONArray(attachmentIds))
        }
        return send("POST", "/messages/people/$conversationId/messages", body)
            .getJSONObject("message")
            .toPeerMessage()
    }

    suspend fun sendPeerVoiceNote(
        conversationId: String,
        audioFile: File,
        durationSec: Int,
        waveform: List<Float>,
    ): PeerMessage {
        val builder = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart(
                "audio",
                audioFile.name,
                audioFile.asRequestBody("audio/mp4".toMediaType()),
            )
            .addFormDataPart("durationSec", durationSec.toString())
            .addFormDataPart("waveform", JSONArray(waveform.map { it.toDouble() }).toString())
        val res = execute(request("/messages/people/$conversationId/voice-note").post(builder.build()).build())
        return res.getJSONObject("message").toPeerMessage()
    }

    suspend fun translatePeerMessage(conversationId: String, messageId: String): String =
        send("POST", "/messages/people/$conversationId/messages/$messageId/translate")
            .optString("translation")
            .trim()

    suspend fun mutePeerChat(conversationId: String, muted: Boolean): Boolean =
        send("PATCH", "/messages/people/$conversationId", JSONObject().put("muted", muted)).optBoolean("muted", muted)

    suspend fun reportPeerUser(
        conversationId: String,
        reason: String,
        details: String,
        alsoBlock: Boolean = false,
    ): Boolean {
        val body = JSONObject()
            .put("reason", reason)
            .put("alsoBlock", alsoBlock)
        if (details.isNotBlank()) body.put("details", details.trim())
        return send("POST", "/messages/people/$conversationId/report", body).optBoolean("blocked", alsoBlock)
    }

    suspend fun deletePeerChat(conversationId: String) {
        send("DELETE", "/messages/people/$conversationId")
    }

    suspend fun startPeerCall(conversationId: String, cameraEnabled: Boolean = false): StartPeerCallResult =
        send("POST", "/messages/people/$conversationId/call", JSONObject().put("cameraEnabled", cameraEnabled))
            .toStartPeerCallResult()

    suspend fun joinPeerCall(callId: String): JoinPeerCallResult =
        send("POST", "/messages/calls/$callId/join").toJoinPeerCallResult()

    suspend fun declinePeerCall(callId: String): PeerCallRoom =
        send("POST", "/messages/calls/$callId/decline").getJSONObject("call").toPeerCallRoom()

    suspend fun pingPeerCall(callId: String) {
        send("POST", "/messages/calls/$callId/ping")
    }

    suspend fun endPeerCall(callId: String, durationSec: Int, isVideo: Boolean): PeerMessage =
        send(
            "POST",
            "/messages/calls/$callId/end",
            JSONObject().put("durationSec", durationSec).put("isVideo", isVideo),
        ).getJSONObject("summaryMessage").toPeerMessage()

    suspend fun coachPrompts(
        mode: String? = null,
        targetLanguage: String? = null,
        contextLabel: String? = null,
        partnerName: String? = null,
        lastLine: String? = null,
        tutorId: String? = null,
        recentMessages: List<Pair<Boolean, String>> = emptyList(),
    ): CoachPrompts {
        val body = JSONObject()
        mode?.takeIf { it.isNotBlank() }?.let { body.put("mode", it) }
        tutorId?.takeIf { it.isNotBlank() }?.let { body.put("tutorId", it) }
        targetLanguage?.takeIf { it.isNotBlank() }?.let { body.put("targetLanguage", it) }
        contextLabel?.takeIf { it.isNotBlank() }?.let { body.put("contextLabel", it) }
        partnerName?.takeIf { it.isNotBlank() }?.let { body.put("partnerName", it) }
        lastLine?.takeIf { it.isNotBlank() }?.let { body.put("lastLine", it) }
        if (recentMessages.isNotEmpty()) {
            val array = JSONArray()
            recentMessages.takeLast(10).forEach { (isUser, rawText) ->
                val cleaned = rawText.trim().take(300)
                if (cleaned.isNotEmpty()) {
                    array.put(
                        JSONObject()
                            .put("role", if (isUser) "user" else "other")
                            .put("text", cleaned),
                    )
                }
            }
            if (array.length() > 0) body.put("recentMessages", array)
        }
        return send("POST", "/messages/coach-prompts", body).toCoachPrompts()
    }

    suspend fun explain(messageId: String): String =
        send("POST", "/messages/$messageId/explain").optString("explanation")

    suspend fun explainDetailed(messageId: String): ExplainMessageResult {
        val res = send("POST", "/messages/$messageId/explain")
        return ExplainMessageResult(
            explanation = res.optString("explanation"),
            structured = res.optJSONObject("structured")?.toStructuredExplanation(),
        )
    }

    suspend fun translateMessage(messageId: String): String =
        send("POST", "/messages/$messageId/translate").optString("translation").trim()

    suspend fun typingHint(
        text: String,
        lastMessage: String? = null,
        isAiFriend: Boolean = false,
    ): TypingHintResult {
        val body = JSONObject().put("text", text)
        lastMessage?.takeIf { it.isNotBlank() }?.let { body.put("lastMessage", it) }
        if (isAiFriend) body.put("isAiFriend", true)
        return send("POST", "/tutor/hint", body).toTypingHintResult()
    }

    // Account Privacy, Avatar Removal & Data Export

    suspend fun deleteAvatar() {
        send("DELETE", "/me/avatar")
    }

    suspend fun privacySettings(): PrivacySettings =
        get("/me/privacy").getJSONObject("privacy").toPrivacySettings()

    suspend fun updatePrivacySettings(
        openToSpeak: Boolean? = null,
        allowCallInvites: Boolean? = null,
        whoCanMessage: String? = null,
    ): PrivacySettings {
        val body = JSONObject()
        openToSpeak?.let { body.put("openToSpeak", it) }
        allowCallInvites?.let { body.put("allowCallInvites", it) }
        whoCanMessage?.let { body.put("whoCanMessage", it) }
        return send("PATCH", "/me/privacy", body).getJSONObject("privacy").toPrivacySettings()
    }

    suspend fun unblockLearner(userId: String) {
        send("DELETE", "/me/blocked/$userId")
    }

    suspend fun requestDataExport(): String =
        send("POST", "/me/export").optString("email")

    // 12 · Vocabulary SRS Library

    suspend fun vocabulary(): VocabLibrary = get("/vocabulary").toVocabLibrary()

    suspend fun lookupVocabWord(
        word: String,
        sentenceContext: String? = null,
        language: String? = null,
    ): WordLookupResult {
        val body = JSONObject().put("word", word.trim())
        sentenceContext?.takeIf { it.isNotBlank() }?.let { body.put("sentenceContext", it.trim()) }
        language?.takeIf { it.isNotBlank() }?.let { body.put("language", it.trim()) }
        return send("POST", "/vocabulary/lookup", body).toWordLookupResult()
    }

    suspend fun previewVocabPhrase(phrase: String, contextNote: String? = null): VocabPreview {
        val body = JSONObject().put("phrase", phrase.trim())
        contextNote?.takeIf { it.isNotBlank() }?.let { body.put("contextNote", it.trim()) }
        return send("POST", "/vocabulary/preview", body).toVocabPreview()
    }

    suspend fun addVocabPhrase(
        phrase: String,
        translation: String? = null,
        source: String? = null,
        contextNote: String? = null,
    ): VocabPhrase {
        val body = JSONObject().put("phrase", phrase.trim())
        translation?.takeIf { it.isNotBlank() }?.let { body.put("translation", it.trim()) }
        source?.takeIf { it.isNotBlank() }?.let { body.put("source", it.trim()) }
        contextNote?.takeIf { it.isNotBlank() }?.let { body.put("contextNote", it.trim()) }
        return send("POST", "/vocabulary", body).getJSONObject("phrase").toVocabPhrase()
    }

    suspend fun updateVocabPhrase(
        id: String,
        phrase: String? = null,
        translation: String? = null,
        contextNote: String? = null,
    ): VocabPhrase {
        val body = JSONObject()
        phrase?.takeIf { it.isNotBlank() }?.let { body.put("phrase", it.trim()) }
        translation?.takeIf { it.isNotBlank() }?.let { body.put("translation", it.trim()) }
        if (contextNote != null) body.put("contextNote", contextNote.trim().ifBlank { JSONObject.NULL })
        return send("PATCH", "/vocabulary/$id", body).getJSONObject("phrase").toVocabPhrase()
    }

    suspend fun reviewVocabPhrase(id: String, passed: Boolean): VocabPhrase =
        send("POST", "/vocabulary/$id/review", JSONObject().put("passed", passed))
            .getJSONObject("phrase")
            .toVocabPhrase()

    suspend fun captureVocabPhrases(phrases: List<Triple<String, String?, String?>>): List<VocabPhrase> {
        val array = JSONArray().apply {
            phrases.forEach { (phrase, translation, source) ->
                put(
                    JSONObject().apply {
                        put("phrase", phrase.trim())
                        translation?.takeIf { it.isNotBlank() }?.let { put("translation", it.trim()) }
                        source?.takeIf { it.isNotBlank() }?.let { put("source", it.trim()) }
                    },
                )
            }
        }
        return send("POST", "/vocabulary/capture", JSONObject().put("phrases", array))
            .listOf("phrases")
            .map { it.toVocabPhrase() }
    }

    suspend fun extractCallVocab(
        turns: List<Pair<Boolean, String>>,
        tutorName: String? = null,
    ): List<Triple<String, String, String>> {
        val array = JSONArray().apply {
            turns.forEach { (isUser, text) ->
                put(JSONObject().put("isUser", isUser).put("text", text.trim()))
            }
        }
        val body = JSONObject().put("turns", array)
        tutorName?.takeIf { it.isNotBlank() }?.let { body.put("tutorName", it.trim()) }
        return send("POST", "/vocabulary/extract", body)
            .listOf("phrases")
            .mapNotNull { item ->
                val phrase = item.optString("phrase").trim()
                if (phrase.isBlank()) return@mapNotNull null
                val translation = item.optString("translation").trim()
                val tag = item.optString("tag").trim().ifBlank { str(R.string.vocab_tag_from_this_call, "From this call") }
                Triple(phrase, translation, tag)
            }
    }

    suspend fun deleteVocabPhrase(id: String) {
        send("DELETE", "/vocabulary/$id")
    }

    // 15 · Live Rooms

    suspend fun liveRooms(): LiveRoomsBrowse = get("/live-rooms").toLiveRoomsBrowse()

    suspend fun createLiveRoom(
        title: String,
        language: String,
        level: String,
        maxMembers: Int,
        visibility: String,
    ): LiveRoom = send(
        "POST",
        "/live-rooms",
        JSONObject()
            .put("title", title.trim())
            .put("language", language)
            .put("level", level)
            .put("maxMembers", maxMembers.coerceIn(2, 4))
            .put("visibility", visibility),
    ).getJSONObject("room").toLiveRoom()

    suspend fun liveRoom(id: String): LiveRoom = get("/live-rooms/$id").getJSONObject("room").toLiveRoom()

    suspend fun joinLiveRoom(id: String): JoinLiveRoomResult =
        send("POST", "/live-rooms/$id/join").toJoinLiveRoomResult()

    suspend fun joinLiveRoomByCode(code: String): JoinLiveRoomResult =
        send("POST", "/live-rooms/join-code", JSONObject().put("code", code.trim())).toJoinLiveRoomResult()

    suspend fun startLiveRoom(id: String): JoinLiveRoomResult =
        send("POST", "/live-rooms/$id/start").toJoinLiveRoomResult()

    suspend fun updateLiveRoom(id: String, visibility: String? = null, nextQuestion: Boolean = false): LiveRoom {
        val body = JSONObject()
        visibility?.let { body.put("visibility", it) }
        if (nextQuestion) body.put("nextQuestion", true)
        return send("PATCH", "/live-rooms/$id", body).getJSONObject("room").toLiveRoom()
    }

    suspend fun pingLiveRoom(id: String) {
        send("POST", "/live-rooms/$id/ping")
    }

    suspend fun leaveLiveRoom(id: String, durationSec: Int = 0) {
        send("POST", "/live-rooms/$id/leave", JSONObject().put("durationSec", durationSec.coerceAtLeast(0)))
    }

    suspend fun endLiveRoom(id: String, durationSec: Int = 0) {
        send("POST", "/live-rooms/$id/end", JSONObject().put("durationSec", durationSec.coerceAtLeast(0)))
    }

    // App version & updates

    suspend fun appUpdateStatus(
        currentVersionCode: Int = BuildConfig.VERSION_CODE,
        currentVersionName: String = BuildConfig.VERSION_NAME,
        availableVersionCode: Int? = null,
    ): AppUpdateInfo? = try {
        val availQuery = availableVersionCode?.takeIf { it > 0 }?.let { "&availableVersionCode=$it" }.orEmpty()
        val req = Request.Builder()
            .url("$apiUrl/app/version?platform=android&versionCode=$currentVersionCode&versionName=$currentVersionName$availQuery")
            .withAcceptLanguage()
            .get()
            .build()
        execute(req).toAppUpdateInfoOrNull(currentVersionCode, currentVersionName)
    } catch (_: ApiException) {
        null
    }

    // Transport

    private suspend fun get(path: String): JSONObject = execute(request(path).get().build())

    private suspend fun send(method: String, path: String, body: JSONObject? = null): JSONObject =
        execute(request(path).method(method, (body ?: JSONObject()).toString().toRequestBody(JSON)).build())

    private fun request(path: String): Request.Builder {
        val token = tokenProvider() ?: throw ApiException(str(R.string.api_error_sign_in_again, "Please sign in again."), unauthorized = true)
        return Request.Builder()
            .url("$apiUrl$path")
            .header("Authorization", "Bearer $token")
            .header("X-Timezone", java.util.TimeZone.getDefault().id)
            .withAcceptLanguage()
    }

    private suspend fun execute(request: Request): JSONObject = withContext(Dispatchers.IO) {
        val call = client.newCall(request)
        val response = suspendCancellableCoroutine<Response> { cont ->
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(
                object : Callback {
                    override fun onFailure(call: Call, e: IOException) {
                        if (cont.isActive) {
                            cont.resumeWithException(ApiException(str(R.string.api_error_connection, "Can't reach Zuno. Check your connection and try again.")))
                        }
                    }

                    override fun onResponse(call: Call, response: Response) {
                        if (cont.isActive) {
                            cont.resume(response)
                        } else {
                            response.close()
                        }
                    }
                },
            )
        }
        response.use {
            val raw = it.body?.string().orEmpty()
            when {
                it.code == 401 -> throw ApiException(str(R.string.api_error_session_expired, "Your session has expired. Please sign in again."), unauthorized = true)
                !it.isSuccessful -> {
                    val message = runCatching { JSONObject(raw).optString("error") }.getOrNull()
                    throw ApiException(message?.takeIf(String::isNotBlank) ?: str(R.string.api_error_generic_code, "Something went wrong (${it.code}).", it.code))
                }
                raw.isBlank() -> JSONObject()
                else -> JSONObject(raw)
            }
        }
    }

    private companion object {
        val JSON = "application/json".toMediaType()

        // Tutor replies come from Gemini (and may read attached files), so allow generous read timeouts.
        val client: OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()

        // Uploads of up to 20 MB on mobile networks.
        val uploadClient: OkHttpClient = client.newBuilder()
            .writeTimeout(5, TimeUnit.MINUTES)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }
}
