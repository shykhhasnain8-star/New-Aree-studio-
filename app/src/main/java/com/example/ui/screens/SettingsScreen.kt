package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import com.example.SyncStatus
import com.example.cloud.onGoogleSignInClicked
import com.example.cloud.signOutGoogle
import com.example.data.AreeAppSnapshot
import com.example.data.CategoryNotifSettings
import com.example.data.ReminderCategory
import com.example.data.WidgetPreferences
import com.example.ui.components.MagneticButton
import com.example.ui.components.ToggleSquash
import com.example.ui.theme.AreeLogos
import com.example.ui.theme.AreeThemes
import com.example.ui.theme.DancingScriptFamily
import com.example.ui.theme.LocalAreeThemeSpec
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class SettingsPage(val title: String) {
    HUB("Settings"),
    THEMES("Themes & Typography"),
    LOGOS("App Logo"),
    NOTIFICATIONS("Sounds & Notifications"),
    LOCK("Vault & Diary Lock"),
    WIDGETS("Widget Studio"),
    CLOUD("Account & Cloud Sync"),
    BACKUP("Backup & Restore"),
    STORAGE("Storage & Permissions"),
    ABOUT("About Aree")
}

@Composable
fun SettingsScreen(
    snapshot: AreeAppSnapshot,
    syncStatus: SyncStatus,
    vaultBytes: Long,
    musicBytes: Long,
    voiceBytes: Long,
    onApplyTheme: (String) -> Unit,
    onApplyLogo: (String) -> Unit,
    onFontStyle: (String) -> Unit,
    onUpdateNotifSetting: (String, CategoryNotifSettings) -> Unit,
    onUpdateWidgetPrefs: (WidgetPreferences) -> Unit,
    onUpdatePrefs: (com.example.data.AreePreferences) -> Unit,
    onSetPin: (String) -> Unit,
    onRunCloudSync: (Boolean, Boolean, Boolean, Boolean, Boolean, Boolean) -> Unit,
    onExportBackup: (Boolean, Boolean, Boolean, Boolean, Boolean, Boolean) -> String,
    onImportBackup: (String) -> Result<String>,
    onToast: (String) -> Unit,
    onBack: () -> Unit
) {
    var page by remember { mutableStateOf(SettingsPage.HUB) }
    BackHandler {
        if (page == SettingsPage.HUB) onBack() else page = SettingsPage.HUB
    }

    val spec = LocalAreeThemeSpec.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp)
    ) {
        Spacer(modifier = Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 8.dp)) {
            IconButton(onClick = { if (page == SettingsPage.HUB) onBack() else page = SettingsPage.HUB }) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Text(page.title, style = MaterialTheme.typography.headlineSmall)
        }

        when (page) {
            SettingsPage.HUB -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item { SettingsRow(Icons.Outlined.Palette, "Appearance & 12 Themes", AreeThemes.byId(snapshot.preferences.themeId).name) { page = SettingsPage.THEMES } }
                item { SettingsRow(Icons.Outlined.Style, "App Logo Designs", "${AreeLogos.byId(snapshot.preferences.logoId).name} (6 designs)") { page = SettingsPage.LOGOS } }
                item { SettingsRow(Icons.Outlined.NotificationsActive, "Notifications, Sounds & Vibration", "Per-category audio & styles") { page = SettingsPage.NOTIFICATIONS } }
                item { SettingsRow(Icons.Outlined.Lock, "Gallery & Diary Lock", if (snapshot.preferences.pinHash.isNotBlank()) "PIN enabled" else "Set up vault PIN") { page = SettingsPage.LOCK } }
                item { SettingsRow(Icons.Outlined.Widgets, "Home Screen Widget Studio", "Customize colors, text & theme") { page = SettingsPage.WIDGETS } }
                item {
                    val user = Firebase.auth.currentUser
                    SettingsRow(Icons.Outlined.CloudSync, "Account & Cloud Sync", user?.email ?: "Not signed in · Google Sign-In") { page = SettingsPage.CLOUD }
                }
                item { SettingsRow(Icons.Outlined.Backup, "Backup & Restore", "Selective local JSON & cloud backup") { page = SettingsPage.BACKUP } }
                item { SettingsRow(Icons.Outlined.Storage, "Storage & Permissions", "Encrypted vault & Android permissions") { page = SettingsPage.STORAGE } }
                item { SettingsRow(Icons.Outlined.Info, "About Aree", "Everything for u my heart · v1.0") { page = SettingsPage.ABOUT } }
                item { Spacer(modifier = Modifier.height(92.dp)) }
            }

            SettingsPage.THEMES -> LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Text("Typography Style", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("romantic" to "Playfair", "editorial" to "Cormorant", "modern" to "Inter").forEach { (id, lbl) ->
                            FilterChip(
                                selected = snapshot.preferences.fontStyle == id,
                                onClick = { onFontStyle(id) },
                                label = { Text(lbl) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("12 Complete Themes", style = MaterialTheme.typography.titleMedium)
                }
                items(AreeThemes.all, key = { it.id }) { theme ->
                    val selected = snapshot.preferences.themeId == theme.id
                    Surface(
                        color = theme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) theme.colorScheme.primary else theme.cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onApplyTheme(theme.id) }
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(theme.name, style = MaterialTheme.typography.titleMedium, color = theme.colorScheme.onSurface)
                                Text(theme.mood, style = MaterialTheme.typography.bodySmall, color = theme.colorScheme.onSurfaceVariant)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(theme.swatchA, theme.swatchB, theme.swatchC).forEach { c ->
                                        Box(modifier = Modifier.size(18.dp).clip(CircleShape).background(c).border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape))
                                    }
                                }
                            }
                            if (selected) {
                                Icon(Icons.Outlined.CheckCircle, contentDescription = "Selected", tint = theme.colorScheme.primary)
                            }
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(92.dp)) }
            }

            SettingsPage.LOGOS -> LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Text(
                        "Pick a launcher icon in the Aree design family. The app name stays \"Aree\" and switching themes will never overwrite your logo.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                items(AreeLogos.all, key = { it.id }) { variant ->
                    val selected = snapshot.preferences.logoId == variant.id
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) variant.accentHex else spec.cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onApplyLogo(variant.id) }
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Image(
                                painter = painterResource(variant.previewRes),
                                contentDescription = variant.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(16.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(variant.name, style = MaterialTheme.typography.titleMedium)
                                Text(variant.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (selected) Icon(Icons.Outlined.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(92.dp)) }
            }

            SettingsPage.NOTIFICATIONS -> {
                var activeCat by remember { mutableStateOf(ReminderCategory.NAMAZ) }
                val setting = snapshot.preferences.notifSettings[activeCat.name] ?: CategoryNotifSettings(category = activeCat.name)
                val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                    if (uri != null) {
                        runCatching {
                            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        onUpdateNotifSetting(activeCat.name, setting.copy(soundUri = uri.toString(), soundLabel = "Custom Audio"))
                        onToast("Custom notification sound applied")
                    }
                }

                LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    item {
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ReminderCategory.entries.forEach { cat ->
                                FilterChip(selected = activeCat == cat, onClick = { activeCat = cat }, label = { Text(cat.label) })
                            }
                        }
                    }
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(22.dp),
                            border = BorderStroke(1.dp, spec.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("${activeCat.label} Notification Sound", style = MaterialTheme.typography.titleMedium)
                                Text("Current: ${setting.soundLabel}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = {
                                        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                                        onUpdateNotifSetting(activeCat.name, setting.copy(soundUri = uri.toString(), soundLabel = "System Notification"))
                                    }) { Text("Default") }
                                    OutlinedButton(onClick = {
                                        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                                        onUpdateNotifSetting(activeCat.name, setting.copy(soundUri = uri.toString(), soundLabel = "Alarm Tone"))
                                    }) { Text("Alarm") }
                                    OutlinedButton(onClick = { audioPicker.launch(arrayOf("audio/*")) }) { Text("Storage") }
                                }
                                OutlinedButton(onClick = {
                                    try {
                                        val uri = setting.soundUri.takeIf { it.isNotBlank() }?.let(Uri::parse)
                                            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                                        RingtoneManager.getRingtone(context, uri)?.play()
                                    } catch (_: Exception) { onToast("Unable to preview sound") }
                                }) {
                                    Icon(Icons.Outlined.PlayArrow, null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text("Preview Sound")
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Vibration")
                                    ToggleSquash(checked = setting.vibrationEnabled, onCheckedChange = { onUpdateNotifSetting(activeCat.name, setting.copy(vibrationEnabled = it)) })
                                }
                                Text("Vibration Pattern", style = MaterialTheme.typography.labelLarge)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("gentle" to "Gentle", "standard" to "Standard", "heartbeat" to "Heartbeat").forEach { (k, lbl) ->
                                        FilterChip(selected = setting.vibrationPattern == k, onClick = {
                                            onUpdateNotifSetting(activeCat.name, setting.copy(vibrationPattern = k))
                                        }, label = { Text(lbl) })
                                    }
                                }
                                Text("Notification Style", style = MaterialTheme.typography.labelLarge)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("compact" to "Compact", "expanded" to "Expanded").forEach { (k, lbl) ->
                                        FilterChip(selected = setting.style == k, onClick = {
                                            onUpdateNotifSetting(activeCat.name, setting.copy(style = k))
                                        }, label = { Text(lbl) })
                                    }
                                }
                            }
                        }
                    }
                    item { Spacer(modifier = Modifier.height(92.dp)) }
                }
            }

            SettingsPage.LOCK -> {
                var newPin by remember { mutableStateOf("") }
                val p = snapshot.preferences
                LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(22.dp), border = BorderStroke(1.dp, spec.cardBorder), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(if (p.pinHash.isBlank()) "Create Vault PIN" else "Change Vault PIN", style = MaterialTheme.typography.titleMedium)
                                OutlinedTextField(value = newPin, onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) newPin = it }, label = { Text("4–8 digit PIN") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                MagneticButton(onClick = {
                                    if (newPin.length >= 4) { onSetPin(newPin); newPin = "" }
                                    else onToast("Enter at least 4 digits")
                                }, modifier = Modifier.fillMaxWidth()) { Text("Save PIN") }
                            }
                        }
                    }
                    item {
                        Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(22.dp), border = BorderStroke(1.dp, spec.cardBorder), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Biometric Unlock")
                                    ToggleSquash(checked = p.biometricEnabled, onCheckedChange = { onUpdatePrefs(p.copy(biometricEnabled = it)) })
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Lock Personal Diary")
                                    ToggleSquash(checked = p.diaryLockEnabled, onCheckedChange = { onUpdatePrefs(p.copy(diaryLockEnabled = it)) })
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Block Screenshots (FLAG_SECURE)")
                                    ToggleSquash(checked = p.screenshotProtection, onCheckedChange = { onUpdatePrefs(p.copy(screenshotProtection = it)) })
                                }
                                Text("Auto-lock Duration", style = MaterialTheme.typography.labelLarge)
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(0 to "Immediate", 30 to "30s", 60 to "1 min", 300 to "5 min").forEach { (sec, lbl) ->
                                        FilterChip(selected = p.autoLockSeconds == sec, onClick = { onUpdatePrefs(p.copy(autoLockSeconds = sec)) }, label = { Text(lbl) })
                                    }
                                }
                            }
                        }
                    }
                }
            }

            SettingsPage.WIDGETS -> {
                var wp by remember { mutableStateOf(snapshot.preferences.widgetPrefs) }
                val palettePresets = listOf(
                    Triple("#2A1420", "#FFF5F7", "#F48FB1") to "Rosewood",
                    Triple("#072918", "#EDFBF3", "#6EE7B7") to "Emerald",
                    Triple("#15162B", "#F1F0FF", "#C4B5FD") to "Lavender",
                    Triple("#2A0B13", "#FFF1F2", "#FDA4AF") to "Burgundy",
                    Triple("#FAF0E4", "#2B1E16", "#B76E79") to "Champagne"
                )
                LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        val previewBg = runCatching { Color(android.graphics.Color.parseColor(wp.bgHex)) }.getOrDefault(MaterialTheme.colorScheme.surfaceContainer)
                        val previewFg = runCatching { Color(android.graphics.Color.parseColor(wp.textHex)) }.getOrDefault(MaterialTheme.colorScheme.onSurface)
                        val previewAcc = runCatching { Color(android.graphics.Color.parseColor(wp.accentHex)) }.getOrDefault(MaterialTheme.colorScheme.primary)
                        Surface(
                            color = previewBg.copy(alpha = (wp.alphaPercent / 100f).coerceIn(0.3f, 1f)),
                            shape = RoundedCornerShape(24.dp),
                            border = BorderStroke(1.dp, previewAcc.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("LIVE PREVIEW", style = MaterialTheme.typography.labelMedium, color = previewAcc)
                                Text(wp.customMessage.ifBlank { "Everything for u my heart" }, style = MaterialTheme.typography.titleLarge.copy(fontFamily = DancingScriptFamily), color = previewFg)
                                Text("Category: ${ReminderCategory.fromString(wp.selectedCategory).label} · ${wp.alphaPercent}% opacity", style = MaterialTheme.typography.labelSmall, color = previewFg.copy(alpha = 0.8f))
                                Text("Long-press your Android home screen to add Clock, Next Reminder, Message, or Music widgets.", style = MaterialTheme.typography.bodySmall, color = previewFg.copy(alpha = 0.72f))
                            }
                        }
                    }
                    item {
                        Text("Widget Color Theme", style = MaterialTheme.typography.labelLarge)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            palettePresets.forEach { (colors, label) ->
                                FilterChip(
                                    selected = wp.bgHex == colors.first,
                                    onClick = { wp = wp.copy(bgHex = colors.first, textHex = colors.second, accentHex = colors.third) },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                    item {
                        Text("Background Opacity: ${wp.alphaPercent}%", style = MaterialTheme.typography.labelLarge)
                        Slider(
                            value = wp.alphaPercent.toFloat(),
                            onValueChange = { wp = wp.copy(alphaPercent = it.toInt().coerceIn(30, 100)) },
                            valueRange = 30f..100f
                        )
                    }
                    item {
                        Text("Font Style", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("romantic" to "Script", "serif" to "Serif", "modern" to "Clean").forEach { (id, lbl) ->
                                FilterChip(selected = wp.fontStyle == id, onClick = { wp = wp.copy(fontStyle = id) }, label = { Text(lbl) })
                            }
                        }
                    }
                    item {
                        Text("Featured Reminder Category", style = MaterialTheme.typography.labelLarge)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ReminderCategory.entries.forEach { cat ->
                                FilterChip(selected = wp.selectedCategory == cat.name, onClick = { wp = wp.copy(selectedCategory = cat.name) }, label = { Text(cat.label) })
                            }
                        }
                    }
                    item {
                        OutlinedTextField(
                            value = wp.customMessage,
                            onValueChange = { wp = wp.copy(customMessage = it) },
                            label = { Text("Custom widget message") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        MagneticButton(onClick = { onUpdateWidgetPrefs(wp) }, modifier = Modifier.fillMaxWidth()) {
                            Text("Apply & Refresh Home Widgets")
                        }
                    }
                    item { Spacer(modifier = Modifier.height(92.dp)) }
                }
            }

            SettingsPage.CLOUD -> {
                var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
                var authError by remember { mutableStateOf<String?>(null) }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    item {
                        Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(22.dp), border = BorderStroke(1.dp, spec.cardBorder), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    if (currentUser != null) "Signed in as ${currentUser?.displayName ?: currentUser?.email}" else "Sign in with Google",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    if (currentUser != null) currentUser?.email ?: ""
                                    else "Sync reminders, custom presets, themes, logos, notes, poetry, diary, album & playlist metadata safely across devices. Local data is never deleted on sign-out.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (currentUser == null) {
                                    MagneticButton(
                                        onClick = {
                                            authError = null
                                            onGoogleSignInClicked(
                                                context = context,
                                                credentialManager = credentialManager,
                                                scope = scope,
                                                onAuthSuccess = { u -> currentUser = u; onToast("Signed in cleanly") },
                                                onAuthError = { msg -> authError = msg },
                                                onAuthCancelled = { authError = "Sign-in cancelled." }
                                            )
                                        },
                                        modifier = Modifier.fillMaxWidth().testTag("google_sign_in_button")
                                    ) { Text("Sign in with Google") }
                                } else {
                                    MagneticButton(
                                        onClick = { onRunCloudSync(true, true, true, true, true, true) },
                                        enabled = syncStatus !is SyncStatus.Syncing,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        if (syncStatus is SyncStatus.Syncing) {
                                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                        } else {
                                            Text("Sync Now with Cloud")
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            signOutGoogle(credentialManager, scope) {
                                                currentUser = null
                                                onToast("Signed out — local data preserved")
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) { Text("Sign Out") }
                                }
                                if (authError != null) Text(authError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                                when (syncStatus) {
                                    is SyncStatus.Success -> Text(syncStatus.message, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
                                    is SyncStatus.Error -> Text(syncStatus.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                                    else -> Unit
                                }
                            }
                        }
                    }
                    item {
                        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                            Text(
                                "Note: Private photos, videos, voice notes & music binary files remain encrypted locally on your device. Firebase Storage cloud binary upload requires manual setup in the Firebase Console.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
            }

            SettingsPage.BACKUP -> {
                var incPrefs by remember { mutableStateOf(true) }
                var incRem by remember { mutableStateOf(true) }
                var incPre by remember { mutableStateOf(true) }
                var incEnt by remember { mutableStateOf(true) }
                var incAlb by remember { mutableStateOf(true) }
                var incPly by remember { mutableStateOf(true) }

                val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
                    if (uri != null) {
                        val payload = onExportBackup(incPrefs, incRem, incPre, incEnt, incAlb, incPly)
                        runCatching {
                            context.contentResolver.openOutputStream(uri)?.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                        }.onSuccess { onToast("Verified backup exported") }.onFailure { onToast("Backup export failed") }
                    }
                }
                val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                    if (uri != null) {
                        val raw = runCatching {
                            context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) } ?: ""
                        }.getOrDefault("")
                        onImportBackup(raw).onSuccess { onToast(it) }.onFailure { onToast(it.localizedMessage ?: "Restore failed") }
                    }
                }

                LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(22.dp), border = BorderStroke(1.dp, spec.cardBorder), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("Choose data to include", style = MaterialTheme.typography.titleMedium)
                                CheckRow("Preferences & Themes", incPrefs) { incPrefs = it }
                                CheckRow("Reminders & Namaz Times", incRem) { incRem = it }
                                CheckRow("Custom Message Presets", incPre) { incPre = it }
                                CheckRow("Notes, Shayari, Quotes & Diary", incEnt) { incEnt = it }
                                CheckRow("Album Metadata (no raw photos)", incAlb) { incAlb = it }
                                CheckRow("Playlist Metadata (no raw audio)", incPly) { incPly = it }
                                if (snapshot.preferences.lastBackupMillis > 0L) {
                                    Text(
                                        "Last synced/backed up: ${SimpleDateFormat("d MMM · hh:mm a", Locale.getDefault()).format(Date(snapshot.preferences.lastBackupMillis))}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                    item {
                        Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Auto-Backup Reminder", style = MaterialTheme.typography.titleSmall)
                                    Text("Keep automatic cloud sync preference enabled", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                ToggleSquash(
                                    checked = snapshot.preferences.autoBackupEnabled,
                                    onCheckedChange = { onUpdatePrefs(snapshot.preferences.copy(autoBackupEnabled = it)) }
                                )
                            }
                        }
                    }
                    item {
                        MagneticButton(onClick = { exportLauncher.launch("aree_backup.json") }, modifier = Modifier.fillMaxWidth()) {
                            Text("Export Verified Local Backup (JSON)")
                        }
                    }
                    item {
                        OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) }, modifier = Modifier.fillMaxWidth()) {
                            Text("Restore from Local Backup")
                        }
                    }
                    item {
                        OutlinedButton(onClick = { onRunCloudSync(incPrefs, incRem, incPre, incEnt, incAlb, incPly) }, modifier = Modifier.fillMaxWidth()) {
                            Text("Backup Selected Data to Cloud")
                        }
                    }
                    item { Spacer(modifier = Modifier.height(92.dp)) }
                }
            }

            SettingsPage.STORAGE -> {
                val notifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                } else true
                val micGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(22.dp), border = BorderStroke(1.dp, spec.cardBorder), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Local Encrypted Storage", style = MaterialTheme.typography.titleMedium)
                                Text("Private Gallery Vault: ${formatMb(vaultBytes)}")
                                Text("Music Library: ${formatMb(musicBytes)}")
                                Text("Voice Notes: ${formatMb(voiceBytes)}")
                            }
                        }
                    }
                    item {
                        Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(22.dp), border = BorderStroke(1.dp, spec.cardBorder), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Permissions Status", style = MaterialTheme.typography.titleMedium)
                                Text("Notifications: ${if (notifGranted) "Granted" else "Not granted"}")
                                Text("Microphone (Voice Notes): ${if (micGranted) "Granted" else "Ask when recording"}")
                                Text("Photos & Music: Zero-permission Photo Picker & SAF")
                                OutlinedButton(onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
                                    }
                                }) { Text("Open App Settings") }
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                    OutlinedButton(onClick = {
                                        runCatching { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
                                    }) { Text("Battery Optimization Settings") }
                                }
                            }
                        }
                    }
                }
            }

            SettingsPage.ABOUT -> Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, spec.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Outlined.Security, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
                    Text("Aree", style = MaterialTheme.typography.displaySmall)
                    Text("Everything for u my heart", style = MaterialTheme.typography.headlineMedium.copy(fontFamily = DancingScriptFamily), color = MaterialTheme.colorScheme.primary)
                    Text("Version 1.0 · Private, Offline-First Personal Lifestyle Sanctuary", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        "Crafted with 12 complete themes, 6 cohesive logo designs, native AlarmManager reminders, encrypted AES-256 vault, local music playback service, journal collections, real Android home screen widgets, and Firebase Cloud Sync.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    val spec = LocalAreeThemeSpec.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.92f),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, spec.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun CheckRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().clickable { onChange(!checked) }, verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = onChange)
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

private fun formatMb(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return "%.1f KB".format(kb)
    return "%.2f MB".format(kb / 1024.0)
}
