package com.mascill.serialport.sample.ui.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mascill.serialport.sample.R
import com.mascill.serialport.sample.ui.SerialSampleUiState
import com.mascill.serialport.sample.ui.theme.SampleUiTokens

/** Vertical padding inside the hardware serial card. */
private val HARDWARE_SERIAL_VERTICAL_PADDING = 6.dp

/** Alpha of the hardware serial card fill. */
private const val HARDWARE_SERIAL_CARD_ALPHA = 0.55f

/** Maximum lines shown for a single-line serial value. */
private const val SINGLE_LINE_MAX_LINES = 1

/**
 * Card that shows the device hardware serial with copy and refresh actions.
 *
 * @param state current serial fields
 * @param onCopy copies [SerialSampleUiState.hardwareSerial] when available
 * @param onRefresh reloads the serial from [com.mascill.serialport.DeviceInfo]
 */
@Composable
internal fun HardwareSerialCard(
    state: SerialSampleUiState,
    onCopy: () -> Unit,
    onRefresh: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(
                alpha = HARDWARE_SERIAL_CARD_ALPHA,
            ),
        ),
        shape = RoundedCornerShape(SampleUiTokens.CARD_CORNER),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = SampleUiTokens.SPACE_LG,
                    vertical = HARDWARE_SERIAL_VERTICAL_PADDING,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(SampleUiTokens.FILL_WEIGHT)) {
                Text(
                    text = stringResource(R.string.hardware_serial_title),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = state.hardwareSerial,
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = SINGLE_LINE_MAX_LINES,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (state.hardwareSerialSource.isNotBlank()) {
                        Spacer(modifier = Modifier.width(SampleUiTokens.SPACE_MD))
                        Text(
                            text = state.hardwareSerialSource,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = SINGLE_LINE_MAX_LINES,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            FilledTonalIconButton(
                onClick = onCopy,
                enabled = state.canCopySerial,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_copy),
                    contentDescription = stringResource(R.string.hardware_serial_copy),
                )
            }
            Spacer(modifier = Modifier.width(SampleUiTokens.SPACE_XS))
            FilledTonalIconButton(
                onClick = onRefresh,
                enabled = !state.serialLoading,
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = stringResource(R.string.hardware_serial_refresh),
                )
            }
        }
    }
}
