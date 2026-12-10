package com.sonorastream.app.presentation.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sonorastream.app.R
import com.sonorastream.app.domain.model.FirstPressingHelper
import com.sonorastream.app.domain.model.OfflineDownloadItem
import com.sonorastream.app.domain.model.OfflineDownloadStatus
import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.domain.model.StreamType
import com.sonorastream.app.presentation.atmosphere.AmbientBleedAtmosphere
import com.sonorastream.app.presentation.atmosphere.AmbientBleedEngine
import com.sonorastream.app.presentation.components.Cut33Artwork
import com.sonorastream.app.presentation.components.Cut33IconButton
import com.sonorastream.app.presentation.components.Cut33PrimaryButton
import com.sonorastream.app.presentation.components.LiveBadge
import com.sonorastream.app.presentation.components.brand.Cut33Icons
import com.sonorastream.app.presentation.components.formatDurationMs
import com.sonorastream.app.presentation.haptics.Cut33HapticEvent
import com.sonorastream.app.presentation.haptics.rememberCut33Haptics
import com.sonorastream.app.presentation.i18n.cut33ActiveLocale
import com.sonorastream.app.presentation.theme.Cut33Theme
import java.util.Locale

/**
 * Vista de Detalle de Obra / Emisora (CUT 33 v7.0 §8.2 & §9):
 * - Fondo inmersivo AmbientBleedAtmosphere edge-to-edge.
 * - Portada 1:1 protagonista (0 dp + guarda 0.5 dp) enlazada con SharedTransitionLayout.
 * - Faja Obi horizontal pegada al borde inferior de la portada (sin scroll horizontal).
 * - Ficha Técnica y Créditos abierta con metadatos reales de Audius / RadioBrowser y fallback honesto.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ItemDetailScreen(
    item: PlayableItem,
    isActive: Boolean,
    isPlaying: Boolean,
    isFavorite: Boolean,
    ambientBleedEngine: AmbientBleedEngine,
    onBack: () -> Unit,
    onPlayNow: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onPlayNext: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onAddToQueue: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMoreActions: () -> Unit,
    contentBottomPadding: Dp,
    offlineDownload: OfflineDownloadItem? = null,
    ambientBleedEnabled: Boolean = true,
    isPinnedToAtril: Boolean = false,
    onOpenArtist: ((String) -> Unit)? = null,
    onToggleDownload: (() -> Unit)? = null,
    @Suppress("UNUSED_PARAMETER") onOpenAddToPlaylist: (() -> Unit)? = null,
    onTogglePinAtril: (() -> Unit)? = null,
    onNoteListen: (() -> Unit)? = null,
    onShareObi: (() -> Unit)? = null,
    onShareFirstPressingCredits: (() -> Unit)? = null
) {
    val colors = Cut33Theme.colors
    val spacing = Cut33Theme.spacing
    val activeLocale = LocalContext.current.cut33ActiveLocale()
    val haptics = rememberCut33Haptics()
    val meta = item.metadata
    val extractedWebsite = remember(meta.description) {
        meta.description?.let { Regex("https?://\\S+").find(it)?.value?.trimEnd('.', ',', ')', ';') }
    }
    val cleanedNotes = remember(meta.description) {
        meta.description
            ?.replace(Regex("https?://\\S+"), "")
            ?.replace(Regex("[ \\t]+\\n"), "\n")
            ?.replace(Regex("\\n{3,}"), "\n\n")
            ?.trim()
            ?.takeIf { it.isNotBlank() }
    }

    AmbientBleedAtmosphere(
        itemId = item.id,
        artworkUrl = item.artworkUrl,
        ambientBleedEngine = ambientBleedEngine,
        ambientBleedEnabled = ambientBleedEnabled,
        showMicroGrain = false,
        modifier = Modifier
            .fillMaxSize()
            .testTag("item_detail_screen")
    ) {
        LazyColumn(
            contentPadding = PaddingValues(bottom = contentBottomPadding + 16.dp),
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item(key = "detail_top_bar") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 620.dp)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Cut33IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("detail_back_button")
                    ) {
                        Icon(
                            painter = painterResource(id = Cut33Icons.Back),
                            contentDescription = stringResource(id = R.string.detail_back),
                            tint = colors.inkPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Text(
                        text = item.catalogCode,
                        style = Cut33Theme.typography.archiveMono,
                        color = colors.inkMuted
                    )

                    Cut33IconButton(
                        onClick = onMoreActions,
                        modifier = Modifier.testTag("detail_more_button")
                    ) {
                        Icon(
                            painter = painterResource(id = Cut33Icons.More),
                            contentDescription = stringResource(id = R.string.stage_more_desc),
                            tint = colors.inkPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            item(key = "detail_hero_cover_and_obi") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 620.dp)
                        .padding(horizontal = spacing.screenHorizontal),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Cut33Artwork(
                        artworkUrl = item.artworkUrl,
                        streamType = item.type,
                        size = null,
                        contentDescription = item.title,
                        placeholderMemoryCacheKey = item.artworkUrl,
                        maxDecodePx = 900,
                        modifier = Modifier.fillMaxWidth(0.78f)
                    )

                    // Faja Obi Horizontal pegada a la portada (v7.0 §8.2)
                    HorizontalFajaObi(
                        item = item,
                        modifier = Modifier.fillMaxWidth(0.78f)
                    )
                }
            }

            item(key = "detail_title_and_cta") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 620.dp)
                        .padding(horizontal = spacing.screenHorizontal, vertical = 18.dp)
                ) {
                    Text(
                        text = item.title,
                        style = Cut33Theme.typography.albumTitle,
                        color = colors.inkPrimary
                    )

                    val artistId = meta.artistId
                    if (!artistId.isNullOrBlank() && onOpenArtist != null) {
                        Row(
                            modifier = Modifier
                                .defaultMinSize(minHeight = spacing.minTouchTarget)
                                .clip(Cut33Theme.shapes.control)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    role = Role.Button,
                                    onClick = { onOpenArtist(artistId) }
                                )
                                .padding(vertical = 4.dp)
                                .testTag("detail_go_to_artist_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = item.subtitle,
                                style = Cut33Theme.typography.editorialLead,
                                color = colors.inkSecondary,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Icon(
                                painter = painterResource(id = Cut33Icons.Artist),
                                contentDescription = stringResource(id = R.string.action_go_to_artist),
                                tint = colors.semanticHuman,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = item.subtitle,
                            style = Cut33Theme.typography.editorialLead,
                            color = colors.inkSecondary
                        )
                    }

                    val isFirstPressingWindow = item.type == StreamType.ON_DEMAND_TRACK &&
                        FirstPressingHelper.isWithinFirstPressingWindow(meta.releaseDate)
                    if (isFirstPressingWindow) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .clip(Cut33Theme.shapes.control)
                                .background(colors.semanticHuman.copy(alpha = 0.14f))
                                .border(
                                    width = 0.5.dp,
                                    color = colors.semanticHuman.copy(alpha = 0.55f),
                                    shape = Cut33Theme.shapes.control
                                )
                                .padding(horizontal = 9.dp, vertical = 5.dp)
                                .testTag("detail_first_pressing_badge")
                        ) {
                            Icon(
                                painter = painterResource(id = Cut33Icons.FirstPressing),
                                contentDescription = null,
                                tint = colors.semanticHuman,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = stringResource(
                                    id = R.string.dot_pair_format,
                                    stringResource(id = R.string.label_first_pressing).uppercase(activeLocale),
                                    stringResource(id = R.string.first_pressing_window_active).uppercase(activeLocale)
                                ),
                                style = Cut33Theme.typography.archiveMono,
                                color = colors.semanticHuman
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    val dlStatus = offlineDownload?.status ?: OfflineDownloadStatus.NONE
                    val isDlDownloading = dlStatus == OfflineDownloadStatus.QUEUED ||
                        dlStatus == OfflineDownloadStatus.DOWNLOADING
                    val isDlCompleted = dlStatus == OfflineDownloadStatus.COMPLETED

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Cut33PrimaryButton(
                            onClick = {
                                haptics.perform(Cut33HapticEvent.PLAY_PAUSE)
                                onPlayNow()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("detail_play_cta")
                        ) {
                            Icon(
                                painter = painterResource(
                                    id = if (isActive && isPlaying) Cut33Icons.PauseFilled else Cut33Icons.PlayFilled
                                ),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(
                                    id = if (isActive && isPlaying) R.string.action_pause else R.string.action_play
                                ),
                                style = Cut33Theme.typography.trackTitle
                            )
                        }

                        Cut33IconButton(
                            onClick = {
                                haptics.perform(Cut33HapticEvent.SAVE_SHELF)
                                onToggleFavorite()
                            },
                            containerColor = colors.bgSurface1,
                            modifier = Modifier.testTag("detail_shelf_button")
                        ) {
                            Icon(
                                painter = painterResource(
                                    id = if (isFavorite) Cut33Icons.ShelfSaved else Cut33Icons.Shelf
                                ),
                                contentDescription = stringResource(
                                    id = if (isFavorite) R.string.shelf_remove else R.string.shelf_save
                                ),
                                tint = if (isFavorite) colors.accentVermilion else colors.inkPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        if (item.type == StreamType.ON_DEMAND_TRACK && onToggleDownload != null) {
                            val downloadDesc = when (dlStatus) {
                                OfflineDownloadStatus.COMPLETED -> stringResource(id = R.string.offline_remove_action)
                                OfflineDownloadStatus.QUEUED,
                                OfflineDownloadStatus.DOWNLOADING -> stringResource(
                                    id = R.string.offline_saving,
                                    offlineDownload?.progressPercent ?: 0
                                )
                                OfflineDownloadStatus.FAILED,
                                OfflineDownloadStatus.NONE -> stringResource(id = R.string.offline_download_action)
                            }
                            Cut33IconButton(
                                onClick = onToggleDownload,
                                containerColor = colors.bgSurface1,
                                modifier = Modifier.testTag("detail_offline_download_button")
                            ) {
                                Icon(
                                    painter = painterResource(
                                        id = if (isDlCompleted) Cut33Icons.Downloaded else Cut33Icons.Download
                                    ),
                                    contentDescription = downloadDesc,
                                    tint = if (isDlCompleted) colors.semanticHuman else colors.inkPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        if (onShareObi != null) {
                            Cut33IconButton(
                                onClick = onShareObi,
                                containerColor = colors.bgSurface1,
                                modifier = Modifier.testTag("detail_share_obi_button")
                            ) {
                                Icon(
                                    painter = painterResource(id = Cut33Icons.ShareObi),
                                    contentDescription = stringResource(id = R.string.action_share),
                                    tint = colors.inkPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    if (isDlDownloading) {
                        Spacer(modifier = Modifier.height(8.dp))
                        val fraction = ((offlineDownload?.progressPercent ?: 0) / 100f)
                            .coerceIn(0.05f, 1f)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                                .background(colors.bgSurface2)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraction)
                                    .height(2.dp)
                                    .background(colors.accentVermilion)
                            )
                        }
                    }

                    if (onTogglePinAtril != null ||
                        onNoteListen != null ||
                        (onShareFirstPressingCredits != null && item.type == StreamType.ON_DEMAND_TRACK)
                    ) {
                        Spacer(modifier = Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (onTogglePinAtril != null) {
                                com.sonorastream.app.presentation.components.Cut33FilterChip(
                                    label = stringResource(
                                        id = if (isPinnedToAtril) R.string.atril_unpin_action else R.string.atril_pin_action
                                    ),
                                    selected = isPinnedToAtril,
                                    iconRes = Cut33Icons.PinStand,
                                    onClick = onTogglePinAtril,
                                    modifier = Modifier.testTag("detail_pin_atril_button")
                                )
                            }
                            if (onNoteListen != null) {
                                com.sonorastream.app.presentation.components.Cut33FilterChip(
                                    label = stringResource(id = R.string.action_note_listen),
                                    selected = false,
                                    iconRes = Cut33Icons.NavDiary,
                                    onClick = onNoteListen,
                                    modifier = Modifier.testTag("detail_note_listen_button")
                                )
                            }
                            if (onShareFirstPressingCredits != null && item.type == StreamType.ON_DEMAND_TRACK) {
                                com.sonorastream.app.presentation.components.Cut33FilterChip(
                                    label = stringResource(id = R.string.first_pressing_credits_card),
                                    selected = false,
                                    iconRes = Cut33Icons.FirstPressing,
                                    onClick = onShareFirstPressingCredits,
                                    modifier = Modifier.testTag("detail_first_pressing_credits_button")
                                )
                            }
                        }
                    }
                }
            }

            item(key = "detail_technical_sheet") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 620.dp)
                        .padding(horizontal = spacing.screenHorizontal)
                ) {
                    HorizontalDivider(thickness = 0.5.dp, color = colors.borderSubtle)
                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = stringResource(id = R.string.detail_technical_sheet).uppercase(activeLocale),
                        style = Cut33Theme.typography.labelUI,
                        color = colors.accentVermilionTx
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    DetailFactRow(
                        label = stringResource(id = R.string.detail_source_label),
                        value = item.legalSourceName
                    )

                    DetailFactRow(
                        label = stringResource(id = R.string.detail_artist_label),
                        value = item.subtitle
                    )

                    meta.artistHandle?.takeIf { it.isNotBlank() }?.let { handle ->
                        DetailFactRow(
                            label = stringResource(id = R.string.detail_handle_label),
                            value = "@${handle.removePrefix("@")}",
                            mono = true
                        )
                    }

                    val genreMood = listOfNotNull(
                        meta.genre?.takeIf { it.isNotBlank() },
                        meta.mood?.takeIf { it.isNotBlank() }
                    ).joinToString(" · ")
                    if (genreMood.isNotBlank()) {
                        DetailFactRow(
                            label = stringResource(id = R.string.detail_genre_mood),
                            value = genreMood
                        )
                    }

                    meta.releaseDate?.takeIf { it.isNotBlank() }?.let { release ->
                        DetailFactRow(
                            label = stringResource(id = R.string.detail_release_date),
                            value = release.take(10),
                            mono = true
                        )
                    }

                    meta.country?.takeIf { it.isNotBlank() }?.let { country ->
                        DetailFactRow(
                            label = stringResource(id = R.string.detail_country_label),
                            value = country
                        )
                    }

                    val bitrateLabel = meta.bitrateKbps?.takeIf { it > 0 }?.let {
                        stringResource(id = R.string.signal_bitrate_kbps, it)
                    }
                    val codecSummary = buildString {
                        meta.codec?.takeIf { it.isNotBlank() }?.let { append(it.uppercase(Locale.ROOT)) }
                        bitrateLabel?.let {
                            if (isNotEmpty()) append(" · ")
                            append(it)
                        }
                        if (!item.isLive && item.durationMs != null) {
                            if (isNotEmpty()) append(" · ")
                            append(formatDurationMs(item.durationMs))
                        }
                    }
                    if (codecSummary.isNotBlank()) {
                        DetailFactRow(
                            label = stringResource(id = R.string.detail_stream_codec),
                            value = codecSummary,
                            mono = true
                        )
                    }

                    extractedWebsite?.let { url ->
                        DetailFactRow(
                            label = stringResource(id = R.string.detail_website_label),
                            value = url.removePrefix("https://").removePrefix("http://").removeSuffix("/"),
                            mono = true
                        )
                    }

                    if (meta.tags.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = stringResource(id = R.string.detail_tags_label),
                            style = Cut33Theme.typography.labelUI,
                            color = colors.inkMuted
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            meta.tags.take(10).forEach { tag ->
                                Text(
                                    text = "#$tag",
                                    style = Cut33Theme.typography.archiveMono,
                                    color = colors.inkOnSurface2,
                                    modifier = Modifier
                                        .clip(Cut33Theme.shapes.control)
                                        .background(colors.bgSurface2)
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))
                    HorizontalDivider(thickness = 0.5.dp, color = colors.borderSubtle)
                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = stringResource(id = R.string.detail_notes_label).uppercase(activeLocale),
                        style = Cut33Theme.typography.labelUI,
                        color = colors.inkMuted
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    if (cleanedNotes != null) {
                        Text(
                            text = cleanedNotes,
                            style = Cut33Theme.typography.editorialBody,
                            color = colors.inkPrimary
                        )
                    } else {
                        Text(
                            text = stringResource(id = R.string.detail_no_author_notes),
                            style = Cut33Theme.typography.editorialBody.copy(fontStyle = FontStyle.Italic),
                            color = colors.inkSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HorizontalFajaObi(
    item: PlayableItem,
    modifier: Modifier = Modifier
) {
    val colors = Cut33Theme.colors
    val meta = item.metadata
    val primaryTelemetry = buildList {
        add(item.catalogCode)
        meta.releaseDate?.takeIf { it.length >= 4 }?.let { add(it.take(4)) }
        meta.country?.takeIf { it.isNotBlank() }?.let { add(it) }
        if (!item.isLive && item.durationMs != null) {
            add(formatDurationMs(item.durationMs))
        }
    }.joinToString(" · ")

    val bitrateLabel = meta.bitrateKbps?.takeIf { it > 0 }?.let {
        stringResource(id = R.string.signal_bitrate_kbps, it)
    }
    val secondaryLine = buildList {
        add(item.legalSourceName.uppercase(Locale.ROOT))
        meta.codec?.takeIf { it.isNotBlank() }?.let { add(it.uppercase(Locale.ROOT)) }
        bitrateLabel?.let { add(it) }
    }.joinToString(" · ")

    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 56.dp)
            .background(colors.bgSurface1)
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .defaultMinSize(minHeight = 56.dp)
                .background(colors.accentVermilion)
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = primaryTelemetry,
                    style = Cut33Theme.typography.archiveMono,
                    color = colors.inkPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (item.isLive) {
                    Spacer(modifier = Modifier.width(8.dp))
                    LiveBadge(compact = true)
                }
            }
            Text(
                text = secondaryLine,
                style = Cut33Theme.typography.archiveMono,
                color = colors.inkMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DetailFactRow(
    label: String,
    value: String,
    mono: Boolean = false
) {
    val colors = Cut33Theme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Text(
                text = label,
                style = Cut33Theme.typography.bodyUI,
                color = colors.inkMuted,
                modifier = Modifier.weight(0.42f)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = value,
                style = if (mono) Cut33Theme.typography.archiveMono else Cut33Theme.typography.bodyUI,
                color = colors.inkPrimary,
                modifier = Modifier.weight(0.58f)
            )
        }
        HorizontalDivider(thickness = 0.5.dp, color = colors.borderSubtle)
    }
}
