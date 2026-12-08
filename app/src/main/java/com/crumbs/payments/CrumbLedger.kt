package com.crumbs.payments

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

/**
 * Every crumb made in this process, newest first.
 *
 * The notification listener and the screen both write here, so both paths end in the same place.
 * Held in memory for now. It moves to a database when the shelf is built.
 */
object CrumbLedger {
    private val _crumbs = MutableStateFlow<List<Crumb>>(emptyList())
    val crumbs: StateFlow<List<Crumb>> = _crumbs.asStateFlow()

    private val seen = HashSet<String>()

    /**
     * Parse [notice] and record its crumb.
     *
     * [key] identifies one payment across both paths, so a simulated payment that falls back to the
     * parser and is then caught late by the listener is counted once. Returns null when the notice
     * is not a payment, has nothing to round up, or was already recorded.
     */
    @Synchronized
    fun offer(notice: Notice, path: CapturePath, pathNote: String, key: String? = null): Crumb? {
        val parsed = PaymentParser.parse(notice) ?: return null
        val cents = Money.roundUpCents(parsed.payment.amountCents)
        if (cents == 0) return null
        val id = key ?: UUID.randomUUID().toString()
        if (!seen.add(id)) return null
        val crumb = Crumb(
            id = id,
            payment = parsed.payment,
            cents = cents,
            destination = parsed.destination,
            path = path,
            pathNote = pathNote,
            atMillis = System.currentTimeMillis(),
        )
        _crumbs.update { listOf(crumb) + it }
        return crumb
    }
}
