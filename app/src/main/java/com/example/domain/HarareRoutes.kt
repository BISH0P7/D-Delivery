package com.example.domain

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class HarareHub(
    val id: String,
    val name: String,
    val area: String,
    val lat: Double,
    val lng: Double,
    val mapX: Float, // normalized 0f..1f for custom corridor canvas map
    val mapY: Float
)

data class RouteEstimate(
    val pickup: HarareHub,
    val destination: HarareHub,
    val distanceMeters: Int,
    val durationMinutes: Int,
    val providerLabel: String
)

/**
 * Curated Harare, Zimbabwe hubs and calibrated arterial road-distance estimator.
 * Note: Clearly labeled as calibrated corridor estimate when no external routing API is configured.
 */
object HarareRoutes {
    val hubs = listOf(
        HarareHub("cbd", "Harare CBD (Samora Machel)", "CBD", -17.8292, 31.0522, 0.48f, 0.54f),
        HarareHub("avondale", "Avondale Shopping Centre", "Avondale", -17.8012, 31.0365, 0.36f, 0.35f),
        HarareHub("borrowdale", "Sam Levy's Village", "Borrowdale", -17.7581, 31.0875, 0.68f, 0.16f),
        HarareHub("eastgate", "Eastgate Mall", "CBD East", -17.8323, 31.0545, 0.55f, 0.57f),
        HarareHub("belgravia", "Belgravia Shops", "Belgravia", -17.7924, 31.0445, 0.43f, 0.28f),
        HarareHub("msasa", "Msasa Industrial Park", "Msasa", -17.8456, 31.1128, 0.85f, 0.63f),
        HarareHub("westgate", "Westgate Shopping Mall", "Westgate", -17.7825, 30.9854, 0.15f, 0.24f),
        HarareHub("mbare", "Mbare Musika Hub", "Mbare", -17.8612, 31.0368, 0.40f, 0.78f),
        HarareHub("highfield", "Highfield (Machipisa)", "Highfield", -17.8780, 30.9960, 0.18f, 0.84f),
        HarareHub("mt_pleasant", "Mt Pleasant (Bond St)", "Mt Pleasant", -17.7720, 31.0510, 0.51f, 0.21f),
        HarareHub("greendale", "Kamfinsa Shopping Centre", "Greendale", -17.8130, 31.1240, 0.86f, 0.43f),
        HarareHub("waterfalls", "Parktown Shopping Centre", "Waterfalls", -17.8930, 31.0350, 0.45f, 0.90f)
    )

    fun findById(id: String): HarareHub = hubs.firstOrNull { it.id == id } ?: hubs.first()

    /**
     * Estimates arterial road distance from great-circle distance using Harare's 1.32x road tortuosity factor.
     * Minimum 1,000 m when hubs differ.
     */
    fun estimateRoadRoute(pickup: HarareHub, destination: HarareHub): RouteEstimate {
        if (pickup.id == destination.id) {
            return RouteEstimate(pickup, destination, 1000, 5, "Harare Corridor Estimate (Local)")
        }
        val straightMeters = haversineMeters(pickup.lat, pickup.lng, destination.lat, destination.lng)
        val roadMeters = ((straightMeters * 1.32).roundToInt()).coerceAtLeast(1000)
        // Average Harare urban speed ~28 km/h + 3 min pickup buffer
        val durationMin = ((roadMeters / 467.0).roundToInt() + 3).coerceAtLeast(6)
        return RouteEstimate(
            pickup = pickup,
            destination = destination,
            distanceMeters = roadMeters,
            durationMinutes = durationMin,
            providerLabel = "Harare Corridor Estimate (Local)"
        )
    }

    private fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6_371_000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2.0) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2.0)
        return 2 * r * asin(sqrt(a))
    }
}
