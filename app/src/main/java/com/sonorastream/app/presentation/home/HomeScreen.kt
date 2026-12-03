package com.sonorastream.app.presentation.home

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonorastream.app.R
import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.presentation.components.Cut33Artwork
import com.sonorastream.app.presentation.components.Cut33FilterChip
import com.sonorastream.app.presentation.components.Cut33IconButton
import com.sonorastream.app.presentation.components.Cut33PrimaryButton
import com.sonorastream.app.presentation.components.Cut33SharedKeys
import com.sonorastream.app.presentation.components.EmptyStateView
import com.sonorastream.app.presentation.components.ErrorRetryView
import com.sonorastream.app.presentation.components.LegalAttributionBanner
import com.sonorastream.app.presentation.components.LiveBadge
import com.sonorastream.app.presentation.components.LoadingListPlaceholder
import com.sonorastream.app.presentation.components.PlayableItemRow
import com.sonorastream.app.presentation.components.brand.Cut33Icons
import com.sonorastream.app.presentation.components.brand.Cut33Wordmark
import com.sonorastream.app.presentation.components.cut33SharedElement
import com.sonorastream.app.presentation.haptics.Cut33HapticEvent
import com.sonorastream.app.presentation.haptics.rememberCut33Haptics
import com.sonorastream.app.presentation.i18n.Cut33LocaleHelper
import com.sonorastream.app.presentation.i18n.cut33ActiveLocale
import com.sonorastream.app.presentation.theme.Cut33Theme
import com.sonorastream.app.presentation.theme.rememberReducedMotion

/**
 * La Sala — Destino principal de CUT 33 (v7.0 §8.1):
 * - Cabecera tranquila con Wordmark CUT 33 + Ajustes (placeholder Fase 3) + conmutador Sala/Papel.
 * - Bloque "En tu Atril" 2x2 sin cajas derivado estrictamente de Room/catálogo real.
 * - Bloque "Selección de la Casa" editorial en bg.surface-1 con Newsreader y firma humana.
 * - Cortes Open Audio (Audius) y Radios en Vivo (RadioBrowser) con tap al Detalle + Play 1-toque.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun HomeScreen(
    currentPlayingId: String?,
    isPlaying: Boolean,
    favoriteIds: Set<String>,
    onPlayQueue: (List<PlayableItem>, Int) -> Unit,
    onOpenDetail: (PlayableItem) -> Unit,
    onMoreActions: (PlayableItem) -> Unit,
    onOpenSettings: () -> Unit,
    contentBottomPadding: Dp,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    isExpandedPane: Boolean = false,
    hingeWidthDp: Dp = 0.dp,
    listState: LazyListState = rememberLazyListState(),
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = Cut33Theme.colors
    val spacing = Cut33Theme.spacing
    val activeLocale = LocalContext.current.cut33ActiveLocale()
    val haptics = rememberCut33Haptics()
    val reducedMotion = rememberReducedMotion()
    var isAtrilEditMode by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.screenHorizontal, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Cut33Wordmark(fontSize = 22.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(id = R.string.room_subtitle),
                        style = Cut33Theme.typography.bodyUI,
                        color = colors.inkSecondary
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Cut33IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("room_settings_button")
                    ) {
                        Icon(
                            painter = painterResource(id = Cut33Icons.Settings),
                            contentDescription = stringResource(id = R.string.room_settings_desc),
                            tint = colors.inkSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Cut33IconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier.testTag("theme_polarity_toggle")
                    ) {
                        Icon(
                            painter = painterResource(id = Cut33Icons.ThemePolarity),
                            contentDescription = stringResource(
                                id = if (isDarkTheme) {
                                    R.string.theme_switch_to_paper
                                } else {
                                    R.string.theme_switch_to_room
                                }
                            ),
                            tint = colors.inkSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Cut33FilterChip(
                    label = stringResource(id = R.string.room_tab_cuts),
                    selected = uiState.selectedTab == HomeTab.TRACKS,
                    onClick = { viewModel.selectTab(HomeTab.TRACKS) },
                    iconRes = Cut33Icons.Play,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("room_tab_cuts")
                )
                Cut33FilterChip(
                    label = stringResource(id = R.string.room_tab_radios),
                    selected = uiState.selectedTab == HomeTab.RADIOS,
                    onClick = { viewModel.selectTab(HomeTab.RADIOS) },
                    iconRes = Cut33Icons.Radio,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("room_tab_radios")
                )
            }
        }

        if (uiState.selectedTab == HomeTab.RADIOS) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = spacing.screenHorizontal),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 8.dp)
            ) {
                items(HomeUiState.countryOptions, key = { it.code }) { option ->
                    Cut33FilterChip(
                        label = Cut33LocaleHelper.countryDisplayName(option.code, activeLocale),
                        selected = option.code == uiState.selectedCountryCode,
                        onClick = { viewModel.selectRadioCountry(option.code) },
                        modifier = Modifier.testTag("country_chip_${option.code}")
                    )
                }
            }
        }

        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = viewModel::refreshCurrentTab,
            modifier = Modifier.weight(1f)
        ) {
            val activeList = when (uiState.selectedTab) {
                HomeTab.TRACKS -> uiState.tracks
                HomeTab.RADIOS -> uiState.radios
            }
            val isLoadingActive = when (uiState.selectedTab) {
                HomeTab.TRACKS -> uiState.isLoadingTracks && uiState.tracks.isEmpty()
                HomeTab.RADIOS -> uiState.isLoadingRadios && uiState.radios.isEmpty()
            }
            val activeError = when (uiState.selectedTab) {
                HomeTab.TRACKS -> uiState.tracksError?.takeIf { uiState.tracks.isEmpty() }
                HomeTab.RADIOS -> uiState.radiosError?.takeIf { uiState.radios.isEmpty() }
            }

            when {
                isLoadingActive -> LoadingListPlaceholder()
                activeError != null -> {
                    ErrorRetryView(
                        message = activeError,
                        onRetry = {
                            if (uiState.selectedTab == HomeTab.TRACKS) {
                                viewModel.loadTrendingTracks()
                            } else {
                                viewModel.loadTopRadios()
                            }
                        }
                    )
                }
                activeList.isEmpty() -> {
                    EmptyStateView(
                        iconRes = if (uiState.selectedTab == HomeTab.TRACKS) Cut33Icons.Play else Cut33Icons.Radio,
                        title = stringResource(
                            id = if (uiState.selectedTab == HomeTab.TRACKS) {
                                R.string.empty_room_cuts_title
                            } else {
                                R.string.empty_room_radios_title
                            }
                        ),
                        description = stringResource(
                            id = if (uiState.selectedTab == HomeTab.TRACKS) {
                                R.string.empty_room_cuts_body
                            } else {
                                R.string.empty_room_radios_body
                            }
                        )
                    )
                }
                else -> {
                    if (isExpandedPane) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            LazyColumn(
                                state = listState,
                                contentPadding = PaddingValues(bottom = contentBottomPadding),
                                modifier = Modifier
                                    .weight(0.56f)
                                    .fillMaxHeight()
                            ) {
                                if (uiState.atrilItems.isNotEmpty()) {
                                    item(key = "room_en_tu_atril") {
                                        EnTuAtrilGrid(
                                            items = uiState.atrilItems,
                                            pinnedAtrilIds = uiState.pinnedAtrilIds,
                                            isEditMode = isAtrilEditMode,
                                            onToggleEditMode = { isAtrilEditMode = !isAtrilEditMode },
                                            onUnpinItem = viewModel::unpinFromAtril,
                                            currentPlayingId = currentPlayingId,
                                            isPlaying = isPlaying,
                                            onOpenDetail = onOpenDetail,
                                            onPlayItem = { idx ->
                                                haptics.perform(Cut33HapticEvent.PLAY_PAUSE)
                                                onPlayQueue(uiState.atrilItems, idx)
                                            },
                                            sharedTransitionScope = sharedTransitionScope,
                                            animatedVisibilityScope = animatedVisibilityScope,
                                            reducedMotion = reducedMotion,
                                            modifier = Modifier.padding(
                                                horizontal = spacing.screenHorizontal,
                                                vertical = 8.dp
                                            )
                                        )
                                    }
                                }

                                item(key = "room_list_header") {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = spacing.screenHorizontal, vertical = 8.dp)
                                    ) {
                                        LegalAttributionBanner()
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(
                                            text = stringResource(
                                                id = if (uiState.selectedTab == HomeTab.TRACKS) {
                                                    R.string.room_recent_title
                                                } else {
                                                    R.string.room_tab_radios
                                                }
                                            ).uppercase(activeLocale),
                                            style = Cut33Theme.typography.labelUI,
                                            color = colors.inkMuted
                                        )
                                    }
                                }

                                itemsIndexed(
                                    items = activeList,
                                    key = { _, item -> "${uiState.selectedTab.name}_${item.id}" }
                                ) { index, item ->
                                    PlayableItemRow(
                                        item = item,
                                        isActive = item.id == currentPlayingId,
                                        isPlaying = isPlaying,
                                        isFavorite = item.id in favoriteIds,
                                        onOpenDetail = { onOpenDetail(item) },
                                        onPlayNow = { onPlayQueue(activeList, index) },
                                        onMoreClick = { onMoreActions(item) },
                                        sharedTransitionScope = sharedTransitionScope,
                                        animatedVisibilityScope = animatedVisibilityScope,
                                        sharedArtworkKey = Cut33SharedKeys.listDetailArtwork(item.id)
                                    )
                                }
                            }

                            val gutter = hingeWidthDp.coerceAtLeast(12.dp)
                            Spacer(modifier = Modifier.width(gutter / 2))
                            VerticalDivider(
                                thickness = 0.5.dp,
                                color = colors.borderSubtle,
                                modifier = Modifier.fillMaxHeight()
                            )
                            Spacer(modifier = Modifier.width(gutter / 2))

                            val previewItem = activeList.firstOrNull { it.id == currentPlayingId }
                                ?: uiState.houseSelection
                                ?: activeList.firstOrNull()

                            Column(
                                modifier = Modifier
                                    .weight(0.44f)
                                    .fillMaxHeight()
                                    .verticalScroll(rememberScrollState())
                                    .padding(
                                        top = 8.dp,
                                        end = spacing.screenHorizontal,
                                        bottom = contentBottomPadding
                                    )
                            ) {
                                previewItem?.let { featured ->
                                    HouseSelectionEditorialBlock(
                                        item = featured,
                                        isActive = featured.id == currentPlayingId,
                                        isPlaying = isPlaying,
                                        onOpenDetail = { onOpenDetail(featured) },
                                        onPlayNow = {
                                            haptics.perform(Cut33HapticEvent.PLAY_PAUSE)
                                            onPlayQueue(
                                                activeList,
                                                activeList.indexOfFirst { it.id == featured.id }.coerceAtLeast(0)
                                            )
                                        },
                                        onMoreActions = { onMoreActions(featured) }
                                    )
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(bottom = contentBottomPadding),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            // 1. En tu Atril (2x2 sin cajas, datos reales de Room/catálogo)
                            if (uiState.atrilItems.isNotEmpty()) {
                                item(key = "room_en_tu_atril") {
                                    EnTuAtrilGrid(
                                        items = uiState.atrilItems,
                                        pinnedAtrilIds = uiState.pinnedAtrilIds,
                                        isEditMode = isAtrilEditMode,
                                        onToggleEditMode = { isAtrilEditMode = !isAtrilEditMode },
                                        onUnpinItem = viewModel::unpinFromAtril,
                                        currentPlayingId = currentPlayingId,
                                        isPlaying = isPlaying,
                                        onOpenDetail = onOpenDetail,
                                        onPlayItem = { idx ->
                                            haptics.perform(Cut33HapticEvent.PLAY_PAUSE)
                                            onPlayQueue(uiState.atrilItems, idx)
                                        },
                                        sharedTransitionScope = sharedTransitionScope,
                                        animatedVisibilityScope = animatedVisibilityScope,
                                        reducedMotion = reducedMotion,
                                        modifier = Modifier.padding(
                                            horizontal = spacing.screenHorizontal,
                                            vertical = 8.dp
                                        )
                                    )
                                }
                            }

                            // 2. Selección de la Casa (editorial sin bordes 1 dp)
                            uiState.houseSelection?.let { featured ->
                                item(key = "room_house_selection_${featured.id}") {
                                    HouseSelectionEditorialBlock(
                                        item = featured,
                                        isActive = featured.id == currentPlayingId,
                                        isPlaying = isPlaying,
                                        onOpenDetail = { onOpenDetail(featured) },
                                        onPlayNow = {
                                            haptics.perform(Cut33HapticEvent.PLAY_PAUSE)
                                            onPlayQueue(
                                                activeList,
                                                activeList.indexOfFirst { it.id == featured.id }.coerceAtLeast(0)
                                            )
                                        },
                                        onMoreActions = { onMoreActions(featured) },
                                        modifier = Modifier.padding(
                                            horizontal = spacing.screenHorizontal,
                                            vertical = 10.dp
                                        )
                                    )
                                }
                            }

                            item(key = "room_list_header") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = spacing.screenHorizontal, vertical = 8.dp)
                                ) {
                                    LegalAttributionBanner()
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = stringResource(
                                            id = if (uiState.selectedTab == HomeTab.TRACKS) {
                                                R.string.room_recent_title
                                            } else {
                                                R.string.room_tab_radios
                                            }
                                        ).uppercase(activeLocale),
                                        style = Cut33Theme.typography.labelUI,
                                        color = colors.inkMuted
                                    )
                                }
                            }

                            itemsIndexed(
                                items = activeList,
                                key = { _, item -> "${uiState.selectedTab.name}_${item.id}" }
                            ) { index, item ->
                                PlayableItemRow(
                                    item = item,
                                    isActive = item.id == currentPlayingId,
                                    isPlaying = isPlaying,
                                    isFavorite = item.id in favoriteIds,
                                    onOpenDetail = { onOpenDetail(item) },
                                    onPlayNow = { onPlayQueue(activeList, index) },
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
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun EnTuAtrilGrid(
    items: List<PlayableItem>,
    pinnedAtrilIds: Set<String>,
    isEditMode: Boolean,
    onToggleEditMode: () -> Unit,
    onUnpinItem: (String) -> Unit,
    currentPlayingId: String?,
    isPlaying: Boolean,
    onOpenDetail: (PlayableItem) -> Unit,
    onPlayItem: (Int) -> Unit,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = Cut33Theme.colors
    val activeLocale = LocalContext.current.cut33ActiveLocale()
    val rows = items.take(4).chunked(2)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("room_atril_grid")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(id = R.string.room_stand_title).uppercase(activeLocale),
                style = Cut33Theme.typography.labelUI,
                color = colors.inkMuted
            )

            if (pinnedAtrilIds.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .clip(Cut33Theme.shapes.control)
                        .background(if (isEditMode) colors.accentVermilion else colors.bgSurface1)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button,
                            onClick = onToggleEditMode
                        )
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                        .testTag("atril_rotate_toggle"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        painter = painterResource(id = Cut33Icons.PinStand),
                        contentDescription = null,
                        tint = if (isEditMode) colors.inkOnAccent else colors.inkSecondary,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = stringResource(
                            id = if (isEditMode) R.string.atril_edit_done else R.string.atril_edit_mode
                        ).uppercase(activeLocale),
                        style = Cut33Theme.typography.labelUI,
                        color = if (isEditMode) colors.inkOnAccent else colors.inkSecondary
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))

        rows.forEachIndexed { rowIdx, pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                pair.forEachIndexed { colIdx, item ->
                    val globalIndex = rowIdx * 2 + colIdx
                    val isActive = item.id == currentPlayingId
                    val isPinned = item.id in pinnedAtrilIds
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.Button,
                                onClick = { onOpenDetail(item) }
                            )
                            .testTag("atril_tile_${item.id}")
                    ) {
                        Cut33Artwork(
                            artworkUrl = item.artworkUrl,
                            streamType = item.type,
                            size = null,
                            contentDescription = item.title,
                            placeholderMemoryCacheKey = item.artworkUrl,
                            modifier = Modifier.cut33SharedElement(
                                key = Cut33SharedKeys.listDetailArtwork(item.id),
                                sharedTransitionScope = sharedTransitionScope,
                                animatedVisibilityScope = animatedVisibilityScope,
                                reducedMotion = reducedMotion
                            )
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = Cut33Theme.typography.trackTitle,
                                    color = if (isActive) colors.accentVermilionTx else colors.inkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isEditMode && isPinned) {
                                        stringResource(id = R.string.atril_slot_badge, globalIndex + 1)
                                    } else {
                                        item.subtitle
                                    },
                                    style = if (isEditMode && isPinned) Cut33Theme.typography.archiveMono else Cut33Theme.typography.bodyUI,
                                    color = if (isEditMode && isPinned) colors.accentBrass else colors.inkSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (isEditMode && isPinned) {
                                Cut33IconButton(
                                    onClick = { onUnpinItem(item.id) },
                                    modifier = Modifier.testTag("atril_unpin_${item.id}")
                                ) {
                                    Icon(
                                        painter = painterResource(id = Cut33Icons.Close),
                                        contentDescription = stringResource(id = R.string.atril_unpin_action),
                                        tint = colors.accentVermilion,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else {
                                Cut33IconButton(
                                    onClick = { onPlayItem(globalIndex) },
                                    modifier = Modifier.testTag("atril_play_${item.id}")
                                ) {
                                    Icon(
                                        painter = painterResource(
                                            id = if (isActive && isPlaying) Cut33Icons.Pause else Cut33Icons.Play
                                        ),
                                        contentDescription = stringResource(id = R.string.row_play_now_desc, item.title),
                                        tint = if (isActive) colors.accentVermilion else colors.inkPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
            if (rowIdx < rows.lastIndex) {
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }
}

@Composable
private fun HouseSelectionEditorialBlock(
    item: PlayableItem,
    isActive: Boolean,
    isPlaying: Boolean,
    onOpenDetail: () -> Unit,
    onPlayNow: () -> Unit,
    onMoreActions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = Cut33Theme.colors
    val activeLocale = LocalContext.current.cut33ActiveLocale()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(Cut33Theme.shapes.control)
            .background(colors.bgSurface1)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onOpenDetail
            )
            .padding(16.dp)
            .testTag("room_house_selection")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(id = R.string.label_house_selection).uppercase(activeLocale),
                style = Cut33Theme.typography.labelUI,
                color = colors.accentVermilionTx
            )
            Text(
                text = item.catalogCode,
                style = Cut33Theme.typography.archiveMono,
                color = colors.inkMuted
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Cut33Artwork(
                artworkUrl = item.artworkUrl,
                streamType = item.type,
                size = 76.dp,
                contentDescription = item.title,
                placeholderMemoryCacheKey = item.artworkUrl
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = Cut33Theme.typography.sectionTitle,
                    color = colors.inkPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = item.subtitle,
                    style = Cut33Theme.typography.bodyUI,
                    color = colors.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.isLive) {
                    Spacer(modifier = Modifier.height(6.dp))
                    LiveBadge(compact = true)
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(thickness = 0.5.dp, color = colors.borderSubtle)
        Spacer(modifier = Modifier.height(10.dp))

        val leadNote = item.metadata.description?.takeIf { it.isNotBlank() }
            ?: stringResource(
                id = if (item.isLive) R.string.room_curator_note_radio else R.string.room_curator_note_cut
            )
        Text(
            text = leadNote,
            style = Cut33Theme.typography.editorialBody,
            color = colors.inkPrimary,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = stringResource(id = R.string.room_curator_signature),
            style = Cut33Theme.typography.editorialBody.copy(fontStyle = FontStyle.Italic),
            color = colors.inkSecondary
        )

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Cut33PrimaryButton(
                onClick = onPlayNow,
                modifier = Modifier
                    .weight(1f)
                    .testTag("house_selection_play_cta")
            ) {
                Icon(
                    painter = painterResource(
                        id = if (isActive && isPlaying) Cut33Icons.Pause else Cut33Icons.Play
                    ),
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = stringResource(
                        id = if (isActive && isPlaying) R.string.action_pause else R.string.action_play
                    ),
                    style = Cut33Theme.typography.trackTitle
                )
            }

            Cut33IconButton(
                onClick = onMoreActions,
                containerColor = colors.bgSurface2,
                modifier = Modifier.testTag("house_selection_more")
            ) {
                Icon(
                    painter = painterResource(id = Cut33Icons.More),
                    contentDescription = stringResource(id = R.string.row_more_actions_desc, item.title),
                    tint = colors.inkPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
