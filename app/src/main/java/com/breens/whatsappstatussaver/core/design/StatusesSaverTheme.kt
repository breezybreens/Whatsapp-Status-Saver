package com.breens.whatsappstatussaver.core.design

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import com.breens.whatsappstatussaver.preferences.domain.ThemeMode
import io.github.joelkanyi.jenga.foundation.brand.JengaCornerStyle
import io.github.joelkanyi.jenga.foundation.brand.darkColors
import io.github.joelkanyi.jenga.foundation.brand.lightColors
import io.github.joelkanyi.jenga.foundation.brand.jengaBrand
import io.github.joelkanyi.jenga.theme.JengaTheme

/** Brand green (spec 2.1 R1, decision log). Jenga derives the rest of the palette from it. */
private val Brand = jengaBrand(
    seed = Color(0xFF0B7A5C),
    corner = JengaCornerStyle.Rounded,
)

/**
 * The app theme: Jenga with our brand colours, in light or dark depending on [mode].
 *
 * The brand and neutral roles are pinned to the prototype's values (`docs/prototype/index.html`)
 * rather than the seed's derived tones: green-tinted greys instead of Jenga's cool defaults, and
 * the brighter `#3DD6A3` accent in dark so it keeps its contrast on dark surfaces.
 */
@Composable
fun StatusesSaverTheme(
    mode: ThemeMode,
    content: @Composable () -> Unit,
) {
    val dark = mode.isDark()
    val colors = if (dark) {
        Brand.darkColors().copy(
            brand = Color(0xFF3DD6A3),
            onBrand = Color(0xFF04261B),
            brandSubtle = Color(0xFF12352B),
            onBrandSubtle = Color(0xFF9BEDD2),
            background = Color(0xFF0E1312),
            surface = Color(0xFF171E1C),
            surfaceVariant = Color(0xFF222B28),
            surfaceSunk = Color(0xFF0E1312),
            border = Color(0xFF2A3431),
        )
    } else {
        Brand.lightColors().copy(
            brand = Color(0xFF0B7A5C),
            onBrand = Color.White,
            brandSubtle = Color(0xFFE1F2EB),
            onBrandSubtle = Color(0xFF0A5E47),
            background = Color(0xFFF6F8F7),
            surface = Color.White,
            surfaceVariant = Color(0xFFE9EEEC),
            surfaceSunk = Color(0xFFE9EEEC),
            border = Color(0xFFE1E6E4),
        )
    }
    JengaTheme(brand = Brand, darkTheme = dark, colors = colors, content = content)
}

/** Whether [this] mode resolves to dark right now. */
@Composable
@ReadOnlyComposable
fun ThemeMode.isDark(): Boolean = when (this) {
    ThemeMode.System -> isSystemInDarkTheme()
    ThemeMode.Light -> false
    ThemeMode.Dark -> true
}
