package com.lj.blackshutters

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

/**
 * Home-screen widget with two buttons: ▲ opens all shutters, ▼ closes all.
 * A tap connects to the gateway, sends one command and disconnects; the app doesn't open.
 */
class ShuttersWidget : AppWidgetProvider() {

    override fun onUpdate(ctx: Context, manager: AppWidgetManager, ids: IntArray) {
        val views = RemoteViews(ctx.packageName, R.layout.widget).apply {
            setOnClickPendingIntent(R.id.widget_up, tap(ctx, ACTION_UP))
            setOnClickPendingIntent(R.id.widget_down, tap(ctx, ACTION_DOWN))
        }
        manager.updateAppWidget(ids, views)
    }

    override fun onReceive(ctx: Context, intent: Intent) {
        super.onReceive(ctx, intent)
        val action = when (intent.action) {
            ACTION_UP -> "open"
            ACTION_DOWN -> "close"
            else -> return
        }
        val pending = goAsync()
        Remote.openOrClose(ctx, open = action == "open") { pending.finish() }
    }

    private fun tap(ctx: Context, action: String): PendingIntent = PendingIntent.getBroadcast(
        ctx, action.hashCode(),
        Intent(ctx, ShuttersWidget::class.java).setAction(action),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    companion object {
        const val ACTION_UP = "com.lj.blackshutters.WIDGET_UP"
        const val ACTION_DOWN = "com.lj.blackshutters.WIDGET_DOWN"

        /** Re-applies the button actions, e.g. after an app update. */
        fun refresh(ctx: Context) {
            val m = AppWidgetManager.getInstance(ctx)
            val ids = m.getAppWidgetIds(ComponentName(ctx, ShuttersWidget::class.java))
            if (ids.isNotEmpty()) ShuttersWidget().onUpdate(ctx, m, ids)
        }
    }
}
