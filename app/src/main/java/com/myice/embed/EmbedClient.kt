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

    @Volatile private var service: IEmbedService? = null
    @Volatile var displayId = -1
        private set
    @Volatile private var launchedPkg: String? = null
    @Volatile private var binding = false

    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private lateinit var app: Context

    fun init(ctx: Context) {
        app = ctx.applicationContext
        Shizuku.addBinderReceivedListenerSticky { main.post { refresh() } }
        Shizuku.addBinderDeadListener {
            service = null
            displayId = -1
            launchedPkg = null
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
            displayId = -1
            launchedPkg = null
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

    /** A superfície do quadro do mapa ficou pronta (ou mudou de tamanho). */
    fun attach(surface: Surface, width: Int, height: Int, dpi: Int, pkg: String) {
        worker.execute {
            val s = service ?: return@execute
            try {
                val id = s.createDisplay(surface, width, height, dpi)
                val isNew = id != displayId
                displayId = id
                if (isNew || launchedPkg != pkg) {
                    val comp = app.packageManager.getLaunchIntentForPackage(pkg)?.component?.flattenToShortString()
                    if (comp == null) {
                        lastError.value = "$pkg não está instalado"
                        return@execute
                    }
                    Log.d(TAG, s.launch(comp, id))
                    launchedPkg = pkg
                }
                lastError.value = null
            } catch (e: Exception) {
                lastError.value = e.message
                Log.w(TAG, "attach falhou", e)
            }
        }
    }

    /** O quadro sumiu (outra tela, app em segundo plano): o Waze continua rodando sem desenhar. */
    fun detach() {
        worker.execute { runCatching { service?.setSurface(null, 0, 0, 0) } }
    }

    fun touch(e: MotionEvent) {
        val s = service ?: return
        val id = displayId
        if (id < 0) return
        runCatching { s.injectMotion(e, id) }
    }

    fun back() {
        val s = service ?: return
        if (displayId >= 0) runCatching { s.injectKey(KeyEvent.KEYCODE_BACK, displayId) }
    }

    /** Reabre o app na tela virtual (se ele fechou ou travou). */
    fun relaunch(pkg: String) {
        launchedPkg = null
        worker.execute {
            val s = service ?: return@execute
            val comp = app.packageManager.getLaunchIntentForPackage(pkg)?.component?.flattenToShortString() ?: return@execute
            if (displayId >= 0) runCatching { Log.d(TAG, s.launch(comp, displayId)); launchedPkg = pkg }
        }
    }

    /** Abre uma URI (ex.: rota) no app, dentro da tela virtual. */
    fun openUri(uri: String, pkg: String): Boolean {
        val s = service ?: return false
        if (displayId < 0) return false
        worker.execute { runCatching { Log.d(TAG, s.startUri(uri, pkg, displayId)) } }
        return true
    }

    /** Fecha a tela virtual e o processo do serviço (botão Sair). */
    fun release() {
        worker.execute {
            runCatching { service?.release() }
            displayId = -1
            launchedPkg = null
            runCatching { Shizuku.unbindUserService(args, conn, true) }
            service = null
            binding = false
            main.post { refresh() }
        }
    }
}
