package com.lenge.smartai

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.view.Gravity
import android.graphics.Color
import java.util.Locale

class MainActivity : Activity(), TextToSpeech.OnInitListener {

    private lateinit var status: TextView
    private lateinit var result: TextView
    private var tts: TextToSpeech? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)

        val layout = LinearLayout(this)
        layout.orientation = LinearLayout.VERTICAL
        layout.gravity = Gravity.CENTER
        layout.setPadding(28, 35, 28, 35)
        layout.setBackgroundColor(Color.rgb(5, 15, 38))

        val title = TextView(this)
        title.text = "LENGE SMART AI"
        title.textSize = 29f
        title.setTextColor(Color.WHITE)
        title.gravity = Gravity.CENTER

        status = TextView(this)
        status.text = "Ton assistant personnel est prêt."
        status.textSize = 17f
        status.setTextColor(Color.WHITE)
        status.gravity = Gravity.CENTER
        status.setPadding(10, 30, 10, 25)

        result = TextView(this)
        result.text = "Appuie sur le microphone et donne une commande."
        result.textSize = 16f
        result.setTextColor(Color.CYAN)
        result.gravity = Gravity.CENTER
        result.setPadding(10, 15, 10, 25)

        val mic = Button(this)
        mic.text = "🎤 PARLER À LENGE"
        mic.textSize = 18f
        mic.setOnClickListener { listen() }

        val accessibility = Button(this)
        accessibility.text = "ACTIVER LE CONTRÔLE DU TÉLÉPHONE"
        accessibility.setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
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
            tts?.language = Locale.FRENCH
        }
    }

    private fun listen() {
        try {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fr-FR")
            intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "Je t'écoute...")
            intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            startActivityForResult(intent, 100)
        } catch (e: Exception) {
            status.text = "Reconnaissance vocale indisponible."
        }
    }

    @Deprecated("Legacy speech result callback")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 100 && resultCode == RESULT_OK) {
            val words = data?.getStringArrayListExtra(
                RecognizerIntent.EXTRA_RESULTS
            )
            val command = words?.firstOrNull()?.lowercase(Locale.ROOT) ?: return
            result.text = "Commande : $command"
            executeCommand(command)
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
                val time = java.text.SimpleDateFormat("HH:mm", Locale.FRANCE)
                    .format(java.util.Date())
                speak("Il est $time.")
            }

            command.contains("batterie") -> {
                val battery = registerReceiver(null,
                    android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                val level = battery?.getIntExtra("level", -1) ?: -1
                speak("La batterie est à $level pour cent.")
            }

            command.contains("ouvre ") || command.contains("lance ") -> {
                val appName = command.substringAfter("ouvre ")
                    .takeIf { command.contains("ouvre ") }
                    ?: command.substringAfter("lance ")
                openApp(appName.trim())
            }

            command.contains("recherche ") || command.contains("cherche ") -> {
                val query = command.substringAfter("recherche ")
                    .takeIf { command.contains("recherche ") }
                    ?: command.substringAfter("cherche ")
                val url = "https://www.google.com/search?q=" +
                    java.net.URLEncoder.encode(query, "UTF-8")
                startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)))
                speak("Je lance la recherche.")
            }

            command.contains("aide") ->
                speak("Tu peux dire : ouvre WhatsApp, recherche une information, retour, accueil, notifications ou clique suivi du texte affiché.")

            else ->
                speak("Je n'ai pas encore cette commande. Essaie ouvre une application ou recherche une information.")
        }
    }

    private fun openApp(name: String) {
        try {
            val intent = packageManager.getInstalledApplications(0)
                .firstOrNull {
                    packageManager.getApplicationLabel(it).toString()
                        .contains(name, ignoreCase = true)
                }?.let { packageManager.getLaunchIntentForPackage(it.packageName) }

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
