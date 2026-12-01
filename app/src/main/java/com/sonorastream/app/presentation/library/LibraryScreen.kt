package com.sonorastream.app.presentation.library

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.sonorastream.app.presentation.components.LegalAttributionBanner
import com.sonorastream.app.presentation.components.PlayableItemRow
import com.sonorastream.app.presentation.theme.SonoraGreen
import com.sonorastream.app.presentation.theme.SonoraGreenDark
import com.sonorastream.app.presentation.theme.SonoraSurfaceElevated
import com.sonorastream.app.presentation.theme.SonoraTextPrimary
import com.sonorastream.app.presentation.theme.SonoraTextSecondary

@Composable
fun LibraryScreen(
    currentPlayingId: String?,
    isPlaying: Boolean,
    favoriteIds: Set<String>,
    onPlayQueue: (List<PlayableItem>, Int) -> Unit,
    onToggleFavorite: (PlayableItem) -> Unit,
    contentBottomPadding: Dp,
    viewModel: LibraryViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize()) {
        // Header estilo playlist "Tus Me Gusta"
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(SonoraGreenDark.copy(alpha = 0.45f), Color.Transparent)
                    )
                )
                .padding(horizontal = 16.dp, vertical = 16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            Brush.linearGradient(listOf(SonoraGreen, SonoraGreenDark))
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = null,
                        tint = SonoraTextPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column {
                    Text(
                        text = "Tus Me Gusta",
                        style = MaterialTheme.typography.headlineMedium,
                        color = SonoraTextPrimary
                    )
                    Text(
                        text = "${uiState.allFavorites.size} elementos guardados offline",
                        style = MaterialTheme.typography.bodySmall,
                        color = SonoraTextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LibraryFilter.entries.forEach { filter ->
                    val selected = uiState.selectedFilter == filter
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.selectFilter(filter) },
                        label = {
                            Text(
                                text = filter.label,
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

        if (uiState.visibleFavorites.isEmpty()) {
            EmptyStateView(
                icon = Icons.Rounded.Favorite,
                title = "Todavía no tenés favoritos",
                description = "Tocá el corazón en cualquier canción de Audius o emisora en vivo para guardarla en tu biblioteca local."
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = contentBottomPadding),
                modifier = Modifier.fillMaxSize()
            ) {
                item(key = "library_legal_banner") {
                    LegalAttributionBanner(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
                itemsIndexed(
                    items = uiState.visibleFavorites,
                    key = { _, item -> item.id }
                ) { index, item ->
                    PlayableItemRow(
                        item = item,
                        isActive = item.id == currentPlayingId,
                        isPlaying = isPlaying,
                        isFavorite = item.id in favoriteIds,
                        onClick = { onPlayQueue(uiState.visibleFavorites, index) },
                        onToggleFavorite = { onToggleFavorite(item) }
                    )
                }
            }
        }
    }
}
