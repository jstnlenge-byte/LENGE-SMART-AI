package com.lenge.smartai

import android.app.Activity
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.graphics.Color
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Locale

class MainActivity : Activity(), TextToSpeech.OnInitListener {

    private var voix: TextToSpeech? = null
    private var pret = false
    private lateinit var statut: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(35, 35, 35, 35)
            setBackgroundColor(Color.rgb(10, 17, 40))
        }

        val titre = TextView(this).apply {
            text = "LENGE SMART AI"
            textSize = 28f
            setTextColor(Color.CYAN)
            gravity = Gravity.CENTER
        }

        statut = TextView(this).apply {
            text = "Préparation de la voix..."
            textSize = 17f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, 40, 0, 40)
        }

        val bouton = Button(this).apply {
            text = "FAIRE PARLER L'ASSISTANT"
            setOnClickListener {
                try {
                    if (pret) {
                        voix?.speak(
                            "Bonjour ! Je suis LENGE SMART AI, ton assistant personnel.",
                            TextToSpeech.QUEUE_FLUSH,
                            null,
                            "lenge_message"
                        )
                    } else {
                        statut.text = "La voix n'est pas disponible."
                    }
                } catch (e: Exception) {
                    statut.text = "Erreur du moteur vocal."
                }
            }
        }

        layout.addView(titre)
        layout.addView(statut)
        layout.addView(bouton)
        setContentView(layout)

        try {
            voix = TextToSpeech(this, this)
        } catch (e: Exception) {
            statut.text = "Impossible de démarrer la voix."
        }
    }

    override fun onInit(status: Int) {
        try {
            if (status == TextToSpeech.SUCCESS) {
                val resultat = voix?.setLanguage(Locale.FRENCH)
                pret = resultat != null &&
                    resultat != TextToSpeech.LANG_MISSING_DATA &&
                    resultat != TextToSpeech.LANG_NOT_SUPPORTED

                statut.text = if (pret) {
                    "Assistant prêt. Appuie sur le bouton."
                } else {
                    "Voix française indisponible."
                }
            } else {
                statut.text = "Erreur de démarrage de la voix."
            }
        } catch (e: Exception) {
            statut.text = "Erreur du moteur vocal."
        }
    }

    override fun onDestroy() {
        voix?.shutdown()
        voix = null
        super.onDestroy()
    }
}
