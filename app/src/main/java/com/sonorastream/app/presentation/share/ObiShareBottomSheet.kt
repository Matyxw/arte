package com.sonorastream.app.presentation.share

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sonorastream.app.R
import com.sonorastream.app.presentation.components.Cut33FilterChip
import com.sonorastream.app.presentation.components.Cut33PrimaryButton
import com.sonorastream.app.presentation.components.brand.Cut33Icons
import com.sonorastream.app.presentation.theme.Cut33Theme
import kotlinx.coroutines.launch

/**
 * Hoja de composición y previsualización en vivo de Tarjeta Obi v7.0,
 * Créditos Primera Tirada 9:16 y Resumen Semanal Top 6.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ObiShareBottomSheet(
    payload: ObiCardPayload,
    initialDarkTheme: Boolean,
    onDismiss: () -> Unit
) {
    val colors = Cut33Theme.colors
    val spacing = Cut33Theme.spacing
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val supportsAspectSwitch = payload.template == ObiCardTemplate.OBI_LISTENING_CARD
    var selectedAspect by rememberSaveable { mutableStateOf(ObiCardAspect.STORIES_9_16) }
    var selectedTheme by rememberSaveable {
        mutableStateOf(if (initialDarkTheme) ObiCardTheme.ROOM else ObiCardTheme.PAPER)
    }
    var customQuote by rememberSaveable(payload.catalogCode, payload.title) {
        mutableStateOf(payload.quote.orEmpty().take(140))
    }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isExporting by remember { mutableStateOf(false) }

    val effectiveAspect = if (supportsAspectSwitch) selectedAspect else ObiCardAspect.STORIES_9_16
    val activePayload = remember(payload, customQuote) {
        payload.copy(quote = customQuote.trim().take(140).takeIf { it.isNotEmpty() })
    }

    LaunchedEffect(activePayload, effectiveAspect, selectedTheme) {
        previewBitmap = ObiCardGenerator.renderBitmap(
            context = context,
            payload = activePayload,
            aspect = effectiveAspect,
            theme = selectedTheme
        )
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
                .testTag("obi_share_bottom_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(id = R.string.obi_share_title),
                style = Cut33Theme.typography.sectionTitle,
                color = colors.inkPrimary
            )

            // Previsualización fiel de la lámina
            Box(
                modifier = Modifier
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                val ratio = effectiveAspect.widthPx.toFloat() / effectiveAspect.heightPx.toFloat()
                Box(
                    modifier = Modifier
                        .widthIn(max = 210.dp)
                        .fillMaxWidth()
                        .aspectRatio(ratio)
                        .background(colors.bgSurface1)
                        .border(0.5.dp, colors.artworkGuardBorder),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = previewBitmap
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = payload.title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Text(
                            text = stringResource(id = R.string.obi_rendering_label),
                            style = Cut33Theme.typography.archiveMono,
                            color = colors.inkMuted
                        )
                    }
                }
            }

            if (supportsAspectSwitch) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Cut33FilterChip(
                        label = stringResource(id = R.string.obi_aspect_stories),
                        selected = selectedAspect == ObiCardAspect.STORIES_9_16,
                        onClick = { selectedAspect = ObiCardAspect.STORIES_9_16 },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("obi_aspect_9_16")
                    )
                    Cut33FilterChip(
                        label = stringResource(id = R.string.obi_aspect_feed),
                        selected = selectedAspect == ObiCardAspect.FEED_4_5,
                        onClick = { selectedAspect = ObiCardAspect.FEED_4_5 },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("obi_aspect_4_5")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Cut33FilterChip(
                    label = stringResource(id = R.string.obi_theme_room),
                    selected = selectedTheme == ObiCardTheme.ROOM,
                    onClick = { selectedTheme = ObiCardTheme.ROOM },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("obi_theme_room")
                )
                Cut33FilterChip(
                    label = stringResource(id = R.string.obi_theme_paper),
                    selected = selectedTheme == ObiCardTheme.PAPER,
                    onClick = { selectedTheme = ObiCardTheme.PAPER },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("obi_theme_paper")
                )
            }

            if (payload.template != ObiCardTemplate.WEEKLY_RECAP_TOP_6) {
                OutlinedTextField(
                    value = customQuote,
                    onValueChange = { if (it.length <= 140) customQuote = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("obi_quote_input"),
                    maxLines = 3,
                    textStyle = Cut33Theme.typography.editorialBody,
                    shape = Cut33Theme.shapes.control,
                    label = {
                        Text(
                            text = stringResource(id = R.string.obi_note_label),
                            style = Cut33Theme.typography.labelUI
                        )
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = colors.bgSurface2,
                        unfocusedContainerColor = colors.bgSurface2,
                        focusedTextColor = colors.inkPrimary,
                        unfocusedTextColor = colors.inkPrimary,
                        focusedLabelColor = colors.accentVermilion,
                        unfocusedLabelColor = colors.inkMuted,
                        cursorColor = colors.accentVermilion,
                        focusedBorderColor = colors.borderStrong,
                        unfocusedBorderColor = Color.Transparent
                    )
                )
            }

            Cut33PrimaryButton(
                enabled = !isExporting,
                onClick = {
                    isExporting = true
                    scope.launch {
                        val uri = runCatching {
                            ObiCardGenerator.renderAndCreateShareUri(
                                context = context,
                                payload = activePayload,
                                aspect = effectiveAspect,
                                theme = selectedTheme
                            )
                        }.getOrNull()
                        isExporting = false
                        if (uri != null) {
                            ObiCardGenerator.launchShareImageIntent(context, uri)
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("obi_share_image_cta")
            ) {
                Icon(
                    painter = painterResource(id = Cut33Icons.ShareObi),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stringResource(id = R.string.obi_share_image_cta),
                    style = Cut33Theme.typography.trackTitle
                )
            }

            val sourceItem = payload.sourceItem
            if (sourceItem != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = spacing.minTouchTarget)
                        .clip(Cut33Theme.shapes.control)
                        .background(colors.bgSurface2)
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .let { mod ->
                            mod
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Cut33FilterChip(
                        label = stringResource(id = R.string.obi_share_link_cta),
                        selected = false,
                        iconRes = Cut33Icons.Export,
                        onClick = {
                            ObiCardGenerator.launchShareWebLinkIntent(context, sourceItem)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("obi_share_link_cta")
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}
