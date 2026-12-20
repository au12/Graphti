package com.au12.graphti.desk

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.au12.graphti.core.CalcFiles
import com.au12.graphti.core.CalcVar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuideSheet(guide: Guide, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    var open by remember { mutableStateOf<String?>(null) }
    val results = remember(query) { guide.search(query) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            Text("Guidebook", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(query, { query = it }, label = { Text("Find a command") }, singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            if (results.isEmpty()) Text("Nothing matches. Try part of the name, or what it does.", style = MaterialTheme.typography.bodyMedium)
            LazyColumn(Modifier.heightIn(max = 560.dp)) {
                items(results, key = { it.name }) { e ->
                    Column(Modifier.fillMaxWidth().clickable { open = if (open == e.name) null else e.name }.padding(vertical = 10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(e.name, style = MaterialTheme.typography.titleMedium, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f))
                            Text(e.category, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(e.does, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = if (open == e.name) 6 else 1)
                        if (open == e.name) {
                            Spacer(Modifier.height(8.dp))
                            Text(e.syntax, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(4.dp))
                            Text("Where: ${e.where}", style = MaterialTheme.typography.bodyMedium)
                            if (e.example.isNotEmpty()) Text("Example: ${e.example}", style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace)
                        }
                    }
                    HorizontalDivider()
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** The folder on the desk: send files in, and share the calculator's variables out. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilesSheet(
    vars: List<CalcVar>?,
    loading: Boolean,
    onSendFile: () -> Unit,
    onSendCsv: () -> Unit,
    onShareVar: (CalcVar) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            Text("Files", style = MaterialTheme.typography.titleLarge)
            Text("Programs, lists and other calculator files go in as if sent over the link cable. Leave the calculator on the home screen while it receives.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onSendFile, modifier = Modifier.weight(1f).height(48.dp)) { Text("Send a file") }
                OutlinedButton(onClick = onSendCsv, modifier = Modifier.weight(1f).height(48.dp)) { Text("CSV to lists") }
            }
            Spacer(Modifier.height(16.dp))
            Text("On the calculator", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            when {
                loading -> Text("Reading…", style = MaterialTheme.typography.bodyMedium)
                vars == null -> Text("Graphti can't read the calculator's memory right now. With the key-test demo there is nothing to read.", style = MaterialTheme.typography.bodyMedium)
                vars.isEmpty() -> Text("No variables.", style = MaterialTheme.typography.bodyMedium)
                else -> LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(vars, key = { "${it.index}-${it.name}" }) { v ->
                        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable { onShareVar(v) }, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(v.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                Text("${v.kind} · ${v.size} bytes${if (v.archived) " · archived" else ""}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text("Share", color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}

/** Shown after picking a CSV: which list each column goes to. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CsvDialog(csv: CalcFiles.Csv, onSend: (List<Pair<Int, List<Double>>>) -> Unit, onDismiss: () -> Unit) {
    val target = remember { mutableStateListOf<Int>().apply { csv.columns.indices.forEach { add(if (it < 6) it + 1 else 0) } } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("CSV to lists") },
        text = {
            Column {
                if (csv.columns.isEmpty()) { Text("There are no numbers in that file."); return@Column }
                Text("${csv.columns.size} column${if (csv.columns.size == 1) "" else "s"} of numbers. Sending replaces what's in those lists.", style = MaterialTheme.typography.bodyMedium)
                if (csv.skippedCells > 0) Text("${csv.skippedCells} cell${if (csv.skippedCells == 1) " isn't a number and is" else "s aren't numbers and are"} left out.", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                csv.columns.forEachIndexed { i, col ->
                    val title = csv.headings.getOrNull(i)?.takeIf { it.isNotBlank() } ?: "Column ${i + 1}"
                    Text("$title · ${col.size} numbers${if (col.size > 999) " (first 999)" else ""}", style = MaterialTheme.typography.bodyMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (l in 0..6) FilterChip(selected = target[i] == l, onClick = { target[i] = l }, label = { Text(if (l == 0) "skip" else "L$l") })
                    }
                    Spacer(Modifier.height(4.dp))
                }
            }
        },
        confirmButton = {
            val picks = csv.columns.indices.filter { target[it] != 0 }
            val clash = picks.map { target[it] }.let { it.size != it.toSet().size }
            TextButton(enabled = picks.isNotEmpty() && !clash, onClick = { onSend(picks.map { target[it] to csv.columns[it].take(999) }) }) { Text(if (clash) "Two columns, one list" else "Send") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
