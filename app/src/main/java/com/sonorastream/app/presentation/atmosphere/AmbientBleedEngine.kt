package com.sonorastream.app.presentation.atmosphere

import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import coil3.SingletonImageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.sonorastream.app.di.DefaultDispatcher
import com.sonorastream.app.presentation.theme.ListeningRoomColors
import com.sonorastream.app.presentation.theme.SleeveColors
import com.sonorastream.app.presentation.theme.toAmbientBleedHalo
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.hypot

data class AmbientBleedColors(
    val darkHalo: Color,
    val lightHalo: Color
)

/**
 * Motor determinista de Luz Ambiental Viva (Ambient Bleed · CUT 33 v7.0 §3.4):
 * - Mantiene Hardware Bitmaps activados globalmente en UI; lanza únicamente una petición
 *   auxiliar diminuta de 64 x 64 px con allowHardware(false).
 * - Procesamiento ejecutado en Dispatchers.Default (< 12 ms) con caché LRU por itemId/URL.
 * - Guarda acromática (C < 0.025) + cotas Oklab para Listening Room y Sleeve.
 * - Genera y cachea una textura determinista de micro-grano monocromo (128 x 128 px).
 */
@Singleton
class AmbientBleedEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher
) {
    private val paletteCache = LruCache<String, AmbientBleedColors>(64)

    @Volatile
    private var cachedGrainBitmap: ImageBitmap? = null

    suspend fun extractPalette(
        itemId: String,
        artworkUrl: String
    ): AmbientBleedColors {
        val fallback = AmbientBleedColors(
            darkHalo = ListeningRoomColors.bgSurface1,
            lightHalo = Color(0xFFEDE8DE)
        )
        if (artworkUrl.isBlank()) return fallback

        val cacheKey = "$itemId|$artworkUrl"
        paletteCache.get(cacheKey)?.let { return it }

        return withContext(defaultDispatcher) {
            paletteCache.get(cacheKey)?.let { return@withContext it }

            val request = ImageRequest.Builder(context)
                .data(artworkUrl)
                .size(EXTRACTION_SIZE_PX, EXTRACTION_SIZE_PX)
                .allowHardware(false)
                .memoryCachePolicy(CachePolicy.DISABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .build()

            val imageLoader = SingletonImageLoader.get(context)
            val result = runCatching { imageLoader.execute(request) }.getOrNull()
            val bitmap = runCatching { result?.image?.toBitmap() }.getOrNull()

            if (bitmap == null) {
                return@withContext fallback
            }

            val dominantColor = extractDominantColorFromSmallBitmap(bitmap)
            val computed = AmbientBleedColors(
                darkHalo = dominantColor.toAmbientBleedHalo(isDark = true),
                lightHalo = dominantColor.toAmbientBleedHalo(isDark = false)
            )
            paletteCache.put(cacheKey, computed)
            computed
        }
    }

    suspend fun getMicroGrainTile(): ImageBitmap {
        cachedGrainBitmap?.let { return it }
        return withContext(defaultDispatcher) {
            cachedGrainBitmap?.let { return@withContext it }
            val size = GRAIN_TILE_PX
            val pixels = IntArray(size * size)
            var seed = 0x33C3301L
            for (i in pixels.indices) {
                seed = (seed * 6364136223846793005L + 1442695040888963407L)
                val luma = ((seed ushr 32) and 0xFFL).toInt()
                val alpha = 180
                pixels[i] = (alpha shl 24) or (luma shl 16) or (luma shl 8) or luma
            }
            val bitmap = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
            val imageBitmap = bitmap.asImageBitmap()
            cachedGrainBitmap = imageBitmap
            imageBitmap
        }
    }

    private fun extractDominantColorFromSmallBitmap(bitmap: Bitmap): Color {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= 0 || height <= 0) return ListeningRoomColors.bgSurface1

        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

        var weightedR = 0f
        var weightedG = 0f
        var weightedB = 0f
        var totalChromaWeight = 0f

        var avgR = 0f
        var avgG = 0f
        var avgB = 0f
        var count = 0

        // Muestreo en paso de 2 sobre 64x64 (~1024 píxeles) para mantener presupuesto < 12 ms
        val step = 2
        var y = 0
        while (y < height) {
            var x = 0
            while (x < width) {
                val argb = pixels[y * width + x]
                val alpha = (argb ushr 24) and 0xFF
                if (alpha >= 160) {
                    val r = ((argb ushr 16) and 0xFF) / 255f
                    val g = ((argb ushr 8) and 0xFF) / 255f
                    val b = (argb and 0xFF) / 255f

                    avgR += r
                    avgG += g
                    avgB += b
                    count++

                    val color = Color(r, g, b, 1f, ColorSpaces.Srgb)
                    val oklab = color.convert(ColorSpaces.Oklab)
                    val chroma = hypot(oklab.green, oklab.blue)
                    val lightness = oklab.red
                    if (chroma >= 0.025f && lightness in 0.12f..0.90f) {
                        val weight = chroma * (1f - kotlin.math.abs(lightness - 0.52f))
                        weightedR += r * weight
                        weightedG += g * weight
                        weightedB += b * weight
                        totalChromaWeight += weight
                    }
                }
                x += step
            }
            y += step
        }

        if (totalChromaWeight > 0.01f) {
            return Color(
                red = (weightedR / totalChromaWeight).coerceIn(0f, 1f),
                green = (weightedG / totalChromaWeight).coerceIn(0f, 1f),
                blue = (weightedB / totalChromaWeight).coerceIn(0f, 1f),
                alpha = 1f,
                colorSpace = ColorSpaces.Srgb
            )
        }

        if (count > 0) {
            return Color(
                red = (avgR / count).coerceIn(0f, 1f),
                green = (avgG / count).coerceIn(0f, 1f),
                blue = (avgB / count).coerceIn(0f, 1f),
                alpha = 1f,
                colorSpace = ColorSpaces.Srgb
            )
        }

        return SleeveColors.bgSurface1
    }

    companion object {
        private const val EXTRACTION_SIZE_PX = 64
        private const val GRAIN_TILE_PX = 128
    }
}
