package com.lj.blackshutters

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Dim = Color(0xFF7A7A7A)
val Faint = Color(0xFF2A2A2A)
val Panel = Color(0xFF111111)

@Composable
fun ShuttersTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color.White, onPrimary = Color.Black,
            primaryContainer = Faint, onPrimaryContainer = Color.White,
            secondaryContainer = Faint, onSecondaryContainer = Color.White,
            tertiaryContainer = Color.White, onTertiaryContainer = Color.Black,
            background = Color.Black, onBackground = Color.White,
            surface = Color.Black, onSurface = Color.White,
            surfaceVariant = Panel, onSurfaceVariant = Dim,
            surfaceContainer = Panel, surfaceContainerHigh = Panel, surfaceContainerHighest = Panel,
            outline = Dim, outlineVariant = Faint,
        ),
    ) {
        // Text and icons without an explicit colour default to this; otherwise they'd be black on black.
        CompositionLocalProvider(LocalContentColor provides Color.White, content = content)
    }
}

fun toast(c: Context, text: String) = Toast.makeText(c, text, Toast.LENGTH_SHORT).show()

@Composable
fun sliderColors() = SliderDefaults.colors(
    thumbColor = Color.White, activeTrackColor = Color.White, inactiveTrackColor = Faint,
    activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent,
)

@Composable
fun Header(title: String, subtitle: String? = null, onBack: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_back), "Back") }
        } else {
            Spacer(Modifier.width(16.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) {
                Text(subtitle, fontSize = 12.sp, color = Dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        actions()
    }
}

/** A row of text tabs, styled like the sort switcher in Black Files. */
@Composable
fun TextTabs(labels: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        labels.forEachIndexed { i, label ->
            val active = i == selected
            Text(
                label,
                Modifier.clip(RoundedCornerShape(8.dp)).clickable { onSelect(i) }.padding(horizontal = 12.dp, vertical = 8.dp),
                fontSize = 15.sp,
                color = if (active) Color.White else Dim,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
            )
        }
    }
}

@Composable
fun MoveButtons(onUp: () -> Unit, onStop: () -> Unit, onDown: () -> Unit, enabled: Boolean = true) {
    Row {
        IconButton(onClick = onUp, enabled = enabled) { Icon(painterResource(R.drawable.ic_up), "Open") }
        IconButton(onClick = onStop, enabled = enabled) { Icon(painterResource(R.drawable.ic_stop), "Stop") }
        IconButton(onClick = onDown, enabled = enabled) { Icon(painterResource(R.drawable.ic_down), "Close") }
    }
}

/** Thin line showing how far open a shutter is. */
@Composable
fun PositionBar(position: Int?, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(2.dp).background(Faint)) {
        if (position != null && position > 0) {
            Box(Modifier.fillMaxWidth(position.coerceIn(0, 100) / 100f).height(2.dp).background(Color.White))
        }
    }
}

@Composable
fun BigButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(14.dp)).background(Panel)
            .clickable(enabled = enabled, onClick = onClick).padding(vertical = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 16.sp, color = if (enabled) Color.White else Dim, textAlign = TextAlign.Center)
    }
}

@Composable
fun BigButtons(vararg buttons: Pair<String, () -> Unit>, enabled: Boolean = true) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        buttons.forEach { (label, action) -> BigButton(label, Modifier.weight(1f), enabled, action) }
    }
}

/** One button per relay (e.g. the gate); a tap sends one pulse. Nothing is shown when there are none. */
@Composable
fun RelayButtons() {
    val relays = Hub.gateway.relays
    if (relays.isEmpty()) return
    val online = Hub.conn == Conn.Online
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        relays.forEach { r -> BigButton(r.name, Modifier.weight(1f), online && r.online) { Hub.trigger(r) } }
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(text.uppercase(), Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 6.dp),
        fontSize = 12.sp, color = Dim, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
}

@Composable
fun SwitchRow(title: String, subtitle: String? = null, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(enabled = enabled) { onChange(!checked) }.padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, color = if (enabled) Color.White else Dim)
            if (subtitle != null) Text(subtitle, fontSize = 12.sp, color = Dim)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked, onCheckedChange = onChange, enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.Black, checkedTrackColor = Color.White, checkedBorderColor = Color.White,
                uncheckedThumbColor = Dim, uncheckedTrackColor = Color.Black, uncheckedBorderColor = Dim,
            )
        )
    }
}

@Composable
fun CheckRow(title: String, subtitle: String? = null, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked, onCheckedChange = onChange,
            colors = CheckboxDefaults.colors(checkedColor = Color.White, checkmarkColor = Color.Black, uncheckedColor = Dim)
        )
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp)
            if (subtitle != null) Text(subtitle, fontSize = 12.sp, color = Dim)
        }
    }
}

@Composable
fun ClickRow(title: String, subtitle: String? = null, color: Color = Color.White, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 12.dp)) {
        Text(title, fontSize = 16.sp, color = color)
        if (subtitle != null) Text(subtitle, fontSize = 12.sp, color = Dim)
    }
}

@Composable
fun Field(
    label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier,
    keyboard: KeyboardType = KeyboardType.Text, password: Boolean = false,
) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) }, singleLine = true,
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Color.White, unfocusedBorderColor = Faint, cursorColor = Color.White,
            focusedLabelColor = Color.White, unfocusedLabelColor = Dim,
        )
    )
}

@Composable
fun Empty(text: String) {
    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, color = Dim, textAlign = TextAlign.Center)
    }
}
