package com.sonorastream.app.media

import com.sonorastream.app.domain.model.PlayableItem
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Registro thread-safe compartido en el mismo proceso entre PlaybackController y MusicPlaybackService.
 * Garantiza que ningún PlayableItem (Audius VOD o RadioBrowser Live) pierda su streamUrl,
 * customCacheKey o LiveConfiguration al cruzar MediaController -> Binder IPC -> onSetMediaItems.
 */
@Singleton
class ActiveMediaRegistry @Inject constructor() {

    private val registry = ConcurrentHashMap<String, PlayableItem>()

    fun register(item: PlayableItem, mediaId: String? = null) {
        if (item.id.isNotBlank()) {
            registry[item.id] = item
        }
        val extraId = mediaId?.takeIf { it.isNotBlank() && it != item.id }
        if (extraId != null) {
            registry[extraId] = item
        }
    }

    fun registerAll(items: List<PlayableItem>) {
        items.forEach { item ->
            register(item)
        }
    }

    fun get(mediaId: String?): PlayableItem? {
        val key = mediaId?.takeIf { it.isNotBlank() } ?: return null
        return registry[key]
    }

    fun size(): Int = registry.size

    fun clear() {
        registry.clear()
    }
}
