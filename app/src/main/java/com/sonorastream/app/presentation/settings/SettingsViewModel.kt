package com.sonorastream.app.presentation.settings

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonorastream.app.data.offline.CacheMaintenanceManager
import com.sonorastream.app.data.preferences.AudioPreferencesRepository
import com.sonorastream.app.data.worker.ArtistReleaseNotificationScheduler
import com.sonorastream.app.data.worker.WeeklyRecapNotificationScheduler
import com.sonorastream.app.domain.model.AppIconVariant
import com.sonorastream.app.domain.model.AudioPreferences
import com.sonorastream.app.domain.model.EbuR128Mode
import com.sonorastream.app.domain.model.LinerPolarityPreference
import com.sonorastream.app.domain.model.OfflineDownloadStatus
import com.sonorastream.app.domain.model.ThemePolarity
import com.sonorastream.app.domain.repository.ShelfRepository
import com.sonorastream.app.domain.usecase.ExportShelfUseCase
import com.sonorastream.app.media.PlaybackController
import com.sonorastream.app.media.SignalPathInfo
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val preferences: AudioPreferences = AudioPreferences(),
    val offlineDownloadCount: Int = 0,
    val offlineBytes: Long = 0L,
    val tempCacheBytes: Long = 0L,
    val signalPath: SignalPathInfo = SignalPathInfo(),
    val isClearingCache: Boolean = false,
    val isExporting: Boolean = false
)

private data class StorageStats(
    val offlineBytes: Long = 0L,
    val tempCacheBytes: Long = 0L,
    val isClearingCache: Boolean = false,
    val isExporting: Boolean = false
)

/**
 * ViewModel de Ajustes de Estudio (v7.0 §8.8):
 * - Comparte el único DataStore (`AudioPreferencesRepository`) con Ruta de Señal.
 * - Conmuta al instante los `<activity-alias>` de ícono Oscuro / Sleeve Papel.
 * - Mide y limpia caché temporal sin tocar favoritos ni descargas offline reales.
 * - Exporta Tu Estante completo a JSON portable y programa WorkManager de lanzamientos.
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val audioPreferencesRepository: AudioPreferencesRepository,
    private val shelfRepository: ShelfRepository,
    private val cacheMaintenanceManager: CacheMaintenanceManager,
    private val exportShelfUseCase: ExportShelfUseCase,
    private val artistReleaseNotificationScheduler: ArtistReleaseNotificationScheduler,
    private val weeklyRecapNotificationScheduler: WeeklyRecapNotificationScheduler,
    playbackController: PlaybackController
) : ViewModel() {

    private val storageState = MutableStateFlow(StorageStats())

    val uiState: StateFlow<SettingsUiState> = combine(
        audioPreferencesRepository.preferences,
        shelfRepository.observeOfflineDownloads(),
        playbackController.playbackState,
        storageState
    ) { prefs, downloads, playback, stats ->
        val completedCount = downloads.count { it.status == OfflineDownloadStatus.COMPLETED }
        SettingsUiState(
            preferences = prefs,
            offlineDownloadCount = completedCount,
            offlineBytes = stats.offlineBytes,
            tempCacheBytes = stats.tempCacheBytes,
            signalPath = playback.signalPath,
            isClearingCache = stats.isClearingCache,
            isExporting = stats.isExporting
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000L),
        initialValue = SettingsUiState()
    )

    init {
        refreshStorageStats()
    }

    fun refreshStorageStats() {
        viewModelScope.launch {
            val offline = shelfRepository.getOfflineTotalBytes()
            val temp = cacheMaintenanceManager.getTemporaryCacheBytes()
            storageState.update { current ->
                current.copy(
                    offlineBytes = offline,
                    tempCacheBytes = temp
                )
            }
        }
    }

    fun setThemePolarity(polarity: ThemePolarity) {
        viewModelScope.launch {
            audioPreferencesRepository.setThemePolarity(polarity)
        }
    }

    fun setLinerPolarityPreference(preference: LinerPolarityPreference) {
        viewModelScope.launch {
            audioPreferencesRepository.setLinerPolarityPreference(preference)
        }
    }

    fun setAppIconVariant(variant: AppIconVariant) {
        viewModelScope.launch {
            audioPreferencesRepository.setAppIconVariant(variant)
            applyLauncherIconAlias(variant)
        }
    }

    fun setAmbientBleedEnabled(enabled: Boolean) {
        viewModelScope.launch {
            audioPreferencesRepository.setAmbientBleedEnabled(enabled)
        }
    }

    fun setMicroGrainEnabled(enabled: Boolean) {
        viewModelScope.launch {
            audioPreferencesRepository.setMicroGrainEnabled(enabled)
        }
    }

    fun setEbuR128Mode(mode: EbuR128Mode) {
        viewModelScope.launch {
            audioPreferencesRepository.setEbuR128Mode(mode)
        }
    }

    fun setUsbDirectModeOptIn(enabled: Boolean) {
        viewModelScope.launch {
            audioPreferencesRepository.setUsbDirectModeOptIn(enabled)
        }
    }

    fun setSeekprintEnabled(enabled: Boolean) {
        viewModelScope.launch {
            audioPreferencesRepository.setSeekprintEnabled(enabled)
        }
    }

    fun setSonicLogoEnabled(enabled: Boolean) {
        viewModelScope.launch {
            audioPreferencesRepository.setSonicLogoEnabled(enabled)
        }
    }

    fun setGhostModeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            audioPreferencesRepository.setGhostModeEnabled(enabled)
        }
    }

    fun setDiaryAutoLogEnabled(enabled: Boolean) {
        viewModelScope.launch {
            audioPreferencesRepository.setDiaryAutoLogEnabled(enabled)
        }
    }

    fun setWeeklyRecapEnabled(enabled: Boolean) {
        viewModelScope.launch {
            audioPreferencesRepository.setWeeklyRecapEnabled(enabled)
            weeklyRecapNotificationScheduler.syncEnabled(enabled)
        }
    }

    fun setArtistReleaseNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            audioPreferencesRepository.setArtistReleaseNotificationsEnabled(enabled)
            artistReleaseNotificationScheduler.syncEnabled(enabled)
        }
    }

    fun clearTemporaryCache(onComplete: () -> Unit) {
        if (storageState.value.isClearingCache) return
        viewModelScope.launch {
            storageState.update { it.copy(isClearingCache = true) }
            cacheMaintenanceManager.clearTemporaryCache()
            val offline = shelfRepository.getOfflineTotalBytes()
            val temp = cacheMaintenanceManager.getTemporaryCacheBytes()
            storageState.update {
                it.copy(
                    offlineBytes = offline,
                    tempCacheBytes = temp,
                    isClearingCache = false
                )
            }
            onComplete()
        }
    }

    fun exportShelf(destinationUri: Uri, onComplete: (success: Boolean) -> Unit) {
        if (storageState.value.isExporting) return
        viewModelScope.launch {
            storageState.update { it.copy(isExporting = true) }
            val result = exportShelfUseCase(destinationUri)
            storageState.update { it.copy(isExporting = false) }
            onComplete(result.isSuccess)
        }
    }

    private fun applyLauncherIconAlias(variant: AppIconVariant) {
        val packageManager = context.packageManager
        val pkg = context.packageName
        val roomAlias = ComponentName(pkg, "$pkg.LauncherRoomAlias")
        val paperAlias = ComponentName(pkg, "$pkg.LauncherPaperAlias")

        val enableRoom = variant == AppIconVariant.ROOM
        val targetEnable = if (enableRoom) roomAlias else paperAlias
        val targetDisable = if (enableRoom) paperAlias else roomAlias
        runCatching {
            packageManager.setComponentEnabledSetting(
                targetEnable,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
            packageManager.setComponentEnabledSetting(
                targetDisable,
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP
            )
        }
    }
}
