package com.zuno.ai.data

import android.content.Context

/**
 * Synchronous local persistence for the user's App Language preference.
 *
 * Why this exists alongside [androidx.appcompat.app.AppCompatDelegate.setApplicationLocales]:
 * 1. On Android 12 and lower (API <= 32), AppCompat's `autoStoreLocales` loads the XML file
 *    asynchronously on a background executor, so `getApplicationLocales()` is still empty during
 *    initial Compose composition (and `MainActivity` handles `locale` configChanges without
 *    recreation).
 * 2. It distinguishes three states cleanly:
 *    - [AppLanguageMode.UNSET]: never configured on this device (fresh install / upgrade) — safe
 *      to adopt `profile.appLanguage` from the backend when it differs from the device locale.
 *    - [AppLanguageMode.EXPLICIT]: user picked a specific app language — always restored on cold
 *      start frame 1.
 *    - [AppLanguageMode.MATCH_DEVICE]: user explicitly toggled "Match device language" ON — always
 *      tracks the OS system locale.
 */
enum class AppLanguageMode {
    UNSET,
    EXPLICIT,
    MATCH_DEVICE,
}

data class ResolvedAppLanguage(
    val language: AppLanguage,
    val matchDevice: Boolean,
    val shouldSyncAppCompat: Boolean = false,
    val shouldPersistExplicit: Boolean = false,
)

class AppLanguagePrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val mode: AppLanguageMode
        get() = when (prefs.getString(KEY_MODE, null)) {
            MODE_EXPLICIT -> AppLanguageMode.EXPLICIT
            MODE_MATCH_DEVICE -> AppLanguageMode.MATCH_DEVICE
            else -> AppLanguageMode.UNSET
        }

    val savedLanguageCode: String?
        get() = prefs.getString(KEY_LANGUAGE_CODE, null)?.takeIf { it.isNotBlank() }

    fun saveExplicit(language: AppLanguage) {
        prefs.edit()
            .putString(KEY_MODE, MODE_EXPLICIT)
            .putString(KEY_LANGUAGE_CODE, language.code)
            .apply()
    }

    fun saveMatchDevice() {
        prefs.edit()
            .putString(KEY_MODE, MODE_MATCH_DEVICE)
            .remove(KEY_LANGUAGE_CODE)
            .apply()
    }

    private companion object {
        const val PREFS_NAME = "zuno_app_language"
        const val KEY_MODE = "mode"
        const val KEY_LANGUAGE_CODE = "language_code"
        const val MODE_EXPLICIT = "explicit"
        const val MODE_MATCH_DEVICE = "match_device"
    }
}

/** Pure, unit-testable resolution logic for cold-start and server-profile app language sync. */
object AppLanguageResolver {
    fun resolveInitial(
        appCompatTag: String,
        storedMode: AppLanguageMode,
        storedCode: String?,
        deviceLanguage: AppLanguage,
    ): ResolvedAppLanguage {
        val systemAppLocale = AppLanguage.fromCodeOrNull(appCompatTag)
        if (systemAppLocale != null) {
            return ResolvedAppLanguage(
                language = systemAppLocale,
                matchDevice = false,
                shouldSyncAppCompat = false,
                shouldPersistExplicit = storedMode != AppLanguageMode.EXPLICIT || storedCode != systemAppLocale.code,
            )
        }
        if (storedMode == AppLanguageMode.EXPLICIT) {
            val saved = AppLanguage.fromCodeOrNull(storedCode)
            if (saved != null) {
                return ResolvedAppLanguage(
                    language = saved,
                    matchDevice = false,
                    shouldSyncAppCompat = true,
                    shouldPersistExplicit = false,
                )
            }
        }
        return ResolvedAppLanguage(
            language = deviceLanguage,
            matchDevice = true,
            shouldSyncAppCompat = false,
            shouldPersistExplicit = false,
        )
    }

    fun resolveOnProfileLoaded(
        currentLanguage: AppLanguage,
        currentMatchDevice: Boolean,
        storedMode: AppLanguageMode,
        serverLanguage: AppLanguage,
        deviceLanguage: AppLanguage,
    ): ResolvedAppLanguage {
        if (storedMode == AppLanguageMode.UNSET && serverLanguage != deviceLanguage) {
            return ResolvedAppLanguage(
                language = serverLanguage,
                matchDevice = false,
                shouldSyncAppCompat = true,
                shouldPersistExplicit = true,
            )
        }
        return ResolvedAppLanguage(
            language = currentLanguage,
            matchDevice = currentMatchDevice,
            shouldSyncAppCompat = false,
            shouldPersistExplicit = false,
        )
    }
}
