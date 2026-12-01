package com.lj.blackshutters

import android.content.Context
import androidx.core.content.edit
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Remote control through Firebase, over its plain HTTPS API, so no Google library is needed.
 * The project's settings come from the gateway over MQTT at home; the user only signs in once.
 * The password is never stored, only Firebase's refresh token.
 */
object Cloud {
    data class Project(val apiKey: String, val db: String, val home: String)

    class NotSignedIn : IOException("Sign in again in Settings")

    private fun sp(c: Context) = c.getSharedPreferences("cloud", Context.MODE_PRIVATE)

    fun project(c: Context): Project? = sp(c).run {
        val key = getString("apiKey", null) ?: return null
        Project(key, getString("db", null) ?: return null, getString("home", null) ?: return null)
    }

    fun email(c: Context): String? = sp(c).getString("email", null)
    fun ready(c: Context) = project(c) != null && sp(c).getString("refresh", null) != null

    /** From the gateway's retained shutters/remote. Ignored once signed in, so no other broker can swap it. */
    fun offer(c: Context, text: String) {
        if (ready(c)) return
        val o = JSONObject(text)
        val db = o.optString("db")
        val host = try { URL(db).takeIf { it.protocol == "https" }?.host } catch (_: Exception) { null } ?: return
        if (!host.endsWith(".firebasedatabase.app") && !host.endsWith(".firebaseio.com")) return
        sp(c).edit {
            putString("apiKey", o.optString("apiKey")); putString("db", "https://$host"); putString("home", o.optString("home"))
        }
    }

    fun signOut(c: Context) {
        token = null
        sp(c).edit { remove("refresh"); remove("uid"); remove("email") }
    }

    /** Blocking. Throws with a readable message. */
    fun signIn(c: Context, email: String, password: String) {
        val p = project(c) ?: throw IOException("Connect once at home first")
        val r = post("https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=${enc(p.apiKey)}",
            JSONObject().put("email", email).put("password", password).put("returnSecureToken", true).toString(),
            "application/json")
        sp(c).edit {
            putString("refresh", r.getString("refreshToken")); putString("uid", r.getString("localId")); putString("email", email)
        }
        remember(r.getString("idToken"))
    }

    // ---------------------------------------------------------------- tokens

    private var token: String? = null
    private var tokenUntil = 0L

    private fun remember(t: String) {
        token = t
        tokenUntil = android.os.SystemClock.elapsedRealtime() + TOKEN_LIFE_MS
    }

    @Synchronized
    private fun idToken(c: Context): String {
        token?.let { if (android.os.SystemClock.elapsedRealtime() < tokenUntil) return it }
        val p = project(c) ?: throw NotSignedIn()
        val refresh = sp(c).getString("refresh", null) ?: throw NotSignedIn()
        val r = try {
            post("https://securetoken.googleapis.com/v1/token?key=${enc(p.apiKey)}",
                "grant_type=refresh_token&refresh_token=${enc(refresh)}", "application/x-www-form-urlencoded")
        } catch (e: ApiError) {
            if (e.code == 400) throw NotSignedIn() // revoked, or the password was changed
            throw e
        }
        sp(c).edit { putString("refresh", r.getString("refresh_token")) }
        return r.getString("id_token").also(::remember)
    }

    // ---------------------------------------------------------------- commands

    /** Blocking. Queues one open/close/stop/position command for the gateway. */
    fun send(c: Context, command: JSONObject) {
        val p = project(c) ?: throw NotSignedIn()
        val o = JSONObject(command.toString())
            .put("by", sp(c).getString("uid", ""))
            .put("at", JSONObject().put(".sv", "timestamp"))
        post("${p.db}/homes/${enc(p.home)}/commands.json?auth=${enc(idToken(c))}", o.toString(), "application/json")
    }

    // ---------------------------------------------------------------- live state

    class State(val body: String?, val zones: String?, val server: String?, val updated: Long)

    /** Streams homes/<home>/state. [run] blocks until the stream drops or [close] is called. */
    class Stream(private val ctx: Context) {
        @Volatile private var http: HttpURLConnection? = null
        @Volatile private var closed = false
        private val state = JSONObject()

        /** Firebase's clock minus the phone's, so a wrong phone clock can't make the gateway look offline. */
        @Volatile var clockOffset = 0L
            private set

        fun run(onState: (State) -> Unit) {
            val p = project(ctx) ?: throw NotSignedIn()
            val h = URL("${p.db}/homes/${enc(p.home)}/state.json?auth=${enc(idToken(ctx))}").openConnection() as HttpURLConnection
            http = h
            try {
                h.connectTimeout = 10_000
                h.readTimeout = 75_000 // Firebase sends a keep-alive every 30 s
                h.setRequestProperty("Accept", "text/event-stream")
                if (h.responseCode != 200) throw error(h)
                if (h.date > 0) clockOffset = h.date - System.currentTimeMillis()
                var event = ""
                h.inputStream.bufferedReader().useLines { lines ->
                    for (line in lines) {
                        if (closed) return
                        when {
                            line.startsWith("event:") -> event = line.substring(6).trim()
                            line.startsWith("data:") -> when (event) {
                                "put", "patch" -> {
                                    merge(JSONObject(line.substring(5)), event == "put")
                                    onState(State(state.optStringOrNull("body"), state.optStringOrNull("zones"),
                                        state.optStringOrNull("server"), state.optLong("updated")))
                                }
                                "auth_revoked" -> { token = null; return }
                                "cancel" -> throw IOException("This account has no access to the shutters")
                            }
                        }
                    }
                }
            } finally {
                h.disconnect()
            }
        }

        private fun merge(o: JSONObject, replace: Boolean) {
            val path = o.optString("path").trim('/')
            if (path.isNotEmpty()) {
                state.put(path, o.opt("data"))
                return
            }
            if (replace) state.keys().asSequence().toList().forEach { state.remove(it) }
            val d = o.optJSONObject("data") ?: return
            d.keys().forEach { state.put(it, d.get(it)) }
        }

        fun close() {
            closed = true
            // Closing a TLS socket counts as network use, which isn't allowed on the main thread.
            Thread { try { http?.disconnect() } catch (_: Exception) {} }.start()
        }
    }

    // ---------------------------------------------------------------- http

    private class ApiError(val code: Int, message: String) : IOException(message)

    private fun post(url: String, body: String, type: String): JSONObject {
        val h = URL(url).openConnection() as HttpURLConnection
        try {
            h.connectTimeout = 10_000
            h.readTimeout = 15_000
            h.requestMethod = "POST"
            h.doOutput = true
            h.setRequestProperty("Content-Type", type)
            h.outputStream.use { it.write(body.toByteArray()) }
            if (h.responseCode !in 200..299) throw error(h)
            return JSONObject(h.inputStream.bufferedReader().readText())
        } finally {
            h.disconnect()
        }
    }

    private fun error(h: HttpURLConnection): IOException {
        val text = try { h.errorStream?.bufferedReader()?.readText() ?: "" } catch (_: Exception) { "" }
        val code = try { JSONObject(text).optJSONObject("error")?.optString("message") } catch (_: Exception) { null } ?: ""
        return ApiError(h.responseCode, when {
            "INVALID_LOGIN" in code || "INVALID_PASSWORD" in code || "EMAIL_NOT_FOUND" in code -> "Wrong email or password"
            "TOO_MANY_ATTEMPTS" in code -> "Too many attempts, try again later"
            h.responseCode == 401 || h.responseCode == 403 -> "This account has no access to the shutters"
            else -> "Firebase error ${h.responseCode}"
        })
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private const val TOKEN_LIFE_MS = 50 * 60_000L
}
