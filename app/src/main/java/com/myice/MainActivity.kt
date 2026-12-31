package com.myice

import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myice.overlay.DockOverlay
import com.myice.ui.IceRoot
import com.myice.ui.theme.IceTheme
import com.myice.ui.theme.LocalSplit

class MainActivity : ComponentActivity() {
    private val split = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        val app = application as MyIceApp
        split.value = isInMultiWindowMode
        SplitScreen.handleIntent(this, intent)
        setContent {
            val settings by app.settings.state.collectAsStateWithLifecycle()
            LaunchedEffect(settings.keepScreenOn) {
                if (settings.keepScreenOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            IceTheme(settings) {
                CompositionLocalProvider(LocalSplit provides split.value) {
                    IceRoot(settings, onBackAtHome = { moveTaskToBack(true) })
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        SplitScreen.handleIntent(this, intent)
    }

    override fun onMultiWindowModeChanged(isInMultiWindowMode: Boolean, newConfig: Configuration) {
        super.onMultiWindowModeChanged(isInMultiWindowMode, newConfig)
        split.value = isInMultiWindowMode
        SplitScreen.onMultiWindowChanged(this, isInMultiWindowMode)
    }

    override fun onStart() {
        super.onStart()
        DockOverlay.hide()
    }

    /** Saiu do MyICE (abriu Waze/Spotify, apertou Home...): mostra o dock flutuante. */
    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations && !isFinishing && !AppExit.exiting &&
            (application as MyIceApp).settings.state.value.dockEnabled
        ) {
            DockOverlay.show(this)
        } else {
            DockOverlay.suppressNext = false
        }
    }

    /** Fechou o app de verdade: o dock vai junto. */
    override fun onDestroy() {
        if (isFinishing) DockOverlay.hide()
        super.onDestroy()
    }
}
