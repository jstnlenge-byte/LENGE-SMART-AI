package com.lenge.smartai

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {

    private var french = true
    private lateinit var statusText: TextView
    private val requestCode = 501

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        french = getPreferences(MODE_PRIVATE).getBoolean("french", true)
        createInterface()
    }

    private fun createInterface() {
        val scroll = ScrollView(this)
        val layout = LinearLayout(this)
        layout.orientation = LinearLayout.VERTICAL
        layout.gravity = Gravity.CENTER_HORIZONTAL
        layout.setPadding(22, 24, 22, 30)
        layout.setBackgroundColor(Color.rgb(5, 12, 35))

        val cover = ImageView(this)
        cover.setImageResource(R.drawable.lenge_cover)
        cover.scaleType = ImageView.ScaleType.CENTER_CROP
        layout.addView(
            cover,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(290)
            )
        )

        val title = TextView(this)
        title.text = "LENGE SMART AI"
        title.textSize = 27f
        title.setTextColor(Color.WHITE)
        title.gravity = Gravity.CENTER
        title.setPadding(0, 22, 0, 8)
        layout.addView(title)

        val subtitle = TextView(this)
        subtitle.text = if (french)
            "Ton assistant vocal personnel"
        else
            "Your personal voice assistant"
        subtitle.textSize = 16f
        subtitle.setTextColor(Color.LTGRAY)
        subtitle.gravity = Gravity.CENTER
        layout.addView(subtitle)

        statusText = TextView(this)
        statusText.text = if (french)
            "Assistant prêt. Active le microphone pour commencer."
        else
            "Assistant ready. Activate the microphone to begin."
        statusText.textSize = 15f
        statusText.setTextColor(Color.WHITE)
        statusText.gravity = Gravity.CENTER
        statusText.setPadding(8, 24, 8, 24)
        layout.addView(statusText)

        addButton(layout,
            if (french) "DEMARRER L'ECOUTE EN ARRIERE-PLAN"
            else "START BACKGROUND LISTENING") {
            requestMicrophoneAndStart()
        }

        addButton(layout,
            if (french) "ARRETER L'ECOUTE"
            else "STOP LISTENING") {
            stopService(Intent(this, VoiceAssistantService::class.java))
            statusText.text = if (french)
                "Ecoute arrêtée."
            else "Listening stopped."
        }

        addButton(layout,
            if (french) "LANGUE : FRANÇAIS"
            else "LANGUAGE: ENGLISH") {
            french = !french
            getPreferences(MODE_PRIVATE).edit()
                .putBoolean("french", french).apply()
            createInterface()
        }

        addButton(layout,
            if (french) "ACTIVER LE CONTROLE DU TELEPHONE"
            else "ENABLE PHONE CONTROL") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        addButton(layout,
            if (french) "COMMANDES DISPONIBLES"
            else "AVAILABLE COMMANDS") {
            statusText.text = if (french) {
                "Dis : ouvre WhatsApp, recherche Internet, quelle heure est-il, niveau de batterie, retour, accueil, notifications, paramètres rapides ou clique sur un texte."
            } else {
                "Say: open WhatsApp, search the Internet, what time is it, battery level, back, home, notifications, quick settings or click on text."
            }
        }

        scroll.addView(layout)
        setContentView(scroll)
    }

    private fun addButton(
        layout: LinearLayout,
        label: String,
        action: () -> Unit
    ) {
        val button = Button(this)
        button.text = label
        button.textSize = 14f
        button.setOnClickListener { action() }
        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        params.setMargins(0, 8, 0, 8)
        layout.addView(button, params)
    }

    private fun requestMicrophoneAndStart() {
        val permissions = mutableListOf<String>()

        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED) {
            permissions.add(Manifest.permission.RECORD_AUDIO)
        }

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        if (permissions.isNotEmpty()) {
            requestPermissions(permissions.toTypedArray(), requestCode)
        } else {
            startVoiceService()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        if (requestCode == this.requestCode) {
            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED) {
                startVoiceService()
            } else {
                statusText.text = "L'autorisation du microphone est nécessaire."
            }
        }
    }

    private fun startVoiceService() {
        val intent = Intent(this, VoiceAssistantService::class.java)
        intent.action = VoiceAssistantService.ACTION_START
        intent.putExtra("french", french)

        try {
            if (Build.VERSION.SDK_INT >= 26) {
                startForegroundService(intent)
            } else {
                startService(intent)
            }
            statusText.text = if (french)
                "Démarrage de l'écoute en arrière-plan..."
            else
                "Starting background listening..."
        } catch (e: Exception) {
            statusText.text = "Impossible de démarrer : ${e.message}"
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
