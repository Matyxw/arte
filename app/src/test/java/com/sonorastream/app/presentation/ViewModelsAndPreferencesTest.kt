package com.sonorastream.app.presentation

import android.app.Application
import android.content.Context
import android.net.Uri
import android.os.Looper
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.test.core.app.ApplicationProvider
import com.sonorastream.app.FakeAudiusApiService
import com.sonorastream.app.FakeRadioBrowserApiService
import com.sonorastream.app.TestFixtures
import com.sonorastream.app.data.local.AppDatabase
import com.sonorastream.app.data.offline.CacheMaintenanceManager
import com.sonorastream.app.data.offline.OfflineDownloadManager
import com.sonorastream.app.data.preferences.AudioPreferencesRepository
import com.sonorastream.app.data.repository.DiaryRepositoryImpl
import com.sonorastream.app.data.repository.MusicRepositoryImpl
import com.sonorastream.app.data.repository.ShelfRepositoryImpl
import com.sonorastream.app.domain.model.AppIconVariant
import com.sonorastream.app.domain.model.EbuR128Mode
import com.sonorastream.app.domain.model.LinerPolarityPreference
import com.sonorastream.app.domain.model.ListenFormat
import com.sonorastream.app.domain.model.PlaylistSortOrder
import com.sonorastream.app.domain.model.ShelfViewMode
import com.sonorastream.app.domain.model.ThemePolarity
import com.sonorastream.app.domain.usecase.ExportShelfUseCase
import com.sonorastream.app.domain.usecase.SearchCatalogUseCase
import com.sonorastream.app.presentation.artist.ArtistViewModel
import com.sonorastream.app.presentation.diary.DiaryViewModel
import com.sonorastream.app.presentation.home.HomeTab
import com.sonorastream.app.presentation.home.HomeViewModel
import com.sonorastream.app.presentation.library.LibraryTab
import com.sonorastream.app.presentation.library.LibraryViewModel
import com.sonorastream.app.presentation.search.SearchFilter
import com.sonorastream.app.presentation.search.SearchViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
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
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class ViewModelsAndPreferencesTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var fakeAudius: FakeAudiusApiService
    private lateinit var fakeRadio: FakeRadioBrowserApiService
    private lateinit var prefsRepo: AudioPreferencesRepository
    private lateinit var musicRepo: MusicRepositoryImpl
    private lateinit var offlineManager: OfflineDownloadManager
    private lateinit var shelfRepo: ShelfRepositoryImpl
    private lateinit var diaryRepo: DiaryRepositoryImpl

    private val testMainDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() = runBlocking {
        Dispatchers.setMain(testMainDispatcher)
        context = TestFixtures.dataStoreSafeContext(ApplicationProvider.getApplicationContext())
        db = TestFixtures.inMemoryDb(context)
        fakeAudius = FakeAudiusApiService()
        fakeRadio = FakeRadioBrowserApiService()
        prefsRepo = AudioPreferencesRepository(context)
        TestFixtures.resetAudioPreferences(prefsRepo)
        musicRepo = MusicRepositoryImpl(
            context = context,
            audiusApi = fakeAudius,
            radioBrowserApi = fakeRadio,
            favoriteDao = db.favoriteDao(),
            followedArtistDao = db.followedArtistDao(),
            recentSearchDao = db.recentSearchDao(),
            ioDispatcher = Dispatchers.Unconfined
        )
        offlineManager = OfflineDownloadManager(
            context = context,
            okHttpClient = OkHttpClient(),
            offlineDownloadDao = db.offlineDownloadDao(),
            ioDispatcher = Dispatchers.Unconfined
        )
        shelfRepo = ShelfRepositoryImpl(
            playlistDao = db.playlistDao(),
            offlineDownloadManager = offlineManager,
            ioDispatcher = Dispatchers.Unconfined
        )
        diaryRepo = DiaryRepositoryImpl(
            diaryDao = db.diaryDao(),
            atrilDao = db.atrilDao(),
            audioPreferencesRepository = prefsRepo,
            ioDispatcher = Dispatchers.Unconfined
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        db.close()
    }

    @Test
    fun `HomeViewModel loads tracks and radios, handles errors with retry, and manages 4-slot Atril`() {
        runBlocking {
        fakeAudius.shouldFailNextCall = true
        val vm = HomeViewModel(musicRepo, diaryRepo)

        val errState = vm.uiState.first { !it.isLoadingTracks }
        assertNotNull(errState.tracksError)
        assertTrue(errState.tracks.isEmpty())

        // Retry tracks
        vm.loadTrendingTracks()
        val loaded = vm.uiState.first { !it.isLoadingTracks && it.tracks.isNotEmpty() }
        assertNull(loaded.tracksError)
        assertEquals(4, loaded.tracks.size)
        assertEquals("Midnight Lathe", loaded.houseSelection?.title)

        // Switch to RADIOS & pick JP
        vm.selectTab(HomeTab.RADIOS)
        vm.selectRadioCountry("JP")
        val radioState = vm.uiState.first { !it.isLoadingRadios && it.selectedCountryCode == "JP" }
        assertEquals("Shibuya FM", radioState.radios.first().title)

        // Refresh active tab
        vm.refreshCurrentTab()
        assertFalse(vm.uiState.value.isRefreshing)

        // Pin & unpin Atril
        vm.pinToAtril(TestFixtures.track4)
        val pinnedState = vm.uiState.first { TestFixtures.track4.id in it.pinnedAtrilIds }
        assertEquals(TestFixtures.track4.id, pinnedState.atrilItems.first().id)
        vm.unpinFromAtril(TestFixtures.track4.id)
        vm.uiState.first { TestFixtures.track4.id !in it.pinnedAtrilIds }
        }
    }

    @Test
    fun `SearchViewModel debounces queries, switches filters, opens country doors, and clears recents`() {
        runBlocking {
            val vm = SearchViewModel(SearchCatalogUseCase(musicRepo), musicRepo)
            testMainDispatcher.scheduler.runCurrent()

            vm.onQueryChange("Jazz")
            testMainDispatcher.scheduler.advanceTimeBy(400L)
            testMainDispatcher.scheduler.runCurrent()

            val result = withTimeout(2_000L) {
                vm.uiState.first { it.hasSearched && !it.isLoading && it.tracks.isNotEmpty() }
            }
            assertTrue(result.artists.isNotEmpty())
            assertTrue(result.radios.isNotEmpty())
            val withRecent = withTimeout(2_000L) {
                vm.uiState.first { "Jazz" in it.recentSearches }
            }
            assertTrue("Jazz" in withRecent.recentSearches)

            vm.onSelectFilter(SearchFilter.ARTISTS)
            assertEquals(SearchFilter.ARTISTS, vm.uiState.value.selectedFilter)

            // Country door flow
            vm.selectCountryDoor("ES", "Spain")
            testMainDispatcher.scheduler.runCurrent()
            val countryResult = withTimeout(2_000L) {
                vm.uiState.first { it.selectedCountryLabel == "Spain" && it.hasSearched && !it.isLoading }
            }
            assertEquals(SearchFilter.RADIOS, countryResult.selectedFilter)
            assertEquals("Radio 3 RNE", countryResult.radios.first().title)

            // Error + retry on query
            vm.clearQuery()
            testMainDispatcher.scheduler.runCurrent()
            fakeAudius.failAlways = true
            fakeRadio.failAlways = true
            vm.onQueryChange("Kissa")
            testMainDispatcher.scheduler.advanceTimeBy(400L)
            testMainDispatcher.scheduler.runCurrent()
            withTimeout(2_000L) {
                vm.uiState.first { it.hasSearched && it.errorMessage != null }
            }

            fakeAudius.failAlways = false
            fakeRadio.failAlways = false
            vm.retrySearch()
            testMainDispatcher.scheduler.runCurrent()
            val recovered = withTimeout(2_000L) {
                vm.uiState.first { it.hasSearched && it.errorMessage == null && it.tracks.isNotEmpty() }
            }
            assertTrue(recovered.tracks.isNotEmpty())

            vm.deleteRecentSearch("Jazz")
            testMainDispatcher.scheduler.runCurrent()
            withTimeout(2_000L) { vm.uiState.first { "Jazz" !in it.recentSearches } }
            vm.clearRecentSearches()
            testMainDispatcher.scheduler.runCurrent()
            withTimeout(2_000L) { vm.uiState.first { it.recentSearches.isEmpty() } }
            Shadows.shadowOf(Looper.getMainLooper()).idle()
        }
    }

    @Test
    fun `LibraryViewModel covers all shelf tabs, spines toggle, playlist CRUD, filter and sort orders`() {
        runBlocking {
        musicRepo.toggleFavorite(TestFixtures.track1)
        musicRepo.toggleFavorite(TestFixtures.radio1)
        musicRepo.toggleFollowArtist(TestFixtures.artist1, TestFixtures.track1.id)
        val plId = shelfRepo.createPlaylist("Late Night", TestFixtures.track1)!!
        shelfRepo.addTrackToPlaylist(plId, TestFixtures.track4)

        val vm = LibraryViewModel(musicRepo, shelfRepo)
        val collector = launch { vm.uiState.collect {} }
        try {
            val initial = withTimeout(3_000L) { vm.uiState.first { it.allFavorites.size == 2 } }
            assertEquals(1, initial.savedCuts.size)
            assertEquals(1, initial.savedRadios.size)
            assertEquals(1, initial.followedArtists.size)

            vm.toggleViewMode()
            assertEquals(ShelfViewMode.SPINES, vm.uiState.first { it.viewMode == ShelfViewMode.SPINES }.viewMode)

            vm.selectTab(LibraryTab.PLAYLISTS)
            vm.openPlaylistDetail(plId)
            val detailState = vm.uiState.first { it.activePlaylist?.id == plId }
            assertEquals(2, detailState.filteredSortedPlaylistTracks(Locale.US).size)

            vm.updatePlaylistSearchQuery("Signal")
            assertEquals(1, vm.uiState.first { it.playlistSearchQuery == "Signal" }.filteredSortedPlaylistTracks(Locale.US).size)
            vm.updatePlaylistSearchQuery("")

            vm.cyclePlaylistSortOrder() // TITLE
            val byTitle = vm.uiState.first { it.playlistSortOrder == PlaylistSortOrder.TITLE }
            assertEquals("Midnight Lathe", byTitle.filteredSortedPlaylistTracks(Locale.US).first().title)

            vm.renamePlaylist(plId, "Late Night Vol. 2")
            assertEquals("Late Night Vol. 2", vm.uiState.first { it.activePlaylist?.name == "Late Night Vol. 2" }.activePlaylist?.name)

            vm.removeTrackFromPlaylist(plId, TestFixtures.track4.id)
            assertEquals(1, vm.uiState.first { it.activePlaylist?.tracks?.size == 1 }.activePlaylist?.tracks?.size)

            vm.closePlaylistDetail()
            assertNull(vm.uiState.first { it.selectedPlaylistId == null }.selectedPlaylistId)

            vm.deletePlaylist(plId)
            assertTrue(vm.uiState.first { it.playlists.isEmpty() }.playlists.isEmpty())
        } finally {
            collector.cancel()
        }
        }
    }

    @Test
    fun `DiaryViewModel and ArtistViewModel manage entries, ghost mode, follow and retry`() {
        runBlocking {
        val diaryVm = DiaryViewModel(diaryRepo, prefsRepo)
        val collector = launch { diaryVm.uiState.collect {} }
        try {
            val initial = withTimeout(3_000L) { diaryVm.uiState.first { it.ghostModeEnabled } }
            assertTrue(initial.ghostModeEnabled)

            diaryVm.toggleGhostMode()
            withTimeout(3_000L) { diaryVm.uiState.first { !it.ghostModeEnabled } }

            diaryVm.noteManualListen(
                title = "Live at Cafe Vinilo",
                subtitle = "Kissa Quartet",
                format = ListenFormat.LIVE_CONCERT,
                note = "Front row acoustic",
                sourceItem = TestFixtures.track1
            )
            val withEntry = withTimeout(3_000L) { diaryVm.uiState.first { it.entries.size == 1 } }
            assertEquals(1, withEntry.groupedByMonth.size)

            val entryId = withEntry.entries.first().id
            diaryVm.updateDiaryEntry(entryId, ListenFormat.VINYL, "Edited vinyl pressing")
            withTimeout(3_000L) {
                diaryVm.uiState.first { it.entries.firstOrNull()?.format == ListenFormat.VINYL }
            }

            diaryVm.deleteDiaryEntry(entryId)
            withTimeout(3_000L) { diaryVm.uiState.first { it.entries.isEmpty() } }
        } finally {
            collector.cancel()
        }

        val artistVm = ArtistViewModel(musicRepo)
        fakeAudius.shouldFailNextCall = true
        artistVm.loadArtist(TestFixtures.artist1.id)
        val err = artistVm.uiState.first { !it.isLoading }
        assertNotNull(err.errorMessage)

        artistVm.retry()
        val ok = artistVm.uiState.first { !it.isLoading && it.detail != null }
        assertEquals("Kissa Quartet", ok.detail?.profile?.name)
        assertFalse(ok.isFollowing)
        artistVm.toggleFollow()
        assertTrue(artistVm.uiState.first { it.isFollowing }.isFollowing)
        }
    }

    @androidx.annotation.OptIn(UnstableApi::class)
    @Test
    fun `AudioPreferencesRepository, CacheMaintenanceManager, and ExportShelfUseCase persist and export accurately`() {
        runBlocking {
        prefsRepo.setEbuR128Mode(EbuR128Mode.CUT)
        prefsRepo.setUsbDirectModeOptIn(true)
        prefsRepo.setSeekprintEnabled(true)
        prefsRepo.setThemePolarity(ThemePolarity.PAPER)
        prefsRepo.setLinerPolarityPreference(LinerPolarityPreference.NIGHT)
        prefsRepo.setAmbientBleedEnabled(false)
        prefsRepo.setMicroGrainEnabled(false)
        prefsRepo.setAppIconVariant(AppIconVariant.PAPER)
        prefsRepo.setSonicLogoEnabled(true)
        prefsRepo.setGhostModeEnabled(false)
        prefsRepo.setDiaryAutoLogEnabled(true)
        prefsRepo.setWeeklyRecapEnabled(true)
        prefsRepo.setArtistReleaseNotificationsEnabled(true)

        val prefs = prefsRepo.preferences.first()
        assertEquals(EbuR128Mode.CUT, prefs.ebuR128Mode)
        assertTrue(prefs.usbDirectModeOptIn)
        assertTrue(prefs.seekprintEnabled)
        assertEquals(ThemePolarity.PAPER, prefs.themePolarity)
        assertEquals(LinerPolarityPreference.NIGHT, prefs.linerPolarityPreference)
        assertFalse(prefs.ambientBleedEnabled)
        assertFalse(prefs.microGrainEnabled)
        assertEquals(AppIconVariant.PAPER, prefs.appIconVariant)
        assertTrue(prefs.sonicLogoEnabled)
        assertFalse(prefs.ghostModeEnabled)
        assertTrue(prefs.diaryAutoLogEnabled)
        assertTrue(prefs.weeklyRecapEnabled)
        assertTrue(prefs.artistReleaseNotificationsEnabled)

        // Seed offline file & temp cache and verify offline file survives clearTemporaryCache()
        val offlineDir = File(context.filesDir, "cut33_offline").apply { mkdirs() }
        val offlineTrack = File(offlineDir, "keep_me.audio").apply { writeText("FLAC_BYTES") }
        val tempCacheDir = Files.createTempDirectory("cut33_temp_simplecache").toFile()
        val simpleCache = SimpleCache(tempCacheDir, NoOpCacheEvictor(), StandaloneDatabaseProvider(context))
        try {
            val cacheManager = CacheMaintenanceManager(context, simpleCache, Dispatchers.Unconfined)
            cacheManager.clearTemporaryCache()
            assertTrue(offlineTrack.exists())
        } finally {
            simpleCache.release()
            offlineTrack.delete()
            tempCacheDir.deleteRecursively()
        }

        // Export portable JSON backup
        musicRepo.toggleFavorite(TestFixtures.track1)
        shelfRepo.createPlaylist("Export Tape", TestFixtures.track1)
        diaryRepo.pinToAtril(TestFixtures.track1, slotIndex = 0)
        diaryRepo.noteManualListen("Exported Album", "Kissa Quartet", ListenFormat.VINYL, "Mint")

        val exportFile = File(context.cacheDir, "cut33_backup_test.json").apply { delete() }
        val exportUseCase = ExportShelfUseCase(
            context = context,
            favoriteDao = db.favoriteDao(),
            playlistDao = db.playlistDao(),
            followedArtistDao = db.followedArtistDao(),
            offlineDownloadDao = db.offlineDownloadDao(),
            atrilDao = db.atrilDao(),
            diaryDao = db.diaryDao(),
            ioDispatcher = Dispatchers.Unconfined
        )
        val result = exportUseCase(Uri.fromFile(exportFile))
        assertTrue(result.isSuccess)
        val content = exportFile.readText()
        assertTrue(content.contains("cut33_shelf_v2"))
        assertTrue(content.contains("Export Tape"))
        assertTrue(content.contains("Exported Album"))
        exportFile.delete()
        }
    }
}
