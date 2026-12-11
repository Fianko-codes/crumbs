package com.crumbs.shelf

import com.crumbs.market.Holding
import com.crumbs.payments.Company
import com.crumbs.payments.SweepRecord
import com.crumbs.payments.SweptLine
import com.crumbs.sweep.Market
import com.crumbs.sweep.Sweep
import com.crumbs.sweep.TokenQuote
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShelfTest {
    private val alphabet: Company = Shelf.companies.first { it.ticker == "GOOGL" }

    private fun market(company: Company, vararg pools: Pair<Double, Double>) = Market(
        assetId = company.id,
        aggregatedUsd = 250.0,
        referenceUsd = null,
        tokens = pools.mapIndexed { i, (price, pool) -> TokenQuote("mint$i", "T$i", "Issuer", price, pool, 10) },
    )

    @Test
    fun `a holding is priced at the deepest pool and carries what this wallet paid`() {
        val sweeps = listOf(
            SweepRecord("s1", "me", 1, listOf(SweptLine(alphabet, "GOOGLx", 51, 0.0019, 267.0))),
            SweepRecord("s2", "me", 2, listOf(SweptLine(alphabet, "GOOGLx", 49, 0.0018, 268.0))),
            SweepRecord("s3", "someone else", 3, listOf(SweptLine(alphabet, "GOOGLx", 99, 0.0037, 268.0))),
        )
        val markets = mapOf(alphabet.id to market(alphabet, 300.0 to 2_000.0, 266.0 to 1_300_000.0))

        val row = Shelf.rows(listOf(Holding("GOOGL", "mint", 0.0037)), sweeps, markets, "me").single()

        assertEquals(alphabet, row.company)
        assertEquals(266.0, row.priceUsd!!, 0.0)
        assertEquals(0.0037 * 266.0, row.valueUsd!!, 1e-9)
        assertEquals(100, row.paidCents)
    }

    @Test
    fun `the biggest holding comes first and an unpriced one still shows`() {
        val holdings = listOf(Holding("SPY", "m1", 0.001), Holding("GOOGL", "m2", 0.01), Holding("MCD", "m3", 0.002), Holding("NOPE", "m4", 5.0))
        val markets = mapOf(alphabet.id to market(alphabet, 266.0 to 1e6), Sweep.JAR.id to market(Sweep.JAR))

        val rows = Shelf.rows(holdings, emptyList(), markets, "me")

        assertEquals(listOf("GOOGL", "SPY", "MCD"), rows.map { it.company.ticker })
        assertEquals(250.0, rows[1].priceUsd!!, 0.0) // no pool, so Coingecko's average
        assertNull(rows[2].valueUsd)
        assertEquals(0, rows[2].paidCents)
    }

    @Test
    fun `a company's monogram is its first letter`() {
        assertEquals("A", Shelf.monogram(alphabet))
        assertEquals("S", Shelf.monogram(Sweep.JAR))
        assertEquals("3", Shelf.monogram(Company("3M", "MMM", "3m")))
    }
}
