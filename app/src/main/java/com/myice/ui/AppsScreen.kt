package com.myice.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.myice.Launcher
import com.myice.MyIceApp
import com.myice.data.AppEntry
import com.myice.data.AppsRepo
import com.myice.data.LayoutId
import com.myice.ui.theme.LocalIce
import com.myice.ui.theme.LocalLand
import com.myice.ui.theme.LocalLayout
import com.myice.ui.theme.LocalSettings
import com.myice.ui.theme.u
import com.myice.ui.theme.us
import kotlinx.coroutines.launch

@Composable
fun AppsScreen(go: (Screen) -> Unit) {
    val app = MyIceApp.instance
    val repo = app.apps
    val all by repo.apps.collectAsState()
    val settings = LocalSettings.current
    val land = LocalLand.current
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { repo.refresh() }

    val favs = remember(all, settings.favorites) { repo.favoritesFor(settings) }
    val toggle: (AppEntry) -> Unit = { a ->
        scope.launch {
            app.settings.update { s ->
                val cur = s.favorites ?: AppsRepo.DEFAULT_FAVORITES.filter { id -> all.any { it.pkg == id } }
                s.copy(favorites = if (a.pkg in cur) cur - a.pkg else cur + a.pkg)
            }
        }
    }
    val open: (AppEntry) -> Unit = { a -> Launcher.openApp(ctx, a.pkg) }

    LazyVerticalGrid(
        columns = GridCells.Adaptive((if (land) 19f else 23f).u()),
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(3f.u()),
        horizontalArrangement = Arrangement.spacedBy(1f.u()),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) { SectionTitle("Favoritos") }
        items(favs, key = { "f:" + it.pkg }) { AppTile(it, open, toggle) }
        item(span = { GridItemSpan(maxLineSpan) }) {
            SectionTitle("Todos os apps · segure um app para adicionar ou tirar dos favoritos")
        }
        items(all, key = { it.pkg }) { AppTile(it, open, toggle) }
    }
}

@Composable
private fun SectionTitle(t: String) {
    Text(
        t, fontSize = 3f.us(), fontWeight = FontWeight.SemiBold, color = LocalIce.current.mut,
        modifier = Modifier.padding(top = 1f.u(), start = 1f.u()),
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppTile(a: AppEntry, open: (AppEntry) -> Unit, toggle: (AppEntry) -> Unit) {
    val shape = if (LocalLayout.current == LayoutId.C) CircleShape else RoundedCornerShape(3.4f.u())
    Column(
        Modifier.clip(RoundedCornerShape(2f.u()))
            .combinedClickable(onClick = { open(a) }, onLongClick = { toggle(a) })
            .padding(1f.u()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.2f.u()),
    ) {
        Image(a.icon, a.label, Modifier.size(14f.u()).clip(shape))
        Text(
            a.label, fontSize = 3f.us(), maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
        )
    }
}
