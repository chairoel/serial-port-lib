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
import com.mascill.serialport.BaudRate
import com.mascill.serialport.sample.R

/**
 * Read-only dropdown of supported baud rates.
 *
 * @param baudRates speeds in bits per second
 * @param selectedIndex index into [baudRates]
 * @param enabled `false` while connected
 * @param onSelect called with the chosen index
 * @param modifier layout modifier, typically a row weight
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BaudDropdown(
    baudRates: List<Int>,
    selectedIndex: Int,
    enabled: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val expanded = remember { mutableStateOf(false) }
    val selected = baudRates.getOrElse(selectedIndex) { _ -> BaudRate.B115200.bps }.toString()
    ExposedDropdownMenuBox(
        expanded = expanded.value,
        onExpandedChange = { if (enabled) expanded.value = it },
        modifier = modifier,
    ) {
        CompactOutlinedTextField(
            value = selected,
            onValueChange = {},
            label = stringResource(R.string.baud_rate),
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
            baudRates.forEachIndexed { index, bps ->
                DropdownMenuItem(
                    text = { Text(bps.toString()) },
                    onClick = {
                        onSelect(index)
                        expanded.value = false
                    },
                )
            }
        }
    }
}
