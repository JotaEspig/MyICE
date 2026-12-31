package com.myice

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import com.myice.service.ForegroundTracker
import com.myice.service.IceAccessibilityService

/**
 * Tela dividida: MyICE de um lado, Waze/Maps real do outro.
 *
 * Fluxo a partir do MyICE em tela cheia:
 *  1. Acessibilidade executa "alternar tela dividida" → o MyICE vai para uma metade.
 *  2. Quando a Activity entra em multi-janela, abrimos o app com FLAG_ACTIVITY_LAUNCH_ADJACENT
 *     para ele ocupar a outra metade. (Se o callback não vier, um timeout faz o mesmo.)
 */
object SplitScreen {
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var pending: String? = null

    fun Context.findActivity(): Activity? {
        var c: Context? = this
        while (c is ContextWrapper) {
            if (c is Activity) return c
            c = c.baseContext
        }
        return null
    }

    fun inSplit(ctx: Context): Boolean = ctx.findActivity()?.isInMultiWindowMode == true

    const val EXTRA_SPLIT_WITH = "com.myice.SPLIT_WITH"

    /**
     * Abre [pkg] ao lado do MyICE. No One UI (Samsung), abrir com FLAG_ACTIVITY_LAUNCH_ADJACENT a partir
     * do app que está na tela já cria a tela dividida. Se o aparelho não dividir sozinho, tenta a
     * ação global de Acessibilidade.
     */
    fun openBeside(ctx: Context, pkg: String) {
        val act = ctx.findActivity()
        launchAdjacent(act ?: ctx, pkg)
        if (act == null || act.isInMultiWindowMode) return
        val svc = IceAccessibilityService.instance ?: return
        // Plano B para aparelhos que abrem "ao lado" em tela cheia: se o MyICE sumir sem dividir,
        // volta e usa a ação global.
        main.postDelayed({
            if (!act.isInMultiWindowMode && !act.hasWindowFocus() && pending == null) {
                pending = pkg
                val ok = svc.toggleSplit()
                Log.d(TAG, "fallback toggleSplit=$ok")
                if (!ok) pending = null
            }
        }, 1500)
    }

    /** Chamado pela MainActivity quando entra/sai de multi-janela. */
    fun onMultiWindowChanged(act: Activity, inMulti: Boolean) {
        if (!inMulti) return
        val p = pending ?: return
        pending = null
        main.postDelayed({ launchAdjacent(act, p) }, 350)
    }

    /**
     * Pedido do dock flutuante (com o Waze em tela cheia): traz o MyICE para a frente e é ele
     * quem abre o Waze ao lado. Só o app visível consegue pedir a tela dividida.
     */
    fun splitWithMyIce(ctx: Context, pkg: String) {
        val app = ctx.applicationContext
        app.startActivity(
            Intent(app, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(EXTRA_SPLIT_WITH, pkg)
        )
    }

    /** MainActivity recebeu o pedido acima: espera ficar visível e abre o app ao lado. */
    fun handleIntent(act: Activity, intent: Intent?) {
        val pkg = intent?.getStringExtra(EXTRA_SPLIT_WITH) ?: return
        intent.removeExtra(EXTRA_SPLIT_WITH)
        main.postDelayed({ openBeside(act, pkg) }, 600)
    }

    /** Sai da tela dividida (o MyICE volta a ocupar tudo). */
    fun exit(ctx: Context) {
        if (IceAccessibilityService.instance?.toggleSplit() != true) {
            Toast.makeText(ctx, "Arraste a divisória do meio até a borda para sair da tela dividida", Toast.LENGTH_LONG).show()
        }
    }

    private const val TAG = "MyICE.Split"

    private fun launchAdjacent(ctx: Context, pkg: String) {
        Log.d(TAG, "launchAdjacent($pkg) inSplit=${inSplit(ctx)}")
        val i = ctx.packageManager.getLaunchIntentForPackage(pkg) ?: run {
            Toast.makeText(ctx, "App não instalado", Toast.LENGTH_SHORT).show()
            return
        }
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT)
        ForegroundTracker.lastLaunched = pkg
        runCatching { ctx.startActivity(i) }
    }
}
