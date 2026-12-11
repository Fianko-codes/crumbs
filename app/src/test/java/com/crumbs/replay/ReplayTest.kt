package com.crumbs.replay

import com.crumbs.payments.CapturePath
import com.crumbs.payments.Company
import com.crumbs.payments.Crumb
import com.crumbs.payments.Destination
import com.crumbs.payments.Payment
import com.crumbs.sweep.Sweep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReplayTest {
    private val day = 86_400_000L
    private val now = 1_000 * day
    private val alphabet = Company("Alphabet", "GOOGL", "alphabet-class-a")
    private val netflix = Company("Netflix", "NFLX", "netflix")

    /** A price for every day of the last [days], from [price] of the day's number. */
    private fun daily(days: Int = 90, price: (Int) -> Double) =
        (0..days).map { PricePoint(now - (days - it) * day, price(it)) }

    private fun crumb(cents: Int, destination: Destination) =
        Crumb("id$cents", Payment("Shop", 100L - cents), cents, destination, CapturePath.DIRECT, "", now)

    @Test
    fun `a week is the crumbs by company with unlisted merchants in the jar`() {
        val week = Replay.week(listOf(crumb(51, Destination.Listed(alphabet)), crumb(20, Destination.Listed(alphabet)), crumb(75, Destination.DefaultJar)))

        assertEquals(mapOf(alphabet to 71, Sweep.JAR to 75), week)
    }

    @Test
    fun `a flat price gives back exactly what went in`() {
        val result = Replay.run(mapOf(alphabet to 50), mapOf(alphabet.id to daily { 200.0 }), now)
        val line = result.lines.single()

        assertEquals(13, line.times) // days 0, 7, ... 84
        assertEquals(650, result.paidCents)
        assertEquals(6.50, result.worthUsd, 1e-9)
        assertEquals(0.0, result.changePercent!!, 1e-9)
        assertEquals(91, result.series.size)
        assertEquals(0.50, result.series.first().paidUsd, 1e-9)
        assertEquals(6.50, result.series.last().paidUsd, 1e-9)
    }

    @Test
    fun `each week is bought at that day's price and the lot is priced today`() {
        // 100 for the first 45 days, 200 after: seven buys at 100, six at 200.
        val result = Replay.run(mapOf(alphabet to 100), mapOf(alphabet.id to daily { if (it < 45) 100.0 else 200.0 }), now)
        val line = result.lines.single()

        assertEquals(7 * 0.01 + 6 * 0.005, line.units, 1e-12)
        assertEquals((7 * 0.01 + 6 * 0.005) * 200.0, line.worthUsd, 1e-9)
        assertEquals(1300, line.paidCents)
        assertEquals(53.846, result.changePercent!!, 0.001)
    }

    @Test
    fun `a company with a shorter history only buys once it has a price`() {
        val history = mapOf(alphabet.id to daily { 100.0 }, netflix.id to daily(30) { 50.0 })
        val result = Replay.run(mapOf(alphabet to 100, netflix to 100), history, now)

        val short = result.lines.first { it.company == netflix }
        assertEquals(4, short.times) // its history starts on day 60, so it buys on days 63, 70, 77 and 84
        assertEquals(400, short.paidCents)
        assertEquals(1700, result.paidCents)
    }

    @Test
    fun `companies with no history are left out and nothing divides by zero`() {
        val result = Replay.run(mapOf(alphabet to 100), emptyMap(), now)

        assertEquals(emptyList<ReplayLine>(), result.lines)
        assertNull(result.changePercent)
        assertEquals(0.0, result.series.last().worthUsd, 0.0)
    }
}
