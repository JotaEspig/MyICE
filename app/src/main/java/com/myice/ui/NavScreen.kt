package com.myice.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Work
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.VerticalSplit
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.myice.Launcher
import com.myice.SplitScreen
import com.myice.embed.EmbedClient
import com.myice.MyIceApp
import com.myice.data.NavInfo
import com.myice.data.NavState
import com.myice.ui.theme.DisplayFont
import com.myice.ui.theme.LocalIce
import com.myice.ui.theme.LocalLand
import com.myice.ui.theme.LocalSettings
import com.myice.ui.theme.LocalSplit
import com.myice.ui.theme.u
import com.myice.ui.theme.us

@Composable
fun NavScreen() {
    val nav by NavState.info.collectAsState()
    val p = LocalIce.current
    var follow by remember { mutableStateOf(true) }
    if (LocalSplit.current) {
        // Waze/Maps já está ao lado: sem mapa próprio, só curva + busca.
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(2f.u())) {
            nav?.let { TurnCard(it, big = true) }
            Spacer(Modifier.weight(1f))
            val n = nav
            if (n != null) EtaBar(n) else DestinationPanel()
        }
        return
    }
    if (LocalSettings.current.embedNav) {
        EmbeddedNavScreen(nav)
        return
    }
    IceCard(Modifier.fillMaxSize()) {
        IceMap(
            Modifier.fillMaxSize(), LocalLocation.current, p.dark,
            interactive = true, follow = follow, onGesture = { follow = false },
        )
        nav?.let { TurnCard(it, big = true, modifier = Modifier.align(Alignment.TopStart).padding(2f.u())) }
        if (!follow) {
            Box(Modifier.align(Alignment.TopEnd).padding(2f.u()).shadow(4.dp, CircleShape).clip(CircleShape).background(p.s2)) {
                RoundIconButton(Icons.Filled.MyLocation, "Centralizar", 11f.u()) { follow = true }
            }
        }
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(2f.u())) {
            val n = nav
            if (n != null) EtaBar(n) else DestinationPanel()
        }
    }
}

/** Waze ocupando a tela de navegação, com alguns controles do MyICE por cima. */
@Composable
private fun EmbeddedNavScreen(nav: NavInfo?) {
    val p = LocalIce.current
    val s = LocalSettings.current
    var search by rememberSaveable { mutableStateOf(false) }
    val pkg = nav?.pkg ?: s.navApp.pkg
    IceCard(Modifier.fillMaxSize()) {
        EmbeddedNav(pkg, Modifier.fillMaxSize(), compact = false)
        Column(
            Modifier.align(Alignment.TopEnd).padding(2f.u()),
            verticalArrangement = Arrangement.spacedBy(1.4f.u()),
            horizontalAlignment = Alignment.End,
        ) {
            Box(Modifier.shadow(4.dp, CircleShape).clip(CircleShape).background(p.s2)) {
                RoundIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Voltar no ${MyIceApp.instance.apps.label(pkg)}", 10f.u()) { EmbedClient.back(EmbedClient.NAV) }
            }
            Box(Modifier.shadow(4.dp, CircleShape).clip(CircleShape).background(p.s2)) {
                RoundIconButton(Icons.Filled.Refresh, "Recarregar", 10f.u()) { EmbedClient.relaunch(EmbedClient.NAV, pkg) }
            }
            Box(Modifier.shadow(4.dp, CircleShape).clip(CircleShape).background(if (search) p.acc else p.s2)) {
                RoundIconButton(Icons.Filled.Search, "Buscar destino", 10f.u(), filled = search) { search = !search }
            }
        }
        if (search) {
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(2f.u())) {
                DestinationPanel(onDone = { search = false })
            }
        }
    }
}

@Composable
private fun Panel(content: @Composable () -> Unit) {
    val p = LocalIce.current
    val s = RoundedCornerShape(3f.u())
    Box(
        Modifier.fillMaxWidth().shadow(8.dp, s).clip(s).background(p.s2).border(1.dp, p.line, s)
            .padding(horizontal = 3f.u(), vertical = 2.4f.u())
    ) { content() }
}

@Composable
private fun EtaBar(n: NavInfo) {
    val p = LocalIce.current
    val ctx = LocalContext.current
    val label = MyIceApp.instance.apps.label(n.pkg)
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3f.u())) {
            Column(Modifier.weight(1f)) {
                Text(
                    n.detail ?: "Navegação ativa", fontFamily = DisplayFont, fontWeight = FontWeight.SemiBold,
                    fontSize = 5f.us(), maxLines = 1, overflow = TextOverflow.Ellipsis, color = p.fg,
                )
                Text("via $label · alertas e rota completos ficam no $label", fontSize = 2.8f.us(), color = p.mut, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Pill("Abrir no $label", icon = Icons.AutoMirrored.Filled.OpenInNew) {
                Launcher.openApp(ctx, n.pkg)
            }
        }
    }
}

@Composable
private fun DestinationPanel(onDone: () -> Unit = {}) {
    val p = LocalIce.current
    val ctx = LocalContext.current
    val s = LocalSettings.current
    val land = LocalLand.current
    var q by rememberSaveable { mutableStateOf("") }
    val go = { dest: String ->
        if (dest.isNotBlank()) {
            // Com o Waze embutido, a rota abre dentro do quadro; senão, no app normal.
            val inside = s.embedNav && EmbedClient.openUri(EmbedClient.NAV, Launcher.navUri(s.navApp, dest).toString(), s.navApp.pkg)
            if (!inside) Launcher.navigate(ctx, s.navApp, dest)
            onDone()
        }
    }
    Panel {
        Column(verticalArrangement = Arrangement.spacedBy(1.6f.u())) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2f.u())) {
                OutlinedTextField(
                    value = q, onValueChange = { q = it },
                    modifier = Modifier.weight(1f).widthIn(min = 20f.u()),
                    singleLine = true,
                    placeholder = { Text("Para onde? (endereço ou lugar)") },
                    leadingIcon = { Icon(Icons.Filled.Search, null) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { go(q) }),
                )
                Pill("Ir", bg = p.acc, fg = p.accFg) { go(q) }
            }
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(1.6f.u()),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (s.homeAddress.isNotBlank()) Pill("Casa", icon = Icons.Filled.Home) { go(s.homeAddress) }
                if (s.workAddress.isNotBlank()) Pill("Trabalho", icon = Icons.Filled.Work) { go(s.workAddress) }
                Pill("Abrir ${s.navApp.label}", icon = Icons.AutoMirrored.Filled.OpenInNew) { Launcher.openApp(ctx, s.navApp.pkg) }
                if (land) {
                    Spacer(Modifier.widthIn(min = 1f.u()))
                    Text(
                        "A rota roda no ${s.navApp.label}; as curvas aparecem aqui.",
                        fontSize = 2.8f.us(), color = p.mut, maxLines = 1,
                    )
                }
            }
        }
    }
}
