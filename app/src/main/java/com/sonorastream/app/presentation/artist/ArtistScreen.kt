package com.sonorastream.app.presentation.artist

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonorastream.app.R
import com.sonorastream.app.domain.model.ArtistCollection
import com.sonorastream.app.domain.model.ArtistDetail
import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.domain.model.StreamType
import com.sonorastream.app.presentation.components.Cut33Artwork
import com.sonorastream.app.presentation.components.Cut33FilterChip
import com.sonorastream.app.presentation.components.Cut33IconButton
import com.sonorastream.app.presentation.components.Cut33PrimaryButton
import com.sonorastream.app.presentation.components.Cut33SharedKeys
import com.sonorastream.app.presentation.components.EmptyStateView
import com.sonorastream.app.presentation.components.ErrorRetryView
import com.sonorastream.app.presentation.components.LoadingListPlaceholder
import com.sonorastream.app.presentation.components.PlayableItemRow
import com.sonorastream.app.presentation.components.brand.Cut33Icons
import com.sonorastream.app.presentation.i18n.cut33ActiveLocale
import com.sonorastream.app.presentation.theme.Cut33Theme

/**
 * Pantalla editorial de Artista (v7.0 Ley I & Ley VII):
 * - Retrato rectangular estricto a 0 dp con guarda de contraste de 0.5 dp.
 * - Sello salvia Corte Directo únicamente cuando isVerified == true en Audius.
 * - Cero contadores de vanidad (oyentes mensuales, seguidores o rankings).
 * - Navegación estricta por artistId real.
 */
@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalLayoutApi::class)
@Composable
fun ArtistScreen(
    artistId: String,
    currentPlayingId: String?,
    isPlaying: Boolean,
    favoriteIds: Set<String>,
    onBack: () -> Unit,
    onPlayQueue: (List<PlayableItem>, Int) -> Unit,
    onOpenDetail: (PlayableItem) -> Unit,
    onMoreActions: (PlayableItem) -> Unit,
    contentBottomPadding: Dp,
    onShareFirstPressingCredits: ((ArtistDetail) -> Unit)? = null,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    viewModel: ArtistViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = Cut33Theme.colors
    val spacing = Cut33Theme.spacing
    val activeLocale = LocalContext.current.cut33ActiveLocale()

    LaunchedEffect(artistId) {
        viewModel.loadArtist(artistId)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgCanvas)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Cut33IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("artist_back_button")
            ) {
                Icon(
                    painter = painterResource(id = Cut33Icons.Back),
                    contentDescription = stringResource(id = R.string.detail_back),
                    tint = colors.inkPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(id = R.string.label_artist).uppercase(activeLocale),
                style = Cut33Theme.typography.labelUI,
                color = colors.inkMuted
            )
        }

        when {
            uiState.isLoading -> {
                LoadingListPlaceholder(modifier = Modifier.fillMaxSize())
            }

            uiState.errorMessage != null -> {
                ErrorRetryView(
                    message = uiState.errorMessage.orEmpty(),
                    onRetry = viewModel::retry
                )
            }

            uiState.detail != null -> {
                val detail: ArtistDetail = uiState.detail!!
                val profile = detail.profile
                var expandedCollectionId by rememberSaveable(artistId) {
                    mutableStateOf<String?>(null)
                }

                LazyColumn(
                    contentPadding = PaddingValues(bottom = contentBottomPadding),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item(key = "artist_header") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = spacing.screenHorizontal, vertical = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                // Retrato rectangular a 0 dp (prohibido círculo)
                                Cut33Artwork(
                                    artworkUrl = profile.avatarUrl,
                                    streamType = StreamType.ON_DEMAND_TRACK,
                                    size = 104.dp,
                                    contentDescription = profile.name,
                                    placeholderMemoryCacheKey = profile.avatarUrl
                                )

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (profile.isVerified) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier
                                                .clip(Cut33Theme.shapes.control)
                                                .background(colors.semanticHuman.copy(alpha = 0.14f))
                                                .border(
                                                    width = 0.5.dp,
                                                    color = colors.semanticHuman.copy(alpha = 0.55f),
                                                    shape = Cut33Theme.shapes.control
                                                )
                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                                .testTag("artist_direct_press_badge")
                                        ) {
                                            Icon(
                                                painter = painterResource(id = Cut33Icons.DirectPress),
                                                contentDescription = null,
                                                tint = colors.semanticHuman,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = stringResource(id = R.string.badge_direct_press).uppercase(activeLocale),
                                                style = Cut33Theme.typography.labelUI,
                                                color = colors.semanticHuman
                                            )
                                        }
                                    }

                                    Text(
                                        text = profile.name,
                                        style = Cut33Theme.typography.albumTitle,
                                        color = colors.inkPrimary
                                    )

                                    val subLine = buildList {
                                        if (profile.handle.isNotBlank()) add("@${profile.handle}")
                                        profile.location?.takeIf { it.isNotBlank() }?.let { add(it) }
                                    }.joinToString(" · ")

                                    if (subLine.isNotBlank()) {
                                        Text(
                                            text = subLine,
                                            style = Cut33Theme.typography.archiveMono,
                                            color = colors.inkMuted,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (detail.tracks.isNotEmpty()) {
                                    Cut33PrimaryButton(
                                        onClick = { onPlayQueue(detail.tracks, 0) },
                                        modifier = Modifier.testTag("artist_play_all_button")
                                    ) {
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

                                Cut33FilterChip(
                                    label = if (uiState.isFollowing) {
                                        stringResource(id = R.string.artist_following_action)
                                    } else {
                                        stringResource(id = R.string.artist_follow_action)
                                    },
                                    selected = uiState.isFollowing,
                                    iconRes = if (uiState.isFollowing) {
                                        Cut33Icons.Following
                                    } else {
                                        Cut33Icons.Follow
                                    },
                                    onClick = viewModel::toggleFollow,
                                    modifier = Modifier.testTag("artist_follow_button")
                                )

                                if (onShareFirstPressingCredits != null) {
                                    Cut33FilterChip(
                                        label = stringResource(id = R.string.first_pressing_credits_card),
                                        selected = false,
                                        iconRes = Cut33Icons.FirstPressing,
                                        onClick = { onShareFirstPressingCredits(detail) },
                                        modifier = Modifier.testTag("artist_first_pressing_credits_button")
                                    )
                                }
                            }

                            if (!profile.bio.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = profile.bio,
                                    style = Cut33Theme.typography.editorialBody,
                                    color = colors.inkSecondary
                                )
                            }
                        }
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = colors.borderSubtle,
                            modifier = Modifier.padding(horizontal = spacing.screenHorizontal)
                        )
                    }

                    if (detail.collections.isNotEmpty()) {
                        item(key = "artist_collections_header") {
                            Text(
                                text = stringResource(id = R.string.artist_collections_section),
                                style = Cut33Theme.typography.labelUI,
                                color = colors.accentBrass,
                                modifier = Modifier.padding(
                                    start = spacing.screenHorizontal,
                                    end = spacing.screenHorizontal,
                                    top = 18.dp,
                                    bottom = 8.dp
                                )
                            )
                        }

                        detail.collections.forEach { collection ->
                            val isExpanded = expandedCollectionId == collection.id
                            item(key = "artist_collection_${collection.id}") {
                                ArtistCollectionCard(
                                    collection = collection,
                                    isExpanded = isExpanded,
                                    onToggleExpand = {
                                        expandedCollectionId = if (isExpanded) null else collection.id
                                    },
                                    onPlayCollection = {
                                        if (collection.tracks.isNotEmpty()) {
                                            onPlayQueue(collection.tracks, 0)
                                        }
                                    },
                                    modifier = Modifier.padding(
                                        horizontal = spacing.screenHorizontal,
                                        vertical = 4.dp
                                    )
                                )
                            }
                            if (isExpanded && collection.tracks.isNotEmpty()) {
                                itemsIndexed(
                                    items = collection.tracks,
                                    key = { idx, t -> "col_${collection.id}_${t.id}_$idx" }
                                ) { idx, track ->
                                    PlayableItemRow(
                                        item = track,
                                        isActive = track.id == currentPlayingId,
                                        isPlaying = isPlaying,
                                        isFavorite = track.id in favoriteIds,
                                        onOpenDetail = { onOpenDetail(track) },
                                        onPlayNow = { onPlayQueue(collection.tracks, idx) },
                                        onMoreClick = { onMoreActions(track) },
                                        sharedTransitionScope = sharedTransitionScope,
                                        animatedVisibilityScope = animatedVisibilityScope,
                                        sharedArtworkKey = Cut33SharedKeys.listDetailArtwork(track.id)
                                    )
                                }
                            }
                        }
                    }

                    item(key = "artist_cuts_header") {
                        Text(
                            text = stringResource(id = R.string.artist_cuts_section),
                            style = Cut33Theme.typography.labelUI,
                            color = colors.accentVermilionTx,
                            modifier = Modifier.padding(
                                start = spacing.screenHorizontal,
                                end = spacing.screenHorizontal,
                                top = 20.dp,
                                bottom = 6.dp
                            )
                        )
                    }

                    if (detail.tracks.isEmpty()) {
                        item(key = "artist_cuts_empty") {
                            EmptyStateView(
                                iconRes = Cut33Icons.Artist,
                                title = profile.name,
                                description = stringResource(id = R.string.artist_empty_cuts)
                            )
                        }
                    } else {
                        itemsIndexed(
                            items = detail.tracks,
                            key = { _, track -> "artist_track_${track.id}" }
                        ) { index, track ->
                            PlayableItemRow(
                                item = track,
                                isActive = track.id == currentPlayingId,
                                isPlaying = isPlaying,
                                isFavorite = track.id in favoriteIds,
                                onOpenDetail = { onOpenDetail(track) },
                                onPlayNow = { onPlayQueue(detail.tracks, index) },
                                onMoreClick = { onMoreActions(track) },
                                sharedTransitionScope = sharedTransitionScope,
                                animatedVisibilityScope = animatedVisibilityScope,
                                sharedArtworkKey = Cut33SharedKeys.listDetailArtwork(track.id)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtistCollectionCard(
    collection: ArtistCollection,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onPlayCollection: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = Cut33Theme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 68.dp)
            .clip(Cut33Theme.shapes.control)
            .background(colors.bgSurface1)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onToggleExpand
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Cut33Artwork(
            artworkUrl = collection.artworkUrl,
            streamType = StreamType.ON_DEMAND_TRACK,
            size = 52.dp,
            contentDescription = collection.title
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = collection.title,
                style = Cut33Theme.typography.trackTitle,
                color = colors.inkPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            val kindLabel = if (collection.isAlbum) {
                stringResource(id = R.string.artist_album_tag)
            } else {
                stringResource(id = R.string.artist_playlist_tag)
            }
            val tracksLabel = pluralStringResource(
                id = R.plurals.artist_tracks_count,
                count = collection.trackCount,
                collection.trackCount
            )
            val metaText = listOfNotNull(
                kindLabel,
                tracksLabel,
                collection.releaseDate?.take(4)
            ).joinToString(" · ")

            Text(
                text = metaText,
                style = Cut33Theme.typography.archiveMono,
                color = colors.inkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (collection.tracks.isNotEmpty()) {
            Cut33IconButton(
                onClick = onPlayCollection,
                modifier = Modifier.testTag("collection_play_${collection.id}")
            ) {
                Icon(
                    painter = painterResource(id = Cut33Icons.Play),
                    contentDescription = stringResource(id = R.string.row_play_now_desc, collection.title),
                    tint = colors.accentVermilion,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Icon(
            painter = painterResource(
                id = if (isExpanded) Cut33Icons.ChevronUp else Cut33Icons.ChevronDown
            ),
            contentDescription = null,
            tint = colors.inkMuted,
            modifier = Modifier.size(16.dp)
        )
    }
}
