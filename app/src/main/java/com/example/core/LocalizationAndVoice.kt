package com.example.core

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

class BilingualStrings(val code: String) {
    val isTelugu: Boolean get() = code == "te"

    fun pick(en: String, te: String): String = if (isTelugu) te else en

    val tabOverview get() = pick("Overview", "సమీక్ష")
    val tabMarket get() = pick("Market", "మార్కెట్")
    val tabLab get() = pick("AI Lab", "AI ల్యాబ్")
    val tabHealth get() = pick("Health", "ఆరోగ్యం")
    val tabSell get() = pick("Sell", "విక్రయం")

    val signInTitle get() = pick("AgriMarket AI", "అగ్రిమార్కెట్ AI")
    val signInSubtitle get() = pick(
        "Enterprise market intelligence, price forecasting, live weather, crop health AI & direct selling for Andhra Pradesh.",
        "ఆంధ్రప్రదేశ్ రైతుల కోసం మార్కెట్ విశ్లేషణ, ధర అంచనా, వాతావరణం, పంట ఆరోగ్య AI మరియు నేరుగా విక్రయ వేదిక."
    )
    val signInButton get() = pick("Sign in with Google", "Google తో సైన్ ఇన్ చేయండి")
    val provenanceBanner get() = pick(
        "Reference baseline series shown alongside your live Firestore entries & Open-Meteo weather.",
        "మీ Firestore ఎంట్రీలు మరియు Open-Meteo లైవ్ వాతావరణంతో రిఫరెన్స్ బేస్‌లైన్ డేటా చూపబడుతోంది."
    )
}

class VoiceSpeaker(context: Context) {
    private var tts: TextToSpeech? = null
    private var ready = false

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            ready = status == TextToSpeech.SUCCESS
        }
    }

    fun speak(text: String, languageCode: String) {
        if (!ready || text.isBlank()) return
        val locale = if (languageCode == "te") Locale("te", "IN") else Locale("en", "IN")
        tts?.language = locale
        tts?.speak(text.take(800), TextToSpeech.QUEUE_FLUSH, null, "agrimarket_tts")
    }

    fun stop() {
        tts?.stop()
    }

    fun release() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
