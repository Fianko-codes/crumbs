package com.crumbs.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.crumbs.PaymentsUiState
import com.crumbs.WalletUiState
import com.crumbs.payments.Brands
import com.crumbs.payments.CapturePath
import com.crumbs.payments.Company
import com.crumbs.payments.Crumb
import com.crumbs.payments.Destination
import com.crumbs.payments.Money
import com.crumbs.payments.Payment
import com.crumbs.ui.receipt.CounterKey
import com.crumbs.ui.receipt.DashedRule
import com.crumbs.ui.receipt.DoubleRule
import com.crumbs.ui.receipt.InkButton
import com.crumbs.ui.receipt.InkLink
import com.crumbs.ui.receipt.LeaderRow
import com.crumbs.ui.receipt.PrimaryKey
import com.crumbs.ui.receipt.PrintReveal
import com.crumbs.ui.receipt.ReceiptPaper
import com.crumbs.ui.receipt.Stamp
import com.crumbs.ui.receipt.highlighter
import com.crumbs.ui.receipt.trimLine
import com.crumbs.ui.theme.Counter
import com.crumbs.ui.theme.CounterLine
import com.crumbs.ui.theme.CounterSlot
import com.crumbs.ui.theme.CounterTextFaded
import com.crumbs.ui.theme.CrumbsTheme
import com.crumbs.ui.theme.Ink
import com.crumbs.ui.theme.InkFaded
import com.crumbs.ui.theme.PaperRule
import com.crumbs.ui.theme.ReceiptType
import com.solanamobile.seekerconnect.compose.SeekerConnectButton
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class HomeActions(
    val onConnect: () -> Unit = {},
    val onSignMessage: () -> Unit = {},
    val onDisconnect: () -> Unit = {},
    val onSelectSample: (Int) -> Unit = {},
    val onSimulate: () -> Unit = {},
    val onOpenNotificationAccess: () -> Unit = {},
    val onOpenAppInfo: () -> Unit = {},
)

private val SlotHeight = 12.dp

/**
 * The whole app is one till receipt hanging out of a printer, with the keys on the counter below it.
 * A new crumb prints at the top of the paper and the older ones move down.
 */
@Composable
fun HomeScreen(
    wallet: WalletUiState,
    payments: PaymentsUiState,
    actions: HomeActions,
    modifier: Modifier = Modifier,
) {
    val scroll = rememberScrollState()
    val latest = payments.crumbs.firstOrNull()
    LaunchedEffect(latest?.id) { if (latest != null) scroll.animateScrollTo(0) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Counter)
            .semantics { testTagsAsResourceId = true },
    ) {
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(scroll)
                    .padding(horizontal = 14.dp),
            ) {
                Spacer(Modifier.height(SlotHeight - 2.dp))
                ReceiptPaper {
                    Masthead()
                    Spacer(Modifier.height(18.dp))
                    WalletLines(wallet, actions)
                    ListeningLine(payments)
                    DashedRule()
                    PrintReveal(key = latest?.id) {
                        Column(Modifier.fillMaxWidth()) {
                            if (latest == null) NoCrumbs() else LatestCrumb(latest)
                        }
                    }
                    if (payments.crumbs.size > 1) EarlierCrumbs(payments.crumbs.drop(1))
                    if (payments.crumbs.isNotEmpty()) Total(payments.crumbs)
                    DashedRule()
                    HearingRealPayments(payments, actions)
                    DashedRule()
                    SignOff()
                }
                Spacer(Modifier.height(30.dp))
            }
            PrinterSlot(Modifier.align(Alignment.TopCenter))
            // The shadow the key panel throws on the paper that runs down behind it.
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(10.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.3f)))),
            )
        }
        CounterKeys(payments, actions)
    }
}

/** The mouth of the printer. The paper comes out from under it and scrolls back in. */
@Composable
private fun PrinterSlot(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 5.dp)
                .height(SlotHeight)
                .clip(RoundedCornerShape(bottomStart = 5.dp, bottomEnd = 5.dp))
                .background(CounterSlot)
                .drawBehind {
                    val lip = 1.dp.toPx()
                    drawLine(CounterLine, Offset(0f, size.height - lip / 2), Offset(size.width, size.height - lip / 2), lip)
                },
        )
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .height(12.dp)
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.26f), Color.Transparent))),
        )
    }
}

@Composable
private fun Masthead() {
    Box(Modifier.fillMaxWidth()) {
        Column {
            Text("Crumbs", style = ReceiptType.wordmark)
            Text("ROUND-UPS IN THE COMPANY\nYOU JUST PAID", style = ReceiptType.note)
        }
        Stamp(
            lines = listOf("PRACTICE TOKENS", "SOLANA DEVNET"),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 6.dp),
        )
    }
}

@Composable
private fun WalletLines(wallet: WalletUiState, actions: HomeActions) {
    val address = wallet.address
    if (address == null) {
        Text("Sign in with a Solana wallet. Devnet only, so nothing is spent.", style = ReceiptType.note)
        Spacer(Modifier.height(10.dp))
        SeekerConnectButton(onClick = actions.onConnect, enabled = !wallet.isLoading, darkTheme = false)
        Spacer(Modifier.height(16.dp))
    } else {
        LeaderRow(
            left = "WALLET",
            right = "${address.take(4)}…${address.takeLast(4)}",
            rightModifier = Modifier.testTag("wallet_address"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
            InkLink("Sign a test message", actions.onSignMessage, enabled = !wallet.isLoading)
            InkLink("Disconnect", actions.onDisconnect, enabled = !wallet.isLoading)
        }
    }
    wallet.message?.let {
        Text(
            it,
            style = ReceiptType.note,
            modifier = Modifier
                .testTag("wallet_message")
                .padding(bottom = 10.dp),
        )
    }
}

@Composable
private fun ListeningLine(payments: PaymentsUiState) {
    LeaderRow(
        left = "LISTENING FOR PAYMENTS",
        right = when {
            !payments.notificationAccess -> "OFF"
            payments.listenerConnected -> "ON"
            else -> "STARTING"
        },
        style = ReceiptType.lineStrong,
        rightModifier = Modifier.testTag("access_status"),
    )
}

@Composable
private fun NoCrumbs() {
    Text(
        text = "0¢",
        style = ReceiptType.crumb,
        color = PaperRule,
        modifier = Modifier.trimLine(ReceiptType.crumbTrimTop, ReceiptType.crumbTrimBottom),
    )
    Text("No crumbs yet", style = ReceiptType.crumbFor, color = InkFaded)
    Spacer(Modifier.height(10.dp))
    Text(
        "Press Simulate a payment. It posts a real notification on this phone, the way a bank or wallet app would.",
        style = ReceiptType.note,
    )
}

@Composable
private fun LatestCrumb(crumb: Crumb) {
    Column(
        Modifier.clearAndSetSemantics {
            contentDescription = crumb.headline
            testTag = "crumb_headline"
        },
    ) {
        Text(
            text = Money.crumb(crumb.cents),
            style = ReceiptType.crumb,
            modifier = Modifier
                .highlighter(top = 0.14f, bottom = 0.9f)
                .trimLine(ReceiptType.crumbTrimTop, ReceiptType.crumbTrimBottom),
        )
        Text("for ${crumb.destination.label}", style = ReceiptType.crumbFor)
    }
    Spacer(Modifier.height(16.dp))
    LeaderRow(crumb.payment.merchant.uppercase(), Money.dollars(crumb.payment.amountCents))
    LeaderRow("ROUNDED UP TO", Money.dollars(crumb.payment.amountCents + crumb.cents))
    val path = pathName(crumb.path)
    LeaderRow(
        left = "PATH",
        right = path.uppercase(),
        style = ReceiptType.lineStrong,
        modifier = Modifier.clearAndSetSemantics {
            contentDescription = "Path: $path"
            testTag = "crumb_path"
        },
    )
    Spacer(Modifier.height(8.dp))
    Text(crumb.pathNote, style = ReceiptType.note)
    Spacer(Modifier.height(4.dp))
    Text(remember(crumb.atMillis) { printedAt(crumb.atMillis) }, style = ReceiptType.note)
}

@Composable
private fun EarlierCrumbs(crumbs: List<Crumb>) {
    DashedRule()
    Text("EARLIER", style = ReceiptType.note)
    Spacer(Modifier.height(8.dp))
    crumbs.take(8).forEach { crumb ->
        LeaderRow(crumb.destination.label.uppercase(), Money.crumb(crumb.cents), style = ReceiptType.lineStrong)
        Text(
            "${Money.dollars(crumb.payment.amountCents)} at ${crumb.payment.merchant} · " + when (crumb.path) {
                CapturePath.LISTENER -> "listener"
                CapturePath.DIRECT -> "parser"
            },
            style = ReceiptType.note,
        )
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun Total(crumbs: List<Crumb>) {
    DoubleRule()
    LeaderRow(
        left = "CRUMBS SO FAR",
        right = Money.dollars(crumbs.sumOf { it.cents.toLong() }),
        style = ReceiptType.total,
        rightModifier = Modifier.highlighter(top = 0.16f, bottom = 0.9f, overhang = 2.dp),
        baselineFromBottom = 8.dp,
    )
    Text(
        if (crumbs.size == 1) "1 PAYMENT ROUNDED UP" else "${crumbs.size} PAYMENTS ROUNDED UP",
        style = ReceiptType.note,
    )
}

/** How to let Crumbs hear payments it did not post itself, including the detour Android adds for file installs. */
@Composable
private fun HearingRealPayments(payments: PaymentsUiState, actions: HomeActions) {
    Text("HEARING REAL PAYMENTS", style = ReceiptType.lineStrong)
    Spacer(Modifier.height(6.dp))
    if (payments.notificationAccess) {
        Text(
            "On. Crumbs reads payment notifications as they arrive and matches them on this phone.",
            style = ReceiptType.note,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
            InkLink("Notification access", actions.onOpenNotificationAccess)
            InkLink("App info", actions.onOpenAppInfo)
        }
    } else {
        Text("Optional. Simulate works either way.", style = ReceiptType.note)
        Spacer(Modifier.height(10.dp))
        Step("1", "Open notification access and turn on Crumbs.")
        Spacer(Modifier.height(10.dp))
        Text("IF THE SWITCH IS GREY", style = ReceiptType.note)
        Spacer(Modifier.height(6.dp))
        Step("2", "Tap it anyway. Android says \"App was denied access\". Tap OK and come back.")
        Step("3", "Open App info, tap the three dots, then \"Allow restricted settings\".")
        Step("4", "Open notification access again and turn the switch on.")
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            InkButton("Notification access", actions.onOpenNotificationAccess, Modifier.weight(1.5f))
            InkButton("App info", actions.onOpenAppInfo, Modifier.weight(1f))
        }
    }
}

@Composable
private fun Step(number: String, text: String) {
    Row(Modifier.padding(bottom = 6.dp)) {
        Text(number, style = ReceiptType.lineStrong, modifier = Modifier.width(22.dp))
        Text(text, style = ReceiptType.note, color = Ink, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun SignOff() {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("* * *  KEEP THE CHANGE  * * *", style = ReceiptType.lineStrong)
        Spacer(Modifier.height(8.dp))
        Text(
            "YOUR NOTIFICATIONS ARE READ ON THIS PHONE\nAND NEVER LEAVE IT",
            style = ReceiptType.note,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "${Brands.size} COMPANIES WITH A TOKEN ON SOLANA\nCHECKED ${Brands.checkedOn} · DATA BY COINGECKO API",
            style = ReceiptType.note,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag("attribution"),
        )
    }
}

/** The keys on the counter: pick a practice payment, then ring it up. */
@Composable
private fun CounterKeys(payments: PaymentsUiState, actions: HomeActions) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Counter)
            .drawBehind {
                val lip = 1.dp.toPx()
                drawLine(CounterLine, Offset(0f, lip / 2), Offset(size.width, lip / 2), lip)
            }
            .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("PRACTICE PAYMENT", style = ReceiptType.key, color = CounterTextFaded)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            payments.samples.forEachIndexed { index, sample ->
                CounterKey(
                    top = sample.name,
                    bottom = sample.amount,
                    selected = index == payments.selectedSample,
                    onClick = { actions.onSelectSample(index) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sample_$index"),
                )
            }
        }
        PrimaryKey(
            text = if (payments.simulating) "Listening…" else "Simulate a payment",
            onClick = actions.onSimulate,
            modifier = Modifier.testTag("simulate"),
            enabled = !payments.simulating,
        )
    }
}

private fun pathName(path: CapturePath): String = when (path) {
    CapturePath.LISTENER -> "notification listener"
    CapturePath.DIRECT -> "straight to the parser"
}

private val PrintedAt: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy  HH:mm", Locale.US)

/** 1765202400000 -> "08 DEC 2026  14:00" in the phone's own time zone. */
private fun printedAt(millis: Long): String =
    PrintedAt.format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())).uppercase(Locale.US)

@Preview(widthDp = 411, heightDp = 914)
@Composable
private fun HomeScreenPreview() {
    CrumbsTheme {
        HomeScreen(
            wallet = WalletUiState(address = "Ho5vmods3ZvjAegHJ8mZTnDa1zbp2Rw4HDNy8Ni2bjfU"),
            payments = PaymentsUiState(
                notificationAccess = true,
                listenerConnected = true,
                crumbs = listOf(
                    Crumb(
                        id = "2",
                        payment = Payment("Google Play", 749),
                        cents = 51,
                        destination = Destination.Listed(Company("Alphabet", "GOOGL", "alphabet-class-a")),
                        path = CapturePath.LISTENER,
                        pathNote = "The notification listener caught the notification Android posted.",
                        atMillis = 0,
                    ),
                    Crumb(
                        id = "1",
                        payment = Payment("Sunrise Corner Shop", 425),
                        cents = 75,
                        destination = Destination.DefaultJar,
                        path = CapturePath.DIRECT,
                        pathNote = "Notification access is off.",
                        atMillis = 0,
                    ),
                ),
            ),
            actions = HomeActions(),
        )
    }
}
