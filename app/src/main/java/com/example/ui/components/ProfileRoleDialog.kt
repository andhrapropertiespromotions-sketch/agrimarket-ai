package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.BilingualStrings
import com.example.data.AgmarknetFetchBatch
import com.example.data.FarmerExplanation
import com.example.data.ProduceEnquiry
import com.example.data.UserProfile
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProfileRoleDialog(
    userEmail: String,
    profile: UserProfile?,
    isAdminClaim: Boolean,
    defaultDistrict: String,
    defaultCrop: String,
    languageCode: String,
    lastRefreshMs: Long?,
    lastFetchMeta: AgmarknetFetchBatch?,
    enquiries: List<ProduceEnquiry>,
    forecastExplanation: FarmerExplanation,
    strings: BilingualStrings,
    onSaveProfile: (name: String, role: String, district: String, contactRef: String, lang: String) -> Unit,
    onAddEnquiry: (crop: String, district: String, counterparty: String, qtyQ: Double, price: Double, notes: String) -> Unit,
    onAdvanceEnquiryStatus: (enquiryId: String, nextStatus: String) -> Unit,
    onDismiss: () -> Unit
) {
    var displayName by remember(profile?.id) {
        mutableStateOf(profile?.displayName?.ifBlank { userEmail.substringBefore("@") } ?: userEmail.substringBefore("@"))
    }
    var selectedRole by remember(profile?.id) {
        mutableStateOf(profile?.role?.takeIf { it == "farmer" || it == "buyer" } ?: "farmer")
    }
    var district by remember(profile?.id, defaultDistrict) {
        mutableStateOf(profile?.district?.ifBlank { defaultDistrict } ?: defaultDistrict)
    }
    var contactRef by remember(profile?.id) { mutableStateOf(profile?.contactRef.orEmpty()) }

    var showNewEnquiry by remember { mutableStateOf(false) }
    var enqCounterparty by remember { mutableStateOf("") }
    var enqQty by remember { mutableStateOf("20") }
    var enqPrice by remember { mutableStateOf("") }

    val refreshLabel = remember(lastRefreshMs, lastFetchMeta) {
        if (lastRefreshMs != null) {
            val fmt = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US)
            val src = if (lastFetchMeta?.fromCache == true) "cached" else "live"
            val rows = lastFetchMeta?.records?.size ?: 0
            "AGMARKNET: ${fmt.format(Date(lastRefreshMs))} ($rows rows, $src)"
        } else {
            strings.livePendingConfig
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(strings.profileRoleTitle, style = MaterialTheme.typography.titleMedium)
                if (isAdminClaim) {
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        Icons.Rounded.VerifiedUser,
                        contentDescription = strings.roleAdminVerified,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "Verification: ${(profile?.verificationStatus ?: "unverified").uppercase(Locale.US)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (isAdminClaim) {
                            Text(
                                strings.roleAdminVerified,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Text(refreshLabel, style = MaterialTheme.typography.bodySmall)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedRole == "farmer",
                        onClick = { selectedRole = "farmer" },
                        label = { Text(strings.roleFarmer) },
                        modifier = Modifier.testTag("role_chip_farmer")
                    )
                    FilterChip(
                        selected = selectedRole == "buyer",
                        onClick = { selectedRole = "buyer" },
                        label = { Text(strings.roleBuyer) },
                        modifier = Modifier.testTag("role_chip_buyer")
                    )
                }

                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text(strings.pick("Display Name", "పేరు")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("profile_name_input")
                )
                OutlinedTextField(
                    value = district,
                    onValueChange = { district = it },
                    label = { Text(strings.pick("District", "జిల్లా")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = contactRef,
                    onValueChange = { contactRef = it },
                    label = { Text(strings.pick("Contact / Licence Ref (optional)", "ఫోన్ / లైసెన్స్ నంబర్")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        if (displayName.trim().length >= 2) {
                            onSaveProfile(displayName.trim(), selectedRole, district.trim(), contactRef.trim(), languageCode)
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("save_profile_button")
                ) {
                    Text(strings.saveProfile)
                }

                HorizontalDivider()
                Text(
                    if (strings.isTelugu) forecastExplanation.headlineTe else forecastExplanation.headlineEn,
                    style = MaterialTheme.typography.labelLarge
                )
                val bullets = if (strings.isTelugu) forecastExplanation.bulletsTe else forecastExplanation.bulletsEn
                bullets.take(2).forEach { b ->
                    Text("• $b", style = MaterialTheme.typography.bodySmall)
                }
                Text(
                    if (strings.isTelugu) forecastExplanation.correlationNoticeTe else forecastExplanation.correlationNoticeEn,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${strings.enquiriesTitle} (${enquiries.size})", style = MaterialTheme.typography.labelLarge)
                    TextButton(onClick = { showNewEnquiry = !showNewEnquiry }) {
                        Text(if (showNewEnquiry) strings.pick("Cancel", "రద్దు") else strings.addEnquiry)
                    }
                }
                if (showNewEnquiry) {
                    OutlinedTextField(
                        value = enqCounterparty,
                        onValueChange = { enqCounterparty = it },
                        label = { Text(strings.pick("Buyer / Farmer Name", "కొనుగోలుదారు / రైతు పేరు")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = enqQty,
                            onValueChange = { enqQty = it },
                            label = { Text("Qty (q)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = enqPrice,
                            onValueChange = { enqPrice = it },
                            label = { Text("₹/q") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            val qty = enqQty.toDoubleOrNull() ?: 0.0
                            val price = enqPrice.toDoubleOrNull() ?: 0.0
                            if (enqCounterparty.trim().length >= 2 && qty > 0.0 && price > 0.0) {
                                onAddEnquiry(defaultCrop, district, enqCounterparty.trim(), qty, price, "")
                                enqCounterparty = ""
                                enqPrice = ""
                                showNewEnquiry = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(strings.pick("Record Enquiry", "విచారణ నమోదు చేయండి"))
                    }
                }
                enquiries.take(4).forEach { e ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${e.listingCrop} • ${e.counterpartyName}", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    "${e.quantityQuintals} q @ ₹${"%.0f".format(e.offeredPricePerQuintal)}/q • ${e.status}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (e.status == "pending") {
                                AssistChip(
                                    onClick = { onAdvanceEnquiryStatus(e.id, "accepted") },
                                    label = { Text("Accept") }
                                )
                            } else if (e.status == "accepted") {
                                AssistChip(
                                    onClick = { onAdvanceEnquiryStatus(e.id, "completed") },
                                    label = { Text("Complete") }
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.pick("Close", "మూసివేయి"))
            }
        }
    )
}
