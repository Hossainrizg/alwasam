package com.alwasm.app.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.alwasm.app.data.model.Waypoint
import com.alwasm.app.data.model.WaypointCategory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

private val Context.waypointsDataStore: DataStore<Preferences> by preferencesDataStore(name = "alwasm_waypoints")

class WaypointsRepository(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    private object Keys {
        val WAYPOINTS_JSON = stringPreferencesKey("waypoints_json")
        val SEEDED = booleanPreferencesKey("waypoints_seeded")
    }

    val waypointsFlow: Flow<List<Waypoint>> = context.waypointsDataStore.data.map { prefs ->
        val seeded = prefs[Keys.SEEDED] ?: false
        val raw = prefs[Keys.WAYPOINTS_JSON]
        if (!seeded && raw == null) {
            defaultCyrenaicaWaypoints()
        } else if (raw != null) {
            runCatching { json.decodeFromString<List<Waypoint>>(raw) }
                .getOrDefault(emptyList())
        } else {
            emptyList()
        }
    }

    suspend fun ensureSeeded() {
        context.waypointsDataStore.edit { prefs ->
            val seeded = prefs[Keys.SEEDED] ?: false
            if (!seeded && prefs[Keys.WAYPOINTS_JSON] == null) {
                prefs[Keys.WAYPOINTS_JSON] = json.encodeToString(defaultCyrenaicaWaypoints())
                prefs[Keys.SEEDED] = true
            }
        }
    }

    suspend fun addWaypoint(
        nameAr: String,
        noteAr: String,
        latitude: Double,
        longitude: Double,
        elevationMeters: Double?,
        category: WaypointCategory
    ): Waypoint {
        val newPoint = Waypoint(
            id = UUID.randomUUID().toString(),
            nameAr = nameAr.trim(),
            noteAr = noteAr.trim(),
            latitude = latitude,
            longitude = longitude,
            elevationMeters = elevationMeters,
            category = category,
            createdAtMillis = System.currentTimeMillis()
        )
        updateList { current -> listOf(newPoint) + current }
        return newPoint
    }

    suspend fun updateWaypoint(waypoint: Waypoint) {
        updateList { current ->
            current.map { if (it.id == waypoint.id) waypoint else it }
        }
    }

    suspend fun deleteWaypoint(id: String) {
        updateList { current -> current.filterNot { it.id == id } }
    }

    suspend fun restoreDefaultLandmarks() {
        context.waypointsDataStore.edit { prefs ->
            prefs[Keys.WAYPOINTS_JSON] = json.encodeToString(defaultCyrenaicaWaypoints())
            prefs[Keys.SEEDED] = true
        }
    }

    private suspend fun updateList(transform: (List<Waypoint>) -> List<Waypoint>) {
        context.waypointsDataStore.edit { prefs ->
            val existing = prefs[Keys.WAYPOINTS_JSON]?.let {
                runCatching { json.decodeFromString<List<Waypoint>>(it) }.getOrNull()
            } ?: if (prefs[Keys.SEEDED] == true) emptyList() else defaultCyrenaicaWaypoints()

            prefs[Keys.WAYPOINTS_JSON] = json.encodeToString(transform(existing))
            prefs[Keys.SEEDED] = true
        }
    }

    companion object {
        fun defaultCyrenaicaWaypoints(): List<Waypoint> = listOf(
            Waypoint(
                id = "cyrene_shahat",
                nameAr = "قورينا الأثرية — شحات",
                noteAr = "نقطة مرتفعة في الجبل الأخضر وعين أبوللو",
                latitude = 32.8250,
                longitude = 21.8583,
                elevationMeters = 595.0,
                category = WaypointCategory.LANDMARK
            )
        )
    }
}
