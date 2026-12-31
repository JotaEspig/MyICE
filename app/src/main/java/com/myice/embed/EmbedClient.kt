package com.myice.embed

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.Surface
import com.myice.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import rikka.shizuku.Shizuku
import java.util.concurrent.Executors

/** Lado do app: conversa com o [EmbedService] (via Shizuku) e mantém a tela virtual do Waze. */
object EmbedClient {
    enum class Status { NOT_INSTALLED, NOT_RUNNING, NO_PERMISSION, CONNECTING, READY, ERROR }

    const val SHIZUKU_PKG = "moe.shizuku.privileged.api"
    private const val TAG = "MyICE.Embed"
    private const val REQ = 4711

    val status = MutableStateFlow(Status.NOT_RUNNING)
    val lastError = MutableStateFlow<String?>(null)

    const val NAV = "nav"
    const val MUSIC = "music"

    @Volatile private var service: IEmbedService? = null

    /** Estado de cada tela virtual (uma por [key]). */
    private class Slot {
        @Volatile var displayId = -1
        @Volatile var launchedPkg: String? = null
    }
    private val slots = java.util.concurrent.ConcurrentHashMap<String, Slot>()
    private fun slot(key: String) = slots.getOrPut(key) { Slot() }
    private fun resetSlots() = slots.values.forEach { it.displayId = -1; it.launchedPkg = null }
    @Volatile private var binding = false

    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private lateinit var app: Context

    fun init(ctx: Context) {
        app = ctx.applicationContext
        Shizuku.addBinderReceivedListenerSticky { main.post { refresh() } }
        Shizuku.addBinderDeadListener {
            service = null
            resetSlots()
            binding = false
            main.post { refresh() }
        }
        Shizuku.addRequestPermissionResultListener { _, _ -> main.post { refresh() } }
        refresh()
    }

    fun refresh() {
        status.value = when {
            !installed() -> Status.NOT_INSTALLED
            !runCatching { Shizuku.pingBinder() }.getOrDefault(false) -> Status.NOT_RUNNING
            Shizuku.isPreV11() -> Status.ERROR.also { lastError.value = "Versão do Shizuku muito antiga" }
            Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED -> Status.NO_PERMISSION
            service != null -> Status.READY
            else -> {
                bind()
                if (status.value == Status.ERROR) Status.ERROR else Status.CONNECTING
            }
        }
    }

    fun installed(): Boolean =
        runCatching { app.packageManager.getPackageInfo(SHIZUKU_PKG, 0) }.isSuccess

    fun requestPermission() {
        if (runCatching { Shizuku.pingBinder() }.getOrDefault(false)) Shizuku.requestPermission(REQ)
    }

    private val args by lazy {
        Shizuku.UserServiceArgs(ComponentName(app.packageName, EmbedService::class.java.name))
            .daemon(false)
            .processNameSuffix("embed")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
    }

    private val conn = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            binding = false
            if (binder != null && binder.pingBinder()) {
                service = IEmbedService.Stub.asInterface(binder)
                lastError.value = null
            }
            main.post { refresh() }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            binding = false
            service = null
            resetSlots()
            main.post { refresh() }
        }
    }

    private fun bind() {
        if (binding) return
        binding = true
        try {
            Shizuku.bindUserService(args, conn)
        } catch (e: Exception) {
            binding = false
            lastError.value = e.message
            status.value = Status.ERROR
            Log.w(TAG, "bindUserService falhou", e)
        }
    }

    /** A superfície do quadro [key] ficou pronta (ou mudou de tamanho): mostra [pkg] nela. */
    fun attach(key: String, surface: Surface, width: Int, height: Int, dpi: Int, pkg: String) {
        worker.execute {
            val s = service ?: return@execute
            val sl = slot(key)
            try {
                val id = s.createDisplay(key, surface, width, height, dpi)
                val isNew = id != sl.displayId
                sl.displayId = id
                if (isNew || sl.launchedPkg != pkg) {
                    val comp = component(pkg) ?: run {
                        lastError.value = "$pkg não está instalado"
                        return@execute
                    }
                    Log.d(TAG, s.launch(comp, id))
                    sl.launchedPkg = pkg
                }
                lastError.value = null
            } catch (e: Exception) {
                lastError.value = e.message
                Log.w(TAG, "attach falhou", e)
            }
        }
    }

    /** O quadro sumiu (outra tela, app em segundo plano): o app continua rodando sem desenhar. */
    fun detach(key: String) {
        worker.execute { runCatching { service?.setSurface(key, null, 0, 0, 0) } }
    }

    fun touch(key: String, e: MotionEvent) {
        val s = service ?: return
        val id = slot(key).displayId
        if (id < 0) return
        runCatching { s.injectMotion(e, id) }
    }

    fun back(key: String) {
        val s = service ?: return
        val id = slot(key).displayId
        if (id >= 0) runCatching { s.injectKey(KeyEvent.KEYCODE_BACK, id) }
    }

    /** Reabre o app na tela virtual (se ele fechou ou travou). */
    fun relaunch(key: String, pkg: String) {
        val sl = slot(key)
        sl.launchedPkg = null
        worker.execute {
            val s = service ?: return@execute
            val comp = component(pkg) ?: return@execute
            if (sl.displayId >= 0) runCatching { Log.d(TAG, s.launch(comp, sl.displayId)); sl.launchedPkg = pkg }
        }
    }

    /** Abre uma URI (ex.: rota) no app, dentro da tela virtual [key]. */
    fun openUri(key: String, uri: String, pkg: String): Boolean {
        val s = service ?: return false
        val id = slot(key).displayId
        if (id < 0) return false
        worker.execute { runCatching { Log.d(TAG, s.startUri(uri, pkg, id)) } }
        return true
    }

    private fun component(pkg: String): String? =
        app.packageManager.getLaunchIntentForPackage(pkg)?.component?.flattenToShortString()

    /** Fecha a tela virtual e o processo do serviço (botão Sair). */
    fun release() {
        worker.execute {
            runCatching { service?.release() }
            resetSlots()
            runCatching { Shizuku.unbindUserService(args, conn, true) }
            service = null
            binding = false
            main.post { refresh() }
        }
    }
}
