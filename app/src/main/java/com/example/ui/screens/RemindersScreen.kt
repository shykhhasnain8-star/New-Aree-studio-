package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.MessagePresetCategory
import com.example.data.ReminderCategory
import com.example.data.ReminderItem
import com.example.data.RepeatMode
import com.example.ui.components.HoldToConfirmButton
import com.example.ui.components.ToggleSquash
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAreeThemeSpec
import java.util.UUID

private val weekdayLabels = listOf("M", "T", "W", "T", "F", "S", "S")

@Composable
fun RemindersScreen(
    reminders: List<ReminderItem>,
    presets: List<MessagePresetCategory>,
    onSave: (ReminderItem) -> Unit,
    onToggle: (String, Boolean) -> Unit,
    onDelete: (String) -> Unit,
    onOpenPresets: () -> Unit
) {
    val spec = LocalAreeThemeSpec.current
    var selectedCategory by remember { mutableStateOf<ReminderCategory?>(null) }
    var editing by remember { mutableStateOf<ReminderItem?>(null) }

    val filtered = remember(reminders, selectedCategory) {
        if (selectedCategory == null) reminders
        else reminders.filter { it.category == selectedCategory?.name }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Reminders", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onBackground)
                        Text("Manual prayer times & daily routines", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = onOpenPresets, modifier = Modifier.testTag("open_presets_button")) {
                        Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = "Message presets", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text("All (${reminders.size})") }
                    )
                    ReminderCategory.entries.forEach { cat ->
                        val count = reminders.count { it.category == cat.name }
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text("${cat.label} ($count)") }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, spec.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.NotificationsActive, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                            Text("No reminders in this category", style = MaterialTheme.typography.titleMedium)
                            Text("Tap + to create a custom reminder with your exact time & rotating messages.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            } else {
                items(filtered, key = { it.id }) { item ->
                    val presetName = presets.firstOrNull { it.id == item.presetCategoryId }?.name
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.92f),
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, if (item.enabled) spec.cardBorder else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { editing = item }
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "%02d:%02d".format(item.hour, item.minute),
                                        style = MaterialTheme.typography.headlineSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = if (item.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = ReminderCategory.fromString(item.category).label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Text(item.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                                val sub = buildString {
                                    append(RepeatMode.fromString(item.repeatMode).label)
                                    if (!presetName.isNullOrBlank()) append(" · $presetName")
                                    if (item.vibrationEnabled) append(" · Vibrate")
                                }
                                Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (item.description.isNotBlank()) {
                                    Text(item.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f))
                                }
                            }
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                ToggleSquash(checked = item.enabled, onCheckedChange = { onToggle(item.id, it) })
                                IconButton(onClick = { editing = item }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "Edit reminder", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(104.dp)) }
        }

        FloatingActionButton(
            onClick = {
                val cat = selectedCategory ?: ReminderCategory.CUSTOM
                editing = ReminderItem(
                    id = UUID.randomUUID().toString(),
                    category = cat.name,
                    title = "",
                    hour = 8,
                    minute = 0,
                    enabled = true,
                    presetCategoryId = presets.firstOrNull()?.id ?: ""
                )
            },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 92.dp)
                .testTag("add_reminder_fab")
        ) {
            Icon(Icons.Outlined.Add, contentDescription = "Add reminder")
        }
    }

    editing?.let { current ->
        val isExisting = reminders.any { it.id == current.id }
        ReminderEditorDialog(
            initial = current,
            isExisting = isExisting,
            presets = presets,
            onDismiss = { editing = null },
            onSave = {
                onSave(it)
                editing = null
            },
            onDelete = {
                onDelete(current.id)
                editing = null
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderEditorDialog(
    initial: ReminderItem,
    isExisting: Boolean,
    presets: List<MessagePresetCategory>,
    onDismiss: () -> Unit,
    onSave: (ReminderItem) -> Unit,
    onDelete: () -> Unit
) {
    var title by remember { mutableStateOf(initial.title) }
    var description by remember { mutableStateOf(initial.description) }
    var category by remember { mutableStateOf(ReminderCategory.fromString(initial.category)) }
    var repeatMode by remember { mutableStateOf(RepeatMode.fromString(initial.repeatMode)) }
    var mask by remember { mutableIntStateOf(initial.weekdaysMask) }
    var sound by remember { mutableStateOf(initial.soundEnabled) }
    var vibrate by remember { mutableStateOf(initial.vibrationEnabled) }
    var rotate by remember { mutableStateOf(initial.rotateMessages) }
    var presetId by remember { mutableStateOf(initial.presetCategoryId) }
    var customMessage by remember { mutableStateOf(initial.customMessage) }
    val timeState = rememberTimePickerState(initialHour = initial.hour, initialMinute = initial.minute, is24Hour = true)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isExisting) "Edit Reminder" else "New Reminder") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TimePicker(state = timeState)
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (optional)") },
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Category", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ReminderCategory.entries.forEach { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat.label) })
                    }
                }

                Text("Repeat", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RepeatMode.entries.forEach { m ->
                        FilterChip(selected = repeatMode == m, onClick = { repeatMode = m }, label = { Text(m.label) })
                    }
                }

                if (repeatMode == RepeatMode.WEEKDAYS) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        weekdayLabels.forEachIndexed { idx, lbl ->
                            val on = (mask and (1 shl idx)) != 0
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .clickable { mask = if (on) mask and (1 shl idx).inv() else mask or (1 shl idx) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(lbl, style = MaterialTheme.typography.labelLarge, color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                Text("Message Preset", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = presetId.isBlank(), onClick = { presetId = "" }, label = { Text("Custom only") })
                    presets.forEach { p ->
                        FilterChip(selected = presetId == p.id, onClick = { presetId = p.id }, label = { Text(p.name) })
                    }
                }

                OutlinedTextField(
                    value = customMessage,
                    onValueChange = { customMessage = it },
                    label = { Text("Custom notification message") },
                    modifier = Modifier.fillMaxWidth()
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Rotate preset messages", style = MaterialTheme.typography.bodyMedium)
                    ToggleSquash(checked = rotate, onCheckedChange = { rotate = it })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Outlined.NotificationsActive, null, modifier = Modifier.size(18.dp))
                        Text("Sound", style = MaterialTheme.typography.bodyMedium)
                    }
                    ToggleSquash(checked = sound, onCheckedChange = { sound = it })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Outlined.Vibration, null, modifier = Modifier.size(18.dp))
                        Text("Vibration", style = MaterialTheme.typography.bodyMedium)
                    }
                    ToggleSquash(checked = vibrate, onCheckedChange = { vibrate = it })
                }

                if (isExisting) {
                    Spacer(modifier = Modifier.height(6.dp))
                    HoldToConfirmButton(
                        label = "Hold to delete reminder",
                        onConfirmed = onDelete,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    initial.copy(
                        category = category.name,
                        title = title.trim().ifBlank { category.label },
                        description = description.trim(),
                        hour = timeState.hour,
                        minute = timeState.minute,
                        repeatMode = repeatMode.name,
                        weekdaysMask = if (mask == 0) 0b1111111 else mask,
                        soundEnabled = sound,
                        vibrationEnabled = vibrate,
                        presetCategoryId = presetId,
                        customMessage = customMessage.trim(),
                        rotateMessages = rotate,
                        enabled = true
                    )
                )
            }) { Text("Save") }
        }
    )
}
