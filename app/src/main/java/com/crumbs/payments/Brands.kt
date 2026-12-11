package com.crumbs.payments

/** A listed company and the names its brands go by in payment notifications, all lower case. */
data class BrandEntry(val company: Company, val aliases: List<String>)

/**
 * Brand names as they appear in payment notifications, mapped to the listed company behind them.
 *
 * The table is [LISTED_BRANDS], built by tools/brand_table.py from Coingecko's live list of
 * tokenized assets. A company is in it only if it has a token on Solana, so a match always has
 * something a crumb can buy. Anything else goes to the default jar.
 */
object Brands {
    private val aliases: List<Pair<String, Company>> = LISTED_BRANDS
        .flatMap { entry -> entry.aliases.map { it.replace('’', '\'') to entry.company } }
        .distinctBy { it.first }
        .sortedByDescending { it.first.length }

    /**
     * Ways of paying that carry a company's name. "$4.25 with Google Pay at the corner shop" is a
     * payment to the corner shop, so these are blanked out before any brand is looked for.
     */
    private val instruments = listOf(
        "google pay", "google wallet", "gpay", "apple pay", "apple card", "apple cash",
        "amazon pay", "samsung pay", "meta pay", "shop pay",
    )

    /** How many companies the table holds, and the day it was checked against the live list. */
    val size: Int get() = LISTED_BRANDS.size
    val companies: List<Company> get() = LISTED_BRANDS.map { it.company }
    val checkedOn: String get() = BRAND_TABLE_DATE

    /** The first known brand named in [text], preferring longer names, or null. */
    fun find(text: String): Match? {
        var haystack = text.lowercase().replace('’', '\'')
        for (instrument in instruments) haystack = haystack.replace(instrument, " ".repeat(instrument.length))
        for ((alias, company) in aliases) {
            var at = haystack.indexOf(alias)
            while (at >= 0) {
                val before = haystack.getOrNull(at - 1)
                val after = haystack.getOrNull(at + alias.length)
                if (before?.isLetterOrDigit() != true && after?.isLetterOrDigit() != true) {
                    return Match(brand = text.substring(at, at + alias.length), company = company)
                }
                at = haystack.indexOf(alias, at + 1)
            }
        }
        return null
    }

    data class Match(val brand: String, val company: Company)
}
