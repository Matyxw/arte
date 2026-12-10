package com.sonorastream.app.presentation.home

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.sonorastream.app.R
import com.sonorastream.app.domain.model.PlayableItem

enum class HomeTab(@StringRes val labelRes: Int) {
    TRACKS(R.string.room_tab_cuts),
    RADIOS(R.string.room_tab_radios)
}

@Immutable
data class RadioCountryOption(
    val code: String
)

/**
 * Estado inmutable de la pantalla Inicio/Explorar.
 */
@Immutable
data class HomeUiState(
    val selectedTab: HomeTab = HomeTab.TRACKS,
    val tracks: List<PlayableItem> = emptyList(),
    val isLoadingTracks: Boolean = true,
    val tracksError: String? = null,
    val selectedCountryCode: String = "AR",
    val radios: List<PlayableItem> = emptyList(),
    val isLoadingRadios: Boolean = true,
    val radiosError: String? = null,
    val favorites: List<PlayableItem> = emptyList(),
    val pinnedAtrilSlots: List<com.sonorastream.app.domain.model.AtrilSlot> = emptyList(),
    val pinnedAtrilIds: Set<String> = emptySet(),
    val isRefreshing: Boolean = false
) {
    /**
     * Bloque "En tu Atril" (2x2): prioriza piezas fijadas en atril_pins (Room),
     * completando sin duplicados con favoritos y catálogo real hasta 4 piezas.
     */
    val atrilItems: List<PlayableItem>
        get() {
            val result = LinkedHashMap<String, PlayableItem>(4)
            pinnedAtrilSlots.sortedBy { it.slotIndex }.forEach { slot ->
                if (result.size < 4) result[slot.item.id] = slot.item
            }
            if (result.size < 4) {
                favorites.forEach { item ->
                    if (result.size < 4 && !result.containsKey(item.id)) {
                        result[item.id] = item
                    }
                }
            }
            if (result.size < 4) {
                tracks.forEach { item ->
                    if (result.size < 4 && !result.containsKey(item.id)) {
                        result[item.id] = item
                    }
                }
            }
            if (result.size < 4) {
                radios.forEach { item ->
                    if (result.size < 4 && !result.containsKey(item.id)) {
                        result[item.id] = item
                    }
                }
            }
            return result.values.toList()
        }

    /** Selección de la Casa real proveniente del catálogo activo. */
    val houseSelection: PlayableItem?
        get() = when (selectedTab) {
            HomeTab.TRACKS -> tracks.firstOrNull() ?: radios.firstOrNull()
            HomeTab.RADIOS -> radios.firstOrNull() ?: tracks.firstOrNull()
        }

    companion object {
        val countryOptions = listOf(
            RadioCountryOption("AR"),
            RadioCountryOption("ES"),
            RadioCountryOption("MX"),
            RadioCountryOption("US"),
            RadioCountryOption("GB"),
            RadioCountryOption("BR")
        )
    }
}
