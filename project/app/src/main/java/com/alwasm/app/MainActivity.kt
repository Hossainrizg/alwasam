package com.alwasm.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.alwasm.app.ui.components.CityPickerBottomSheet
import com.alwasm.app.ui.screens.NavigationScreen
import com.alwasm.app.ui.screens.PrayerScreen
import com.alwasm.app.ui.screens.QiblaScreen
import com.alwasm.app.ui.screens.SettingsScreen
import com.alwasm.app.ui.screens.WeatherAnwaScreen
import com.alwasm.app.ui.theme.AlWasmTheme
import com.alwasm.app.ui.viewmodel.AlWasmViewModel

enum class AlWasmDestination(
    val titleAr: String,
    val icon: ImageVector
) {
    WEATHER_ANWA("الوسم", Icons.Rounded.WbSunny),
    PRAYER("الصلاة", Icons.Rounded.Mosque),
    QIBLA("القبلة", Icons.Rounded.Explore),
    NAVIGATION("الملاحة", Icons.Rounded.Navigation),
    SETTINGS("الإعدادات", Icons.Rounded.Settings)
}

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val vm: AlWasmViewModel = viewModel(factory = AlWasmViewModel.factory(application))
            val settings by vm.settings.collectAsStateWithLifecycle()

            AlWasmTheme(
                themePreference = settings.themePreference,
                useDynamicColor = settings.useDynamicColor,
                fontScale = settings.fontScale
            ) {
                AlWasmAppScaffold(vm = vm)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AlWasmAppScaffold(vm: AlWasmViewModel) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val activeLocation by vm.activeLocation.collectAsStateWithLifecycle()
    val weatherState by vm.weatherState.collectAsStateWithLifecycle()
    val anwaStatus by vm.anwaStatus.collectAsStateWithLifecycle()
    val prayerState by vm.prayerState.collectAsStateWithLifecycle()
    val qiblaState by vm.qiblaState.collectAsStateWithLifecycle()
    val compassReading by vm.compassReading.collectAsStateWithLifecycle()
    val waypoints by vm.waypoints.collectAsStateWithLifecycle()
    val selectedTarget by vm.selectedTargetWaypoint.collectAsStateWithLifecycle()
    val liveGpsFix by vm.liveGpsFix.collectAsStateWithLifecycle()
    val uiMessage by vm.uiMessage.collectAsStateWithLifecycle()

    val activity = LocalContext.current as? android.app.Activity
    var currentTab by remember { mutableStateOf(if (activity?.intent?.getIntExtra("open_tab", 0) == 1) AlWasmDestination.PRAYER else AlWasmDestination.WEATHER_ANWA) }
    var showCityPicker by remember { mutableStateOf(false) }
    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiMessage) {
        val msg = uiMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            vm.clearUiMessage()
        }
    }

    fun checkLocationSettingsAndCapture() {
        if (true) {
            val activity = context as? android.app.Activity
            if (activity != null) {
                val request = com.google.android.gms.location.LocationRequest.Builder(
                    com.google.android.gms.location.Priority.PRIORITY_HIGH_ACCURACY, 1000L
                ).build()
                val builder = com.google.android.gms.location.LocationSettingsRequest.Builder()
                    .addLocationRequest(request).setAlwaysShow(false)
                com.google.android.gms.location.LocationServices.getSettingsClient(activity)
                    .checkLocationSettings(builder.build())
                    .addOnSuccessListener { vm.captureCurrentGpsForApp() }
                    .addOnFailureListener { e ->
                        if (e is com.google.android.gms.common.api.ResolvableApiException) {
                            runCatching { e.startResolutionForResult(activity, 1001) }
                                .onFailure { vm.captureCurrentGpsForApp() }
                        } else vm.captureCurrentGpsForApp()
                    }
            } else vm.captureCurrentGpsForApp()
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        hasLocationPermission = granted
        if (granted) {
            checkLocationSettingsAndCapture()
        } else {
            vm.postUiMessage("لم يتم منح صلاحية الموقع الجغرافي")
        }
    }

    fun requestLocationOrCapture() {
        if (hasLocationPermission) checkLocationSettingsAndCapture()
        else locationPermissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* تم تسجيل النتيجة تلقائياً للنظام */ }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        text = when (currentTab) {
                            AlWasmDestination.WEATHER_ANWA -> "الوسم • الطقس والأنواء"
                            AlWasmDestination.PRAYER -> "مواقيت الصلاة والمؤذن"
                            AlWasmDestination.QIBLA -> "اتجاه القبلة"
                            AlWasmDestination.NAVIGATION -> "الملاحة والنقاط المحفوظة"
                            AlWasmDestination.SETTINGS -> "الإعدادات"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.primary
                )
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            NavigationBar {
                AlWasmDestination.entries.forEach { dest ->
                    NavigationBarItem(
                        selected = currentTab == dest,
                        onClick = { currentTab = dest },
                        icon = {
                            Icon(imageVector = dest.icon, contentDescription = dest.titleAr)
                        },
                        label = {
                            Text(text = dest.titleAr)
                        }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            when (currentTab) {
                AlWasmDestination.WEATHER_ANWA -> WeatherAnwaScreen(
                    weatherState = weatherState,
                    anwaStatus = anwaStatus,
                    activeLocation = activeLocation,
                    settings = settings,
                    onRefreshWeather = vm::refreshWeather,
                    onOpenCityPicker = { showCityPicker = true }
                )
                AlWasmDestination.PRAYER -> PrayerScreen(
                    prayerState = prayerState,
                    activeLocation = activeLocation,
                    settings = settings,
                    onOpenCityPicker = { showCityPicker = true },
                    onCyclePrayerMode = vm::setPrayerAdhanMode,
                    onToggleGlobalAdhan = vm::setAdhanEnabledGlobally,
                    onSelectReminderMinutes = vm::setPrePrayerReminderMinutes,
                    onTestAdhan = vm::testAdhanNow,
                    onMuezzinChange = vm::setMuezzin,
                    onAdhanVolumeChange = vm::setAdhanVolume,
                    onStopAdhan = vm::stopAdhanNow
                )
                AlWasmDestination.QIBLA -> QiblaScreen(
                    qiblaState = qiblaState,
                    activeLocation = activeLocation,
                    settings = settings,
                    onOpenCityPicker = { showCityPicker = true }
                )
                AlWasmDestination.NAVIGATION -> NavigationScreen(
                    waypoints = waypoints,
                    selectedTarget = selectedTarget,
                    liveGpsFix = liveGpsFix,
                    activeLocation = activeLocation,
                    compassReading = compassReading,
                    settings = settings,
                    hasLocationPermission = hasLocationPermission,
                    onRequestLocationPermission = { requestLocationOrCapture() },
                    onSetGpsTracking = vm::setGpsNavigationTracking,
                    onSelectTarget = vm::selectTargetWaypoint,
                    onSaveCurrentLocation = vm::saveCurrentLocationAsWaypoint,
                    onAddManualWaypoint = vm::addManualWaypoint,
                    onUpdateWaypoint = vm::updateWaypoint,
                    onDeleteWaypoint = vm::deleteWaypoint
                )
                AlWasmDestination.SETTINGS -> SettingsScreen(
                    settings = settings,
                    activeLocation = activeLocation,
                    onOpenCityPicker = { showCityPicker = true },
                    onThemeChange = vm::setThemePreference,
                    onFontScaleChange = vm::setFontScale,
                    onDynamicColorChange = vm::setDynamicColor,
                    onCalculationMethodChange = vm::setCalculationMethod,
                    onAsrMadhhabChange = vm::setAsrMadhhab,
                    onUse24HourChange = vm::setUse24HourFormat,
                    onHijriOffsetChange = vm::setHijriOffset,
                    onTemperatureUnitChange = vm::setTemperatureUnit,
                    onWindUnitChange = vm::setWindSpeedUnit,
                    onCoordinateFormatChange = vm::setCoordinateFormat,
                    onHapticQiblaChange = vm::setHapticQiblaFeedback,
                    onRestoreDefaultWaypoints = vm::restoreDefaultWaypoints
                )
            }
        }
    }

    if (showCityPicker) {
        CityPickerBottomSheet(
            selectedCityId = settings.selectedCityId,
            isUsingGps = settings.useGpsLocation,
            onSelectCity = { city -> vm.selectCity(city.id) },
            onRequestGps = { requestLocationOrCapture() },
            onDismiss = { showCityPicker = false }
        )
    }
}
