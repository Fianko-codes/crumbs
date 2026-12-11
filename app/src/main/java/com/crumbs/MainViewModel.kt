package com.crumbs

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewModelScope
import com.crumbs.market.PracticeLine
import com.crumbs.market.ProxyException
import com.crumbs.market.ProxyMarket
import com.crumbs.market.ProxyPractice
import com.crumbs.payments.Crumb
import com.crumbs.payments.CrumbLedger
import com.crumbs.payments.NotificationAccess
import com.crumbs.payments.PaymentListenerService
import com.crumbs.payments.PaymentSimulator
import com.crumbs.payments.SamplePayment
import com.crumbs.payments.ShelfSnapshot
import com.crumbs.payments.SweepRecord
import com.crumbs.payments.SweptLine
import com.crumbs.replay.Replay
import com.crumbs.shelf.Shelf
import com.crumbs.ui.ReplayUiState
import com.crumbs.ui.ShelfUiState
import com.crumbs.sweep.Sweep
import com.crumbs.sweep.UsMarket
import com.crumbs.ui.SweepUiState
import com.funkatronics.encoders.Base58
import com.solanamobile.seekerconnect.DappIdentity
import com.solanamobile.seekerconnect.SeekerConnect
import com.solanamobile.seekerconnect.SeekerConnectConfig
import com.solanamobile.seekerconnect.SeekerConnectException
import com.solanamobile.seekerconnect.android.MwaSeekerLink
import com.solanamobile.seekerconnect.android.SharedPreferencesAuthorizationCache
import com.solanamobile.seekerconnect.compose.SeekerConnectDialogState
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.Instant

data class WalletUiState(
    val address: String? = null,
    val isLoading: Boolean = false,
    val message: String? = null,
)

data class PaymentsUiState(
    val notificationAccess: Boolean = false,
    val listenerConnected: Boolean = false,
    val samples: List<SamplePayment> = PaymentSimulator.samples,
    val selectedSample: Int = 0,
    val simulating: Boolean = false,
    /** Crumbs no sweep has spent yet. */
    val crumbs: List<Crumb> = emptyList(),
    /** Cents that sweeps on this phone have turned into practice tokens. */
    val sweptCents: Int = 0,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    val dialogs = SeekerConnectDialogState()

    // The identity a wallet shows on its consent sheet. The proxy's domain serves the asset links that tie it to this app.
    private val seekerConnect = SeekerConnect(
        SeekerConnectConfig(
            identity = DappIdentity("Crumbs", IDENTITY_URI, "favicon.ico"),
            chain = "solana:devnet",
        ),
        MwaSeekerLink(application),
        SharedPreferencesAuthorizationCache(application),
        dialogs,
    )

    private val _uiState = MutableStateFlow(WalletUiState())
    val uiState: StateFlow<WalletUiState> = _uiState.asStateFlow()

    private val _payments = MutableStateFlow(PaymentsUiState())
    val payments: StateFlow<PaymentsUiState> = _payments.asStateFlow()

    /** Null while the sweep receipt is closed. */
    private val _sweep = MutableStateFlow<SweepUiState?>(null)
    val sweep: StateFlow<SweepUiState?> = _sweep.asStateFlow()
    private var sweepJob: Job? = null

    /** Null while the shelf is closed. */
    private val _shelf = MutableStateFlow<ShelfUiState?>(null)
    val shelf: StateFlow<ShelfUiState?> = _shelf.asStateFlow()
    private var shelfJob: Job? = null

    /** Null while the replay is closed. */
    private val _replay = MutableStateFlow<ReplayUiState?>(null)
    val replay: StateFlow<ReplayUiState?> = _replay.asStateFlow()
    private var replayJob: Job? = null

    init {
        seekerConnect.authorization
            .onEach { authorization -> _uiState.update { it.copy(address = authorization?.accounts?.first()?.address) } }
            .launchIn(viewModelScope)
        viewModelScope.launch { seekerConnect.restore() }

        CrumbLedger.ledger
            .onEach { ledger ->
                _payments.update { state ->
                    state.copy(
                        crumbs = ledger.crumbs.filter { it.sweptIn == null },
                        sweptCents = ledger.sweeps.sumOf { sweep -> sweep.lines.sumOf { it.cents } },
                    )
                }
            }
            .launchIn(viewModelScope)
        PaymentListenerService.connected
            .onEach { connected -> _payments.update { it.copy(listenerConnected = connected) } }
            .launchIn(viewModelScope)
        refreshNotificationAccess()
    }

    fun connect(host: ComponentActivity) = host.lifecycleScope.launch {
        perform { seekerConnect.connect(host); null }
    }

    fun signMessage(host: ComponentActivity, message: String) = host.lifecycleScope.launch {
        perform {
            val address = checkNotNull(_uiState.value.address)
            val signed = seekerConnect.signMessages(host, listOf(address), listOf(message.encodeToByteArray())).single()
            // A wallet returns either the 64-byte signature or the message with the signature appended.
            if (signed.size < SIGNATURE_BYTES) {
                "The wallet returned ${signed.size} bytes, which is too short to hold a signature."
            } else {
                val signature = signed.copyOfRange(signed.size - SIGNATURE_BYTES, signed.size)
                "Signed by ${address.take(4)}…${address.takeLast(4)}. Signature ${Base58.encodeToString(signature).take(12)}…"
            }
        }
    }

    fun disconnect() = viewModelScope.launch {
        perform { seekerConnect.disconnect(); null }
    }

    /** Called whenever the screen comes back to the front, since access is changed in system settings. */
    fun refreshNotificationAccess() {
        _payments.update { it.copy(notificationAccess = NotificationAccess.isGranted(getApplication())) }
    }

    fun selectSample(index: Int) {
        _payments.update { it.copy(selectedSample = index) }
    }

    fun simulatePayment() {
        val state = _payments.value
        if (state.simulating) return
        _payments.update { it.copy(simulating = true) }
        viewModelScope.launch {
            try {
                refreshNotificationAccess()
                PaymentSimulator.run(getApplication(), state.samples[state.selectedSample])
            } finally {
                _payments.update { it.copy(simulating = false) }
            }
        }
    }

    /** Opens the sweep receipt and fetches today's prices for every company with crumbs. Also used to check again. */
    fun openSweep() {
        sweepJob?.cancel()
        val crumbs = _payments.value.crumbs
        _sweep.value = SweepUiState(loading = true)
        sweepJob = viewModelScope.launch {
            val prices = ProxyMarket.prices(Sweep.assetIds(crumbs))
            val now = System.currentTimeMillis()
            _sweep.value = if (prices.markets.isEmpty()) {
                SweepUiState(loading = false, error = "Could not reach the price service. Check the connection and try again.")
            } else {
                SweepUiState(
                    loading = false,
                    plan = Sweep.plan(crumbs, prices.markets, prices.solUsd, UsMarket.isOpen(Instant.ofEpochMilli(now))),
                    checkedAtMillis = now,
                )
            }
        }
    }

    fun closeSweep() {
        sweepJob?.cancel()
        _sweep.value = null
    }

    /**
     * Has the wallet sign the sweep on the receipt, then sends it.
     *
     * The proxy builds the transaction and has already signed it as fee payer, so the wallet pays
     * nothing. The crumbs are marked as spent only after devnet confirms.
     */
    fun signSweep(host: ComponentActivity) {
        val state = _sweep.value ?: return
        val plan = state.plan ?: return
        val buying = plan.buying.filter { it.token != null && it.units != null }
        if (state.signing || state.done != null || buying.isEmpty()) return
        _sweep.value = state.copy(signing = true, signError = null)
        host.lifecycleScope.launch {
            var done: SweepRecord? = null
            var error: String? = null
            try {
                val owner = _uiState.value.address ?: seekerConnect.connect(host).accounts.first().address
                val built = ProxyPractice.build(owner, buying.map { PracticeLine(it.company.ticker, it.cents, it.units!!) })
                val signed = seekerConnect.signTransactions(host, listOf(built.transaction)).single()
                val signature = ProxyPractice.send(signed, built.lastValidBlockHeight)
                val record = SweepRecord(
                    signature = signature,
                    owner = owner,
                    atMillis = System.currentTimeMillis(),
                    lines = buying.map { SweptLine(it.company, it.token!!.symbol, it.cents, it.units!!, it.token.priceUsd) },
                )
                CrumbLedger.recordSweep(record, buying.flatMap { it.crumbIds })
                done = record
            } catch (e: SeekerConnectException) {
                error = "The wallet did not sign (${e.code}). Nothing was sent."
            } catch (e: ProxyException) {
                error = e.message
            } catch (e: IOException) {
                error = "Could not reach the practice service. Nothing was sent."
            } finally {
                _sweep.update { it?.copy(signing = false, done = done, signError = error) }
            }
        }
    }

    /** Opens the shelf and reads the wallet's practice tokens from devnet. Also used to refresh. */
    fun openShelf() {
        shelfJob?.cancel()
        sweepJob?.cancel()
        _sweep.value = null
        val owner = _uiState.value.address
        if (owner == null) {
            _shelf.value = ShelfUiState(loading = false)
            return
        }
        val ledger = CrumbLedger.ledger.value
        val saved = ledger.shelf?.takeIf { it.owner == owner }
        _shelf.value = ShelfUiState(loading = true, owner = owner, snapshot = saved)
        shelfJob = viewModelScope.launch {
            _shelf.value = try {
                val holdings = ProxyPractice.shelf(owner, Shelf.companies.map { it.ticker })
                val byTicker = Shelf.companies.associateBy { it.ticker }
                val ids = holdings.mapNotNull { byTicker[it.ticker]?.id }
                val markets = if (ids.isEmpty()) emptyMap() else ProxyMarket.prices(ids).markets
                val snapshot = ShelfSnapshot(owner, System.currentTimeMillis(), Shelf.rows(holdings, ledger.sweeps, markets, owner))
                CrumbLedger.rememberShelf(snapshot)
                ShelfUiState(loading = false, owner = owner, snapshot = snapshot)
            } catch (e: ProxyException) {
                ShelfUiState(loading = false, owner = owner, snapshot = saved, error = e.message)
            } catch (e: IOException) {
                ShelfUiState(loading = false, owner = owner, snapshot = saved, error = "Could not reach devnet. Check the connection and try again.")
            }
        }
    }

    /** Opens the replay: this phone's crumbs bought every week for 90 days, priced from Coingecko's history. */
    fun openReplay() {
        replayJob?.cancel()
        val week = Replay.week(CrumbLedger.ledger.value.crumbs)
        _replay.value = ReplayUiState(loading = true)
        replayJob = viewModelScope.launch {
            val history = coroutineScope {
                week.keys.map { company -> async { company.id to ProxyMarket.history(company.id) } }.awaitAll().toMap()
            }
            val result = Replay.run(week, history, System.currentTimeMillis())
            _replay.value = if (result.lines.isEmpty()) {
                ReplayUiState(loading = false, error = "Could not get the price history. Check the connection and try again.")
            } else {
                ReplayUiState(loading = false, result = result)
            }
        }
    }

    fun closeReplay() {
        replayJob?.cancel()
        _replay.value = null
    }

    fun closeShelf() {
        shelfJob?.cancel()
        _shelf.value = null
    }

    private suspend fun perform(action: suspend () -> String?) {
        _uiState.update { it.copy(isLoading = true, message = null) }
        try {
            val message = action()
            _uiState.update { it.copy(message = message) }
        } catch (e: SeekerConnectException) {
            _uiState.update { it.copy(message = "Failed: ${e.code}") }
        } finally {
            _uiState.update { it.copy(isLoading = false) }
        }
    }

    private companion object {
        const val IDENTITY_URI = "https://crumbs-proxy.vercel.app"
        const val SIGNATURE_BYTES = 64
    }
}
