package com.sonorastream.app.presentation.diary

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonorastream.app.R
import com.sonorastream.app.domain.model.DiaryEntry
import com.sonorastream.app.domain.model.ListenFormat
import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.domain.model.WeeklyRecapSummary
import com.sonorastream.app.presentation.components.Cut33Artwork
import com.sonorastream.app.presentation.components.Cut33FilterChip
import com.sonorastream.app.presentation.components.Cut33IconButton
import com.sonorastream.app.presentation.components.Cut33StudioButton
import com.sonorastream.app.presentation.components.EmptyStateView
import com.sonorastream.app.presentation.components.brand.Cut33Icons
import com.sonorastream.app.presentation.i18n.Cut33LocaleHelper
import com.sonorastream.app.presentation.i18n.cut33ActiveLocale
import com.sonorastream.app.presentation.i18n.cut33LocalizedContext
import com.sonorastream.app.presentation.theme.Cut33Theme
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale

/**
 * Diario de Escucha — Cuarto destino fijo de CUT 33 (v7.0 §7.2 & §8.6):
 * - Modelo de Dos Capas: registro automático 70%/24h + "Anotar escucha" explícito (Digital/Vinilo/CD/En vivo).
 * - Ghost Mode visible e interactivo (activo por defecto).
 * - Línea temporal agrupada por mes con estampillas Primera Tirada, edición/borrado,
 *   Resumen Semanal Top 6 y compartir Tarjeta Obi v7.0.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiaryScreen(
    contentBottomPadding: Dp,
    onOpenDetail: (PlayableItem) -> Unit,
    onShareEntry: (DiaryEntry) -> Unit,
    onShareWeeklyRecap: (WeeklyRecapSummary) -> Unit,
    onShowMessage: (Int) -> Unit,
    openWeeklyRecapSignal: Boolean = false,
    onWeeklyRecapSignalConsumed: () -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    viewModel: DiaryViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = Cut33Theme.colors
    val spacing = Cut33Theme.spacing
    val activeLocale = LocalContext.current.cut33ActiveLocale()

    var showNewEntrySheet by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<DiaryEntry?>(null) }
    var showWeeklyRecapSheet by remember { mutableStateOf(false) }

    if (openWeeklyRecapSignal) {
        showWeeklyRecapSheet = true
        onWeeklyRecapSignalConsumed()
    }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(bottom = contentBottomPadding),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .testTag("diary_screen")
    ) {
        item(key = "diary_header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.bgSurface1)
                    .padding(horizontal = spacing.screenHorizontal, vertical = 16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(id = R.string.nav_diary),
                        style = Cut33Theme.typography.albumTitle,
                        color = colors.inkPrimary
                    )

                    Row(
                        modifier = Modifier
                            .clip(Cut33Theme.shapes.control)
                            .background(colors.bgSurface2)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.Button,
                                onClick = viewModel::toggleGhostMode
                            )
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("diary_ghost_mode_toggle"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = Cut33Icons.DirectPress),
                            contentDescription = null,
                            tint = if (uiState.ghostModeEnabled) colors.semanticHuman else colors.inkMuted,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = stringResource(
                                id = if (uiState.ghostModeEnabled) R.string.diary_ghost_active else R.string.diary_ghost_off
                            ).uppercase(activeLocale),
                            style = Cut33Theme.typography.labelUI,
                            color = if (uiState.ghostModeEnabled) colors.semanticHuman else colors.inkSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = stringResource(
                        id = if (uiState.ghostModeEnabled) {
                            R.string.diary_ghost_hint_active
                        } else {
                            R.string.diary_ghost_hint_off
                        }
                    ),
                    style = Cut33Theme.typography.bodyUI,
                    color = colors.inkSecondary
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = stringResource(id = R.string.diary_two_layer_hint),
                    style = Cut33Theme.typography.editorialBody,
                    color = colors.inkPrimary
                )

                Spacer(modifier = Modifier.height(14.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Cut33StudioButton(
                        onClick = { showNewEntrySheet = true },
                        modifier = Modifier.testTag("diary_note_listen_cta")
                    ) {
                        Icon(
                            painter = painterResource(id = Cut33Icons.NavDiary),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(id = R.string.action_note_listen),
                            style = Cut33Theme.typography.trackTitle
                        )
                    }

                    Cut33FilterChip(
                        label = stringResource(id = R.string.label_weekly_recap),
                        selected = false,
                        iconRes = Cut33Icons.Recap,
                        onClick = { showWeeklyRecapSheet = true },
                        modifier = Modifier.testTag("diary_weekly_recap_cta")
                    )
                }

                if (uiState.entries.isNotEmpty() || uiState.diaryAutoLogEnabled) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = pluralStringResource(
                                id = R.plurals.diary_total_entries,
                                count = uiState.entries.size,
                                uiState.entries.size
                            ),
                            style = Cut33Theme.typography.archiveMono,
                            color = colors.inkMuted
                        )
                        if (uiState.diaryAutoLogEnabled) {
                            Text(
                                text = stringResource(id = R.string.diary_autolog_badge).uppercase(activeLocale),
                                style = Cut33Theme.typography.archiveMono,
                                color = colors.accentBrass
                            )
                        }
                    }
                }
            }
        }

        if (uiState.groupedByMonth.isEmpty()) {
            item(key = "diary_empty") {
                EmptyStateView(
                    iconRes = Cut33Icons.NavDiary,
                    title = stringResource(id = R.string.empty_diary_title),
                    description = stringResource(id = R.string.empty_diary_body)
                )
            }
        } else {
            uiState.groupedByMonth.forEach { group ->
                item(key = "diary_month_${group.yearMonth}") {
                    Text(
                        text = formatMonthHeading(group.yearMonth, activeLocale).uppercase(activeLocale),
                        style = Cut33Theme.typography.labelUI,
                        color = colors.accentVermilionTx,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = spacing.screenHorizontal,
                                end = spacing.screenHorizontal,
                                top = 18.dp,
                                bottom = 6.dp
                            )
                    )
                }

                items(
                    items = group.entries,
                    key = { entry -> "diary_entry_${entry.id}" },
                    contentType = { "diary_entry" }
                ) { entry ->
                    DiaryEntryRow(
                        entry = entry,
                        onOpen = {
                            entry.toPlayableItemOrNull()?.let(onOpenDetail)
                        },
                        onShare = { onShareEntry(entry) },
                        onEdit = { editingEntry = entry },
                        onDelete = {
                            viewModel.deleteDiaryEntry(entry.id)
                            onShowMessage(R.string.diary_entry_deleted_toast)
                        }
                    )
                }
            }
        }
    }

    if (showNewEntrySheet) {
        NoteListenBottomSheet(
            onSave = { title, subtitle, format, note ->
                viewModel.noteManualListen(
                    title = title,
                    subtitle = subtitle,
                    format = format,
                    note = note
                )
                showNewEntrySheet = false
                onShowMessage(R.string.diary_entry_saved_toast)
            },
            onDismiss = { showNewEntrySheet = false }
        )
    }

    editingEntry?.let { entry ->
        NoteListenBottomSheet(
            initialTitle = entry.title,
            initialSubtitle = entry.subtitle,
            initialFormat = entry.format,
            initialNote = entry.note.orEmpty(),
            isEditingExisting = true,
            onSave = { _, _, format, note ->
                viewModel.updateDiaryEntry(entry.id, format, note)
                editingEntry = null
                onShowMessage(R.string.diary_entry_saved_toast)
            },
            onDismiss = { editingEntry = null }
        )
    }

    if (showWeeklyRecapSheet) {
        WeeklyRecapBottomSheet(
            summary = uiState.weeklyRecap,
            onSharePoster = { summary ->
                showWeeklyRecapSheet = false
                onShareWeeklyRecap(summary)
            },
            onDismiss = { showWeeklyRecapSheet = false }
        )
    }
}

@Composable
private fun DiaryEntryRow(
    entry: DiaryEntry,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = Cut33Theme.colors
    val spacing = Cut33Theme.spacing
    val context = LocalContext.current.cut33LocalizedContext()
    val activeLocale = context.cut33ActiveLocale()
    val dateLabel = remember(entry.loggedAtEpochMs, activeLocale) {
        Cut33LocaleHelper.formatShortDateTime(entry.loggedAtEpochMs, activeLocale)
    }

    val formatLabel = when (entry.format) {
        ListenFormat.DIGITAL -> context.getString(R.string.diary_format_digital)
        ListenFormat.VINYL -> context.getString(R.string.diary_format_vinyl)
        ListenFormat.CD -> context.getString(R.string.diary_format_cd)
        ListenFormat.LIVE_CONCERT -> context.getString(R.string.diary_format_live)
    }

    val formatIcon = when (entry.format) {
        ListenFormat.DIGITAL -> Cut33Icons.Play
        ListenFormat.VINYL -> Cut33Icons.Physical
        ListenFormat.CD -> Cut33Icons.DirectPress
        ListenFormat.LIVE_CONCERT -> Cut33Icons.LiveStage
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                enabled = entry.toPlayableItemOrNull() != null,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onOpen
            )
            .padding(horizontal = spacing.screenHorizontal, vertical = 10.dp)
            .testTag("diary_entry_${entry.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            Cut33Artwork(
                artworkUrl = entry.artworkUrl,
                streamType = entry.streamType,
                size = 56.dp,
                contentDescription = entry.title
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        painter = painterResource(id = formatIcon),
                        contentDescription = null,
                        tint = colors.accentBrass,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = stringResource(
                            id = R.string.dot_pair_format,
                            formatLabel.uppercase(activeLocale),
                            dateLabel
                        ),
                        style = Cut33Theme.typography.archiveMono,
                        color = colors.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(3.dp))

                Text(
                    text = entry.title,
                    style = Cut33Theme.typography.trackTitle,
                    color = colors.inkPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = entry.subtitle,
                    style = Cut33Theme.typography.bodyUI,
                    color = colors.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (entry.isFirstPressing) {
                    Spacer(modifier = Modifier.height(6.dp))
                    val stampText = if (entry.firstPressingNumber != null) {
                        stringResource(id = R.string.first_pressing_numbered_stamp, entry.firstPressingNumber)
                    } else {
                        stringResource(id = R.string.label_first_pressing).uppercase(activeLocale)
                    }
                    Row(
                        modifier = Modifier
                            .clip(Cut33Theme.shapes.control)
                            .background(colors.semanticHuman.copy(alpha = 0.14f))
                            .border(
                                width = 0.5.dp,
                                color = colors.semanticHuman.copy(alpha = 0.55f),
                                shape = Cut33Theme.shapes.control
                            )
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = Cut33Icons.FirstPressing),
                            contentDescription = null,
                            tint = colors.semanticHuman,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = stampText,
                            style = Cut33Theme.typography.archiveMono,
                            color = colors.semanticHuman
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Cut33IconButton(
                    onClick = onShare,
                    size = 48.dp,
                    modifier = Modifier.testTag("diary_share_${entry.id}")
                ) {
                    Icon(
                        painter = painterResource(id = Cut33Icons.ShareObi),
                        contentDescription = stringResource(id = R.string.action_share),
                        tint = colors.accentVermilion,
                        modifier = Modifier.size(17.dp)
                    )
                }
                Cut33IconButton(
                    onClick = onEdit,
                    size = 48.dp,
                    modifier = Modifier.testTag("diary_edit_${entry.id}")
                ) {
                    Icon(
                        painter = painterResource(id = Cut33Icons.Edit),
                        contentDescription = stringResource(id = R.string.diary_edit_note),
                        tint = colors.inkSecondary,
                        modifier = Modifier.size(17.dp)
                    )
                }
                Cut33IconButton(
                    onClick = onDelete,
                    size = 48.dp,
                    modifier = Modifier.testTag("diary_delete_${entry.id}")
                ) {
                    Icon(
                        painter = painterResource(id = Cut33Icons.Trash),
                        contentDescription = stringResource(id = R.string.action_delete),
                        tint = colors.inkMuted,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }

        if (!entry.note.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(id = R.string.editorial_quote_format, entry.note),
                style = Cut33Theme.typography.editorialBody.copy(fontStyle = FontStyle.Italic),
                color = colors.inkPrimary
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(thickness = 0.5.dp, color = colors.borderSubtle)
    }
}

private fun formatMonthHeading(rawYearMonth: String, locale: Locale): String {
    return runCatching {
        val ym = YearMonth.parse(rawYearMonth)
        val epochMs = ym.atDay(15).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        Cut33LocaleHelper.formatMonthYear(epochMs, locale)
    }.getOrDefault(rawYearMonth)
}
