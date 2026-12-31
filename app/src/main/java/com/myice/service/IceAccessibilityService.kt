package com.myice.service

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Usado só para duas coisas:
 * 1. Ação global "alternar tela dividida" (coloca o MyICE e o Waze lado a lado).
 * 2. Saber na hora qual app foi para a frente (para o dock flutuante).
 * Não lê conteúdo de tela (canRetrieveWindowContent=false).
 */
class IceAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        instance = this
        connected.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        // Ignora o próprio MyICE: a janela do dock flutuante também gera esse evento.
        if (pkg == packageName || pkg in IGNORED || pkg.contains("inputmethod") || pkg.contains("keyboard")) return
        // Só conta telas de verdade (Activities). Janelas soltas, como a do launcher da Samsung
        // que aparece por cima durante animações, geram eventos falsos.
        val cls = event.className?.toString() ?: return
        val isActivity = runCatching { packageManager.getActivityInfo(ComponentName(pkg, cls), 0) }.isSuccess
        if (!isActivity) return
        ForegroundTracker.a11yPkg = pkg
        ForegroundTracker.a11yTime = System.currentTimeMillis()
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        if (instance === this) {
            instance = null
            connected.value = false
        }
        super.onDestroy()
    }

    fun toggleSplit(): Boolean = performGlobalAction(GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN)

    companion object {
        @Volatile var instance: IceAccessibilityService? = null
            private set
        val connected = MutableStateFlow(false)

        private val IGNORED = setOf("com.android.systemui", "android", "com.samsung.android.app.cocktailbarservice")

        fun isEnabled(ctx: Context): Boolean {
            val flat = ComponentName(ctx, IceAccessibilityService::class.java).flattenToString()
            val enabled = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
                ?: return false
            return enabled.split(':').any { it.equals(flat, ignoreCase = true) }
        }
    }
}
