package com.alwasm.app.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.alwasm.app.BuildConfig
import com.alwasm.app.data.model.AppSettings
import com.alwasm.app.data.model.AsrMadhhab
import com.alwasm.app.data.model.CalculationMethod
import com.alwasm.app.data.model.CoordinateFormat
import com.alwasm.app.data.model.TemperatureUnit
import com.alwasm.app.data.model.ThemePreference
import com.alwasm.app.data.model.WindSpeedUnit
import com.alwasm.app.data.repository.ActiveLocationInfo
import com.alwasm.app.domain.GeoCalculator

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    activeLocation: ActiveLocationInfo,
    onOpenCityPicker: () -> Unit,
    onThemeChange: (ThemePreference) -> Unit,
    onFontScaleChange: (Float) -> Unit = {},
    onDynamicColorChange: (Boolean) -> Unit,
    onCalculationMethodChange: (CalculationMethod) -> Unit,
    onAsrMadhhabChange: (AsrMadhhab) -> Unit,
    onUse24HourChange: (Boolean) -> Unit,
    onHijriOffsetChange: (Int) -> Unit,
    onTemperatureUnitChange: (TemperatureUnit) -> Unit,
    onWindUnitChange: (WindSpeedUnit) -> Unit,
    onCoordinateFormatChange: (CoordinateFormat) -> Unit,
    onHapticQiblaChange: (Boolean) -> Unit,
    onRestoreDefaultWaypoints: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SettingsSectionCard(
                icon = Icons.Rounded.Palette,
                title = "المظهر"
            ) {
                Text(
                    text = "المظهر",
                    style = MaterialTheme.typography.titleMedium
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ThemePreference.entries.forEach { pref ->
                        FilterChip(
                            selected = settings.themePreference == pref,
                            onClick = { onThemeChange(pref) },
                            label = { Text(pref.labelAr) }
                        )
                    }
                }
                Text(text = "حجم الخط", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1f to "صغير", 1.2f to "كبير").forEach { (scale, label) ->
                        FilterChip(
                            selected = settings.fontScale == scale,
                            onClick = { onFontScaleChange(scale) },
                            label = { Text(label) }
                        )
                    }
                }

            }
        }

        item {
            SettingsSectionCard(
                icon = Icons.Rounded.Mosque,
                title = "حساب مواقيت الصلاة والتقويم"
            ) {
                Text(text = "تعديل التاريخ الهجري", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(-2, -1, 0, 1, 2).forEach { offset ->
                        FilterChip(
                            selected = settings.hijriDayOffset == offset,
                            onClick = { onHijriOffsetChange(offset) },
                            label = { Text(if (offset == 0) "بدون" else if (offset > 0) "+$offset" else "$offset") }
                        )
                    }
                }
                Text(
                    text = "طريقة الحساب",
                    style = MaterialTheme.typography.titleMedium
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CalculationMethod.entries.forEach { method ->
                        FilterChip(
                            selected = settings.calculationMethod == method,
                            onClick = { onCalculationMethodChange(method) },
                            label = { Text(method.labelAr) }
                        )
                    }
                }

                HorizontalDivider()

                Text(
                    text = "مذهب صلاة العصر",
                    style = MaterialTheme.typography.titleMedium
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AsrMadhhab.entries.forEach { madhhab ->
                        FilterChip(
                            selected = settings.asrMadhhab == madhhab,
                            onClick = { onAsrMadhhabChange(madhhab) },
                            label = { Text(madhhab.labelAr) }
                        )
                    }
                }

            }
        }

        item {
            SettingsSectionCard(
                icon = Icons.Rounded.Info,
                title = "عن تطبيق الوسم"
            ) {
                Text(
                    text = "الوسم — الإصدار ${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "تطبيق عربي متكامل للطقس وتقويم الأنواء والمواسم في تراث برقة، مع تغطية 157 مدينة ومنطقة ليبية، وحساب فلكي دقيق لمواقيت الصلاة والمؤذن وبوصلة القبلة والملاحة بالسهم والنقاط المحفوظة دون الحاجة الدائمة للإنترنت.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "تطوير: حسين رزق الله",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                OutlinedButton(
                    onClick = { uriHandler.openUri("https://www.facebook.com/hossainrizg") },
                    modifier = Modifier.height(48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("f  حسابي على فيسبوك")
                }
                }
                Text(
                    text = "سياسة الخصوصية: لا يجمع الوسم بيانات شخصية، والموقع والنقاط تبقى على جهازك، ولا إعلانات ولا تتبع.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun SettingsSectionCard(
    icon: ImageVector,
    title: String,
    content: @Composable () -> Unit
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            content()
        }
    }
}
