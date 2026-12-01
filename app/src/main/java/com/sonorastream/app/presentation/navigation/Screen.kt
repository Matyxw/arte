package com.sonorastream.app.presentation.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Destinos principales de la barra de navegación inferior de SonoraStream.
 */
sealed class Screen(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    data object Home : Screen(
        route = "home",
        label = "Inicio",
        icon = Icons.Rounded.Home
    )

    data object Search : Screen(
        route = "search",
        label = "Buscar",
        icon = Icons.Rounded.Search
    )

    data object Library : Screen(
        route = "library",
        label = "Tu Biblioteca",
        icon = Icons.Rounded.LibraryMusic
    )

    companion object {
        val bottomBarItems = listOf(Home, Search, Library)
    }
}
