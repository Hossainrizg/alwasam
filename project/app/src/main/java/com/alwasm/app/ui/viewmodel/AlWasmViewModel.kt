package com.alwasm.app.ui.viewmodel

import android.app.Application
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.alwasm.app.AlWasmApplication
import com.alwasm.app.adhan.AdhanPlaybackService
import com.alwasm.app.adhan.AdhanScheduler
import com.alwasm.app.data.model.ActiveAnwaStatus
import com.alwasm.app.data.model.AdhanSoundMode
import com.alwasm.app.data.model.AppSettings
import com.alwasm.app.data.model.AsrMadhhab
import com.alwasm.app.data.model.CalculationMethod
import com.alwasm.app.data.model.CoordinateFormat
import com.alwasm.app.data.model.PrayerType
import com.alwasm.app.data.model.TemperatureUnit
import com.alwasm.app.data.model.ThemePreference
import com.alwasm.app.data.model.Waypoint
import com.alwasm.app.data.model.WaypointCategory
import com.alwasm.app.data.model.WeatherSnapshot
import com.alwasm.app.data.model.WindSpeedUnit
import com.alwasm.app.data.repository.ActiveLocationInfo
import com.alwasm.app.domain.AnwaCalculator
import com.alwasm.app.domain.DailyPrayerSchedule
import com.alwasm.app.domain.GeoCalculator
import com.alwasm.app.domain.NextPrayerStatus
import com.alwasm.app.domain.PrayerTimesCalculator
import com.alwasm.app.sensors.CompassAccuracy
import com.alwasm.app.sensors.CompassReading
import com.alwasm.app.sensors.LocationFix
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

data class WeatherUiState(
    val snapshot: WeatherSnapshot? = null,
    val isLoading: Boolean = false,
    val errorMessageAr: String? = null
)

data class PrayerUiState(
    val schedule: DailyPrayerSchedule,
    val nextPrayer: NextPrayerStatus,
    val now: LocalDateTime
)

data class QiblaUiState(
    val qiblaBearingDeg: Double,
    val distanceToMakkahKm: Double,
    val compassReading: CompassReading
)

@OptIn(ExperimentalCoroutinesApi::class)
class AlWasmViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as AlWasmApplication
    private val settingsRepo = app.container.settingsRepository
    private val waypointsRepo = app.container.waypointsRepository
    private val weatherRepo = app.container.weatherRepository
    private val compassManager = app.container.compassSensorManager
    private val locationTracker = app.container.locationTracker

    val settings: StateFlow<AppSettings> = settingsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val activeLocation: StateFlow<ActiveLocationInfo> = settings
        .map { settingsRepo.resolveActiveLocation(it) }
        .distinctUntilChanged()
        .stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            settingsRepo.resolveActiveLocation(AppSettings())
        )

    private val _weatherState = MutableStateFlow(WeatherUiState(isLoading = true))
    val weatherState: StateFlow<WeatherUiState> = _weatherState.asStateFlow()

    val anwaStatus: StateFlow<ActiveAnwaStatus> = flow {
        while (true) {
            emit(AnwaCalculator.evaluate(LocalDate.now()))
            delay(60 * 60 * 1000L)
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, AnwaCalculator.evaluate(LocalDate.now()))

    private val secondTicker = flow {
        while (true) {
            emit(LocalDateTime.now())
            delay(1000L)
        }
    }

    val prayerState: StateFlow<PrayerUiState> = combine(
        settings,
        activeLocation,
        secondTicker
    ) { currentSettings, loc, now ->
        val zone = ZoneId.systemDefault()
        val schedule = PrayerTimesCalculator.calculateForDate(
            date = now.toLocalDate(),
            latitude = loc.latitude,
            longitude = loc.longitude,
            zoneId = zone,
            method = currentSettings.calculationMethod,
            madhhab = currentSettings.asrMadhhab
        )
        val next = PrayerTimesCalculator.nextPrayer(
            now = now,
            latitude = loc.latitude,
            longitude = loc.longitude,
            zoneId = zone,
            method = currentSettings.calculationMethod,
            madhhab = currentSettings.asrMadhhab
        )
        PrayerUiState(schedule = schedule, nextPrayer = next, now = now)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        run {
            val now = LocalDateTime.now()
            val loc = settingsRepo.resolveActiveLocation(AppSettings())
            PrayerUiState(
                schedule = PrayerTimesCalculator.calculateForDate(now.toLocalDate(), loc.latitude, loc.longitude),
                nextPrayer = PrayerTimesCalculator.nextPrayer(now, loc.latitude, loc.longitude),
                now = now
            )
        }
    )

    val compassReading: StateFlow<CompassReading> = activeLocation
        .flatMapLatest { loc ->
            compassManager.observeHeading(
                latitude = loc.latitude,
                longitude = loc.longitude,
                altitudeMeters = loc.elevationMeters.toFloat()
            )
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            CompassReading(0.0, 0.0, 0.0, CompassAccuracy.MEDIUM)
        )

    val qiblaState: StateFlow<QiblaUiState> = combine(
        activeLocation,
        compassReading
    ) { loc, reading ->
        QiblaUiState(
            qiblaBearingDeg = GeoCalculator.qiblaBearingDegrees(loc.latitude, loc.longitude),
            distanceToMakkahKm = GeoCalculator.distanceToMakkahKm(loc.latitude, loc.longitude),
            compassReading = reading
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        run {
            val loc = settingsRepo.resolveActiveLocation(AppSettings())
            QiblaUiState(
                qiblaBearingDeg = GeoCalculator.qiblaBearingDegrees(loc.latitude, loc.longitude),
                distanceToMakkahKm = GeoCalculator.distanceToMakkahKm(loc.latitude, loc.longitude),
                compassReading = CompassReading(0.0, 0.0, 0.0, CompassAccuracy.MEDIUM)
            )
        }
    )

    val waypoints: StateFlow<List<Waypoint>> = waypointsRepo.waypointsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _selectedTargetId = MutableStateFlow<String?>(null)
    val selectedTargetWaypoint: StateFlow<Waypoint?> = combine(
        waypoints,
        _selectedTargetId
    ) { list, targetId ->
        list.firstOrNull { it.id == targetId } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _isGpsNavigationActive = MutableStateFlow(false)
    val isGpsNavigationActive: StateFlow<Boolean> = _isGpsNavigationActive.asStateFlow()

    val liveGpsFix: StateFlow<LocationFix?> = _isGpsNavigationActive
        .flatMapLatest { active ->
            if (active && locationTracker.hasLocationPermission()) {
                locationTracker.observeLocationUpdates(1500L)
            } else {
                flow<LocationFix?> { emit(null) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _uiMessage = MutableStateFlow<String?>(null)
    val uiMessage: StateFlow<String?> = _uiMessage.asStateFlow()

    init {
        viewModelScope.launch {
            waypointsRepo.ensureSeeded()
        }

        viewModelScope.launch {
            activeLocation.collect { loc ->
                refreshWeatherFor(loc)
            }
        }

        // إعادة جدولة الأذان عند تغير الإعدادات أو الموقع
        viewModelScope.launch {
            combine(settings, activeLocation) { s, l -> s to l }.collect { (s, l) ->
                AdhanScheduler.scheduleUpcomingPrayers(app, s, l)
            }
        }
    }

    fun clearUiMessage() {
        _uiMessage.value = null
    }

    fun postUiMessage(msg: String) {
        _uiMessage.value = msg
    }

    fun refreshWeather() {
        viewModelScope.launch {
            refreshWeatherFor(activeLocation.value)
        }
    }

    private suspend fun refreshWeatherFor(location: ActiveLocationInfo) {
        val initial = weatherRepo.getCachedOrClimatology(location)
        _weatherState.value = WeatherUiState(snapshot = initial, isLoading = true)
        val result = weatherRepo.fetchLiveWeather(location)
        result.onSuccess { live ->
            _weatherState.value = WeatherUiState(snapshot = live, isLoading = false, errorMessageAr = null)
        }.onFailure {
            val fallback = _weatherState.value.snapshot ?: weatherRepo.buildClimatologyFallback(location)
            _weatherState.value = WeatherUiState(
                snapshot = fallback.copy(isLiveFromNetwork = false),
                isLoading = false,
                errorMessageAr = "تعذر تحديث الطقس المباشر — يتم عرض البيانات المحلية المحفوظة"
            )
        }
    }

    fun selectCity(cityId: String) {
        viewModelScope.launch {
            settingsRepo.selectCity(cityId)
        }
    }

    fun captureCurrentGpsForApp() {
        _isGpsNavigationActive.value = true
        viewModelScope.launch {
            val fix = locationTracker.fetchCurrentFix()
            if (fix != null) {
                settingsRepo.updateGpsLocation(fix.latitude, fix.longitude, fix.altitudeMeters, enableGps = true)
                _uiMessage.value = "تم تحديث الموقع عبر GPS بنجاح"
            } else {
                _uiMessage.value = "تعذر تحديد موقع GPS، تأكد من تفعيل خدمات الموقع"
            }
        }
    }

    fun setUseGps(enabled: Boolean) {
        viewModelScope.launch {
            if (enabled) {
                val fix = locationTracker.fetchCurrentFix()
                if (fix != null) {
                    settingsRepo.updateGpsLocation(fix.latitude, fix.longitude, fix.altitudeMeters, enableGps = true)
                } else {
                    settingsRepo.setUseGps(false)
                    _uiMessage.value = "لم يتم العثور على إشارة GPS حالياً"
                }
            } else {
                settingsRepo.setUseGps(false)
            }
        }
    }

    fun setGpsNavigationTracking(active: Boolean) {
        _isGpsNavigationActive.value = active
    }

    fun selectTargetWaypoint(id: String) {
        _selectedTargetId.value = id
    }

    fun saveCurrentLocationAsWaypoint(nameAr: String, noteAr: String, category: WaypointCategory) {
        viewModelScope.launch {
            val gps = liveGpsFix.value ?: locationTracker.fetchCurrentFix()
            val lat = gps?.latitude ?: activeLocation.value.latitude
            val lon = gps?.longitude ?: activeLocation.value.longitude
            val alt = gps?.altitudeMeters ?: activeLocation.value.elevationMeters.toDouble()
            val created = waypointsRepo.addWaypoint(
                nameAr = nameAr,
                noteAr = noteAr,
                latitude = lat,
                longitude = lon,
                elevationMeters = alt,
                category = category
            )
            _selectedTargetId.value = created.id
            _uiMessage.value = if (gps != null) {
                "تم حفظ نقطة GPS: ${created.nameAr}"
            } else {
                "تم حفظ النقطة بإحداثيات المنطقة الحالية: ${created.nameAr}"
            }
        }
    }

    fun addManualWaypoint(
        nameAr: String,
        noteAr: String,
        latitude: Double,
        longitude: Double,
        category: WaypointCategory
    ) {
        viewModelScope.launch {
            val created = waypointsRepo.addWaypoint(
                nameAr = nameAr,
                noteAr = noteAr,
                latitude = latitude,
                longitude = longitude,
                elevationMeters = null,
                category = category
            )
            _selectedTargetId.value = created.id
            _uiMessage.value = "تمت إضافة النقطة: ${created.nameAr}"
        }
    }

    fun updateWaypoint(waypoint: Waypoint) {
        viewModelScope.launch {
            waypointsRepo.updateWaypoint(waypoint)
            _uiMessage.value = "تم تحديث النقطة"
        }
    }

    fun deleteWaypoint(id: String) {
        viewModelScope.launch {
            waypointsRepo.deleteWaypoint(id)
            if (_selectedTargetId.value == id) {
                _selectedTargetId.value = null
            }
        }
    }

    fun restoreDefaultWaypoints() {
        viewModelScope.launch {
            waypointsRepo.restoreDefaultLandmarks()
            _uiMessage.value = "تمت استعادة معالم برقة الافتراضية"
        }
    }

    // إعدادات التطبيق والمؤذن
    fun setThemePreference(pref: ThemePreference) = viewModelScope.launch { settingsRepo.setThemePreference(pref) }
    fun setDynamicColor(enabled: Boolean) = viewModelScope.launch { settingsRepo.setDynamicColor(enabled) }
    fun setTemperatureUnit(unit: TemperatureUnit) = viewModelScope.launch { settingsRepo.setTemperatureUnit(unit) }
    fun setWindSpeedUnit(unit: WindSpeedUnit) = viewModelScope.launch { settingsRepo.setWindSpeedUnit(unit) }
    fun setCoordinateFormat(format: CoordinateFormat) = viewModelScope.launch { settingsRepo.setCoordinateFormat(format) }
    fun setCalculationMethod(method: CalculationMethod) = viewModelScope.launch { settingsRepo.setCalculationMethod(method) }
    fun setAsrMadhhab(madhhab: AsrMadhhab) = viewModelScope.launch { settingsRepo.setAsrMadhhab(madhhab) }
    fun setUse24HourFormat(use24: Boolean) = viewModelScope.launch { settingsRepo.setUse24HourFormat(use24) }
    fun setHijriOffset(offset: Int) = viewModelScope.launch { settingsRepo.setHijriOffset(offset) }
    fun setPrePrayerReminderMinutes(min: Int) = viewModelScope.launch { settingsRepo.setPrePrayerReminderMinutes(min) }
    fun setAdhanEnabledGlobally(enabled: Boolean) = viewModelScope.launch { settingsRepo.setAdhanEnabledGlobally(enabled) }
    fun setHapticQiblaFeedback(enabled: Boolean) = viewModelScope.launch { settingsRepo.setHapticQiblaFeedback(enabled) }
    fun setMuezzin(m: com.alwasm.app.data.model.Muezzin) = viewModelScope.launch { settingsRepo.setMuezzin(m) }
    fun setAdhanVolume(v: Float) = viewModelScope.launch { settingsRepo.setAdhanVolume(v) }
    fun setFontScale(v: Float) = viewModelScope.launch { settingsRepo.setFontScale(v) }
    fun setPrayerAdhanMode(prayer: PrayerType, mode: AdhanSoundMode) =
        viewModelScope.launch { settingsRepo.setPrayerAdhanMode(prayer, mode) }

    fun testAdhanNow() {
        val intent = Intent(app, AdhanPlaybackService::class.java).apply {
            action = AdhanPlaybackService.ACTION_TEST_ADHAN
            putExtra(AdhanScheduler.EXTRA_PRAYER_NAME, prayerState.value.nextPrayer.nextPrayer.name)
            putExtra(AdhanScheduler.EXTRA_SOUND_MODE, AdhanSoundMode.FULL_ADHAN.name)
            putExtra(AdhanScheduler.EXTRA_LOCATION_NAME, activeLocation.value.displayNameAr)
        }
        ContextCompat.startForegroundService(app, intent)
    }

    fun stopAdhanNow() {
        val intent = Intent(app, AdhanPlaybackService::class.java).apply {
            action = AdhanPlaybackService.ACTION_STOP_ADHAN
        }
        app.startService(intent)
    }

    companion object {
        fun factory(application: Application): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
                    return AlWasmViewModel(application) as T
                }
            }
    }
}
