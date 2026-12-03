package com.sonorastream.app.presentation.search

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.annotation.StringRes
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonorastream.app.R
import com.sonorastream.app.domain.model.ArtistProfile
import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.domain.model.StreamType
import com.sonorastream.app.presentation.components.Cut33Artwork
import com.sonorastream.app.presentation.components.Cut33FilterChip
import com.sonorastream.app.presentation.components.Cut33IconButton
import com.sonorastream.app.presentation.components.Cut33SharedKeys
import com.sonorastream.app.presentation.components.EmptyStateView
import com.sonorastream.app.presentation.components.ErrorRetryView
import com.sonorastream.app.presentation.components.LegalAttributionBanner
import com.sonorastream.app.presentation.components.LoadingListPlaceholder
import com.sonorastream.app.presentation.components.PlayableItemRow
import com.sonorastream.app.presentation.components.brand.Cut33Icons
import com.sonorastream.app.presentation.i18n.Cut33LocaleHelper
import com.sonorastream.app.presentation.i18n.cut33ActiveLocale
import com.sonorastream.app.presentation.theme.Cut33Theme
import kotlinx.coroutines.delay
import java.util.Locale

private data class CatalogQuickTag(
    @StringRes val labelRes: Int?,
    val literalLabel: String? = null,
    val queryToken: String,
    val code: String
)

private data class RadioCountryDoor(
    val countryCode: String
)

private val catalogQuickTags = listOf(
    CatalogQuickTag(R.string.genre_rock, null, "Rock", "C33·G01"),
    CatalogQuickTag(R.string.genre_electronic, null, "Electronic", "C33·G02"),
    CatalogQuickTag(R.string.genre_jazz, null, "Jazz", "C33·G03"),
    CatalogQuickTag(R.string.genre_lofi, null, "Lo-Fi", "C33·G04"),
    CatalogQuickTag(R.string.genre_hiphop, null, "Hip-Hop", "C33·G05"),
    CatalogQuickTag(R.string.genre_ambient, null, "Ambient", "C33·G06"),
    CatalogQuickTag(null, "Indie", "Indie", "C33·G07"),
    CatalogQuickTag(R.string.genre_classical, null, "Classical", "C33·G08")
)

private val radioCountryDoors = listOf(
    RadioCountryDoor("AR"),
    RadioCountryDoor("ES"),
    RadioCountryDoor("US"),
    RadioCountryDoor("GB"),
    RadioCountryDoor("JP"),
    RadioCountryDoor("FR"),
    RadioCountryDoor("DE"),
    RadioCountryDoor("BR")
)

/**
 * Catálogo — Búsqueda y exploración humana (CUT 33 v7.0 §6.2 & §8.5):
 * - Buscador sobre bg.surface-2 (4 dp) con placeholders rotativos exactos de §6.2.
 * - Resultados agrupados por Cortes, Artistas (acceso a ArtistScreen) y Emisoras en Vivo.
 * - Puertas de entrada sobrias en bg.surface-1 (Escenas, Países RadioBrowser y Búsquedas recientes).
 */
@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    currentPlayingId: String?,
    isPlaying: Boolean,
    favoriteIds: Set<String>,
    onPlayQueue: (List<PlayableItem>, Int) -> Unit,
    onOpenDetail: (PlayableItem) -> Unit,
    onOpenArtist: (String) -> Unit,
    onMoreActions: (PlayableItem) -> Unit,
    contentBottomPadding: Dp,
    listState: LazyListState = rememberLazyListState(),
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    viewModel: SearchViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = Cut33Theme.colors
    val spacing = Cut33Theme.spacing
    val activeLocale = LocalContext.current.cut33ActiveLocale()

    val placeholders = listOf(
        stringResource(id = R.string.search_placeholder_primary),
        stringResource(id = R.string.search_placeholder_hint),
        stringResource(id = R.string.search_placeholder_credits)
    )
    var placeholderIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(uiState.query.isEmpty()) {
        if (uiState.query.isEmpty()) {
            while (true) {
                delay(4500L)
                placeholderIndex = (placeholderIndex + 1) % placeholders.size
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.screenHorizontal, vertical = 14.dp)
        ) {
            Text(
                text = stringResource(id = R.string.nav_catalog),
                style = Cut33Theme.typography.albumTitle,
                color = colors.inkPrimary
            )

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = uiState.query,
                onValueChange = viewModel::onQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("catalog_search_input"),
                singleLine = true,
                textStyle = Cut33Theme.typography.bodyUI,
                shape = Cut33Theme.shapes.control,
                placeholder = {
                    Text(
                        text = uiState.selectedCountryLabel ?: placeholders[placeholderIndex],
                        style = Cut33Theme.typography.bodyUI,
                        color = colors.inkOnSurface2,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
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
                trailingIcon = {
                    if (uiState.isShowingResults) {
                        Cut33IconButton(
                            onClick = viewModel::clearQuery,
                            modifier = Modifier.testTag("catalog_search_clear")
                        ) {
                            Icon(
                                painter = painterResource(id = Cut33Icons.Close),
                                contentDescription = stringResource(id = R.string.search_clear),
                                tint = colors.inkPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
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

            if (uiState.hasSearched && uiState.isShowingResults) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SearchFilter.entries.forEach { filter ->
                        val filterTitle = when (filter) {
                            SearchFilter.ALL -> stringResource(id = R.string.filter_all)
                            SearchFilter.TRACKS -> stringResource(id = R.string.filter_cuts)
                            SearchFilter.ARTISTS -> stringResource(id = R.string.search_filter_artists)
                            SearchFilter.RADIOS -> stringResource(id = R.string.filter_radios)
                        }
                        val count = when (filter) {
                            SearchFilter.ALL -> uiState.tracks.size + uiState.artists.size + uiState.radios.size
                            SearchFilter.TRACKS -> uiState.tracks.size
                            SearchFilter.ARTISTS -> uiState.artists.size
                            SearchFilter.RADIOS -> uiState.radios.size
                        }
                        Cut33FilterChip(
                            label = stringResource(id = R.string.count_paren_format, filterTitle, count),
                            selected = uiState.selectedFilter == filter,
                            onClick = { viewModel.onSelectFilter(filter) },
                            modifier = Modifier.testTag("catalog_filter_${filter.name.lowercase(Locale.ROOT)}")
                        )
                    }
                }
            }
        }

        when {
            !uiState.isShowingResults -> {
                LazyColumn(
                    contentPadding = PaddingValues(
                        start = spacing.screenHorizontal,
                        end = spacing.screenHorizontal,
                        bottom = contentBottomPadding
                    ),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (uiState.recentSearches.isNotEmpty()) {
                        item(key = "door_recent_searches") {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = stringResource(id = R.string.search_recent_title).uppercase(activeLocale),
                                        style = Cut33Theme.typography.labelUI,
                                        color = colors.inkMuted
                                    )
                                    Text(
                                        text = stringResource(id = R.string.search_recent_clear),
                                        style = Cut33Theme.typography.labelUI,
                                        color = colors.accentVermilionTx,
                                        modifier = Modifier
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null,
                                                onClick = viewModel::clearRecentSearches
                                            )
                                            .padding(vertical = 4.dp, horizontal = 4.dp)
                                            .testTag("catalog_clear_recent")
                                    )
                                }

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    uiState.recentSearches.forEach { recent ->
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = 40.dp)
                                                .clip(Cut33Theme.shapes.control)
                                                .background(colors.bgSurface1)
                                                .clickable(
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = null,
                                                    onClick = { viewModel.onQueryChange(recent) }
                                                )
                                                .padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)
                                        ) {
                                            Text(
                                                text = recent,
                                                style = Cut33Theme.typography.bodyUI,
                                                color = colors.inkPrimary
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Icon(
                                                painter = painterResource(id = Cut33Icons.Close),
                                                contentDescription = stringResource(id = R.string.search_clear),
                                                tint = colors.inkMuted,
                                                modifier = Modifier
                                                    .size(14.dp)
                                                    .clickable(
                                                        interactionSource = remember { MutableInteractionSource() },
                                                        indication = null,
                                                        onClick = { viewModel.deleteRecentSearch(recent) }
                                                    )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "door_scenes") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = stringResource(id = R.string.search_door_scenes).uppercase(activeLocale),
                                style = Cut33Theme.typography.labelUI,
                                color = colors.inkMuted
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                catalogQuickTags.chunked(2).forEach { pair ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        pair.forEach { category ->
                                            val displayLabel = category.labelRes?.let { stringResource(id = it) }
                                                ?: category.literalLabel.orEmpty()
                                            Row(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .defaultMinSize(minHeight = 62.dp)
                                                    .clip(Cut33Theme.shapes.control)
                                                    .background(colors.bgSurface1)
                                                    .clickable(
                                                        interactionSource = remember { MutableInteractionSource() },
                                                        indication = null,
                                                        onClick = { viewModel.onQueryChange(category.queryToken) }
                                                    )
                                                    .testTag("catalog_tag_${category.queryToken.lowercase(Locale.ROOT)}"),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .width(2.dp)
                                                        .height(30.dp)
                                                        .background(colors.accentVermilion)
                                                )
                                                Column(
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Text(
                                                        text = category.code,
                                                        style = Cut33Theme.typography.archiveMono,
                                                        color = colors.inkMuted
                                                    )
                                                    Text(
                                                        text = displayLabel,
                                                        style = Cut33Theme.typography.trackTitle,
                                                        color = colors.inkPrimary
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "door_countries") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = stringResource(id = R.string.search_door_countries).uppercase(activeLocale),
                                style = Cut33Theme.typography.labelUI,
                                color = colors.inkMuted
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                radioCountryDoors.chunked(2).forEach { pair ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        pair.forEach { door ->
                                            val localizedCountry = Cut33LocaleHelper.countryDisplayName(
                                                countryCode = door.countryCode,
                                                locale = activeLocale
                                            )
                                            val doorLabel = stringResource(
                                                id = R.string.dot_pair_format,
                                                door.countryCode,
                                                localizedCountry
                                            )
                                            Row(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .defaultMinSize(minHeight = 56.dp)
                                                    .clip(Cut33Theme.shapes.control)
                                                    .background(colors.bgSurface1)
                                                    .clickable(
                                                        interactionSource = remember { MutableInteractionSource() },
                                                        indication = null,
                                                        onClick = {
                                                            viewModel.selectCountryDoor(
                                                                countryCode = door.countryCode,
                                                                countryLabel = doorLabel
                                                            )
                                                        }
                                                    )
                                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                                    .testTag("catalog_country_${door.countryCode.lowercase(Locale.ROOT)}"),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = door.countryCode,
                                                    style = Cut33Theme.typography.archiveMono,
                                                    color = colors.accentBrass
                                                )
                                                Text(
                                                    text = localizedCountry,
                                                    style = Cut33Theme.typography.trackTitle,
                                                    color = colors.inkPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            uiState.isLoading -> {
                LoadingListPlaceholder()
            }

            uiState.errorMessage != null -> {
                ErrorRetryView(
                    message = uiState.errorMessage.orEmpty(),
                    onRetry = viewModel::retrySearch
                )
            }

            uiState.isEmptyResults -> {
                EmptyStateView(
                    iconRes = Cut33Icons.Search,
                    title = stringResource(
                        id = R.string.empty_search_title,
                        uiState.selectedCountryLabel ?: uiState.query
                    ),
                    description = stringResource(id = R.string.empty_search_body)
                )
            }

            else -> {
                val showArtists = uiState.selectedFilter == SearchFilter.ALL ||
                    uiState.selectedFilter == SearchFilter.ARTISTS
                val showTracks = uiState.selectedFilter == SearchFilter.ALL ||
                    uiState.selectedFilter == SearchFilter.TRACKS
                val showRadios = uiState.selectedFilter == SearchFilter.ALL ||
                    uiState.selectedFilter == SearchFilter.RADIOS

                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(bottom = contentBottomPadding),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item(key = "search_legal_banner") {
                        LegalAttributionBanner(
                            modifier = Modifier.padding(
                                horizontal = spacing.screenHorizontal,
                                vertical = 6.dp
                            )
                        )
                    }

                    if (showArtists && uiState.artists.isNotEmpty()) {
                        item(key = "header_artists") {
                            Text(
                                text = stringResource(id = R.string.search_section_artists),
                                style = Cut33Theme.typography.labelUI,
                                color = colors.semanticHuman,
                                modifier = Modifier.padding(
                                    start = spacing.screenHorizontal,
                                    end = spacing.screenHorizontal,
                                    top = 12.dp,
                                    bottom = 6.dp
                                )
                            )
                        }
                        items(
                            items = uiState.artists,
                            key = { artist -> "artist_${artist.id}" }
                        ) { artist ->
                            CatalogArtistRow(
                                artist = artist,
                                onClick = { onOpenArtist(artist.id) }
                            )
                        }
                    }

                    if (showTracks && uiState.tracks.isNotEmpty()) {
                        item(key = "header_tracks") {
                            Text(
                                text = stringResource(id = R.string.search_section_cuts),
                                style = Cut33Theme.typography.labelUI,
                                color = colors.accentVermilionTx,
                                modifier = Modifier.padding(
                                    start = spacing.screenHorizontal,
                                    end = spacing.screenHorizontal,
                                    top = 16.dp,
                                    bottom = 6.dp
                                )
                            )
                        }
                        itemsIndexed(
                            items = uiState.tracks,
                            key = { _, item -> "track_${item.id}" }
                        ) { index, item ->
                            PlayableItemRow(
                                item = item,
                                isActive = item.id == currentPlayingId,
                                isPlaying = isPlaying,
                                isFavorite = item.id in favoriteIds,
                                onOpenDetail = { onOpenDetail(item) },
                                onPlayNow = { onPlayQueue(uiState.tracks, index) },
                                onMoreClick = { onMoreActions(item) },
                                sharedTransitionScope = sharedTransitionScope,
                                animatedVisibilityScope = animatedVisibilityScope,
                                sharedArtworkKey = Cut33SharedKeys.listDetailArtwork(item.id)
                            )
                        }
                    }

                    if (showRadios && uiState.radios.isNotEmpty()) {
                        item(key = "header_radios") {
                            Text(
                                text = stringResource(id = R.string.search_section_radios),
                                style = Cut33Theme.typography.labelUI,
                                color = colors.accentBrass,
                                modifier = Modifier.padding(
                                    start = spacing.screenHorizontal,
                                    end = spacing.screenHorizontal,
                                    top = 16.dp,
                                    bottom = 6.dp
                                )
                            )
                        }
                        itemsIndexed(
                            items = uiState.radios,
                            key = { _, item -> "radio_${item.id}" }
                        ) { index, item ->
                            PlayableItemRow(
                                item = item,
                                isActive = item.id == currentPlayingId,
                                isPlaying = isPlaying,
                                isFavorite = item.id in favoriteIds,
                                onOpenDetail = { onOpenDetail(item) },
                                onPlayNow = { onPlayQueue(uiState.radios, index) },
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

@Composable
private fun CatalogArtistRow(
    artist: ArtistProfile,
    onClick: () -> Unit
) {
    val colors = Cut33Theme.colors
    val spacing = Cut33Theme.spacing
    val activeLocale = LocalContext.current.cut33ActiveLocale()

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = spacing.trackRowMinHeight)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                    onClick = onClick
                )
                .padding(horizontal = spacing.screenHorizontal, vertical = 10.dp)
                .testTag("catalog_artist_row_${artist.id}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Cut33Artwork(
                artworkUrl = artist.avatarUrl,
                streamType = StreamType.ON_DEMAND_TRACK,
                size = 52.dp,
                contentDescription = artist.name
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = artist.name,
                        style = Cut33Theme.typography.trackTitle,
                        color = colors.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (artist.isVerified) {
                        Box(
                            modifier = Modifier
                                .clip(Cut33Theme.shapes.control)
                                .background(colors.semanticHuman.copy(alpha = 0.16f))
                                .border(
                                    width = 0.5.dp,
                                    color = colors.semanticHuman.copy(alpha = 0.55f),
                                    shape = Cut33Theme.shapes.control
                                )
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = stringResource(id = R.string.badge_direct_press).uppercase(activeLocale),
                                style = Cut33Theme.typography.labelUI,
                                color = colors.semanticHuman
                            )
                        }
                    }
                }

                val subtitle = listOfNotNull(
                    artist.handle.takeIf { it.isNotBlank() }?.let { "@$it" },
                    artist.location?.takeIf { it.isNotBlank() }
                ).joinToString(" · ")

                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = Cut33Theme.typography.archiveMono,
                        color = colors.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Icon(
                painter = painterResource(id = Cut33Icons.Artist),
                contentDescription = stringResource(id = R.string.action_go_to_artist),
                tint = colors.inkSecondary,
                modifier = Modifier.size(18.dp)
            )
        }

        HorizontalDivider(
            thickness = 0.5.dp,
            color = colors.borderSubtle,
            modifier = Modifier.padding(horizontal = spacing.screenHorizontal)
        )
    }
}

