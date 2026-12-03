package com.sonorastream.app.presentation.diary

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sonorastream.app.R
import com.sonorastream.app.domain.model.StreamType
import com.sonorastream.app.domain.model.WeeklyRecapSummary
import com.sonorastream.app.presentation.components.Cut33Artwork
import com.sonorastream.app.presentation.components.Cut33PrimaryButton
import com.sonorastream.app.presentation.components.EmptyStateView
import com.sonorastream.app.presentation.components.brand.Cut33Icons
import com.sonorastream.app.presentation.theme.Cut33Theme

/**
 * Hoja de Resumen Semanal Top 6 (últimos 7 días de Room: Diario + telemetría verificada).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeeklyRecapBottomSheet(
    summary: WeeklyRecapSummary?,
    onSharePoster: (WeeklyRecapSummary) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = Cut33Theme.colors
    val spacing = Cut33Theme.spacing
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
                .testTag("weekly_recap_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(id = R.string.weekly_recap_title),
                style = Cut33Theme.typography.sectionTitle,
                color = colors.inkPrimary
            )
            Text(
                text = stringResource(id = R.string.weekly_recap_subtitle),
                style = Cut33Theme.typography.bodyUI,
                color = colors.inkSecondary
            )

            if (summary == null || summary.items.isEmpty()) {
                EmptyStateView(
                    iconRes = Cut33Icons.Recap,
                    title = stringResource(id = R.string.weekly_recap_title),
                    description = stringResource(id = R.string.weekly_recap_empty)
                )
            } else {
                val rows = summary.items.take(6).chunked(2)
                rows.forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        pair.forEach { item ->
                            Column(modifier = Modifier.weight(1f)) {
                                Cut33Artwork(
                                    artworkUrl = item.artworkUrl,
                                    streamType = StreamType.ON_DEMAND_TRACK,
                                    size = null,
                                    contentDescription = item.title
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = item.title,
                                    style = Cut33Theme.typography.trackTitle,
                                    color = colors.inkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stringResource(
                                        id = R.string.weekly_recap_item_count_subtitle,
                                        item.listenCount,
                                        item.subtitle
                                    ),
                                    style = Cut33Theme.typography.archiveMono,
                                    color = colors.inkMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Cut33PrimaryButton(
                    onClick = { onSharePoster(summary) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("weekly_recap_share_button")
                ) {
                    Icon(
                        painter = painterResource(id = Cut33Icons.ShareObi),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(id = R.string.weekly_recap_share_cta),
                        style = Cut33Theme.typography.trackTitle
                    )
                }
            }
        }
    }
}
