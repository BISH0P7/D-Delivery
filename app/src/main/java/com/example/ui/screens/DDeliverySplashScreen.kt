package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.SignalOrange
import com.example.ui.theme.PureSurface
import com.example.ui.theme.OutfitFamily

@Composable
fun DDeliverySplashScreen() {
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val markScale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.78f,
        animationSpec = tween(520, easing = FastOutSlowInEasing),
        label = "splash-mark"
    )
    Box(
        modifier = Modifier.fillMaxSize().background(SignalOrange),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Canvas(Modifier.size(112.dp)) {
                val s = size.minDimension
                val p = Path().apply {
                    moveTo(s * .55f, s * .08f)
                    lineTo(s * .88f, s * .25f)
                    lineTo(s * .88f, s * .68f)
                    lineTo(s * .55f, s * .86f)
                    lineTo(s * .22f, s * .68f)
                    lineTo(s * .22f, s * .25f)
                    close()
                }
                drawPath(p, Color.Transparent, style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round))
                drawLine(PureSurface, Offset(s*.22f,s*.25f), Offset(s*.55f,s*.43f), 4.dp.toPx(), cap=StrokeCap.Round)
                drawLine(PureSurface, Offset(s*.88f,s*.25f), Offset(s*.55f,s*.43f), 4.dp.toPx(), cap=StrokeCap.Round)
                drawLine(PureSurface, Offset(s*.55f,s*.43f), Offset(s*.55f,s*.86f), 4.dp.toPx(), cap=StrokeCap.Round)
                drawLine(PureSurface, Offset(s*.04f,s*.55f), Offset(s*.15f,s*.55f), 4.dp.toPx(), cap=StrokeCap.Round)
                drawLine(PureSurface, Offset(s*.01f,s*.68f), Offset(s*.15f,s*.68f), 4.dp.toPx(), cap=StrokeCap.Round)
            }
            Text(
                "D delivery",
                color = PureSurface,
                fontFamily = OutfitFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 38.sp,
                letterSpacing = (-1).sp
            )
        }
    }
}
