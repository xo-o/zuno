package com.zuno.ai.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class AppUpdateResolverTest {
    private val sampleRelease17 = AppReleaseNote(
        version = "1.0.15",
        versionCode = 17,
        dateLabel = "Dec 11, 2026",
        summary = "Noise cancellation and smarter turn detection.",
        highlights = listOf(
            AppReleaseHighlight(ReleaseHighlightCategory.New, "Noise cancellation", "Cleaner voice calls."),
        ),
    )

    private val sampleBackend17 = AppUpdateInfo(
        latestVersion = "1.0.15",
        latestVersionCode = 17,
        required = false,
        summary = sampleRelease17.summary,
        releaseNotes = sampleRelease17,
        releases = listOf(sampleRelease17),
    )

    @Test
    fun playAvailableMergesWithBackendReleaseNotes() {
        val play = PlayStoreUpdateStatus(updateAvailable = true, availableVersionCode = 17, playReachable = true)
        val (outcome, info) = AppUpdateResolver.resolve(
            playStatus = play,
            backendInfo = sampleBackend17,
            currentVersionCode = 16,
            currentVersionName = "1.0.14",
        )
        assertEquals(AppUpdateCheckOutcome.UpdateAvailable, outcome)
        assertNotNull(info)
        assertEquals("1.0.15", info!!.latestVersion)
        assertEquals(17, info.latestVersionCode)
        assertEquals("Noise cancellation and smarter turn detection.", info.summary)
    }

    @Test
    fun playAvailableStillReportsUpdateWhenBackendOffline() {
        val play = PlayStoreUpdateStatus(updateAvailable = true, availableVersionCode = 17, playReachable = true)
        val (outcome, info) = AppUpdateResolver.resolve(
            playStatus = play,
            backendInfo = null,
            currentVersionCode = 16,
            currentVersionName = "1.0.14",
        )
        assertEquals(AppUpdateCheckOutcome.UpdateAvailable, outcome)
        assertNotNull(info)
        assertEquals(17, info!!.latestVersionCode)
    }

    @Test
    fun playUpToDateSuppressesOptionalBackendUpdateButKeepsReleases() {
        val play = PlayStoreUpdateStatus(updateAvailable = false, availableVersionCode = 16, playReachable = true)
        val (outcome, info) = AppUpdateResolver.resolve(
            playStatus = play,
            backendInfo = sampleBackend17,
            currentVersionCode = 16,
            currentVersionName = "1.0.14",
        )
        assertEquals(AppUpdateCheckOutcome.UpToDate, outcome)
        assertNotNull(info)
        assertEquals(16, info!!.latestVersionCode)
        assertEquals(1, info.releases.size)
    }

    @Test
    fun sideloadedFallsBackToBackend() {
        val play = PlayStoreUpdateStatus(updateAvailable = false, availableVersionCode = null, playReachable = false)
        val (outcome, info) = AppUpdateResolver.resolve(
            playStatus = play,
            backendInfo = sampleBackend17,
            currentVersionCode = 16,
            currentVersionName = "1.0.14",
        )
        assertEquals(AppUpdateCheckOutcome.UpdateAvailable, outcome)
        assertEquals(17, info!!.latestVersionCode)
    }

    @Test
    fun bothUnavailableReturnsFailed() {
        val play = PlayStoreUpdateStatus(updateAvailable = false, availableVersionCode = null, playReachable = false)
        val (outcome, info) = AppUpdateResolver.resolve(
            playStatus = play,
            backendInfo = null,
            currentVersionCode = 16,
            currentVersionName = "1.0.14",
        )
        assertEquals(AppUpdateCheckOutcome.Failed, outcome)
        assertNull(info)
    }
}
