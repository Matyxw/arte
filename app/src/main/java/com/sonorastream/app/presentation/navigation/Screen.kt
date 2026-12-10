package com.sonorastream.app.presentation.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.sonorastream.app.R
import com.sonorastream.app.presentation.components.brand.Cut33Icons

/**
 * Los 4 destinos fijos de CUT 33 (v7.0 §8) con paridad 1:1 entre barra inferior,
 * NavigationRail y Android Auto.
 */
sealed class Screen(
    val route: String,
    @StringRes val labelRes: Int,
    @DrawableRes val iconRes: Int
) {
    data object Room : Screen(
        route = "room",
        labelRes = R.string.nav_room,
        iconRes = Cut33Icons.NavRoom
    )

    data object Catalog : Screen(
        route = "catalog",
        labelRes = R.string.nav_catalog,
        iconRes = Cut33Icons.NavCatalog
    )

    data object Shelf : Screen(
        route = "shelf",
        labelRes = R.string.nav_shelf,
        iconRes = Cut33Icons.NavShelf
    )

    data object Diary : Screen(
        route = "diary",
        labelRes = R.string.nav_diary,
        iconRes = Cut33Icons.NavDiary
    )

    companion object {
        val destinations: List<Screen> by lazy { listOf(Room, Catalog, Shelf, Diary) }
    }
}
