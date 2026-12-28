package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import com.example.data.MessagePresetCategory
import com.example.ui.components.HoldToConfirmButton
import com.example.ui.components.ToggleSquash
import com.example.ui.theme.CormorantGaramondFamily
import com.example.ui.theme.LocalAreeThemeSpec
import java.util.UUID

@Composable
fun PresetsScreen(
    presets: List<MessagePresetCategory>,
    onSaveCategory: (MessagePresetCategory) -> Unit,
    onDeleteCategory: (String) -> Unit,
    onExportJson: () -> String,
    onImportJson: (String) -> Result<Int>,
    onToast: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val spec = LocalAreeThemeSpec.current

    var editingCategory by remember { mutableStateOf<MessagePresetCategory?>(null) }
    var editingMessage by remember { mutableStateOf<Triple<MessagePresetCategory, Int, String>?>(null) }
    var addingMessageFor by remember { mutableStateOf<MessagePresetCategory?>(null) }
    var previewText by remember { mutableStateOf<Pair<String, String>?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(onExportJson().toByteArray(Charsets.UTF_8))
                }
            }.onSuccess { onToast("Message presets exported") }
                .onFailure { onToast("Export failed") }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) } ?: ""
            }.onSuccess { raw ->
                onImportJson(raw)
                    .onSuccess { count -> onToast("Imported $count preset categories") }
                    .onFailure { onToast("Invalid preset file") }
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    Text("Message Presets", style = MaterialTheme.typography.headlineSmall)
                }
                IconButton(onClick = {
                    editingCategory = MessagePresetCategory(id = UUID.randomUUID().toString(), name = "")
                }) {
                    Icon(Icons.Outlined.Add, contentDescription = "New preset category", tint = MaterialTheme.colorScheme.primary)
                }
            }
            Text(
                "Create caring, playful, nakhreeli messages or respectful prayer reminders that rotate automatically.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 6.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { exportLauncher.launch("aree_presets_backup.json") },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.Download, null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Export JSON")
                }
                OutlinedButton(
                    onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.Upload, null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Import JSON")
                }
            }
        }

        items(presets, key = { it.id }) { cat ->
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.92f),
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, spec.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cat.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${cat.messages.size} messages · ${if (cat.respectful) "Respectful tone" else "Affectionate tone"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        ToggleSquash(
                            checked = cat.rotationEnabled,
                            onCheckedChange = { onSaveCategory(cat.copy(rotationEnabled = it)) }
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { addingMessageFor = cat }) {
                            Icon(Icons.Outlined.Add, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("Message")
                        }
                        if (cat.messages.isNotEmpty()) {
                            OutlinedButton(onClick = {
                                previewText = cat.name to cat.messages.random()
                            }) {
                                Icon(Icons.Outlined.Shuffle, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(4.dp))
                                Text("Preview")
                            }
                        }
                        IconButton(onClick = { editingCategory = cat }) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Edit category")
                        }
                    }

                    cat.messages.forEachIndexed { idx, msg ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { editingMessage = Triple(cat, idx, msg) }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "Edit message", modifier = Modifier.size(16.dp))
                                }
                                IconButton(onClick = {
                                    val updated = cat.messages.toMutableList().apply { removeAt(idx) }
                                    onSaveCategory(cat.copy(messages = updated))
                                }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete message", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(96.dp)) }
    }

    editingCategory?.let { cat ->
        var name by remember { mutableStateOf(cat.name) }
        var respectful by remember { mutableStateOf(cat.respectful) }
        val exists = presets.any { it.id == cat.id }
        AlertDialog(
            onDismissRequest = { editingCategory = null },
            title = { Text(if (exists) "Edit Category" else "New Preset Category") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Category name") }, singleLine = true)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Respectful religious tone")
                        ToggleSquash(checked = respectful, onCheckedChange = { respectful = it })
                    }
                    if (exists) {
                        HoldToConfirmButton(
                            label = "Hold to delete category",
                            onConfirmed = {
                                onDeleteCategory(cat.id)
                                editingCategory = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            dismissButton = { TextButton(onClick = { editingCategory = null }) { Text("Cancel") } },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) onSaveCategory(cat.copy(name = name.trim(), respectful = respectful))
                    editingCategory = null
                }) { Text("Save") }
            }
        )
    }

    addingMessageFor?.let { cat ->
        var text by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { addingMessageFor = null },
            title = { Text("Add to ${cat.name}") },
            text = {
                OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text("Notification message") }, minLines = 2)
            },
            dismissButton = { TextButton(onClick = { addingMessageFor = null }) { Text("Cancel") } },
            confirmButton = {
                TextButton(onClick = {
                    if (text.isNotBlank()) onSaveCategory(cat.copy(messages = cat.messages + text.trim()))
                    addingMessageFor = null
                }) { Text("Add") }
            }
        )
    }

    editingMessage?.let { (cat, idx, oldText) ->
        var text by remember { mutableStateOf(oldText) }
        AlertDialog(
            onDismissRequest = { editingMessage = null },
            title = { Text("Edit Message") },
            text = {
                OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text("Message") }, minLines = 2)
            },
            dismissButton = { TextButton(onClick = { editingMessage = null }) { Text("Cancel") } },
            confirmButton = {
                TextButton(onClick = {
                    if (text.isNotBlank()) {
                        val list = cat.messages.toMutableList()
                        list[idx] = text.trim()
                        onSaveCategory(cat.copy(messages = list))
                    }
                    editingMessage = null
                }) { Text("Save") }
            }
        )
    }

    previewText?.let { (title, body) ->
        AlertDialog(
            onDismissRequest = { previewText = null },
            title = { Text("Preview · $title") },
            text = {
                Text(
                    body,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = CormorantGaramondFamily,
                        fontStyle = FontStyle.Italic
                    )
                )
            },
            confirmButton = { TextButton(onClick = { previewText = null }) { Text("Close") } }
        )
    }
}
