package com.sonorastream.app.domain.usecase

import com.sonorastream.app.domain.common.AppResult
import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.domain.repository.MusicRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import javax.inject.Inject

/**
 * Resultado agregado de la búsqueda híbrida paralela.
 * Permite degradación elegante: si una API falla, los resultados de la otra
 * siguen disponibles sin bloquear al usuario.
 */
data class CatalogSearchResult(
    val tracks: List<PlayableItem> = emptyList(),
    val radios: List<PlayableItem> = emptyList(),
    val tracksError: String? = null,
    val radiosError: String? = null
) {
    val hasAnyResults: Boolean
        get() = tracks.isNotEmpty() || radios.isNotEmpty()

    val hasCompleteFailure: Boolean
        get() = tracksError != null && radiosError != null && !hasAnyResults
}

/**
 * Orquesta en paralelo la búsqueda de canciones (Audius) y radios en vivo
 * (Radio Browser), reduciendo la latencia percibida a la mitad.
 */
class SearchCatalogUseCase @Inject constructor(
    private val repository: MusicRepository
) {
    suspend operator fun invoke(rawQuery: String): CatalogSearchResult {
        val sanitizedQuery = rawQuery.trim()
        if (sanitizedQuery.isEmpty()) return CatalogSearchResult()

        return coroutineScope {
            val tracksDeferred = async { repository.searchTracks(sanitizedQuery) }
            val radiosDeferred = async { repository.searchRadioStations(sanitizedQuery) }

            val tracksResult = tracksDeferred.await()
            val radiosResult = radiosDeferred.await()

            CatalogSearchResult(
                tracks = (tracksResult as? AppResult.Success)?.data.orEmpty(),
                radios = (radiosResult as? AppResult.Success)?.data.orEmpty(),
                tracksError = (tracksResult as? AppResult.Error)?.message,
                radiosError = (radiosResult as? AppResult.Error)?.message
            )
        }
    }
}
