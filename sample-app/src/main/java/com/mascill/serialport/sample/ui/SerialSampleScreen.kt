package com.mascill.serialport.sample.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mascill.serialport.sample.R
import com.mascill.serialport.sample.ui.component.ControlsTabsCard
import com.mascill.serialport.sample.ui.component.HardwareSerialCard
import com.mascill.serialport.sample.ui.component.LeftCornerSnackbarHost
import com.mascill.serialport.sample.ui.component.SampleTopBar
import com.mascill.serialport.sample.ui.component.TerminalCard
import com.mascill.serialport.sample.ui.theme.SampleUiTokens
import kotlinx.coroutines.launch

/** Vertical inset around the screen body. */
private val SCREEN_VERTICAL_PADDING = 4.dp

/** Minimum content width that switches the sample to a two-pane layout. */
private val WIDE_LAYOUT_MIN_WIDTH = 720.dp

/** Terminal height on the stacked narrow layout. */
private val NARROW_TERMINAL_HEIGHT = 240.dp

/** Wide-layout weight of the terminal pane. */
private const val TERMINAL_PANE_WEIGHT = 1.15f

/** Wide-layout weight of the tabbed control pane. */
private const val CONTROLS_PANE_WEIGHT = 0.85f

/**
 * Modern Material 3 layout for the serial sample.
 *
 * Shows the hardware serial, a live terminal, and tabbed connection or send
 * controls on the same screen. Uses a two-pane layout on wide screens and a
 * stacked layout on narrow screens. Transient messages appear in the
 * top-left corner so they stay clear of the control tabs.
 *
 * @param viewModel screen state and serial actions
 * @param onOpenClassic opens the original XML [com.mascill.serialport.sample.ClassicMainActivity]
 */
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

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                SampleTopBar(
                    connected = state.connected,
                    portName = state.connectedPort,
                    onOpenClassic = onOpenClassic,
                )
            },
        ) { innerPadding ->
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(
                        horizontal = SampleUiTokens.SPACE_LG,
                        vertical = SCREEN_VERTICAL_PADDING,
                    ),
            ) {
                val wide = this.maxWidth >= WIDE_LAYOUT_MIN_WIDTH
                Column(modifier = Modifier.fillMaxSize()) {
                    HardwareSerialCard(
                        state = state,
                        onCopy = {
                            copySerial(context, state.hardwareSerial)
                            scope.launch { snackbarHostState.showSnackbar(copiedMessage) }
                        },
                        onRefresh = viewModel::loadHardwareSerial,
                    )
                    Spacer(modifier = Modifier.height(SampleUiTokens.SPACE_SM))
                    if (wide) {
                        Row(
                            modifier = Modifier
                                .weight(SampleUiTokens.FILL_WEIGHT)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(SampleUiTokens.SPACE_MD),
                        ) {
                            TerminalCard(
                                receivedText = state.receivedText,
                                onClear = viewModel::clearIo,
                                modifier = Modifier
                                    .weight(TERMINAL_PANE_WEIGHT)
                                    .fillMaxHeight(),
                            )
                            ControlsTabsCard(
                                state = state,
                                viewModel = viewModel,
                                modifier = Modifier
                                    .weight(CONTROLS_PANE_WEIGHT)
                                    .fillMaxHeight(),
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(SampleUiTokens.SPACE_MD),
                        ) {
                            TerminalCard(
                                receivedText = state.receivedText,
                                onClear = viewModel::clearIo,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(NARROW_TERMINAL_HEIGHT),
                            )
                            ControlsTabsCard(
                                state = state,
                                viewModel = viewModel,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
        LeftCornerSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(start = SampleUiTokens.SPACE_SM, top = SampleUiTokens.SPACE_SM),
        )
    }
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
