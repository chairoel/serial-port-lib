package com.mascill.serialport.sample.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mascill.serialport.sample.ui.theme.SampleUiTokens

/** Visual height of the compact outlined box. */
private val COMPACT_TEXT_FIELD_HEIGHT = 40.dp

/** Space reserved above the field border so the notched label is not clipped. */
private val COMPACT_LABEL_OVERLAP = 8.dp

/** Corner radius of compact outlined fields. */
private val COMPACT_FIELD_CORNER = 8.dp

/** Unfocused outline thickness of compact fields. */
private val FIELD_BORDER = 1.dp

/** Focused outline thickness of compact fields. */
private val FIELD_BORDER_FOCUSED = 2.dp

/** Horizontal padding inside compact outlined fields. */
private val FIELD_HORIZONTAL_PADDING = 12.dp

/** End inset that keeps a dropdown arrow close to the field edge. */
private val FIELD_TRAILING_ICON_END_PADDING = 4.dp

/** Start inset that places the notched field label on the border. */
private val FIELD_LABEL_START_PADDING = 10.dp

/** Horizontal padding around the notched field label text. */
private val FIELD_LABEL_HORIZONTAL_PADDING = 4.dp

/** Alpha applied to disabled field text, labels, and borders. */
private const val DISABLED_ALPHA = 0.38f

/** Fully opaque alpha for enabled placeholder text. */
private const val OPAQUE_ALPHA = 1f

/** Corner shape kept from the previous compact outlined fields. */
private val COMPACT_TEXT_FIELD_SHAPE = RoundedCornerShape(COMPACT_FIELD_CORNER)

/**
 * Single-line outlined field with the title sitting on the top border.
 *
 * The label stays on the rounded outline, matching a notched Material field
 * without restoring the default 56.dp height. [placeholder] is shown while
 * [value] is empty. A [trailingIcon] sits near the right edge of the field.
 *
 * @param value current field text
 * @param onValueChange called when the user edits the text
 * @param label title drawn on the top border
 * @param modifier layout modifier from the parent
 * @param enabled `false` to ignore input
 * @param readOnly `true` for dropdown anchors that open a menu instead of editing
 * @param placeholder hint shown when [value] is empty
 * @param suffix optional trailing unit text
 * @param trailingIcon optional trailing icon, used by dropdowns
 * @param keyboardOptions IME type, for example numeric interval input
 */
@Composable
internal fun CompactOutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    placeholder: String? = null,
    suffix: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val outline = MaterialTheme.colorScheme.outline
    val borderColor = when {
        !enabled -> outline.copy(alpha = DISABLED_ALPHA)
        focused -> MaterialTheme.colorScheme.primary
        else -> outline
    }
    val labelColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_ALPHA)
        focused -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val textColor = if (enabled) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_ALPHA)
    }
    val placeholderColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(
        alpha = if (enabled) OPAQUE_ALPHA else DISABLED_ALPHA,
    )

    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .padding(top = COMPACT_LABEL_OVERLAP)
                .fillMaxWidth()
                .height(COMPACT_TEXT_FIELD_HEIGHT)
                .border(
                    width = if (focused && enabled) {
                        FIELD_BORDER_FOCUSED
                    } else {
                        FIELD_BORDER
                    },
                    color = borderColor,
                    shape = COMPACT_TEXT_FIELD_SHAPE,
                )
                .padding(
                    start = FIELD_HORIZONTAL_PADDING,
                    end = if (trailingIcon != null) {
                        FIELD_TRAILING_ICON_END_PADDING
                    } else {
                        FIELD_HORIZONTAL_PADDING
                    },
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier
                    .weight(SampleUiTokens.FILL_WEIGHT)
                    .semantics { contentDescription = label },
                enabled = enabled,
                readOnly = readOnly,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = textColor),
                keyboardOptions = keyboardOptions,
                interactionSource = interactionSource,
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                decorationBox = { innerTextField ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty() && placeholder != null) {
                            Text(
                                text = placeholder,
                                style = MaterialTheme.typography.bodyMedium,
                                color = placeholderColor,
                            )
                        }
                        innerTextField()
                    }
                },
            )
            if (suffix != null) {
                suffix()
            }
            if (trailingIcon != null) {
                trailingIcon()
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = labelColor,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .padding(start = FIELD_LABEL_START_PADDING)
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = FIELD_LABEL_HORIZONTAL_PADDING),
        )
    }
}
