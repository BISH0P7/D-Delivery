package com.example.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.db.*
import com.example.data.repository.DDeliveryRepository
import com.example.data.repository.VerifyOutcome
import com.example.data.supabase.SupabaseAuthRepository
import com.example.domain.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class FeedbackBanner(
    val message: String,
    val isError: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class DDeliveryViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val db = DDeliveryDatabase.getInstance(application)
    val repo = DDeliveryRepository(application, db)
    val supabaseAuth = SupabaseAuthRepository(application)
    private val sessionPrefs = application.getSharedPreferences("ddelivery_active_session", Context.MODE_PRIVATE)

    private val _activeAccountId = MutableStateFlow<String?>(
        sessionPrefs.getString("active_account_id", null)
    )
    val activeAccountId: StateFlow<String?> = _activeAccountId.asStateFlow()

    private val _currentMode = MutableStateFlow(AppMode.CUSTOMER)
    val currentMode: StateFlow<AppMode> = _currentMode.asStateFlow()

    private val _adminRole = MutableStateFlow(AdminRole.SUPPORT_ADMIN)
    val adminRole: StateFlow<AdminRole> = _adminRole.asStateFlow()

    private val _isAuthLoading = MutableStateFlow(false)
    val isAuthLoading: StateFlow<Boolean> = _isAuthLoading.asStateFlow()

    private val _initializationComplete = MutableStateFlow(false)
    val initializationComplete: StateFlow<Boolean> = _initializationComplete.asStateFlow()

    private val _feedback = MutableStateFlow<FeedbackBanner?>(null)
    val feedback: StateFlow<FeedbackBanner?> = _feedback.asStateFlow()

    private val _currentQuote = MutableStateFlow<PricingQuoteEntity?>(null)
    val currentQuote: StateFlow<PricingQuoteEntity?> = _currentQuote.asStateFlow()

    private val _lastVerifyOutcome = MutableStateFlow<VerifyOutcome?>(null)
    val lastVerifyOutcome: StateFlow<VerifyOutcome?> = _lastVerifyOutcome.asStateFlow()


    val isSupabaseConfigured: Boolean get() = supabaseAuth.isConfigured

    val pricingConfig: StateFlow<PricingConfigEntity> = repo.pricingConfig
        .map { it ?: PricingConfigEntity() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PricingConfigEntity())

    val activeAccount: StateFlow<AccountEntity?> = _activeAccountId
        .flatMapLatest { id -> if (id.isNullOrBlank()) flowOf(null) else repo.observeAccount(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val driverProfile: StateFlow<DriverProfileEntity?> = _activeAccountId
        .flatMapLatest { id -> if (id.isNullOrBlank()) flowOf(null) else repo.observeDriverByAccount(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val driverDocuments: StateFlow<List<DriverDocumentEntity>> = driverProfile
        .flatMapLatest { drv -> if (drv == null) flowOf(emptyList()) else repo.observeDriverDocuments(drv.driverId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val driverLedger: StateFlow<List<LedgerEntryEntity>> = driverProfile
        .flatMapLatest { drv -> if (drv == null) flowOf(emptyList()) else repo.observeDriverLedger(drv.driverId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val driverBalanceCents: StateFlow<Long> = driverProfile
        .flatMapLatest { drv -> if (drv == null) flowOf(0L) else repo.observeDriverBalance(drv.driverId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val driverSettlements: StateFlow<List<SettlementEntity>> = driverProfile
        .flatMapLatest { drv -> if (drv == null) flowOf(emptyList()) else repo.observeDriverSettlements(drv.driverId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customerDeliveries: StateFlow<List<DeliveryEntity>> = _activeAccountId
        .flatMapLatest { id -> if (id.isNullOrBlank()) flowOf(emptyList()) else repo.observeCustomerDeliveries(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val driverDeliveries: StateFlow<List<DeliveryEntity>> = driverProfile
        .flatMapLatest { drv -> if (drv == null) flowOf(emptyList()) else repo.observeDriverDeliveries(drv.driverId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val availableDeliveries: StateFlow<List<DeliveryEntity>> = repo.availableDeliveries
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allAccounts: StateFlow<List<AccountEntity>> = repo.allAccounts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allDrivers: StateFlow<List<DriverProfileEntity>> = repo.allDrivers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allDocuments: StateFlow<List<DriverDocumentEntity>> = repo.allDocuments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val identityFlags: StateFlow<List<IdentityFlagEntity>> = repo.identityFlags
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allDeliveries: StateFlow<List<DeliveryEntity>> = repo.allDeliveries
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val verificationLogs: StateFlow<List<VerificationLogEntity>> = repo.verificationLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allLedgerEntries: StateFlow<List<LedgerEntryEntity>> = repo.allLedgerEntries
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allSettlements: StateFlow<List<SettlementEntity>> = repo.allSettlements
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allRatings: StateFlow<List<RatingEntity>> = repo.allRatings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allDisputes: StateFlow<List<DisputeEntity>> = repo.allDisputes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val adminActions: StateFlow<List<AdminActionEntity>> = repo.adminActions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notifications: StateFlow<List<NotificationEntity>> = repo.notifications
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            try {
                repo.ensureDefaultsInitialized()
                val savedId = _activeAccountId.value
                if (!savedId.isNullOrBlank()) {
                val session = supabaseAuth.loadSession()
                val sessionIsValid = session != null &&
                    session.userId == savedId &&
                    session.accessToken.isNotBlank() &&
                    session.expiresAtMs > System.currentTimeMillis()
                if (!sessionIsValid) {
                    supabaseAuth.signOut()
                    sessionPrefs.edit().remove("active_account_id").apply()
                    _activeAccountId.value = null
                    _currentMode.value = AppMode.CUSTOMER
                } else {
                    val acc = repo.observeAccount(savedId).firstOrNull()
                    if (acc != null) {
                        val storedMode = enumValueOrDefault(acc.activeMode, AppMode.CUSTOMER)
                        val safeMode = if (storedMode == AppMode.ADMIN || storedMode == AppMode.VERIFY) {
                            AppMode.CUSTOMER
                        } else storedMode
                        _currentMode.value = safeMode
                        if (safeMode != storedMode) repo.switchMode(savedId, safeMode)
                    } else {
                        sessionPrefs.edit().remove("active_account_id").apply()
                        _activeAccountId.value = null
                    }
                }
                }
            } finally {
                _initializationComplete.value = true
            }
        }
    }

    fun observeDeliveryEvents(deliveryId: String): Flow<List<DeliveryEventEntity>> =
        repo.observeDeliveryEvents(deliveryId)

    fun observeCollectionToken(deliveryId: String): Flow<CollectionTokenEntity?> =
        repo.observeCollectionToken(deliveryId)

    fun clearFeedback() {
        _feedback.value = null
    }

    fun showMessage(msg: String, isError: Boolean = false) {
        _feedback.value = FeedbackBanner(msg, isError)
    }

    fun setAdminRole(role: AdminRole) {
        showMessage("Staff permissions are assigned by the server and cannot be selected in the app.", true)
    }

    // --- Authentication (Supabase + Local Workspace) ---
    fun signInWithSupabaseEmail(email: String, password: String) {
        if (email.isBlank() || password.length < 6) {
            showMessage("Enter a valid email and password (min 6 characters).", true)
            return
        }
        viewModelScope.launch {
            _isAuthLoading.value = true
            val result = supabaseAuth.signInWithEmail(email, password)
            _isAuthLoading.value = false
            result.onSuccess { session ->
                repo.createOrSyncAccount(
                    accountId = session.userId,
                    fullName = session.fullName,
                    email = session.email,
                    phone = session.phone,
                    authProvider = "SUPABASE"
                )
                setActiveAccount(session.userId)
                showMessage("Signed in via Supabase Auth.")
            }.onFailure {
                showMessage(it.message ?: "Supabase sign-in failed.", true)
            }
        }
    }

    fun signUpWithSupabaseEmail(fullName: String, email: String, phone: String, password: String) {
        if (fullName.isBlank() || email.isBlank() || password.length < 6) {
            showMessage("Enter name, email, and password (min 6 characters).", true)
            return
        }
        viewModelScope.launch {
            _isAuthLoading.value = true
            val result = supabaseAuth.signUpWithEmail(fullName, email, phone, password)
            _isAuthLoading.value = false
            result.onSuccess { session ->
                repo.createOrSyncAccount(
                    accountId = session.userId,
                    fullName = session.fullName,
                    email = session.email,
                    phone = session.phone,
                    authProvider = "SUPABASE"
                )
                setActiveAccount(session.userId)
                showMessage("Supabase account created!")
            }.onFailure {
                showMessage(it.message ?: "Supabase sign-up failed.", true)
            }
        }
    }

    fun sendSupabasePhoneOtp(phoneE164: String) {
        if (!phoneE164.startsWith("+") || phoneE164.length < 9) {
            showMessage("Use international format (e.g. +263771234567).", true)
            return
        }
        viewModelScope.launch {
            _isAuthLoading.value = true
            val result = supabaseAuth.sendPhoneOtp(phoneE164)
            _isAuthLoading.value = false
            result.onSuccess {
                showMessage("SMS OTP requested via Supabase Auth.")
            }.onFailure {
                showMessage(it.message ?: "Could not request OTP.", true)
            }
        }
    }

    fun verifySupabasePhoneOtp(phoneE164: String, code: String) {
        viewModelScope.launch {
            _isAuthLoading.value = true
            val result = supabaseAuth.verifyPhoneOtp(phoneE164, code)
            _isAuthLoading.value = false
            result.onSuccess { session ->
                repo.createOrSyncAccount(
                    accountId = session.userId,
                    fullName = session.fullName,
                    email = session.email,
                    phone = session.phone,
                    authProvider = "SUPABASE",
                    markPhoneVerified = true
                )
                setActiveAccount(session.userId)
                showMessage("Phone verified via Supabase Auth!")
            }.onFailure {
                showMessage(it.message ?: "OTP verification failed.", true)
            }
        }
    }

    fun sendSupabaseRecovery(email: String) {
        if (email.isBlank()) {
            showMessage("Enter your email address first.", true)
            return
        }
        viewModelScope.launch {
            _isAuthLoading.value = true
            val result = supabaseAuth.sendPasswordRecovery(email)
            _isAuthLoading.value = false
            result.onSuccess {
                showMessage("Recovery email requested from Supabase.")
            }.onFailure {
                showMessage(it.message ?: "Recovery failed.", true)
            }
        }
    }

    fun handleGoogleOAuthRedirect(uri: Uri) {
        if (uri.scheme != "com.aistudio.ddelivery.hrekmz" || uri.host != "login-callback") return
        viewModelScope.launch {
            _isAuthLoading.value = true
            val result = supabaseAuth.completeGoogleOAuthRedirect(uri)
            _isAuthLoading.value = false
            result.onSuccess { session ->
                repo.createOrSyncAccount(
                    accountId = session.userId,
                    fullName = session.fullName,
                    email = session.email,
                    phone = session.phone,
                    authProvider = "SUPABASE"
                )
                setActiveAccount(session.userId)
                showMessage("Signed in with Google via Supabase.")
            }.onFailure {
                showMessage(it.message ?: "Google sign-in failed.", true)
            }
        }
    }

    private fun setActiveAccount(accountId: String) {
        sessionPrefs.edit().putString("active_account_id", accountId).apply()
        _activeAccountId.value = accountId
    }

    fun signOut() {
        viewModelScope.launch {
            supabaseAuth.signOut()
            sessionPrefs.edit().remove("active_account_id").apply()
            _activeAccountId.value = null
            _currentMode.value = AppMode.CUSTOMER
            _currentQuote.value = null
            _lastVerifyOutcome.value = null
        }
    }

    fun switchMode(mode: AppMode) {
        if (mode == AppMode.ADMIN || mode == AppMode.VERIFY) {
            showMessage(
                "Privileged workspaces are disabled until server-side staff and verifier authorization is connected.",
                true
            )
            return
        }
        val id = _activeAccountId.value ?: return
        _currentMode.value = mode
        viewModelScope.launch { repo.switchMode(id, mode) }
    }


    // --- Pricing & Booking ---
    fun refreshQuote(pickupHubId: String, destHubId: String) {
        viewModelScope.launch {
            repo.createPricingQuote(pickupHubId, destHubId)
                .onSuccess { _currentQuote.value = it }
                .onFailure {
                    _currentQuote.value = null
                    showMessage(it.message ?: "Could not calculate route quote.", true)
                }
        }
    }

    fun confirmBooking(
        pickupDetail: String,
        destDetail: String,
        recipientName: String,
        category: DeliveryCategory,
        collectionMode: CollectionMode,
        itemDescription: String,
        merchValueInput: String,
        packageCount: Int,
        instructions: String,
        onBooked: () -> Unit
    ) {
        val accId = _activeAccountId.value ?: return
        val quote = _currentQuote.value
        if (quote == null) {
            showMessage("Generate a route quote first.", true)
            return
        }
        val merchCents = if (merchValueInput.isBlank()) 0L else (MoneyUtils.parseUsdToCents(merchValueInput) ?: 0L)
        viewModelScope.launch {
            repo.createDeliveryBooking(
                customerAccountId = accId,
                quoteId = quote.quoteId,
                pickupDetail = pickupDetail,
                destDetail = destDetail,
                recipientName = recipientName,
                category = category,
                collectionMode = collectionMode,
                itemDescription = itemDescription,
                declaredMerchandiseValueCents = merchCents,
                packageCount = packageCount,
                collectionInstructions = instructions
            ).onSuccess { dlv ->
                _currentQuote.value = null
                showMessage("Booking ${dlv.bookingRef} created! Searching for approved driver.")
                onBooked()
            }.onFailure {
                showMessage(it.message ?: "Booking failed.", true)
            }
        }
    }

    // --- Driver Actions ---
    fun submitDriverApplication(
        displayName: String,
        nationalId: String,
        licence: String,
        vehicleType: VehicleType,
        vehicleReg: String,
        docUris: Map<DocumentType, String>,
        docExpiries: Map<DocumentType, Long?>
    ) {
        val accId = _activeAccountId.value ?: return
        viewModelScope.launch {
            repo.submitDriverApplication(accId, displayName, nationalId, licence, vehicleType, vehicleReg, docUris, docExpiries)
                .onSuccess { showMessage("Application ${it.driverId} submitted for Verification Admin review.") }
                .onFailure { showMessage(it.message ?: "Submission failed.", true) }
        }
    }

    fun requestVehicleChange(newType: VehicleType, newReg: String) {
        val drvId = driverProfile.value?.driverId ?: return
        viewModelScope.launch {
            repo.requestVehicleChange(drvId, newType, newReg)
                .onSuccess { showMessage("Vehicle change submitted for approval.") }
                .onFailure { showMessage(it.message ?: "Vehicle change failed.", true) }
        }
    }

    fun toggleDriverOnline(online: Boolean) {
        val drvId = driverProfile.value?.driverId ?: return
        viewModelScope.launch {
            repo.setDriverOnline(drvId, online)
                .onSuccess { showMessage(if (online) "You are now online for Harare offers." else "You are now offline.") }
                .onFailure { showMessage(it.message ?: "Cannot go online.", true) }
        }
    }

    fun acceptDelivery(deliveryId: String, onAccepted: () -> Unit) {
        val drvId = driverProfile.value?.driverId ?: return
        viewModelScope.launch {
            repo.acceptDelivery(deliveryId, drvId)
                .onSuccess {
                    showMessage("Assigned ${it.bookingRef}. Single-use D Delivery Verify token issued.")
                    onAccepted()
                }
                .onFailure { showMessage(it.message ?: "Could not accept delivery.", true) }
        }
    }

    fun advanceDelivery(deliveryId: String, target: DeliveryStatus) {
        val drvId = driverProfile.value?.driverId ?: return
        viewModelScope.launch {
            repo.advanceDeliveryStatus(
                deliveryId = deliveryId,
                targetStatus = target,
                actorId = drvId,
                actorRole = "DRIVER",
                reason = "Driver updated state to ${target.label}"
            ).onSuccess {
                showMessage("Updated status: ${target.label}")
            }.onFailure {
                showMessage(it.message ?: "Status update blocked.", true)
            }
        }
    }

    fun completeDelivery(
        deliveryId: String,
        otp: String,
        cashConfirmed: Boolean,
        proofNote: String
    ) {
        val drvId = driverProfile.value?.driverId ?: return
        viewModelScope.launch {
            repo.completeDeliveryWithOtp(deliveryId, drvId, otp, cashConfirmed, proofNote)
                .onSuccess { (dlv, newBalance) ->
                    showMessage("Completed ${dlv.bookingRef}! Commission posted once. Balance: ${MoneyUtils.formatUsd(newBalance)}")
                }
                .onFailure { showMessage(it.message ?: "Completion failed.", true) }
        }
    }

    fun cancelDelivery(deliveryId: String, actorRole: String, reason: String) {
        val actorId = if (actorRole == "DRIVER") driverProfile.value?.driverId ?: "" else _activeAccountId.value ?: ""
        viewModelScope.launch {
            repo.cancelDelivery(deliveryId, actorId, actorRole, reason)
                .onSuccess { showMessage("Delivery cancelled.") }
                .onFailure { showMessage(it.message ?: "Cancellation blocked.", true) }
        }
    }

    fun submitEcoCashSettlement(amountInput: String, reference: String, evidenceUri: String?) {
        val drv = driverProfile.value ?: return
        val accId = _activeAccountId.value ?: return
        val cents = MoneyUtils.parseUsdToCents(amountInput)
        if (cents == null || cents <= 0L) {
            showMessage("Enter a valid USD amount (e.g. 10.00).", true)
            return
        }
        viewModelScope.launch {
            repo.submitEcoCashSettlement(drv.driverId, accId, cents, reference, evidenceUri)
                .onSuccess {
                    showMessage("Submitted ref ${it.ecocashReference} (AWAITING_VERIFICATION). Admin must confirm receipt to unlock.")
                }
                .onFailure { showMessage(it.message ?: "Submission failed.", true) }
        }
    }

    fun rateDriver(deliveryId: String, stars: Int, comment: String) {
        val accId = _activeAccountId.value ?: return
        viewModelScope.launch {
            repo.rateDriver(deliveryId, accId, stars, comment)
                .onSuccess { showMessage("Thank you for rating your driver!") }
                .onFailure { showMessage(it.message ?: "Rating failed.", true) }
        }
    }

    fun submitDispute(
        deliveryId: String?,
        role: String,
        category: DisputeCategory,
        description: String,
        evidenceUri: String? = null
    ) {
        val accId = _activeAccountId.value
        if (accId.isNullOrBlank()) {
            showMessage("Sign in before submitting a report.", true)
            return
        }
        viewModelScope.launch {
            repo.submitDispute(deliveryId, accId, role, category, description, evidenceUri)
                .onSuccess { showMessage("Report filed (${category.label}).") }
                .onFailure { showMessage(it.message ?: "Failed to submit report.", true) }
        }
    }

    // --- D Delivery Verify (Shopkeeper) ---
    fun verifyCollectionToken(codeOrQr: String, locationQuery: String) {
        if (codeOrQr.isBlank()) {
            showMessage("Enter a manual code or QR token payload.", true)
            return
        }
        viewModelScope.launch {
            val outcome = repo.verifyCollection(codeOrQr, locationQuery)
            _lastVerifyOutcome.value = outcome
        }
    }

    fun clearVerifyOutcome() {
        _lastVerifyOutcome.value = null
    }

    // --- Admin Actions ---
    fun adminReviewDriver(
        driverId: String,
        decision: DriverApplicationStatus,
        reason: String,
        approveVehicleChange: Boolean = false
    ) {
        val adminId = _activeAccountId.value ?: "ADMIN_DESK"
        viewModelScope.launch {
            repo.adminReviewDriver(adminId, _adminRole.value, driverId, decision, reason, approveVehicleChange)
                .onSuccess { showMessage("Driver $driverId updated to ${decision.label}.") }
                .onFailure { showMessage(it.message ?: "Action failed.", true) }
        }
    }

    fun adminReviewSettlement(settlementId: String, approve: Boolean, reason: String) {
        val adminId = _activeAccountId.value ?: "ADMIN_DESK"
        viewModelScope.launch {
            repo.adminReviewSettlement(adminId, _adminRole.value, settlementId, approve, reason)
                .onSuccess { newBal ->
                    showMessage(if (approve) "Settlement verified! New driver balance: ${MoneyUtils.formatUsd(newBal)}" else "Settlement rejected.")
                }
                .onFailure { showMessage(it.message ?: "Verification failed.", true) }
        }
    }

    fun adminPostAdjustment(driverId: String, amountInput: String, isCredit: Boolean, reason: String) {
        val adminId = _activeAccountId.value ?: "ADMIN_DESK"
        val cents = MoneyUtils.parseUsdToCents(amountInput)
        if (cents == null || cents <= 0L) {
            showMessage("Enter a valid positive adjustment amount.", true)
            return
        }
        val delta = if (isCredit) -cents else cents
        viewModelScope.launch {
            repo.adminPostLedgerAdjustment(adminId, _adminRole.value, driverId, delta, reason)
                .onSuccess { showMessage("Audited ledger adjustment posted. New balance: ${MoneyUtils.formatUsd(it)}") }
                .onFailure { showMessage(it.message ?: "Adjustment failed.", true) }
        }
    }

    fun adminUpdatePricing(
        baseInput: String,
        perKmInput: String,
        minInput: String,
        maxKmInput: String,
        commPercentInput: String,
        thresholdInput: String,
        expiryMinInput: String,
        ecocashNumber: String,
        ecocashInstructions: String,
        reason: String
    ) {
        val adminId = _activeAccountId.value ?: "ADMIN_DESK"
        val baseCents = MoneyUtils.parseUsdToCents(baseInput) ?: return showMessage("Invalid base fee.", true)
        val perKmCents = MoneyUtils.parseUsdToCents(perKmInput) ?: return showMessage("Invalid per-km fee.", true)
        val minCents = MoneyUtils.parseUsdToCents(minInput) ?: return showMessage("Invalid minimum fee.", true)
        val thresholdCents = MoneyUtils.parseUsdToCents(thresholdInput) ?: return showMessage("Invalid threshold.", true)
        val maxKm = maxKmInput.toIntOrNull() ?: return showMessage("Invalid max distance.", true)
        val commPct = commPercentInput.toDoubleOrNull() ?: return showMessage("Invalid commission %.", true)
        val commBps = (commPct * 100).toInt().coerceIn(0, 5000)
        val expiryMin = expiryMinInput.toIntOrNull() ?: return showMessage("Invalid quote expiry.", true)
        viewModelScope.launch {
            repo.adminUpdatePricingConfig(
                adminId, _adminRole.value, baseCents, perKmCents, minCents, maxKm, commBps, thresholdCents,
                expiryMin, ecocashNumber, ecocashInstructions, reason
            ).onSuccess {
                showMessage("Pricing config updated to v${it.version}. Historical quotes unchanged.")
            }.onFailure {
                showMessage(it.message ?: "Config update failed.", true)
            }
        }
    }

    fun adminResolveIdentityFlag(flagId: String, status: IdentityFlagStatus, reason: String) {
        val adminId = _activeAccountId.value ?: "ADMIN_DESK"
        viewModelScope.launch {
            repo.adminResolveIdentityFlag(adminId, _adminRole.value, flagId, status, reason)
                .onSuccess { showMessage("Identity flag marked ${status.label}.") }
                .onFailure { showMessage(it.message ?: "Action failed.", true) }
        }
    }

    fun adminResolveDispute(disputeId: String, note: String) {
        val adminId = _activeAccountId.value ?: "ADMIN_DESK"
        viewModelScope.launch {
            repo.adminResolveDispute(adminId, _adminRole.value, disputeId, note)
                .onSuccess { showMessage("Dispute resolved.") }
                .onFailure { showMessage(it.message ?: "Resolution failed.", true) }
        }
    }

    fun adminForceCancel(deliveryId: String, reason: String) {
        val adminId = _activeAccountId.value ?: "ADMIN_DESK"
        viewModelScope.launch {
            repo.cancelDelivery(deliveryId, adminId, "ADMIN", reason)
                .onSuccess { showMessage("Admin cancellation recorded in audit trail.") }
                .onFailure { showMessage(it.message ?: "Override failed.", true) }
        }
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch { repo.markNotificationRead(id) }
    }
}
