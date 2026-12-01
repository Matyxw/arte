package com.sonorastream.app.presentation.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.presentation.components.EmptyStateView
import com.sonorastream.app.presentation.components.ErrorRetryView
import com.sonorastream.app.presentation.components.LegalAttributionBanner
import com.sonorastream.app.presentation.components.LoadingListPlaceholder
import com.sonorastream.app.presentation.components.PlayableItemRow
import com.sonorastream.app.presentation.theme.SonoraGreen
import com.sonorastream.app.presentation.theme.SonoraLiveRed
import com.sonorastream.app.presentation.theme.SonoraSurfaceElevated
import com.sonorastream.app.presentation.theme.SonoraTextPrimary
import com.sonorastream.app.presentation.theme.SonoraTextSecondary

private data class QuickSearchCategory(
    val title: String,
    val startColor: Color,
    val endColor: Color
)

private val quickSearchCategories = listOf(
    QuickSearchCategory("Rock", Color(0xFFB91C1C), Color(0xFF450A0A)),
    QuickSearchCategory("Electronic", Color(0xFF6D28D9), Color(0xFF2E1065)),
    QuickSearchCategory("Trap", Color(0xFF1D4ED8), Color(0xFF172554)),
    QuickSearchCategory("Pop", Color(0xFF0F766E), Color(0xFF042F2E)),
    QuickSearchCategory("Lo-Fi", Color(0xFFB45309), Color(0xFF451A03)),
    QuickSearchCategory("Jazz", Color(0xFF0369A1), Color(0xFF082F49)),
    QuickSearchCategory("Aspen", Color(0xFF15803D), Color(0xFF052E16)),
    QuickSearchCategory("Synthwave", Color(0xFF9D174D), Color(0xFF500724))
)

@Composable
fun SearchScreen(
    currentPlayingId: String?,
    isPlaying: Boolean,
    favoriteIds: Set<String>,
    onPlayQueue: (List<PlayableItem>, Int) -> Unit,
    onToggleFavorite: (PlayableItem) -> Unit,
    contentBottomPadding: Dp,
    viewModel: SearchViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Text(
                text = "Buscar",
                style = MaterialTheme.typography.headlineMedium,
                color = SonoraTextPrimary
            )

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = uiState.query,
                onValueChange = viewModel::onQueryChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                placeholder = {
                    Text(
                        text = "Canciones, artistas o radios (Rock, Trap, Aspen...)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF555555)
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = Color.Black
                    )
                },
                trailingIcon = {
                    if (uiState.query.isNotEmpty()) {
                        IconButton(onClick = viewModel::clearQuery) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Limpiar búsqueda",
                                tint = Color.Black
                            )
                        }
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                    focusedTextColor = Color.Black,
                    unfocusedTextColor = Color.Black,
                    cursorColor = SonoraGreen,
                    focusedBorderColor = SonoraGreen,
                    unfocusedBorderColor = Color.Transparent
                )
            )

            if (uiState.hasSearched) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SearchFilter.entries.forEach { filter ->
                        val selected = uiState.selectedFilter == filter
                        FilterChip(
                            selected = selected,
                            onClick = { viewModel.onSelectFilter(filter) },
                            label = {
                                val count = when (filter) {
                                    SearchFilter.ALL -> uiState.tracks.size + uiState.radios.size
                                    SearchFilter.TRACKS -> uiState.tracks.size
                                    SearchFilter.RADIOS -> uiState.radios.size
                                }
                                Text(
                                    text = "${filter.label} ($count)",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SonoraGreen,
                                selectedLabelColor = Color.Black,
                                containerColor = SonoraSurfaceElevated,
                                labelColor = SonoraTextSecondary
                            ),
                            border = null,
                            shape = RoundedCornerShape(50)
                        )
                    }
                }
            }
        }

        when {
            uiState.query.isBlank() -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp)
                ) {
                    Text(
                        text = "Explorar por género o emisora",
                        style = MaterialTheme.typography.titleSmall,
                        color = SonoraTextSecondary,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = contentBottomPadding)
                    ) {
                        items(quickSearchCategories, key = { it.title }) { category ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(74.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(category.startColor, category.endColor)
                                        )
                                    )
                                    .clickable { viewModel.onQueryChange(category.title) }
                                    .padding(14.dp),
                                contentAlignment = Alignment.BottomStart
                            ) {
                                Text(
                                    text = category.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = SonoraTextPrimary
                                )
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
                    message = uiState.errorMessage!!,
                    onRetry = viewModel::retrySearch
                )
            }

            uiState.isEmptyResults -> {
                EmptyStateView(
                    icon = Icons.Rounded.Search,
                    title = "Sin resultados para \"${uiState.query}\"",
                    description = "Probá buscando otro artista, género musical o nombre de radio."
                )
            }

            else -> {
                val showTracks = uiState.selectedFilter == SearchFilter.ALL ||
                    uiState.selectedFilter == SearchFilter.TRACKS
                val showRadios = uiState.selectedFilter == SearchFilter.ALL ||
                    uiState.selectedFilter == SearchFilter.RADIOS

                LazyColumn(
                    contentPadding = PaddingValues(bottom = contentBottomPadding),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item(key = "search_legal_banner") {
                        LegalAttributionBanner(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }

                    if (showTracks && uiState.tracks.isNotEmpty()) {
                        item(key = "header_tracks") {
                            Text(
                                text = "CANCIONES COMPLETAS (AUDIUS)",
                                style = MaterialTheme.typography.labelMedium,
                                color = SonoraGreen,
                                modifier = Modifier.padding(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 12.dp,
                                    bottom = 4.dp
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
                                onClick = { onPlayQueue(uiState.tracks, index) },
                                onToggleFavorite = { onToggleFavorite(item) }
                            )
                        }
                    }

                    if (showRadios && uiState.radios.isNotEmpty()) {
                        item(key = "header_radios") {
                            Text(
                                text = "RADIOS EN VIVO (RADIO BROWSER)",
                                style = MaterialTheme.typography.labelMedium,
                                color = SonoraLiveRed,
                                modifier = Modifier.padding(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 16.dp,
                                    bottom = 4.dp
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
                                onClick = { onPlayQueue(uiState.radios, index) },
                                onToggleFavorite = { onToggleFavorite(item) }
                            )
                        }
                    }
                }
            }
        }
    }
}
