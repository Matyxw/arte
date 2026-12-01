package com.sonorastream.app.presentation.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.sonorastream.app.presentation.theme.SonoraSurfaceElevated
import com.sonorastream.app.presentation.theme.SonoraTextPrimary
import com.sonorastream.app.presentation.theme.SonoraTextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    currentPlayingId: String?,
    isPlaying: Boolean,
    favoriteIds: Set<String>,
    onPlayQueue: (List<PlayableItem>, Int) -> Unit,
    onToggleFavorite: (PlayableItem) -> Unit,
    contentBottomPadding: Dp,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize()) {
        // Encabezado principal
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Text(
                text = "SonoraStream",
                style = MaterialTheme.typography.headlineMedium,
                color = SonoraTextPrimary
            )
            Text(
                text = "Catálogo completo legal • Música VOD y Radios 24/7",
                style = MaterialTheme.typography.bodySmall,
                color = SonoraTextSecondary
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Pestañas duales: Canciones vs Radios en Vivo
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HomeTabButton(
                    tab = HomeTab.TRACKS,
                    isSelected = uiState.selectedTab == HomeTab.TRACKS,
                    onClick = { viewModel.selectTab(HomeTab.TRACKS) },
                    modifier = Modifier.weight(1f)
                )
                HomeTabButton(
                    tab = HomeTab.RADIOS,
                    isSelected = uiState.selectedTab == HomeTab.RADIOS,
                    onClick = { viewModel.selectTab(HomeTab.RADIOS) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Selector de país para el módulo de Radios en Vivo
        if (uiState.selectedTab == HomeTab.RADIOS) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 6.dp)
            ) {
                items(HomeUiState.countryOptions, key = { it.code }) { option ->
                    val selected = option.code == uiState.selectedCountryCode
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.selectRadioCountry(option.code) },
                        label = {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SonoraTextPrimary,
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

        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = viewModel::refreshCurrentTab,
            modifier = Modifier.weight(1f)
        ) {
            when (uiState.selectedTab) {
                HomeTab.TRACKS -> {
                    when {
                        uiState.isLoadingTracks && uiState.tracks.isEmpty() -> {
                            LoadingListPlaceholder()
                        }
                        uiState.tracksError != null && uiState.tracks.isEmpty() -> {
                            ErrorRetryView(
                                message = uiState.tracksError!!,
                                onRetry = viewModel::loadTrendingTracks
                            )
                        }
                        uiState.tracks.isEmpty() -> {
                            EmptyStateView(
                                icon = Icons.Rounded.MusicNote,
                                title = "Sin canciones disponibles",
                                description = "Deslizá hacia abajo para actualizar las tendencias."
                            )
                        }
                        else -> {
                            LazyColumn(
                                contentPadding = PaddingValues(bottom = contentBottomPadding),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                item(key = "legal_banner_tracks") {
                                    LegalAttributionBanner(
                                        modifier = Modifier.padding(
                                            horizontal = 16.dp,
                                            vertical = 6.dp
                                        )
                                    )
                                }
                                itemsIndexed(
                                    items = uiState.tracks,
                                    key = { _, item -> item.id }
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
                        }
                    }
                }

                HomeTab.RADIOS -> {
                    when {
                        uiState.isLoadingRadios && uiState.radios.isEmpty() -> {
                            LoadingListPlaceholder()
                        }
                        uiState.radiosError != null && uiState.radios.isEmpty() -> {
                            ErrorRetryView(
                                message = uiState.radiosError!!,
                                onRetry = { viewModel.loadTopRadios() }
                            )
                        }
                        uiState.radios.isEmpty() -> {
                            EmptyStateView(
                                icon = Icons.Rounded.Radio,
                                title = "Sin emisoras activas",
                                description = "Probá seleccionar otro país o actualizar el listado."
                            )
                        }
                        else -> {
                            LazyColumn(
                                contentPadding = PaddingValues(bottom = contentBottomPadding),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                item(key = "legal_banner_radios") {
                                    LegalAttributionBanner(
                                        modifier = Modifier.padding(
                                            horizontal = 16.dp,
                                            vertical = 6.dp
                                        )
                                    )
                                }
                                itemsIndexed(
                                    items = uiState.radios,
                                    key = { _, item -> item.id }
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
    }
}

@Composable
private fun HomeTabButton(
    tab: HomeTab,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = if (isSelected) SonoraGreen else SonoraSurfaceElevated
    ) {
        Row(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 14.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (tab == HomeTab.TRACKS) Icons.Rounded.MusicNote else Icons.Rounded.Radio,
                contentDescription = null,
                tint = if (isSelected) Color.Black else SonoraTextSecondary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.size(6.dp))
            Text(
                text = tab.label,
                style = MaterialTheme.typography.titleSmall,
                color = if (isSelected) Color.Black else SonoraTextPrimary
            )
        }
    }
}
