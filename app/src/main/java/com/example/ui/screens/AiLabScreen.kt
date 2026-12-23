package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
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
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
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
import com.example.data.AdvancedAnalyticsEngine
import com.example.data.AiReasoningMode
import com.example.data.ChatChartType
import com.example.data.KccQueryRecord
import com.example.data.PowerBiExportScope
import com.example.data.QuantAnalyticsSnapshot
import com.example.ui.ChatBubble
import com.example.ui.KccUiState
import com.example.ui.MarketAnalyticsSnapshot
import com.example.ui.components.AgriCard
import com.example.ui.components.ChatPlotCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill

@Composable
fun AiLabScreen(
    snapshot: MarketAnalyticsSnapshot,
    quantAnalytics: QuantAnalyticsSnapshot = remember(snapshot.series) { AdvancedAnalyticsEngine.compute(snapshot.series) },
    exportingPowerBi: Boolean = false,
    pushingPowerBi: Boolean = false,
    messages: List<ChatBubble>,
    streamingText: String?,
    chatBusy: Boolean,
    chatError: String?,
    kccState: KccUiState = KccUiState.MissingKey,
    aiReasoningMode: AiReasoningMode = AiReasoningMode.AUTO_VISUAL,
    strings: BilingualStrings,
    onSendChat: (String) -> Unit,
    onSetReasoningMode: (AiReasoningMode) -> Unit = {},
    onGeneratePlot: (ChatChartType) -> Unit = {},
    onGenerateAllPlots: () -> Unit = {},
    onSwitchChartType: (Long, Int, ChatChartType) -> Unit = { _, _, _ -> },
    onRefreshKcc: () -> Unit = {},
    onExportPowerBiZip: (Uri, PowerBiExportScope) -> Unit = { _, _ -> },
    onPushPowerBiTick: (String) -> Unit = {},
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
                subtitle = strings.pick("Gemini chat, AI Tools (Grader, Advisor, Coach), data lab & KCC", "Gemini చాట్, AI టూల్స్, డేటా ల్యాబ్ & KCC")
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(0, 4),
                    icon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp)) }
                ) { Text(strings.pick("Chat", "చాట్"), maxLines = 1, style = MaterialTheme.typography.labelSmall) }
                SegmentedButton(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(1, 4),
                    icon = { Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(14.dp)) },
                    modifier = Modifier.testTag("ai_lab_tab_tools")
                ) { Text(strings.pick("AI Tools", "టూల్స్"), maxLines = 1, style = MaterialTheme.typography.labelSmall) }
                SegmentedButton(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    shape = SegmentedButtonDefaults.itemShape(2, 4),
                    icon = { Icon(Icons.Rounded.Science, contentDescription = null, modifier = Modifier.size(14.dp)) }
                ) { Text(strings.pick("Data", "డేటా"), maxLines = 1, style = MaterialTheme.typography.labelSmall) }
                SegmentedButton(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    shape = SegmentedButtonDefaults.itemShape(3, 4),
                    icon = { Icon(Icons.Rounded.SupportAgent, contentDescription = null, modifier = Modifier.size(14.dp)) },
                    modifier = Modifier.testTag("ai_lab_tab_kcc")
                ) { Text(strings.pick("KCC", "KCC"), maxLines = 1, style = MaterialTheme.typography.labelSmall) }
            }
        }

        when (selectedTab) {
            0 -> GeminiAssistantPane(
                messages = messages,
                streamingText = streamingText,
                busy = chatBusy,
                error = chatError,
                reasoningMode = aiReasoningMode,
                strings = strings,
                onSend = onSendChat,
                onSetReasoningMode = onSetReasoningMode,
                onGeneratePlot = onGeneratePlot,
                onGenerateAllPlots = onGenerateAllPlots,
                onSwitchChartType = onSwitchChartType,
                onSpeak = onSpeakText
            )
            1 -> AiToolsPane(
                snapshot = snapshot,
                quant = quantAnalytics,
                strings = strings,
                onSpeakText = onSpeakText
            )
            2 -> AnalyticsPowerBiPane(
                snapshot = snapshot,
                quant = quantAnalytics,
                exportingPowerBi = exportingPowerBi,
                pushingPowerBi = pushingPowerBi,
                strings = strings,
                onExportPowerBiZip = onExportPowerBiZip,
                onPushPowerBiTick = onPushPowerBiTick
            )
            else -> KccLivePane(
                snapshot = snapshot,
                kccState = kccState,
                strings = strings,
                onRefresh = onRefreshKcc,
                onSpeak = onSpeakText
            )
        }
    }
}

@Composable
private fun GeminiAssistantPane(
    messages: List<ChatBubble>,
    streamingText: String?,
    busy: Boolean,
    error: String?,
    reasoningMode: AiReasoningMode,
    strings: BilingualStrings,
    onSend: (String) -> Unit,
    onSetReasoningMode: (AiReasoningMode) -> Unit,
    onGeneratePlot: (ChatChartType) -> Unit,
    onGenerateAllPlots: () -> Unit,
    onSwitchChartType: (Long, Int, ChatChartType) -> Unit,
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
        listOf("అన్ని చార్ట్లు చూపించు", "వచ్చే ఏడాది ఏ పంట వేయాలి?", "బార్ చార్ట్: జిల్లాల పోలిక", "లైన్ ప్లాట్: 5 ఏళ్ల ట్రెండ్")
    } else {
        listOf("Show all plots for this crop", "Bar chart comparing districts", "Scatter plot: rain & arrivals", "Radar scorecard & forecast")
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Real Gemini NLP Reasoning Mode Selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AiReasoningMode.entries.forEach { mode ->
                FilterChip(
                    selected = reasoningMode == mode,
                    onClick = { onSetReasoningMode(mode) },
                    label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("ai_mode_${mode.name.lowercase()}")
                )
            }
            Text(
                reasoningMode.modelLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = if (msg.fromUser) Alignment.End else Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = if (msg.fromUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        contentColor = if (msg.fromUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        shape = RoundedCornerShape(18.dp),
                        tonalElevation = if (msg.fromUser) 0.dp else 1.dp,
                        modifier = Modifier.padding(
                            start = if (msg.fromUser) 44.dp else 0.dp,
                            end = if (msg.fromUser) 0.dp else 18.dp
                        )
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (!msg.fromUser && !msg.modelBadge.isNullOrBlank()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(50.dp)
                                ) {
                                    Text(
                                        msg.modelBadge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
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

                    // Render all inline interactive charts attached to this assistant message
                    if (!msg.fromUser && msg.charts.isNotEmpty()) {
                        msg.charts.forEachIndexed { idx, spec ->
                            ChatPlotCard(
                                spec = spec,
                                onSwitchType = { nextType -> onSwitchChartType(msg.id, idx, nextType) }
                            )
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
                                Text("${reasoningMode.badge} is generating answer & plots…", style = MaterialTheme.typography.bodySmall)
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

        // Instant Visual Plot Palette (All 9 Plots + All-Plots Showcase)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AssistChip(
                onClick = onGenerateAllPlots,
                leadingIcon = { Icon(Icons.Rounded.BarChart, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text(strings.pick("All 9 Plots", "అన్ని 9 ప్లాట్లు"), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold) },
                modifier = Modifier.testTag("chat_all_plots_button")
            )
            ChatChartType.entries.forEach { plotType ->
                AssistChip(
                    onClick = { onGeneratePlot(plotType) },
                    label = { Text(plotType.shortLabel, style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("chat_plot_${plotType.name.lowercase()}")
                )
            }
        }

        // Quick NLP prompt chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 2.dp),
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
private fun KccLivePane(
    snapshot: MarketAnalyticsSnapshot,
    kccState: KccUiState,
    strings: BilingualStrings,
    onRefresh: () -> Unit,
    onSpeak: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "kcc_header_card") {
            AgriCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            strings.pick("Kisan Call Centre Live Logs", "కిసాన్ కాల్ సెంటర్ లైవ్ ప్రశ్నలు"),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            "data.gov.in • ${snapshot.state.displayName} (KCC Advisory Feed)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.testTag("refresh_kcc_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh KCC logs")
                    }
                }
                Text(
                    "Note: This data.gov.in endpoint provides real farmer advisory Q&A logs (crops, pests, schemes & expert answers), not daily mandi prices.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        when (kccState) {
            KccUiState.MissingKey -> {
                item(key = "kcc_missing_key") {
                    AgriCard(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)) {
                        Text("DATA_GOV_API_KEY required", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "Add your data.gov.in API key under the key name DATA_GOV_API_KEY in the AI Studio Secrets panel, then rebuild and tap refresh to load live KCC advisory logs and AGMARKNET prices.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
            KccUiState.Idle -> {
                item(key = "kcc_idle") {
                    Button(onClick = onRefresh, modifier = Modifier.fillMaxWidth()) {
                        Text(strings.pick("Load Live KCC Logs", "లైవ్ KCC లాగ్స్ లోడ్ చేయండి"))
                    }
                }
            }
            KccUiState.Loading -> {
                item(key = "kcc_loading") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("Fetching data.gov.in KCC feed…", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            is KccUiState.Error -> {
                item(key = "kcc_error") {
                    AgriCard(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)) {
                        Text(kccState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                        Button(onClick = onRefresh) { Text("Retry") }
                    }
                }
            }
            is KccUiState.Success -> {
                val filtered = kccState.records.filter { rec ->
                    val q = query.trim()
                    q.isEmpty() || rec.crop.contains(q, true) ||
                        rec.district.contains(q, true) ||
                        rec.queryText.contains(q, true) ||
                        rec.answer.contains(q, true)
                }
                item(key = "kcc_search") {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Filter by district, crop, or keyword…") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (filtered.isEmpty()) {
                    item(key = "kcc_empty") {
                        Text(
                            "No matching KCC logs found for \"${query.ifBlank { kccState.stateName }}\".",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { rec ->
                        KccRecordCard(rec, onSpeak)
                    }
                }
            }
        }
    }
}

@Composable
private fun KccRecordCard(rec: KccQueryRecord, onSpeak: (String) -> Unit) {
    AgriCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                StatusPill(
                    text = rec.crop,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    "${rec.district}${if (rec.queryType.isNotBlank()) " • ${rec.queryType}" else ""}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (rec.answer.isNotBlank()) {
                IconButton(onClick = { onSpeak("${rec.queryText}. ${rec.answer}") }) {
                    Icon(Icons.Rounded.VolumeUp, contentDescription = "Read answer aloud", modifier = Modifier.size(18.dp))
                }
            }
        }
        if (rec.queryText.isNotBlank()) {
            Text(rec.queryText, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        }
        if (rec.answer.isNotBlank()) {
            Text(rec.answer, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (rec.createdOn.isNotBlank()) {
            Text(rec.createdOn, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
        }
    }
}
