package com.example

import com.example.domain.DeliveryStateMachine
import com.example.domain.DeliveryStatus
import com.example.domain.MoneyUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DDeliveryBusinessRulesTest {

    @Test
    fun pricingMatchesHarareIllustrativeExamples() {
        // Base USD 1.00 (100c) + USD 0.50/km (50c/km), min USD 1.50 (150c)
        assertEquals(150L, MoneyUtils.calculateDeliveryFeeCents(1_000, 100L, 50L, 150L).second)
        assertEquals(350L, MoneyUtils.calculateDeliveryFeeCents(5_000, 100L, 50L, 150L).second)
        assertEquals(600L, MoneyUtils.calculateDeliveryFeeCents(10_000, 100L, 50L, 150L).second)
        assertEquals(1100L, MoneyUtils.calculateDeliveryFeeCents(20_000, 100L, 50L, 150L).second)
    }

    @Test
    fun commissionIsExact10PercentUsingIntegerHalfUpRounding() {
        assertEquals(100L, MoneyUtils.calculateCommissionCents(1_000L, 1_000)) // $10.00 -> $1.00
        assertEquals(35L, MoneyUtils.calculateCommissionCents(350L, 1_000))    // $3.50 -> $0.35
        assertEquals(15L, MoneyUtils.calculateCommissionCents(150L, 1_000))    // $1.50 -> $0.15
        assertEquals(1L, MoneyUtils.calculateCommissionCents(5L, 1_000))       // half-up rounding
    }

    @Test
    fun parseUsdToCentsHandlesValidAndInvalidInputs() {
        assertEquals(1000L, MoneyUtils.parseUsdToCents("10.00"))
        assertEquals(350L, MoneyUtils.parseUsdToCents("$3.5"))
        assertEquals(100L, MoneyUtils.parseUsdToCents("USD 1"))
        assertEquals(null, MoneyUtils.parseUsdToCents("-5.00"))
        assertEquals(null, MoneyUtils.parseUsdToCents("abc"))
    }

    @Test
    fun postCollectionCancellationIsBlockedForNonAdmin() {
        assertTrue(DeliveryStateMachine.validateCancellation(DeliveryStatus.SEARCHING_FOR_DRIVER, false).isSuccess)
        assertTrue(DeliveryStateMachine.validateCancellation(DeliveryStatus.DRIVER_ASSIGNED, false).isSuccess)
        assertFalse(DeliveryStateMachine.validateCancellation(DeliveryStatus.PARCEL_COLLECTED, false).isSuccess)
        assertFalse(DeliveryStateMachine.validateCancellation(DeliveryStatus.DELIVERY_IN_PROGRESS, false).isSuccess)
        assertTrue(DeliveryStateMachine.validateCancellation(DeliveryStatus.PARCEL_COLLECTED, true).isSuccess)
    }

    @Test
    fun driverCannotSkipDirectlyToCollectedOrCompleted() {
        assertFalse(DeliveryStateMachine.canTransition(DeliveryStatus.DRIVER_ASSIGNED, DeliveryStatus.PARCEL_COLLECTED))
        assertFalse(DeliveryStateMachine.canTransition(DeliveryStatus.PARCEL_COLLECTED, DeliveryStatus.COMPLETED))
        assertTrue(DeliveryStateMachine.canTransition(DeliveryStatus.COLLECTION_VERIFICATION_PENDING, DeliveryStatus.PARCEL_COLLECTED))
    }
}
