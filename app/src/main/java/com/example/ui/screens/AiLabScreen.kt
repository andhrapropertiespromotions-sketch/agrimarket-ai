package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.BilingualStrings
import com.example.ui.ChatBubble
import com.example.ui.MarketAnalyticsSnapshot
import com.example.ui.components.AgriCard
import com.example.ui.components.RegressionScatterChart
import com.example.ui.components.SectionHeader

@Composable
fun AiLabScreen(
    snapshot: MarketAnalyticsSnapshot,
    messages: List<ChatBubble>,
    streamingText: String?,
    chatBusy: Boolean,
    chatError: String?,
    strings: BilingualStrings,
    onSendChat: (String) -> Unit,
    onSpeakText: (String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SectionHeader(
                title = strings.pick("AI Assistant & Data Lab", "AI సహాయకుడు & డేటా ల్యాబ్"),
                subtitle = strings.pick("Grounded Gemini chat, voice input & statistical engine", "Gemini వాయిస్ చాట్ & గణాంక విశ్లేషణ")
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                    icon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) }
                ) { Text(strings.pick("Gemini Chat", "Gemini చాట్")) }
                SegmentedButton(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                    icon = { Icon(Icons.Rounded.Science, contentDescription = null, modifier = Modifier.size(16.dp)) }
                ) { Text(strings.pick("Data Science", "డేటా సైన్స్")) }
            }
        }

        if (selectedTab == 0) {
            GeminiAssistantPane(
                messages = messages,
                streamingText = streamingText,
                busy = chatBusy,
                error = chatError,
                strings = strings,
                onSend = onSendChat,
                onSpeak = onSpeakText
            )
        } else {
            DataScienceLabPane(snapshot = snapshot, strings = strings)
        }
    }
}

@Composable
private fun GeminiAssistantPane(
    messages: List<ChatBubble>,
    streamingText: String?,
    busy: Boolean,
    error: String?,
    strings: BilingualStrings,
    onSend: (String) -> Unit,
    onSpeak: (String) -> Unit
) {
    val context = LocalContext.current
    var input by remember { mutableStateOf("") }

    val speechLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!spoken.isNullOrBlank()) {
            input = spoken
        }
    }

    val launchVoice: () -> Unit = {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (strings.isTelugu) "te-IN" else "en-IN")
            putExtra(RecognizerIntent.EXTRA_PROMPT, if (strings.isTelugu) "మీ ప్రశ్నను మాట్లాడండి…" else "Speak your market question…")
        }
        try {
            speechLauncher.launch(intent)
        } catch (_: Exception) {
            input = ""
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchVoice()
    }

    val quickPrompts = if (strings.isTelugu) {
        listOf("ఏ జిల్లాలో ధర ఎక్కువ?", "7 రోజుల అంచనా వివరించండి", "వర్షపాతం ధర సంబంధం ఏమిటి?")
    } else {
        listOf("Which AP district has highest price?", "Explain the 7-day forecast", "How does rainfall correlate with price?")
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (msg.fromUser) Arrangement.End else Arrangement.Start
                ) {
                    Surface(
                        color = if (msg.fromUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        contentColor = if (msg.fromUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        shape = RoundedCornerShape(18.dp),
                        tonalElevation = if (msg.fromUser) 0.dp else 1.dp,
                        modifier = Modifier.padding(
                            start = if (msg.fromUser) 44.dp else 0.dp,
                            end = if (msg.fromUser) 0.dp else 32.dp
                        )
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(msg.text, style = MaterialTheme.typography.bodyMedium)
                            if (!msg.fromUser) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    IconButton(onClick = { onSpeak(msg.text) }) {
                                        Icon(
                                            Icons.Rounded.VolumeUp,
                                            contentDescription = "Listen to answer",
                                            modifier = Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (busy) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.padding(end = 32.dp)
                    ) {
                        if (streamingText.isNullOrBlank()) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Text("Gemini is analyzing live data…", style = MaterialTheme.typography.bodySmall)
                            }
                        } else {
                            Text(streamingText, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(12.dp))
                        }
                    }
                }
            }
            if (!error.isNullOrBlank()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(error, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
                    }
                }
            }
        }

        // Quick prompt chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            quickPrompts.forEach { q ->
                AssistChip(
                    onClick = { onSend(q) },
                    enabled = !busy,
                    label = { Text(q, style = MaterialTheme.typography.bodySmall) }
                )
            }
        }

        // Composer bar with Mic + Send
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(
                onClick = {
                    val granted = ContextCompat.checkSelfPermission(
                        context, Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (granted) launchVoice() else permLauncher.launch(Manifest.permission.RECORD_AUDIO)
                },
                colors = IconButtonDefaults.filledTonalIconButtonColors(),
                modifier = Modifier.testTag("voice_mic_button")
            ) {
                Icon(Icons.Rounded.Mic, contentDescription = "Voice input")
            }

            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = {
                    Text(
                        strings.pick("Ask about prices, weather, forecast…", "ధరలు, వాతావరణం గురించి అడగండి…"),
                        style = MaterialTheme.typography.bodyMedium
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("chat_input_field"),
                maxLines = 2,
                shape = RoundedCornerShape(24.dp)
            )

            IconButton(
                onClick = {
                    if (input.isNotBlank()) {
                        onSend(input)
                        input = ""
                    }
                },
                enabled = !busy && input.isNotBlank(),
                colors = IconButtonDefaults.filledIconButtonColors(),
                modifier = Modifier.testTag("chat_send_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send question")
            }
        }
    }
}

@Composable
private fun DataScienceLabPane(
    snapshot: MarketAnalyticsSnapshot,
    strings: BilingualStrings
) {
    val st = snapshot.stats
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            AgriCard {
                Text(strings.pick("Descriptive Statistics (n=${st.count})", "గణాంక విశ్లేషణ (n=${st.count})"), style = MaterialTheme.typography.titleMedium)
                Text("${snapshot.crop.name} • ${snapshot.district.name} • Source: ${snapshot.latestPoint?.source}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                StatRow("Mean", "₹${"%.0f".format(st.mean)}", "Median", "₹${"%.0f".format(st.median)}")
                StatRow("Std Dev", "₹${"%.0f".format(st.stdDev)}", "CV (%)", "${"%.1f".format(st.coeffOfVariationPct)}%")
                StatRow("IQR", "₹${"%.0f".format(st.iqr)}", "Skewness", "${"%.2f".format(st.skewness)}")
                StatRow("Min", "₹${"%.0f".format(st.min)}", "Max", "₹${"%.0f".format(st.max)}")
            }
        }

        item {
            AgriCard {
                Text(strings.pick("Correlation Matrix (Pearson r)", "సహసంబంధ విశ్లేషణ (Pearson r)"), style = MaterialTheme.typography.titleMedium)
                Text("Correlation measures linear association — never causation.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                CorrBar("Price ↔ Arrivals", snapshot.priceArrivalReg.pearsonR)
                CorrBar("Price ↔ Rainfall", snapshot.priceRainReg.pearsonR)
                CorrBar("Price ↔ Temperature", snapshot.priceTempReg.pearsonR)
            }
        }

        item {
            AgriCard {
                Text(strings.pick("Linear Regression: Price vs Arrivals", "రేఖీయ ప్రతిగమనం: ధర vs ఆగమనాలు"), style = MaterialTheme.typography.titleMedium)
                RegressionScatterChart(
                    xs = snapshot.series.map { it.arrivalsTonnes },
                    ys = snapshot.series.map { it.modalPrice },
                    regression = snapshot.priceArrivalReg,
                    xLabel = "Arrivals (t)",
                    yLabel = "Price (₹/q)"
                )
            }
        }

        item {
            AgriCard {
                Text(strings.pick("Linear Regression: Price vs Rainfall", "రేఖీయ ప్రతిగమనం: ధర vs వర్షపాతం"), style = MaterialTheme.typography.titleMedium)
                RegressionScatterChart(
                    xs = snapshot.series.map { it.rainfallMm },
                    ys = snapshot.series.map { it.modalPrice },
                    regression = snapshot.priceRainReg,
                    xLabel = "Rainfall (mm)",
                    yLabel = "Price (₹/q)"
                )
            }
        }
    }
}

@Composable
private fun StatRow(l1: String, v1: String, l2: String, v2: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(modifier = Modifier.weight(1f)) {
            Text(l1, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(v1, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(l2, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(v2, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun CorrBar(label: String, r: Double) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Surface(
            color = if (r >= 0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.tertiaryContainer,
            shape = RoundedCornerShape(50.dp)
        ) {
            Text(
                "r = ${"%+.2f".format(r)}",
                style = MaterialTheme.typography.labelMedium,
                color = if (r >= 0) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}
