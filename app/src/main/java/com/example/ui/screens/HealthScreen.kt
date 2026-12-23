package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Biotech
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.BilingualStrings
import com.example.data.AgriReferenceData
import com.example.data.AnalyticsEngine
import com.example.data.ApDistrict
import com.example.data.CommodityInfo
import com.example.data.LeafDiagnosisResult
import androidx.compose.runtime.LaunchedEffect
import com.example.data.ScannedSoilValues
import com.example.data.SoilReport
import com.example.ui.AiTaskState
import com.example.ui.WeatherUiState
import com.example.ui.components.AgriCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill

@Composable
fun HealthScreen(
    selectedCrop: CommodityInfo,
    selectedDistrict: ApDistrict = AgriReferenceData.districts.first(),
    latestPrice: Double = selectedCrop.baseModalPrice,
    weatherState: WeatherUiState = WeatherUiState.Loading,
    soilReports: List<SoilReport>,
    diagnosisState: AiTaskState<LeafDiagnosisResult>,
    soilScanState: AiTaskState<ScannedSoilValues> = AiTaskState.Idle,
    strings: BilingualStrings,
    onAnalyzeLeaf: (Bitmap) -> Unit,
    onResetDiagnosis: () -> Unit,
    onScanSoilCard: (Bitmap) -> Unit = {},
    onResetSoilScan: () -> Unit = {},
    onSaveSoilReport: (String, String, Double, Double, Double, Double, Double, Double, String) -> Unit,
    onDeleteSoilReport: (String) -> Unit,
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
                title = strings.pick("Crop Health & Soil", "పంట ఆరోగ్యం & మట్టి పరీక్ష"),
                subtitle = strings.pick("Leaf vision screening correlated with Soil Health Card", "ఆకు చిత్ర విశ్లేషణ & మట్టి ఆరోగ్య కార్డు")
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(0, 3),
                    icon = { Icon(Icons.Rounded.Eco, contentDescription = null, modifier = Modifier.size(16.dp)) }
                ) { Text(strings.pick("Leaf AI", "ఆకు AI"), maxLines = 1) }
                SegmentedButton(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(1, 3),
                    icon = { Icon(Icons.Rounded.Biotech, contentDescription = null, modifier = Modifier.size(16.dp)) }
                ) { Text(strings.pick("Soil Card", "మట్టి కార్డు"), maxLines = 1) }
                SegmentedButton(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    shape = SegmentedButtonDefaults.itemShape(2, 3),
                    icon = { Icon(Icons.Rounded.Build, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("health_tab_tools")
                ) { Text(strings.pick("Tools", "సాధనాలు"), maxLines = 1) }
            }
        }

        when (selectedTab) {
            0 -> LeafScanPane(
                selectedCrop = selectedCrop,
                diagnosisState = diagnosisState,
                latestSoil = soilReports.firstOrNull { it.crop.equals(selectedCrop.name, true) },
                strings = strings,
                onAnalyzeLeaf = onAnalyzeLeaf,
                onResetDiagnosis = onResetDiagnosis,
                onSpeakText = onSpeakText
            )
            1 -> SoilCardPane(
                selectedCrop = selectedCrop,
                soilReports = soilReports,
                soilScanState = soilScanState,
                strings = strings,
                onScanSoilCard = onScanSoilCard,
                onResetSoilScan = onResetSoilScan,
                onSaveSoilReport = onSaveSoilReport,
                onDeleteSoilReport = onDeleteSoilReport
            )
            else -> SmartToolsPane(
                selectedCrop = selectedCrop,
                selectedDistrict = selectedDistrict,
                latestSoil = soilReports.firstOrNull { it.crop.equals(selectedCrop.name, true) },
                latestPrice = latestPrice,
                weatherState = weatherState,
                strings = strings,
                onSpeakText = onSpeakText
            )
        }
    }
}

@Composable
private fun LeafScanPane(
    selectedCrop: CommodityInfo,
    diagnosisState: AiTaskState<LeafDiagnosisResult>,
    latestSoil: SoilReport?,
    strings: BilingualStrings,
    onAnalyzeLeaf: (Bitmap) -> Unit,
    onResetDiagnosis: () -> Unit,
    onSpeakText: (String) -> Unit
) {
    val context = LocalContext.current
    var pickedBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val bmp = try {
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            } catch (_: Exception) {
                null
            }
            if (bmp != null) {
                pickedBitmap = bmp
                onResetDiagnosis()
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(145.dp)
                    .clip(RoundedCornerShape(22.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_crop_health_banner_1798045827025),
                    contentDescription = "Healthy tomato leaves macro view",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC0A2215))))
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp)
                ) {
                    Text(
                        strings.pick("Screening Crop: ${selectedCrop.name}", "పంట: ${selectedCrop.teluguName}"),
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                    Text(
                        if (latestSoil != null) "Correlating with Soil Card dated ${latestSoil.testDate}"
                        else "Add a Soil Card for nutrient correlation.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
            }
        }

        item {
            AgriCard {
                Text(strings.pick("Select Leaf Photo", "ఆకు ఫోటోను ఎంచుకోండి"), style = MaterialTheme.typography.titleMedium)
                Text(
                    strings.pick(
                        "Uses Android Photo Picker (zero storage permission required). Photos below 70% confidence are flagged uncertain.",
                        "ఫోటో పికర్ ద్వారా సురక్షితంగా ఫోటో ఎంచుకోండి. 70% లోపు విశ్వసనీయత ఉన్న ఫలితాలను అనిశ్చితంగా సూచిస్తాము."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                pickedBitmap?.let { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Selected crop leaf photo",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .clip(RoundedCornerShape(16.dp)),
                        contentScale = ContentScale.Crop
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pick_leaf_photo_button")
                    ) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.pick("Choose Photo", "ఫోటో ఎంచుకో"))
                    }
                    Button(
                        onClick = { pickedBitmap?.let(onAnalyzeLeaf) },
                        enabled = pickedBitmap != null && diagnosisState !is AiTaskState.Loading,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("analyze_leaf_button")
                    ) {
                        Text(strings.pick("Analyze with AI", "AI విశ్లేషణ"))
                    }
                }
            }
        }

        item {
            when (diagnosisState) {
                AiTaskState.Idle -> Unit
                AiTaskState.Loading, is AiTaskState.Streaming -> {
                    AgriCard {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text("Screening leaf with Gemini Vision…", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                is AiTaskState.Error -> {
                    AgriCard(containerColor = MaterialTheme.colorScheme.errorContainer) {
                        Text(diagnosisState.message, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                is AiTaskState.Success -> {
                    val res = diagnosisState.data
                    val pillBg = if (res.uncertain) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.primaryContainer
                    val pillFg = if (res.uncertain) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onPrimaryContainer
                    AgriCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(res.condition, style = MaterialTheme.typography.titleLarge)
                                Text(
                                    "Confidence: ${"%.0f".format(res.confidence * 100)}% • Severity: ${res.severity}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = {
                                onSpeakText("${res.condition}. ${res.soilCorrelation}. ${res.recommendedActions.joinToString(". ")}")
                            }) {
                                Icon(Icons.Rounded.VolumeUp, contentDescription = "Read diagnosis aloud")
                            }
                        }
                        StatusPill(
                            text = if (res.uncertain) "UNCERTAIN — RETAKE / ASK OFFICER" else "SCREENING COMPLETE",
                            containerColor = pillBg,
                            contentColor = pillFg
                        )
                        if (res.visualIndicators.isNotEmpty()) {
                            Text("Visual Indicators", style = MaterialTheme.typography.labelLarge)
                            res.visualIndicators.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                        }
                        if (res.soilCorrelation.isNotBlank()) {
                            Text("Soil & Moisture Correlation", style = MaterialTheme.typography.labelLarge)
                            Text(res.soilCorrelation, style = MaterialTheme.typography.bodySmall)
                        }
                        if (res.recommendedActions.isNotEmpty()) {
                            Text("Recommended Next Steps", style = MaterialTheme.typography.labelLarge)
                            res.recommendedActions.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                        }
                        Text(res.disclaimer, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                    }
                }
            }
        }
    }
}

@Composable
private fun SoilCardPane(
    selectedCrop: CommodityInfo,
    soilReports: List<SoilReport>,
    soilScanState: AiTaskState<ScannedSoilValues>,
    strings: BilingualStrings,
    onScanSoilCard: (Bitmap) -> Unit,
    onResetSoilScan: () -> Unit,
    onSaveSoilReport: (String, String, Double, Double, Double, Double, Double, Double, String) -> Unit,
    onDeleteSoilReport: (String) -> Unit
) {
    val context = LocalContext.current
    var testDate by remember { mutableStateOf(AgriReferenceData.todayIso()) }
    var nStr by remember { mutableStateOf("210") }
    var pStr by remember { mutableStateOf("18") }
    var kStr by remember { mutableStateOf("195") }
    var phStr by remember { mutableStateOf("6.5") }
    var ecStr by remember { mutableStateOf("0.9") }
    var moistStr by remember { mutableStateOf("55") }
    var notes by remember { mutableStateOf("") }

    val soilCardPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val bmp = try {
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            } catch (_: Exception) {
                null
            }
            if (bmp != null) {
                onResetSoilScan()
                onScanSoilCard(bmp)
            }
        }
    }

    LaunchedEffect(soilScanState) {
        if (soilScanState is AiTaskState.Success) {
            val v = soilScanState.data
            if (v.testDate.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) testDate = v.testDate
            if (v.nitrogen >= 0.0) nStr = "%.1f".format(v.nitrogen)
            if (v.phosphorus >= 0.0) pStr = "%.1f".format(v.phosphorus)
            if (v.potassium >= 0.0) kStr = "%.1f".format(v.potassium)
            if (v.ph in 0.0..14.0) phStr = "%.1f".format(v.ph)
            if (v.ec >= 0.0) ecStr = "%.2f".format(v.ec)
            if (v.moisturePct in 0.0..100.0) moistStr = "%.0f".format(v.moisturePct)
            if (v.notes.isNotBlank()) notes = v.notes.take(180)
        }
    }

    val evaluation = remember(selectedCrop, testDate, nStr, pStr, kStr, phStr, ecStr, moistStr) {
        AnalyticsEngine.evaluateSoilReport(
            crop = selectedCrop,
            nitrogen = nStr.toDoubleOrNull() ?: 0.0,
            phosphorus = pStr.toDoubleOrNull() ?: 0.0,
            potassium = kStr.toDoubleOrNull() ?: 0.0,
            ph = phStr.toDoubleOrNull() ?: 7.0,
            ec = ecStr.toDoubleOrNull() ?: 0.5,
            moisturePct = moistStr.toDoubleOrNull() ?: 50.0,
            testDateIso = testDate
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            AgriCard {
                Text(strings.pick("Enter Soil Health Card (${selectedCrop.name})", "మట్టి ఆరోగ్య కార్డు వివరాలు (${selectedCrop.teluguName})"), style = MaterialTheme.typography.titleMedium)
                OutlinedButton(
                    onClick = {
                        soilCardPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    enabled = soilScanState !is AiTaskState.Loading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("scan_soil_card_button")
                ) {
                    if (soilScanState is AiTaskState.Loading) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Reading Soil Card with Gemini…")
                    } else {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.pick("Scan Soil Card Photo (AI OCR)", "మట్టి కార్డు ఫోటో స్కాన్ (AI)"))
                    }
                }
                when (soilScanState) {
                    is AiTaskState.Success -> {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "Extracted (conf ${"%.0f".format(soilScanState.data.confidence * 100)}%). Review and verify every number below before saving.",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                    is AiTaskState.Error -> {
                        Text(soilScanState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                    else -> Unit
                }
                OutlinedTextField(value = testDate, onValueChange = { testDate = it }, label = { Text("Test Date (yyyy-MM-dd)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = nStr, onValueChange = { nStr = it }, label = { Text("N kg/ha") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = pStr, onValueChange = { pStr = it }, label = { Text("P kg/ha") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = kStr, onValueChange = { kStr = it }, label = { Text("K kg/ha") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), singleLine = true)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = phStr, onValueChange = { phStr = it }, label = { Text("pH") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = ecStr, onValueChange = { ecStr = it }, label = { Text("EC dS/m") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = moistStr, onValueChange = { moistStr = it }, label = { Text("Moist %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), singleLine = true)
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Irrigation / fertilizer note") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Button(
                    onClick = {
                        if (testDate.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) {
                            onSaveSoilReport(
                                selectedCrop.name, testDate,
                                nStr.toDoubleOrNull() ?: 0.0,
                                pStr.toDoubleOrNull() ?: 0.0,
                                kStr.toDoubleOrNull() ?: 0.0,
                                (phStr.toDoubleOrNull() ?: 7.0).coerceIn(0.0, 14.0),
                                ecStr.toDoubleOrNull() ?: 0.5,
                                (moistStr.toDoubleOrNull() ?: 50.0).coerceIn(0.0, 100.0),
                                notes
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_soil_report_button")
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.pick("Save Soil Report", "మట్టి రిపోర్ట్ సేవ్ చేయండి"))
                }
            }
        }

        item {
            AgriCard {
                Text("Indicative Rule-Engine Evaluation", style = MaterialTheme.typography.titleMedium)
                if (evaluation.retestRecommended) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                            Text(
                                "Report is ${evaluation.ageDays} days old (>2 years). Re-testing is strongly recommended.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                }
                evaluation.findings.forEach { f ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${f.parameter}: ${"%.1f".format(f.measured)}", style = MaterialTheme.typography.titleSmall)
                            Text("Target ${f.rangeLabel} • ${f.note}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StatusPill(
                            text = f.status,
                            containerColor = when (f.status) {
                                "OPTIMAL" -> MaterialTheme.colorScheme.primaryContainer
                                "LOW" -> MaterialTheme.colorScheme.secondaryContainer
                                else -> MaterialTheme.colorScheme.tertiaryContainer
                            },
                            contentColor = when (f.status) {
                                "OPTIMAL" -> MaterialTheme.colorScheme.onPrimaryContainer
                                "LOW" -> MaterialTheme.colorScheme.onSecondaryContainer
                                else -> MaterialTheme.colorScheme.onTertiaryContainer
                            }
                        )
                    }
                    HorizontalDivider()
                }
            }
        }

        if (soilReports.isNotEmpty()) {
            item {
                Text("Saved Soil Reports (${soilReports.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            items(soilReports, key = { it.id }) { rep ->
                AgriCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${rep.crop} • ${rep.testDate}", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "N ${"%.0f".format(rep.nitrogen)} • P ${"%.0f".format(rep.phosphorus)} • K ${"%.0f".format(rep.potassium)} • pH ${"%.1f".format(rep.ph)} • Moist ${"%.0f".format(rep.moisturePct)}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onDeleteSoilReport(rep.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete soil report")
                        }
                    }
                }
            }
        }
    }
}
