package com.lj.blackshutters

import android.content.Context
import androidx.core.content.edit

data class Server(val host: String, val port: Int, val user: String, val password: String)

/** Small persisted state: gateway address and the last open tab (0 = Zones). */
object Prefs {
    private fun sp(c: Context) = c.getSharedPreferences("shutters", Context.MODE_PRIVATE)

    fun server(c: Context) = sp(c).run {
        Server(getString("host", "") ?: "", getInt("port", 1883), getString("user", "shutters") ?: "",
            getString("password", "") ?: "")
    }

    fun setServer(c: Context, s: Server) = sp(c).edit {
        putString("host", s.host.trim()); putInt("port", s.port); putString("user", s.user.trim())
        putString("password", s.password)
    }

    /** Last relays seen, for Android Auto and home-screen icons, which work without opening the app. */
    fun relays(c: Context): List<Relay> =
        try { Json.relays(org.json.JSONArray(sp(c).getString("relays", "[]"))) } catch (_: Exception) { emptyList() }

    fun setRelays(c: Context, r: List<Relay>) {
        val text = Json.relays(r)
        if (sp(c).getString("relays", null) != text) sp(c).edit { putString("relays", text) }
    }

    fun tab(c: Context) = sp(c).getInt("tab2", 0)
    fun setTab(c: Context, t: Int) = sp(c).edit { putInt("tab2", t) }
}
