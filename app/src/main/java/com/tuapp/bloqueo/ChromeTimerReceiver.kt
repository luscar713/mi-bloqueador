package com.tuapp.bloqueo

import android.app.admin.DevicePolicyManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent

class ChromeTimerReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        val admin = ComponentName(context, MyDeviceAdminReceiver::class.java)
        if (!dpm.isDeviceOwnerApp(context.packageName)) return

        // Ocultar Chrome inmediatamente al acabar el minuto de uso
        try {
            dpm.setApplicationHidden(admin, MainActivity.CHROME_PKG, true)
        } catch (_: Exception) { }

        // Activar el cooldown de 1 minuto (60.000 ms)
        val finCooldown = System.currentTimeMillis() + MainActivity.DURACION_COOLDOWN_MS
        context.getSharedPreferences("bloqueo_prefs", Context.MODE_PRIVATE)
            .edit()
            .putLong("chrome_uso_hasta", 0L)
            .putLong("chrome_cooldown_hasta", finCooldown)
            .apply()
    }
}
