package com.au12.graphti.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.au12.graphti.BuildConfig
import com.au12.graphti.core.LcdStyle
import com.au12.graphti.core.Machine
import com.au12.graphti.core.Settings
import com.au12.graphti.theme.Theme

/** Shown until a ROM is loaded. */
@Composable
fun Welcome(onImport: () -> Unit, onDemo: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 40.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text("Graphti", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(12.dp))
        Text(
            "Graphti runs your calculator's own software, so it needs a ROM file made from a calculator you own. It works with the TI-83 Plus and TI-84 Plus family (not the colour models).",
            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "The ROM stays on this device. Graphti never downloads or shares one.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(28.dp))
        Button(onClick = onImport, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Import a ROM file") }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onDemo, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Try the key-test demo") }
        Spacer(Modifier.height(16.dp))
        Text(
            "The demo is a small built-in test program, not a calculator. It shows a box for every key and fills it in while you hold the key.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Opened by double-tapping the screen. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MenuSheet(
    themes: List<Theme>,
    settings: Settings,
    machine: Machine?,
    onDismiss: () -> Unit,
    onImport: () -> Unit,
    onReset: () -> Unit,
    onDebugLogChange: (Boolean) -> Unit,
    onShareLog: () -> Unit,
    osStatus: com.au12.graphti.core.OsStatus? = null,
    onSmartSpeedChange: (Boolean) -> Unit = {},
    isBuiltIn: (String) -> Boolean = { true },
    onEditTheme: () -> Unit = {},
    onExportTheme: () -> Unit = {},
    onImportTheme: () -> Unit = {},
    onDeleteTheme: () -> Unit = {},
) {
    var confirmReset by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            Section("Faceplate")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (t in themes) FilterChip(selected = settings.themeId == t.id, onClick = { settings.setTheme(t.id) }, label = { Text(t.name) })
            }
            val current = themes.firstOrNull { it.id == settings.themeId } ?: themes.firstOrNull()
            val builtIn = current == null || isBuiltIn(current.id)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onEditTheme) { Text(if (builtIn) "Copy and edit" else "Edit") }
                TextButton(onClick = onExportTheme) { Text("Export") }
                TextButton(onClick = onImportTheme) { Text("Import") }
                if (!builtIn) TextButton(onClick = { confirmDelete = true }) { Text("Delete") }
            }
            Section("Screen")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (s in LcdStyle.entries) FilterChip(selected = settings.lcdStyle == s, onClick = { settings.setLcd(s) }, label = { Text(s.label) })
            }
            Section("One-handed")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (m in com.au12.graphti.theme.OneHanded.entries) FilterChip(selected = settings.oneHanded == m, onClick = { settings.setOneHandedMode(m) }, label = { Text(m.label) })
            }
            Text("Makes the keys a little smaller and moves them toward one thumb. Upright only.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            SwitchRow("Key haptics", settings.haptics) { settings.setHapticsOn(it) }
            SwitchRow("Smart speed", settings.smartSpeed, onSmartSpeedChange)
            Text("Runs the calculator up to 4 times faster while it is working, so graphs and programs finish sooner. Real speed while it waits for keys.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            SwitchRow("Pan and zoom graphs", settings.graphGestures) { settings.setGraphGesturesOn(it) }
            Text("On the graph screen, drag with one finger to move and pinch to zoom. The calculator's window changes to match.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Section("Calculator")
            Text(
                if (machine == null) "No ROM loaded" else if (machine.demo) "Key-test demo" else "${machine.model}${if (machine.osVersion.isNotEmpty()) ", OS ${machine.osVersion}" else ""}",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (machine != null && !machine.demo) {
                val s = osStatus
                Text(
                    if (s == null) "Status: reading…" else buildString {
                        append("Status: ").append(com.au12.graphti.core.OsMemory.contextName(s.context))
                        s.window?.let { w -> append("\nWindow: X ").append(fmt(w.xmin)).append(" to ").append(fmt(w.xmax)).append(", Y ").append(fmt(w.ymin)).append(" to ").append(fmt(w.ymax)) }
                    },
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text("Graph gestures work only while this says Graph. If it doesn't match the screen you are on, please send the debug log.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            ActionRow("Import a ROM file", onImport)
            if (machine != null) ActionRow("Reset the calculator") { confirmReset = true }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            ActionRow("Show the tips again") { settings.setTipsSeenTo(false) }
            SwitchRow("Debug log", settings.debugLog, onDebugLogChange)
            ActionRow("Send the debug log", onShareLog)
            Spacer(Modifier.height(8.dp))
            Text("Graphti ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this faceplate?") },
            text = { Text("It is removed from this phone. Export it first if you want to keep a copy.") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; onDeleteTheme() }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset the calculator?") },
            text = { Text("This restarts it from the ROM. Anything in its memory that isn't archived is lost.") },
            confirmButton = { TextButton(onClick = { confirmReset = false; onReset() }) { Text("Reset") } },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } },
        )
    }
}

private fun fmt(v: Double): String = if (v == Math.rint(v) && Math.abs(v) < 1e9) v.toLong().toString() else "%.4g".format(v)

@Composable
private fun Section(title: String) {
    Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp))
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().height(52.dp).clickable { onChange(!checked) }, verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun ActionRow(label: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(52.dp).clickable(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

/** Shown once, the first time the calculator appears: the three things nobody would guess. */
@Composable
fun TipsCard(modifier: Modifier = Modifier, onDone: () -> Unit) {
    androidx.compose.material3.Surface(
        modifier.padding(16.dp).fillMaxWidth().widthIn(max = 520.dp),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface, tonalElevation = 6.dp, shadowElevation = 8.dp,
    ) {
        Column(Modifier.padding(20.dp)) {
            Text("Three things to know", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))
            for ((head, body) in listOf(
                "Double-tap the screen" to "for the desk: paper tape of your answers, saved notes, the guidebook, files and settings.",
                "Drag or pinch a graph" to "to pan and zoom it. Lift your fingers and it redraws.",
                "Turn your phone sideways" to "for a two-handed layout with the keys either side of the screen.",
            )) {
                Text(head, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
                Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                androidx.compose.material3.Button(onClick = onDone) { Text("Got it") }
            }
        }
    }
}
