package com.crumbs.payments

/** What a notification said, as Android delivered it. It is parsed on the device and never sent anywhere. */
data class Notice(
    val title: String,
    val text: String,
    val sourcePackage: String,
)

/** A payment read out of a [Notice]. */
data class Payment(
    val merchant: String,
    val amountCents: Long,
)

/** A listed company whose tokenized stock a crumb can buy. */
data class Company(
    val name: String,
    val ticker: String,
    /** Coingecko's id for the tokenized asset, as used in `/rwas/{id}`. */
    val id: String,
)

/** Where a crumb goes: the company that was paid, or the user's default jar when no listed company matches. */
sealed interface Destination {
    val label: String

    data class Listed(val company: Company) : Destination {
        override val label: String get() = company.name
    }

    data object DefaultJar : Destination {
        override val label: String get() = "your default jar"
    }
}

/** How a payment reached the parser. The screen always says which one ran. */
enum class CapturePath {
    /** The notification listener caught a notification Android posted. */
    LISTENER,

    /** The text was handed straight to the parser, without the listener. */
    DIRECT,
}

/** The round-up set aside for one payment. */
data class Crumb(
    val id: String,
    val payment: Payment,
    val cents: Int,
    val destination: Destination,
    val path: CapturePath,
    /** One sentence on why this path ran, shown under the crumb. */
    val pathNote: String,
    val atMillis: Long,
) {
    /** "51¢ for Alphabet" */
    val headline: String get() = "${Money.crumb(cents)} for ${destination.label}"
}

object Money {
    /** Round a payment up to the next whole dollar and return the difference in cents. */
    fun roundUpCents(amountCents: Long): Int = ((100 - amountCents % 100) % 100).toInt()

    /** 51 -> "51¢", 120 -> "$1.20" */
    fun crumb(cents: Int): String = if (cents < 100) "$cents¢" else dollars(cents.toLong())

    /** 749 -> "$7.49" */
    fun dollars(cents: Long): String = "$" + cents / 100 + "." + (cents % 100).toString().padStart(2, '0')
}
