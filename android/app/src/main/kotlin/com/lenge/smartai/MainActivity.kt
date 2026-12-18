package com.lenge.smartai

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.BatteryManager
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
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
            status("La reconnaissance vocale n'est pas disponible.")
        }
    }

    override fun onInit(result: Int) {
        if (result == TextToSpeech.SUCCESS) {
            tts?.language = if (french) Locale.FRENCH else Locale.US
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
        title.setPadding(0, 0, 0, 20)
        layout.addView(title)

        val subtitle = TextView(this)
        subtitle.text = "Your personal voice assistant"
        subtitle.textSize = 16f
        subtitle.gravity = Gravity.CENTER
        layout.addView(subtitle)

        statusText = TextView(this)
        statusText.text = "Bonjour ! Je suis pret."
        statusText.textSize = 17f
        statusText.gravity = Gravity.CENTER
        statusText.setPadding(0, 30, 0, 30)
        layout.addView(statusText)

        val mic = Button(this)
        mic.text = "MICROPHONE - PARLER A LENGE"
        mic.textSize = 17f
        mic.setOnClickListener { startVoice() }
        layout.addView(mic)

        val language = Button(this)
        language.text = "LANGUE : FRANCAIS"
        language.setOnClickListener {
            french = !french
            language.text = if (french) "LANGUE : FRANCAIS" else "LANGUAGE : ENGLISH"
            tts?.language = if (french) Locale.FRENCH else Locale.US
            speak(if (french) "Langue francaise activee." else "English language activated.")
        }
        layout.addView(language)

        val accessibility = Button(this)
        accessibility.text = "ACTIVER LE CONTROLE DU TELEPHONE"
        accessibility.setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        layout.addView(accessibility)

        val help = Button(this)
        help.text = "COMMANDES DISPONIBLES"
        help.setOnClickListener { showHelp() }
        layout.addView(help)

        setContentView(layout)
    }

    private fun status(message: String) {
        statusText.text = message
    }

    private fun speak(message: String) {
        status(message)
        tts?.speak(
            message,
            TextToSpeech.QUEUE_FLUSH,
            null,
            "lenge_response"
        )
    }

    private fun startVoice() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 101)
            return
        }

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            speak("Aucun service de reconnaissance vocale disponible.")
            return
        }

        try {
            speechRecognizer?.destroy()
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)

            speechRecognizer?.setRecognitionListener(object : RecognitionListener {

                override fun onReadyForSpeech(params: Bundle?) {
                    status(if (french) "Je t'ecoute..." else "Listening...")
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    status(if (french) "Analyse de ta demande..." else "Processing...")
                }

                override fun onError(error: Int) {
                    status(if (french) "Erreur vocale. Reessaie." else "Voice error. Try again.")
                }

                override fun onResults(results: Bundle?) {
                    val words = results?.getStringArrayList(
                        SpeechRecognizer.RESULTS_RECOGNITION
                    )
                    val command = words?.firstOrNull()

                    if (command != null) {
                        executeCommand(command)
                    } else {
                        speak(if (french) "Je n'ai pas compris." else "I did not understand.")
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            intent.putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            intent.putExtra(
                RecognizerIntent.EXTRA_LANGUAGE,
                if (french) "fr-FR" else "en-US"
            )
            intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)

            speechRecognizer?.startListening(intent)

        } catch (e: Exception) {
            speak(if (french) "Impossible de demarrer le microphone." else "Cannot start microphone.")
        }
    }

    private fun executeCommand(raw: String) {
        val command = raw.lowercase(Locale.ROOT).trim()
        status("Commande : $raw")

        when {
            command.contains("bonjour") || command.contains("salut") ||
                command.contains("hello") || command.contains("hi ") -> {
                speak(if (french) "Bonjour ! Je suis LENGE SMART AI." else "Hello! I am LENGE SMART AI.")
            }

            command.contains("ton nom") || command.contains("qui es-tu") ||
                command.contains("your name") -> {
                speak("Je suis LENGE SMART AI, ton assistant personnel.")
            }

            command.contains("heure") || command.contains("time") -> {
                val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                speak(if (french) "Il est $time." else "The time is $time.")
            }

            command.contains("batterie") || command.contains("battery") -> {
                battery()
            }

            command.contains("retour") || command == "back" || command == "go back" -> {
                accessibilityAction("back")
            }

            command.contains("accueil") || command.contains("home screen") ||
                command == "home" -> {
                accessibilityAction("home")
            }

            command.contains("notification") -> {
                accessibilityAction("notifications")
            }

            command.contains("parametres rapides") ||
                command.contains("quick settings") -> {
                accessibilityAction("quick")
            }

            command.startsWith("clique sur ") || command.startsWith("click on ") -> {
                val target = command
                    .removePrefix("clique sur ")
                    .removePrefix("click on ")
                    .trim()

                val service = PhoneControlService.instance

                if (service == null) {
                    speak("Active d'abord le service Accessibilite de LENGE SMART AI.")
                } else {
                    val success = service.clickText(target)
                    speak(
                        if (success) "J'ai clique sur $target."
                        else "Je ne trouve pas $target a l'ecran."
                    )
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

            command.contains("aide") || command.contains("commandes") ||
                command.contains("help") -> {
                showHelp()
            }

            else -> {
                speak(
                    if (french) "Je ne connais pas encore cette commande. Dis aide."
                    else "I do not know this command yet. Say help."
                )
            }
        }
    }

    private fun showHelp() {
        val message = if (french) {
            "Tu peux dire : ouvre WhatsApp, recherche Internet, quelle heure est-il, niveau de batterie, retour, accueil, notifications, paramètres rapides, ou clique sur un texte."
        } else {
            "Say: open WhatsApp, search the Internet, what time is it, battery level, go back, home, notifications, quick settings, or click on a text."
        }
        speak(message)
    }

    private fun battery() {
        val manager = getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val level = manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        speak(
            if (french) "Le niveau de batterie est de $level pour cent."
            else "Battery level is $level percent."
        )
    }

    private fun accessibilityAction(action: String) {
        val service = PhoneControlService.instance

        if (service == null) {
            speak("Active le service Accessibilite de LENGE SMART AI dans les parametres.")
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
                speak("Parametres rapides.")
            }
        }
    }

    private fun openApplication(name: String) {
        try {
            val apps = packageManager.getInstalledApplications(
                PackageManager.GET_META_DATA
            )

            val match = apps.firstOrNull {
                packageManager.getApplicationLabel(it).toString()
                    .lowercase(Locale.ROOT)
                    .contains(name)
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
            speak("Je n'ai pas reussi a ouvrir cette application.")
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
                grantResults[0] == PackageManager.PERMISSION_GRANTED
            ) {
                startVoice()
            } else {
                speak("Le microphone doit etre autorise pour utiliser ma voix.")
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
