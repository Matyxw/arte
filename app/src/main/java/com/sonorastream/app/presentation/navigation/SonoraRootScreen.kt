package com.sonorastream.app.presentation.navigation

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.windowsizeclass.WindowHeightSizeClass
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.sonorastream.app.R
import com.sonorastream.app.domain.model.OfflineDownloadStatus
import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.presentation.artist.ArtistScreen
import com.sonorastream.app.presentation.components.AddToPlaylistBottomSheet
import com.sonorastream.app.presentation.components.CastRouteButton
import com.sonorastream.app.presentation.components.Cut33BottomBar
import com.sonorastream.app.presentation.components.Cut33ItemActionSheet
import com.sonorastream.app.presentation.components.Cut33NavigationRail
import com.sonorastream.app.presentation.components.PendingQueueConfirmationSheet
import com.sonorastream.app.presentation.components.SignalPathBottomSheet
import com.sonorastream.app.presentation.detail.ItemDetailScreen
import com.sonorastream.app.presentation.diary.DiaryScreen
import com.sonorastream.app.presentation.diary.NoteListenBottomSheet
import com.sonorastream.app.presentation.home.HomeScreen
import com.sonorastream.app.presentation.library.LibraryScreen
import com.sonorastream.app.presentation.player.FullPlayerSheet
import com.sonorastream.app.presentation.player.MiniPlayerBar
import com.sonorastream.app.presentation.player.PlayerViewModel
import com.sonorastream.app.presentation.search.SearchScreen
import com.sonorastream.app.presentation.settings.SettingsScreen
import com.sonorastream.app.presentation.share.ObiCardPayload
import com.sonorastream.app.presentation.share.ObiShareBottomSheet
import com.sonorastream.app.presentation.theme.Cut33Motion
import com.sonorastream.app.presentation.theme.Cut33Theme
import com.sonorastream.app.presentation.theme.rememberReducedMotion
import kotlinx.coroutines.launch

private const val ROUTE_DETAIL = "detail/{itemId}"
private const val ROUTE_ARTIST = "artist/{artistId}"
private const val ROUTE_SETTINGS = "settings"

/**
 * Contenedor raíz adaptativo de CUT 33 (v7.0 §8 & §9):
 * - Un único SharedTransitionLayout raíz que coordina portadas List -> Detalle y MiniPlayer -> El Escenario.
 * - Cromo persistente (MiniPlayerBar + Cut33BottomBar/Rail) protegido con renderInSharedTransitionScopeOverlay.
 * - 4 destinos fijos (La Sala · Catálogo · Tu Estante · Diario) + Detalle de Obra + Artista + Ajustes.
 * - Adaptatividad WindowSizeClass (Compact BottomBar / Medium & Expanded NavigationRail + 2 paneles).
 */
@OptIn(ExperimentalSharedTransitionApi::class, androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi::class)
@Composable
fun SonoraRootScreen(
    isDarkTheme: Boolean,
    windowSizeClass: WindowSizeClass = WindowSizeClass.calculateFromSize(DpSize(412.dp, 915.dp)),
    hingeWidthDp: Dp = 0.dp,
    openWeeklyRecapFromNotification: Boolean = false,
    onWeeklyRecapHandled: () -> Unit = {},
    requestedTabRoute: String? = null,
    onRequestedTabHandled: () -> Unit = {},
    openFullPlayerRequest: Boolean = false,
    onFullPlayerRequestHandled: () -> Unit = {},
    playerViewModel: PlayerViewModel = hiltViewModel()
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current

    val playerUiState by playerViewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var isFullPlayerVisible by rememberSaveable { mutableStateOf(false) }
    var isSignalPathSheetVisible by rememberSaveable { mutableStateOf(false) }
    var actionSheetItem by remember { mutableStateOf<PlayableItem?>(null) }
    var addToPlaylistItem by remember { mutableStateOf<PlayableItem?>(null) }
    var obiSharePayload by remember { mutableStateOf<ObiCardPayload?>(null) }
    var noteListenSourceItem by remember { mutableStateOf<PlayableItem?>(null) }
    var isNoteListenOpen by remember { mutableStateOf(false) }
    var openWeeklyRecapSignal by remember { mutableStateOf(false) }

    val roomListState = rememberLazyListState()
    val catalogListState = rememberLazyListState()
    val shelfListState = rememberLazyListState()
    val diaryListState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotion()
    val colors = Cut33Theme.colors

    val isWideScreen = windowSizeClass.widthSizeClass != WindowWidthSizeClass.Compact ||
        windowSizeClass.heightSizeClass == WindowHeightSizeClass.Compact
    val isExpandedPane = windowSizeClass.widthSizeClass == WindowWidthSizeClass.Expanded

    LaunchedEffect(playerUiState.playback.errorMessage, isFullPlayerVisible) {
        val message = playerUiState.playback.errorMessage
        if (!message.isNullOrBlank() && !isFullPlayerVisible) {
            snackbarHostState.showSnackbar(message)
            playerViewModel.clearPlaybackError()
        }
    }

    val openDetail: (PlayableItem) -> Unit = { item ->
        playerViewModel.rememberItemForDetail(item)
        navController.navigate("detail/${Uri.encode(item.id)}") {
            launchSingleTop = true
        }
    }

    val openArtist: (String) -> Unit = { artistId ->
        if (artistId.isNotBlank()) {
            navController.navigate("artist/${Uri.encode(artistId)}") {
                launchSingleTop = true
            }
        }
    }

    val openSettings: () -> Unit = {
        navController.navigate(ROUTE_SETTINGS) {
            launchSingleTop = true
        }
    }

    val safePopBackStack: () -> Unit = {
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            navController.popBackStack()
        }
    }

    val showToastMessage: (Int) -> Unit = { msgRes ->
        coroutineScope.launch {
            snackbarHostState.showSnackbar(context.getString(msgRes))
        }
    }

    val showToastString: (String) -> Unit = { message ->
        coroutineScope.launch {
            snackbarHostState.showSnackbar(message)
        }
    }

    val handleToggleOfflineDownload: (PlayableItem) -> Unit = { target ->
        val existing = playerUiState.offlineDownloadsById[target.id]
        if (existing?.status == OfflineDownloadStatus.COMPLETED) {
            playerViewModel.removeOfflineDownload(target.id)
            showToastMessage(R.string.offline_deleted_toast)
        } else if (existing?.status != OfflineDownloadStatus.QUEUED &&
            existing?.status != OfflineDownloadStatus.DOWNLOADING
        ) {
            playerViewModel.enqueueOfflineDownload(target)
            showToastString(context.getString(R.string.offline_saving, existing?.progressPercent ?: 0))
        }
    }

    val onSelectDestination: (Screen) -> Unit = { screen ->
        if (currentRoute == screen.route) {
            coroutineScope.launch {
                when (screen) {
                    Screen.Room -> roomListState.animateScrollToItem(0)
                    Screen.Catalog -> catalogListState.animateScrollToItem(0)
                    Screen.Shelf -> shelfListState.animateScrollToItem(0)
                    Screen.Diary -> diaryListState.animateScrollToItem(0)
                }
            }
        } else {
            navController.navigate(screen.route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    LaunchedEffect(openWeeklyRecapFromNotification) {
        if (openWeeklyRecapFromNotification) {
            isFullPlayerVisible = false
            onSelectDestination(Screen.Diary)
            openWeeklyRecapSignal = true
            onWeeklyRecapHandled()
        }
    }

    LaunchedEffect(requestedTabRoute) {
        val tabRoute = requestedTabRoute ?: return@LaunchedEffect
        isFullPlayerVisible = false
        Screen.destinations.firstOrNull { it.route == tabRoute }?.let(onSelectDestination)
        onRequestedTabHandled()
    }

    LaunchedEffect(openFullPlayerRequest, playerUiState.currentItem) {
        if (openFullPlayerRequest) {
            if (playerUiState.currentItem != null) {
                isFullPlayerVisible = true
            }
            onFullPlayerRequestHandled()
        }
    }

    SharedTransitionLayout(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgCanvas)
    ) {
        val sharedScope = this

        Box(modifier = Modifier.fillMaxSize()) {
            Row(modifier = Modifier.fillMaxSize()) {
                if (isWideScreen) {
                    Cut33NavigationRail(
                        currentRoute = currentRoute,
                        onSelectDestination = onSelectDestination,
                        modifier = with(sharedScope) {
                            Modifier.renderInSharedTransitionScopeOverlay(zIndexInOverlay = 1f)
                        }
                    )
                }

                Scaffold(
                    modifier = Modifier.weight(1f),
                    containerColor = colors.bgCanvas,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = {
                        SnackbarHost(hostState = snackbarHostState) { data ->
                            Snackbar(
                                snackbarData = data,
                                shape = Cut33Theme.shapes.control,
                                containerColor = colors.bgElevated,
                                contentColor = colors.inkPrimary,
                                actionColor = colors.accentVermilion
                            )
                        }
                    },
                    bottomBar = {
                        Column(
                            modifier = with(sharedScope) {
                                Modifier.renderInSharedTransitionScopeOverlay(zIndexInOverlay = 1f)
                            }
                        ) {
                            AnimatedVisibility(
                                visible = playerUiState.currentItem != null && !isFullPlayerVisible,
                                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(tween(Cut33Motion.REDUCED_FADE_MS)),
                                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(tween(Cut33Motion.REDUCED_FADE_MS))
                            ) {
                                MiniPlayerBar(
                                    uiState = playerUiState,
                                    onExpandPlayer = { isFullPlayerVisible = true },
                                    onTogglePlayPause = playerViewModel::togglePlayPause,
                                    onToggleFavorite = playerViewModel::toggleFavorite,
                                    onSkipToNext = playerViewModel::skipToNext,
                                    onSkipToPrevious = playerViewModel::skipToPrevious,
                                    sharedTransitionScope = sharedScope,
                                    animatedVisibilityScope = this
                                )
                            }

                            if (!isWideScreen) {
                                Cut33BottomBar(
                                    currentRoute = currentRoute,
                                    onSelectDestination = onSelectDestination
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    val currentPlayingId = playerUiState.currentItem?.id
                    val isPlaying = playerUiState.playback.isPlaying
                    val favoriteIds = playerUiState.favoriteIds

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .consumeWindowInsets(innerPadding)
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = Screen.Room.route,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            composable(Screen.Room.route) {
                                HomeScreen(
                                    currentPlayingId = currentPlayingId,
                                    isPlaying = isPlaying,
                                    favoriteIds = favoriteIds,
                                    onPlayQueue = playerViewModel::playQueue,
                                    onOpenDetail = openDetail,
                                    onMoreActions = { actionSheetItem = it },
                                    onOpenSettings = openSettings,
                                    contentBottomPadding = 24.dp,
                                    isDarkTheme = isDarkTheme,
                                    onToggleTheme = {
                                        playerViewModel.toggleQuickThemePolarity(isDarkTheme)
                                    },
                                    isExpandedPane = isExpandedPane,
                                    hingeWidthDp = hingeWidthDp,
                                    listState = roomListState,
                                    sharedTransitionScope = sharedScope,
                                    animatedVisibilityScope = this
                                )
                            }

                            composable(Screen.Catalog.route) {
                                SearchScreen(
                                    currentPlayingId = currentPlayingId,
                                    isPlaying = isPlaying,
                                    favoriteIds = favoriteIds,
                                    onPlayQueue = playerViewModel::playQueue,
                                    onOpenDetail = openDetail,
                                    onOpenArtist = openArtist,
                                    onMoreActions = { actionSheetItem = it },
                                    contentBottomPadding = 24.dp,
                                    listState = catalogListState,
                                    sharedTransitionScope = sharedScope,
                                    animatedVisibilityScope = this
                                )
                            }

                            composable(Screen.Shelf.route) {
                                LibraryScreen(
                                    currentPlayingId = currentPlayingId,
                                    isPlaying = isPlaying,
                                    favoriteIds = favoriteIds,
                                    onPlayQueue = playerViewModel::playQueue,
                                    onOpenDetail = openDetail,
                                    onOpenArtist = openArtist,
                                    onMoreActions = { actionSheetItem = it },
                                    contentBottomPadding = 24.dp,
                                    isExpandedPane = isExpandedPane,
                                    listState = shelfListState,
                                    sharedTransitionScope = sharedScope,
                                    animatedVisibilityScope = this
                                )
                            }

                            composable(Screen.Diary.route) {
                                DiaryScreen(
                                    contentBottomPadding = 24.dp,
                                    onOpenDetail = openDetail,
                                    onShareEntry = { entry ->
                                        obiSharePayload = ObiCardPayload.fromDiaryEntry(entry, context)
                                    },
                                    onShareWeeklyRecap = { summary ->
                                        obiSharePayload = ObiCardPayload.fromWeeklyRecap(summary, context)
                                    },
                                    onShowMessage = showToastMessage,
                                    openWeeklyRecapSignal = openWeeklyRecapSignal,
                                    onWeeklyRecapSignalConsumed = { openWeeklyRecapSignal = false },
                                    listState = diaryListState
                                )
                            }

                            composable(
                                route = ROUTE_DETAIL,
                                arguments = listOf(navArgument("itemId") { type = NavType.StringType })
                            ) { entry ->
                                val encodedId = entry.arguments?.getString("itemId").orEmpty()
                                val decodedId = Uri.decode(encodedId)
                                val resolvedItem = playerViewModel.resolveDetailItem(decodedId)

                                if (resolvedItem != null) {
                                    ItemDetailScreen(
                                        item = resolvedItem,
                                        isActive = resolvedItem.id == currentPlayingId,
                                        isPlaying = isPlaying,
                                        isFavorite = resolvedItem.id in favoriteIds,
                                        ambientBleedEngine = playerViewModel.ambientBleedEngine,
                                        onBack = safePopBackStack,
                                        onPlayNow = {
                                            if (resolvedItem.id == currentPlayingId) {
                                                playerViewModel.togglePlayPause()
                                            } else {
                                                playerViewModel.playItemNow(resolvedItem)
                                            }
                                        },
                                        onPlayNext = {
                                            playerViewModel.playNext(resolvedItem)
                                            showToastMessage(R.string.queue_added_next)
                                        },
                                        onAddToQueue = {
                                            playerViewModel.addToQueue(resolvedItem)
                                            showToastMessage(R.string.queue_added_end)
                                        },
                                        onToggleFavorite = { playerViewModel.toggleFavorite(resolvedItem) },
                                        onMoreActions = { actionSheetItem = resolvedItem },
                                        contentBottomPadding = 24.dp,
                                        offlineDownload = playerUiState.offlineDownloadsById[resolvedItem.id],
                                        ambientBleedEnabled = playerUiState.audioPreferences.ambientBleedEnabled,
                                        isPinnedToAtril = resolvedItem.id in playerUiState.pinnedAtrilIds,
                                        onOpenArtist = openArtist,
                                        onToggleDownload = { handleToggleOfflineDownload(resolvedItem) },
                                        onOpenAddToPlaylist = { addToPlaylistItem = resolvedItem },
                                        onTogglePinAtril = {
                                            playerViewModel.togglePinToAtril(resolvedItem) { pinned ->
                                                showToastMessage(
                                                    if (pinned) R.string.atril_pinned_toast else R.string.atril_unpinned_toast
                                                )
                                            }
                                        },
                                        onNoteListen = {
                                            noteListenSourceItem = resolvedItem
                                            isNoteListenOpen = true
                                        },
                                        onShareObi = {
                                            obiSharePayload = ObiCardPayload.fromPlayableItem(resolvedItem, context)
                                        },
                                        onShareFirstPressingCredits = {
                                            obiSharePayload = ObiCardPayload.firstPressingCreditsFromItem(
                                                item = resolvedItem,
                                                context = context
                                            )
                                        },
                                        sharedTransitionScope = sharedScope,
                                        animatedVisibilityScope = this
                                    )
                                } else {
                                    LaunchedEffect(decodedId) {
                                        safePopBackStack()
                                    }
                                }
                            }

                            composable(
                                route = ROUTE_ARTIST,
                                arguments = listOf(navArgument("artistId") { type = NavType.StringType })
                            ) { entry ->
                                val encodedId = entry.arguments?.getString("artistId").orEmpty()
                                val decodedArtistId = Uri.decode(encodedId)

                                if (decodedArtistId.isNotBlank()) {
                                    ArtistScreen(
                                        artistId = decodedArtistId,
                                        currentPlayingId = currentPlayingId,
                                        isPlaying = isPlaying,
                                        favoriteIds = favoriteIds,
                                        onBack = safePopBackStack,
                                        onPlayQueue = playerViewModel::playQueue,
                                        onOpenDetail = openDetail,
                                        onMoreActions = { actionSheetItem = it },
                                        contentBottomPadding = 24.dp,
                                        onShareFirstPressingCredits = { detail ->
                                            obiSharePayload = ObiCardPayload.firstPressingCreditsFromArtist(
                                                detail = detail,
                                                context = context
                                            )
                                        },
                                        sharedTransitionScope = sharedScope,
                                        animatedVisibilityScope = this
                                    )
                                } else {
                                    LaunchedEffect(Unit) {
                                        safePopBackStack()
                                    }
                                }
                            }

                            composable(ROUTE_SETTINGS) {
                                SettingsScreen(
                                    onBack = safePopBackStack,
                                    onOpenSignalPath = { isSignalPathSheetVisible = true },
                                    onShowMessage = showToastMessage,
                                    contentBottomPadding = 24.dp
                                )
                            }
                        }
                    }
                }
            }

            // El Escenario (FullPlayerSheet) integrado dentro del SharedTransitionLayout raíz
            AnimatedVisibility(
                visible = isFullPlayerVisible && playerUiState.currentItem != null,
                enter = slideInVertically(
                    animationSpec = Cut33Motion.stageSheetSpec(reducedMotion),
                    initialOffsetY = { it }
                ) + fadeIn(tween(Cut33Motion.REDUCED_FADE_MS)),
                exit = slideOutVertically(
                    animationSpec = Cut33Motion.stageSheetSpec(reducedMotion),
                    targetOffsetY = { it }
                ) + fadeOut(tween(Cut33Motion.REDUCED_FADE_MS))
            ) {
                FullPlayerSheet(
                    uiState = playerUiState,
                    appDarkTheme = isDarkTheme,
                    ambientBleedEngine = playerViewModel.ambientBleedEngine,
                    onDismiss = { isFullPlayerVisible = false },
                    onTogglePlayPause = playerViewModel::togglePlayPause,
                    onSeekTo = playerViewModel::seekTo,
                    onSeekBy = playerViewModel::seekBy,
                    onSkipToNext = playerViewModel::skipToNext,
                    onSkipToPrevious = playerViewModel::skipToPrevious,
                    onToggleShuffle = playerViewModel::toggleShuffle,
                    onCycleRepeatMode = playerViewModel::cycleRepeatMode,
                    onToggleFavorite = playerViewModel::toggleFavorite,
                    onOpenSignalPath = { isSignalPathSheetVisible = true },
                    onOpenMoreActions = { actionSheetItem = it },
                    onJumpToQueueIndex = playerViewModel::jumpToQueueIndex,
                    onMoveQueueItem = playerViewModel::moveQueueItem,
                    onRemoveQueueItem = playerViewModel::removeQueueItem,
                    widthSizeClass = windowSizeClass.widthSizeClass,
                    hingeWidthDp = hingeWidthDp,
                    sharedTransitionScope = sharedScope,
                    animatedVisibilityScope = this
                )
            }
        }
    }

    // Hoja de Acciones (•••)
    actionSheetItem?.let { sheetItem ->
        Cut33ItemActionSheet(
            item = sheetItem,
            isFavorite = sheetItem.id in playerUiState.favoriteIds,
            onDismiss = { actionSheetItem = null },
            onPlayNow = { playerViewModel.playItemNow(sheetItem) },
            onPlayNext = {
                playerViewModel.playNext(sheetItem)
                showToastMessage(R.string.queue_added_next)
            },
            onAddToEnd = {
                playerViewModel.addToQueue(sheetItem)
                showToastMessage(R.string.queue_added_end)
            },
            onToggleFavorite = { playerViewModel.toggleFavorite(sheetItem) },
            onOpenDetail = {
                isFullPlayerVisible = false
                openDetail(sheetItem)
            },
            onOpenSignalPath = { isSignalPathSheetVisible = true },
            offlineDownload = playerUiState.offlineDownloadsById[sheetItem.id],
            isPinnedToAtril = sheetItem.id in playerUiState.pinnedAtrilIds,
            onOpenArtist = sheetItem.metadata.artistId?.takeIf { it.isNotBlank() }?.let { artistId ->
                {
                    isFullPlayerVisible = false
                    openArtist(artistId)
                }
            },
            onAddToPlaylist = { addToPlaylistItem = sheetItem },
            onToggleOfflineDownload = { handleToggleOfflineDownload(sheetItem) },
            onTogglePinAtril = {
                playerViewModel.togglePinToAtril(sheetItem) { pinned ->
                    showToastMessage(
                        if (pinned) R.string.atril_pinned_toast else R.string.atril_unpinned_toast
                    )
                }
            },
            onNoteListen = {
                noteListenSourceItem = sheetItem
                isNoteListenOpen = true
            },
            onShareObi = {
                obiSharePayload = ObiCardPayload.fromPlayableItem(sheetItem, context)
            }
        )
    }

    // Hoja Añadir a Playlist
    addToPlaylistItem?.let { trackForPlaylist ->
        AddToPlaylistBottomSheet(
            track = trackForPlaylist,
            playlists = playerUiState.playlists,
            onSelectPlaylist = { playlist, alreadyPresent ->
                if (alreadyPresent) {
                    showToastMessage(R.string.playlist_already_added)
                    addToPlaylistItem = null
                } else {
                    playerViewModel.addTrackToPlaylist(playlist.id, trackForPlaylist) { added ->
                        if (added) {
                            showToastString(context.getString(R.string.playlist_added_toast, playlist.name))
                        } else {
                            showToastMessage(R.string.playlist_already_added)
                        }
                        addToPlaylistItem = null
                    }
                }
            },
            onCreatePlaylist = { newName ->
                playerViewModel.createPlaylistAndAddTrack(newName, trackForPlaylist) { createdId ->
                    if (createdId != null) {
                        showToastString(context.getString(R.string.playlist_added_toast, newName))
                    }
                    addToPlaylistItem = null
                }
            },
            onDismiss = { addToPlaylistItem = null }
        )
    }

    // Hoja Anotar escucha (desde Detalle o Hoja •••)
    if (isNoteListenOpen) {
        val src = noteListenSourceItem
        NoteListenBottomSheet(
            initialTitle = src?.title.orEmpty(),
            initialSubtitle = src?.subtitle.orEmpty(),
            sourceItem = src,
            onSave = { title, subtitle, format, note ->
                playerViewModel.noteListen(
                    title = title,
                    subtitle = subtitle,
                    format = format,
                    note = note,
                    sourceItem = src
                ) {
                    isNoteListenOpen = false
                    noteListenSourceItem = null
                    showToastMessage(R.string.diary_entry_saved_toast)
                }
            },
            onDismiss = {
                isNoteListenOpen = false
                noteListenSourceItem = null
            }
        )
    }

    // Hoja Tarjeta Obi v7.0 / Primera Tirada / Resumen Semanal
    obiSharePayload?.let { payload ->
        ObiShareBottomSheet(
            payload = payload,
            initialDarkTheme = isDarkTheme,
            onDismiss = { obiSharePayload = null }
        )
    }

    // Hoja Ruta de Señal + Controles EBU R128 / USB Directo / Seekprint + Cast
    if (isSignalPathSheetVisible) {
        SignalPathBottomSheet(
            signalPath = playerUiState.playback.signalPath,
            preferences = playerUiState.audioPreferences,
            onDismiss = { isSignalPathSheetVisible = false },
            onSelectEbuR128Mode = playerViewModel::setEbuR128Mode,
            onToggleUsbDirectMode = playerViewModel::setUsbDirectModeOptIn,
            onToggleSeekprint = playerViewModel::setSeekprintEnabled,
            castOutputControl = {
                CastRouteButton(tintColor = colors.inkPrimary)
            }
        )
    }

    // Confirmación no invasiva de cola manual activa
    playerUiState.playback.pendingQueueConfirmation?.let { pending ->
        PendingQueueConfirmationSheet(
            pending = pending,
            onReplaceQueue = playerViewModel::confirmPendingReplaceQueue,
            onPlayNext = {
                playerViewModel.confirmPendingPlayNext()
                showToastMessage(R.string.queue_added_next)
            },
            onDismiss = playerViewModel::dismissPendingQueueConfirmation
        )
    }
}
