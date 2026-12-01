package com.sonorastream.app.domain.usecase

import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.domain.repository.MusicRepository
import javax.inject.Inject

/**
 * Encapsula la acción de negocio para agregar o quitar cualquier
 * PlayableItem (canción o radio en vivo) de "Tus Me Gusta".
 */
class ToggleFavoriteUseCase @Inject constructor(
    private val repository: MusicRepository
) {
    suspend operator fun invoke(item: PlayableItem): Boolean {
        return repository.toggleFavorite(item)
    }
}
