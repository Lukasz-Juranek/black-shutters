package com.lj.blackshutters

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ShutterPage(id: String, onBack: () -> Unit) {
    val s = Hub.gateway.shutters.firstOrNull { it.id == id }
    if (s == null) {
        Column(Modifier.fillMaxSize()) {
            Header("Shutter", null, onBack)
            Empty("This shutter is no longer on the network.")
        }
        return
    }
    val t = Target.shutter(s.id)
    val config = Hub.config
    var dragging by remember { mutableStateOf(false) }
    var slider by remember { mutableFloatStateOf((s.position ?: 0).toFloat()) }
    if (!dragging) slider = (s.position ?: 0).toFloat()
    var renaming by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Header(s.name, listOf(s.model, s.lqi?.let { "signal $it/255" }).filterNotNull().joinToString(" · "), onBack)
        HorizontalDivider(color = Faint)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Text(
                if (dragging) "${slider.toInt()}%" else shutterStatus(s),
                Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 4.dp),
                fontSize = 34.sp, fontWeight = FontWeight.Bold, textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Text("0% = closed, 100% = open", Modifier.fillMaxWidth(), fontSize = 12.sp, color = Dim,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Slider(
                value = slider,
                onValueChange = { dragging = true; slider = it },
                onValueChangeFinished = { dragging = false; Hub.position(t, slider.toInt()) },
                valueRange = 0f..100f,
                enabled = s.online,
                colors = sliderColors(),
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf(0, 25, 50, 75, 100).forEach { p ->
                    TextButton(onClick = { Hub.position(t, p) }, enabled = s.online) { Text("$p%") }
                }
            }
            BigButtons("Open" to { Hub.open(t) }, "Stop" to { Hub.stop(t) }, "Close" to { Hub.close(t) }, enabled = s.online)

            if (Hub.remote) {
                Empty("Zones and setup can be changed at home.")
                return@Column
            }

            if (config != null && config.zones.isNotEmpty()) {
                SectionTitle("Zones")
                config.zones.forEach { z ->
                    CheckRow(z.name, checked = s.id in z.shutters) { on ->
                        Hub.update { c ->
                            c.copy(zones = c.zones.map {
                                if (it.id != z.id) it
                                else it.copy(shutters = if (on) (it.shutters + s.id).distinct() else it.shutters - s.id)
                            })
                        }
                    }
                }
            }

            SectionTitle("Setup")
            ClickRow("Rename", s.name) { renaming = true }
            SwitchRow("Reverse direction", "Turn on if Open moves the shutter down", s.reversed) {
                Hub.setting(s.id, "motor_reversal", if (it) "ON" else "OFF")
            }
            SwitchRow(
                "Calibration",
                "Turn on, run the shutter fully up and then fully down with the buttons, then turn off. Makes % accurate.",
                s.calibration
            ) { Hub.setting(s.id, "calibration", if (it) "ON" else "OFF") }
            ClickRow("Remove from network", "Factory-reset the module afterwards to pair it again", Color(0xFFFF6B6B)) {
                removing = true
            }
        }
    }

    if (renaming) {
        var name by remember { mutableStateOf(s.name) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            containerColor = Panel,
            title = { Text("Rename") },
            text = {
                Column {
                    Field("Name", name, { name = it.replace("/", "") }, Modifier.padding(0.dp))
                    Text("Short names work best, e.g. living_left", fontSize = 12.sp, color = Dim,
                        modifier = Modifier.padding(start = 16.dp, top = 4.dp))
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = { renaming = false; Hub.rename(s.id, name.trim()) }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renaming = false }) { Text("Cancel") } }
        )
    }

    if (removing) {
        AlertDialog(
            onDismissRequest = { removing = false },
            containerColor = Panel,
            title = { Text("Remove ${s.name}?") },
            text = { Text("It leaves the Zigbee network and all zones. Timers that use it stop moving it.", color = Dim) },
            confirmButton = {
                TextButton(onClick = { removing = false; Hub.remove(s.id); onBack() }) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { removing = false }) { Text("Cancel") } }
        )
    }
}

