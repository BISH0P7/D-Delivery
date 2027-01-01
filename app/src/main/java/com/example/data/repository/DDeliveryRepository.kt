package com.example.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.example.data.db.*
import com.example.domain.*
import kotlinx.coroutines.flow.Flow

data class VerifyOutcome(
    val authorized: Boolean,
    val headline: String,
    val detail: String,
    val bookingRef: String? = null,
    val driverName: String? = null,
    val driverPublicId: String? = null,
    val vehicleType: String? = null,
    val vehicleReg: String? = null,
    val pickupLabel: String? = null,
    val parcelDescription: String? = null
)

/**
 * Authoritative on-device engine enforcing D Delivery V1.2 non-negotiable business rules.
 * Designed behind a clean repository contract so Supabase/PostgreSQL RPC calls can replace
 * local transactions once backend credentials & Edge Functions are deployed.
 */
class DDeliveryRepository(
    private val context: Context,
    private val db: DDeliveryDatabase
) {
    private val dao = db.dao()

    val pricingConfig: Flow<PricingConfigEntity?> = dao.observePricingConfig()
    val allAccounts: Flow<List<AccountEntity>> = dao.observeAllAccounts()
    val allDrivers: Flow<List<DriverProfileEntity>> = dao.observeAllDrivers()
    val allDocuments: Flow<List<DriverDocumentEntity>> = dao.observeAllDocuments()
    val identityFlags: Flow<List<IdentityFlagEntity>> = dao.observeIdentityFlags()
    val allDeliveries: Flow<List<DeliveryEntity>> = dao.observeAllDeliveries()
    val availableDeliveries: Flow<List<DeliveryEntity>> = dao.observeAvailableDeliveries()
    val verificationLogs: Flow<List<VerificationLogEntity>> = dao.observeVerificationLogs()
    val allLedgerEntries: Flow<List<LedgerEntryEntity>> = dao.observeAllLedgerEntries()
    val allSettlements: Flow<List<SettlementEntity>> = dao.observeAllSettlements()
    val allRatings: Flow<List<RatingEntity>> = dao.observeAllRatings()
    val allDisputes: Flow<List<DisputeEntity>> = dao.observeAllDisputes()
    val adminActions: Flow<List<AdminActionEntity>> = dao.observeAdminActions()
    val notifications: Flow<List<NotificationEntity>> = dao.observeAllNotifications()
    val recentEvents: Flow<List<DeliveryEventEntity>> = dao.observeRecentDeliveryEvents()

    fun observeAccount(accountId: String) = dao.observeAccount(accountId)
    fun observeDriverByAccount(accountId: String) = dao.observeDriverByAccount(accountId)
    fun observeDriverDocuments(driverId: String) = dao.observeDriverDocuments(driverId)
    fun observeDriverLedger(driverId: String) = dao.observeDriverLedger(driverId)
    fun observeDriverBalance(driverId: String) = dao.observeDriverOutstandingBalanceCents(driverId)
    fun observeDriverSettlements(driverId: String) = dao.observeDriverSettlements(driverId)
    fun observeCustomerDeliveries(accountId: String) = dao.observeCustomerDeliveries(accountId)
    fun observeDriverDeliveries(driverId: String) = dao.observeDriverDeliveries(driverId)
    fun observeDeliveryEvents(deliveryId: String) = dao.observeDeliveryEvents(deliveryId)
    fun observeCollectionToken(deliveryId: String) = dao.observeCollectionToken(deliveryId)

    suspend fun ensureDefaultsInitialized() {
        if (dao.getPricingConfig() == null) {
            dao.upsertPricingConfig(PricingConfigEntity())
        }
    }

    suspend fun createOrSyncAccount(
        accountId: String,
        fullName: String,
        email: String,
        phone: String,
        authProvider: String,
        markPhoneVerified: Boolean = false
    ): AccountEntity {
        val existing = dao.getAccount(accountId)
        val account = if (existing != null) {
            existing.copy(
                fullName = fullName.ifBlank { existing.fullName },
                email = email.ifBlank { existing.email },
                phone = phone.ifBlank { existing.phone },
                authProvider = authProvider,
                phoneVerified = existing.phoneVerified || markPhoneVerified
            )
        } else {
            AccountEntity(
                accountId = accountId,
                fullName = fullName.trim().ifBlank { "Harare User" },
                email = email.trim(),
                phone = phone.trim(),
                phoneVerified = markPhoneVerified,
                authProvider = authProvider,
                activeMode = AppMode.CUSTOMER.name
            )
        }
        dao.upsertAccount(account)
        return account
    }

    suspend fun switchMode(accountId: String, newMode: AppMode): Result<AccountEntity> {
        val account = dao.getAccount(accountId)
            ?: return Result.failure(IllegalStateException("Account not found."))
        val updated = account.copy(activeMode = newMode.name)
        dao.upsertAccount(updated)
        return Result.success(updated)
    }

    suspend fun requestLocalPhoneOtp(accountId: String, phone: String): Result<String> {
        val account = dao.getAccount(accountId)
            ?: return Result.failure(IllegalStateException("Account not found."))
        val otp = SecurityCrypto.generateNumericOtp(6)
        dao.upsertAccount(
            account.copy(
                phone = phone.trim(),
                pendingOtpHash = SecurityCrypto.sha256Hex(otp),
                pendingOtpExpiresAtMs = System.currentTimeMillis() + 5 * 60_000L
            )
        )
        return Result.success(otp)
    }

    suspend fun verifyLocalPhoneOtp(accountId: String, otp: String): Result<Unit> {
        val account = dao.getAccount(accountId)
            ?: return Result.failure(IllegalStateException("Account not found."))
        val hash = account.pendingOtpHash
            ?: return Result.failure(IllegalStateException("No verification code requested."))
        val expires = account.pendingOtpExpiresAtMs ?: 0L
        if (System.currentTimeMillis() > expires) {
            return Result.failure(IllegalStateException("OTP expired. Request a new code."))
        }
        if (!SecurityCrypto.constantTimeEqualsHex(hash, SecurityCrypto.sha256Hex(otp))) {
            return Result.failure(IllegalStateException("Invalid OTP code."))
        }
        dao.upsertAccount(
            account.copy(phoneVerified = true, pendingOtpHash = null, pendingOtpExpiresAtMs = null)
        )
        return Result.success(Unit)
    }

    // --- Driver Onboarding & Identity Protection ---
    suspend fun submitDriverApplication(
        accountId: String,
        displayName: String,
        nationalIdRaw: String,
        licenceRaw: String,
        vehicleType: VehicleType,
        vehicleRegRaw: String,
        docUris: Map<DocumentType, String>,
        docExpiries: Map<DocumentType, Long?>
    ): Result<DriverProfileEntity> = db.withTransaction {
        if (displayName.isBlank() || nationalIdRaw.isBlank() || licenceRaw.isBlank() || vehicleRegRaw.isBlank()) {
            return@withTransaction Result.failure(
                IllegalArgumentException("Name, National ID, driver's licence, and vehicle registration are required.")
            )
        }
        val missingDocs = DocumentType.entries.filter { it.required && docUris[it].isNullOrBlank() }
        if (missingDocs.isNotEmpty()) {
            return@withTransaction Result.failure(
                IllegalArgumentException("Missing required documents: ${missingDocs.joinToString { it.label }}")
            )
        }

        val existing = dao.getDriverByAccount(accountId)
        val driverId = existing?.driverId ?: SecurityCrypto.generateDriverPublicId()
        val natHmac = SecurityCrypto.hmacIdentityFingerprint(context, nationalIdRaw)
        val licHmac = SecurityCrypto.hmacIdentityFingerprint(context, licenceRaw)
        val regHmac = SecurityCrypto.hmacIdentityFingerprint(context, vehicleRegRaw)

        val profile = (existing ?: DriverProfileEntity(
            driverId = driverId,
            accountId = accountId,
            displayName = displayName.trim()
        )).copy(
            displayName = displayName.trim(),
            vehicleType = vehicleType.name,
            vehicleReg = vehicleRegRaw.trim().uppercase(),
            nationalIdHmac = natHmac,
            licenceHmac = licHmac,
            vehicleRegHmac = regHmac,
            selfieUri = docUris[DocumentType.SELFIE] ?: existing?.selfieUri,
            status = DriverApplicationStatus.SUBMITTED.name,
            reviewReason = "Awaiting verification administrator review.",
            updatedAtMs = System.currentTimeMillis()
        )
        dao.upsertDriver(profile)

        DocumentType.entries.forEach { docType ->
            val uri = docUris[docType]
            if (!uri.isNullOrBlank()) {
                dao.upsertDocument(
                    DriverDocumentEntity(
                        docId = "${driverId}_${docType.name}",
                        driverId = driverId,
                        docType = docType.name,
                        localUri = uri,
                        expiryEpochMs = docExpiries[docType],
                        status = DocumentReviewStatus.PENDING.name,
                        reviewReason = "",
                        updatedAtMs = System.currentTimeMillis()
                    )
                )
            }
        }

        // Keyed HMAC-SHA256 duplicate-identity signal detection
        val matches = dao.findPotentialDuplicateDrivers(driverId, natHmac, licHmac, regHmac)
        matches.forEach { other ->
            val signal = when {
                natHmac.isNotEmpty() && other.nationalIdHmac == natHmac -> "NATIONAL_ID_MATCH"
                licHmac.isNotEmpty() && other.licenceHmac == licHmac -> "LICENCE_MATCH"
                else -> "VEHICLE_REG_MATCH"
            }
            dao.upsertIdentityFlag(
                IdentityFlagEntity(
                    flagId = SecurityCrypto.generateId("flag"),
                    driverId = driverId,
                    relatedDriverId = other.driverId,
                    signalType = signal,
                    status = IdentityFlagStatus.OPEN.name,
                    evidenceSummary = "Matched keyed HMAC-SHA256 signal ($signal) against ${other.driverId}. Requires admin investigation (shared vehicles/families are not automatic fraud)."
                )
            )
            pushNotification(
                accountId,
                "Identity Review Flagged",
                "A duplicate verification signal was flagged for review. You can submit an appeal if this is a shared vehicle or family phone.",
                "DRIVER"
            )
        }

        pushNotification(
            accountId,
            "Driver Application Submitted",
            "Application $driverId is SUBMITTED for Verification Admin review.",
            "DRIVER"
        )
        Result.success(profile)
    }

    suspend fun requestVehicleChange(
        driverId: String,
        newType: VehicleType,
        newReg: String
    ): Result<Unit> {
        val driver = dao.getDriverById(driverId)
            ?: return Result.failure(IllegalStateException("Driver profile not found."))
        if (newReg.isBlank()) return Result.failure(IllegalArgumentException("Enter the new vehicle registration."))
        dao.upsertDriver(
            driver.copy(
                pendingVehicleChangeType = newType.name,
                pendingVehicleChangeReg = newReg.trim().uppercase(),
                updatedAtMs = System.currentTimeMillis()
            )
        )
        pushNotification(
            driver.accountId,
            "Vehicle Change Pending Review",
            "Requested change to ${newType.label} (${newReg.trim().uppercase()}). Existing identity & financial history preserved.",
            "DRIVER"
        )
        return Result.success(Unit)
    }

    // --- Driver Eligibility Enforcement (Authoritative backend-style checks) ---
    suspend fun checkDriverEligibility(driverId: String): Result<DriverProfileEntity> {
        val driver = dao.getDriverById(driverId)
            ?: return Result.failure(IllegalStateException("Driver profile not found."))
        val config = dao.getPricingConfig() ?: PricingConfigEntity()
        val appStatus = enumValueOrDefault(driver.status, DriverApplicationStatus.DRAFT)
        if (appStatus != DriverApplicationStatus.APPROVED) {
            return Result.failure(IllegalStateException("Driver status is ${appStatus.label}. Approval is required."))
        }
        val balance = dao.getDriverOutstandingBalanceCents(driverId)
        if (balance >= config.thresholdCents) {
            if (driver.financialStatus != DriverFinancialStatus.PAYMENT_REQUIRED.name) {
                dao.upsertDriver(
                    driver.copy(financialStatus = DriverFinancialStatus.PAYMENT_REQUIRED.name, isOnline = false)
                )
            }
            return Result.failure(
                IllegalStateException(
                    "PAYMENT_REQUIRED: Outstanding commission ${MoneyUtils.formatUsd(balance)} meets or exceeds the ${MoneyUtils.formatUsd(config.thresholdCents)} threshold. Settle via EcoCash and await admin verification."
                )
            )
        }
        val now = System.currentTimeMillis()
        val docs = dao.getDriverDocuments(driverId)
        val expiredMandatory = docs.firstOrNull { doc ->
            val dt = enumValueOrDefault(doc.docType, DocumentType.SELFIE)
            dt.required && dt.requiresExpiry && doc.expiryEpochMs != null && doc.expiryEpochMs < now
        }
        if (expiredMandatory != null) {
            val dt = enumValueOrDefault(expiredMandatory.docType, DocumentType.DRIVERS_LICENCE)
            return Result.failure(
                IllegalStateException("Expired document (${dt.label}) prevents accepting new deliveries until renewed and approved.")
            )
        }
        return Result.success(driver)
    }

    suspend fun setDriverOnline(driverId: String, online: Boolean): Result<Unit> {
        val driver = dao.getDriverById(driverId)
            ?: return Result.failure(IllegalStateException("Driver profile not found."))
        if (online) {
            val eligible = checkDriverEligibility(driverId)
            if (eligible.isFailure) return Result.failure(eligible.exceptionOrNull()!!)
        }
        dao.upsertDriver(driver.copy(isOnline = online, updatedAtMs = System.currentTimeMillis()))
        return Result.success(Unit)
    }

    // --- Pricing Quotes ---
    suspend fun createPricingQuote(pickupHubId: String, destHubId: String): Result<PricingQuoteEntity> {
        val config = dao.getPricingConfig() ?: PricingConfigEntity()
        val pickup = HarareRoutes.findById(pickupHubId)
        val dest = HarareRoutes.findById(destHubId)
        val route = HarareRoutes.estimateRoadRoute(pickup, dest)
        if (route.distanceMeters > config.maxDistanceKm * 1000) {
            return Result.failure(
                IllegalArgumentException(
                    "Route (${MoneyUtils.formatDistanceKm(route.distanceMeters)}) exceeds maximum allowed distance (${config.maxDistanceKm} km)."
                )
            )
        }
        val (distFee, totalFee) = MoneyUtils.calculateDeliveryFeeCents(
            route.distanceMeters,
            config.baseFeeCents,
            config.perKmCents,
            config.minFeeCents
        )
        val commCents = MoneyUtils.calculateCommissionCents(totalFee, config.commissionBps)
        val earningsCents = totalFee - commCents
        val now = System.currentTimeMillis()
        val quote = PricingQuoteEntity(
            quoteId = SecurityCrypto.generateId("qte"),
            configVersion = config.version,
            pickupHubId = pickup.id,
            pickupLabel = pickup.name,
            destHubId = dest.id,
            destLabel = dest.name,
            distanceMeters = route.distanceMeters,
            durationMinutes = route.durationMinutes,
            baseFeeCents = config.baseFeeCents,
            distanceFeeCents = distFee,
            totalFeeCents = totalFee,
            commissionBps = config.commissionBps,
            commissionCents = commCents,
            driverEarningsCents = earningsCents,
            currency = config.currency,
            providerLabel = route.providerLabel,
            createdAtMs = now,
            expiresAtMs = now + config.quoteExpiryMinutes * 60_000L
        )
        dao.insertQuote(quote)
        return Result.success(quote)
    }

    // --- Customer Delivery Booking ---
    suspend fun createDeliveryBooking(
        customerAccountId: String,
        quoteId: String,
        pickupDetail: String,
        destDetail: String,
        recipientName: String,
        category: DeliveryCategory,
        collectionMode: CollectionMode,
        itemDescription: String,
        declaredMerchandiseValueCents: Long,
        packageCount: Int,
        collectionInstructions: String
    ): Result<DeliveryEntity> = db.withTransaction {
        if (!collectionMode.enabledInV1) {
            return@withTransaction Result.failure(
                IllegalStateException("${collectionMode.label} is not enabled in Version 1.")
            )
        }
        val quote = dao.getQuote(quoteId)
            ?: return@withTransaction Result.failure(IllegalStateException("Quote not found. Generate a new quote."))
        val now = System.currentTimeMillis()
        if (now > quote.expiresAtMs) {
            return@withTransaction Result.failure(
                IllegalStateException("This quote has expired. Please refresh the route quote before confirming.")
            )
        }
        if (itemDescription.isBlank() || recipientName.isBlank()) {
            return@withTransaction Result.failure(
                IllegalArgumentException("Enter both item description and recipient name.")
            )
        }
        val account = dao.getAccount(customerAccountId)
            ?: return@withTransaction Result.failure(IllegalStateException("Account not found."))
        val otp = SecurityCrypto.generateNumericOtp(6)
        val deliveryId = SecurityCrypto.generateId("dlv")
        val bookingRef = SecurityCrypto.generateBookingRef()

        val delivery = DeliveryEntity(
            deliveryId = deliveryId,
            bookingRef = bookingRef,
            customerAccountId = customerAccountId,
            customerName = account.fullName,
            quoteId = quote.quoteId,
            configVersion = quote.configVersion,
            pickupHubId = quote.pickupHubId,
            pickupLabel = quote.pickupLabel,
            pickupAddressDetail = pickupDetail.trim().ifBlank { quote.pickupLabel },
            destHubId = quote.destHubId,
            destLabel = quote.destLabel,
            destAddressDetail = destDetail.trim().ifBlank { quote.destLabel },
            recipientName = recipientName.trim(),
            distanceMeters = quote.distanceMeters,
            durationMinutes = quote.durationMinutes,
            category = category.name,
            collectionMode = collectionMode.name,
            itemDescription = itemDescription.trim(),
            declaredMerchandiseValueCents = declaredMerchandiseValueCents.coerceAtLeast(0L),
            packageCount = packageCount.coerceIn(1, 50),
            collectionInstructions = collectionInstructions.trim(),
            deliveryFeeCents = quote.totalFeeCents,
            commissionBps = quote.commissionBps,
            commissionCents = quote.commissionCents,
            driverEarningsCents = quote.driverEarningsCents,
            currency = quote.currency,
            paymentMethod = "CASH",
            status = DeliveryStatus.SEARCHING_FOR_DRIVER.name,
            recipientOtpHash = SecurityCrypto.sha256Hex(otp),
            recipientOtpDisplayForCustomer = otp,
            createdAtMs = now,
            updatedAtMs = now
        )
        dao.insertDelivery(delivery)
        logEvent(
            deliveryId,
            DeliveryStatus.REQUEST_CREATED.name,
            DeliveryStatus.SEARCHING_FOR_DRIVER.name,
            customerAccountId,
            "CUSTOMER",
            "Cash-only quote ${MoneyUtils.formatUsd(quote.totalFeeCents)} confirmed (${MoneyUtils.formatDistanceKm(quote.distanceMeters)}).",
            quote.pickupLabel
        )
        pushNotification(
            customerAccountId,
            "Booking Created ($bookingRef)",
            "Searching for an approved Harare driver. Cash fee: ${MoneyUtils.formatUsd(quote.totalFeeCents)}.",
            "BOOKING"
        )
        Result.success(delivery)
    }

    // --- Atomic Driver Acceptance & Single-Use Token Creation ---
    suspend fun acceptDelivery(deliveryId: String, driverId: String): Result<DeliveryEntity> =
        db.withTransaction {
            val eligibility = checkDriverEligibility(driverId)
            if (eligibility.isFailure) return@withTransaction Result.failure(eligibility.exceptionOrNull()!!)
            val driver = eligibility.getOrThrow()

            if (!driver.activeDeliveryId.isNullOrBlank()) {
                return@withTransaction Result.failure(
                    IllegalStateException("Version 1 allows one active delivery per driver. Complete your current delivery first.")
                )
            }
            val now = System.currentTimeMillis()
            val updatedRows = dao.atomicAssignDriver(
                deliveryId = deliveryId,
                driverId = driver.driverId,
                driverName = driver.displayName,
                vehicleType = driver.vehicleType,
                vehicleReg = driver.vehicleReg,
                photoUri = driver.selfieUri,
                nowMs = now
            )
            if (updatedRows == 0) {
                return@withTransaction Result.failure(
                    IllegalStateException("Delivery is no longer available (already assigned or cancelled).")
                )
            }
            val delivery = dao.getDelivery(deliveryId)!!
            val config = dao.getPricingConfig() ?: PricingConfigEntity()

            dao.upsertDriver(
                driver.copy(activeDeliveryId = deliveryId, isOnline = true, updatedAtMs = now)
            )

            // Generate cryptographically secure, single-use, booking+driver+location-bound token
            val rawToken = SecurityCrypto.generateSecureTokenHex(12)
            val manualCode = SecurityCrypto.generateManualCode(8)
            val qrPayload = "DDVERIFY|${delivery.bookingRef}|$rawToken"
            dao.upsertCollectionToken(
                CollectionTokenEntity(
                    tokenId = SecurityCrypto.generateId("tok"),
                    deliveryId = deliveryId,
                    bookingRef = delivery.bookingRef,
                    driverId = driver.driverId,
                    pickupLabel = delivery.pickupLabel,
                    tokenHash = SecurityCrypto.sha256Hex(rawToken),
                    manualCodeHash = SecurityCrypto.sha256Hex(manualCode.replace("-", "").uppercase()),
                    qrPayloadForAuthorizedParty = qrPayload,
                    manualCodeDisplay = manualCode,
                    expiresAtMs = now + config.tokenExpiryMinutes * 60_000L,
                    used = false,
                    createdAtMs = now
                )
            )

            logEvent(
                deliveryId,
                DeliveryStatus.SEARCHING_FOR_DRIVER.name,
                DeliveryStatus.DRIVER_ASSIGNED.name,
                driver.driverId,
                "DRIVER",
                "Driver ${driver.driverId} atomically assigned. Single-use collection token issued.",
                delivery.pickupLabel
            )
            pushNotification(
                delivery.customerAccountId,
                "Driver Assigned (${delivery.bookingRef})",
                "${driver.displayName} (${driver.vehicleReg}) accepted your delivery.",
                "BOOKING"
            )
            Result.success(delivery)
        }

    // --- Driver Lifecycle Progression ---
    suspend fun advanceDeliveryStatus(
        deliveryId: String,
        targetStatus: DeliveryStatus,
        actorId: String,
        actorRole: String,
        reason: String
    ): Result<DeliveryEntity> = db.withTransaction {
        val delivery = dao.getDelivery(deliveryId)
            ?: return@withTransaction Result.failure(IllegalStateException("Delivery not found."))
        val current = enumValueOrDefault(delivery.status, DeliveryStatus.SEARCHING_FOR_DRIVER)
        if (actorRole != "DRIVER") {
            return@withTransaction Result.failure(IllegalStateException("Only the assigned driver may advance delivery status."))
        }
        if (delivery.assignedDriverId != actorId) {
            return@withTransaction Result.failure(IllegalStateException("Only the assigned driver can update this delivery."))
        }
        if (targetStatus == DeliveryStatus.PARCEL_COLLECTED && actorRole == "DRIVER") {
            return@withTransaction Result.failure(
                IllegalStateException("Parcel collection must be authorised through D Delivery Verify first.")
            )
        }
        if (targetStatus == DeliveryStatus.COMPLETED && actorRole == "DRIVER") {
            return@withTransaction Result.failure(
                IllegalStateException("Completion requires recipient OTP verification and cash declaration.")
            )
        }
        if (!DeliveryStateMachine.canTransition(current, targetStatus)) {
            return@withTransaction Result.failure(
                IllegalStateException("Illegal transition from ${current.label} to ${targetStatus.label}.")
            )
        }
        val now = System.currentTimeMillis()
        val updated = delivery.copy(status = targetStatus.name, updatedAtMs = now)
        dao.updateDelivery(updated)
        logEvent(deliveryId, current.name, targetStatus.name, actorId, actorRole, reason, delivery.pickupLabel)
        Result.success(updated)
    }

    // --- D Delivery Verify (Shopkeeper Single-Use Verification) ---
    suspend fun verifyCollection(
        codeOrQrInput: String,
        locationQuery: String
    ): VerifyOutcome = db.withTransaction {
        val trimmed = codeOrQrInput.trim()
        val now = System.currentTimeMillis()
        val candidateRaw = if (trimmed.startsWith("DDVERIFY|")) {
            trimmed.substringAfterLast("|")
        } else {
            trimmed.replace("-", "").replace(" ", "").uppercase()
        }
        val candidateHash = SecurityCrypto.sha256Hex(candidateRaw)
        val tokens = dao.getAllCollectionTokens()
        val token = tokens.firstOrNull {
            SecurityCrypto.constantTimeEqualsHex(it.tokenHash, candidateHash) ||
                SecurityCrypto.constantTimeEqualsHex(it.manualCodeHash, candidateHash)
        }

        if (token == null) {
            return@withTransaction recordVerifyFailure(
                bookingRef = "UNKNOWN",
                maskedToken = SecurityCrypto.maskToken(trimmed),
                location = locationQuery,
                detail = "No matching collection token found."
            )
        }

        val delivery = dao.getDelivery(token.deliveryId)
            ?: return@withTransaction recordVerifyFailure(
                token.bookingRef,
                SecurityCrypto.maskToken(trimmed),
                locationQuery,
                "Linked booking no longer exists."
            )

        if (token.failedAttempts >= 5) {
            return@withTransaction recordVerifyFailure(
                token.bookingRef,
                SecurityCrypto.maskToken(trimmed),
                locationQuery,
                "Token locked due to repeated failed verification attempts."
            )
        }

        if (token.used) {
            dao.incrementTokenFailedAttempts(token.tokenId)
            return@withTransaction recordVerifyFailure(
                token.bookingRef,
                SecurityCrypto.maskToken(trimmed),
                locationQuery,
                "Token has already been used for collection. Do not release parcel again."
            )
        }

        if (now > token.expiresAtMs) {
            dao.incrementTokenFailedAttempts(token.tokenId)
            return@withTransaction recordVerifyFailure(
                token.bookingRef,
                SecurityCrypto.maskToken(trimmed),
                locationQuery,
                "Collection token has expired."
            )
        }

        val status = enumValueOrDefault(delivery.status, DeliveryStatus.CANCELLED)
        val allowedCollectionStates = setOf(
            DeliveryStatus.DRIVER_ASSIGNED,
            DeliveryStatus.DRIVER_TRAVELLING_TO_PICKUP,
            DeliveryStatus.DRIVER_ARRIVED_AT_PICKUP,
            DeliveryStatus.COLLECTION_VERIFICATION_PENDING
        )
        if (status !in allowedCollectionStates) {
            dao.incrementTokenFailedAttempts(token.tokenId)
            return@withTransaction recordVerifyFailure(
                token.bookingRef,
                SecurityCrypto.maskToken(trimmed),
                locationQuery,
                "Booking is in state '${status.label}' and is not eligible for collection."
            )
        }

        if (delivery.assignedDriverId != token.driverId) {
            dao.incrementTokenFailedAttempts(token.tokenId)
            return@withTransaction recordVerifyFailure(
                token.bookingRef,
                SecurityCrypto.maskToken(trimmed),
                locationQuery,
                "Assigned driver mismatch."
            )
        }

        val driver = dao.getDriverById(token.driverId)
        if (driver == null || driver.status != DriverApplicationStatus.APPROVED.name) {
            dao.incrementTokenFailedAttempts(token.tokenId)
            return@withTransaction recordVerifyFailure(
                token.bookingRef,
                SecurityCrypto.maskToken(trimmed),
                locationQuery,
                "Assigned driver is not currently approved/active."
            )
        }

        if (locationQuery.isNotBlank() &&
            !token.pickupLabel.contains(locationQuery.trim(), ignoreCase = true) &&
            !locationQuery.trim().contains(token.pickupLabel.substringBefore(" "), ignoreCase = true)
        ) {
            dao.incrementTokenFailedAttempts(token.tokenId)
            return@withTransaction recordVerifyFailure(
                token.bookingRef,
                SecurityCrypto.maskToken(trimmed),
                locationQuery,
                "Collection location mismatch (expected ${token.pickupLabel})."
            )
        }

        val consumed = dao.atomicConsumeToken(token.tokenId, now)
        if (consumed == 0) {
            return@withTransaction recordVerifyFailure(
                token.bookingRef,
                SecurityCrypto.maskToken(trimmed),
                locationQuery,
                "Concurrent or repeated scan blocked."
            )
        }

        dao.updateDelivery(delivery.copy(status = DeliveryStatus.PARCEL_COLLECTED.name, updatedAtMs = now))
        logEvent(
            delivery.deliveryId,
            delivery.status,
            DeliveryStatus.PARCEL_COLLECTED.name,
            "VERIFY_PORTAL",
            "SHOP",
            "D Delivery Verify approved single-use token for ${driver.driverId}. Token invalidated.",
            delivery.pickupLabel
        )
        dao.insertVerificationLog(
            VerificationLogEntity(
                logId = SecurityCrypto.generateId("vlog"),
                bookingRefAttempt = token.bookingRef,
                maskedToken = SecurityCrypto.maskToken(trimmed),
                locationChecked = locationQuery.ifBlank { token.pickupLabel },
                authorized = true,
                outcomeMessage = "DRIVER AUTHORISED — COLLECTION APPROVED",
                detailReason = "Driver ${driver.driverId} (${driver.vehicleReg}) verified. Token consumed atomically.",
                createdAtMs = now
            )
        )
        pushNotification(
            delivery.customerAccountId,
            "Parcel Collected (${delivery.bookingRef})",
            "${driver.displayName} passed D Delivery Verify at ${delivery.pickupLabel}.",
            "VERIFY"
        )
        VerifyOutcome(
            authorized = true,
            headline = "DRIVER AUTHORISED — COLLECTION APPROVED",
            detail = "Single-use token verified & invalidated. Safe to release parcel.",
            bookingRef = delivery.bookingRef,
            driverName = driver.displayName,
            driverPublicId = driver.driverId,
            vehicleType = enumValueOrDefault(driver.vehicleType, VehicleType.MOTORBIKE).label,
            vehicleReg = driver.vehicleReg,
            pickupLabel = delivery.pickupLabel,
            parcelDescription = "${delivery.packageCount}x ${delivery.itemDescription}"
        )
    }

    private suspend fun recordVerifyFailure(
        bookingRef: String,
        maskedToken: String,
        location: String,
        detail: String
    ): VerifyOutcome {
        dao.insertVerificationLog(
            VerificationLogEntity(
                logId = SecurityCrypto.generateId("vlog"),
                bookingRefAttempt = bookingRef,
                maskedToken = maskedToken,
                locationChecked = location.ifBlank { "Not specified" },
                authorized = false,
                outcomeMessage = "COLLECTION NOT AUTHORISED — DO NOT RELEASE PARCEL",
                detailReason = detail
            )
        )
        return VerifyOutcome(
            authorized = false,
            headline = "COLLECTION NOT AUTHORISED — DO NOT RELEASE PARCEL",
            detail = detail,
            bookingRef = bookingRef.takeIf { it != "UNKNOWN" }
        )
    }

    // --- Delivery Completion, Recipient OTP & Exactly-Once Commission Ledger ---
    suspend fun completeDeliveryWithOtp(
        deliveryId: String,
        driverId: String,
        recipientOtpInput: String,
        cashCollectedConfirmed: Boolean,
        proofNote: String,
        adminOverrideException: Boolean = false
    ): Result<Pair<DeliveryEntity, Long>> = db.withTransaction {
        val delivery = dao.getDelivery(deliveryId)
            ?: return@withTransaction Result.failure(IllegalStateException("Delivery not found."))
        if (!adminOverrideException && delivery.assignedDriverId != driverId) {
            return@withTransaction Result.failure(IllegalStateException("Only the assigned driver can complete this delivery."))
        }
        if (delivery.status == DeliveryStatus.COMPLETED.name && delivery.commissionPosted) {
            return@withTransaction Result.failure(IllegalStateException("Delivery already completed and commission already posted."))
        }
        val current = enumValueOrDefault(delivery.status, DeliveryStatus.SEARCHING_FOR_DRIVER)
        if (!adminOverrideException && current !in setOf(
                DeliveryStatus.DRIVER_ARRIVED_AT_DESTINATION,
                DeliveryStatus.DELIVERY_CONFIRMATION_PENDING,
                DeliveryStatus.DELIVERED
            )
        ) {
            return@withTransaction Result.failure(
                IllegalStateException("Advance delivery to Destination / OTP Confirmation before completing.")
            )
        }
        if (!adminOverrideException) {
            if (delivery.otpAttempts >= 5) {
                return@withTransaction Result.failure(
                    IllegalStateException("OTP attempts exceeded. Open a support exception report.")
                )
            }
            if (!SecurityCrypto.constantTimeEqualsHex(
                    delivery.recipientOtpHash,
                    SecurityCrypto.sha256Hex(recipientOtpInput.trim())
                )
            ) {
                dao.updateDelivery(delivery.copy(otpAttempts = delivery.otpAttempts + 1))
                return@withTransaction Result.failure(IllegalStateException("Incorrect recipient OTP."))
            }
        }

        val now = System.currentTimeMillis()
        val config = dao.getPricingConfig() ?: PricingConfigEntity()

        // Idempotent exactly-once commission posting on deliveryFeeCents ONLY (merchandise EXCLUDED!)
        val commKey = "comm:$deliveryId"
        val insertedRow = dao.insertLedgerEntryIdempotent(
            LedgerEntryEntity(
                entryId = SecurityCrypto.generateId("led"),
                driverId = delivery.assignedDriverId ?: driverId,
                deliveryId = deliveryId,
                entryType = LedgerEntryType.COMMISSION_DUE.name,
                amountCents = delivery.commissionCents, // strictly positive debt owed to D Delivery
                currency = delivery.currency,
                thresholdCentsAtEvent = config.thresholdCents,
                idempotencyKey = commKey,
                actorId = if (adminOverrideException) "ADMIN" else driverId,
                actorRole = if (adminOverrideException) "ADMIN" else "DRIVER",
                reason = "10%/configured commission (${MoneyUtils.formatBpsPercent(delivery.commissionBps)}) on delivery fee ${MoneyUtils.formatUsd(delivery.deliveryFeeCents)} for ${delivery.bookingRef}. Merchandise value excluded.",
                createdAtMs = now
            )
        )

        val updatedDelivery = delivery.copy(
            status = DeliveryStatus.COMPLETED.name,
            cashDeclaredByDriver = cashCollectedConfirmed,
            cashDisputed = !cashCollectedConfirmed,
            proofNote = proofNote.trim(),
            commissionPosted = delivery.commissionPosted || insertedRow != -1L,
            updatedAtMs = now,
            completedAtMs = now
        )
        dao.updateDelivery(updatedDelivery)
        logEvent(
            deliveryId,
            delivery.status,
            DeliveryStatus.COMPLETED.name,
            if (adminOverrideException) "ADMIN" else driverId,
            if (adminOverrideException) "ADMIN" else "DRIVER",
            if (cashCollectedConfirmed) "Cash ${MoneyUtils.formatUsd(delivery.deliveryFeeCents)} declared collected & recipient OTP verified. Commission posted once."
            else "Recipient OTP verified with cash collection DISAGREEMENT flagged for dispute review.",
            delivery.destLabel
        )

        // Recalculate derived driver balance from immutable ledger entries
        val driverRefId = delivery.assignedDriverId ?: driverId
        val newBalance = dao.getDriverOutstandingBalanceCents(driverRefId)
        val driver = dao.getDriverById(driverRefId)
        if (driver != null) {
            val breached = newBalance >= config.thresholdCents
            val newFinStatus = when {
                breached -> DriverFinancialStatus.PAYMENT_REQUIRED.name
                else -> DriverFinancialStatus.CLEAR.name
            }
            dao.upsertDriver(
                driver.copy(
                    activeDeliveryId = null,
                    financialStatus = newFinStatus,
                    isOnline = if (breached) false else driver.isOnline,
                    updatedAtMs = now
                )
            )
            if (breached) {
                pushNotification(
                    driver.accountId,
                    "Commission Threshold Reached",
                    "Balance ${MoneyUtils.formatUsd(newBalance)} reached the ${MoneyUtils.formatUsd(config.thresholdCents)} threshold. New deliveries are paused until EcoCash settlement is verified.",
                    "LEDGER"
                )
            }
        }
        pushNotification(
            delivery.customerAccountId,
            "Delivery Completed (${delivery.bookingRef})",
            "Receipt ready: ${MoneyUtils.formatUsd(delivery.deliveryFeeCents)} (Cash). Rate your driver in History.",
            "BOOKING"
        )
        Result.success(updatedDelivery to newBalance)
    }

    // --- Cancellation ---
    suspend fun cancelDelivery(
        deliveryId: String,
        actorId: String,
        actorRole: String,
        reason: String
    ): Result<Unit> = db.withTransaction {
        val delivery = dao.getDelivery(deliveryId)
            ?: return@withTransaction Result.failure(IllegalStateException("Delivery not found."))
        when (actorRole) {
            "CUSTOMER" -> if (delivery.customerAccountId != actorId) {
                return@withTransaction Result.failure(IllegalStateException("Customers can cancel only their own deliveries."))
            }
            "DRIVER" -> if (delivery.assignedDriverId != actorId) {
                return@withTransaction Result.failure(IllegalStateException("Only the assigned driver can cancel this delivery."))
            }
            "ADMIN" -> return@withTransaction Result.failure(
                IllegalStateException("Administrative cancellation requires server-side staff authorization.")
            )
            else -> return@withTransaction Result.failure(IllegalStateException("Unrecognized cancellation actor."))
        }
        val current = enumValueOrDefault(delivery.status, DeliveryStatus.CANCELLED)
        val validation = DeliveryStateMachine.validateCancellation(current, isAdmin = false)
        if (validation.isFailure) return@withTransaction Result.failure(validation.exceptionOrNull()!!)

        val now = System.currentTimeMillis()
        dao.updateDelivery(delivery.copy(status = DeliveryStatus.CANCELLED.name, updatedAtMs = now))
        delivery.assignedDriverId?.let { dId ->
            dao.getDriverById(dId)?.let { drv ->
                if (drv.activeDeliveryId == deliveryId) {
                    dao.upsertDriver(drv.copy(activeDeliveryId = null, updatedAtMs = now))
                }
            }
        }
        // Invalidate any pending token
        dao.getCollectionTokenByDelivery(deliveryId)?.let { tok ->
            if (!tok.used) dao.upsertCollectionToken(tok.copy(used = true, usedAtMs = now))
        }
        logEvent(
            deliveryId,
            current.name,
            DeliveryStatus.CANCELLED.name,
            actorId,
            actorRole,
            "${validation.getOrNull()} Reason: ${reason.ifBlank { "No reason provided" }}",
            delivery.pickupLabel
        )
        Result.success(Unit)
    }

    // --- Rating (ONLY completed deliveries!) ---
    suspend fun rateDriver(
        deliveryId: String,
        customerAccountId: String,
        stars: Int,
        comment: String
    ): Result<Unit> = db.withTransaction {
        val delivery = dao.getDelivery(deliveryId)
            ?: return@withTransaction Result.failure(IllegalStateException("Delivery not found."))
        if (delivery.status != DeliveryStatus.COMPLETED.name) {
            return@withTransaction Result.failure(IllegalStateException("Ratings are allowed only for completed deliveries."))
        }
        if (dao.getRatingForDelivery(deliveryId) != null) {
            return@withTransaction Result.failure(IllegalStateException("This delivery has already been rated."))
        }
        val driverId = delivery.assignedDriverId
            ?: return@withTransaction Result.failure(IllegalStateException("No assigned driver to rate."))
        val safeStars = stars.coerceIn(1, 5)
        dao.insertRating(
            RatingEntity(
                ratingId = SecurityCrypto.generateId("rat"),
                deliveryId = deliveryId,
                driverId = driverId,
                customerAccountId = customerAccountId,
                stars = safeStars,
                comment = comment.trim()
            )
        )
        dao.getDriverById(driverId)?.let { drv ->
            dao.upsertDriver(drv.copy(ratingSum = drv.ratingSum + safeStars, ratingCount = drv.ratingCount + 1))
        }
        Result.success(Unit)
    }

    // --- Disputes / Reports / Appeals ---
    suspend fun submitDispute(
        deliveryId: String?,
        reporterId: String,
        reporterRole: String,
        category: DisputeCategory,
        description: String,
        evidenceUri: String? = null
    ): Result<DisputeEntity> {
        if (description.isBlank()) {
            return Result.failure(IllegalArgumentException("Please describe the issue or appeal."))
        }
        val dispute = DisputeEntity(
            disputeId = SecurityCrypto.generateId("dsp"),
            deliveryId = deliveryId,
            reporterId = reporterId,
            reporterRole = reporterRole,
            category = category.name,
            description = description.trim(),
            evidenceUri = evidenceUri,
            status = DisputeStatus.OPEN.name
        )
        dao.upsertDispute(dispute)
        if (deliveryId != null) {
            dao.getDelivery(deliveryId)?.let { dlv ->
                if (!enumValueOrDefault(dlv.status, DeliveryStatus.COMPLETED).isTerminal) {
                    val target = if (category == DisputeCategory.PARCEL_LOST || category == DisputeCategory.RECIPIENT_UNAVAILABLE) {
                        DeliveryStatus.RETURN_REQUIRED
                    } else DeliveryStatus.DISPUTED
                    if (DeliveryStateMachine.canTransition(enumValueOrDefault(dlv.status, DeliveryStatus.DISPUTED), target)) {
                        dao.updateDelivery(dlv.copy(status = target.name, updatedAtMs = System.currentTimeMillis()))
                    }
                }
                logEvent(deliveryId, dlv.status, dlv.status, reporterId, reporterRole, "Dispute submitted: ${category.label} — ${description.trim()}", dlv.pickupLabel)
            }
        }
        return Result.success(dispute)
    }

    // --- EcoCash Commission Settlement (Driver submission NEVER unlocks!) ---
    suspend fun submitEcoCashSettlement(
        driverId: String,
        accountId: String,
        amountCents: Long,
        ecocashRefRaw: String,
        evidenceUri: String?
    ): Result<SettlementEntity> = db.withTransaction {
        if (amountCents <= 0L) {
            return@withTransaction Result.failure(IllegalArgumentException("Enter a valid positive USD amount."))
        }
        val normalizedRef = ecocashRefRaw.trim().uppercase()
        if (normalizedRef.length < 6) {
            return@withTransaction Result.failure(IllegalArgumentException("Enter a valid EcoCash transaction reference."))
        }
        if (dao.getSettlementByRef(normalizedRef) != null) {
            return@withTransaction Result.failure(
                IllegalStateException("Duplicate EcoCash reference ($normalizedRef). Each payment can only be applied once.")
            )
        }
        val config = dao.getPricingConfig() ?: PricingConfigEntity()
        val settlement = SettlementEntity(
            settlementId = SecurityCrypto.generateId("stl"),
            driverId = driverId,
            amountCents = amountCents,
            currency = config.currency,
            ecocashReference = normalizedRef,
            receivingNumberSnapshot = config.ecocashReceivingNumber.ifBlank { "UNCONFIGURED" },
            evidenceUri = evidenceUri,
            status = SettlementStatus.AWAITING_VERIFICATION.name,
            submittedByAccountId = accountId
        )
        dao.insertSettlement(settlement)
        pushNotification(
            accountId,
            "EcoCash Settlement Submitted",
            "Ref $normalizedRef (${MoneyUtils.formatUsd(amountCents)}) is AWAITING_VERIFICATION. Your account remains restricted until a Finance Admin confirms receipt.",
            "LEDGER"
        )
        Result.success(settlement)
    }

    // --- Admin Actions (Audited, Self-Approval Blocked!) ---
    suspend fun adminReviewDriver(
        adminAccountId: String,
        adminRole: AdminRole,
        driverId: String,
        decision: DriverApplicationStatus,
        reason: String,
        approvePendingVehicle: Boolean = false
    ): Result<Unit> = db.withTransaction {
        if (reason.isBlank()) return@withTransaction Result.failure(IllegalArgumentException("An audit reason is required."))
        val driver = dao.getDriverById(driverId)
            ?: return@withTransaction Result.failure(IllegalStateException("Driver not found."))
        val before = driver.status
        val now = System.currentTimeMillis()
        val newType = if (approvePendingVehicle && !driver.pendingVehicleChangeType.isNullOrBlank()) {
            driver.pendingVehicleChangeType
        } else driver.vehicleType
        val newReg = if (approvePendingVehicle && !driver.pendingVehicleChangeReg.isNullOrBlank()) {
            driver.pendingVehicleChangeReg
        } else driver.vehicleReg

        dao.upsertDriver(
            driver.copy(
                status = decision.name,
                vehicleType = newType,
                vehicleReg = newReg,
                pendingVehicleChangeType = if (approvePendingVehicle) null else driver.pendingVehicleChangeType,
                pendingVehicleChangeReg = if (approvePendingVehicle) null else driver.pendingVehicleChangeReg,
                reviewReason = reason.trim(),
                reviewedByAdminId = adminAccountId,
                reviewedAtMs = now,
                isOnline = if (decision != DriverApplicationStatus.APPROVED) false else driver.isOnline,
                updatedAtMs = now
            )
        )
        if (decision == DriverApplicationStatus.APPROVED) {
            dao.getDriverDocuments(driverId).forEach { doc ->
                dao.upsertDocument(doc.copy(status = DocumentReviewStatus.APPROVED.name, reviewReason = reason.trim()))
            }
        }
        dao.insertAdminAction(
            AdminActionEntity(
                actionId = SecurityCrypto.generateId("adm"),
                adminId = adminAccountId,
                adminRole = adminRole.name,
                actionType = "DRIVER_${decision.name}",
                targetId = driverId,
                reason = reason.trim(),
                beforeSummary = "status=$before, vehicle=${driver.vehicleReg}",
                afterSummary = "status=${decision.name}, vehicle=$newReg"
            )
        )
        pushNotification(
            driver.accountId,
            "Driver Status: ${decision.label}",
            reason.trim(),
            "DRIVER"
        )
        Result.success(Unit)
    }

    suspend fun adminReviewSettlement(
        adminAccountId: String,
        adminRole: AdminRole,
        settlementId: String,
        approve: Boolean,
        reason: String
    ): Result<Long> = db.withTransaction {
        if (reason.isBlank()) return@withTransaction Result.failure(IllegalArgumentException("Enter a verification reason."))
        val settlement = dao.getSettlement(settlementId)
            ?: return@withTransaction Result.failure(IllegalStateException("Settlement not found."))
        if (settlement.submittedByAccountId == adminAccountId) {
            return@withTransaction Result.failure(
                IllegalStateException("Self-approval blocked: an administrator cannot approve their own payment submission.")
            )
        }
        if (settlement.status != SettlementStatus.AWAITING_VERIFICATION.name) {
            return@withTransaction Result.failure(IllegalStateException("Settlement has already been reviewed (${settlement.status})."))
        }
        val now = System.currentTimeMillis()
        val config = dao.getPricingConfig() ?: PricingConfigEntity()
        val newStatus = if (approve) SettlementStatus.VERIFIED else SettlementStatus.REJECTED

        dao.updateSettlement(
            settlement.copy(
                status = newStatus.name,
                reviewedByAdminId = adminAccountId,
                reviewReason = reason.trim(),
                reviewedAtMs = now
            )
        )

        if (approve) {
            dao.insertLedgerEntryIdempotent(
                LedgerEntryEntity(
                    entryId = SecurityCrypto.generateId("led"),
                    driverId = settlement.driverId,
                    settlementId = settlement.settlementId,
                    entryType = LedgerEntryType.SETTLEMENT_VERIFIED.name,
                    amountCents = -settlement.amountCents, // Negative reduces owed balance
                    currency = settlement.currency,
                    thresholdCentsAtEvent = config.thresholdCents,
                    idempotencyKey = "stl:${settlement.settlementId}",
                    actorId = adminAccountId,
                    actorRole = adminRole.name,
                    reason = "Verified EcoCash ref ${settlement.ecocashReference}: ${reason.trim()}",
                    createdAtMs = now
                )
            )
        }

        val balance = dao.getDriverOutstandingBalanceCents(settlement.driverId)
        val driver = dao.getDriverById(settlement.driverId)
        if (driver != null) {
            val finStatus = if (balance >= config.thresholdCents) {
                DriverFinancialStatus.PAYMENT_REQUIRED.name
            } else {
                DriverFinancialStatus.CLEAR.name
            }
            dao.upsertDriver(driver.copy(financialStatus = finStatus, updatedAtMs = now))
            pushNotification(
                driver.accountId,
                "EcoCash Settlement ${newStatus.label}",
                "Ref ${settlement.ecocashReference} (${MoneyUtils.formatUsd(settlement.amountCents)}). Remaining balance: ${MoneyUtils.formatUsd(balance)}.",
                "LEDGER"
            )
        }

        dao.insertAdminAction(
            AdminActionEntity(
                actionId = SecurityCrypto.generateId("adm"),
                adminId = adminAccountId,
                adminRole = adminRole.name,
                actionType = "SETTLEMENT_${newStatus.name}",
                targetId = settlement.settlementId,
                reason = reason.trim(),
                beforeSummary = "status=${settlement.status}, ref=${settlement.ecocashReference}",
                afterSummary = "status=${newStatus.name}, balanceAfter=${MoneyUtils.formatUsd(balance)}"
            )
        )
        Result.success(balance)
    }

    suspend fun adminPostLedgerAdjustment(
        adminAccountId: String,
        adminRole: AdminRole,
        driverId: String,
        deltaCents: Long,
        reason: String
    ): Result<Long> = db.withTransaction {
        if (deltaCents == 0L || reason.isBlank()) {
            return@withTransaction Result.failure(IllegalArgumentException("Provide a non-zero adjustment and audit reason."))
        }
        val config = dao.getPricingConfig() ?: PricingConfigEntity()
        val entry = LedgerEntryEntity(
            entryId = SecurityCrypto.generateId("adj"),
            driverId = driverId,
            entryType = LedgerEntryType.ADMIN_ADJUSTMENT.name,
            amountCents = deltaCents,
            currency = config.currency,
            thresholdCentsAtEvent = config.thresholdCents,
            idempotencyKey = SecurityCrypto.generateId("adjkey"),
            actorId = adminAccountId,
            actorRole = adminRole.name,
            reason = reason.trim()
        )
        dao.insertLedgerEntryIdempotent(entry)
        val balance = dao.getDriverOutstandingBalanceCents(driverId)
        dao.getDriverById(driverId)?.let { drv ->
            val finStatus = if (balance >= config.thresholdCents) DriverFinancialStatus.PAYMENT_REQUIRED.name else DriverFinancialStatus.CLEAR.name
            dao.upsertDriver(drv.copy(financialStatus = finStatus, updatedAtMs = System.currentTimeMillis()))
        }
        dao.insertAdminAction(
            AdminActionEntity(
                actionId = SecurityCrypto.generateId("adm"),
                adminId = adminAccountId,
                adminRole = adminRole.name,
                actionType = "LEDGER_ADJUSTMENT",
                targetId = driverId,
                reason = reason.trim(),
                beforeSummary = "append-only adjustment",
                afterSummary = "delta=${MoneyUtils.formatUsd(deltaCents)}, newBalance=${MoneyUtils.formatUsd(balance)}"
            )
        )
        Result.success(balance)
    }

    suspend fun adminUpdatePricingConfig(
        adminAccountId: String,
        adminRole: AdminRole,
        baseFeeCents: Long,
        perKmCents: Long,
        minFeeCents: Long,
        maxDistanceKm: Int,
        commissionBps: Int,
        thresholdCents: Long,
        quoteExpiryMinutes: Int,
        ecocashNumber: String,
        ecocashInstructions: String,
        reason: String
    ): Result<PricingConfigEntity> = db.withTransaction {
        if (reason.isBlank()) return@withTransaction Result.failure(IllegalArgumentException("Provide an audit reason for config updates."))
        val old = dao.getPricingConfig() ?: PricingConfigEntity()
        val updated = old.copy(
            baseFeeCents = baseFeeCents.coerceAtLeast(0L),
            perKmCents = perKmCents.coerceAtLeast(0L),
            minFeeCents = minFeeCents.coerceAtLeast(0L),
            maxDistanceKm = maxDistanceKm.coerceIn(1, 200),
            commissionBps = commissionBps.coerceIn(0, 5000),
            thresholdCents = thresholdCents.coerceAtLeast(100L),
            quoteExpiryMinutes = quoteExpiryMinutes.coerceIn(2, 120),
            ecocashReceivingNumber = ecocashNumber.trim(),
            ecocashInstructions = ecocashInstructions.trim(),
            version = old.version + 1,
            updatedByAdminId = adminAccountId,
            updatedAtMs = System.currentTimeMillis()
        )
        dao.upsertPricingConfig(updated)
        dao.insertAdminAction(
            AdminActionEntity(
                actionId = SecurityCrypto.generateId("adm"),
                adminId = adminAccountId,
                adminRole = adminRole.name,
                actionType = "PRICING_CONFIG_UPDATE",
                targetId = "DEFAULT_HARARE",
                reason = reason.trim(),
                beforeSummary = "v${old.version} base=${old.baseFeeCents}c km=${old.perKmCents}c comm=${old.commissionBps}bps thr=${old.thresholdCents}c",
                afterSummary = "v${updated.version} base=${updated.baseFeeCents}c km=${updated.perKmCents}c comm=${updated.commissionBps}bps thr=${updated.thresholdCents}c"
            )
        )
        Result.success(updated)
    }

    suspend fun adminResolveIdentityFlag(
        adminAccountId: String,
        adminRole: AdminRole,
        flagId: String,
        status: IdentityFlagStatus,
        reason: String
    ): Result<Unit> {
        if (reason.isBlank()) return Result.failure(IllegalArgumentException("Provide an investigation reason."))
        val flag = dao.getIdentityFlag(flagId) ?: return Result.failure(IllegalStateException("Flag not found."))
        dao.upsertIdentityFlag(
            flag.copy(
                status = status.name,
                resolutionReason = reason.trim(),
                resolvedByAdminId = adminAccountId,
                resolvedAtMs = System.currentTimeMillis()
            )
        )
        dao.insertAdminAction(
            AdminActionEntity(
                actionId = SecurityCrypto.generateId("adm"),
                adminId = adminAccountId,
                adminRole = adminRole.name,
                actionType = "IDENTITY_FLAG_${status.name}",
                targetId = flagId,
                reason = reason.trim(),
                beforeSummary = flag.status,
                afterSummary = status.name
            )
        )
        return Result.success(Unit)
    }

    suspend fun adminResolveDispute(
        adminAccountId: String,
        adminRole: AdminRole,
        disputeId: String,
        note: String
    ): Result<Unit> {
        if (note.isBlank()) return Result.failure(IllegalArgumentException("Provide a resolution note."))
        val d = dao.getDispute(disputeId) ?: return Result.failure(IllegalStateException("Dispute not found."))
        dao.upsertDispute(
            d.copy(
                status = DisputeStatus.RESOLVED.name,
                resolutionNote = note.trim(),
                resolvedByAdminId = adminAccountId,
                resolvedAtMs = System.currentTimeMillis()
            )
        )
        dao.insertAdminAction(
            AdminActionEntity(
                actionId = SecurityCrypto.generateId("adm"),
                adminId = adminAccountId,
                adminRole = adminRole.name,
                actionType = "DISPUTE_RESOLVED",
                targetId = disputeId,
                reason = note.trim(),
                beforeSummary = d.status,
                afterSummary = DisputeStatus.RESOLVED.name
            )
        )
        return Result.success(Unit)
    }

    suspend fun markNotificationRead(id: String) = dao.markNotificationRead(id)

    private suspend fun logEvent(
        deliveryId: String,
        previousStatus: String,
        newStatus: String,
        actorId: String,
        actorRole: String,
        reason: String,
        locationLabel: String
    ) {
        dao.insertDeliveryEvent(
            DeliveryEventEntity(
                eventId = SecurityCrypto.generateId("evt"),
                deliveryId = deliveryId,
                previousStatus = previousStatus,
                newStatus = newStatus,
                actorId = actorId,
                actorRole = actorRole,
                reason = reason,
                locationLabel = locationLabel
            )
        )
    }

    private suspend fun pushNotification(
        accountId: String,
        title: String,
        message: String,
        category: String
    ) {
        dao.insertNotification(
            NotificationEntity(
                notificationId = SecurityCrypto.generateId("ntf"),
                recipientAccountId = accountId,
                title = title,
                message = message,
                category = category
            )
        )
    }
}
