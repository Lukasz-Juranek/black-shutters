package com.lj.blackshutters

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon

/** Puts the widget or one-tap icons on the home screen, for launchers whose pickers hide them. */
object HomeScreen {
    fun addWidget(ctx: Context) {
        val m = AppWidgetManager.getInstance(ctx)
        if (m.isRequestPinAppWidgetSupported) {
            m.requestPinAppWidget(ComponentName(ctx, ShuttersWidget::class.java), null, null)
        } else {
            toast(ctx, "This launcher can't add widgets for apps. Long-press the home screen → Widgets → Black Shutters")
        }
    }

    fun addIcons(ctx: Context) {
        val sm = ctx.getSystemService(ShortcutManager::class.java)
        if (sm == null || !sm.isRequestPinShortcutSupported) {
            toast(ctx, "This launcher can't add shortcut icons")
            return
        }
        // One request at a time is all launchers accept; the second is asked right after.
        sm.requestPinShortcut(icon(ctx, "pin_open_all", "Open all", R.drawable.ic_shortcut_up, MainActivity.ACTION_OPEN_ALL), null)
        sm.requestPinShortcut(icon(ctx, "pin_close_all", "Close all", R.drawable.ic_shortcut_down, MainActivity.ACTION_CLOSE_ALL), null)
    }

    /** A one-tap home-screen icon that triggers [r], e.g. the gate. */
    fun addRelayIcon(ctx: Context, r: Relay) {
        val sm = ctx.getSystemService(ShortcutManager::class.java)
        if (sm == null || !sm.isRequestPinShortcutSupported) {
            toast(ctx, "This launcher can't add shortcut icons")
            return
        }
        val intent = Intent(CommandActivity.ACTION_TRIGGER).setClass(ctx, CommandActivity::class.java)
            .putExtra(CommandActivity.EXTRA_ID, r.id).putExtra(CommandActivity.EXTRA_NAME, r.name)
        sm.requestPinShortcut(ShortcutInfo.Builder(ctx, "relay_${r.id}")
            .setShortLabel(r.name)
            .setIcon(Icon.createWithResource(ctx, R.drawable.ic_shortcut_gate))
            .setIntent(intent)
            .build(), null)
    }

    private fun icon(ctx: Context, id: String, label: String, res: Int, action: String) =
        ShortcutInfo.Builder(ctx, id)
            .setShortLabel(label)
            .setIcon(Icon.createWithResource(ctx, res))
            .setIntent(Intent(action).setClass(ctx, CommandActivity::class.java))
            .build()
}
