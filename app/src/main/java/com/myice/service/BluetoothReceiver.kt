package com.myice.service

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.IntentCompat
import com.myice.MainActivity
import com.myice.MyIceApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Abre o MyICE quando o celular conecta no Bluetooth do carro escolhido em Ajustes. */
class BluetoothReceiver : BroadcastReceiver() {
    @SuppressLint("MissingPermission")
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != BluetoothDevice.ACTION_ACL_CONNECTED) return
        val dev = IntentCompat.getParcelableExtra(intent, BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
            ?: return
        val address = try { dev.address } catch (_: SecurityException) { return }
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val s = (context.applicationContext as MyIceApp).settings.flow.first()
                if (s.autoStart && s.carBtAddress.isNotBlank() && s.carBtAddress == address) {
                    context.startActivity(
                        Intent(context, MainActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                    )
                }
            } catch (_: Exception) {
            } finally {
                pending.finish()
            }
        }
    }
}
