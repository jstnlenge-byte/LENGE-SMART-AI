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
import android.view.accessibility.AccessibilityNodeInfo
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

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopListening()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                french = intent.getBooleanExtra("french", true)
            }
        }

        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED) {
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
            channel.description = "Indique que l'assistant vocal est actif."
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

        builder.setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("LENGE SMART AI")
            .setContentText(
                if (french) "Assistant vocal actif"
                else "Voice assistant is active"
            )
            .setContentIntent(openPending)
            .setOngoing(true)
            .setCategory(Notification.CATEGORY_SERVICE)
            .addAction(
                android.R.drawable.ic_media_pause,
                if (french) "Arrêter" else "Stop",
                stopPending
            )

        return builder.build()
    }

    private fun startListening() {
        if (!listening) return

        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED) {
            stopSelf()
            return
        }

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            speak(if (french)
                "La reconnaissance vocale n'est pas disponible."
            else "Speech recognition is unavailable.")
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
                    scheduleListening(1500)
                }

                override fun onResults(results: android.os.Bundle?) {
                    val words = results?.getStringArrayList(
                        SpeechRecognizer.RESULTS_RECOGNITION
                    )
                    val command = words?.firstOrNull()
                    if (!command.isNullOrBlank()) {
                        executeCommand(command)
                    }
                    scheduleListening(1800)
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
        } catch (e: Exception) {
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
        } catch (_: Exception) {}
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
        val command = raw.lowercase(Locale.ROOT).trim()

        when {
            command.contains("bonjour") || command.contains("salut") ||
            command.contains("hello") || command == "hi" -> {
                speak(if (french)
                    "Bonjour ! Je suis LENGE SMART AI."
                else "Hello! I am LENGE SMART AI.")
            }

            command.contains("ton nom") || command.contains("qui es-tu") ||
            command.contains("your name") -> {
                speak("Je suis LENGE SMART AI, ton assistant personnel.")
            }

            command.contains("heure") || command.contains("time") -> {
                val time = SimpleDateFormat(
                    "HH:mm", Locale.getDefault()
                ).format(Date())
                speak(if (french) "Il est $time." else "The time is $time.")
            }

            command.contains("batterie") || command.contains("battery") -> {
                val manager = getSystemService(Context.BATTERY_SERVICE)
                    as BatteryManager
                val level = manager.getIntProperty(
                    BatteryManager.BATTERY_PROPERTY_CAPACITY
                )
                speak(if (french)
                    "Le niveau de batterie est de $level pour cent."
                else "Battery level is $level percent.")
            }

            command.contains("retour") || command == "back" ||
            command == "go back" -> {
                phoneAction("back")
            }

            command.contains("accueil") || command == "home" ||
            command.contains("home screen") -> {
                phoneAction("home")
            }

            command.contains("notification") -> {
                phoneAction("notifications")
            }

            command.contains("parametres rapides") ||
            command.contains("quick settings") -> {
                phoneAction("quick")
            }

            command.startsWith("clique sur ") ||
            command.startsWith("click on ") -> {
                val target = command
                    .removePrefix("clique sur ")
                    .removePrefix("click on ")
                    .trim()
                val service = PhoneControlService.instance
                if (service == null) {
                    speak("Active le service Accessibilite de LENGE SMART AI.")
                } else {
                    val success = service.clickText(target)
                    speak(if (success)
                        "J'ai clique sur $target."
                    else "Je ne trouve pas $target a l'ecran.")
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

            else -> {
                speak(if (french)
                    "Je ne connais pas encore cette commande. Dis aide."
                else "I do not know this command yet. Say help.")
            }
        }
    }

    private fun phoneAction(action: String) {
        val service = PhoneControlService.instance
        if (service == null) {
            speak("Active d'abord le controle Accessibilite dans les parametres.")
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
                    .lowercase(Locale.ROOT).contains(name)
            }

            if (match == null) {
                speak("Je ne trouve pas l'application $name.")
                return
            }

            val launch = packageManager.getLaunchIntentForPackage(
                match.packageName
            )
            if (launch == null) {
                speak("Je ne peux pas ouvrir cette application.")
                return
            }

            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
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
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
        } catch (e: Exception) {
            speak("Impossible d'ouvrir la recherche Internet.")
        }
    }

    override fun onDestroy() {
        stopListening()
        tts?.shutdown()
        super.onDestroy()
    }
}
