package com.sonorastream.app.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sonorastream.app.R
import com.sonorastream.app.presentation.components.brand.Cut33Icons
import com.sonorastream.app.presentation.theme.Cut33Theme

/**
 * Etiqueta sobria de procedencia y atribución abierta (Audius Open Audio & Radio Browser).
 * Sin borde perimetral de 1 dp (Ley II).
 */
@Composable
fun LegalAttributionBanner(
    modifier: Modifier = Modifier,
    text: String = stringResource(id = R.string.legal_attribution)
) {
    val colors = Cut33Theme.colors

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(Cut33Theme.shapes.control)
            .background(colors.bgSurface1)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            painter = painterResource(id = Cut33Icons.DirectPress),
            contentDescription = null,
            tint = colors.semanticHuman,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = text,
            style = Cut33Theme.typography.bodyUI,
            color = colors.inkSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
