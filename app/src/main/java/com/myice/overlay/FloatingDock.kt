package com.myice.overlay

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.UnfoldLess
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material.icons.filled.VerticalSplit
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.myice.AppExit
import com.myice.Launcher
import com.myice.SplitScreen
import com.myice.service.IceAccessibilityService
import com.myice.ui.ExitRed
import com.myice.MyIceApp
import com.myice.data.AppEntry
import com.myice.data.AppsRepo
import com.myice.data.MediaState
import com.myice.data.NavInfo
import com.myice.data.NavState
import com.myice.data.NowPlaying
import com.myice.ui.Cover
import com.myice.ui.theme.DisplayFont
import com.myice.ui.theme.IceTheme
import com.myice.ui.theme.LocalIce
import com.myice.ui.theme.LocalU

/** O que está na frente define o que o dock mostra. */
enum class FgKind { NAV, MEDIA, OTHER }

fun classify(fg: String?, np: NowPlaying?): FgKind = when {
    fg == null -> FgKind.OTHER
    fg in AppsRepo.NAV_PKGS -> FgKind.NAV
    fg == np?.pkg || fg in AppsRepo.MEDIA_PKGS -> FgKind.MEDIA
    else -> FgKind.OTHER
}

/**
 * Regras do dock:
 * - Waze/Maps na frente: não mostra a curva (o próprio app já mostra); mostra a música completa.
 * - Spotify/player na frente: não mostra a música; mostra a próxima curva.
 * - Outro app (ou tela inicial): curva + música compacta.
 * Início (volta ao MyICE) e Voz aparecem sempre.
 */
@Composable
fun FloatingDock() {
    val ctx = LocalContext.current
    val settings by MyIceApp.instance.settings.state.collectAsState()
    val np by MediaState.nowPlaying.collectAsState()
    val nav by NavState.info.collectAsState()
    val fg by DockOverlay.foreground.collectAsState()
    val a11y by IceAccessibilityService.connected.collectAsState()
    // Recompõe quando a lista de apps (ícones) terminar de carregar.
    val allApps by MyIceApp.instance.apps.apps.collectAsState()
    var collapsed by remember { mutableStateOf(false) }
    val kind = classify(fg, np)

    IceTheme(settings) {
        CompositionLocalProvider(LocalU provides 4.dp) {
            val p = LocalIce.current
            val shape = RoundedCornerShape(30.dp)
            Column(
                Modifier.padding(6.dp)
                    .shadow(12.dp, shape)
                    .clip(shape)
                    .background(p.s2.compositeOver(p.bg))
                    .border(1.dp, p.line, shape)
                    .width(72.dp)
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DragHandle()
                HomeButton()
                if (!collapsed) {
                    val n = nav
                    val m = np
                    val apps = MyIceApp.instance.apps
                    when (kind) {
                        // No Waze/Maps: nada de mapa/curva; música completa ou atalho do player.
                        FgKind.NAV -> {
                            // Waze/Maps em tela cheia: oferece dividir a tela com o MyICE.
                            DockRound(Icons.Filled.VerticalSplit, "Dividir com o MyICE", filled = false, size = 44.dp) {
                                fg?.let { SplitScreen.splitWithMyIce(ctx, it) }
                            }
                            Divider()
                            if (m != null) MediaFull(m) else MediaAppTile(apps)
                        }
                        // No player: nada de música; curva ou atalho do app de navegação.
                        FgKind.MEDIA -> if (n != null) TurnMini(n) else AppTile(allApps.firstOrNull { it.pkg == settings.navApp.pkg }, settings.navApp.label, settings.navApp.pkg)
                        FgKind.OTHER -> {
                            if (n != null) TurnMini(n) else AppTile(allApps.firstOrNull { it.pkg == settings.navApp.pkg }, settings.navApp.label, settings.navApp.pkg)
                            Divider()
                            if (m != null) MediaCompact(m) else MediaAppTile(apps)
                        }
                    }
                    DockRound(Icons.Filled.Mic, "Voz", filled = false) { Launcher.voice(ctx) }
                    Box(
                        Modifier.clip(RoundedCornerShape(50)).background(ExitRed)
                            .clickable { AppExit.exitAll(ctx) }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) { Text("Sair", color = androidx.compose.ui.graphics.Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                }
                Icon(
                    if (collapsed) Icons.Filled.UnfoldMore else Icons.Filled.UnfoldLess,
                    if (collapsed) "Expandir" else "Recolher",
                    Modifier.size(34.dp).clip(CircleShape).clickable { collapsed = !collapsed }.padding(6.dp),
                    tint = p.mut,
                )
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun DragHandle() {
    val p = LocalIce.current
    val down = remember { FloatArray(2) }
    Icon(
        Icons.Filled.DragHandle, "Arrastar",
        Modifier.fillMaxWidth().height(22.dp).pointerInteropFilter { DockOverlay.onHandleTouch(it, down) },
        tint = p.mut,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeButton() {
    val p = LocalIce.current
    val ctx = LocalContext.current
    Box(
        Modifier.size(54.dp).clip(CircleShape).background(p.acc)
            .combinedClickable(
                onClick = { Launcher.openMyIce(ctx) },
                onLongClick = { DockOverlay.closeFromDock() },
            ),
        contentAlignment = Alignment.Center,
    ) { Icon(Icons.Filled.Home, "Voltar ao MyICE (segure para fechar o dock)", Modifier.size(28.dp), tint = p.accFg) }
}

@Composable
private fun DockRound(icon: ImageVector, desc: String, filled: Boolean, size: Dp = 48.dp, onClick: () -> Unit) {
    val p = LocalIce.current
    Box(
        Modifier.size(size).clip(CircleShape).background(if (filled) p.acc else p.s1.compositeOver(p.bg))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, desc, Modifier.size(size * 0.5f), tint = if (filled) p.accFg else p.fg) }
}

@Composable
private fun Divider() {
    Box(Modifier.width(36.dp).height(1.dp).background(LocalIce.current.line))
}

/** Ícone real do app (Waze, Spotify...) para abri-lo direto do dock. */
@Composable
private fun AppTile(entry: AppEntry?, label: String, pkg: String) {
    val p = LocalIce.current
    val ctx = LocalContext.current
    Column(
        Modifier.width(62.dp).clip(RoundedCornerShape(16.dp)).clickable { Launcher.openApp(ctx, pkg) }.padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (entry != null) Image(entry.icon, label, Modifier.size(46.dp).clip(RoundedCornerShape(12.dp)))
        else Icon(Icons.Filled.Navigation, label, Modifier.size(40.dp), tint = p.fg)
        Text(label, fontSize = 10.sp, color = p.mut, maxLines = 1, textAlign = TextAlign.Center)
    }
}

/** Player para abrir quando nada está tocando: o último que tocou, senão o primeiro instalado. */
@Composable
private fun MediaAppTile(apps: AppsRepo) {
    val all by apps.apps.collectAsState()
    val entry = remember(all) {
        apps.find(MediaState.lastPkg) ?: apps.installedMediaApps().firstOrNull()
    } ?: return
    AppTile(entry, entry.label, entry.pkg)
}

@Composable
private fun TurnMini(n: NavInfo) {
    val p = LocalIce.current
    val ctx = LocalContext.current
    Column(
        Modifier.width(62.dp).clip(RoundedCornerShape(16.dp)).background(p.acc)
            .clickable { Launcher.openApp(ctx, n.pkg) }
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        val icon = n.icon
        if (icon != null) Image(icon, null, Modifier.size(34.dp), contentScale = ContentScale.Fit)
        else Icon(Icons.Filled.Navigation, null, Modifier.size(28.dp), tint = p.accFg)
        Text(
            n.distance ?: "Rota", color = p.accFg, fontFamily = DisplayFont, fontWeight = FontWeight.Bold,
            fontSize = 15.sp, maxLines = 1, textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun MediaFull(m: NowPlaying) {
    val ctx = LocalContext.current
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Cover(m.art, Modifier.size(50.dp).clickable { Launcher.openApp(ctx, m.pkg) })
        DockRound(Icons.Filled.SkipPrevious, "Anterior", filled = false, size = 44.dp) { MediaState.prev() }
        DockRound(if (m.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, "Tocar/pausar", filled = true) { MediaState.playPause() }
        DockRound(Icons.Filled.SkipNext, "Próxima", filled = false, size = 44.dp) { MediaState.next() }
    }
}

@Composable
private fun MediaCompact(m: NowPlaying) {
    val ctx = LocalContext.current
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Cover(m.art, Modifier.size(46.dp).clickable { Launcher.openApp(ctx, m.pkg) })
        DockRound(if (m.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, "Tocar/pausar", filled = true, size = 44.dp) { MediaState.playPause() }
        DockRound(Icons.Filled.SkipNext, "Próxima", filled = false, size = 40.dp) { MediaState.next() }
    }
}
