package com.sonorastream.app.domain.model

import androidx.compose.runtime.Immutable
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.Locale

enum class ListenFormat {
    DIGITAL,
    VINYL,
    CD,
    LIVE_CONCERT
}

@Immutable
data class DiaryEntry(
    val id: String,
    val itemId: String?,
    val canonicalKey: String,
    val title: String,
    val subtitle: String,
    val artworkUrl: String,
    val streamUrl: String?,
    val streamType: StreamType,
    val artistId: String? = null,
    val artistHandle: String? = null,
    val genre: String? = null,
    val releaseDate: String? = null,
    val codec: String? = null,
    val bitrateKbps: Int? = null,
    val durationMs: Long? = null,
    val format: ListenFormat = ListenFormat.DIGITAL,
    val note: String? = null,
    val isAutoLogged: Boolean = false,
    val isFirstPressing: Boolean = false,
    val firstPressingNumber: Int? = null,
    val loggedAtEpochMs: Long,
    val yearMonth: String
) {
    fun toPlayableItemOrNull(): PlayableItem? {
        val safeId = itemId?.takeIf { it.isNotBlank() } ?: return null
        val safeStream = streamUrl?.takeIf { it.isNotBlank() } ?: return null
        return PlayableItem(
            id = safeId,
            title = title,
            subtitle = subtitle,
            artworkUrl = artworkUrl,
            streamUrl = safeStream,
            durationMs = durationMs,
            type = streamType,
            metadata = PlayableItemMetadata(
                artistId = artistId,
                artistHandle = artistHandle,
                genre = genre,
                releaseDate = releaseDate,
                codec = codec,
                bitrateKbps = bitrateKbps
            )
        )
    }

    val catalogCode: String
        get() {
            val numeric = ((itemId ?: id).hashCode() and 0x7FFFFFFF) % 9000 + 1000
            val prefix = when (format) {
                ListenFormat.DIGITAL -> if (streamType == StreamType.LIVE_RADIO) "R33" else "C33"
                ListenFormat.VINYL -> "LP33"
                ListenFormat.CD -> "CD33"
                ListenFormat.LIVE_CONCERT -> "LV33"
            }
            return "$prefix·$numeric"
        }
}

@Immutable
data class AtrilSlot(
    val slotIndex: Int,
    val item: PlayableItem,
    val pinnedAtEpochMs: Long
)

@Immutable
data class WeeklyRecapItem(
    val title: String,
    val subtitle: String,
    val artworkUrl: String,
    val listenCount: Int,
    val format: ListenFormat,
    val isFirstPressing: Boolean,
    val firstPressingNumber: Int?
)

@Immutable
data class WeeklyRecapSummary(
    val items: List<WeeklyRecapItem>,
    val totalVerifiedListens: Int,
    val windowStartEpochMs: Long,
    val windowEndEpochMs: Long
)

/**
 * Normalización de Edición Canónica (CUT 33 v7.0 §7.2):
 * Ignora sufijos de reediciones Deluxe/Super Deluxe/Expanded/Bonus para que completar
 * el álbum principal dentro de 24 h registre la obra sin penalización por relleno extra.
 */
object CanonicalEditionHelper {
    private val editionSuffixRegex = Regex(
        pattern = """(\s*[\(\[]\s*(super\s+deluxe|deluxe|expanded|anniversary|remaster(?:ed)?|special\s+edition|bonus\s+tracks?).*?[\)\]]|\s*-\s*(super\s+deluxe|deluxe|expanded|anniversary\s+edition|remaster(?:ed)?).*)$""",
        options = setOf(RegexOption.IGNORE_CASE)
    )

    private val deluxeBonusRegex = Regex(
        pattern = """\b(bonus\s+track|deluxe\s+bonus|super\s+deluxe\s+bonus|commentary)\b""",
        options = setOf(RegexOption.IGNORE_CASE)
    )

    fun canonicalTitle(rawTitle: String): String {
        return rawTitle
            .replace(editionSuffixRegex, "")
            .trim()
            .ifBlank { rawTitle.trim() }
    }

    fun canonicalKey(title: String, artist: String): String {
        val normTitle = canonicalTitle(title)
            .lowercase(Locale.ROOT)
            .replace(Regex("""[^\p{L}\p{N}]+"""), "_")
            .trim('_')
        val normArtist = artist
            .lowercase(Locale.ROOT)
            .replace(Regex("""[^\p{L}\p{N}]+"""), "_")
            .trim('_')
        return "${normArtist}__${normTitle}"
    }

    fun isDeluxeBloatTrack(title: String): Boolean = deluxeBonusRegex.containsMatchIn(title)
}

/**
 * Regla Primera Tirada (CUT 33 v7.0 §7.3):
 * Abierto desde 0 oyentes para estrenos reales de Audius dentro de las primeras 72 horas.
 */
object FirstPressingHelper {
    const val FIRST_PRESSING_WINDOW_MS = 72L * 3600L * 1000L

    fun parseReleaseEpochMs(releaseDate: String?): Long? {
        val raw = releaseDate?.trim()?.takeIf { it.isNotBlank() } ?: return null
        return runCatching { Instant.parse(raw).toEpochMilli() }.getOrNull()
            ?: runCatching { OffsetDateTime.parse(raw).toInstant().toEpochMilli() }.getOrNull()
            ?: runCatching {
                LocalDate.parse(raw.take(10))
                    .atStartOfDay(ZoneOffset.UTC)
                    .toInstant()
                    .toEpochMilli()
            }.getOrNull()
    }

    fun isWithinFirstPressingWindow(
        releaseDate: String?,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Boolean {
        val releaseEpoch = parseReleaseEpochMs(releaseDate) ?: return false
        val delta = nowEpochMs - releaseEpoch
        return delta in 0L..FIRST_PRESSING_WINDOW_MS
    }
}
