package com.lj.blackshutters

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsPage(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val saved = remember { Prefs.server(ctx) }
    var host by remember { mutableStateOf(saved.host) }
    var port by remember { mutableStateOf(saved.port.toString()) }
    var user by remember { mutableStateOf(saved.user) }
    var password by remember { mutableStateOf(saved.password) }

    val config = Hub.config
    var lat by remember { mutableStateOf("") }
    var lon by remember { mutableStateOf("") }
    var holidayMin by remember { mutableStateOf("") }
    // Fill the gateway-side fields once its config has arrived.
    LaunchedEffect(config != null) {
        if (config != null && lat.isEmpty()) {
            lat = config.lat?.toString() ?: ""; lon = config.lon?.toString() ?: ""; holidayMin = config.holidayMinutes.toString()
        }
    }

    Column(Modifier.fillMaxSize()) {
        Header("Settings", null, onBack)
        HorizontalDivider(color = Faint)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            SectionTitle("Gateway")
            Text(
                when (val c = Hub.conn) {
                    Conn.Online -> "Connected" + (Hub.info.version?.let { " · gateway $it" } ?: "") +
                        (Hub.info.time?.let { " · its clock ${it.substringAfter('T').take(5)}" } ?: "")
                    Conn.Connecting, Conn.Off -> "Connecting…"
                    is Conn.Failed -> c.reason
                },
                Modifier.padding(horizontal = 20.dp, vertical = 4.dp), fontSize = 13.sp, color = Dim
            )
            Field("Address (IP or hostname)", host, { host = it.trim() }, keyboard = KeyboardType.Uri)
            Field("Port", port, { port = it.filter(Char::isDigit).take(5) }, keyboard = KeyboardType.Number)
            Field("MQTT user", user, { user = it })
            Field("MQTT password", password, { password = it }, password = true)
            BigButtons("Save and connect" to {
                Prefs.setServer(ctx, Server(host, port.toIntOrNull() ?: 1883, user, password))
                Hub.restart(ctx)
                toast(ctx, "Connecting to $host")
            }, enabled = host.isNotBlank())

            CloudSection()

            SectionTitle("Location (for sunrise and sunset)")
            if (Hub.remote) {
                Text("Can be changed at home.", Modifier.padding(horizontal = 20.dp), fontSize = 13.sp, color = Dim)
            } else if (config == null) {
                Text("Connect to the gateway first.", Modifier.padding(horizontal = 20.dp), fontSize = 13.sp, color = Dim)
            } else {
                Row(Modifier.fillMaxWidth()) {
                    Field("Latitude", lat, { lat = it }, Modifier.weight(1f), KeyboardType.Decimal)
                    Field("Longitude", lon, { lon = it }, Modifier.weight(1f), KeyboardType.Decimal)
                }
                Field("Holiday mode: random shift, minutes", holidayMin, { holidayMin = it.filter(Char::isDigit).take(3) },
                    keyboard = KeyboardType.Number)
                val la = lat.replace(',', '.').toDoubleOrNull()
                val lo = lon.replace(',', '.').toDoubleOrNull()
                BigButtons("Save" to {
                    Hub.update { it.copy(lat = la!!, lon = lo!!, holidayMinutes = holidayMin.toIntOrNull() ?: 20) }
                    toast(ctx, "Saved on the gateway")
                }, enabled = la != null && lo != null && la in -90.0..90.0 && lo in -180.0..180.0)
                Text("Sunrise today ${Hub.info.sunrise ?: "–"} · sunset ${Hub.info.sunset ?: "–"}",
                    Modifier.padding(horizontal = 20.dp), fontSize = 12.sp, color = Dim)
            }
            Spacer(Modifier.size(32.dp))
        }
    }
}

@Composable
private fun CloudSection() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var signedIn by remember { mutableStateOf(Cloud.ready(ctx)) }
    var email by remember { mutableStateOf(Cloud.email(ctx) ?: "") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    // The project's settings arrive from the gateway just after connecting.
    val available = remember(Hub.conn, Hub.info) { Cloud.project(ctx) != null }

    SectionTitle("Away from home")
    val note = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
    when {
        signedIn -> {
            Text("Signed in as $email. Used only when the gateway can't be reached directly.", note, fontSize = 13.sp, color = Dim)
            BigButtons("Sign out" to {
                Cloud.signOut(ctx)
                signedIn = false
                Hub.restart(ctx)
            })
        }
        !available -> Text("Not set up on the gateway yet. Once it is, open this page at home.", note, fontSize = 13.sp, color = Dim)
        else -> {
            Text("Sign in to move the shutters from anywhere.", note, fontSize = 13.sp, color = Dim)
            Field("Email", email, { email = it.trim() }, keyboard = KeyboardType.Email)
            Field("Password", password, { password = it }, password = true)
            BigButtons("Sign in" to {
                busy = true
                scope.launch {
                    val error = withContext(Dispatchers.IO) {
                        try {
                            Cloud.signIn(ctx.applicationContext, email, password)
                            null
                        } catch (e: java.net.UnknownHostException) {
                            "No internet connection"
                        } catch (e: Exception) {
                            e.message ?: e.javaClass.simpleName
                        }
                    }
                    busy = false
                    if (error == null) {
                        password = ""
                        signedIn = true
                    }
                    toast(ctx, error ?: "Signed in")
                }
            }, enabled = !busy && email.isNotBlank() && password.isNotEmpty())
        }
    }
}
