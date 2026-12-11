package com.crumbs.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews
import com.crumbs.MainActivity
import com.crumbs.R
import com.crumbs.payments.CrumbLedger

/**
 * The home-screen widget: a small receipt with the crumbs waiting and what the shelf is worth.
 *
 * It draws from the saved ledger and never goes to the network. The app redraws it whenever the
 * ledger changes, and Android asks for a redraw now and then.
 */
class CrumbsWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { render(context, manager, it) }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) {
        render(context, manager, id)
    }

    companion object {
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            manager.getAppWidgetIds(provider(context)).forEach { render(context, manager, it) }
        }

        fun canPin(context: Context): Boolean =
            AppWidgetManager.getInstance(context)?.isRequestPinAppWidgetSupported == true

        /** Asks the launcher to place the widget. The launcher shows its own confirmation. */
        fun pin(context: Context) {
            AppWidgetManager.getInstance(context)?.requestPinAppWidget(provider(context), null, null)
        }

        private fun provider(context: Context) = ComponentName(context, CrumbsWidget::class.java)

        private fun render(context: Context, manager: AppWidgetManager, id: Int) {
            val density = context.resources.displayMetrics.density
            val options = manager.getAppWidgetOptions(id)
            // In portrait a widget is its minimum width by its maximum height.
            val widthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).takeIf { it > 0 } ?: 300
            val heightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: 160
            val width = (widthDp.coerceIn(180, 520) * density).toInt()
            val height = (heightDp.coerceIn(100, 420) * density).toInt()

            val views = RemoteViews(context.packageName, R.layout.widget_crumbs)
            views.setImageViewBitmap(R.id.widget_image, WidgetArt.draw(context, width, height, CrumbLedger.ledger.value))
            views.setOnClickPendingIntent(
                R.id.widget_root,
                PendingIntent.getActivity(
                    context,
                    0,
                    Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            manager.updateAppWidget(id, views)
        }
    }
}
