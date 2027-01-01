package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.db.DriverProfileEntity
import com.example.domain.*
import com.example.ui.DDeliveryViewModel
import com.example.ui.components.*
import com.example.ui.theme.*
import java.util.concurrent.TimeUnit

@Composable
fun DriverWorkspace(
    vm: DDeliveryViewModel,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit
) {
    val driver by vm.driverProfile.collectAsStateWithLifecycle()
    val appStatus = driver?.let { enumValueOrDefault(it.status, DriverApplicationStatus.DRAFT) }

    if (driver == null || appStatus != DriverApplicationStatus.APPROVED) {
        DriverOnboardingScreen(vm = vm, existingDriver = driver)
        return
    }

    when (selectedTab) {
        0 -> DriverJobsScreen(vm = vm, driver = driver!!, onAccepted = { onSelectTab(1) }, onGoLedger = { onSelectTab(2) })
        1 -> DriverActiveDeliveryScreen(vm = vm, driver = driver!!)
        2 -> DriverLedgerScreen(vm = vm, driver = driver!!)
        else -> DriverDocsScreen(vm = vm, driver = driver!!)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DriverOnboardingScreen(
    vm: DDeliveryViewModel,
    existingDriver: DriverProfileEntity?
) {
    val account by vm.activeAccount.collectAsStateWithLifecycle()
    val docs by vm.driverDocuments.collectAsStateWithLifecycle()

    var displayName by remember(account?.fullName, existingDriver?.displayName) {
        mutableStateOf(existingDriver?.displayName ?: account?.fullName.orEmpty())
    }
    var nationalId by remember { mutableStateOf("") }
    var licenceNum by remember { mutableStateOf("") }
    var vehicleType by remember {
        mutableStateOf(enumValueOrDefault(existingDriver?.vehicleType.orEmpty(), VehicleType.MOTORBIKE))
    }
    var vehicleReg by remember(existingDriver?.vehicleReg) { mutableStateOf(existingDriver?.vehicleReg.orEmpty()) }
    var vehicleMenu by remember { mutableStateOf(false) }

    val docUris = remember { mutableStateMapOf<DocumentType, String>() }
    val docExpiries = remember { mutableStateMapOf<DocumentType, Long?>() }
    var pendingDocType by remember { mutableStateOf<DocumentType?>(null) }

    // Pre-populate existing doc URIs
    LaunchedEffect(docs) {
        docs.forEach { d ->
            val dt = enumValueOrDefault(d.docType, DocumentType.SELFIE)
            if (docUris[dt].isNullOrBlank()) docUris[dt] = d.localUri
            if (d.expiryEpochMs != null && docExpiries[dt] == null) docExpiries[dt] = d.expiryEpochMs
        }
    }

    // Zero-permission Android Photo Picker per Google Play Policy
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val dt = pendingDocType
        if (uri != null && dt != null) {
            docUris[dt] = uri.toString()
            if (dt.requiresExpiry && docExpiries[dt] == null) {
                // Default 1-year validity when attaching renewal doc
                docExpiries[dt] = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(365)
            }
        }
    }

    val status = existingDriver?.let { enumValueOrDefault(it.status, DriverApplicationStatus.DRAFT) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Become a Driver", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Separate onboarding & verification required before going online or accepting deliveries.",
                    style = MaterialTheme.typography.bodySmall,
                    color = CharcoalMuted
                )
            }
        }

        if (existingDriver != null && status != null) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = when (status) {
                        DriverApplicationStatus.REJECTED, DriverApplicationStatus.SUSPENDED, DriverApplicationStatus.EXPIRED -> CrimsonContainer
                        else -> AmberContainer
                    },
                    border = BorderStroke(1.dp, SlateOutline)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                existingDriver.driverId,
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily)
                            )
                            DriverStatusBadge(status)
                        }
                        if (existingDriver.reviewReason.isNotBlank()) {
                            Text(existingDriver.reviewReason, style = MaterialTheme.typography.bodySmall)
                        }
                        Text(
                            "Open Admin Desk > Drivers to review & approve this application with an audited reason.",
                            style = MaterialTheme.typography.labelSmall,
                            color = CharcoalMuted
                        )
                    }
                }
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
                    SectionHeader("Identity & Vehicle Details", "Raw IDs are protected via keyed HMAC-SHA256 fingerprints")
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text("Driver Display Name *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = nationalId,
                        onValueChange = { nationalId = it },
                        label = { Text("National ID Number *") },
                        placeholder = { Text("e.g. 63-123456A78 (never exposed to customers)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = licenceNum,
                        onValueChange = { licenceNum = it },
                        label = { Text("Driver's Licence Number *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    ExposedDropdownMenuBox(expanded = vehicleMenu, onExpandedChange = { vehicleMenu = it }) {
                        OutlinedTextField(
                            value = vehicleType.label,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Vehicle Type *") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(vehicleMenu) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                        )
                        ExposedDropdownMenu(expanded = vehicleMenu, onDismissRequest = { vehicleMenu = false }) {
                            VehicleType.entries.forEach { vt ->
                                DropdownMenuItem(
                                    text = { Text("${vt.label} (up to ${vt.maxPackages} pkgs)") },
                                    onClick = {
                                        vehicleType = vt
                                        vehicleMenu = false
                                    }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = vehicleReg,
                        onValueChange = { vehicleReg = it },
                        label = { Text("Vehicle Registration Number *") },
                        placeholder = { Text("e.g. AGE 4821") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = PureSurface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        "Required Verification Documents",
                        "Stored privately via Android Photo Picker (no broad storage permission)"
                    )
                    DocumentType.entries.forEach { dt ->
                        val attached = !docUris[dt].isNullOrBlank()
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.small,
                            color = if (attached) EmeraldContainer.copy(alpha = 0.5f) else SoftWarmSurface,
                            border = BorderStroke(1.dp, if (attached) EmeraldTrust.copy(alpha = 0.35f) else SlateOutline)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(dt.label, style = MaterialTheme.typography.labelLarge)
                                    Text(
                                        if (attached) "Attached • Private local ref" else "Required document",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (attached) EmeraldTrust else CharcoalMuted
                                    )
                                }
                                FilledTonalButton(
                                    onClick = {
                                        pendingDocType = dt
                                        photoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(
                                        if (attached) Icons.Filled.Check else Icons.Filled.AddAPhoto,
                                        contentDescription = "Attach ${dt.label}",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (attached) "Replace" else "Pick")
                                }
                            }
                        }
                    }

                    Button(
                        onClick = {
                            vm.submitDriverApplication(
                                displayName = displayName,
                                nationalId = nationalId,
                                licence = licenceNum,
                                vehicleType = vehicleType,
                                vehicleReg = vehicleReg,
                                docUris = docUris.toMap(),
                                docExpiries = docExpiries.toMap()
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("submit_driver_app_button")
                    ) {
                        Icon(Icons.Filled.Send, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Submit Driver Application")
                    }
                }
            }
        }
    }
}

@Composable
private fun DriverJobsScreen(
    vm: DDeliveryViewModel,
    driver: DriverProfileEntity,
    onAccepted: () -> Unit,
    onGoLedger: () -> Unit
) {
    val config by vm.pricingConfig.collectAsStateWithLifecycle()
    val balanceCents by vm.driverBalanceCents.collectAsStateWithLifecycle()
    val available by vm.availableDeliveries.collectAsStateWithLifecycle()
    val isBlocked = balanceCents >= config.thresholdCents
    val finStatus = if (isBlocked) DriverFinancialStatus.PAYMENT_REQUIRED else enumValueOrDefault(driver.financialStatus, DriverFinancialStatus.CLEAR)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = PureSurface,
                border = BorderStroke(1.dp, if (isBlocked) CrimsonAlert else MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(driver.displayName, style = MaterialTheme.typography.titleLarge)
                            Text(
                                "${driver.driverId} • ${driver.vehicleReg}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = CharcoalMuted
                            )
                        }
                        FinancialStatusBadge(finStatus)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Accepting Deliveries", style = MaterialTheme.typography.labelLarge)
                            Text(
                                if (driver.isOnline && !isBlocked) "Online • Harare Dispatch" else "Offline",
                                style = MaterialTheme.typography.bodySmall,
                                color = CharcoalMuted
                            )
                        }
                        Switch(
                            checked = driver.isOnline && !isBlocked,
                            onCheckedChange = { vm.toggleDriverOnline(it) },
                            modifier = Modifier.testTag("driver_online_switch")
                        )
                    }

                    if (isBlocked) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.small,
                            color = CrimsonContainer
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    "PAYMENT_REQUIRED — New work blocked",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = CrimsonAlert
                                )
                                Text(
                                    "Outstanding commission ${MoneyUtils.formatUsd(balanceCents)} reached the ${MoneyUtils.formatUsd(config.thresholdCents)} threshold. Switching modes or creating another account cannot bypass this.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AsphaltCharcoal
                                )
                                Button(
                                    onClick = onGoLedger,
                                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert)
                                ) {
                                    Text("Settle via EcoCash")
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            SectionHeader("Available Requests", "${available.size} open in Harare")
        }

        if (available.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Outlined.TwoWheeler,
                    title = "No open delivery offers",
                    subtitle = "Book a delivery from Customer mode to see offers appear here with exact fee, commission, and driver earnings."
                )
            }
        } else {
            items(available, key = { it.deliveryId }) { dlv ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = PureSurface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${dlv.bookingRef} • ${enumValueOrDefault(dlv.category, DeliveryCategory.PARCELS).label}",
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily)
                            )
                            CashOnlyBadge()
                        }
                        Text("${dlv.packageCount}x ${dlv.itemDescription}", style = MaterialTheme.typography.bodyMedium)
                        Text("Pickup: ${dlv.pickupAddressDetail}", style = MaterialTheme.typography.bodySmall, color = CharcoalMuted)
                        Text("Dropoff: ${dlv.destAddressDetail}", style = MaterialTheme.typography.bodySmall, color = CharcoalMuted)
                        if (dlv.collectionInstructions.isNotBlank()) {
                            Text("Note: ${dlv.collectionInstructions}", style = MaterialTheme.typography.bodySmall, color = SignalOrangeDark)
                        }
                        HorizontalDivider(color = SlateOutline)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Cash Fee", style = MaterialTheme.typography.labelSmall, color = CharcoalMuted)
                                Text(MoneyUtils.formatUsd(dlv.deliveryFeeCents), style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily))
                            }
                            Column {
                                Text("Comm (${MoneyUtils.formatBpsPercent(dlv.commissionBps)})", style = MaterialTheme.typography.labelSmall, color = CharcoalMuted)
                                Text(MoneyUtils.formatUsd(dlv.commissionCents), style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily), color = AmberWarning)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Your Earnings", style = MaterialTheme.typography.labelSmall, color = CharcoalMuted)
                                Text(MoneyUtils.formatUsd(dlv.driverEarningsCents), style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily), color = EmeraldTrust)
                            }
                        }
                        Button(
                            onClick = { vm.acceptDelivery(dlv.deliveryId, onAccepted) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("accept_delivery_btn")
                        ) {
                            Text("Accept Delivery • ${MoneyUtils.formatDistanceKm(dlv.distanceMeters)}")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DriverActiveDeliveryScreen(
    vm: DDeliveryViewModel,
    driver: DriverProfileEntity
) {
    val context = LocalContext.current
    val deliveries by vm.driverDeliveries.collectAsStateWithLifecycle()
    val active = deliveries.firstOrNull { it.deliveryId == driver.activeDeliveryId }
        ?: deliveries.firstOrNull { !enumValueOrDefault(it.status, DeliveryStatus.COMPLETED).isTerminal }

    if (active == null) {
        EmptyStatePanel(
            icon = Icons.Outlined.Route,
            title = "No active delivery",
            subtitle = "Accept an open Harare request from the Jobs tab. Version 1 permits one active delivery per driver."
        )
        return
    }

    val status = enumValueOrDefault(active.status, DeliveryStatus.DRIVER_ASSIGNED)
    val token by vm.observeCollectionToken(active.deliveryId).collectAsStateWithLifecycle(initialValue = null)
    val nextAction = DeliveryStateMachine.nextDriverAction(status)

    var showOtpComplete by remember { mutableStateOf(false) }
    var showDispute by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(active.bookingRef, style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFamily))
                DeliveryStatusBadge(status)
            }
        }

        item {
            HarareCorridorMap(
                pickup = HarareRoutes.findById(active.pickupHubId),
                destination = HarareRoutes.findById(active.destHubId),
                distanceMeters = active.distanceMeters,
                durationMinutes = active.durationMinutes,
                height = 165.dp
            )
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = PureSurface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${active.packageCount}x ${active.itemDescription}", style = MaterialTheme.typography.titleMedium)
                    Text("Pickup: ${active.pickupAddressDetail}", style = MaterialTheme.typography.bodySmall)
                    Text("Dropoff: ${active.destAddressDetail} • Recipient: ${active.recipientName}", style = MaterialTheme.typography.bodySmall)
                    Text(
                        "Collect Cash Fee: ${MoneyUtils.formatUsd(active.deliveryFeeCents)} • Comm: ${MoneyUtils.formatUsd(active.commissionCents)} • Keep: ${MoneyUtils.formatUsd(active.driverEarningsCents)}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = EmeraldTrust
                    )
                    OutlinedButton(
                        onClick = {
                            val query = Uri.encode("${active.pickupLabel}, Harare, Zimbabwe")
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$query")))
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Filled.Navigation, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open Navigation Handoff")
                    }
                }
            }
        }

        // Collection Verification Token for Shopkeeper
        if (token != null && !token!!.used && !DeliveryStateMachine.isPostCollection(status)) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = PureSurface,
                    border = BorderStroke(1.5.dp, SignalOrange)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Show Shopkeeper for Collection Verify", style = MaterialTheme.typography.titleSmall)
                        TokenMatrixCode(payload = token!!.qrPayloadForAuthorizedParty, sizeDp = 152.dp)
                        Text(
                            "Manual Code: ${token!!.manualCodeDisplay}",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            "Parcel cannot advance to Collected until verified in D Delivery Verify.",
                            style = MaterialTheme.typography.bodySmall,
                            color = CharcoalMuted
                        )
                        FilledTonalButton(onClick = { vm.switchMode(AppMode.VERIFY) }) {
                            Icon(Icons.Filled.QrCodeScanner, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open D Delivery Verify")
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (status == DeliveryStatus.DRIVER_ARRIVED_AT_DESTINATION || status == DeliveryStatus.DELIVERY_CONFIRMATION_PENDING) {
                    Button(
                        onClick = { showOtpComplete = true },
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("open_otp_complete_btn")
                    ) {
                        Icon(Icons.Filled.Verified, null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Verify Recipient OTP & Declare Cash")
                    }
                } else if (nextAction != null) {
                    Button(
                        onClick = { vm.advanceDelivery(active.deliveryId, nextAction.first) },
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("advance_delivery_btn")
                    ) {
                        Text(nextAction.second)
                    }
                }
                OutlinedButton(
                    onClick = { showDispute = true },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.ReportProblem, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Report Failure / Breakdown / Prohibited Item")
                }
            }
        }
    }

    if (showOtpComplete) {
        var otp by remember { mutableStateOf("") }
        var cashConfirmed by remember { mutableStateOf(true) }
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showOtpComplete = false },
            title = { Text("Complete ${active.bookingRef}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Ask recipient (${active.recipientName}) for their 6-digit OTP. Commission (${MoneyUtils.formatUsd(active.commissionCents)}) posts ONCE on completion.",
                        style = MaterialTheme.typography.bodySmall,
                        color = CharcoalMuted
                    )
                    OutlinedTextField(
                        value = otp,
                        onValueChange = { otp = it },
                        label = { Text("Recipient 6-digit OTP *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = cashConfirmed, onCheckedChange = { cashConfirmed = it })
                        Text("I collected ${MoneyUtils.formatUsd(active.deliveryFeeCents)} cash", style = MaterialTheme.typography.bodyMedium)
                    }
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Handover note (optional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    vm.completeDelivery(active.deliveryId, otp, cashConfirmed, note)
                    showOtpComplete = false
                }) { Text("Complete") }
            },
            dismissButton = {
                TextButton(onClick = { showOtpComplete = false }) { Text("Cancel") }
            }
        )
    }

    if (showDispute) {
        DisputeSubmissionDialog(
            onDismiss = { showDispute = false },
            onSubmit = { cat, desc ->
                vm.submitDispute(active.deliveryId, "DRIVER", cat, desc)
                showDispute = false
            }
        )
    }
}

@Composable
private fun DriverLedgerScreen(
    vm: DDeliveryViewModel,
    driver: DriverProfileEntity
) {
    val config by vm.pricingConfig.collectAsStateWithLifecycle()
    val balanceCents by vm.driverBalanceCents.collectAsStateWithLifecycle()
    val entries by vm.driverLedger.collectAsStateWithLifecycle()
    val settlements by vm.driverSettlements.collectAsStateWithLifecycle()
    val driverDeliveries by vm.driverDeliveries.collectAsStateWithLifecycle()

    val completedDeliveries = driverDeliveries.filter { it.status == DeliveryStatus.COMPLETED.name }
    val totalCashDeclared = completedDeliveries.filter { it.cashDeclaredByDriver }.sumOf { it.deliveryFeeCents }
    val totalCommission = entries.filter { it.entryType == LedgerEntryType.COMMISSION_DUE.name }.sumOf { it.amountCents }
    val totalVerifiedPaid = entries.filter { it.entryType == LedgerEntryType.SETTLEMENT_VERIFIED.name }.sumOf { -it.amountCents }

    val thresholdProgress = (balanceCents.toFloat() / config.thresholdCents.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
    val breached = balanceCents >= config.thresholdCents

    var amountInput by remember { mutableStateOf("") }
    var ecocashRef by remember { mutableStateOf("") }
    var evidenceUri by remember { mutableStateOf<String?>(null) }

    val proofPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) evidenceUri = uri.toString()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Driver Ledger", style = MaterialTheme.typography.headlineMedium)
                FinancialStatusBadge(
                    if (breached) DriverFinancialStatus.PAYMENT_REQUIRED else DriverFinancialStatus.CLEAR
                )
            }
        }

        // Balance + Threshold Meter
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = PureSurface,
                border = BorderStroke(1.5.dp, if (breached) CrimsonAlert else SlateOutline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Outstanding Commission (Derived from Append-Only Ledger)", style = MaterialTheme.typography.labelSmall, color = CharcoalMuted)
                    Text(
                        MoneyUtils.formatUsd(balanceCents),
                        style = MaterialTheme.typography.displayLarge.copy(fontFamily = JetBrainsMonoFamily),
                        color = if (breached) CrimsonAlert else AsphaltCharcoal
                    )
                    LinearProgressIndicator(
                        progress = { thresholdProgress },
                        modifier = Modifier.fillMaxWidth().height(10.dp),
                        color = if (breached) CrimsonAlert else if (thresholdProgress > 0.7f) AmberWarning else EmeraldTrust,
                        trackColor = SoftWarmSurface
                    )
                    Text(
                        "Restriction threshold: ${MoneyUtils.formatUsd(config.thresholdCents)} • Completed deliveries: ${completedDeliveries.size}",
                        style = MaterialTheme.typography.bodySmall,
                        color = CharcoalMuted
                    )
                }
            }
        }

        // KPI Grid
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiTile("Cash Declared", MoneyUtils.formatShortUsd(totalCashDeclared), EmeraldTrust, Modifier.weight(1f))
                KpiTile("Total Comm.", MoneyUtils.formatShortUsd(totalCommission), AmberWarning, Modifier.weight(1f))
                KpiTile("Verified Paid", MoneyUtils.formatShortUsd(totalVerifiedPaid), CobaltInfo, Modifier.weight(1f))
            }
        }

        // EcoCash Settlement Submission
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = PureSurface,
                border = BorderStroke(1.dp, EcoCashGreen.copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.AccountBalanceWallet, null, tint = EcoCashGreen)
                        Text("EcoCash Commission Settlement", style = MaterialTheme.typography.titleMedium)
                    }
                    Surface(shape = RoundedCornerShape(10.dp), color = EmeraldContainer.copy(alpha = 0.6f)) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "Receiving Number: ${config.ecocashReceivingNumber.ifBlank { "UNCONFIGURED — set in Admin > Finance" }}",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                                color = EmeraldTrust
                            )
                            Text(config.ecocashInstructions, style = MaterialTheme.typography.bodySmall, color = AsphaltCharcoal)
                        }
                    }
                    Text(
                        "Important: Submitting a reference or screenshot NEVER unlocks your account automatically. A Finance Admin must independently confirm receipt.",
                        style = MaterialTheme.typography.bodySmall,
                        color = CrimsonAlert
                    )
                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = { amountInput = it },
                        label = { Text("Amount Paid (USD)") },
                        placeholder = { Text("10.00") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = ecocashRef,
                        onValueChange = { ecocashRef = it },
                        label = { Text("EcoCash Transaction Reference *") },
                        placeholder = { Text("e.g. MP270101.1045.C98210") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { proofPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Filled.AttachFile, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (evidenceUri != null) "Attached" else "Proof Img")
                        }
                        Button(
                            onClick = {
                                vm.submitEcoCashSettlement(amountInput, ecocashRef, evidenceUri)
                                amountInput = ""
                                ecocashRef = ""
                                evidenceUri = null
                            },
                            modifier = Modifier.weight(1.4f).heightIn(min = 48.dp)
                        ) {
                            Text("Submit for Review")
                        }
                    }
                }
            }
        }

        if (settlements.isNotEmpty()) {
            item { SectionHeader("Settlement Submissions") }
            items(settlements, key = { it.settlementId }) { s ->
                val st = enumValueOrDefault(s.status, SettlementStatus.AWAITING_VERIFICATION)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = PureSurface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s.ecocashReference, style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily))
                            Text("${MoneyUtils.formatUsd(s.amountCents)} • ${formatTimestamp(s.submittedAtMs)}", style = MaterialTheme.typography.bodySmall, color = CharcoalMuted)
                            if (s.reviewReason.isNotBlank()) {
                                Text(s.reviewReason, style = MaterialTheme.typography.bodySmall, color = CharcoalMuted)
                            }
                        }
                        StatusPill(
                            label = st.label,
                            containerColor = when (st) {
                                SettlementStatus.VERIFIED -> EmeraldContainer
                                SettlementStatus.REJECTED, SettlementStatus.REVERSED -> CrimsonContainer
                                else -> AmberContainer
                            },
                            contentColor = when (st) {
                                SettlementStatus.VERIFIED -> EmeraldTrust
                                SettlementStatus.REJECTED, SettlementStatus.REVERSED -> CrimsonAlert
                                else -> AmberWarning
                            }
                        )
                    }
                }
            }
        }

        item { SectionHeader("Immutable Ledger Entries", "Read-only; corrections are appended as new entries") }
        if (entries.isEmpty()) {
            item {
                Text("No ledger entries yet. Commission posts once per completed eligible delivery.", style = MaterialTheme.typography.bodySmall, color = CharcoalMuted)
            }
        } else {
            items(entries, key = { it.entryId }) { e ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.small,
                    color = SoftWarmSurface
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(enumValueOrDefault(e.entryType, LedgerEntryType.COMMISSION_DUE).label, style = MaterialTheme.typography.labelLarge)
                            Text(e.reason, style = MaterialTheme.typography.bodySmall, color = CharcoalMuted)
                            Text(formatTimestamp(e.createdAtMs), style = MaterialTheme.typography.labelSmall, color = CharcoalMuted)
                        }
                        Text(
                            (if (e.amountCents > 0) "+" else "") + MoneyUtils.formatShortUsd(e.amountCents),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (e.amountCents > 0) CrimsonAlert else EmeraldTrust
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DriverDocsScreen(
    vm: DDeliveryViewModel,
    driver: DriverProfileEntity
) {
    val docs by vm.driverDocuments.collectAsStateWithLifecycle()
    var newVehicleType by remember { mutableStateOf(enumValueOrDefault(driver.vehicleType, VehicleType.MOTORBIKE)) }
    var newVehicleReg by remember { mutableStateOf("") }
    var menuExpanded by remember { mutableStateOf(false) }

    val ratingDisplay = if (driver.ratingCount == 0) "No ratings yet"
    else "${"%.1f".format(driver.ratingSum.toDouble() / driver.ratingCount)} ★ (${driver.ratingCount})"

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Documents & Vehicle", style = MaterialTheme.typography.headlineMedium)
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiTile("Driver ID", driver.driverId, SignalOrange, Modifier.weight(1f))
                KpiTile("Rating", ratingDisplay, EmeraldTrust, Modifier.weight(1f))
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = PureSurface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader("Active Documents", "Expired mandatory documents block new deliveries")
                    docs.forEach { doc ->
                        val dt = enumValueOrDefault(doc.docType, DocumentType.SELFIE)
                        val exp = doc.expiryEpochMs
                        val expired = exp != null && exp < System.currentTimeMillis()
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(dt.label, style = MaterialTheme.typography.labelLarge)
                                Text(
                                    if (exp != null) "Expires ${formatDateOnly(exp)}" else "No expiry",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (expired) CrimsonAlert else CharcoalMuted
                                )
                            }
                            StatusPill(
                                label = if (expired) "EXPIRED" else doc.status,
                                containerColor = if (expired) CrimsonContainer else EmeraldContainer,
                                contentColor = if (expired) CrimsonAlert else EmeraldTrust
                            )
                        }
                    }
                }
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = PureSurface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        "Request Vehicle Change",
                        "Current: ${enumValueOrDefault(driver.vehicleType, VehicleType.MOTORBIKE).label} • ${driver.vehicleReg}"
                    )
                    if (!driver.pendingVehicleChangeReg.isNullOrBlank()) {
                        Text(
                            "Pending admin approval: ${driver.pendingVehicleChangeType} (${driver.pendingVehicleChangeReg})",
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberWarning
                        )
                    }
                    ExposedDropdownMenuBox(expanded = menuExpanded, onExpandedChange = { menuExpanded = it }) {
                        OutlinedTextField(
                            value = newVehicleType.label,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("New Vehicle Type") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(menuExpanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                        )
                        ExposedDropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                            VehicleType.entries.forEach { vt ->
                                DropdownMenuItem(
                                    text = { Text(vt.label) },
                                    onClick = {
                                        newVehicleType = vt
                                        menuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = newVehicleReg,
                        onValueChange = { newVehicleReg = it },
                        label = { Text("New Registration Number") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            vm.requestVehicleChange(newVehicleType, newVehicleReg)
                            newVehicleReg = ""
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Submit Vehicle Change Request")
                    }
                }
            }
        }
    }
}
