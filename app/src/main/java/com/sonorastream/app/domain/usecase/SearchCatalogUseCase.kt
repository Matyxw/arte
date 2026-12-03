package com.sonorastream.app.domain.usecase

import com.sonorastream.app.domain.common.AppResult
import com.sonorastream.app.domain.model.ArtistProfile
import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.domain.repository.MusicRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import javax.inject.Inject

/**
 * Resultado agregado de la búsqueda híbrida paralela:
 * Cortes (Audius), Artistas (Audius) y Emisoras en Vivo (Radio Browser).
 */
data class CatalogSearchResult(
    val tracks: List<PlayableItem> = emptyList(),
    val artists: List<ArtistProfile> = emptyList(),
    val radios: List<PlayableItem> = emptyList(),
    val tracksError: String? = null,
    val artistsError: String? = null,
    val radiosError: String? = null
) {
    val hasAnyResults: Boolean
        get() = tracks.isNotEmpty() || artists.isNotEmpty() || radios.isNotEmpty()

    val hasCompleteFailure: Boolean
        get() = tracksError != null && artistsError != null && radiosError != null && !hasAnyResults
}

class SearchCatalogUseCase @Inject constructor(
    private val repository: MusicRepository
) {
    suspend operator fun invoke(rawQuery: String): CatalogSearchResult {
        val sanitizedQuery = rawQuery.trim()
        if (sanitizedQuery.isEmpty()) return CatalogSearchResult()

        return coroutineScope {
            val tracksDeferred = async { repository.searchTracks(sanitizedQuery) }
            val artistsDeferred = async { repository.searchArtists(sanitizedQuery) }
            val radiosDeferred = async { repository.searchRadioStations(sanitizedQuery) }

            val tracksResult = tracksDeferred.await()
            val artistsResult = artistsDeferred.await()
            val radiosResult = radiosDeferred.await()

            CatalogSearchResult(
                tracks = (tracksResult as? AppResult.Success)?.data.orEmpty(),
                artists = (artistsResult as? AppResult.Success)?.data.orEmpty(),
                radios = (radiosResult as? AppResult.Success)?.data.orEmpty(),
                tracksError = (tracksResult as? AppResult.Error)?.message,
                artistsError = (artistsResult as? AppResult.Error)?.message,
                radiosError = (radiosResult as? AppResult.Error)?.message
            )
        }
    }
}
