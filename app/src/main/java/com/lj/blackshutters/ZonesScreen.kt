package com.lj.blackshutters

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.UUID

@Composable
fun ZonesTab(onOpen: (String) -> Unit, onNew: () -> Unit) {
    val config = Hub.config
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
        if (config == null) {
            item { Empty(if (online) "Loading…" else "Not connected to the gateway.") }
            return@LazyColumn
        }
        if (config.zones.isEmpty()) {
            item { Empty("Zones group shutters, e.g. Ground floor, Bedrooms or South side.\nMove a whole zone with one tap.") }
        }
        items(config.zones, key = { it.id }) { z ->
            val members = shutters.filter { it.id in z.shutters }
            val known = members.mapNotNull { it.position }
            val t = Target.zone(z.id)
            Column(Modifier.fillMaxWidth().clickable { onOpen(z.id) }) {
                Row(Modifier.padding(start = 20.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(z.name, fontSize = 16.sp)
                        Text(
                            "${members.size} shutters" + if (known.isNotEmpty()) " · ${known.average().toInt()}% open on average" else "",
                            fontSize = 12.sp, color = Dim
                        )
                    }
                    MoveButtons({ Hub.open(t) }, { Hub.stop(t) }, { Hub.close(t) }, enabled = online && members.isNotEmpty())
                }
                PositionBar(if (known.isEmpty()) null else known.average().toInt(), Modifier.padding(horizontal = 20.dp))
            }
        }
        item {
            Row(Modifier.fillMaxWidth().clickable(enabled = online, onClick = onNew).padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_add), null, Modifier.size(20.dp), tint = Dim)
                Spacer(Modifier.width(12.dp))
                Text("New zone", color = Dim)
            }
        }
    }
}

@Composable
fun ZonePage(id: String?, onBack: () -> Unit) {
    val config = Hub.config ?: return onBack()
    val existing = config.zones.firstOrNull { it.id == id }
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var members by remember { mutableStateOf(existing?.shutters?.toSet() ?: emptySet()) }
    val shutters = Hub.gateway.shutters

    fun save() {
        val zone = Zone(existing?.id ?: UUID.randomUUID().toString().take(8), name.trim(), shutters.map { it.id }.filter { it in members })
        Hub.update { c ->
            c.copy(zones = if (existing == null) c.zones + zone else c.zones.map { if (it.id == zone.id) zone else it })
        }
        onBack()
    }

    Column(Modifier.fillMaxSize()) {
        Header(if (existing == null) "New zone" else "Edit zone", "${members.size} shutters selected", onBack) {
            TextButton(enabled = name.isNotBlank(), onClick = ::save) { Text("Save") }
        }
        HorizontalDivider(color = Faint)
        LazyColumn(Modifier.fillMaxSize()) {
            item { Field("Zone name", name, { name = it }, Modifier.padding(top = 8.dp)) }
            item { SectionTitle("Shutters in this zone") }
            if (shutters.isEmpty()) item { Empty("No shutters paired yet.") }
            items(shutters, key = { it.id }) { s ->
                CheckRow(s.name, shutterStatus(s), s.id in members) { on -> members = if (on) members + s.id else members - s.id }
            }
            if (existing != null) {
                item {
                    ClickRow("Delete zone", "Timers that use it stop moving anything", androidx.compose.ui.graphics.Color(0xFFFF6B6B)) {
                        Hub.update { c -> c.copy(zones = c.zones.filter { it.id != existing.id }) }
                        onBack()
                    }
                }
            }
        }
    }
}
