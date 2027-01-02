package com.jaseruss.coopertube.ui.kid

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KidThemeTest {
    private fun contrast(a: Color, b: Color): Float {
        val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
        return (light + 0.05f) / (dark + 0.05f)
    }

    @Test
    fun `text can be read in every theme`() = KidTheme.entries.forEach { theme ->
        val colors = theme.colors
        mapOf(
            "text on cards" to (colors.onSurface to colors.surfaceContainer),
            "soft text on cards" to (colors.onSurfaceVariant to colors.surfaceContainer),
            "text on the page" to (colors.onSurface to colors.surface),
            "text on main buttons" to (colors.onPrimary to colors.primary),
            "text on other buttons" to (colors.onSecondaryContainer to colors.secondaryContainer),
        ).forEach { (what, pair) ->
            val contrast = contrast(pair.first, pair.second)
            assertTrue("$theme: $what has a contrast of only $contrast", contrast >= 4.5f)
        }
        theme.accents.forEach { assertTrue("$theme: $it", contrast(KidTheme.INK, it) >= 4.5f) }
    }

    @Test
    fun `an unknown or missing name gives the default theme`() {
        assertEquals(KidTheme.DEFAULT, KidTheme.named(null))
        assertEquals(KidTheme.DEFAULT, KidTheme.named("UNDERWORLD"))
        KidTheme.entries.forEach { assertEquals(it, KidTheme.named(it.name)) }
    }
}
