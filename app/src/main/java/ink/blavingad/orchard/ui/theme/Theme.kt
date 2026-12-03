package ink.blavingad.orchard.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ink.blavingad.orchard.data.ThemeMode

// Generated from Orchard's brand red #BF3747 (the apple logo color).
private val LightColors = lightColorScheme(
    primary = Color(0xFFAF2B3D),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDADA),
    onPrimaryContainer = Color(0xFF40000B),
    secondary = Color(0xFF765657),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFDADA),
    onSecondaryContainer = Color(0xFF2C1516),
    tertiary = Color(0xFF76592F),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDDB0),
    onTertiaryContainer = Color(0xFF291800),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFFFF8F7),
    onBackground = Color(0xFF231919),
    surface = Color(0xFFFFF8F7),
    onSurface = Color(0xFF231919),
    surfaceVariant = Color(0xFFF4DDDD),
    onSurfaceVariant = Color(0xFF534343),
    outline = Color(0xFF857373),
    outlineVariant = Color(0xFFD8C2C1),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFF0F0),
    surfaceContainer = Color(0xFFFCEAE9),
    surfaceContainerHigh = Color(0xFFF6E4E3),
    surfaceContainerHighest = Color(0xFFF0DEDD),
    inverseSurface = Color(0xFF392E2D),
    inverseOnSurface = Color(0xFFFFEDEB),
    inversePrimary = Color(0xFFFFB3B5),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFFB3B5),
    onPrimary = Color(0xFF680017),
    primaryContainer = Color(0xFF8E0F28),
    onPrimaryContainer = Color(0xFFFFDADA),
    secondary = Color(0xFFE6BDBD),
    onSecondary = Color(0xFF44292A),
    secondaryContainer = Color(0xFF5D3F40),
    onSecondaryContainer = Color(0xFFFFDADA),
    tertiary = Color(0xFFE6C18D),
    onTertiary = Color(0xFF422C05),
    tertiaryContainer = Color(0xFF5B421A),
    onTertiaryContainer = Color(0xFFFFDDB0),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF1A1111),
    onBackground = Color(0xFFF0DEDD),
    surface = Color(0xFF1A1111),
    onSurface = Color(0xFFF0DEDD),
    surfaceVariant = Color(0xFF534343),
    onSurfaceVariant = Color(0xFFD8C2C1),
    outline = Color(0xFFA08C8C),
    outlineVariant = Color(0xFF534343),
    surfaceContainerLowest = Color(0xFF140C0C),
    surfaceContainerLow = Color(0xFF231919),
    surfaceContainer = Color(0xFF271D1D),
    surfaceContainerHigh = Color(0xFF322827),
    surfaceContainerHighest = Color(0xFF3D3232),
    inverseSurface = Color(0xFFF0DEDD),
    inverseOnSurface = Color(0xFF392E2D),
    inversePrimary = Color(0xFFAF2B3D),
)

/** Status colours: green only healthy, amber only in progress, red only broken. */
@Immutable
data class StatusColors(
    val healthy: Color,
    val healthyContainer: Color,
    val progress: Color,
    val progressContainer: Color,
    val failed: Color,
    val failedContainer: Color,
    val idle: Color,
    val idleContainer: Color,
    val info: Color,
    val infoContainer: Color,
)

private val LightStatus = StatusColors(
    healthy = Color(0xFF1E7A3A), healthyContainer = Color(0xFFD5F5DC),
    progress = Color(0xFF9A5B00), progressContainer = Color(0xFFFFE7C2),
    failed = Color(0xFFBA1A1A), failedContainer = Color(0xFFFFDAD6),
    idle = Color(0xFF6F6363), idleContainer = Color(0xFFEDE3E2),
    info = Color(0xFF2B5EA7), infoContainer = Color(0xFFDCE6FA),
)

private val DarkStatus = StatusColors(
    healthy = Color(0xFF7ADB93), healthyContainer = Color(0xFF103D1E),
    progress = Color(0xFFFFC266), progressContainer = Color(0xFF4A3000),
    failed = Color(0xFFFFB4AB), failedContainer = Color(0xFF5C1010),
    idle = Color(0xFFB3A6A5), idleContainer = Color(0xFF352B2A),
    info = Color(0xFF9EC1FF), infoContainer = Color(0xFF15305A),
)

val LocalStatusColors = staticCompositionLocalOf { LightStatus }

object OrchardTokens {
    val status: StatusColors
        @Composable @ReadOnlyComposable get() = LocalStatusColors.current
}

private val ExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(34.dp),
)

private fun expressiveTypography(): Typography {
    val base = Typography()
    return base.copy(
        displaySmall = base.displaySmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp),
        headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp),
        headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.25).sp),
        headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
        titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        titleSmall = base.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        labelMedium = base.labelMedium.copy(fontWeight = FontWeight.Medium),
    )
}

val MonoStyle = TextStyle(
    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
    fontSize = 12.sp,
    lineHeight = 17.sp,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OrchardTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val scheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> DarkColors
        else -> LightColors
    }
    CompositionLocalProvider(LocalStatusColors provides if (dark) DarkStatus else LightStatus) {
        MaterialExpressiveTheme(
            colorScheme = scheme,
            motionScheme = MotionScheme.expressive(),
            shapes = ExpressiveShapes,
            typography = expressiveTypography(),
            content = content,
        )
    }
}

/** True when the active scheme is dark (works with dynamic colour too). */
val isDarkScheme: Boolean
    @Composable @ReadOnlyComposable
    get() = MaterialTheme.colorScheme.surface.let { (it.red + it.green + it.blue) / 3f < 0.5f }
