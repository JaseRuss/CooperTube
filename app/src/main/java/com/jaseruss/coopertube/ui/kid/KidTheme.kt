package com.jaseruss.coopertube.ui.kid

import androidx.annotation.StringRes
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jaseruss.coopertube.R

/** The worlds a child can pick for the home and player pages. The names are saved, so don't rename them. */
enum class KidTheme(
    @StringRes val title: Int,
    val isDark: Boolean,
    val colors: ColorScheme,
    /** Bright enough for [INK] to be read on every one of them. */
    val accents: List<Color>,
) {
    SPACE(
        R.string.theme_space,
        isDark = true,
        colors = scheme(
            isDark = true,
            primary = Color(0xFFFFC93C), onPrimary = Color(0xFF2A1E00),
            page = Color(0xFF12143A), card = Color(0xFF262B63), cardHigh = Color(0xFF363C7E),
            text = Color(0xFFF4F4FF), softText = Color(0xFFC3C8F5),
        ),
        accents = listOf(Color(0xFFFFC93C), Color(0xFF7BE0FF), Color(0xFFFF9BC8), Color(0xFF9DF08B), Color(0xFFC9A8FF)),
    ),
    OCEAN(
        R.string.theme_ocean,
        isDark = false,
        colors = scheme(
            isDark = false,
            primary = Color(0xFFFF8A4C), onPrimary = Color(0xFF331000),
            page = Color(0xFFBFEFFA), card = Color(0xFFF3FCFF), cardHigh = Color(0xFFD5F1FA),
            text = Color(0xFF06304F), softText = Color(0xFF34597A),
        ),
        accents = listOf(Color(0xFFFF9D66), Color(0xFF5FD9D0), Color(0xFFFFD45C), Color(0xFFFF9BB0), Color(0xFF8CC8FF)),
    ),
    DINOSAURS(
        R.string.theme_dinosaurs,
        isDark = false,
        colors = scheme(
            isDark = false,
            primary = Color(0xFF2F7D32), onPrimary = Color.White,
            page = Color(0xFFDDF3C4), card = Color(0xFFFFFDEF), cardHigh = Color(0xFFEDF3CF),
            text = Color(0xFF1F3311), softText = Color(0xFF4A5E38),
        ),
        accents = listOf(Color(0xFF9BD85A), Color(0xFFFFB552), Color(0xFF6FD6B4), Color(0xFFFFE066), Color(0xFFFF9C7A)),
    ),
    BRICKS(
        R.string.theme_bricks,
        isDark = false,
        colors = scheme(
            isDark = false,
            primary = Color(0xFFD62828), onPrimary = Color.White,
            page = Color(0xFFBDE4FF), card = Color.White, cardHigh = Color(0xFFE6F1FA),
            text = Color(0xFF1C2541), softText = Color(0xFF4B5675),
        ),
        accents = listOf(Color(0xFFFFD60A), Color(0xFFFF7B6B), Color(0xFF6BD66F), Color(0xFF6DB8FF), Color(0xFFFFA23F)),
    ),
    CAMPING(
        R.string.theme_camping,
        isDark = true,
        colors = scheme(
            isDark = true,
            primary = Color(0xFFFFB454), onPrimary = Color(0xFF2E1900),
            page = Color(0xFF12293A), card = Color(0xFF1F4F55), cardHigh = Color(0xFF2E646A),
            text = Color(0xFFF3F7EE), softText = Color(0xFFBCD3D2),
        ),
        accents = listOf(Color(0xFFFFB454), Color(0xFF9AD989), Color(0xFFFF9077), Color(0xFF8FD3E8), Color(0xFFF6DD7C)),
    ),
    RAINBOW(
        R.string.theme_rainbow,
        isDark = false,
        colors = scheme(
            isDark = false,
            primary = Color(0xFFC2186B), onPrimary = Color.White,
            page = Color(0xFFFFE3F2), card = Color(0xFFFFFAFD), cardHigh = Color(0xFFFBE4F3),
            text = Color(0xFF41143C), softText = Color(0xFF704A6B),
        ),
        accents = listOf(Color(0xFFFF9ECF), Color(0xFFFFCF5C), Color(0xFF93E07F), Color(0xFF86CBFF), Color(0xFFCBA6FF)),
    );

    companion object {
        val DEFAULT = SPACE

        /** For icons and letters on top of an accent colour. */
        val INK = Color(0xFF1B1B2F)

        /** A name that isn't known, such as one from a newer version, gives the default. */
        fun named(name: String?) = entries.find { it.name == name } ?: DEFAULT
    }
}

private fun scheme(
    isDark: Boolean,
    primary: Color,
    onPrimary: Color,
    page: Color,
    card: Color,
    cardHigh: Color,
    text: Color,
    softText: Color,
): ColorScheme = (if (isDark) darkColorScheme() else lightColorScheme()).copy(
    primary = primary,
    onPrimary = onPrimary,
    primaryContainer = primary,
    onPrimaryContainer = onPrimary,
    secondaryContainer = cardHigh,
    onSecondaryContainer = text,
    background = page,
    onBackground = text,
    surface = page,
    onSurface = text,
    surfaceVariant = cardHigh,
    onSurfaceVariant = softText,
    surfaceTint = primary,
    outline = softText,
    surfaceContainerLowest = card,
    surfaceContainerLow = card,
    surfaceContainer = card,
    surfaceContainerHigh = card,
    surfaceContainerHighest = cardHigh,
)

private val Fredoka = FontFamily(
    Font(R.font.fredoka_medium, FontWeight.Normal),
    Font(R.font.fredoka_semibold, FontWeight.SemiBold),
)

/** One step bigger than usual for what a child reads. */
private val KidTypography = Typography().run {
    copy(
        headlineMedium = headlineMedium.copy(fontFamily = Fredoka, fontWeight = FontWeight.SemiBold),
        headlineSmall = headlineSmall.copy(fontFamily = Fredoka, fontWeight = FontWeight.SemiBold),
        titleLarge = titleLarge.copy(fontFamily = Fredoka, fontWeight = FontWeight.SemiBold),
        titleMedium = titleMedium.copy(fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 18.sp),
        titleSmall = titleSmall.copy(
            fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 21.sp,
        ),
        bodyLarge = bodyLarge.copy(fontFamily = Fredoka, fontSize = 17.sp),
        bodyMedium = bodyMedium.copy(fontFamily = Fredoka, fontSize = 15.sp),
        bodySmall = bodySmall.copy(fontFamily = Fredoka, fontSize = 14.sp),
        labelLarge = labelLarge.copy(fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
        labelMedium = labelMedium.copy(fontFamily = Fredoka, fontSize = 13.sp),
    )
}

private val KidShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

val LocalKidTheme = staticCompositionLocalOf { KidTheme.DEFAULT }

/** For the pages a child uses. The adults' pages keep the plain CooperTubeTheme, so the two are easy to tell apart. */
@Composable
fun KidThemed(theme: KidTheme, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = theme.colors, typography = KidTypography, shapes = KidShapes) {
        CompositionLocalProvider(
            LocalKidTheme provides theme,
            LocalContentColor provides theme.colors.onSurface,
            content = content,
        )
    }
}
