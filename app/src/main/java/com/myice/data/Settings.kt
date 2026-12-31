package com.myice.data

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

enum class LayoutId(val label: String, val desc: String) {
    A("A · Cockpit", "Dock lateral com relógio, mapa grande"),
    B("B · Painel", "Barras em cima e embaixo, botões grandes"),
    C("C · Mosaico", "Trilho fino e blocos arredondados"),
}

enum class PaletteId(val label: String) { GRAFITE("Grafite"), OCEANO("Oceano"), AMBAR("Âmbar"), PISTA("Pista") }

enum class ThemeMode(val label: String) { SYSTEM("Sistema"), SCHEDULE("Por horário"), DARK("Escuro"), LIGHT("Claro") }

enum class NavApp(val label: String, val pkg: String) {
    WAZE("Waze", "com.waze"),
    GMAPS("Google Maps", "com.google.android.apps.maps"),
}

enum class MusicApp(val label: String, val pkg: String) {
    SPOTIFY("Spotify", "com.spotify.music"),
    YTMUSIC("YouTube Music", "com.google.android.apps.youtube.music"),
}

data class AppSettings(
    val layout: LayoutId = LayoutId.A,
    val palette: PaletteId = PaletteId.GRAFITE,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val keepScreenOn: Boolean = true,
    val dockEnabled: Boolean = true,
    val autoStart: Boolean = true,
    val carBtAddress: String = "",
    val carBtName: String = "",
    val navApp: NavApp = NavApp.WAZE,
    val musicApp: MusicApp = MusicApp.SPOTIFY,
    /** Mostrar o Waze/Maps de verdade dentro do MyICE (tela virtual via Shizuku). */
    val embedNav: Boolean = true,
    /** Mostrar o player (Spotify...) de verdade na tela Música. */
    val embedMusic: Boolean = true,
    val homeAddress: String = "",
    val workAddress: String = "",
    /** null = ainda não personalizado; usa os favoritos padrão. */
    val favorites: List<String>? = null,
)

private val Context.dataStore by preferencesDataStore("settings")

private inline fun <reified T : Enum<T>> enumOr(v: String?, d: T): T =
    v?.let { runCatching { enumValueOf<T>(it) }.getOrNull() } ?: d

class SettingsRepo(private val ctx: Context, scope: CoroutineScope) {
    private object K {
        val layout = stringPreferencesKey("layout")
        val palette = stringPreferencesKey("palette")
        val themeMode = stringPreferencesKey("themeMode")
        val keepScreenOn = booleanPreferencesKey("keepScreenOn")
        val dockEnabled = booleanPreferencesKey("dockEnabled")
        val autoStart = booleanPreferencesKey("autoStart")
        val carBtAddress = stringPreferencesKey("carBtAddress")
        val carBtName = stringPreferencesKey("carBtName")
        val navApp = stringPreferencesKey("navApp")
        val musicApp = stringPreferencesKey("musicApp")
        val embedNav = booleanPreferencesKey("embedNav")
        val embedMusic = booleanPreferencesKey("embedMusic")
        val homeAddress = stringPreferencesKey("homeAddress")
        val workAddress = stringPreferencesKey("workAddress")
        val favorites = stringPreferencesKey("favorites")
    }

    private fun read(p: Preferences) = AppSettings(
        layout = enumOr(p[K.layout], LayoutId.A),
        palette = enumOr(p[K.palette], PaletteId.GRAFITE),
        themeMode = enumOr(p[K.themeMode], ThemeMode.SYSTEM),
        keepScreenOn = p[K.keepScreenOn] ?: true,
        dockEnabled = p[K.dockEnabled] ?: true,
        autoStart = p[K.autoStart] ?: true,
        carBtAddress = p[K.carBtAddress] ?: "",
        carBtName = p[K.carBtName] ?: "",
        navApp = enumOr(p[K.navApp], NavApp.WAZE),
        musicApp = enumOr(p[K.musicApp], MusicApp.SPOTIFY),
        embedNav = p[K.embedNav] ?: true,
        embedMusic = p[K.embedMusic] ?: true,
        homeAddress = p[K.homeAddress] ?: "",
        workAddress = p[K.workAddress] ?: "",
        favorites = p[K.favorites]?.split('|')?.filter { it.isNotBlank() },
    )

    private fun write(p: MutablePreferences, s: AppSettings) {
        p[K.layout] = s.layout.name
        p[K.palette] = s.palette.name
        p[K.themeMode] = s.themeMode.name
        p[K.keepScreenOn] = s.keepScreenOn
        p[K.dockEnabled] = s.dockEnabled
        p[K.autoStart] = s.autoStart
        p[K.carBtAddress] = s.carBtAddress
        p[K.carBtName] = s.carBtName
        p[K.navApp] = s.navApp.name
        p[K.musicApp] = s.musicApp.name
        p[K.embedNav] = s.embedNav
        p[K.embedMusic] = s.embedMusic
        p[K.homeAddress] = s.homeAddress
        p[K.workAddress] = s.workAddress
        val fav = s.favorites
        if (fav == null) p.remove(K.favorites) else p[K.favorites] = fav.joinToString("|")
    }

    val flow: Flow<AppSettings> = ctx.dataStore.data.map { read(it) }
    val state: StateFlow<AppSettings> = flow.stateIn(scope, SharingStarted.Eagerly, AppSettings())

    suspend fun update(f: (AppSettings) -> AppSettings) {
        ctx.dataStore.edit { p -> write(p, f(read(p))) }
    }
}
