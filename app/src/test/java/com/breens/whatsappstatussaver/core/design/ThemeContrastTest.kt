package com.breens.whatsappstatussaver.core.design

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import io.github.joelkanyi.jenga.foundation.color.JengaColors
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spec 2.1 R7: body text keeps at least 4.5:1 contrast in both themes. */
class ThemeContrastTest {

    @Test
    fun lightTextMeetsContrast() = checkText(lightPalette(), "light")

    @Test
    fun darkTextMeetsContrast() = checkText(darkPalette(), "dark")

    private fun checkText(colors: JengaColors, theme: String) {
        val pairs = listOf(
            "textPrimary on background" to (colors.textPrimary to colors.background),
            "textPrimary on surface" to (colors.textPrimary to colors.surface),
            "textMuted on background" to (colors.textMuted to colors.background),
            "textMuted on surface" to (colors.textMuted to colors.surface),
            "textMuted on surfaceSunk" to (colors.textMuted to colors.surfaceSunk),
            "onBrand on brand" to (colors.onBrand to colors.brand),
            "onBrandSubtle on brandSubtle" to (colors.onBrandSubtle to colors.brandSubtle),
            "brand on surface" to (colors.brand to colors.surface),
        )
        val failures = pairs.mapNotNull { (name, pair) ->
            val ratio = contrast(pair.first, pair.second)
            if (ratio < 4.5) "$name: ${"%.2f".format(ratio)}:1" else null
        }
        assertTrue("$theme theme below 4.5:1 → $failures", failures.isEmpty())
    }

    private fun contrast(a: Color, b: Color): Double {
        val (light, dark) = listOf(a.luminance().toDouble(), b.luminance().toDouble()).sortedDescending()
        return (light + 0.05) / (dark + 0.05)
    }
}
