package com.crumbs.sweep

import com.crumbs.payments.CapturePath
import com.crumbs.payments.Company
import com.crumbs.payments.Crumb
import com.crumbs.payments.Destination
import com.crumbs.payments.Payment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class SweepTest {
    private val alphabet = Company("Alphabet", "GOOGL", "alphabet-class-a")
    private val netflix = Company("Netflix", "NFLX", "netflix")
    private val sol = 57.10 // a new token account costs about 12 cents, so the minimum is 35 cents

    private var next = 0
    private fun crumb(cents: Int, company: Company? = null) = Crumb(
        id = "c${next++}",
        payment = Payment("Somewhere", 100L - cents),
        cents = cents,
        destination = company?.let { Destination.Listed(it) } ?: Destination.DefaultJar,
        path = CapturePath.DIRECT,
        pathNote = "",
        atMillis = 0,
    )

    private fun token(symbol: String, price: Double, pool: Double, trades: Int = 500) =
        TokenQuote(mint = "mint-$symbol", symbol = symbol, issuer = "Issuer of $symbol", priceUsd = price, poolUsd = pool, trades24h = trades)

    private val alphabetMarket = Market(
        assetId = alphabet.id,
        aggregatedUsd = 266.00,
        referenceUsd = 266.16,
        tokens = listOf(
            token("GOOGLx", 266.52, 1_307_424.0),
            token("GOOGL", 266.05, 290_846.0),
            token("GOOGLon", 271.31, 2_152.0, trades = 1),
        ),
    )
    private val jarMarket = Market(Sweep.JAR.id, 703.19, 703.36, listOf(token("SPYx", 703.40, 900_000.0)))

    private fun plan(crumbs: List<Crumb>, vararg markets: Market, solUsd: Double? = sol, open: Boolean = true) =
        Sweep.plan(crumbs, markets.associateBy { it.assetId }, solUsd, open)

    @Test
    fun buysTheHealthyTokenPricedClosestToTheAverage() {
        val line = plan(listOf(crumb(51, alphabet)), alphabetMarket, jarMarket).lines.single()

        assertEquals(Verdict.BUY, line.verdict)
        assertEquals("GOOGL", line.token?.symbol) // closer to 266.00 than GOOGLx, although its pool is smaller
        assertEquals(0.51 / 266.05, line.units!!, 1e-12)
        assertEquals(listOf("TOKEN", "POOL", "FAIR", "SIZE"), line.checks.map { it.name })
        assertTrue(line.checks.all { it.passed })
    }

    @Test
    fun aThinPoolIsNeverChosenHoweverGoodItsPrice() {
        val market = alphabetMarket.copy(tokens = listOf(token("GOOGLon", 266.00, 2_152.0), token("GOOGLx", 266.52, 1_307_424.0)))

        assertEquals("GOOGLx", plan(listOf(crumb(51, alphabet)), market).lines.single().token?.symbol)
    }

    @Test
    fun aPoolNobodyTradedInTodayDoesNotCount() {
        val market = alphabetMarket.copy(tokens = listOf(token("GOOGLx", 266.52, 1_307_424.0, trades = 0)))

        assertEquals(Verdict.JAR, plan(listOf(crumb(51, alphabet)), market, jarMarket).lines.first().verdict)
    }

    @Test
    fun crumbsForACompanyWithNoHealthyPoolGoToTheJar() {
        val thin = Market(netflix.id, 59.47, 59.52, listOf(token("NFLXx", 59.50, 12_037.0)))
        val result = plan(listOf(crumb(30, netflix), crumb(75)), thin, jarMarket)

        val (company, jar) = result.lines
        assertEquals(Verdict.JAR, company.verdict)
        assertFalse(company.checks.single { it.name == "POOL" }.passed)
        assertTrue(jar.isJar)
        assertEquals(105, jar.cents)
        assertEquals(30, jar.redirectedCents)
        assertEquals(Verdict.BUY, jar.verdict)
        assertEquals(105, result.buyCents)
    }

    @Test
    fun aTokenTooFarAboveTheSharePriceWaits() {
        val market = alphabetMarket.copy(tokens = listOf(token("GOOGLx", 266.16 * 1.021, 1_307_424.0)))
        val line = plan(listOf(crumb(51, alphabet)), market, open = false).lines.single()

        assertEquals(Verdict.WAIT, line.verdict)
        assertFalse(line.checks.single { it.name == "FAIR" }.passed)
        assertTrue(line.reason, line.reason.contains("2.10% above the share price while the US market is shut"))
        assertNull(line.units)
    }

    @Test
    fun withNoSharePriceTheAverageAcrossIssuersIsTheReference() {
        val market = alphabetMarket.copy(referenceUsd = null)
        val fair = plan(listOf(crumb(51, alphabet)), market).lines.single().checks.single { it.name == "FAIR" }

        assertTrue(fair.passed)
        assertTrue(fair.value, fair.value.endsWith("against the average"))
    }

    @Test
    fun crumbsSmallerThanThreeTimesTheAccountCostWait() {
        assertEquals(35, Sweep.minimumCents(sol, Rules()))

        val small = plan(listOf(crumb(20, alphabet)), alphabetMarket).lines.single()
        assertEquals(Verdict.WAIT, small.verdict)
        assertFalse(small.checks.single { it.name == "SIZE" }.passed)

        val together = plan(listOf(crumb(20, alphabet), crumb(15, alphabet)), alphabetMarket).lines.single()
        assertEquals(Verdict.BUY, together.verdict)
        assertEquals(2, together.payments)
    }

    @Test
    fun withoutAPriceTheCrumbsWait() {
        val result = plan(listOf(crumb(51, alphabet)))

        assertEquals(Verdict.WAIT, result.lines.single().verdict)
        assertEquals(51, result.waitCents)
        assertEquals(0, result.buyCents)
    }

    @Test
    fun asksForEveryCompanyAndTheJar() {
        assertEquals(
            listOf("alphabet-class-a", "netflix", Sweep.JAR.id),
            Sweep.assetIds(listOf(crumb(51, alphabet), crumb(10, netflix), crumb(5, alphabet), crumb(75))),
        )
    }

    @Test
    fun theUsMarketIsOpenOnWeekdaysInNewYorkHours() {
        assertTrue(UsMarket.isOpen(Instant.parse("2026-12-11T15:00:00Z"))) // Friday 10:00 in New York
        assertFalse(UsMarket.isOpen(Instant.parse("2026-12-11T14:00:00Z"))) // Friday 9:00
        assertFalse(UsMarket.isOpen(Instant.parse("2026-12-11T21:00:00Z"))) // Friday 16:00
        assertFalse(UsMarket.isOpen(Instant.parse("2026-12-12T16:00:00Z"))) // Saturday
    }

    @Test
    fun numbersPrintTheWayAReceiptWould() {
        assertEquals("$1.31M", Format.usdShort(1_307_424.0))
        assertEquals("$160K", Format.usdShort(159_929.9))
        assertEquals("$812", Format.usdShort(812.0))
        assertEquals("+0.13", Format.signed(0.1349))
        assertEquals("0.001917", Format.units(0.51 / 266.05))
    }
}
