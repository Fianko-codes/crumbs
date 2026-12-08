package com.crumbs.payments

/**
 * Reads a payment out of a notification's title and text, on the device.
 *
 * A notification counts as a payment only when it carries a dollar amount and a payment cue,
 * so an advert that mentions a price does not become a crumb.
 */
object PaymentParser {
    private val amount = Regex("""(?:US\$|USD\s?|\$)\s?(\d{1,3}(?:,\d{3})+|\d+)(?:\.(\d{2}))?(?!\d)""")

    private val cue = Regex(
        """\b(paid|payment|purchase|charged|spent|debited|card ending|with (?:visa|mastercard|amex|your card|card))\b""",
        RegexOption.IGNORE_CASE,
    )

    private val merchantAfterPreposition = Regex("""\b(?:to|at)\s+([\p{L}\d][\p{L}\d&'’ .*-]{1,40}?)(?=\s+(?:with|using|on|via)\b|[.,;]|$)""")

    private val genericTitles = setOf("card payment", "payment", "purchase", "transaction", "payment sent", "wallet")

    data class Parsed(val payment: Payment, val destination: Destination)

    fun parse(notice: Notice): Parsed? {
        val body = listOf(notice.title, notice.text).filter { it.isNotBlank() }.joinToString(". ")
        if (!cue.containsMatchIn(body)) return null
        val found = amount.find(notice.text) ?: amount.find(notice.title) ?: return null
        val dollars = found.groupValues[1].replace(",", "").toLongOrNull() ?: return null
        val cents = found.groupValues[2].ifEmpty { "00" }.toLong()
        val amountCents = dollars * 100 + cents
        if (amountCents <= 0) return null

        val brand = Brands.find(body)
        if (brand != null) {
            return Parsed(Payment(brand.brand, amountCents), Destination.Listed(brand.company))
        }
        val merchant = merchantAfterPreposition.find(notice.text)?.groupValues?.get(1)?.trim()
            ?: notice.title.trim().takeIf { it.isNotEmpty() && it.lowercase() !in genericTitles }
            ?: "Unknown merchant"
        return Parsed(Payment(merchant, amountCents), Destination.DefaultJar)
    }
}
