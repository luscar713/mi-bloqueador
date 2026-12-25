package com.tuapp.bloqueo

import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.UserManager
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Toast

class MainActivity : Activity() {

    private val chromePkg = "com.android.chrome"

    private val redesSociales = listOf(
        "com.instagram.android",
        "com.zhiliaoapp.musically", // TikTok
        "com.twitter.android",      // X
        "com.facebook.katana"
    )

    private val urlsBloqueadasChrome = """
        ["instagram.com", "tiktok.com", "x.com", "twitter.com", "facebook.com"]
    """.trimIndent()

    private lateinit var dpm: DevicePolicyManager
    private lateinit var admin: ComponentName
    private lateinit var btnChrome: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        dpm = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        admin = ComponentName(this, MyDeviceAdminReceiver::class.java)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(48, 48, 48, 48)
        }

        val btnBloquear = Button(this).apply {
            text = "BLOQUEAR REDES Y OTROS NAVEGADORES"
            setOnClickListener { aplicarBloqueoPermanente() }
        }

        btnChrome = Button(this).apply {
            setOnClickListener { alternarChrome() }
        }

        layout.addView(btnBloquear)
        layout.addView(btnChrome)
        setContentView(layout)

        actualizarTextoBotonChrome()
    }

    private fun aplicarBloqueoPermanente() {
        if (!dpm.isDeviceOwnerApp(packageName)) {
            Toast.makeText(this, "Falta activar Device Owner por ADB", Toast.LENGTH_LONG).show()
            return
        }

        // 1. Ocultar redes sociales
        redesSociales.forEach { ocultarPaquete(it) }

        // 2. Detectar y ocultar TODOS los navegadores excepto Chrome
        val intentWeb = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com"))
        val navegadores = packageManager.queryIntentActivities(intentWeb, PackageManager.MATCH_ALL)
        navegadores.map { it.activityInfo.packageName }
            .distinct()
            .filter { it != chromePkg }
            .forEach { ocultarPaquete(it) }

        // Por si el navegador de Xiaomi no respondió al intent
        ocultarPaquete("com.mi.globalbrowser")
        ocultarPaquete("com.android.browser")

        // 3. Aplicar lista negra de URLs a Chrome y dejarlo oculto inicialmente
        aplicarRestriccionesChrome()
        dpm.setApplicationHidden(admin, chromePkg, true)

        // 4. Proteger esta app y bloquear Modo Seguro
        dpm.setUninstallBlocked(admin, packageName, true)
        dpm.addUserRestriction(admin, UserManager.DISALLOW_SAFE_BOOT)

        actualizarTextoBotonChrome()
        Toast.makeText(this, "Bloqueo permanente activado.", Toast.LENGTH_LONG).show()
    }

    private fun alternarChrome() {
        if (!dpm.isDeviceOwnerApp(packageName)) {
            Toast.makeText(this, "Falta activar Device Owner por ADB", Toast.LENGTH_LONG).show()
            return
        }

        val estaOculto = dpm.isApplicationHidden(admin, chromePkg)
        if (estaOculto) {
            // Reaplicamos el bloqueo de URLs antes de mostrarlo
            aplicarRestriccionesChrome()
            dpm.setApplicationHidden(admin, chromePkg, false)
            Toast.makeText(this, "Chrome habilitado (URLs bloqueadas)", Toast.LENGTH_SHORT).show()
        } else {
            dpm.setApplicationHidden(admin, chromePkg, true)
            Toast.makeText(this, "Chrome inhabilitado", Toast.LENGTH_SHORT).show()
        }
        actualizarTextoBotonChrome()
    }

    private fun aplicarRestriccionesChrome() {
        val restricciones = Bundle().apply {
            putString("URLBlocklist", urlsBloqueadasChrome)
        }
        dpm.setApplicationRestrictions(admin, chromePkg, restricciones)
    }

    private fun ocultarPaquete(pkg: String) {
        try {
            dpm.setApplicationHidden(admin, pkg, true)
        } catch (_: Exception) { }
    }

    private fun actualizarTextoBotonChrome() {
        if (!dpm.isDeviceOwnerApp(packageName)) {
            btnChrome.text = "CHROME (Activa Device Owner primero)"
            return
        }
        val estaOculto = try {
            dpm.isApplicationHidden(admin, chromePkg)
        } catch (_: Exception) {
            false
        }
        btnChrome.text = if (estaOculto) "HABILITAR CHROME" else "INHABILITAR CHROME"
    }
}
