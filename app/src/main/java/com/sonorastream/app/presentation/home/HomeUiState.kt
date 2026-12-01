package com.sonorastream.app.presentation.home

import com.sonorastream.app.domain.model.PlayableItem

enum class HomeTab(val label: String) {
    TRACKS("Canciones"),
    RADIOS("Radios en Vivo")
}

data class RadioCountryOption(
    val code: String,
    val label: String
)

/**
 * Estado inmutable de la pantalla Inicio/Explorar.
 */
data class HomeUiState(
    val selectedTab: HomeTab = HomeTab.TRACKS,
    val tracks: List<PlayableItem> = emptyList(),
    val isLoadingTracks: Boolean = true,
    val tracksError: String? = null,
    val selectedCountryCode: String = "AR",
    val radios: List<PlayableItem> = emptyList(),
    val isLoadingRadios: Boolean = true,
    val radiosError: String? = null,
    val isRefreshing: Boolean = false
) {
    companion object {
        val countryOptions = listOf(
            RadioCountryOption("AR", "Argentina"),
            RadioCountryOption("ES", "España"),
            RadioCountryOption("MX", "México"),
            RadioCountryOption("US", "EE.UU."),
            RadioCountryOption("GB", "Reino Unido"),
            RadioCountryOption("BR", "Brasil")
        )
    }
}
