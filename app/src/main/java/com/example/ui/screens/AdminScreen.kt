package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.*
import com.example.ui.DDeliveryViewModel
import com.example.ui.components.*
import com.example.ui.theme.*

@Composable
fun AdminWorkspace(
    vm: DDeliveryViewModel,
    selectedTab: Int
) {
    val activeRole by vm.adminRole.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize()) {
        // Least-privilege Role Selector Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AdminRole.entries.forEach { role ->
                FilterChip(
                    selected = activeRole == role,
                    onClick = { vm.setAdminRole(role) },
                    label = { Text(role.label, maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AsphaltCharcoal,
                        selectedLabelColor = PureSurface
                    )
                )
            }
        }

        when (selectedTab) {
            0 -> AdminOverviewTab(vm)
            1 -> AdminDriversTab(vm)
            2 -> AdminFinanceTab(vm)
            else -> AdminOpsAuditTab(vm)
        }
    }
}

@Composable
private fun AdminOverviewTab(vm: DDeliveryViewModel) {
    val accounts by vm.allAccounts.collectAsStateWithLifecycle()
    val drivers by vm.allDrivers.collectAsStateWithLifecycle()
    val deliveries by vm.allDeliveries.collectAsStateWithLifecycle()
    val ledger by vm.allLedgerEntries.collectAsStateWithLifecycle()
    val settlements by vm.allSettlements.collectAsStateWithLifecycle()
    val disputes by vm.allDisputes.collectAsStateWithLifecycle()
    val flags by vm.identityFlags.collectAsStateWithLifecycle()
    val config by vm.pricingConfig.collectAsStateWithLifecycle()

    val approvedDrivers = drivers.count { it.status == DriverApplicationStatus.APPROVED.name }
    val pendingDrivers = drivers.count {
        it.status == DriverApplicationStatus.SUBMITTED.name || it.status == DriverApplicationStatus.UNDER_REVIEW.name
    }
    val completed = deliveries.filter { it.status == DeliveryStatus.COMPLETED.name }
    val cashDeclared = completed.filter { it.cashDeclaredByDriver }.sumOf { it.deliveryFeeCents }
    val commTotal = ledger.filter { it.entryType == LedgerEntryType.COMMISSION_DUE.name }.sumOf { it.amountCents }
    val settledTotal = ledger.filter { it.entryType == LedgerEntryType.SETTLEMENT_VERIFIED.name }.sumOf { -it.amountCents }
    val outstanding = ledger.sumOf { it.amountCents }
    val driversAtThreshold = drivers.count { d ->
        ledger.filter { it.driverId == d.driverId }.sumOf { it.amountCents } >= config.thresholdCents
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Admin Overview", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Audited local engine • Live metrics computed from Room ledger & event records",
                style = MaterialTheme.typography.bodySmall,
                color = CharcoalMuted
            )
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiTile("Accounts", "${accounts.size}", AsphaltCharcoal, Modifier.weight(1f))
                KpiTile("Approved Drv.", "$approvedDrivers", EmeraldTrust, Modifier.weight(1f))
                KpiTile("Pending Apps", "$pendingDrivers", AmberWarning, Modifier.weight(1f))
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiTile("Deliveries", "${deliveries.size}", SignalOrange, Modifier.weight(1f))
                KpiTile("Completed", "${completed.size}", EmeraldTrust, Modifier.weight(1f))
                KpiTile("Open Disputes", "${disputes.count { it.status != DisputeStatus.RESOLVED.name }}", CrimsonAlert, Modifier.weight(1f))
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiTile("Cash Declared", MoneyUtils.formatShortUsd(cashDeclared), AsphaltCharcoal, Modifier.weight(1f))
                KpiTile("Comm. Accrued", MoneyUtils.formatShortUsd(commTotal), AmberWarning, Modifier.weight(1f))
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiTile("Verified Settled", MoneyUtils.formatShortUsd(settledTotal), CobaltInfo, Modifier.weight(1f))
                KpiTile("Outstanding", MoneyUtils.formatShortUsd(outstanding), if (outstanding > 0) CrimsonAlert else EmeraldTrust, Modifier.weight(1f))
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiTile("Drivers ≥ Thr.", "$driversAtThreshold", CrimsonAlert, Modifier.weight(1f))
                KpiTile("Pending EcoCash", "${settlements.count { it.status == SettlementStatus.AWAITING_VERIFICATION.name }}", AmberWarning, Modifier.weight(1f))
                KpiTile("ID Flags", "${flags.count { it.status == IdentityFlagStatus.OPEN.name }}", SignalOrange, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun AdminDriversTab(vm: DDeliveryViewModel) {
    val drivers by vm.allDrivers.collectAsStateWithLifecycle()
    val flags by vm.identityFlags.collectAsStateWithLifecycle()
    var targetDriverId by remember { mutableStateOf<String?>(null) }
    var targetDecision by remember { mutableStateOf<DriverApplicationStatus?>(null) }
    var approveVehicle by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { SectionHeader("Driver Applications & Status", "${drivers.size} profiles") }
        if (drivers.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Filled.Badge,
                    title = "No driver applications yet",
                    subtitle = "Submit an application in Driver Mode to review, approve, reject, or inspect HMAC duplicate signals here."
                )
            }
        } else {
            items(drivers, key = { it.driverId }) { drv ->
                val st = enumValueOrDefault(drv.status, DriverApplicationStatus.DRAFT)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = PureSurface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(drv.displayName, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${drv.driverId} • ${drv.vehicleReg}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                                    color = CharcoalMuted
                                )
                            }
                            DriverStatusBadge(st)
                        }
                        if (!drv.pendingVehicleChangeReg.isNullOrBlank()) {
                            Text(
                                "Pending Vehicle Change: ${drv.pendingVehicleChangeType} (${drv.pendingVehicleChangeReg})",
                                style = MaterialTheme.typography.bodySmall,
                                color = AmberWarning
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = {
                                    targetDriverId = drv.driverId
                                    targetDecision = DriverApplicationStatus.APPROVED
                                    approveVehicle = !drv.pendingVehicleChangeReg.isNullOrBlank()
                                },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Text("Approve")
                            }
                            OutlinedButton(
                                onClick = {
                                    targetDriverId = drv.driverId
                                    targetDecision = DriverApplicationStatus.MORE_INFORMATION_REQUIRED
                                    approveVehicle = false
                                },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Text("Info")
                            }
                            OutlinedButton(
                                onClick = {
                                    targetDriverId = drv.driverId
                                    targetDecision = DriverApplicationStatus.SUSPENDED
                                    approveVehicle = false
                                },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Text("Suspend")
                            }
                        }
                    }
                }
            }
        }

        if (flags.isNotEmpty()) {
            item { SectionHeader("HMAC Duplicate Identity Flags", "Requires human investigation before restricting") }
            items(flags, key = { it.flagId }) { flag ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = AmberContainer,
                    border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.35f))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${flag.driverId} ↔ ${flag.relatedDriverId} (${flag.signalType})", style = MaterialTheme.typography.labelLarge)
                        Text(flag.evidenceSummary, style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                vm.adminResolveIdentityFlag(flag.flagId, IdentityFlagStatus.CLEARED, "Cleared after manual review")
                            }) { Text("Clear") }
                            OutlinedButton(onClick = {
                                vm.adminResolveIdentityFlag(flag.flagId, IdentityFlagStatus.RESTRICTED, "Restricted pending identity verification")
                            }) { Text("Restrict") }
                        }
                    }
                }
            }
        }
    }

    if (targetDriverId != null && targetDecision != null) {
        TextReasonDialog(
            title = "Set $targetDriverId → ${targetDecision!!.label}",
            subtitle = "Every verification decision records your admin role, timestamp, and reason in the append-only audit log.",
            confirmLabel = "Record Decision",
            onDismiss = { targetDriverId = null; targetDecision = null },
            onConfirm = { reason ->
                vm.adminReviewDriver(targetDriverId!!, targetDecision!!, reason, approveVehicle)
                targetDriverId = null
                targetDecision = null
            }
        )
    }
}

@Composable
private fun AdminFinanceTab(vm: DDeliveryViewModel) {
    val config by vm.pricingConfig.collectAsStateWithLifecycle()
    val settlements by vm.allSettlements.collectAsStateWithLifecycle()
    val drivers by vm.allDrivers.collectAsStateWithLifecycle()
    val ledger by vm.allLedgerEntries.collectAsStateWithLifecycle()

    var baseInput by remember(config.version) { mutableStateOf("%.2f".format(config.baseFeeCents / 100.0)) }
    var perKmInput by remember(config.version) { mutableStateOf("%.2f".format(config.perKmCents / 100.0)) }
    var minInput by remember(config.version) { mutableStateOf("%.2f".format(config.minFeeCents / 100.0)) }
    var maxKmInput by remember(config.version) { mutableStateOf("${config.maxDistanceKm}") }
    var commPctInput by remember(config.version) { mutableStateOf("${config.commissionBps / 100.0}") }
    var thresholdInput by remember(config.version) { mutableStateOf("%.2f".format(config.thresholdCents / 100.0)) }
    var expiryInput by remember(config.version) { mutableStateOf("${config.quoteExpiryMinutes}") }
    var ecocashNumber by remember(config.version) { mutableStateOf(config.ecocashReceivingNumber) }
    var ecocashInstr by remember(config.version) { mutableStateOf(config.ecocashInstructions) }
    var configReason by remember { mutableStateOf("") }

    var reviewTargetId by remember { mutableStateOf<String?>(null) }
    var reviewApprove by remember { mutableStateOf(true) }
    var adjustDriverId by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { SectionHeader("EcoCash Settlements Queue", "Self-approval blocked; verified references are unique") }
        if (settlements.isEmpty()) {
            item { Text("No settlement submissions yet.", style = MaterialTheme.typography.bodySmall, color = CharcoalMuted) }
        } else {
            items(settlements, key = { it.settlementId }) { s ->
                val st = enumValueOrDefault(s.status, SettlementStatus.AWAITING_VERIFICATION)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = PureSurface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${s.ecocashReference} • ${MoneyUtils.formatUsd(s.amountCents)}", style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily))
                            StatusPill(
                                label = st.label,
                                containerColor = if (st == SettlementStatus.VERIFIED) EmeraldContainer else if (st == SettlementStatus.REJECTED) CrimsonContainer else AmberContainer,
                                contentColor = if (st == SettlementStatus.VERIFIED) EmeraldTrust else if (st == SettlementStatus.REJECTED) CrimsonAlert else AmberWarning
                            )
                        }
                        Text("Driver: ${s.driverId} • To: ${s.receivingNumberSnapshot}", style = MaterialTheme.typography.bodySmall, color = CharcoalMuted)
                        if (st == SettlementStatus.AWAITING_VERIFICATION) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { reviewTargetId = s.settlementId; reviewApprove = true },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Verify Receipt") }
                                OutlinedButton(
                                    onClick = { reviewTargetId = s.settlementId; reviewApprove = false },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Reject") }
                            }
                        }
                    }
                }
            }
        }

        if (drivers.isNotEmpty()) {
            item { SectionHeader("Driver Balances & Adjustments", "Append-only adjustment entries only") }
            items(drivers, key = { "bal_${it.driverId}" }) { d ->
                val bal = ledger.filter { it.driverId == d.driverId }.sumOf { it.amountCents }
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
                        Column {
                            Text("${d.displayName} (${d.driverId})", style = MaterialTheme.typography.labelLarge)
                            Text("Derived balance: ${MoneyUtils.formatUsd(bal)}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily))
                        }
                        TextButton(onClick = { adjustDriverId = d.driverId }) {
                            Text("Adjust")
                        }
                    }
                }
            }
        }

        // Configurable Pricing & EcoCash Settings
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = PureSurface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader("Pricing & Threshold Config", "Version v${config.version} (historical prices unaffected)")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(baseInput, { baseInput = it }, label = { Text("Base ($)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(perKmInput, { perKmInput = it }, label = { Text("Per km ($)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(minInput, { minInput = it }, label = { Text("Min ($)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(commPctInput, { commPctInput = it }, label = { Text("Comm. %") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(thresholdInput, { thresholdInput = it }, label = { Text("Threshold ($)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(maxKmInput, { maxKmInput = it }, label = { Text("Max km") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(expiryInput, { expiryInput = it }, label = { Text("Quote Expiry (minutes)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(ecocashNumber, { ecocashNumber = it }, label = { Text("Authorised EcoCash Receiving Number") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(ecocashInstr, { ecocashInstr = it }, label = { Text("EcoCash Payment Instructions") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(configReason, { configReason = it }, label = { Text("Audit Reason *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            vm.adminUpdatePricing(
                                baseInput, perKmInput, minInput, maxKmInput, commPctInput,
                                thresholdInput, expiryInput, ecocashNumber, ecocashInstr, configReason
                            )
                            configReason = ""
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Save Versioned Config")
                    }
                }
            }
        }
    }

    if (reviewTargetId != null) {
        TextReasonDialog(
            title = if (reviewApprove) "Verify EcoCash Receipt?" else "Reject Settlement?",
            subtitle = "Confirm you independently verified the receiving account statement. Self-approval is blocked by the repository engine.",
            confirmLabel = if (reviewApprove) "Verify & Credit" else "Reject",
            onDismiss = { reviewTargetId = null },
            onConfirm = { reason ->
                vm.adminReviewSettlement(reviewTargetId!!, reviewApprove, reason)
                reviewTargetId = null
            }
        )
    }

    if (adjustDriverId != null) {
        var amt by remember { mutableStateOf("") }
        var isCredit by remember { mutableStateOf(true) }
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { adjustDriverId = null },
            title = { Text("Append-Only Adjustment ($adjustDriverId)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(amt, { amt = it }, label = { Text("Amount (USD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(isCredit, { isCredit = it })
                        Text("Credit (reduces owed balance)")
                    }
                    OutlinedTextField(reason, { reason = it }, label = { Text("Mandatory audit reason") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    vm.adminPostAdjustment(adjustDriverId!!, amt, isCredit, reason)
                    adjustDriverId = null
                }) { Text("Post Entry") }
            },
            dismissButton = { TextButton(onClick = { adjustDriverId = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun AdminOpsAuditTab(vm: DDeliveryViewModel) {
    val disputes by vm.allDisputes.collectAsStateWithLifecycle()
    val actions by vm.adminActions.collectAsStateWithLifecycle()
    val deliveries by vm.allDeliveries.collectAsStateWithLifecycle()
    var cancelTarget by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { SectionHeader("Disputes & Incidents", "${disputes.size} logged") }
        if (disputes.isEmpty()) {
            item { Text("No disputes filed.", style = MaterialTheme.typography.bodySmall, color = CharcoalMuted) }
        } else {
            items(disputes, key = { it.disputeId }) { d ->
                val cat = enumValueOrDefault(d.category, DisputeCategory.MISCONDUCT)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = PureSurface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${cat.label} • ${d.status}", style = MaterialTheme.typography.labelLarge)
                        Text(d.description, style = MaterialTheme.typography.bodySmall)
                        if (d.status != DisputeStatus.RESOLVED.name) {
                            OutlinedButton(onClick = { vm.adminResolveDispute(d.disputeId, "Resolved via Operations Admin review") }) {
                                Text("Mark Resolved")
                            }
                        }
                    }
                }
            }
        }

        if (deliveries.any { !enumValueOrDefault(it.status, DeliveryStatus.COMPLETED).isTerminal }) {
            item { SectionHeader("Active Deliveries (Audited Override)") }
            items(deliveries.filter { !enumValueOrDefault(it.status, DeliveryStatus.COMPLETED).isTerminal }, key = { "adm_${it.deliveryId}" }) { dlv ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(dlv.bookingRef, style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily))
                        Text(dlv.status, style = MaterialTheme.typography.bodySmall, color = CharcoalMuted)
                    }
                    TextButton(onClick = { cancelTarget = dlv.deliveryId }) {
                        Text("Force Cancel", color = CrimsonAlert)
                    }
                }
            }
        }

        item { SectionHeader("Append-Only Admin Audit Trail", "${actions.size} records") }
        items(actions, key = { it.actionId }) { a ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.small,
                color = SoftWarmSurface
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(a.actionType, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                        Text(formatTimestamp(a.createdAtMs), style = MaterialTheme.typography.labelSmall, color = CharcoalMuted)
                    }
                    Text("Role: ${a.adminRole} • Target: ${a.targetId}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily), color = CharcoalMuted)
                    Text("Reason: ${a.reason}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }

    if (cancelTarget != null) {
        TextReasonDialog(
            title = "Audited Admin Cancellation",
            subtitle = "Overrides are logged permanently in admin_actions and delivery_events.",
            confirmLabel = "Override Cancel",
            onDismiss = { cancelTarget = null },
            onConfirm = { reason ->
                vm.adminForceCancel(cancelTarget!!, reason)
                cancelTarget = null
            }
        )
    }
}
