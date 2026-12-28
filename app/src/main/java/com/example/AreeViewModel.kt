package com.example

import android.app.Application
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.cloud.AreeCloudSyncRepository
import com.example.data.AreeAppSnapshot
import com.example.data.AreeLocalStore
import com.example.data.AreePreferences
import com.example.data.CategoryNotifSettings
import com.example.data.CollectionEntry
import com.example.data.GalleryAlbum
import com.example.data.GalleryMediaItem
import com.example.data.MessagePresetCategory
import com.example.data.MusicPlaylist
import com.example.data.MusicTrack
import com.example.data.ReminderItem
import com.example.data.VoiceNoteItem
import com.example.data.WidgetPreferences
import com.example.music.MusicPlayerController
import com.example.reminders.ReminderScheduler
import com.example.security.VaultCrypto
import com.example.ui.theme.AreeLogos
import com.example.widgets.WidgetUpdater
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

sealed interface SyncStatus {
    data object Idle : SyncStatus
    data object Syncing : SyncStatus
    data class Success(val message: String) : SyncStatus
    data class Error(val message: String) : SyncStatus
}

class AreeViewModel @JvmOverloads constructor(
    application: Application
) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val store = AreeLocalStore(appContext)
    private val cloudRepo = AreeCloudSyncRepository(appContext)

    private val _snapshot = MutableStateFlow(store.load())
    val snapshot: StateFlow<AreeAppSnapshot> = _snapshot.asStateFlow()

    private val _syncStatus = MutableStateFlow<SyncStatus>(SyncStatus.Idle)
    val syncStatus: StateFlow<SyncStatus> = _syncStatus.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _galleryUnlocked = MutableStateFlow(false)
    val galleryUnlocked: StateFlow<Boolean> = _galleryUnlocked.asStateFlow()
    private var lastGalleryBackgroundAt = 0L

    init {
        ReminderScheduler.ensureChannels(appContext, _snapshot.value.preferences.notifSettings)
        MusicPlayerController.setOnTrackPlayedCallback { trackId ->
            markTrackPlayed(trackId)
        }
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun showToast(msg: String) {
        _toastMessage.value = msg
    }

    private fun update(transform: (AreeAppSnapshot) -> AreeAppSnapshot) {
        val next = transform(_snapshot.value)
        _snapshot.value = next
        viewModelScope.launch(Dispatchers.IO) {
            store.save(next)
            WidgetUpdater.refreshAll(appContext)
        }
    }

    // --- Preferences / Onboarding / Themes / Logos ---
    fun completeOnboarding(userName: String = _snapshot.value.preferences.userName) {
        update { s ->
            s.copy(
                preferences = s.preferences.copy(
                    onboardingDone = true,
                    userName = userName.trim().ifBlank { "My Heart" },
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
        }
    }

    fun updatePreferences(transform: (AreePreferences) -> AreePreferences) {
        update { s ->
            s.copy(
                preferences = transform(s.preferences).copy(
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
        }
    }

    fun applyTheme(themeId: String) {
        updatePreferences { it.copy(themeId = themeId) }
        showToast("Theme applied")
    }

    fun applyLogo(logoId: String) {
        updatePreferences { it.copy(logoId = logoId) }
        try {
            AreeLogos.applyLauncherLogo(appContext, logoId)
            showToast("App logo updated (launcher may refresh briefly)")
        } catch (_: Exception) {
            showToast("Logo preference saved")
        }
    }

    fun updateFontStyle(style: String) {
        updatePreferences { it.copy(fontStyle = style) }
    }

    fun updateDashboardLayout(order: List<String>, hidden: List<String>) {
        updatePreferences { it.copy(dashboardOrder = order, hiddenCards = hidden) }
    }

    fun updateNotifSetting(category: String, setting: CategoryNotifSettings) {
        updatePreferences { p ->
            p.copy(notifSettings = p.notifSettings + (category to setting))
        }
        ReminderScheduler.ensureChannels(appContext, _snapshot.value.preferences.notifSettings)
    }

    fun updateWidgetPrefs(wp: WidgetPreferences) {
        updatePreferences { it.copy(widgetPrefs = wp) }
        WidgetUpdater.refreshAll(appContext)
        showToast("Home screen widgets updated")
    }

    // --- Reminders ---
    fun saveReminder(item: ReminderItem) {
        val stamped = item.copy(updatedAtMillis = System.currentTimeMillis())
        update { s ->
            val exists = s.reminders.any { it.id == stamped.id }
            val list = if (exists) {
                s.reminders.map { if (it.id == stamped.id) stamped else it }
            } else {
                s.reminders + stamped
            }
            s.copy(reminders = list.sortedBy { it.hour * 60 + it.minute })
        }
        ReminderScheduler.ensureChannels(appContext, _snapshot.value.preferences.notifSettings)
        ReminderScheduler.scheduleReminder(appContext, stamped)
        showToast(if (stamped.enabled) "Reminder scheduled" else "Reminder saved")
    }

    fun toggleReminder(id: String, enabled: Boolean) {
        var target: ReminderItem? = null
        update { s ->
            val list = s.reminders.map {
                if (it.id == id) {
                    val u = it.copy(enabled = enabled, updatedAtMillis = System.currentTimeMillis())
                    target = u
                    u
                } else it
            }
            s.copy(reminders = list)
        }
        target?.let { ReminderScheduler.scheduleReminder(appContext, it) }
    }

    fun deleteReminder(id: String) {
        ReminderScheduler.cancelReminder(appContext, id)
        update { s -> s.copy(reminders = s.reminders.filterNot { it.id == id }) }
        showToast("Reminder deleted")
    }

    // --- Message Presets ---
    fun savePresetCategory(category: MessagePresetCategory) {
        val stamped = category.copy(updatedAtMillis = System.currentTimeMillis())
        update { s ->
            val exists = s.presets.any { it.id == stamped.id }
            val list = if (exists) {
                s.presets.map { if (it.id == stamped.id) stamped else it }
            } else {
                s.presets + stamped
            }
            s.copy(presets = list)
        }
    }

    fun deletePresetCategory(id: String) {
        update { s -> s.copy(presets = s.presets.filterNot { it.id == id }) }
        showToast("Preset category deleted")
    }

    fun exportPresetsJson(): String = store.json.encodeToString(
        kotlinx.serialization.builtins.ListSerializer(MessagePresetCategory.serializer()),
        _snapshot.value.presets
    )

    fun importPresetsJson(raw: String): Result<Int> = try {
        val imported = store.json.decodeFromString(
            kotlinx.serialization.builtins.ListSerializer(MessagePresetCategory.serializer()),
            raw
        )
        update { s ->
            val byId = s.presets.associateBy { it.id }.toMutableMap()
            imported.forEach { byId[it.id] = it.copy(updatedAtMillis = System.currentTimeMillis()) }
            s.copy(presets = byId.values.toList())
        }
        Result.success(imported.size)
    } catch (e: Exception) {
        Result.failure(e)
    }

    // --- Notes, Shayari, Quotes, Diary, Letters ---
    fun saveEntry(entry: CollectionEntry) {
        val stamped = entry.copy(updatedAtMillis = System.currentTimeMillis())
        update { s ->
            val exists = s.entries.any { it.id == stamped.id }
            val list = if (exists) {
                s.entries.map { if (it.id == stamped.id) stamped else it }
            } else {
                listOf(stamped) + s.entries
            }
            s.copy(entries = list)
        }
    }

    fun deleteEntry(id: String) {
        update { s -> s.copy(entries = s.entries.filterNot { it.id == id }) }
    }

    // --- Voice Notes ---
    fun addVoiceNote(item: VoiceNoteItem) {
        update { s -> s.copy(voiceNotes = listOf(item) + s.voiceNotes) }
    }

    fun renameVoiceNote(id: String, newTitle: String) {
        update { s ->
            s.copy(voiceNotes = s.voiceNotes.map { if (it.id == id) it.copy(title = newTitle) else it })
        }
    }

    fun deleteVoiceNote(item: VoiceNoteItem) {
        val file = File(VaultCrypto.voiceDir(appContext), item.fileName)
        if (file.exists()) file.delete()
        update { s -> s.copy(voiceNotes = s.voiceNotes.filterNot { it.id == item.id }) }
    }

    // --- Gallery Lock & Vault ---
    fun hasGalleryPin(): Boolean = _snapshot.value.preferences.pinHash.isNotBlank()

    fun setGalleryPin(pin: String) {
        val salt = VaultCrypto.generateSalt()
        val hash = VaultCrypto.hashPin(pin, salt)
        updatePreferences { it.copy(pinSalt = salt, pinHash = hash) }
        _galleryUnlocked.value = true
        showToast("Private lock PIN saved")
    }

    fun verifyAndUnlock(pin: String): Boolean {
        val prefs = _snapshot.value.preferences
        val ok = VaultCrypto.verifyPin(pin, prefs.pinSalt, prefs.pinHash)
        if (ok) _galleryUnlocked.value = true
        return ok
    }

    fun unlockViaBiometric() {
        _galleryUnlocked.value = true
    }

    fun lockGalleryNow() {
        _galleryUnlocked.value = false
        VaultCrypto.clearPreviewCache(appContext)
    }

    fun onLeftGallery() {
        val secs = _snapshot.value.preferences.autoLockSeconds
        if (secs == 0) {
            lockGalleryNow()
        } else {
            lastGalleryBackgroundAt = System.currentTimeMillis()
        }
    }

    fun checkGalleryAutoLockOnEnter() {
        val prefs = _snapshot.value.preferences
        if (prefs.pinHash.isBlank()) {
            _galleryUnlocked.value = true
            return
        }
        val secs = prefs.autoLockSeconds
        if (secs == 0) {
            _galleryUnlocked.value = false
        } else if (secs > 0 && lastGalleryBackgroundAt > 0L) {
            val elapsedSec = (System.currentTimeMillis() - lastGalleryBackgroundAt) / 1000L
            if (elapsedSec >= secs) lockGalleryNow()
        }
    }

    fun importMediaUri(uri: Uri, albumId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val cr = appContext.contentResolver
                val mime = cr.getType(uri) ?: "image/jpeg"
                val isVideo = mime.startsWith("video/")
                val name = queryDisplayName(uri) ?: if (isVideo) "Video_${System.currentTimeMillis()}" else "Photo_${System.currentTimeMillis()}"
                val id = UUID.randomUUID().toString()
                val encName = "$id.vault"
                val dest = File(VaultCrypto.vaultDir(appContext), encName)
                cr.openInputStream(uri)?.use { input ->
                    VaultCrypto.encryptStreamToFile(input, dest)
                } ?: return@launch

                val mediaItem = GalleryMediaItem(
                    id = id,
                    albumId = albumId,
                    encryptedFileName = encName,
                    displayName = name,
                    mimeType = mime,
                    isVideo = isVideo
                )
                update { s -> s.copy(mediaItems = listOf(mediaItem) + s.mediaItems) }
                showToast("Encrypted & saved to Private Gallery")
            } catch (e: Exception) {
                showToast("Could not import media: ${e.localizedMessage ?: "error"}")
            }
        }
    }

    fun saveAlbum(album: GalleryAlbum) {
        val stamped = album.copy(updatedAtMillis = System.currentTimeMillis())
        update { s ->
            val exists = s.albums.any { it.id == stamped.id }
            val list = if (exists) s.albums.map { if (it.id == stamped.id) stamped else it } else s.albums + stamped
            s.copy(albums = list)
        }
    }

    fun deleteAlbum(id: String) {
        if (id == "default_memories") return
        update { s ->
            s.copy(
                albums = s.albums.filterNot { it.id == id },
                mediaItems = s.mediaItems.map { if (it.albumId == id) it.copy(albumId = "default_memories") else it }
            )
        }
    }

    fun toggleMediaFavorite(id: String) {
        update { s ->
            s.copy(mediaItems = s.mediaItems.map { if (it.id == id) it.copy(favorite = !it.favorite) else it })
        }
    }

    fun moveMediaToAlbum(id: String, albumId: String) {
        update { s ->
            s.copy(mediaItems = s.mediaItems.map { if (it.id == id) it.copy(albumId = albumId) else it })
        }
    }

    fun moveMediaToTrash(id: String) {
        update { s ->
            s.copy(
                mediaItems = s.mediaItems.map {
                    if (it.id == id) it.copy(deleted = true, deletedAtMillis = System.currentTimeMillis()) else it
                }
            )
        }
    }

    fun restoreMedia(id: String) {
        update { s ->
            s.copy(
                mediaItems = s.mediaItems.map {
                    if (it.id == id) it.copy(deleted = false, deletedAtMillis = 0L) else it
                }
            )
        }
    }

    fun permanentlyDeleteMedia(item: GalleryMediaItem) {
        viewModelScope.launch(Dispatchers.IO) {
            File(VaultCrypto.vaultDir(appContext), item.encryptedFileName).delete()
        }
        update { s -> s.copy(mediaItems = s.mediaItems.filterNot { it.id == item.id }) }
        showToast("Permanently removed")
    }

    // --- Music Library ---
    fun importAudioUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val cr = appContext.contentResolver
                val id = UUID.randomUUID().toString()
                val fileName = "$id.audio"
                val dest = File(VaultCrypto.musicDir(appContext), fileName)
                cr.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { out -> input.copyTo(out) }
                } ?: return@launch

                var title = queryDisplayName(uri)?.substringBeforeLast('.') ?: "Track"
                var artist = "Local Artist"
                var album = "Aree Library"
                var duration = 0L
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(dest.absolutePath)
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                        ?.takeIf { it.isNotBlank() }?.let { title = it }
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                        ?.takeIf { it.isNotBlank() }?.let { artist = it }
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                        ?.takeIf { it.isNotBlank() }?.let { album = it }
                    duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull() ?: 0L
                } catch (_: Exception) {
                } finally {
                    try { retriever.release() } catch (_: Exception) {}
                }

                val track = MusicTrack(
                    id = id,
                    title = title,
                    artist = artist,
                    album = album,
                    fileName = fileName,
                    durationMs = duration
                )
                update { s -> s.copy(tracks = listOf(track) + s.tracks) }
                showToast("Added \"$title\" to library")
            } catch (e: Exception) {
                showToast("Audio import failed")
            }
        }
    }

    fun toggleTrackFavorite(id: String) {
        update { s ->
            s.copy(tracks = s.tracks.map { if (it.id == id) it.copy(favorite = !it.favorite) else it })
        }
    }

    private fun markTrackPlayed(id: String) {
        update { s ->
            s.copy(tracks = s.tracks.map {
                if (it.id == id) it.copy(lastPlayedMillis = System.currentTimeMillis()) else it
            })
        }
    }

    fun deleteTrack(track: MusicTrack) {
        viewModelScope.launch(Dispatchers.IO) {
            File(VaultCrypto.musicDir(appContext), track.fileName).delete()
        }
        update { s ->
            s.copy(
                tracks = s.tracks.filterNot { it.id == track.id },
                playlists = s.playlists.map { p -> p.copy(trackIds = p.trackIds.filterNot { it == track.id }) }
            )
        }
    }

    fun savePlaylist(playlist: MusicPlaylist) {
        val stamped = playlist.copy(updatedAtMillis = System.currentTimeMillis())
        update { s ->
            val exists = s.playlists.any { it.id == stamped.id }
            val list = if (exists) s.playlists.map { if (it.id == stamped.id) stamped else it } else s.playlists + stamped
            s.copy(playlists = list)
        }
    }

    fun deletePlaylist(id: String) {
        update { s -> s.copy(playlists = s.playlists.filterNot { it.id == id }) }
    }

    // --- Cloud Sync & Backup / Restore ---
    fun runCloudSync(
        includePrefs: Boolean = true,
        includeReminders: Boolean = true,
        includePresets: Boolean = true,
        includeEntries: Boolean = true,
        includeAlbums: Boolean = true,
        includePlaylists: Boolean = true
    ) {
        if (Firebase.auth.currentUser == null) {
            _syncStatus.value = SyncStatus.Error("Sign in with Google first to sync.")
            return
        }
        viewModelScope.launch {
            _syncStatus.value = SyncStatus.Syncing
            val res = withContext(Dispatchers.IO) {
                cloudRepo.syncWithCloud(
                    local = _snapshot.value,
                    includePrefs = includePrefs,
                    includeReminders = includeReminders,
                    includePresets = includePresets,
                    includeEntries = includeEntries,
                    includeAlbums = includeAlbums,
                    includePlaylists = includePlaylists
                )
            }
            res.fold(
                onSuccess = { merge ->
                    val stamped = merge.mergedSnapshot.copy(
                        preferences = merge.mergedSnapshot.preferences.copy(
                            lastBackupMillis = System.currentTimeMillis()
                        )
                    )
                    _snapshot.value = stamped
                    withContext(Dispatchers.IO) { store.save(stamped) }
                    ReminderScheduler.rescheduleAll(appContext, stamped.reminders)
                    WidgetUpdater.refreshAll(appContext)
                    _syncStatus.value = SyncStatus.Success(
                        "Synced cleanly · ${merge.pushedCount} uploaded, ${merge.pulledCount} updated"
                    )
                },
                onFailure = { err ->
                    _syncStatus.value = SyncStatus.Error(err.localizedMessage ?: "Cloud sync failed")
                }
            )
        }
    }

    fun exportFullBackup(
        includePrefs: Boolean,
        includeReminders: Boolean,
        includePresets: Boolean,
        includeEntries: Boolean,
        includeAlbums: Boolean,
        includePlaylists: Boolean
    ): String = store.buildBackupJson(
        _snapshot.value,
        includePrefs,
        includeReminders,
        includePresets,
        includeEntries,
        includeAlbums,
        includePlaylists
    )

    fun importFullBackup(rawJson: String): Result<String> {
        return store.parseAndVerifyBackup(rawJson).map { bundle ->
            update { s ->
                s.copy(
                    preferences = bundle.preferences?.copy(
                        pinHash = s.preferences.pinHash,
                        pinSalt = s.preferences.pinSalt,
                        onboardingDone = true,
                        lastBackupMillis = System.currentTimeMillis(),
                        updatedAtMillis = System.currentTimeMillis()
                    ) ?: s.preferences,
                    reminders = if (bundle.reminders.isNotEmpty()) bundle.reminders else s.reminders,
                    presets = if (bundle.presets.isNotEmpty()) bundle.presets else s.presets,
                    entries = if (bundle.entries.isNotEmpty()) bundle.entries else s.entries,
                    albums = if (bundle.albums.isNotEmpty()) bundle.albums else s.albums,
                    playlists = if (bundle.playlists.isNotEmpty()) bundle.playlists else s.playlists
                )
            }
            ReminderScheduler.rescheduleAll(appContext, _snapshot.value.reminders)
            "Restored backup successfully (SHA-256 verified)"
        }
    }

    fun vaultSizeBytes(): Long = VaultCrypto.folderSizeBytes(VaultCrypto.vaultDir(appContext))
    fun musicSizeBytes(): Long = VaultCrypto.folderSizeBytes(VaultCrypto.musicDir(appContext))
    fun voiceSizeBytes(): Long = VaultCrypto.folderSizeBytes(VaultCrypto.voiceDir(appContext))

    private fun queryDisplayName(uri: Uri): String? = try {
        appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    } catch (_: Exception) {
        null
    }

    override fun onCleared() {
        VaultCrypto.clearPreviewCache(appContext)
        super.onCleared()
    }
}
