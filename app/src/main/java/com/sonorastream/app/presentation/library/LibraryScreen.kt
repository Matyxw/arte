package com.sonorastream.app.presentation.library

import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonorastream.app.R
import com.sonorastream.app.domain.model.ArtistProfile
import com.sonorastream.app.domain.model.LocalPlaylist
import com.sonorastream.app.domain.model.OfflineDownloadItem
import com.sonorastream.app.domain.model.OfflineDownloadStatus
import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.domain.model.PlaylistSortOrder
import com.sonorastream.app.domain.model.ShelfViewMode
import com.sonorastream.app.domain.model.StreamType
import com.sonorastream.app.presentation.components.Cut33Artwork
import com.sonorastream.app.presentation.components.Cut33FilterChip
import com.sonorastream.app.presentation.components.Cut33IconButton
import com.sonorastream.app.presentation.components.Cut33PrimaryButton
import com.sonorastream.app.presentation.components.Cut33SharedKeys
import com.sonorastream.app.presentation.components.EmptyStateView
import com.sonorastream.app.presentation.components.LegalAttributionBanner
import com.sonorastream.app.presentation.components.LiveBadge
import com.sonorastream.app.presentation.components.PlayableItemRow
import com.sonorastream.app.presentation.components.brand.Cut33Icons
import com.sonorastream.app.presentation.components.formatDurationMs
import com.sonorastream.app.presentation.haptics.Cut33HapticEvent
import com.sonorastream.app.presentation.haptics.rememberCut33Haptics
import com.sonorastream.app.presentation.i18n.cut33ActiveLocale
import com.sonorastream.app.presentation.theme.Cut33Theme
import java.util.Locale

/**
 * Tu Estante — Colección local completa (CUT 33 v7.0 §8.6 + Fase 3):
 * - Pestañas limpias sobre bg.canvas: Cortes Guardados · Emisoras · Playlists · Descargados.
 * - Selector dual Portadas / Lomos arquitectónico.
 * - Artistas Seguidos con navegación directa a ArtistScreen.
 * - Playlists CRUD locales en Room con búsqueda interna, orden y detalle adaptativo.
 * - Descargas offline reales en dispositivo (exclusivas de pistas Audius).
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun LibraryScreen(
    currentPlayingId: String?,
    isPlaying: Boolean,
    favoriteIds: Set<String>,
    onPlayQueue: (List<PlayableItem>, Int) -> Unit,
    onOpenDetail: (PlayableItem) -> Unit,
    onOpenArtist: (String) -> Unit,
    onMoreActions: (PlayableItem) -> Unit,
    contentBottomPadding: Dp,
    isExpandedPane: Boolean = false,
    listState: LazyListState = rememberLazyListState(),
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    viewModel: LibraryViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = Cut33Theme.colors
    val spacing = Cut33Theme.spacing
    val activeLocale = LocalContext.current.cut33ActiveLocale()

    var showCreatePlaylistSheet by rememberSaveable { mutableStateOf(false) }
    var renamePlaylistTarget by remember { mutableStateOf<LocalPlaylist?>(null) }
    var deletePlaylistTarget by remember { mutableStateOf<LocalPlaylist?>(null) }

    val activePlaylist = uiState.activePlaylist
    if (!isExpandedPane && uiState.selectedTab == LibraryTab.PLAYLISTS && activePlaylist != null) {
        BackHandler(onBack = viewModel::closePlaylistDetail)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgCanvas)
            .statusBarsPadding()
    ) {
        // Cabecera limpia sobre bg.canvas
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.screenHorizontal, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(Cut33Theme.shapes.control)
                            .background(colors.bgSurface1),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = Cut33Icons.ShelfSaved),
                            contentDescription = null,
                            tint = colors.accentVermilion,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column {
                        Text(
                            text = stringResource(id = R.string.nav_shelf),
                            style = Cut33Theme.typography.albumTitle,
                            color = colors.inkPrimary
                        )
                        Text(
                            text = pluralStringResource(
                                id = R.plurals.shelf_saved_count,
                                count = uiState.allFavorites.size,
                                uiState.allFavorites.size
                            ),
                            style = Cut33Theme.typography.archiveMono,
                            color = colors.inkMuted
                        )
                    }
                }

                Cut33IconButton(
                    onClick = viewModel::toggleViewMode,
                    containerColor = colors.bgSurface1,
                    modifier = Modifier.testTag("shelf_view_mode_toggle")
                ) {
                    Icon(
                        painter = painterResource(
                            id = if (uiState.viewMode == ShelfViewMode.COVERS) {
                                Cut33Icons.ViewSpines
                            } else {
                                Cut33Icons.ViewCovers
                            }
                        ),
                        contentDescription = stringResource(
                            id = if (uiState.viewMode == ShelfViewMode.COVERS) {
                                R.string.shelf_view_spines
                            } else {
                                R.string.shelf_view_covers
                            }
                        ),
                        tint = colors.inkPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val tabs = listOf(
                    LibraryTab.CUTS to stringResource(id = R.string.shelf_tab_cuts),
                    LibraryTab.RADIOS to stringResource(id = R.string.shelf_tab_radios),
                    LibraryTab.PLAYLISTS to stringResource(id = R.string.shelf_tab_playlists),
                    LibraryTab.DOWNLOADS to stringResource(id = R.string.shelf_tab_downloads)
                )
                tabs.forEach { (tab, label) ->
                    val count = when (tab) {
                        LibraryTab.CUTS -> uiState.savedCuts.size
                        LibraryTab.RADIOS -> uiState.savedRadios.size
                        LibraryTab.PLAYLISTS -> uiState.playlists.size
                        LibraryTab.DOWNLOADS -> uiState.downloads.size
                    }
                    Cut33FilterChip(
                        label = stringResource(id = R.string.count_paren_format, label, count),
                        selected = uiState.selectedTab == tab,
                        onClick = { viewModel.selectTab(tab) },
                        modifier = Modifier.testTag("shelf_tab_${tab.name.lowercase(Locale.ROOT)}")
                    )
                }
            }
        }

        HorizontalDivider(thickness = 0.5.dp, color = colors.borderSubtle)

        when (uiState.selectedTab) {
            LibraryTab.CUTS -> {
                ShelfCollectionContent(
                    items = uiState.savedCuts,
                    followedArtists = uiState.followedArtists,
                    viewMode = uiState.viewMode,
                    currentPlayingId = currentPlayingId,
                    isPlaying = isPlaying,
                    favoriteIds = favoriteIds,
                    emptyIcon = Cut33Icons.Shelf,
                    emptyTitle = stringResource(id = R.string.empty_shelf_title),
                    emptyBody = stringResource(id = R.string.empty_shelf_body),
                    onPlayQueue = onPlayQueue,
                    onOpenDetail = onOpenDetail,
                    onOpenArtist = onOpenArtist,
                    onMoreActions = onMoreActions,
                    contentBottomPadding = contentBottomPadding,
                    listState = listState,
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope
                )
            }

            LibraryTab.RADIOS -> {
                ShelfCollectionContent(
                    items = uiState.savedRadios,
                    followedArtists = emptyList(),
                    viewMode = uiState.viewMode,
                    currentPlayingId = currentPlayingId,
                    isPlaying = isPlaying,
                    favoriteIds = favoriteIds,
                    emptyIcon = Cut33Icons.Radio,
                    emptyTitle = stringResource(id = R.string.empty_shelf_title),
                    emptyBody = stringResource(id = R.string.empty_shelf_body),
                    onPlayQueue = onPlayQueue,
                    onOpenDetail = onOpenDetail,
                    onOpenArtist = onOpenArtist,
                    onMoreActions = onMoreActions,
                    contentBottomPadding = contentBottomPadding,
                    listState = listState,
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope
                )
            }

            LibraryTab.PLAYLISTS -> {
                if (isExpandedPane) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        Box(modifier = Modifier.weight(0.42f).fillMaxHeight()) {
                            PlaylistsListPane(
                                playlists = uiState.playlists,
                                activePlaylistId = activePlaylist?.id,
                                onCreatePlaylistClick = { showCreatePlaylistSheet = true },
                                onSelectPlaylist = { viewModel.openPlaylistDetail(it.id) },
                                onPlayPlaylist = { pl ->
                                    if (pl.tracks.isNotEmpty()) onPlayQueue(pl.tracks, 0)
                                },
                                onRenamePlaylist = { renamePlaylistTarget = it },
                                onDeletePlaylist = { deletePlaylistTarget = it },
                                contentBottomPadding = contentBottomPadding
                            )
                        }
                        VerticalDivider(thickness = 0.5.dp, color = colors.borderSubtle)
                        Box(modifier = Modifier.weight(0.58f).fillMaxHeight()) {
                            val detailPlaylist = activePlaylist ?: uiState.playlists.firstOrNull()
                            if (detailPlaylist != null) {
                                PlaylistDetailPane(
                                    playlist = detailPlaylist,
                                    tracks = if (activePlaylist != null) {
                                        uiState.filteredSortedPlaylistTracks(activeLocale)
                                    } else {
                                        detailPlaylist.tracks
                                    },
                                    viewMode = uiState.viewMode,
                                    searchQuery = if (activePlaylist != null) uiState.playlistSearchQuery else "",
                                    sortOrder = uiState.playlistSortOrder,
                                    currentPlayingId = currentPlayingId,
                                    isPlaying = isPlaying,
                                    favoriteIds = favoriteIds,
                                    showBackButton = false,
                                    onBack = viewModel::closePlaylistDetail,
                                    onSearchQueryChange = {
                                        if (activePlaylist == null) viewModel.openPlaylistDetail(detailPlaylist.id)
                                        viewModel.updatePlaylistSearchQuery(it)
                                    },
                                    onCycleSort = viewModel::cyclePlaylistSortOrder,
                                    onPlayQueue = onPlayQueue,
                                    onOpenDetail = onOpenDetail,
                                    onMoreActions = onMoreActions,
                                    onRemoveTrack = { trackId ->
                                        viewModel.removeTrackFromPlaylist(detailPlaylist.id, trackId)
                                    },
                                    contentBottomPadding = contentBottomPadding,
                                    sharedTransitionScope = sharedTransitionScope,
                                    animatedVisibilityScope = animatedVisibilityScope
                                )
                            } else {
                                EmptyStateView(
                                    iconRes = Cut33Icons.PlaylistAdd,
                                    title = stringResource(id = R.string.shelf_tab_playlists),
                                    description = stringResource(id = R.string.playlist_empty)
                                )
                            }
                        }
                    }
                } else if (activePlaylist != null) {
                    PlaylistDetailPane(
                        playlist = activePlaylist,
                        tracks = uiState.filteredSortedPlaylistTracks(activeLocale),
                        viewMode = uiState.viewMode,
                        searchQuery = uiState.playlistSearchQuery,
                        sortOrder = uiState.playlistSortOrder,
                        currentPlayingId = currentPlayingId,
                        isPlaying = isPlaying,
                        favoriteIds = favoriteIds,
                        showBackButton = true,
                        onBack = viewModel::closePlaylistDetail,
                        onSearchQueryChange = viewModel::updatePlaylistSearchQuery,
                        onCycleSort = viewModel::cyclePlaylistSortOrder,
                        onPlayQueue = onPlayQueue,
                        onOpenDetail = onOpenDetail,
                        onMoreActions = onMoreActions,
                        onRemoveTrack = { trackId ->
                            viewModel.removeTrackFromPlaylist(activePlaylist.id, trackId)
                        },
                        contentBottomPadding = contentBottomPadding,
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope
                    )
                } else {
                    PlaylistsListPane(
                        playlists = uiState.playlists,
                        activePlaylistId = null,
                        onCreatePlaylistClick = { showCreatePlaylistSheet = true },
                        onSelectPlaylist = { viewModel.openPlaylistDetail(it.id) },
                        onPlayPlaylist = { pl ->
                            if (pl.tracks.isNotEmpty()) onPlayQueue(pl.tracks, 0)
                        },
                        onRenamePlaylist = { renamePlaylistTarget = it },
                        onDeletePlaylist = { deletePlaylistTarget = it },
                        contentBottomPadding = contentBottomPadding
                    )
                }
            }

            LibraryTab.DOWNLOADS -> {
                OfflineDownloadsTabContent(
                    downloads = uiState.downloads,
                    viewMode = uiState.viewMode,
                    currentPlayingId = currentPlayingId,
                    isPlaying = isPlaying,
                    favoriteIds = favoriteIds,
                    onPlayQueue = onPlayQueue,
                    onOpenDetail = onOpenDetail,
                    onMoreActions = onMoreActions,
                    onDeleteDownload = viewModel::removeOfflineDownload,
                    contentBottomPadding = contentBottomPadding
                )
            }
        }
    }

    if (showCreatePlaylistSheet) {
        PlaylistNameSheet(
            title = stringResource(id = R.string.playlist_create),
            initialName = "",
            confirmLabel = stringResource(id = R.string.action_create),
            onConfirm = { name ->
                viewModel.createPlaylist(name)
                showCreatePlaylistSheet = false
            },
            onDismiss = { showCreatePlaylistSheet = false }
        )
    }

    renamePlaylistTarget?.let { target ->
        PlaylistNameSheet(
            title = stringResource(id = R.string.playlist_rename),
            initialName = target.name,
            confirmLabel = stringResource(id = R.string.action_save),
            onConfirm = { newName ->
                viewModel.renamePlaylist(target.id, newName)
                renamePlaylistTarget = null
            },
            onDismiss = { renamePlaylistTarget = null }
        )
    }

    deletePlaylistTarget?.let { target ->
        ConfirmDeletePlaylistSheet(
            playlistName = target.name,
            onConfirm = {
                viewModel.deletePlaylist(target.id)
                deletePlaylistTarget = null
            },
            onDismiss = { deletePlaylistTarget = null }
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun ShelfCollectionContent(
    items: List<PlayableItem>,
    followedArtists: List<ArtistProfile>,
    viewMode: ShelfViewMode,
    currentPlayingId: String?,
    isPlaying: Boolean,
    favoriteIds: Set<String>,
    emptyIcon: Int,
    emptyTitle: String,
    emptyBody: String,
    onPlayQueue: (List<PlayableItem>, Int) -> Unit,
    onOpenDetail: (PlayableItem) -> Unit,
    onOpenArtist: (String) -> Unit,
    onMoreActions: (PlayableItem) -> Unit,
    contentBottomPadding: Dp,
    listState: LazyListState,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?
) {
    val colors = Cut33Theme.colors
    val spacing = Cut33Theme.spacing
    val activeLocale = LocalContext.current.cut33ActiveLocale()

    if (items.isEmpty() && followedArtists.isEmpty()) {
        EmptyStateView(
            iconRes = emptyIcon,
            title = emptyTitle,
            description = emptyBody
        )
        return
    }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(bottom = contentBottomPadding),
        modifier = Modifier.fillMaxSize()
    ) {
        if (followedArtists.isNotEmpty()) {
            item(key = "shelf_followed_artists") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = pluralStringResource(
                            id = R.plurals.shelf_followed_artists_title,
                            count = followedArtists.size,
                            followedArtists.size
                        ).uppercase(activeLocale),
                        style = Cut33Theme.typography.labelUI,
                        color = colors.semanticHuman,
                        modifier = Modifier.padding(horizontal = spacing.screenHorizontal)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = spacing.screenHorizontal),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(followedArtists, key = { it.id }) { artist ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .width(204.dp)
                                    .defaultMinSize(minHeight = 60.dp)
                                    .clip(Cut33Theme.shapes.control)
                                    .background(colors.bgSurface1)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        role = Role.Button,
                                        onClick = { onOpenArtist(artist.id) }
                                    )
                                    .padding(8.dp)
                                    .testTag("shelf_followed_artist_${artist.id}")
                            ) {
                                Cut33Artwork(
                                    artworkUrl = artist.avatarUrl,
                                    streamType = StreamType.ON_DEMAND_TRACK,
                                    size = 44.dp,
                                    contentDescription = artist.name
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = artist.name,
                                        style = Cut33Theme.typography.trackTitle,
                                        color = colors.inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (artist.handle.isNotBlank()) {
                                        Text(
                                            text = "@${artist.handle}",
                                            style = Cut33Theme.typography.archiveMono,
                                            color = colors.inkMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = colors.borderSubtle,
                        modifier = Modifier.padding(horizontal = spacing.screenHorizontal)
                    )
                }
            }
        }

        if (items.isEmpty()) {
            item(key = "shelf_items_empty_notice") {
                EmptyStateView(
                    iconRes = emptyIcon,
                    title = emptyTitle,
                    description = emptyBody
                )
            }
        } else {
            item(key = "library_legal_banner") {
                LegalAttributionBanner(
                    modifier = Modifier.padding(
                        horizontal = spacing.screenHorizontal,
                        vertical = 6.dp
                    )
                )
            }
            itemsIndexed(
                items = items,
                key = { _, item -> item.id }
            ) { index, item ->
                if (viewMode == ShelfViewMode.SPINES) {
                    ShelfSpineRow(
                        item = item,
                        isActive = item.id == currentPlayingId,
                        isPlaying = isPlaying,
                        onOpenDetail = { onOpenDetail(item) },
                        onPlayNow = { onPlayQueue(items, index) },
                        onMoreClick = { onMoreActions(item) }
                    )
                } else {
                    PlayableItemRow(
                        item = item,
                        isActive = item.id == currentPlayingId,
                        isPlaying = isPlaying,
                        isFavorite = item.id in favoriteIds,
                        onOpenDetail = { onOpenDetail(item) },
                        onPlayNow = { onPlayQueue(items, index) },
                        onMoreClick = { onMoreActions(item) },
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                        sharedArtworkKey = Cut33SharedKeys.listDetailArtwork(item.id)
                    )
                }
            }
        }
    }
}

@Composable
private fun ShelfSpineRow(
    item: PlayableItem,
    isActive: Boolean,
    isPlaying: Boolean,
    onOpenDetail: () -> Unit,
    onPlayNow: () -> Unit,
    onMoreClick: () -> Unit,
    isOfflineReady: Boolean = false
) {
    val colors = Cut33Theme.colors
    val spacing = Cut33Theme.spacing
    val haptics = rememberCut33Haptics()
    val spineColor = when {
        isActive -> colors.accentVermilion
        isOfflineReady -> colors.semanticHuman
        item.isLive -> colors.accentBrass
        else -> colors.borderStrong
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 56.dp)
                .background(if (isActive) colors.bgSurface1 else Color.Transparent)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                    onClick = onOpenDetail
                )
                .padding(start = spacing.screenHorizontal, end = 10.dp, top = 8.dp, bottom = 8.dp)
                .testTag("shelf_spine_row_${item.id}"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(34.dp)
                    .background(spineColor)
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = item.catalogCode,
                        style = Cut33Theme.typography.archiveMono,
                        color = if (isActive) colors.accentVermilionTx else colors.inkMuted
                    )
                    if (item.isLive) {
                        LiveBadge(compact = true)
                    } else if (item.durationMs != null) {
                        Text(
                            text = formatDurationMs(item.durationMs),
                            style = Cut33Theme.typography.archiveMono,
                            color = colors.inkMuted
                        )
                    }
                }
                Text(
                    text = "${item.title} — ${item.subtitle}",
                    style = Cut33Theme.typography.trackTitle,
                    color = if (isActive) colors.accentVermilionTx else colors.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Cut33IconButton(
                onClick = {
                    haptics.perform(Cut33HapticEvent.PLAY_PAUSE)
                    onPlayNow()
                }
            ) {
                Icon(
                    painter = painterResource(
                        id = if (isActive && isPlaying) Cut33Icons.Pause else Cut33Icons.Play
                    ),
                    contentDescription = stringResource(id = R.string.row_play_now_desc, item.title),
                    tint = if (isActive) colors.accentVermilion else colors.inkPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }

            Cut33IconButton(onClick = onMoreClick) {
                Icon(
                    painter = painterResource(id = Cut33Icons.More),
                    contentDescription = stringResource(id = R.string.row_more_actions_desc, item.title),
                    tint = colors.inkSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        HorizontalDivider(
            thickness = 0.5.dp,
            color = colors.borderSubtle,
            modifier = Modifier.padding(horizontal = spacing.screenHorizontal)
        )
    }
}

@Composable
private fun PlaylistsListPane(
    playlists: List<LocalPlaylist>,
    activePlaylistId: String?,
    onCreatePlaylistClick: () -> Unit,
    onSelectPlaylist: (LocalPlaylist) -> Unit,
    onPlayPlaylist: (LocalPlaylist) -> Unit,
    onRenamePlaylist: (LocalPlaylist) -> Unit,
    onDeletePlaylist: (LocalPlaylist) -> Unit,
    contentBottomPadding: Dp
) {
    val colors = Cut33Theme.colors
    val spacing = Cut33Theme.spacing

    LazyColumn(
        contentPadding = PaddingValues(
            start = spacing.screenHorizontal,
            end = spacing.screenHorizontal,
            top = 14.dp,
            bottom = contentBottomPadding
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "create_playlist_button") {
            Cut33PrimaryButton(
                onClick = onCreatePlaylistClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("shelf_create_playlist_button")
            ) {
                Icon(
                    painter = painterResource(id = Cut33Icons.PlaylistAdd),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(id = R.string.playlist_create),
                    style = Cut33Theme.typography.trackTitle
                )
            }
        }

        if (playlists.isEmpty()) {
            item(key = "playlists_empty") {
                EmptyStateView(
                    iconRes = Cut33Icons.PlaylistAdd,
                    title = stringResource(id = R.string.shelf_tab_playlists),
                    description = stringResource(id = R.string.playlist_empty)
                )
            }
        } else {
            items(playlists, key = { it.id }) { playlist ->
                val isSelected = playlist.id == activePlaylistId
                val coverArtwork = playlist.tracks.firstOrNull { it.artworkUrl.isNotBlank() }?.artworkUrl.orEmpty()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 72.dp)
                        .clip(Cut33Theme.shapes.control)
                        .background(if (isSelected) colors.bgSurface2 else colors.bgSurface1)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button,
                            onClick = { onSelectPlaylist(playlist) }
                        )
                        .padding(start = 10.dp, end = 6.dp, top = 10.dp, bottom = 10.dp)
                        .testTag("playlist_row_${playlist.id}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Cut33Artwork(
                        artworkUrl = coverArtwork,
                        streamType = StreamType.ON_DEMAND_TRACK,
                        size = 52.dp,
                        contentDescription = playlist.name
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = playlist.name,
                            style = Cut33Theme.typography.trackTitle,
                            color = colors.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = pluralStringResource(
                                id = R.plurals.playlist_tracks_count,
                                count = playlist.tracks.size,
                                playlist.tracks.size
                            ),
                            style = Cut33Theme.typography.archiveMono,
                            color = colors.inkMuted
                        )
                    }

                    if (playlist.tracks.isNotEmpty()) {
                        Cut33IconButton(onClick = { onPlayPlaylist(playlist) }) {
                            Icon(
                                painter = painterResource(id = Cut33Icons.Play),
                                contentDescription = stringResource(id = R.string.action_play),
                                tint = colors.accentVermilion,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Cut33IconButton(onClick = { onRenamePlaylist(playlist) }) {
                        Icon(
                            painter = painterResource(id = Cut33Icons.Edit),
                            contentDescription = stringResource(id = R.string.playlist_rename),
                            tint = colors.inkSecondary,
                            modifier = Modifier.size(17.dp)
                        )
                    }

                    Cut33IconButton(onClick = { onDeletePlaylist(playlist) }) {
                        Icon(
                            painter = painterResource(id = Cut33Icons.Trash),
                            contentDescription = stringResource(id = R.string.playlist_delete),
                            tint = colors.inkMuted,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun PlaylistDetailPane(
    playlist: LocalPlaylist,
    tracks: List<PlayableItem>,
    viewMode: ShelfViewMode,
    searchQuery: String,
    sortOrder: PlaylistSortOrder,
    currentPlayingId: String?,
    isPlaying: Boolean,
    favoriteIds: Set<String>,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onCycleSort: () -> Unit,
    onPlayQueue: (List<PlayableItem>, Int) -> Unit,
    onOpenDetail: (PlayableItem) -> Unit,
    onMoreActions: (PlayableItem) -> Unit,
    onRemoveTrack: (String) -> Unit,
    contentBottomPadding: Dp,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?
) {
    val colors = Cut33Theme.colors
    val spacing = Cut33Theme.spacing
    val sortLabel = when (sortOrder) {
        PlaylistSortOrder.RECENT -> stringResource(id = R.string.playlist_sort_recent)
        PlaylistSortOrder.TITLE -> stringResource(id = R.string.playlist_sort_title)
        PlaylistSortOrder.ARTIST -> stringResource(id = R.string.playlist_sort_artist)
        PlaylistSortOrder.DURATION -> stringResource(id = R.string.playlist_sort_duration)
    }

    LazyColumn(
        contentPadding = PaddingValues(bottom = contentBottomPadding),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "playlist_detail_header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.screenHorizontal, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (showBackButton) {
                        Cut33IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("playlist_detail_back")
                        ) {
                            Icon(
                                painter = painterResource(id = Cut33Icons.Back),
                                contentDescription = stringResource(id = R.string.detail_back),
                                tint = colors.inkPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = playlist.name,
                            style = Cut33Theme.typography.sectionTitle,
                            color = colors.inkPrimary
                        )
                        Text(
                            text = pluralStringResource(
                                id = R.plurals.playlist_tracks_count,
                                count = playlist.tracks.size,
                                playlist.tracks.size
                            ),
                            style = Cut33Theme.typography.archiveMono,
                            color = colors.inkMuted
                        )
                    }
                    if (tracks.isNotEmpty()) {
                        Cut33PrimaryButton(onClick = { onPlayQueue(tracks, 0) }) {
                            Icon(
                                painter = painterResource(id = Cut33Icons.Play),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(id = R.string.action_play),
                                style = Cut33Theme.typography.trackTitle
                            )
                        }
                    }
                }

                if (playlist.tracks.isNotEmpty()) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("playlist_filter_input"),
                        singleLine = true,
                        textStyle = Cut33Theme.typography.bodyUI,
                        shape = Cut33Theme.shapes.control,
                        placeholder = {
                            Text(
                                text = stringResource(id = R.string.playlist_search_hint),
                                style = Cut33Theme.typography.bodyUI,
                                color = colors.inkOnSurface2
                            )
                        },
                        leadingIcon = {
                            Icon(
                                painter = painterResource(id = Cut33Icons.Search),
                                contentDescription = null,
                                tint = colors.inkSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = colors.bgSurface2,
                            unfocusedContainerColor = colors.bgSurface2,
                            focusedTextColor = colors.inkPrimary,
                            unfocusedTextColor = colors.inkPrimary,
                            cursorColor = colors.accentVermilion,
                            focusedBorderColor = colors.borderStrong,
                            unfocusedBorderColor = Color.Transparent
                        )
                    )

                    Cut33FilterChip(
                        label = sortLabel,
                        selected = sortOrder != PlaylistSortOrder.RECENT,
                        iconRes = Cut33Icons.Sort,
                        onClick = onCycleSort,
                        modifier = Modifier.testTag("playlist_sort_button")
                    )
                }
            }
            HorizontalDivider(thickness = 0.5.dp, color = colors.borderSubtle)
        }

        if (tracks.isEmpty()) {
            item(key = "playlist_detail_empty") {
                EmptyStateView(
                    iconRes = Cut33Icons.PlaylistAdd,
                    title = playlist.name,
                    description = stringResource(id = R.string.playlist_empty)
                )
            }
        } else {
            itemsIndexed(
                items = tracks,
                key = { _, item -> "pl_${playlist.id}_${item.id}" }
            ) { index, item ->
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            if (viewMode == ShelfViewMode.SPINES) {
                                ShelfSpineRow(
                                    item = item,
                                    isActive = item.id == currentPlayingId,
                                    isPlaying = isPlaying,
                                    onOpenDetail = { onOpenDetail(item) },
                                    onPlayNow = { onPlayQueue(tracks, index) },
                                    onMoreClick = { onMoreActions(item) }
                                )
                            } else {
                                PlayableItemRow(
                                    item = item,
                                    isActive = item.id == currentPlayingId,
                                    isPlaying = isPlaying,
                                    isFavorite = item.id in favoriteIds,
                                    onOpenDetail = { onOpenDetail(item) },
                                    onPlayNow = { onPlayQueue(tracks, index) },
                                    onMoreClick = { onMoreActions(item) },
                                    sharedTransitionScope = sharedTransitionScope,
                                    animatedVisibilityScope = animatedVisibilityScope,
                                    sharedArtworkKey = Cut33SharedKeys.listDetailArtwork(item.id)
                                )
                            }
                        }
                        Cut33IconButton(
                            onClick = { onRemoveTrack(item.id) },
                            modifier = Modifier.padding(end = 6.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = Cut33Icons.Trash),
                                contentDescription = stringResource(id = R.string.playlist_removed_toast),
                                tint = colors.inkMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OfflineDownloadsTabContent(
    downloads: List<OfflineDownloadItem>,
    viewMode: ShelfViewMode,
    currentPlayingId: String?,
    isPlaying: Boolean,
    favoriteIds: Set<String>,
    onPlayQueue: (List<PlayableItem>, Int) -> Unit,
    onOpenDetail: (PlayableItem) -> Unit,
    onMoreActions: (PlayableItem) -> Unit,
    onDeleteDownload: (String) -> Unit,
    contentBottomPadding: Dp
) {
    val colors = Cut33Theme.colors
    val spacing = Cut33Theme.spacing
    val context = LocalContext.current

    if (downloads.isEmpty()) {
        EmptyStateView(
            iconRes = Cut33Icons.Download,
            title = stringResource(id = R.string.offline_empty_title),
            description = stringResource(id = R.string.offline_empty_body)
        )
        return
    }

    val playableCompleted = downloads
        .filter { it.status == OfflineDownloadStatus.COMPLETED }
        .map { it.item }

    LazyColumn(
        contentPadding = PaddingValues(bottom = contentBottomPadding),
        modifier = Modifier.fillMaxSize()
    ) {
        items(downloads, key = { it.item.id }) { download ->
            val item = download.item
            val isCompleted = download.status == OfflineDownloadStatus.COMPLETED
            val isDownloading = download.status == OfflineDownloadStatus.QUEUED ||
                download.status == OfflineDownloadStatus.DOWNLOADING
            val completedIndex = playableCompleted.indexOfFirst { it.id == item.id }.coerceAtLeast(0)

            Column(modifier = Modifier.fillMaxWidth()) {
                if (viewMode == ShelfViewMode.SPINES && isCompleted) {
                    ShelfSpineRow(
                        item = item,
                        isActive = item.id == currentPlayingId,
                        isPlaying = isPlaying,
                        isOfflineReady = true,
                        onOpenDetail = { onOpenDetail(item) },
                        onPlayNow = {
                            if (playableCompleted.isNotEmpty()) {
                                onPlayQueue(playableCompleted, completedIndex)
                            }
                        },
                        onMoreClick = { onMoreActions(item) }
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = spacing.trackRowMinHeight)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.Button,
                                onClick = { onOpenDetail(item) }
                            )
                            .padding(horizontal = spacing.screenHorizontal, vertical = 10.dp)
                            .testTag("offline_row_${item.id}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Cut33Artwork(
                            artworkUrl = item.artworkUrl,
                            streamType = item.type,
                            size = 52.dp,
                            contentDescription = item.title
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = item.title,
                                style = Cut33Theme.typography.trackTitle,
                                color = if (item.id == currentPlayingId) {
                                    colors.accentVermilionTx
                                } else {
                                    colors.inkPrimary
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val statusText = when (download.status) {
                                OfflineDownloadStatus.COMPLETED -> {
                                    val sizeStr = Formatter.formatShortFileSize(
                                        context,
                                        download.bytesDownloaded
                                    )
                                    "${item.subtitle} · $sizeStr"
                                }
                                OfflineDownloadStatus.QUEUED,
                                OfflineDownloadStatus.DOWNLOADING -> stringResource(
                                    id = R.string.offline_saving,
                                    download.progressPercent
                                )
                                OfflineDownloadStatus.FAILED -> stringResource(id = R.string.offline_failed)
                                OfflineDownloadStatus.NONE -> item.subtitle
                            }
                            Text(
                                text = statusText,
                                style = Cut33Theme.typography.archiveMono,
                                color = if (isCompleted) colors.semanticHuman else colors.inkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (isDownloading) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(3.dp)
                                        .background(colors.bgSurface2)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth((download.progressPercent / 100f).coerceIn(0.05f, 1f))
                                            .height(3.dp)
                                            .background(colors.accentVermilion)
                                    )
                                }
                            }
                        }

                        if (isCompleted) {
                            Cut33IconButton(
                                onClick = {
                                    if (playableCompleted.isNotEmpty()) {
                                        onPlayQueue(playableCompleted, completedIndex)
                                    }
                                }
                            ) {
                                Icon(
                                    painter = painterResource(
                                        id = if (item.id == currentPlayingId && isPlaying) {
                                            Cut33Icons.Pause
                                        } else {
                                            Cut33Icons.Play
                                        }
                                    ),
                                    contentDescription = stringResource(id = R.string.row_play_now_desc, item.title),
                                    tint = colors.accentVermilion,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Cut33IconButton(
                            onClick = { onDeleteDownload(item.id) },
                            modifier = Modifier.testTag("offline_delete_${item.id}")
                        ) {
                            Icon(
                                painter = painterResource(id = Cut33Icons.Trash),
                                contentDescription = stringResource(id = R.string.offline_remove_action),
                                tint = colors.inkMuted,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = colors.borderSubtle,
                        modifier = Modifier.padding(horizontal = spacing.screenHorizontal)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlaylistNameSheet(
    title: String,
    initialName: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = Cut33Theme.colors
    val spacing = Cut33Theme.spacing
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by rememberSaveable(initialName) { mutableStateOf(initialName) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = Cut33Theme.shapes.sheetTop,
        containerColor = colors.bgElevated,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = spacing.screenHorizontal, vertical = 12.dp)
                .padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = Cut33Theme.typography.sectionTitle,
                color = colors.inkPrimary
            )
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("playlist_name_sheet_input"),
                singleLine = true,
                textStyle = Cut33Theme.typography.bodyUI,
                shape = Cut33Theme.shapes.control,
                placeholder = {
                    Text(
                        text = stringResource(id = R.string.playlist_name_hint),
                        style = Cut33Theme.typography.bodyUI,
                        color = colors.inkOnSurface2
                    )
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colors.bgSurface2,
                    unfocusedContainerColor = colors.bgSurface2,
                    focusedTextColor = colors.inkPrimary,
                    unfocusedTextColor = colors.inkPrimary,
                    cursorColor = colors.accentVermilion,
                    focusedBorderColor = colors.borderStrong,
                    unfocusedBorderColor = Color.Transparent
                )
            )
            Cut33PrimaryButton(
                enabled = name.isNotBlank(),
                onClick = { onConfirm(name.trim()) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("playlist_name_sheet_confirm")
            ) {
                Text(text = confirmLabel, style = Cut33Theme.typography.trackTitle)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConfirmDeletePlaylistSheet(
    playlistName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = Cut33Theme.colors
    val spacing = Cut33Theme.spacing
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = Cut33Theme.shapes.sheetTop,
        containerColor = colors.bgElevated,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = spacing.screenHorizontal, vertical = 12.dp)
                .padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = playlistName,
                style = Cut33Theme.typography.sectionTitle,
                color = colors.inkPrimary
            )
            Text(
                text = stringResource(id = R.string.playlist_delete_confirm),
                style = Cut33Theme.typography.bodyUI,
                color = colors.inkSecondary
            )
            Cut33PrimaryButton(
                onClick = onConfirm,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("playlist_delete_confirm_button")
            ) {
                Text(
                    text = stringResource(id = R.string.action_delete),
                    style = Cut33Theme.typography.trackTitle
                )
            }
        }
    }
}
