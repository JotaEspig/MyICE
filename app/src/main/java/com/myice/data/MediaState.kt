package com.myice.data

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.flow.MutableStateFlow

data class NowPlaying(
    val pkg: String,
    val title: String,
    val artist: String,
    val art: ImageBitmap?,
    val playing: Boolean,
    val positionMs: Long,
    val updatedAt: Long,
    val speed: Float,
    val durationMs: Long,
) {
    fun currentPosition(now: Long = SystemClock.elapsedRealtime()): Long {
        if (!playing) return positionMs
        val p = positionMs + ((now - updatedAt) * speed).toLong()
        return if (durationMs > 0) p.coerceIn(0, durationMs) else p
    }
}

/**
 * Lê as sessões de mídia ativas (Spotify, YouTube Music...) e expõe a que está tocando.
 * Só funciona com o acesso a notificações liberado: o MediaSessionManager exige o NotificationListener.
 */
object MediaState {
    val nowPlaying = MutableStateFlow<NowPlaying?>(null)
    val listenerConnected = MutableStateFlow(false)
    /** Último player que teve sessão ativa (para o atalho do dock). */
    @Volatile var lastPkg: String? = null

    private var msm: MediaSessionManager? = null
    private var component: ComponentName? = null
    private var controllers: List<MediaController> = emptyList()
    private var active: MediaController? = null
    private val handler = Handler(Looper.getMainLooper())

    private val cb = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = recompute()
        override fun onMetadataChanged(metadata: MediaMetadata?) = recompute()
        override fun onSessionDestroyed() = refresh()
    }

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { list ->
        setControllers(list ?: emptyList())
    }

    fun attach(ctx: Context, cn: ComponentName) {
        val m = ctx.getSystemService(MediaSessionManager::class.java) ?: return
        msm = m
        component = cn
        try {
            m.addOnActiveSessionsChangedListener(sessionsListener, cn, handler)
            setControllers(m.getActiveSessions(cn))
        } catch (_: SecurityException) {
        }
    }

    fun detach() {
        runCatching { msm?.removeOnActiveSessionsChangedListener(sessionsListener) }
        controllers.forEach { runCatching { it.unregisterCallback(cb) } }
        controllers = emptyList()
        active = null
        nowPlaying.value = null
    }

    fun refresh() {
        val m = msm ?: return
        val cn = component ?: return
        try {
            setControllers(m.getActiveSessions(cn))
        } catch (_: SecurityException) {
        }
    }

    private fun setControllers(list: List<MediaController>) {
        controllers.forEach { runCatching { it.unregisterCallback(cb) } }
        controllers = list
        list.forEach { it.registerCallback(cb, handler) }
        recompute()
    }

    private fun recompute() {
        val c = controllers.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: active?.takeIf { a -> controllers.any { it.sessionToken == a.sessionToken } }
            ?: controllers.firstOrNull { it.metadata != null }
        active = c
        if (c == null) {
            nowPlaying.value = null
            return
        }
        lastPkg = c.packageName
        val md = c.metadata
        val st = c.playbackState
        val art = md?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: md?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: md?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        nowPlaying.value = NowPlaying(
            pkg = c.packageName,
            title = md?.getString(MediaMetadata.METADATA_KEY_TITLE)
                ?: md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) ?: "",
            artist = md?.getString(MediaMetadata.METADATA_KEY_ARTIST)
                ?: md?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
                ?: md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE) ?: "",
            art = art?.let { runCatching { it.asImageBitmap() }.getOrNull() },
            playing = st?.state == PlaybackState.STATE_PLAYING,
            positionMs = st?.position ?: 0L,
            updatedAt = st?.lastPositionUpdateTime?.takeIf { it > 0 } ?: SystemClock.elapsedRealtime(),
            speed = st?.playbackSpeed?.takeIf { it > 0f } ?: 1f,
            durationMs = md?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L,
        )
    }

    fun playPause() {
        val c = active ?: return
        if (c.playbackState?.state == PlaybackState.STATE_PLAYING) c.transportControls.pause()
        else c.transportControls.play()
    }

    fun next() { active?.transportControls?.skipToNext() }
    fun prev() { active?.transportControls?.skipToPrevious() }
}
