package com.crumbs

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewModelScope
import com.crumbs.market.ProxyMarket
import com.crumbs.payments.Crumb
import com.crumbs.payments.CrumbLedger
import com.crumbs.payments.NotificationAccess
import com.crumbs.payments.PaymentListenerService
import com.crumbs.payments.PaymentSimulator
import com.crumbs.payments.SamplePayment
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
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
    val crumbs: List<Crumb> = emptyList(),
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    val dialogs = SeekerConnectDialogState()

    // The identity a wallet shows on its consent sheet. The URI becomes the proxy's domain once it is deployed.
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

    init {
        seekerConnect.authorization
            .onEach { authorization -> _uiState.update { it.copy(address = authorization?.accounts?.first()?.address) } }
            .launchIn(viewModelScope)
        viewModelScope.launch { seekerConnect.restore() }

        CrumbLedger.crumbs
            .onEach { crumbs -> _payments.update { it.copy(crumbs = crumbs) } }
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
        const val IDENTITY_URI = "https://crumbs.invalid"
        const val SIGNATURE_BYTES = 64
    }
}
