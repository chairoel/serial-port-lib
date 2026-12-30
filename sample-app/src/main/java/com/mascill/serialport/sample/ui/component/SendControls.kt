package com.mascill.serialport.sample.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import com.mascill.serialport.sample.R
import com.mascill.serialport.sample.ui.SerialSampleUiState
import com.mascill.serialport.sample.ui.SerialSampleViewModel
import com.mascill.serialport.sample.ui.theme.SampleUiTokens

/**
 * Send tab body with a pinned send or stop action.
 *
 * @param state current send fields
 * @param viewModel handles payload, interval, loop, and send actions
 * @param fillHeight `true` when the tab pane has a bounded height
 */
@Composable
internal fun SendTab(
    state: SerialSampleUiState,
    viewModel: SerialSampleViewModel,
    fillHeight: Boolean,
) {
    Column(
        modifier = if (fillHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(SampleUiTokens.SPACE_SM),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (fillHeight) Modifier.weight(SampleUiTokens.FILL_WEIGHT) else Modifier)
                .then(if (fillHeight) Modifier.verticalScroll(rememberScrollState()) else Modifier),
        ) {
            SendSection(state = state, viewModel = viewModel)
        }
        SendActionButton(
            canSend = state.canSend,
            loopSending = state.loopSending,
            onSend = viewModel::send,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * Payload, repeat-send, and interval controls.
 *
 * The loop-send switch sits beside the interval field, with its title above
 * the switch.
 *
 * @param state current send fields
 * @param viewModel handles payload, interval, loop, and send actions
 */
@Composable
private fun SendSection(
    state: SerialSampleUiState,
    viewModel: SerialSampleViewModel,
) {
    Column(verticalArrangement = Arrangement.spacedBy(SampleUiTokens.SPACE_SM)) {
        CompactOutlinedTextField(
            value = state.sendText,
            onValueChange = viewModel::updateSendText,
            label = stringResource(R.string.payload_label),
            modifier = Modifier.fillMaxWidth(),
            placeholder = stringResource(R.string.send_payload),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(SampleUiTokens.SPACE_SM),
        ) {
            CompactOutlinedTextField(
                value = state.sendIntervalMs,
                onValueChange = viewModel::updateSendInterval,
                label = stringResource(R.string.interval_label),
                modifier = Modifier.weight(SampleUiTokens.FILL_WEIGHT),
                enabled = state.loopSendEnabled,
                placeholder = stringResource(R.string.interval_label),
                suffix = {
                    Text(
                        text = stringResource(R.string.millsecond),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(SampleUiTokens.SPACE_XS),
            ) {
                Text(
                    text = stringResource(R.string.loop_send),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium,
                )
                Switch(
                    checked = state.loopSendEnabled,
                    onCheckedChange = viewModel::setLoopSendEnabled,
                )
            }
        }
    }
}

/**
 * Starts a one-shot or repeated send, or stops a running loop.
 *
 * Send stays disabled until [canSend] is `true`. Stop stays enabled while a
 * loop is running so the user can halt writes even if the payload is cleared.
 *
 * @param canSend `true` when the port is open and the payload is not empty
 * @param loopSending `true` while repeated send is running
 * @param onSend starts, repeats, or stops sending
 * @param modifier layout modifier from the parent row or column
 */
@Composable
private fun SendActionButton(
    canSend: Boolean,
    loopSending: Boolean,
    onSend: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (loopSending) {
        OutlinedButton(
            onClick = onSend,
            modifier = modifier,
        ) {
            Text(stringResource(R.string.stop_send))
        }
    } else {
        Button(
            onClick = onSend,
            enabled = canSend,
            modifier = modifier,
        ) {
            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
            Spacer(modifier = Modifier.width(SampleUiTokens.SPACE_SM))
            Text(stringResource(R.string.send))
        }
    }
}
