package com.alwasm.app.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class WaypointCategory(val labelAr: String) {
    CAMP("مخيم / بر"),
    WELL("بئر / عين ماء"),
    FISHING("صيد / نقطة بحرية"),
    FARM("مزرعة / مرعى"),
    LANDMARK("معلم جغرافي"),
    GENERAL("نقطة عامة")
}

@Serializable
data class Waypoint(
    val id: String,
    val nameAr: String,
    val noteAr: String = "",
    val latitude: Double,
    val longitude: Double,
    val elevationMeters: Double? = null,
    val category: WaypointCategory = WaypointCategory.GENERAL,
    val createdAtMillis: Long = System.currentTimeMillis()
)
