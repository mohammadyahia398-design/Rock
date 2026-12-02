package com.rock.app.ui

import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/*
 * Rock design tokens. Style: Minimalism & Swiss (UI/UX Pro Max), teal + orange accent.
 * Light primary is a darker teal (#0F766E) so teal text and buttons reach 4.5:1 on white.
 * Motion values are adapted from UI Moments (MIT): hold 1100ms, press scale .965,
 * ink switch spring, ease cubic-bezier(.45, 0, .6, 1).
 */

private val LightColors = lightColorScheme(
    primary = Color(0xFF0F766E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFCCFBF1),
    onPrimaryContainer = Color(0xFF134E4A),
    secondary = Color(0xFF0D9488),
    onSecondary = Color(0xFF000000),
    secondaryContainer = Color(0xFFD5F5EF),
    onSecondaryContainer = Color(0xFF134E4A),
    tertiary = Color(0xFFEA580C),
    onTertiary = Color(0xFF000000),
    tertiaryContainer = Color(0xFFFFEDD5),
    onTertiaryContainer = Color(0xFF431407),
    background = Color(0xFFF0FDFA),
    onBackground = Color(0xFF134E4A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF134E4A),
    surfaceVariant = Color(0xFFE8F1F4),
    onSurfaceVariant = Color(0xFF475569),
    surfaceTint = Color(0xFF0F766E),
    inverseSurface = Color(0xFF134E4A),
    inverseOnSurface = Color(0xFFF0FDFA),
    inversePrimary = Color(0xFF5EEAD4),
    error = Color(0xFFDC2626),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
    outline = Color(0xFF64748B),
    outlineVariant = Color(0xFF99F6E4),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFD9F0EB),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7FEFC),
    surfaceContainer = Color(0xFFEDFBF8),
    surfaceContainerHigh = Color(0xFFE3F6F2),
    surfaceContainerHighest = Color(0xFFD9F0EB)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF2DD4BF),
    onPrimary = Color(0xFF042F2E),
    primaryContainer = Color(0xFF134E4A),
    onPrimaryContainer = Color(0xFFCCFBF1),
    secondary = Color(0xFF14B8A6),
    onSecondary = Color(0xFF042F2E),
    secondaryContainer = Color(0xFF1B3A37),
    onSecondaryContainer = Color(0xFFCCFBF1),
    tertiary = Color(0xFFFB923C),
    onTertiary = Color(0xFF1C0A00),
    tertiaryContainer = Color(0xFF7C2D12),
    onTertiaryContainer = Color(0xFFFFEDD5),
    background = Color(0xFF0B1514),
    onBackground = Color(0xFFE6FFFA),
    surface = Color(0xFF12201F),
    onSurface = Color(0xFFE6FFFA),
    surfaceVariant = Color(0xFF1B2F2D),
    onSurfaceVariant = Color(0xFFA7C4C1),
    surfaceTint = Color(0xFF2DD4BF),
    inverseSurface = Color(0xFFE6FFFA),
    inverseOnSurface = Color(0xFF12201F),
    inversePrimary = Color(0xFF0F766E),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2),
    outline = Color(0xFF7A9996),
    outlineVariant = Color(0xFF24403D),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF1B2F2D),
    surfaceDim = Color(0xFF0B1514),
    surfaceContainerLowest = Color(0xFF0B1514),
    surfaceContainerLow = Color(0xFF0F1B1A),
    surfaceContainer = Color(0xFF12201F),
    surfaceContainerHigh = Color(0xFF1B2F2D),
    surfaceContainerHighest = Color(0xFF223937)
)

private val RockTypography = Typography().let { base ->
    base.copy(
        headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
        titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        titleSmall = base.titleSmall.copy(fontWeight = FontWeight.SemiBold)
    )
}

private val RockShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp)
)

@Composable
fun RockTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = RockTypography,
        shapes = RockShapes,
        content = content
    )
}

/** False when the user turned system animations off; decorative motion then snaps. */
@Composable
fun rememberMotionEnabled(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        ) != 0f
    }
}
