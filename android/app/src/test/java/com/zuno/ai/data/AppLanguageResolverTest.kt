package com.zuno.ai.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLanguageResolverTest {

    @Test
    fun `cold start restores explicit saved language even when AppCompat locales are empty`() {
        val resolved = AppLanguageResolver.resolveInitial(
            appCompatTag = "",
            storedMode = AppLanguageMode.EXPLICIT,
            storedCode = "es",
            deviceLanguage = AppLanguage.English,
        )
        assertEquals(AppLanguage.Spanish, resolved.language)
        assertFalse(resolved.matchDevice)
        assertTrue(resolved.shouldSyncAppCompat)
        assertFalse(resolved.shouldPersistExplicit)
    }

    @Test
    fun `cold start honors Android 13+ system per-app locale override`() {
        val resolved = AppLanguageResolver.resolveInitial(
            appCompatTag = "zh-CN",
            storedMode = AppLanguageMode.UNSET,
            storedCode = null,
            deviceLanguage = AppLanguage.English,
        )
        assertEquals(AppLanguage.Chinese, resolved.language)
        assertFalse(resolved.matchDevice)
        assertFalse(resolved.shouldSyncAppCompat)
        assertTrue(resolved.shouldPersistExplicit)
    }

    @Test
    fun `cold start defaults to device language when unset`() {
        val resolved = AppLanguageResolver.resolveInitial(
            appCompatTag = "",
            storedMode = AppLanguageMode.UNSET,
            storedCode = null,
            deviceLanguage = AppLanguage.English,
        )
        assertEquals(AppLanguage.English, resolved.language)
        assertTrue(resolved.matchDevice)
        assertFalse(resolved.shouldSyncAppCompat)
    }

    @Test
    fun `profile load adopts server language on fresh install or upgrade when unset`() {
        val resolved = AppLanguageResolver.resolveOnProfileLoaded(
            currentLanguage = AppLanguage.English,
            currentMatchDevice = true,
            storedMode = AppLanguageMode.UNSET,
            serverLanguage = AppLanguage.Spanish,
            deviceLanguage = AppLanguage.English,
        )
        assertEquals(AppLanguage.Spanish, resolved.language)
        assertFalse(resolved.matchDevice)
        assertTrue(resolved.shouldSyncAppCompat)
        assertTrue(resolved.shouldPersistExplicit)
    }

    @Test
    fun `profile load keeps device language when user explicitly enabled match device`() {
        val resolved = AppLanguageResolver.resolveOnProfileLoaded(
            currentLanguage = AppLanguage.English,
            currentMatchDevice = true,
            storedMode = AppLanguageMode.MATCH_DEVICE,
            serverLanguage = AppLanguage.Spanish,
            deviceLanguage = AppLanguage.English,
        )
        assertEquals(AppLanguage.English, resolved.language)
        assertTrue(resolved.matchDevice)
        assertFalse(resolved.shouldSyncAppCompat)
        assertFalse(resolved.shouldPersistExplicit)
    }

    @Test
    fun `fromCodeOrNull normalizes legacy Indonesian and Filipino codes`() {
        assertEquals(AppLanguage.Indonesian, AppLanguage.fromCodeOrNull("in"))
        assertEquals(AppLanguage.Indonesian, AppLanguage.fromCodeOrNull("id-ID"))
        assertEquals(AppLanguage.Tagalog, AppLanguage.fromCodeOrNull("fil"))
        assertEquals(AppLanguage.Chinese, AppLanguage.fromCodeOrNull("zh-CN"))
    }
}
