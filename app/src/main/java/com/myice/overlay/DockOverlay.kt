package com.myice.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.myice.AppExit
import com.myice.service.ForegroundTracker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.math.max

/**
 * Janela por cima dos outros apps (TYPE_APPLICATION_OVERLAY) com o dock do MyICE.
 * Aparece quando o MyICE sai da tela e some quando ele volta.
 */
object DockOverlay {
    private var view: ComposeView? = null
    private var owner: OverlayOwner? = null
    private var lp: WindowManager.LayoutParams? = null
    private var job: Job? = null
    private val scope = MainScope()
    private val main = Handler(Looper.getMainLooper())

    /** Pula a próxima exibição (ex.: ao abrir telas de permissão do sistema). */
    @Volatile var suppressNext = false

    /** Pacote do app que está na frente agora. */
    val foreground = MutableStateFlow<String?>(null)

    private var savedX = 0
    private var savedY = -1
    private var dragStartX = 0
    private var dragStartY = 0

    fun show(ctx: Context) {
        if (suppressNext) {
            suppressNext = false
            return
        }
        val app = ctx.applicationContext
        if (view != null || !Settings.canDrawOverlays(app)) return
        val wm = app.getSystemService(WindowManager::class.java) ?: return
        if (savedY < 0) savedY = app.resources.displayMetrics.heightPixels / 5

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = savedX
            y = savedY
        }
        val o = OverlayOwner().also { it.create() }
        val cv = ComposeView(app).apply {
            setViewTreeLifecycleOwner(o)
            setViewTreeSavedStateRegistryOwner(o)
            setViewTreeViewModelStoreOwner(o)
            setContent { FloatingDock() }
        }
        try {
            wm.addView(cv, params)
        } catch (_: Exception) {
            o.destroy()
            return
        }
        o.resume()
        view = cv
        owner = o
        lp = params
        foreground.value = ForegroundTracker.lastLaunched
        job = scope.launch {
            delay(400) // dá tempo do outro app chegar na frente
            while (isActive) {
                // App fechado pelos recentes: o dock some junto.
                if (!AppExit.hasTask(app)) {
                    hide()
                    break
                }
                foreground.value = withContext(Dispatchers.IO) { ForegroundTracker.current(app) }
                delay(1200)
            }
        }
    }

    fun hide() {
        job?.cancel()
        job = null
        view?.let { v ->
            runCatching { v.context.getSystemService(WindowManager::class.java)?.removeView(v) }
        }
        owner?.destroy()
        view = null
        owner = null
        lp = null
    }

    /** Fechar pelo próprio dock: adia para não remover a view no meio do toque. */
    fun closeFromDock() = main.post { hide() }

    @SuppressLint("ClickableViewAccessibility")
    fun onHandleTouch(e: MotionEvent, downRaw: FloatArray): Boolean {
        val v = view ?: return false
        val p = lp ?: return false
        val wm = v.context.getSystemService(WindowManager::class.java) ?: return false
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downRaw[0] = e.rawX
                downRaw[1] = e.rawY
                dragStartX = p.x
                dragStartY = p.y
            }
            MotionEvent.ACTION_MOVE -> {
                p.x = dragStartX + (e.rawX - downRaw[0]).toInt()
                p.y = dragStartY + (e.rawY - downRaw[1]).toInt()
                runCatching { wm.updateViewLayout(v, p) }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val dm = v.resources.displayMetrics
                p.x = if (p.x + v.width / 2 > dm.widthPixels / 2) dm.widthPixels - v.width else 0
                p.y = p.y.coerceIn(0, max(0, dm.heightPixels - v.height))
                runCatching { wm.updateViewLayout(v, p) }
                savedX = p.x
                savedY = p.y
            }
        }
        return true
    }
}

private class OverlayOwner : LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {
    private val registry = LifecycleRegistry(this)
    private val ssc = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = ssc.savedStateRegistry
    override val viewModelStore = ViewModelStore()

    fun create() {
        ssc.performAttach()
        ssc.performRestore(null)
        registry.currentState = Lifecycle.State.CREATED
    }

    fun resume() {
        registry.currentState = Lifecycle.State.RESUMED
    }

    fun destroy() {
        registry.currentState = Lifecycle.State.DESTROYED
        viewModelStore.clear()
    }
}
