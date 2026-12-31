package com.myice.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.SurfaceTexture
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.viewinterop.AndroidView
import com.myice.Launcher
import com.myice.MyIceApp
import com.myice.embed.EmbedClient
import com.myice.ui.theme.LocalIce
import com.myice.ui.theme.u
import com.myice.ui.theme.us
import kotlinx.coroutines.launch

/** O app de navegação (Waze/Maps) rodando dentro deste quadro. */
@Composable
fun EmbeddedNav(pkg: String, modifier: Modifier, compact: Boolean) =
    EmbeddedApp(EmbedClient.NAV, pkg, modifier, compact) {
        IceMap(Modifier.fillMaxSize(), LocalLocation.current, LocalIce.current.dark, interactive = false)
    }

/**
 * Um app (Waze, Spotify...) rodando de verdade dentro deste quadro, numa tela virtual própria ([key]).
 * [compact] usa uma densidade menor para caber mais conteúdo em quadros pequenos.
 * [fallback] aparece atrás do guia do Shizuku enquanto ele não está pronto.
 */
@SuppressLint("ClickableViewAccessibility")
@Composable
fun EmbeddedApp(
    key: String,
    pkg: String,
    modifier: Modifier,
    compact: Boolean,
    fallback: @Composable () -> Unit,
) {
    val st by EmbedClient.status.collectAsState()
    val ctx = LocalContext.current
    val tick = rememberResumeTick()
    LaunchedEffect(tick) { EmbedClient.refresh() }

    if (st != EmbedClient.Status.READY) {
        Box(modifier) {
            fallback()
            ShizukuSetup(st, key, Modifier.align(Alignment.Center).padding(2f.u()))
        }
        return
    }
    val dpi = ctx.resources.displayMetrics.densityDpi.let { if (compact) (it * 0.72f).toInt() else it }
    key(pkg, compact) {
        AndroidView(
            modifier = modifier,
            factory = { c ->
                TextureView(c).apply {
                    var surface: Surface? = null
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                            st.setDefaultBufferSize(w, h)
                            val s = Surface(st).also { surface = it }
                            EmbedClient.attach(key, s, w, h, dpi, pkg)
                        }

                        override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {
                            st.setDefaultBufferSize(w, h)
                            surface?.let { EmbedClient.attach(key, it, w, h, dpi, pkg) }
                        }

                        override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                            EmbedClient.detach(key)
                            surface?.release()
                            surface = null
                            return true
                        }

                        override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
                    }
                    setOnTouchListener { _, e ->
                        EmbedClient.touch(key, e)
                        true
                    }
                }
            },
        )
    }
}

/** Guia rápido quando o Shizuku ainda não está pronto. */
@Composable
private fun ShizukuSetup(st: EmbedClient.Status, key: String, modifier: Modifier) {
    val isMusic = key == EmbedClient.MUSIC
    val p = LocalIce.current
    val ctx = LocalContext.current
    val app = MyIceApp.instance
    val scope = rememberCoroutineScope()
    val err by EmbedClient.lastError.collectAsState()
    val (title, body) = when (st) {
        EmbedClient.Status.NOT_INSTALLED -> (if (isMusic) "Spotify aqui dentro" else "Waze aqui dentro") to "Instale o app Shizuku (Play Store). Ele dá ao MyICE permissão para mostrar o app neste quadro."
        EmbedClient.Status.NOT_RUNNING -> "Inicie o Shizuku" to "Abra o Shizuku e toque em Iniciar (por Depuração sem fio). Precisa refazer depois de reiniciar o celular."
        EmbedClient.Status.NO_PERMISSION -> "Permita o MyICE no Shizuku" to "Toque em Permitir e confirme no aviso do Shizuku."
        EmbedClient.Status.CONNECTING -> "Conectando…" to "Preparando o quadro."
        EmbedClient.Status.ERROR -> "Não deu certo" to (err ?: "Erro ao conectar ao Shizuku.")
        EmbedClient.Status.READY -> "" to ""
    }
    Column(
        modifier.widthIn(max = 90f.u()).clip(RoundedCornerShape(3f.u())).background(p.s2).padding(3f.u()),
        verticalArrangement = Arrangement.spacedBy(1.6f.u()),
    ) {
        Eyebrow(if (isMusic) "Player embutido" else "Waze embutido", dot = p.acc)
        Text(title, fontSize = 4.4f.us(), fontWeight = FontWeight.SemiBold)
        Text(body, fontSize = 3f.us(), color = p.mut)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(1.6f.u())) {
            when (st) {
                EmbedClient.Status.NOT_INSTALLED -> Pill("Abrir na Play Store", bg = p.acc, fg = p.accFg) {
                    runCatching {
                        ctx.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${EmbedClient.SHIZUKU_PKG}"))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                }
                EmbedClient.Status.NOT_RUNNING -> Pill("Abrir Shizuku", bg = p.acc, fg = p.accFg) {
                    Launcher.openApp(ctx, EmbedClient.SHIZUKU_PKG)
                }
                EmbedClient.Status.NO_PERMISSION -> Pill("Permitir", bg = p.acc, fg = p.accFg) { EmbedClient.requestPermission() }
                EmbedClient.Status.ERROR -> Pill("Tentar de novo", bg = p.acc, fg = p.accFg) { EmbedClient.refresh() }
                else -> {}
            }
            if (isMusic) Pill("Usar player do MyICE", icon = Icons.Filled.MusicNote) {
                scope.launch { app.settings.update { it.copy(embedMusic = false) } }
            } else Pill("Usar mapa próprio", icon = Icons.Filled.Map) {
                scope.launch { app.settings.update { it.copy(embedNav = false) } }
            }
        }
    }
}
