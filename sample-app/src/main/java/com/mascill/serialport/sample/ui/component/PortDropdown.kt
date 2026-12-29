package com.mascill.serialport.sample.ui.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.mascill.serialport.sample.R

/**
 * Read-only dropdown of detected serial ports.
 *
 * @param ports available node names
 * @param selectedPort currently selected name, or `null`
 * @param loading `true` while the scan is running
 * @param enabled `false` while connected or in dock mode
 * @param onSelect called with the chosen port name
 * @param modifier layout modifier, typically a row weight
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PortDropdown(
    ports: List<String>,
    selectedPort: String?,
    loading: Boolean,
    enabled: Boolean,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val expanded = remember { mutableStateOf(false) }
    val label = when {
        loading -> stringResource(R.string.ports_loading)
        selectedPort != null -> selectedPort
        ports.isEmpty() -> stringResource(R.string.no_ports)
        else -> stringResource(R.string.select_port)
    }
    ExposedDropdownMenuBox(
        expanded = expanded.value,
        onExpandedChange = { if (enabled && ports.isNotEmpty()) expanded.value = it },
        modifier = modifier,
    ) {
        CompactOutlinedTextField(
            value = label,
            onValueChange = {},
            label = stringResource(R.string.port_label),
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled)
                .fillMaxWidth(),
            readOnly = true,
            enabled = enabled,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded.value) },
        )
        ExposedDropdownMenu(
            expanded = expanded.value,
            onDismissRequest = { expanded.value = false },
        ) {
            ports.forEach { port ->
                DropdownMenuItem(
                    text = { Text(port) },
                    onClick = {
                        onSelect(port)
                        expanded.value = false
                    },
                )
            }
        }
    }
}
