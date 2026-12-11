package com.crumbs.payments

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LedgerFileTest {
    private val alphabet = Company("Alphabet", "GOOGL", "alphabet-class-a")

    @Test
    fun `a ledger comes back from its file as it went in`() {
        val ledger = Ledger(
            crumbs = listOf(
                Crumb("a", Payment("Google Play", 749), 51, Destination.Listed(alphabet), CapturePath.LISTENER, "Heard it.", 1_000, sweptIn = "sig1"),
                Crumb("b", Payment("Corner Shop", 425), 75, Destination.DefaultJar, CapturePath.DIRECT, "Parsed it.", 2_000),
            ),
            sweeps = listOf(SweepRecord("sig1", "owner1", 3_000, listOf(SweptLine(alphabet, "GOOGLx", 51, 0.001909, 267.19)))),
            shelf = ShelfSnapshot("owner1", 4_000, listOf(ShelfRow(alphabet, 0.001909, 267.19, 51), ShelfRow(alphabet, 1.0, null, 0))),
        )

        assertEquals(ledger, LedgerFile.decode(LedgerFile.encode(ledger)))
    }

    @Test
    fun `an empty ledger has no shelf`() {
        val back = LedgerFile.decode(LedgerFile.encode(Ledger()))

        assertEquals(Ledger(), back)
        assertNull(back.shelf)
    }
}
