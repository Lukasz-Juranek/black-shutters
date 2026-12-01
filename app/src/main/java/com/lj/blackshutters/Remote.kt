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
                val command = JSONObject().put("action", if (open) "open" else "close")
                    .put("target", JSONObject().put("type", "all"))
                val cloud = Cloud.ready(app)
                val mqtt = Mqtt(s.host, s.port, s.user, s.password, "black-shutters-remote-${(1000..9999).random()}")
                try {
                    // At home first; through Firebase only if the gateway can't be reached at all.
                    val direct = try {
                        mqtt.connect(if (cloud) 1500 else 5000)
                        true
                    } catch (e: java.io.IOException) {
                        if (!cloud || !(e is java.net.SocketException || e is java.net.SocketTimeoutException)) throw e
                        false
                    }
                    if (direct) mqtt.publish("shutters/cmd", command.toString()) else Cloud.send(app, command)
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
