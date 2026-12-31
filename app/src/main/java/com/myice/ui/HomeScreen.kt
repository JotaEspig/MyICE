package com.myice.ui

import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.VerticalSplit
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.myice.Launcher
import com.myice.SplitScreen
import com.myice.MyIceApp
import com.myice.data.LayoutId
import com.myice.data.MediaState
import com.myice.data.NavInfo
import com.myice.data.NavState
import com.myice.ui.theme.DisplayFont
import com.myice.ui.theme.LocalIce
import com.myice.ui.theme.LocalLand
import com.myice.ui.theme.LocalLayout
import com.myice.ui.theme.LocalSettings
import com.myice.ui.theme.LocalSplit
import com.myice.ui.theme.u
import com.myice.ui.theme.us

@Composable
fun HomeScreen(go: (Screen) -> Unit) {
    val l = LocalLayout.current
    val land = LocalLand.current
    val gap = 2f.u()
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(gap)) {
        PermissionBanner(go)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                // Tela dividida: o Waze já está ao lado; só curva + música (hora e clima ficam na barra).
                LocalSplit.current && land -> Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    SplitNavCard(Modifier.weight(1f).fillMaxHeight())
                    PlayerCard(Modifier.weight(1.2f).fillMaxHeight(), go)
                }
                LocalSplit.current -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(gap)) {
                    SplitNavCard(Modifier.weight(1f).fillMaxWidth())
                    PlayerCard(Modifier.weight(1.2f).fillMaxWidth(), go)
                }
                l == LayoutId.A && land -> Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    MapCard(Modifier.weight(1.45f).fillMaxHeight(), go)
                    Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(gap)) {
                        PlayerCard(Modifier.weight(1.2f).fillMaxWidth(), go)
                        ClockWeatherCard(Modifier.weight(1f).fillMaxWidth())
                    }
                }
                l == LayoutId.B && land -> Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    MapCard(Modifier.weight(1.3f).fillMaxHeight(), go)
                    Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(gap)) {
                        PlayerCard(Modifier.weight(1.15f).fillMaxWidth(), go)
                        ClockWeatherCard(Modifier.weight(1f).fillMaxWidth())
                    }
                    Shortcuts(vertical = true, go, Modifier.weight(0.36f).fillMaxHeight())
                }
                l == LayoutId.B -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(gap)) {
                    MapCard(Modifier.weight(1.45f).fillMaxWidth(), go)
                    PlayerCard(Modifier.weight(1f).fillMaxWidth(), go)
                    ClockWeatherCard(Modifier.weight(0.6f).fillMaxWidth())
                    Shortcuts(vertical = false, go, Modifier.weight(0.5f).fillMaxWidth())
                }
                l == LayoutId.C && land -> Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(gap)) {
                        ClockWeatherCard(Modifier.weight(0.82f).fillMaxWidth())
                        PlayerCard(Modifier.weight(1.18f).fillMaxWidth(), go)
                    }
                    MapCard(Modifier.weight(1.1f).fillMaxHeight(), go)
                }
                else -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(gap)) {
                    MapCard(Modifier.weight(1.45f).fillMaxWidth(), go)
                    PlayerCard(Modifier.weight(1f).fillMaxWidth(), go)
                    ClockWeatherCard(Modifier.weight(0.62f).fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun PermissionBanner(go: (Screen) -> Unit) {
    val ctx = LocalContext.current
    val tick = rememberResumeTick()
    val missing = remember(tick) { !ctx.listenerEnabled() || !Settings.canDrawOverlays(ctx) }
    if (missing) {
        val p = LocalIce.current
        Pill(
            "Libere as permissões para música, setas de navegação e dock flutuante",
            icon = Icons.Filled.Tune,
            bg = p.acc, fg = p.accFg,
            onClick = { go(Screen.SETTINGS) },
        )
    }
}

// ---------- mapa ----------
@Composable
fun MapCard(modifier: Modifier, go: (Screen) -> Unit) {
    if (LocalSplit.current) {
        SplitNavCard(modifier)
        return
    }
    val nav by NavState.info.collectAsState()
    val ctx = LocalContext.current
    val p = LocalIce.current
    val settings = LocalSettings.current
    val apps = MyIceApp.instance.apps
    IceCard(modifier) {
        if (settings.embedNav) {
            // O Waze de verdade, rodando aqui dentro (toques vão para ele).
            EmbeddedNav(nav?.pkg ?: settings.navApp.pkg, Modifier.fillMaxSize(), compact = true)
            Pill(
                "Tela cheia", icon = Icons.Filled.OpenInFull,
                modifier = Modifier.align(Alignment.TopEnd).padding(2f.u()),
                onClick = { go(Screen.NAV) },
            )
            return@IceCard
        }
        IceMap(Modifier.fillMaxSize(), LocalLocation.current, p.dark, interactive = false)
        Box(Modifier.fillMaxSize().clickable { go(Screen.NAV) })
        nav?.let { TurnCard(it, big = false, modifier = Modifier.align(Alignment.TopStart).padding(2f.u())) }
        val n = nav
        Pill(
            if (n != null) "Rota via ${apps.label(n.pkg)}" + (n.detail?.let { " · $it" } ?: "")
            else "Para onde?",
            icon = Icons.Filled.Navigation,
            modifier = Modifier.align(Alignment.BottomStart).padding(2f.u()),
            onClick = { go(Screen.NAV) },
        )
    }
}

/** Em tela dividida o Waze/Maps já está visível ao lado: no lugar do mapa, só a curva. */
@Composable
private fun SplitNavCard(modifier: Modifier) {
    val nav by NavState.info.collectAsState()
    val p = LocalIce.current
    val ctx = LocalContext.current
    val settings = LocalSettings.current
    val apps = MyIceApp.instance.apps
    IceCard(modifier) {
        Column(
            Modifier.fillMaxSize().padding(3f.u()),
            verticalArrangement = Arrangement.spacedBy(1.6f.u()),
        ) {
            val n = nav
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.6f.u(), Alignment.CenterVertically)) {
                if (n != null) {
                    TurnCard(n, big = true)
                    n.detail?.let { Text(it, fontSize = 3.6f.us(), color = p.mut, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                } else {
                    Eyebrow("Tela dividida", dot = p.acc)
                    Text(
                        "Use o ${settings.navApp.label} ao lado. As curvas aparecem aqui quando a rota começar.",
                        fontSize = 3.4f.us(), maxLines = 3, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(1.6f.u())) {
                Pill(
                    "${apps.label(n?.pkg ?: settings.navApp.pkg)} ao lado", icon = Icons.Filled.VerticalSplit,
                    onClick = { SplitScreen.openBeside(ctx, n?.pkg ?: settings.navApp.pkg) },
                )
                Pill("Tela cheia", icon = Icons.Filled.CloseFullscreen, onClick = { SplitScreen.exit(ctx) })
            }
        }
    }
}

@Composable
fun TurnCard(nav: NavInfo, big: Boolean, modifier: Modifier = Modifier) {
    val p = LocalIce.current
    val k = if (big) 1.25f else 0.9f
    Row(
        modifier.clip(RoundedCornerShape(2.4f.u())).background(p.acc)
            .padding(horizontal = (2.6f * k).u(), vertical = (1.8f * k).u()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy((2f * k).u()),
    ) {
        val icon = nav.icon
        if (icon != null) Image(icon, null, Modifier.size((8f * k).u()))
        else Icon(Icons.Filled.Navigation, null, Modifier.size((7f * k).u()), tint = p.accFg)
        Column(Modifier.widthIn(max = (48f * k).u())) {
            nav.distance?.let {
                Text(it, color = p.accFg, fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = (6.4f * k).us(), maxLines = 1)
            }
            Text(
                nav.instruction, color = p.accFg, fontSize = (3.2f * k).us(), fontWeight = FontWeight.SemiBold,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// ---------- música ----------
@Composable
fun PlayerCard(modifier: Modifier, go: (Screen) -> Unit) {
    val np by MediaState.nowPlaying.collectAsState()
    val p = LocalIce.current
    val apps = MyIceApp.instance.apps
    val brush = if (LocalLayout.current == LayoutId.C)
        Brush.linearGradient(listOf(Color(0xFF7A3CFF).copy(alpha = 0.3f).compositeOver(p.s1), p.s1)) else null
    IceCard(modifier, onClick = { go(Screen.MUSIC) }, background = brush) {
        val n = np
        if (n == null) {
            EmptyPlayer(Modifier.fillMaxSize(), onOpen = { go(Screen.MUSIC) })
            return@IceCard
        }
        Column(Modifier.fillMaxSize().padding(3f.u())) {
            Row(Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Cover(n.art, Modifier.fillMaxHeight().aspectRatio(1f, matchHeightConstraintsFirst = true))
                Spacer(Modifier.width(3f.u()))
                Column(Modifier.weight(1f)) {
                    Eyebrow(apps.label(n.pkg), dot = p.acc)
                    Text(
                        n.title.ifBlank { "Sem título" }, fontFamily = DisplayFont, fontWeight = FontWeight.SemiBold,
                        fontSize = 4.8f.us(), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Text(n.artist, fontSize = 3.2f.us(), color = p.mut, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.height(1.6f.u()))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.4f.u())) {
                RoundIconButton(Icons.Filled.SkipPrevious, "Anterior", 9f.u()) { MediaState.prev() }
                RoundIconButton(if (n.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, "Tocar/pausar", 10.5f.u(), filled = true) { MediaState.playPause() }
                RoundIconButton(Icons.Filled.SkipNext, "Próxima", 9f.u()) { MediaState.next() }
            }
            Spacer(Modifier.height(1.2f.u()))
            MediaProgress(n, Modifier.fillMaxWidth())
        }
    }
}

/**
 * Nada tocando. [onOpen] leva para a aba Música do MyICE (onde o player fica embutido);
 * sem ele, o botão abre o player escolhido em Ajustes fora do MyICE.
 */
@Composable
fun EmptyPlayer(modifier: Modifier, onOpen: (() -> Unit)? = null) {
    val p = LocalIce.current
    val ctx = LocalContext.current
    val connected by MediaState.listenerConnected.collectAsState()
    val music = LocalSettings.current.musicApp
    Column(
        modifier.padding(3f.u()),
        verticalArrangement = Arrangement.spacedBy(1.6f.u(), Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Filled.MusicNote, null, Modifier.size(8f.u()), tint = p.mut)
        Text(
            if (connected) "Nada tocando" else "Libere o acesso a notificações em Ajustes para controlar a música",
            fontSize = 3.2f.us(), color = p.mut, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        Pill(
            "Abrir ${music.label}", icon = Icons.Filled.MusicNote, bg = p.acc, fg = p.accFg,
            onClick = { onOpen?.invoke() ?: Launcher.openApp(ctx, music.pkg) },
        )
    }
}

// ---------- relógio e clima ----------
@Composable
fun ClockWeatherCard(modifier: Modifier) {
    val p = LocalIce.current
    val now = rememberNow()
    val wx = LocalWeather.current
    val land = LocalLand.current
    IceCard(modifier) {
        Row(
            Modifier.fillMaxSize().padding(horizontal = 3.4f.u(), vertical = 2f.u()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    now.format(HHMM), fontFamily = DisplayFont, fontWeight = FontWeight.SemiBold,
                    fontSize = (if (land) 12f else 11f).us(), maxLines = 1,
                )
                Text(now.format(DATE_PT), fontSize = 3.2f.us(), color = p.mut, maxLines = 1)
            }
            if (wx != null) {
                Column(horizontalAlignment = Alignment.End) {
                    Text("${wx.tempC}°", fontFamily = DisplayFont, fontWeight = FontWeight.SemiBold, fontSize = 7f.us())
                    Text(wx.text, fontSize = 2.8f.us(), color = p.mut, maxLines = 1)
                }
                Spacer(Modifier.width(1.6f.u()))
                Icon(weatherIcon(wx), wx.text, Modifier.size(9f.u()), tint = WeatherYellow)
            }
        }
    }
}

// ---------- atalhos redondos (layout B) ----------
@Composable
private fun Shortcuts(vertical: Boolean, go: (Screen) -> Unit, modifier: Modifier) {
    val ctx = LocalContext.current
    val items: List<Triple<ImageVector, String, () -> Unit>> = listOf(
        Triple(Icons.Filled.Mic, "Voz") { Launcher.voice(ctx) },
        Triple(Icons.Filled.Apps, "Apps") { go(Screen.APPS) },
    )
    val size: Dp = (if (vertical) 13f else 12f).u()
    val btn: @Composable (Triple<ImageVector, String, () -> Unit>) -> Unit = { (icon, label, action) ->
        val p = LocalIce.current
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clip(RoundedCornerShape(2f.u())).clickable(onClick = action).padding(1f.u())) {
            Box(
                Modifier.size(size).clip(CircleShape).background(p.s1).border(0.5f.u(), p.acc, CircleShape),
                contentAlignment = Alignment.Center,
            ) { Icon(icon, label, Modifier.size(size * 0.46f), tint = p.acc) }
            Text(label, fontSize = 2.8f.us(), fontWeight = FontWeight.SemiBold)
        }
    }
    if (vertical) Column(modifier, verticalArrangement = Arrangement.SpaceEvenly, horizontalAlignment = Alignment.CenterHorizontally) { items.forEach { btn(it) } }
    else Row(modifier, horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) { items.forEach { btn(it) } }
}
