package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        AccountEntity::class,
        DriverProfileEntity::class,
        DriverDocumentEntity::class,
        IdentityFlagEntity::class,
        PricingConfigEntity::class,
        PricingQuoteEntity::class,
        DeliveryEntity::class,
        DeliveryEventEntity::class,
        CollectionTokenEntity::class,
        VerificationLogEntity::class,
        LedgerEntryEntity::class,
        SettlementEntity::class,
        RatingEntity::class,
        DisputeEntity::class,
        AdminActionEntity::class,
        NotificationEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class DDeliveryDatabase : RoomDatabase() {
    abstract fun dao(): DDeliveryDao

    companion object {
        @Volatile
        private var INSTANCE: DDeliveryDatabase? = null

        fun getInstance(context: Context): DDeliveryDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    DDeliveryDatabase::class.java,
                    "ddelivery_v1.db"
                )
                    .fallbackToDestructiveMigration(false)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
