package com.crumbs.market

import com.crumbs.replay.PricePoint
import com.crumbs.sweep.Market
import com.crumbs.sweep.TokenQuote
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Where the app gets its data: the Crumbs proxy, which holds the Coingecko key. Data by Coingecko API. */
const val PROXY_BASE = "https://crumbs-proxy.vercel.app/v1"

/** Prices for one sweep. A company whose calls failed is simply absent from [markets]. */
data class Prices(val markets: Map<String, Market>, val solUsd: Double?)

/**
 * Reads tokenized-stock prices through the proxy.
 *
 * For each company: the price across issuers, the share's own price, every issuer's token on
 * Solana, and the deepest pool for each of those tokens.
 */
object ProxyMarket {
    suspend fun prices(assetIds: List<String>): Prices = coroutineScope {
        val sol = async { attempt { JSONObject(get("/simple/price?ids=solana&vs_currencies=usd")).getJSONObject("solana").getDouble("usd") } }
        val references = async { attempt { references(assetIds) } ?: emptyMap() }
        val markets = assetIds.map { id -> async { attempt { market(id) } } }.awaitAll().filterNotNull()
        val shares = references.await()
        Prices(
            markets = markets.associate { it.assetId to it.copy(referenceUsd = shares[it.assetId]) },
            solUsd = sol.await(),
        )
    }

    /** The underlying share's price for each asset, from the perpetual markets Coingecko tracks. */
    private suspend fun references(assetIds: List<String>): Map<String, Double> {
        val rows = JSONArray(get("/derivatives/underlyings?underlying_type=rwa&rwa_ids=" + assetIds.joinToString(",")))
        val prices = HashMap<String, Double>()
        for (i in 0 until rows.length()) {
            val row = rows.getJSONObject(i)
            val price = row.optDouble("current_price")
            if (!price.isNaN() && price > 0) prices[row.getString("id")] = price
        }
        return prices
    }

    private suspend fun market(assetId: String): Market = coroutineScope {
        val detail = JSONObject(get("/rwas/$assetId?tokens=true&tokenized_market_data=true"))
        val aggregated = detail.getJSONObject("tokenized_market_data").getDouble("current_price")
        val ticker = detail.optString("symbol")
        val tokens = detail.optJSONArray("tokens") ?: JSONArray()
        val quotes = (0 until tokens.length())
            .map { tokens.getJSONObject(it) }
            .mapNotNull { token ->
                val mint = token.optJSONObject("platforms")?.optString("solana").orEmpty()
                if (mint.isEmpty()) null else async { attempt { quote(token, mint, ticker) } }
            }
            .awaitAll()
            .filterNotNull()
        Market(assetId = assetId, aggregatedUsd = aggregated, referenceUsd = null, tokens = quotes)
    }

    /** The token's price in its deepest pool, or null when it has no pool at all. */
    private suspend fun quote(token: JSONObject, mint: String, ticker: String): TokenQuote? {
        val pools = JSONObject(get("/onchain/networks/solana/tokens/$mint/pools")).optJSONArray("data") ?: return null
        var best: JSONObject? = null
        var bestReserve = -1.0
        for (i in 0 until pools.length()) {
            val attributes = pools.getJSONObject(i).getJSONObject("attributes")
            val reserve = attributes.optString("reserve_in_usd").toDoubleOrNull() ?: continue
            if (attributes.optString("token_price_usd").toDoubleOrNull() == null) continue
            if (reserve > bestReserve) {
                best = attributes
                bestReserve = reserve
            }
        }
        val pool = best ?: return null
        val day = pool.optJSONObject("transactions")?.optJSONObject("h24")
        return TokenQuote(
            mint = mint,
            symbol = displaySymbol(token.optString("symbol"), ticker),
            issuer = token.optJSONObject("issuer_details")?.optString("name").orEmpty().ifEmpty { "unknown issuer" },
            priceUsd = pool.getString("token_price_usd").toDouble(),
            poolUsd = bestReserve,
            trades24h = (day?.optInt("buys") ?: 0) + (day?.optInt("sells") ?: 0),
        )
    }

    /** Coingecko lower-cases symbols. Issuers write the ticker in capitals and keep their own suffix small: GOOGLx, GOOGLon. */
    private fun displaySymbol(token: String, ticker: String): String =
        if (ticker.isNotEmpty() && token.startsWith(ticker)) ticker.uppercase() + token.removePrefix(ticker) else token.uppercase()

    /**
     * Coingecko's aggregated price of a tokenized stock over the last [days] days, oldest first.
     * It comes hourly, which is more than a replay needs, so it is thinned to four points a day.
     */
    suspend fun history(assetId: String, days: Int = 90): List<PricePoint> = attempt {
        val prices = JSONObject(get("/rwas/$assetId/market_chart?days=$days")).getJSONArray("tokenized_prices")
        (0 until prices.length())
            .map { prices.getJSONArray(it) }
            .filter { !it.isNull(1) }
            .map { PricePoint(it.getLong(0), it.getDouble(1)) }
            .filter { it.usd > 0 }
            .let { points -> points.filterIndexed { i, _ -> i % 6 == 0 || i == points.lastIndex } }
    }.orEmpty()

    private suspend fun get(path: String): String = withContext(Dispatchers.IO) {
        val connection = URL(PROXY_BASE + path).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 25_000
            connection.setRequestProperty("accept", "application/json")
            if (connection.responseCode !in 200..299) throw IOException("The proxy answered ${connection.responseCode} for $path")
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    /** One failed call must not sink the whole sweep, so each is tried on its own. */
    private suspend fun <T> attempt(call: suspend () -> T): T? = try {
        call()
    } catch (e: IOException) {
        null
    } catch (e: org.json.JSONException) {
        null
    } catch (e: NumberFormatException) {
        null
    }
}
