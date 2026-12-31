package com.myice.ui

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.myice.AppExit
import com.myice.Launcher
import com.myice.data.AppSettings
import com.myice.data.LayoutId
import com.myice.data.MusicApp
import com.myice.ui.theme.LocalSettings
import com.myice.ui.theme.DisplayFont
import com.myice.ui.theme.LocalIce
import com.myice.ui.theme.LocalLand
import com.myice.ui.theme.LocalLayout
import com.myice.ui.theme.LocalU
import com.myice.ui.theme.u
import com.myice.ui.theme.us

enum class Screen { HOME, NAV, MUSIC, APPS, SETTINGS }

@Composable
fun IceRoot(settings: AppSettings, onBackAtHome: () -> Unit) {
    var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
    BackHandler { if (screen != Screen.HOME) screen = Screen.HOME else onBackAtHome() }

    val ctx = LocalContext.current
    var hasLoc by remember { mutableStateOf(ctx.hasLocationPerm()) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        hasLoc = ctx.hasLocationPerm()
    }
    LaunchedEffect(Unit) {
        if (!hasLoc) permLauncher.launch(
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        )
    }
    val tick = rememberResumeTick()
    LaunchedEffect(tick) { hasLoc = ctx.hasLocationPerm() }

    val loc = rememberLocation(hasLoc)
    val wx = rememberWeather(loc)
    val p = LocalIce.current

    BoxWithConstraints(
        Modifier.fillMaxSize().background(p.bgBrush).windowInsetsPadding(WindowInsets.displayCutout)
    ) {
        val land = maxWidth > maxHeight
        val u = (if (land) maxHeight else maxWidth) / 100f
        CompositionLocalProvider(
            LocalU provides u,
            LocalLand provides land,
            LocalLocation provides loc,
            LocalWeather provides wx,
        ) {
            Shell(screen) { screen = it }
        }
    }
}

@Composable
private fun Shell(screen: Screen, go: (Screen) -> Unit) {
    val l = LocalLayout.current
    val land = LocalLand.current
    val content: @Composable (Modifier) -> Unit = { m ->
        Box(m.padding(2f.u())) { ScreenContent(screen, go) }
    }
    when {
        l == LayoutId.A && land -> Row(Modifier.fillMaxSize()) {
            Dock(true, screen, go, Modifier.width(15f.u()).fillMaxHeight())
            content(Modifier.weight(1f).fillMaxHeight())
        }
        l == LayoutId.C && land -> Row(Modifier.fillMaxSize()) {
            Dock(true, screen, go, Modifier.width(13f.u()).fillMaxHeight())
            Column(Modifier.weight(1f).fillMaxHeight()) {
                StatusBar(Modifier.fillMaxWidth().height(8f.u()))
                content(Modifier.weight(1f).fillMaxWidth())
            }
        }
        else -> Column(Modifier.fillMaxSize()) {
            StatusBar(Modifier.fillMaxWidth().height((if (land) 8f else 10f).u()))
            content(Modifier.weight(1f).fillMaxWidth())
            Dock(false, screen, go, Modifier.fillMaxWidth().height((if (land) 13f else 17f).u()))
        }
    }
}

@Composable
private fun ScreenContent(screen: Screen, go: (Screen) -> Unit) {
    when (screen) {
        Screen.HOME -> HomeScreen(go)
        Screen.NAV -> NavScreen()
        Screen.MUSIC -> MusicScreen()
        Screen.APPS -> AppsScreen(go)
        Screen.SETTINGS -> SettingsScreen()
    }
}

@Composable
fun StatusBar(modifier: Modifier) {
    val p = LocalIce.current
    val now = rememberNow()
    val wx = LocalWeather.current
    val bat = rememberBattery()
    Row(
        modifier.padding(horizontal = 3f.u()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2f.u()),
    ) {
        Text(now.format(HHMM), fontFamily = DisplayFont, fontWeight = FontWeight.SemiBold, fontSize = 4.2f.us())
        Spacer(Modifier.weight(1f))
        if (wx != null) {
            Icon(weatherIcon(wx), null, Modifier.size(3.6f.u()), tint = WeatherYellow)
            Text("${wx.tempC}°", fontSize = 3.2f.us(), color = p.mut)
        }
        if (bat != null) {
            Icon(Icons.Filled.BatteryStd, null, Modifier.size(3.6f.u()), tint = p.mut)
            Text("$bat%", fontSize = 3.2f.us(), color = p.mut)
        }
        // No 16:9 dos layouts A e C o Sair fica no dock lateral.
        val l = LocalLayout.current
        if (!(LocalLand.current && (l == LayoutId.A || l == LayoutId.C))) ExitButton()
    }
}

private data class DockItem(val screen: Screen?, val icon: ImageVector, val label: String, val tile: Color?)

/** Itens do dock (a cor da Música segue o player escolhido em Ajustes). */
@Composable
private fun dockItems(): List<DockItem> {
    val s = LocalSettings.current
    return listOf(
        DockItem(Screen.HOME, Icons.Filled.Home, "Início", null),
        DockItem(Screen.NAV, Icons.Filled.Navigation, "Navegar", Color(0xFF20B5E8)),
        DockItem(Screen.MUSIC, Icons.Filled.MusicNote, "Música", if (s.musicApp == MusicApp.YTMUSIC) Color(0xFFE5243B) else Color(0xFF1DB954)),
        DockItem(Screen.APPS, Icons.Filled.Apps, "Apps", null),
        DockItem(Screen.SETTINGS, Icons.Filled.Settings, "Ajustes", null),
    )
}

@Composable
private fun Dock(vertical: Boolean, screen: Screen, go: (Screen) -> Unit, modifier: Modifier) {
    val p = LocalIce.current
    val l = LocalLayout.current
    val ctx = LocalContext.current
    val bg = if (l == LayoutId.C) Color.Transparent else p.s1
    val onItem: (DockItem) -> Unit = { it.screen?.let(go) }
    val line = p.line
    val items = dockItems()
    val m = modifier.background(bg).drawBehind {
        if (l == LayoutId.C) return@drawBehind
        if (vertical) drawLine(line, Offset(size.width, 0f), Offset(size.width, size.height), 1.dp.toPx())
        else drawLine(line, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx())
    }
    if (vertical) {
        BoxWithConstraints(m) {
            // Cabe tudo na altura disponível (ex.: metade da tela em tela dividida deitada).
            val showClock = l == LayoutId.A && maxHeight > 60f.u() * 2
            val slots = items.size + 2.2f + (if (showClock) 1f else 0f)
            val gap = 1.2f.u()
            val fit = (maxHeight - 4f.u() - gap * slots) / slots
            val item = if (fit < 11f.u()) fit else 11f.u()
            CompositionLocalProvider(LocalDockItem provides item) {
                Column(
                    Modifier.fillMaxSize().padding(vertical = 2f.u()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(gap),
                ) {
                    if (showClock) DockClock()
                    items.forEach { DockButton(it, it.screen == screen) { onItem(it) } }
                    Spacer(Modifier.weight(1f))
                    MicButton()
                    ExitButton()
                }
            }
        }
    } else {
        Row(
            m.padding(horizontal = 2f.u()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            items.forEach { DockButton(it, it.screen == screen) { onItem(it) } }
            MicButton()
        }
    }
}

/** Tamanho de cada botão do dock (encolhe quando falta altura). */
private val LocalDockItem = compositionLocalOf<Dp?> { null }

@Composable
private fun dockItemSize(default: Float): Dp = LocalDockItem.current ?: default.u()

@Composable
private fun DockClock() {
    val now = rememberNow()
    Text(now.format(HHMM), fontFamily = DisplayFont, fontWeight = FontWeight.SemiBold, fontSize = 4.4f.us())
    Spacer(Modifier.height(0.6f.u()))
}

@Composable
private fun DockButton(item: DockItem, selected: Boolean, onClick: () -> Unit) {
    val p = LocalIce.current
    when (LocalLayout.current) {
        LayoutId.A -> {
            val shape = RoundedCornerShape(2.6f.u())
            val tile = item.tile
            val sz = dockItemSize(11f)
            var m = Modifier.size(sz).clip(shape)
            m = when {
                tile != null -> m.background(tile)
                selected -> m.background(p.s2)
                else -> m
            }
            if (selected) m = m.border(0.6f.u(), p.acc, shape)
            Box(m.clickable(onClick = onClick), contentAlignment = Alignment.Center) {
                Icon(item.icon, item.label, Modifier.size(sz * 0.55f), tint = if (tile != null) Color.White else if (selected) p.fg else p.mut)
            }
        }
        LayoutId.B -> {
            val acc = p.acc
            val land = LocalLand.current
            val m = Modifier.clip(RoundedCornerShape(2f.u()))
                .background(if (selected) p.s2 else Color.Transparent)
                .drawBehind {
                    if (selected) {
                        val h = 3.dp.toPx()
                        drawRect(acc, Offset(0f, size.height - h), androidx.compose.ui.geometry.Size(size.width, h))
                    }
                }
                .clickable(onClick = onClick)
                .padding(horizontal = 2f.u(), vertical = 1.4f.u())
            val tint = if (selected) p.fg else p.mut
            if (land) Row(m, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(1.4f.u())) {
                Icon(item.icon, item.label, Modifier.size(5.4f.u()), tint = tint)
                Text(item.label, fontSize = 3f.us(), fontWeight = FontWeight.SemiBold, color = tint)
            } else Column(m, horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(item.icon, item.label, Modifier.size(5.4f.u()), tint = tint)
                Text(item.label, fontSize = 2.6f.us(), fontWeight = FontWeight.SemiBold, color = tint)
            }
        }
        LayoutId.C -> {
            val sz = dockItemSize(10f)
            Box(
                Modifier.size(sz).clip(CircleShape)
                    .background(if (selected) p.acc else Color.Transparent)
                    .clickable(onClick = onClick),
                contentAlignment = Alignment.Center,
            ) {
                Icon(item.icon, item.label, Modifier.size(sz * 0.54f), tint = if (selected) p.accFg else p.mut)
            }
        }
    }
}

val ExitRed = Color(0xFFE5383B)

/** Fecha o MyICE e o dock flutuante de verdade. */
@Composable
fun ExitButton() {
    val ctx = LocalContext.current
    Box(
        Modifier.clip(RoundedCornerShape(50)).background(ExitRed)
            .clickable { AppExit.exitAll(ctx) }
            .padding(horizontal = 2.4f.u(), vertical = 1.2f.u()),
        contentAlignment = Alignment.Center,
    ) {
        Text("Sair", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 3f.us())
    }
}

@Composable
private fun MicButton() {
    val ctx = LocalContext.current
    RoundIconButton(Icons.Filled.Mic, "Comando de voz", dockItemSize(11f), filled = true) { Launcher.voice(ctx) }
}
