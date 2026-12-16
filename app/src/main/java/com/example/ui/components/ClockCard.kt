package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ClockPrefs
import com.example.ui.theme.OrbitronFamily
import com.example.ui.theme.ShopColors
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun LiveClockCard(
    clockPrefs: ClockPrefs,
    shopFooterLabel: String = "SUMAIYA TELECOM",
    modifier: Modifier = Modifier
) {
    if (clockPrefs.hideClock) return

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val cal = remember(nowMillis) {
        Calendar.getInstance().apply { timeInMillis = nowMillis }
    }
    val dateText = remember(nowMillis) {
        SimpleDateFormat("EEEE, dd MMMM yyyy", Locale("en", "IN")).format(Date(nowMillis))
    }
    val timePattern = remember(clockPrefs.use24Hour, clockPrefs.showSeconds) {
        when {
            clockPrefs.use24Hour && clockPrefs.showSeconds -> "HH:mm:ss"
            clockPrefs.use24Hour -> "HH:mm"
            clockPrefs.showSeconds -> "hh:mm:ss"
            else -> "hh:mm"
        }
    }
    val timeText = remember(nowMillis, timePattern) {
        SimpleDateFormat(timePattern, Locale.US).format(Date(nowMillis))
    }
    val amPm = remember(nowMillis) {
        SimpleDateFormat("a", Locale.US).format(Date(nowMillis))
    }

    val accent = MaterialTheme.colorScheme.primary
    val surfaceColor = MaterialTheme.colorScheme.surface
    val variantColor = MaterialTheme.colorScheme.surfaceVariant
    val onSurface = MaterialTheme.colorScheme.onSurface

    val cardBrush = when (clockPrefs.style) {
        "NEON" -> Brush.radialGradient(listOf(Color(0x2E06B6D4), Color(0xF5050A14)))
        "MINIMAL" -> Brush.linearGradient(listOf(variantColor, variantColor))
        else -> Brush.linearGradient(listOf(surfaceColor, surfaceColor.copy(alpha = 0.92f)))
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (clockPrefs.style == "NEON") Color(0x7306B6D4) else MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
                RoundedCornerShape(20.dp)
            ),
        shape = RoundedCornerShape(20.dp),
        tonalElevation = 4.dp
    ) {
        Column(
            modifier = Modifier
                .background(cardBrush)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(ShopColors.EmeraldIn)
                    )
                    Text(
                        text = clockPrefs.customLabel.ifBlank { "LIVE CLOCK" }.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp
                    )
                }
                Surface(
                    color = Color(0x8C0F172A),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.border(1.dp, Color(0x2EFFFFFF), RoundedCornerShape(14.dp))
                ) {
                    Text(
                        text = "🌤️ 28°C • Clear",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFF8FAFC),
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (clockPrefs.showAnalog) {
                AnalogDialCanvas(
                    hours = cal.get(Calendar.HOUR),
                    minutes = cal.get(Calendar.MINUTE),
                    seconds = cal.get(Calendar.SECOND),
                    modifier = Modifier.size(96.dp)
                )
            }

            if (clockPrefs.showDigital) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = timeText,
                        fontFamily = OrbitronFamily,
                        fontSize = 31.sp,
                        fontWeight = FontWeight.Black,
                        color = accent,
                        letterSpacing = 2.sp
                    )
                    if (!clockPrefs.use24Hour) {
                        Text(
                            text = " $amPm",
                            style = MaterialTheme.typography.labelLarge,
                            color = accent.copy(alpha = 0.9f),
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }

            Text(
                text = dateText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

            Text(
                text = shopFooterLabel.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = onSurface,
                fontWeight = FontWeight.Black,
                letterSpacing = 2.4.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun AnalogDialCanvas(
    hours: Int,
    minutes: Int,
    seconds: Int,
    modifier: Modifier = Modifier
) {
    val ringColor = MaterialTheme.colorScheme.primary
    val tickColor = Color.White.copy(alpha = 0.35f)
    val secHand = ShopColors.CrimsonOut

    Canvas(modifier = modifier) {
        val radius = size.minDimension / 2f - 4.dp.toPx()
        val cx = size.width / 2f
        val cy = size.height / 2f
        val center = Offset(cx, cy)

        drawCircle(
            color = Color(0xB80F172A),
            radius = radius,
            center = center
        )
        drawCircle(
            color = ringColor,
            radius = radius,
            center = center,
            style = Stroke(width = 2.8.dp.toPx())
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.16f),
            radius = radius * 0.88f,
            center = center,
            style = Stroke(width = 1.dp.toPx())
        )

        for (i in 0 until 12) {
            val angle = (i * 30.0 - 90.0) * PI / 180.0
            val startR = radius * 0.76f
            val endR = radius * 0.88f
            drawLine(
                color = if (i % 3 == 0) ringColor else tickColor,
                start = Offset(cx + (startR * cos(angle)).toFloat(), cy + (startR * sin(angle)).toFloat()),
                end = Offset(cx + (endR * cos(angle)).toFloat(), cy + (endR * sin(angle)).toFloat()),
                strokeWidth = if (i % 3 == 0) 2.2.dp.toPx() else 1.2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        val hAngle = ((hours + minutes / 60f) * 30.0 - 90.0) * PI / 180.0
        val mAngle = ((minutes + seconds / 60f) * 6.0 - 90.0) * PI / 180.0
        val sAngle = (seconds * 6.0 - 90.0) * PI / 180.0

        drawLine(
            color = Color.White,
            start = center,
            end = Offset(cx + (radius * 0.48f * cos(hAngle)).toFloat(), cy + (radius * 0.48f * sin(hAngle)).toFloat()),
            strokeWidth = 3.8.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            color = ringColor,
            start = center,
            end = Offset(cx + (radius * 0.68f * cos(mAngle)).toFloat(), cy + (radius * 0.68f * sin(mAngle)).toFloat()),
            strokeWidth = 2.8.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            color = secHand,
            start = center,
            end = Offset(cx + (radius * 0.78f * cos(sAngle)).toFloat(), cy + (radius * 0.78f * sin(sAngle)).toFloat()),
            strokeWidth = 1.6.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawCircle(color = secHand, radius = 4.dp.toPx(), center = center)
    }
}
