package com.alwasm.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sailing
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.alwasm.app.data.model.ActiveAnwaStatus
import com.alwasm.app.data.model.AnwaGroup
import com.alwasm.app.data.model.AnwaPeriod
import com.alwasm.app.data.model.AnwaPeriodStatus
import com.alwasm.app.data.model.AppSettings
import com.alwasm.app.data.model.DailyForecastItem
import com.alwasm.app.data.model.HourlyForecastItem
import com.alwasm.app.data.repository.ActiveLocationInfo
import com.alwasm.app.domain.AnwaCalculator
import com.alwasm.app.domain.WeatherMapper
import com.alwasm.app.ui.theme.GoldAccent
import com.alwasm.app.ui.theme.SeedPrimary
import com.alwasm.app.ui.viewmodel.WeatherUiState

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun WeatherAnwaScreen(
    weatherState: WeatherUiState,
    anwaStatus: ActiveAnwaStatus,
    activeLocation: ActiveLocationInfo,
    settings: AppSettings,
    onRefreshWeather: () -> Unit,
    onOpenCityPicker: () -> Unit
) {
    var showAllAnwaSheet by remember { mutableStateOf(false) }
    var selectedDate by remember { mutableStateOf(java.time.LocalDate.now()) }
    var showDatePicker by remember { mutableStateOf(false) }
    val shownAnwaStatus = remember(selectedDate) { AnwaCalculator.evaluate(selectedDate) }
    if (showDatePicker) {
        val datePickerState = androidx.compose.material3.rememberDatePickerState(
            initialSelectedDateMillis = selectedDate.atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        androidx.compose.material3.DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        selectedDate = java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneOffset.UTC).toLocalDate()
                    }
                    showDatePicker = false
                }) { Text("اختيار") }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showDatePicker = false }) { Text("إلغاء") }
            }
        ) {
            androidx.compose.material3.DatePicker(state = datePickerState)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            WeatherHeroCard(
                weatherState = weatherState,
                activeLocation = activeLocation,
                settings = settings,
                onRefreshWeather = onRefreshWeather,
                onOpenCityPicker = onOpenCityPicker
            )
        }

        item {
            ActiveNawAndSeasonCard(
                anwaStatus = shownAnwaStatus,
                onOpenFullCalendar = { showAllAnwaSheet = true }
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                androidx.compose.material3.FilledTonalButton(onClick = { showDatePicker = true }, modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(14.dp)) {
                    Icon(imageVector = androidx.compose.material.icons.Icons.Rounded.CalendarMonth, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("${selectedDate.dayOfMonth}/${selectedDate.monthValue}/${selectedDate.year}")
                }
                androidx.compose.material3.FilledTonalButton(onClick = { selectedDate = java.time.LocalDate.now() }, modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(14.dp)) {
                    Text("اليوم")
                }
            }
            Spacer(modifier = Modifier.height(8.dp))

        }

        weatherState.snapshot?.let { snap ->
            if (snap.hourly.isNotEmpty()) {
                item {
                    HourlyForecastSection(
                        hourly = snap.hourly,
                        settings = settings
                    )
                }
            }

            if (snap.daily.isNotEmpty()) {
                item {
                    DailyForecastSection(
                        daily = snap.daily,
                        settings = settings
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }

    if (showAllAnwaSheet) {
        FullAnwaCalendarSheet(
            anwaStatus = anwaStatus,
            onDismiss = { showAllAnwaSheet = false }
        )
    }
}

@Composable
private fun WeatherHeroCard(
    weatherState: WeatherUiState,
    activeLocation: ActiveLocationInfo,
    settings: AppSettings,
    onRefreshWeather: () -> Unit,
    onOpenCityPicker: () -> Unit
) {
    val snap = weatherState.snapshot
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(SeedPrimary, Color(0xFF0A4F6B), Color(0xFF146782))
                )
            )
            .padding(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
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
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = GoldAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = activeLocation.displayNameAr,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (snap?.isLiveFromNetwork == true) {
                            Color(0xFF1E7E53).copy(alpha = 0.85f)
                        } else {
                            Color.White.copy(alpha = 0.18f)
                        }
                    ) {
                        Text(
                            text = if (snap?.isLiveFromNetwork == true) "مباشر" else "تقدير محلي",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    IconButton(onClick = onRefreshWeather) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "تحديث الطقس",
                            tint = Color.White
                        )
                    }
                }
            }

            if (snap != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = WeatherMapper.formatTemperature(snap.temperatureC, settings.temperatureUnit),
                            style = MaterialTheme.typography.displaySmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = WeatherMapper.wmoDescriptionAr(snap.weatherCode),
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White.copy(alpha = 0.92f)
                        )
                        Text(
                            text = "المحسوسة ${WeatherMapper.formatTemperature(snap.feelsLikeC, settings.temperatureUnit)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                    }

                    Icon(
                        imageVector = weatherCodeIcon(snap.weatherCode),
                        contentDescription = null,
                        tint = GoldAccent,
                        modifier = Modifier.size(64.dp)
                    )
                }

                HorizontalDivider(color = Color.White.copy(alpha = 0.18f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    WeatherMetricMini(
                        icon = Icons.Rounded.Air,
                        label = WeatherMapper.barqaWindNameAr(snap.windDirectionDeg),
                        value = WeatherMapper.formatWindSpeed(snap.windSpeedKmh, settings.windSpeedUnit)
                    )
                    WeatherMetricMini(
                        icon = Icons.Rounded.WaterDrop,
                        label = "الرطوبة",
                        value = "${snap.humidityPercent}%"
                    )
                    WeatherMetricMini(
                        icon = Icons.Rounded.Cloud,
                        label = "الضغط",
                        value = "${snap.pressureHpa.toInt()} hPa"
                    )
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White.copy(alpha = 0.13f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sailing,
                            contentDescription = null,
                            tint = GoldAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = WeatherMapper.seaConditionAr(snap.windSpeedKmh, activeLocation.isCoastal),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White
                        )
                    }
                }
            } else {
                Text(
                    text = "جارٍ تحميل حالة الطقس...",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White
                )
            }

            if (weatherState.isLoading) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp)),
                    color = GoldAccent,
                    trackColor = Color.White.copy(alpha = 0.2f)
                )
            }
        }
    }
}

@Composable
private fun WeatherMetricMini(
    icon: ImageVector,
    label: String,
    value: String
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.85f),
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = Color.White
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.78f)
        )
    }
}

@Composable
private fun ActiveNawAndSeasonCard(
    anwaStatus: ActiveAnwaStatus,
    onOpenFullCalendar: () -> Unit
) {
    val naw = anwaStatus.currentNaw
    val season = anwaStatus.currentSeason
    val sub = anwaStatus.currentSubSeason
    val rain = anwaStatus.currentRainSeason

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
                    if (season != null) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.tertiaryContainer
                        ) {
                            Text(
                                text = "فصل ${season.period.name} • اليوم ${season.dayIndex} من ${season.total}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    if (naw != null) {
                        Text(
                            text = "نوء ${naw.period.name}",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        val notePrefix = if (naw.period.note.isNotEmpty()) "${naw.period.note} • " else ""
                        Text(
                            text = "${notePrefix}اليوم ${naw.dayIndex} من ${naw.total} (${naw.progress}%)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (season != null) {
                        Text(
                            text = "فصل ${season.period.name}",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "خارج فترة الأنواء النشطة • اليوم ${season.dayIndex} من ${season.total} (${season.progress}%)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(32.dp)
                )
            }

            val primaryPeriod = naw ?: season
            if (primaryPeriod != null) {
                LinearProgressIndicator(
                    progress = { primaryPeriod.progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
                Text(
                    text = "الفترة: ${formatPeriodRange(primaryPeriod.period)} • المتبقي ${primaryPeriod.remaining} يوم",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            if (naw == null) {
                anwaStatus.nextNaw?.let { upcoming ->
                    Text(
                        text = "النوء القادم: ${upcoming.period.name} (${upcoming.period.note}) بعد ${upcoming.daysUntilStart} يوم",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (sub != null) {
                HorizontalDivider()
                ActiveSubPeriodHighlight(sub = sub)
            } else {
                anwaStatus.nextSubSeason?.let { upcomingSub ->
                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NightsStay,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "الموسم القادم: ${upcomingSub.period.name} (بعد ${upcomingSub.daysUntilStart} يوم)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (rain != null) {
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.WaterDrop,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "موسم المطر: ${rain.period.name} (${formatPeriodRange(rain.period)})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "اليوم ${rain.dayIndex} من ${rain.total}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            FilledTonalButton(
                onClick = onOpenFullCalendar,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(imageVector = Icons.Rounded.CalendarMonth, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("استعراض جدول الأنواء والفصول والمواسم")
            }
        }
    }
}

@Composable
private fun ActiveSubPeriodHighlight(sub: AnwaPeriodStatus) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.NightsStay,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "الموسم الحالي: ${sub.period.name}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                if (sub.period.note.isNotEmpty()) {
                    Text(
                        text = sub.period.note,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            LinearProgressIndicator(
                progress = { sub.progressFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(6.dp))
            )

            Text(
                text = "اليوم ${sub.dayIndex} من ${sub.total} • المتبقي ${sub.remaining} يوم (${formatPeriodRange(sub.period)})",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@Composable
private fun HourlyForecastSection(
    hourly: List<HourlyForecastItem>,
    settings: AppSettings
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "توقعات الساعات القادمة",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(hourly.take(16)) { item ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    tonalElevation = 2.dp
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = item.hourLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Icon(
                            imageVector = weatherCodeIcon(item.weatherCode),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = WeatherMapper.formatTemperature(item.temperatureC, settings.temperatureUnit),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${item.precipitationProbability}% مطر",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyForecastSection(
    daily: List<DailyForecastItem>,
    settings: AppSettings
) {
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
            Text(
                text = "توقعات 7 أيام",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary
            )
            daily.forEachIndexed { idx, day ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = day.dayNameAr,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1.2f)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1.3f)
                    ) {
                        Icon(
                            imageVector = weatherCodeIcon(day.weatherCode),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = WeatherMapper.wmoDescriptionAr(day.weatherCode),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "${WeatherMapper.formatTemperature(day.maxTempC, settings.temperatureUnit)} / ${WeatherMapper.formatTemperature(day.minTempC, settings.temperatureUnit)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (idx < daily.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun FullAnwaCalendarSheet(
    anwaStatus: ActiveAnwaStatus,
    onDismiss: () -> Unit
) {
    var selectedGroup by remember { mutableStateOf<AnwaGroup?>(null) }
    val activeKeys = remember(anwaStatus) {
        setOfNotNull(
            anwaStatus.currentNaw?.period?.uniqueKey,
            anwaStatus.currentSeason?.period?.uniqueKey,
            anwaStatus.currentSubSeason?.period?.uniqueKey,
            anwaStatus.currentRainSeason?.period?.uniqueKey
        )
    }
    val displayedPeriods = remember(anwaStatus, selectedGroup) {
        if (selectedGroup == null) anwaStatus.allPeriods
        else anwaStatus.allPeriods.filter { it.group == selectedGroup }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp),
            contentPadding = PaddingValues(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Text(
                    text = "جداول تراث برقة للأنواء والمواسم",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "أنواء الشتاء والصيف والفصول الأربعة ومواسم المطر والليالي والمواسم التراثية",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedGroup == null,
                        onClick = { selectedGroup = null },
                        label = { Text("الكل (${anwaStatus.allPeriods.size})") }
                    )
                    AnwaGroup.entries.forEach { group ->
                        FilterChip(
                            selected = selectedGroup == group,
                            onClick = { selectedGroup = group },
                            label = { Text(group.titleAr) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
            }

            items(displayedPeriods, key = { it.uniqueKey }) { period ->
                val isCurrent = period.uniqueKey in activeKeys
                val spanDays = AnwaCalculator.periodSpanDays(period)
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (isCurrent) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    tonalElevation = if (isCurrent) 3.dp else 0.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = period.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isCurrent) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                            AssistChip(
                                onClick = {},
                                label = {
                                    Text("${formatPeriodRange(period)} • $spanDays يوم")
                                }
                            )
                        }
                        Text(
                            text = buildString {
                                append(period.group.code)
                                if (period.note.isNotEmpty()) {
                                    append(" • ")
                                    append(period.note)
                                }
                                if (isCurrent) {
                                    append(" • نشط الآن")
                                }
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

private fun formatPeriodRange(period: AnwaPeriod): String =
    "${period.sd}/${period.sm} – ${period.ed}/${period.em}"

private fun weatherCodeIcon(code: Int): ImageVector = when (code) {
    0, 1 -> Icons.Rounded.WbSunny
    45, 48, 2, 3 -> Icons.Rounded.Cloud
    in 51..67, in 80..82, 95, 96, 99 -> Icons.Rounded.WaterDrop
    else -> Icons.Rounded.Cloud
}
