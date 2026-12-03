package com.sonorastream.app.widget

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.sonorastream.app.di.IoDispatcher
import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.domain.model.StreamType
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

private val Context.widgetSnapshotDataStore by preferencesDataStore(name = "cut33_widget_snapshot")

data class Cut33WidgetSnapshot(
    val itemId: String? = null,
    val title: String = "",
    val subtitle: String = "",
    val artworkUrl: String = "",
    val streamUrl: String = "",
    val isLive: Boolean = false,
    val isPlaying: Boolean = false,
    val catalogCode: String = "",
    val updatedAtEpochMs: Long = 0L
)

/**
 * Persiste el estado ligero de reproducción para el widget Jetpack Glance 4x2
 * sin depender de IPC complejo cuando el proceso se despierta desde el launcher.
 */
@Singleton
class Cut33WidgetSnapshotStore @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)

    @Volatile
    private var lastWrittenKey: String? = null

    fun publishPlaybackState(item: PlayableItem?, isPlaying: Boolean) {
        val nextKey = "${item?.id.orEmpty()}|${item?.title.orEmpty()}|$isPlaying"
        if (nextKey == lastWrittenKey) return
        lastWrittenKey = nextKey

        scope.launch {
            context.widgetSnapshotDataStore.edit { prefs ->
                if (item == null) {
                    prefs.remove(KEY_ITEM_ID)
                    prefs.remove(KEY_TITLE)
                    prefs.remove(KEY_SUBTITLE)
                    prefs.remove(KEY_ARTWORK_URL)
                    prefs.remove(KEY_STREAM_URL)
                    prefs[KEY_IS_LIVE] = false
                    prefs[KEY_IS_PLAYING] = false
                    prefs.remove(KEY_CATALOG_CODE)
                } else {
                    prefs[KEY_ITEM_ID] = item.id
                    prefs[KEY_TITLE] = item.title
                    prefs[KEY_SUBTITLE] = item.subtitle
                    prefs[KEY_ARTWORK_URL] = item.artworkUrl
                    prefs[KEY_STREAM_URL] = item.streamUrl
                    prefs[KEY_IS_LIVE] = item.type == StreamType.LIVE_RADIO
                    prefs[KEY_IS_PLAYING] = isPlaying
                    prefs[KEY_CATALOG_CODE] = item.catalogCode
                }
                prefs[KEY_UPDATED_AT] = System.currentTimeMillis()
            }
            Cut33WidgetRefreshBridge.requestRefresh(context)
        }
    }

    suspend fun readSnapshot(): Cut33WidgetSnapshot {
        val prefs = context.widgetSnapshotDataStore.data.first()
        return Cut33WidgetSnapshot(
            itemId = prefs[KEY_ITEM_ID],
            title = prefs[KEY_TITLE].orEmpty(),
            subtitle = prefs[KEY_SUBTITLE].orEmpty(),
            artworkUrl = prefs[KEY_ARTWORK_URL].orEmpty(),
            streamUrl = prefs[KEY_STREAM_URL].orEmpty(),
            isLive = prefs[KEY_IS_LIVE] ?: false,
            isPlaying = prefs[KEY_IS_PLAYING] ?: false,
            catalogCode = prefs[KEY_CATALOG_CODE].orEmpty(),
            updatedAtEpochMs = prefs[KEY_UPDATED_AT] ?: 0L
        )
    }

    companion object {
        private val KEY_ITEM_ID = stringPreferencesKey("widget_item_id")
        private val KEY_TITLE = stringPreferencesKey("widget_title")
        private val KEY_SUBTITLE = stringPreferencesKey("widget_subtitle")
        private val KEY_ARTWORK_URL = stringPreferencesKey("widget_artwork_url")
        private val KEY_STREAM_URL = stringPreferencesKey("widget_stream_url")
        private val KEY_IS_LIVE = booleanPreferencesKey("widget_is_live")
        private val KEY_IS_PLAYING = booleanPreferencesKey("widget_is_playing")
        private val KEY_CATALOG_CODE = stringPreferencesKey("widget_catalog_code")
        private val KEY_UPDATED_AT = longPreferencesKey("widget_updated_at")
    }
}

/**
 * Puente desacoplado que solicita actualización al widget Glance activo cuando existe.
 */
object Cut33WidgetRefreshBridge {
    @Volatile
    var refreshCallback: (suspend (Context) -> Unit)? = null

    suspend fun requestRefresh(context: Context) {
        val callback = refreshCallback ?: return
        runCatching { callback(context) }
    }
}
