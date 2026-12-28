package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.RepeatOne
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.MusicPlaylist
import com.example.data.MusicTrack
import com.example.music.MusicPlayerController
import com.example.music.RepeatPlayMode
import com.example.ui.components.GlidingTabBar
import com.example.ui.components.LiquidHeartButton
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAreeThemeSpec
import java.util.UUID

@Composable
fun MusicScreen(
    tracks: List<MusicTrack>,
    playlists: List<MusicPlaylist>,
    onImportAudio: (android.net.Uri) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onDeleteTrack: (MusicTrack) -> Unit,
    onSavePlaylist: (MusicPlaylist) -> Unit,
    onDeletePlaylist: (String) -> Unit
) {
    val context = LocalContext.current
    val spec = LocalAreeThemeSpec.current
    val playerState by MusicPlayerController.state.collectAsState()

    var tab by remember { mutableIntStateOf(0) } // 0=Songs, 1=Playlists, 2=Albums, 3=Favorites
    var search by remember { mutableStateOf("") }
    var showSleepDialog by remember { mutableStateOf(false) }
    var showEqDialog by remember { mutableStateOf(false) }
    var showCreatePlaylist by remember { mutableStateOf(false) }
    var managingPlaylistId by remember { mutableStateOf<String?>(null) }

    val audioPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> uris.forEach(onImportAudio) }

    val filtered = remember(tracks, search, tab) {
        tracks.filter { t ->
            val okSearch = search.isBlank() ||
                t.title.contains(search, ignoreCase = true) ||
                t.artist.contains(search, ignoreCase = true)
            val okTab = if (tab == 3) t.favorite else true
            okSearch && okTab
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Music Sanctuary", style = MaterialTheme.typography.displaySmall)
                    Text("Offline local playback & controls", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row {
                    IconButton(onClick = { showSleepDialog = true }) {
                        Icon(Icons.Outlined.Bedtime, contentDescription = "Sleep timer")
                    }
                    IconButton(onClick = { showEqDialog = true }) {
                        Icon(Icons.Outlined.Equalizer, contentDescription = "Equalizer")
                    }
                    IconButton(
                        onClick = { audioPicker.launch(arrayOf("audio/*")) },
                        modifier = Modifier.testTag("music_import_button")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = "Import music", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        // Now playing hero card
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.94f),
                shape = RoundedCornerShape(26.dp),
                border = BorderStroke(1.dp, spec.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.MusicNote, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                playerState.currentTrack?.title ?: "Select or import a song",
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                playerState.currentTrack?.artist ?: "Local library · plays in background",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                            if (playerState.sleepTimerRemainingSec > 0) {
                                Text(
                                    "Sleep timer: ${playerState.sleepTimerRemainingSec / 60}m ${playerState.sleepTimerRemainingSec % 60}s",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    val dur = playerState.durationMs.coerceAtLeast(1L)
                    Slider(
                        value = (playerState.positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f),
                        onValueChange = { frac -> MusicPlayerController.seekTo((frac * dur).toLong()) }
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(formatMs(playerState.positionMs), style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily))
                        Text(formatMs(playerState.durationMs), style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { MusicPlayerController.toggleShuffle() }) {
                            Icon(
                                Icons.Outlined.Shuffle,
                                contentDescription = "Shuffle",
                                tint = if (playerState.shuffle) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { MusicPlayerController.skipPrevious(context) }) {
                            Icon(Icons.Outlined.SkipPrevious, contentDescription = "Previous", modifier = Modifier.size(30.dp))
                        }
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .clickable { MusicPlayerController.togglePlayPause(context) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (playerState.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                contentDescription = "Play or pause",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        IconButton(onClick = { MusicPlayerController.skipNext(context) }) {
                            Icon(Icons.Outlined.SkipNext, contentDescription = "Next", modifier = Modifier.size(30.dp))
                        }
                        IconButton(onClick = { MusicPlayerController.cycleRepeat() }) {
                            Icon(
                                if (playerState.repeatMode == RepeatPlayMode.ONE) Icons.Outlined.RepeatOne else Icons.Outlined.Repeat,
                                contentDescription = "Repeat",
                                tint = if (playerState.repeatMode != RepeatPlayMode.OFF) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        item {
            GlidingTabBar(
                tabs = listOf("Songs", "Playlists", "Albums", "Liked"),
                selectedIndex = tab,
                onSelect = { tab = it }
            )
        }

        if (tab == 0 || tab == 3) {
            item {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    placeholder = { Text("Search songs or artists...") },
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
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.LibraryMusic, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                            Text("Import your favorite audio files", style = MaterialTheme.typography.titleMedium)
                            Text("Aree plays local music offline with notification & lock-screen controls.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            OutlinedButton(onClick = { audioPicker.launch(arrayOf("audio/*")) }) {
                                Text("Choose Audio Files")
                            }
                        }
                    }
                }
            } else {
                items(filtered, key = { it.id }) { track ->
                    val isCurrent = playerState.currentTrack?.id == track.id
                    Surface(
                        color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { MusicPlayerController.playTrack(context, track, filtered) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Outlined.MusicNote, null, tint = MaterialTheme.colorScheme.primary)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(track.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${track.artist} · ${formatMs(track.durationMs)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                            LiquidHeartButton(isFavorite = track.favorite, onToggle = { onToggleFavorite(track.id) })
                            IconButton(onClick = { onDeleteTrack(track) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove track", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        } else if (tab == 1) {
            item {
                OutlinedButton(onClick = { showCreatePlaylist = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.Add, null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Create Playlist")
                }
            }
            items(playlists, key = { it.id }) { pl ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { managingPlaylistId = pl.id }
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(pl.name, style = MaterialTheme.typography.titleMedium)
                            Text("${pl.trackIds.size} songs · tap to manage or play", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onDeletePlaylist(pl.id) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete playlist")
                        }
                    }
                }
            }
        } else {
            val byAlbum = tracks.groupBy { it.album }
            items(byAlbum.entries.toList(), key = { it.key }) { (album, list) ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            list.firstOrNull()?.let { MusicPlayerController.playTrack(context, it, list) }
                        }
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(album, style = MaterialTheme.typography.titleMedium)
                        Text("${list.size} tracks", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(96.dp)) }
    }

    if (showSleepDialog) {
        AlertDialog(
            onDismissRequest = { showSleepDialog = false },
            title = { Text("Sleep Timer") },
            text = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "Off", 15 to "15m", 30 to "30m", 45 to "45m").forEach { (mins, lbl) ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                MusicPlayerController.startSleepTimer(context, mins)
                                showSleepDialog = false
                            },
                            label = { Text(lbl) }
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSleepDialog = false }) { Text("Close") } }
        )
    }

    if (showEqDialog) {
        AlertDialog(
            onDismissRequest = { showEqDialog = false },
            title = { Text("Equalizer") },
            text = {
                if (playerState.eqPresets.isEmpty()) {
                    Text("Play a local track first to load hardware equalizer presets supported by your device.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        playerState.eqPresets.forEachIndexed { idx, name ->
                            FilterChip(
                                selected = playerState.selectedEqPreset == idx,
                                onClick = { MusicPlayerController.selectEqPreset(idx) },
                                label = { Text(name) }
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showEqDialog = false }) { Text("Done") } }
        )
    }

    if (showCreatePlaylist) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreatePlaylist = false },
            title = { Text("New Playlist") },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Playlist name") }, singleLine = true) },
            dismissButton = { TextButton(onClick = { showCreatePlaylist = false }) { Text("Cancel") } },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) onSavePlaylist(MusicPlaylist(id = UUID.randomUUID().toString(), name = name.trim()))
                    showCreatePlaylist = false
                }) { Text("Create") }
            }
        )
    }

    managingPlaylistId?.let { plId ->
        val pl = playlists.firstOrNull { it.id == plId }
        if (pl == null) {
            managingPlaylistId = null
        } else {
            AlertDialog(
                onDismissRequest = { managingPlaylistId = null },
                title = { Text(pl.name) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val plTracks = pl.trackIds.mapNotNull { id -> tracks.firstOrNull { it.id == id } }
                        if (plTracks.isNotEmpty()) {
                            OutlinedButton(
                                onClick = {
                                    MusicPlayerController.playTrack(context, plTracks.first(), plTracks)
                                    managingPlaylistId = null
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Play Playlist (${plTracks.size})") }
                        }
                        if (tracks.isEmpty()) {
                            Text("Import songs first to add them to this playlist.", style = MaterialTheme.typography.bodySmall)
                        } else {
                            Text("Tap songs to add or remove:", style = MaterialTheme.typography.labelMedium)
                            tracks.take(20).forEach { track ->
                                val included = track.id in pl.trackIds
                                FilterChip(
                                    selected = included,
                                    onClick = {
                                        val nextIds = if (included) pl.trackIds - track.id else pl.trackIds + track.id
                                        onSavePlaylist(pl.copy(trackIds = nextIds, updatedAtMillis = System.currentTimeMillis()))
                                    },
                                    label = { Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { managingPlaylistId = null }) { Text("Done") } }
            )
        }
    }
}

private fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    return "%d:%02d".format(totalSec / 60, totalSec % 60)
}
