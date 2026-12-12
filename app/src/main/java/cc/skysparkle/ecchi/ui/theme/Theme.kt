package cc.skysparkle.ecchi.ui.theme

import android.graphics.Typeface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Палитра Ecchi: почти чёрный фон, светлый текст и один яркий розовый акцент. */
object Ecchi {
    val Ink = Color(0xFF0D0C10)
    val Paper = Color(0xFFF6F4F8)
    val Surface = Color(0xFF17151C)
    val SurfaceHigh = Color(0xFF221F29)
    val Line = Color(0xFF2E2A36)
    val Muted = Color(0xFF9A95A3)
    val Dim = Color(0xFF625D6B)
    val Accent = Color(0xFFFF3D8B)
    val AccentDeep = Color(0xFF8E1450)
    val Scrim = Color(0x8C000000)

    /** Узкий жирный шрифт для крупных заголовков. */
    val Condensed: FontFamily = FontFamily(Typeface.create("sans-serif-condensed", Typeface.BOLD))
}

private val scheme = darkColorScheme(
    primary = Ecchi.Accent,
    onPrimary = Color.White,
    secondary = Ecchi.Muted,
    onSecondary = Ecchi.Ink,
    background = Ecchi.Ink,
    onBackground = Ecchi.Paper,
    surface = Ecchi.Surface,
    onSurface = Ecchi.Paper,
    surfaceVariant = Ecchi.SurfaceHigh,
    onSurfaceVariant = Ecchi.Muted,
    surfaceContainerHigh = Ecchi.SurfaceHigh,
    outline = Ecchi.Line,
    error = Ecchi.Accent,
    onError = Color.White,
)

private val typography = Typography(
    displayLarge = TextStyle(
        fontFamily = Ecchi.Condensed,
        fontWeight = FontWeight.Bold,
        fontSize = 44.sp,
        lineHeight = 42.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = Ecchi.Condensed,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        letterSpacing = 0.5.sp,
    ),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 20.sp),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 13.sp, lineHeight = 18.sp),
    labelSmall = TextStyle(fontSize = 11.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.Medium),
)

@Composable
fun EcchiTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = typography, content = content)
}
