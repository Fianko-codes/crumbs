package com.crumbs.payments

/**
 * Brand names as they appear in payment notifications, mapped to the listed company behind them.
 *
 * This is a hand-written seed that covers the demo payments. It is replaced by a table generated
 * from Coingecko's live list of tokenized stocks, and nothing outside that list is promised.
 */
object Brands {
    private val alphabet = Company("Alphabet", "GOOGL")
    private val mcdonalds = Company("McDonald's", "MCD")
    private val meta = Company("Meta", "META")
    private val microsoft = Company("Microsoft", "MSFT")
    private val amazon = Company("Amazon", "AMZN")

    private val aliases: List<Pair<String, Company>> = listOf(
        "google play" to alphabet,
        "youtube" to alphabet,
        "google" to alphabet,
        "mcdonald's" to mcdonalds,
        "mcdonalds" to mcdonalds,
        "whatsapp" to meta,
        "instagram" to meta,
        "xbox" to microsoft,
        "linkedin" to microsoft,
        "audible" to amazon,
        "amazon" to amazon,
    ).sortedByDescending { it.first.length }

    /** The first known brand named in [text], preferring longer names, or null. */
    fun find(text: String): Match? {
        val haystack = text.lowercase().replace('’', '\'')
        for ((alias, company) in aliases) {
            val at = haystack.indexOf(alias)
            if (at < 0) continue
            val before = haystack.getOrNull(at - 1)
            val after = haystack.getOrNull(at + alias.length)
            if (before?.isLetterOrDigit() == true || after?.isLetterOrDigit() == true) continue
            return Match(brand = text.substring(at, at + alias.length), company = company)
        }
        return null
    }

    data class Match(val brand: String, val company: Company)
}
