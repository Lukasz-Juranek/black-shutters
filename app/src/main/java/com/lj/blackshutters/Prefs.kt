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

    fun tab(c: Context) = sp(c).getInt("tab2", 0)
    fun setTab(c: Context, t: Int) = sp(c).edit { putInt("tab2", t) }
}
