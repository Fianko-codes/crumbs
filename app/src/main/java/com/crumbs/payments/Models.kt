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
    /** The signature of the sweep that spent this crumb, once one has. */
    val sweptIn: String? = null,
) {
    /** "51¢ for Alphabet" */
    val headline: String get() = "${Money.crumb(cents)} for ${destination.label}"
}

/** One company's part of a sweep. */
data class SweptLine(
    val company: Company,
    /** The token the practice token stands for, such as GOOGLx. */
    val symbol: String,
    val cents: Int,
    val units: Double,
    /** What one token cost when the sweep was signed. */
    val priceUsd: Double,
)

/** A sweep the wallet signed and devnet confirmed. */
data class SweepRecord(
    val signature: String,
    val owner: String,
    val atMillis: Long,
    val lines: List<SweptLine>,
)

/** One company on the shelf: what the wallet holds and what it is worth. */
data class ShelfRow(
    val company: Company,
    val units: Double,
    /** Today's price of one token, when Coingecko gave one. */
    val priceUsd: Double?,
    /** The crumbs that went into it, when this phone made the sweeps. */
    val paidCents: Int,
) {
    val valueUsd: Double? get() = priceUsd?.let { it * units }
}

/** The shelf as it was last read from the wallet. Kept so the widget has something to show. */
data class ShelfSnapshot(
    val owner: String,
    val atMillis: Long,
    val rows: List<ShelfRow>,
) {
    val valueUsd: Double get() = rows.sumOf { it.valueUsd ?: 0.0 }
    val paidCents: Int get() = rows.sumOf { it.paidCents }
}

object Money {
    /** Round a payment up to the next whole dollar and return the difference in cents. */
    fun roundUpCents(amountCents: Long): Int = ((100 - amountCents % 100) % 100).toInt()

    /** 51 -> "51¢", 120 -> "$1.20" */
    fun crumb(cents: Int): String = if (cents < 100) "$cents¢" else dollars(cents.toLong())

    /** 749 -> "$7.49" */
    fun dollars(cents: Long): String = "$" + cents / 100 + "." + (cents % 100).toString().padStart(2, '0')
}
