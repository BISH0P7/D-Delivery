package com.example.ui.components

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.DeliveryCategory
import com.example.domain.DeliveryStatus
import com.example.domain.DriverApplicationStatus
import com.example.domain.DriverFinancialStatus
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DDeliveryLogoMark(
    modifier: Modifier = Modifier,
    height: Dp = 44.dp
) {
    Image(
        painter = painterResource(id = R.drawable.ddelivery_logo),
        contentDescription = "D Delivery logo",
        modifier = modifier.height(height),
        contentScale = ContentScale.Fit
    )
}

@Composable
fun StatusPill(
    label: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = containerColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(13.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun DeliveryStatusBadge(status: DeliveryStatus, modifier: Modifier = Modifier) {
    val (bg, fg, icon) = when (status) {
        DeliveryStatus.COMPLETED, DeliveryStatus.DELIVERED -> Triple(EmeraldContainer, EmeraldTrust, Icons.Filled.CheckCircle)
        DeliveryStatus.PARCEL_COLLECTED, DeliveryStatus.DELIVERY_IN_PROGRESS -> Triple(CobaltContainer, CobaltInfo, Icons.Filled.LocalShipping)
        DeliveryStatus.SEARCHING_FOR_DRIVER -> Triple(AmberContainer, AmberWarning, Icons.Filled.Radar)
        DeliveryStatus.CANCELLED, DeliveryStatus.COLLECTION_FAILED, DeliveryStatus.DELIVERY_FAILED, DeliveryStatus.DISPUTED -> Triple(CrimsonContainer, CrimsonAlert, Icons.Filled.Error)
        else -> Triple(SignalOrangeSoft, SignalOrangeDark, Icons.Filled.Schedule)
    }
    StatusPill(label = status.label, containerColor = bg, contentColor = fg, modifier = modifier, icon = icon)
}

@Composable
fun DriverStatusBadge(status: DriverApplicationStatus, modifier: Modifier = Modifier) {
    val (bg, fg) = when (status) {
        DriverApplicationStatus.APPROVED -> EmeraldContainer to EmeraldTrust
        DriverApplicationStatus.REJECTED, DriverApplicationStatus.SUSPENDED, DriverApplicationStatus.EXPIRED -> CrimsonContainer to CrimsonAlert
        else -> AmberContainer to AmberWarning
    }
    StatusPill(label = status.label, containerColor = bg, contentColor = fg, modifier = modifier)
}

@Composable
fun FinancialStatusBadge(status: DriverFinancialStatus, modifier: Modifier = Modifier) {
    val (bg, fg, icon) = when (status) {
        DriverFinancialStatus.CLEAR -> Triple(EmeraldContainer, EmeraldTrust, Icons.Filled.Verified)
        DriverFinancialStatus.PAYMENT_REQUIRED -> Triple(CrimsonContainer, CrimsonAlert, Icons.Filled.Lock)
        DriverFinancialStatus.AWAITING_VERIFICATION -> Triple(AmberContainer, AmberWarning, Icons.Filled.HourglassTop)
    }
    StatusPill(label = status.label, containerColor = bg, contentColor = fg, modifier = modifier, icon = icon)
}

@Composable
fun CashOnlyBadge(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = EmeraldContainer,
        border = BorderStroke(1.dp, EmeraldTrust.copy(alpha = 0.25f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(Icons.Filled.Payments, contentDescription = "Cash only", tint = EmeraldTrust, modifier = Modifier.size(14.dp))
            Text(
                text = "CASH ONLY V1",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = EmeraldTrust
            )
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (trailing != null) trailing()
    }
}

@Composable
fun KpiTile(
    label: String,
    value: String,
    accent: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                value,
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun EmptyStatePanel(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(SignalOrangeSoft),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = SignalOrange, modifier = Modifier.size(30.dp))
        }
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        Text(
            subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(4.dp))
            Button(onClick = onAction) {
                Text(actionLabel)
            }
        }
    }
}

fun categoryIcon(category: DeliveryCategory): ImageVector = when (category) {
    DeliveryCategory.FOOD -> Icons.Outlined.Restaurant
    DeliveryCategory.GROCERIES -> Icons.Outlined.ShoppingBasket
    DeliveryCategory.CLOTHING -> Icons.Outlined.Checkroom
    DeliveryCategory.DOCUMENTS -> Icons.Outlined.Description
    DeliveryCategory.PARCELS -> Icons.Outlined.Inventory2
    DeliveryCategory.ELECTRONICS -> Icons.Outlined.Devices
    DeliveryCategory.SHOPPING -> Icons.Outlined.ShoppingBag
    DeliveryCategory.OTHER -> Icons.Outlined.LocalShipping
}

fun formatTimestamp(ms: Long): String {
    val sdf = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault())
    return sdf.format(Date(ms))
}

fun formatDateOnly(ms: Long): String {
    val sdf = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
    return sdf.format(Date(ms))
}

/**
 * Deterministic visual QR-style matrix derived from the authorized booking token string.
 * Contains zero PII and pairs with the manual verification code for D Delivery Verify.
 */
@Composable
fun TokenMatrixCode(
    payload: String,
    modifier: Modifier = Modifier,
    sizeDp: Dp = 156.dp
) {
    val gridSize = 21
    val dark = AsphaltCharcoal
    val bg = Color.White
    Surface(
        modifier = modifier.size(sizeDp),
        shape = RoundedCornerShape(14.dp),
        color = bg,
        border = BorderStroke(1.5.dp, SlateOutline)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
        ) {
            val cell = size.width / gridSize
            fun drawFinder(col: Int, row: Int) {
                drawRect(dark, Offset(col * cell, row * cell), Size(7 * cell, 7 * cell))
                drawRect(bg, Offset((col + 1) * cell, (row + 1) * cell), Size(5 * cell, 5 * cell))
                drawRect(dark, Offset((col + 2) * cell, (row + 2) * cell), Size(3 * cell, 3 * cell))
            }
            drawFinder(0, 0)
            drawFinder(gridSize - 7, 0)
            drawFinder(0, gridSize - 7)

            var hash = payload.hashCode()
            for (r in 0 until gridSize) {
                for (c in 0 until gridSize) {
                    val inTopLeft = r < 8 && c < 8
                    val inTopRight = r < 8 && c >= gridSize - 8
                    val inBottomLeft = r >= gridSize - 8 && c < 8
                    if (inTopLeft || inTopRight || inBottomLeft) continue
                    hash = (hash * 1103515245 + 12345) xor (r * 31 + c * 17)
                    if ((hash and 1) == 1) {
                        drawRect(dark, Offset(c * cell, r * cell), Size(cell + 0.5f, cell + 0.5f))
                    }
                }
            }
        }
    }
}

@Composable
fun ShareVerificationButton(
    text: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    OutlinedButton(
        onClick = {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
            context.startActivity(Intent.createChooser(intent, "Share Verification Card"))
        },
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("Share via WhatsApp / Apps")
    }
}
