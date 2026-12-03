package com.sonorastream.app.presentation.diary

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sonorastream.app.R
import com.sonorastream.app.domain.model.ListenFormat
import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.presentation.components.Cut33FilterChip
import com.sonorastream.app.presentation.components.Cut33PrimaryButton
import com.sonorastream.app.presentation.components.brand.Cut33Icons
import com.sonorastream.app.presentation.theme.Cut33Theme

/**
 * Hoja modal "Anotar escucha" (CUT 33 v7.0 §7.2):
 * Permite registrar explícitamente escuchas en Digital, Vinilo, CD o En vivo,
 * o editar una entrada existente del Diario.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NoteListenBottomSheet(
    initialTitle: String = "",
    initialSubtitle: String = "",
    initialFormat: ListenFormat = ListenFormat.DIGITAL,
    initialNote: String = "",
    isEditingExisting: Boolean = false,
    sourceItem: PlayableItem? = null,
    onSave: (title: String, subtitle: String, format: ListenFormat, note: String?) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = Cut33Theme.colors
    val spacing = Cut33Theme.spacing
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var title by rememberSaveable(initialTitle) { mutableStateOf(initialTitle) }
    var subtitle by rememberSaveable(initialSubtitle) { mutableStateOf(initialSubtitle) }
    var format by rememberSaveable(initialFormat) { mutableStateOf(initialFormat) }
    var note by rememberSaveable(initialNote) { mutableStateOf(initialNote.take(140)) }

    val canSave = if (isEditingExisting) {
        true
    } else {
        title.trim().isNotEmpty() && subtitle.trim().isNotEmpty()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = {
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
        },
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
                .padding(bottom = 20.dp)
                .testTag("note_listen_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(
                    id = if (isEditingExisting) R.string.diary_edit_note else R.string.action_note_listen
                ),
                style = Cut33Theme.typography.sectionTitle,
                color = colors.inkPrimary
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Cut33FilterChip(
                    label = stringResource(id = R.string.diary_format_digital),
                    selected = format == ListenFormat.DIGITAL,
                    iconRes = Cut33Icons.Play,
                    onClick = { format = ListenFormat.DIGITAL },
                    modifier = Modifier.testTag("format_chip_digital")
                )
                Cut33FilterChip(
                    label = stringResource(id = R.string.diary_format_vinyl),
                    selected = format == ListenFormat.VINYL,
                    iconRes = Cut33Icons.Physical,
                    onClick = { format = ListenFormat.VINYL },
                    modifier = Modifier.testTag("format_chip_vinyl")
                )
                Cut33FilterChip(
                    label = stringResource(id = R.string.diary_format_cd),
                    selected = format == ListenFormat.CD,
                    iconRes = Cut33Icons.DirectPress,
                    onClick = { format = ListenFormat.CD },
                    modifier = Modifier.testTag("format_chip_cd")
                )
                Cut33FilterChip(
                    label = stringResource(id = R.string.diary_format_live),
                    selected = format == ListenFormat.LIVE_CONCERT,
                    iconRes = Cut33Icons.LiveStage,
                    onClick = { format = ListenFormat.LIVE_CONCERT },
                    modifier = Modifier.testTag("format_chip_live")
                )
            }

            if (!isEditingExisting) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    enabled = sourceItem == null,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("note_listen_title_input"),
                    textStyle = Cut33Theme.typography.bodyUI,
                    shape = Cut33Theme.shapes.control,
                    label = {
                        Text(
                            text = stringResource(id = R.string.diary_entry_title_hint),
                            style = Cut33Theme.typography.labelUI
                        )
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = colors.bgSurface2,
                        unfocusedContainerColor = colors.bgSurface2,
                        disabledContainerColor = colors.bgSurface1,
                        focusedTextColor = colors.inkPrimary,
                        unfocusedTextColor = colors.inkPrimary,
                        disabledTextColor = colors.inkSecondary,
                        cursorColor = colors.accentVermilion,
                        focusedBorderColor = colors.borderStrong,
                        unfocusedBorderColor = Color.Transparent
                    )
                )

                OutlinedTextField(
                    value = subtitle,
                    onValueChange = { subtitle = it },
                    enabled = sourceItem == null,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("note_listen_artist_input"),
                    textStyle = Cut33Theme.typography.bodyUI,
                    shape = Cut33Theme.shapes.control,
                    label = {
                        Text(
                            text = stringResource(id = R.string.diary_entry_artist_hint),
                            style = Cut33Theme.typography.labelUI
                        )
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = colors.bgSurface2,
                        unfocusedContainerColor = colors.bgSurface2,
                        disabledContainerColor = colors.bgSurface1,
                        focusedTextColor = colors.inkPrimary,
                        unfocusedTextColor = colors.inkPrimary,
                        disabledTextColor = colors.inkSecondary,
                        cursorColor = colors.accentVermilion,
                        focusedBorderColor = colors.borderStrong,
                        unfocusedBorderColor = Color.Transparent
                    )
                )
            }

            OutlinedTextField(
                value = note,
                onValueChange = { if (it.length <= 140) note = it },
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("note_listen_note_input"),
                textStyle = Cut33Theme.typography.editorialBody,
                shape = Cut33Theme.shapes.control,
                label = {
                    Text(
                        text = stringResource(id = R.string.diary_entry_note_hint),
                        style = Cut33Theme.typography.labelUI
                    )
                },
                supportingText = {
                    Text(
                        text = "${note.length}/140",
                        style = Cut33Theme.typography.archiveMono,
                        color = colors.inkMuted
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

            Cut33PrimaryButton(
                enabled = canSave,
                onClick = {
                    onSave(
                        title.trim(),
                        subtitle.trim(),
                        format,
                        note.trim().take(140).takeIf { it.isNotEmpty() }
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("note_listen_save_button")
            ) {
                Text(
                    text = stringResource(id = R.string.diary_entry_save),
                    style = Cut33Theme.typography.trackTitle
                )
            }
        }
    }
}
