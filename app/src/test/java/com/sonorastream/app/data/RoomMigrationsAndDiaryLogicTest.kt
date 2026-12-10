package com.sonorastream.app.data

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.sonorastream.app.TestFixtures
import com.sonorastream.app.data.local.AppDatabase
import com.sonorastream.app.data.local.entity.FavoriteItemEntity
import com.sonorastream.app.data.local.entity.FollowedArtistEntity
import com.sonorastream.app.data.local.entity.LocalPlaylistEntity
import com.sonorastream.app.data.local.entity.OfflineDownloadEntity
import com.sonorastream.app.data.local.entity.PlaylistTrackEntity
import com.sonorastream.app.data.local.entity.RecentSearchEntity
import com.sonorastream.app.data.preferences.AudioPreferencesRepository
import com.sonorastream.app.data.repository.DiaryRepositoryImpl
import com.sonorastream.app.domain.model.CanonicalEditionHelper
import com.sonorastream.app.domain.model.FirstPressingHelper
import com.sonorastream.app.domain.model.ListenFormat
import com.sonorastream.app.domain.model.OfflineDownloadStatus
import com.sonorastream.app.domain.model.StreamType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.Instant
import java.time.temporal.ChronoUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class RoomMigrationsAndDiaryLogicTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var prefsRepo: AudioPreferencesRepository
    private lateinit var diaryRepo: DiaryRepositoryImpl

    @Before
    fun setUp() = runTest {
        context = TestFixtures.dataStoreSafeContext(ApplicationProvider.getApplicationContext())
        db = TestFixtures.inMemoryDb(context)
        prefsRepo = AudioPreferencesRepository(context)
        TestFixtures.resetAudioPreferences(prefsRepo)
        diaryRepo = DiaryRepositoryImpl(
            diaryDao = db.diaryDao(),
            atrilDao = db.atrilDao(),
            audioPreferencesRepository = prefsRepo,
            ioDispatcher = Dispatchers.Unconfined
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `Room MIGRATION_1_2 and MIGRATION_2_3 preserve v1 favorites and open cleanly on v3`() = runTest {
        val dbFile = File(context.cacheDir, "migration_v1_to_v3_test.db").apply { delete() }

        // 1. Create authentic v1 schema + insert sample v1 row
        val v1Callback = object : SupportSQLiteOpenHelper.Callback(1) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS favorite_items (
                        id TEXT NOT NULL,
                        title TEXT NOT NULL,
                        subtitle TEXT NOT NULL,
                        artwork_url TEXT NOT NULL,
                        stream_url TEXT NOT NULL,
                        duration_ms INTEGER,
                        stream_type TEXT NOT NULL,
                        added_at_epoch_ms INTEGER NOT NULL,
                        PRIMARY KEY(id)
                    )
                    """.trimIndent()
                )
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.absolutePath)
                .callback(v1Callback)
                .build()
        )
        helper.writableDatabase.use { sqlite ->
            sqlite.execSQL(
                """
                INSERT INTO favorite_items (id, title, subtitle, artwork_url, stream_url, duration_ms, stream_type, added_at_epoch_ms)
                VALUES ('audius_v1_keep', 'V1 Vinyl Master', 'Analog Ensemble', '', 'https://example.com/v1.mp3', 210000, 'ON_DEMAND_TRACK', 1700000000000)
                """.trimIndent()
            )
        }
        helper.close()

        // 2. Open with Room v3 and real MIGRATION_1_2 + MIGRATION_2_3
        val migratedDb = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
            .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()

        try {
            val preserved = migratedDb.favoriteDao().observeAllFavorites().first()
            assertEquals(1, preserved.size)
            assertEquals("audius_v1_keep", preserved.first().id)
            assertEquals("V1 Vinyl Master", preserved.first().title)
            assertNull(preserved.first().artistId)

            // Verify v2 and v3 tables accept writes after migration
            migratedDb.playlistDao().upsertPlaylist(
                LocalPlaylistEntity(id = "pl_mig", name = "Post Migration", createdAtEpochMs = 1L, updatedAtEpochMs = 2L)
            )
            assertEquals(1, migratedDb.playlistDao().getPlaylistsWithTracksOnce().size)
            assertTrue(migratedDb.atrilDao().getPinnedItemsOnce().isEmpty())
            assertTrue(migratedDb.diaryDao().getAllDiaryEntriesOnce().isEmpty())
        } finally {
            migratedDb.close()
            dbFile.delete()
        }
    }

    @Test
    fun `All 7 Room DAOs persist, query, update, cascade delete cleanly`() = runTest {
        // FavoriteDao
        db.favoriteDao().upsertFavorite(
            FavoriteItemEntity(
                id = "fav_1",
                title = "Cut One",
                subtitle = "Artist A",
                artworkUrl = "",
                streamUrl = "https://example.com/1.mp3",
                durationMs = 180_000L,
                streamType = StreamType.ON_DEMAND_TRACK.name,
                artistId = "a1"
            )
        )
        assertTrue(db.favoriteDao().isFavorite("fav_1"))
        assertEquals(setOf("fav_1"), db.favoriteDao().observeFavoriteIds().first().toSet())

        // PlaylistDao (insert, rename, duplicate track guard, cascade delete)
        db.playlistDao().upsertPlaylist(
            LocalPlaylistEntity(id = "pl_1", name = "Night Tape", createdAtEpochMs = 10L, updatedAtEpochMs = 20L)
        )
        db.playlistDao().insertPlaylistTrack(
            PlaylistTrackEntity(
                playlistId = "pl_1",
                trackId = "t_1",
                title = "Track One",
                subtitle = "Artist A",
                artworkUrl = "",
                streamUrl = "https://example.com/1.mp3",
                durationMs = 180_000L,
                streamType = StreamType.ON_DEMAND_TRACK.name,
                sortOrder = 0,
                addedAtEpochMs = 30L
            )
        )
        assertTrue(db.playlistDao().containsTrack("pl_1", "t_1"))
        db.playlistDao().renamePlaylist("pl_1", "Midnight Tape")
        assertEquals("Midnight Tape", db.playlistDao().getPlaylistsWithTracksOnce().first().playlist.name)
        db.playlistDao().deletePlaylist("pl_1")
        assertTrue(db.playlistDao().getPlaylistsWithTracksOnce().isEmpty())
        assertFalse(db.playlistDao().containsTrack("pl_1", "t_1"))

        // FollowedArtistDao
        db.followedArtistDao().upsertFollowedArtist(
            FollowedArtistEntity(
                artistId = "a1",
                name = "Kissa Quartet",
                handle = "kissa",
                avatarUrl = "",
                isVerified = true,
                followedAtEpochMs = 100L
            )
        )
        assertTrue(db.followedArtistDao().isFollowing("a1"))
        db.followedArtistDao().updateLatestKnownTrackId("a1", "t99")
        assertEquals("t99", db.followedArtistDao().getFollowedArtistsOnce().first().latestKnownTrackId)
        db.followedArtistDao().unfollowArtist("a1")
        assertFalse(db.followedArtistDao().isFollowing("a1"))

        // OfflineDownloadDao
        db.offlineDownloadDao().upsertDownload(
            OfflineDownloadEntity(
                trackId = "t_dl",
                title = "Offline Master",
                subtitle = "Kissa",
                artworkUrl = "",
                streamUrl = "https://example.com/dl.mp3",
                durationMs = 200_000L,
                localFilePath = "/tmp/fake.audio",
                status = OfflineDownloadStatus.COMPLETED.name,
                progressPercent = 100,
                bytesDownloaded = 2048L,
                totalBytes = 2048L,
                updatedAtEpochMs = 500L
            )
        )
        assertEquals(1, db.offlineDownloadDao().getCompletedDownloadsOnce().size)
        db.offlineDownloadDao().deleteDownload("t_dl")
        assertTrue(db.offlineDownloadDao().getAllDownloadsOnce().isEmpty())

        // RecentSearchDao
        db.recentSearchDao().upsertSearch(RecentSearchEntity("ambient dub", 1000L))
        db.recentSearchDao().upsertSearch(RecentSearchEntity("analog jazz", 2000L))
        assertEquals(listOf("analog jazz", "ambient dub"), db.recentSearchDao().observeRecentSearches().first().map { it.query })
        db.recentSearchDao().deleteSearch("ambient dub")
        assertEquals(1, db.recentSearchDao().observeRecentSearches().first().size)
        db.recentSearchDao().clearAll()
        assertTrue(db.recentSearchDao().observeRecentSearches().first().isEmpty())
    }

    @Test
    fun `Atril pins fill 4 slots cleanly and rotate oldest slot FIFO on 5th pin`() = runTest {
        val items = listOf(TestFixtures.track1, TestFixtures.track2, TestFixtures.track3, TestFixtures.track4)
        items.forEachIndexed { index, item ->
            val slot = diaryRepo.pinToAtril(item)
            assertEquals(index, slot)
            Thread.sleep(2L) // guarantee distinct pinnedAtEpochMs ordering
        }
        assertEquals(4, diaryRepo.getPinnedAtrilOnce().size)

        // 5th item rotates oldest slot (slot 0 = track1)
        val rotatedSlot = diaryRepo.pinToAtril(TestFixtures.track5)
        assertEquals(0, rotatedSlot)
        val pinnedIds = diaryRepo.observePinnedAtrilIds().first()
        assertFalse(TestFixtures.track1.id in pinnedIds)
        assertTrue(TestFixtures.track5.id in pinnedIds)

        diaryRepo.unpinFromAtril(TestFixtures.track5.id)
        assertEquals(3, diaryRepo.getPinnedAtrilOnce().size)
    }

    @Test
    fun `Scrobbling 2_0 verifies thresholds without pause duplication and auto-logs album ignoring deluxe bloat`() = runTest {
        prefsRepo.setDiaryAutoLogEnabled(true)

        // Too short (< 50% of 240s and < 4m) -> unverified telemetry
        diaryRepo.recordPlaybackProgress(
            sessionKey = "sess_t1",
            item = TestFixtures.track1,
            albumContextItems = listOf(TestFixtures.track1, TestFixtures.track2, TestFixtures.track3),
            listenedMs = 45_000L,
            positionMs = 45_000L,
            durationMs = 240_000L,
            isTrackCompleted = false
        )
        assertFalse(db.diaryDao().getTelemetryBySession("sess_t1")!!.isVerifiedListen)
        assertTrue(diaryRepo.observeDiaryEntries().first().isEmpty())

        // Crosses >= 50% (125s of 240s) across resume -> verified telemetry (50% of 2 canonical tracks = 50% < 70%, still no album log)
        diaryRepo.recordPlaybackProgress(
            sessionKey = "sess_t1",
            item = TestFixtures.track1,
            albumContextItems = listOf(TestFixtures.track1, TestFixtures.track2, TestFixtures.track3),
            listenedMs = 125_000L,
            positionMs = 125_000L,
            durationMs = 240_000L,
            isTrackCompleted = false
        )
        assertTrue(db.diaryDao().getTelemetryBySession("sess_t1")!!.isVerifiedListen)
        assertTrue(diaryRepo.observeDiaryEntries().first().isEmpty())

        // Second canonical track crosses >= 50% (95s of 180s) -> 2/2 non-bloat canonical tracks verified (100% >= 70%), ignoring track3 Bonus Track!
        diaryRepo.recordPlaybackProgress(
            sessionKey = "sess_t2",
            item = TestFixtures.track2,
            albumContextItems = listOf(TestFixtures.track1, TestFixtures.track2, TestFixtures.track3),
            listenedMs = 95_000L,
            positionMs = 95_000L,
            durationMs = 180_000L,
            isTrackCompleted = false
        )
        val entries = diaryRepo.observeDiaryEntries().first()
        assertEquals(1, entries.size)
        assertTrue(entries.first().isAutoLogged)
        assertTrue(entries.first().isFirstPressing)
        assertEquals(1, entries.first().firstPressingNumber)

        // Live radio requires >= 300_000 ms (5m)
        diaryRepo.recordPlaybackProgress(
            sessionKey = "sess_r1",
            item = TestFixtures.radio1,
            albumContextItems = emptyList(),
            listenedMs = 180_000L,
            positionMs = 180_000L,
            durationMs = 0L,
            isTrackCompleted = false
        )
        assertFalse(db.diaryDao().getTelemetryBySession("sess_r1")!!.isVerifiedListen)

        diaryRepo.recordPlaybackProgress(
            sessionKey = "sess_r1",
            item = TestFixtures.radio1,
            albumContextItems = emptyList(),
            listenedMs = 305_000L,
            positionMs = 305_000L,
            durationMs = 0L,
            isTrackCompleted = false
        )
        assertTrue(db.diaryDao().getTelemetryBySession("sess_r1")!!.isVerifiedListen)
        assertEquals(2, diaryRepo.observeDiaryEntries().first().size)
    }

    @Test
    fun `Manual diary CRUD, CanonicalEditionHelper, FirstPressingHelper, and WeeklyRecap work accurately`() = runTest {
        assertEquals("Blue Train", CanonicalEditionHelper.canonicalTitle("Blue Train (Deluxe Edition)"))
        assertTrue(CanonicalEditionHelper.isDeluxeBloatTrack("Demo (Bonus Track)"))
        assertTrue(FirstPressingHelper.isWithinFirstPressingWindow(Instant.now().minus(10, ChronoUnit.HOURS).toString()))
        assertFalse(FirstPressingHelper.isWithinFirstPressingWindow("2020-01-01T00:00:00Z"))

        val vinyl = diaryRepo.noteManualListen(
            title = "Kind of Blue (Remastered)",
            subtitle = "Miles Davis",
            format = ListenFormat.VINYL,
            note = "Clean Japanese pressing",
            sourceItem = TestFixtures.track1
        )
        assertEquals("Kind of Blue", vinyl.title)
        assertEquals(ListenFormat.VINYL, vinyl.format)
        assertTrue(vinyl.isFirstPressing)
        assertEquals(1, vinyl.firstPressingNumber)

        diaryRepo.updateDiaryEntry(vinyl.id, ListenFormat.CD, "Updated note")
        val updated = diaryRepo.observeDiaryEntries().first().single()
        assertEquals(ListenFormat.CD, updated.format)
        assertEquals("Updated note", updated.note)

        val recap = diaryRepo.getWeeklyRecapOnce()
        assertEquals(1, recap.items.size)
        assertEquals("Kind of Blue", recap.items.first().title)

        diaryRepo.deleteDiaryEntry(vinyl.id)
        assertTrue(diaryRepo.observeDiaryEntries().first().isEmpty())
    }
}
