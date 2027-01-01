package com.example

import android.os.Bundle
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.domain.AppMode
import com.example.ui.DDeliveryViewModel
import com.example.ui.components.DDeliveryLogoMark
import com.example.ui.screens.AdminWorkspace
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DDeliverySplashScreen
import com.example.ui.screens.CustomerWorkspace
import com.example.ui.screens.DriverWorkspace
import com.example.ui.screens.VerifyScreen
import com.example.ui.theme.*

private data class NavTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

class MainActivity : ComponentActivity() {
    private val appViewModel: DDeliveryViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DDeliveryTheme {
                DDeliveryRootApp(vm = appViewModel)
            }
        }
        intent?.data?.let(appViewModel::handleGoogleOAuthRedirect)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.data?.let(appViewModel::handleGoogleOAuthRedirect)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DDeliveryRootApp(vm: DDeliveryViewModel = viewModel()) {
    val activeAccountId by vm.activeAccountId.collectAsStateWithLifecycle()
    val initializationComplete by vm.initializationComplete.collectAsStateWithLifecycle()
    val currentMode by vm.currentMode.collectAsStateWithLifecycle()
    val feedback by vm.feedback.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var customerTab by remember { mutableIntStateOf(0) }
    var driverTab by remember { mutableIntStateOf(0) }
    var adminTab by remember { mutableIntStateOf(0) }
    var modeMenuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(feedback) {
        feedback?.let {
            snackbarHostState.showSnackbar(
                message = it.message,
                duration = SnackbarDuration.Short
            )
            vm.clearFeedback()
        }
    }

    if (!initializationComplete) {
        DDeliverySplashScreen()
        return
    }

    if (activeAccountId.isNullOrBlank()) {
        Box(modifier = Modifier.fillMaxSize()) {
            AuthScreen(vm = vm)
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(12.dp)
            )
        }
        return
    }

    if (currentMode != AppMode.CUSTOMER) {
        BackHandler { vm.switchMode(AppMode.CUSTOMER) }
    }

    val navTabs = when (currentMode) {
        AppMode.CUSTOMER -> listOf(
            NavTab("Book", Icons.Filled.AddBox, Icons.Outlined.AddBox),
            NavTab("Track", Icons.Filled.LocalShipping, Icons.Outlined.LocalShipping),
            NavTab("History", Icons.Filled.ReceiptLong, Icons.Outlined.ReceiptLong),
            NavTab("Profile", Icons.Filled.Person, Icons.Outlined.Person)
        )
        AppMode.DRIVER -> listOf(
            NavTab("Jobs", Icons.Filled.Work, Icons.Outlined.WorkOutline),
            NavTab("Active", Icons.Filled.Navigation, Icons.Outlined.Navigation),
            NavTab("Ledger", Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
            NavTab("Docs", Icons.Filled.Badge, Icons.Outlined.Badge)
        )
        AppMode.ADMIN -> listOf(
            NavTab("Overview", Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
            NavTab("Drivers", Icons.Filled.VerifiedUser, Icons.Outlined.VerifiedUser),
            NavTab("Finance", Icons.Filled.Payments, Icons.Outlined.Payments),
            NavTab("Ops", Icons.Filled.Security, Icons.Outlined.Security)
        )
        AppMode.VERIFY -> emptyList()
    }

    val selectedTabIndex = when (currentMode) {
        AppMode.CUSTOMER -> customerTab
        AppMode.DRIVER -> driverTab
        AppMode.ADMIN -> adminTab
        AppMode.VERIFY -> 0
    }

    // Each workspace has its own visual identity instead of sharing one generic shell.
    val workspaceAccent = when (currentMode) {
        AppMode.CUSTOMER -> SignalOrange
        AppMode.DRIVER -> EmeraldTrust
        AppMode.VERIFY -> CobaltInfo
        AppMode.ADMIN -> Color(0xFF9BA8B4)
    }
    val workspaceSurface = if (currentMode == AppMode.ADMIN) Color(0xFF171D22) else PureSurface
    val workspaceText = if (currentMode == AppMode.ADMIN) PureSurface else AsphaltCharcoal
    val workspaceSubtitle = when (currentMode) {
        AppMode.CUSTOMER -> "DELIVERIES AROUND HARARE"
        AppMode.DRIVER -> "DRIVER WORKSPACE"
        AppMode.VERIFY -> "COLLECTION VERIFICATION"
        AppMode.ADMIN -> "OPERATIONS COMMAND"
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = AsphaltCharcoal,
                    contentColor = PureSurface
                )
            }
        },
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DDeliveryLogoMark(height = 32.dp)
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                when (currentMode) {
                                    AppMode.CUSTOMER -> "D Delivery"
                                    AppMode.DRIVER -> "Driver"
                                    AppMode.VERIFY -> "Verify"
                                    AppMode.ADMIN -> "Operations"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = workspaceText
                            )
                            Text(
                                workspaceSubtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (currentMode == AppMode.ADMIN) Color(0xFF9BA8B4) else CharcoalMuted
                            )
                        }
                    }
                },
                actions = {
                    Box(modifier = Modifier.padding(end = 8.dp)) {
                        FilledTonalButton(
                            onClick = { modeMenuExpanded = true },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("mode_switcher_button"),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = if (currentMode == AppMode.ADMIN) Color(0xFF2B343C) else workspaceAccent.copy(alpha = 0.12f),
                                contentColor = if (currentMode == AppMode.ADMIN) PureSurface else workspaceAccent
                            )
                        ) {
                            Icon(
                                imageVector = when (currentMode) {
                                    AppMode.CUSTOMER -> Icons.Filled.ShoppingBag
                                    AppMode.DRIVER -> Icons.Filled.TwoWheeler
                                    AppMode.VERIFY -> Icons.Filled.QrCodeScanner
                                    AppMode.ADMIN -> Icons.Filled.AdminPanelSettings
                                },
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(currentMode.label, style = MaterialTheme.typography.labelLarge)
                            Icon(Icons.Filled.ArrowDropDown, contentDescription = "Switch mode", modifier = Modifier.size(18.dp))
                        }
                        DropdownMenu(
                            expanded = modeMenuExpanded,
                            onDismissRequest = { modeMenuExpanded = false }
                        ) {
                            listOf(AppMode.CUSTOMER, AppMode.DRIVER).forEach { mode ->
                                DropdownMenuItem(
                                    text = { Text(mode.label) },
                                    leadingIcon = {
                                        Icon(
                                            when (mode) {
                                                AppMode.CUSTOMER -> Icons.Filled.ShoppingBag
                                                AppMode.DRIVER -> Icons.Filled.TwoWheeler
                                                AppMode.VERIFY -> Icons.Filled.QrCodeScanner
                                                AppMode.ADMIN -> Icons.Filled.AdminPanelSettings
                                            },
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        vm.switchMode(mode)
                                        modeMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = workspaceSurface,
                    titleContentColor = workspaceText
                )
            )
        },
        bottomBar = {
            if (navTabs.isNotEmpty()) {
                NavigationBar(
                    containerColor = workspaceSurface,
                    tonalElevation = 0.dp
                ) {
                    navTabs.forEachIndexed { idx, tab ->
                        val selected = selectedTabIndex == idx
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                when (currentMode) {
                                    AppMode.CUSTOMER -> customerTab = idx
                                    AppMode.DRIVER -> driverTab = idx
                                    AppMode.ADMIN -> adminTab = idx
                                    AppMode.VERIFY -> Unit
                                }
                            },
                            icon = {
                                Icon(
                                    if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label
                                )
                            },
                            label = { Text(tab.label, maxLines = 1) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = workspaceAccent,
                                selectedTextColor = workspaceAccent,
                                indicatorColor = workspaceAccent.copy(alpha = 0.14f),
                                unselectedIconColor = if (currentMode == AppMode.ADMIN) Color(0xFF9BA8B4) else CharcoalMuted,
                                unselectedTextColor = if (currentMode == AppMode.ADMIN) Color(0xFF9BA8B4) else CharcoalMuted
                            ),
                            modifier = Modifier.testTag("nav_${currentMode.name.lowercase()}_${tab.label.lowercase()}")
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentMode) {
                AppMode.CUSTOMER -> CustomerWorkspace(
                    vm = vm,
                    selectedTab = customerTab,
                    onSelectTab = { customerTab = it }
                )
                AppMode.DRIVER -> DriverWorkspace(
                    vm = vm,
                    selectedTab = driverTab,
                    onSelectTab = { driverTab = it }
                )
                AppMode.VERIFY -> VerifyScreen(vm = vm)
                AppMode.ADMIN -> AdminWorkspace(
                    vm = vm,
                    selectedTab = adminTab
                )
            }
        }
    }
}
