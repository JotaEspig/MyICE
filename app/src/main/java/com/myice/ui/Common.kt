package com.myice.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.BatteryManager
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Thunderstorm
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbCloudy
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.myice.data.LayoutId
import com.myice.data.NowPlaying
import com.myice.data.Weather
import com.myice.data.fetchWeather
import com.myice.ui.theme.LocalIce
import com.myice.ui.theme.LocalLayout
import com.myice.ui.theme.u
import com.myice.ui.theme.us
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

// ---------- permissões ----------
fun Context.hasPerm(p: String) = ContextCompat.checkSelfPermission(this, p) == PackageManager.PERMISSION_GRANTED
fun Context.hasLocationPerm() =
    hasPerm(Manifest.permission.ACCESS_FINE_LOCATION) || hasPerm(Manifest.permission.ACCESS_COARSE_LOCATION)
fun Context.listenerEnabled() = NotificationManagerCompat.getEnabledListenerPackages(this).contains(packageName)

/** Incrementa sempre que a tela volta ao primeiro plano (para reler permissões). */
@Composable
fun rememberResumeTick(): Int {
    var t by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { t++ }
    return t
}

// ---------- tempo ----------
val HHMM: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
val DATE_PT: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, d 'de' MMM", Locale.forLanguageTag("pt-BR"))

@Composable
fun rememberNow(): LocalDateTime {
    val now by produceState(LocalDateTime.now()) {
        while (true) {
            delay(1000L - System.currentTimeMillis() % 1000L)
            value = LocalDateTime.now()
        }
    }
    return now
}

fun fmtMs(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}

// ---------- ambiente: localização, clima, bateria ----------
val LocalLocation = compositionLocalOf<Location?> { null }
val LocalWeather = compositionLocalOf<Weather?> { null }

@SuppressLint("MissingPermission")
@Composable
fun rememberLocation(enabled: Boolean): Location? {
    val ctx = LocalContext.current
    var loc by remember { mutableStateOf<Location?>(null) }
    DisposableEffect(enabled) {
        if (!enabled) return@DisposableEffect onDispose { }
        val lm = ctx.getSystemService(LocationManager::class.java)
        val listener = object : LocationListener {
            override fun onLocationChanged(l: Location) {
                val cur = loc
                // Prefere o GPS: ignora a rede se houver um fix de GPS recente.
                if (l.provider == LocationManager.NETWORK_PROVIDER && cur != null &&
                    cur.provider == LocationManager.GPS_PROVIDER &&
                    SystemClock.elapsedRealtimeNanos() - cur.elapsedRealtimeNanos < 10_000_000_000L
                ) return
                loc = l
            }
            @Deprecated("Deprecated in Java")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
            override fun onProviderEnabled(provider: String) {}
            override fun onProviderDisabled(provider: String) {}
        }
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        loc = providers.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }.maxByOrNull { it.time }
        for (p in providers) {
            if (runCatching { lm.isProviderEnabled(p) }.getOrDefault(false)) {
                runCatching { lm.requestLocationUpdates(p, 1000L, 0f, listener, Looper.getMainLooper()) }
            }
        }
        onDispose { lm.removeUpdates(listener) }
    }
    return loc
}

@Composable
fun rememberWeather(loc: Location?): Weather? {
    val key = loc?.let { (it.latitude * 20).roundToInt() to (it.longitude * 20).roundToInt() }
    val w by produceState<Weather?>(null, key) {
        val l = loc ?: return@produceState
        while (true) {
            val r = withContext(Dispatchers.IO) { fetchWeather(l.latitude, l.longitude) }
            if (r != null) value = r
            delay(if (r != null) 20 * 60_000L else 60_000L)
        }
    }
    return w
}

@Composable
fun rememberBattery(): Int? {
    val ctx = LocalContext.current
    val b by produceState<Int?>(null) {
        val bm = ctx.getSystemService(BatteryManager::class.java)
        while (true) {
            value = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 0..100 }
            delay(60_000)
        }
    }
    return b
}

fun weatherIcon(w: Weather): ImageVector = when (w.code) {
    0 -> if (w.isDay) Icons.Filled.WbSunny else Icons.Filled.NightsStay
    1, 2 -> if (w.isDay) Icons.Filled.WbCloudy else Icons.Filled.NightsStay
    3, 45, 48 -> Icons.Filled.Cloud
    in 51..67, in 80..82 -> Icons.Filled.WaterDrop
    in 71..77 -> Icons.Filled.AcUnit
    in 95..99 -> Icons.Filled.Thunderstorm
    else -> Icons.Filled.Cloud
}

val WeatherYellow = Color(0xFFF2B400)

// ---------- peças visuais ----------
@Composable
fun cardShape(): Shape {
    val r = when (LocalLayout.current) {
        LayoutId.A -> 3f
        LayoutId.B -> 2f
        LayoutId.C -> 4.5f
    }
    return RoundedCornerShape(r.u())
}

@Composable
fun IceCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    background: Brush? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val p = LocalIce.current
    val s = cardShape()
    var m = modifier.clip(s).background(p.s1)
    if (background != null) m = m.background(background)
    m = m.border(1.dp, p.line, s)
    if (onClick != null) m = m.clickable(onClick = onClick)
    Box(m, content = content)
}

@Composable
fun Eyebrow(text: String, dot: Color? = null, modifier: Modifier = Modifier) {
    val p = LocalIce.current
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (dot != null) {
            Box(Modifier.size(1.6f.u()).clip(CircleShape).background(dot))
            Spacer(Modifier.width(1.2f.u()))
        }
        Text(
            text.uppercase(), fontSize = 2.6f.us(), letterSpacing = 0.1.em,
            fontWeight = FontWeight.SemiBold, color = p.mut, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun Pill(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    bg: Color = LocalIce.current.s2,
    fg: Color = LocalIce.current.fg,
    onClick: (() -> Unit)? = null,
) {
    val p = LocalIce.current
    var m = modifier.clip(RoundedCornerShape(50)).background(bg).border(1.dp, p.line, RoundedCornerShape(50))
    if (onClick != null) m = m.clickable(onClick = onClick)
    Row(
        m.padding(horizontal = 2.6f.u(), vertical = 1.5f.u()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(1.2f.u()),
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(3.4f.u()), tint = fg)
        Text(text, color = fg, fontSize = 3f.us(), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun RoundIconButton(
    icon: ImageVector,
    desc: String,
    size: Dp,
    filled: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val p = LocalIce.current
    Box(
        modifier.size(size).clip(CircleShape)
            .background(if (filled) p.acc else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, desc, Modifier.size(size * 0.55f), tint = if (filled) p.accFg else p.fg)
    }
}

@Composable
fun Cover(art: ImageBitmap?, modifier: Modifier = Modifier) {
    val r = RoundedCornerShape(2.2f.u())
    if (art != null) {
        Image(art, null, modifier.clip(r), contentScale = ContentScale.Crop)
    } else {
        Box(
            modifier.clip(r).background(
                Brush.linearGradient(listOf(Color(0xFFFF6A3D), Color(0xFF7A3CFF), Color(0xFFFF3D8B)))
            ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.MusicNote, null, Modifier.fillMaxSize(0.4f), tint = Color.White.copy(alpha = 0.85f))
        }
    }
}

@Composable
fun MediaProgress(np: NowPlaying, modifier: Modifier = Modifier) {
    val p = LocalIce.current
    val now by produceState(SystemClock.elapsedRealtime(), np) {
        while (true) {
            value = SystemClock.elapsedRealtime()
            delay(1000)
        }
    }
    val pos = np.currentPosition(now)
    val frac = if (np.durationMs > 0) (pos.toFloat() / np.durationMs).coerceIn(0f, 1f) else 0f
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(1.6f.u())) {
        Text(fmtMs(pos), fontSize = 2.6f.us(), color = p.mut)
        Box(Modifier.weight(1f).height(1f.u()).clip(RoundedCornerShape(50)).background(p.s2)) {
            Box(Modifier.fillMaxHeight().fractionalWidth(frac).background(p.acc))
        }
        Text(if (np.durationMs > 0) fmtMs(np.durationMs) else "--:--", fontSize = 2.6f.us(), color = p.mut)
    }
}

private fun Modifier.fractionalWidth(f: Float): Modifier = this.fillMaxWidth(f)
