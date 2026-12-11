package com.noir.viewer.ui.theme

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

/** Монохромная палитра: #111111 / #F6F6F6 и серые между ними. */
object Noir {
    val Ink = Color(0xFF111111)
    val Paper = Color(0xFFF6F6F6)
    val Surface = Color(0xFF1A1A1A)
    val SurfaceHigh = Color(0xFF242424)
    val Line = Color(0xFF2E2E2E)
    val Muted = Color(0xFF8C8C8C)
    val Dim = Color(0xFF5C5C5C)
    val Glass = Color(0x33F6F6F6)
    val Scrim = Color(0x8C000000)

    /** Узкий жирный шрифт для крупных постерных заголовков. */
    val Condensed: FontFamily = FontFamily(Typeface.create("sans-serif-condensed", Typeface.BOLD))
}

private val scheme = darkColorScheme(
    primary = Noir.Paper,
    onPrimary = Noir.Ink,
    secondary = Noir.Muted,
    onSecondary = Noir.Ink,
    background = Noir.Ink,
    onBackground = Noir.Paper,
    surface = Noir.Surface,
    onSurface = Noir.Paper,
    surfaceVariant = Noir.SurfaceHigh,
    onSurfaceVariant = Noir.Muted,
    outline = Noir.Line,
    error = Noir.Paper,
    onError = Noir.Ink,
)

private val typography = Typography(
    displayLarge = TextStyle(
        fontFamily = Noir.Condensed,
        fontWeight = FontWeight.Bold,
        fontSize = 56.sp,
        lineHeight = 52.sp,
        letterSpacing = (-1).sp,
    ),
    headlineMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 28.sp, letterSpacing = (-0.5).sp),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 20.sp),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 13.sp, lineHeight = 18.sp),
    labelSmall = TextStyle(fontSize = 11.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.Medium),
)

@Composable
fun NoirTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = typography, content = content)
}
