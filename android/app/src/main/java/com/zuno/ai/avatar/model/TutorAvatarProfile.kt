package com.zuno.ai.avatar.model

import androidx.annotation.StringRes
import com.zuno.ai.R
import java.io.File

/**
 * Source for a tutor's static image (used in chat list thumbnails and instant stage placeholder).
 */
sealed interface TutorPosterSource {
    data class DrawableRes(@param:androidx.annotation.DrawableRes val resId: Int) : TutorPosterSource
    data class RemoteUrl(val url: String) : TutorPosterSource
}

/**
 * Location of the compiled dynamic avatar bundle (`meta.json`, `idle.mp4`, `mouth_strip.webp`, `mask.png`).
 * Supports both APK-bundled default tutors and future downloaded/cached tutors.
 */
sealed interface AvatarBundleSource {
    val cacheKey: String

    data class BundledAsset(val assetDir: String) : AvatarBundleSource {
        override val cacheKey: String = "asset:$assetDir"
    }

    data class LocalDirectory(val directory: File) : AvatarBundleSource {
        override val cacheKey: String = "dir:${directory.absolutePath}"
    }
}

/**
 * Domain descriptor for an AI tutor avatar (strict 1:1 avatar + Cartesia Sonic-3.6 voice).
 */
data class TutorAvatarProfile(
    val id: String,
    val displayName: String,
    val roleLabel: String,
    @param:StringRes val roleLabelRes: Int = R.string.tutor_role_ai_tutor,
    val voicePreset: String,
    val voiceId: String,
    @param:StringRes val taglineRes: Int,
    @param:StringRes val traitRes: Int,
    @param:StringRes val chatSubtitleRes: Int,
    @param:StringRes val bioRes: Int,
    val topicChipRes: List<Int>,
    val isSlowPace: Boolean = false,
    val thumbPoster: TutorPosterSource,
    val stagePoster: TutorPosterSource,
    val bundleSource: AvatarBundleSource?,
)
