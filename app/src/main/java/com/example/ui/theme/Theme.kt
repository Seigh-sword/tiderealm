package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.AppThemeId

val PixelFont = FontFamily(Font(R.font.press_start_2p, FontWeight.Normal))
val BodyFont = FontFamily(Font(R.font.plus_jakarta_sans, FontWeight.Normal))
val MonoFont = FontFamily(Font(R.font.jetbrains_mono, FontWeight.Normal))

data class TiderPalette(
    val id: AppThemeId,
    val bg: Color,
    val surface: Color,
    val card: Color,
    val primary: Color,
    val secondary: Color,
    val gold: Color,
    val danger: Color,
    val good: Color,
    val text: Color,
    val textMuted: Color,
    val border: Color,
    val isDark: Boolean
)

val TideDuskPalette = TiderPalette(
    id = AppThemeId.TIDE_DUSK,
    bg = Color(0xFF0A1120),
    surface = Color(0xFF121C33),
    card = Color(0xFF192642),
    primary = Color(0xFF67E8F9),
    secondary = Color(0xFFC9A8FF),
    gold = Color(0xFFFFD94D),
    danger = Color(0xFFF87171),
    good = Color(0xFF7DFF9A),
    text = Color(0xFFF0F5FF),
    textMuted = Color(0xFF9EB0D6),
    border = Color(0xFF2D416B),
    isDark = true
)

val SunlitHarborPalette = TiderPalette(
    id = AppThemeId.SUNLIT_HARBOR,
    bg = Color(0xFFF3ECDD),
    surface = Color(0xFFE7DEC9),
    card = Color(0xFFFFFBF2),
    primary = Color(0xFF1D6299),
    secondary = Color(0xFF2A8A73),
    gold = Color(0xFFD98A16),
    danger = Color(0xFFC83A3A),
    good = Color(0xFF257D44),
    text = Color(0xFF182230),
    textMuted = Color(0xFF566375),
    border = Color(0xFFC4B699),
    isDark = false
)

val EmberForgePalette = TiderPalette(
    id = AppThemeId.EMBER_FORGE,
    bg = Color(0xFF171010),
    surface = Color(0xFF241816),
    card = Color(0xFF32201D),
    primary = Color(0xFFF28A2E),
    secondary = Color(0xFFFFC46B),
    gold = Color(0xFFFFD23E),
    danger = Color(0xFFE84A5F),
    good = Color(0xFF9FE8AE),
    text = Color(0xFFFFF3E8),
    textMuted = Color(0xFFC9A899),
    border = Color(0xFF5A372E),
    isDark = true
)

val OledAbyssPalette = TiderPalette(
    id = AppThemeId.OLED_ABYSS,
    bg = Color(0xFF000000),
    surface = Color(0xFF0B0E14),
    card = Color(0xFF121824),
    primary = Color(0xFF3FD2E6),
    secondary = Color(0xFF9A6EE8),
    gold = Color(0xFFFFD94D),
    danger = Color(0xFFFF5C75),
    good = Color(0xFF5CFF9B),
    text = Color(0xFFF4F8FF),
    textMuted = Color(0xFF8395B0),
    border = Color(0xFF243044),
    isDark = true
)

fun paletteFor(id: AppThemeId): TiderPalette = when (id) {
    AppThemeId.TIDE_DUSK -> TideDuskPalette
    AppThemeId.SUNLIT_HARBOR -> SunlitHarborPalette
    AppThemeId.EMBER_FORGE -> EmberForgePalette
    AppThemeId.OLED_ABYSS -> OledAbyssPalette
}

val LocalTiderPalette = staticCompositionLocalOf { TideDuskPalette }

private val TiderTypography = Typography(
    displaySmall = TextStyle(fontFamily = PixelFont, fontSize = 20.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontFamily = PixelFont, fontSize = 12.sp, lineHeight = 18.sp),
    titleSmall = TextStyle(fontFamily = PixelFont, fontSize = 10.sp, lineHeight = 15.sp),
    bodyMedium = TextStyle(fontFamily = BodyFont, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = BodyFont, fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontFamily = PixelFont, fontSize = 10.sp, lineHeight = 14.sp),
    labelMedium = TextStyle(fontFamily = MonoFont, fontSize = 11.sp, lineHeight = 15.sp),
    labelSmall = TextStyle(fontFamily = MonoFont, fontSize = 10.sp, lineHeight = 13.sp)
)

@Composable
fun TiderTheme(themeId: AppThemeId, content: @Composable () -> Unit) {
    val p = paletteFor(themeId)
    val scheme = if (p.isDark) {
        darkColorScheme(
            primary = p.primary,
            onPrimary = Color(0xFF06101B),
            secondary = p.secondary,
            tertiary = p.gold,
            background = p.bg,
            surface = p.surface,
            surfaceVariant = p.card,
            onBackground = p.text,
            onSurface = p.text,
            onSurfaceVariant = p.textMuted,
            error = p.danger,
            outline = p.border
        )
    } else {
        lightColorScheme(
            primary = p.primary,
            onPrimary = Color.White,
            secondary = p.secondary,
            tertiary = p.gold,
            background = p.bg,
            surface = p.surface,
            surfaceVariant = p.card,
            onBackground = p.text,
            onSurface = p.text,
            onSurfaceVariant = p.textMuted,
            error = p.danger,
            outline = p.border
        )
    }
    CompositionLocalProvider(LocalTiderPalette provides p) {
        MaterialTheme(
            colorScheme = scheme,
            typography = TiderTypography,
            content = content
        )
    }
}
