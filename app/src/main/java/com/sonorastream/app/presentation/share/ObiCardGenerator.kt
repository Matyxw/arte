package com.sonorastream.app.presentation.share

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.PathParser
import androidx.core.graphics.toColorInt
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.sonorastream.app.R
import com.sonorastream.app.domain.model.ArtistDetail
import com.sonorastream.app.domain.model.DiaryEntry
import com.sonorastream.app.domain.model.ListenFormat
import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.domain.model.StreamType
import com.sonorastream.app.domain.model.WeeklyRecapItem
import com.sonorastream.app.domain.model.WeeklyRecapSummary
import com.sonorastream.app.presentation.components.brand.Cut33MonogramVectorData
import com.sonorastream.app.presentation.i18n.Cut33LocaleHelper
import com.sonorastream.app.presentation.i18n.cut33ActiveLocale
import com.sonorastream.app.presentation.i18n.cut33LocalizedContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

enum class ObiCardAspect(val widthPx: Int, val heightPx: Int) {
    STORIES_9_16(1080, 1920),
    FEED_4_5(1080, 1350)
}

enum class ObiCardTheme {
    ROOM,
    PAPER
}

enum class ObiCardTemplate {
    OBI_LISTENING_CARD,
    FIRST_PRESSING_CREDITS_CARD,
    WEEKLY_RECAP_TOP_6
}

data class ObiCardPayload(
    val template: ObiCardTemplate,
    val title: String,
    val subtitle: String,
    val catalogCode: String,
    val sourceLabel: String,
    val artworkUrl: String = "",
    val yearLabel: String? = null,
    val codecLabel: String? = null,
    val quote: String? = null,
    val isFirstPressing: Boolean = false,
    val firstPressingNumber: Int? = null,
    val creditsLines: List<Pair<String, String>> = emptyList(),
    val recapItems: List<WeeklyRecapItem> = emptyList(),
    val recapTotalListens: Int = 0,
    val recapDateRange: String = "",
    val sourceItem: PlayableItem? = null
) {
    companion object {
        fun fromPlayableItem(
            item: PlayableItem,
            context: Context,
            customQuote: String? = null
        ): ObiCardPayload {
            val locCtx = context.cut33LocalizedContext()
            val meta = item.metadata
            val year = meta.releaseDate?.takeIf { it.length >= 4 }?.take(4)
            val codec = listOfNotNull(
                meta.codec?.uppercase(Locale.ROOT),
                meta.bitrateKbps?.takeIf { it > 0 }?.let {
                    locCtx.getString(R.string.signal_bitrate_kbps, it)
                }
            ).joinToString(" ").takeIf { it.isNotBlank() }

            return ObiCardPayload(
                template = ObiCardTemplate.OBI_LISTENING_CARD,
                title = item.title,
                subtitle = item.subtitle,
                catalogCode = item.catalogCode,
                sourceLabel = item.legalSourceName,
                artworkUrl = item.artworkUrl,
                yearLabel = year,
                codecLabel = codec,
                quote = customQuote ?: meta.description?.take(140),
                sourceItem = item
            )
        }

        fun fromDiaryEntry(entry: DiaryEntry, context: Context): ObiCardPayload {
            val locCtx = context.cut33LocalizedContext()
            val formatBadge = when (entry.format) {
                ListenFormat.DIGITAL -> null
                ListenFormat.VINYL -> locCtx.getString(R.string.diary_format_vinyl)
                ListenFormat.CD -> locCtx.getString(R.string.diary_format_cd)
                ListenFormat.LIVE_CONCERT -> locCtx.getString(R.string.diary_format_live)
            }
            val year = entry.releaseDate?.takeIf { it.length >= 4 }?.take(4)
            val codec = listOfNotNull(
                formatBadge,
                entry.codec?.uppercase(Locale.ROOT),
                entry.bitrateKbps?.takeIf { it > 0 }?.let {
                    locCtx.getString(R.string.signal_bitrate_kbps, it)
                }
            ).joinToString(" · ").takeIf { it.isNotBlank() }

            return ObiCardPayload(
                template = ObiCardTemplate.OBI_LISTENING_CARD,
                title = entry.title,
                subtitle = entry.subtitle,
                catalogCode = entry.catalogCode,
                sourceLabel = if (entry.streamType == StreamType.LIVE_RADIO) "Radio Browser Live" else "Audius Open Audio",
                artworkUrl = entry.artworkUrl,
                yearLabel = year,
                codecLabel = codec,
                quote = entry.note,
                isFirstPressing = entry.isFirstPressing,
                firstPressingNumber = entry.firstPressingNumber,
                sourceItem = entry.toPlayableItemOrNull()
            )
        }

        fun firstPressingCreditsFromItem(item: PlayableItem, context: Context): ObiCardPayload {
            val locCtx = context.cut33LocalizedContext()
            val meta = item.metadata
            val credits = buildList {
                add(locCtx.getString(R.string.detail_artist_label) to item.subtitle)
                meta.artistHandle?.takeIf { it.isNotBlank() }?.let {
                    add(locCtx.getString(R.string.detail_handle_label) to "@${it.removePrefix("@")}")
                }
                val genreMood = listOfNotNull(meta.genre, meta.mood).filter { it.isNotBlank() }.joinToString(" · ")
                if (genreMood.isNotBlank()) {
                    add(locCtx.getString(R.string.detail_genre_mood) to genreMood)
                }
                meta.releaseDate?.takeIf { it.isNotBlank() }?.let {
                    add(locCtx.getString(R.string.detail_release_date) to it.take(10))
                }
                val streamInfo = listOfNotNull(
                    meta.codec?.uppercase(Locale.ROOT),
                    meta.bitrateKbps?.takeIf { it > 0 }?.let {
                        locCtx.getString(R.string.signal_bitrate_kbps, it)
                    }
                ).joinToString(" · ")
                if (streamInfo.isNotBlank()) {
                    add(locCtx.getString(R.string.detail_stream_codec) to streamInfo)
                }
                if (meta.tags.isNotEmpty()) {
                    add(locCtx.getString(R.string.detail_tags_label) to meta.tags.take(4).joinToString(" ") { "#$it" })
                }
            }
            return ObiCardPayload(
                template = ObiCardTemplate.FIRST_PRESSING_CREDITS_CARD,
                title = item.title,
                subtitle = item.subtitle,
                catalogCode = item.catalogCode,
                sourceLabel = item.legalSourceName,
                artworkUrl = item.artworkUrl,
                yearLabel = meta.releaseDate?.takeIf { it.length >= 4 }?.take(4),
                codecLabel = meta.codec?.uppercase(Locale.ROOT),
                quote = meta.description?.take(140) ?: locCtx.getString(R.string.first_pressing_subtitle),
                isFirstPressing = true,
                creditsLines = credits,
                sourceItem = item
            )
        }

        fun firstPressingCreditsFromArtist(detail: ArtistDetail, context: Context): ObiCardPayload {
            val locCtx = context.cut33LocalizedContext()
            val profile = detail.profile
            val leadTrack = detail.tracks.firstOrNull()
            val credits = buildList {
                add(locCtx.getString(R.string.detail_artist_label) to profile.name)
                if (profile.handle.isNotBlank()) {
                    add(locCtx.getString(R.string.detail_handle_label) to "@${profile.handle.removePrefix("@")}")
                }
                profile.location?.takeIf { it.isNotBlank() }?.let {
                    add(locCtx.getString(R.string.detail_country_label) to it)
                }
                if (detail.collections.isNotEmpty()) {
                    add(locCtx.getString(R.string.artist_collections_section) to detail.collections.take(2).joinToString(" · ") { it.title })
                }
                leadTrack?.let { track ->
                    add(locCtx.getString(R.string.label_cut) to track.title)
                    track.metadata.genre?.takeIf { it.isNotBlank() }?.let { g ->
                        add(locCtx.getString(R.string.detail_genre_mood) to g)
                    }
                }
            }
            return ObiCardPayload(
                template = ObiCardTemplate.FIRST_PRESSING_CREDITS_CARD,
                title = leadTrack?.title ?: profile.name,
                subtitle = profile.name,
                catalogCode = leadTrack?.catalogCode ?: "FP33·001",
                sourceLabel = "Audius Open Audio",
                artworkUrl = leadTrack?.artworkUrl?.takeIf { it.isNotBlank() } ?: profile.avatarUrl,
                yearLabel = leadTrack?.metadata?.releaseDate?.takeIf { it.length >= 4 }?.take(4),
                codecLabel = leadTrack?.metadata?.codec?.uppercase(Locale.ROOT),
                quote = profile.bio?.take(140) ?: locCtx.getString(R.string.first_pressing_subtitle),
                isFirstPressing = true,
                creditsLines = credits,
                sourceItem = leadTrack
            )
        }

        fun fromWeeklyRecap(summary: WeeklyRecapSummary, context: Context): ObiCardPayload {
            val locCtx = context.cut33LocalizedContext()
            val activeLocale = locCtx.cut33ActiveLocale()
            val range = Cut33LocaleHelper.formatShortDateRange(
                startEpochMs = summary.windowStartEpochMs,
                endEpochMs = summary.windowEndEpochMs,
                locale = activeLocale
            )
            return ObiCardPayload(
                template = ObiCardTemplate.WEEKLY_RECAP_TOP_6,
                title = locCtx.getString(R.string.weekly_recap_title),
                subtitle = locCtx.getString(R.string.weekly_recap_subtitle),
                catalogCode = "WR33·7D",
                sourceLabel = locCtx.getString(R.string.obi_recap_source_label),
                yearLabel = Cut33LocaleHelper.formatYear(summary.windowEndEpochMs, activeLocale),
                codecLabel = locCtx.resources.getQuantityString(
                    R.plurals.obi_recap_cuts_count,
                    summary.totalVerifiedListens,
                    summary.totalVerifiedListens
                ).uppercase(activeLocale),
                recapItems = summary.items.take(6),
                recapTotalListens = summary.totalVerifiedListens,
                recapDateRange = range
            )
        }
    }
}

/**
 * Generador vectorial/raster de láminas Obi v7.0, Créditos Primera Tirada 9:16
 * y Resumen Semanal Top 6.
 *
 * Invariantes visuales (Ley I, III, IV):
 * - Cero #000000 o #FFFFFF.
 * - Portadas 1:1 estrictamente cuadradas (0 dp radio) con guarda 0.5 dp (~1.5 px).
 * - Faja Obi vertical izquierda con únicamente metadato periférico breve.
 * - 100% del contenido principal en horizontal 0° dentro de la zona segura central del 60% en 9:16.
 */
object ObiCardGenerator {

    private data class Palette(
        val bgCanvas: Int,
        val bgSurface1: Int,
        val bgSurface2: Int,
        val borderSubtle: Int,
        val guardBorder: Int,
        val inkPrimary: Int,
        val inkSecondary: Int,
        val inkMuted: Int,
        val accentVermilion: Int,
        val accentBrass: Int,
        val semanticHuman: Int
    )

    private fun paletteFor(theme: ObiCardTheme): Palette = when (theme) {
        ObiCardTheme.ROOM -> Palette(
            bgCanvas = "#120F0C".toColorInt(),
            bgSurface1 = "#1C1814".toColorInt(),
            bgSurface2 = "#26221E".toColorInt(),
            borderSubtle = "#38332F".toColorInt(),
            guardBorder = "#14EDE9E1".toColorInt(),
            inkPrimary = "#EDE9E1".toColorInt(),
            inkSecondary = "#BEB8B0".toColorInt(),
            inkMuted = "#9B968F".toColorInt(),
            accentVermilion = "#F26537".toColorInt(),
            accentBrass = "#E5B061".toColorInt(),
            semanticHuman = "#7FC68A".toColorInt()
        )
        ObiCardTheme.PAPER -> Palette(
            bgCanvas = "#F6F2EA".toColorInt(),
            bgSurface1 = "#EEE9E0".toColorInt(),
            bgSurface2 = "#E2DCD3".toColorInt(),
            borderSubtle = "#D1CBC2".toColorInt(),
            guardBorder = "#1A181410".toColorInt(),
            inkPrimary = "#181410".toColorInt(),
            inkSecondary = "#4F4944".toColorInt(),
            inkMuted = "#69645D".toColorInt(),
            accentVermilion = "#BB310E".toColorInt(),
            accentBrass = "#885A10".toColorInt(),
            semanticHuman = "#296C3C".toColorInt()
        )
    }

    suspend fun renderBitmap(
        context: Context,
        payload: ObiCardPayload,
        aspect: ObiCardAspect,
        theme: ObiCardTheme
    ): Bitmap = withContext(Dispatchers.Default) {
        val locCtx = context.cut33LocalizedContext()
        val activeLocale = locCtx.cut33ActiveLocale()
        val resolvedAspect = if (payload.template == ObiCardTemplate.OBI_LISTENING_CARD) {
            aspect
        } else {
            ObiCardAspect.STORIES_9_16
        }
        val width = resolvedAspect.widthPx
        val height = resolvedAspect.heightPx
        val palette = paletteFor(theme)

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(palette.bgCanvas)

        // Zona segura: en Stories 9:16 es estrictamente el 60% central (y in 384..1536, margen >= 384 px arriba/abajo)
        val safeTop = if (resolvedAspect == ObiCardAspect.STORIES_9_16) 384f else 108f
        val safeBottom = if (resolvedAspect == ObiCardAspect.STORIES_9_16) 1536f else height - 108f

        val instrumentRegular = ResourcesCompat.getFont(locCtx, R.font.instrument_sans) ?: Typeface.SANS_SERIF
        val instrumentSemiBold = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            Typeface.create(instrumentRegular, 600, false)
        } else {
            Typeface.create(instrumentRegular, Typeface.BOLD)
        }
        val newsreaderItalic = ResourcesCompat.getFont(locCtx, R.font.newsreader_italic) ?: Typeface.SERIF
        val monoTypeface = ResourcesCompat.getFont(locCtx, R.font.ibm_plex_mono_medium) ?: Typeface.MONOSPACE

        // Faja Obi vertical izquierda (periferia estricta: solo metadata técnica abreviada)
        val obiLeft = 48f
        val obiStripWidth = 72f
        val obiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.bgSurface1 }
        canvas.drawRect(obiLeft, safeTop, obiLeft + obiStripWidth, safeBottom, obiPaint)
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.accentVermilion }
        canvas.drawRect(obiLeft, safeTop, obiLeft + 6f, safeBottom, barPaint)

        val peripheralText = listOfNotNull(
            payload.catalogCode.takeIf { it.isNotBlank() },
            payload.yearLabel,
            payload.codecLabel
        ).joinToString(" · ").uppercase(Locale.ROOT)
        drawVerticalObiStripText(
            canvas = canvas,
            text = peripheralText,
            centerX = obiLeft + 41f,
            bottomY = safeBottom - 36f,
            topY = safeTop + 36f,
            typeface = monoTypeface,
            color = palette.inkMuted
        )

        val contentLeft = obiLeft + obiStripWidth + 40f
        val contentRight = width - 56f
        val contentWidth = contentRight - contentLeft

        when (payload.template) {
            ObiCardTemplate.OBI_LISTENING_CARD -> {
                val coverBitmap = loadSquareArtwork(locCtx, payload.artworkUrl, 820)
                renderListeningCardContent(
                    context = locCtx,
                    activeLocale = activeLocale,
                    canvas = canvas,
                    payload = payload,
                    coverBitmap = coverBitmap,
                    palette = palette,
                    left = contentLeft,
                    right = contentRight,
                    top = safeTop,
                    bottom = safeBottom,
                    width = contentWidth,
                    instrumentSemiBold = instrumentSemiBold,
                    instrumentRegular = instrumentRegular,
                    newsreaderItalic = newsreaderItalic,
                    monoTypeface = monoTypeface
                )
            }
            ObiCardTemplate.FIRST_PRESSING_CREDITS_CARD -> {
                val coverBitmap = loadSquareArtwork(locCtx, payload.artworkUrl, 520)
                renderFirstPressingCardContent(
                    context = locCtx,
                    activeLocale = activeLocale,
                    canvas = canvas,
                    payload = payload,
                    coverBitmap = coverBitmap,
                    palette = palette,
                    left = contentLeft,
                    right = contentRight,
                    top = safeTop,
                    bottom = safeBottom,
                    width = contentWidth,
                    instrumentSemiBold = instrumentSemiBold,
                    instrumentRegular = instrumentRegular,
                    newsreaderItalic = newsreaderItalic,
                    monoTypeface = monoTypeface
                )
            }
            ObiCardTemplate.WEEKLY_RECAP_TOP_6 -> {
                val covers = payload.recapItems.take(6).map { item ->
                    loadSquareArtwork(locCtx, item.artworkUrl, 360)
                }
                renderWeeklyRecapContent(
                    context = locCtx,
                    activeLocale = activeLocale,
                    canvas = canvas,
                    payload = payload,
                    coverBitmaps = covers,
                    palette = palette,
                    left = contentLeft,
                    right = contentRight,
                    top = safeTop,
                    bottom = safeBottom,
                    width = contentWidth,
                    instrumentSemiBold = instrumentSemiBold,
                    monoTypeface = monoTypeface
                )
            }
        }

        bitmap
    }

    suspend fun renderAndCreateShareUri(
        context: Context,
        payload: ObiCardPayload,
        aspect: ObiCardAspect,
        theme: ObiCardTheme
    ): Uri = withContext(Dispatchers.IO) {
        val bitmap = renderBitmap(context, payload, aspect, theme)
        val outDir = File(context.cacheDir, "shared_obi").apply { mkdirs() }

        // Mantenemos el caché acotado a las últimas 5 láminas
        outDir.listFiles()
            ?.sortedByDescending { it.lastModified() }
            ?.drop(5)
            ?.forEach { it.delete() }

        val outFile = File(outDir, "cut33_obi_${System.currentTimeMillis()}.png")
        FileOutputStream(outFile).use { stream ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
            stream.flush()
        }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
    }

    fun launchShareImageIntent(context: Context, imageUri: Uri) {
        val locCtx = context.cut33LocalizedContext()
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, imageUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, locCtx.getString(R.string.obi_share_chooser_title)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun launchShareWebLinkIntent(context: Context, item: PlayableItem) {
        val locCtx = context.cut33LocalizedContext()
        val webUrl = buildRealWebListeningUrl(item)
        val text = locCtx.getString(R.string.obi_web_bridge_summary, item.title, item.subtitle, webUrl)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "${item.title} · CUT 33")
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(intent, locCtx.getString(R.string.obi_share_chooser_title)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun buildRealWebListeningUrl(item: PlayableItem): String {
        return when (item.type) {
            StreamType.ON_DEMAND_TRACK -> "https://audius.co/tracks/${item.id}"
            StreamType.LIVE_RADIO -> item.streamUrl
        }
    }

    private fun renderListeningCardContent(
        context: Context,
        activeLocale: Locale,
        canvas: Canvas,
        payload: ObiCardPayload,
        coverBitmap: Bitmap?,
        palette: Palette,
        left: Float,
        right: Float,
        top: Float,
        bottom: Float,
        width: Float,
        instrumentSemiBold: Typeface,
        instrumentRegular: Typeface,
        newsreaderItalic: Typeface,
        monoTypeface: Typeface
    ) {
        var cursorY = top + 12f
        val coverSide = (width * 0.86f).coerceAtMost(660f)
        val coverRect = RectF(left, cursorY, left + coverSide, cursorY + coverSide)
        drawSquareCoverWithGuard(canvas, coverBitmap, coverRect, palette)
        cursorY += coverSide + 34f

        if (payload.isFirstPressing) {
            val stampLabel = if (payload.firstPressingNumber != null) {
                context.getString(R.string.first_pressing_numbered_stamp, payload.firstPressingNumber)
            } else {
                context.getString(R.string.label_first_pressing).uppercase(activeLocale)
            }
            cursorY = drawHorizontalPillBadge(
                canvas = canvas,
                text = stampLabel,
                x = left,
                y = cursorY,
                maxWidth = width,
                bgColor = palette.bgSurface1,
                borderColor = palette.semanticHuman,
                textColor = palette.semanticHuman,
                typeface = monoTypeface
            ) + 18f
        }

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.inkPrimary
            textSize = 48f
            typeface = instrumentSemiBold
            letterSpacing = -0.025f
        }
        cursorY += drawWrappedText(
            canvas = canvas,
            text = payload.title,
            paint = titlePaint,
            x = left,
            y = cursorY,
            maxWidth = width.toInt(),
            maxLines = 2
        ) + 10f

        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.inkSecondary
            textSize = 31f
            typeface = instrumentRegular
        }
        cursorY += drawWrappedText(
            canvas = canvas,
            text = payload.subtitle,
            paint = subtitlePaint,
            x = left,
            y = cursorY,
            maxWidth = width.toInt(),
            maxLines = 1
        ) + 24f

        val quote = payload.quote?.trim()?.take(140)?.takeIf { it.isNotEmpty() }
        if (quote != null) {
            val quotePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.inkPrimary
                textSize = 30f
                typeface = newsreaderItalic
            }
            val quoteMaxLines = if (bottom - cursorY > 190f) 3 else 2
            drawWrappedText(
                canvas = canvas,
                text = context.getString(R.string.editorial_quote_format, quote),
                paint = quotePaint,
                x = left,
                y = cursorY,
                maxWidth = width.toInt(),
                maxLines = quoteMaxLines
            )
        }

        drawCardFooter(
            canvas = canvas,
            sourceLabel = payload.sourceLabel,
            activeLocale = activeLocale,
            left = left,
            right = right,
            bottom = bottom,
            palette = palette,
            monoTypeface = monoTypeface
        )
    }

    private fun renderFirstPressingCardContent(
        context: Context,
        activeLocale: Locale,
        canvas: Canvas,
        payload: ObiCardPayload,
        coverBitmap: Bitmap?,
        palette: Palette,
        left: Float,
        right: Float,
        top: Float,
        bottom: Float,
        width: Float,
        instrumentSemiBold: Typeface,
        instrumentRegular: Typeface,
        newsreaderItalic: Typeface,
        monoTypeface: Typeface
    ) {
        var cursorY = top + 16f

        cursorY = drawHorizontalPillBadge(
            canvas = canvas,
            text = context.getString(R.string.label_first_pressing).uppercase(activeLocale),
            x = left,
            y = cursorY,
            maxWidth = width,
            bgColor = palette.bgSurface1,
            borderColor = palette.semanticHuman,
            textColor = palette.semanticHuman,
            typeface = monoTypeface
        ) + 26f

        // Cabecera compacta: portada 1:1 0dp + Título y artista en horizontal
        val thumbSide = 220f
        val thumbRect = RectF(left, cursorY, left + thumbSide, cursorY + thumbSide)
        drawSquareCoverWithGuard(canvas, coverBitmap, thumbRect, palette)

        val metaLeft = left + thumbSide + 28f
        val metaWidth = (right - metaLeft).toInt().coerceAtLeast(180)
        var textY = cursorY + 4f

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.inkPrimary
            textSize = 40f
            typeface = instrumentSemiBold
            letterSpacing = -0.02f
        }
        textY += drawWrappedText(canvas, payload.title, titlePaint, metaLeft, textY, metaWidth, 3) + 10f

        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.inkSecondary
            textSize = 27f
            typeface = instrumentRegular
        }
        drawWrappedText(canvas, payload.subtitle, subtitlePaint, metaLeft, textY, metaWidth, 2)

        cursorY += thumbSide + 34f

        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.borderSubtle
            strokeWidth = 2f
        }
        canvas.drawLine(left, cursorY, right, cursorY, dividerPaint)
        cursorY += 28f

        val sectionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.accentVermilion
            textSize = 22f
            typeface = monoTypeface
            letterSpacing = 0.08f
        }
        val sectionHeight = drawWrappedText(
            canvas = canvas,
            text = context.getString(R.string.detail_technical_sheet).uppercase(activeLocale),
            paint = sectionPaint,
            x = left,
            y = cursorY,
            maxWidth = width.toInt(),
            maxLines = 1
        )
        cursorY += sectionHeight + 18f

        val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.inkMuted
            textSize = 22f
            typeface = monoTypeface
        }
        val valPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.inkPrimary
            textSize = 26f
            typeface = instrumentRegular
        }
        val labelMaxWidth = (width * 0.36f).toInt().coerceAtLeast(120)
        val valueX = left + width * 0.39f
        val valueMaxWidth = (width * 0.61f).toInt().coerceAtLeast(140)

        payload.creditsLines.take(6).forEach { (label, value) ->
            if (cursorY < bottom - 190f) {
                val labelHeight = drawWrappedText(
                    canvas = canvas,
                    text = label.uppercase(activeLocale),
                    paint = labelPaint,
                    x = left,
                    y = cursorY + 2f,
                    maxWidth = labelMaxWidth,
                    maxLines = 2
                )
                val rowValHeight = drawWrappedText(
                    canvas = canvas,
                    text = value,
                    paint = valPaint,
                    x = valueX,
                    y = cursorY,
                    maxWidth = valueMaxWidth,
                    maxLines = 2
                )
                cursorY += maxOf(38f, labelHeight + 2f, rowValHeight) + 14f
                canvas.drawLine(left, cursorY, right, cursorY, dividerPaint)
                cursorY += 14f
            }
        }

        payload.quote?.trim()?.take(140)?.takeIf { it.isNotEmpty() && cursorY < bottom - 120f }?.let { note ->
            val quotePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.inkSecondary
                textSize = 27f
                typeface = newsreaderItalic
            }
            drawWrappedText(canvas, note, quotePaint, left, cursorY + 6f, width.toInt(), 2)
        }

        drawCardFooter(
            canvas = canvas,
            sourceLabel = payload.sourceLabel,
            activeLocale = activeLocale,
            left = left,
            right = right,
            bottom = bottom,
            palette = palette,
            monoTypeface = monoTypeface
        )
    }

    private fun renderWeeklyRecapContent(
        context: Context,
        activeLocale: Locale,
        canvas: Canvas,
        payload: ObiCardPayload,
        coverBitmaps: List<Bitmap?>,
        palette: Palette,
        left: Float,
        right: Float,
        top: Float,
        bottom: Float,
        width: Float,
        instrumentSemiBold: Typeface,
        monoTypeface: Typeface
    ) {
        var cursorY = top + 12f

        val kickerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.accentBrass
            textSize = 23f
            typeface = monoTypeface
            letterSpacing = 0.08f
        }
        val kickerHeight = drawWrappedText(
            canvas = canvas,
            text = payload.recapDateRange.uppercase(activeLocale),
            paint = kickerPaint,
            x = left,
            y = cursorY,
            maxWidth = width.toInt(),
            maxLines = 1
        )
        cursorY += kickerHeight + 12f

        val headingPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.inkPrimary
            textSize = 42f
            typeface = instrumentSemiBold
            letterSpacing = -0.02f
        }
        cursorY += drawWrappedText(
            canvas = canvas,
            text = context.getString(R.string.weekly_recap_title),
            paint = headingPaint,
            x = left,
            y = cursorY,
            maxWidth = width.toInt(),
            maxLines = 2
        ) + 24f

        // Grid editorial 2 columnas x 3 filas (o 3x2) dentro de la zona segura central
        val cols = 2
        val colGap = 24f
        val rowGap = 22f
        val cellWidth = (width - colGap) / cols
        val coverSize = (cellWidth * 0.86f).coerceAtMost(214f)

        payload.recapItems.take(6).forEachIndexed { idx, item ->
            val col = idx % cols
            val row = idx / cols
            val cellX = left + col * (cellWidth + colGap)
            val cellY = cursorY + row * (coverSize + 68f + rowGap)
            if (cellY + coverSize + 52f < bottom - 86f) {
                val rect = RectF(cellX, cellY, cellX + coverSize, cellY + coverSize)
                drawSquareCoverWithGuard(canvas, coverBitmaps.getOrNull(idx), rect, palette)

                val itemTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = palette.inkPrimary
                    textSize = 24f
                    typeface = instrumentSemiBold
                }
                drawWrappedText(
                    canvas = canvas,
                    text = item.title,
                    paint = itemTitlePaint,
                    x = cellX,
                    y = cellY + coverSize + 10f,
                    maxWidth = cellWidth.toInt(),
                    maxLines = 1
                )

                val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = palette.inkMuted
                    textSize = 20f
                    typeface = monoTypeface
                }
                drawWrappedText(
                    canvas = canvas,
                    text = context.getString(
                        R.string.weekly_recap_item_count_subtitle,
                        item.listenCount,
                        item.subtitle
                    ),
                    paint = subPaint,
                    x = cellX,
                    y = cellY + coverSize + 40f,
                    maxWidth = cellWidth.toInt(),
                    maxLines = 1
                )
            }
        }

        val cutsLabel = context.resources.getQuantityString(
            R.plurals.obi_recap_cuts_count,
            payload.recapTotalListens,
            payload.recapTotalListens
        )
        val footerSource = context.getString(R.string.dot_pair_format, payload.sourceLabel, cutsLabel)
        drawCardFooter(
            canvas = canvas,
            sourceLabel = footerSource,
            activeLocale = activeLocale,
            left = left,
            right = right,
            bottom = bottom,
            palette = palette,
            monoTypeface = monoTypeface
        )
    }

    private fun drawCardFooter(
        canvas: Canvas,
        sourceLabel: String,
        activeLocale: Locale,
        left: Float,
        right: Float,
        bottom: Float,
        palette: Palette,
        monoTypeface: Typeface
    ) {
        val dividerY = bottom - 76f
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.borderSubtle
            strokeWidth = 2f
        }
        canvas.drawLine(left, dividerY, right, dividerY, linePaint)

        // Monograma Master 33 en la esquina inferior derecha de la zona segura
        val monogramSize = 54f
        val maxFooterTextWidth = (right - left - monogramSize - 24f).coerceAtLeast(120f)
        val monoPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.inkMuted
            textSize = 21f
            typeface = monoTypeface
            letterSpacing = 0.06f
        }
        val ellipsizedFooter = TextUtils.ellipsize(
            sourceLabel.uppercase(activeLocale),
            monoPaint,
            maxFooterTextWidth,
            TextUtils.TruncateAt.END
        ).toString()
        canvas.drawText(ellipsizedFooter, left, bottom - 26f, monoPaint)

        drawMasterMonogram(
            canvas = canvas,
            left = right - monogramSize,
            top = bottom - monogramSize - 6f,
            sizePx = monogramSize,
            bodyColor = palette.inkPrimary,
            accentColor = palette.accentVermilion
        )
    }

    private fun drawMasterMonogram(
        canvas: Canvas,
        left: Float,
        top: Float,
        sizePx: Float,
        bodyColor: Int,
        accentColor: Int
    ) {
        val bodyPath = PathParser.createPathFromPathData(Cut33MonogramVectorData.MASTER_BODY_PATH_DATA)
        val piecePath = PathParser.createPathFromPathData(Cut33MonogramVectorData.MASTER_PIECE_PATH_DATA)
        val scale = sizePx / 24f
        val matrix = Matrix().apply {
            setScale(scale, scale)
            postTranslate(left, top)
        }
        bodyPath.transform(matrix)
        piecePath.transform(matrix)

        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = bodyColor
            style = Paint.Style.FILL
        }
        val piecePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            style = Paint.Style.FILL
        }
        canvas.drawPath(bodyPath, bodyPaint)
        canvas.drawPath(piecePath, piecePaint)
    }

    private fun drawSquareCoverWithGuard(
        canvas: Canvas,
        coverBitmap: Bitmap?,
        targetRect: RectF,
        palette: Palette
    ) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.bgSurface2 }
        canvas.drawRect(targetRect, bgPaint)

        if (coverBitmap != null && coverBitmap.width > 0 && coverBitmap.height > 0) {
            val side = minOf(coverBitmap.width, coverBitmap.height)
            val srcLeft = (coverBitmap.width - side) / 2
            val srcTop = (coverBitmap.height - side) / 2
            val srcRect = Rect(srcLeft, srcTop, srcLeft + side, srcTop + side)
            val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(coverBitmap, srcRect, targetRect, imgPaint)
        } else {
            // Placa arquitectónica minimalista si no hay carátula disponible offline
            val monogramSize = targetRect.width() * 0.28f
            drawMasterMonogram(
                canvas = canvas,
                left = targetRect.centerX() - monogramSize / 2f,
                top = targetRect.centerY() - monogramSize / 2f,
                sizePx = monogramSize,
                bodyColor = palette.inkMuted,
                accentColor = palette.accentVermilion
            )
        }

        // Guarda perimetral de contraste de 0.5 dp (~1.5 px)
        val guardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.guardBorder
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }
        canvas.drawRect(targetRect, guardPaint)
    }

    private fun drawHorizontalPillBadge(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        maxWidth: Float,
        bgColor: Int,
        borderColor: Int,
        textColor: Int,
        typeface: Typeface
    ): Float {
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = 21f
            this.typeface = typeface
            letterSpacing = 0.08f
        }
        val padH = 18f
        val availableTextWidth = (maxWidth - padH * 2f).coerceAtLeast(60f)
        val ellipsized = TextUtils.ellipsize(
            text,
            textPaint,
            availableTextWidth,
            TextUtils.TruncateAt.END
        ).toString()
        val textWidth = textPaint.measureText(ellipsized)
        val height = 40f
        val rect = RectF(x, y, x + textWidth + padH * 2f, y + height)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
        canvas.drawRoundRect(rect, 8f, 8f, bgPaint)

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }
        canvas.drawRoundRect(rect, 8f, 8f, strokePaint)
        canvas.drawText(ellipsized, x + padH, y + 27f, textPaint)
        return y + height
    }

    private fun drawVerticalObiStripText(
        canvas: Canvas,
        text: String,
        centerX: Float,
        bottomY: Float,
        topY: Float,
        typeface: Typeface,
        color: Int
    ) {
        if (text.isBlank()) return
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            textSize = 22f
            this.typeface = typeface
            letterSpacing = 0.10f
        }
        val maxSpan = (bottomY - topY).coerceAtLeast(100f)
        val ellipsized = TextUtils.ellipsize(text, paint, maxSpan, TextUtils.TruncateAt.END).toString()

        canvas.save()
        canvas.rotate(-90f, centerX, bottomY)
        canvas.drawText(ellipsized, centerX, bottomY + 7f, paint)
        canvas.restore()
    }

    private fun drawWrappedText(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        x: Float,
        y: Float,
        maxWidth: Int,
        maxLines: Int
    ): Float {
        if (text.isBlank() || maxWidth <= 0) return 0f
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, maxWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setTextDirection(TextDirectionHeuristics.FIRSTSTRONG_LTR)
            .setMaxLines(maxLines)
            .setEllipsize(TextUtils.TruncateAt.END)
            .setIncludePad(false)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        return layout.height.toFloat()
    }

    private suspend fun loadSquareArtwork(
        context: Context,
        url: String,
        sizePx: Int
    ): Bitmap? {
        if (url.isBlank()) return null
        val request = ImageRequest.Builder(context)
            .data(url)
            .size(sizePx, sizePx)
            .allowHardware(false)
            .build()
        val loader = SingletonImageLoader.get(context)
        val result = runCatching { loader.execute(request) }.getOrNull()
        return runCatching { result?.image?.toBitmap() }.getOrNull()
    }
}
