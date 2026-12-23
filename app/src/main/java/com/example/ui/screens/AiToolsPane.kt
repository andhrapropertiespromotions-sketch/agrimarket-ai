package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.BilingualStrings
import com.example.data.AdvisoryTranslateResult
import com.example.data.GeminiProToolsService
import com.example.data.NegotiationCoachResult
import com.example.data.ProduceGradeResult
import com.example.data.QuantAnalyticsSnapshot
import com.example.data.SellHoldAdvice
import com.example.data.ShareFormatter
import com.example.ui.MarketAnalyticsSnapshot
import com.example.ui.components.AgriCard
import com.example.ui.components.StatusPill
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun AiToolsPane(
    snapshot: MarketAnalyticsSnapshot,
    quant: QuantAnalyticsSnapshot,
    strings: BilingualStrings,
    onSpeakText: (String) -> Unit
) {
    val aiService = remember { GeminiProToolsService() }
    var toolTab by remember { mutableIntStateOf(0) } // 0=Sell/Hold, 1=Grader, 2=Negotiate, 3=Translator

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = toolTab == 0,
                onClick = { toolTab = 0 },
                label = { Text(strings.pick("Sell / Hold AI", "అమ్మకం / నిల్వ AI")) },
                leadingIcon = { Icon(Icons.Rounded.TrendingUp, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("ai_tool_sellhold")
            )
            FilterChip(
                selected = toolTab == 1,
                onClick = { toolTab = 1 },
                label = { Text(strings.pick("Quality Grader", "నాణ్యత గ్రేడర్")) },
                leadingIcon = { Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("ai_tool_grader")
            )
            FilterChip(
                selected = toolTab == 2,
                onClick = { toolTab = 2 },
                label = { Text(strings.pick("Negotiation Coach", "బేరం కోచ్")) },
                leadingIcon = { Icon(Icons.Rounded.Handshake, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("ai_tool_coach")
            )
            FilterChip(
                selected = toolTab == 3,
                onClick = { toolTab = 3 },
                label = { Text(strings.pick("SMS Translator", "సందేశ అనువాదం")) },
                leadingIcon = { Icon(Icons.Rounded.Translate, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("ai_tool_translator")
            )
        }

        when (toolTab) {
            0 -> SellHoldAdvisorView(snapshot, quant, aiService, strings, onSpeakText)
            1 -> ProduceGraderView(snapshot, aiService, strings, onSpeakText)
            2 -> NegotiationCoachView(snapshot, aiService, strings, onSpeakText)
            else -> AdvisoryTranslatorView(aiService, strings, onSpeakText)
        }
    }
}

@Composable
private fun SellHoldAdvisorView(
    snapshot: MarketAnalyticsSnapshot,
    quant: QuantAnalyticsSnapshot,
    aiService: GeminiProToolsService,
    strings: BilingualStrings,
    onSpeakText: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var advice by remember { mutableStateOf<SellHoldAdvice?>(null) }

    val modal = snapshot.latestPoint?.modalPrice ?: snapshot.crop.baseModalPrice
    val contextText = remember(snapshot, quant) {
        buildString {
            appendLine("Crop: ${snapshot.crop.name}, State: ${snapshot.state.displayName}, District: ${snapshot.district.name}, Mandi: ${snapshot.mandi}")
            appendLine("Latest Modal Price: ₹${"%.0f".format(modal)}/q (Daily change ${"%+.1f".format(snapshot.dailyChangePct)}%)")
            appendLine("MSP Comparison: ${snapshot.mspComparison?.let { "MSP ₹${"%.0f".format(it.entry.mspPerQuintal)}/q (${"%+.1f".format(it.diffPct)}%)" } ?: "No MSP benchmark"}")
            appendLine("RSI-14: ${"%.1f".format(quant.latestRsi14)} (${quant.rsiLabel}), Momentum: ${quant.momentumSignal}")
            appendLine("SMA-7: ₹${"%.0f".format(quant.sma7Latest)}, SMA-30: ₹${"%.0f".format(quant.sma30Latest)}, Ann. Volatility: ${"%.1f".format(quant.annualizedVolPct)}%")
            appendLine("5Y Avg: ₹${"%.0f".format(snapshot.fiveYear.fiveYearAvg)}, Best Selling Month: ${snapshot.fiveYear.bestSellingMonth}, CAGR: ${"%+.1f".format(snapshot.fiveYear.cagrPct)}%")
            appendLine("Short-term Forecast (${snapshot.forecast.horizonDays}d): ${snapshot.forecast.trendDirection} (${"%+.1f".format(snapshot.forecast.expectedChangePct)}%)")
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            AgriCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.pick("AI Sell-or-Hold Strategy Engine", "AI అమ్మకం / నిల్వ సలహా ఇంజిన్"), style = MaterialTheme.typography.titleMedium)
                        Text("${snapshot.crop.name} • ₹${"%.0f".format(modal)}/q • RSI ${"%.0f".format(quant.latestRsi14)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Text(
                    "Synthesizes live price, MSP gap, RSI-14, SMA trend, 5-year peak month, and forecast into one crisp decision.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = {
                        scope.launch {
                            busy = true; error = null
                            try {
                                advice = aiService.evaluateSellHoldStrategy(contextText, if (strings.isTelugu) "te" else "en")
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                error = e.localizedMessage ?: "Strategy analysis failed."
                            } finally {
                                busy = false
                            }
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().testTag("run_sellhold_ai_button")
                ) {
                    if (busy) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        Spacer(Modifier.width(8.dp))
                        Text("Analyzing market signals…")
                    } else {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.pick("Generate Sell / Hold Decision", "అమ్మకం / నిల్వ నిర్ణయం తీసుకోండి"))
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        }

        advice?.let { a ->
            item {
                val (bg, fg) = when (a.action) {
                    "SELL_NOW" -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                    "HOLD" -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                    else -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
                }
                AgriCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        StatusPill(text = a.action.replace("_", " "), containerColor = bg, contentColor = fg)
                        Row {
                            IconButton(onClick = { onSpeakText("${a.headline}. ${a.reasons.joinToString(". ")}. Risk: ${a.keyRisk}") }) {
                                Icon(Icons.Rounded.VolumeUp, contentDescription = "Read strategy aloud")
                            }
                            IconButton(onClick = {
                                val txt = "AgriMarket AI Strategy (${snapshot.crop.name}): ${a.action.replace("_", " ")}\n${a.headline}\nTarget: ₹${"%.0f".format(a.targetLowRs)}–₹${"%.0f".format(a.targetHighRs)}/q\n" +
                                    a.reasons.joinToString("\n") { "• $it" }
                                ShareFormatter.launchShareSheet(context, "Sell/Hold Strategy", txt)
                            }) {
                                Icon(Icons.Rounded.Share, contentDescription = "Share strategy")
                            }
                        }
                    }
                    Text(a.headline, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Target Band: ₹${"%.0f".format(a.targetLowRs)}–₹${"%.0f".format(a.targetHighRs)}/q • Conviction: ${a.confidencePct}% • Risk: ${a.riskLevel}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    HorizontalDivider()
                    a.reasons.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                    Text("Key Risk: ${a.keyRisk}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.SemiBold)
                    Text("Next Check: ${a.nextReviewTip}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun ProduceGraderView(
    snapshot: MarketAnalyticsSnapshot,
    aiService: GeminiProToolsService,
    strings: BilingualStrings,
    onSpeakText: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var picked by remember { mutableStateOf<Bitmap?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<ProduceGradeResult?>(null) }
    val modal = snapshot.latestPoint?.modalPrice ?: snapshot.crop.baseModalPrice

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            val bmp = try { context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } } catch (_: Exception) { null }
            if (bmp != null) { picked = bmp; result = null; error = null }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            AgriCard {
                Text(strings.pick("AI Produce Quality Grader (${snapshot.crop.name})", "AI పంట నాణ్యత గ్రేడర్"), style = MaterialTheme.typography.titleMedium)
                Text(
                    "Pick a daylight photo of your harvested lot to estimate Grade A/B/C and fair price adjustment vs ₹${"%.0f".format(modal)}/q.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                picked?.let { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Selected produce photo for grading",
                        modifier = Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(16.dp)),
                        contentScale = ContentScale.Crop
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.weight(1f).testTag("pick_produce_grade_button")
                    ) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pick Photo")
                    }
                    Button(
                        onClick = {
                            val bmp = picked ?: return@Button
                            scope.launch {
                                busy = true; error = null
                                try {
                                    result = aiService.gradeProducePhoto(bmp, snapshot.crop.name, modal, if (strings.isTelugu) "te" else "en")
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    error = e.localizedMessage ?: "Grading failed."
                                } finally {
                                    busy = false
                                }
                            }
                        },
                        enabled = picked != null && !busy,
                        modifier = Modifier.weight(1f).testTag("run_produce_grade_button")
                    ) {
                        if (busy) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        else Text("Grade Lot")
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        }

        result?.let { r ->
            val estPrice = modal * (1.0 + r.priceAdjustmentPct / 100.0)
            item {
                AgriCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        StatusPill(
                            text = if (r.uncertain) "UNCERTAIN PHOTO" else "GRADE ${r.grade} • ${"%.0f".format(r.confidence * 100)}%",
                            containerColor = if (r.uncertain) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.primaryContainer,
                            contentColor = if (r.uncertain) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        IconButton(onClick = { onSpeakText("Grade ${r.grade}. Estimated price ₹${"%.0f".format(estPrice)} per quintal. ${r.moistureAndFreshness}") }) {
                            Icon(Icons.Rounded.VolumeUp, contentDescription = "Read grade aloud")
                        }
                    }
                    if (!r.uncertain) {
                        Text(
                            "Indicative Fair Price: ₹${"%.0f".format(estPrice)}/q (${"%+.1f".format(r.priceAdjustmentPct)}% vs modal)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(r.moistureAndFreshness, style = MaterialTheme.typography.bodySmall)
                    if (r.visualChecks.isNotEmpty()) {
                        Text("Visual Observations", style = MaterialTheme.typography.labelLarge)
                        r.visualChecks.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                    }
                    if (r.buyerTips.isNotEmpty()) {
                        Text("Price-Boost Tips", style = MaterialTheme.typography.labelLarge)
                        r.buyerTips.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                    }
                    Text(r.disclaimer, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                }
            }
        }
    }
}

@Composable
private fun NegotiationCoachView(
    snapshot: MarketAnalyticsSnapshot,
    aiService: GeminiProToolsService,
    strings: BilingualStrings,
    onSpeakText: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val modal = snapshot.latestPoint?.modalPrice ?: snapshot.crop.baseModalPrice
    var offerStr by remember(modal) { mutableStateOf("%.0f".format(modal * 0.92)) }
    var qtyStr by remember { mutableStateOf("25") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var coach by remember { mutableStateOf<NegotiationCoachResult?>(null) }

    val topDist = snapshot.districtComparison.firstOrNull()?.let { "${it.first}: ₹${"%.0f".format(it.second)}/q" } ?: "—"
    val mspNote = snapshot.mspComparison?.let { "MSP ₹${"%.0f".format(it.entry.mspPerQuintal)}/q" } ?: "No MSP"

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            AgriCard {
                Text(strings.pick("AI Buyer Negotiation Coach", "AI కొనుగోలుదారు బేరం కోచ్"), style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = offerStr,
                        onValueChange = { offerStr = it },
                        label = { Text("Buyer Offer ₹/q") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = qtyStr,
                        onValueChange = { qtyStr = it },
                        label = { Text("Qty (q)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Button(
                    onClick = {
                        val offer = offerStr.toDoubleOrNull() ?: return@Button
                        val qty = qtyStr.toDoubleOrNull() ?: 20.0
                        scope.launch {
                            busy = true; error = null
                            try {
                                coach = aiService.coachBuyerNegotiation(
                                    cropName = snapshot.crop.name,
                                    mandiName = snapshot.mandi,
                                    modalPrice = modal,
                                    topDistrictInfo = topDist,
                                    mspNote = mspNote,
                                    buyerOfferRs = offer,
                                    qtyQuintals = qty,
                                    languageCode = if (strings.isTelugu) "te" else "en"
                                )
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                error = e.localizedMessage ?: "Failed to build scripts."
                            } finally {
                                busy = false
                            }
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().testTag("run_negotiation_coach_button")
                ) {
                    if (busy) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    else Text(strings.pick("Draft Counter-Offer Scripts", "కౌంటర్-ఆఫర్ సందేశాలు రూపొందించండి"))
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        }

        coach?.let { c ->
            item {
                AgriCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        StatusPill(
                            text = "${c.verdict.replace("_", " ")} (${"%+.1f".format(Locale.US, c.gapVsModalPct)}%)",
                            containerColor = if (c.verdict == "LOWBALL") MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                            contentColor = if (c.verdict == "LOWBALL") MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text("Target ₹${"%.0f".format(c.recommendedCounterRs)}/q", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    ScriptBlock(context, "1. Polite Counter-Offer", c.politeScript, onSpeakText)
                    ScriptBlock(context, "2. Firm Data-Backed Offer", c.firmDataScript, onSpeakText)
                    ScriptBlock(context, "3. Walk-Away / Storage Option", c.walkAwayScript, onSpeakText)
                }
            }
        }
    }
}

@Composable
private fun ScriptBlock(context: Context, title: String, text: String, onSpeak: (String) -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Row {
                    IconButton(onClick = { onSpeak(text) }) { Icon(Icons.Rounded.VolumeUp, contentDescription = "Read script", modifier = Modifier.size(18.dp)) }
                    IconButton(onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText(title, text))
                        Toast.makeText(context, "Copied!", Toast.LENGTH_SHORT).show()
                    }) { Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy script", modifier = Modifier.size(18.dp)) }
                }
            }
            Text(text, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun AdvisoryTranslatorView(
    aiService: GeminiProToolsService,
    strings: BilingualStrings,
    onSpeakText: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var inputText by remember { mutableStateOf("") }
    var targetLang by remember { mutableStateOf(if (strings.isTelugu) "te" else "en") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var res by remember { mutableStateOf<AdvisoryTranslateResult?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            AgriCard {
                Text(strings.pick("AI Advisory Translator & Extractor", "AI సందేశ అనువాదం & సారాంశం"), style = MaterialTheme.typography.titleMedium)
                Text(
                    "Paste any mandi SMS, buyer WhatsApp offer, or govt notice to translate cleanly and pull out dates, prices & action steps.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = targetLang == "te", onClick = { targetLang = "te" }, label = { Text("→ Telugu (తెలుగు)") })
                    FilterChip(selected = targetLang == "en", onClick = { targetLang = "en" }, label = { Text("→ English") })
                }
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("Paste SMS, WhatsApp offer, or scheme notice…") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth().testTag("translator_input_field")
                )
                Button(
                    onClick = {
                        if (inputText.isBlank()) return@Button
                        scope.launch {
                            busy = true; error = null
                            try {
                                res = aiService.translateAndExtractAdvisory(inputText.trim(), targetLang)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                error = e.localizedMessage ?: "Translation failed."
                            } finally {
                                busy = false
                            }
                        }
                    },
                    enabled = inputText.isNotBlank() && !busy,
                    modifier = Modifier.fillMaxWidth().testTag("run_translate_extract_button")
                ) {
                    if (busy) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    else Text(strings.pick("Translate & Extract Facts", "అనువదించి వివరాలు వెలికితీయండి"))
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        }

        res?.let { r ->
            item {
                AgriCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Translated Message", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        IconButton(onClick = { onSpeakText(r.translatedText) }) {
                            Icon(Icons.Rounded.VolumeUp, contentDescription = "Listen to translation")
                        }
                    }
                    Text(r.translatedText, style = MaterialTheme.typography.bodyMedium)
                    if (r.extractedNumbers.isNotEmpty()) {
                        HorizontalDivider()
                        Text("Dates, Prices & Quantities Found", style = MaterialTheme.typography.labelLarge)
                        r.extractedNumbers.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
                    }
                    if (r.actionItems.isNotEmpty()) {
                        HorizontalDivider()
                        Text("Action Checklist", style = MaterialTheme.typography.labelLarge)
                        r.actionItems.forEach { Text("✓ $it", style = MaterialTheme.typography.bodySmall) }
                    }
                }
            }
        }
    }
}
