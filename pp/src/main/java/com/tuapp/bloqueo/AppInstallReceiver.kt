package com.tuapp.bloqueo

import android.app.admin.DevicePolicyManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri

class AppInstallReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_PACKAGE_ADDED) return

        // Solo actúa si ya pulsaste el botón de bloqueo permanente
        val prefs = context.getSharedPreferences("bloqueo_prefs", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("bloqueo_activo", false)) return

        val pkg = intent.data?.schemeSpecificPart ?: return
        if (pkg == MainActivity.CHROME_PKG || pkg == context.packageName || pkg == "android") return

        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        val admin = ComponentName(context, MyDeviceAdminReceiver::class.java)
        if (!dpm.isDeviceOwnerApp(context.packageName)) return

        val esRedSocial = MainActivity.REDES_SOCIALES.contains(pkg)
        val esNavegador = esUnNavegador(context.packageManager, pkg)

        if (esRedSocial || esNavegador) {
            try {
                dpm.setApplicationHidden(admin, pkg, true)
            } catch (_: Exception) { }
        }
    }

    private fun esUnNavegador(pm: PackageManager, pkg: String): Boolean {
        val intentWeb = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            setPackage(pkg)
        }
        return pm.queryIntentActivities(intentWeb, PackageManager.MATCH_ALL).isNotEmpty()
    }
}
