package com.myice.service

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Process

/**
 * Descobre qual app está na frente, para o dock flutuante decidir o que mostrar.
 * Com "Acesso ao uso" liberado usa o UsageStatsManager; sem ele, usa o último app aberto pelo MyICE.
 */
object ForegroundTracker {
    @Volatile var lastLaunched: String? = null
    @Volatile private var lastKnown: String? = null
    /** Atualizado em tempo real pelo serviço de Acessibilidade, quando ligado. */
    @Volatile var a11yPkg: String? = null
    @Volatile var a11yTime: Long = 0L

    fun hasUsageAccess(ctx: Context): Boolean {
        val ops = ctx.getSystemService(AppOpsManager::class.java) ?: return false
        val mode = ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun current(ctx: Context): String? {
        val a11y = if (IceAccessibilityService.instance != null) a11yPkg else null
        if (!hasUsageAccess(ctx)) return a11y ?: lastLaunched
        val usm = ctx.getSystemService(UsageStatsManager::class.java) ?: return lastLaunched
        val now = System.currentTimeMillis()
        val events = usm.queryEvents(now - 5 * 60_000, now)
        val e = UsageEvents.Event()
        var pkg: String? = null
        var time = 0L
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            if (e.eventType == UsageEvents.Event.ACTIVITY_RESUMED) {
                pkg = e.packageName
                time = e.timeStamp
            }
        }
        // Fica com o sinal mais recente entre Acessibilidade e histórico de uso.
        if (a11y != null && a11yTime >= time) return a11y.also { lastKnown = it }
        if (pkg != null) lastKnown = pkg
        return lastKnown ?: lastLaunched
    }
}
