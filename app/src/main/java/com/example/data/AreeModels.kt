package com.example.data

import kotlinx.serialization.Serializable
import java.util.UUID

enum class ReminderCategory(val label: String, val respectful: Boolean = false) {
    NAMAZ("Namaz", respectful = true),
    GYM("Gym"),
    ROUTINE("Daily Routine"),
    MADARSA("Madarsa", respectful = true),
    HIFZ("Hifz", respectful = true),
    WAKEUP("Wake-up"),
    SLEEP("Sleep"),
    CUSTOM("Custom");

    companion object {
        fun fromString(raw: String?): ReminderCategory =
            entries.firstOrNull { it.name == raw } ?: CUSTOM
    }
}

enum class RepeatMode(val label: String) {
    ONCE("One-time"),
    DAILY("Daily"),
    WEEKDAYS("Weekdays");

    companion object {
        fun fromString(raw: String?): RepeatMode =
            entries.firstOrNull { it.name == raw } ?: DAILY
    }
}

@Serializable
data class ReminderItem(
    val id: String = UUID.randomUUID().toString(),
    val category: String = ReminderCategory.CUSTOM.name,
    val title: String = "",
    val description: String = "",
    val hour: Int = 7,
    val minute: Int = 0,
    val repeatMode: String = RepeatMode.DAILY.name,
    val weekdaysMask: Int = 0b1111111, // Mon=1, Tue=2, ..., Sun=64
    val enabled: Boolean = true,
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val presetCategoryId: String = "",
    val customMessage: String = "",
    val rotateMessages: Boolean = true,
    val rotationIndex: Int = 0,
    val oneTimeDateMillis: Long = 0L,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Serializable
data class MessagePresetCategory(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val respectful: Boolean = false,
    val rotationEnabled: Boolean = true,
    val messages: List<String> = emptyList(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

enum class EntryKind(val label: String) {
    NOTE("Notes"),
    SHAYARI("Shayari"),
    QUOTE("Quotes"),
    DIARY("Diary"),
    LETTER("Letters");

    companion object {
        fun fromString(raw: String?): EntryKind =
            entries.firstOrNull { it.name == raw } ?: NOTE
    }
}

@Serializable
data class CollectionEntry(
    val id: String = UUID.randomUUID().toString(),
    val kind: String = EntryKind.NOTE.name,
    val title: String = "",
    val body: String = "",
    val category: String = "General",
    val author: String = "",
    val pinned: Boolean = false,
    val favorite: Boolean = false,
    val attachedMediaId: String = "",
    val dateMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Serializable
data class VoiceNoteItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val fileName: String = "",
    val durationMs: Long = 0L,
    val folder: String = "Personal",
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Serializable
data class GalleryAlbum(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Serializable
data class GalleryMediaItem(
    val id: String = UUID.randomUUID().toString(),
    val albumId: String = "default_memories",
    val encryptedFileName: String = "",
    val displayName: String = "",
    val mimeType: String = "image/jpeg",
    val isVideo: Boolean = false,
    val favorite: Boolean = false,
    val deleted: Boolean = false,
    val deletedAtMillis: Long = 0L,
    val addedAtMillis: Long = System.currentTimeMillis()
)

@Serializable
data class MusicTrack(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "Unknown Title",
    val artist: String = "Unknown Artist",
    val album: String = "My Library",
    val fileName: String = "",
    val durationMs: Long = 0L,
    val favorite: Boolean = false,
    val lastPlayedMillis: Long = 0L,
    val addedAtMillis: Long = System.currentTimeMillis()
)

@Serializable
data class MusicPlaylist(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val trackIds: List<String> = emptyList(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Serializable
data class CategoryNotifSettings(
    val category: String = ReminderCategory.CUSTOM.name,
    val soundUri: String = "",
    val soundLabel: String = "Default",
    val vibrationEnabled: Boolean = true,
    val vibrationPattern: String = "gentle", // gentle, standard, heartbeat
    val style: String = "expanded" // compact, expanded, romantic
)

@Serializable
data class WidgetPreferences(
    val bgHex: String = "#2A1420",
    val textHex: String = "#FFF5F7",
    val accentHex: String = "#F48FB1",
    val alphaPercent: Int = 92,
    val fontStyle: String = "romantic",
    val customMessage: String = "Everything for u my heart",
    val selectedCategory: String = ReminderCategory.NAMAZ.name,
    val showSecondsCaption: Boolean = true
)

@Serializable
data class AreePreferences(
    val onboardingDone: Boolean = false,
    val themeId: String = "rosewood_dusk",
    val logoId: String = "classic",
    val fontStyle: String = "romantic",
    val userName: String = "My Heart",
    val rotationEnabled: Boolean = true,
    val autoLockSeconds: Int = 30,
    val pinHash: String = "",
    val pinSalt: String = "",
    val biometricEnabled: Boolean = false,
    val diaryLockEnabled: Boolean = false,
    val screenshotProtection: Boolean = true,
    val autoBackupEnabled: Boolean = false,
    val lastBackupMillis: Long = 0L,
    val dashboardOrder: List<String> = listOf(
        "greeting",
        "prayer",
        "overview",
        "upcoming",
        "quick_access",
        "quote"
    ),
    val hiddenCards: List<String> = emptyList(),
    val notifSettings: Map<String, CategoryNotifSettings> = emptyMap(),
    val widgetPrefs: WidgetPreferences = WidgetPreferences(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Serializable
data class AreeBackupBundle(
    val version: Int = 1,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val preferences: AreePreferences? = null,
    val reminders: List<ReminderItem> = emptyList(),
    val presets: List<MessagePresetCategory> = emptyList(),
    val entries: List<CollectionEntry> = emptyList(),
    val albums: List<GalleryAlbum> = emptyList(),
    val playlists: List<MusicPlaylist> = emptyList(),
    val checksum: String = ""
)

@Serializable
data class AreeAppSnapshot(
    val preferences: AreePreferences = AreePreferences(),
    val reminders: List<ReminderItem> = emptyList(),
    val presets: List<MessagePresetCategory> = emptyList(),
    val entries: List<CollectionEntry> = emptyList(),
    val voiceNotes: List<VoiceNoteItem> = emptyList(),
    val albums: List<GalleryAlbum> = emptyList(),
    val mediaItems: List<GalleryMediaItem> = emptyList(),
    val tracks: List<MusicTrack> = emptyList(),
    val playlists: List<MusicPlaylist> = emptyList()
)
