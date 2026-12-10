package com.sonorastream.app.presentation.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.sonorastream.app.R
import com.sonorastream.app.domain.model.AudioPreferences
import com.sonorastream.app.domain.model.EbuR128Mode
import com.sonorastream.app.domain.model.LocalPlaylist
import com.sonorastream.app.domain.model.OfflineDownloadItem
import com.sonorastream.app.domain.model.OfflineDownloadStatus
import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.domain.model.StreamType
import com.sonorastream.app.media.ControllerConnectionStatus
import com.sonorastream.app.media.PendingQueueRequest
import com.sonorastream.app.media.PlaybackEngineDiagnostics
import com.sonorastream.app.media.SignalOutputRoute
import com.sonorastream.app.media.SignalPathInfo
import com.sonorastream.app.presentation.components.brand.Cut33Icons
import com.sonorastream.app.presentation.haptics.Cut33HapticEvent
import com.sonorastream.app.presentation.haptics.rememberCut33Haptics
import com.sonorastream.app.presentation.i18n.cut33ActiveLocale
import com.sonorastream.app.presentation.theme.Cut33Theme
import java.util.Locale

@Composable
private fun Cut33SheetDragHandle() {
    val colors = Cut33Theme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = 32.dp, height = 3.dp)
                .clip(Cut33Theme.shapes.control)
                .background(colors.borderStrong)
        )
    }
}

/**
 * Hoja de Acciones (•••) de CUT 33 (v7.0 §8 & §9):
 * - Fondo bg.elevated, radios superiores 8 dp y manija 32 x 3 dp en border.strong.
 * - Cabecera compacta con portada 40 x 40 dp (0 dp) + catalogCode.
 * - 3 grupos separados por border.subtle: Cola, Estante y Navegación técnica.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Cut33ItemActionSheet(
    item: PlayableItem,
    isFavorite: Boolean,
    onDismiss: () -> Unit,
    onPlayNow: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToEnd: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenDetail: () -> Unit,
    onOpenSignalPath: (() -> Unit)? = null,
    offlineDownload: OfflineDownloadItem? = null,
    isPinnedToAtril: Boolean = false,
    onOpenArtist: (() -> Unit)? = null,
    onAddToPlaylist: (() -> Unit)? = null,
    onToggleOfflineDownload: (() -> Unit)? = null,
    onTogglePinAtril: (() -> Unit)? = null,
    onNoteListen: (() -> Unit)? = null,
    onShareObi: (() -> Unit)? = null
) {
    val colors = Cut33Theme.colors
    val spacing = Cut33Theme.spacing
    val haptics = rememberCut33Haptics()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { Cut33SheetDragHandle() },
        shape = Cut33Theme.shapes.sheetTop,
        containerColor = colors.bgElevated,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.screenHorizontal, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Cut33Artwork(
                    artworkUrl = item.artworkUrl,
                    streamType = item.type,
                    size = 40.dp,
                    contentDescription = item.title,
                    placeholderMemoryCacheKey = item.artworkUrl
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = Cut33Theme.typography.trackTitle,
                        color = colors.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${item.catalogCode} · ${item.subtitle}",
                        style = Cut33Theme.typography.archiveMono,
                        color = colors.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = colors.borderSubtle)

            // Grupo 1: Acciones de cola
            SheetActionRow(
                iconRes = Cut33Icons.Play,
                label = stringResource(id = R.string.queue_action_play_now),
                onClick = {
                    haptics.perform(Cut33HapticEvent.PLAY_PAUSE)
                    onDismiss()
                    onPlayNow()
                },
                testTag = "sheet_play_now"
            )
            SheetActionRow(
                iconRes = Cut33Icons.UpNext,
                label = stringResource(id = R.string.queue_action_play_next),
                onClick = {
                    haptics.perform(Cut33HapticEvent.SIDE_FLIP_THUD)
                    onDismiss()
                    onPlayNext()
                },
                testTag = "sheet_play_next"
            )
            SheetActionRow(
                iconRes = Cut33Icons.DirectPress,
                label = stringResource(id = R.string.queue_action_add_end),
                onClick = {
                    onDismiss()
                    onAddToEnd()
                },
                testTag = "sheet_add_end"
            )

            HorizontalDivider(thickness = 0.5.dp, color = colors.borderSubtle)

            // Grupo 2: Estante, Playlists y Offline
            SheetActionRow(
                iconRes = if (isFavorite) Cut33Icons.ShelfSaved else Cut33Icons.Shelf,
                label = stringResource(
                    id = if (isFavorite) R.string.shelf_remove else R.string.shelf_save
                ),
                accentTint = isFavorite,
                onClick = {
                    haptics.perform(Cut33HapticEvent.SAVE_SHELF)
                    onToggleFavorite()
                    onDismiss()
                },
                testTag = "sheet_toggle_shelf"
            )

            if (onAddToPlaylist != null) {
                SheetActionRow(
                    iconRes = Cut33Icons.PlaylistAdd,
                    label = stringResource(id = R.string.playlist_add_action),
                    onClick = {
                        onDismiss()
                        onAddToPlaylist()
                    },
                    testTag = "sheet_add_to_playlist"
                )
            }

            if (item.type == StreamType.ON_DEMAND_TRACK && onToggleOfflineDownload != null) {
                val dlStatus = offlineDownload?.status ?: OfflineDownloadStatus.NONE
                val dlLabel = when (dlStatus) {
                    OfflineDownloadStatus.COMPLETED -> stringResource(id = R.string.offline_remove_action)
                    OfflineDownloadStatus.QUEUED,
                    OfflineDownloadStatus.DOWNLOADING -> stringResource(
                        id = R.string.offline_saving,
                        offlineDownload?.progressPercent ?: 0
                    )
                    OfflineDownloadStatus.FAILED,
                    OfflineDownloadStatus.NONE -> stringResource(id = R.string.offline_download_action)
                }
                SheetActionRow(
                    iconRes = if (dlStatus == OfflineDownloadStatus.COMPLETED) {
                        Cut33Icons.Downloaded
                    } else {
                        Cut33Icons.Download
                    },
                    label = dlLabel,
                    accentTint = dlStatus == OfflineDownloadStatus.COMPLETED,
                    onClick = {
                        onToggleOfflineDownload()
                        onDismiss()
                    },
                    testTag = "sheet_toggle_offline"
                )
            }

            if (onTogglePinAtril != null) {
                SheetActionRow(
                    iconRes = Cut33Icons.PinStand,
                    label = stringResource(
                        id = if (isPinnedToAtril) R.string.atril_unpin_action else R.string.atril_pin_action
                    ),
                    accentTint = isPinnedToAtril,
                    onClick = {
                        onTogglePinAtril()
                        onDismiss()
                    },
                    testTag = "sheet_toggle_atril"
                )
            }

            if (onNoteListen != null) {
                SheetActionRow(
                    iconRes = Cut33Icons.NavDiary,
                    label = stringResource(id = R.string.action_note_listen),
                    onClick = {
                        onDismiss()
                        onNoteListen()
                    },
                    testTag = "sheet_note_listen"
                )
            }

            if (onShareObi != null) {
                SheetActionRow(
                    iconRes = Cut33Icons.ShareObi,
                    label = stringResource(id = R.string.action_share),
                    onClick = {
                        onDismiss()
                        onShareObi()
                    },
                    testTag = "sheet_share_obi"
                )
            }

            HorizontalDivider(thickness = 0.5.dp, color = colors.borderSubtle)

            // Grupo 3: Artista, Detalle & Ruta de Señal
            if (!item.metadata.artistId.isNullOrBlank() && onOpenArtist != null) {
                SheetActionRow(
                    iconRes = Cut33Icons.Artist,
                    label = stringResource(id = R.string.action_go_to_artist),
                    onClick = {
                        onDismiss()
                        onOpenArtist()
                    },
                    testTag = "sheet_open_artist"
                )
            }

            SheetActionRow(
                iconRes = Cut33Icons.LinerNotes,
                label = stringResource(id = R.string.queue_action_open_detail),
                onClick = {
                    onDismiss()
                    onOpenDetail()
                },
                testTag = "sheet_open_detail"
            )

            if (onOpenSignalPath != null) {
                SheetActionRow(
                    iconRes = Cut33Icons.SignalPath,
                    label = stringResource(id = R.string.queue_action_signal_path),
                    onClick = {
                        onDismiss()
                        onOpenSignalPath()
                    },
                    testTag = "sheet_open_signal_path"
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToPlaylistBottomSheet(
    track: PlayableItem,
    playlists: List<LocalPlaylist>,
    onSelectPlaylist: (LocalPlaylist, alreadyPresent: Boolean) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = Cut33Theme.colors
    val spacing = Cut33Theme.spacing
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var newPlaylistName by rememberSaveable { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { Cut33SheetDragHandle() },
        shape = Cut33Theme.shapes.sheetTop,
        containerColor = colors.bgElevated,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = spacing.screenHorizontal, vertical = 10.dp)
                .padding(bottom = 18.dp)
                .testTag("add_to_playlist_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(id = R.string.playlist_add_action),
                style = Cut33Theme.typography.sectionTitle,
                color = colors.inkPrimary
            )
            Text(
                text = "${track.title} · ${track.subtitle}",
                style = Cut33Theme.typography.bodyUI,
                color = colors.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("new_playlist_inline_input"),
                    singleLine = true,
                    textStyle = Cut33Theme.typography.bodyUI,
                    shape = Cut33Theme.shapes.control,
                    placeholder = {
                        Text(
                            text = stringResource(id = R.string.playlist_name_hint),
                            style = Cut33Theme.typography.bodyUI,
                            color = colors.inkOnSurface2
                        )
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = colors.bgSurface2,
                        unfocusedContainerColor = colors.bgSurface2,
                        focusedTextColor = colors.inkPrimary,
                        unfocusedTextColor = colors.inkPrimary,
                        cursorColor = colors.accentVermilion,
                        focusedBorderColor = colors.borderStrong,
                        unfocusedBorderColor = Color.Transparent
                    )
                )

                Cut33StudioButton(
                    enabled = newPlaylistName.isNotBlank(),
                    onClick = {
                        val trimmed = newPlaylistName.trim()
                        if (trimmed.isNotEmpty()) {
                            onCreatePlaylist(trimmed)
                        }
                    },
                    modifier = Modifier.testTag("new_playlist_inline_create")
                ) {
                    Text(
                        text = stringResource(id = R.string.action_create),
                        style = Cut33Theme.typography.trackTitle
                    )
                }
            }

            if (playlists.isNotEmpty()) {
                HorizontalDivider(thickness = 0.5.dp, color = colors.borderSubtle)

                playlists.forEach { playlist ->
                    val alreadyInPlaylist = playlist.tracks.any { it.id == track.id }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = spacing.minTouchTarget)
                            .clip(Cut33Theme.shapes.control)
                            .background(colors.bgSurface1)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.Button,
                                onClick = { onSelectPlaylist(playlist, alreadyInPlaylist) }
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("add_to_playlist_row_${playlist.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = playlist.name,
                                style = Cut33Theme.typography.trackTitle,
                                color = colors.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = pluralStringResource(
                                    id = R.plurals.playlist_tracks_count,
                                    count = playlist.tracks.size,
                                    playlist.tracks.size
                                ),
                                style = Cut33Theme.typography.archiveMono,
                                color = colors.inkMuted
                            )
                        }

                        if (alreadyInPlaylist) {
                            Text(
                                text = stringResource(id = R.string.playlist_already_added),
                                style = Cut33Theme.typography.labelUI,
                                color = colors.semanticHuman
                            )
                        } else {
                            Icon(
                                painter = painterResource(id = Cut33Icons.PlaylistAdd),
                                contentDescription = null,
                                tint = colors.inkPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetActionRow(
    @DrawableRes iconRes: Int,
    label: String,
    onClick: () -> Unit,
    testTag: String,
    accentTint: Boolean = false
) {
    val colors = Cut33Theme.colors
    val spacing = Cut33Theme.spacing
    val tint = if (accentTint) colors.accentVermilion else colors.inkPrimary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = spacing.minTouchTarget)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = spacing.screenHorizontal, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = label,
            style = Cut33Theme.typography.bodyUI,
            color = tint
        )
    }
}

/**
 * Hoja de Inspección "Ruta de Señal" + Controles de Audio DSP / USB Directo (DataStore).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignalPathBottomSheet(
    signalPath: SignalPathInfo,
    preferences: AudioPreferences,
    onDismiss: () -> Unit,
    onSelectEbuR128Mode: (EbuR128Mode) -> Unit,
    onToggleUsbDirectMode: (Boolean) -> Unit,
    onToggleSeekprint: (Boolean) -> Unit,
    castOutputControl: (@Composable () -> Unit)? = null,
    engineDiagnostics: PlaybackEngineDiagnostics = PlaybackEngineDiagnostics()
) {
    val colors = Cut33Theme.colors
    val spacing = Cut33Theme.spacing
    val activeLocale = LocalContext.current.cut33ActiveLocale()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { Cut33SheetDragHandle() },
        shape = Cut33Theme.shapes.sheetTop,
        containerColor = colors.bgElevated,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = spacing.screenHorizontal, vertical = 8.dp)
                .padding(bottom = 20.dp)
                .testTag("signal_path_sheet")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        painter = painterResource(
                            id = if (signalPath.isRemoteCast) Cut33Icons.Cast else Cut33Icons.SignalPath
                        ),
                        contentDescription = null,
                        tint = when {
                            signalPath.isRemoteCast -> colors.accentVermilion
                            signalPath.outputRoute == SignalOutputRoute.USB_BIT_PERFECT -> colors.semanticHuman
                            else -> colors.accentBrass
                        },
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(id = R.string.signal_path_title),
                        style = Cut33Theme.typography.sectionTitle,
                        color = colors.inkPrimary
                    )
                }

                if (castOutputControl != null) {
                    castOutputControl()
                }
            }

            if (signalPath.isRemoteCast) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(id = R.string.cast_signal_notice),
                    style = Cut33Theme.typography.bodyUI,
                    color = colors.accentBrass,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(Cut33Theme.shapes.control)
                        .background(colors.bgSurface1)
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("signal_path_cast_notice")
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            val routeLabel = when {
                signalPath.isRemoteCast -> {
                    val name = signalPath.castDeviceName
                    if (!name.isNullOrBlank()) {
                        stringResource(id = R.string.cast_route_label, name)
                    } else {
                        stringResource(id = R.string.cast_route_generic)
                    }
                }
                signalPath.outputRoute == SignalOutputRoute.OS_MIXER -> stringResource(id = R.string.signal_path_route_os)
                signalPath.outputRoute == SignalOutputRoute.USB_DAC_NEGOTIATED -> {
                    val base = stringResource(id = R.string.signal_path_route_usb_negotiated)
                    signalPath.usbDeviceName?.let {
                        stringResource(id = R.string.paren_label_format, base, it)
                    } ?: base
                }
                signalPath.outputRoute == SignalOutputRoute.USB_BIT_PERFECT -> {
                    val base = stringResource(id = R.string.signal_path_route_usb_bitperfect)
                    signalPath.usbDeviceName?.let {
                        stringResource(id = R.string.paren_label_format, base, it)
                    } ?: base
                }
                else -> stringResource(id = R.string.signal_path_route_os)
            }

            val ebuStatusLabel = when {
                signalPath.isRemoteCast -> stringResource(id = R.string.signal_ebu_off)
                signalPath.ebuBypassedByUsb -> stringResource(id = R.string.signal_ebu_bypass_usb)
                signalPath.ebuBypassedByLive -> stringResource(id = R.string.signal_ebu_bypass_live)
                !signalPath.ebuR128Active -> stringResource(id = R.string.signal_ebu_off)
                else -> {
                    val gainSign = if (signalPath.ebuAppliedGainDb >= 0f) "+" else ""
                    val gainStr = String.format(activeLocale, "%s%.1f dB · -1.0 dBTP", gainSign, signalPath.ebuAppliedGainDb)
                    val modeName = when (signalPath.ebuR128Mode) {
                        EbuR128Mode.ALBUM -> stringResource(id = R.string.signal_ebu_album)
                        EbuR128Mode.CUT -> stringResource(id = R.string.signal_ebu_cut)
                        EbuR128Mode.OFF -> stringResource(id = R.string.signal_ebu_off)
                    }
                    stringResource(id = R.string.paren_label_format, modeName, gainStr)
                }
            }

            SignalSpecRow(
                label = stringResource(id = R.string.signal_path_codec),
                value = listOfNotNull(
                    signalPath.codecLabel.takeIf { it != "—" },
                    signalPath.mimeType
                ).joinToString(" · ").ifBlank { "—" }
            )
            SignalSpecRow(
                label = stringResource(id = R.string.signal_path_sample_rate),
                value = if (signalPath.sampleRateHz > 0) {
                    val formattedRate = String.format(activeLocale, "%.1f", signalPath.sampleRateHz / 1000f)
                    stringResource(id = R.string.signal_rate_khz, formattedRate)
                } else {
                    "—"
                }
            )
            SignalSpecRow(
                label = stringResource(id = R.string.signal_path_bitrate),
                value = if (signalPath.bitrateBps > 0) {
                    stringResource(id = R.string.signal_bitrate_kbps, signalPath.bitrateBps / 1000)
                } else {
                    "—"
                }
            )
            SignalSpecRow(
                label = stringResource(id = R.string.signal_path_channels),
                value = if (signalPath.channelCount > 0) {
                    pluralStringResource(
                        id = R.plurals.signal_channels_count,
                        count = signalPath.channelCount,
                        signalPath.channelCount
                    )
                } else {
                    "—"
                }
            )
            SignalSpecRow(
                label = stringResource(id = R.string.signal_path_stream_kind),
                value = stringResource(
                    id = if (signalPath.isLiveStream) {
                        R.string.signal_path_live_mode
                    } else {
                        R.string.signal_path_vod_mode
                    }
                )
            )
            SignalSpecRow(
                label = stringResource(id = R.string.signal_path_output_route),
                value = routeLabel,
                highlightColor = if (signalPath.outputRoute == SignalOutputRoute.USB_BIT_PERFECT) {
                    colors.semanticHuman
                } else {
                    colors.inkPrimary
                }
            )
            SignalSpecRow(
                label = stringResource(id = R.string.signal_path_ebu_status),
                value = ebuStatusLabel
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = stringResource(id = R.string.signal_path_ebu_status).uppercase(activeLocale),
                style = Cut33Theme.typography.labelUI,
                color = colors.inkMuted
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    EbuR128Mode.ALBUM to R.string.signal_ebu_album,
                    EbuR128Mode.CUT to R.string.signal_ebu_cut,
                    EbuR128Mode.OFF to R.string.signal_ebu_off
                ).forEach { (mode, labelRes) ->
                    Cut33FilterChip(
                        label = stringResource(id = labelRes),
                        selected = preferences.ebuR128Mode == mode,
                        onClick = { onSelectEbuR128Mode(mode) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("signal_ebu_${mode.name.lowercase(Locale.ROOT)}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(thickness = 0.5.dp, color = colors.borderSubtle)
            Spacer(modifier = Modifier.height(12.dp))

            val usbDescRes = when {
                android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
                    R.string.signal_usb_api_old
                }
                signalPath.usbBitPerfectSupported -> R.string.signal_usb_supported
                signalPath.usbDeviceConnected -> R.string.signal_usb_negotiated_desc
                else -> R.string.signal_usb_unsupported
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = spacing.minTouchTarget),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = stringResource(id = R.string.signal_usb_toggle_title),
                        style = Cut33Theme.typography.trackTitle,
                        color = colors.inkPrimary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(id = usbDescRes),
                        style = Cut33Theme.typography.bodyUI,
                        color = colors.inkSecondary
                    )
                }
                Switch(
                    checked = preferences.usbDirectModeOptIn,
                    onCheckedChange = onToggleUsbDirectMode,
                    enabled = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = colors.bgCanvas,
                        checkedTrackColor = colors.inkPrimary,
                        uncheckedThumbColor = colors.inkSecondary,
                        uncheckedTrackColor = colors.bgSurface2,
                        uncheckedBorderColor = colors.borderStrong
                    ),
                    modifier = Modifier.testTag("signal_usb_direct_switch")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = spacing.minTouchTarget),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(id = R.string.signal_seekprint_toggle),
                    style = Cut33Theme.typography.trackTitle,
                    color = colors.inkPrimary,
                    modifier = Modifier.weight(1f).padding(end = 12.dp)
                )
                Switch(
                    checked = preferences.seekprintEnabled,
                    onCheckedChange = onToggleSeekprint,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = colors.bgCanvas,
                        checkedTrackColor = colors.inkPrimary,
                        uncheckedThumbColor = colors.inkSecondary,
                        uncheckedTrackColor = colors.bgSurface2,
                        uncheckedBorderColor = colors.borderStrong
                    ),
                    modifier = Modifier.testTag("signal_seekprint_switch")
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(thickness = 0.5.dp, color = colors.borderSubtle)
            Spacer(modifier = Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("signal_engine_diagnostics")
            ) {
                Text(
                    text = stringResource(id = R.string.signal_diag_title).uppercase(activeLocale),
                    style = Cut33Theme.typography.labelUI,
                    color = colors.inkMuted
                )
                Spacer(modifier = Modifier.height(8.dp))

                val controllerLabel = when (engineDiagnostics.controllerStatus) {
                    ControllerConnectionStatus.CONNECTED -> "CONNECTED"
                    ControllerConnectionStatus.CONNECTING -> "CONNECTING"
                    ControllerConnectionStatus.FAILED -> {
                        val reason = engineDiagnostics.controllerFailureReason?.takeIf { it.isNotBlank() }
                        if (reason != null) "ERROR ($reason)" else "ERROR"
                    }
                }
                val exoStateLabel = when (engineDiagnostics.exoPlaybackState) {
                    Player.STATE_IDLE -> "IDLE"
                    Player.STATE_BUFFERING -> "BUFFERING"
                    Player.STATE_READY -> "READY"
                    Player.STATE_ENDED -> "ENDED"
                    else -> engineDiagnostics.exoPlaybackState.toString()
                }
                val commandsOk = engineDiagnostics.commandsSummary == "PLAY/PREP/SET OK"
                val commandsMissing = engineDiagnostics.commandsSummary.startsWith("MISSING")
                val hasEngineError = engineDiagnostics.lastErrorDetail != "—" &&
                    engineDiagnostics.lastErrorDetail.isNotBlank()

                SignalSpecRow(
                    label = stringResource(id = R.string.signal_diag_controller),
                    value = controllerLabel,
                    highlightColor = when (engineDiagnostics.controllerStatus) {
                        ControllerConnectionStatus.CONNECTED -> colors.semanticHuman
                        ControllerConnectionStatus.CONNECTING -> colors.accentBrass
                        ControllerConnectionStatus.FAILED -> colors.semanticDanger
                    }
                )
                SignalSpecRow(
                    label = stringResource(id = R.string.signal_diag_commands),
                    value = engineDiagnostics.commandsSummary,
                    highlightColor = when {
                        commandsOk -> colors.semanticHuman
                        commandsMissing -> colors.semanticDanger
                        else -> colors.accentBrass
                    }
                )
                SignalSpecRow(
                    label = stringResource(id = R.string.signal_diag_exo_state),
                    value = "$exoStateLabel (items = ${engineDiagnostics.exoMediaItemCount})",
                    highlightColor = when (engineDiagnostics.exoPlaybackState) {
                        Player.STATE_READY -> colors.semanticHuman
                        Player.STATE_BUFFERING -> colors.accentBrass
                        else -> colors.inkPrimary
                    }
                )
                SignalSpecRow(
                    label = stringResource(id = R.string.signal_diag_play_ready),
                    value = "${engineDiagnostics.playWhenReady} / ${engineDiagnostics.isPlaying}"
                )
                SignalSpecRow(
                    label = stringResource(id = R.string.signal_diag_stream_host),
                    value = engineDiagnostics.resolvedStreamHost
                )
                SignalSpecRow(
                    label = stringResource(id = R.string.signal_diag_last_error),
                    value = engineDiagnostics.lastErrorDetail,
                    highlightColor = if (hasEngineError) colors.semanticDanger else colors.inkPrimary
                )
            }
        }
    }
}

@Composable
private fun SignalSpecRow(
    label: String,
    value: String,
    highlightColor: androidx.compose.ui.graphics.Color? = null
) {
    val colors = Cut33Theme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = Cut33Theme.typography.bodyUI,
                color = colors.inkSecondary,
                modifier = Modifier.weight(0.45f)
            )
            Text(
                text = value,
                style = Cut33Theme.typography.archiveMono,
                color = highlightColor ?: colors.inkPrimary,
                modifier = Modifier.weight(0.55f)
            )
        }
        HorizontalDivider(thickness = 0.5.dp, color = colors.borderSubtle)
    }
}

/**
 * Confirmación no invasiva cuando existe una cola manual activa en "A Continuación" (v7.0).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PendingQueueConfirmationSheet(
    pending: PendingQueueRequest,
    onReplaceQueue: () -> Unit,
    onPlayNext: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = Cut33Theme.colors
    val spacing = Cut33Theme.spacing
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { Cut33SheetDragHandle() },
        shape = Cut33Theme.shapes.sheetTop,
        containerColor = colors.bgElevated,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = spacing.screenHorizontal, vertical = 12.dp)
                .padding(bottom = 16.dp)
                .testTag("pending_queue_confirmation_sheet")
        ) {
            Text(
                text = stringResource(id = R.string.queue_replace_title),
                style = Cut33Theme.typography.sectionTitle,
                color = colors.inkPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = pluralStringResource(
                    id = R.plurals.queue_confirm,
                    count = pending.activeUpcomingCount,
                    pending.activeUpcomingCount
                ),
                style = Cut33Theme.typography.bodyUI,
                color = colors.inkSecondary
            )

            Spacer(modifier = Modifier.height(18.dp))

            Cut33StudioButton(
                onClick = onReplaceQueue,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("queue_confirm_replace")
            ) {
                Text(
                    text = stringResource(id = R.string.queue_replace_confirm),
                    style = Cut33Theme.typography.trackTitle
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = spacing.minTouchTarget)
                    .clip(Cut33Theme.shapes.control)
                    .background(colors.bgSurface2)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button,
                        onClick = onPlayNext
                    )
                    .testTag("queue_confirm_play_next"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(id = R.string.queue_replace_append),
                    style = Cut33Theme.typography.trackTitle,
                    color = colors.inkPrimary
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = spacing.minTouchTarget)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button,
                        onClick = onDismiss
                    )
                    .testTag("queue_confirm_cancel"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(id = R.string.queue_cancel),
                    style = Cut33Theme.typography.bodyUI,
                    color = colors.inkMuted
                )
            }
        }
    }
}
