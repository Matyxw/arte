package com.sonorastream.app.domain.model

import androidx.compose.runtime.Immutable

enum class EbuR128Mode {
    ALBUM,
    CUT,
    OFF
}

enum class ThemePolarity {
    ROOM,
    PAPER,
    SYSTEM
}

enum class LinerPolarityPreference {
    INHERIT,
    PAPER,
    NIGHT
}

enum class AppIconVariant {
    ROOM,
    PAPER
}

@Immutable
data class AudioPreferences(
    val ebuR128Mode: EbuR128Mode = EbuR128Mode.ALBUM,
    val usbDirectModeOptIn: Boolean = false,
    val seekprintEnabled: Boolean = false,
    val themePolarity: ThemePolarity = ThemePolarity.ROOM,
    val linerPolarityPreference: LinerPolarityPreference = LinerPolarityPreference.INHERIT,
    val ambientBleedEnabled: Boolean = true,
    val microGrainEnabled: Boolean = true,
    val appIconVariant: AppIconVariant = AppIconVariant.ROOM,
    val sonicLogoEnabled: Boolean = false,
    val ghostModeEnabled: Boolean = true,
    val diaryAutoLogEnabled: Boolean = false,
    val weeklyRecapEnabled: Boolean = false,
    val artistReleaseNotificationsEnabled: Boolean = false
)
