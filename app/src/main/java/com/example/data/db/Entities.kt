package com.example.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey val accountId: String,
    val fullName: String,
    val email: String,
    val phone: String,
    val phoneVerified: Boolean = false,
    val pendingOtpHash: String? = null,
    val pendingOtpExpiresAtMs: Long? = null,
    val authProvider: String = "LOCAL_DEVICE", // SUPABASE | LOCAL_DEVICE
    val activeMode: String = "CUSTOMER",
    val adminPinHash: String? = null,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "driver_profiles",
    indices = [Index(value = ["accountId"], unique = true)]
)
data class DriverProfileEntity(
    @PrimaryKey val driverId: String, // e.g., DD-HRE-1042
    val accountId: String,
    val displayName: String,
    val status: String = "DRAFT", // DriverApplicationStatus
    val financialStatus: String = "CLEAR", // DriverFinancialStatus
    val vehicleType: String = "MOTORBIKE", // VehicleType
    val vehicleReg: String = "",
    val nationalIdHmac: String = "",
    val licenceHmac: String = "",
    val vehicleRegHmac: String = "",
    val selfieUri: String? = null,
    val isOnline: Boolean = false,
    val activeDeliveryId: String? = null,
    val reviewReason: String = "",
    val reviewedByAdminId: String? = null,
    val reviewedAtMs: Long? = null,
    val ratingSum: Int = 0,
    val ratingCount: Int = 0,
    val currentHubId: String = "cbd",
    val locationUpdatedAtMs: Long = System.currentTimeMillis(),
    val pendingVehicleChangeType: String? = null,
    val pendingVehicleChangeReg: String? = null,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "driver_documents")
data class DriverDocumentEntity(
    @PrimaryKey val docId: String,
    val driverId: String,
    val docType: String, // DocumentType
    val localUri: String,
    val expiryEpochMs: Long? = null,
    val status: String = "PENDING", // DocumentReviewStatus
    val reviewReason: String = "",
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "identity_flags")
data class IdentityFlagEntity(
    @PrimaryKey val flagId: String,
    val driverId: String,
    val relatedDriverId: String,
    val signalType: String, // NATIONAL_ID_MATCH | LICENCE_MATCH | VEHICLE_REG_MATCH
    val status: String = "OPEN", // IdentityFlagStatus
    val evidenceSummary: String,
    val appealText: String = "",
    val resolutionReason: String = "",
    val resolvedByAdminId: String? = null,
    val createdAtMs: Long = System.currentTimeMillis(),
    val resolvedAtMs: Long? = null
)

@Entity(tableName = "pricing_config")
data class PricingConfigEntity(
    @PrimaryKey val configId: String = "DEFAULT_HARARE",
    val cityName: String = "Harare",
    val currency: String = "USD",
    val baseFeeCents: Long = 100L, // USD 1.00
    val perKmCents: Long = 50L, // USD 0.50 / km
    val minFeeCents: Long = 150L, // USD 1.50
    val maxDistanceKm: Int = 35,
    val commissionBps: Int = 1000, // 10.00%
    val thresholdCents: Long = 1000L, // USD 10.00
    val quoteExpiryMinutes: Int = 10,
    val tokenExpiryMinutes: Int = 30,
    val ecocashReceivingNumber: String = "",
    val ecocashInstructions: String = "Set the authorised EcoCash receiving number in Admin > Finance before live launch.",
    val version: Int = 1,
    val updatedByAdminId: String = "SYSTEM_INIT",
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "pricing_quotes")
data class PricingQuoteEntity(
    @PrimaryKey val quoteId: String,
    val configVersion: Int,
    val pickupHubId: String,
    val pickupLabel: String,
    val destHubId: String,
    val destLabel: String,
    val distanceMeters: Int,
    val durationMinutes: Int,
    val baseFeeCents: Long,
    val distanceFeeCents: Long,
    val totalFeeCents: Long,
    val commissionBps: Int,
    val commissionCents: Long,
    val driverEarningsCents: Long,
    val currency: String = "USD",
    val providerLabel: String,
    val createdAtMs: Long,
    val expiresAtMs: Long
)

@Entity(
    tableName = "deliveries",
    indices = [Index(value = ["bookingRef"], unique = true)]
)
data class DeliveryEntity(
    @PrimaryKey val deliveryId: String,
    val bookingRef: String, // DD-XXXXXX
    val customerAccountId: String,
    val customerName: String,
    val assignedDriverId: String? = null,
    val assignedDriverName: String? = null,
    val assignedVehicleType: String? = null,
    val assignedVehicleReg: String? = null,
    val assignedDriverPhotoUri: String? = null,
    val quoteId: String,
    val configVersion: Int,
    val pickupHubId: String,
    val pickupLabel: String,
    val pickupAddressDetail: String,
    val destHubId: String,
    val destLabel: String,
    val destAddressDetail: String,
    val recipientName: String,
    val distanceMeters: Int,
    val durationMinutes: Int,
    val category: String, // DeliveryCategory
    val collectionMode: String, // CollectionMode (READY_COLLECTION default)
    val itemDescription: String,
    val declaredMerchandiseValueCents: Long = 0L, // STRICTLY excluded from commission!
    val packageCount: Int,
    val collectionInstructions: String,
    val deliveryFeeCents: Long,
    val commissionBps: Int,
    val commissionCents: Long,
    val driverEarningsCents: Long,
    val currency: String = "USD",
    val paymentMethod: String = "CASH", // Version 1 is cash-only!
    val status: String = "SEARCHING_FOR_DRIVER", // DeliveryStatus
    val recipientOtpHash: String,
    val recipientOtpDisplayForCustomer: String, // Shown ONLY to customer/recipient, NEVER driver
    val otpAttempts: Int = 0,
    val cashDeclaredByDriver: Boolean = false,
    val cashDisputed: Boolean = false,
    val cashDisputeNote: String = "",
    val proofNote: String = "",
    val commissionPosted: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
    val completedAtMs: Long? = null
)

@Entity(tableName = "delivery_events")
data class DeliveryEventEntity(
    @PrimaryKey val eventId: String,
    val deliveryId: String,
    val previousStatus: String,
    val newStatus: String,
    val actorId: String,
    val actorRole: String,
    val reason: String,
    val locationLabel: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "collection_tokens",
    indices = [Index(value = ["deliveryId"], unique = true)]
)
data class CollectionTokenEntity(
    @PrimaryKey val tokenId: String,
    val deliveryId: String,
    val bookingRef: String,
    val driverId: String,
    val pickupLabel: String,
    val tokenHash: String,
    val manualCodeHash: String,
    val qrPayloadForAuthorizedParty: String, // No sensitive PII
    val manualCodeDisplay: String, // Displayed to customer & driver for shop handoff
    val expiresAtMs: Long,
    val used: Boolean = false,
    val usedAtMs: Long? = null,
    val failedAttempts: Int = 0,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "verification_logs")
data class VerificationLogEntity(
    @PrimaryKey val logId: String,
    val bookingRefAttempt: String,
    val maskedToken: String,
    val locationChecked: String,
    val authorized: Boolean,
    val outcomeMessage: String,
    val detailReason: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

/**
 * APPEND-ONLY financial ledger table.
 * Balance is ALWAYS derived via SUM(amountCents).
 * Positive amountCents = commission owed by driver (+).
 * Negative amountCents = verified EcoCash settlement (-) or credit adjustment (-).
 */
@Entity(
    tableName = "ledger_entries",
    indices = [Index(value = ["idempotencyKey"], unique = true)]
)
data class LedgerEntryEntity(
    @PrimaryKey val entryId: String,
    val driverId: String,
    val deliveryId: String? = null,
    val settlementId: String? = null,
    val entryType: String, // LedgerEntryType
    val amountCents: Long,
    val currency: String = "USD",
    val thresholdCentsAtEvent: Long,
    val idempotencyKey: String,
    val actorId: String,
    val actorRole: String,
    val reason: String,
    val referenceEntryId: String? = null,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "settlements",
    indices = [Index(value = ["ecocashReference"], unique = true)]
)
data class SettlementEntity(
    @PrimaryKey val settlementId: String,
    val driverId: String,
    val amountCents: Long,
    val currency: String = "USD",
    val ecocashReference: String,
    val receivingNumberSnapshot: String,
    val evidenceUri: String? = null,
    val status: String = "AWAITING_VERIFICATION", // SettlementStatus
    val submittedByAccountId: String,
    val reviewedByAdminId: String? = null,
    val reviewReason: String = "",
    val submittedAtMs: Long = System.currentTimeMillis(),
    val reviewedAtMs: Long? = null
)

@Entity(
    tableName = "ratings",
    indices = [Index(value = ["deliveryId"], unique = true)]
)
data class RatingEntity(
    @PrimaryKey val ratingId: String,
    val deliveryId: String,
    val driverId: String,
    val customerAccountId: String,
    val stars: Int,
    val comment: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "disputes")
data class DisputeEntity(
    @PrimaryKey val disputeId: String,
    val deliveryId: String? = null,
    val reporterId: String,
    val reporterRole: String,
    val category: String, // DisputeCategory
    val description: String,
    val evidenceUri: String? = null,
    val status: String = "OPEN", // DisputeStatus
    val resolutionNote: String = "",
    val resolvedByAdminId: String? = null,
    val createdAtMs: Long = System.currentTimeMillis(),
    val resolvedAtMs: Long? = null
)

@Entity(tableName = "admin_actions")
data class AdminActionEntity(
    @PrimaryKey val actionId: String,
    val adminId: String,
    val adminRole: String,
    val actionType: String,
    val targetId: String,
    val reason: String,
    val beforeSummary: String,
    val afterSummary: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "notifications")
data class NotificationEntity(
    @PrimaryKey val notificationId: String,
    val recipientAccountId: String,
    val title: String,
    val message: String,
    val category: String, // BOOKING | VERIFY | LEDGER | DRIVER | DISPUTE
    val isRead: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis()
)
