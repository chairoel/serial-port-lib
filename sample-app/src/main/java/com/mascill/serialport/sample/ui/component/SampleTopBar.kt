package com.mascill.serialport.sample.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mascill.serialport.sample.R
import com.mascill.serialport.sample.ui.theme.SampleUiTokens

/** Horizontal padding inside the connection chip. */
private val CHIP_HORIZONTAL_PADDING = 10.dp

/** Vertical padding inside the connection chip. */
private val CHIP_VERTICAL_PADDING = 6.dp

/** Diameter of the connected/disconnected status dot. */
private val CHIP_DOT_SIZE = 8.dp

/** Percent corner used to make the connection chip a pill. */
private const val CHIP_CORNER_PERCENT = 50

/** Status-dot color while a serial session is open. */
private val CONNECTED_CHIP = Color(0xFF1B8A5A)

/**
 * Top bar with the sample title, connection chip, and Classic UI action.
 *
 * @param connected `true` when a serial session is open
 * @param portName open port name, shown when [connected] is `true`
 * @param onOpenClassic opens the original XML [com.mascill.serialport.sample.ClassicMainActivity]
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SampleTopBar(
    connected: Boolean,
    portName: String?,
    onOpenClassic: () -> Unit,
) {
    TopAppBar(
        title = {
            Column {
                Text(
                    text = stringResource(R.string.screen_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = stringResource(R.string.com),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        actions = {
            ConnectionChip(connected = connected, portName = portName)
            TextButton(onClick = onOpenClassic) {
                Text(stringResource(R.string.classic_ui))
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
    )
}

/**
 * Compact connected/disconnected indicator for the top bar.
 *
 * @param connected `true` when a serial session is open
 * @param portName open port name, shown when [connected] is `true`
 */
@Composable
private fun ConnectionChip(connected: Boolean, portName: String?) {
    val color = if (connected) CONNECTED_CHIP else MaterialTheme.colorScheme.outline
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(CHIP_CORNER_PERCENT))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(
                horizontal = CHIP_HORIZONTAL_PADDING,
                vertical = CHIP_VERTICAL_PADDING,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SampleUiTokens.SPACE_SM),
    ) {
        Box(
            modifier = Modifier
                .size(CHIP_DOT_SIZE)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = if (connected) {
                portName ?: stringResource(R.string.status_connected)
            } else {
                stringResource(R.string.status_disconnected)
            },
            style = MaterialTheme.typography.labelLarge,
        )
    }
}
