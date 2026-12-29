package com.mascill.serialport.sample.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = SampleUiTokens.SPACE_LG,
                        end = SampleUiTokens.SPACE_SM,
                        top = SampleUiTokens.SPACE_SM,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.terminal_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = TERMINAL_ACCENT,
                    modifier = Modifier.weight(SampleUiTokens.FILL_WEIGHT),
                )
                TextButton(onClick = onClear) {
                    Text(stringResource(R.string.clear), color = TERMINAL_ACCENT)
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        horizontal = SampleUiTokens.SPACE_LG,
                        vertical = SampleUiTokens.SPACE_SM,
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
