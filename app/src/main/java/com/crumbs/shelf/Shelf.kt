package com.crumbs.shelf

import com.crumbs.market.Holding
import com.crumbs.payments.Brands
import com.crumbs.payments.Company
import com.crumbs.payments.ShelfRow
import com.crumbs.payments.SweepRecord
import com.crumbs.sweep.Market
import com.crumbs.sweep.Sweep

/** Turns what the wallet holds into the shelf: one row per company, priced today. */
object Shelf {
    /** Every company a practice token can stand for: the brand table and the default jar. */
    val companies: List<Company> get() = Brands.companies + Sweep.JAR

    /**
     * [holdings] come from the wallet on devnet, so the shelf is right even after a reinstall.
     * [sweeps] are this phone's own record and only add what was paid. Biggest holding first.
     */
    fun rows(holdings: List<Holding>, sweeps: List<SweepRecord>, markets: Map<String, Market>, owner: String): List<ShelfRow> {
        val byTicker = companies.associateBy { it.ticker }
        val paid = sweeps.filter { it.owner == owner }
            .flatMap { it.lines }
            .groupBy({ it.company.ticker }, { it.cents })
            .mapValues { it.value.sum() }
        return holdings.mapNotNull { holding ->
            val company = byTicker[holding.ticker] ?: return@mapNotNull null
            ShelfRow(
                company = company,
                units = holding.units,
                priceUsd = markets[company.id]?.let(::price),
                paidCents = paid[company.ticker] ?: 0,
            )
        }.sortedWith(compareByDescending<ShelfRow> { it.valueUsd ?: 0.0 }.thenBy { it.company.name })
    }

    /** The price of the deepest pool on Solana, which is what a sweep pays. Coingecko's average when there is none. */
    private fun price(market: Market): Double? =
        market.tokens.maxByOrNull { it.poolUsd }?.priceUsd ?: market.aggregatedUsd.takeIf { it > 0 }

    /** "A" for Alphabet, "S&P" would be too wide, so a jar gets its ticker's first letter too. */
    fun monogram(company: Company): String = company.name.first { it.isLetterOrDigit() }.uppercase()
}
