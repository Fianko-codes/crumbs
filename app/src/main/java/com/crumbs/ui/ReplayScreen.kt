package com.crumbs.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.crumbs.payments.Money
import com.crumbs.replay.ReplayDay
import com.crumbs.replay.ReplayLine
import com.crumbs.replay.ReplayResult
import com.crumbs.sweep.Format
import com.crumbs.ui.receipt.DashedRule
import com.crumbs.ui.receipt.DoubleRule
import com.crumbs.ui.receipt.GhostKey
import com.crumbs.ui.receipt.LeaderRow
import com.crumbs.ui.receipt.PrimaryKey
import com.crumbs.ui.receipt.PrintReveal
import com.crumbs.ui.receipt.ReceiptScaffold
import com.crumbs.ui.receipt.Stamp
import com.crumbs.ui.receipt.highlighter
import com.crumbs.ui.theme.Highlighter
import com.crumbs.ui.theme.Ink
import com.crumbs.ui.theme.InkFaded
import com.crumbs.ui.theme.PaperRule
import com.crumbs.ui.theme.ReceiptType

data class ReplayUiState(
    val loading: Boolean = true,
    val result: ReplayResult? = null,
    val error: String? = null,
)

/** The replay: the crumbs on this phone, bought again every week for 90 days, and what they came to. */
@Composable
fun ReplayScreen(
    state: ReplayUiState,
    onBack: () -> Unit,
    onAgain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ReceiptScaffold(
        modifier = modifier,
        keys = {
            if (state.result == null) {
                PrimaryKey(
                    text = if (state.loading) "Getting 90 days of prices…" else "Try again",
                    onClick = onAgain,
                    modifier = Modifier.testTag("replay_again"),
                    enabled = !state.loading,
                )
            }
            GhostKey("Back to the crumbs", onBack, Modifier.testTag("replay_back"))
        },
    ) {
        Box(Modifier.fillMaxWidth()) {
            Column {
                Text("Replay", style = ReceiptType.wordmark)
                Text("THESE CRUMBS, EVERY WEEK,\nFOR THE LAST 90 DAYS", style = ReceiptType.note)
            }
            Stamp(
                lines = listOf("A LOOK BACK", "NOT A FORECAST"),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp),
            )
        }
        Spacer(Modifier.height(18.dp))

        val result = state.result
        when {
            state.loading -> {
                Text("Getting 90 days of prices…", style = ReceiptType.lineStrong, modifier = Modifier.testTag("replay_status"))
                Spacer(Modifier.height(6.dp))
                Text("One price history for each company your crumbs went to.", style = ReceiptType.note)
            }
            result == null -> {
                Text("No history", style = ReceiptType.crumbFor, modifier = Modifier.testTag("replay_status"))
                Spacer(Modifier.height(8.dp))
                Text(state.error ?: "Something went wrong.", style = ReceiptType.note)
            }
            else -> PrintReveal(key = result) {
                Column(Modifier.fillMaxWidth()) { Result(result) }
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

@Composable
private fun Result(result: ReplayResult) {
    val paid = result.paidCents / 100.0
    Text(
        text = Format.usd(result.worthUsd),
        style = ReceiptType.crumb.copy(fontSize = ReceiptType.crumb.fontSize * 0.62f),
        modifier = Modifier
            .highlighter(top = 0.2f, bottom = 0.86f)
            .testTag("replay_worth"),
    )
    Text("from ${Format.usd(paid)} of crumbs", style = ReceiptType.crumbFor)
    Spacer(Modifier.height(16.dp))

    Chart(result.series)
    Row(Modifier.fillMaxWidth()) {
        Text("${result.days} DAYS AGO", style = ReceiptType.note, modifier = Modifier.weight(1f))
        Text("TODAY", style = ReceiptType.note)
    }
    Spacer(Modifier.height(4.dp))
    Text("SOLID LINE  WORTH   DASHED LINE  PUT IN", style = ReceiptType.note)

    result.lines.forEach { line ->
        DashedRule()
        Line(line)
    }

    DoubleRule()
    LeaderRow("CRUMBS PUT IN", Format.usd(paid))
    LeaderRow(
        left = "WORTH TODAY",
        right = Format.usd(result.worthUsd),
        style = ReceiptType.total,
        rightModifier = Modifier.highlighter(top = 0.16f, bottom = 0.9f, overhang = 2.dp),
        baselineFromBottom = 8.dp,
    )
    result.changePercent?.let { LeaderRow("CHANGE", Format.signed(it) + "%", rightModifier = Modifier.testTag("replay_change")) }
    Spacer(Modifier.height(12.dp))
    Text(
        "HOW THIS IS WORKED OUT  The crumbs on this phone count as one week. The same crumbs are bought " +
            "every ${result.everyDays} days going back ${result.days} days, each time at Coingecko's price for that company's " +
            "tokens on the day, and the lot is priced again today. No fees are counted. It says what happened, not what will.",
        style = ReceiptType.note,
    )
}

@Composable
private fun Line(line: ReplayLine) {
    Column(Modifier.testTag("replay_line_${line.company.ticker}")) {
        LeaderRow(line.company.name.uppercase(), Format.usd(line.worthUsd), style = ReceiptType.lineStrong)
        Text(
            "${line.times} WEEKS × ${Money.crumb(line.centsEachTime)} = ${Money.dollars(line.paidCents.toLong())} PUT IN",
            style = ReceiptType.note,
        )
    }
}

/** Worth as a solid line over what went in as dashed steps, drawn in ink like the rest of the receipt. */
@Composable
private fun Chart(series: List<ReplayDay>) {
    val top = series.maxOf { maxOf(it.worthUsd, it.paidUsd) }.coerceAtLeast(0.01)
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(110.dp)
            .semantics { contentDescription = "Chart of what the crumbs were worth against what went in" },
    ) {
        val inset = 3.dp.toPx()
        // The last point carries a dot, so the lines stop short of the edge to leave it room.
        val width = size.width - 8.dp.toPx()
        val height = size.height - inset * 2
        fun x(i: Int) = width * i / (series.size - 1).coerceAtLeast(1)
        fun y(usd: Double) = inset + height * (1 - usd / top).toFloat()

        drawLine(PaperRule, Offset(0f, size.height - 0.5f), Offset(size.width, size.height - 0.5f), 1.dp.toPx())

        val paid = Path().apply {
            series.forEachIndexed { i, day ->
                if (i == 0) moveTo(x(0), y(day.paidUsd)) else {
                    lineTo(x(i), y(series[i - 1].paidUsd))
                    lineTo(x(i), y(day.paidUsd))
                }
            }
        }
        drawPath(
            paid,
            InkFaded,
            style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))),
        )

        val worth = Path().apply {
            series.forEachIndexed { i, day -> if (i == 0) moveTo(x(0), y(day.worthUsd)) else lineTo(x(i), y(day.worthUsd)) }
        }
        drawPath(worth, Ink, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(Highlighter, 7.dp.toPx(), Offset(x(series.lastIndex), y(series.last().worthUsd)))
        drawCircle(Ink, 3.5.dp.toPx(), Offset(x(series.lastIndex), y(series.last().worthUsd)))
    }
}
