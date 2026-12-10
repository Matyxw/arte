package com.sonorastream.app.presentation

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.ServiceConnection
import android.os.Looper
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasScrollToKeyAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkManager
import com.sonorastream.app.FakeAudiusApiService
import com.sonorastream.app.FakeRadioBrowserApiService
import com.sonorastream.app.TestFixtures
import com.sonorastream.app.data.local.AppDatabase
import com.sonorastream.app.data.local.entity.OfflineDownloadEntity
import com.sonorastream.app.data.offline.CacheMaintenanceManager
import com.sonorastream.app.data.offline.OfflineDownloadManager
import com.sonorastream.app.data.preferences.AudioPreferencesRepository
import com.sonorastream.app.data.repository.DiaryRepositoryImpl
import com.sonorastream.app.data.repository.MusicRepositoryImpl
import com.sonorastream.app.data.repository.ShelfRepositoryImpl
import com.sonorastream.app.data.worker.ArtistReleaseNotificationScheduler
import com.sonorastream.app.data.worker.WeeklyRecapNotificationScheduler
import com.sonorastream.app.domain.model.AppIconVariant
import com.sonorastream.app.domain.model.AudioPreferences
import com.sonorastream.app.domain.model.DiaryEntry
import com.sonorastream.app.domain.model.EbuR128Mode
import com.sonorastream.app.domain.model.LinerPolarityPreference
import com.sonorastream.app.domain.model.ListenFormat
import com.sonorastream.app.domain.model.LocalPlaylist
import com.sonorastream.app.domain.model.OfflineDownloadItem
import com.sonorastream.app.domain.model.OfflineDownloadStatus
import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.domain.model.StreamType
import com.sonorastream.app.domain.model.ThemePolarity
import com.sonorastream.app.domain.model.WeeklyRecapItem
import com.sonorastream.app.domain.model.WeeklyRecapSummary
import com.sonorastream.app.domain.usecase.ExportShelfUseCase
import com.sonorastream.app.domain.usecase.SearchCatalogUseCase
import com.sonorastream.app.media.PendingQueueRequest
import com.sonorastream.app.media.PlaybackController
import com.sonorastream.app.media.PlaybackProgress
import com.sonorastream.app.media.PlaybackState
import com.sonorastream.app.media.SignalOutputRoute
import com.sonorastream.app.media.SignalPathInfo
import com.sonorastream.app.media.dsp.EbuR128AudioProcessor
import com.sonorastream.app.media.dsp.SonicLogoPlayer
import com.sonorastream.app.media.usb.UsbDirectAudioManager
import com.sonorastream.app.presentation.artist.ArtistScreen
import com.sonorastream.app.presentation.artist.ArtistViewModel
import com.sonorastream.app.presentation.atmosphere.AmbientBleedEngine
import com.sonorastream.app.presentation.components.AddToPlaylistBottomSheet
import com.sonorastream.app.presentation.components.Cut33BottomBar
import com.sonorastream.app.presentation.components.Cut33ItemActionSheet
import com.sonorastream.app.presentation.components.Cut33NavigationRail
import com.sonorastream.app.presentation.components.PendingQueueConfirmationSheet
import com.sonorastream.app.presentation.components.SignalPathBottomSheet
import com.sonorastream.app.presentation.detail.ItemDetailScreen
import com.sonorastream.app.presentation.diary.DiaryScreen
import com.sonorastream.app.presentation.diary.DiaryViewModel
import com.sonorastream.app.presentation.home.HomeScreen
import com.sonorastream.app.presentation.home.HomeViewModel
import com.sonorastream.app.presentation.library.LibraryScreen
import com.sonorastream.app.presentation.library.LibraryViewModel
import com.sonorastream.app.presentation.navigation.Screen
import com.sonorastream.app.presentation.player.FullPlayerSheet
import com.sonorastream.app.presentation.player.MiniPlayerBar
import com.sonorastream.app.presentation.player.PlayerUiState
import com.sonorastream.app.presentation.search.SearchScreen
import com.sonorastream.app.presentation.search.SearchViewModel
import com.sonorastream.app.presentation.settings.SettingsScreen
import com.sonorastream.app.presentation.settings.SettingsViewModel
import com.sonorastream.app.presentation.share.ObiCardPayload
import com.sonorastream.app.presentation.share.ObiCardTemplate
import com.sonorastream.app.presentation.share.ObiShareBottomSheet
import com.sonorastream.app.presentation.theme.Cut33Theme
import com.sonorastream.app.widget.Cut33WidgetSnapshotStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.nio.file.Files
import java.time.Duration
import java.util.concurrent.Executor

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class, qualifiers = "w411dp-h915dp-xxhdpi")
class UserJourneyUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var fakeAudius: FakeAudiusApiService
    private lateinit var fakeRadio: FakeRadioBrowserApiService
    private lateinit var prefsRepo: AudioPreferencesRepository
    private lateinit var musicRepo: MusicRepositoryImpl
    private lateinit var offlineManager: OfflineDownloadManager
    private lateinit var shelfRepo: ShelfRepositoryImpl
    private lateinit var diaryRepo: DiaryRepositoryImpl
    private lateinit var bleedEngine: AmbientBleedEngine

    @Before
    fun setUp() = runBlocking {
        app = ApplicationProvider.getApplicationContext()
        context = TestFixtures.dataStoreSafeContext(app)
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
        bleedEngine = AmbientBleedEngine(context, Dispatchers.Default)
    }

    @After
    fun tearDown() {
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList())
        db.close()
    }

    private fun waitUntilSettled(timeoutMillis: Long = 5_000L, predicate: () -> Boolean) {
        composeRule.waitUntil(timeoutMillis = timeoutMillis) {
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50))
            predicate()
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        composeRule.waitForIdle()
    }

    private fun clickLazyItem(tag: String) {
        val listNode = composeRule.onNode(
            hasScrollToNodeAction() and
                SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)
        )
        listNode.performScrollToNode(hasTestTag(tag))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(tag).performClick()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        composeRule.waitForIdle()
    }

    @Test
    fun navigationChrome_switchesAllFourDestinations_onCompactBottomBarAndExpandedRail() {
        var currentRoute by mutableStateOf(Screen.Room.route)
        val visited = mutableListOf<String>()

        composeRule.setContent {
            Cut33Theme(darkTheme = true) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Cut33BottomBar(
                        currentRoute = currentRoute,
                        onSelectDestination = { screen ->
                            currentRoute = screen.route
                            visited.add("bar:${screen.route}")
                        }
                    )
                    Cut33NavigationRail(
                        currentRoute = currentRoute,
                        onSelectDestination = { screen ->
                            currentRoute = screen.route
                            visited.add("rail:${screen.route}")
                        }
                    )
                }
            }
        }

        // Click every bottom bar destination
        listOf(Screen.Catalog, Screen.Shelf, Screen.Diary, Screen.Room).forEach { screen ->
            composeRule.onNodeWithTag("nav_tab_${screen.route}").performClick()
            composeRule.waitForIdle()
            assertEquals(screen.route, currentRoute)
        }

        // Click every navigation rail destination
        listOf(Screen.Catalog, Screen.Shelf, Screen.Diary, Screen.Room).forEach { screen ->
            composeRule.onNodeWithTag("nav_rail_${screen.route}").performClick()
            composeRule.waitForIdle()
            assertEquals(screen.route, currentRoute)
        }

        assertEquals(8, visited.size)
    }

    @Test
    fun homeScreen_exercisesSettingsThemeTabsCountryChipsAtrilEditUnpinPlayAndRows() {
        runBlocking {
            diaryRepo.pinToAtril(TestFixtures.track1, slotIndex = 0)
        }
        val vm = HomeViewModel(musicRepo, diaryRepo)

        var settingsClicks = 0
        var themeToggles = 0
        var openedDetail: PlayableItem? = null
        var moreActionItem: PlayableItem? = null
        val playedQueues = mutableListOf<Pair<List<PlayableItem>, Int>>()

        composeRule.setContent {
            Cut33Theme(darkTheme = true) {
                HomeScreen(
                    currentPlayingId = TestFixtures.track1.id,
                    isPlaying = true,
                    favoriteIds = setOf(TestFixtures.track1.id),
                    onPlayQueue = { items, idx -> playedQueues.add(items to idx) },
                    onOpenDetail = { openedDetail = it },
                    onMoreActions = { moreActionItem = it },
                    onOpenSettings = { settingsClicks++ },
                    contentBottomPadding = 80.dp,
                    isDarkTheme = true,
                    onToggleTheme = { themeToggles++ },
                    viewModel = vm
                )
            }
        }

        waitUntilSettled(timeoutMillis = 5_000L) {
            vm.uiState.value.tracks.isNotEmpty() && vm.uiState.value.pinnedAtrilIds.isNotEmpty()
        }

        // Top bar buttons: Settings + Polarity toggle
        composeRule.onNodeWithTag("room_settings_button").performClick()
        composeRule.onNodeWithTag("theme_polarity_toggle").performClick()
        composeRule.waitForIdle()
        assertEquals(1, settingsClicks)
        assertEquals(1, themeToggles)

        // Atril grid: play tile, toggle edit mode, unpin pinned slot
        composeRule.onNodeWithTag("atril_play_${TestFixtures.track1.id}").performClick()
        composeRule.waitForIdle()
        assertTrue(playedQueues.isNotEmpty())

        composeRule.onNodeWithTag("atril_rotate_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("atril_unpin_${TestFixtures.track1.id}").performClick()
        waitUntilSettled(timeoutMillis = 5_000L) { vm.uiState.value.pinnedAtrilIds.isEmpty() }

        // House selection CTA + More + Card tap
        clickLazyItem("house_selection_play_cta")
        clickLazyItem("house_selection_more")
        assertNotNull(moreActionItem)

        // Track row: play + more + detail click
        clickLazyItem("row_play_${TestFixtures.track4.id}")
        clickLazyItem("row_more_${TestFixtures.track4.id}")
        assertEquals(TestFixtures.track4.id, moreActionItem?.id)
        clickLazyItem("playable_row_${TestFixtures.track4.id}")
        assertEquals(TestFixtures.track4.id, openedDetail?.id)

        // Switch to Radios tab & pick ES country chip & play radio row
        composeRule.onNodeWithTag("room_tab_radios").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("country_chip_ES").performClick()
        waitUntilSettled(timeoutMillis = 5_000L) {
            vm.uiState.value.selectedCountryCode == "ES" && vm.uiState.value.radios.isNotEmpty()
        }
        clickLazyItem("row_play_radio_r3")
        assertEquals("radio_r3", playedQueues.last().first[playedQueues.last().second].id)
    }

    @Test
    fun homeScreen_showsErrorRetryAndRecoversOnClick() {
        fakeAudius.shouldFailNextCall = true
        val vm = HomeViewModel(musicRepo, diaryRepo)

        composeRule.setContent {
            Cut33Theme(darkTheme = true) {
                HomeScreen(
                    currentPlayingId = null,
                    isPlaying = false,
                    favoriteIds = emptySet(),
                    onPlayQueue = { _, _ -> },
                    onOpenDetail = {},
                    onMoreActions = {},
                    onOpenSettings = {},
                    contentBottomPadding = 0.dp,
                    isDarkTheme = true,
                    onToggleTheme = {},
                    viewModel = vm
                )
            }
        }

        waitUntilSettled(timeoutMillis = 5_000L) { vm.uiState.value.tracksError != null }
        composeRule.onNodeWithTag("error_retry_button").performScrollTo().assertIsDisplayed().performClick()
        waitUntilSettled(timeoutMillis = 5_000L) { vm.uiState.value.tracks.isNotEmpty() }
        composeRule.onNodeWithTag("room_house_selection").assertIsDisplayed()
    }

    @Test
    fun searchScreen_exercisesQuickTagsCountryDoorsSearchInputFiltersArtistClickClearAndRecents() {
        val vm = SearchViewModel(SearchCatalogUseCase(musicRepo), musicRepo)
        var openedArtistId: String? = null
        var openedDetail: PlayableItem? = null
        var moreItem: PlayableItem? = null
        var played: PlayableItem? = null

        composeRule.setContent {
            Cut33Theme(darkTheme = true) {
                SearchScreen(
                    currentPlayingId = null,
                    isPlaying = false,
                    favoriteIds = emptySet(),
                    onPlayQueue = { list, idx -> played = list[idx] },
                    onOpenDetail = { openedDetail = it },
                    onOpenArtist = { openedArtistId = it },
                    onMoreActions = { moreItem = it },
                    contentBottomPadding = 80.dp,
                    viewModel = vm
                )
            }
        }

        // 1. Click a genre quick tag -> populates query & runs debounced search
        clickLazyItem("catalog_tag_jazz")
        waitUntilSettled(timeoutMillis = 5_000L) {
            vm.uiState.value.hasSearched && !vm.uiState.value.isLoading && vm.uiState.value.tracks.isNotEmpty()
        }

        // 2. Test all 4 filter chips
        listOf("tracks", "artists", "radios", "all").forEach { filter ->
            composeRule.onNodeWithTag("catalog_filter_$filter").performClick()
            composeRule.waitForIdle()
        }

        // 3. Click artist row, track play, track more, track detail
        clickLazyItem("catalog_artist_row_${TestFixtures.artist1.id}")
        assertEquals(TestFixtures.artist1.id, openedArtistId)
        clickLazyItem("row_play_${TestFixtures.track1.id}")
        assertEquals(TestFixtures.track1.id, played?.id)
        clickLazyItem("row_more_${TestFixtures.track1.id}")
        assertEquals(TestFixtures.track1.id, moreItem?.id)
        clickLazyItem("playable_row_${TestFixtures.track1.id}")
        assertEquals(TestFixtures.track1.id, openedDetail?.id)

        // 4. Clear search & verify recent search clear button works
        composeRule.onNodeWithTag("catalog_search_clear").performClick()
        composeRule.waitForIdle()
        clickLazyItem("catalog_clear_recent")
        waitUntilSettled(timeoutMillis = 5_000L) { vm.uiState.value.recentSearches.isEmpty() }

        // 5. Open a country door (ES -> Spain)
        clickLazyItem("catalog_country_es")
        waitUntilSettled(timeoutMillis = 5_000L) {
            vm.uiState.value.selectedCountryLabel != null && !vm.uiState.value.isLoading
        }
        clickLazyItem("row_play_radio_r3")
        assertEquals("radio_r3", played?.id)

        // 6. Type manually into catalog_search_input
        composeRule.onNodeWithTag("catalog_search_clear").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("catalog_search_input").performTextInput("Signal")
        waitUntilSettled(timeoutMillis = 5_000L) {
            vm.uiState.value.tracks.any { it.id == TestFixtures.track4.id }
        }
    }

    @Test
    fun libraryScreen_exercisesAllTabsSpinesToggleFollowedArtistPlaylistsCrudFilterSortAndOfflineDelete() {
        runBlocking {
            musicRepo.toggleFavorite(TestFixtures.track1)
            musicRepo.toggleFavorite(TestFixtures.radio1)
            musicRepo.toggleFollowArtist(TestFixtures.artist1, TestFixtures.track1.id)
            db.offlineDownloadDao().upsertDownload(
                OfflineDownloadEntity(
                    trackId = TestFixtures.track2.id,
                    title = TestFixtures.track2.title,
                    subtitle = TestFixtures.track2.subtitle,
                    artworkUrl = "",
                    streamUrl = TestFixtures.track2.streamUrl,
                    durationMs = TestFixtures.track2.durationMs,
                    localFilePath = "/tmp/offline_t2.audio",
                    status = OfflineDownloadStatus.COMPLETED.name,
                    progressPercent = 100,
                    bytesDownloaded = 4096L,
                    totalBytes = 4096L,
                    updatedAtEpochMs = System.currentTimeMillis()
                )
            )
        }
        val vm = LibraryViewModel(musicRepo, shelfRepo)
        var openedArtistId: String? = null
        var openedDetail: PlayableItem? = null
        var playedItem: PlayableItem? = null

        composeRule.setContent {
            Cut33Theme(darkTheme = true) {
                LibraryScreen(
                    currentPlayingId = null,
                    isPlaying = false,
                    favoriteIds = setOf(TestFixtures.track1.id, TestFixtures.radio1.id),
                    onPlayQueue = { list, idx -> playedItem = list[idx] },
                    onOpenDetail = { openedDetail = it },
                    onOpenArtist = { openedArtistId = it },
                    onMoreActions = {},
                    contentBottomPadding = 80.dp,
                    viewModel = vm
                )
            }
        }

        waitUntilSettled(timeoutMillis = 5_000L) { vm.uiState.value.allFavorites.size == 2 }

        // Followed artist chip on Cuts tab
        composeRule.onNodeWithTag("shelf_followed_artist_${TestFixtures.artist1.id}").performClick()
        composeRule.waitForIdle()
        assertEquals(TestFixtures.artist1.id, openedArtistId)

        // Toggle Covers <-> Spines and play spine row
        composeRule.onNodeWithTag("shelf_view_mode_toggle").performClick()
        composeRule.waitForIdle()
        clickLazyItem("shelf_spine_row_${TestFixtures.track1.id}")
        assertEquals(TestFixtures.track1.id, openedDetail?.id)
        composeRule.onNodeWithTag("shelf_view_mode_toggle").performClick()
        composeRule.waitForIdle()

        // Radios tab
        composeRule.onNodeWithTag("shelf_tab_radios").performClick()
        composeRule.waitForIdle()
        clickLazyItem("row_play_${TestFixtures.radio1.id}")
        assertEquals(TestFixtures.radio1.id, playedItem?.id)

        // Playlists tab: create playlist -> add track -> open detail -> filter -> sort -> back -> delete
        composeRule.onNodeWithTag("shelf_tab_playlists").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("shelf_create_playlist_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("playlist_name_sheet_input").performTextInput("Evening Jazz")
        composeRule.onNodeWithTag("playlist_name_sheet_confirm").performClick()
        waitUntilSettled(timeoutMillis = 5_000L) { vm.uiState.value.playlists.size == 1 }

        val createdPlaylistId = vm.uiState.value.playlists.first().id
        runBlocking {
            shelfRepo.addTrackToPlaylist(createdPlaylistId, TestFixtures.track1)
        }
        waitUntilSettled(timeoutMillis = 5_000L) { vm.uiState.value.playlists.first().tracks.size == 1 }

        composeRule.onNodeWithTag("playlist_row_$createdPlaylistId").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("playlist_filter_input").performTextInput("Midnight")
        composeRule.onNodeWithTag("playlist_sort_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("playlist_detail_back").performClick()
        composeRule.waitForIdle()

        // Downloads tab: tap row & delete download
        composeRule.onNodeWithTag("shelf_tab_downloads").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("offline_row_${TestFixtures.track2.id}").assertIsDisplayed()
        composeRule.onNodeWithTag("offline_delete_${TestFixtures.track2.id}").performClick()
        waitUntilSettled(timeoutMillis = 5_000L) { vm.uiState.value.downloads.isEmpty() }
    }

    @Test
    fun itemDetailAndArtistScreen_exercisesAllButtonsActionsAndCollections() {
        val log = mutableListOf<String>()
        val artistVm = ArtistViewModel(musicRepo)
        var showArtist by mutableStateOf(false)

        composeRule.setContent {
            Cut33Theme(darkTheme = true) {
                if (!showArtist) {
                    ItemDetailScreen(
                        item = TestFixtures.track1,
                        isActive = false,
                        isPlaying = false,
                        isFavorite = false,
                        ambientBleedEngine = bleedEngine,
                        onBack = { log.add("detail_back") },
                        onPlayNow = { log.add("detail_play") },
                        onPlayNext = { log.add("detail_play_next") },
                        onAddToQueue = { log.add("detail_add_queue") },
                        onToggleFavorite = { log.add("detail_favorite") },
                        onMoreActions = { log.add("detail_more") },
                        contentBottomPadding = 80.dp,
                        offlineDownload = OfflineDownloadItem(
                            item = TestFixtures.track1,
                            status = OfflineDownloadStatus.NONE,
                            progressPercent = 0,
                            bytesDownloaded = 0L,
                            totalBytes = 0L,
                            localFilePath = null
                        ),
                        isPinnedToAtril = false,
                        onOpenArtist = {
                            log.add("detail_artist:$it")
                            showArtist = true
                        },
                        onToggleDownload = { log.add("detail_download") },
                        onOpenAddToPlaylist = { log.add("detail_playlist") },
                        onTogglePinAtril = { log.add("detail_atril") },
                        onNoteListen = { log.add("detail_note") },
                        onShareObi = { log.add("detail_obi") },
                        onShareFirstPressingCredits = { log.add("detail_credits") }
                    )
                } else {
                    ArtistScreen(
                        artistId = TestFixtures.artist1.id,
                        currentPlayingId = null,
                        isPlaying = false,
                        favoriteIds = emptySet(),
                        onBack = { log.add("artist_back") },
                        onPlayQueue = { items, idx -> log.add("artist_play:${items[idx].id}") },
                        onOpenDetail = { log.add("artist_detail:${it.id}") },
                        onMoreActions = { log.add("artist_more:${it.id}") },
                        contentBottomPadding = 80.dp,
                        onShareFirstPressingCredits = { log.add("artist_credits:${it.profile.id}") },
                        viewModel = artistVm
                    )
                }
            }
        }

        // Click every button on ItemDetailScreen
        listOf(
            "detail_back_button",
            "detail_more_button",
            "detail_play_cta",
            "detail_shelf_button",
            "detail_offline_download_button",
            "detail_share_obi_button",
            "detail_pin_atril_button",
            "detail_note_listen_button",
            "detail_first_pressing_credits_button",
            "detail_go_to_artist_button"
        ).forEach { tag ->
            clickLazyItem(tag)
        }
        assertTrue(showArtist)

        // Wait for ArtistDetail load
        waitUntilSettled(timeoutMillis = 5_000L) { artistVm.uiState.value.detail != null }

        composeRule.onNodeWithTag("artist_direct_press_badge").assertIsDisplayed()
        // Top header back button lives outside the LazyColumn
        composeRule.onNodeWithTag("artist_back_button").performClick()
        composeRule.waitForIdle()
        listOf(
            "artist_play_all_button",
            "artist_follow_button",
            "artist_first_pressing_credits_button",
            "collection_play_col_1"
        ).forEach { tag ->
            clickLazyItem(tag)
        }
        waitUntilSettled(timeoutMillis = 5_000L) { artistVm.uiState.value.isFollowing }

        assertTrue("detail_play" in log)
        assertTrue("detail_credits" in log)
        assertTrue("artist_back" in log)
        assertTrue("artist_play:${TestFixtures.track1.id}" in log)
        assertTrue("artist_credits:${TestFixtures.artist1.id}" in log)
    }

    @Test
    fun diaryAndSharingFlows_exercisesGhostModeManualNoteFormatsEditShareDeleteWeeklyRecapAndObiSheet() {
        val diaryVm = DiaryViewModel(diaryRepo, prefsRepo)
        var obiPayload by mutableStateOf<ObiCardPayload?>(null)
        var sharedEntryCallback: DiaryEntry? = null
        var sharedRecapCallback: WeeklyRecapSummary? = null

        composeRule.setContent {
            Cut33Theme(darkTheme = true) {
                DiaryScreen(
                    contentBottomPadding = 80.dp,
                    onOpenDetail = {},
                    onShareEntry = { entry ->
                        sharedEntryCallback = entry
                        obiPayload = ObiCardPayload(
                            template = ObiCardTemplate.OBI_LISTENING_CARD,
                            title = entry.title,
                            subtitle = entry.subtitle,
                            catalogCode = entry.catalogCode,
                            sourceLabel = "Vinyl",
                            artworkUrl = entry.artworkUrl,
                            quote = entry.note,
                            sourceItem = entry.toPlayableItemOrNull()
                        )
                    },
                    onShareWeeklyRecap = { recap ->
                        sharedRecapCallback = recap
                    },
                    onShowMessage = {},
                    viewModel = diaryVm
                )

                obiPayload?.let { payload ->
                    ObiShareBottomSheet(
                        payload = payload,
                        initialDarkTheme = true,
                        onDismiss = { obiPayload = null }
                    )
                }
            }
        }

        composeRule.waitForIdle()
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        // 1. Toggle Ghost Mode
        composeRule.onNodeWithTag("diary_ghost_mode_toggle").performClick()
        waitUntilSettled(timeoutMillis = 5_000L) { !diaryVm.uiState.value.ghostModeEnabled }

        // 2. Open NoteListenBottomSheet & cycle all 4 format chips, input text, save
        composeRule.onNodeWithTag("diary_note_listen_cta").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("note_listen_sheet").assertIsDisplayed()

        listOf("digital", "cd", "live", "vinyl").forEach { fmt ->
            composeRule.onNodeWithTag("format_chip_$fmt").performScrollTo().performClick()
        }
        composeRule.onNodeWithTag("note_listen_title_input").performScrollTo().performTextInput("Kind of Blue")
        composeRule.onNodeWithTag("note_listen_artist_input").performScrollTo().performTextInput("Miles Davis")
        composeRule.onNodeWithTag("note_listen_note_input").performScrollTo().performTextInput("First Japanese mono pressing")
        composeRule.onNodeWithTag("note_listen_save_button").performScrollTo().performClick()

        waitUntilSettled(timeoutMillis = 5_000L) { diaryVm.uiState.value.entries.size == 1 }
        val entryId = diaryVm.uiState.value.entries.first().id

        // 3. Edit entry via sheet
        clickLazyItem("diary_edit_$entryId")
        composeRule.onNodeWithTag("format_chip_cd").performScrollTo().performClick()
        composeRule.onNodeWithTag("note_listen_note_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("note_listen_note_input").performTextInput("SACD master check")
        composeRule.onNodeWithTag("note_listen_save_button").performScrollTo().performClick()
        waitUntilSettled(timeoutMillis = 5_000L) {
            diaryVm.uiState.value.entries.firstOrNull()?.format == ListenFormat.CD
        }

        // 4. Open ObiShareBottomSheet from entry -> toggle 9:16/4:5 & Room/Paper & edit quote & tap Share CTA
        clickLazyItem("diary_share_$entryId")
        assertNotNull(sharedEntryCallback)
        composeRule.onNodeWithTag("obi_share_bottom_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("obi_aspect_4_5").performScrollTo().performClick()
        composeRule.onNodeWithTag("obi_aspect_9_16").performScrollTo().performClick()
        composeRule.onNodeWithTag("obi_theme_paper").performScrollTo().performClick()
        composeRule.onNodeWithTag("obi_theme_room").performScrollTo().performClick()
        composeRule.onNodeWithTag("obi_quote_input").performScrollTo().performTextInput(" — Mint")
        composeRule.onNodeWithTag("obi_share_image_cta").performScrollTo().assertIsDisplayed()
        obiPayload = null
        composeRule.waitForIdle()

        // 5. Open WeeklyRecapBottomSheet & tap share poster
        clickLazyItem("diary_weekly_recap_cta")
        composeRule.onNodeWithTag("weekly_recap_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("weekly_recap_share_button").performScrollTo().performClick()
        assertNotNull(sharedRecapCallback)

        composeRule.waitForIdle()
        clickLazyItem("diary_delete_$entryId")
        waitUntilSettled(timeoutMillis = 5_000L) { diaryVm.uiState.value.entries.isEmpty() }
    }

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    @Test
    fun playerChromeAndActionSheets_exercisesMiniPlayerFullPlayerAllStageTabsAndEveryActionSheet() {
        val log = mutableListOf<String>()
        val progressFlow = MutableStateFlow(
            PlaybackProgress(positionMs = 60_000L, durationMs = 240_000L, isLive = false)
        )
        val uiState = PlayerUiState(
            playback = PlaybackState(
                currentItem = TestFixtures.track1,
                isPlaying = true,
                hasPrevious = true,
                hasNext = true,
                queueItems = listOf(TestFixtures.track1, TestFixtures.track2, TestFixtures.track4),
                currentQueueIndex = 0,
                hasManualQueue = true,
                shuffleEnabled = false,
                repeatMode = Player.REPEAT_MODE_OFF,
                signalPath = SignalPathInfo(
                    codecLabel = "FLAC",
                    mimeType = "audio/flac",
                    sampleRateHz = 48_000,
                    bitrateBps = 960_000,
                    channelCount = 2,
                    outputRoute = SignalOutputRoute.OS_MIXER,
                    ebuR128Mode = EbuR128Mode.ALBUM,
                    ebuR128Active = true,
                    ebuAppliedGainDb = -1.4f
                )
            ),
            favoriteIds = setOf(TestFixtures.track1.id),
            favorites = listOf(TestFixtures.track1),
            playlists = listOf(
                LocalPlaylist(
                    id = "pl_1",
                    name = "Studio Cuts",
                    tracks = listOf(TestFixtures.track2),
                    createdAtEpochMs = 1L,
                    updatedAtEpochMs = 2L
                )
            )
        )

        var mode by mutableStateOf("mini_and_full")
        var activeSheet by mutableStateOf<String?>("action_sheet")

        composeRule.setContent {
            Cut33Theme(darkTheme = true) {
                Column(modifier = Modifier.fillMaxSize()) {
                    if (mode == "mini_only") {
                        MiniPlayerBar(
                            uiState = uiState,
                            playbackProgressFlow = progressFlow,
                            onExpandPlayer = { log.add("mini_expand") },
                            onTogglePlayPause = { log.add("mini_play_pause") },
                            onToggleFavorite = { log.add("mini_favorite") },
                            onSkipToNext = { log.add("mini_next") },
                            onSkipToPrevious = { log.add("mini_prev") }
                        )
                    } else {
                        FullPlayerSheet(
                            uiState = uiState,
                            playbackProgressFlow = progressFlow,
                            appDarkTheme = true,
                            ambientBleedEngine = bleedEngine,
                            onDismiss = { log.add("full_dismiss") },
                            onTogglePlayPause = { log.add("full_play_pause") },
                            onSeekTo = { log.add("full_seek:$it") },
                            onSeekBy = { log.add("full_seek_by:$it") },
                            onSkipToNext = { log.add("full_next") },
                            onSkipToPrevious = { log.add("full_prev") },
                            onToggleShuffle = { log.add("full_shuffle") },
                            onCycleRepeatMode = { log.add("full_repeat") },
                            onToggleFavorite = { log.add("full_favorite") },
                            onOpenSignalPath = { log.add("full_signal_path") },
                            onOpenMoreActions = { log.add("full_more") },
                            onJumpToQueueIndex = { log.add("queue_jump:$it") },
                            onMoveQueueItem = { f, t -> log.add("queue_move:$f->$t") },
                            onRemoveQueueItem = { log.add("queue_remove:$it") },
                            widthSizeClass = WindowWidthSizeClass.Compact
                        )
                    }

                    when (activeSheet) {
                        "action_sheet" -> Cut33ItemActionSheet(
                            item = TestFixtures.track1,
                            isFavorite = false,
                            onDismiss = { activeSheet = null },
                            onPlayNow = { log.add("sheet_play_now") },
                            onPlayNext = { log.add("sheet_play_next") },
                            onAddToEnd = { log.add("sheet_add_end") },
                            onToggleFavorite = { log.add("sheet_toggle_shelf") },
                            onOpenDetail = { log.add("sheet_open_detail") },
                            onOpenSignalPath = { log.add("sheet_open_signal_path") },
                            offlineDownload = null,
                            isPinnedToAtril = false,
                            onOpenArtist = { log.add("sheet_open_artist") },
                            onAddToPlaylist = { log.add("sheet_add_to_playlist") },
                            onToggleOfflineDownload = { log.add("sheet_toggle_offline") },
                            onTogglePinAtril = { log.add("sheet_toggle_atril") },
                            onNoteListen = { log.add("sheet_note_listen") },
                            onShareObi = { log.add("sheet_share_obi") }
                        )
                        "playlist_sheet" -> AddToPlaylistBottomSheet(
                            track = TestFixtures.track1,
                            playlists = uiState.playlists,
                            onSelectPlaylist = { pl, _ -> log.add("add_pl:${pl.id}") },
                            onCreatePlaylist = { log.add("create_pl:$it") },
                            onDismiss = { activeSheet = null }
                        )
                        "signal_sheet" -> SignalPathBottomSheet(
                            signalPath = uiState.playback.signalPath,
                            preferences = AudioPreferences(),
                            onDismiss = { activeSheet = null },
                            onSelectEbuR128Mode = { log.add("signal_ebu:${it.name}") },
                            onToggleUsbDirectMode = { log.add("signal_usb:$it") },
                            onToggleSeekprint = { log.add("signal_seekprint:$it") }
                        )
                        "pending_sheet" -> PendingQueueConfirmationSheet(
                            pending = PendingQueueRequest(
                                items = listOf(TestFixtures.track4),
                                startIndex = 0,
                                activeUpcomingCount = 2
                            ),
                            onReplaceQueue = { log.add("pending_replace") },
                            onPlayNext = { log.add("pending_next") },
                            onDismiss = { activeSheet = null }
                        )
                    }
                }
            }
        }

        // 1. Cut33ItemActionSheet — click all 12 rows (reopening as each row dismisses)
        val sheetRows = listOf(
            "sheet_play_now",
            "sheet_play_next",
            "sheet_add_end",
            "sheet_toggle_shelf",
            "sheet_add_to_playlist",
            "sheet_toggle_offline",
            "sheet_toggle_atril",
            "sheet_note_listen",
            "sheet_share_obi",
            "sheet_open_artist",
            "sheet_open_detail",
            "sheet_open_signal_path"
        )
        sheetRows.forEach { tag ->
            activeSheet = "action_sheet"
            composeRule.waitForIdle()
            composeRule.onNodeWithTag(tag).performScrollTo().performClick()
            composeRule.waitForIdle()
        }
        sheetRows.forEach { expected -> assertTrue("Missing callback $expected", expected in log) }

        // 2. AddToPlaylistBottomSheet
        activeSheet = "playlist_sheet"
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("new_playlist_inline_input").performScrollTo().performTextInput("Vinyl Vault")
        composeRule.onNodeWithTag("new_playlist_inline_create").performScrollTo().performClick()
        composeRule.onNodeWithTag("add_to_playlist_row_pl_1").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue("create_pl:Vinyl Vault" in log)
        assertTrue("add_pl:pl_1" in log)

        // 3. SignalPathBottomSheet
        activeSheet = "signal_sheet"
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("signal_ebu_cut").performScrollTo().performClick()
        composeRule.onNodeWithTag("signal_ebu_off").performScrollTo().performClick()
        composeRule.onNodeWithTag("signal_usb_direct_switch").performScrollTo().performClick()
        composeRule.onNodeWithTag("signal_seekprint_switch").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue("signal_ebu:CUT" in log)
        assertTrue("signal_ebu:OFF" in log)
        assertTrue("signal_usb:true" in log)
        assertTrue("signal_seekprint:true" in log)

        // 4. PendingQueueConfirmationSheet
        activeSheet = "pending_sheet"
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("queue_confirm_replace").performClick()
        composeRule.onNodeWithTag("queue_confirm_play_next").performClick()
        composeRule.onNodeWithTag("queue_confirm_cancel").performClick()
        composeRule.waitForIdle()
        assertTrue("pending_replace" in log)
        assertTrue("pending_next" in log)

        // 5. FullPlayerSheet (Stand -> Transport + Jump +/-10 -> Liner Notes -> Up Next)
        composeRule.onNodeWithTag("full_player_shelf_button").performClick()
        composeRule.onNodeWithTag("full_player_shuffle_button").performClick()
        composeRule.onNodeWithTag("full_player_prev_button").performClick()
        composeRule.onNodeWithTag("full_player_play_pause_button").performClick()
        composeRule.onNodeWithTag("full_player_next_button").performClick()
        composeRule.onNodeWithTag("full_player_repeat_button").performClick()
        composeRule.onNodeWithTag("stage_jump_back_10").performClick()
        composeRule.onNodeWithTag("stage_jump_forward_10").performClick()
        composeRule.onNodeWithTag("full_player_scrubber").assertIsDisplayed()

        composeRule.onNodeWithTag("stage_tab_liner").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("stage_liner_notes_content").assertIsDisplayed()

        composeRule.onNodeWithTag("stage_tab_up_next").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("stage_up_next_content").assertIsDisplayed()

        composeRule.onNodeWithTag("stage_tab_stand").performClick()
        composeRule.waitForIdle()

        assertTrue("full_play_pause" in log)
        assertTrue("full_shuffle" in log)
        assertTrue("full_repeat" in log)
        assertTrue("full_seek_by:-10000" in log)
        assertTrue("full_seek_by:10000" in log)

        // 6. MiniPlayerBar
        mode = "mini_only"
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("mini_player_shelf_button").performClick()
        composeRule.onNodeWithTag("mini_player_play_pause_button").performClick()
        composeRule.onNodeWithTag("mini_player_bar").performClick()
        composeRule.waitForIdle()
        assertTrue("mini_favorite" in log)
        assertTrue("mini_play_pause" in log)
        assertTrue("mini_expand" in log)
    }

    @androidx.annotation.OptIn(UnstableApi::class)
    @Test
    fun settingsScreen_exercisesAllAppearanceAudioPrivacyStorageAndNotificationControls() {
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        Shadows.shadowOf(app).setBindServiceCallsOnServiceConnectedDirectly(false)
        if (!WorkManager.isInitialized()) {
            WorkManager.initialize(context, Configuration.Builder().build())
        }

        val tempCacheDir = Files.createTempDirectory("cut33_settings_cache").toFile()
        val simpleCache = SimpleCache(tempCacheDir, NoOpCacheEvictor(), StandaloneDatabaseProvider(context))
        try {
            val cacheManager = CacheMaintenanceManager(context, simpleCache, Dispatchers.Unconfined)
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
            val noBindControllerContext = object : ContextWrapper(context) {
                override fun bindService(service: Intent, conn: ServiceConnection, flags: Int): Boolean = false
                override fun bindService(
                    service: Intent,
                    flags: Int,
                    executor: Executor,
                    conn: ServiceConnection
                ): Boolean = false
            }
            val playbackController = PlaybackController(
                context = noBindControllerContext,
                audioPreferencesRepository = prefsRepo,
                usbDirectAudioManager = UsbDirectAudioManager(context),
                ebuR128AudioProcessor = EbuR128AudioProcessor(),
                sonicLogoPlayer = SonicLogoPlayer(Dispatchers.Unconfined),
                diaryRepository = diaryRepo,
                widgetSnapshotStore = Cut33WidgetSnapshotStore(context, Dispatchers.Unconfined),
                activeMediaRegistry = com.sonorastream.app.media.ActiveMediaRegistry()
            )
            val settingsVm = SettingsViewModel(
                context = context,
                audioPreferencesRepository = prefsRepo,
                shelfRepository = shelfRepo,
                cacheMaintenanceManager = cacheManager,
                exportShelfUseCase = exportUseCase,
                artistReleaseNotificationScheduler = ArtistReleaseNotificationScheduler(context),
                weeklyRecapNotificationScheduler = WeeklyRecapNotificationScheduler(context),
                playbackController = playbackController
            )

            var backClicks = 0
            var signalPathClicks = 0
            val toastMessages = mutableListOf<Int>()

            composeRule.setContent {
                Cut33Theme(darkTheme = true) {
                    SettingsScreen(
                        onBack = { backClicks++ },
                        onOpenSignalPath = { signalPathClicks++ },
                        onShowMessage = { toastMessages.add(it) },
                        contentBottomPadding = 80.dp,
                        viewModel = settingsVm
                    )
                }
            }

            composeRule.waitForIdle()

            // Header buttons
            composeRule.onNodeWithTag("settings_back_button").performClick()
            composeRule.onNodeWithTag("settings_signal_path_button").performClick()
            composeRule.waitForIdle()
            assertEquals(1, backClicks)
            assertEquals(1, signalPathClicks)

            // Appearance: Theme, Liner, Icon, Ambient Bleed, Micro Grain, Language chip
            clickLazyItem("settings_language_en")
            clickLazyItem("settings_language_system")
            clickLazyItem("settings_theme_paper")
            clickLazyItem("settings_liner_night")
            clickLazyItem("settings_icon_paper")
            clickLazyItem("settings_ambient_bleed_switch")
            clickLazyItem("settings_micro_grain_switch")

            // Audio: EBU R128 modes, USB Direct, Seekprint, Sonic Logo
            clickLazyItem("settings_ebu_cut")
            clickLazyItem("settings_usb_direct_switch")
            clickLazyItem("settings_seekprint_switch")
            clickLazyItem("settings_sonic_logo_switch")

            // Privacy & Diary: Ghost Mode, Auto-log, Weekly Recap
            clickLazyItem("settings_ghost_mode_switch")
            clickLazyItem("settings_diary_autolog_switch")
            clickLazyItem("settings_weekly_recap_switch")

            // Storage & Notifications
            clickLazyItem("settings_clear_cache_row")
            clickLazyItem("settings_artist_notifications_switch")

            waitUntilSettled(timeoutMillis = 5_000L) {
                settingsVm.uiState.value.preferences.artistReleaseNotificationsEnabled &&
                    toastMessages.isNotEmpty()
            }

            val finalPrefs = runBlocking { prefsRepo.preferences.first() }
            assertEquals(ThemePolarity.PAPER, finalPrefs.themePolarity)
            assertEquals(LinerPolarityPreference.NIGHT, finalPrefs.linerPolarityPreference)
            assertEquals(AppIconVariant.PAPER, finalPrefs.appIconVariant)
            assertFalse(finalPrefs.ambientBleedEnabled)
            assertFalse(finalPrefs.microGrainEnabled)
            assertEquals(EbuR128Mode.CUT, finalPrefs.ebuR128Mode)
            assertTrue(finalPrefs.usbDirectModeOptIn)
            assertTrue(finalPrefs.seekprintEnabled)
            assertTrue(finalPrefs.sonicLogoEnabled)
            assertFalse(finalPrefs.ghostModeEnabled)
            assertTrue(finalPrefs.diaryAutoLogEnabled)
            assertTrue(finalPrefs.weeklyRecapEnabled)
            assertTrue(finalPrefs.artistReleaseNotificationsEnabled)
            assertTrue(toastMessages.isNotEmpty())
        } finally {
            simpleCache.release()
            tempCacheDir.deleteRecursively()
        }
    }
}
