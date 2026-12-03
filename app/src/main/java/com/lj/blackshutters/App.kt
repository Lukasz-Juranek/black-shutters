package com.lj.blackshutters

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/** Pages that cover the tabs; Back returns to the tabs. */
sealed interface Page {
    data class ShutterDetail(val id: String) : Page
    data class ZoneEdit(val id: String?) : Page
    data class TimerEdit(val id: String?) : Page
    data object Settings : Page
    data object Activity : Page
}

@Composable
fun App() {
    val ctx = LocalContext.current
    var tab by remember { mutableIntStateOf(Prefs.tab(ctx)) }
    var page by remember { mutableStateOf<Page?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    // First start: nothing to connect to yet, so go straight to the settings.
    LaunchedEffect(Unit) { if (Prefs.server(ctx).host.isBlank()) page = Page.Settings }

    BackHandler(enabled = page != null) { page = null }

    Box(Modifier.fillMaxSize().background(Color.Black).systemBarsPadding().imePadding()) {
        when (val p = page) {
            is Page.ShutterDetail -> ShutterPage(p.id) { page = null }
            is Page.ZoneEdit -> ZonePage(p.id) { page = null }
            is Page.TimerEdit -> TimerPage(p.id) { page = null }
            Page.Settings -> SettingsPage { page = null }
            Page.Activity -> ActivityPage { page = null }
            null -> Column(Modifier.fillMaxSize()) {
                Header("Black Shutters", statusLine()) {
                    Box {
                        IconButton(onClick = { menuOpen = true }) { Icon(painterResource(R.drawable.ic_more), "Menu") }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(text = { Text("Add shutter") }, onClick = {
                                menuOpen = false
                                Hub.pairing(254)
                            })
                            DropdownMenuItem(text = { Text("Add widget to home screen") }, onClick = {
                                menuOpen = false
                                HomeScreen.addWidget(ctx)
                            })
                            DropdownMenuItem(text = { Text("Add Open all / Close all icons") }, onClick = {
                                menuOpen = false
                                HomeScreen.addIcons(ctx)
                            })
                            Hub.gateway.relays.forEach { r ->
                                DropdownMenuItem(text = { Text("Add ${r.name} icon to home screen") }, onClick = {
                                    menuOpen = false
                                    HomeScreen.addRelayIcon(ctx, r)
                                })
                            }
                            DropdownMenuItem(text = { Text("Activity") }, onClick = { menuOpen = false; page = Page.Activity })
                            DropdownMenuItem(text = { Text("Settings") }, onClick = { menuOpen = false; page = Page.Settings })
                            DropdownMenuItem(
                                text = { Text("Version ${BuildConfig.VERSION_NAME}", color = Dim) },
                                onClick = {}, enabled = false
                            )
                        }
                    }
                }
                TextTabs(listOf("Zones", "Shutters", "Timers"), tab, Modifier.padding(horizontal = 8.dp)) {
                    tab = it
                    Prefs.setTab(ctx, it)
                }
                HorizontalDivider(color = Faint)
                PairingBanner()
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when (tab) {
                        0 -> ZonesTab({ page = Page.ZoneEdit(it) }, { page = Page.ZoneEdit(null) })
                        1 -> ShuttersTab { page = Page.ShutterDetail(it) }
                        else -> TimersTab({ page = Page.TimerEdit(it) }, { page = Page.TimerEdit(null) })
                    }
                }
            }
        }
    }
}

@Composable
private fun statusLine(): String {
    val g = Hub.gateway
    return when (val c = Hub.conn) {
        Conn.Off, Conn.Connecting -> "Connecting…"
        is Conn.Failed -> c.reason
        Conn.Online -> when {
            !Hub.serverOnline -> if (Hub.remote) "Away · the gateway at home is offline" else "Gateway service is not running"
            g.bridge != "online" -> "Zigbee bridge offline · ${g.shutters.size} shutters"
            else -> {
                val offline = g.shutters.count { !it.online }
                "${g.shutters.size} shutters" + if (offline > 0) " · $offline offline" else if (Hub.remote) " · away from home" else " · connected"
            }
        }
    }
}

@Composable
private fun PairingBanner() {
    val g = Hub.gateway
    if (!g.permitJoin) return
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(g.permitJoinEnd) {
        while (true) { now = System.currentTimeMillis(); delay(1000) }
    }
    val left = g.permitJoinEnd?.let { ((it - now) / 1000).coerceAtLeast(0) }
    Row(Modifier.fillMaxWidth().background(Panel).padding(start = 20.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Pairing is open" + (left?.let { " · %d:%02d".format(it / 60, it % 60) } ?: ""), fontSize = 15.sp)
            Text("Hold the button on a new module until its LED blinks fast", fontSize = 12.sp, color = Dim)
        }
        TextButton(onClick = { Hub.pairing(0) }) { Text("Stop") }
    }
}

@Composable
private fun ShuttersTab(onOpen: (String) -> Unit) {
    val shutters = Hub.gateway.shutters
    val online = Hub.conn == Conn.Online
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            BigButtons(
                "Open all" to { Hub.open(Target.All) },
                "Stop" to { Hub.stop(Target.All) },
                "Close all" to { Hub.close(Target.All) },
                enabled = online,
            )
        }
        item { RelayButtons() }
        if (shutters.isEmpty()) {
            item {
                Empty(if (online) "No shutters yet.\nUse ⋮ → Add shutter to pair a module." else "Not connected to the gateway.")
            }
        }
        items(shutters, key = { it.id }) { s -> ShutterRow(s, onOpen) }
    }
}

@Composable
private fun ShutterRow(s: Shutter, onOpen: (String) -> Unit) {
    val t = Target.shutter(s.id)
    Column(Modifier.fillMaxWidth().clickable { onOpen(s.id) }) {
        Row(Modifier.padding(start = 20.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(s.name, fontSize = 16.sp, color = if (s.online) Color.White else Dim)
                Text(shutterStatus(s), fontSize = 12.sp, color = Dim)
            }
            MoveButtons({ Hub.open(t) }, { Hub.stop(t) }, { Hub.close(t) }, enabled = s.online)
        }
        PositionBar(s.position, Modifier.padding(horizontal = 20.dp))
    }
}

@Composable
fun ActivityPage(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Header("Activity", "Last actions on the gateway", onBack)
        HorizontalDivider(color = Faint)
        val log = Hub.log
        LazyColumn(Modifier.fillMaxSize()) {
            if (log.isEmpty()) item { Empty("Nothing yet") }
            items(log) { e ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
                    Text(logTime(e.time), Modifier.width(84.dp), fontSize = 13.sp, color = Dim)
                    Spacer(Modifier.width(8.dp))
                    Text(e.text, fontSize = 14.sp)
                }
            }
        }
    }
}
