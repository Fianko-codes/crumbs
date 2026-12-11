package com.crumbs.sweep

import com.crumbs.payments.Company
import com.crumbs.payments.Crumb
import com.crumbs.payments.Destination
import com.crumbs.payments.Money
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil

/** One issuer's token for a stock on Solana, priced in its deepest pool. */
data class TokenQuote(
    val mint: String,
    val symbol: String,
    val issuer: String,
    val priceUsd: Double,
    /** Dollars held in that pool. */
    val poolUsd: Double,
    /** Trades in that pool over the last 24 hours. */
    val trades24h: Int,
)

/** What Coingecko says about one tokenized stock right now. */
data class Market(
    val assetId: String,
    /** The price across every issuer and venue. */
    val aggregatedUsd: Double,
    /** The price of the underlying share, when Coingecko has one. */
    val referenceUsd: Double?,
    val tokens: List<TokenQuote>,
)

data class Rules(
    /** A pool must hold at least this much. */
    val minPoolUsd: Double = 50_000.0,
    /** The token may sit this far from the reference price, in percent, either way. */
    val maxGapPercent: Double = 1.5,
    /** What a new token account costs on Solana. */
    val accountRentSol: Double = 0.00203928,
    /** Crumbs for a company must be worth this many times that cost before they are swept. */
    val rentMultiple: Double = 3.0,
)

enum class Verdict { BUY, WAIT, JAR }

/** One rule applied to one company: what was looked at, what it showed and whether it passed. */
data class Check(val name: String, val value: String, val passed: Boolean)

/** Everything decided about the crumbs for one company. */
data class SweepLine(
    val company: Company,
    val isJar: Boolean,
    val cents: Int,
    val payments: Int,
    /** Jar only: cents that came from companies whose own pool was too thin. */
    val redirectedCents: Int,
    val checks: List<Check>,
    val verdict: Verdict,
    val reason: String,
    val token: TokenQuote?,
    /** How much of [token] the crumbs buy, when the verdict is BUY. */
    val units: Double?,
    /** The ids of the crumbs behind this line. */
    val crumbIds: List<String>,
)

data class SweepPlan(val lines: List<SweepLine>, val solUsd: Double?, val rules: Rules, val marketOpen: Boolean) {
    val buying: List<SweepLine> get() = lines.filter { it.verdict == Verdict.BUY }
    val buyCents: Int get() = buying.sumOf { it.cents }
    val waitCents: Int get() = lines.filter { it.verdict == Verdict.WAIT }.sumOf { it.cents }

    /** The smallest amount worth a new token account at today's price of SOL, in cents. */
    val minimumCents: Int? get() = Sweep.minimumCents(solUsd, rules)
}

/**
 * Decides what happens to the crumbs that have piled up.
 *
 * For each company: which issuer's token to buy, whether its pool is healthy, whether its price is
 * fair against the underlying share, and whether the crumbs are big enough to be worth a token
 * account. Crumbs for a company with no healthy pool move to the default jar, which is then judged
 * by the same rules. Nothing here touches the network, so every rule can be tested.
 */
object Sweep {
    /** The default jar: a tokenized S&P 500 fund. */
    val JAR = Company(name = "S&P 500 jar", ticker = "SPY", id = "spdr-s-p-500-etf-trust")

    /** The Coingecko ids a plan for [crumbs] needs prices for. */
    fun assetIds(crumbs: List<Crumb>): List<String> =
        (crumbs.mapNotNull { (it.destination as? Destination.Listed)?.company?.id } + JAR.id).distinct()

    fun plan(
        crumbs: List<Crumb>,
        markets: Map<String, Market>,
        solUsd: Double?,
        marketOpen: Boolean,
        rules: Rules = Rules(),
    ): SweepPlan {
        val byCompany = crumbs
            .mapNotNull { crumb -> (crumb.destination as? Destination.Listed)?.let { it.company to crumb } }
            .groupBy({ it.first }, { it.second })
        val jarCrumbs = crumbs.filter { it.destination is Destination.DefaultJar }.toMutableList()

        val lines = mutableListOf<SweepLine>()
        var redirected = 0
        for ((company, theirs) in byCompany) {
            val line = decide(company, false, theirs, 0, markets[company.id], solUsd, marketOpen, rules)
            lines += line
            if (line.verdict == Verdict.JAR) {
                jarCrumbs += theirs
                redirected += line.cents
            }
        }
        if (jarCrumbs.isNotEmpty()) {
            lines += decide(JAR, true, jarCrumbs, redirected, markets[JAR.id], solUsd, marketOpen, rules)
        }
        return SweepPlan(lines, solUsd, rules, marketOpen)
    }

    fun minimumCents(solUsd: Double?, rules: Rules): Int? =
        solUsd?.let { ceil(rules.accountRentSol * it * rules.rentMultiple * 100).toInt() }

    private fun decide(
        company: Company,
        isJar: Boolean,
        crumbs: List<Crumb>,
        redirectedCents: Int,
        market: Market?,
        solUsd: Double?,
        marketOpen: Boolean,
        rules: Rules,
    ): SweepLine {
        val cents = crumbs.sumOf { it.cents }
        val checks = mutableListOf<Check>()
        fun line(verdict: Verdict, reason: String, token: TokenQuote? = null, units: Double? = null) = SweepLine(
            company, isJar, cents, crumbs.size, redirectedCents, checks.toList(), verdict, reason, token, units, crumbs.map { it.id },
        )

        if (market == null) return line(Verdict.WAIT, "Coingecko has no price for it right now. These crumbs wait.")

        // Which token: of the issuers whose pool is healthy, the one priced closest to the average.
        val healthy = market.tokens.filter { it.poolUsd >= rules.minPoolUsd && it.trades24h > 0 }
        val token = healthy.minByOrNull { abs(it.priceUsd - market.aggregatedUsd) } ?: market.tokens.maxByOrNull { it.poolUsd }
        checks += Check("TOKEN", token?.let { "${it.symbol} · ${it.issuer}" } ?: "none on Solana", token != null)

        // Is the pool healthy enough.
        val poolOk = token != null && token in healthy
        checks += Check("POOL", token?.let { "${Format.usdShort(it.poolUsd)} · ${Format.count(it.trades24h)} trades today" } ?: "no pool", poolOk)
        if (token == null || !poolOk) {
            return if (isJar) {
                line(Verdict.WAIT, "The jar's own pool is too thin today. These crumbs wait.", token)
            } else {
                line(Verdict.JAR, "No pool for it holds ${Format.usdShort(rules.minPoolUsd)} and traded today, so these crumbs go to the default jar.", token)
            }
        }

        // Is the price fair right now.
        val reference = market.referenceUsd ?: market.aggregatedUsd
        val gap = (token.priceUsd - reference) / reference * 100
        val fairOk = abs(gap) <= rules.maxGapPercent
        val against = if (market.referenceUsd != null) "the share" else "the average"
        checks += Check("FAIR", "${Format.signed(gap)}% against $against", fairOk)

        // Is it worth a transaction.
        val minimum = minimumCents(solUsd, rules)
        val sizeOk = minimum != null && cents >= minimum
        checks += Check("SIZE", if (minimum == null) "no price for SOL" else "${Money.crumb(cents)}, minimum ${Money.crumb(minimum)}", sizeOk)

        if (!fairOk) {
            val side = if (gap > 0) "above" else "below"
            val shut = if (marketOpen) "" else " while the US market is shut"
            return line(Verdict.WAIT, "The token is ${Format.plain(abs(gap))}% $side the share price$shut. These crumbs wait.", token)
        }
        if (!sizeOk) {
            return line(Verdict.WAIT, "Too small to be worth a new token account yet. These crumbs wait for more.", token)
        }
        val units = cents / 100.0 / token.priceUsd
        return line(Verdict.BUY, "Buys ${Format.units(units)} ${token.symbol} at ${Format.usd(token.priceUsd)}.", token, units)
    }
}

object Format {
    /** 1307424.0 -> "$1.31M", 159929.9 -> "$160K", 812.0 -> "$812" */
    fun usdShort(value: Double): String = when {
        value >= 1_000_000 -> "$" + String.format(Locale.US, "%.2f", value / 1_000_000) + "M"
        value >= 1_000 -> "$" + String.format(Locale.US, "%.0f", value / 1_000) + "K"
        else -> "$" + String.format(Locale.US, "%.0f", value)
    }

    /** 266.5171 -> "$266.52" */
    fun usd(value: Double): String = "$" + String.format(Locale.US, "%,.2f", value)

    /** 1814 -> "1,814" */
    fun count(value: Int): String = String.format(Locale.US, "%,d", value)

    /** 0.1349 -> "+0.13", -2.5 -> "-2.50" */
    fun signed(value: Double): String = String.format(Locale.US, "%+.2f", value)

    fun plain(value: Double): String = String.format(Locale.US, "%.2f", value)

    /** 0.0019136 -> "0.001914" */
    fun units(value: Double): String = String.format(Locale.US, "%.6f", value)
}
