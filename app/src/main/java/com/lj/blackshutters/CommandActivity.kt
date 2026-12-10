package com.lj.blackshutters

import android.app.Activity
import android.os.Bundle

/**
 * Invisible target of the launcher shortcuts ("Open all", "Close all", a relay such as the gate):
 * sends the command and closes at once, so the app never appears on screen.
 */
class CommandActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        when (intent?.action) {
            MainActivity.ACTION_OPEN_ALL -> Remote.openOrClose(this, open = true)
            MainActivity.ACTION_CLOSE_ALL -> Remote.openOrClose(this, open = false)
            ACTION_TRIGGER -> {
                val id = intent.getStringExtra(EXTRA_ID)
                if (id != null) Remote.trigger(this, id, intent.getStringExtra(EXTRA_NAME) ?: "relay")
            }
        }
        finish()
    }

    companion object {
        const val ACTION_TRIGGER = "com.lj.blackshutters.TRIGGER"
        const val EXTRA_ID = "id"
        const val EXTRA_NAME = "name"
    }
}
