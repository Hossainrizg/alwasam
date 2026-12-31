package com.alwasm.app.ui.screens

import android.content.Intent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.alwasm.app.data.model.AppSettings
import com.alwasm.app.data.model.Waypoint
import com.alwasm.app.data.model.WaypointCategory
import com.alwasm.app.data.repository.ActiveLocationInfo
import com.alwasm.app.domain.GeoCalculator
import com.alwasm.app.sensors.CompassReading
import com.alwasm.app.sensors.LocationFix
import com.alwasm.app.ui.theme.GoldAccent
import com.alwasm.app.ui.theme.QiblaAlignedGreen
import com.alwasm.app.ui.theme.SeedPrimary
import java.util.Locale
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NavigationScreen(
    waypoints: List<Waypoint>,
    selectedTarget: Waypoint?,
    liveGpsFix: LocationFix?,
    activeLocation: ActiveLocationInfo,
    compassReading: CompassReading,
    settings: AppSettings,
    hasLocationPermission: Boolean,
    onRequestLocationPermission: () -> Unit,
    onSetGpsTracking: (Boolean) -> Unit,
    onSelectTarget: (String) -> Unit,
    onSaveCurrentLocation: (name: String, note: String, category: WaypointCategory) -> Unit,
    onAddManualWaypoint: (name: String, note: String, lat: Double, lon: Double, category: WaypointCategory) -> Unit,
    onUpdateWaypoint: (Waypoint) -> Unit,
    onDeleteWaypoint: (String) -> Unit
) {
    DisposableEffect(hasLocationPermission) {
        onSetGpsTracking(hasLocationPermission)
        onDispose {
            onSetGpsTracking(false)
        }
    }

    val context = LocalContext.current
    var selectedCategoryFilter by remember { mutableStateOf<WaypointCategory?>(null) }
    var showSaveCurrentDialog by remember { mutableStateOf(false) }
    var showManualDialog by remember { mutableStateOf(false) }
    var editingWaypoint by remember { mutableStateOf<Waypoint?>(null) }
    val originLat = liveGpsFix?.latitude ?: activeLocation.latitude
    val originLon = liveGpsFix?.longitude ?: activeLocation.longitude
    val isLiveGps = liveGpsFix != null

    var navNight by remember { mutableStateOf(false) }
    var showMap by remember { mutableStateOf(false) }
    var voiceOn by remember { mutableStateOf(true) }
    var pointsExpanded by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }
    var expandedWaypointId by remember { mutableStateOf<String?>(null) }
    var exportSelection by remember { mutableStateOf<Set<String>>(emptySet()) }
    var mapTarget by remember { mutableStateOf<Waypoint?>(null) }
    var navStopped by remember { mutableStateOf(false) }
    val importLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
                val gpxRegex = Regex("""lat="(-?\d+\.\d+)"\s+lon="(-?\d+\.\d+)"""")
                val nameRegex = Regex("""<name>([^<]+)</name>""")
                val names = nameRegex.findAll(text).map { it.groupValues[1] }.toList()
                val gpxMatches = gpxRegex.findAll(text).toList()
                if (gpxMatches.isNotEmpty()) {
                    gpxMatches.forEachIndexed { i, m ->
                        onAddManualWaypoint(names.getOrElse(i) { "مستوردة ${i + 1}" }, "", m.groupValues[1].toDouble(), m.groupValues[2].toDouble(), WaypointCategory.GENERAL)
                    }
                } else {
                    val regex = Regex("""(-?\d+\.\d+)\s*[, ]\s*(-?\d+\.\d+)""")
                    regex.findAll(text).forEachIndexed { i, m ->
                        onAddManualWaypoint("مستوردة ${i + 1}", "", m.groupValues[1].toDouble(), m.groupValues[2].toDouble(), WaypointCategory.GENERAL)
                    }
                }
            }
        }
    }
    val exportLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/gpx+xml")
    ) { uri ->
        if (uri != null) {
            runCatching {
                val gpx = buildString {
                    append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<gpx version=\"1.1\">\n")
                    (if (exportSelection.isEmpty()) waypoints else waypoints.filter { it.id in exportSelection }).forEach { append("<wpt lat=\"${it.latitude}\" lon=\"${it.longitude}\"><name>${it.nameAr}</name></wpt>\n") }
                    append("</gpx>")
                }
                context.contentResolver.openOutputStream(uri)?.use { it.write(gpx.toByteArray()) }
            }
        }
    }
    // التوجيه الصوتي المسجل
    val bearingToTarget = selectedTarget?.let {
        com.alwasm.app.domain.GeoCalculator.initialBearingDegrees(originLat, originLon, it.latitude, it.longitude)
    }
    androidx.compose.runtime.LaunchedEffect(bearingToTarget?.toInt(), voiceOn) {
        if (voiceOn && bearingToTarget != null && liveGpsFix != null) {
            val delta = com.alwasm.app.domain.GeoCalculator.signedAngleDelta(compassReading.trueHeadingDegrees, bearingToTarget)
            val res = when {
                kotlin.math.abs(delta) <= 20 -> com.alwasm.app.R.raw.nav_straight
                delta > 20 && delta <= 140 -> com.alwasm.app.R.raw.nav_right
                delta < -20 && delta >= -140 -> com.alwasm.app.R.raw.nav_left
                else -> com.alwasm.app.R.raw.nav_behind
            }
            runCatching { android.media.MediaPlayer.create(context, res)?.start() }
            kotlinx.coroutines.delay(20000)
        }
    }
    if (showMap) {
        var satellite by remember { mutableStateOf(false) }
        var mapZoomSignal by remember { mutableStateOf(0) }
        androidx.compose.ui.window.Dialog(onDismissRequest = { showMap = false }, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
            Box(modifier = Modifier.fillMaxSize()) {
                androidx.compose.ui.viewinterop.AndroidView(
                    factory = { ctx -> TileMapView(ctx, mapTarget?.latitude ?: originLat, mapTarget?.longitude ?: originLon).apply { points = waypoints.map { it.latitude to it.longitude } } },
                    update = { it.satellite = satellite; it.applyZoomSignal(mapZoomSignal); it.invalidate() },
                    modifier = Modifier.fillMaxSize()
                )
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    androidx.compose.material3.FilledTonalIconButton(onClick = { satellite = !satellite }) { Icon(imageVector = Icons.Rounded.Layers, contentDescription = if (satellite) "خريطة" else "قمر صناعي") }
                    androidx.compose.material3.IconButton(onClick = { showMap = false }) { Text("✕", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge, color = Color.White, modifier = Modifier.background(Color(0xFF0B4F5C), RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 4.dp)) }
                }
                Column(modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    androidx.compose.material3.FilledTonalIconButton(onClick = { mapZoomSignal++ }) { Text("+", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge) }
                    androidx.compose.material3.FilledTonalIconButton(onClick = { mapZoomSignal-- }) { Text("-", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge) }
                }
            }
        }
    }

    val filteredWaypoints = remember(waypoints, selectedCategoryFilter, searchQuery) {
        waypoints.filter {
            (selectedCategoryFilter == null || it.category == selectedCategoryFilter) &&
            (searchQuery.isBlank() || it.nameAr.contains(searchQuery.trim(), ignoreCase = true))
        }
    }

    val navColors = if (navNight) androidx.compose.material3.darkColorScheme(
        primary = androidx.compose.ui.graphics.Color(0xFFFF5252),
        onPrimary = androidx.compose.ui.graphics.Color.Black,
        background = androidx.compose.ui.graphics.Color(0xFF1A0000),
        onBackground = androidx.compose.ui.graphics.Color(0xFFFF8A80),
        surface = androidx.compose.ui.graphics.Color(0xFF2B0000),
        onSurface = androidx.compose.ui.graphics.Color(0xFFFF8A80),
        surfaceContainerLow = androidx.compose.ui.graphics.Color(0xFF2B0000),
        onSurfaceVariant = androidx.compose.ui.graphics.Color(0xFFFFAB91)
    ) else MaterialTheme.colorScheme
    MaterialTheme(colorScheme = navColors) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().then(
            if (navNight) Modifier.background(androidx.compose.ui.graphics.Color(0xFF1A0000)) else Modifier
        ),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (!navStopped && selectedTarget != null && (!hasLocationPermission || liveGpsFix == null)) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "تفعيل GPS للملاحة الدقيقة",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Text(
                                text = "اسمح بصلاحية الموقع لتوجيه السهم وحفظ نقاطك بدقة ميدانية",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(onClick = onRequestLocationPermission) {
                            Text("تفعيل")
                        }
                    }
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(if (navStopped || selectedTarget == null) "الملاحة متوقفة" else if (liveGpsFix != null) "🟢 GPS يعمل" else "🔴 GPS متوقف", fontWeight = FontWeight.Bold, color = if (navStopped || selectedTarget == null) GoldAccent else MaterialTheme.colorScheme.primary)
                OutlinedButton(onClick = { navStopped = !navStopped; onSetGpsTracking(!navStopped && hasLocationPermission) }, shape = RoundedCornerShape(14.dp)) { Text(if (navStopped) "بدء الملاحة" else "إيقاف الملاحة") }
            }
        }
        item {
            ArrowNavigationHudCard(
                target = selectedTarget,
                originLat = originLat,
                originLon = originLon,
                isLiveGps = isLiveGps,
                liveGpsFix = liveGpsFix,
                compassReading = compassReading,
                allWaypoints = waypoints,
                settings = settings,
                navNight = navNight
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { showSaveCurrentDialog = true },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(imageVector = Icons.Rounded.MyLocation, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("حفظ موقعي")
                }
                OutlinedButton(
                    onClick = { showManualDialog = true },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(imageVector = Icons.Rounded.AddLocationAlt, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("إضافة مكان")
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { showMap = true }, modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(14.dp)) { Text("الخريطة") }
                OutlinedButton(onClick = { navNight = !navNight }, modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(14.dp), colors = if (navNight) androidx.compose.material3.ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer) else androidx.compose.material3.ButtonDefaults.outlinedButtonColors()) { Text(if (navNight) "نهاري" else "ليلي") }
                OutlinedButton(onClick = { voiceOn = !voiceOn }, modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(14.dp), colors = if (voiceOn) androidx.compose.material3.ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer) else androidx.compose.material3.ButtonDefaults.outlinedButtonColors()) { Text(if (voiceOn) "الصوت" else "صامت") }
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { importLauncher.launch(arrayOf("*/*")) }, modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(14.dp)) { Text("استيراد إحداثيات") }
                OutlinedButton(onClick = { exportLauncher.launch("alwasam-points.gpx") }, modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(14.dp)) { Text("تصدير إحداثيات") }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { pointsExpanded = !pointsExpanded },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "النقاط المحفوظة (${filteredWaypoints.size})",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(if (pointsExpanded) "▴" else "▾", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                }
                if (pointsExpanded) androidx.compose.material3.OutlinedTextField(
                    value = searchQuery, onValueChange = { searchQuery = it },
                    placeholder = { Text("بحث عن نقطة محفوظة") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
                if (pointsExpanded) Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Checkbox(
                        checked = filteredWaypoints.isNotEmpty() && filteredWaypoints.all { it.id in exportSelection },
                        onCheckedChange = { checked ->
                            exportSelection = if (checked) exportSelection + filteredWaypoints.map { it.id } else exportSelection - filteredWaypoints.map { it.id }.toSet()
                        }
                    )
                    Text("تحديد الكل")
                }
                if (pointsExpanded) LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedCategoryFilter == null,
                            onClick = { selectedCategoryFilter = null },
                            label = { Text("الكل") }
                        )
                    }
                    items(WaypointCategory.entries) { cat ->
                        FilterChip(
                            selected = selectedCategoryFilter == cat,
                            onClick = {
                                selectedCategoryFilter = if (selectedCategoryFilter == cat) null else cat
                            },
                            label = { Text(cat.labelAr) }
                        )
                    }
                }
            }
        }

        if (pointsExpanded) items(filteredWaypoints, key = { it.id }) { wp ->
            val distanceM = GeoCalculator.distanceMeters(originLat, originLon, wp.latitude, wp.longitude)
            val bearingDeg = GeoCalculator.bearingDegrees(originLat, originLon, wp.latitude, wp.longitude)
            val isSelected = selectedTarget?.id == wp.id

            ElevatedCard(
                onClick = { onSelectTarget(wp.id) },
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    }
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = wp.nameAr,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 3,
                                softWrap = true
                            )
                        }

                        Row {
                            IconButton(onClick = { onSelectTarget(wp.id); navStopped = false }) {
                                Icon(imageVector = Icons.Rounded.Navigation, contentDescription = "اختيار النقطة", tint = if (isSelected) GoldAccent else MaterialTheme.colorScheme.primary)
                            }
                            androidx.compose.material3.Checkbox(
                                checked = wp.id in exportSelection,
                                onCheckedChange = { checked ->
                                    exportSelection = if (checked) exportSelection + wp.id else exportSelection - wp.id
                                }
                            )
                            IconButton(onClick = { expandedWaypointId = if (expandedWaypointId == wp.id) null else wp.id }) {
                                Text(if (expandedWaypointId == wp.id) "▴" else "▾", style = MaterialTheme.typography.titleLarge)
                            }
                        }
                    }
                    if (expandedWaypointId == wp.id) Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        IconButton(onClick = { mapTarget = wp; showMap = true }) { Text("🗺") }
                        IconButton(onClick = {
                            val coords = GeoCalculator.formatCoordinates(wp.latitude, wp.longitude, settings.coordinateFormat)
                            val shareText = "نقطة من تطبيق الوسم:\n${wp.nameAr}\nالإحداثيات: $coords\nhttps://maps.google.com/?q=${wp.latitude},${wp.longitude}"
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "مشاركة النقطة"))
                        }) { Icon(imageVector = Icons.Rounded.Share, contentDescription = "مشاركة") }
                        IconButton(onClick = { editingWaypoint = wp }) { Icon(imageVector = Icons.Rounded.Edit, contentDescription = "تعديل") }
                        IconButton(onClick = { onDeleteWaypoint(wp.id) }) { Icon(imageVector = Icons.Rounded.DeleteOutline, contentDescription = "حذف") }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }

    }
    if (showSaveCurrentDialog) {
        WaypointEditorDialog(
            title = "حفظ الموقع الحالي",
            initialName = "",
            initialNote = "",
            initialCoords = String.format(Locale.US, "%.5f, %.5f", originLat, originLon),
            allowCoordinateEdit = false,
            initialCategory = WaypointCategory.CAMP,
            onDismiss = { showSaveCurrentDialog = false },
            onConfirm = { name, note, _, _, category ->
                onSaveCurrentLocation(name, note, category)
                showSaveCurrentDialog = false
            }
        )
    }

    if (showManualDialog) {
        WaypointEditorDialog(
            title = "إضافة نقطة بالإحداثيات",
            initialName = "",
            initialNote = "",
            initialCoords = String.format(Locale.US, "%.5f, %.5f", originLat, originLon),
            allowCoordinateEdit = true,
            initialCategory = WaypointCategory.GENERAL,
            onDismiss = { showManualDialog = false },
            onConfirm = { name, note, lat, lon, category ->
                onAddManualWaypoint(name, note, lat, lon, category)
                showManualDialog = false
            }
        )
    }

    editingWaypoint?.let { wp ->
        WaypointEditorDialog(
            title = "تعديل النقطة",
            initialName = wp.nameAr,
            initialNote = wp.noteAr,
            initialCoords = String.format(Locale.US, "%.5f, %.5f", wp.latitude, wp.longitude),
            allowCoordinateEdit = true,
            initialCategory = wp.category,
            onDismiss = { editingWaypoint = null },
            onConfirm = { name, note, lat, lon, category ->
                onUpdateWaypoint(
                    wp.copy(
                        nameAr = name,
                        noteAr = note,
                        latitude = lat,
                        longitude = lon,
                        category = category
                    )
                )
                editingWaypoint = null
            }
        )
    }
}

@Composable
private fun ArrowNavigationHudCard(
    target: Waypoint?,
    originLat: Double,
    originLon: Double,
    isLiveGps: Boolean,
    liveGpsFix: LocationFix?,
    compassReading: CompassReading,
    allWaypoints: List<Waypoint>,
    settings: AppSettings,
    navNight: Boolean = false
) {
    val heading = compassReading.trueHeadingDegrees
    val distanceM = target?.let {
        GeoCalculator.distanceMeters(originLat, originLon, it.latitude, it.longitude)
    } ?: 0.0
    val targetBearing = target?.let {
        GeoCalculator.bearingDegrees(originLat, originLon, it.latitude, it.longitude)
    } ?: 0.0

    val relativeAngle = GeoCalculator.signedAngleDelta(heading, targetBearing).toFloat()
    var continuousArrow by remember { mutableStateOf(relativeAngle) }
    val stepDelta = GeoCalculator.signedAngleDelta(
        GeoCalculator.normalizeDegrees(continuousArrow.toDouble()),
        GeoCalculator.normalizeDegrees(relativeAngle.toDouble())
    ).toFloat()
    continuousArrow += stepDelta

    val animatedArrow by animateFloatAsState(
        targetValue = continuousArrow,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "navArrow"
    )

    val hasArrived = target != null && distanceM <= 20.0

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.linearGradient(
                    colors = if (navNight) listOf(Color(0xFF1A0000), Color(0xFF2B0000), Color(0xFF3D0000)) else listOf(SeedPrimary, Color(0xFF0B4962), Color(0xFF145B73))
                )
            )
            .padding(20.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Navigation,
                        contentDescription = null,
                        tint = GoldAccent
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = target?.nameAr ?: "اختر نقطة للبدء",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isLiveGps) QiblaAlignedGreen else Color.White.copy(alpha = 0.18f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GpsFixed,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isLiveGps) {
                                if (liveGpsFix != null) "🟢 GPS يعمل ±${liveGpsFix.accuracyMeters.toInt()} م" else "🔴 GPS غير متصل"
                            } else {
                                "مرجع المنطقة"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                    }
                }
            }

            if (target != null) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // سهم الملاحة الرئيسي
                    Canvas(
                        modifier = Modifier
                            .size(280.dp)
                            .aspectRatio(1f)
                    ) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val r = size.minDimension / 2f - 6.dp.toPx()

                        drawCircle(
                            color = Color.White.copy(alpha = 0.10f),
                            radius = r,
                            center = center
                        )
                        drawCircle(
                            color = if (hasArrived) QiblaAlignedGreen else GoldAccent.copy(alpha = 0.65f),
                            radius = r,
                            center = center,
                            style = Stroke(width = 4.dp.toPx())
                        )

                        rotate(degrees = animatedArrow, pivot = center) {
                            val arrowPath = Path().apply {
                                moveTo(center.x, center.y - r + 14.dp.toPx())
                                lineTo(center.x - 24.dp.toPx(), center.y + 24.dp.toPx())
                                lineTo(center.x, center.y + 10.dp.toPx())
                                lineTo(center.x + 24.dp.toPx(), center.y + 24.dp.toPx())
                                close()
                            }
                            drawPath(
                                path = arrowPath,
                                color = if (hasArrived) QiblaAlignedGreen else GoldAccent
                            )
                            drawLine(
                                color = Color.White,
                                start = Offset(center.x, center.y - r + 18.dp.toPx()),
                                end = Offset(center.x, center.y + 10.dp.toPx()),
                                strokeWidth = 2.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                    }


                    // رادار مصغّر تحت البوصلة
                    Canvas(
                        modifier = Modifier
                            .size(140.dp)
                            .aspectRatio(1f)
                    ) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val r = size.minDimension / 2f - 4.dp.toPx()
                        drawCircle(color = Color.Black.copy(alpha = 0.25f), radius = r, center = center)
                        drawCircle(color = Color.White.copy(alpha = 0.22f), radius = r, center = center, style = Stroke(width = 1.5.dp.toPx()))
                        drawCircle(color = Color.White.copy(alpha = 0.16f), radius = r * 0.5f, center = center, style = Stroke(width = 1.dp.toPx()))
                        val maxRadarRangeMeters = maxOf(distanceM, 5000.0)
                        allWaypoints.forEach { wp ->
                            val d = GeoCalculator.distanceMeters(originLat, originLon, wp.latitude, wp.longitude)
                            val b = GeoCalculator.bearingDegrees(originLat, originLon, wp.latitude, wp.longitude)
                            val relRad = Math.toRadians(b - heading - 90.0)
                            val normDist = min(1.0, d / maxRadarRangeMeters).toFloat() * (r - 8.dp.toPx())
                            val px = center.x + normDist * cos(relRad).toFloat()
                            val py = center.y + normDist * sin(relRad).toFloat()
                            val isCurr = wp.id == target.id
                            drawCircle(
                                color = if (isCurr) GoldAccent else Color.White.copy(alpha = 0.7f),
                                radius = if (isCurr) 5.dp.toPx() else 3.dp.toPx(),
                                center = Offset(px, py)
                            )
                        }
                        drawCircle(color = Color(0xFF4FC3F7), radius = 4.dp.toPx(), center = center)
                    }
                }

                if (hasArrived) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = QiblaAlignedGreen
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(imageVector = Icons.Rounded.Flag, contentDescription = null, tint = Color.White)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "وصلت إلى الهدف!",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth()) {
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) { HudStat("المسافة", GeoCalculator.formatDistanceAr(distanceM)) }
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) { HudStat("اتجاه الهدف", "${String.format(Locale.US, "%.0f°", targetBearing)} ${GeoCalculator.cardinalDirectionAr(targetBearing)}") }
                }
                Row(modifier = Modifier.fillMaxWidth()) {
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) { HudStat("زمن السيارة", formatWalkingEta(distanceM, liveGpsFix?.speedMps ?: 0f)) }
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) { HudStat("السرعة", "${((liveGpsFix?.speedMps ?: 0f) * 3.6f).toInt()} كم/س") }
                }

                Text(
                    text = GeoCalculator.formatCoordinates(target.latitude, target.longitude, settings.coordinateFormat),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.78f)
                )
            }
        }
    }
}

@Composable
private fun HudStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = GoldAccent,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = true
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.8f)
        )
    }
}

private fun formatWalkingEta(distanceMeters: Double, currentSpeedMps: Float): String {
    val speed = if (currentSpeedMps > 2f) currentSpeedMps.toDouble() else 22.2 // ~80 كم/س بالسيارة
    val minutes = (distanceMeters / speed / 60.0).toInt().coerceAtLeast(1)
    return if (minutes < 60) {
        "$minutes د"
    } else {
        val h = minutes / 60
        val m = minutes % 60
        "${h}س ${m}د"
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WaypointEditorDialog(
    title: String,
    initialName: String,
    initialNote: String,
    initialCoords: String,
    allowCoordinateEdit: Boolean,
    initialCategory: WaypointCategory,
    onDismiss: () -> Unit,
    onConfirm: (name: String, note: String, lat: Double, lon: Double, category: WaypointCategory) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var note by remember { mutableStateOf(initialNote) }
    var coordsInput by remember { mutableStateOf(initialCoords) }
    var category by remember { mutableStateOf(initialCategory) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("اسم النقطة (مثال: بئر الغزالة)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("وصف أو ملاحظة") },
                    modifier = Modifier.fillMaxWidth()
                )
                if (allowCoordinateEdit) {
                    OutlinedTextField(
                        value = coordsInput,
                        onValueChange = { coordsInput = it },
                        label = { Text("الإحداثيات (خط العرض, خط الطول)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Text(
                    text = "التصنيف",
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    WaypointCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.labelAr) }
                        )
                    }
                }
                errorText?.let {
                    Text(
                        text = it,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = GeoCalculator.parseCoordinatePair(coordsInput)
                    when {
                        name.isBlank() -> errorText = "يرجى كتابة اسم النقطة"
                        parsed == null -> errorText = "صيغة الإحداثيات غير صحيحة (مثال: 32.1194, 20.0868)"
                        else -> onConfirm(name.trim(), note.trim(), parsed.first, parsed.second, category)
                    }
                }
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        }
    )
}


private class TileMapView(context: android.content.Context, lat: Double, lon: Double) : android.view.View(context) {
    var satellite = false
    var points: List<Pair<Double, Double>> = emptyList()
    private var lastZoomSignal = 0
    fun applyZoomSignal(signal: Int) {
        if (signal > lastZoomSignal && zoom < 18) { zoom++; centerX *= 2; centerY *= 2; cache.clear() }
        else if (signal < lastZoomSignal && zoom > 3) { zoom--; centerX /= 2; centerY /= 2; cache.clear() }
        lastZoomSignal = signal
    }
    private var zoom = 13
    private var centerX = lonToTileX(lon, zoom)
    private var centerY = latToTileY(lat, zoom)
    private val cache = mutableMapOf<String, android.graphics.Bitmap?>()
    private val paint = android.graphics.Paint()
    private var lastX = 0f; private var lastY = 0f
    private var downTime = 0L
    private var lastTapTime = 0L
    private var pinchDist = 0f
    init { isClickable = true }
    private fun lonToTileX(lon: Double, z: Int) = (lon + 180.0) / 360.0 * (1 shl z)
    private fun latToTileY(lat: Double, z: Int): Double {
        val r = Math.toRadians(lat)
        return (1.0 - kotlin.math.ln(kotlin.math.tan(r) + 1.0 / kotlin.math.cos(r)) / Math.PI) / 2.0 * (1 shl z)
    }
    override fun onTouchEvent(e: android.view.MotionEvent): Boolean {
        when (e.actionMasked) {
            android.view.MotionEvent.ACTION_DOWN -> { lastX = e.x; lastY = e.y; downTime = e.eventTime }
            android.view.MotionEvent.ACTION_MOVE -> {
                if (e.pointerCount >= 2) {
                    val d = kotlin.math.hypot(e.getX(0) - e.getX(1), e.getY(0) - e.getY(1))
                    if (pinchDist > 0f) {
                        if (d > pinchDist * 1.3f && zoom < 18) { zoom++; centerX *= 2; centerY *= 2; cache.clear(); pinchDist = d }
                        else if (d < pinchDist / 1.3f && zoom > 3) { zoom--; centerX /= 2; centerY /= 2; cache.clear(); pinchDist = d }
                    } else pinchDist = d
                } else {
                    centerX -= (e.x - lastX) / 640.0; centerY -= (e.y - lastY) / 640.0
                    lastX = e.x; lastY = e.y
                }
                invalidate()
            }
            android.view.MotionEvent.ACTION_UP -> {
                pinchDist = 0f
                if (e.eventTime - downTime < 250) {
                    if (e.eventTime - lastTapTime < 350) {
                        val old = zoom; zoom = (zoom + 1).coerceAtMost(18)
                        if (zoom != old) { centerX *= 2; centerY *= 2; cache.clear(); invalidate() }
                        lastTapTime = 0L
                    } else lastTapTime = e.eventTime
                }
            }
        }
        return true
    }
    override fun onDraw(canvas: android.graphics.Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(android.graphics.Color.rgb(220, 230, 220))
        val tilesX = width / 256 + 2; val tilesY = height / 256 + 2
        val startX = kotlin.math.floor(centerX).toInt() - tilesX / 2
        val startY = kotlin.math.floor(centerY).toInt() - tilesY / 2
        for (tx in startX..startX + tilesX) for (ty in startY..startY + tilesY) {
            val key = "${if (satellite) "s" else "m"}/$zoom/$tx/$ty"
            val bmp = cache[key]
            val left = ((tx - centerX) * 640 + width / 2).toFloat()
            val top = ((ty - centerY) * 640 + height / 2).toFloat()
            if (bmp != null) canvas.drawBitmap(bmp, null, android.graphics.RectF(left, top, left + 640, top + 640), paint)
            else if (!cache.containsKey(key)) {
                cache[key] = null
                Thread {
                    try {
                        val url = java.net.URL("https://mt1.google.com/vt/lyrs=${if (satellite) "s" else "m"}&x=$tx&y=$ty&z=$zoom")
                        val conn = url.openConnection() as java.net.HttpURLConnection
                        conn.setRequestProperty("User-Agent", "Mozilla/5.0")
                        val b = android.graphics.BitmapFactory.decodeStream(conn.inputStream)
                        post { cache[key] = b; invalidate() }
                    } catch (_: Exception) {}
                }.start()
            }
        }
        for ((plat, plon) in points) {
            val px = ((lonToTileX(plon, zoom) - centerX) * 640 + width / 2).toFloat()
            val py = ((latToTileY(plat, zoom) - centerY) * 640 + height / 2).toFloat()
            paint.color = android.graphics.Color.RED
            canvas.drawCircle(px, py - 20f, 26f, paint)
            val pp = android.graphics.Path()
            pp.moveTo(px - 9f, py - 2f); pp.lineTo(px + 9f, py - 2f); pp.lineTo(px, py + 16f); pp.close()
            canvas.drawPath(pp, paint)
            paint.color = android.graphics.Color.WHITE
            canvas.drawCircle(px, py - 20f, 11f, paint)
        }
        paint.color = android.graphics.Color.WHITE
        canvas.drawCircle(width / 2f, height / 2f, 18f, paint)
        paint.color = android.graphics.Color.rgb(11, 79, 92)
        canvas.drawCircle(width / 2f, height / 2f, 12f, paint)
    }
}
