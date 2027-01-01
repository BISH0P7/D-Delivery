package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DDeliveryDao {
    // --- Accounts ---
    @Query("SELECT * FROM accounts ORDER BY createdAtMs ASC")
    fun observeAllAccounts(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts WHERE accountId = :id LIMIT 1")
    fun observeAccount(id: String): Flow<AccountEntity?>

    @Query("SELECT * FROM accounts WHERE accountId = :id LIMIT 1")
    suspend fun getAccount(id: String): AccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAccount(account: AccountEntity)

    // --- Driver Profiles ---
    @Query("SELECT * FROM driver_profiles WHERE accountId = :accountId LIMIT 1")
    fun observeDriverByAccount(accountId: String): Flow<DriverProfileEntity?>

    @Query("SELECT * FROM driver_profiles WHERE accountId = :accountId LIMIT 1")
    suspend fun getDriverByAccount(accountId: String): DriverProfileEntity?

    @Query("SELECT * FROM driver_profiles WHERE driverId = :driverId LIMIT 1")
    suspend fun getDriverById(driverId: String): DriverProfileEntity?

    @Query("SELECT * FROM driver_profiles ORDER BY updatedAtMs DESC")
    fun observeAllDrivers(): Flow<List<DriverProfileEntity>>

    @Query("SELECT * FROM driver_profiles WHERE driverId != :excludeDriverId AND (nationalIdHmac = :natHmac OR licenceHmac = :licHmac OR vehicleRegHmac = :regHmac)")
    suspend fun findPotentialDuplicateDrivers(
        excludeDriverId: String,
        natHmac: String,
        licHmac: String,
        regHmac: String
    ): List<DriverProfileEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDriver(driver: DriverProfileEntity)

    // --- Driver Documents ---
    @Query("SELECT * FROM driver_documents WHERE driverId = :driverId ORDER BY docType ASC")
    fun observeDriverDocuments(driverId: String): Flow<List<DriverDocumentEntity>>

    @Query("SELECT * FROM driver_documents WHERE driverId = :driverId")
    suspend fun getDriverDocuments(driverId: String): List<DriverDocumentEntity>

    @Query("SELECT * FROM driver_documents ORDER BY updatedAtMs DESC")
    fun observeAllDocuments(): Flow<List<DriverDocumentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDocument(doc: DriverDocumentEntity)

    // --- Identity Flags ---
    @Query("SELECT * FROM identity_flags ORDER BY createdAtMs DESC")
    fun observeIdentityFlags(): Flow<List<IdentityFlagEntity>>

    @Query("SELECT * FROM identity_flags WHERE flagId = :flagId LIMIT 1")
    suspend fun getIdentityFlag(flagId: String): IdentityFlagEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertIdentityFlag(flag: IdentityFlagEntity)

    // --- Pricing Config & Quotes ---
    @Query("SELECT * FROM pricing_config WHERE configId = 'DEFAULT_HARARE' LIMIT 1")
    fun observePricingConfig(): Flow<PricingConfigEntity?>

    @Query("SELECT * FROM pricing_config WHERE configId = 'DEFAULT_HARARE' LIMIT 1")
    suspend fun getPricingConfig(): PricingConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPricingConfig(config: PricingConfigEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertQuote(quote: PricingQuoteEntity)

    @Query("SELECT * FROM pricing_quotes WHERE quoteId = :quoteId LIMIT 1")
    suspend fun getQuote(quoteId: String): PricingQuoteEntity?

    // --- Deliveries ---
    @Query("SELECT * FROM deliveries ORDER BY createdAtMs DESC")
    fun observeAllDeliveries(): Flow<List<DeliveryEntity>>

    @Query("SELECT * FROM deliveries WHERE customerAccountId = :accountId ORDER BY createdAtMs DESC")
    fun observeCustomerDeliveries(accountId: String): Flow<List<DeliveryEntity>>

    @Query("SELECT * FROM deliveries WHERE assignedDriverId = :driverId ORDER BY createdAtMs DESC")
    fun observeDriverDeliveries(driverId: String): Flow<List<DeliveryEntity>>

    @Query("SELECT * FROM deliveries WHERE status = 'SEARCHING_FOR_DRIVER' ORDER BY createdAtMs DESC")
    fun observeAvailableDeliveries(): Flow<List<DeliveryEntity>>

    @Query("SELECT * FROM deliveries WHERE deliveryId = :deliveryId LIMIT 1")
    suspend fun getDelivery(deliveryId: String): DeliveryEntity?

    @Query("SELECT * FROM deliveries WHERE bookingRef = :bookingRef LIMIT 1")
    suspend fun getDeliveryByRef(bookingRef: String): DeliveryEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertDelivery(delivery: DeliveryEntity)

    @Update
    suspend fun updateDelivery(delivery: DeliveryEntity)

    @Query(
        "UPDATE deliveries SET assignedDriverId = :driverId, assignedDriverName = :driverName, " +
            "assignedVehicleType = :vehicleType, assignedVehicleReg = :vehicleReg, " +
            "assignedDriverPhotoUri = :photoUri, status = 'DRIVER_ASSIGNED', updatedAtMs = :nowMs " +
            "WHERE deliveryId = :deliveryId AND status = 'SEARCHING_FOR_DRIVER' AND assignedDriverId IS NULL"
    )
    suspend fun atomicAssignDriver(
        deliveryId: String,
        driverId: String,
        driverName: String,
        vehicleType: String,
        vehicleReg: String,
        photoUri: String?,
        nowMs: Long
    ): Int

    // --- Delivery Events (APPEND-ONLY) ---
    @Query("SELECT * FROM delivery_events WHERE deliveryId = :deliveryId ORDER BY createdAtMs ASC")
    fun observeDeliveryEvents(deliveryId: String): Flow<List<DeliveryEventEntity>>

    @Query("SELECT * FROM delivery_events ORDER BY createdAtMs DESC LIMIT 100")
    fun observeRecentDeliveryEvents(): Flow<List<DeliveryEventEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertDeliveryEvent(event: DeliveryEventEntity)

    // --- Collection Tokens ---
    @Query("SELECT * FROM collection_tokens WHERE deliveryId = :deliveryId LIMIT 1")
    fun observeCollectionToken(deliveryId: String): Flow<CollectionTokenEntity?>

    @Query("SELECT * FROM collection_tokens WHERE deliveryId = :deliveryId LIMIT 1")
    suspend fun getCollectionTokenByDelivery(deliveryId: String): CollectionTokenEntity?

    @Query("SELECT * FROM collection_tokens")
    suspend fun getAllCollectionTokens(): List<CollectionTokenEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCollectionToken(token: CollectionTokenEntity)

    @Query(
        "UPDATE collection_tokens SET used = 1, usedAtMs = :nowMs " +
            "WHERE tokenId = :tokenId AND used = 0 AND expiresAtMs >= :nowMs"
    )
    suspend fun atomicConsumeToken(tokenId: String, nowMs: Long): Int

    @Query("UPDATE collection_tokens SET failedAttempts = failedAttempts + 1 WHERE tokenId = :tokenId")
    suspend fun incrementTokenFailedAttempts(tokenId: String)

    // --- Verification Logs ---
    @Query("SELECT * FROM verification_logs ORDER BY createdAtMs DESC LIMIT 60")
    fun observeVerificationLogs(): Flow<List<VerificationLogEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertVerificationLog(log: VerificationLogEntity)

    // --- Ledger Entries (APPEND-ONLY — NO UPDATE, NO DELETE!) ---
    @Query("SELECT * FROM ledger_entries WHERE driverId = :driverId ORDER BY createdAtMs DESC")
    fun observeDriverLedger(driverId: String): Flow<List<LedgerEntryEntity>>

    @Query("SELECT * FROM ledger_entries ORDER BY createdAtMs DESC")
    fun observeAllLedgerEntries(): Flow<List<LedgerEntryEntity>>

    @Query("SELECT COALESCE(SUM(amountCents), 0) FROM ledger_entries WHERE driverId = :driverId")
    suspend fun getDriverOutstandingBalanceCents(driverId: String): Long

    @Query("SELECT COALESCE(SUM(amountCents), 0) FROM ledger_entries WHERE driverId = :driverId")
    fun observeDriverOutstandingBalanceCents(driverId: String): Flow<Long>

    @Query("SELECT COALESCE(SUM(amountCents), 0) FROM ledger_entries WHERE driverId = :driverId AND entryType = 'COMMISSION_DUE'")
    suspend fun getDriverTotalCommissionCents(driverId: String): Long

    @Query("SELECT COALESCE(SUM(-amountCents), 0) FROM ledger_entries WHERE driverId = :driverId AND entryType = 'SETTLEMENT_VERIFIED'")
    suspend fun getDriverTotalSettledCents(driverId: String): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLedgerEntryIdempotent(entry: LedgerEntryEntity): Long

    // --- EcoCash Settlements ---
    @Query("SELECT * FROM settlements WHERE driverId = :driverId ORDER BY submittedAtMs DESC")
    fun observeDriverSettlements(driverId: String): Flow<List<SettlementEntity>>

    @Query("SELECT * FROM settlements ORDER BY submittedAtMs DESC")
    fun observeAllSettlements(): Flow<List<SettlementEntity>>

    @Query("SELECT * FROM settlements WHERE settlementId = :settlementId LIMIT 1")
    suspend fun getSettlement(settlementId: String): SettlementEntity?

    @Query("SELECT * FROM settlements WHERE ecocashReference = :ref LIMIT 1")
    suspend fun getSettlementByRef(ref: String): SettlementEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSettlement(settlement: SettlementEntity)

    @Update
    suspend fun updateSettlement(settlement: SettlementEntity)

    // --- Ratings ---
    @Query("SELECT * FROM ratings ORDER BY createdAtMs DESC")
    fun observeAllRatings(): Flow<List<RatingEntity>>

    @Query("SELECT * FROM ratings WHERE deliveryId = :deliveryId LIMIT 1")
    suspend fun getRatingForDelivery(deliveryId: String): RatingEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertRating(rating: RatingEntity)

    // --- Disputes ---
    @Query("SELECT * FROM disputes ORDER BY createdAtMs DESC")
    fun observeAllDisputes(): Flow<List<DisputeEntity>>

    @Query("SELECT * FROM disputes WHERE disputeId = :disputeId LIMIT 1")
    suspend fun getDispute(disputeId: String): DisputeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDispute(dispute: DisputeEntity)

    // --- Admin Actions (APPEND-ONLY) ---
    @Query("SELECT * FROM admin_actions ORDER BY createdAtMs DESC LIMIT 120")
    fun observeAdminActions(): Flow<List<AdminActionEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAdminAction(action: AdminActionEntity)

    // --- Notifications ---
    @Query("SELECT * FROM notifications ORDER BY createdAtMs DESC LIMIT 60")
    fun observeAllNotifications(): Flow<List<NotificationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotification(notification: NotificationEntity)

    @Query("UPDATE notifications SET isRead = 1 WHERE notificationId = :id")
    suspend fun markNotificationRead(id: String)
}
