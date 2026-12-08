package com.crumbs.payments

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Bundle
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.crumbs.R

/** Posts a simulated payment as a real local notification, the same way a bank or wallet app would. */
object PaymentNotifier {
    const val EXTRA_SIMULATION_KEY = "com.crumbs.SIMULATION_KEY"
    private const val CHANNEL_ID = "simulated_payments"

    fun canPost(context: Context): Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled()

    /** Returns false, and posts nothing, when Crumbs is not allowed to show notifications. */
    @SuppressLint("MissingPermission")
    fun post(context: Context, notice: Notice, simulationKey: String): Boolean {
        if (!canPost(context)) return false
        val manager = NotificationManagerCompat.from(context)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Simulated payments", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Practice payment notifications posted by the Simulate button."
            },
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_crumb)
            .setContentTitle(notice.title)
            .setContentText(notice.text)
            .setAutoCancel(true)
            .addExtras(Bundle().apply { putString(EXTRA_SIMULATION_KEY, simulationKey) })
            .build()
        manager.notify(simulationKey.hashCode(), notification)
        return true
    }
}
