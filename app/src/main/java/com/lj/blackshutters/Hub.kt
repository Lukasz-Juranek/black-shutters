package com.lj.blackshutters

import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject

sealed interface Conn {
    data object Off : Conn
    data object Connecting : Conn
    data object Online : Conn
    data class Failed(val reason: String) : Conn
}

/**
 * The app's single connection to the gateway. Everything the UI shows comes from the gateway's
 * retained shutters/... topics, so a fresh connection always gets the full picture at once.
 */
object Hub {
    var conn by mutableStateOf<Conn>(Conn.Off)
        private set
    var serverOnline by mutableStateOf(false)
        private set
    var gateway by mutableStateOf(Gateway())
        private set
    var config by mutableStateOf<Config?>(null)
        private set
    var info by mutableStateOf(Info())
        private set
    var log by mutableStateOf<List<LogEntry>>(emptyList())
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    @Volatile private var client: Mqtt? = null
    /** Commands asked for before the connection is up (e.g. from a launcher shortcut). */
    private val pending = mutableListOf<Pair<String, String>>()

    fun start(ctx: Context) {
        appContext = ctx.applicationContext
        if (job?.isActive == true) return
        val server = Prefs.server(ctx)
        if (server.host.isBlank()) {
            conn = Conn.Failed("Set the gateway address in Settings")
            return
        }
        job = scope.launch {
            while (isActive) {
                conn = Conn.Connecting
                val c = Mqtt(server.host, server.port, server.user, server.password,
                    "black-shutters-${Build.MODEL.filter { it.isLetterOrDigit() }.take(12)}-${(1000..9999).random()}")
                try {
                    c.connect()
                    client = c
                    c.subscribe("shutters/#")
                    conn = Conn.Online
                    flush()
                    c.run(::onMessage)
                } catch (e: Exception) {
                    if (!isActive) break
                    conn = Conn.Failed(
                        if (e is java.net.SocketTimeoutException || e is java.net.ConnectException || e is java.net.NoRouteToHostException)
                            "Can't reach ${server.host}. Is the phone on home Wi-Fi?"
                        else e.message ?: e.javaClass.simpleName
                    )
                } finally {
                    client = null
                    c.close()
                }
                if (!isActive) break
                delay(3000)
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        client?.close()
        client = null
        conn = Conn.Off
    }

    fun restart(ctx: Context) {
        stop()
        gateway = Gateway(); config = null; info = Info(); log = emptyList(); serverOnline = false
        start(ctx)
    }

    private fun onMessage(topic: String, payload: String) {
        if (payload.isEmpty()) return
        try {
            when (topic) {
                "shutters/state" -> gateway = Json.gateway(payload)
                "shutters/config" -> config = Json.config(payload)
                "shutters/info" -> info = Json.info(payload)
                "shutters/log" -> log = Json.log(payload)
                "shutters/server" -> serverOnline = payload == "online"
            }
        } catch (_: Exception) {
            // A malformed message shouldn't drop the connection.
        }
    }

    private fun send(topic: String, payload: String) {
        val c = client
        if (c == null) {
            synchronized(pending) { pending += topic to payload }
            return
        }
        scope.launch {
            try {
                c.publish(topic, payload)
            } catch (_: Exception) {
                c.close() // the read loop notices and reconnects
            }
        }
    }

    private fun flush() {
        val queued = synchronized(pending) { pending.toList().also { pending.clear() } }
        queued.forEach { (t, p) -> client?.publish(t, p) }
    }

    private fun cmd(o: JSONObject) = send("shutters/cmd", o.toString())

    // ---------------------------------------------------------------- commands

    fun open(t: Target) = move(t, JSONObject().put("action", "open"), "Opening")
    fun close(t: Target) = move(t, JSONObject().put("action", "close"), "Closing")
    fun stop(t: Target) = move(t, JSONObject().put("action", "stop"), "Stopping")
    fun position(t: Target, p: Int) = move(t, JSONObject().put("action", "position").put("position", p), "Moving", " to $p%")

    private fun move(t: Target, o: JSONObject, verb: String, suffix: String = "") {
        val queued = client == null
        cmd(o.put("target", t.json()))
        val what = when (t.type) {
            "zone" -> "zone " + (config?.zones?.firstOrNull { it.id == t.id }?.name ?: "")
            "shutter" -> gateway.shutters.firstOrNull { it.id == t.id }?.name ?: "shutter"
            else -> "all shutters"
        }
        popup("$verb $what$suffix" + if (queued) " (sent once connected)" else "")
    }

    /** A short confirmation at the bottom of the screen, so a tap is never silent. */
    private fun popup(text: String) {
        val ctx = appContext ?: return
        main.post {
            lastToast?.cancel() // a new tap replaces the previous message instead of queueing behind it
            lastToast = Toast.makeText(ctx, text, Toast.LENGTH_SHORT).also { it.show() }
        }
    }

    private val main = Handler(Looper.getMainLooper())
    private var lastToast: Toast? = null
    private var appContext: Context? = null

    fun rename(id: String, name: String) = cmd(JSONObject().put("action", "rename").put("id", id).put("name", name))
    fun setting(id: String, key: String, value: String) =
        cmd(JSONObject().put("action", "setting").put("id", id).put("key", key).put("value", value))
    fun pairing(seconds: Int) = cmd(JSONObject().put("action", "permit_join").put("seconds", seconds))
    fun remove(id: String) = cmd(JSONObject().put("action", "remove").put("id", id))
    fun runNow(scheduleId: String) = cmd(JSONObject().put("action", "run_schedule").put("id", scheduleId))

    /** Saves the whole config on the gateway; shown immediately, confirmed by the retained echo. */
    fun save(c: Config) {
        config = c
        send("shutters/config/set", Json.config(c))
    }

    fun update(f: (Config) -> Config) {
        config?.let { save(f(it)) }
    }
}
