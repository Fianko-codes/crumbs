package com.crumbs.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crumbs.payments.Money
import com.crumbs.payments.ShelfRow
import com.crumbs.payments.ShelfSnapshot
import com.crumbs.shelf.Shelf
import com.crumbs.sweep.Format
import com.crumbs.ui.receipt.DashedRule
import com.crumbs.ui.receipt.DoubleRule
import com.crumbs.ui.receipt.GhostKey
import com.crumbs.ui.receipt.InkLink
import com.crumbs.ui.receipt.LeaderRow
import com.crumbs.ui.receipt.PrimaryKey
import com.crumbs.ui.receipt.PrintReveal
import com.crumbs.ui.receipt.ReceiptScaffold
import com.crumbs.ui.receipt.Stamp
import com.crumbs.ui.receipt.highlighter
import com.crumbs.ui.theme.Ink
import com.crumbs.ui.theme.InkFaded
import com.crumbs.ui.theme.ReceiptType
import com.crumbs.ui.theme.StampRed
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** What the shelf is showing. [owner] is null when no wallet is connected. */
data class ShelfUiState(
    val loading: Boolean = true,
    val owner: String? = null,
    /** The shelf as last read. While loading this is the saved copy, if there is one. */
    val snapshot: ShelfSnapshot? = null,
    val error: String? = null,
)

/** The shelf: the fractions of companies the wallet holds, read from devnet and priced today. */
@Composable
fun ShelfScreen(
    state: ShelfUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onOpenLink: (String) -> Unit,
    onPinWidget: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    ReceiptScaffold(
        modifier = modifier,
        keys = {
            if (state.owner != null) {
                PrimaryKey(
                    text = if (state.loading) "Reading the wallet…" else "Read the wallet again",
                    onClick = onRefresh,
                    modifier = Modifier.testTag("shelf_refresh"),
                    enabled = !state.loading,
                )
            }
            GhostKey("Back to the crumbs", onBack, Modifier.testTag("shelf_back"))
        },
    ) {
        Box(Modifier.fillMaxWidth()) {
            Column {
                Text("Shelf", style = ReceiptType.wordmark)
                Text("WHAT YOUR CRUMBS BOUGHT,\nPRICED TODAY", style = ReceiptType.note)
            }
            Stamp(
                lines = listOf("PRACTICE TOKENS", "SOLANA DEVNET"),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp),
            )
        }
        Spacer(Modifier.height(18.dp))

        val snapshot = state.snapshot
        when {
            state.owner == null -> {
                Text("No wallet", style = ReceiptType.crumbFor, modifier = Modifier.testTag("shelf_status"))
                Spacer(Modifier.height(8.dp))
                Text("Sign in with a wallet on the first receipt. The shelf is read from that wallet.", style = ReceiptType.note)
            }
            snapshot == null && state.loading -> {
                Text("Reading the wallet…", style = ReceiptType.lineStrong, modifier = Modifier.testTag("shelf_status"))
                Spacer(Modifier.height(6.dp))
                Text("Its practice tokens come from Solana devnet, and their prices from Coingecko.", style = ReceiptType.note)
            }
            snapshot == null -> {
                Text("Not read", style = ReceiptType.crumbFor, modifier = Modifier.testTag("shelf_status"))
                Spacer(Modifier.height(8.dp))
                Text(state.error ?: "Something went wrong.", style = ReceiptType.note)
            }
            else -> PrintReveal(key = snapshot.atMillis) {
                Column(Modifier.fillMaxWidth()) {
                    state.error?.let {
                        Text(it, style = ReceiptType.note, color = StampRed)
                        Spacer(Modifier.height(8.dp))
                    }
                    Holdings(snapshot, onOpenLink)
                }
            }
        }

        if (onPinWidget != null) {
            DashedRule()
            Text("ON YOUR HOME SCREEN", style = ReceiptType.lineStrong)
            Spacer(Modifier.height(6.dp))
            Text("A small receipt with the crumbs waiting and what the shelf is worth.", style = ReceiptType.note)
            InkLink("Add the Crumbs widget", onPinWidget, Modifier.testTag("shelf_pin_widget"))
        }

        DashedRule()
        Text(
            "DATA BY COINGECKO API",
            style = ReceiptType.note,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun Holdings(shelf: ShelfSnapshot, onOpenLink: (String) -> Unit) {
    LeaderRow("WALLET", "${shelf.owner.take(4)}…${shelf.owner.takeLast(4)}")
    LeaderRow(
        left = "READ FROM DEVNET",
        right = remember(shelf.atMillis) { readAt(shelf.atMillis) },
        rightModifier = Modifier.testTag("shelf_status"),
    )
    DashedRule()

    if (shelf.rows.isEmpty()) {
        Text("Empty", style = ReceiptType.crumbFor, color = InkFaded, modifier = Modifier.testTag("shelf_empty"))
        Spacer(Modifier.height(8.dp))
        Text("This wallet holds no practice tokens yet. Sweep some crumbs and sign, and they land here.", style = ReceiptType.note)
        return
    }

    shelf.rows.forEach { row ->
        Row(Modifier.testTag("shelf_row_${row.company.ticker}"), verticalAlignment = Alignment.Top) {
            Monogram(Shelf.monogram(row.company))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                LeaderRow(
                    left = row.company.name.uppercase(),
                    right = row.valueUsd?.let(::worth) ?: "NO PRICE",
                    style = ReceiptType.lineStrong,
                )
                Text(
                    "${Format.units(row.units)} ${row.company.ticker}" +
                        if (row.paidCents > 0) " · PUT IN ${Money.crumb(row.paidCents)}" else "",
                    style = ReceiptType.note,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
    }

    DoubleRule()
    LeaderRow(
        left = "WORTH TODAY",
        right = worth(shelf.valueUsd),
        style = ReceiptType.total,
        rightModifier = Modifier
            .highlighter(top = 0.16f, bottom = 0.9f, overhang = 2.dp)
            .testTag("shelf_worth"),
        baselineFromBottom = 8.dp,
    )
    if (shelf.paidCents > 0) LeaderRow("CRUMBS PUT IN", Money.dollars(shelf.paidCents.toLong()))
    Spacer(Modifier.height(10.dp))
    Text(
        "Practice tokens stand in for the real tokens and are worth nothing. " +
            "Each is priced at the real token's deepest pool on Solana.",
        style = ReceiptType.note,
    )
    InkLink(
        "See the wallet on Solana Explorer",
        { onOpenLink("https://explorer.solana.com/address/${shelf.owner}/tokens?cluster=devnet") },
    )
}

/** A company's first letter in a box. Crumbs shows no company logos. */
@Composable
private fun Monogram(letter: String) {
    Box(
        modifier = Modifier
            .padding(top = 2.dp)
            .size(38.dp)
            .border(1.5.dp, Ink, RoundedCornerShape(3.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text(letter, style = ReceiptType.crumbFor.copy(fontSize = 21.sp, lineHeight = 24.sp), color = Ink)
    }
}

/** Small holdings need their fractions of a cent: $0.5127, but $12.40. */
private fun worth(usd: Double): String =
    if (usd > 0 && usd < 1) "$" + String.format(Locale.US, "%.4f", usd) else Format.usd(usd)

private val ReadAt: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM  HH:mm", Locale.US)

private fun readAt(millis: Long): String =
    ReadAt.format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())).uppercase(Locale.US)
