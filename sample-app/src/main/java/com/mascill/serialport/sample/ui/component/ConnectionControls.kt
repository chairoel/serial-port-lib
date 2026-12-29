package com.mascill.serialport.sample.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.mascill.serialport.sample.R
import com.mascill.serialport.sample.ui.SerialSampleUiState
import com.mascill.serialport.sample.ui.SerialSampleViewModel
import com.mascill.serialport.sample.ui.theme.SampleUiTokens

/** Connection-row weight of the port dropdown. */
private const val PORT_DROPDOWN_WEIGHT = 1.2f

/** Connection-row weight of the baud dropdown. */
private const val BAUD_DROPDOWN_WEIGHT = 0.8f

/**
 * Connection tab body with a pinned connect action.
 *
 * @param state current connection fields
 * @param viewModel handles dock, port, baud, and connect actions
 * @param fillHeight `true` when the tab pane has a bounded height
 */
@Composable
internal fun ConnectionTab(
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
            ConnectionSection(state = state, viewModel = viewModel)
        }
        ConnectionActionButton(
            connected = state.connected,
            onConnect = viewModel::connect,
            onDisconnect = viewModel::disconnect,
        )
    }
}

/**
 * Port, baud, dock, and connect controls.
 *
 * @param state current connection fields
 * @param viewModel handles dock, port, baud, and connect actions
 */
@Composable
private fun ConnectionSection(
    state: SerialSampleUiState,
    viewModel: SerialSampleViewModel,
) {
    val portEnabled = !state.connected && !state.dockMode
    Column(verticalArrangement = Arrangement.spacedBy(SampleUiTokens.SPACE_SM)) {
        SettingSwitchRow(
            title = stringResource(R.string.dock_model),
            checked = state.dockMode,
            enabled = !state.connected,
            onCheckedChange = viewModel::setDockMode,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(SampleUiTokens.SPACE_SM),
        ) {
            PortDropdown(
                ports = state.ports,
                selectedPort = state.selectedPort,
                loading = state.portsLoading,
                enabled = portEnabled,
                onSelect = viewModel::selectPort,
                modifier = Modifier.weight(PORT_DROPDOWN_WEIGHT),
            )
            BaudDropdown(
                baudRates = state.baudRates,
                selectedIndex = state.selectedBaudIndex,
                enabled = !state.connected,
                onSelect = viewModel::selectBaudIndex,
                modifier = Modifier.weight(BAUD_DROPDOWN_WEIGHT),
            )
        }
        CompactOutlinedTextField(
            value = state.manualPort,
            onValueChange = viewModel::updateManualPort,
            label = stringResource(R.string.manual_port),
            modifier = Modifier.fillMaxWidth(),
            enabled = portEnabled,
            placeholder = stringResource(R.string.manual_port_hint),
        )
    }
}

/**
 * Connect or disconnect action for the connection group.
 *
 * @param connected `true` when the port is open
 * @param onConnect opens the selected port
 * @param onDisconnect closes the open port
 */
@Composable
private fun ConnectionActionButton(
    connected: Boolean,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
) {
    if (connected) {
        OutlinedButton(
            onClick = onDisconnect,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.disconnect))
        }
    } else {
        Button(
            onClick = onConnect,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.connect))
        }
    }
}
