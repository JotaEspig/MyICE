package com.myice.data

import android.app.Notification
import android.content.Context
import android.service.notification.StatusBarNotification
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.flow.MutableStateFlow

/** Próxima instrução de navegação, lida da notificação do Waze ou do Google Maps. */
data class NavInfo(
    val pkg: String,
    val key: String,
    val distance: String?,
    val instruction: String,
    val detail: String?,
    val icon: ImageBitmap?,
)

object NavState {
    val info = MutableStateFlow<NavInfo?>(null)

    private val distRe = Regex("""\d+(?:[.,]\d+)?\s?(?:km|m|mi|ft|yd)(?!\p{L})""", RegexOption.IGNORE_CASE)

    fun parse(ctx: Context, sbn: StatusBarNotification): NavInfo? {
        if (sbn.packageName !in AppsRepo.NAV_PKGS) return null
        val n = sbn.notification
        if ((n.flags and Notification.FLAG_ONGOING_EVENT) == 0) return null
        val ex = n.extras
        val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = (ex.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: ex.getCharSequence(Notification.EXTRA_TEXT))
            ?.toString()?.trim().orEmpty()
        val sub = ex.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim()?.takeIf { it.isNotBlank() }

        val m = distRe.find(title) ?: distRe.find(text)
        val isNav = n.category == "navigation" || m != null
        if (!isNav || (title.isBlank() && text.isBlank())) return null

        val distance = m?.value
        val instruction = listOf(title, text)
            .map { if (distance != null) it.replace(distance, "") else it }
            .map { it.trim(' ', '·', '-', '–', ',', '\n') }
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(" · ")
            .ifBlank { "Navegando" }

        val icon = try {
            n.getLargeIcon()?.loadDrawable(ctx)?.toBitmap(160, 160)?.asImageBitmap()
        } catch (_: Exception) {
            null
        }
        return NavInfo(sbn.packageName, sbn.key, distance, instruction, sub, icon)
    }
}
