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
    val profileRoleTitle get() = pick("Profile & Market Role", "ప్రొఫైల్ & మార్కెట్ పాత్ర")
    val roleFarmer get() = pick("Farmer", "రైతు")
    val roleBuyer get() = pick("Buyer", "కొనుగోలుదారు")
    val roleAdminVerified get() = pick("Verified Admin (Server Claim)", "ధృవీకరించబడిన అడ్మిన్")
    val saveProfile get() = pick("Save Profile", "ప్రొఫైల్ సేవ్ చేయండి")
    val enquiriesTitle get() = pick("Produce Enquiries", "పంట విచారణలు")
    val addEnquiry get() = pick("New Enquiry", "కొత్త విచారణ")
    val livePendingConfig get() = pick(
        "Live AGMARKNET pending DATA_GOV_API_KEY configuration.",
        "లైవ్ AGMARKNET డేటా కోసం DATA_GOV_API_KEY కాన్ఫిగర్ చేయాలి."
    )
    val notificationsChannelNote get() = pick(
        "Price, rain & sync notifications enabled.",
        "ధర, వర్షం & సింక్ నోటిఫికేషన్లు అందుబాటులో ఉన్నాయి."
    )

    // APMARKFED Procurement Intelligence strings
    val procMenuTitle get() = pick("APMARKFED PROCUREMENT", "APMARKFED సేకరణ")
    val procTitle get() = pick("APMARKFED Procurement", "APMARKFED సేకరణ")
    val procTabDashboard get() = pick("Dashboard", "డ్యాష్‌బోర్డ్")
    val procTabSeasonal get() = pick("Seasonal", "సీజన్లు")
    val procTabDistricts get() = pick("Districts", "జిల్లాలు")
    val procTabRbks get() = pick("RBKs", "RBK లు")
    val procTabMandals get() = pick("Mandals", "మండలాలు")
    val procTabCommodities get() = pick("Commodities", "పంటలు")
    val procTabReports get() = pick("Reports", "నివేదికలు")
    val procTotalQty get() = pick("Total Qty", "మొత్తం పరిమాణం")
    val procAmount get() = pick("Amount", "మొత్తం విలువ")
    val procFarmers get() = pick("Farmers", "రైతులు")
    val procDistrictsCommodities get() = pick("Districts / Crops", "జిల్లాలు / పంటలు")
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
