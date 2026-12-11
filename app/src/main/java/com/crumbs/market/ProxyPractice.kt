package com.crumbs.market

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** The proxy said no, in words meant for the screen. */
class ProxyException(message: String) : IOException(message)

/** One company's crumbs in a sweep, as the proxy is asked to mint them. */
data class PracticeLine(val ticker: String, val cents: Int, val units: Double)

/** A sweep the proxy built and signed as fee payer, waiting for the wallet's signature. */
class BuiltSweep(val transaction: ByteArray, val lastValidBlockHeight: Long)

/** Practice tokens of one company in a wallet. */
data class Holding(val ticker: String, val mint: String, val units: Double)

/**
 * Practice tokens on Solana devnet, through the proxy.
 *
 * The proxy holds Crumbs' devnet key, which pays every fee. The phone holds no key at all:
 * it asks for a transaction, has the wallet sign it and hands it back.
 */
object ProxyPractice {
    suspend fun build(owner: String, lines: List<PracticeLine>): BuiltSweep {
        val body = JSONObject()
            .put("owner", owner)
            .put(
                "lines",
                JSONArray(lines.map { JSONObject().put("ticker", it.ticker).put("cents", it.cents).put("units", it.units) }),
            )
        val json = call("POST", "/practice/sweep", body)
        return BuiltSweep(
            transaction = Base64.decode(json.getString("transaction"), Base64.DEFAULT),
            lastValidBlockHeight = json.getLong("lastValidBlockHeight"),
        )
    }

    /** Sends the signed sweep and returns its signature once devnet has confirmed it. */
    suspend fun send(signed: ByteArray, lastValidBlockHeight: Long): String {
        val body = JSONObject()
            .put("transaction", Base64.encodeToString(signed, Base64.NO_WRAP))
            .put("lastValidBlockHeight", lastValidBlockHeight)
        return call("POST", "/practice/send", body).getString("signature")
    }

    suspend fun shelf(owner: String, tickers: List<String>): List<Holding> {
        val json = call("GET", "/practice/shelf?owner=$owner&tickers=${tickers.joinToString(",")}", null)
        val holdings = json.getJSONArray("holdings")
        return (0 until holdings.length()).map { holdings.getJSONObject(it) }.map {
            Holding(it.getString("ticker"), it.getString("mint"), it.getString("units").toDouble())
        }
    }

    private suspend fun call(method: String, path: String, body: JSONObject?): JSONObject = withContext(Dispatchers.IO) {
        val connection = URL(PROXY_BASE + path).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.connectTimeout = 10_000
            // Building a sweep can first create a company's practice mint, which waits for devnet.
            connection.readTimeout = 70_000
            connection.setRequestProperty("accept", "application/json")
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("content-type", "application/json")
                connection.outputStream.use { it.write(body.toString().toByteArray()) }
            }
            val ok = connection.responseCode in 200..299
            val text = (if (ok) connection.inputStream else connection.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            val json = try {
                JSONObject(text)
            } catch (e: JSONException) {
                throw ProxyException("The practice service answered ${connection.responseCode}.")
            }
            if (!ok) throw ProxyException(json.optString("error").ifEmpty { "The practice service answered ${connection.responseCode}." })
            json
        } finally {
            connection.disconnect()
        }
    }
}
