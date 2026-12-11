package com.crumbs.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.crumbs.payments.Money
import com.crumbs.payments.SweepRecord
import com.crumbs.sweep.Check
import com.crumbs.sweep.Format
import com.crumbs.sweep.SweepLine
import com.crumbs.sweep.SweepPlan
import com.crumbs.sweep.Verdict
import com.crumbs.ui.receipt.DashedRule
import com.crumbs.ui.receipt.DoubleRule
import com.crumbs.ui.receipt.GhostKey
import com.crumbs.ui.receipt.InkButton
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

/** What the sweep screen is showing: prices on their way, a plan, or why there is none. */
data class SweepUiState(
    val loading: Boolean = true,
    val plan: SweepPlan? = null,
    val error: String? = null,
    val checkedAtMillis: Long = 0,
    /** The wallet has the sweep, or devnet is confirming it. */
    val signing: Boolean = false,
    val signError: String? = null,
    /** Set once devnet has confirmed the sweep. */
    val done: SweepRecord? = null,
)

/**
 * The sweep receipt. For each company it prints the token chosen and the rules it was held to,
 * so every crumb that is bought, held back or moved to the jar comes with its reason.
 */
@Composable
fun SweepScreen(
    state: SweepUiState,
    walletConnected: Boolean,
    onBack: () -> Unit,
    onCheckAgain: () -> Unit,
    onSign: () -> Unit,
    onOpenShelf: () -> Unit,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scroll = rememberScrollState()
    LaunchedEffect(state.done, state.signError) { if (state.done != null || state.signError != null) scroll.animateScrollTo(0) }
    val canBuy = state.plan?.buying?.isNotEmpty() == true

    ReceiptScaffold(
        modifier = modifier,
        scroll = scroll,
        keys = {
            when {
                state.done != null -> {
                    PrimaryKey("See the shelf", onOpenShelf, Modifier.testTag("sweep_see_shelf"))
                    GhostKey("Back to the crumbs", onBack, Modifier.testTag("sweep_back"))
                }
                canBuy -> {
                    PrimaryKey(
                        text = when {
                            state.signing -> "Waiting for the wallet…"
                            walletConnected -> "Sign in wallet"
                            else -> "Connect a wallet and sign"
                        },
                        onClick = onSign,
                        modifier = Modifier.testTag("sweep_sign"),
                        enabled = !state.signing,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GhostKey("Check again", onCheckAgain, Modifier.weight(1f).testTag("sweep_check_again"))
                        GhostKey("Back", onBack, Modifier.weight(1f).testTag("sweep_back"))
                    }
                }
                else -> {
                    PrimaryKey(
                        text = if (state.loading) "Checking prices…" else "Check prices again",
                        onClick = onCheckAgain,
                        modifier = Modifier.testTag("sweep_check_again"),
                        enabled = !state.loading,
                    )
                    GhostKey("Back to the crumbs", onBack, Modifier.testTag("sweep_back"))
                }
            }
        },
    ) {
        Box(Modifier.fillMaxWidth()) {
            Column {
                Text("Sweep", style = ReceiptType.wordmark)
                Text("WHAT EACH CRUMB BUYS TODAY,\nAND WHY", style = ReceiptType.note)
            }
            Stamp(
                lines = listOf("PRACTICE TOKENS", "SOLANA DEVNET"),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp),
            )
        }
        Spacer(Modifier.height(18.dp))

        state.done?.let { Signed(it, onOpenLink) }
        state.signError?.let {
            Text("NOT SWEPT", style = ReceiptType.lineStrong, color = StampRed)
            Spacer(Modifier.height(4.dp))
            Text(it, style = ReceiptType.note, color = Ink, modifier = Modifier.testTag("sweep_sign_error"))
            DashedRule()
        }

        val plan = state.plan
        when {
            state.loading -> {
                Text("Checking today's prices…", style = ReceiptType.lineStrong, modifier = Modifier.testTag("sweep_status"))
                Spacer(Modifier.height(6.dp))
                Text(
                    "For each company: every issuer's token on Solana, its deepest pool, and the price of the share itself.",
                    style = ReceiptType.note,
                )
            }
            plan == null -> {
                Text("No prices", style = ReceiptType.crumbFor, modifier = Modifier.testTag("sweep_status"))
                Spacer(Modifier.height(8.dp))
                Text(state.error ?: "Something went wrong.", style = ReceiptType.note)
                Spacer(Modifier.height(12.dp))
                InkButton("Try again", onCheckAgain, Modifier.fillMaxWidth())
            }
            else -> PrintReveal(key = state.checkedAtMillis) {
                Column(Modifier.fillMaxWidth()) { Plan(plan, state.checkedAtMillis) }
            }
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

/** What prints once devnet has confirmed the sweep. */
@Composable
private fun Signed(record: SweepRecord, onOpenLink: (String) -> Unit) {
    Text(
        "SWEPT",
        style = ReceiptType.total,
        modifier = Modifier
            .highlighter(top = 0.16f, bottom = 0.9f, overhang = 3.dp)
            .testTag("sweep_done"),
    )
    Spacer(Modifier.height(8.dp))
    LeaderRow("SIGNED BY", "${record.owner.take(4)}…${record.owner.takeLast(4)}")
    LeaderRow("TRANSACTION", "${record.signature.take(6)}…${record.signature.takeLast(4)}", rightModifier = Modifier.testTag("sweep_signature"))
    LeaderRow("YOUR WALLET PAID", "NOTHING")
    Spacer(Modifier.height(4.dp))
    Text(
        "Crumbs' own devnet key paid the fee and opened the token accounts. " +
            "The tokens are practice tokens: they stand in for the real ones and are worth nothing.",
        style = ReceiptType.note,
    )
    InkLink(
        "See it on Solana Explorer",
        { onOpenLink("https://explorer.solana.com/tx/${record.signature}?cluster=devnet") },
    )
    DashedRule()
}

@Composable
private fun Plan(plan: SweepPlan, checkedAtMillis: Long) {
    LeaderRow(
        left = "PRICES CHECKED",
        right = remember(checkedAtMillis) { checkedAt(checkedAtMillis) },
        rightModifier = Modifier.testTag("sweep_status"),
    )
    LeaderRow("US MARKET", if (plan.marketOpen) "OPEN" else "SHUT")
    plan.solUsd?.let { LeaderRow("SOL", Format.usd(it)) }

    plan.lines.forEach { line ->
        DashedRule()
        Line(line)
    }

    DoubleRule()
    LeaderRow(
        left = "BUYING NOW",
        right = Money.dollars(plan.buyCents.toLong()),
        style = ReceiptType.total,
        rightModifier = Modifier
            .highlighter(top = 0.16f, bottom = 0.9f, overhang = 2.dp)
            .testTag("sweep_buying"),
        baselineFromBottom = 8.dp,
    )
    if (plan.waitCents > 0) LeaderRow("WAITING", Money.dollars(plan.waitCents.toLong()), rightModifier = Modifier.testTag("sweep_waiting"))

    Spacer(Modifier.height(12.dp))
    val rules = plan.rules
    Text(
        "THE RULES  A pool must hold ${Format.usdShort(rules.minPoolUsd)} and have traded today. " +
            "The token must be within ${Format.plain(rules.maxGapPercent).trimEnd('0').trimEnd('.')}% of the share price. " +
            "Crumbs must be worth ${rules.rentMultiple.toInt()} times the " +
            "${Format.plain(rules.accountRentSol * 1000).trimEnd('0').trimEnd('.')} thousandths of a SOL that a new token account costs" +
            (plan.minimumCents?.let { ", which is ${Money.crumb(it)} today." } ?: "."),
        style = ReceiptType.note,
    )
}

@Composable
private fun Line(line: SweepLine) {
    Column(Modifier.testTag("sweep_line_${line.company.ticker}")) {
        LeaderRow(line.company.name.uppercase(), Money.crumb(line.cents), style = ReceiptType.lineStrong)
        Text(
            buildString {
                append(if (line.payments == 1) "1 PAYMENT" else "${line.payments} PAYMENTS")
                if (line.redirectedCents > 0) append(" · ${Money.crumb(line.redirectedCents)} FROM THIN POOLS")
            },
            style = ReceiptType.note,
        )
        Spacer(Modifier.height(8.dp))
        line.checks.forEach { CheckRow(it) }
        Spacer(Modifier.height(8.dp))
        when (line.verdict) {
            Verdict.BUY -> Text(
                "BUY ${Format.units(line.units ?: 0.0)} ${line.token?.symbol.orEmpty()}",
                style = ReceiptType.lineStrong,
                modifier = Modifier.highlighter(top = 0.1f, bottom = 0.92f, overhang = 3.dp),
            )
            Verdict.WAIT -> Text("HELD BACK", style = ReceiptType.lineStrong, color = StampRed)
            Verdict.JAR -> Text("MOVED TO THE JAR", style = ReceiptType.lineStrong)
        }
        Spacer(Modifier.height(4.dp))
        Text(line.reason, style = ReceiptType.note)
    }
}

/** One rule on one line: its name, what it found, and OK or NO at the right edge. */
@Composable
private fun CheckRow(check: Check) {
    Row(Modifier.fillMaxWidth()) {
        Text(check.name, style = ReceiptType.note, modifier = Modifier.width(50.dp))
        Text(check.value, style = ReceiptType.note, color = Ink, modifier = Modifier.weight(1f))
        Text(
            text = if (check.passed) "OK" else "NO",
            style = ReceiptType.note.copy(fontWeight = FontWeight.SemiBold),
            color = if (check.passed) InkFaded else StampRed,
        )
    }
}

private val CheckedAt: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM  HH:mm", Locale.US)

private fun checkedAt(millis: Long): String =
    CheckedAt.format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())).uppercase(Locale.US)
