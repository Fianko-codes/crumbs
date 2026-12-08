package com.crumbs.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crumbs.PaymentsUiState
import com.crumbs.WalletUiState
import com.crumbs.payments.CapturePath
import com.crumbs.payments.Company
import com.crumbs.payments.Crumb
import com.crumbs.payments.Destination
import com.crumbs.payments.Money
import com.crumbs.payments.Payment
import com.crumbs.ui.theme.CrumbsTheme
import com.solanamobile.seekerconnect.compose.SeekerConnectButton

data class HomeActions(
    val onConnect: () -> Unit = {},
    val onSignMessage: () -> Unit = {},
    val onDisconnect: () -> Unit = {},
    val onSelectSample: (Int) -> Unit = {},
    val onSimulate: () -> Unit = {},
    val onOpenNotificationAccess: () -> Unit = {},
    val onOpenAppInfo: () -> Unit = {},
)

@Composable
fun HomeScreen(
    wallet: WalletUiState,
    payments: PaymentsUiState,
    actions: HomeActions,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .semantics { testTagsAsResourceId = true }
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Header()
        WalletCard(wallet, actions)
        AccessCard(payments, actions)
        SimulateCard(payments, actions)
        payments.crumbs.firstOrNull()?.let { LatestCrumb(it) }
        if (payments.crumbs.size > 1) EarlierCrumbs(payments.crumbs.drop(1))
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun Header() {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text("Crumbs", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(
            "Every payment rounds up into a crumb of the company you paid.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Card(modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.surfaceVariant, content: @Composable () -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(color)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) { content() }
}

@Composable
private fun Label(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        letterSpacing = 1.2.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun WalletCard(wallet: WalletUiState, actions: HomeActions) {
    Card {
        Label("Wallet · devnet, practice tokens")
        if (wallet.address == null) {
            Text("Sign in with a Solana wallet. Nothing is spent on devnet.", style = MaterialTheme.typography.bodyMedium)
            SeekerConnectButton(onClick = actions.onConnect, enabled = !wallet.isLoading)
        } else {
            Text(
                "Connected: ${wallet.address.take(4)}…${wallet.address.takeLast(4)}",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.testTag("wallet_address"),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = actions.onSignMessage, enabled = !wallet.isLoading) { Text("Sign a test message") }
                TextButton(onClick = actions.onDisconnect, enabled = !wallet.isLoading) { Text("Disconnect") }
            }
        }
        wallet.message?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("wallet_message"))
        }
    }
}

@Composable
private fun AccessCard(payments: PaymentsUiState, actions: HomeActions) {
    Card {
        Label("Notification access")
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(if (payments.notificationAccess) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline),
            )
            Text(
                when {
                    !payments.notificationAccess -> "Off"
                    payments.listenerConnected -> "On, listening for payments"
                    else -> "On, listener starting"
                },
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.testTag("access_status"),
            )
        }
        Text(
            if (payments.notificationAccess) {
                "Crumbs reads payment notifications on this phone. Nothing about a purchase leaves it."
            } else {
                "Crumbs works without it: Simulate hands the text straight to the parser. Turn it on to hear real payments. " +
                    "Matching happens on this phone and nothing about a purchase leaves it."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = actions.onOpenNotificationAccess) { Text("Notification access") }
            TextButton(onClick = actions.onOpenAppInfo) { Text("App info") }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SimulateCard(payments: PaymentsUiState, actions: HomeActions) {
    Card {
        Label("Practice payment")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            payments.samples.forEachIndexed { index, sample ->
                FilterChip(
                    selected = index == payments.selectedSample,
                    onClick = { actions.onSelectSample(index) },
                    label = { Text(sample.label) },
                )
            }
        }
        Button(
            onClick = actions.onSimulate,
            enabled = !payments.simulating,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("simulate"),
        ) {
            Text(if (payments.simulating) "Waiting for the listener…" else "Simulate a payment")
        }
        Text(
            "Posts a real notification on this phone, exactly as a bank or wallet app would.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LatestCrumb(crumb: Crumb) {
    Card(color = MaterialTheme.colorScheme.primaryContainer) {
        Label("Latest crumb")
        Text(
            crumb.headline,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.testTag("crumb_headline"),
        )
        Text(
            "${crumb.payment.merchant} charged ${Money.dollars(crumb.payment.amountCents)}, rounded up to the next dollar.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        PathLine(crumb)
    }
}

@Composable
private fun PathLine(crumb: Crumb) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            "Path: " + when (crumb.path) {
                CapturePath.LISTENER -> "notification listener"
                CapturePath.DIRECT -> "straight to the parser"
            },
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.testTag("crumb_path"),
        )
        Text(crumb.pathNote, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun EarlierCrumbs(crumbs: List<Crumb>) {
    Card {
        Label("Earlier")
        crumbs.take(8).forEach { crumb ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(crumb.headline, style = MaterialTheme.typography.bodyMedium)
                Text(
                    when (crumb.path) {
                        CapturePath.LISTENER -> "listener"
                        CapturePath.DIRECT -> "parser"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Preview(showBackground = true)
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
                        id = "1",
                        payment = Payment("Google Play", 749),
                        cents = 51,
                        destination = Destination.Listed(Company("Alphabet", "GOOGL")),
                        path = CapturePath.LISTENER,
                        pathNote = "The notification listener caught the notification Android posted.",
                        atMillis = 0,
                    ),
                ),
            ),
            actions = HomeActions(),
        )
    }
}
