package com.sonorastream.app.data.repository

import com.sonorastream.app.data.local.dao.AtrilDao
import com.sonorastream.app.data.local.dao.DiaryDao
import com.sonorastream.app.data.local.entity.DiaryEntryEntity
import com.sonorastream.app.data.local.entity.ListenTelemetryEntity
import com.sonorastream.app.data.mapper.toAtrilPinEntity
import com.sonorastream.app.data.mapper.toDomain
import com.sonorastream.app.data.preferences.AudioPreferencesRepository
import com.sonorastream.app.di.IoDispatcher
import com.sonorastream.app.domain.model.AtrilSlot
import com.sonorastream.app.domain.model.CanonicalEditionHelper
import com.sonorastream.app.domain.model.DiaryEntry
import com.sonorastream.app.domain.model.FirstPressingHelper
import com.sonorastream.app.domain.model.ListenFormat
import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.domain.model.StreamType
import com.sonorastream.app.domain.model.WeeklyRecapItem
import com.sonorastream.app.domain.model.WeeklyRecapSummary
import com.sonorastream.app.domain.repository.DiaryRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DiaryRepositoryImpl @Inject constructor(
    private val diaryDao: DiaryDao,
    private val atrilDao: AtrilDao,
    private val audioPreferencesRepository: AudioPreferencesRepository,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) : DiaryRepository {

    private val writeMutex = Mutex()
    private val yearMonthFormatter = DateTimeFormatter.ofPattern("yyyy-MM")

    override fun observeDiaryEntries(): Flow<List<DiaryEntry>> {
        return diaryDao.observeAllDiaryEntries().map { list -> list.map { it.toDomain() } }
    }

    override fun observePinnedAtril(): Flow<List<AtrilSlot>> {
        return atrilDao.observePinnedItems().map { list -> list.map { it.toDomain() } }
    }

    override fun observePinnedAtrilIds(): Flow<Set<String>> {
        return atrilDao.observePinnedItemIds().map { it.toHashSet() }
    }

    override suspend fun getPinnedAtrilOnce(): List<PlayableItem> = withContext(ioDispatcher) {
        atrilDao.getPinnedItemsOnce().map { it.toDomain().item }
    }

    override suspend fun pinToAtril(item: PlayableItem, slotIndex: Int?): Int = withContext(ioDispatcher) {
        writeMutex.withLock {
            val currentPins = atrilDao.getPinnedItemsOnce()
            val existingForItem = currentPins.firstOrNull { it.itemId == item.id }
            val resolvedSlot = when {
                slotIndex != null -> slotIndex.coerceIn(0, 3)
                existingForItem != null -> existingForItem.slotIndex
                currentPins.size < 4 -> {
                    val occupied = currentPins.map { it.slotIndex }.toSet()
                    (0..3).first { it !in occupied }
                }
                else -> {
                    // Rotación FIFO del slot más antiguo si los 4 lugares están ocupados
                    currentPins.minByOrNull { it.pinnedAtEpochMs }?.slotIndex ?: 3
                }
            }

            if (existingForItem != null && existingForItem.slotIndex != resolvedSlot) {
                atrilDao.deleteByItemId(item.id)
            }
            atrilDao.upsertPin(item.toAtrilPinEntity(slotIndex = resolvedSlot))
            resolvedSlot
        }
    }

    override suspend fun unpinFromAtril(itemId: String) = withContext(ioDispatcher) {
        writeMutex.withLock {
            atrilDao.deleteByItemId(itemId)
        }
    }

    override suspend fun recordPlaybackProgress(
        sessionKey: String,
        item: PlayableItem,
        albumContextItems: List<PlayableItem>,
        listenedMs: Long,
        positionMs: Long,
        durationMs: Long,
        isTrackCompleted: Boolean
    ) = withContext(ioDispatcher) {
        if (sessionKey.isBlank()) return@withContext
        val now = System.currentTimeMillis()
        val effectiveDurationMs = if (item.type == StreamType.ON_DEMAND_TRACK) {
            durationMs.takeIf { it > 0L } ?: (item.durationMs ?: 0L)
        } else {
            0L
        }

        // Clave de agrupación canónica para ventana móvil de 24h
        val sameArtistVod = albumContextItems.filter {
            it.type == StreamType.ON_DEMAND_TRACK &&
                it.subtitle.equals(item.subtitle, ignoreCase = true) &&
                !CanonicalEditionHelper.isDeluxeBloatTrack(it.title)
        }
        val albumKey = if (sameArtistVod.size >= 2) {
            // Sesión de álbum/colección: agrupamos por artista + primer corte canónico de la secuencia
            val lead = sameArtistVod.first()
            "album__${CanonicalEditionHelper.canonicalKey(lead.title, lead.subtitle)}"
        } else {
            CanonicalEditionHelper.canonicalKey(item.title, item.subtitle)
        }

        val isVerifiedListen = when (item.type) {
            StreamType.ON_DEMAND_TRACK -> {
                val thresholdMs = minOf((effectiveDurationMs * 0.50).toLong(), 240_000L)
                effectiveDurationMs > 30_000L && (listenedMs >= thresholdMs || positionMs >= thresholdMs)
            }
            StreamType.LIVE_RADIO -> {
                listenedMs >= 300_000L
            }
        }

        writeMutex.withLock {
            val existing = diaryDao.getTelemetryBySession(sessionKey)
            val accumulatedMs = maxOf(existing?.listenedMs ?: 0L, listenedMs)
            val verifiedNow = (existing?.isVerifiedListen == true) || isVerifiedListen

            val telemetry = ListenTelemetryEntity(
                sessionKey = sessionKey,
                itemId = item.id,
                albumKey = albumKey,
                title = item.title,
                subtitle = item.subtitle,
                artworkUrl = item.artworkUrl,
                streamUrl = item.streamUrl,
                streamType = item.type.name,
                artistId = item.metadata.artistId,
                artistHandle = item.metadata.artistHandle,
                genre = item.metadata.genre,
                releaseDate = item.metadata.releaseDate,
                codec = item.metadata.codec,
                bitrateKbps = item.metadata.bitrateKbps,
                durationMs = effectiveDurationMs.takeIf { it > 0L },
                listenedMs = accumulatedMs,
                isVerifiedListen = verifiedNow,
                startedAtEpochMs = existing?.startedAtEpochMs ?: now,
                updatedAtEpochMs = now
            )
            diaryDao.upsertTelemetry(telemetry)

            // Capa 2: Asiento automático en Diario (ventana móvil 24h)
            val prefs = audioPreferencesRepository.preferences.first()
            if (!prefs.diaryAutoLogEnabled) return@withLock

            val window24hStart = now - WINDOW_24H_MS
            val alreadyLogged24h = diaryDao.hasEntryForCanonicalSince(
                canonicalKey = albumKey,
                sinceEpochMs = window24hStart
            )
            if (alreadyLogged24h) return@withLock

            val shouldAutoLog = when {
                item.type == StreamType.LIVE_RADIO -> verifiedNow
                sameArtistVod.size >= 2 -> {
                    val albumTelemetry = diaryDao.getAlbumTelemetrySince(
                        albumKey = albumKey,
                        sinceEpochMs = window24hStart
                    )
                    val verifiedTrackIds = albumTelemetry
                        .filter { it.isVerifiedListen }
                        .map { it.itemId }
                        .toSet()

                    val eligibleCount = sameArtistVod.size.coerceAtLeast(1)
                    val countRatio = verifiedTrackIds.size.toDouble() / eligibleCount.toDouble()

                    val totalEligibleDuration = sameArtistVod.sumOf { (it.durationMs ?: 0L).coerceAtLeast(0L) }
                    val verifiedDuration = albumTelemetry
                        .filter { it.isVerifiedListen }
                        .distinctBy { it.itemId }
                        .sumOf { it.durationMs ?: it.listenedMs }
                    val durationRatio = if (totalEligibleDuration > 0L) {
                        verifiedDuration.toDouble() / totalEligibleDuration.toDouble()
                    } else {
                        0.0
                    }

                    countRatio >= 0.70 || durationRatio >= 0.70
                }
                else -> {
                    val completionRatio = if (effectiveDurationMs > 0L) {
                        maxOf(listenedMs, positionMs).toDouble() / effectiveDurationMs.toDouble()
                    } else {
                        0.0
                    }
                    verifiedNow && (isTrackCompleted || completionRatio >= 0.70)
                }
            }

            if (shouldAutoLog) {
                val leadItem = if (sameArtistVod.size >= 2) sameArtistVod.first() else item
                val isFirstPressing = FirstPressingHelper.isWithinFirstPressingWindow(
                    releaseDate = leadItem.metadata.releaseDate,
                    nowEpochMs = now
                )
                val pressingNum = if (isFirstPressing) {
                    diaryDao.getMaxFirstPressingNumber() + 1
                } else {
                    null
                }
                diaryDao.upsertDiaryEntry(
                    DiaryEntryEntity(
                        id = "diary_${UUID.randomUUID()}",
                        itemId = leadItem.id,
                        canonicalKey = albumKey,
                        title = CanonicalEditionHelper.canonicalTitle(leadItem.title),
                        subtitle = leadItem.subtitle,
                        artworkUrl = leadItem.artworkUrl,
                        streamUrl = leadItem.streamUrl,
                        streamType = leadItem.type.name,
                        artistId = leadItem.metadata.artistId,
                        artistHandle = leadItem.metadata.artistHandle,
                        genre = leadItem.metadata.genre,
                        releaseDate = leadItem.metadata.releaseDate,
                        codec = leadItem.metadata.codec,
                        bitrateKbps = leadItem.metadata.bitrateKbps,
                        durationMs = leadItem.durationMs,
                        format = ListenFormat.DIGITAL.name,
                        note = null,
                        isAutoLogged = true,
                        isFirstPressing = isFirstPressing,
                        firstPressingNumber = pressingNum,
                        loggedAtEpochMs = now,
                        yearMonth = formatYearMonth(now)
                    )
                )
            }
        }
    }

    override suspend fun noteManualListen(
        title: String,
        subtitle: String,
        format: ListenFormat,
        note: String?,
        sourceItem: PlayableItem?,
        loggedAtEpochMs: Long
    ): DiaryEntry = withContext(ioDispatcher) {
        val cleanTitle = CanonicalEditionHelper.canonicalTitle(title.trim().ifBlank { sourceItem?.title ?: "—" })
        val cleanSubtitle = subtitle.trim().ifBlank { sourceItem?.subtitle ?: "—" }
        val cleanNote = note?.trim()?.take(140)?.takeIf { it.isNotEmpty() }
        val canonicalKey = CanonicalEditionHelper.canonicalKey(cleanTitle, cleanSubtitle)

        writeMutex.withLock {
            val isFirstPressing = FirstPressingHelper.isWithinFirstPressingWindow(
                releaseDate = sourceItem?.metadata?.releaseDate,
                nowEpochMs = loggedAtEpochMs
            )
            val pressingNumber = if (isFirstPressing) {
                diaryDao.getMaxFirstPressingNumber() + 1
            } else {
                null
            }

            val entity = DiaryEntryEntity(
                id = "diary_${UUID.randomUUID()}",
                itemId = sourceItem?.id,
                canonicalKey = canonicalKey,
                title = cleanTitle,
                subtitle = cleanSubtitle,
                artworkUrl = sourceItem?.artworkUrl.orEmpty(),
                streamUrl = sourceItem?.streamUrl,
                streamType = (sourceItem?.type ?: StreamType.ON_DEMAND_TRACK).name,
                artistId = sourceItem?.metadata?.artistId,
                artistHandle = sourceItem?.metadata?.artistHandle,
                genre = sourceItem?.metadata?.genre,
                releaseDate = sourceItem?.metadata?.releaseDate,
                codec = sourceItem?.metadata?.codec,
                bitrateKbps = sourceItem?.metadata?.bitrateKbps,
                durationMs = sourceItem?.durationMs,
                format = format.name,
                note = cleanNote,
                isAutoLogged = false,
                isFirstPressing = isFirstPressing,
                firstPressingNumber = pressingNumber,
                loggedAtEpochMs = loggedAtEpochMs,
                yearMonth = formatYearMonth(loggedAtEpochMs)
            )
            diaryDao.upsertDiaryEntry(entity)
            entity.toDomain()
        }
    }

    override suspend fun updateDiaryEntry(entryId: String, format: ListenFormat, note: String?) =
        withContext(ioDispatcher) {
            val cleanNote = note?.trim()?.take(140)?.takeIf { it.isNotEmpty() }
            diaryDao.updateDiaryNoteAndFormat(
                entryId = entryId,
                note = cleanNote,
                format = format.name
            )
        }

    override suspend fun deleteDiaryEntry(entryId: String) = withContext(ioDispatcher) {
        diaryDao.deleteDiaryEntry(entryId)
    }

    override fun observeWeeklyRecap(): Flow<WeeklyRecapSummary> {
        val now = System.currentTimeMillis()
        val weekStart = now - WINDOW_7D_MS
        return combine(
            diaryDao.observeDiaryEntriesSince(weekStart),
            diaryDao.observeVerifiedTelemetrySince(weekStart)
        ) { entries, telemetry ->
            buildWeeklyRecapSummary(
                entries = entries,
                telemetry = telemetry,
                weekStart = weekStart,
                weekEnd = now
            )
        }
    }

    override suspend fun getWeeklyRecapOnce(): WeeklyRecapSummary = withContext(ioDispatcher) {
        val now = System.currentTimeMillis()
        val weekStart = now - WINDOW_7D_MS
        val entries = diaryDao.getDiaryEntriesSinceOnce(weekStart)
        val telemetry = diaryDao.getVerifiedTelemetrySinceOnce(weekStart)
        buildWeeklyRecapSummary(
            entries = entries,
            telemetry = telemetry,
            weekStart = weekStart,
            weekEnd = now
        )
    }

    private fun buildWeeklyRecapSummary(
        entries: List<DiaryEntryEntity>,
        telemetry: List<ListenTelemetryEntity>,
        weekStart: Long,
        weekEnd: Long
    ): WeeklyRecapSummary {
        data class Bucket(
            val key: String,
            val title: String,
            val subtitle: String,
            val artworkUrl: String,
            var count: Int,
            val format: ListenFormat,
            val isFirstPressing: Boolean,
            val firstPressingNumber: Int?
        )

        val buckets = LinkedHashMap<String, Bucket>()

        // Priorizamos asientos del Diario (físico + automático) y sumamos telemetría verificada no duplicada
        entries.forEach { entry ->
            val key = entry.canonicalKey
            val format = runCatching { ListenFormat.valueOf(entry.format) }.getOrDefault(ListenFormat.DIGITAL)
            val current = buckets[key]
            if (current == null) {
                buckets[key] = Bucket(
                    key = key,
                    title = entry.title,
                    subtitle = entry.subtitle,
                    artworkUrl = entry.artworkUrl,
                    count = 1,
                    format = format,
                    isFirstPressing = entry.isFirstPressing,
                    firstPressingNumber = entry.firstPressingNumber
                )
            } else {
                current.count += 1
            }
        }

        telemetry.forEach { tel ->
            val cleanTitle = CanonicalEditionHelper.canonicalTitle(tel.title)
            val key = CanonicalEditionHelper.canonicalKey(cleanTitle, tel.subtitle)
            val current = buckets[key]
            if (current == null) {
                buckets[key] = Bucket(
                    key = key,
                    title = cleanTitle,
                    subtitle = tel.subtitle,
                    artworkUrl = tel.artworkUrl,
                    count = 1,
                    format = ListenFormat.DIGITAL,
                    isFirstPressing = FirstPressingHelper.isWithinFirstPressingWindow(tel.releaseDate, weekEnd),
                    firstPressingNumber = null
                )
            } else if (!entries.any { it.canonicalKey == key && it.itemId == tel.itemId }) {
                current.count += 1
            }
        }

        val topSix = buckets.values
            .sortedByDescending { it.count }
            .take(6)
            .map { b ->
                WeeklyRecapItem(
                    title = b.title,
                    subtitle = b.subtitle,
                    artworkUrl = b.artworkUrl,
                    listenCount = b.count,
                    format = b.format,
                    isFirstPressing = b.isFirstPressing,
                    firstPressingNumber = b.firstPressingNumber
                )
            }

        return WeeklyRecapSummary(
            items = topSix,
            totalVerifiedListens = entries.size + telemetry.size,
            windowStartEpochMs = weekStart,
            windowEndEpochMs = weekEnd
        )
    }

    private fun formatYearMonth(epochMs: Long): String {
        return Instant.ofEpochMilli(epochMs)
            .atZone(ZoneId.systemDefault())
            .format(yearMonthFormatter)
    }

    companion object {
        private const val WINDOW_24H_MS = 24L * 3600L * 1000L
        private const val WINDOW_7D_MS = 7L * 24L * 3600L * 1000L
    }
}
