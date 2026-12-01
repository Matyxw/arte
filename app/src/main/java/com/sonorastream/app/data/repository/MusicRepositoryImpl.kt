package com.sonorastream.app.data.repository

import com.sonorastream.app.data.local.dao.FavoriteDao
import com.sonorastream.app.data.mapper.toDomain
import com.sonorastream.app.data.mapper.toDomainOrNull
import com.sonorastream.app.data.mapper.toFavoriteEntity
import com.sonorastream.app.data.remote.audius.AudiusApiService
import com.sonorastream.app.data.remote.radiobrowser.RadioBrowserApiService
import com.sonorastream.app.di.IoDispatcher
import com.sonorastream.app.domain.common.AppResult
import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.domain.repository.MusicRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Implementación única del contrato MusicRepository.
 * Orquesta Audius (VOD), Radio Browser (Live) y Room (Favoritos Offline)
 * asegurando ejecución fuera del Main Thread y manejo seguro de fallos de red.
 */
@Singleton
class MusicRepositoryImpl @Inject constructor(
    private val audiusApi: AudiusApiService,
    private val radioBrowserApi: RadioBrowserApiService,
    private val favoriteDao: FavoriteDao,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) : MusicRepository {

    override suspend fun getTrendingTracks(limit: Int): AppResult<List<PlayableItem>> {
        return safeApiCall(
            fallbackErrorMessage = "No se pudieron cargar las tendencias de Audius."
        ) {
            audiusApi.getTrendingTracks(limit = limit)
                .data
                .mapNotNull { it.toDomainOrNull() }
        }
    }

    override suspend fun searchTracks(query: String, limit: Int): AppResult<List<PlayableItem>> {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) return AppResult.Success(emptyList())

        return safeApiCall(
            fallbackErrorMessage = "Error al buscar canciones en Audius."
        ) {
            audiusApi.searchTracks(query = cleanQuery, limit = limit)
                .data
                .mapNotNull { it.toDomainOrNull() }
        }
    }

    override suspend fun getTopRadioStations(
        countryCode: String,
        limit: Int
    ): AppResult<List<PlayableItem>> {
        return safeApiCall(
            fallbackErrorMessage = "No se pudieron obtener las radios en vivo."
        ) {
            radioBrowserApi.getTopStationsByCountry(
                countryCode = countryCode.uppercase(),
                limit = limit
            )
                .mapNotNull { it.toDomainOrNull() }
                .distinctBy { it.streamUrl }
        }
    }

    override suspend fun searchRadioStations(
        query: String,
        limit: Int
    ): AppResult<List<PlayableItem>> {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) return AppResult.Success(emptyList())

        return safeApiCall(
            fallbackErrorMessage = "Error al buscar emisoras de radio."
        ) {
            // Buscamos en paralelo por nombre de radio y por género/tag (ej. "rock", "trap")
            coroutineScope {
                val byNameDeferred = async {
                    runCatching {
                        radioBrowserApi.searchStationsByName(name = cleanQuery, limit = limit)
                    }.getOrDefault(emptyList())
                }
                val byTagDeferred = async {
                    runCatching {
                        radioBrowserApi.searchStationsByTag(tag = cleanQuery.lowercase(), limit = limit)
                    }.getOrDefault(emptyList())
                }

                (byNameDeferred.await() + byTagDeferred.await())
                    .mapNotNull { it.toDomainOrNull() }
                    .distinctBy { it.streamUrl }
                    .take(limit)
            }
        }
    }

    override fun observeFavorites(): Flow<List<PlayableItem>> {
        return favoriteDao.observeAllFavorites().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override fun observeFavoriteIds(): Flow<Set<String>> {
        return favoriteDao.observeFavoriteIds().map { ids ->
            ids.toHashSet()
        }
    }

    override suspend fun toggleFavorite(item: PlayableItem): Boolean = withContext(ioDispatcher) {
        val currentlyFavorite = favoriteDao.isFavorite(item.id)
        if (currentlyFavorite) {
            favoriteDao.deleteById(item.id)
            false
        } else {
            favoriteDao.upsertFavorite(item.toFavoriteEntity())
            true
        }
    }

    /**
     * Wrapper centralizado de red en Dispatchers.IO.
     * Re-lanza CancellationException para respetar la concurrencia estructurada
     * (fundamental para que `flatMapLatest` en el buscador cancele requests obsoletos).
     */
    private suspend inline fun <T> safeApiCall(
        fallbackErrorMessage: String,
        crossinline block: suspend () -> T
    ): AppResult<T> = withContext(ioDispatcher) {
        try {
            AppResult.Success(block())
        } catch (ce: CancellationException) {
            throw ce
        } catch (ioe: IOException) {
            AppResult.Error(
                message = "Sin conexión a internet. Verificá tu Wi-Fi o datos móviles.",
                cause = ioe
            )
        } catch (http: HttpException) {
            AppResult.Error(
                message = "El servidor respondió con error (${http.code()}). Intentá nuevamente.",
                cause = http
            )
        } catch (e: Exception) {
            AppResult.Error(
                message = fallbackErrorMessage,
                cause = e
            )
        }
    }
}
