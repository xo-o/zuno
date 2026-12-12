package com.zuno.ai.model

import androidx.annotation.StringRes
import com.zuno.ai.R

/**
 * ElevenLabs Eleven v4 Turbo multilingual tutor voice presets (strict 1:1 with TutorAvatarCatalog).
 */
data class VoiceOption(
    val id: String,
    val tutorId: String,
    val preset: String,
    val name: String,
    val tag: String,
    @param:StringRes val tagRes: Int,
)

object VoiceCatalog {
    val VOICES = listOf(
        VoiceOption(
            id = "DODLEQrClDo8wCz460ld",
            tutorId = "sofia",
            preset = "warm",
            name = "Sofía",
            tag = "ElevenLabs · Warm & friendly",
            tagRes = R.string.voice_tag_warm,
        ),
        VoiceOption(
            id = "EXAVITQu4vr4xnSDxMaL",
            tutorId = "valeria",
            preset = "calm",
            name = "Valeria",
            tag = "ElevenLabs · Calm & patient",
            tagRes = R.string.voice_tag_calm,
        ),
        VoiceOption(
            id = "Xb7hH8MSUJpSbSDYk0k2",
            tutorId = "claire",
            preset = "crisp",
            name = "Claire",
            tag = "ElevenLabs · Crisp & clear",
            tagRes = R.string.voice_tag_crisp,
        ),
        VoiceOption(
            id = "TX3LPaxmHKxFdv7VOQHJ",
            tutorId = "mateo",
            preset = "energetic",
            name = "Mateo",
            tag = "ElevenLabs · Energetic",
            tagRes = R.string.voice_tag_energetic,
        ),
        VoiceOption(
            id = "cjVigY5qzO86Huf0OWal",
            tutorId = "lucas",
            preset = "steady",
            name = "Lucas",
            tag = "ElevenLabs · Steady & clear",
            tagRes = R.string.voice_tag_steady,
        ),
        VoiceOption(
            id = "bIHbv24MWmeRgasZH58o",
            tutorId = "ethan",
            preset = "casual",
            name = "Ethan",
            tag = "ElevenLabs · Casual & relaxed",
            tagRes = R.string.voice_tag_casual,
        ),
    )

    val DEFAULT_VOICE: VoiceOption = VOICES.first()

    fun forPreset(preset: String?): VoiceOption =
        VOICES.firstOrNull { it.preset == preset || it.tutorId == preset } ?: DEFAULT_VOICE
}
