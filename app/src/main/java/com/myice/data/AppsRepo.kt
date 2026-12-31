package com.myice.data

import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class AppEntry(val pkg: String, val label: String, val icon: ImageBitmap)

class AppsRepo(private val ctx: Context, private val scope: CoroutineScope) {
    private val _apps = MutableStateFlow<List<AppEntry>>(emptyList())
    val apps: StateFlow<List<AppEntry>> = _apps

    init { refresh() }

    fun refresh() {
        scope.launch(Dispatchers.IO) {
            val pm = ctx.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val list = pm.queryIntentActivities(intent, 0)
                .asSequence()
                .map { it.activityInfo }
                .filter { it.packageName != ctx.packageName }
                .distinctBy { it.packageName }
                .mapNotNull { ai ->
                    runCatching {
                        AppEntry(
                            ai.packageName,
                            ai.loadLabel(pm).toString(),
                            ai.loadIcon(pm).toBitmap(144, 144).asImageBitmap(),
                        )
                    }.getOrNull()
                }
                .sortedBy { it.label.lowercase() }
                .toList()
            _apps.value = list
        }
    }

    fun find(pkg: String?): AppEntry? = pkg?.let { p -> _apps.value.firstOrNull { it.pkg == p } }

    fun label(pkg: String?): String = find(pkg)?.label ?: KNOWN_LABELS[pkg] ?: pkg.orEmpty()

    /** Favoritos efetivos: os escolhidos pelo usuário, ou os padrões que estão instalados. */
    fun favoritesFor(settings: AppSettings): List<AppEntry> {
        val all = _apps.value.associateBy { it.pkg }
        val ids = settings.favorites ?: DEFAULT_FAVORITES
        return ids.mapNotNull { all[it] }
    }

    fun installedMediaApps(): List<AppEntry> = _apps.value.filter { it.pkg in MEDIA_PKGS }

    companion object {
        val NAV_PKGS = setOf("com.waze", "com.google.android.apps.maps")
        val MEDIA_PKGS = setOf(
            "com.spotify.music",
            "com.google.android.apps.youtube.music",
            "com.deezer.android.app",
            "com.amazon.mp3",
            "com.apple.android.music",
            "com.soundcloud.android",
            "com.audible.application",
            "au.com.shiftyjelly.pocketcasts",
            "com.google.android.apps.podcasts",
        )
        val DEFAULT_FAVORITES = listOf(
            "com.waze",
            "com.google.android.apps.maps",
            "com.spotify.music",
            "com.google.android.apps.youtube.music",
            "com.deezer.android.app",
            "com.whatsapp",
            "com.google.android.dialer",
            "com.google.android.apps.messaging",
            "com.google.android.apps.podcasts",
        )
        private val KNOWN_LABELS = mapOf(
            "com.waze" to "Waze",
            "com.google.android.apps.maps" to "Google Maps",
            "com.spotify.music" to "Spotify",
            "com.google.android.apps.youtube.music" to "YouTube Music",
        )
    }
}
