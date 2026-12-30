package com.mascill.serialport.sample.ui.component

import androidx.compose.foundation.background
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mascill.serialport.sample.R
import com.mascill.serialport.sample.ui.TerminalDirection
import com.mascill.serialport.sample.ui.TerminalFilter
import com.mascill.serialport.sample.ui.TerminalLine
import com.mascill.serialport.sample.ui.matching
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

/** Corner radius of one All/TX/RX filter chip. */
private val TERMINAL_FILTER_CORNER = 8.dp

/** Horizontal padding inside one filter chip. */
private val TERMINAL_FILTER_HORIZONTAL_PADDING = 8.dp

/** Vertical padding inside one filter chip. */
private val TERMINAL_FILTER_VERTICAL_PADDING = 4.dp

/** Fill alpha of the selected filter chip. */
private const val TERMINAL_FILTER_SELECTED_ALPHA = 0.22f

/** Text alpha of an unselected filter chip. */
private const val TERMINAL_FILTER_IDLE_ALPHA = 0.72f

/** Each terminal payload stays on one line and scrolls horizontally. */
private const val TERMINAL_LINE_MAX_LINES = 1

/**
 * Serial monitor for payloads written to and read from the open port.
 *
 * Auto-scrolls to the latest visible line. Long rows stay on one line and can
 * be scrolled horizontally. The header can show every row, only TX, or only RX.
 * [onClear] also clears the send field, matching the original sample, and does
 * not reset the current filter.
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
    var filterName by rememberSaveable { mutableStateOf(TerminalFilter.ALL.name) }
    val filter = TerminalFilter.valueOf(filterName)
    val visibleLines = lines.matching(filter)
    val verticalScrollState = rememberScrollState()
    val horizontalScrollState = rememberScrollState()
    LaunchedEffect(visibleLines.size, visibleLines.lastOrNull()?.text, filterName) {
        verticalScrollState.animateScrollTo(verticalScrollState.maxValue)
    }

    Card(
        modifier = modifier,
        shape = RoundedCornerShape(SampleUiTokens.CARD_CORNER),
        colors = CardDefaults.cardColors(containerColor = TERMINAL_BACKGROUND),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            TerminalHeader(
                filter = filter,
                onFilterChange = { filterName = it.name },
                onClear = onClear,
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = SampleUiTokens.SPACE_LG,
                        end = SampleUiTokens.SPACE_LG,
                        bottom = SampleUiTokens.SPACE_SM,
                    )
                    .verticalScroll(verticalScrollState),
            ) {
                if (visibleLines.isEmpty()) {
                    Text(
                        text = stringResource(emptyMessageRes(lines.isEmpty(), filter)),
                        color = TERMINAL_EMPTY,
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else {
                    Column(
                        modifier = Modifier.horizontalScroll(horizontalScrollState),
                        verticalArrangement = Arrangement.spacedBy(SampleUiTokens.SPACE_XS),
                    ) {
                        visibleLines.forEach { line ->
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
 * remaining card space. [onFilterChange] switches All, TX, or RX. [onClear]
 * runs when the trash icon is tapped.
 *
 * @param filter currently visible direction
 * @param onFilterChange called with the newly selected filter
 * @param onClear clears terminal and send input
 */
@Composable
private fun TerminalHeader(
    filter: TerminalFilter,
    onFilterChange: (TerminalFilter) -> Unit,
    onClear: () -> Unit,
) {
    val filterDescription = stringResource(R.string.terminal_filter)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(TERMINAL_HEADER_HEIGHT)
            .padding(
                start = SampleUiTokens.SPACE_LG,
                end = SampleUiTokens.SPACE_SM,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SampleUiTokens.SPACE_XS),
    ) {
        Text(
            text = stringResource(R.string.terminal_title),
            style = MaterialTheme.typography.titleSmall,
            color = TERMINAL_ACCENT,
            modifier = Modifier.weight(SampleUiTokens.FILL_WEIGHT),
        )
        Row(
            modifier = Modifier.semantics { contentDescription = filterDescription },
            horizontalArrangement = Arrangement.spacedBy(SampleUiTokens.SPACE_XS),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TerminalFilterChip(
                label = stringResource(R.string.terminal_filter_all),
                selected = filter == TerminalFilter.ALL,
                selectedColor = TERMINAL_ACCENT,
                onClick = { onFilterChange(TerminalFilter.ALL) },
            )
            TerminalFilterChip(
                label = stringResource(R.string.terminal_tx),
                selected = filter == TerminalFilter.TX,
                selectedColor = TERMINAL_TX,
                onClick = { onFilterChange(TerminalFilter.TX) },
            )
            TerminalFilterChip(
                label = stringResource(R.string.terminal_rx),
                selected = filter == TerminalFilter.RX,
                selectedColor = TERMINAL_RX,
                onClick = { onFilterChange(TerminalFilter.RX) },
            )
        }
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
 * One compact All, TX, or RX choice in the serial-monitor header.
 *
 * @param label chip text
 * @param selected `true` when this chip is the active filter
 * @param selectedColor text and fill color used while [selected] is `true`
 * @param onClick selects this filter
 */
@Composable
private fun TerminalFilterChip(
    label: String,
    selected: Boolean,
    selectedColor: Color,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(TERMINAL_FILTER_CORNER)
    Text(
        text = label,
        color = if (selected) selectedColor else TERMINAL_ACCENT.copy(alpha = TERMINAL_FILTER_IDLE_ALPHA),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        modifier = Modifier
            .clip(shape)
            .background(
                if (selected) {
                    selectedColor.copy(alpha = TERMINAL_FILTER_SELECTED_ALPHA)
                } else {
                    Color.Transparent
                },
            )
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.Tab,
            )
            .padding(
                horizontal = TERMINAL_FILTER_HORIZONTAL_PADDING,
                vertical = TERMINAL_FILTER_VERTICAL_PADDING,
            ),
    )
}

/**
 * Placeholder text for an empty monitor or an empty filtered view.
 *
 * @param noLines `true` when the monitor has no stored rows
 * @param filter currently visible direction
 * @return string resource for the placeholder
 */
private fun emptyMessageRes(noLines: Boolean, filter: TerminalFilter): Int = when {
    noLines || filter == TerminalFilter.ALL -> R.string.terminal_empty
    filter == TerminalFilter.TX -> R.string.terminal_empty_tx
    else -> R.string.terminal_empty_rx
}

/**
 * One TX or RX row in the serial monitor.
 *
 * The payload stays on a single line so a long row can be read with the
 * terminal's horizontal scroll.
 *
 * @param line formatted payload and its direction
 */
@Composable
private fun TerminalLineRow(line: TerminalLine) {
    val sent = line.direction == TerminalDirection.TX
    Row(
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
            maxLines = TERMINAL_LINE_MAX_LINES,
            softWrap = false,
        )
    }
}
