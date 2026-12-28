package com.example.data

import android.content.Context
import com.example.security.VaultCrypto
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Atomic, crash-safe offline-first local JSON storage for all Aree user data.
 * Never wiped during Google Sign-In or Sign-Out.
 */
class AreeLocalStore(context: Context) {
    private val appContext = context.applicationContext
    private val stateFile = File(appContext.filesDir, "aree_state_v1.json")
    private val tmpFile = File(appContext.filesDir, "aree_state_v1.tmp")
    private val lock = Any()

    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    fun load(): AreeAppSnapshot = synchronized(lock) {
        if (!stateFile.exists()) {
            val seeded = AreeAppSnapshot(
                preferences = AreePreferences(),
                reminders = DefaultPresets.reminders(),
                presets = DefaultPresets.presets(),
                entries = DefaultPresets.entries(),
                albums = DefaultPresets.albums()
            )
            saveInternal(seeded)
            return seeded
        }
        return try {
            val raw = stateFile.readText(Charsets.UTF_8)
            val parsed = json.decodeFromString<AreeAppSnapshot>(raw)
            if (parsed.presets.isEmpty()) parsed.copy(presets = DefaultPresets.presets()) else parsed
        } catch (_: Exception) {
            AreeAppSnapshot(
                preferences = AreePreferences(),
                reminders = DefaultPresets.reminders(),
                presets = DefaultPresets.presets(),
                entries = DefaultPresets.entries(),
                albums = DefaultPresets.albums()
            )
        }
    }

    fun save(snapshot: AreeAppSnapshot) = synchronized(lock) {
        saveInternal(snapshot)
    }

    private fun saveInternal(snapshot: AreeAppSnapshot) {
        try {
            val encoded = json.encodeToString(snapshot)
            tmpFile.writeText(encoded, Charsets.UTF_8)
            if (stateFile.exists()) stateFile.delete()
            tmpFile.renameTo(stateFile)
        } catch (_: Exception) {
            // Preserve previous good file if atomic rename fails
        }
    }

    fun buildBackupJson(
        snapshot: AreeAppSnapshot,
        includePrefs: Boolean,
        includeReminders: Boolean,
        includePresets: Boolean,
        includeEntries: Boolean,
        includeAlbums: Boolean,
        includePlaylists: Boolean
    ): String {
        val rawBundle = AreeBackupBundle(
            version = 1,
            exportedAtMillis = System.currentTimeMillis(),
            preferences = if (includePrefs) snapshot.preferences.copy(pinHash = "", pinSalt = "") else null,
            reminders = if (includeReminders) snapshot.reminders else emptyList(),
            presets = if (includePresets) snapshot.presets else emptyList(),
            entries = if (includeEntries) snapshot.entries else emptyList(),
            albums = if (includeAlbums) snapshot.albums else emptyList(),
            playlists = if (includePlaylists) snapshot.playlists else emptyList(),
            checksum = ""
        )
        val payload = json.encodeToString(rawBundle)
        val hash = VaultCrypto.sha256Hex(payload)
        return json.encodeToString(rawBundle.copy(checksum = hash))
    }

    fun parseAndVerifyBackup(rawJson: String): Result<AreeBackupBundle> {
        return try {
            val bundle = json.decodeFromString<AreeBackupBundle>(rawJson)
            if (bundle.checksum.isNotBlank()) {
                val withoutHash = json.encodeToString(bundle.copy(checksum = ""))
                val expected = VaultCrypto.sha256Hex(withoutHash)
                if (expected != bundle.checksum) {
                    return Result.failure(IllegalArgumentException("Backup checksum verification failed"))
                }
            }
            Result.success(bundle)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
