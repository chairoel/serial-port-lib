package com.mascill.serialport.sample.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mascill.serialport.sample.R

/** Visual height of compact single-line inputs, below the Material 3 default of 56.dp. */
private val CompactTextFieldHeight = 40.dp

/** Inner padding that keeps compact fields readable without restoring the default height. */
private val CompactTextFieldPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)

/**
 * Modern Material 3 layout for the serial sample.
 *
 * Shows the hardware serial, a live terminal, and connection controls. Uses a
 * two-pane layout on wide screens and a stacked layout on narrow screens.
 *
 * @param viewModel screen state and serial actions
 * @param onOpenClassic opens the original XML [com.mascill.serialport.sample.ClassicMainActivity]
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SerialSampleScreen(
    viewModel: SerialSampleViewModel,
    onOpenClassic: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val copiedMessage = stringResource(R.string.hardware_serial_copied)

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    Scaffold(
        topBar = {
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
                    ConnectionChip(connected = state.connected, portName = state.connectedPort)
                    TextButton(onClick = onOpenClassic) {
                        Text(stringResource(R.string.classic_ui))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 4.dp),
        ) {
            val wide = maxWidth >= 720.dp
            Column(modifier = Modifier.fillMaxSize()) {
                HardwareSerialCard(
                    state = state,
                    onCopy = {
                        copySerial(context, state.hardwareSerial)
                        scope.launch { snackbarHostState.showSnackbar(copiedMessage) }
                    },
                    onRefresh = viewModel::loadHardwareSerial,
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (wide) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TerminalCard(
                            receivedText = state.receivedText,
                            onClear = viewModel::clearIo,
                            modifier = Modifier
                                .weight(1.15f)
                                .fillMaxHeight(),
                        )
                        ControlsCard(
                            state = state,
                            viewModel = viewModel,
                            modifier = Modifier
                                .weight(0.85f)
                                .fillMaxHeight(),
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TerminalCard(
                            receivedText = state.receivedText,
                            onClear = viewModel::clearIo,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(240.dp),
                        )
                        ControlsCard(
                            state = state,
                            viewModel = viewModel,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Compact connected/disconnected indicator for the top bar.
 *
 * @param connected `true` when a serial session is open
 * @param portName open port name, shown when [connected] is `true`
 */
@Composable
private fun ConnectionChip(connected: Boolean, portName: String?) {
    val color = if (connected) Color(0xFF1B8A5A) else MaterialTheme.colorScheme.outline
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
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

/**
 * Card that shows the device hardware serial with copy and refresh actions.
 *
 * @param state current serial fields
 * @param onCopy copies [SerialSampleUiState.hardwareSerial] when available
 * @param onRefresh reloads the serial from [com.mascill.serialport.DeviceInfo]
 */
@Composable
private fun HardwareSerialCard(
    state: SerialSampleUiState,
    onCopy: () -> Unit,
    onRefresh: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        ),
        shape = RoundedCornerShape(20.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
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
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (state.hardwareSerialSource.isNotBlank()) {
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = state.hardwareSerialSource,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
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
            Spacer(modifier = Modifier.width(4.dp))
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

/**
 * Incoming serial monitor.
 *
 * Auto-scrolls to the latest text. [onClear] also clears the send field, matching
 * the original sample.
 *
 * @param receivedText accumulated payload text
 * @param onClear clears terminal and send input
 * @param modifier layout modifier from the parent pane
 */
@Composable
private fun TerminalCard(
    receivedText: String,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    LaunchedEffect(receivedText) {
        scrollState.animateScrollTo(scrollState.maxValue)
    }

    Card(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF102422)),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.received_data),
                    style = MaterialTheme.typography.titleSmall,
                    color = Color(0xFFB6EBE7),
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onClear) {
                    Text(stringResource(R.string.clear), color = Color(0xFFB6EBE7))
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .verticalScroll(scrollState),
            ) {
                Text(
                    text = receivedText.ifBlank { stringResource(R.string.terminal_empty) },
                    color = if (receivedText.isBlank()) Color(0xFF7AA8A4) else Color(0xFFD7F5F1),
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

/**
 * Connection settings and send form.
 *
 * @param state current control values
 * @param viewModel handles port, baud, connect, and send actions
 * @param modifier layout modifier from the parent pane
 */
@Composable
private fun ControlsCard(
    state: SerialSampleUiState,
    viewModel: SerialSampleViewModel,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val boundedHeight = constraints.hasBoundedHeight
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (boundedHeight) Modifier.fillMaxHeight() else Modifier)
                    .padding(10.dp),
            ) {
            Column(
                modifier = Modifier
                    .then(if (boundedHeight) Modifier.weight(1f) else Modifier)
                    .clipToBounds()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.connection_section),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = stringResource(R.string.dock_model),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = state.dockMode,
                        onCheckedChange = viewModel::setDockMode,
                        enabled = !state.connected,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PortDropdown(
                        ports = state.ports,
                        selectedPort = state.selectedPort,
                        loading = state.portsLoading,
                        enabled = !state.connected && !state.dockMode,
                        onSelect = viewModel::selectPort,
                        modifier = Modifier.weight(1.2f),
                    )
                    BaudDropdown(
                        baudRates = state.baudRates,
                        selectedIndex = state.selectedBaudIndex,
                        enabled = !state.connected,
                        onSelect = viewModel::selectBaudIndex,
                        modifier = Modifier.weight(0.8f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CompactOutlinedTextField(
                        value = state.manualPort,
                        onValueChange = viewModel::updateManualPort,
                        modifier = Modifier.weight(1.2f),
                        enabled = !state.connected && !state.dockMode,
                        accessibilityLabel = stringResource(R.string.manual_port),
                        placeholder = stringResource(R.string.manual_port_hint),
                    )
                    CompactOutlinedTextField(
                        value = state.sendIntervalMs,
                        onValueChange = viewModel::updateSendInterval,
                        modifier = Modifier.weight(0.8f),
                        accessibilityLabel = stringResource(R.string.interval_label),
                        placeholder = stringResource(R.string.interval_label),
                        suffix = { Text(stringResource(R.string.millsecond)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            CompactOutlinedTextField(
                value = state.sendText,
                onValueChange = viewModel::updateSendText,
                modifier = Modifier.fillMaxWidth(),
                accessibilityLabel = stringResource(R.string.send_payload),
                placeholder = stringResource(R.string.send_payload),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (state.connected) {
                    OutlinedButton(
                        onClick = viewModel::disconnect,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.disconnect))
                    }
                } else {
                    Button(
                        onClick = viewModel::connect,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.connect))
                    }
                }
                Button(
                    onClick = viewModel::send,
                    enabled = state.connected,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.send))
                }
            }
            }
        }
    }
}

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
private fun PortDropdown(
    ports: List<String>,
    selectedPort: String?,
    loading: Boolean,
    enabled: Boolean,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val label = when {
        loading -> stringResource(R.string.ports_loading)
        selectedPort != null -> selectedPort
        ports.isEmpty() -> stringResource(R.string.no_ports)
        else -> stringResource(R.string.select_port)
    }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { if (enabled && ports.isNotEmpty()) expanded = it },
        modifier = modifier,
    ) {
        CompactOutlinedTextField(
            value = label,
            onValueChange = {},
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled)
                .fillMaxWidth(),
            readOnly = true,
            enabled = enabled,
            accessibilityLabel = stringResource(R.string.port_name),
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            ports.forEach { port ->
                DropdownMenuItem(
                    text = { Text(port) },
                    onClick = {
                        onSelect(port)
                        expanded = false
                    },
                )
            }
        }
    }
}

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
private fun BaudDropdown(
    baudRates: List<Int>,
    selectedIndex: Int,
    enabled: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val selected = baudRates.getOrElse(selectedIndex) { 115200 }.toString()
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { if (enabled) expanded = it },
        modifier = modifier,
    ) {
        CompactOutlinedTextField(
            value = selected,
            onValueChange = {},
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled)
                .fillMaxWidth(),
            readOnly = true,
            enabled = enabled,
            accessibilityLabel = stringResource(R.string.baud_rate),
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            baudRates.forEachIndexed { index, bps ->
                DropdownMenuItem(
                    text = { Text(bps.toString()) },
                    onClick = {
                        onSelect(index)
                        expanded = false
                    },
                )
            }
        }
    }
}

/**
 * Single-line outlined field shorter than the Material 3 default.
 *
 * Floating labels are omitted so the control stays [CompactTextFieldHeight] on
 * the landscape sample. [accessibilityLabel] is exposed to TalkBack, and
 * [placeholder] is shown while [value] is empty.
 *
 * @param value current field text
 * @param onValueChange called when the user edits the text
 * @param modifier layout modifier from the parent
 * @param enabled `false` to ignore input
 * @param readOnly `true` for dropdown anchors that open a menu instead of editing
 * @param accessibilityLabel spoken name for the field
 * @param placeholder hint shown when [value] is empty
 * @param suffix optional trailing unit text
 * @param trailingIcon optional trailing icon, used by dropdowns
 * @param keyboardOptions IME type, for example numeric interval input
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CompactOutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    accessibilityLabel: String,
    placeholder: String? = null,
    suffix: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val colors = OutlinedTextFieldDefaults.colors()
    val shape = RoundedCornerShape(10.dp)
    val textColor = if (enabled) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    }

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .height(CompactTextFieldHeight)
            .semantics { contentDescription = accessibilityLabel },
        enabled = enabled,
        readOnly = readOnly,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = textColor),
        keyboardOptions = keyboardOptions,
        interactionSource = interactionSource,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        decorationBox = { innerTextField ->
            OutlinedTextFieldDefaults.DecorationBox(
                value = value,
                innerTextField = innerTextField,
                enabled = enabled,
                singleLine = true,
                visualTransformation = VisualTransformation.None,
                interactionSource = interactionSource,
                placeholder = if (placeholder != null) {
                    {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                } else {
                    null
                },
                suffix = suffix,
                trailingIcon = trailingIcon,
                colors = colors,
                contentPadding = CompactTextFieldPadding,
                container = {
                    OutlinedTextFieldDefaults.Container(
                        enabled = enabled,
                        isError = false,
                        interactionSource = interactionSource,
                        colors = colors,
                        shape = shape,
                    )
                },
            )
        },
    )
}

/**
 * Copies [serial] to the system clipboard.
 *
 * @param context used to reach [ClipboardManager]
 * @param serial hardware serial text
 */
private fun copySerial(context: Context, serial: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("hardware_serial", serial))
}
