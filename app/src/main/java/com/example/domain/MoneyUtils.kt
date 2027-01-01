package com.example.domain

import java.util.Locale

/**
 * Strict integer minor-unit (USD cents) financial calculator.
 * Never uses binary floating-point for pricing, commission, or ledger balances.
 */
object MoneyUtils {
    const val CURRENCY_USD = "USD"

    /**
     * Calculates road distance fee using integer meters:
     * distanceFeeCents = round_half_up((distanceMeters * perKmCents) / 1000)
     */
    fun calculateDistanceFeeCents(distanceMeters: Int, perKmCents: Long): Long {
        val safeMeters = distanceMeters.coerceAtLeast(0).toLong()
        val numerator = safeMeters * perKmCents
        return (numerator + 500L) / 1000L
    }

    /**
     * Computes authoritative delivery fee in cents enforcing minimum fee.
     */
    fun calculateDeliveryFeeCents(
        distanceMeters: Int,
        baseFeeCents: Long,
        perKmCents: Long,
        minFeeCents: Long
    ): Pair<Long, Long> {
        val distanceFee = calculateDistanceFeeCents(distanceMeters, perKmCents)
        val rawTotal = baseFeeCents + distanceFee
        val total = maxOf(rawTotal, minFeeCents)
        return distanceFee to total
    }

    /**
     * Computes commission strictly on the eligible delivery fee using basis points
     * (e.g., 1000 bps = 10.00%). Excludes merchandise value completely.
     */
    fun calculateCommissionCents(deliveryFeeCents: Long, commissionBps: Int): Long {
        val safeFee = deliveryFeeCents.coerceAtLeast(0L)
        val safeBps = commissionBps.coerceIn(0, 10_000).toLong()
        val numerator = safeFee * safeBps
        return (numerator + 5_000L) / 10_000L
    }

    fun formatUsd(cents: Long): String {
        val negative = cents < 0
        val abs = if (negative) -cents else cents
        val dollars = abs / 100L
        val remainder = abs % 100L
        val prefix = if (negative) "-USD " else "USD "
        return "$prefix$dollars.${String.format(Locale.US, "%02d", remainder)}"
    }

    fun formatShortUsd(cents: Long): String {
        val negative = cents < 0
        val abs = if (negative) -cents else cents
        val dollars = abs / 100L
        val remainder = abs % 100L
        val prefix = if (negative) "-$" else "$"
        return "$prefix$dollars.${String.format(Locale.US, "%02d", remainder)}"
    }

    fun parseUsdToCents(input: String): Long? {
        val cleaned = input.trim().replace("$", "").replace("USD", "", ignoreCase = true).trim()
        if (cleaned.isEmpty()) return null
        val match = Regex("^(\\d+)(?:\\.(\\d{1,2}))?$").matchEntire(cleaned) ?: return null
        val dollars = match.groupValues[1].toLongOrNull() ?: return null
        val centsPart = match.groupValues[2].padEnd(2, '0').ifEmpty { "00" }
        val cents = centsPart.toLongOrNull() ?: return null
        return dollars * 100L + cents
    }

    fun formatDistanceKm(meters: Int): String {
        val kmWhole = meters / 1000
        val kmTenths = (meters % 1000) / 100
        return "$kmWhole.$kmTenths km"
    }

    fun formatBpsPercent(bps: Int): String {
        val whole = bps / 100
        val frac = bps % 100
        return if (frac == 0) "$whole%" else "$whole.${String.format(Locale.US, "%02d", frac)}%"
    }
}
