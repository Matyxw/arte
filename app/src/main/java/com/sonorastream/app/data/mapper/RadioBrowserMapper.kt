package com.sonorastream.app.data.mapper

import com.sonorastream.app.data.remote.radiobrowser.dto.RadioStationDto
import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.domain.model.PlayableItemMetadata
import com.sonorastream.app.domain.model.StreamType
import java.util.Locale

/**
 * Mapper puro de RadioStationDto hacia la entidad limpia de dominio PlayableItem.
 * Filtra emisoras sin URL resoluble o marcadas como caídas (`lastCheckOk == 0`).
 */
fun RadioStationDto.toDomainOrNull(
    worldwideLabel: String = "Worldwide",
    activeLocale: Locale = Locale.getDefault()
): PlayableItem? {
    val cleanUuid = stationUuid.trim()
    val cleanName = name.trim()
    val resolvedStream = urlResolved.trim().ifEmpty { url.trim() }

    if (cleanUuid.isEmpty() || cleanName.isEmpty() || resolvedStream.isEmpty()) {
        return null
    }

    if (lastCheckOk == 0) {
        return null
    }

    val allTags = tags
        .split(",")
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()

    val primaryTag = allTags
        .firstOrNull()
        ?.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(activeLocale) else ch.toString()
        }

    val countryLabel = country.trim().ifEmpty {
        countryCode.trim().uppercase(Locale.ROOT).ifEmpty { worldwideLabel }
    }

    val formattedSubtitle = buildString {
        append(countryLabel)
        if (!primaryTag.isNullOrEmpty()) {
            append(" • ")
            append(primaryTag)
        }
        if (bitrate > 0) {
            append(" • ${bitrate}k")
        }
    }

    return PlayableItem(
        id = "radio_$cleanUuid",
        title = cleanName,
        subtitle = formattedSubtitle,
        artworkUrl = favicon.trim(),
        streamUrl = resolvedStream,
        durationMs = null, // Stream infinito en vivo
        type = StreamType.LIVE_RADIO,
        metadata = PlayableItemMetadata(
            genre = primaryTag,
            tags = allTags,
            country = countryLabel,
            codec = codec.trim().uppercase(Locale.ROOT).takeIf { it.isNotEmpty() },
            bitrateKbps = bitrate.takeIf { it > 0 },
            description = homepage.trim().takeIf { it.isNotEmpty() }
        )
    )
}
