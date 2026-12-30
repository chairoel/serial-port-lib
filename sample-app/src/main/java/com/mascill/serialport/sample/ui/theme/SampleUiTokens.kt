package com.mascill.serialport.sample.ui.theme

import androidx.compose.ui.unit.dp

/**
 * Shared dimensions and defaults for the modern sample UI.
 *
 * Only values used by more than one file live here. File-specific constants
 * stay next to the screen or component that reads them.
 */
internal object SampleUiTokens {
    /** Extra-small gap between stacked labels and controls. */
    val SPACE_XS = 4.dp

    /** Small gap used by most rows, columns, and compact padding. */
    val SPACE_SM = 8.dp

    /** Medium gap between panes and beside serial source text. */
    val SPACE_MD = 12.dp

    /** Large inset for screen edges and card content. */
    val SPACE_LG = 16.dp

    /** Corner radius of the serial, terminal, and control cards. */
    val CARD_CORNER = 20.dp

    /** Weight that fills the remaining row or column space. */
    const val FILL_WEIGHT = 1f

    /** Default loop-send interval shown in the modern form, in milliseconds. */
    const val DEFAULT_INTERVAL_TEXT = "500"

    /** First valid list or tab index. */
    const val FIRST_INDEX = 0
}
