package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.DDeliveryViewModel
import com.example.ui.components.*
import com.example.ui.theme.*

@Composable
fun VerifyScreen(vm: DDeliveryViewModel) {
    val outcome by vm.lastVerifyOutcome.collectAsStateWithLifecycle()
    val logs by vm.verificationLogs.collectAsStateWithLifecycle()

    var codeInput by remember { mutableStateOf("") }
    var locationInput by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("D Delivery Verify", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "verify.ddelivery.co.zw • Shopkeepers do NOT need an account to verify parcel collection.",
                    style = MaterialTheme.typography.bodySmall,
                    color = CharcoalMuted
                )
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = PureSurface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(
                        "Verify Assigned Driver",
                        "Enter the 8-character manual code or pasted QR payload (single-use, expiring, driver & pickup bound)"
                    )
                    OutlinedTextField(
                        value = codeInput,
                        onValueChange = { codeInput = it },
                        label = { Text("Manual Code or QR Payload *") },
                        placeholder = { Text("e.g. ABCD-2345 or DDVERIFY|DD-...") },
                        leadingIcon = { Icon(Icons.Filled.QrCodeScanner, null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("verify_code_input")
                    )
                    OutlinedTextField(
                        value = locationInput,
                        onValueChange = { locationInput = it },
                        label = { Text("Shop / Collection Location (optional check)") },
                        placeholder = { Text("e.g. Avondale, Harare CBD") },
                        leadingIcon = { Icon(Icons.Filled.Store, null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { vm.verifyCollectionToken(codeInput, locationInput) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("verify_submit_button")
                    ) {
                        Icon(Icons.Filled.VerifiedUser, null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Check Collection Authorisation")
                    }
                }
            }
        }

        // Authoritative Verdict Banner
        outcome?.let { res ->
            item {
                val bg = if (res.authorized) EmeraldTrust else CrimsonAlert
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = bg
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                if (res.authorized) Icons.Filled.CheckCircle else Icons.Filled.Block,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                res.headline,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                        Text(res.detail, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.92f))
                        if (res.authorized) {
                            HorizontalDivider(color = Color.White.copy(alpha = 0.25f))
                            Text("Booking: ${res.bookingRef}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily), color = Color.White)
                            Text("Driver: ${res.driverName} (${res.driverPublicId})", style = MaterialTheme.typography.bodySmall, color = Color.White)
                            Text("Vehicle: ${res.vehicleType} • ${res.vehicleReg}", style = MaterialTheme.typography.bodySmall, color = Color.White)
                            Text("Parcel: ${res.parcelDescription}", style = MaterialTheme.typography.bodySmall, color = Color.White)
                            Text("Pickup: ${res.pickupLabel}", style = MaterialTheme.typography.bodySmall, color = Color.White)
                        }
                        TextButton(
                            onClick = { vm.clearVerifyOutcome() },
                            colors = ButtonDefaults.textButtonColors(contentColor = Color.White)
                        ) {
                            Text("Clear Result")
                        }
                    }
                }
            }
        }

        item {
            SectionHeader("Verification Audit Log", "Raw tokens are masked; replay attempts are logged")
        }

        if (logs.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Filled.VerifiedUser,
                    title = "No verification scans yet",
                    subtitle = "Once a driver is assigned to a booking, verify their single-use code here to authorise parcel release."
                )
            }
        } else {
            items(logs, key = { it.logId }) { log ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = PureSurface,
                    border = BorderStroke(1.dp, if (log.authorized) EmeraldTrust.copy(alpha = 0.3f) else CrimsonAlert.copy(alpha = 0.3f))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${log.bookingRefAttempt} • ${log.maskedToken}",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily)
                            )
                            StatusPill(
                                label = if (log.authorized) "APPROVED" else "DENIED",
                                containerColor = if (log.authorized) EmeraldContainer else CrimsonContainer,
                                contentColor = if (log.authorized) EmeraldTrust else CrimsonAlert
                            )
                        }
                        Text(log.detailReason, style = MaterialTheme.typography.bodySmall, color = CharcoalMuted)
                        Text("${log.locationChecked} • ${formatTimestamp(log.createdAtMs)}", style = MaterialTheme.typography.labelSmall, color = CharcoalMuted)
                    }
                }
            }
        }
    }
}
