package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.HarareHub
import com.example.domain.HarareRoutes
import com.example.domain.MoneyUtils
import com.example.ui.theme.*

/**
 * Custom interactive Harare Corridor Map rendered on Jetpack Compose Canvas.
 * Displays real Harare arterial topology, pickup/destination markers, curved road path,
 * optional live driver position marker, and honest local-routing indicator.
 */
@Composable
fun HarareCorridorMap(
    pickup: HarareHub,
    destination: HarareHub,
    distanceMeters: Int,
    durationMinutes: Int? = null,
    modifier: Modifier = Modifier,
    height: Dp = 196.dp,
    driverProgress: Float? = null // 0f = pickup, 1f = destination
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
        shape = MaterialTheme.shapes.large,
        color = Color(0xFFECEAE3),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                // Subtle urban background grid blocks
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFFF3F1EC), Color(0xFFE7E4DC))
                    )
                )

                // Green parks (Harare Gardens / Borrowdale corridor feel)
                drawCircle(Color(0xFFD5E6D3), radius = w * 0.08f, center = Offset(w * 0.44f, h * 0.46f))
                drawCircle(Color(0xFFD5E6D3), radius = w * 0.11f, center = Offset(w * 0.69f, h * 0.22f))
                drawCircle(Color(0xFFDCE8DB), radius = w * 0.07f, center = Offset(w * 0.22f, h * 0.34f))

                // Subtle secondary arterial streets connecting Harare hubs
                val arterialColor = Color(0xFFFFFFFF)
                val gridLines = listOf(
                    Offset(0.15f * w, 0.24f * h) to Offset(0.51f * w, 0.21f * h),
                    Offset(0.51f * w, 0.21f * h) to Offset(0.68f * w, 0.16f * h),
                    Offset(0.36f * w, 0.35f * h) to Offset(0.48f * w, 0.54f * h),
                    Offset(0.48f * w, 0.54f * h) to Offset(0.85f * w, 0.63f * h),
                    Offset(0.48f * w, 0.54f * h) to Offset(0.40f * w, 0.78f * h),
                    Offset(0.40f * w, 0.78f * h) to Offset(0.18f * w, 0.84f * h),
                    Offset(0.40f * w, 0.78f * h) to Offset(0.45f * w, 0.90f * h),
                    Offset(0.55f * w, 0.57f * h) to Offset(0.86f * w, 0.43f * h),
                    Offset(0.15f * w, 0.24f * h) to Offset(0.36f * w, 0.35f * h),
                    Offset(0.0f, 0.54f * h) to Offset(w, 0.54f * h),
                    Offset(0.48f * w, 0.0f) to Offset(0.48f * w, h)
                )
                gridLines.forEach { (start, end) ->
                    drawLine(arterialColor, start, end, strokeWidth = 5.5f, cap = StrokeCap.Round)
                }

                // Ambient Harare hub dots
                HarareRoutes.hubs.forEach { hub ->
                    drawCircle(
                        color = Color(0xFFB7B3AA),
                        radius = 4.5f,
                        center = Offset(hub.mapX * w, hub.mapY * h)
                    )
                }

                // Active Route Quadratic Bezier
                val pStart = Offset(pickup.mapX * w, pickup.mapY * h)
                val pEnd = Offset(destination.mapX * w, destination.mapY * h)
                val mid = Offset((pStart.x + pEnd.x) / 2f, (pStart.y + pEnd.y) / 2f)
                val ctrl = Offset(mid.x + (pEnd.y - pStart.y) * 0.14f, mid.y - (pEnd.x - pStart.x) * 0.14f)

                val routePath = Path().apply {
                    moveTo(pStart.x, pStart.y)
                    quadraticTo(ctrl.x, ctrl.y, pEnd.x, pEnd.y)
                }

                // Soft orange route casing
                drawPath(
                    routePath,
                    color = SignalOrange.copy(alpha = 0.22f),
                    style = Stroke(width = 16f, cap = StrokeCap.Round)
                )
                // Main vibrant route stroke
                drawPath(
                    routePath,
                    color = SignalOrange,
                    style = Stroke(width = 7f, cap = StrokeCap.Round)
                )

                // Pickup Pin (Charcoal outer + white inner)
                drawCircle(AsphaltCharcoal, radius = 13f, center = pStart)
                drawCircle(Color.White, radius = 5.5f, center = pStart)

                // Destination Pin (Signal Orange outer + white inner)
                drawCircle(SignalOrange, radius = 14f, center = pEnd)
                drawCircle(Color.White, radius = 6f, center = pEnd)

                // Moving driver marker when active
                if (driverProgress != null) {
                    val t = driverProgress.coerceIn(0f, 1f)
                    val inv = 1f - t
                    val dx = inv * inv * pStart.x + 2 * inv * t * ctrl.x + t * t * pEnd.x
                    val dy = inv * inv * pStart.y + 2 * inv * t * ctrl.y + t * t * pEnd.y
                    drawCircle(EmeraldTrust.copy(alpha = 0.28f), radius = 22f, center = Offset(dx, dy))
                    drawCircle(EmeraldTrust, radius = 11f, center = Offset(dx, dy))
                    drawCircle(Color.White, radius = 4f, center = Offset(dx, dy))
                }
            }

            // Top-left honest city / routing badge
            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
                shape = RoundedCornerShape(50),
                color = AsphaltCharcoal.copy(alpha = 0.88f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(Icons.Filled.NearMe, contentDescription = null, tint = SignalOrange, modifier = Modifier.size(13.dp))
                    Text(
                        "Harare • Corridor Estimate",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White
                    )
                }
            }

            // Bottom route summary overlay
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(10.dp),
                shape = RoundedCornerShape(14.dp),
                color = Color.White.copy(alpha = 0.94f),
                shadowElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.LocationOn, contentDescription = null, tint = SignalOrange, modifier = Modifier.size(16.dp))
                        Text(
                            "${pickup.area} → ${destination.area}",
                            style = MaterialTheme.typography.labelLarge,
                            color = AsphaltCharcoal,
                            maxLines = 1
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = SignalOrangeSoft
                    ) {
                        Text(
                            buildString {
                                append(MoneyUtils.formatDistanceKm(distanceMeters))
                                durationMinutes?.let { append(" • ~${it} min") }
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = SignalOrangeDark,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}
