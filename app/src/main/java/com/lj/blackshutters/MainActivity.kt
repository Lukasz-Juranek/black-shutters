package com.lj.blackshutters

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            SystemBarStyle.dark(Color.TRANSPARENT),
            SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent { ShuttersTheme { App() } }
        if (savedInstanceState == null) handleShortcut(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShortcut(intent)
    }

    // Connected only while the app is on screen; timers run on the gateway, not on the phone.
    override fun onStart() {
        super.onStart()
        Hub.start(this)
    }

    override fun onStop() {
        super.onStop()
        Hub.stop()
    }

    /** Launcher shortcuts: the command is queued and sent as soon as the connection is up. */
    private fun handleShortcut(intent: Intent?) {
        when (intent?.action) {
            ACTION_OPEN_ALL -> { Hub.open(Target.All); toast(this, "Opening all shutters") }
            ACTION_CLOSE_ALL -> { Hub.close(Target.All); toast(this, "Closing all shutters") }
            else -> return
        }
        intent.action = Intent.ACTION_MAIN
    }

    companion object {
        const val ACTION_OPEN_ALL = "com.lj.blackshutters.OPEN_ALL"
        const val ACTION_CLOSE_ALL = "com.lj.blackshutters.CLOSE_ALL"
    }
}
