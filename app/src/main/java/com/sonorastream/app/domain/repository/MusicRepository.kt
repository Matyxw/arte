package com.sonorastream.app.domain.repository

import com.sonorastream.app.domain.common.AppResult
import com.sonorastream.app.domain.model.ArtistDetail
import com.sonorastream.app.domain.model.ArtistProfile
import com.sonorastream.app.domain.model.PlayableItem
import kotlinx.coroutines.flow.Flow

/**
 * Contrato de dominio para el acceso desacoplado a las fuentes remotas
 * (Audius API v1 y Radio Browser API) y persistencia local (Room).
 */
interface MusicRepository {

    /** Obtiene las canciones completas en tendencia desde Audius. */
    suspend fun getTrendingTracks(limit: Int = 30): AppResult<List<PlayableItem>>

    /** Busca canciones completas por texto en Audius. */
    suspend fun searchTracks(query: String, limit: Int = 25): AppResult<List<PlayableItem>>

    /** Busca artistas reales en Audius API v1. */
    suspend fun searchArtists(query: String, limit: Int = 15): AppResult<List<ArtistProfile>>

    /** Obtiene perfil, cortes y álbumes/playlists reales de un artista por ID en Audius. */
    suspend fun getArtistDetail(artistId: String): AppResult<ArtistDetail>

    /**
     * Obtiene emisoras de radio activas filtradas por código de país ISO-3166-1
     * (por defecto Argentina "AR") ordenadas por popularidad.
     */
    suspend fun getTopRadioStations(
        countryCode: String = "AR",
        limit: Int = 40
    ): AppResult<List<PlayableItem>>

    /** Busca emisoras de radio mundiales por nombre, ciudad o género/tag. */
    suspend fun searchRadioStations(
        query: String,
        limit: Int = 30
    ): AppResult<List<PlayableItem>>

    /** Observa en tiempo real todos los favoritos guardados offline en SQLite. */
    fun observeFavorites(): Flow<List<PlayableItem>>

    /** Observa el conjunto de IDs favoritos para búsquedas O(1) en listas de UI. */
    fun observeFavoriteIds(): Flow<Set<String>>

    /** Inserta o elimina un PlayableItem en favoritos devolviendo el nuevo estado. */
    suspend fun toggleFavorite(item: PlayableItem): Boolean

    /** Observa el historial local de búsquedas recientes en Catálogo. */
    fun observeRecentSearches(): Flow<List<String>>

    suspend fun recordRecentSearch(query: String)

    suspend fun deleteRecentSearch(query: String)

    suspend fun clearRecentSearches()

    /** Observa artistas seguidos localmente ("Seguir Obra"). */
    fun observeFollowedArtists(): Flow<List<ArtistProfile>>

    fun observeIsFollowingArtist(artistId: String): Flow<Boolean>

    suspend fun toggleFollowArtist(artist: ArtistProfile, latestTrackId: String? = null): Boolean
}
