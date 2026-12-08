package com.crumbs.payments

import android.content.Context
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

/** A practice payment the Simulate button can post. [name] and [amount] label its key. */
data class SamplePayment(val name: String, val amount: String, val title: String, val text: String) {
    fun notice(context: Context) = Notice(title = title, text = text, sourcePackage = context.packageName)
}

/**
 * "Simulate a payment" always ends in a crumb.
 *
 * It posts a real local notification. With notification access on, the listener catches it like
 * any other payment. With access off, or if the listener stays silent, the same text is handed
 * straight to the parser. The crumb records which path ran and why.
 */
object PaymentSimulator {
    val samples = listOf(
        SamplePayment("Google Play", "$7.49", "Google Play", "$7.49 with Visa ••4242"),
        SamplePayment("McDonald's", "$9.30", "McDonald's", "$9.30 with Visa ••4242"),
        SamplePayment("Corner shop", "$4.25", "Card payment", "You paid $4.25 at Sunrise Corner Shop"),
    )

    private const val LISTENER_WAIT_MS = 3_000L

    suspend fun run(context: Context, sample: SamplePayment): Crumb? {
        val key = "sim-" + UUID.randomUUID()
        val notice = sample.notice(context)
        val accessOn = NotificationAccess.isGranted(context)
        val posted = PaymentNotifier.post(context, notice, key)

        if (accessOn && posted) {
            val caught = withTimeoutOrNull(LISTENER_WAIT_MS) {
                CrumbLedger.crumbs.first { crumbs -> crumbs.any { it.id == key } }
            }
            if (caught != null) return caught.first { it.id == key }
        }

        val note = when {
            !accessOn && posted ->
                "Notification access is off. The notification was still posted, and the same text went straight to the parser."
            !accessOn ->
                "Notification access is off and Crumbs may not post notifications, so the text went straight to the parser."
            !posted ->
                "Crumbs may not post notifications, so nothing was posted and the text went straight to the parser."
            else ->
                "Notification access is on but the listener did not answer in 3 seconds, so the same text went straight to the parser."
        }
        return CrumbLedger.offer(notice, CapturePath.DIRECT, note, key)
            ?: CrumbLedger.crumbs.value.firstOrNull { it.id == key }
    }
}
