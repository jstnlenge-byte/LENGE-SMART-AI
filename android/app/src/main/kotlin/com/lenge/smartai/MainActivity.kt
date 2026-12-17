package com.lenge.smartai

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.view.Gravity
import android.graphics.Color
import java.util.Locale
import java.net.URLEncoder

class MainActivity : Activity(), TextToSpeech.OnInitListener {

    private lateinit var status: TextView
    private lateinit var result: TextView
    private var tts: TextToSpeech? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 35, 28, 35)
            setBackgroundColor(Color.rgb(5, 15, 38))
        }

        val title = TextView(this).apply {
            text = "LENGE SMART AI"
            textSize = 29f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }

        status = TextView(this).apply {
            text = "Ton assistant personnel est prêt."
            textSize = 17f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(10, 30, 10, 25)
        }

        result = TextView(this).apply {
            text = "Appuie sur le microphone et donne une commande."
            textSize = 16f
            setTextColor(Color.CYAN)
            gravity = Gravity.CENTER
            setPadding(10, 15, 10, 25)
        }

        val mic = Button(this).apply {
            text = "🎤 PARLER À LENGE"
            textSize = 18f
            setOnClickListener { requestMicAndListen() }
        }

        val accessibility = Button(this).apply {
            text = "ACTIVER LE CONTRÔLE DU TÉLÉPHONE"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }

        layout.addView(title)
        layout.addView(status)
        layout.addView(result)
        layout.addView(mic)
        layout.addView(accessibility)
        setContentView(layout)
    }

    override fun onInit(code: Int) {
        if (code == TextToSpeech.SUCCESS) {
            val language = tts?.setLanguage(Locale.FRENCH)
            if (language == TextToSpeech.LANG_MISSING_DATA ||
                language == TextToSpeech.LANG_NOT_SUPPORTED) {
                status.text = "Voix française non disponible."
            }
        }
    }

    private fun requestMicAndListen() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                arrayOf(Manifest.permission.RECORD_AUDIO), 101
            )
        } else {
            listen()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 101) {
            if (grantResults.isNotEmpty() &&
                grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                listen()
            } else {
                speak("Autorise le microphone pour me parler.")
            }
        }
    }

    private fun listen() {
        try {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            intent.putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fr-FR")
            intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "Je t'écoute...")
            intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            startActivityForResult(intent, 100)
            status.text = "Je t'écoute..."
        } catch (e: Exception) {
            speak("Reconnaissance vocale indisponible.")
        }
    }

    @Deprecated("Legacy speech result callback")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 100 && resultCode == RESULT_OK) {
            val words = data?.getStringArrayListExtra(
                RecognizerIntent.EXTRA_RESULTS
            )
            val command = words?.firstOrNull()?.lowercase(Locale.ROOT)
            if (command != null) {
                result.text = "Commande : $command"
                executeCommand(command)
            } else {
                speak("Je n'ai pas compris. Réessaie.")
            }
        }
    }

    private fun speak(message: String) {
        status.text = message
        tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "lenge_reply")
    }

    private fun executeCommand(command: String) {
        val service = PhoneControlService.instance
        if (service != null && service.control(command)) {
            speak("Commande exécutée.")
            return
        }

        when {
            command.contains("bonjour") || command.contains("salut") ->
                speak("Bonjour. Je suis LENGE SMART AI. Que puis-je faire ?")

            command.contains("ton nom") || command.contains("qui es-tu") ->
                speak("Je suis LENGE SMART AI, ton assistant personnel.")

            command.contains("heure") -> {
                val time = java.text.SimpleDateFormat(
                    "HH:mm", Locale.FRANCE
                ).format(java.util.Date())
                speak("Il est $time.")
            }

            command.contains("batterie") -> {
                val battery = registerReceiver(
                    null,
                    android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED)
                )
                val level = battery?.getIntExtra("level", -1) ?: -1
                speak("La batterie est à $level pour cent.")
            }

            command.startsWith("ouvre ") || command.startsWith("lance ") -> {
                val name = command.substringAfter(" ").trim()
                openApp(name)
            }

            command.startsWith("recherche ") ||
            command.startsWith("cherche ") -> {
                val query = command.substringAfter(" ").trim()
                val url = "https://www.google.com/search?q=" +
                    URLEncoder.encode(query, "UTF-8")
                startActivity(
                    Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))
                )
                speak("Je lance la recherche.")
            }

            command.contains("aide") ->
                speak("Tu peux dire ouvre WhatsApp, recherche une information, retour, accueil, notifications ou clique suivi du texte affiché.")

            else ->
                speak("Je n'ai pas encore cette commande. Essaie une autre commande.")
        }
    }

    private fun openApp(name: String) {
        try {
            val app = packageManager.getInstalledApplications(0)
                .firstOrNull {
                    packageManager.getApplicationLabel(it).toString()
                        .contains(name, ignoreCase = true)
                }

            val intent = app?.let {
                packageManager.getLaunchIntentForPackage(it.packageName)
            }

            if (intent != null) {
                startActivity(intent)
                speak("J'ouvre $name.")
            } else {
                speak("Je ne trouve pas cette application.")
            }
        } catch (e: Exception) {
            speak("Je n'arrive pas à ouvrir cette application.")
        }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
