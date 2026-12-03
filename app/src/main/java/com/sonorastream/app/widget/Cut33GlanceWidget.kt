package com.sonorastream.app.widget

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.sonorastream.app.MainActivity
import com.sonorastream.app.R
import com.sonorastream.app.data.local.dao.AtrilDao
import com.sonorastream.app.data.local.dao.FavoriteDao
import com.sonorastream.app.data.mapper.toDomain
import com.sonorastream.app.data.preferences.AudioPreferencesRepository
import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.domain.model.ThemePolarity
import com.sonorastream.app.media.MusicPlaybackService
import com.sonorastream.app.media.toMediaItem
import com.sonorastream.app.presentation.components.brand.Cut33Icons
import com.sonorastream.app.presentation.i18n.cut33ActiveLocale
import com.sonorastream.app.presentation.i18n.cut33LocalizedContext
import com.sonorastream.app.presentation.navigation.Screen
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

@EntryPoint
@InstallIn(SingletonComponent::class)
interface Cut33WidgetEntryPoint {
    fun audioPreferencesRepository(): AudioPreferencesRepository
    fun widgetSnapshotStore(): Cut33WidgetSnapshotStore
    fun atrilDao(): AtrilDao
    fun favoriteDao(): FavoriteDao
}

private data class WidgetPalette(
    val bgCanvas: Color,
    val bgSurface: Color,
    val inkPrimary: Color,
    val inkPrimaryArgb: Int,
    val inkSecondary: Color,
    val accentVermilion: Color,
    val inkOnVermilion: Color
)

private val RoomWidgetPalette = WidgetPalette(
    bgCanvas = Color(0xFF120F0C),
    bgSurface = Color(0xFF1C1814),
    inkPrimary = Color(0xFFEDE9E1),
    inkPrimaryArgb = android.graphics.Color.rgb(0xED, 0xE9, 0xE1),
    inkSecondary = Color(0xFFA8A095),
    accentVermilion = Color(0xFFF26537),
    inkOnVermilion = Color(0xFF120F0C)
)

private val PaperWidgetPalette = WidgetPalette(
    bgCanvas = Color(0xFFF6F2EA),
    bgSurface = Color(0xFFECE5D8),
    inkPrimary = Color(0xFF1A1612),
    inkPrimaryArgb = android.graphics.Color.rgb(0x1A, 0x16, 0x12),
    inkSecondary = Color(0xFF5D564E),
    accentVermilion = Color(0xFFF26537),
    inkOnVermilion = Color(0xFF120F0C)
)

private val KEY_ATRIL_ITEM_ID = ActionParameters.Key<String>("cut33_widget_atril_item_id")

/**
 * Widget 4x2 de CUT 33 en Jetpack Glance 1.2.0:
 * - Polaridad Sala Nocturna (#120F0C) o Papel Algodón (#F6F2EA) sincronizada con DataStore.
 * - Portada 1:1 estrictamente cuadrada (0 dp) pre-escalada a 96x96 RGB_565 antes de provideContent.
 * - Botón principal en bermellón (#F26537) con tinta oscura (#120F0C).
 * - Estado inactivo muestra Atril de Cuatro / favoritos de Room para lanzamiento directo.
 */
class Cut33GlanceWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            Cut33WidgetEntryPoint::class.java
        )
        val prefs = entryPoint.audioPreferencesRepository().preferences.first()
        val systemNight = (context.resources.configuration.uiMode and
            Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val isDark = when (prefs.themePolarity) {
            ThemePolarity.ROOM -> true
            ThemePolarity.PAPER -> false
            ThemePolarity.SYSTEM -> systemNight
        }
        val palette = if (isDark) RoomWidgetPalette else PaperWidgetPalette

        val snapshot = entryPoint.widgetSnapshotStore().readSnapshot()
        val hasActiveItem = !snapshot.itemId.isNullOrBlank() && snapshot.title.isNotBlank()

        val activeArtwork = if (hasActiveItem && snapshot.artworkUrl.isNotBlank()) {
            loadSquareThumbnailBitmap(context, snapshot.artworkUrl, sizePx = 96)
        } else {
            null
        }

        val idleItems: List<Pair<PlayableItem, Bitmap?>> = if (!hasActiveItem) {
            val atril = entryPoint.atrilDao().getPinnedItemsOnce().map { it.toDomain().item }
            val fallback = if (atril.isNotEmpty()) {
                atril
            } else {
                entryPoint.favoriteDao().observeAllFavorites().first().take(4).map { it.toDomain() }
            }
            fallback.take(4).map { item ->
                val bmp = if (item.artworkUrl.isNotBlank()) {
                    loadSquareThumbnailBitmap(context, item.artworkUrl, sizePx = 64)
                } else {
                    null
                }
                item to bmp
            }
        } else {
            emptyList()
        }

        val localizedContext = context.cut33LocalizedContext()

        provideContent {
            if (hasActiveItem) {
                ActiveNowPlayingWidgetContent(
                    context = localizedContext,
                    snapshot = snapshot,
                    artworkBitmap = activeArtwork,
                    palette = palette
                )
            } else {
                IdleAtrilWidgetContent(
                    context = localizedContext,
                    items = idleItems,
                    palette = palette
                )
            }
        }
    }

    private suspend fun loadSquareThumbnailBitmap(
        context: Context,
        url: String,
        sizePx: Int
    ): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val loader = SingletonImageLoader.get(context)
            val request = ImageRequest.Builder(context)
                .data(url)
                .size(sizePx, sizePx)
                .allowHardware(false)
                .build()
            val raw = loader.execute(request).image?.toBitmap() ?: return@withContext null
            val scaled = if (raw.width != sizePx || raw.height != sizePx) {
                Bitmap.createScaledBitmap(raw, sizePx, sizePx, true)
            } else {
                raw
            }
            scaled.copy(Bitmap.Config.RGB_565, false)
        }.getOrNull()
    }
}

@Composable
private fun ActiveNowPlayingWidgetContent(
    context: Context,
    snapshot: Cut33WidgetSnapshot,
    artworkBitmap: Bitmap?,
    palette: WidgetPalette
) {
    val openStageIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra(MainActivity.EXTRA_OPEN_FULL_PLAYER, true)
    }

    Row(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(palette.bgCanvas)
            .padding(12.dp)
            .clickable(actionStartActivity(openStageIntent)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Portada 1:1 estrictamente sin bordes redondeados (Ley I)
        Box(
            modifier = GlanceModifier
                .size(84.dp)
                .background(palette.bgSurface),
            contentAlignment = Alignment.Center
        ) {
            if (artworkBitmap != null) {
                Image(
                    provider = ImageProvider(artworkBitmap),
                    contentDescription = snapshot.title,
                    contentScale = ContentScale.Crop,
                    modifier = GlanceModifier.fillMaxSize()
                )
            } else {
                val logoBmp = renderTintedVectorBitmap(
                    context = context,
                    resId = R.drawable.ic_stat_cut33,
                    tint = palette.inkPrimaryArgb,
                    sizePx = 72
                )
                Image(
                    provider = logoBmp?.let(::ImageProvider) ?: ImageProvider(R.drawable.ic_stat_cut33),
                    contentDescription = snapshot.title,
                    contentScale = ContentScale.Fit,
                    modifier = GlanceModifier.size(36.dp)
                )
            }
        }

        Spacer(modifier = GlanceModifier.width(12.dp))

        Column(
            modifier = GlanceModifier
                .defaultWeight()
                .fillMaxHeight(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val catalogCode = snapshot.catalogCode.ifBlank { context.getString(R.string.app_name) }
            val headerCode = if (snapshot.isLive) {
                context.getString(
                    R.string.dot_pair_format,
                    context.getString(R.string.badge_live),
                    catalogCode
                )
            } else {
                catalogCode
            }
            Text(
                text = headerCode,
                style = TextStyle(
                    color = ColorProvider(palette.inkSecondary),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium
                ),
                maxLines = 1
            )
            Spacer(modifier = GlanceModifier.height(2.dp))
            Text(
                text = snapshot.title,
                style = TextStyle(
                    color = ColorProvider(palette.inkPrimary),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
            Text(
                text = snapshot.subtitle,
                style = TextStyle(
                    color = ColorProvider(palette.inkSecondary),
                    fontSize = 12.sp
                ),
                maxLines = 1
            )
            Spacer(modifier = GlanceModifier.height(8.dp))

            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = GlanceModifier
                        .size(width = 40.dp, height = 34.dp)
                        .background(palette.bgSurface)
                        .clickable(actionRunCallback<WidgetSkipPreviousAction>()),
                    contentAlignment = Alignment.Center
                ) {
                    val prevBmp = renderTintedVectorBitmap(context, Cut33Icons.SkipPrevious, palette.inkPrimaryArgb, 40)
                    Image(
                        provider = prevBmp?.let(::ImageProvider) ?: ImageProvider(Cut33Icons.SkipPrevious),
                        contentDescription = context.getString(R.string.player_previous),
                        modifier = GlanceModifier.size(18.dp)
                    )
                }

                Spacer(modifier = GlanceModifier.width(8.dp))

                Box(
                    modifier = GlanceModifier
                        .size(width = 56.dp, height = 34.dp)
                        .background(palette.accentVermilion)
                        .clickable(actionRunCallback<WidgetTogglePlayPauseAction>()),
                    contentAlignment = Alignment.Center
                ) {
                    val iconRes = if (snapshot.isPlaying) Cut33Icons.Pause else Cut33Icons.Play
                    val descRes = if (snapshot.isPlaying) R.string.action_pause else R.string.action_play
                    val tinted = renderTintedVectorBitmap(
                        context = context,
                        resId = iconRes,
                        tint = android.graphics.Color.rgb(0x12, 0x0F, 0x0C),
                        sizePx = 40
                    )
                    Image(
                        provider = tinted?.let(::ImageProvider) ?: ImageProvider(iconRes),
                        contentDescription = context.getString(descRes),
                        modifier = GlanceModifier.size(18.dp)
                    )
                }

                Spacer(modifier = GlanceModifier.width(8.dp))

                Box(
                    modifier = GlanceModifier
                        .size(width = 40.dp, height = 34.dp)
                        .background(palette.bgSurface)
                        .clickable(actionRunCallback<WidgetSkipNextAction>()),
                    contentAlignment = Alignment.Center
                ) {
                    val nextBmp = renderTintedVectorBitmap(context, Cut33Icons.SkipNext, palette.inkPrimaryArgb, 40)
                    Image(
                        provider = nextBmp?.let(::ImageProvider) ?: ImageProvider(Cut33Icons.SkipNext),
                        contentDescription = context.getString(R.string.player_next),
                        modifier = GlanceModifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun IdleAtrilWidgetContent(
    context: Context,
    items: List<Pair<PlayableItem, Bitmap?>>,
    palette: WidgetPalette
) {
    val openRoomIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra(MainActivity.EXTRA_OPEN_TAB, Screen.Room.route)
    }

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(palette.bgCanvas)
            .padding(12.dp)
            .clickable(actionStartActivity(openRoomIntent))
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = context.getString(R.string.widget_idle_title)
                    .uppercase(context.cut33ActiveLocale()),
                style = TextStyle(
                    color = ColorProvider(palette.inkPrimary),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                ),
                modifier = GlanceModifier.defaultWeight(),
                maxLines = 1
            )
            Text(
                text = context.getString(R.string.app_name),
                style = TextStyle(
                    color = ColorProvider(palette.accentVermilion),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
        }

        Spacer(modifier = GlanceModifier.height(8.dp))

        if (items.isEmpty()) {
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(palette.bgSurface)
                    .padding(10.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = context.getString(R.string.widget_idle_empty),
                    style = TextStyle(
                        color = ColorProvider(palette.inkSecondary),
                        fontSize = 12.sp
                    ),
                    maxLines = 2
                )
            }
        } else {
            Row(
                modifier = GlanceModifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { index, (item, bmp) ->
                    if (index > 0) {
                        Spacer(modifier = GlanceModifier.width(8.dp))
                    }
                    Column(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .fillMaxHeight()
                            .background(palette.bgSurface)
                            .padding(6.dp)
                            .clickable(
                                actionRunCallback<WidgetPlayAtrilItemAction>(
                                    actionParametersOf(KEY_ATRIL_ITEM_ID to item.id)
                                )
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = GlanceModifier
                                .size(42.dp)
                                .background(palette.bgCanvas),
                            contentAlignment = Alignment.Center
                        ) {
                            if (bmp != null) {
                                Image(
                                    provider = ImageProvider(bmp),
                                    contentDescription = item.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = GlanceModifier.fillMaxSize()
                                )
                            } else {
                                val logoBmp = renderTintedVectorBitmap(
                                    context = context,
                                    resId = R.drawable.ic_stat_cut33,
                                    tint = palette.inkPrimaryArgb,
                                    sizePx = 40
                                )
                                Image(
                                    provider = logoBmp?.let(::ImageProvider) ?: ImageProvider(R.drawable.ic_stat_cut33),
                                    contentDescription = item.title,
                                    modifier = GlanceModifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(modifier = GlanceModifier.height(4.dp))
                        Text(
                            text = item.title,
                            style = TextStyle(
                                color = ColorProvider(palette.inkPrimary),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

private fun renderTintedVectorBitmap(
    context: Context,
    resId: Int,
    tint: Int,
    sizePx: Int
): Bitmap? {
    return runCatching {
        val drawable = ContextCompat.getDrawable(context, resId)?.mutate() ?: return null
        drawable.setTint(tint)
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        drawable.setBounds(0, 0, sizePx, sizePx)
        drawable.draw(canvas)
        bitmap
    }.getOrNull()
}

private suspend fun withWidgetMediaController(
    context: Context,
    block: suspend (MediaController) -> Unit
) {
    val token = SessionToken(context, ComponentName(context, MusicPlaybackService::class.java))
    val future = MediaController.Builder(context, token).buildAsync()
    val controller = withTimeoutOrNull(4_000L) {
        runCatching { future.await() }.getOrNull()
    }
    if (controller != null) {
        try {
            block(controller)
        } finally {
            MediaController.releaseFuture(future)
        }
    } else {
        MediaController.releaseFuture(future)
    }
}

class WidgetTogglePlayPauseAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        withContext(Dispatchers.Main.immediate) {
            withWidgetMediaController(context) { controller ->
                if (controller.isPlaying) {
                    controller.pause()
                } else {
                    controller.play()
                }
            }
        }
        Cut33GlanceWidget().updateAll(context)
    }
}

class WidgetSkipNextAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        withContext(Dispatchers.Main.immediate) {
            withWidgetMediaController(context) { controller ->
                if (controller.hasNextMediaItem()) {
                    controller.seekToNextMediaItem()
                    controller.play()
                }
            }
        }
        Cut33GlanceWidget().updateAll(context)
    }
}

class WidgetSkipPreviousAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        withContext(Dispatchers.Main.immediate) {
            withWidgetMediaController(context) { controller ->
                if (controller.hasPreviousMediaItem()) {
                    controller.seekToPreviousMediaItem()
                    controller.play()
                } else {
                    controller.seekTo(0L)
                }
            }
        }
        Cut33GlanceWidget().updateAll(context)
    }
}

class WidgetPlayAtrilItemAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val targetId = parameters[KEY_ATRIL_ITEM_ID] ?: return
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            Cut33WidgetEntryPoint::class.java
        )
        val pool = withContext(Dispatchers.IO) {
            val atril = entryPoint.atrilDao().getPinnedItemsOnce().map { it.toDomain().item }
            if (atril.isNotEmpty()) atril
            else entryPoint.favoriteDao().observeAllFavorites().first().take(4).map { it.toDomain() }
        }
        val startIndex = pool.indexOfFirst { it.id == targetId }.takeIf { it >= 0 } ?: 0
        if (pool.isEmpty()) return

        withContext(Dispatchers.Main.immediate) {
            withWidgetMediaController(context) { controller ->
                controller.setMediaItems(pool.map { it.toMediaItem() }, startIndex, 0L)
                controller.prepare()
                controller.play()
            }
        }
        Cut33GlanceWidget().updateAll(context)
    }
}
