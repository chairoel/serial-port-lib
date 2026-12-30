package com.mascill.serialport.sample.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

/** Light fallback primary teal. */
private val LIGHT_PRIMARY = Color(0xFF0F6E6B)

/** Content color on [LIGHT_PRIMARY]. */
private val LIGHT_ON_PRIMARY = Color(0xFFFFFFFF)

/** Light fallback primary container. */
private val LIGHT_PRIMARY_CONTAINER = Color(0xFFB6EBE7)

/** Content color on [LIGHT_PRIMARY_CONTAINER]. */
private val LIGHT_ON_PRIMARY_CONTAINER = Color(0xFF00201F)

/** Light fallback secondary teal. */
private val LIGHT_SECONDARY = Color(0xFF4A6361)

/** Content color on [LIGHT_SECONDARY]. */
private val LIGHT_ON_SECONDARY = Color(0xFFFFFFFF)

/** Light fallback secondary container. */
private val LIGHT_SECONDARY_CONTAINER = Color(0xFFCCE8E5)

/** Content color on [LIGHT_SECONDARY_CONTAINER]. */
private val LIGHT_ON_SECONDARY_CONTAINER = Color(0xFF051F1E)

/** Light fallback tertiary blue. */
private val LIGHT_TERTIARY = Color(0xFF456179)

/** Content color on [LIGHT_TERTIARY]. */
private val LIGHT_ON_TERTIARY = Color(0xFFFFFFFF)

/** Light fallback background and surface. */
private val LIGHT_BACKGROUND = Color(0xFFF4F7F7)

/** Content color on [LIGHT_BACKGROUND]. */
private val LIGHT_ON_BACKGROUND = Color(0xFF161D1C)

/** Light fallback surface variant. */
private val LIGHT_SURFACE_VARIANT = Color(0xFFDAE5E3)

/** Content color on [LIGHT_SURFACE_VARIANT]. */
private val LIGHT_ON_SURFACE_VARIANT = Color(0xFF3F4948)

/** Light fallback outline. */
private val LIGHT_OUTLINE = Color(0xFF6F7978)

/** Dark fallback primary teal. */
private val DARK_PRIMARY = Color(0xFF9AD0CB)

/** Content color on [DARK_PRIMARY]. */
private val DARK_ON_PRIMARY = Color(0xFF003735)

/** Dark fallback primary container. */
private val DARK_PRIMARY_CONTAINER = Color(0xFF00504D)

/** Dark fallback secondary teal. */
private val DARK_SECONDARY = Color(0xFFB0CCC9)

/** Content color on [DARK_SECONDARY]. */
private val DARK_ON_SECONDARY = Color(0xFF1B3533)

/** Dark fallback secondary container. */
private val DARK_SECONDARY_CONTAINER = Color(0xFF324B49)

/** Content color on [DARK_SECONDARY_CONTAINER]. */
private val DARK_ON_SECONDARY_CONTAINER = Color(0xFFCCE8E5)

/** Dark fallback tertiary blue. */
private val DARK_TERTIARY = Color(0xFFADCAE6)

/** Content color on [DARK_TERTIARY]. */
private val DARK_ON_TERTIARY = Color(0xFF143349)

/** Dark fallback background and surface. */
private val DARK_BACKGROUND = Color(0xFF0E1514)

/** Content color on [DARK_BACKGROUND]. */
private val DARK_ON_BACKGROUND = Color(0xFFDDE4E3)

/** Dark fallback surface variant. */
private val DARK_SURFACE_VARIANT = Color(0xFF3F4948)

/** Content color on [DARK_SURFACE_VARIANT]. */
private val DARK_ON_SURFACE_VARIANT = Color(0xFFBEC9C7)

/** Dark fallback outline. */
private val DARK_OUTLINE = Color(0xFF899391)

private val LIGHT_COLORS = lightColorScheme(
    primary = LIGHT_PRIMARY,
    onPrimary = LIGHT_ON_PRIMARY,
    primaryContainer = LIGHT_PRIMARY_CONTAINER,
    onPrimaryContainer = LIGHT_ON_PRIMARY_CONTAINER,
    secondary = LIGHT_SECONDARY,
    onSecondary = LIGHT_ON_SECONDARY,
    secondaryContainer = LIGHT_SECONDARY_CONTAINER,
    onSecondaryContainer = LIGHT_ON_SECONDARY_CONTAINER,
    tertiary = LIGHT_TERTIARY,
    onTertiary = LIGHT_ON_TERTIARY,
    background = LIGHT_BACKGROUND,
    onBackground = LIGHT_ON_BACKGROUND,
    surface = LIGHT_BACKGROUND,
    onSurface = LIGHT_ON_BACKGROUND,
    surfaceVariant = LIGHT_SURFACE_VARIANT,
    onSurfaceVariant = LIGHT_ON_SURFACE_VARIANT,
    outline = LIGHT_OUTLINE,
)

private val DARK_COLORS = darkColorScheme(
    primary = DARK_PRIMARY,
    onPrimary = DARK_ON_PRIMARY,
    primaryContainer = DARK_PRIMARY_CONTAINER,
    onPrimaryContainer = LIGHT_PRIMARY_CONTAINER,
    secondary = DARK_SECONDARY,
    onSecondary = DARK_ON_SECONDARY,
    secondaryContainer = DARK_SECONDARY_CONTAINER,
    onSecondaryContainer = DARK_ON_SECONDARY_CONTAINER,
    tertiary = DARK_TERTIARY,
    onTertiary = DARK_ON_TERTIARY,
    background = DARK_BACKGROUND,
    onBackground = DARK_ON_BACKGROUND,
    surface = DARK_BACKGROUND,
    onSurface = DARK_ON_BACKGROUND,
    surfaceVariant = DARK_SURFACE_VARIANT,
    onSurfaceVariant = DARK_ON_SURFACE_VARIANT,
    outline = DARK_OUTLINE,
)

/**
 * Material 3 theme for the Compose sample screen.
 *
 * Uses dynamic color on Android 12+ and a teal fallback palette below that.
 *
 * @param darkTheme `true` to use the dark color scheme
 * @param dynamicColor `true` to follow the device wallpaper palette when available
 * @param content Compose tree to theme
 */
@Composable
fun SerialSampleTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DARK_COLORS
        else -> LIGHT_COLORS
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content,
    )
}
