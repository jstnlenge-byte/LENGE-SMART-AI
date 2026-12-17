package com.lenge.smartai

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.graphics.Color
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity(), TextToSpeech.OnInitListener {

    private var voix: TextToSpeech? = null
    private var voixPrete = false
    private lateinit var statut: TextView
    private lateinit var resultat: TextView

    companion object {
        private const val MICROPHONE_REQUEST = 101
        private const val SPEECH_REQUEST = 102
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(30, 30, 30, 30)
            setBackgroundColor(Color.rgb(10, 17, 40))
        }

        val titre = TextView(this).apply {
            text = "LENGE SMART AI"
            textSize = 28f
            setTextColor(Color.CYAN)
            gravity = Gravity.CENTER
        }

        statut = TextView(this).apply {
            text = "Initialisation de l'assistant..."
            textSize = 17f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, 35, 0, 25)
        }

        resultat = TextView(this).apply {
            text = "Tes paroles apparaîtront ici."
            textSize = 18f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, 20, 0, 30)
        }

        val bouton = Button(this).apply {
            text = "🎤 PARLER À LENGE"
            textSize = 18f
            setOnClickListener {
                demanderMicrophone()
            }
        }

        layout.addView(titre)
        layout.addView(statut)
        layout.addView(resultat)
        layout.addView(bouton)
        setContentView(layout)

        try {
            voix = TextToSpeech(this, this)
        } catch (e: Exception) {
            statut.text = "Le moteur vocal ne démarre pas."
        }
    }

    private fun demanderMicrophone() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                arrayOf(Manifest.permission.RECORD_AUDIO),
                MICROPHONE_REQUEST
            )
        } else {
            ecouter()
        }
    }

    private fun ecouter() {
        try {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fr-FR")
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Je t'écoute...")
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }

            statut.text = "Je t'écoute..."
            startActivityForResult(intent, SPEECH_REQUEST)

        } catch (e: Exception) {
            statut.text = "Reconnaissance vocale indisponible."
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        if (requestCode == MICROPHONE_REQUEST) {
            if (grantResults.isNotEmpty() &&
                grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                ecouter()
            } else {
                statut.text = "Autorisation du microphone refusée."
            }
        }
    }

    @Deprecated("Utilisé pour recevoir le résultat vocal")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == SPEECH_REQUEST) {
            if (resultCode == RESULT_OK && data != null) {
                val paroles = data.getStringArrayListExtra(
                    RecognizerIntent.EXTRA_RESULTS
                )

                val phrase = paroles?.firstOrNull()

                if (!phrase.isNullOrBlank()) {
                    resultat.text = "Tu as dit : $phrase"
                    traiterCommande(phrase)
                } else {
                    statut.text = "Je n'ai pas compris. Réessaie."
                }
            } else {
                statut.text = "Écoute terminée. Appuie pour réessayer."
            }
        }
    }

    private fun traiterCommande(phrase: String) {
        val commande = phrase.lowercase(Locale.FRENCH)

        val reponse = when {
            "bonjour" in commande || "salut" in commande ->
                "Bonjour ! Je suis LENGE SMART AI, ton assistant personnel."

            "ton nom" in commande || "qui es-tu" in commande ->
                "Je suis LENGE SMART AI, ton assistant personnel."

            "heure" in commande ->
                "Il est actuellement " +
                    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())

            "aide" in commande ->
                "Tu peux me dire bonjour, demander mon nom ou demander l'heure."

            else ->
                "J'ai entendu : $phrase. Cette commande sera ajoutée prochainement."
        }

        statut.text = "LENGE répond..."
        parler(reponse)
    }

    private fun parler(message: String) {
        if (voixPrete) {
            voix?.speak(
                message,
                TextToSpeech.QUEUE_FLUSH,
                null,
                "lenge_reponse"
            )
            statut.text = "Assistant prêt."
        } else {
            statut.text = "Moteur vocal en préparation."
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            try {
                val langue = voix?.setLanguage(Locale.FRENCH)
                voixPrete = langue != null &&
                    langue != TextToSpeech.LANG_MISSING_DATA &&
                    langue != TextToSpeech.LANG_NOT_SUPPORTED

                statut.text = if (voixPrete) {
                    "Assistant prêt. Appuie sur le microphone."
                } else {
                    "Voix française indisponible sur cet appareil."
                }
            } catch (e: Exception) {
                statut.text = "Erreur du moteur vocal."
            }
        } else {
            statut.text = "Impossible d'initialiser la voix."
        }
    }

    override fun onDestroy() {
        voix?.shutdown()
        voix = null
        super.onDestroy()
    }
}
