package com.crumbs.payments

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File
import java.util.UUID

/** Everything Crumbs remembers: the crumbs, the sweeps that spent them and the last look at the shelf. */
data class Ledger(
    val crumbs: List<Crumb> = emptyList(),
    val sweeps: List<SweepRecord> = emptyList(),
    val shelf: ShelfSnapshot? = null,
)

/**
 * Every crumb, newest first, and what became of it.
 *
 * The notification listener and the screen both write here, so both paths end in the same place.
 * It is kept in one small file in the app's private storage, and never leaves the phone.
 */
object CrumbLedger {
    private val _ledger = MutableStateFlow(Ledger())
    val ledger: StateFlow<Ledger> = _ledger.asStateFlow()

    private val _crumbs = MutableStateFlow<List<Crumb>>(emptyList())

    /** Every crumb, swept or not. */
    val crumbs: StateFlow<List<Crumb>> = _crumbs.asStateFlow()

    private val seen = HashSet<String>()
    private var file: File? = null

    /** Called after every change, so the home-screen widget can redraw. */
    @Volatile
    var onChange: (() -> Unit)? = null

    /** Reads the saved ledger. Called once when the process starts, before anything is offered. */
    @Synchronized
    fun attach(file: File) {
        if (this.file != null) return
        this.file = file
        val saved = runCatching { LedgerFile.decode(file.readText()) }.getOrNull() ?: return
        seen += saved.crumbs.map { it.id }
        _ledger.value = saved
        _crumbs.value = saved.crumbs
    }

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
        change { it.copy(crumbs = listOf(crumb) + it.crumbs) }
        return crumb
    }

    /** Records a confirmed sweep and marks the crumbs it spent. */
    @Synchronized
    fun recordSweep(record: SweepRecord, crumbIds: Collection<String>) {
        val spent = crumbIds.toSet()
        change { ledger ->
            ledger.copy(
                crumbs = ledger.crumbs.map { if (it.id in spent) it.copy(sweptIn = record.signature) else it },
                sweeps = listOf(record) + ledger.sweeps,
            )
        }
    }

    @Synchronized
    fun rememberShelf(shelf: ShelfSnapshot) = change { it.copy(shelf = shelf) }

    private fun change(transform: (Ledger) -> Ledger) {
        _ledger.update(transform)
        _crumbs.value = _ledger.value.crumbs
        val target = file ?: return
        runCatching {
            val draft = File(target.parentFile, target.name + ".new")
            draft.writeText(LedgerFile.encode(_ledger.value))
            if (!draft.renameTo(target)) target.writeText(draft.readText())
        }
        onChange?.invoke()
    }
}
