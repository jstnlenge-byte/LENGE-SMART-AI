package com.lenge.smartai

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class VoiceAssistantService : Service(), TextToSpeech.OnInitListener {

    companion object {
        const val ACTION_START = "com.lenge.smartai.START"
        const val ACTION_STOP = "com.lenge.smartai.STOP"
        private const val CHANNEL_ID = "lenge_voice_channel"
        private const val NOTIFICATION_ID = 701
    }

    private val handler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var french = true
    private var listening = false
    private var ttsReady = false

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        tts = TextToSpeech(this, this)
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {
        if (intent?.action == ACTION_STOP) {
            stopListening()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        if (intent?.action == ACTION_START) {
            french = intent.getBooleanExtra("french", true)
        }

        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            stopSelf()
            return START_NOT_STICKY
        }

        startForeground(NOTIFICATION_ID, buildNotification())
        listening = true
        startListening()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            ttsReady = true
            setTtsLanguage()
        }
    }

    private fun setTtsLanguage() {
        tts?.language = if (french) Locale.FRENCH else Locale.US
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "LENGE SMART AI - écoute vocale",
                NotificationManager.IMPORTANCE_LOW
            )
            channel.description =
                "Indique que l'assistant vocal est actif."
            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val openPending = PendingIntent.getActivity(
            this, 1, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, VoiceAssistantService::class.java)
        stopIntent.action = ACTION_STOP
        val stopPending = PendingIntent.getService(
            this, 2, stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        return builder
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("LENGE SMART AI")
            .setContentText(
                if (french) "Écoute vocale active"
                else "Voice listening is active"
            )
            .setContentIntent(openPending)
            .setOngoing(true)
            .setCategory(Notification.CATEGORY_SERVICE)
            .addAction(
                android.R.drawable.ic_media_pause,
                if (french) "Arrêter" else "Stop",
                stopPending
            )
            .build()
    }

    private fun normalize(value: String): String {
        return Normalizer.normalize(value.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun startListening() {
        if (!listening) return

        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            stopSelf()
            return
        }

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            speak("La reconnaissance vocale n'est pas disponible.")
            return
        }

        try {
            recognizer?.destroy()
            recognizer = SpeechRecognizer.createSpeechRecognizer(this)

            recognizer?.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: android.os.Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}

                override fun onError(error: Int) {
                    scheduleListening(1800)
                }

                override fun onResults(results: android.os.Bundle?) {
                    val words = results?.getStringArrayList(
                        SpeechRecognizer.RESULTS_RECOGNITION
                    )
                    val command = words?.firstOrNull()

                    if (!command.isNullOrBlank()) {
                        executeCommand(command)
                    }
                    scheduleListening(3500)
                }

                override fun onPartialResults(
                    partialResults: android.os.Bundle?
                ) {}

                override fun onEvent(
                    eventType: Int,
                    params: android.os.Bundle?
                ) {}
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
            intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            recognizer?.startListening(intent)

        } catch (_: Exception) {
            scheduleListening(2500)
        }
    }

    private fun scheduleListening(delay: Long) {
        handler.removeCallbacksAndMessages(null)
        if (listening) {
            handler.postDelayed({ startListening() }, delay)
        }
    }

    private fun stopListening() {
        listening = false
        handler.removeCallbacksAndMessages(null)
        try {
            recognizer?.cancel()
            recognizer?.destroy()
        } catch (_: Exception) {
        }
        recognizer = null
        tts?.stop()
    }

    private fun speak(message: String) {
        if (ttsReady) {
            setTtsLanguage()
            tts?.speak(
                message,
                TextToSpeech.QUEUE_FLUSH,
                null,
                "lenge_voice_response"
            )
        }
    }

    private fun executeCommand(raw: String) {
        val command = normalize(raw)

        when {
            command.contains("bonjour") ||
            command.contains("salut") ||
            command.contains("hello") ||
            command == "hi" -> {
                speak(
                    if (french) "Bonjour ! Je suis LENGE SMART AI."
                    else "Hello! I am LENGE SMART AI."
                )
            }

            command.contains("ton nom") ||
            command.contains("qui es tu") ||
            command.contains("your name") -> {
                speak("Je suis LENGE SMART AI, ton assistant personnel.")
            }

            command.contains("heure") || command.contains("time") -> {
                val time = SimpleDateFormat(
                    "HH:mm", Locale.getDefault()
                ).format(Date())
                speak(
                    if (french) "Il est $time."
                    else "The time is $time."
                )
            }

            command.contains("batterie") || command.contains("battery") -> {
                val manager = getSystemService(Context.BATTERY_SERVICE)
                    as BatteryManager
                val level = manager.getIntProperty(
                    BatteryManager.BATTERY_PROPERTY_CAPACITY
                )
                speak(
                    if (french) "La batterie est à $level pour cent."
                    else "Battery level is $level percent."
                )
            }

            command.contains("arrete ecoute") ||
            command.contains("stop listening") -> {
                speak("J'arrête l'écoute.")
                handler.postDelayed({
                    val stop = Intent(this, VoiceAssistantService::class.java)
                    stop.action = ACTION_STOP
                    startService(stop)
                }, 1200)
            }

            command == "retour" ||
            command == "reviens en arriere" ||
            command == "back" ||
            command == "go back" -> phoneAction("back")

            command.contains("accueil") ||
            command == "home" ||
            command.contains("home screen") -> phoneAction("home")

            command.contains("notification") -> phoneAction("notifications")

            command.contains("parametres rapides") ||
            command.contains("quick settings") -> phoneAction("quick")

            command.contains("defile vers le bas") ||
            command.contains("fais defiler vers le bas") ||
            command.contains("descends") ||
            command == "scroll down" ||
            command == "swipe down" -> {
                val ok = PhoneControlService.instance?.scrollScreen(true) ?: false
                speak(if (ok) "Je fais défiler vers le bas."
                      else "Je ne peux pas faire défiler cet écran.")
            }

            command.contains("defile vers le haut") ||
            command.contains("fais defiler vers le haut") ||
            command.contains("remonte") ||
            command == "scroll up" ||
            command == "swipe up" -> {
                val ok = PhoneControlService.instance?.scrollScreen(false) ?: false
                speak(if (ok) "Je fais défiler vers le haut."
                      else "Je ne peux pas faire défiler cet écran.")
            }

            command.startsWith("clique sur ") ||
            command.startsWith("appuie sur ") ||
            command.startsWith("click on ") ||
            command.startsWith("tap on ") -> {
                val target = command
                    .removePrefix("clique sur ")
                    .removePrefix("appuie sur ")
                    .removePrefix("click on ")
                    .removePrefix("tap on ")
                    .trim()

                val ok = PhoneControlService.instance?.clickText(target) ?: false
                speak(
                    if (ok) "J'ai cliqué sur $target."
                    else "Je ne trouve pas cet élément ou il n'est pas accessible."
                )
            }

            command.startsWith("ecris ") ||
            command.startsWith("tape ") ||
            command.startsWith("write ") ||
            command.startsWith("type ") -> {
                val text = command
                    .removePrefix("ecris ")
                    .removePrefix("tape ")
                    .removePrefix("write ")
                    .removePrefix("type ")
                    .trim()

                val ok = PhoneControlService.instance?.enterText(text) ?: false
                speak(
                    if (ok) "Texte saisi."
                    else "Je ne trouve pas de champ de texte accessible."
                )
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

            command.startsWith("ouvre ") ||
            command.startsWith("ouvre l application ") ||
            command.startsWith("entre dans ") ||
            command.startsWith("va dans ") ||
            command.startsWith("va sur ") ||
            command.startsWith("lance ") ||
            command.startsWith("demarre ") ||
            command.startsWith("open ") ||
            command.startsWith("go to ") ||
            command.startsWith("enter ") ||
            command.startsWith("launch ") -> {
                val appName = command
                    .removePrefix("ouvre l application ")
                    .removePrefix("ouvre ")
                    .removePrefix("entre dans ")
                    .removePrefix("va dans ")
                    .removePrefix("va sur ")
                    .removePrefix("lance ")
                    .removePrefix("demarre ")
                    .removePrefix("open ")
                    .removePrefix("go to ")
                    .removePrefix("enter ")
                    .removePrefix("launch ")
                    .trim()
                openApplication(appName)
            }

            command.contains("aide") ||
            command.contains("commandes") ||
            command.contains("help") -> {
                speak(
                    if (french)
                        "Dis : ouvre WhatsApp, va dans Chrome, retour, accueil, fais défiler vers le bas, clique sur paramètres, écris bonjour, recherche Internet ou niveau de batterie."
                    else
                        "Say: open WhatsApp, go to Chrome, go back, home, scroll down, click settings, type hello, search the Internet or battery level."
                )
            }

            else -> {
                speak(
                    if (french)
                        "Je n'ai pas compris cette commande. Dis aide pour entendre les commandes disponibles."
                    else
                        "I did not understand. Say help for available commands."
                )
            }
        }
    }

    private fun phoneAction(action: String) {
        val service = PhoneControlService.instance
        if (service == null) {
            speak("Active le service d'accessibilité de LENGE SMART AI.")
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
        when (val result = AppLauncher.launch(this, name)) {
            is AppLauncher.LaunchResult -> {
                when (result.reason) {
                    AppLauncher.Reason.OPENED -> speak(
                        if (french) "J'ouvre ${result.appLabel}." else "Opening ${result.appLabel}."
                    )
                    AppLauncher.Reason.EMPTY_QUERY -> speak(
                        if (french) "Quelle application veux-tu ouvrir ?" else "Which app should I open?"
                    )
                    AppLauncher.Reason.NOT_FOUND -> speak(
                        if (french) "Je ne trouve pas $name parmi les applications disponibles."
                        else "I cannot find $name among the available apps."
                    )
                    AppLauncher.Reason.NO_LAUNCH_INTENT -> speak(
                        if (french) "${result.appLabel} ne peut pas être lancée directement."
                        else "${result.appLabel} cannot be launched directly."
                    )
                    AppLauncher.Reason.SECURITY_BLOCKED -> speak(
                        if (french) "Android a bloqué l'ouverture de cette application depuis l'arrière-plan."
                        else "Android blocked opening this app from the background."
                    )
                    AppLauncher.Reason.ERROR -> speak(
                        if (french) "Une erreur a empêché l'ouverture de l'application."
                        else "An error prevented the app from opening."
                    )
                }
            }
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
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
        } catch (_: Exception) {
            speak("Impossible d'ouvrir la recherche Internet.")
        }
    }

    override fun onDestroy() {
        stopListening()
        tts?.shutdown()
        super.onDestroy()
    }
}
