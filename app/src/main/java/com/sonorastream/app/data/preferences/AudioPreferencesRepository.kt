package com.sonorastream.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.sonorastream.app.domain.model.AppIconVariant
import com.sonorastream.app.domain.model.AudioPreferences
import com.sonorastream.app.domain.model.EbuR128Mode
import com.sonorastream.app.domain.model.LinerPolarityPreference
import com.sonorastream.app.domain.model.ThemePolarity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.cut33AudioDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "cut33_audio_preferences"
)

/**
 * Repositorio único de Preferences DataStore para Ajustes y Ruta de Señal.
 * Mantiene sincronizados al 100% EBU R128, Modo Directo USB, Seekprint y preferencias de Estudio.
 */
@Singleton
class AudioPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val EBU_R128_MODE = stringPreferencesKey("ebu_r128_mode")
        val USB_DIRECT_OPT_IN = booleanPreferencesKey("usb_direct_opt_in")
        val SEEKPRINT_ENABLED = booleanPreferencesKey("seekprint_enabled")
        val THEME_POLARITY = stringPreferencesKey("theme_polarity")
        val LINER_POLARITY = stringPreferencesKey("liner_polarity")
        val AMBIENT_BLEED_ENABLED = booleanPreferencesKey("ambient_bleed_enabled")
        val MICRO_GRAIN_ENABLED = booleanPreferencesKey("micro_grain_enabled")
        val APP_ICON_VARIANT = stringPreferencesKey("app_icon_variant")
        val SONIC_LOGO_ENABLED = booleanPreferencesKey("sonic_logo_enabled")
        val GHOST_MODE_ENABLED = booleanPreferencesKey("ghost_mode_enabled")
        val DIARY_AUTO_LOG_ENABLED = booleanPreferencesKey("diary_auto_log_enabled")
        val WEEKLY_RECAP_ENABLED = booleanPreferencesKey("weekly_recap_enabled")
        val ARTIST_RELEASE_NOTIFS = booleanPreferencesKey("artist_release_notifications")
    }

    val preferences: Flow<AudioPreferences> = context.cut33AudioDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            AudioPreferences(
                ebuR128Mode = parseEnum(prefs[Keys.EBU_R128_MODE], EbuR128Mode.ALBUM),
                usbDirectModeOptIn = prefs[Keys.USB_DIRECT_OPT_IN] ?: false,
                seekprintEnabled = prefs[Keys.SEEKPRINT_ENABLED] ?: false,
                themePolarity = parseEnum(prefs[Keys.THEME_POLARITY], ThemePolarity.ROOM),
                linerPolarityPreference = parseEnum(
                    prefs[Keys.LINER_POLARITY],
                    LinerPolarityPreference.INHERIT
                ),
                ambientBleedEnabled = prefs[Keys.AMBIENT_BLEED_ENABLED] ?: true,
                microGrainEnabled = prefs[Keys.MICRO_GRAIN_ENABLED] ?: true,
                appIconVariant = parseEnum(prefs[Keys.APP_ICON_VARIANT], AppIconVariant.ROOM),
                sonicLogoEnabled = prefs[Keys.SONIC_LOGO_ENABLED] ?: false,
                ghostModeEnabled = prefs[Keys.GHOST_MODE_ENABLED] ?: true,
                diaryAutoLogEnabled = prefs[Keys.DIARY_AUTO_LOG_ENABLED] ?: false,
                weeklyRecapEnabled = prefs[Keys.WEEKLY_RECAP_ENABLED] ?: false,
                artistReleaseNotificationsEnabled = prefs[Keys.ARTIST_RELEASE_NOTIFS] ?: false
            )
        }

    suspend fun setEbuR128Mode(mode: EbuR128Mode) {
        context.cut33AudioDataStore.edit { it[Keys.EBU_R128_MODE] = mode.name }
    }

    suspend fun setUsbDirectModeOptIn(enabled: Boolean) {
        context.cut33AudioDataStore.edit { it[Keys.USB_DIRECT_OPT_IN] = enabled }
    }

    suspend fun setSeekprintEnabled(enabled: Boolean) {
        context.cut33AudioDataStore.edit { it[Keys.SEEKPRINT_ENABLED] = enabled }
    }

    suspend fun setThemePolarity(polarity: ThemePolarity) {
        context.cut33AudioDataStore.edit { it[Keys.THEME_POLARITY] = polarity.name }
    }

    suspend fun setLinerPolarityPreference(preference: LinerPolarityPreference) {
        context.cut33AudioDataStore.edit { it[Keys.LINER_POLARITY] = preference.name }
    }

    suspend fun setAmbientBleedEnabled(enabled: Boolean) {
        context.cut33AudioDataStore.edit { it[Keys.AMBIENT_BLEED_ENABLED] = enabled }
    }

    suspend fun setMicroGrainEnabled(enabled: Boolean) {
        context.cut33AudioDataStore.edit { it[Keys.MICRO_GRAIN_ENABLED] = enabled }
    }

    suspend fun setAppIconVariant(variant: AppIconVariant) {
        context.cut33AudioDataStore.edit { it[Keys.APP_ICON_VARIANT] = variant.name }
    }

    suspend fun setSonicLogoEnabled(enabled: Boolean) {
        context.cut33AudioDataStore.edit { it[Keys.SONIC_LOGO_ENABLED] = enabled }
    }

    suspend fun setGhostModeEnabled(enabled: Boolean) {
        context.cut33AudioDataStore.edit { it[Keys.GHOST_MODE_ENABLED] = enabled }
    }

    suspend fun setDiaryAutoLogEnabled(enabled: Boolean) {
        context.cut33AudioDataStore.edit { it[Keys.DIARY_AUTO_LOG_ENABLED] = enabled }
    }

    suspend fun setWeeklyRecapEnabled(enabled: Boolean) {
        context.cut33AudioDataStore.edit { it[Keys.WEEKLY_RECAP_ENABLED] = enabled }
    }

    suspend fun setArtistReleaseNotificationsEnabled(enabled: Boolean) {
        context.cut33AudioDataStore.edit { it[Keys.ARTIST_RELEASE_NOTIFS] = enabled }
    }

    private inline fun <reified T : Enum<T>> parseEnum(raw: String?, default: T): T {
        return raw?.let { runCatching { enumValueOf<T>(it) }.getOrNull() } ?: default
    }
}
