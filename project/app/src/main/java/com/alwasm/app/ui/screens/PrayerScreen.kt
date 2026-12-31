package com.alwasm.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.alwasm.app.data.model.AdhanSoundMode
import com.alwasm.app.data.model.AppSettings
import com.alwasm.app.data.model.PrayerType
import com.alwasm.app.data.repository.ActiveLocationInfo
import com.alwasm.app.domain.HijriDateHelper
import com.alwasm.app.domain.PrayerTimesCalculator
import com.alwasm.app.ui.theme.GoldAccent
import com.alwasm.app.ui.theme.SeedPrimary
import com.alwasm.app.ui.viewmodel.PrayerUiState
import java.time.Duration
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PrayerScreen(
    prayerState: PrayerUiState,
    activeLocation: ActiveLocationInfo,
    settings: AppSettings,
    onOpenCityPicker: () -> Unit,
    onCyclePrayerMode: (PrayerType, AdhanSoundMode) -> Unit,
    onToggleGlobalAdhan: (Boolean) -> Unit,
    onSelectReminderMinutes: (Int) -> Unit,
    onTestAdhan: () -> Unit,
    onMuezzinChange: (com.alwasm.app.data.model.Muezzin) -> Unit = {},
    onAdhanVolumeChange: (Float) -> Unit = {},
    onStopAdhan: () -> Unit
) {
    val dateFormatter = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.forLanguageTag("ar"))
    val hijriText = HijriDateHelper.formatHijri(prayerState.now.toLocalDate(), settings.hijriDayOffset)
    fun fmt(time: java.time.LocalTime): String =
        PrayerTimesCalculator.formatTime(time, settings.use24HourFormat)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(SeedPrimary, Color(0xFF0A4D68), Color(0xFF155E75))
                        )
                    )
                    .padding(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = onOpenCityPicker,
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.16f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocationOn,
                                    contentDescription = null,
                                    tint = GoldAccent
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = activeLocation.displayNameAr,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White
                                )
                            }
                        }

                        Text(
                            text = hijriText,
                            style = MaterialTheme.typography.titleMedium,
                            color = GoldAccent
                        )
                    }

                    Text(
                        text = prayerState.now.toLocalDate().format(dateFormatter),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.85f)
                    )

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White.copy(alpha = 0.12f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            val next = prayerState.nextPrayer
                            Text(
                                text = "الصلاة القادمة: ${next.nextPrayer.labelAr}",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = formatCountdown(next.remainingDuration),
                                style = MaterialTheme.typography.displaySmall,
                                color = GoldAccent,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "موعد الأذان: ${fmt(next.nextPrayerTime)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        NightMetricChip(
                            modifier = Modifier.weight(1f),
                            label = "نصف الليل",
                            value = fmt(prayerState.schedule.midnight)
                        )
                        NightMetricChip(
                            modifier = Modifier.weight(1f),
                            label = "الثلث الأخير",
                            value = fmt(prayerState.schedule.lastThirdStart)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        NightMetricChip(
                            modifier = Modifier.weight(1f),
                            icon = Icons.Rounded.WbSunny,
                            label = "طول النهار",
                            value = PrayerTimesCalculator.formatDurationHours(prayerState.schedule.dayLengthHours)
                        )
                        NightMetricChip(
                            modifier = Modifier.weight(1f),
                            icon = Icons.Rounded.NightsStay,
                            label = prayerState.schedule.moon.name,
                            value = "${prayerState.schedule.moon.illumination}%"
                        )
                    }
                }
            }
        }

        items(PrayerType.entries) { prayer ->
            val prayerTime = prayerState.schedule.times[prayer]
            val isNext = prayerState.nextPrayer.nextPrayer == prayer && !prayerState.nextPrayer.isTomorrow
            val mode = settings.prayerAdhanModes[prayer] ?: AdhanSoundMode.FULL_ADHAN

            ElevatedCard(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = if (isNext) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    }
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = prayer.labelAr,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = if (isNext) FontWeight.Bold else FontWeight.SemiBold,
                            color = if (isNext) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                        if (isNext) {
                            Text(
                                text = "الصلاة التالية",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (prayer.isObligatoryAdhan) {
                            Surface(
                                onClick = {
                                    val modes = AdhanSoundMode.entries
                                    val nextMode = modes[(modes.indexOf(mode) + 1) % modes.size]
                                    onCyclePrayerMode(prayer, nextMode)
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = if (mode == AdhanSoundMode.OFF || !settings.adhanEnabledGlobally) {
                                    Color.Transparent
                                } else {
                                    MaterialTheme.colorScheme.primaryContainer
                                },
                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = when (mode) {
                                            AdhanSoundMode.OFF -> Icons.Rounded.NotificationsOff
                                            AdhanSoundMode.SILENT_NOTIFICATION -> Icons.Rounded.NotificationsActive
                                            else -> Icons.AutoMirrored.Rounded.VolumeUp
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.width(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = mode.labelAr,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }

                        Text(
                            text = prayerTime?.let { fmt(it) } ?: "--:--",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (isNext) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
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
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "المؤذن التلقائي",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "جدولة تنبيهات الأذان بدقة في الخلفية",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.adhanEnabledGlobally,
                            onCheckedChange = onToggleGlobalAdhan
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Alarm,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "التذكير قبل الصلاة",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(0, 5, 10, 15, 30).forEach { mins ->
                            FilterChip(
                                selected = settings.prePrayerReminderMinutes == mins,
                                onClick = { onSelectReminderMinutes(mins) },
                                label = {
                                    Text(if (mins == 0) "بدون تذكير" else "قبل $mins د")
                                }
                            )
                        }
                    }

                    Text("المؤذن", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        com.alwasm.app.data.model.Muezzin.entries.forEach { m ->
                            FilterChip(selected = settings.muezzin == m, onClick = { onMuezzinChange(m) }, label = { Text(m.labelAr) })
                        }
                    }
                    Text("ارتفاع صوت الأذان", style = MaterialTheme.typography.titleMedium)
                    androidx.compose.material3.Slider(value = settings.adhanVolume, onValueChange = onAdhanVolumeChange, valueRange = 0f..1f, modifier = Modifier.fillMaxWidth(0.7f).height(28.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onTestAdhan,
                            modifier = Modifier.weight(1f).height(40.dp),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(imageVector = Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("تجربة المؤذن")
                        }
                        OutlinedButton(
                            onClick = onStopAdhan,
                            modifier = Modifier.weight(1f).height(40.dp),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(imageVector = Icons.Rounded.Stop, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("إيقاف الصوت")
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun NightMetricChip(
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector = Icons.Rounded.NightsStay,
    label: String,
    value: String
) {
    Surface(
        modifier = modifier.height(64.dp),
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.14f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = GoldAccent,
                modifier = Modifier.width(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "$label: $value",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                maxLines = 1,
                softWrap = false,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}

private fun formatCountdown(duration: Duration): String {
    val totalSeconds = duration.seconds.coerceAtLeast(0L)
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
}
