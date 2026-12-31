package com.myice.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.myice.Launcher
import com.myice.MyIceApp
import com.myice.data.MediaState
import com.myice.data.NowPlaying
import com.myice.ui.theme.DisplayFont
import com.myice.ui.theme.LocalIce
import com.myice.ui.theme.LocalLand
import com.myice.ui.theme.LocalSettings
import com.myice.embed.EmbedClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import com.myice.ui.theme.u
import com.myice.ui.theme.us

@Composable
fun MusicScreen() {
    val np by MediaState.nowPlaying.collectAsState()
    val land = LocalLand.current
    val s = LocalSettings.current
    if (s.embedMusic) {
        EmbeddedMusic(np)
        return
    }
    IceCard(Modifier.fillMaxSize()) {
        val n = np
        if (n == null) {
            Column(Modifier.fillMaxSize()) {
                EmptyPlayer(Modifier.weight(1f).fillMaxWidth())
                Sources(Modifier.padding(3f.u()))
            }
            return@IceCard
        }
        if (land) {
            Row(Modifier.fillMaxSize().padding(4f.u()), horizontalArrangement = Arrangement.spacedBy(5f.u()), verticalAlignment = Alignment.CenterVertically) {
                Cover(n.art, Modifier.fillMaxHeight().aspectRatio(1f, matchHeightConstraintsFirst = true))
                Details(n, Modifier.weight(1f))
            }
        } else {
            Column(Modifier.fillMaxSize().padding(5f.u()), verticalArrangement = Arrangement.spacedBy(4f.u()), horizontalAlignment = Alignment.CenterHorizontally) {
                Cover(n.art, Modifier.fillMaxWidth().aspectRatio(1f))
                Details(n, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun Details(n: NowPlaying, modifier: Modifier) {
    val p = LocalIce.current
    val apps = MyIceApp.instance.apps
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2f.u())) {
        Eyebrow(apps.label(n.pkg), dot = p.acc)
        Text(n.title.ifBlank { "Sem título" }, fontFamily = DisplayFont, fontWeight = FontWeight.SemiBold, fontSize = 8f.us(), maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(n.artist, fontSize = 4.4f.us(), color = p.mut, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(1f.u()))
        MediaProgress(n, Modifier.fillMaxWidth())
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5f.u())) {
            RoundIconButton(Icons.Filled.SkipPrevious, "Anterior", 15f.u()) { MediaState.prev() }
            RoundIconButton(if (n.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, "Tocar/pausar", 19f.u(), filled = true) { MediaState.playPause() }
            RoundIconButton(Icons.Filled.SkipNext, "Próxima", 15f.u()) { MediaState.next() }
        }
        Sources(Modifier)
    }
}

/** O player (Spotify...) rodando de verdade aqui dentro, com controles do MyICE por cima. */
@Composable
private fun EmbeddedMusic(np: NowPlaying?) {
    val p = LocalIce.current
    val repo = MyIceApp.instance.apps
    val all by repo.apps.collectAsState()
    // Player atual, senão o último usado, senão o Spotify/primeiro instalado.
    val pkg = np?.pkg ?: MediaState.lastPkg
        ?: all.firstOrNull { it.pkg == "com.spotify.music" }?.pkg
        ?: repo.installedMediaApps().firstOrNull()?.pkg
    IceCard(Modifier.fillMaxSize()) {
        if (pkg == null) {
            EmptyPlayer(Modifier.fillMaxSize())
            return@IceCard
        }
        EmbeddedApp(EmbedClient.MUSIC, pkg, Modifier.fillMaxSize(), compact = false) {
            EmptyPlayer(Modifier.fillMaxSize())
        }
        Column(
            Modifier.align(Alignment.TopEnd).padding(2f.u()),
            verticalArrangement = Arrangement.spacedBy(1.4f.u()),
        ) {
            Box(Modifier.shadow(4.dp, CircleShape).clip(CircleShape).background(p.s2)) {
                RoundIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Voltar no ${repo.label(pkg)}", 10f.u()) { EmbedClient.back(EmbedClient.MUSIC) }
            }
            Box(Modifier.shadow(4.dp, CircleShape).clip(CircleShape).background(p.s2)) {
                RoundIconButton(Icons.Filled.Refresh, "Recarregar", 10f.u()) { EmbedClient.relaunch(EmbedClient.MUSIC, pkg) }
            }
        }
    }
}

/** Atalhos para abrir os players instalados (para escolher playlist etc.). */
@Composable
private fun Sources(modifier: Modifier) {
    val ctx = LocalContext.current
    val repo = MyIceApp.instance.apps
    val all by repo.apps.collectAsState()
    val media = remember(all) { repo.installedMediaApps() }
    Row(modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(1.6f.u())) {
        media.forEach { a -> Pill(a.label, icon = Icons.AutoMirrored.Filled.OpenInNew) { Launcher.openApp(ctx, a.pkg) } }
    }
}
