package com.mascill.serialport.sample.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mascill.serialport.sample.R
import com.mascill.serialport.sample.ui.TerminalDirection
import com.mascill.serialport.sample.ui.TerminalLine
import com.mascill.serialport.sample.ui.theme.SampleUiTokens

/** Dark fill of the serial monitor. */
private val TERMINAL_BACKGROUND = Color(0xFF102422)

/** Title and action color on the serial monitor. */
private val TERMINAL_ACCENT = Color(0xFFB6EBE7)

/** Placeholder color when the serial monitor is empty. */
private val TERMINAL_EMPTY = Color(0xFF7AA8A4)

/** Received payload color on the serial monitor. */
private val TERMINAL_RX = Color(0xFFD7F5F1)

/** Sent payload color on the serial monitor. */
private val TERMINAL_TX = Color(0xFFFFD59A)

/** Compact height of the terminal title row. */
private val TERMINAL_HEADER_HEIGHT = 40.dp

/** Corner radius of the compact trash action. */
private val TERMINAL_CLEAR_CORNER = 8.dp

/** Touch target of the compact trash action. */
private val TERMINAL_CLEAR_TOUCH_SIZE = 32.dp

/** Drawn size of the trash icon. */
private val TERMINAL_CLEAR_ICON_SIZE = 20.dp

/**
 * Serial monitor for payloads written to and read from the open port.
 *
 * Auto-scrolls to the latest line. [onClear] also clears the send field, matching
 * the original sample.
 *
 * @param lines sent and received terminal lines, oldest first
 * @param onClear clears terminal and send input
 * @param modifier layout modifier from the parent pane
 */
@Composable
internal fun TerminalCard(
    lines: List<TerminalLine>,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    LaunchedEffect(lines.size, lines.lastOrNull()?.text) {
        scrollState.animateScrollTo(scrollState.maxValue)
    }

    Card(
        modifier = modifier,
        shape = RoundedCornerShape(SampleUiTokens.CARD_CORNER),
        colors = CardDefaults.cardColors(containerColor = TERMINAL_BACKGROUND),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            TerminalHeader(onClear = onClear)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = SampleUiTokens.SPACE_LG,
                        end = SampleUiTokens.SPACE_LG,
                        bottom = SampleUiTokens.SPACE_SM,
                    )
                    .verticalScroll(scrollState),
            ) {
                if (lines.isEmpty()) {
                    Text(
                        text = stringResource(R.string.terminal_empty),
                        color = TERMINAL_EMPTY,
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(SampleUiTokens.SPACE_XS)) {
                        lines.forEach { line ->
                            TerminalLineRow(line)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Compact title row for the serial monitor.
 *
 * Height stays at [TERMINAL_HEADER_HEIGHT] so the payload area keeps the
 * remaining card space. [onClear] runs when the trash icon is tapped.
 *
 * @param onClear clears terminal and send input
 */
@Composable
private fun TerminalHeader(onClear: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(TERMINAL_HEADER_HEIGHT)
            .padding(
                start = SampleUiTokens.SPACE_LG,
                end = SampleUiTokens.SPACE_SM,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.terminal_title),
            style = MaterialTheme.typography.titleSmall,
            color = TERMINAL_ACCENT,
            modifier = Modifier.weight(SampleUiTokens.FILL_WEIGHT),
        )
        Box(
            modifier = Modifier
                .size(TERMINAL_CLEAR_TOUCH_SIZE)
                .clip(RoundedCornerShape(TERMINAL_CLEAR_CORNER))
                .clickable(onClick = onClear, role = Role.Button),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Delete,
                contentDescription = stringResource(R.string.clear),
                tint = TERMINAL_ACCENT,
                modifier = Modifier.size(TERMINAL_CLEAR_ICON_SIZE),
            )
        }
    }
}

/**
 * One TX or RX row in the serial monitor.
 *
 * @param line formatted payload and its direction
 */
@Composable
private fun TerminalLineRow(line: TerminalLine) {
    val sent = line.direction == TerminalDirection.TX
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(SampleUiTokens.SPACE_SM),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = stringResource(if (sent) R.string.terminal_tx else R.string.terminal_rx),
            color = if (sent) TERMINAL_TX else TERMINAL_RX,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            text = line.text,
            color = if (sent) TERMINAL_TX else TERMINAL_RX,
            fontFamily = FontFamily.Monospace,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(SampleUiTokens.FILL_WEIGHT),
        )
    }
}
