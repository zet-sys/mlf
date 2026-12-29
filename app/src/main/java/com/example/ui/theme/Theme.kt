package com.example.ui.theme

import android.graphics.Color as AndroidColor
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.local.AppColorPalette
import com.example.data.local.ThemeMode

/**
 * Material 3 Expressive / Android 16 QS shape scale with generous rounded tiles.
 */
private val ExpressiveQsShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/**
 * Shared spring physics presets aligned with M3 Expressive motion.
 */
object ExpressiveMotion {
    fun <T> spatialSpring() = spring<T>(
        dampingRatio = 0.64f,
        stiffness = Spring.StiffnessMediumLow,
    )

    fun <T> crispSpatialSpring() = spring<T>(
        dampingRatio = 0.72f,
        stiffness = Spring.StiffnessMedium,
    )

    fun <T> effectsSpring() = spring<T>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium,
    )
}

private data class TonalPaletteScheme(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val onSecondary: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val tertiary: Color,
    val onTertiary: Color,
    val tertiaryContainer: Color,
    val onTertiaryContainer: Color,
    val surface: Color,
    val surfaceDim: Color,
    val surfaceBright: Color,
    val surfaceContainerLowest: Color,
    val surfaceContainerLow: Color,
    val surfaceContainer: Color,
    val surfaceContainerHigh: Color,
    val surfaceContainerHighest: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val outline: Color,
    val outlineVariant: Color,
    val inverseSurface: Color,
    val inverseOnSurface: Color,
    val inversePrimary: Color,
)

// Refined Material 3 dark tonal containers for cohesive contrast across cards, tiles, and badges.
private fun darkPaletteFor(palette: AppColorPalette): TonalPaletteScheme = when (palette) {
    AppColorPalette.BLUE -> TonalPaletteScheme(
        primary = Color(0xFFB3C5FF),
        onPrimary = Color(0xFF0E2668),
        primaryContainer = Color(0xFF284290),
        onPrimaryContainer = Color(0xFFDCE3FF),
        secondary = Color(0xFF9ACCE8),
        onSecondary = Color(0xFF073348),
        secondaryContainer = Color(0xFF214A62),
        onSecondaryContainer = Color(0xFFCDE9FA),
        tertiary = Color(0xFFD8C2E8),
        onTertiary = Color(0xFF3A254B),
        tertiaryContainer = Color(0xFF4F3862),
        onTertiaryContainer = Color(0xFFF0E0FC),
        surface = Color(0xFF0F1118),
        surfaceDim = Color(0xFF0F1118),
        surfaceBright = Color(0xFF343744),
        surfaceContainerLowest = Color(0xFF0A0C12),
        surfaceContainerLow = Color(0xFF161923),
        surfaceContainer = Color(0xFF1C202C),
        surfaceContainerHigh = Color(0xFF252A38),
        surfaceContainerHighest = Color(0xFF2F3546),
        onSurface = Color(0xFFE5E7F2),
        onSurfaceVariant = Color(0xFFC1C5D6),
        outline = Color(0xFF8B90A3),
        outlineVariant = Color(0xFF414658),
        inverseSurface = Color(0xFFE5E7F2),
        inverseOnSurface = Color(0xFF2A2E3A),
        inversePrimary = Color(0xFF3E5AC2),
    )
    AppColorPalette.RED -> TonalPaletteScheme(
        primary = Color(0xFFFFB2BC),
        onPrimary = Color(0xFF630A22),
        primaryContainer = Color(0xFF85223C),
        onPrimaryContainer = Color(0xFFFFDADE),
        secondary = Color(0xFFE7BDBA),
        onSecondary = Color(0xFF442927),
        secondaryContainer = Color(0xFF5D3E3C),
        onSecondaryContainer = Color(0xFFFFDAD7),
        tertiary = Color(0xFFE6C28F),
        onTertiary = Color(0xFF422C08),
        tertiaryContainer = Color(0xFF5A411B),
        onTertiaryContainer = Color(0xFFFFDFB2),
        surface = Color(0xFF150F11),
        surfaceDim = Color(0xFF150F11),
        surfaceBright = Color(0xFF3B3134),
        surfaceContainerLowest = Color(0xFF0F0A0C),
        surfaceContainerLow = Color(0xFF1E1619),
        surfaceContainer = Color(0xFF251C20),
        surfaceContainerHigh = Color(0xFF30262A),
        surfaceContainerHighest = Color(0xFF3B3035),
        onSurface = Color(0xFFF2E2E4),
        onSurfaceVariant = Color(0xFFD3BFC2),
        outline = Color(0xFF9C898C),
        outlineVariant = Color(0xFF504043),
        inverseSurface = Color(0xFFF2E2E4),
        inverseOnSurface = Color(0xFF352B2D),
        inversePrimary = Color(0xFFB32F50),
    )
    AppColorPalette.YELLOW -> TonalPaletteScheme(
        primary = Color(0xFFE8D86A),
        onPrimary = Color(0xFF373100),
        primaryContainer = Color(0xFF524900),
        onPrimaryContainer = Color(0xFFFFF39C),
        secondary = Color(0xFFD2C799),
        onSecondary = Color(0xFF373011),
        secondaryContainer = Color(0xFF4E4725),
        onSecondaryContainer = Color(0xFFEEE3B5),
        tertiary = Color(0xFFAAD2B4),
        onTertiary = Color(0xFF153722),
        tertiaryContainer = Color(0xFF2B4E37),
        onTertiaryContainer = Color(0xFFC6EED0),
        surface = Color(0xFF13120D),
        surfaceDim = Color(0xFF13120D),
        surfaceBright = Color(0xFF39372D),
        surfaceContainerLowest = Color(0xFF0D0C08),
        surfaceContainerLow = Color(0xFF1C1B14),
        surfaceContainer = Color(0xFF232219),
        surfaceContainerHigh = Color(0xFF2E2C22),
        surfaceContainerHighest = Color(0xFF39372C),
        onSurface = Color(0xFFEBE8DA),
        onSurfaceVariant = Color(0xFFCBC8B6),
        outline = Color(0xFF959280),
        outlineVariant = Color(0xFF49473A),
        inverseSurface = Color(0xFFEBE8DA),
        inverseOnSurface = Color(0xFF302F26),
        inversePrimary = Color(0xFF6B6000),
    )
    AppColorPalette.PURPLE -> TonalPaletteScheme(
        primary = Color(0xFFD0BCFF),
        onPrimary = Color(0xFF361D7A),
        primaryContainer = Color(0xFF51379F),
        onPrimaryContainer = Color(0xFFEADDFF),
        secondary = Color(0xFFCBC2DC),
        onSecondary = Color(0xFF332D41),
        secondaryContainer = Color(0xFF494258),
        onSecondaryContainer = Color(0xFFE7DEF8),
        tertiary = Color(0xFFEFB8C8),
        onTertiary = Color(0xFF4A2532),
        tertiaryContainer = Color(0xFF633B48),
        onTertiaryContainer = Color(0xFFFFD8E4),
        surface = Color(0xFF110F17),
        surfaceDim = Color(0xFF110F17),
        surfaceBright = Color(0xFF373344),
        surfaceContainerLowest = Color(0xFF0B0A11),
        surfaceContainerLow = Color(0xFF191622),
        surfaceContainer = Color(0xFF211D2C),
        surfaceContainerHigh = Color(0xFF2B2638),
        surfaceContainerHighest = Color(0xFF363144),
        onSurface = Color(0xFFE8E2F4),
        onSurfaceVariant = Color(0xFFC9C1DA),
        outline = Color(0xFF938BA4),
        outlineVariant = Color(0xFF484158),
        inverseSurface = Color(0xFFE8E2F4),
        inverseOnSurface = Color(0xFF2F2B39),
        inversePrimary = Color(0xFF6747C4),
    )
    AppColorPalette.GREEN -> TonalPaletteScheme(
        primary = Color(0xFF82DBB2),
        onPrimary = Color(0xFF003824),
        primaryContainer = Color(0xFF12543B),
        onPrimaryContainer = Color(0xFFA2F7CE),
        secondary = Color(0xFFB3CCC0),
        onSecondary = Color(0xFF1E352B),
        secondaryContainer = Color(0xFF334C41),
        onSecondaryContainer = Color(0xFFCFE8DB),
        tertiary = Color(0xFFA3CDDE),
        onTertiary = Color(0xFF083545),
        tertiaryContainer = Color(0xFF244C5D),
        onTertiaryContainer = Color(0xFFC0E9FA),
        surface = Color(0xFF0D1310),
        surfaceDim = Color(0xFF0D1310),
        surfaceBright = Color(0xFF303934),
        surfaceContainerLowest = Color(0xFF080E0B),
        surfaceContainerLow = Color(0xFF141C18),
        surfaceContainer = Color(0xFF1A241F),
        surfaceContainerHigh = Color(0xFF242F2A),
        surfaceContainerHighest = Color(0xFF2E3A34),
        onSurface = Color(0xFFE0ECE5),
        onSurfaceVariant = Color(0xFFB8C9BF),
        outline = Color(0xFF83938A),
        outlineVariant = Color(0xFF3D4D45),
        inverseSurface = Color(0xFFE0ECE5),
        inverseOnSurface = Color(0xFF27322C),
        inversePrimary = Color(0xFF0B6D4A),
    )
    AppColorPalette.ORANGE -> TonalPaletteScheme(
        primary = Color(0xFFFFB786),
        onPrimary = Color(0xFF4F2400),
        primaryContainer = Color(0xFF72380B),
        onPrimaryContainer = Color(0xFFFFDCC4),
        secondary = Color(0xFFE4C0A6),
        onSecondary = Color(0xFF422C1A),
        secondaryContainer = Color(0xFF5B412D),
        onSecondaryContainer = Color(0xFFFFDCC3),
        tertiary = Color(0xFFCBD096),
        onTertiary = Color(0xFF32360C),
        tertiaryContainer = Color(0xFF494D21),
        onTertiaryContainer = Color(0xFFE7ECAF),
        surface = Color(0xFF15100C),
        surfaceDim = Color(0xFF15100C),
        surfaceBright = Color(0xFF3C332D),
        surfaceContainerLowest = Color(0xFF0F0B08),
        surfaceContainerLow = Color(0xFF1E1713),
        surfaceContainer = Color(0xFF261E18),
        surfaceContainerHigh = Color(0xFF312821),
        surfaceContainerHighest = Color(0xFF3C322A),
        onSurface = Color(0xFFF3E4DA),
        onSurfaceVariant = Color(0xFFD5C1B4),
        outline = Color(0xFF9D8A7E),
        outlineVariant = Color(0xFF51433A),
        inverseSurface = Color(0xFFF3E4DA),
        inverseOnSurface = Color(0xFF362C26),
        inversePrimary = Color(0xFF984B0E),
    )
}

private fun lightPaletteFor(palette: AppColorPalette): TonalPaletteScheme = when (palette) {
    AppColorPalette.BLUE -> TonalPaletteScheme(
        primary = Color(0xFF464FD4),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFE0E2FF),
        onPrimaryContainer = Color(0xFF0E1263),
        secondary = Color(0xFF006784),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFC3EDFF),
        onSecondaryContainer = Color(0xFF001F2B),
        tertiary = Color(0xFF6B6300),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFF9F18A),
        onTertiaryContainer = Color(0xFF201E00),
        surface = Color(0xFFF5F5FF),
        surfaceDim = Color(0xFFD5D4E8),
        surfaceBright = Color(0xFFF5F5FF),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFEEEFFF),
        surfaceContainer = Color(0xFFE7E8FA),
        surfaceContainerHigh = Color(0xFFDFE0F5),
        surfaceContainerHighest = Color(0xFFD6D8F0),
        onSurface = Color(0xFF191926),
        onSurfaceVariant = Color(0xFF46465C),
        outline = Color(0xFF76768C),
        outlineVariant = Color(0xFFC6C5DB),
        inverseSurface = Color(0xFF2B2B3A),
        inverseOnSurface = Color(0xFFF0EFFD),
        inversePrimary = Color(0xFFB5B9FF),
    )
    AppColorPalette.RED -> TonalPaletteScheme(
        primary = Color(0xFFB83051),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFFFD9DC),
        onPrimaryContainer = Color(0xFF3F0010),
        secondary = Color(0xFF934B2E),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFFFDBCC),
        onSecondaryContainer = Color(0xFF351000),
        tertiary = Color(0xFF705E00),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFFFE98F),
        onTertiaryContainer = Color(0xFF221B00),
        surface = Color(0xFFFFF7F8),
        surfaceDim = Color(0xFFE8D5D8),
        surfaceBright = Color(0xFFFFF7F8),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFFFEEF0),
        surfaceContainer = Color(0xFFFCE6E9),
        surfaceContainerHigh = Color(0xFFF5DEE2),
        surfaceContainerHighest = Color(0xFFEFD6DA),
        onSurface = Color(0xFF23191B),
        onSurfaceVariant = Color(0xFF544246),
        outline = Color(0xFF867276),
        outlineVariant = Color(0xFFD7C1C5),
        inverseSurface = Color(0xFF382C2F),
        inverseOnSurface = Color(0xFFFFECEF),
        inversePrimary = Color(0xFFFFB1B8),
    )
    AppColorPalette.YELLOW -> TonalPaletteScheme(
        primary = Color(0xFF666000),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFF6F082),
        onPrimaryContainer = Color(0xFF1E1D00),
        secondary = Color(0xFF5B5199),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFE4DFFF),
        onSecondaryContainer = Color(0xFF170B52),
        tertiary = Color(0xFF006D3E),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFA9FFC1),
        onTertiaryContainer = Color(0xFF00210F),
        surface = Color(0xFFFCFBF0),
        surfaceDim = Color(0xFFE0DFCB),
        surfaceBright = Color(0xFFFCFBF0),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF6F5E6),
        surfaceContainer = Color(0xFFF0EEDF),
        surfaceContainerHigh = Color(0xFFEAE8D7),
        surfaceContainerHighest = Color(0xFFE4E2D0),
        onSurface = Color(0xFF1C1C12),
        onSurfaceVariant = Color(0xFF49483B),
        outline = Color(0xFF7A7968),
        outlineVariant = Color(0xFFCCCAB8),
        inverseSurface = Color(0xFF313125),
        inverseOnSurface = Color(0xFFF4F3E3),
        inversePrimary = Color(0xFFF3EC7A),
    )
    AppColorPalette.PURPLE -> TonalPaletteScheme(
        primary = Color(0xFF6344E0),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFE7DEFF),
        onPrimaryContainer = Color(0xFF1F0063),
        secondary = Color(0xFF6B6300),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFFFF8A8),
        onSecondaryContainer = Color(0xFF211E00),
        tertiary = Color(0xFF983A5A),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFFFD9E3),
        onTertiaryContainer = Color(0xFF3C0019),
        surface = Color(0xFFF8F4FF),
        surfaceDim = Color(0xFFDCD3EE),
        surfaceBright = Color(0xFFF8F4FF),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF1EBFE),
        surfaceContainer = Color(0xFFEBE3FC),
        surfaceContainerHigh = Color(0xFFE4DAF8),
        surfaceContainerHighest = Color(0xFFDDD2F4),
        onSurface = Color(0xFF1D1928),
        onSurfaceVariant = Color(0xFF49425D),
        outline = Color(0xFF7A7290),
        outlineVariant = Color(0xFFCBC3DF),
        inverseSurface = Color(0xFF302B3D),
        inverseOnSurface = Color(0xFFF3ECFF),
        inversePrimary = Color(0xFFCEBDFF),
    )
    AppColorPalette.GREEN -> TonalPaletteScheme(
        primary = Color(0xFF006B47),
        onPrimary = Color.White,
        primaryContainer = Color(0xFF98F7CB),
        onPrimaryContainer = Color(0xFF002114),
        secondary = Color(0xFF00667C),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFB5ECFF),
        onSecondaryContainer = Color(0xFF001F27),
        tertiary = Color(0xFF625B00),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFECE47F),
        onTertiaryContainer = Color(0xFF1E1B00),
        surface = Color(0xFFF3FBF6),
        surfaceDim = Color(0xFFD3DDD7),
        surfaceBright = Color(0xFFF3FBF6),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFECF5EF),
        surfaceContainer = Color(0xFFE4EFE8),
        surfaceContainerHigh = Color(0xFFDCE8E0),
        surfaceContainerHighest = Color(0xFFD4E2D9),
        onSurface = Color(0xFF151E1A),
        onSurfaceVariant = Color(0xFF3E4C45),
        outline = Color(0xFF6E7D75),
        outlineVariant = Color(0xFFBACBC2),
        inverseSurface = Color(0xFF28332E),
        inverseOnSurface = Color(0xFFE7F3EC),
        inversePrimary = Color(0xFF7BE3B5),
    )
    AppColorPalette.ORANGE -> TonalPaletteScheme(
        primary = Color(0xFF994700),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFFFDCC6),
        onPrimaryContainer = Color(0xFF321300),
        secondary = Color(0xFF7B5700),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFFFDF9B),
        onSecondaryContainer = Color(0xFF271900),
        tertiary = Color(0xFF006B50),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFF9EF4D4),
        onTertiaryContainer = Color(0xFF002117),
        surface = Color(0xFFFFF8F4),
        surfaceDim = Color(0xFFEAD7CC),
        surfaceBright = Color(0xFFFFF8F4),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFFFF0E8),
        surfaceContainer = Color(0xFFFCE7DB),
        surfaceContainerHigh = Color(0xFFF5DDD0),
        surfaceContainerHighest = Color(0xFFEFD4C6),
        onSurface = Color(0xFF241913),
        onSurfaceVariant = Color(0xFF554339),
        outline = Color(0xFF877368),
        outlineVariant = Color(0xFFD9C2B6),
        inverseSurface = Color(0xFF392D26),
        inverseOnSurface = Color(0xFFFFEDE3),
        inversePrimary = Color(0xFFFFB786),
    )
}

fun paletteSwatchColor(palette: AppColorPalette): Color = lightPaletteFor(palette).primary

private fun buildDarkScheme(palette: AppColorPalette) = darkPaletteFor(palette).let { t ->
    darkColorScheme(
        primary = t.primary,
        onPrimary = t.onPrimary,
        primaryContainer = t.primaryContainer,
        onPrimaryContainer = t.onPrimaryContainer,
        secondary = t.secondary,
        onSecondary = t.onSecondary,
        secondaryContainer = t.secondaryContainer,
        onSecondaryContainer = t.onSecondaryContainer,
        tertiary = t.tertiary,
        onTertiary = t.onTertiary,
        tertiaryContainer = t.tertiaryContainer,
        onTertiaryContainer = t.onTertiaryContainer,
        background = t.surface,
        onBackground = t.onSurface,
        surface = t.surface,
        onSurface = t.onSurface,
        surfaceDim = t.surfaceDim,
        surfaceBright = t.surfaceBright,
        surfaceVariant = t.surfaceContainerHighest,
        onSurfaceVariant = t.onSurfaceVariant,
        surfaceContainerLowest = t.surfaceContainerLowest,
        surfaceContainerLow = t.surfaceContainerLow,
        surfaceContainer = t.surfaceContainer,
        surfaceContainerHigh = t.surfaceContainerHigh,
        surfaceContainerHighest = t.surfaceContainerHighest,
        outline = t.outline,
        outlineVariant = t.outlineVariant,
        inverseSurface = t.inverseSurface,
        inverseOnSurface = t.inverseOnSurface,
        inversePrimary = t.inversePrimary,
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),
    )
}

private fun buildLightScheme(palette: AppColorPalette) = lightPaletteFor(palette).let { t ->
    lightColorScheme(
        primary = t.primary,
        onPrimary = t.onPrimary,
        primaryContainer = t.primaryContainer,
        onPrimaryContainer = t.onPrimaryContainer,
        secondary = t.secondary,
        onSecondary = t.onSecondary,
        secondaryContainer = t.secondaryContainer,
        onSecondaryContainer = t.onSecondaryContainer,
        tertiary = t.tertiary,
        onTertiary = t.onTertiary,
        tertiaryContainer = t.tertiaryContainer,
        onTertiaryContainer = t.onTertiaryContainer,
        background = t.surface,
        onBackground = t.onSurface,
        surface = t.surface,
        onSurface = t.onSurface,
        surfaceDim = t.surfaceDim,
        surfaceBright = t.surfaceBright,
        surfaceVariant = t.surfaceContainerHighest,
        onSurfaceVariant = t.onSurfaceVariant,
        surfaceContainerLowest = t.surfaceContainerLowest,
        surfaceContainerLow = t.surfaceContainerLow,
        surfaceContainer = t.surfaceContainer,
        surfaceContainerHigh = t.surfaceContainerHigh,
        surfaceContainerHighest = t.surfaceContainerHighest,
        outline = t.outline,
        outlineVariant = t.outlineVariant,
        inverseSurface = t.inverseSurface,
        inverseOnSurface = t.inverseOnSurface,
        inversePrimary = t.inversePrimary,
        error = Color(0xFFBA1A1A),
        onError = Color.White,
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF410002),
    )
}

@Composable
fun ArchiveStalkTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    colorPalette: AppColorPalette = AppColorPalette.PURPLE,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }

    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> buildDarkScheme(colorPalette)
        else -> buildLightScheme(colorPalette)
    }

    // The in-app theme can differ from the system one, so bar icons must follow darkTheme.
    val activity = LocalActivity.current as? ComponentActivity
    DisposableEffect(activity, darkTheme) {
        activity?.run {
            val style = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT) { darkTheme }
            enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isNavigationBarContrastEnforced = false
            }
        }
        onDispose {}
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = ExpressiveQsShapes,
        content = content,
    )
}
