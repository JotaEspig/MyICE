package com.myice.embed

import android.annotation.SuppressLint
import android.content.AttributionSource
import android.content.Context
import android.content.ContextWrapper
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.InputDevice
import android.view.InputEvent
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.Surface
import androidx.annotation.RequiresApi
import org.lsposed.hiddenapibypass.HiddenApiBypass
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.system.exitProcess

/**
 * Roda num processo separado com o usuário **shell** (iniciado pelo Shizuku), com as mesmas
 * permissões do `adb shell`. Faz o que o scrcpy faz com `--new-display`:
 *  - cria uma tela virtual que desenha numa Surface do MyICE;
 *  - abre o Waze/Maps nessa tela (`am start --display N`);
 *  - injeta os toques do usuário nela.
 */
class EmbedService : IEmbedService.Stub {

    private var ctx: Context? = null
    private val thread = HandlerThread("myice-embed").apply { start() }
    private val handler = Handler(thread.looper)
    private val displays = HashMap<String, VirtualDisplay>()

    /** Shizuku antigo: construtor sem parâmetros. */
    constructor() : super() {
        setup()
    }

    /** Shizuku 13+: recebe um Context. */
    constructor(context: Context) : super() {
        ctx = context
        setup()
    }

    private fun setup() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { HiddenApiBypass.addHiddenApiExemptions("") }
        }
        Log.i(TAG, "EmbedService iniciado (uid=${android.os.Process.myUid()})")
    }

    // ---------------------------------------------------------------- tela virtual

    override fun createDisplay(key: String, surface: Surface?, width: Int, height: Int, dpi: Int): Int = onLooper {
        val cur = displays[key]
        if (cur != null) {
            cur.resize(width, height, dpi)
            cur.surface = surface
            return@onLooper cur.display.displayId
        }
        val dm = shellDisplayManager()
        val d = dm.createVirtualDisplay("MyICE-$key", width, height, dpi, surface, displayFlags())
            ?: throw IllegalStateException("createVirtualDisplay retornou null")
        displays[key] = d
        Log.i(TAG, "Tela virtual '$key' criada: id=${d.display.displayId} ${width}x$height@$dpi")
        d.display.displayId
    }

    override fun setSurface(key: String, surface: Surface?, width: Int, height: Int, dpi: Int) {
        onLooper {
            val d = displays[key] ?: return@onLooper
            if (surface != null && width > 0 && height > 0) d.resize(width, height, dpi)
            d.surface = surface
        }
    }

    override fun release() {
        onLooper {
            displays.values.forEach { runCatching { it.release() } }
            displays.clear()
        }
    }

    override fun destroy() {
        runCatching { release() }
        exitProcess(0)
    }

    private fun displayFlags(): Int {
        // Mesmos flags que o scrcpy usa em --new-display.
        var f = PUBLIC or PRESENTATION or OWN_CONTENT_ONLY or SUPPORTS_TOUCH or
            ROTATES_WITH_CONTENT or DESTROY_CONTENT_ON_REMOVAL
        if (Build.VERSION.SDK_INT >= 33) f = f or TRUSTED or OWN_DISPLAY_GROUP or ALWAYS_UNLOCKED or TOUCH_FEEDBACK_DISABLED
        if (Build.VERSION.SDK_INT >= 34) f = f or OWN_FOCUS or DEVICE_DISPLAY_GROUP
        return f
    }

    @SuppressLint("PrivateApi", "DiscouragedPrivateApi")
    private fun shellDisplayManager(): DisplayManager {
        val ctor = DisplayManager::class.java.getDeclaredConstructor(Context::class.java)
        ctor.isAccessible = true
        return ctor.newInstance(ShellContext(baseContext()))
    }

    @SuppressLint("PrivateApi")
    private fun baseContext(): Context {
        ctx?.let { return it }
        val at = Class.forName("android.app.ActivityThread")
        val thread = at.getMethod("systemMain").invoke(null)
        return (at.getMethod("getSystemContext").invoke(thread) as Context).also { ctx = it }
    }

    // ---------------------------------------------------------------- apps

    override fun launch(component: String, displayId: Int): String {
        val pkg = component.substringBefore('/')
        val out = StringBuilder()
        // Se o app já está aberto na tela principal, move a tarefa dele para a tela virtual.
        findRootTask(pkg)?.let { (rootId, onDisplay) ->
            if (onDisplay != displayId) out.append(exec("am", "display", "move-stack", rootId.toString(), displayId.toString()))
        }
        out.append(exec("am", "start", "--display", displayId.toString(), "-n", component))
        Log.i(TAG, "launch $component → $out")
        return out.toString()
    }

    override fun startUri(uri: String, pkg: String, displayId: Int): String =
        exec("am", "start", "--display", displayId.toString(), "-a", "android.intent.action.VIEW", "-d", uri, "-p", pkg)

    /** Lê `am stack list` e acha a tarefa raiz do pacote: (rootTaskId, displayId). */
    private fun findRootTask(pkg: String): Pair<Int, Int>? {
        val list = exec("am", "stack", "list")
        var rootId = -1
        var rootDisplay = -1
        val rootRe = Regex("""RootTask id=(\d+).*?displayId=(\d+)""")
        val taskRe = Regex("""taskId=\d+: ${Regex.escape(pkg)}/""")
        for (line in list.lineSequence()) {
            rootRe.find(line)?.let {
                rootId = it.groupValues[1].toInt()
                rootDisplay = it.groupValues[2].toInt()
            }
            if (rootId >= 0 && taskRe.containsMatchIn(line)) return rootId to rootDisplay
        }
        return null
    }

    private fun exec(vararg cmd: String): String = try {
        val p = ProcessBuilder(*cmd).redirectErrorStream(true).start()
        val text = p.inputStream.bufferedReader().readText()
        p.waitFor(5, TimeUnit.SECONDS)
        text
    } catch (e: Exception) {
        "erro: ${e.message}"
    }

    // ---------------------------------------------------------------- toque

    private val inputManager: Any by lazy {
        runCatching {
            Class.forName("android.hardware.input.InputManagerGlobal").getMethod("getInstance").invoke(null)
        }.getOrNull() ?: Class.forName("android.hardware.input.InputManager").getMethod("getInstance").invoke(null)!!
    }
    private val injectMethod by lazy {
        inputManager.javaClass.getMethod("injectInputEvent", InputEvent::class.java, Int::class.javaPrimitiveType)
    }
    private val setDisplayId by lazy {
        InputEvent::class.java.getMethod("setDisplayId", Int::class.javaPrimitiveType)
    }

    private fun inject(ev: InputEvent, displayId: Int) {
        try {
            setDisplayId.invoke(ev, displayId)
            injectMethod.invoke(inputManager, ev, 0 /* INJECT_INPUT_EVENT_MODE_ASYNC */)
        } catch (e: Exception) {
            Log.w(TAG, "inject falhou", e)
        }
    }

    override fun injectMotion(event: MotionEvent, displayId: Int) {
        event.source = InputDevice.SOURCE_TOUCHSCREEN
        inject(event, displayId)
    }

    override fun injectKey(keyCode: Int, displayId: Int) {
        val now = SystemClock.uptimeMillis()
        for (action in intArrayOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) {
            val ev = KeyEvent(now, now, action, keyCode, 0, 0, -1, 0, 0, InputDevice.SOURCE_KEYBOARD)
            inject(ev, displayId)
        }
    }

    // ---------------------------------------------------------------- util

    private fun <T> onLooper(block: () -> T): T {
        if (Looper.myLooper() == thread.looper) return block()
        val latch = CountDownLatch(1)
        var result: Result<T>? = null
        handler.post {
            result = runCatching(block)
            latch.countDown()
        }
        if (!latch.await(8, TimeUnit.SECONDS)) throw IllegalStateException("timeout na thread da tela virtual")
        return result!!.getOrElse {
            Log.e(TAG, "erro", it)
            throw IllegalStateException(it.toString())
        }
    }

    /** Context que se apresenta como o pacote do shell (uid 2000), como o scrcpy faz. */
    private class ShellContext(base: Context) : ContextWrapper(base) {
        override fun getPackageName(): String = SHELL_PKG
        override fun getOpPackageName(): String = SHELL_PKG
        override fun getApplicationContext(): Context = this

        @RequiresApi(31)
        override fun getAttributionSource(): AttributionSource =
            AttributionSource.Builder(SHELL_UID).setPackageName(SHELL_PKG).build()
    }

    companion object {
        private const val TAG = "MyICE.Embed"
        private const val SHELL_PKG = "com.android.shell"
        private const val SHELL_UID = 2000

        // DisplayManager.VIRTUAL_DISPLAY_FLAG_*
        private const val PUBLIC = 1
        private const val PRESENTATION = 1 shl 1
        private const val OWN_CONTENT_ONLY = 1 shl 3
        private const val SUPPORTS_TOUCH = 1 shl 6
        private const val ROTATES_WITH_CONTENT = 1 shl 7
        private const val DESTROY_CONTENT_ON_REMOVAL = 1 shl 8
        private const val TRUSTED = 1 shl 10
        private const val OWN_DISPLAY_GROUP = 1 shl 11
        private const val ALWAYS_UNLOCKED = 1 shl 12
        private const val TOUCH_FEEDBACK_DISABLED = 1 shl 13
        private const val OWN_FOCUS = 1 shl 14
        private const val DEVICE_DISPLAY_GROUP = 1 shl 15
    }
}
