package com.sonorastream.app.data.repository

import android.content.Context
import androidx.annotation.StringRes
import com.sonorastream.app.R
import com.sonorastream.app.data.local.dao.FavoriteDao
import com.sonorastream.app.data.local.dao.FollowedArtistDao
import com.sonorastream.app.data.local.dao.RecentSearchDao
import com.sonorastream.app.data.local.entity.FollowedArtistEntity
import com.sonorastream.app.data.local.entity.RecentSearchEntity
import com.sonorastream.app.data.mapper.toArtistCollectionOrNull
import com.sonorastream.app.data.mapper.toArtistProfileOrNull
import com.sonorastream.app.data.mapper.toDomain
import com.sonorastream.app.data.mapper.toDomainOrNull
import com.sonorastream.app.data.mapper.toFavoriteEntity
import com.sonorastream.app.data.remote.audius.AudiusApiService
import com.sonorastream.app.data.remote.radiobrowser.RadioBrowserApiService
import com.sonorastream.app.di.IoDispatcher
import com.sonorastream.app.domain.common.AppResult
import com.sonorastream.app.domain.model.ArtistDetail
import com.sonorastream.app.domain.model.ArtistProfile
import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.domain.repository.MusicRepository
import com.sonorastream.app.presentation.i18n.cut33ActiveLocale
import com.sonorastream.app.presentation.i18n.cut33LocalizedContext
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.IOException
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Implementación única del contrato MusicRepository.
 * Orquesta Audius (VOD y Artistas), Radio Browser (Live) y Room (Favoritos, Seguimientos y Búsquedas)
 * asegurando ejecución fuera del Main Thread y manejo seguro de fallos de red.
 */
@Singleton
class MusicRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val audiusApi: AudiusApiService,
    private val radioBrowserApi: RadioBrowserApiService,
    private val favoriteDao: FavoriteDao,
    private val followedArtistDao: FollowedArtistDao,
    private val recentSearchDao: RecentSearchDao,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) : MusicRepository {

    private fun localizedContext(): Context = context.cut33LocalizedContext()

    override suspend fun getTrendingTracks(limit: Int): AppResult<List<PlayableItem>> {
        return safeApiCall(fallbackErrorRes = R.string.error_trending) {
            val artistFallback = localizedContext().getString(R.string.artist_independent_fallback)
            audiusApi.getTrendingTracks(limit = limit)
                .data
                .mapNotNull { it.toDomainOrNull(artistFallback) }
                .distinctBy { it.id }
        }
    }

    override suspend fun searchTracks(query: String, limit: Int): AppResult<List<PlayableItem>> {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) return AppResult.Success(emptyList())

        return safeApiCall(fallbackErrorRes = R.string.error_search_cuts) {
            val artistFallback = localizedContext().getString(R.string.artist_independent_fallback)
            audiusApi.searchTracks(query = cleanQuery, limit = limit)
                .data
                .mapNotNull { it.toDomainOrNull(artistFallback) }
                .distinctBy { it.id }
        }
    }

    override suspend fun searchArtists(query: String, limit: Int): AppResult<List<ArtistProfile>> {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) return AppResult.Success(emptyList())

        return safeApiCall(fallbackErrorRes = R.string.error_search_artists) {
            audiusApi.searchUsers(query = cleanQuery, limit = limit)
                .data
                .mapNotNull { it.toArtistProfileOrNull() }
                .distinctBy { it.id }
        }
    }

    override suspend fun getArtistDetail(artistId: String): AppResult<ArtistDetail> {
        val cleanId = artistId.trim()
        if (cleanId.isEmpty()) {
            return AppResult.Error(localizedContext().getString(R.string.error_invalid_artist_id))
        }

        return safeApiCall(fallbackErrorRes = R.string.error_artist_detail) {
            coroutineScope {
                val locCtx = localizedContext()
                val artistFallback = locCtx.getString(R.string.artist_independent_fallback)
                val userDeferred = async { audiusApi.getUserById(userId = cleanId) }
                val tracksDeferred = async {
                    runCatching { audiusApi.getUserTracks(userId = cleanId, limit = 40).data }
                        .getOrDefault(emptyList())
                }
                val playlistsDeferred = async {
                    runCatching { audiusApi.getUserPlaylists(userId = cleanId, limit = 20).data }
                        .getOrDefault(emptyList())
                }

                val profile = userDeferred.await().data?.toArtistProfileOrNull()
                    ?: throw ArtistNotFoundException(locCtx.getString(R.string.error_artist_not_found))
                val tracks = tracksDeferred.await()
                    .mapNotNull { it.toDomainOrNull(artistFallback) }
                    .distinctBy { it.id }
                val rawCollections = playlistsDeferred.await()
                    .mapNotNull { it.toArtistCollectionOrNull(artistFallback) }
                    .distinctBy { it.id }

                val enrichedCollections = rawCollections.map { col ->
                    async {
                        if (col.tracks.isEmpty() && col.trackCount > 0) {
                            val fetchedTracks = runCatching {
                                audiusApi.getPlaylistTracks(col.id).data
                                    .mapNotNull { it.toDomainOrNull(artistFallback) }
                            }.getOrDefault(emptyList())
                            col.copy(tracks = fetchedTracks)
                        } else {
                            col
                        }
                    }
                }.awaitAll()

                ArtistDetail(
                    profile = profile,
                    tracks = tracks,
                    collections = enrichedCollections
                )
            }
        }
    }

    override suspend fun getTopRadioStations(
        countryCode: String,
        limit: Int
    ): AppResult<List<PlayableItem>> {
        return safeApiCall(fallbackErrorRes = R.string.error_top_radios) {
            val locCtx = localizedContext()
            val worldwideLabel = locCtx.getString(R.string.radio_country_worldwide)
            val activeLocale = locCtx.cut33ActiveLocale()
            radioBrowserApi.getTopStationsByCountry(
                countryCode = countryCode.uppercase(Locale.ROOT),
                limit = limit
            )
                .mapNotNull { it.toDomainOrNull(worldwideLabel, activeLocale) }
                .distinctBy { it.id }
                .distinctBy { it.streamUrl }
        }
    }

    override suspend fun searchRadioStations(
        query: String,
        limit: Int
    ): AppResult<List<PlayableItem>> {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) return AppResult.Success(emptyList())

        return safeApiCall(fallbackErrorRes = R.string.error_search_radios) {
            val locCtx = localizedContext()
            val worldwideLabel = locCtx.getString(R.string.radio_country_worldwide)
            val activeLocale = locCtx.cut33ActiveLocale()
            coroutineScope {
                val byNameDeferred = async {
                    runCatching {
                        radioBrowserApi.searchStationsByName(name = cleanQuery, limit = limit)
                    }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }
                }
                val byTagDeferred = async {
                    runCatching {
                        radioBrowserApi.searchStationsByTag(
                            tag = cleanQuery.lowercase(Locale.ROOT),
                            limit = limit
                        )
                    }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }
                }

                val byNameResult = byNameDeferred.await()
                val byTagResult = byTagDeferred.await()
                if (byNameResult.isFailure && byTagResult.isFailure) {
                    throw (byNameResult.exceptionOrNull()
                        ?: byTagResult.exceptionOrNull()
                        ?: IllegalStateException("Radio search failed"))
                }

                (byNameResult.getOrDefault(emptyList()) + byTagResult.getOrDefault(emptyList()))
                    .mapNotNull { it.toDomainOrNull(worldwideLabel, activeLocale) }
                    .distinctBy { it.id }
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

    override fun observeRecentSearches(): Flow<List<String>> {
        return recentSearchDao.observeRecentSearches().map { list ->
            list.map { it.query }
        }
    }

    override suspend fun recordRecentSearch(query: String) = withContext(ioDispatcher) {
        val clean = query.trim()
        if (clean.length < 2) return@withContext
        recentSearchDao.upsertSearch(
            RecentSearchEntity(
                query = clean,
                searchedAtEpochMs = System.currentTimeMillis()
            )
        )
    }

    override suspend fun deleteRecentSearch(query: String) = withContext(ioDispatcher) {
        recentSearchDao.deleteSearch(query)
    }

    override suspend fun clearRecentSearches() = withContext(ioDispatcher) {
        recentSearchDao.clearAll()
    }

    override fun observeFollowedArtists(): Flow<List<ArtistProfile>> {
        return followedArtistDao.observeFollowedArtists().map { entities ->
            entities.map { entity ->
                ArtistProfile(
                    id = entity.artistId,
                    name = entity.name,
                    handle = entity.handle,
                    bio = entity.bio,
                    location = entity.location,
                    isVerified = entity.isVerified,
                    avatarUrl = entity.avatarUrl
                )
            }
        }
    }

    override fun observeIsFollowingArtist(artistId: String): Flow<Boolean> {
        return followedArtistDao.observeIsFollowing(artistId)
    }

    override suspend fun toggleFollowArtist(
        artist: ArtistProfile,
        latestTrackId: String?
    ): Boolean = withContext(ioDispatcher) {
        val currentlyFollowing = followedArtistDao.isFollowing(artist.id)
        if (currentlyFollowing) {
            followedArtistDao.unfollowArtist(artist.id)
            false
        } else {
            followedArtistDao.upsertFollowedArtist(
                FollowedArtistEntity(
                    artistId = artist.id,
                    name = artist.name,
                    handle = artist.handle,
                    location = artist.location,
                    bio = artist.bio,
                    avatarUrl = artist.avatarUrl,
                    isVerified = artist.isVerified,
                    followedAtEpochMs = System.currentTimeMillis(),
                    latestKnownTrackId = latestTrackId
                )
            )
            true
        }
    }

    private class ArtistNotFoundException(message: String) : IllegalStateException(message)

    private suspend inline fun <T> safeApiCall(
        @StringRes fallbackErrorRes: Int,
        crossinline block: suspend () -> T
    ): AppResult<T> = withContext(ioDispatcher) {
        val locCtx = localizedContext()
        try {
            AppResult.Success(block())
        } catch (ce: CancellationException) {
            throw ce
        } catch (anf: ArtistNotFoundException) {
            AppResult.Error(
                message = anf.message ?: locCtx.getString(R.string.error_artist_not_found),
                cause = anf
            )
        } catch (ioe: IOException) {
            AppResult.Error(
                message = locCtx.getString(R.string.error_no_internet),
                cause = ioe
            )
        } catch (http: HttpException) {
            AppResult.Error(
                message = locCtx.getString(R.string.error_server_http, http.code()),
                cause = http
            )
        } catch (e: Exception) {
            AppResult.Error(
                message = locCtx.getString(fallbackErrorRes),
                cause = e
            )
        }
    }
}
