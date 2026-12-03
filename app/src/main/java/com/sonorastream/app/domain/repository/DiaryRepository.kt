package com.sonorastream.app.domain.repository

import com.sonorastream.app.domain.model.AtrilSlot
import com.sonorastream.app.domain.model.DiaryEntry
import com.sonorastream.app.domain.model.ListenFormat
import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.domain.model.WeeklyRecapSummary
import kotlinx.coroutines.flow.Flow

/**
 * Contrato de dominio para el Diario de Dos Capas, El Atril de Cuatro y el Resumen Semanal.
 */
interface DiaryRepository {

    fun observeDiaryEntries(): Flow<List<DiaryEntry>>

    fun observePinnedAtril(): Flow<List<AtrilSlot>>

    fun observePinnedAtrilIds(): Flow<Set<String>>

    suspend fun getPinnedAtrilOnce(): List<PlayableItem>

    suspend fun pinToAtril(item: PlayableItem, slotIndex: Int? = null): Int

    suspend fun unpinFromAtril(itemId: String)

    /**
     * Capa 1 + Capa 2: Actualiza la telemetría de la sesión activa sin duplicar por pausas.
     * Si el oyente alcanza el umbral de escucha verificada (Scrobbling 2.0) o completa la sesión/álbum
     * (>=70% Edición Canónica en 24h) y diaryAutoLog está activo, asienta en silencio en el Diario.
     */
    suspend fun recordPlaybackProgress(
        sessionKey: String,
        item: PlayableItem,
        albumContextItems: List<PlayableItem>,
        listenedMs: Long,
        positionMs: Long,
        durationMs: Long,
        isTrackCompleted: Boolean
    )

    /**
     * Registro explícito "Anotar escucha" (Digital, Vinilo, CD o En vivo).
     */
    suspend fun noteManualListen(
        title: String,
        subtitle: String,
        format: ListenFormat,
        note: String?,
        sourceItem: PlayableItem? = null,
        loggedAtEpochMs: Long = System.currentTimeMillis()
    ): DiaryEntry

    suspend fun updateDiaryEntry(entryId: String, format: ListenFormat, note: String?)

    suspend fun deleteDiaryEntry(entryId: String)

    fun observeWeeklyRecap(): Flow<WeeklyRecapSummary>

    suspend fun getWeeklyRecapOnce(): WeeklyRecapSummary
}
