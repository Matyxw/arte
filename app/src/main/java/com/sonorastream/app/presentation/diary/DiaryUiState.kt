package com.sonorastream.app.presentation.diary

import androidx.compose.runtime.Immutable
import com.sonorastream.app.domain.model.DiaryEntry
import com.sonorastream.app.domain.model.WeeklyRecapSummary

@Immutable
data class DiaryMonthGroup(
    val yearMonth: String,
    val entries: List<DiaryEntry>
)

@Immutable
data class DiaryUiState(
    val entries: List<DiaryEntry> = emptyList(),
    val groupedByMonth: List<DiaryMonthGroup> = emptyList(),
    val weeklyRecap: WeeklyRecapSummary? = null,
    val ghostModeEnabled: Boolean = true,
    val diaryAutoLogEnabled: Boolean = false
)
