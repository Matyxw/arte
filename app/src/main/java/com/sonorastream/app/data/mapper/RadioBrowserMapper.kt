package com.sonorastream.app.data.mapper

import com.sonorastream.app.data.remote.radiobrowser.dto.RadioStationDto
import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.domain.model.StreamType
import java.util.Locale

/**
 * Mapper puro de RadioStationDto hacia la entidad limpia de dominio PlayableItem.
 * Filtra emisoras sin URL resoluble o marcadas como caídas (`lastCheckOk == 0`).
 */
fun RadioStationDto.toDomainOrNull(): PlayableItem? {
    val cleanUuid = stationUuid.trim()
    val cleanName = name.trim()
    val resolvedStream = urlResolved.trim().ifEmpty { url.trim() }

    if (cleanUuid.isEmpty() || cleanName.isEmpty() || resolvedStream.isEmpty()) {
        return null
    }

    if (lastCheckOk == 0) {
        return null
    }

    val primaryTag = tags
        .split(",")
        .asSequence()
        .map { it.trim() }
        .firstOrNull { it.isNotEmpty() }
        ?.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString()
        }

    val countryLabel = country.trim().ifEmpty {
        countryCode.trim().uppercase(Locale.ROOT).ifEmpty { "Mundial" }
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
        type = StreamType.LIVE_RADIO
    )
}
