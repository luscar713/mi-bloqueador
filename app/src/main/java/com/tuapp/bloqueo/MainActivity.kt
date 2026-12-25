package com.tuapp.bloqueo

import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.os.UserManager
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Toast

class MainActivity : Activity() {

    private val redesSociales = listOf(
        "com.instagram.android",
        "com.zhiliaoapp.musically", // TikTok
        "com.twitter.android",      // X
        "com.facebook.katana"
    )

    // Pon aquí tu host de NextDNS (ej: "abc123.dns.nextdns.io") o déjalo vacío ""
    private val dnsPrivado = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(48, 48, 48, 48)
        }

        val btnBloquear = Button(this).apply {
            text = "BLOQUEAR REDES PARA SIEMPRE"
            setOnClickListener { aplicarBloqueo() }
        }

        layout.addView(btnBloquear)
        setContentView(layout)
    }

    private fun aplicarBloqueo() {
        val dpm = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        val admin = ComponentName(this, MyDeviceAdminReceiver::class.java)

        if (!dpm.isDeviceOwnerApp(packageName)) {
            Toast.makeText(this, "Falta activar Device Owner por ADB", Toast.LENGTH_LONG).show()
            return
        }

        redesSociales.forEach { pkg ->
            try {
                dpm.setApplicationHidden(admin, pkg, true)
            } catch (_: Exception) { }
        }

        dpm.setUninstallBlocked(admin, packageName, true)
        dpm.addUserRestriction(admin, UserManager.DISALLOW_SAFE_BOOT)

        if (dnsPrivado.isNotBlank()) {
            dpm.setGlobalPrivateDnsModeSpecifiedHost(admin, dnsPrivado)
            dpm.addUserRestriction(admin, UserManager.DISALLOW_CONFIG_PRIVATE_DNS)
        }

        Toast.makeText(this, "Bloqueo activado.", Toast.LENGTH_LONG).show()
    }
}
