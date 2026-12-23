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
        "5-year crop analytics, next-year crop predictor, live weather, crop health AI & direct selling for Andhra Pradesh and Telangana.",
        "ఆంధ్రప్రదేశ్ & తెలంగాణ రైతుల కోసం 5 ఏళ్ల మార్కెట్ విశ్లేషణ, తదుపరి ఏడాది పంట సిఫార్సు, వాతావరణం & ప్రత్యక్ష విక్రయ వేదిక."
    )
    val signInButton get() = pick("Sign in with Google", "Google తో సైన్ ఇన్ చేయండి")
    val provenanceBanner get() = pick(
        "5-year reference baseline prices (REFERENCE_5Y_SERIES) merged with your Firestore entries & real Open-Meteo historical/live weather.",
        "5 ఏళ్ల రిఫరెన్స్ ధరలు (REFERENCE_5Y_SERIES), మీ Firestore నమోదులు మరియు Open-Meteo వాస్తవ వాతావరణ డేటా చూపబడుతున్నాయి."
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
