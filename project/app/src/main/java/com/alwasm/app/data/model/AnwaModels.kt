package com.alwasm.app.data.model

enum class AnwaGroup(val code: String, val titleAr: String) {
    NAW("نوء", "الأنواء"),
    SEASON("فصل", "الفصول الأربعة"),
    SUB("موسم", "الليالي والمواسم"),
    RAIN("مطر", "مواسم المطر")
}

data class AnwaPeriod(
    val name: String,
    val group: AnwaGroup,
    val sm: Int,
    val sd: Int,
    val em: Int,
    val ed: Int,
    val total: Int? = null,
    val shift: Int = 0,
    val note: String = ""
) {
    val uniqueKey: String get() = "${group.code}_${name}_${sm}_${sd}"
}

data class AnwaPeriodStatus(
    val period: AnwaPeriod,
    val dayIndex: Int,
    val total: Int
) {
    val remaining: Int get() = total - dayIndex
    val progress: Int get() = dayIndex * 100 / total
    val progressFraction: Float get() = (dayIndex.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    val label: String get() = "$dayIndex ${period.name}"
}

data class UpcomingAnwaPeriod(
    val period: AnwaPeriod,
    val daysUntilStart: Int
)

data class ActiveAnwaStatus(
    val currentNaw: AnwaPeriodStatus?,
    val currentSeason: AnwaPeriodStatus?,
    val currentSubSeason: AnwaPeriodStatus?,
    val currentRainSeason: AnwaPeriodStatus? = null,
    val nextNaw: UpcomingAnwaPeriod?,
    val nextSubSeason: UpcomingAnwaPeriod?,
    val allPeriods: List<AnwaPeriod>
)
