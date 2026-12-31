package com.myice.ui

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.Context
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.myice.Launcher
import com.myice.MyIceApp
import com.myice.data.AppSettings
import com.myice.data.LayoutId
import com.myice.data.NavApp
import com.myice.data.MusicApp
import com.myice.data.PaletteId
import com.myice.data.ThemeMode
import com.myice.service.ForegroundTracker
import com.myice.service.IceAccessibilityService
import com.myice.AppExit
import com.myice.embed.EmbedClient
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import com.myice.ui.theme.DisplayFont
import com.myice.ui.theme.LocalIce
import com.myice.ui.theme.LocalSettings
import com.myice.ui.theme.palette
import com.myice.ui.theme.u
import com.myice.ui.theme.us
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen() {
    val s = LocalSettings.current
    val app = MyIceApp.instance
    val scope = rememberCoroutineScope()
    val set: ((AppSettings) -> AppSettings) -> Unit = { f -> scope.launch { app.settings.update(f) } }

    IceCard(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 4f.u()),
            verticalArrangement = Arrangement.spacedBy(2.4f.u()),
        ) {
            item { Header("Aparência") }
            item {
                Labeled("Layout") {
                    Chips(LayoutId.entries, s.layout, { "${it.label} — ${it.desc}" }) { v -> set { it.copy(layout = v) } }
                }
            }
            item {
                Labeled("Tema") {
                    Row(horizontalArrangement = Arrangement.spacedBy(3f.u()), verticalAlignment = Alignment.CenterVertically) {
                        PaletteId.entries.forEach { id -> Swatch(id, id == s.palette) { set { it.copy(palette = id) } } }
                    }
                }
            }
            item {
                Labeled("Modo claro/escuro") {
                    Chips(ThemeMode.entries, s.themeMode, {
                        when (it) {
                            ThemeMode.SCHEDULE -> "Por horário (escuro 18h–6h)"
                            else -> it.label
                        }
                    }) { v -> set { it.copy(themeMode = v) } }
                }
            }

            item { Header("Navegação") }
            item { Header("Apps dentro do MyICE") }
            item { Labeled("Navegação") { Chips(NavApp.entries, s.navApp, { it.label }) { v -> set { it.copy(navApp = v) } } } }
            item { Labeled("Música") { Chips(MusicApp.entries, s.musicApp, { it.label }) { v -> set { it.copy(musicApp = v) } } } }
            item {
                Toggle(
                    "Waze dentro do MyICE",
                    "Mostra o ${s.navApp.label} de verdade no quadro do mapa (precisa do app Shizuku). Desligado: mapa próprio + setas.",
                    s.embedNav,
                ) { v -> set { it.copy(embedNav = v) } }
            }
            item {
                Toggle(
                    "Spotify dentro do MyICE",
                    "Na tela Música, mostra o player de verdade (precisa do Shizuku). Desligado: player simples do MyICE.",
                    s.embedMusic,
                ) { v -> set { it.copy(embedMusic = v) } }
            }
            item { AddressField("Endereço de casa", s.homeAddress) { v -> set { it.copy(homeAddress = v) } } }
            item { AddressField("Endereço do trabalho", s.workAddress) { v -> set { it.copy(workAddress = v) } } }
            item {
                Note(
                    if (hasGoogleMaps) "Mapa: Google Maps com camada de trânsito."
                    else "Mapa: OpenStreetMap (sem trânsito). Para ter trânsito, coloque MAPS_API_KEY no local.properties e recompile."
                )
            }

            item { Header("Comportamento") }
            item { Toggle("Tela sempre ligada", "Enquanto o MyICE estiver aberto", s.keepScreenOn) { v -> set { it.copy(keepScreenOn = v) } } }
            item { Toggle("Dock flutuante", "Aparece por cima de outros apps ao sair do MyICE. Segure o botão Início do dock para fechá-lo.", s.dockEnabled) { v -> set { it.copy(dockEnabled = v) } } }
            item { Toggle("Abrir ao conectar no carro", "Quando o Bluetooth do carro escolhido abaixo conectar", s.autoStart) { v -> set { it.copy(autoStart = v) } } }
            item { CarPicker(s) { addr, name -> set { it.copy(carBtAddress = addr, carBtName = name) } } }

            item { Header("Permissões") }
            item { Permissions() }
            item {
                Pill("Sair do MyICE (fecha o app e o dock)", bg = ExitRed, fg = Color.White) { AppExit.exitAll(app) }
            }
            item { Box(Modifier.padding(bottom = 4f.u())) }
        }
    }
}

@Composable
private fun Header(t: String) {
    Text(t, fontFamily = DisplayFont, fontWeight = FontWeight.SemiBold, fontSize = 5f.us(), modifier = Modifier.padding(top = 3f.u()))
}

@Composable
private fun Labeled(label: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(1.2f.u())) {
        Text(label, fontSize = 3f.us(), color = LocalIce.current.mut, fontWeight = FontWeight.SemiBold)
        content()
    }
}

@Composable
private fun Note(t: String) = Text(t, fontSize = 3f.us(), color = LocalIce.current.mut)

@Composable
private fun <T> Chips(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    val p = LocalIce.current
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(1.6f.u())) {
        options.forEach { o ->
            val sel = o == selected
            Pill(label(o), bg = if (sel) p.acc else p.s2, fg = if (sel) p.accFg else p.fg) { onSelect(o) }
        }
    }
}

@Composable
private fun Swatch(id: PaletteId, selected: Boolean, onClick: () -> Unit) {
    val p = LocalIce.current
    val d = palette(id, true)
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onClick)) {
        Box(
            Modifier.size(10f.u()).clip(CircleShape)
                .background(Brush.linearGradient(0.5f to d.s1, 0.5f to d.acc))
                .border(if (selected) 0.8f.u() else 1.dp, if (selected) p.fg else p.line, CircleShape)
        )
        Text(id.label, fontSize = 2.8f.us(), color = if (selected) p.fg else p.mut)
    }
}

@Composable
private fun Toggle(title: String, sub: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 3.6f.us(), fontWeight = FontWeight.SemiBold)
            Text(sub, fontSize = 2.8f.us(), color = LocalIce.current.mut)
        }
        Switch(checked = value, onCheckedChange = onChange)
    }
}

@Composable
private fun AddressField(label: String, value: String, onChange: (String) -> Unit) {
    var text by remember(value) { mutableStateOf(value) }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it; onChange(it) },
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}

@SuppressLint("MissingPermission")
private fun bondedDevices(ctx: Context): List<Pair<String, String>> = try {
    ctx.getSystemService(BluetoothManager::class.java)?.adapter?.bondedDevices
        ?.map { it.address to (it.name ?: it.address) }?.sortedBy { it.second } ?: emptyList()
} catch (_: SecurityException) {
    emptyList()
}

@Composable
private fun CarPicker(s: AppSettings, onPick: (String, String) -> Unit) {
    val ctx = LocalContext.current
    val tick = rememberResumeTick()
    var granted by remember(tick) { mutableStateOf(ctx.hasPerm(Manifest.permission.BLUETOOTH_CONNECT)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    Labeled("Carro (Bluetooth)" + if (s.carBtName.isNotBlank()) " · atual: ${s.carBtName}" else "") {
        if (!granted) {
            Pill("Permitir Bluetooth para listar os aparelhos pareados") { launcher.launch(Manifest.permission.BLUETOOTH_CONNECT) }
        } else {
            val devices = remember(granted, tick) { bondedDevices(ctx) }
            if (devices.isEmpty()) Note("Nenhum aparelho pareado. Pareie o celular com o carro primeiro.")
            else Chips<Pair<String, String>?>(devices, devices.firstOrNull { it.first == s.carBtAddress }, { it?.second.orEmpty() }) {
                if (it != null) onPick(it.first, it.second)
            }
        }
    }
}

@Composable
private fun Permissions() {
    val ctx = LocalContext.current
    val tick = rememberResumeTick()
    val listener = remember(tick) { ctx.listenerEnabled() }
    val overlay = remember(tick) { Settings.canDrawOverlays(ctx) }
    val usage = remember(tick) { ForegroundTracker.hasUsageAccess(ctx) }
    val location = remember(tick) { ctx.hasLocationPerm() }
    val a11y = remember(tick) { IceAccessibilityService.isEnabled(ctx) }
    LaunchedEffect(tick) { EmbedClient.refresh() }
    val shizuku by EmbedClient.status.collectAsState()
    val locLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }
    Column(verticalArrangement = Arrangement.spacedBy(2f.u())) {
        PermRow("Acesso a notificações", "Controlar a música e ler as curvas do Waze/Maps", listener) {
            Launcher.systemSettings(ctx, Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        }
        PermRow("Sobrepor a outros apps", "Mostrar o dock flutuante", overlay) {
            Launcher.systemSettings(ctx, Settings.ACTION_MANAGE_OVERLAY_PERMISSION, withPackage = true)
        }
        PermRow("Acessibilidade (opcional)", "Dock reconhece na hora qual app está na frente; ajuda a dividir a tela em alguns aparelhos", a11y) {
            Launcher.systemSettings(ctx, Settings.ACTION_ACCESSIBILITY_SETTINGS)
        }
        PermRow(
            "Shizuku (Waze dentro do MyICE)",
            when (shizuku) {
                EmbedClient.Status.READY -> "Conectado"
                EmbedClient.Status.NOT_INSTALLED -> "Instale o Shizuku pela Play Store"
                EmbedClient.Status.NOT_RUNNING -> "Abra o Shizuku e toque em Iniciar (Depuração sem fio)"
                EmbedClient.Status.NO_PERMISSION -> "Permita o MyICE no Shizuku"
                EmbedClient.Status.CONNECTING -> "Conectando…"
                EmbedClient.Status.ERROR -> "Erro ao conectar; toque para tentar de novo"
            },
            shizuku == EmbedClient.Status.READY,
        ) {
            when (shizuku) {
                EmbedClient.Status.NOT_INSTALLED, EmbedClient.Status.NOT_RUNNING -> Launcher.openApp(ctx, EmbedClient.SHIZUKU_PKG)
                EmbedClient.Status.NO_PERMISSION -> EmbedClient.requestPermission()
                else -> EmbedClient.refresh()
            }
        }
        PermRow("Acesso ao uso", "Saber qual app está na frente para o dock mostrar só o que faz sentido", usage) {
            Launcher.systemSettings(ctx, Settings.ACTION_USAGE_ACCESS_SETTINGS)
        }
        PermRow("Localização", "Mapa e clima", location) {
            locLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        }
        Note(
            "Android 13+: se o acesso a notificações ou a Acessibilidade aparecer bloqueado (\"configuração restrita\"), " +
                "abra Info do app › menu ⋮ › \"Permitir configurações restritas\" e tente de novo."
        )
        Pill("Abrir Info do app") { Launcher.appDetails(ctx) }
    }
}

@Composable
private fun PermRow(title: String, sub: String, ok: Boolean, onFix: () -> Unit) {
    val p = LocalIce.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(2f.u())).background(p.s2).padding(2.4f.u()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2f.u()),
    ) {
        Icon(
            if (ok) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline, null, Modifier.size(5f.u()),
            tint = if (ok) Color(0xFF2FBF71) else Color(0xFFF2B400),
        )
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 3.4f.us(), fontWeight = FontWeight.SemiBold)
            Text(sub, fontSize = 2.8f.us(), color = p.mut)
        }
        if (!ok) Pill("Liberar", bg = p.acc, fg = p.accFg, onClick = onFix)
    }
}
