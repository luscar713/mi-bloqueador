package com.tuapp.bloqueo

import android.app.admin.DevicePolicyManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.UserManager
import android.widget.Toast

class DesactivarReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != "com.tuapp.bloqueo.DESACTIVAR") return

        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        val admin = ComponentName(context, MyDeviceAdminReceiver::class.java)
        if (!dpm.isDeviceOwnerApp(context.packageName)) return

        // 1. Volver a mostrar todas las apps que estuvieran ocultas
        val apps = context.packageManager.getInstalledApplications(PackageManager.MATCH_UNINSTALLED_PACKAGES)
        for (app in apps) {
            try {
                if (dpm.isApplicationHidden(admin, app.packageName)) {
                    dpm.setApplicationHidden(admin, app.packageName, false)
                }
            } catch (_: Exception) { }
        }

        // 2. Quitar la lista negra de Chrome
        try {
            dpm.setApplicationRestrictions(admin, MainActivity.CHROME_PKG, Bundle())
        } catch (_: Exception) { }

        // 3. Quitar restricciones del sistema y desbloquear la desinstalación
        dpm.clearUserRestriction(admin, UserManager.DISALLOW_SAFE_BOOT)
        dpm.clearUserRestriction(admin, UserManager.DISALLOW_CONFIG_DATE_TIME)
        dpm.setUninstallBlocked(admin, context.packageName, false)

        // 4. Apagar el vigilante y reiniciar temporizadores
        context.getSharedPreferences("bloqueo_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()

        // 5. Quitar Device Owner para poder desinstalar la app normalmente
        @Suppress("DEPRECATION")
        dpm.clearDeviceOwnerApp(context.packageName)

        Toast.makeText(context, "Bloqueo desactivado. Ya puedes desinstalar la app.", Toast.LENGTH_LONG).show()
    }
}
