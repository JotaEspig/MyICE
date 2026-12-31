package com.myice.service

import android.content.ComponentName
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.myice.data.AppsRepo
import com.myice.data.MediaState
import com.myice.data.NavState

/**
 * Ponte com o sistema: dá acesso às sessões de mídia e lê as notificações de navegação
 * do Waze / Google Maps para mostrar a próxima curva dentro do MyICE.
 */
class IceNotificationListener : NotificationListenerService() {

    override fun onListenerConnected() {
        MediaState.listenerConnected.value = true
        MediaState.attach(this, ComponentName(this, IceNotificationListener::class.java))
        scanNav()
    }

    override fun onListenerDisconnected() {
        MediaState.listenerConnected.value = false
        MediaState.detach()
        NavState.info.value = null
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName in AppsRepo.NAV_PKGS) {
            NavState.parse(this, sbn)?.let { NavState.info.value = it }
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (NavState.info.value?.key == sbn.key) scanNav()
    }

    private fun scanNav() {
        val list = try { activeNotifications } catch (_: Exception) { null }
        NavState.info.value = list?.firstNotNullOfOrNull { NavState.parse(this, it) }
    }
}
