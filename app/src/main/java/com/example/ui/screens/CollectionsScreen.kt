package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.cloud.findActivity
import com.example.data.CollectionEntry
import com.example.data.EntryKind
import com.example.data.VoiceNoteItem
import com.example.security.VaultCrypto
import com.example.ui.components.HoldToConfirmButton
import com.example.ui.components.LiquidHeartButton
import com.example.ui.components.MagneticButton
import com.example.ui.theme.CormorantGaramondFamily
import com.example.ui.theme.LocalAreeThemeSpec
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@Composable
fun CollectionsScreen(
    entries: List<CollectionEntry>,
    voiceNotes: List<VoiceNoteItem>,
    diaryLockEnabled: Boolean,
    hasPin: Boolean,
    onVerifyPin: (String) -> Boolean,
    onSaveEntry: (CollectionEntry) -> Unit,
    onDeleteEntry: (String) -> Unit,
    onAddVoiceNote: (VoiceNoteItem) -> Unit,
    onDeleteVoiceNote: (VoiceNoteItem) -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val spec = LocalAreeThemeSpec.current

    var selectedTab by remember { mutableStateOf("NOTE") } // NOTE, SHAYARI, QUOTE, DIARY, LETTER, VOICE
    var search by remember { mutableStateOf("") }
    var editingEntry by remember { mutableStateOf<CollectionEntry?>(null) }
    var diaryUnlocked by remember { mutableStateOf(!diaryLockEnabled || !hasPin) }
    var diaryPinInput by remember { mutableStateOf("") }

    // Voice recorder state
    var isRecording by remember { mutableStateOf(false) }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var currentVoiceFile by remember { mutableStateOf<File?>(null) }
    var recordStartMs by remember { mutableStateOf(0L) }
    var voicePlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    val micPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) onToast("Microphone permission is required for voice notes")
    }

    DisposableEffect(selectedTab, diaryLockEnabled) {
        if (selectedTab == "DIARY" && diaryLockEnabled) {
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            try { voicePlayer?.release() } catch (_: Exception) {}
            try { recorder?.release() } catch (_: Exception) {}
        }
    }

    val filtered = remember(entries, selectedTab, search) {
        entries.filter { e ->
            e.kind == selectedTab &&
                (search.isBlank() ||
                    e.title.contains(search, ignoreCase = true) ||
                    e.body.contains(search, ignoreCase = true) ||
                    e.category.contains(search, ignoreCase = true))
        }.sortedWith(compareByDescending<CollectionEntry> { it.pinned }.thenByDescending { it.dateMillis })
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Spacer(modifier = Modifier.height(6.dp))
                Text("Personal Journal", style = MaterialTheme.typography.displaySmall)
                Text("Notes, shayari, quotes, diary, voice notes & letters", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EntryKind.entries.forEach { k ->
                        FilterChip(
                            selected = selectedTab == k.name,
                            onClick = { selectedTab = k.name },
                            label = { Text(k.label) }
                        )
                    }
                    FilterChip(
                        selected = selectedTab == "VOICE",
                        onClick = { selectedTab = "VOICE" },
                        label = { Text("Voice (${voiceNotes.size})") }
                    )
                }
            }

            if (selectedTab == "DIARY" && diaryLockEnabled && hasPin && !diaryUnlocked) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, spec.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Outlined.Lock, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                            Text("Private Diary Locked", style = MaterialTheme.typography.titleMedium)
                            OutlinedTextField(
                                value = diaryPinInput,
                                onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) diaryPinInput = it },
                                label = { Text("Vault PIN") },
                                singleLine = true
                            )
                            MagneticButton(onClick = {
                                if (onVerifyPin(diaryPinInput)) diaryUnlocked = true
                                else onToast("Incorrect PIN")
                            }) { Text("Unlock Diary") }
                        }
                    }
                }
            } else if (selectedTab == "VOICE") {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, spec.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(if (isRecording) "Recording voice note..." else "Record a voice note", style = MaterialTheme.typography.titleMedium)
                                Text("Saved privately inside Aree", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            OutlinedButton(onClick = {
                                if (!isRecording) {
                                    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                    if (!granted) {
                                        micPermission.launch(Manifest.permission.RECORD_AUDIO)
                                        return@OutlinedButton
                                    }
                                    try {
                                        val id = UUID.randomUUID().toString()
                                        val f = File(VaultCrypto.voiceDir(context), "$id.m4a")
                                        val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else @Suppress("DEPRECATION") MediaRecorder()
                                        mr.apply {
                                            setAudioSource(MediaRecorder.AudioSource.MIC)
                                            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                                            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                                            setOutputFile(f.absolutePath)
                                            prepare()
                                            start()
                                        }
                                        recorder = mr
                                        currentVoiceFile = f
                                        recordStartMs = System.currentTimeMillis()
                                        isRecording = true
                                    } catch (_: Exception) {
                                        onToast("Could not start recording")
                                    }
                                } else {
                                    try {
                                        recorder?.stop()
                                        recorder?.release()
                                    } catch (_: Exception) {}
                                    recorder = null
                                    isRecording = false
                                    val file = currentVoiceFile
                                    if (file != null && file.exists()) {
                                        val label = SimpleDateFormat("d MMM · hh:mm a", Locale.getDefault()).format(Date())
                                        onAddVoiceNote(
                                            VoiceNoteItem(
                                                title = "Voice Note $label",
                                                fileName = file.name,
                                                durationMs = (System.currentTimeMillis() - recordStartMs).coerceAtLeast(1000L)
                                            )
                                        )
                                        onToast("Voice note saved")
                                    }
                                }
                            }) {
                                Icon(if (isRecording) Icons.Outlined.Stop else Icons.Outlined.Mic, null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(if (isRecording) "Stop" else "Record")
                            }
                        }
                    }
                }

                items(voiceNotes, key = { it.id }) { note ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            IconButton(onClick = {
                                val f = File(VaultCrypto.voiceDir(context), note.fileName)
                                if (f.exists()) {
                                    try {
                                        voicePlayer?.release()
                                        voicePlayer = MediaPlayer().apply {
                                            setDataSource(f.absolutePath)
                                            prepare()
                                            start()
                                        }
                                    } catch (_: Exception) {
                                        onToast("Unable to play recording")
                                    }
                                }
                            }) {
                                Icon(Icons.Outlined.PlayArrow, contentDescription = "Play voice note", tint = MaterialTheme.colorScheme.primary)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(note.title, style = MaterialTheme.typography.titleSmall)
                                Text("${note.durationMs / 1000}s · ${note.folder}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { onDeleteVoiceNote(note) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete voice note")
                            }
                        }
                    }
                }
            } else {
                item {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        leadingIcon = { Icon(Icons.Outlined.Search, null) },
                        placeholder = { Text("Search ${EntryKind.fromString(selectedTab).label.lowercase()}...") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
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
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("Nothing saved here yet", style = MaterialTheme.typography.titleMedium)
                                Text("Tap + to write your first entry.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { entry ->
                        val dateStr = remember(entry.dateMillis) {
                            SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(entry.dateMillis))
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.92f),
                            shape = RoundedCornerShape(22.dp),
                            border = BorderStroke(1.dp, spec.cardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { editingEntry = entry }
                        ) {
                            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        if (entry.title.isNotBlank()) {
                                            Text(entry.title, style = MaterialTheme.typography.titleMedium)
                                        }
                                        Text("${entry.category} · $dateStr", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (entry.pinned) Icon(Icons.Outlined.PushPin, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                        LiquidHeartButton(
                                            isFavorite = entry.favorite,
                                            onToggle = { onSaveEntry(entry.copy(favorite = !entry.favorite)) },
                                            size = 20.dp
                                        )
                                    }
                                }
                                Text(
                                    text = entry.body,
                                    style = if (entry.kind == EntryKind.SHAYARI.name || entry.kind == EntryKind.QUOTE.name) {
                                        MaterialTheme.typography.titleLarge.copy(fontFamily = CormorantGaramondFamily, fontStyle = FontStyle.Italic)
                                    } else {
                                        MaterialTheme.typography.bodyMedium
                                    },
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    IconButton(onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText("Aree", entry.body))
                                        onToast("Copied")
                                    }) { Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy", modifier = Modifier.size(18.dp)) }
                                    IconButton(onClick = {
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, entry.body)
                                        }
                                        context.startActivity(Intent.createChooser(share, "Share from Aree"))
                                    }) { Icon(Icons.Outlined.Share, contentDescription = "Share", modifier = Modifier.size(18.dp)) }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(104.dp)) }
        }

        if (selectedTab != "VOICE" && (selectedTab != "DIARY" || diaryUnlocked)) {
            FloatingActionButton(
                onClick = { editingEntry = CollectionEntry(kind = selectedTab) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = 92.dp)
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "New entry")
            }
        }
    }

    editingEntry?.let { entry ->
        var title by remember { mutableStateOf(entry.title) }
        var body by remember { mutableStateOf(entry.body) }
        var category by remember { mutableStateOf(entry.category) }
        var pinned by remember { mutableStateOf(entry.pinned) }
        val exists = entries.any { it.id == entry.id }

        AlertDialog(
            onDismissRequest = { editingEntry = null },
            title = { Text(if (exists) "Edit ${EntryKind.fromString(entry.kind).label}" else "New ${EntryKind.fromString(entry.kind).label}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true)
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Folder / Category") }, singleLine = true)
                    OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Write here...") }, minLines = 4)
                    FilterChip(selected = pinned, onClick = { pinned = !pinned }, label = { Text(if (pinned) "Pinned" else "Pin entry") })
                    if (exists) {
                        HoldToConfirmButton(
                            label = "Hold to delete entry",
                            onConfirmed = {
                                onDeleteEntry(entry.id)
                                editingEntry = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            dismissButton = { TextButton(onClick = { editingEntry = null }) { Text("Cancel") } },
            confirmButton = {
                TextButton(onClick = {
                    if (body.isNotBlank() || title.isNotBlank()) {
                        onSaveEntry(entry.copy(title = title.trim(), category = category.trim().ifBlank { "General" }, body = body.trim(), pinned = pinned))
                    }
                    editingEntry = null
                }) { Text("Save") }
            }
        )
    }
}
