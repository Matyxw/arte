package com.sonorastream.app.presentation.diary

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonorastream.app.data.preferences.AudioPreferencesRepository
import com.sonorastream.app.domain.model.ListenFormat
import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.domain.repository.DiaryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class DiaryViewModel @Inject constructor(
    private val diaryRepository: DiaryRepository,
    private val audioPreferencesRepository: AudioPreferencesRepository
) : ViewModel() {

    val uiState: StateFlow<DiaryUiState> = combine(
        diaryRepository.observeDiaryEntries(),
        diaryRepository.observeWeeklyRecap(),
        audioPreferencesRepository.preferences
    ) { entries, recap, prefs ->
        val grouped = entries
            .groupBy { it.yearMonth }
            .entries
            .sortedByDescending { it.key }
            .map { (month, list) ->
                DiaryMonthGroup(
                    yearMonth = month,
                    entries = list.sortedByDescending { it.loggedAtEpochMs }
                )
            }
        DiaryUiState(
            entries = entries,
            groupedByMonth = grouped,
            weeklyRecap = recap,
            ghostModeEnabled = prefs.ghostModeEnabled,
            diaryAutoLogEnabled = prefs.diaryAutoLogEnabled
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000L),
        initialValue = DiaryUiState()
    )

    fun toggleGhostMode() {
        val next = !uiState.value.ghostModeEnabled
        viewModelScope.launch {
            audioPreferencesRepository.setGhostModeEnabled(next)
        }
    }

    fun noteManualListen(
        title: String,
        subtitle: String,
        format: ListenFormat,
        note: String?,
        sourceItem: PlayableItem? = null
    ) {
        viewModelScope.launch {
            diaryRepository.noteManualListen(
                title = title,
                subtitle = subtitle,
                format = format,
                note = note,
                sourceItem = sourceItem
            )
        }
    }

    fun updateDiaryEntry(entryId: String, format: ListenFormat, note: String?) {
        viewModelScope.launch {
            diaryRepository.updateDiaryEntry(entryId, format, note)
        }
    }

    fun deleteDiaryEntry(entryId: String) {
        viewModelScope.launch {
            diaryRepository.deleteDiaryEntry(entryId)
        }
    }
}
