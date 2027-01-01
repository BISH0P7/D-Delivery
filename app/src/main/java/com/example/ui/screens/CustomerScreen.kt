package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.db.CollectionTokenEntity
import com.example.data.db.DeliveryEntity
import com.example.domain.*
import com.example.ui.DDeliveryViewModel
import com.example.ui.components.*
import com.example.ui.theme.*
import kotlinx.coroutines.delay

@Composable
fun CustomerWorkspace(
    vm: DDeliveryViewModel,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit
) {
    when (selectedTab) {
        0 -> CustomerBookScreen(vm = vm, onBooked = { onSelectTab(1) })
        1 -> CustomerTrackScreen(vm = vm)
        2 -> CustomerHistoryScreen(vm = vm)
        else -> CustomerProfileScreen(vm = vm)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomerBookScreen(
    vm: DDeliveryViewModel,
    onBooked: () -> Unit
) {
    val config by vm.pricingConfig.collectAsStateWithLifecycle()
    val quote by vm.currentQuote.collectAsStateWithLifecycle()

    var pickupHub by remember { mutableStateOf(HarareRoutes.hubs[0]) }
    var destHub by remember { mutableStateOf(HarareRoutes.hubs[2]) }
    var showPickupMenu by remember { mutableStateOf(false) }
    var showDestMenu by remember { mutableStateOf(false) }

    var pickupDetail by remember { mutableStateOf("") }
    var destDetail by remember { mutableStateOf("") }
    var recipientName by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(DeliveryCategory.PARCELS) }
    var collectionMode by remember { mutableStateOf(CollectionMode.READY_COLLECTION) }
    var itemDescription by remember { mutableStateOf("") }
    var merchValueInput by remember { mutableStateOf("") }
    var packageCount by remember { mutableIntStateOf(1) }
    var instructions by remember { mutableStateOf("") }

    // Live route preview estimate
    val routePreview = remember(pickupHub, destHub) {
        HarareRoutes.estimateRoadRoute(pickupHub, destHub)
    }

    // Quote countdown ticker
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(quote?.quoteId) {
        while (quote != null) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = AsphaltCharcoal
            ) {
                Row(
                    modifier = Modifier.padding(start = 20.dp, end = 16.dp, top = 20.dp, bottom = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text(
                            "D DELIVERY  /  HARARE",
                            style = MaterialTheme.typography.labelSmall,
                            color = SignalOrange,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "The city moves.\nWe'll get it there.",
                            style = MaterialTheme.typography.headlineSmall,
                            color = PureSurface,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Book a pickup from any shop or address.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFCFD4D8)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(
                            shape = CircleShape,
                            color = SignalOrange,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Filled.LocalShipping,
                                    contentDescription = "Delivery",
                                    tint = PureSurface,
                                    modifier = Modifier.size(25.dp)
                                )
                            }
                        }
                        CashOnlyBadge()
                    }
                }
            }
        }

        // Interactive Harare Corridor Map
        item {
            HarareCorridorMap(
                pickup = pickupHub,
                destination = destHub,
                distanceMeters = routePreview.distanceMeters,
                durationMinutes = routePreview.durationMinutes
            )
        }

        // Route selection card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = PureSurface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader("Pickup & Destination", "Select Harare hubs & add exact address details")

                    ExposedDropdownMenuBox(
                        expanded = showPickupMenu,
                        onExpandedChange = { showPickupMenu = it }
                    ) {
                        OutlinedTextField(
                            value = pickupHub.name,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Pickup Area") },
                            leadingIcon = { Icon(Icons.Filled.TripOrigin, null, tint = AsphaltCharcoal) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = showPickupMenu) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                        )
                        ExposedDropdownMenu(
                            expanded = showPickupMenu,
                            onDismissRequest = { showPickupMenu = false }
                        ) {
                            HarareRoutes.hubs.forEach { hub ->
                                DropdownMenuItem(
                                    text = { Text("${hub.name} (${hub.area})") },
                                    onClick = {
                                        pickupHub = hub
                                        showPickupMenu = false
                                    }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = pickupDetail,
                        onValueChange = { pickupDetail = it },
                        label = { Text("Shop / Exact Pickup Address") },
                        placeholder = { Text("e.g. Shop 14, Ground Floor, receipt #441") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    ExposedDropdownMenuBox(
                        expanded = showDestMenu,
                        onExpandedChange = { showDestMenu = it }
                    ) {
                        OutlinedTextField(
                            value = destHub.name,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Destination Area") },
                            leadingIcon = { Icon(Icons.Filled.LocationOn, null, tint = SignalOrange) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = showDestMenu) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                        )
                        ExposedDropdownMenu(
                            expanded = showDestMenu,
                            onDismissRequest = { showDestMenu = false }
                        ) {
                            HarareRoutes.hubs.forEach { hub ->
                                DropdownMenuItem(
                                    text = { Text("${hub.name} (${hub.area})") },
                                    onClick = {
                                        destHub = hub
                                        showDestMenu = false
                                    }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = destDetail,
                        onValueChange = { destDetail = it },
                        label = { Text("Destination Address / Gate / Flat") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = recipientName,
                        onValueChange = { recipientName = it },
                        label = { Text("Recipient Name *") },
                        leadingIcon = { Icon(Icons.Outlined.Person, null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("recipient_name_input")
                    )
                }
            }
        }

        // Category & Parcel Details
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = PureSurface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader("Item Category", "Permitted legal goods only")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DeliveryCategory.entries.forEach { cat ->
                            val active = selectedCategory == cat
                            FilterChip(
                                selected = active,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat.label) },
                                leadingIcon = {
                                    Icon(
                                        categoryIcon(cat),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SignalOrangeSoft,
                                    selectedLabelColor = SignalOrangeDark,
                                    selectedLeadingIconColor = SignalOrangeDark
                                )
                            )
                        }
                    }

                    OutlinedTextField(
                        value = itemDescription,
                        onValueChange = { itemDescription = it },
                        label = { Text("Item Description *") },
                        placeholder = { Text("e.g. Sealed sneaker box, laptop charger, groceries") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("item_description_input")
                    )

                    // Collection mode (READY_COLLECTION default)
                    Text("Collection Arrangement", style = MaterialTheme.typography.titleSmall)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CollectionMode.entries.filter { it.enabledInV1 }.forEach { mode ->
                            val selected = collectionMode == mode
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { collectionMode = mode },
                                shape = MaterialTheme.shapes.small,
                                color = if (selected) SignalOrangeSoft else SoftWarmSurface,
                                border = BorderStroke(1.dp, if (selected) SignalOrange else SlateOutline)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    RadioButton(selected = selected, onClick = { collectionMode = mode })
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(mode.label, style = MaterialTheme.typography.labelLarge)
                                        Text(mode.description, style = MaterialTheme.typography.bodySmall, color = CharcoalMuted)
                                    }
                                }
                            }
                        }
                    }

                    // Package count & optional merchandise value (excluded from commission!)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Packages", style = MaterialTheme.typography.labelMedium, color = CharcoalMuted)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalIconButton(
                                    onClick = { if (packageCount > 1) packageCount-- },
                                    modifier = Modifier.testTag("pkg_minus_btn")
                                ) {
                                    Icon(Icons.Filled.Remove, contentDescription = "Decrease packages")
                                }
                                Text(
                                    "$packageCount",
                                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily)
                                )
                                FilledTonalIconButton(
                                    onClick = { if (packageCount < 50) packageCount++ },
                                    modifier = Modifier.testTag("pkg_plus_btn")
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = "Increase packages")
                                }
                            }
                        }
                        OutlinedTextField(
                            value = merchValueInput,
                            onValueChange = { merchValueInput = it },
                            label = { Text("Goods Value (USD)") },
                            placeholder = { Text("0.00") },
                            supportingText = { Text("Excluded from fee & comm.") },
                            singleLine = true,
                            modifier = Modifier.weight(1.3f)
                        )
                    }

                    OutlinedTextField(
                        value = instructions,
                        onValueChange = { instructions = it },
                        label = { Text("Collection / Handover Instructions") },
                        placeholder = { Text("Ask for Tendai at dispatch desk; keep upright.") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Server-calculated Quote Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = PureSurface,
                border = BorderStroke(1.5.dp, if (quote != null) SignalOrange else MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Delivery Quote (Cash)", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Base ${MoneyUtils.formatShortUsd(config.baseFeeCents)} + ${MoneyUtils.formatShortUsd(config.perKmCents)}/km • Config v${config.version}",
                                style = MaterialTheme.typography.bodySmall,
                                color = CharcoalMuted
                            )
                        }
                        FilledTonalButton(
                            onClick = { vm.refreshQuote(pickupHub.id, destHub.id) },
                            modifier = Modifier.testTag("get_quote_button")
                        ) {
                            Icon(Icons.Filled.Refresh, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (quote == null) "Get Quote" else "Refresh")
                        }
                    }

                    if (quote != null) {
                        val q = quote!!
                        val secsLeft = ((q.expiresAtMs - nowMs) / 1000L).coerceAtLeast(0L)
                        val expired = secsLeft == 0L
                        HorizontalDivider(color = SlateOutline)
                        QuoteRow("Road Distance Estimate", "${MoneyUtils.formatDistanceKm(q.distanceMeters)} (~${q.durationMinutes} min)")
                        QuoteRow("Base Fee", MoneyUtils.formatUsd(q.baseFeeCents))
                        QuoteRow("Distance Charge", MoneyUtils.formatUsd(q.distanceFeeCents))
                        HorizontalDivider(color = SlateOutline)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Total Cash Delivery Fee", style = MaterialTheme.typography.titleMedium)
                            Text(
                                MoneyUtils.formatUsd(q.totalFeeCents),
                                style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFamily),
                                color = SignalOrange
                            )
                        }
                        Text(
                            if (expired) "Quote expired — tap Refresh before confirming."
                            else "Quote expires in ${secsLeft / 60}m ${secsLeft % 60}s • Pay directly in cash to driver.",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (expired) CrimsonAlert else EmeraldTrust
                        )
                        Button(
                            onClick = {
                                vm.confirmBooking(
                                    pickupDetail = pickupDetail,
                                    destDetail = destDetail,
                                    recipientName = recipientName,
                                    category = selectedCategory,
                                    collectionMode = collectionMode,
                                    itemDescription = itemDescription,
                                    merchValueInput = merchValueInput,
                                    packageCount = packageCount,
                                    instructions = instructions,
                                    onBooked = {
                                        itemDescription = ""
                                        instructions = ""
                                        merchValueInput = ""
                                        recipientName = ""
                                        onBooked()
                                    }
                                )
                            },
                            enabled = !expired,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("confirm_booking_button")
                        ) {
                            Icon(Icons.Filled.CheckCircle, null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Confirm Cash Booking • ${MoneyUtils.formatShortUsd(q.totalFeeCents)}")
                        }
                    } else {
                        Text(
                            "Version 1 accepts cash only for the delivery fee. Drivers are not required to finance purchases.",
                            style = MaterialTheme.typography.bodySmall,
                            color = CharcoalMuted
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun QuoteRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = CharcoalMuted)
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.SemiBold
            )
        )
    }
}

@Composable
private fun CustomerTrackScreen(vm: DDeliveryViewModel) {
    val deliveries by vm.customerDeliveries.collectAsStateWithLifecycle()
    val active = deliveries.firstOrNull { !enumValueOrDefault(it.status, DeliveryStatus.COMPLETED).isTerminal }
        ?: deliveries.firstOrNull()

    if (active == null) {
        EmptyStatePanel(
            icon = Icons.Outlined.LocalShipping,
            title = "No active deliveries",
            subtitle = "Request a cash-only delivery from the Book tab to track driver assignment, verification cards, and recipient OTP."
        )
        return
    }

    val status = enumValueOrDefault(active.status, DeliveryStatus.SEARCHING_FOR_DRIVER)
    val token by vm.observeCollectionToken(active.deliveryId).collectAsStateWithLifecycle(initialValue = null)
    val events by vm.observeDeliveryEvents(active.deliveryId).collectAsStateWithLifecycle(initialValue = emptyList())
    val pickup = HarareRoutes.findById(active.pickupHubId)
    val dest = HarareRoutes.findById(active.destHubId)

    var showDisputeDialog by remember { mutableStateOf(false) }
    var showCancelDialog by remember { mutableStateOf(false) }
    var showRateDialog by remember { mutableStateOf(false) }

    val driverProgress = when {
        status.stepIndex in 0..2 -> null
        status.stepIndex in 3..5 -> 0.08f
        status == DeliveryStatus.PARCEL_COLLECTED -> 0.25f
        status == DeliveryStatus.DELIVERY_IN_PROGRESS -> 0.62f
        status.stepIndex >= 8 -> 0.96f
        else -> null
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
                Column {
                    Text(active.bookingRef, style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFamily))
                    Text("${active.packageCount}x ${active.itemDescription}", style = MaterialTheme.typography.bodySmall, color = CharcoalMuted)
                }
                DeliveryStatusBadge(status)
            }
        }

        item {
            HarareCorridorMap(
                pickup = pickup,
                destination = dest,
                distanceMeters = active.distanceMeters,
                durationMinutes = active.durationMinutes,
                height = 170.dp,
                driverProgress = driverProgress
            )
        }

        // Driver Verification Card (operationally necessary info ONLY — NO National ID exposed!)
        if (!active.assignedDriverId.isNullOrBlank()) {
            item {
                DriverVerificationCard(delivery = active, token = token)
            }
        } else if (status == DeliveryStatus.SEARCHING_FOR_DRIVER) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = AmberContainer,
                    border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.25f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Filled.Radar, null, tint = AmberWarning)
                        Column {
                            Text("Searching for an approved Harare driver", style = MaterialTheme.typography.titleSmall, color = AmberWarning)
                            Text(
                                "Switch to Driver mode (once approved in Admin) to accept this booking atomically.",
                                style = MaterialTheme.typography.bodySmall,
                                color = AsphaltCharcoal.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            }
        }

        // Recipient OTP Card (Customer/recipient ONLY — never shown to driver!)
        if (!status.isTerminal) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = PureSurface,
                    border = BorderStroke(1.dp, EmeraldTrust.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Recipient Confirmation OTP", style = MaterialTheme.typography.titleSmall, color = EmeraldTrust)
                            Text(
                                "Share ONLY with ${active.recipientName} to confirm arrival & cash payment of ${MoneyUtils.formatUsd(active.deliveryFeeCents)}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = CharcoalMuted
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = EmeraldContainer
                        ) {
                            Text(
                                active.recipientOtpDisplayForCustomer,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = EmeraldTrust,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }

        // Actions
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!status.isTerminal) {
                    OutlinedButton(
                        onClick = { showCancelDialog = true },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Filled.Cancel, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Cancel")
                    }
                }
                if (status == DeliveryStatus.COMPLETED) {
                    Button(
                        onClick = { showRateDialog = true },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Filled.Star, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Rate Driver")
                    }
                }
                OutlinedButton(
                    onClick = { showDisputeDialog = true },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.ReportProblem, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Report Issue")
                }
            }
        }

        // Lifecycle Event Timeline (append-only audit log)
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = PureSurface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader("Delivery Timeline", "Append-only event log")
                    events.forEach { ev ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 4.dp)
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(SignalOrange)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        enumValueOrDefault(ev.newStatus, DeliveryStatus.SEARCHING_FOR_DRIVER).label,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    Text(formatTimestamp(ev.createdAtMs), style = MaterialTheme.typography.labelSmall, color = CharcoalMuted)
                                }
                                Text(ev.reason, style = MaterialTheme.typography.bodySmall, color = CharcoalMuted)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCancelDialog) {
        TextReasonDialog(
            title = "Cancel Delivery ${active.bookingRef}?",
            subtitle = if (DeliveryStateMachine.isPostCollection(status))
                "Warning: Parcel already collected. Standard cancellation will be rejected by the state machine."
            else "Pre-collection cancellation is recorded in the immutable event history.",
            confirmLabel = "Confirm Cancel",
            onDismiss = { showCancelDialog = false },
            onConfirm = { reason ->
                vm.cancelDelivery(active.deliveryId, "CUSTOMER", reason)
                showCancelDialog = false
            }
        )
    }

    if (showDisputeDialog) {
        DisputeSubmissionDialog(
            onDismiss = { showDisputeDialog = false },
            onSubmit = { cat, desc ->
                vm.submitDispute(active.deliveryId, "CUSTOMER", cat, desc)
                showDisputeDialog = false
            }
        )
    }

    if (showRateDialog) {
        RateDriverDialog(
            driverName = active.assignedDriverName ?: "Driver",
            onDismiss = { showRateDialog = false },
            onSubmit = { stars, comment ->
                vm.rateDriver(active.deliveryId, stars, comment)
                showRateDialog = false
            }
        )
    }
}

@Composable
private fun DriverVerificationCard(
    delivery: DeliveryEntity,
    token: CollectionTokenEntity?
) {
    val shareText = buildString {
        appendLine("D DELIVERY — DRIVER VERIFICATION CARD")
        appendLine("Booking: ${delivery.bookingRef}")
        appendLine("Driver: ${delivery.assignedDriverName} (${delivery.assignedDriverId})")
        appendLine("Vehicle: ${enumValueOrDefault(delivery.assignedVehicleType.orEmpty(), VehicleType.MOTORBIKE).label} • ${delivery.assignedVehicleReg}")
        appendLine("Parcel: ${delivery.packageCount}x ${delivery.itemDescription}")
        appendLine("Pickup: ${delivery.pickupLabel}")
        if (token != null) {
            appendLine("Manual Verify Code: ${token.manualCodeDisplay}")
            appendLine("Status: ${if (token.used) "USED / INVALIDATED" else "SINGLE-USE ACTIVE"}")
        }
        appendLine("Verify at: verify.ddelivery.co.zw")
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = PureSurface,
        border = BorderStroke(1.5.dp, SignalOrange.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("D Delivery Verify Card", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Assigned Driver • No private IDs exposed",
                        style = MaterialTheme.typography.bodySmall,
                        color = CharcoalMuted
                    )
                }
                StatusPill(
                    label = if (token?.used == true) "USED" else "SINGLE-USE",
                    containerColor = if (token?.used == true) CrimsonContainer else EmeraldContainer,
                    contentColor = if (token?.used == true) CrimsonAlert else EmeraldTrust
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(AsphaltCharcoal),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        (delivery.assignedDriverName ?: "D").take(1).uppercase(),
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(delivery.assignedDriverName ?: "Driver", style = MaterialTheme.typography.titleMedium)
                    Text(
                        delivery.assignedDriverId.orEmpty(),
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                        color = SignalOrangeDark
                    )
                    Text(
                        "${enumValueOrDefault(delivery.assignedVehicleType.orEmpty(), VehicleType.MOTORBIKE).label} • ${delivery.assignedVehicleReg.orEmpty()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = CharcoalMuted
                    )
                }
            }

            if (token != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TokenMatrixCode(payload = token.qrPayloadForAuthorizedParty, sizeDp = 122.dp)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Manual Code for Shop:", style = MaterialTheme.typography.labelSmall, color = CharcoalMuted)
                        Text(
                            token.manualCodeDisplay,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = AsphaltCharcoal
                        )
                        Text(
                            if (token.used) "Token consumed at collection. Replay blocked."
                            else "Expires ${formatTimestamp(token.expiresAtMs)}. Valid ONLY for ${delivery.pickupLabel}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (token.used) CrimsonAlert else CharcoalMuted
                        )
                    }
                }
            }

            ShareVerificationButton(text = shareText, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun CustomerHistoryScreen(vm: DDeliveryViewModel) {
    val deliveries by vm.customerDeliveries.collectAsStateWithLifecycle()
    if (deliveries.isEmpty()) {
        EmptyStatePanel(
            icon = Icons.Outlined.ReceiptLong,
            title = "No delivery receipts yet",
            subtitle = "Completed, cancelled, and disputed deliveries appear here with permanent cash receipts."
        )
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Delivery History", style = MaterialTheme.typography.headlineMedium)
        }
        items(deliveries, key = { it.deliveryId }) { dlv ->
            val st = enumValueOrDefault(dlv.status, DeliveryStatus.COMPLETED)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = PureSurface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(dlv.bookingRef, style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily))
                        DeliveryStatusBadge(st)
                    }
                    Text("${dlv.packageCount}x ${dlv.itemDescription}", style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${dlv.pickupLabel} → ${dlv.destLabel}", style = MaterialTheme.typography.bodySmall, color = CharcoalMuted)
                    HorizontalDivider(color = SlateOutline)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Cash Fee • ${MoneyUtils.formatDistanceKm(dlv.distanceMeters)}", style = MaterialTheme.typography.bodySmall, color = CharcoalMuted)
                        Text(
                            MoneyUtils.formatUsd(dlv.deliveryFeeCents),
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                            color = AsphaltCharcoal
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomerProfileScreen(vm: DDeliveryViewModel) {
    val account by vm.activeAccount.collectAsStateWithLifecycle()
    val driver by vm.driverProfile.collectAsStateWithLifecycle()
    val otpPreview by vm.localOtpPreview.collectAsStateWithLifecycle()
    val notifications by vm.notifications.collectAsStateWithLifecycle()

    var phoneInput by remember(account?.phone) { mutableStateOf(account?.phone.orEmpty()) }
    var otpInput by remember { mutableStateOf("") }
    var showSafetyInfo by remember { mutableStateOf(false) }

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
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(SignalOrange),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                (account?.fullName ?: "U").take(1).uppercase(),
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(account?.fullName ?: "User", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "${account?.email.orEmpty().ifBlank { account?.phone.orEmpty() }} • ${account?.authProvider.orEmpty()}",
                                style = MaterialTheme.typography.bodySmall,
                                color = CharcoalMuted
                            )
                        }
                        StatusPill(
                            label = if (account?.phoneVerified == true) "PHONE OK" else "UNVERIFIED",
                            containerColor = if (account?.phoneVerified == true) EmeraldContainer else AmberContainer,
                            contentColor = if (account?.phoneVerified == true) EmeraldTrust else AmberWarning
                        )
                    }

                    if (account?.phoneVerified != true) {
                        HorizontalDivider(color = SlateOutline)
                        Text("Phone Verification (Local OTP Test Flow)", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = phoneInput,
                                onValueChange = { phoneInput = it },
                                label = { Text("Phone (+263...)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(onClick = { vm.requestLocalPhoneVerification(phoneInput) }) {
                                Text("Send")
                            }
                        }
                        if (otpPreview != null) {
                            Text(
                                "Local dev OTP (SMS gateway not connected): $otpPreview",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = AmberWarning
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = otpInput,
                                    onValueChange = { otpInput = it },
                                    label = { Text("Enter OTP") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(onClick = { vm.verifyLocalPhoneOtp(otpInput) }) {
                                    Text("Verify")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Single-account multi-surface switcher
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = PureSurface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader("Platform Surfaces", "One account switches roles without clearing history or restrictions")
                    SurfaceActionRow(
                        icon = Icons.Filled.TwoWheeler,
                        title = "Driver Mode",
                        subtitle = if (driver != null) "Status: ${enumValueOrDefault(driver!!.status, DriverApplicationStatus.DRAFT).label} • ${enumValueOrDefault(driver!!.financialStatus, DriverFinancialStatus.CLEAR).label}" else "Apply to become an approved Harare driver",
                        onClick = { vm.switchMode(AppMode.DRIVER) }
                    )
                    SurfaceActionRow(
                        icon = Icons.Filled.QrCodeScanner,
                        title = "D Delivery Verify (Shop Portal)",
                        subtitle = "Single-use QR / manual code parcel release verification",
                        onClick = { vm.switchMode(AppMode.VERIFY) }
                    )
                    SurfaceActionRow(
                        icon = Icons.Filled.AdminPanelSettings,
                        title = "Administration Dashboard",
                        subtitle = "Driver approvals, EcoCash settlements, ledger & pricing config",
                        onClick = { vm.switchMode(AppMode.ADMIN) }
                    )
                    SurfaceActionRow(
                        icon = Icons.Filled.Shield,
                        title = "About, Safety & Prohibited Items",
                        subtitle = "Zimbabwe Cyber & Data Protection notes, V1 cash-only policy",
                        onClick = { showSafetyInfo = true }
                    )
                }
            }
        }

        if (notifications.isNotEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = PureSurface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader("Notifications", "${notifications.count { !it.isRead }} unread")
                        notifications.take(8).forEach { n ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { vm.markNotificationRead(n.notificationId) }
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Filled.Notifications,
                                    contentDescription = null,
                                    tint = if (n.isRead) CharcoalMuted else SignalOrange,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(n.title, style = MaterialTheme.typography.labelLarge)
                                    Text(n.message, style = MaterialTheme.typography.bodySmall, color = CharcoalMuted)
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = { vm.signOut() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Filled.Logout, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Sign Out / Switch Account")
            }
        }
    }

    if (showSafetyInfo) {
        AlertDialog(
            onDismissRequest = { showSafetyInfo = false },
            title = { Text("D Delivery V1.2 Policies & Coverage") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("• Coverage: Harare, Zimbabwe only (initial launch). Shops do not need to install D Delivery.", style = MaterialTheme.typography.bodySmall)
                    Text("• Cash-Only V1: Customers pay the delivery fee directly to the assigned driver in cash. Cashless customer methods are intentionally disabled.", style = MaterialTheme.typography.bodySmall)
                    Text("• Financial Separation: Commission applies only to the delivery fee, never merchandise value.", style = MaterialTheme.typography.bodySmall)
                    Text("• Prohibited Items: Illegal goods, weapons, hazardous materials, cash parcels, and unsafe loads are strictly prohibited.", style = MaterialTheme.typography.bodySmall)
                    Text("• Privacy: National IDs are stored as keyed HMAC-SHA256 fingerprints for duplicate protection and are never exposed to customers or shops.", style = MaterialTheme.typography.bodySmall)
                    Text("• Integrations: Supabase Auth runs via BuildConfig secrets; SMS, external routing API, push, and automated EcoCash APIs are not active until configured.", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(onClick = { showSafetyInfo = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun SurfaceActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.small,
        color = SoftWarmSurface
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = null, tint = SignalOrange)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.labelLarge)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = CharcoalMuted)
            }
            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = CharcoalMuted)
        }
    }
}

@Composable
fun TextReasonDialog(
    title: String,
    subtitle: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = CharcoalMuted)
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reason") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(reason) }) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Back") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DisputeSubmissionDialog(
    onDismiss: () -> Unit,
    onSubmit: (DisputeCategory, String) -> Unit
) {
    var category by remember { mutableStateOf(DisputeCategory.INCORRECT_ADDRESS) }
    var expanded by remember { mutableStateOf(false) }
    var description by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Report Issue / Dispute") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                    OutlinedTextField(
                        value = category.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Category") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        DisputeCategory.entries.forEach { c ->
                            DropdownMenuItem(
                                text = { Text(c.label) },
                                onClick = {
                                    category = c
                                    expanded = false
                                }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Describe what happened") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSubmit(category, description) }) { Text("Submit Report") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun RateDriverDialog(
    driverName: String,
    onDismiss: () -> Unit,
    onSubmit: (Int, String) -> Unit
) {
    var stars by remember { mutableIntStateOf(5) }
    var comment by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rate $driverName") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                    (1..5).forEach { idx ->
                        IconButton(onClick = { stars = idx }) {
                            Icon(
                                if (idx <= stars) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                contentDescription = "$idx stars",
                                tint = SignalOrange
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it },
                    label = { Text("Comment (optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSubmit(stars, comment) }) { Text("Submit Rating") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
