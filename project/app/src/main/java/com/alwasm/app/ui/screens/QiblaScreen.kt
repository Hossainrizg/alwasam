package com.alwasm.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alwasm.app.data.model.AppSettings
import com.alwasm.app.data.repository.ActiveLocationInfo
import com.alwasm.app.domain.GeoCalculator
import com.alwasm.app.ui.theme.GoldAccent
import com.alwasm.app.ui.theme.QiblaAlignedGreen
import com.alwasm.app.ui.theme.SeedPrimary
import com.alwasm.app.ui.viewmodel.QiblaUiState
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun QiblaScreen(
    qiblaState: QiblaUiState,
    activeLocation: ActiveLocationInfo,
    settings: AppSettings,
    onOpenCityPicker: () -> Unit
) {
    val heading = qiblaState.compassReading.trueHeadingDegrees
    val qiblaDeg = qiblaState.qiblaBearingDeg
    val delta = GeoCalculator.signedAngleDelta(heading, qiblaDeg)
    val isAligned = abs(delta) <= 3.5

    val haptic = LocalHapticFeedback.current
    var wasAligned by remember { mutableStateOf(false) }
    LaunchedEffect(isAligned) {
        if (isAligned && !wasAligned && settings.hapticQiblaFeedback) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        wasAligned = isAligned
    }

    // تنعيم زاوية التدوير دون قفزات عبر الصفر
    val targetDialRotation = -heading.toFloat()
    var continuousRotation by remember { mutableStateOf(targetDialRotation) }
    val diff = GeoCalculator.signedAngleDelta(
        GeoCalculator.normalizeDegrees(continuousRotation.toDouble()),
        GeoCalculator.normalizeDegrees(targetDialRotation.toDouble())
    ).toFloat()
    continuousRotation += diff

    val animatedRotation by animateFloatAsState(
        targetValue = continuousRotation,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "qiblaDial"
    )

    val ringColor by animateColorAsState(
        targetValue = if (isAligned) QiblaAlignedGreen else SeedPrimary,
        label = "qiblaRingColor"
    )

    val textMeasurer = rememberTextMeasurer()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onOpenCityPicker,
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = activeLocation.displayNameAr,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isAligned) {
                        QiblaAlignedGreen.copy(alpha = 0.16f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isAligned) Icons.Rounded.CheckCircle else Icons.Rounded.Explore,
                            contentDescription = null,
                            tint = if (isAligned) QiblaAlignedGreen else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isAligned) "باتجاه القبلة تماماً" else "وجّه الهاتف نحو الكعبة",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isAligned) QiblaAlignedGreen else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        if (qiblaState.compassReading.accuracy.needsCalibration ||
            qiblaState.compassReading.accuracy.name == "UNAVAILABLE"
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = qiblaState.compassReading.accuracy.labelAr,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
            }
        }

        item {
            ElevatedCard(
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    QiblaCompassDial(
                        dialRotationDeg = animatedRotation,
                        qiblaBearingDeg = qiblaDeg.toFloat(),
                        ringColor = ringColor,
                        isAligned = isAligned,
                        surfaceColor = MaterialTheme.colorScheme.surface,
                        onSurfaceColor = MaterialTheme.colorScheme.onSurface,
                        textMeasurer = textMeasurer
                    )
                }
            }
        }

        item {
            ElevatedCard(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QiblaInfoRow(
                        label = "زاوية القبلة من الشمال",
                        value = String.format(
                            Locale.US,
                            "%.1f° (%s)",
                            qiblaDeg,
                            GeoCalculator.cardinalDirectionAr(qiblaDeg)
                        )
                    )
                    QiblaInfoRow(
                        label = "اتجاه الهاتف الحالي",
                        value = String.format(
                            Locale.US,
                            "%.0f° (%s)",
                            heading,
                            GeoCalculator.cardinalDirectionAr(heading)
                        )
                    )
                    QiblaInfoRow(
                        label = "المسافة إلى مكة المكرمة",
                        value = String.format(Locale.US, "%.0f كم", qiblaState.distanceToMakkahKm)
                    )
                    QiblaInfoRow(
                        label = "تصحيح الانحراف المغناطيسي",
                        value = String.format(Locale.US, "%+.1f°", qiblaState.compassReading.declinationDegrees)
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun QiblaCompassDial(
    dialRotationDeg: Float,
    qiblaBearingDeg: Float,
    ringColor: Color,
    isAligned: Boolean,
    surfaceColor: Color,
    onSurfaceColor: Color,
    textMeasurer: TextMeasurer
) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth(0.88f)
            .aspectRatio(1f)
    ) {
        val radius = size.minDimension / 2f
        val center = Offset(size.width / 2f, size.height / 2f)

        // مؤشر أعلى الهاتف الثابت
        drawLine(
            color = if (isAligned) QiblaAlignedGreen else GoldAccent,
            start = Offset(center.x, 4.dp.toPx()),
            end = Offset(center.x, 20.dp.toPx()),
            strokeWidth = 4.dp.toPx(),
            cap = StrokeCap.Round
        )

        // الدائرة الخارجية
        drawCircle(
            color = surfaceColor,
            radius = radius - 14.dp.toPx(),
            center = center
        )
        drawCircle(
            color = ringColor,
            radius = radius - 14.dp.toPx(),
            center = center,
            style = Stroke(width = 6.dp.toPx())
        )

        rotate(degrees = dialRotationDeg, pivot = center) {
            val tickOuter = radius - 22.dp.toPx()
            for (deg in 0 until 360 step 10) {
                val isMajor = deg % 30 == 0
                val len = if (isMajor) 14.dp.toPx() else 7.dp.toPx()
                val rad = Math.toRadians((deg - 90).toDouble())
                val start = Offset(
                    center.x + (tickOuter - len) * cos(rad).toFloat(),
                    center.y + (tickOuter - len) * sin(rad).toFloat()
                )
                val end = Offset(
                    center.x + tickOuter * cos(rad).toFloat(),
                    center.y + tickOuter * sin(rad).toFloat()
                )
                drawLine(
                    color = if (deg == 0) Color(0xFFC62828) else onSurfaceColor.copy(alpha = if (isMajor) 0.7f else 0.3f),
                    start = start,
                    end = end,
                    strokeWidth = if (isMajor) 2.5.dp.toPx() else 1.2.dp.toPx()
                )
            }

            // الجهات الأربع بالعربية
            val cardinals = listOf(0 to "ش", 90 to "ق", 180 to "ج", 270 to "غ")
            val labelR = tickOuter - 28.dp.toPx()
            cardinals.forEach { (deg, label) ->
                val rad = Math.toRadians((deg - 90).toDouble())
                val measured = textMeasurer.measure(
                    text = label,
                    style = TextStyle(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (deg == 0) Color(0xFFC62828) else onSurfaceColor
                    )
                )
                val lx = center.x + labelR * cos(rad).toFloat() - measured.size.width / 2f
                val ly = center.y + labelR * sin(rad).toFloat() - measured.size.height / 2f
                drawText(measured, topLeft = Offset(lx, ly))
            }

            // سهم القبلة الذهبي
            rotate(degrees = qiblaBearingDeg, pivot = center) {
                val arrowTip = Offset(center.x, center.y - (radius - 32.dp.toPx()))
                val arrowPath = Path().apply {
                    moveTo(arrowTip.x, arrowTip.y)
                    lineTo(center.x - 14.dp.toPx(), center.y - 12.dp.toPx())
                    lineTo(center.x, center.y - 26.dp.toPx())
                    lineTo(center.x + 14.dp.toPx(), center.y - 12.dp.toPx())
                    close()
                }
                drawPath(
                    path = arrowPath,
                    color = if (isAligned) QiblaAlignedGreen else GoldAccent
                )

                // خط المحور من المركز إلى السهم
                drawLine(
                    color = if (isAligned) QiblaAlignedGreen else SeedPrimary,
                    start = center,
                    end = Offset(center.x, arrowTip.y + 18.dp.toPx()),
                    strokeWidth = 4.dp.toPx(),
                    cap = StrokeCap.Round
                )

                // رمز الكعبة في طرف السهم
                drawRect(
                    color = Color(0xFF1A1A1A),
                    topLeft = Offset(center.x - 9.dp.toPx(), arrowTip.y - 4.dp.toPx()),
                    size = androidx.compose.ui.geometry.Size(18.dp.toPx(), 18.dp.toPx())
                )
                drawLine(
                    color = GoldAccent,
                    start = Offset(center.x - 9.dp.toPx(), arrowTip.y + 1.dp.toPx()),
                    end = Offset(center.x + 9.dp.toPx(), arrowTip.y + 1.dp.toPx()),
                    strokeWidth = 2.5.dp.toPx()
                )
            }
        }

        // نقطة المركز
        drawCircle(color = ringColor, radius = 9.dp.toPx(), center = center)
        drawCircle(color = GoldAccent, radius = 4.dp.toPx(), center = center)
    }
}

@Composable
private fun QiblaInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
    }
}
