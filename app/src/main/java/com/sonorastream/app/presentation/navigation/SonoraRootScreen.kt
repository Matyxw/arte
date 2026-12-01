package com.sonorastream.app.presentation.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.sonorastream.app.presentation.home.HomeScreen
import com.sonorastream.app.presentation.library.LibraryScreen
import com.sonorastream.app.presentation.player.FullPlayerSheet
import com.sonorastream.app.presentation.player.MiniPlayerBar
import com.sonorastream.app.presentation.player.PlayerViewModel
import com.sonorastream.app.presentation.search.SearchScreen
import com.sonorastream.app.presentation.theme.SonoraBackground
import com.sonorastream.app.presentation.theme.SonoraGreen
import com.sonorastream.app.presentation.theme.SonoraOutline
import com.sonorastream.app.presentation.theme.SonoraTextPrimary
import com.sonorastream.app.presentation.theme.SonoraTextSecondary

/**
 * Contenedor raíz de SonoraStream que coordina:
 * - NavHost (Inicio, Buscar, Tu Biblioteca).
 * - MiniPlayerBar persistente animado sobre la Bottom Navigation Bar.
 * - FullPlayerSheet modal sincronizado con PlayerViewModel.
 * - Snackbar global para errores de reproducción sin interrumpir la navegación.
 */
@Composable
fun SonoraRootScreen(
    playerViewModel: PlayerViewModel = hiltViewModel()
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val playerUiState by playerViewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var isFullPlayerVisible by rememberSaveable { mutableStateOf(false) }

    // Muestra errores de ExoPlayer en un Snackbar cuando el FullPlayer está minimizado
    LaunchedEffect(playerUiState.playback.errorMessage, isFullPlayerVisible) {
        val message = playerUiState.playback.errorMessage
        if (!message.isNullOrBlank() && !isFullPlayerVisible) {
            snackbarHostState.showSnackbar(message)
            playerViewModel.clearPlaybackError()
        }
    }

    Scaffold(
        containerColor = SonoraBackground,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            Column(modifier = Modifier.navigationBarsPadding()) {
                AnimatedVisibility(
                    visible = playerUiState.currentItem != null,
                    enter = slideInVertically(initialOffsetY = { it }),
                    exit = slideOutVertically(targetOffsetY = { it })
                ) {
                    MiniPlayerBar(
                        uiState = playerUiState,
                        onExpandPlayer = { isFullPlayerVisible = true },
                        onTogglePlayPause = playerViewModel::togglePlayPause,
                        onToggleFavorite = playerViewModel::toggleFavorite
                    )
                }

                HorizontalDivider(color = SonoraOutline, thickness = 0.8.dp)

                NavigationBar(
                    containerColor = SonoraBackground,
                    tonalElevation = 0.dp
                ) {
                    Screen.bottomBarItems.forEach { screen ->
                        val selected = currentRoute == screen.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (!selected) {
                                    navController.navigate(screen.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = screen.icon,
                                    contentDescription = screen.label
                                )
                            },
                            label = {
                                Text(
                                    text = screen.label,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = SonoraGreen,
                                selectedTextColor = SonoraTextPrimary,
                                unselectedIconColor = SonoraTextSecondary,
                                unselectedTextColor = SonoraTextSecondary,
                                indicatorColor = Color.Transparent
                            )
                        )
                    }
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
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            NavHost(
                navController = navController,
                startDestination = Screen.Home.route,
                modifier = Modifier.fillMaxSize()
            ) {
                composable(Screen.Home.route) {
                    HomeScreen(
                        currentPlayingId = currentPlayingId,
                        isPlaying = isPlaying,
                        favoriteIds = favoriteIds,
                        onPlayQueue = playerViewModel::playQueue,
                        onToggleFavorite = playerViewModel::toggleFavorite,
                        contentBottomPadding = 24.dp
                    )
                }

                composable(Screen.Search.route) {
                    SearchScreen(
                        currentPlayingId = currentPlayingId,
                        isPlaying = isPlaying,
                        favoriteIds = favoriteIds,
                        onPlayQueue = playerViewModel::playQueue,
                        onToggleFavorite = playerViewModel::toggleFavorite,
                        contentBottomPadding = 24.dp
                    )
                }

                composable(Screen.Library.route) {
                    LibraryScreen(
                        currentPlayingId = currentPlayingId,
                        isPlaying = isPlaying,
                        favoriteIds = favoriteIds,
                        onPlayQueue = playerViewModel::playQueue,
                        onToggleFavorite = playerViewModel::toggleFavorite,
                        contentBottomPadding = 24.dp
                    )
                }
            }
        }
    }

    if (isFullPlayerVisible && playerUiState.currentItem != null) {
        FullPlayerSheet(
            uiState = playerUiState,
            onDismiss = { isFullPlayerVisible = false },
            onTogglePlayPause = playerViewModel::togglePlayPause,
            onSeekTo = playerViewModel::seekTo,
            onSkipToNext = playerViewModel::skipToNext,
            onSkipToPrevious = playerViewModel::skipToPrevious,
            onToggleFavorite = playerViewModel::toggleFavorite
        )
    }
}
