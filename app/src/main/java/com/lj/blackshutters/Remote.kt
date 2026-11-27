package com.lj.blackshutters

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import org.json.JSONObject

/**
 * One-shot command for the widget and launcher shortcuts: connect, send, disconnect, show a short message.
 * Nothing opens on screen.
 */
object Remote {
    fun openOrClose(ctx: Context, open: Boolean, done: () -> Unit = {}) {
        val app = ctx.applicationContext
        Thread {
            val message = try {
                val s = Prefs.server(app)
                require(s.host.isNotBlank()) { "open the app and set up the gateway first" }
                val mqtt = Mqtt(s.host, s.port, s.user, s.password, "black-shutters-remote-${(1000..9999).random()}")
                try {
                    mqtt.connect()
                    mqtt.publish("shutters/cmd", JSONObject().put("action", if (open) "open" else "close")
                        .put("target", JSONObject().put("type", "all")).toString())
                } finally {
                    mqtt.close()
                }
                if (open) "Opening all shutters" else "Closing all shutters"
            } catch (e: Exception) {
                when (e) {
                    is java.net.SocketTimeoutException, is java.net.ConnectException, is java.net.NoRouteToHostException ->
                        "Shutters: can't reach the gateway. Is the phone on home Wi-Fi?"
                    else -> "Shutters: ${e.message ?: "failed"}"
                }
            }
            Handler(Looper.getMainLooper()).post {
                Toast.makeText(app, message, Toast.LENGTH_SHORT).show()
                done()
            }
        }.start()
    }
}
