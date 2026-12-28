package com.example.cloud

import android.content.Context
import com.example.R
import com.example.data.AreeAppSnapshot
import com.example.data.CollectionEntry
import com.example.data.GalleryAlbum
import com.example.data.MessagePresetCategory
import com.example.data.MusicPlaylist
import com.example.data.ReminderItem
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

data class SyncMergeResult(
    val mergedSnapshot: AreeAppSnapshot,
    val pushedCount: Int,
    val pulledCount: Int
)

/**
 * Cloud synchronization repository scoped strictly to the provisioned named Firestore database.
 * Uses timestamp-based safe conflict resolution so newer local or cloud data is never overwritten.
 * Binary media files remain securely encrypted on device (Firebase Storage is not auto-provisioned).
 */
class AreeCloudSyncRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Please sign in with Google before syncing.")
        }
        return uid
    }

    private fun sanitizeId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120).ifBlank { "item_1" }

    suspend fun syncWithCloud(
        local: AreeAppSnapshot,
        includePrefs: Boolean = true,
        includeReminders: Boolean = true,
        includePresets: Boolean = true,
        includeEntries: Boolean = true,
        includeAlbums: Boolean = true,
        includePlaylists: Boolean = true
    ): Result<SyncMergeResult> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        var pushed = 0
        var pulled = 0
        var merged = local

        return try {
            val userDocRef = db.collection("users").document(uid)

            // 1. User preferences
            if (includePrefs) {
                val cloudSnap = try {
                    userDocRef.get().await()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.GET, userDocRef.path)
                    throw e
                }
                val prefs = local.preferences
                if (!cloudSnap.exists()) {
                    val createMap = mapOf(
                        "userId" to uid,
                        "displayName" to prefs.userName.take(80),
                        "themeId" to prefs.themeId.take(40),
                        "logoId" to prefs.logoId.take(40),
                        "onboardingDone" to prefs.onboardingDone,
                        "rotationEnabled" to prefs.rotationEnabled,
                        "autoLockSeconds" to prefs.autoLockSeconds.coerceIn(0, 3600),
                        "dashboardOrder" to prefs.dashboardOrder.take(20),
                        "hiddenCards" to prefs.hiddenCards.take(20),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    userDocRef.set(createMap).await()
                    pushed++
                } else {
                    val cloudUpdated = cloudSnap.getTimestamp(
                        "updatedAt",
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )?.toDate()?.time ?: 0L
                    if (cloudUpdated > prefs.updatedAtMillis) {
                        val cloudTheme = cloudSnap.getString("themeId") ?: prefs.themeId
                        val cloudLogo = cloudSnap.getString("logoId") ?: prefs.logoId
                        val cloudName = cloudSnap.getString("displayName") ?: prefs.userName
                        val cloudOrder = (cloudSnap.get("dashboardOrder") as? List<*>)
                            ?.filterIsInstance<String>()?.takeIf { it.isNotEmpty() } ?: prefs.dashboardOrder
                        val cloudHidden = (cloudSnap.get("hiddenCards") as? List<*>)
                            ?.filterIsInstance<String>() ?: prefs.hiddenCards
                        merged = merged.copy(
                            preferences = prefs.copy(
                                themeId = cloudTheme,
                                logoId = cloudLogo,
                                userName = cloudName,
                                rotationEnabled = cloudSnap.getBoolean("rotationEnabled") ?: prefs.rotationEnabled,
                                autoLockSeconds = (cloudSnap.getLong("autoLockSeconds") ?: prefs.autoLockSeconds.toLong()).toInt(),
                                dashboardOrder = cloudOrder,
                                hiddenCards = cloudHidden,
                                updatedAtMillis = cloudUpdated
                            )
                        )
                        pulled++
                    } else {
                        val updateMap = mapOf(
                            "displayName" to prefs.userName.take(80),
                            "themeId" to prefs.themeId.take(40),
                            "logoId" to prefs.logoId.take(40),
                            "onboardingDone" to prefs.onboardingDone,
                            "rotationEnabled" to prefs.rotationEnabled,
                            "autoLockSeconds" to prefs.autoLockSeconds.coerceIn(0, 3600),
                            "dashboardOrder" to prefs.dashboardOrder.take(20),
                            "hiddenCards" to prefs.hiddenCards.take(20),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        userDocRef.update(updateMap).await()
                        pushed++
                    }
                }
            }

            // 2. Reminders
            if (includeReminders) {
                val col = userDocRef.collection("reminders")
                val cloudDocs = col.get().await().documents.associateBy { it.id }
                val localMap = local.reminders.associateBy { sanitizeId(it.id) }.toMutableMap()

                for ((id, item) in localMap.toMap()) {
                    val cDoc = cloudDocs[id]
                    val cTime = cDoc?.getLong("clientUpdatedAt") ?: 0L
                    if (cDoc == null) {
                        col.document(id).set(reminderCreateMap(uid, item)).await()
                        pushed++
                    } else if (item.updatedAtMillis > cTime) {
                        col.document(id).update(reminderUpdateMap(item)).await()
                        pushed++
                    } else if (cTime > item.updatedAtMillis) {
                        localMap[id] = docToReminder(id, cDoc)
                        pulled++
                    }
                }
                for ((id, cDoc) in cloudDocs) {
                    if (!localMap.containsKey(id)) {
                        localMap[id] = docToReminder(id, cDoc)
                        pulled++
                    }
                }
                merged = merged.copy(reminders = localMap.values.sortedBy { it.hour * 60 + it.minute })
            }

            // 3. Message Presets
            if (includePresets) {
                val col = userDocRef.collection("messagePresets")
                val cloudDocs = col.get().await().documents.associateBy { it.id }
                val localMap = local.presets.associateBy { sanitizeId(it.id) }.toMutableMap()

                for ((id, p) in localMap.toMap()) {
                    val cDoc = cloudDocs[id]
                    val cTime = cDoc?.getLong("clientUpdatedAt") ?: 0L
                    if (cDoc == null) {
                        col.document(id).set(
                            mapOf(
                                "userId" to uid,
                                "name" to p.name.take(80).ifBlank { "Preset" },
                                "messages" to p.messages.take(100),
                                "respectful" to p.respectful,
                                "rotationEnabled" to p.rotationEnabled,
                                "clientUpdatedAt" to p.updatedAtMillis,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                        pushed++
                    } else if (p.updatedAtMillis > cTime) {
                        col.document(id).update(
                            mapOf(
                                "name" to p.name.take(80).ifBlank { "Preset" },
                                "messages" to p.messages.take(100),
                                "respectful" to p.respectful,
                                "rotationEnabled" to p.rotationEnabled,
                                "clientUpdatedAt" to p.updatedAtMillis,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                        pushed++
                    } else if (cTime > p.updatedAtMillis) {
                        localMap[id] = docToPreset(id, cDoc)
                        pulled++
                    }
                }
                for ((id, cDoc) in cloudDocs) {
                    if (!localMap.containsKey(id)) {
                        localMap[id] = docToPreset(id, cDoc)
                        pulled++
                    }
                }
                merged = merged.copy(presets = localMap.values.toList())
            }

            // 4. Entries (Notes, Shayari, Quotes, Diary, Letters)
            if (includeEntries) {
                val col = userDocRef.collection("entries")
                val cloudDocs = col.get().await().documents.associateBy { it.id }
                val localMap = local.entries.associateBy { sanitizeId(it.id) }.toMutableMap()

                for ((id, e) in localMap.toMap()) {
                    val cDoc = cloudDocs[id]
                    val cTime = cDoc?.getLong("clientUpdatedAt") ?: 0L
                    if (cDoc == null) {
                        col.document(id).set(entryCreateMap(uid, e)).await()
                        pushed++
                    } else if (e.updatedAtMillis > cTime) {
                        col.document(id).update(entryUpdateMap(e)).await()
                        pushed++
                    } else if (cTime > e.updatedAtMillis) {
                        localMap[id] = docToEntry(id, cDoc)
                        pulled++
                    }
                }
                for ((id, cDoc) in cloudDocs) {
                    if (!localMap.containsKey(id)) {
                        localMap[id] = docToEntry(id, cDoc)
                        pulled++
                    }
                }
                merged = merged.copy(entries = localMap.values.sortedByDescending { it.dateMillis })
            }

            // 5. Albums metadata
            if (includeAlbums) {
                val col = userDocRef.collection("albums")
                val cloudDocs = col.get().await().documents.associateBy { it.id }
                val localMap = local.albums.associateBy { sanitizeId(it.id) }.toMutableMap()

                for ((id, a) in localMap.toMap()) {
                    val count = local.mediaItems.count { it.albumId == a.id && !it.deleted }
                    val cDoc = cloudDocs[id]
                    val cTime = cDoc?.getLong("clientUpdatedAt") ?: 0L
                    if (cDoc == null) {
                        col.document(id).set(
                            mapOf(
                                "userId" to uid,
                                "name" to a.name.take(80).ifBlank { "Album" },
                                "itemCount" to count,
                                "clientUpdatedAt" to a.updatedAtMillis,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                        pushed++
                    } else if (a.updatedAtMillis > cTime) {
                        col.document(id).update(
                            mapOf(
                                "name" to a.name.take(80).ifBlank { "Album" },
                                "itemCount" to count,
                                "clientUpdatedAt" to a.updatedAtMillis,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                        pushed++
                    } else if (cTime > a.updatedAtMillis) {
                        localMap[id] = GalleryAlbum(
                            id = id,
                            name = cDoc.getString("name") ?: a.name,
                            updatedAtMillis = cTime
                        )
                        pulled++
                    }
                }
                for ((id, cDoc) in cloudDocs) {
                    if (!localMap.containsKey(id)) {
                        localMap[id] = GalleryAlbum(
                            id = id,
                            name = cDoc.getString("name") ?: "Album",
                            updatedAtMillis = cDoc.getLong("clientUpdatedAt") ?: 0L
                        )
                        pulled++
                    }
                }
                merged = merged.copy(albums = localMap.values.toList())
            }

            // 6. Playlists metadata
            if (includePlaylists) {
                val col = userDocRef.collection("playlists")
                val cloudDocs = col.get().await().documents.associateBy { it.id }
                val localMap = local.playlists.associateBy { sanitizeId(it.id) }.toMutableMap()
                val tracksById = local.tracks.associateBy { it.id }

                for ((id, p) in localMap.toMap()) {
                    val titles = p.trackIds.mapNotNull { tracksById[it]?.title }.take(500)
                    val cDoc = cloudDocs[id]
                    val cTime = cDoc?.getLong("clientUpdatedAt") ?: 0L
                    if (cDoc == null) {
                        col.document(id).set(
                            mapOf(
                                "userId" to uid,
                                "name" to p.name.take(80).ifBlank { "Playlist" },
                                "trackTitles" to titles,
                                "clientUpdatedAt" to p.updatedAtMillis,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                        pushed++
                    } else if (p.updatedAtMillis > cTime) {
                        col.document(id).update(
                            mapOf(
                                "name" to p.name.take(80).ifBlank { "Playlist" },
                                "trackTitles" to titles,
                                "clientUpdatedAt" to p.updatedAtMillis,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                        pushed++
                    } else if (cTime > p.updatedAtMillis) {
                        localMap[id] = MusicPlaylist(
                            id = id,
                            name = cDoc.getString("name") ?: p.name,
                            trackIds = p.trackIds,
                            updatedAtMillis = cTime
                        )
                        pulled++
                    }
                }
                for ((id, cDoc) in cloudDocs) {
                    if (!localMap.containsKey(id)) {
                        localMap[id] = MusicPlaylist(
                            id = id,
                            name = cDoc.getString("name") ?: "Playlist",
                            trackIds = emptyList(),
                            updatedAtMillis = cDoc.getLong("clientUpdatedAt") ?: 0L
                        )
                        pulled++
                    }
                }
                merged = merged.copy(playlists = localMap.values.toList())
            }

            Result.success(SyncMergeResult(merged, pushed, pulled))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }

    private fun reminderCreateMap(uid: String, r: ReminderItem): Map<String, Any> = mapOf(
        "userId" to uid,
        "category" to r.category,
        "title" to r.title.take(120).ifBlank { "Reminder" },
        "description" to r.description.take(400),
        "hour" to r.hour.coerceIn(0, 23),
        "minute" to r.minute.coerceIn(0, 59),
        "repeatMode" to r.repeatMode,
        "weekdaysMask" to r.weekdaysMask.coerceIn(0, 127),
        "enabled" to r.enabled,
        "soundEnabled" to r.soundEnabled,
        "vibrationEnabled" to r.vibrationEnabled,
        "presetCategoryId" to r.presetCategoryId.take(128),
        "customMessage" to r.customMessage.take(300),
        "rotateMessages" to r.rotateMessages,
        "clientUpdatedAt" to r.updatedAtMillis,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun reminderUpdateMap(r: ReminderItem): Map<String, Any> = mapOf(
        "category" to r.category,
        "title" to r.title.take(120).ifBlank { "Reminder" },
        "description" to r.description.take(400),
        "hour" to r.hour.coerceIn(0, 23),
        "minute" to r.minute.coerceIn(0, 59),
        "repeatMode" to r.repeatMode,
        "weekdaysMask" to r.weekdaysMask.coerceIn(0, 127),
        "enabled" to r.enabled,
        "soundEnabled" to r.soundEnabled,
        "vibrationEnabled" to r.vibrationEnabled,
        "presetCategoryId" to r.presetCategoryId.take(128),
        "customMessage" to r.customMessage.take(300),
        "rotateMessages" to r.rotateMessages,
        "clientUpdatedAt" to r.updatedAtMillis,
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun docToReminder(id: String, doc: DocumentSnapshot): ReminderItem = ReminderItem(
        id = id,
        category = doc.getString("category") ?: "CUSTOM",
        title = doc.getString("title") ?: "Reminder",
        description = doc.getString("description") ?: "",
        hour = (doc.getLong("hour") ?: 7L).toInt().coerceIn(0, 23),
        minute = (doc.getLong("minute") ?: 0L).toInt().coerceIn(0, 59),
        repeatMode = doc.getString("repeatMode") ?: "DAILY",
        weekdaysMask = (doc.getLong("weekdaysMask") ?: 127L).toInt().coerceIn(0, 127),
        enabled = doc.getBoolean("enabled") ?: true,
        soundEnabled = doc.getBoolean("soundEnabled") ?: true,
        vibrationEnabled = doc.getBoolean("vibrationEnabled") ?: true,
        presetCategoryId = doc.getString("presetCategoryId") ?: "",
        customMessage = doc.getString("customMessage") ?: "",
        rotateMessages = doc.getBoolean("rotateMessages") ?: true,
        updatedAtMillis = doc.getLong("clientUpdatedAt") ?: 0L
    )

    private fun docToPreset(id: String, doc: DocumentSnapshot): MessagePresetCategory =
        MessagePresetCategory(
            id = id,
            name = doc.getString("name") ?: "Preset",
            respectful = doc.getBoolean("respectful") ?: false,
            rotationEnabled = doc.getBoolean("rotationEnabled") ?: true,
            messages = (doc.get("messages") as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
            updatedAtMillis = doc.getLong("clientUpdatedAt") ?: 0L
        )

    private fun entryCreateMap(uid: String, e: CollectionEntry): Map<String, Any> = mapOf(
        "userId" to uid,
        "kind" to e.kind,
        "title" to e.title.take(160),
        "body" to e.body.take(10000),
        "category" to e.category.take(80),
        "author" to e.author.take(100),
        "pinned" to e.pinned,
        "favorite" to e.favorite,
        "dateMillis" to e.dateMillis,
        "clientUpdatedAt" to e.updatedAtMillis,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun entryUpdateMap(e: CollectionEntry): Map<String, Any> = mapOf(
        "kind" to e.kind,
        "title" to e.title.take(160),
        "body" to e.body.take(10000),
        "category" to e.category.take(80),
        "author" to e.author.take(100),
        "pinned" to e.pinned,
        "favorite" to e.favorite,
        "dateMillis" to e.dateMillis,
        "clientUpdatedAt" to e.updatedAtMillis,
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun docToEntry(id: String, doc: DocumentSnapshot): CollectionEntry = CollectionEntry(
        id = id,
        kind = doc.getString("kind") ?: "NOTE",
        title = doc.getString("title") ?: "",
        body = doc.getString("body") ?: "",
        category = doc.getString("category") ?: "General",
        author = doc.getString("author") ?: "",
        pinned = doc.getBoolean("pinned") ?: false,
        favorite = doc.getBoolean("favorite") ?: false,
        dateMillis = doc.getLong("dateMillis") ?: System.currentTimeMillis(),
        updatedAtMillis = doc.getLong("clientUpdatedAt") ?: 0L
    )
}
