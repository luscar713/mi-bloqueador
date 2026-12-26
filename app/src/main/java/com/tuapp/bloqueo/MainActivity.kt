package com.tuapp.bloqueo

import android.app.Activity
import android.app.AlarmManager
import android.app.PendingIntent
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.UserManager
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Toast

class MainActivity : Activity() {

    companion object {
        const val CHROME_PKG = "com.android.chrome"
        const val DURACION_USO_MS = 60_000L       // 1 minuto de uso
        const val DURACION_COOLDOWN_MS = 60_000L  // 1 minuto de bloqueo

        val REDES_SOCIALES = listOf(
            // Redes sociales
            "com.instagram.android",
            "com.zhiliaoapp.musically",           // TikTok
            "com.twitter.android",                // X
            "com.facebook.katana",
            "com.reddit.frontpage",               // Reddit
            "com.google.android.youtube",         // YouTube

            // Apps de Xiaomi y sistema pedidas
            "com.google.android.googlequicksearchbox", // App de Google (buscador y Discover)
            "com.xiaomi.midrop",                  // ShareMe
            "com.google.android.apps.googleassistant", // Asistente Google
            "com.miui.voiceassist",               // Asistente Mi
            "com.xiaomi.mipicks",                 // Mi Picks / GetApps
            "com.miui.videoplayer",               // Mi Video
            "com.miui.player",                    // Música
            "com.mi.globalbrowser",               // Navegador Mi
            "com.android.browser",                // Navegador AOSP/Mi
            "com.miui.notes",                     // Notas
            "com.miui.fm",                        // Radio FM
            "com.miui.miservice",                 // Servicios y comentarios
            "com.android.thememanager",           // Temas
            "com.miui.gallery",                   // Galería
            "com.google.android.apps.walletnfcrel", // Google Wallet
            "com.mipay.wallet",                   // Mi Wallet
            "com.mipay.wallet.in"
        )
    }

    private val urlsBloqueadasChrome = """
        ["instagram.com", "tiktok.com", "x.com", "twitter.com", "facebook.com"]
    """.trimIndent()

    private lateinit var dpm: DevicePolicyManager
    private lateinit var admin: ComponentName
    private lateinit var btnChrome: Button

    private val handler = Handler(Looper.getMainLooper())
    private val refresco = object : Runnable {
        override fun run() {
            actualizarTextoBotonChrome()
            handler.postDelayed(this, 1000L)
        }
    }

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
            text = "BLOQUEAR APPS Y ACTIVAR LA PROTECCIÓN"
            setOnClickListener { aplicarBloqueoPermanente() }
        }

        btnChrome = Button(this).apply {
            setOnClickListener { activarChromeConTemporizador() }
        }

        layout.addView(btnBloquear)
        layout.addView(btnChrome)
        setContentView(layout)
    }

    override fun onResume() {
        super.onResume()
        handler.post(refresco)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(refresco)
    }

    private fun aplicarBloqueoPermanente() {
        if (!dpm.isDeviceOwnerApp(packageName)) {
            Toast.makeText(this, "Falta activar Device Owner por ADB", Toast.LENGTH_LONG).show()
            return
        }

        // 1. Ocultar todas las apps de la lista
        REDES_SOCIALES.forEach { ocultarPaquete(it) }

        // 2. Detectar y ocultar cualquier otro navegador instalado excepto Chrome
        val intentWeb = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        val navegadores = packageManager.queryIntentActivities(intentWeb, PackageManager.MATCH_ALL)
        navegadores.map { it.activityInfo.packageName }
            .distinct()
            .filter { it != CHROME_PKG && it != packageName && it != "android" }
            .forEach { ocultarPaquete(it) }

        // 3. Aplicar lista negra de URLs a Chrome y dejarlo oculto inicialmente
        aplicarRestriccionesChrome()
        dpm.setApplicationHidden(admin, CHROME_PKG, true)

        // 4. Proteger app, bloquear Modo Seguro, bloquear cambio de hora y activar vigilante
        // Permitir instalar actualizaciones futuras de nuestra propia app
        dpm.clearUserRestriction(admin, UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            dpm.clearUserRestriction(admin, UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES_GLOBALLY)
        }
        dpm.setUninstallBlocked(admin, packageName, true)
        dpm.addUserRestriction(admin, UserManager.DISALLOW_SAFE_BOOT)
        dpm.addUserRestriction(admin, UserManager.DISALLOW_CONFIG_DATE_TIME)
        getSharedPreferences("bloqueo_prefs", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("bloqueo_activo", true)
            .apply()

        actualizarTextoBotonChrome()
        Toast.makeText(this, "Bloqueo permanente activado.", Toast.LENGTH_LONG).show()
    }

    private fun activarChromeConTemporizador() {
        if (!dpm.isDeviceOwnerApp(packageName)) {
            Toast.makeText(this, "Falta activar Device Owner por ADB", Toast.LENGTH_LONG).show()
            return
        }

        val prefs = getSharedPreferences("bloqueo_prefs", Context.MODE_PRIVATE)
        val ahora = System.currentTimeMillis()
        val usoHasta = prefs.getLong("chrome_uso_hasta", 0L)
        val cooldownHasta = prefs.getLong("chrome_cooldown_hasta", 0L)

        // Si ya está en uso, avisar del tiempo restante
        if (ahora < usoHasta) {
            val segs = (usoHasta - ahora) / 1000 + 1
            Toast.makeText(this, "Chrome ya está activo (${segs}s restantes)", Toast.LENGTH_SHORT).show()
            return
        }

        // Si está en cooldown, impedir abrirlo
        if (ahora < cooldownHasta) {
            val segs = (cooldownHasta - ahora) / 1000 + 1
            Toast.makeText(this, "Espera ${segs}s para volver a usar Chrome", Toast.LENGTH_SHORT).show()
            return
        }

        // Habilitar Chrome durante 1 minuto
        aplicarRestriccionesChrome()
        dpm.setApplicationHidden(admin, CHROME_PKG, false)

        val finUso = ahora + DURACION_USO_MS
        prefs.edit()
            .putLong("chrome_uso_hasta", finUso)
            .putLong("chrome_cooldown_hasta", 0L)
            .apply()

        programarCierreChrome(finUso)
        actualizarTextoBotonChrome()
        Toast.makeText(this, "Chrome habilitado durante 1 minuto", Toast.LENGTH_SHORT).show()
    }

    private fun programarCierreChrome(momentoMs: Long) {
        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(this, ChromeTimerReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            this,
            1001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, momentoMs, pendingIntent)
    }

    private fun aplicarRestriccionesChrome() {
        val restricciones = Bundle().apply {
            putString("URLBlocklist", urlsBloqueadasChrome)
        }
        dpm.setApplicationRestrictions(admin, CHROME_PKG, restricciones)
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

        val prefs = getSharedPreferences("bloqueo_prefs", Context.MODE_PRIVATE)
        val ahora = System.currentTimeMillis()
        val usoHasta = prefs.getLong("chrome_uso_hasta", 0L)
        val cooldownHasta = prefs.getLong("chrome_cooldown_hasta", 0L)

        when {
            ahora < usoHasta -> {
                val segs = (usoHasta - ahora) / 1000 + 1
                btnChrome.text = "CHROME ACTIVO (${segs}s restantes)"
            }
            ahora < cooldownHasta -> {
                val segs = (cooldownHasta - ahora) / 1000 + 1
                btnChrome.text = "CHROME BLOQUEADO (espera ${segs}s)"
            }
            else -> {
                btnChrome.text = "HABILITAR CHROME (1 MIN)"
            }
        }
    }
}
