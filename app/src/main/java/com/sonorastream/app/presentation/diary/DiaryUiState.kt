package com.sonorastream.app.presentation.diary

import com.sonorastream.app.domain.model.DiaryEntry
import com.sonorastream.app.domain.model.WeeklyRecapSummary

data class DiaryMonthGroup(
    val yearMonth: String,
    val entries: List<DiaryEntry>
)

data class DiaryUiState(
    val entries: List<DiaryEntry> = emptyList(),
    val groupedByMonth: List<DiaryMonthGroup> = emptyList(),
    val weeklyRecap: WeeklyRecapSummary? = null,
    val ghostModeEnabled: Boolean = true,
    val diaryAutoLogEnabled: Boolean = false
)
