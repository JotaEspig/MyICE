package com.myice

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import com.myice.data.NavApp
import com.myice.overlay.DockOverlay
import com.myice.service.ForegroundTracker

/** Tudo que abre outro app ou tela do sistema passa por aqui. */
object Launcher {

    private fun start(ctx: Context, i: Intent, pkg: String? = null): Boolean = try {
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        // Em tela dividida, tudo que o MyICE abre vai para a outra metade.
        if (SplitScreen.inSplit(ctx)) i.addFlags(Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT)
        ctx.startActivity(i)
        ForegroundTracker.lastLaunched = pkg ?: i.`package`
        true
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(ctx, "Nenhum app encontrado para isso", Toast.LENGTH_SHORT).show()
        false
    } catch (_: SecurityException) {
        false
    }

    fun openApp(ctx: Context, pkg: String): Boolean {
        val i = ctx.packageManager.getLaunchIntentForPackage(pkg)
        if (i == null) {
            Toast.makeText(ctx, "App não instalado", Toast.LENGTH_SHORT).show()
            return false
        }
        return start(ctx, i, pkg)
    }

    fun openMyIce(ctx: Context) {
        ctx.startActivity(
            Intent(ctx, MainActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
        )
    }

    fun dialer(ctx: Context) = start(ctx, Intent(Intent.ACTION_DIAL), null)

    fun voice(ctx: Context) {
        if (!start(ctx, Intent(Intent.ACTION_VOICE_COMMAND))) {
            start(ctx, Intent("android.speech.action.WEB_SEARCH"))
        }
    }

    /** Inicia a rota no app de navegação; ele roda em segundo plano e o MyICE lê as curvas. */
    fun navUri(app: NavApp, query: String): Uri {
        val q = Uri.encode(query.trim())
        return when (app) {
            NavApp.WAZE -> Uri.parse("https://waze.com/ul?q=$q&navigate=yes")
            NavApp.GMAPS -> Uri.parse("google.navigation:q=$q")
        }
    }

    fun navigate(ctx: Context, app: NavApp, query: String) {
        val uri = navUri(app, query)
        val i = Intent(Intent.ACTION_VIEW, uri).setPackage(app.pkg)
        if (!start(ctx, i, app.pkg)) start(ctx, Intent(Intent.ACTION_VIEW, uri).setPackage(null))
    }

    /** Telas de permissão do sistema: não mostram o dock flutuante por cima. */
    fun systemSettings(ctx: Context, action: String, withPackage: Boolean = false) {
        DockOverlay.suppressNext = true
        val i = Intent(action)
        if (withPackage) i.data = Uri.parse("package:${ctx.packageName}")
        if (!start(ctx, i)) DockOverlay.suppressNext = false
    }

    fun appDetails(ctx: Context) = systemSettings(ctx, Settings.ACTION_APPLICATION_DETAILS_SETTINGS, true)
}
