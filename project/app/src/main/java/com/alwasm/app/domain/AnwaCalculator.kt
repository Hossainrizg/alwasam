package com.alwasm.app.domain

import com.alwasm.app.data.model.ActiveAnwaStatus
import com.alwasm.app.data.model.AnwaGroup
import com.alwasm.app.data.model.AnwaPeriod
import com.alwasm.app.data.model.AnwaPeriodStatus
import com.alwasm.app.data.model.UpcomingAnwaPeriod
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * بيانات منقولة من جداول تراث برقة.
 * من (شهر/يوم) إلى (شهر/يوم) شاملة الطرفين.
 * total: عدد الأيام المذكور في الجدول إن اختلف عن عدد أيام المدى (بعض الفترات تبدأ مساءً).
 * shift: 1 إذا كانت البداية مساءً فيُحسب اليوم الأول من اليوم التالي.
 */
object AnwaCalculator {

    val table: List<AnwaPeriod> = listOf(
        // أنواء برقة (ذات البروج)
        AnwaPeriod("النجيمات", AnwaGroup.NAW, 12, 29, 1, 22),
        AnwaPeriod("سهيل", AnwaGroup.NAW, 1, 23, 2, 6),
        AnwaPeriod("العوّاء", AnwaGroup.NAW, 2, 7, 3, 3),
        AnwaPeriod("الغفسة", AnwaGroup.NAW, 5, 4, 5, 16),
        AnwaPeriod("الثريا", AnwaGroup.NAW, 5, 17, 6, 10),
        AnwaPeriod("الأصيفر", AnwaGroup.NAW, 6, 11, 6, 25),
        AnwaPeriod("الجوزاء", AnwaGroup.NAW, 6, 26, 7, 20),
        AnwaPeriod("المرزم", AnwaGroup.NAW, 7, 21, 8, 4),
        AnwaPeriod("النجيمات", AnwaGroup.NAW, 8, 5, 8, 29),
        AnwaPeriod("سهيل", AnwaGroup.NAW, 8, 30, 9, 14),
        AnwaPeriod("العوّاء", AnwaGroup.NAW, 9, 15, 10, 9),
        AnwaPeriod("الثريا", AnwaGroup.NAW, 10, 10, 11, 3),
        AnwaPeriod("الأصيفر", AnwaGroup.NAW, 11, 4, 11, 18),
        AnwaPeriod("الجوزاء", AnwaGroup.NAW, 11, 19, 12, 13),
        AnwaPeriod("المرزم", AnwaGroup.NAW, 12, 14, 12, 28),
        // الفصول الأربعة
        AnwaPeriod("الشتاء", AnwaGroup.SEASON, 11, 29, 2, 27),
        AnwaPeriod("الربيع", AnwaGroup.SEASON, 2, 28, 5, 29, total = 92),
        AnwaPeriod("الصيف", AnwaGroup.SEASON, 5, 30, 8, 29, total = 92),
        AnwaPeriod("الخريف", AnwaGroup.SEASON, 8, 30, 11, 28),
        // مواسم المطر (ذات البروج)
        AnwaPeriod("الليالي", AnwaGroup.RAIN, 12, 25, 2, 2),
        AnwaPeriod("الشتاء الأبيض", AnwaGroup.RAIN, 2, 3, 2, 27),
        AnwaPeriod("الولي", AnwaGroup.RAIN, 2, 28, 4, 13, total = 46),
        AnwaPeriod("اللوايا - الخماسين", AnwaGroup.RAIN, 4, 14, 5, 29),
        AnwaPeriod("أيام النقاضي", AnwaGroup.RAIN, 5, 30, 7, 26),
        AnwaPeriod("خريف الصيف", AnwaGroup.RAIN, 8, 30, 10, 13),
        AnwaPeriod("خريف البدري", AnwaGroup.RAIN, 10, 14, 11, 28),
        AnwaPeriod("الزعفرانيات", AnwaGroup.RAIN, 11, 29, 12, 23),
        // الليالي والمواسم
        AnwaPeriod("الكوالح", AnwaGroup.SUB, 12, 24, 1, 3, total = 10, shift = 1, note = "الليالي البيض"),
        AnwaPeriod("الطوالح", AnwaGroup.SUB, 1, 4, 1, 13, note = "الليالي البيض"),
        AnwaPeriod("الموالح", AnwaGroup.SUB, 1, 14, 1, 23, note = "الليالي السود"),
        AnwaPeriod("الصوالح", AnwaGroup.SUB, 1, 24, 2, 2, note = "الليالي السود"),
        AnwaPeriod("الشتاء الأبيض", AnwaGroup.SUB, 2, 2, 2, 13, total = 11, shift = 1),
        AnwaPeriod("قرة العنز", AnwaGroup.SUB, 2, 14, 2, 19),
        AnwaPeriod("فورار", AnwaGroup.SUB, 2, 13, 2, 27, total = 14, shift = 1),
        AnwaPeriod("المباركات", AnwaGroup.SUB, 3, 10, 3, 17),
        AnwaPeriod("نوء العمود", AnwaGroup.SUB, 7, 28, 7, 30, note = "الأيام 59 و60 و61 من الصيف"),
        AnwaPeriod("توت", AnwaGroup.SUB, 9, 29, 10, 6),
        AnwaPeriod("النصر", AnwaGroup.SUB, 10, 7, 10, 13),
    )

    fun find(date: LocalDate, group: AnwaGroup): AnwaPeriodStatus? {
        for (p in table) {
            if (p.group != group) continue
            for (y in intArrayOf(date.year, date.year - 1)) {
                val start = LocalDate.of(y, p.sm, p.sd)
                val endYear = if (p.em * 100 + p.ed < p.sm * 100 + p.sd) y + 1 else y
                val end = LocalDate.of(endYear, p.em, p.ed)
                if (!date.isBefore(start) && !date.isAfter(end)) {
                    val span = ChronoUnit.DAYS.between(start, end).toInt() + 1
                    val total = p.total ?: span
                    val idx = (ChronoUnit.DAYS.between(start, date).toInt() + 1 - p.shift).coerceIn(1, total)
                    return AnwaPeriodStatus(p, idx, total)
                }
            }
        }
        return null
    }

    fun periodSpanDays(period: AnwaPeriod, referenceYear: Int = 2026): Int {
        period.total?.let { return it }
        val start = LocalDate.of(referenceYear, period.sm, period.sd)
        val endYear = if (period.em * 100 + period.ed < period.sm * 100 + period.sd) referenceYear + 1 else referenceYear
        val end = LocalDate.of(endYear, period.em, period.ed)
        return ChronoUnit.DAYS.between(start, end).toInt() + 1
    }

    private fun findNext(date: LocalDate, group: AnwaGroup): UpcomingAnwaPeriod? {
        var best: UpcomingAnwaPeriod? = null
        for (p in table) {
            if (p.group != group) continue
            for (y in intArrayOf(date.year, date.year + 1)) {
                val effectiveStart = LocalDate.of(y, p.sm, p.sd).plusDays(p.shift.toLong())
                if (effectiveStart.isAfter(date)) {
                    val days = ChronoUnit.DAYS.between(date, effectiveStart).toInt()
                    if (best == null || days < best.daysUntilStart) {
                        best = UpcomingAnwaPeriod(p, days)
                    }
                    break
                }
            }
        }
        return best
    }

    fun evaluate(date: LocalDate = LocalDate.now()): ActiveAnwaStatus {
        return ActiveAnwaStatus(
            currentNaw = find(date, AnwaGroup.NAW),
            currentSeason = find(date, AnwaGroup.SEASON),
            currentSubSeason = find(date, AnwaGroup.SUB),
            currentRainSeason = find(date, AnwaGroup.RAIN),
            nextNaw = findNext(date, AnwaGroup.NAW),
            nextSubSeason = findNext(date, AnwaGroup.SUB),
            allPeriods = table
        )
    }
}
