package com.mascill.serialport.sample.ui.component

import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Maximum width of the top-left snackbar. */
private val SNACKBAR_MAX_WIDTH = 420.dp

/**
 * Snackbar host pinned to the top-left corner of the screen.
 *
 * Drawn above [Scaffold] because the default snackbar slot is at the bottom.
 * The bar is capped so it stays on the left side of the landscape tablet.
 *
 * @param hostState queue of one-shot user messages
 * @param modifier layout modifier from the parent overlay
 */
@Composable
internal fun LeftCornerSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    SnackbarHost(
        hostState = hostState,
        modifier = modifier,
        snackbar = { data ->
            Snackbar(
                snackbarData = data,
                modifier = Modifier.widthIn(max = SNACKBAR_MAX_WIDTH),
            )
        },
    )
}
