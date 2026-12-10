package com.lj.blackshutters

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun TimersTab(onOpen: (String) -> Unit, onNew: () -> Unit) {
    val config = Hub.config
    val info = Hub.info
    val online = Hub.conn == Conn.Online
    LazyColumn(Modifier.fillMaxSize()) {
        if (Hub.remote) {
            item { Empty("Timers run on the gateway as usual.\nYou can see and change them at home.") }
            return@LazyColumn
        }
        if (config == null) {
            item { Empty(if (online) "Loading…" else "Not connected to the gateway.") }
            return@LazyColumn
        }
        item {
            SwitchRow("Pause all timers", "Nothing moves on its own until you turn this off", config.paused) { on ->
                Hub.update { it.copy(paused = on) }
            }
            SwitchRow(
                "Holiday mode",
                "Timers run up to ±${config.holidayMinutes} min off, so the house looks lived in",
                config.holiday
            ) { on -> Hub.update { it.copy(holiday = on) } }
            if (config.lat == null || config.lon == null) {
                Text("Set your location in Settings to use sunrise and sunset timers",
                    Modifier.padding(horizontal = 20.dp, vertical = 8.dp), fontSize = 12.sp, color = Dim)
            } else if (info.sunrise != null) {
                Text("Today: sunrise ${info.sunrise} · sunset ${info.sunset}",
                    Modifier.padding(horizontal = 20.dp, vertical = 8.dp), fontSize = 12.sp, color = Dim)
            }
            HorizontalDivider(color = Faint, modifier = Modifier.padding(top = 4.dp))
        }
        if (config.schedules.isEmpty()) {
            item { Empty("No timers yet.\nOpen in the morning, close at sunset, every day or only on some days.") }
        }
        items(config.schedules, key = { it.id }) { s ->
            val next = if (s.enabled && !config.paused) nextLabel(info.next[s.id]) else null
            Row(
                Modifier.fillMaxWidth().clickable { onOpen(s.id) }.padding(start = 20.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(whenLabel(s), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = if (s.enabled) Color.White else Dim)
                    Text(
                        listOf(s.name.takeIf { it.isNotBlank() }, daysLabel(s.days), actionLabel(s),
                            targetLabel(s.target, config, Hub.gateway.shutters)).filterNotNull().joinToString(" · "),
                        fontSize = 13.sp, color = Dim
                    )
                    if (next != null) Text("Next: $next", fontSize = 12.sp, color = Dim)
                }
                Switch(
                    checked = s.enabled,
                    onCheckedChange = { on -> Hub.update { c -> c.copy(schedules = c.schedules.map { if (it.id == s.id) it.copy(enabled = on) else it }) } },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.Black, checkedTrackColor = Color.White, checkedBorderColor = Color.White,
                        uncheckedThumbColor = Dim, uncheckedTrackColor = Color.Black, uncheckedBorderColor = Dim,
                    )
                )
            }
        }
        item {
            Row(Modifier.fillMaxWidth().clickable(enabled = online, onClick = onNew).padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_add), null, Modifier.size(20.dp), tint = Dim)
                Spacer(Modifier.width(12.dp))
                Text("New timer", color = Dim)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimerPage(id: String?, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val config = Hub.config ?: return onBack()
    val existing = config.schedules.firstOrNull { it.id == id }
    var s by remember { mutableStateOf(existing ?: Schedule()) }
    var picking by remember { mutableStateOf(false) }
    var targetMenu by remember { mutableStateOf(false) }
    val shutters = Hub.gateway.shutters

    fun save() {
        Hub.update { c ->
            c.copy(schedules = if (existing == null) c.schedules + s else c.schedules.map { if (it.id == s.id) s else it })
        }
        onBack()
    }

    Column(Modifier.fillMaxSize()) {
        Header(if (existing == null) "New timer" else "Edit timer", null, onBack) {
            TextButton(enabled = s.days.isNotEmpty(), onClick = ::save) { Text("Save") }
        }
        HorizontalDivider(color = Faint)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Field("Name (optional)", s.name, { s = s.copy(name = it) }, Modifier.padding(top = 8.dp))

            SectionTitle("When")
            TextTabs(listOf("Time", "Sunrise", "Sunset"), listOf("time", "sunrise", "sunset").indexOf(s.trigger).coerceAtLeast(0),
                Modifier.padding(horizontal = 8.dp)) { s = s.copy(trigger = listOf("time", "sunrise", "sunset")[it]) }
            if (s.trigger == "time") {
                Text(s.time, Modifier.fillMaxWidth().clickable { picking = true }.padding(horizontal = 20.dp, vertical = 8.dp),
                    fontSize = 44.sp, fontWeight = FontWeight.Bold)
                Text("Tap the time to change it", Modifier.padding(horizontal = 20.dp), fontSize = 12.sp, color = Dim)
            } else {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { s = s.copy(offset = (s.offset - 5).coerceAtLeast(-240)) }) { Text("−5", fontSize = 18.sp) }
                    Text(
                        when {
                            s.offset == 0 -> "At ${s.trigger}"
                            s.offset > 0 -> "${s.offset} min after ${s.trigger}"
                            else -> "${-s.offset} min before ${s.trigger}"
                        },
                        Modifier.weight(1f), fontSize = 18.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    TextButton(onClick = { s = s.copy(offset = (s.offset + 5).coerceAtMost(240)) }) { Text("+5", fontSize = 18.sp) }
                }
                val today = if (s.trigger == "sunrise") Hub.info.sunrise else Hub.info.sunset
                if (today != null) Text("Today's ${s.trigger} is at $today", Modifier.padding(horizontal = 20.dp), fontSize = 12.sp, color = Dim)
            }

            SectionTitle("Days")
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                DayLetters.forEachIndexed { i, letter ->
                    val on = i in s.days
                    Box(
                        Modifier.size(40.dp).background(if (on) Color.White else Color.Black, CircleShape)
                            .border(1.dp, if (on) Color.White else Faint, CircleShape)
                            .clickable { s = s.copy(days = if (on) s.days - i else (s.days + i).sorted()) },
                        contentAlignment = Alignment.Center
                    ) { Text(letter, color = if (on) Color.Black else Dim, fontWeight = FontWeight.Bold) }
                }
            }
            Row(Modifier.padding(horizontal = 8.dp)) {
                TextButton(onClick = { s = s.copy(days = (0..6).toList()) }) { Text("Every day") }
                TextButton(onClick = { s = s.copy(days = (0..4).toList()) }) { Text("Mon–Fri") }
                TextButton(onClick = { s = s.copy(days = listOf(5, 6)) }) { Text("Weekends") }
            }

            SectionTitle("Do")
            TextTabs(listOf("Open", "Close", "Position"), listOf("open", "close", "position").indexOf(s.action).coerceAtLeast(0),
                Modifier.padding(horizontal = 8.dp)) { s = s.copy(action = listOf("open", "close", "position")[it]) }
            if (s.action == "position") {
                Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Slider(s.position.toFloat(), { s = s.copy(position = it.toInt()) }, Modifier.weight(1f),
                        valueRange = 0f..100f, colors = sliderColors())
                    Text("${s.position}%", Modifier.width(56.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                }
            }

            SectionTitle("Shutters")
            Box {
                ClickRow(targetLabel(s.target, config, shutters), "Tap to change") { targetMenu = true }
                DropdownMenu(expanded = targetMenu, onDismissRequest = { targetMenu = false }) {
                    DropdownMenuItem(text = { Text("All shutters") }, onClick = { targetMenu = false; s = s.copy(target = Target.All) })
                    config.zones.forEach { z ->
                        DropdownMenuItem(text = { Text("Zone: ${z.name}") }, onClick = { targetMenu = false; s = s.copy(target = Target.zone(z.id)) })
                    }
                    shutters.forEach { sh ->
                        DropdownMenuItem(text = { Text(sh.name, color = Dim) }, onClick = { targetMenu = false; s = s.copy(target = Target.shutter(sh.id)) })
                    }
                }
            }

            if (existing != null) {
                SectionTitle("More")
                ClickRow("Run now", "Do this timer's action once, right now") {
                    Hub.runNow(existing.id)
                    toast(ctx, "Sent")
                }
                ClickRow("Delete timer", null, Color(0xFFFF6B6B)) {
                    Hub.update { c -> c.copy(schedules = c.schedules.filter { it.id != existing.id }) }
                    onBack()
                }
            }
            Spacer(Modifier.size(24.dp))
        }
    }

    if (picking) {
        val (h, m) = s.time.split(":").map { it.toIntOrNull() ?: 0 }.let { (it.getOrElse(0) { 7 }) to (it.getOrElse(1) { 0 }) }
        val state = rememberTimePickerState(initialHour = h, initialMinute = m, is24Hour = true)
        AlertDialog(
            onDismissRequest = { picking = false },
            containerColor = Panel,
            text = {
                TimePicker(
                    state, colors = TimePickerDefaults.colors(
                        clockDialColor = Faint, selectorColor = Color.White, clockDialSelectedContentColor = Color.Black,
                        clockDialUnselectedContentColor = Color.White,
                        timeSelectorSelectedContainerColor = Color.White, timeSelectorSelectedContentColor = Color.Black,
                        timeSelectorUnselectedContainerColor = Faint, timeSelectorUnselectedContentColor = Color.White,
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    picking = false
                    s = s.copy(time = "%02d:%02d".format(state.hour, state.minute))
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("Cancel") } }
        )
    }
}

