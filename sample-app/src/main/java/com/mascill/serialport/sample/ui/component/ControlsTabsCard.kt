package com.mascill.serialport.sample.ui.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mascill.serialport.sample.R
import com.mascill.serialport.sample.ui.SerialSampleUiState
import com.mascill.serialport.sample.ui.SerialSampleViewModel
import com.mascill.serialport.sample.ui.theme.SampleUiTokens

/** Resting elevation of the tabbed control card. */
private val CARD_ELEVATION = 1.dp

/** Index of the connection tab. */
private const val CONFIG_TAB_INDEX = 0

/** Index of the send tab. */
private const val SEND_TAB_INDEX = 1

/**
 * In-screen tabs for connection config and send controls.
 *
 * Tabs stay on this screen; they are not a bottom navigation bar.
 *
 * @param state current control values
 * @param viewModel handles port, baud, connect, and send actions
 * @param modifier layout modifier from the parent pane
 */
@Composable
internal fun ControlsTabsCard(
    state: SerialSampleUiState,
    viewModel: SerialSampleViewModel,
    modifier: Modifier = Modifier,
) {
    val selectedTab = rememberSaveable { mutableIntStateOf(CONFIG_TAB_INDEX) }
    BoxWithConstraints(modifier = modifier) {
        val boundedHeight = this.constraints.hasBoundedHeight
        Card(
            modifier = if (boundedHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(SampleUiTokens.CARD_CORNER),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface,
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = CARD_ELEVATION),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (boundedHeight) Modifier.fillMaxSize() else Modifier),
            ) {
                TabRow(selectedTabIndex = selectedTab.intValue) {
                    Tab(
                        selected = selectedTab.intValue == CONFIG_TAB_INDEX,
                        onClick = { selectedTab.intValue = CONFIG_TAB_INDEX },
                        text = { Text(stringResource(R.string.tab_config)) },
                    )
                    Tab(
                        selected = selectedTab.intValue == SEND_TAB_INDEX,
                        onClick = { selectedTab.intValue = SEND_TAB_INDEX },
                        text = { Text(stringResource(R.string.tab_send)) },
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (boundedHeight) {
                                Modifier.weight(SampleUiTokens.FILL_WEIGHT)
                            } else {
                                Modifier
                            },
                        )
                        .padding(
                            horizontal = SampleUiTokens.SPACE_MD,
                            vertical = SampleUiTokens.SPACE_SM,
                        ),
                ) {
                    if (selectedTab.intValue == CONFIG_TAB_INDEX) {
                        ConnectionTab(
                            state = state,
                            viewModel = viewModel,
                            fillHeight = boundedHeight,
                        )
                    } else {
                        SendTab(
                            state = state,
                            viewModel = viewModel,
                            fillHeight = boundedHeight,
                        )
                    }
                }
            }
        }
    }
}
