package com.lenge.smartai

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.BatteryManager
import android.content.Context
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.RecognitionListener
import android.speech.tts.TextToSpeech
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity(), TextToSpeech.OnInitListener {

    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private lateinit var statusText: TextView
    private var french = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        tts = TextToSpeech(this, this)
        createInterface()

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            status("La reconnaissance vocale n'est pas disponible sur ce téléphone.")
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale.FRENCH
        }
    }

    private fun createInterface() {
        val layout = LinearLayout(this)
        layout.orientation = LinearLayout.VERTICAL
        layout.gravity = Gravity.CENTER
        layout.setPadding(28, 35, 28, 35)

        val title = TextView(this)
        title.text = "LENGE SMART AI"
        title.textSize = 29f
        title.gravity = Gravity.CENTER
        title.setPadding(0, 0, 0, 25)
        layout.addView(title)

        val subtitle = TextView(this)
        subtitle.text = "Votre assistant vocal intelligent"
        subtitle.textSize = 16f
        subtitle.gravity = Gravity.CENTER
        layout.addView(subtitle)

        statusText = TextView(this)
        statusText.text = "Bonjour ! Je suis prêt."
        statusText.textSize = 17f
        statusText.gravity = Gravity.CENTER
        statusText.setPadding(0, 35, 0, 35)
        layout.addView(statusText)

        val mic = Button(this)
        mic.text = "🎤 PARLER À LENGE"
        mic.textSize = 19f
        mic.setOnClickListener { startVoice() }
        layout.addView(mic)

        val accessibility = Button(this)
        accessibility.text = "ACTIVER LE CONTRÔLE DU TÉLÉPHONE"
        accessibility.setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        layout.addView(accessibility)

        val help = Button(this)
        help.text = "COMMANDES DISPONIBLES"
        help.setOnClickListener {
            speak("Dis bonjour, quelle heure est-il, niveau de batterie, ouvre WhatsApp, recherche Internet, accueil, retour, notifications ou clique sur un texte.")
        }
        layout.addView(help)

        setContentView(layout)
    }

    private fun status(message: String) {
        statusText.text = message
    }

    private fun speak(message: String) {
        status(message)
        tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "lenge_response")
    }

    private fun startVoice() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 101)
            return
        }

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            speak("Aucun service de reconnaissance vocale n'est disponible.")
            return
        }

        try {
            speechRecognizer?.destroy()
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)

            speechRecognizer?.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    status("Je t'écoute...")
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    status("Analyse de ta demande...")
                }

                override fun onError(error: Int) {
                    status("Je n'ai pas compris. Appuie sur le microphone pour recommencer.")
                }

                override fun onResults(results: Bundle?) {
                    val words = results?.getStringArrayList(
                        SpeechRecognizer.RESULTS_RECOGNITION
                    )
                    val command = words?.firstOrNull()
                    if (command != null) executeCommand(command)
                    else speak("Je n'ai pas compris.")
                }

                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE,
                if (french) "fr-FR" else "en-US")
            intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            speechRecognizer?.startListening(intent)

        } catch (e: Exception) {
            speak("Impossible de démarrer le microphone.")
        }
    }

    private fun executeCommand(raw: String) {
        val command = raw.lowercase(Locale.ROOT).trim()
        status("Commande : $raw")

        when {
            command.contains("bonjour") || command.contains("salut") ->
                speak("Bonjour ! Je suis LENGE SMART AI. Comment puis-je t'aider ?")

            command.contains("ton nom") || command.contains("qui es-tu") ->
                speak("Je suis LENGE SMART AI, ton assistant personnel.")

            command.contains("heure") ->
                speak("Il est " + SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()))

            command.contains("batterie") ->
                battery()

            command.contains("retour") || command == "back" ->
                accessibilityAction("back")

            command.contains("accueil") || command.contains("écran principal") ->
                accessibilityAction("home")

            command.contains("notification") ->
                accessibilityAction("notifications")

            command.contains("paramètres rapides") ->
                accessibilityAction("quick")

            command.startsWith("clique sur ") ||
            command.startsWith("click on ") -> {
                val target = command
                    .removePrefix("clique sur ")
                    .removePrefix("click on ")
                    .trim()
                val service = PhoneControlService.instance
                if (service == null) {
                    speak("Active d'abord le service Accessibilité de LENGE SMART AI.")
                } else {
                    val success = service.clickText(target)
                    speak(if (success) "J'ai cliqué sur $target."
                          else "Je ne trouve pas $target à l'écran.")
                }
            }

            command.startsWith("ouvre ") ||
            command.startsWith("ouvre l'application ") ||
            command.startsWith("lance ") ||
            command.startsWith("open ") -> {
                val appName = command
                    .removePrefix("ouvre l'application ")
                    .removePrefix("ouvre ")
                    .removePrefix("lance ")
                    .removePrefix("open ")
                    .trim()
                openApplication(appName)
            }

            command.startsWith("recherche ") ||
            command.startsWith("cherche ") ||
            command.startsWith("search ") -> {
                val query = command
                    .removePrefix("recherche ")
                    .removePrefix("cherche ")
                    .removePrefix("search ")
                    .trim()
                searchWeb(query)
            }

            command.contains("aide") || command.contains("commandes") ->
                speak("Tu peux me demander d'ouvrir une application, de chercher sur Internet, de donner l'heure ou la batterie, de revenir en arrière, d'aller à l'accueil ou d'afficher les notifications.")

            else ->
                speak("Je ne connais pas encore cette commande. Dis aide pour voir les commandes disponibles.")
        }
    }

    private fun battery() {
        val manager = getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val level = manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        speak("Le niveau de batterie est de $level pour cent.")
    }

    private fun accessibilityAction(action: String) {
        val service = PhoneControlService.instance
        if (service == null) {
            speak("Pour utiliser cette fonction, active le service Accessibilité de LENGE SMART AI dans les paramètres.")
            return
        }

        when (action) {
            "back" -> {
                service.goBack()
                speak("Retour.")
            }
            "home" -> {
                service.goHome()
                speak("Accueil.")
            }
            "notifications" -> {
                service.showNotifications()
                speak("Voici les notifications.")
            }
            "quick" -> {
                service.showQuickSettings()
                speak("Paramètres rapides.")
            }
        }
    }

    private fun openApplication(name: String) {
        try {
            val apps = packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
            val match = apps.firstOrNull {
                packageManager.getApplicationLabel(it).toString()
                    .lowercase(Locale.ROOT).contains(name)
            }

            if (match == null) {
                speak("Je ne trouve pas l'application $name.")
                return
            }

            val launch = packageManager.getLaunchIntentForPackage(match.packageName)
            if (launch == null) {
                speak("Je ne peux pas ouvrir cette application.")
                return
            }

            speak("J'ouvre ${packageManager.getApplicationLabel(match)}.")
            startActivity(launch)

        } catch (e: Exception) {
            speak("Je n'ai pas réussi à ouvrir cette application.")
        }
    }

    private fun searchWeb(query: String) {
        if (query.isBlank()) {
            speak("Que veux-tu rechercher ?")
            return
        }

        try {
            val url = "https://www.google.com/search?q=" + Uri.encode(query)
            speak("Je lance la recherche.")
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: Exception) {
            speak("Impossible d'ouvrir la recherche Internet.")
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
                startVoice()
            } else {
                speak("Le microphone doit être autorisé pour utiliser ma voix.")
            }
        }
    }

    override fun onDestroy() {
        speechRecognizer?.destroy()
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
