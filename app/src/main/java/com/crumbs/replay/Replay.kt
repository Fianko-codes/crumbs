package com.crumbs.replay

import com.crumbs.payments.Company
import com.crumbs.payments.Crumb
import com.crumbs.payments.Destination
import com.crumbs.sweep.Sweep

/** One price in a company's history. */
data class PricePoint(val atMillis: Long, val usd: Double)

/** One company in the replay: the same crumbs bought every week, and what they came to. */
data class ReplayLine(
    val company: Company,
    val centsEachTime: Int,
    /** How many of the weeks had a price to buy at. */
    val times: Int,
    val units: Double,
    val worthUsd: Double,
) {
    val paidCents: Int get() = centsEachTime * times
}

/** The whole replay on one day: what had been put in by then and what it was worth. */
data class ReplayDay(val atMillis: Long, val paidUsd: Double, val worthUsd: Double)

data class ReplayResult(
    val days: Int,
    val everyDays: Int,
    val lines: List<ReplayLine>,
    /** One point a day, oldest first, for the chart. */
    val series: List<ReplayDay>,
) {
    val paidCents: Int get() = lines.sumOf { it.paidCents }
    val worthUsd: Double get() = lines.sumOf { it.worthUsd }
    val changePercent: Double? get() = if (paidCents == 0) null else (worthUsd / (paidCents / 100.0) - 1) * 100
}

/**
 * "These crumbs, every week, for the last 90 days."
 *
 * Takes the crumbs on the phone as one week's worth, buys the same again every week going back
 * 90 days at that day's price, and prices the lot today. It looks back and promises nothing.
 */
object Replay {
    private const val DAY = 86_400_000L

    /** One week's crumbs: cents for each company, with unlisted merchants under the jar. */
    fun week(crumbs: List<Crumb>): Map<Company, Int> = crumbs
        .groupBy { (it.destination as? Destination.Listed)?.company ?: Sweep.JAR }
        .mapValues { (_, list) -> list.sumOf { it.cents } }

    fun run(
        week: Map<Company, Int>,
        history: Map<String, List<PricePoint>>,
        nowMillis: Long,
        days: Int = 90,
        everyDays: Int = 7,
    ): ReplayResult {
        val start = nowMillis - days * DAY
        val buyDays = (0..days step everyDays).filter { it < days }
        val priced = week.entries.mapNotNull { (company, cents) ->
            val points = history[company.id]?.sortedBy { it.atMillis }.orEmpty()
            if (points.isEmpty() || cents <= 0) null else Triple(company, cents, points)
        }

        // units[c][d] is what company c holds at the end of day d.
        val held = priced.map { (_, cents, points) ->
            var units = 0.0
            var times = 0
            val byDay = DoubleArray(days + 1)
            for (day in 0..days) {
                if (day in buyDays) {
                    priceAt(points, start + day * DAY)?.let { units += cents / 100.0 / it; times++ }
                }
                byDay[day] = units
            }
            byDay to times
        }

        val lines = priced.mapIndexed { i, (company, cents, points) ->
            val (byDay, times) = held[i]
            ReplayLine(company, cents, times, byDay[days], byDay[days] * points.last().usd)
        }.sortedByDescending { it.paidCents }

        val series = (0..days).map { day ->
            val at = start + day * DAY
            var paid = 0.0
            var worth = 0.0
            priced.forEachIndexed { i, (_, cents, points) ->
                val units = held[i].first[day]
                if (units > 0) {
                    worth += units * (priceAt(points, at) ?: points.first().usd)
                    paid += cents / 100.0 * buyDays.count { it <= day && priceAt(points, start + it * DAY) != null }
                }
            }
            ReplayDay(at, paid, worth)
        }
        return ReplayResult(days, everyDays, lines, series)
    }

    /** The last price at or before [atMillis]. Null when the history starts later than that. */
    private fun priceAt(points: List<PricePoint>, atMillis: Long): Double? {
        var low = 0
        var high = points.size - 1
        if (points[0].atMillis > atMillis) return null
        while (low < high) {
            val mid = (low + high + 1) / 2
            if (points[mid].atMillis <= atMillis) low = mid else high = mid - 1
        }
        return points[low].usd
    }
}
