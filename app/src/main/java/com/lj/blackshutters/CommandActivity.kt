package com.lj.blackshutters

import android.app.Activity
import android.os.Bundle

/**
 * Invisible target of the "Open all" / "Close all" launcher shortcuts: sends the command and closes
 * at once, so the app never appears on screen.
 */
class CommandActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        when (intent?.action) {
            MainActivity.ACTION_OPEN_ALL -> Remote.openOrClose(this, open = true)
            MainActivity.ACTION_CLOSE_ALL -> Remote.openOrClose(this, open = false)
        }
        finish()
    }
}
