package com.myice

import android.app.ActivityManager
import android.content.Context
import android.os.Handler
import android.os.Looper
import com.myice.embed.EmbedClient
import com.myice.overlay.DockOverlay

/** Botão "Sair": fecha o dock flutuante e o MyICE de verdade (remove dos recentes). */
object AppExit {
    @Volatile var exiting = false
        private set

    fun exitAll(ctx: Context) {
        exiting = true
        DockOverlay.hide()
        EmbedClient.release()
        val am = ctx.getSystemService(ActivityManager::class.java)
        am?.appTasks?.forEach { runCatching { it.finishAndRemoveTask() } }
        Handler(Looper.getMainLooper()).postDelayed({ exiting = false }, 1500)
    }

    /** O MyICE ainda tem uma tarefa aberta? (false = foi fechado pelos recentes) */
    fun hasTask(ctx: Context): Boolean =
        ctx.getSystemService(ActivityManager::class.java)?.appTasks?.isNotEmpty() ?: false
}
