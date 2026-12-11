package com.crumbs

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.crumbs.payments.NotificationAccess
import com.crumbs.ui.HomeActions
import com.crumbs.ui.HomeScreen
import com.crumbs.ui.ReplayScreen
import com.crumbs.ui.ShelfScreen
import com.crumbs.ui.SweepScreen
import com.crumbs.ui.theme.Counter
import com.crumbs.ui.theme.CrumbsTheme
import com.crumbs.widget.CrumbsWidget
import com.solanamobile.seekerconnect.compose.SeekerConnectDialogs

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The counter is dark in every system theme, so both bars always get light icons.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )

        setContent {
            CrumbsTheme {
                val viewModel: MainViewModel = viewModel()
                val wallet by viewModel.uiState.collectAsStateWithLifecycle()
                val payments by viewModel.payments.collectAsStateWithLifecycle()
                val sweep by viewModel.sweep.collectAsStateWithLifecycle()
                val shelf by viewModel.shelf.collectAsStateWithLifecycle()
                val replay by viewModel.replay.collectAsStateWithLifecycle()

                // Notification access is changed in system settings, so read it again on every return.
                LifecycleResumeEffect(Unit) {
                    viewModel.refreshNotificationAccess()
                    onPauseOrDispose { }
                }

                // Simulate runs whatever the answer is. Without permission to post, it uses the parser path.
                val askToPost = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
                    viewModel.simulatePayment()
                }

                Scaffold(modifier = Modifier.fillMaxSize(), containerColor = Counter) { innerPadding ->
                    val openSweep = sweep
                    val openShelf = shelf
                    val openReplay = replay
                    if (openReplay != null) {
                        BackHandler { viewModel.closeReplay() }
                        ReplayScreen(
                            state = openReplay,
                            onBack = viewModel::closeReplay,
                            onAgain = viewModel::openReplay,
                            modifier = Modifier.padding(innerPadding),
                        )
                    } else if (openSweep != null) {
                        BackHandler { viewModel.closeSweep() }
                        SweepScreen(
                            state = openSweep,
                            walletConnected = wallet.address != null,
                            onBack = viewModel::closeSweep,
                            onCheckAgain = viewModel::openSweep,
                            onSign = { viewModel.signSweep(this) },
                            onOpenShelf = viewModel::openShelf,
                            onOpenLink = ::openLink,
                            modifier = Modifier.padding(innerPadding),
                        )
                    } else if (openShelf != null) {
                        BackHandler { viewModel.closeShelf() }
                        ShelfScreen(
                            state = openShelf,
                            onBack = viewModel::closeShelf,
                            onRefresh = viewModel::openShelf,
                            onOpenLink = ::openLink,
                            onPinWidget = if (CrumbsWidget.canPin(this)) ({ CrumbsWidget.pin(this) }) else null,
                            modifier = Modifier.padding(innerPadding),
                        )
                    } else HomeScreen(
                        wallet = wallet,
                        payments = payments,
                        actions = HomeActions(
                            onConnect = { viewModel.connect(this) },
                            onSignMessage = { viewModel.signMessage(this, "Crumbs sign-in check") },
                            onDisconnect = { viewModel.disconnect() },
                            onSelectSample = viewModel::selectSample,
                            onSimulate = {
                                if (mayAskToPost()) askToPost.launch(Manifest.permission.POST_NOTIFICATIONS) else viewModel.simulatePayment()
                            },
                            onOpenNotificationAccess = { open(NotificationAccess.accessSettings(this)) },
                            onOpenAppInfo = { open(NotificationAccess.appInfo(this)) },
                            onOpenSweep = viewModel::openSweep,
                            onOpenShelf = viewModel::openShelf,
                            onOpenReplay = viewModel::openReplay,
                        ),
                        modifier = Modifier.padding(innerPadding),
                    )
                }
                SeekerConnectDialogs(viewModel.dialogs)
            }
        }
    }

    private fun mayAskToPost(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

    private fun openLink(url: String) {
        runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    private fun open(intent: Intent) {
        runCatching { startActivity(intent) }
            .onFailure { startActivity(Intent(android.provider.Settings.ACTION_SETTINGS)) }
    }
}
