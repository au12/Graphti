package com.au12.graphti.desk

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.au12.graphti.core.KeyScript
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val stamp = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())

@Composable
fun TapeEntryDialog(entry: TapeEntry, onShare: () -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stamp.format(Date(entry.time))) },
        text = {
            Column(Modifier.fillMaxWidth().background(Paper).padding(10.dp)) {
                ShotImage(entry.shot, 0 until ScreenShot.H, Ink, Modifier.fillMaxWidth())
            }
        },
        confirmButton = { TextButton(onClick = onShare) { Text("Share") } },
        dismissButton = { TextButton(onClick = onDelete) { Text("Remove from tape") } },
    )
}

@Composable
fun NoteDialog(note: SavedCalc, onRestore: () -> Unit, onRename: (String) -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(note.name) }
    var confirmDelete by remember { mutableStateOf(false) }
    if (confirmDelete) {
        Confirm("Throw away this note?", "The saved calculator \"${note.name.ifEmpty { "Untitled" }}\" is deleted. This can't be undone.", "Throw away", onDelete) { confirmDelete = false }
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sticky note") },
        text = {
            Column {
                note.shot?.let { ShotImage(it, 0 until ScreenShot.H, Color(0xFF1F251B), Modifier.fillMaxWidth().background(Color(0xFFB7C2A8)).padding(6.dp)) }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(name, { name = it.take(40) }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(4.dp))
                Text("Saved ${stamp.format(Date(note.time))}", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                Text("Loading it replaces the calculator as it is now. The current one is kept as a rewind point.", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = { if (name != note.name) onRename(name); onRestore() }) { Text("Load it") } },
        dismissButton = {
            Row {
                TextButton(onClick = { confirmDelete = true }) { Text("Throw away") }
                TextButton(onClick = { if (name != note.name) onRename(name); onDismiss() }) { Text("Close") }
            }
        },
    )
}

@Composable
fun AddNoteDialog(onSave: (String, Int) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var color by remember { mutableIntStateOf(0) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Stick a note") },
        text = {
            Column {
                Text("Saves the whole calculator as it is now, so you can come back to it.", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(name, { name = it.take(40) }, label = { Text("Name") }, placeholder = { Text("Stats homework") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    NoteColors.forEachIndexed { i, c ->
                        val selected = i == color
                        Spacer(
                            Modifier.size(44.dp).background(c, CircleShape)
                                .border(if (selected) 3.dp else 0.dp, if (selected) MaterialTheme.colorScheme.primary else Color.Transparent, CircleShape)
                                .clickable { color = i }.semantics { contentDescription = "Note colour ${i + 1}${if (selected) ", chosen" else ""}" },
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(name.trim(), color) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun TypeDialog(onType: (String, Boolean) -> Unit, onDismiss: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    var text by remember { mutableStateOf("") }
    var enter by remember { mutableStateOf(true) }
    val parsed = remember(text) { KeyScript.parse(text) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Type it") },
        text = {
            Column {
                Text("Graphti presses the keys for you, at the calculator's cursor.", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(text, { text = it.take(400) }, label = { Text("Expression") }, placeholder = { Text("sin(30)+√(2)") }, modifier = Modifier.fillMaxWidth())
                if (parsed.unsupported.isNotEmpty()) {
                    Text("Can't type: ${parsed.unsupported.joinToString(" ")}", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                }
                Row(Modifier.fillMaxWidth().clickable { enter = !enter }, verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(enter, { enter = it })
                    Text("Press enter afterwards")
                }
                TextButton(onClick = { clipboard.getText()?.text?.let { text = it.take(400) } }) { Text("Paste") }
                Text("Letters are typed with alpha. Use √( or sqrt(, π or pi, → or ->, ² and ⁻¹.", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(enabled = parsed.keys.isNotEmpty() && parsed.unsupported.isEmpty(), onClick = { onType(text, enter) }) { Text("Type it") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RewindSheet(points: List<SavedCalc>, onPick: (SavedCalc) -> Unit, onDismiss: () -> Unit) {
    var picked by remember { mutableStateOf<SavedCalc?>(null) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            Text("Rewind", style = MaterialTheme.typography.titleLarge)
            Text(
                "Graphti keeps the calculator every so often while you use it, and before every load or reset. The last ${points.size} are here.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            if (points.isEmpty()) Text("Nothing to go back to yet.", style = MaterialTheme.typography.bodyLarge)
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(points, key = { it.id }) { p ->
                    Row(
                        Modifier.fillMaxWidth().clickable { picked = p }.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        p.shot?.let { ShotImage(it, 0 until ScreenShot.H, Color(0xFF1F251B), Modifier.width(108.dp).background(Color(0xFFB7C2A8)).padding(3.dp)) }
                        Spacer(Modifier.width(14.dp))
                        Text(ago(p.time), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
    }
    picked?.let { p ->
        Confirm("Go back to ${ago(p.time)}?", "The calculator as it is now is kept as a rewind point, so you can undo this.", "Go back", { picked = null; onPick(p) }) { picked = null }
    }
}

@Composable
fun Confirm(title: String, body: String, action: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) }, text = { Text(body) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(action) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

fun ago(time: Long, now: Long = System.currentTimeMillis()): String {
    val s = ((now - time) / 1000).coerceAtLeast(0)
    return when {
        s < 60 -> "just now"
        s < 3600 -> "${s / 60} min ago"
        s < 86400 -> "${s / 3600} h ago"
        else -> stamp.format(Date(time))
    }
}
