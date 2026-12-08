package com.crumbs.payments

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Hears payment notifications once the user has granted notification access.
 *
 * Only the title and text are read, they are matched on the device, and anything that is not a
 * payment is dropped here.
 */
class PaymentListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        _connected.value = true
    }

    override fun onListenerDisconnected() {
        _connected.value = false
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val notification = sbn.notification ?: return
        if (notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        val extras = notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: extras.getCharSequence(Notification.EXTRA_TEXT))
            ?.toString().orEmpty()
        if (title.isEmpty() && text.isEmpty()) return

        // A simulated payment carries a key so the fallback path cannot count it twice.
        val simulationKey = if (sbn.packageName == packageName) extras.getString(PaymentNotifier.EXTRA_SIMULATION_KEY) else null
        CrumbLedger.offer(
            notice = Notice(title = title, text = text, sourcePackage = sbn.packageName),
            path = CapturePath.LISTENER,
            pathNote = "The notification listener caught the notification Android posted.",
            key = simulationKey ?: "${sbn.key}@${sbn.postTime}",
        )
    }

    companion object {
        private val _connected = MutableStateFlow(false)

        /** True while Android has this listener bound. */
        val connected: StateFlow<Boolean> = _connected.asStateFlow()
    }
}
