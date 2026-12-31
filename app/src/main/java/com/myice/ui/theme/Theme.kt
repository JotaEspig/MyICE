package com.myice.ui.theme

import android.graphics.Typeface
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.myice.data.AppSettings
import com.myice.data.LayoutId
import com.myice.data.PaletteId
import com.myice.data.ThemeMode
import kotlinx.coroutines.delay
import java.time.LocalTime

data class IcePalette(
    val bg: Color,
    val bg2: Color,
    val s1: Color,
    val s2: Color,
    val line: Color,
    val fg: Color,
    val mut: Color,
    val acc: Color,
    val accFg: Color,
    val dark: Boolean,
) {
    val bgBrush: Brush get() = Brush.linearGradient(listOf(bg, bg2))
}

private fun pal(
    bg: Long, bg2: Long, s1: Long, s2: Long, line: Long,
    fg: Long, mut: Long, acc: Long, accFg: Long, dark: Boolean,
) = IcePalette(Color(bg), Color(bg2), Color(s1), Color(s2), Color(line), Color(fg), Color(mut), Color(acc), Color(accFg), dark)

fun palette(id: PaletteId, dark: Boolean): IcePalette = when (id) {
    PaletteId.GRAFITE -> if (dark)
        pal(0xFF0A0B0D, 0xFF0A0B0D, 0xFF16181C, 0xFF22252B, 0x14FFFFFF, 0xFFF3F4F6, 0xFF8D939E, 0xFF3B8CFF, 0xFFFFFFFF, true)
    else
        pal(0xFFE4E7EC, 0xFFE4E7EC, 0xFFFFFFFF, 0xFFF0F2F5, 0x14000000, 0xFF121418, 0xFF5B616C, 0xFF1A66E0, 0xFFFFFFFF, false)

    PaletteId.OCEANO -> if (dark)
        pal(0xFF061A3D, 0xFF0C3C84, 0x14FFFFFF, 0x24FFFFFF, 0x309CC4FF, 0xFFEEF5FF, 0xFF9DB6DC, 0xFF5CC8FF, 0xFF04213F, true)
    else
        pal(0xFFE3EDFC, 0xFFC4DBFA, 0xC4FFFFFF, 0xFFFFFFFF, 0x221559C9, 0xFF0B2550, 0xFF4A648D, 0xFF1559C9, 0xFFFFFFFF, false)

    PaletteId.AMBAR -> if (dark)
        pal(0xFF110F12, 0xFF110F12, 0xFF1D191C, 0xFF2A2428, 0x1CFFB36B, 0xFFF7EFE6, 0xFFA8998B, 0xFFFF9A2E, 0xFF1C1004, true)
    else
        pal(0xFFF1EAE2, 0xFFF1EAE2, 0xFFFFFAF4, 0xFFFFFFFF, 0x16A05600, 0xFF24180C, 0xFF7A6550, 0xFFC96400, 0xFFFFFFFF, false)

    PaletteId.PISTA -> if (dark)
        pal(0xFF0C0C0E, 0xFF0C0C0E, 0xFF18171A, 0xFF242226, 0x1CFF3B4E, 0xFFF5F3F4, 0xFF98939A, 0xFFFF3B4E, 0xFFFFFFFF, true)
    else
        pal(0xFFEBEBEE, 0xFFEBEBEE, 0xFFFFFFFF, 0xFFF6F5F7, 0x14000000, 0xFF161418, 0xFF615B66, 0xFFE0182F, 0xFFFFFFFF, false)
}

val DisplayFont: FontFamily = FontFamily(Typeface.create("sans-serif-condensed", Typeface.NORMAL))

val LocalIce = staticCompositionLocalOf { palette(PaletteId.GRAFITE, true) }
/** 1% da menor dimensão da tela: o mesmo "cqmin" usado nos protótipos. */
val LocalU = compositionLocalOf { 4.dp }
val LocalLand = compositionLocalOf { true }
val LocalLayout = compositionLocalOf { LayoutId.A }
val LocalSettings = compositionLocalOf { AppSettings() }
/** MyICE está em tela dividida (com o Waze/Maps ao lado). */
val LocalSplit = compositionLocalOf { false }

@Composable
@ReadOnlyComposable
fun Float.u(): Dp = LocalU.current * this

@Composable
@ReadOnlyComposable
fun Float.us(): TextUnit = with(LocalDensity.current) { (LocalU.current * this@us).toSp() }

@Composable
fun IceTheme(settings: AppSettings, content: @Composable () -> Unit) {
    val sys = isSystemInDarkTheme()
    val hour by produceState(LocalTime.now().hour) {
        while (true) {
            delay(60_000)
            value = LocalTime.now().hour
        }
    }
    val dark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> sys
        ThemeMode.SCHEDULE -> hour >= 18 || hour < 6
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val p = palette(settings.palette, dark)
    val scheme = if (dark) darkColorScheme(
        primary = p.acc, onPrimary = p.accFg, background = p.bg, onBackground = p.fg,
        surface = p.s1, onSurface = p.fg, surfaceVariant = p.s2, onSurfaceVariant = p.mut, outline = p.mut,
    ) else lightColorScheme(
        primary = p.acc, onPrimary = p.accFg, background = p.bg, onBackground = p.fg,
        surface = p.s1, onSurface = p.fg, surfaceVariant = p.s2, onSurfaceVariant = p.mut, outline = p.mut,
    )
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(
            LocalIce provides p,
            LocalContentColor provides p.fg,
            LocalSettings provides settings,
            LocalLayout provides settings.layout,
            content = content,
        )
    }
}
