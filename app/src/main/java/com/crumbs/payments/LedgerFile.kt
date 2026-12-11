package com.crumbs.payments

import org.json.JSONArray
import org.json.JSONObject

/** The ledger as JSON text, and back. */
object LedgerFile {
    fun encode(ledger: Ledger): String = JSONObject()
        .put("version", 1)
        .put("crumbs", JSONArray(ledger.crumbs.map(::crumb)))
        .put("sweeps", JSONArray(ledger.sweeps.map(::sweep)))
        .put("shelf", ledger.shelf?.let(::shelf) ?: JSONObject.NULL)
        .toString()

    fun decode(text: String): Ledger {
        val json = JSONObject(text)
        return Ledger(
            crumbs = json.getJSONArray("crumbs").objects().map(::crumb),
            sweeps = json.getJSONArray("sweeps").objects().map(::sweep),
            shelf = json.optJSONObject("shelf")?.let(::shelf),
        )
    }

    private fun crumb(crumb: Crumb): JSONObject = JSONObject()
        .put("id", crumb.id)
        .put("merchant", crumb.payment.merchant)
        .put("amountCents", crumb.payment.amountCents)
        .put("cents", crumb.cents)
        .put("company", (crumb.destination as? Destination.Listed)?.let { company(it.company) } ?: JSONObject.NULL)
        .put("path", crumb.path.name)
        .put("pathNote", crumb.pathNote)
        .put("atMillis", crumb.atMillis)
        .put("sweptIn", crumb.sweptIn ?: JSONObject.NULL)

    private fun crumb(json: JSONObject): Crumb = Crumb(
        id = json.getString("id"),
        payment = Payment(json.getString("merchant"), json.getLong("amountCents")),
        cents = json.getInt("cents"),
        destination = json.optJSONObject("company")?.let { Destination.Listed(company(it)) } ?: Destination.DefaultJar,
        path = CapturePath.valueOf(json.getString("path")),
        pathNote = json.getString("pathNote"),
        atMillis = json.getLong("atMillis"),
        sweptIn = if (json.isNull("sweptIn")) null else json.getString("sweptIn"),
    )

    private fun company(company: Company): JSONObject =
        JSONObject().put("name", company.name).put("ticker", company.ticker).put("id", company.id)

    private fun company(json: JSONObject): Company =
        Company(json.getString("name"), json.getString("ticker"), json.getString("id"))

    private fun sweep(record: SweepRecord): JSONObject = JSONObject()
        .put("signature", record.signature)
        .put("owner", record.owner)
        .put("atMillis", record.atMillis)
        .put(
            "lines",
            JSONArray(
                record.lines.map {
                    JSONObject()
                        .put("company", company(it.company))
                        .put("symbol", it.symbol)
                        .put("cents", it.cents)
                        .put("units", it.units)
                        .put("priceUsd", it.priceUsd)
                },
            ),
        )

    private fun sweep(json: JSONObject): SweepRecord = SweepRecord(
        signature = json.getString("signature"),
        owner = json.getString("owner"),
        atMillis = json.getLong("atMillis"),
        lines = json.getJSONArray("lines").objects().map {
            SweptLine(
                company = company(it.getJSONObject("company")),
                symbol = it.getString("symbol"),
                cents = it.getInt("cents"),
                units = it.getDouble("units"),
                priceUsd = it.getDouble("priceUsd"),
            )
        },
    )

    private fun shelf(shelf: ShelfSnapshot): JSONObject = JSONObject()
        .put("owner", shelf.owner)
        .put("atMillis", shelf.atMillis)
        .put(
            "rows",
            JSONArray(
                shelf.rows.map {
                    JSONObject()
                        .put("company", company(it.company))
                        .put("units", it.units)
                        .put("priceUsd", it.priceUsd ?: JSONObject.NULL)
                        .put("paidCents", it.paidCents)
                },
            ),
        )

    private fun shelf(json: JSONObject): ShelfSnapshot = ShelfSnapshot(
        owner = json.getString("owner"),
        atMillis = json.getLong("atMillis"),
        rows = json.getJSONArray("rows").objects().map {
            ShelfRow(
                company = company(it.getJSONObject("company")),
                units = it.getDouble("units"),
                priceUsd = if (it.isNull("priceUsd")) null else it.getDouble("priceUsd"),
                paidCents = it.getInt("paidCents"),
            )
        },
    )

    private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map(::getJSONObject)
}
