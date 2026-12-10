package com.sonorastream.app

import android.content.Context
import android.content.ContextWrapper
import androidx.room.Room
import com.sonorastream.app.data.local.AppDatabase
import com.sonorastream.app.data.preferences.AudioPreferencesRepository
import com.sonorastream.app.data.remote.audius.AudiusApiService
import com.sonorastream.app.data.remote.audius.dto.AudiusArtworkDto
import com.sonorastream.app.data.remote.audius.dto.AudiusPlaylistsResponseDto
import com.sonorastream.app.data.remote.audius.dto.AudiusPlaylistDto
import com.sonorastream.app.data.remote.audius.dto.AudiusTrackDto
import com.sonorastream.app.data.remote.audius.dto.AudiusTracksResponseDto
import com.sonorastream.app.data.remote.audius.dto.AudiusUserDetailResponseDto
import com.sonorastream.app.data.remote.audius.dto.AudiusUserDto
import com.sonorastream.app.data.remote.audius.dto.AudiusUsersResponseDto
import com.sonorastream.app.data.remote.radiobrowser.RadioBrowserApiService
import com.sonorastream.app.data.remote.radiobrowser.dto.RadioStationDto
import com.sonorastream.app.domain.model.AppIconVariant
import com.sonorastream.app.domain.model.ArtistCollection
import com.sonorastream.app.domain.model.ArtistDetail
import com.sonorastream.app.domain.model.ArtistProfile
import com.sonorastream.app.domain.model.EbuR128Mode
import com.sonorastream.app.domain.model.LinerPolarityPreference
import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.domain.model.PlayableItemMetadata
import com.sonorastream.app.domain.model.StreamType
import com.sonorastream.app.domain.model.ThemePolarity
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.time.Instant
import java.time.temporal.ChronoUnit

object TestFixtures {

    private val sharedDataStoreRoot: File by lazy {
        Files.createTempDirectory("cut33_test_datastore").toFile().apply {
            deleteOnExit()
        }
    }

    /**
     * Wraps [base] so `applicationContext.filesDir` points to a JVM-scoped temp directory
     * that is never deleted between Robolectric test methods, preventing DataStore's
     * singleton delegate from holding a stale path.
     */
    fun dataStoreSafeContext(base: Context): Context {
        return object : ContextWrapper(base) {
            override fun getApplicationContext(): Context = this
            override fun getFilesDir(): File = sharedDataStoreRoot
        }
    }

    suspend fun resetAudioPreferences(repo: AudioPreferencesRepository) {
        repo.setEbuR128Mode(EbuR128Mode.ALBUM)
        repo.setUsbDirectModeOptIn(false)
        repo.setSeekprintEnabled(false)
        repo.setThemePolarity(ThemePolarity.ROOM)
        repo.setLinerPolarityPreference(LinerPolarityPreference.INHERIT)
        repo.setAmbientBleedEnabled(true)
        repo.setMicroGrainEnabled(true)
        repo.setAppIconVariant(AppIconVariant.ROOM)
        repo.setSonicLogoEnabled(false)
        repo.setGhostModeEnabled(true)
        repo.setDiaryAutoLogEnabled(false)
        repo.setWeeklyRecapEnabled(false)
        repo.setArtistReleaseNotificationsEnabled(false)
    }

    fun inMemoryDb(context: Context): AppDatabase {
        return Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    val recentIsoDate: String = Instant.now().minus(12, ChronoUnit.HOURS).toString()
    val oldIsoDate: String = "2023-05-10T00:00:00Z"

    val artist1 = ArtistProfile(
        id = "artist_1",
        name = "Kissa Quartet",
        handle = "kissaquartet",
        bio = "Analog tape jazz & ambient recordings from Buenos Aires.",
        location = "Buenos Aires, AR",
        isVerified = true,
        avatarUrl = "",
        coverPhotoUrl = ""
    )

    val artist2 = ArtistProfile(
        id = "artist_2",
        name = "Nadia Soler",
        handle = "nadiasoler",
        bio = "Modular synth & dub tape loops.",
        location = "Madrid, ES",
        isVerified = false,
        avatarUrl = "",
        coverPhotoUrl = ""
    )

    val track1 = PlayableItem(
        id = "audius_t1",
        title = "Midnight Lathe",
        subtitle = "Kissa Quartet",
        artworkUrl = "",
        streamUrl = "https://api.audius.co/v1/tracks/t1/stream?app_name=Cut33",
        durationMs = 240_000L,
        type = StreamType.ON_DEMAND_TRACK,
        metadata = PlayableItemMetadata(
            artistId = artist1.id,
            artistHandle = artist1.handle,
            genre = "Jazz",
            mood = "Nocturnal",
            tags = listOf("jazz", "vinyl", "analog"),
            releaseDate = recentIsoDate,
            description = "Recorded straight to two-inch tape at 15 ips.",
            codec = "MP3",
            bitrateKbps = 320
        )
    )

    val track2 = PlayableItem(
        id = "audius_t2",
        title = "Paper Sleeve Waltz",
        subtitle = "Kissa Quartet",
        artworkUrl = "",
        streamUrl = "https://api.audius.co/v1/tracks/t2/stream?app_name=Cut33",
        durationMs = 180_000L,
        type = StreamType.ON_DEMAND_TRACK,
        metadata = PlayableItemMetadata(
            artistId = artist1.id,
            artistHandle = artist1.handle,
            genre = "Jazz",
            releaseDate = recentIsoDate,
            codec = "MP3",
            bitrateKbps = 320
        )
    )

    val track3 = PlayableItem(
        id = "audius_t3",
        title = "Studio Dub No. 4 (Bonus Track)",
        subtitle = "Kissa Quartet",
        artworkUrl = "",
        streamUrl = "https://api.audius.co/v1/tracks/t3/stream?app_name=Cut33",
        durationMs = 300_000L,
        type = StreamType.ON_DEMAND_TRACK,
        metadata = PlayableItemMetadata(
            artistId = artist1.id,
            artistHandle = artist1.handle,
            genre = "Jazz",
            releaseDate = oldIsoDate,
            codec = "MP3",
            bitrateKbps = 320
        )
    )

    val track4 = PlayableItem(
        id = "audius_t4",
        title = "Signal Path Etude",
        subtitle = "Nadia Soler",
        artworkUrl = "",
        streamUrl = "https://api.audius.co/v1/tracks/t4/stream?app_name=Cut33",
        durationMs = 210_000L,
        type = StreamType.ON_DEMAND_TRACK,
        metadata = PlayableItemMetadata(
            artistId = artist2.id,
            artistHandle = artist2.handle,
            genre = "Electronic",
            releaseDate = oldIsoDate,
            codec = "MP3",
            bitrateKbps = 320
        )
    )

    val track5 = PlayableItem(
        id = "audius_t5",
        title = "Needle Drop Prelude",
        subtitle = "Nadia Soler",
        artworkUrl = "",
        streamUrl = "https://api.audius.co/v1/tracks/t5/stream?app_name=Cut33",
        durationMs = 195_000L,
        type = StreamType.ON_DEMAND_TRACK,
        metadata = PlayableItemMetadata(
            artistId = artist2.id,
            artistHandle = artist2.handle,
            genre = "Ambient",
            releaseDate = oldIsoDate,
            codec = "MP3",
            bitrateKbps = 320
        )
    )

    val radio1 = PlayableItem(
        id = "radio_r1",
        title = "FM La Tribu",
        subtitle = "Argentina · Rock",
        artworkUrl = "",
        streamUrl = "http://stream.fmlatribu.org:8000/live.mp3",
        durationMs = null,
        type = StreamType.LIVE_RADIO,
        metadata = PlayableItemMetadata(
            genre = "Rock",
            country = "Argentina",
            codec = "MP3",
            bitrateKbps = 128
        )
    )

    val radio2 = PlayableItem(
        id = "radio_r2",
        title = "Shibuya FM",
        subtitle = "Japan · Jazz",
        artworkUrl = "",
        streamUrl = "https://shibuya.example.org/stream.aac",
        durationMs = null,
        type = StreamType.LIVE_RADIO,
        metadata = PlayableItemMetadata(
            genre = "Jazz",
            country = "Japan",
            codec = "AAC",
            bitrateKbps = 192
        )
    )

    val artist1Detail = ArtistDetail(
        profile = artist1,
        tracks = listOf(track1, track2, track3),
        collections = listOf(
            ArtistCollection(
                id = "col_1",
                title = "Midnight Lathe LP",
                isAlbum = true,
                artworkUrl = "",
                trackCount = 2,
                tracks = listOf(track1, track2),
                releaseDate = recentIsoDate
            )
        )
    )
}

class FakeAudiusApiService : AudiusApiService {
    var shouldFailNextCall: Boolean = false
    var failAlways: Boolean = false

    private val user1 = AudiusUserDto(
        id = TestFixtures.artist1.id,
        name = TestFixtures.artist1.name,
        handle = TestFixtures.artist1.handle,
        bio = TestFixtures.artist1.bio,
        location = TestFixtures.artist1.location,
        isVerified = true,
        profilePicture = AudiusArtworkDto(),
        coverPhoto = null
    )

    private val user2 = AudiusUserDto(
        id = TestFixtures.artist2.id,
        name = TestFixtures.artist2.name,
        handle = TestFixtures.artist2.handle,
        bio = TestFixtures.artist2.bio,
        location = TestFixtures.artist2.location,
        isVerified = false
    )

    private val allTracks = listOf(
        AudiusTrackDto(
            id = "t1",
            title = TestFixtures.track1.title,
            durationSeconds = 240L,
            genre = "Jazz",
            mood = "Nocturnal",
            description = TestFixtures.track1.metadata.description,
            releaseDate = TestFixtures.recentIsoDate,
            tags = "jazz,vinyl,analog",
            user = user1,
            isStreamable = true
        ),
        AudiusTrackDto(
            id = "t2",
            title = TestFixtures.track2.title,
            durationSeconds = 180L,
            genre = "Jazz",
            releaseDate = TestFixtures.recentIsoDate,
            user = user1,
            isStreamable = true
        ),
        AudiusTrackDto(
            id = "t4",
            title = TestFixtures.track4.title,
            durationSeconds = 210L,
            genre = "Electronic",
            releaseDate = TestFixtures.oldIsoDate,
            user = user2,
            isStreamable = true
        ),
        AudiusTrackDto(
            id = "t5",
            title = TestFixtures.track5.title,
            durationSeconds = 195L,
            genre = "Ambient",
            releaseDate = TestFixtures.oldIsoDate,
            user = user2,
            isStreamable = true
        )
    )

    private fun checkFailure() {
        if (failAlways || shouldFailNextCall) {
            shouldFailNextCall = false
            throw IOException("Simulated Audius offline failure")
        }
    }

    override suspend fun getTrendingTracks(limit: Int, timeRange: String, appName: String): AudiusTracksResponseDto {
        checkFailure()
        return AudiusTracksResponseDto(data = allTracks.take(limit))
    }

    override suspend fun searchTracks(query: String, limit: Int, appName: String): AudiusTracksResponseDto {
        checkFailure()
        val q = query.trim().lowercase()
        val matched = allTracks.filter {
            it.title.lowercase().contains(q) ||
                (it.genre?.lowercase()?.contains(q) == true) ||
                (it.user?.name?.lowercase()?.contains(q) == true)
        }
        return AudiusTracksResponseDto(data = matched.take(limit))
    }

    override suspend fun searchUsers(query: String, limit: Int, appName: String): AudiusUsersResponseDto {
        checkFailure()
        val q = query.trim().lowercase()
        val matched = listOf(user1, user2).filter {
            it.name.lowercase().contains(q) || it.handle.lowercase().contains(q) || q == "jazz"
        }
        return AudiusUsersResponseDto(data = matched.take(limit))
    }

    override suspend fun getUserById(userId: String, appName: String): AudiusUserDetailResponseDto {
        checkFailure()
        return AudiusUserDetailResponseDto(data = if (userId == user2.id) user2 else user1)
    }

    override suspend fun getUserTracks(userId: String, limit: Int, appName: String): AudiusTracksResponseDto {
        checkFailure()
        return AudiusTracksResponseDto(
            data = allTracks.filter { it.user?.id == userId }.take(limit)
        )
    }

    override suspend fun getUserPlaylists(userId: String, limit: Int, appName: String): AudiusPlaylistsResponseDto {
        checkFailure()
        val list = if (userId == user1.id) {
            listOf(
                AudiusPlaylistDto(
                    id = "col_1",
                    playlistName = "Midnight Lathe LP",
                    isAlbum = true,
                    tracks = allTracks.filter { it.user?.id == user1.id },
                    releaseDate = TestFixtures.recentIsoDate,
                    user = user1
                )
            )
        } else {
            emptyList()
        }
        return AudiusPlaylistsResponseDto(data = list)
    }

    override suspend fun getPlaylistTracks(playlistId: String, appName: String): AudiusTracksResponseDto {
        checkFailure()
        return AudiusTracksResponseDto(data = allTracks.filter { it.user?.id == user1.id })
    }
}

class FakeRadioBrowserApiService : RadioBrowserApiService {
    var shouldFailNextCall: Boolean = false
    var failAlways: Boolean = false

    private val stations = listOf(
        RadioStationDto(
            stationUuid = "r1",
            name = "FM La Tribu",
            url = "http://stream.fmlatribu.org:8000/live.mp3",
            urlResolved = "http://stream.fmlatribu.org:8000/live.mp3",
            tags = "rock,community",
            country = "Argentina",
            countryCode = "AR",
            codec = "MP3",
            bitrate = 128,
            lastCheckOk = 1,
            clickCount = 1200
        ),
        RadioStationDto(
            stationUuid = "r2",
            name = "Shibuya FM",
            url = "https://shibuya.example.org/stream.aac",
            urlResolved = "https://shibuya.example.org/stream.aac",
            tags = "jazz,citypop",
            country = "Japan",
            countryCode = "JP",
            codec = "AAC",
            bitrate = 192,
            lastCheckOk = 1,
            clickCount = 900
        ),
        RadioStationDto(
            stationUuid = "r3",
            name = "Radio 3 RNE",
            url = "https://rne3.example.es/stream.mp3",
            urlResolved = "https://rne3.example.es/stream.mp3",
            tags = "indie,electronic",
            country = "Spain",
            countryCode = "ES",
            codec = "MP3",
            bitrate = 128,
            lastCheckOk = 1,
            clickCount = 850
        )
    )

    private fun checkFailure() {
        if (failAlways || shouldFailNextCall) {
            shouldFailNextCall = false
            throw IOException("Simulated RadioBrowser offline failure")
        }
    }

    override suspend fun getTopStationsByCountry(
        countryCode: String,
        hideBroken: Boolean,
        order: String,
        reverse: Boolean,
        limit: Int
    ): List<RadioStationDto> {
        checkFailure()
        val matched = stations.filter { it.countryCode.equals(countryCode, ignoreCase = true) }
        return (matched.ifEmpty { stations }).take(limit)
    }

    override suspend fun searchStationsByName(
        name: String,
        hideBroken: Boolean,
        order: String,
        reverse: Boolean,
        limit: Int
    ): List<RadioStationDto> {
        checkFailure()
        val q = name.trim().lowercase()
        return stations.filter {
            it.name.lowercase().contains(q) || it.country.lowercase().contains(q)
        }.take(limit)
    }

    override suspend fun searchStationsByTag(
        tag: String,
        hideBroken: Boolean,
        order: String,
        reverse: Boolean,
        limit: Int
    ): List<RadioStationDto> {
        checkFailure()
        val q = tag.trim().lowercase()
        return stations.filter { it.tags.lowercase().contains(q) }.take(limit)
    }
}
