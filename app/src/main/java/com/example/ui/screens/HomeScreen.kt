package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DashboardCustomize
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AreeAppSnapshot
import com.example.data.EntryKind
import com.example.data.ReminderCategory
import com.example.reminders.ReminderScheduler
import com.example.ui.components.ToggleSquash
import com.example.ui.theme.AreeLogos
import com.example.ui.theme.CormorantGaramondFamily
import com.example.ui.theme.DancingScriptFamily
import com.example.ui.theme.LocalAreeThemeSpec
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val cardTitles = mapOf(
    "greeting" to "Welcome Greeting",
    "prayer" to "Next Prayer Reminder",
    "overview" to "Today's Overview",
    "upcoming" to "Upcoming Reminders",
    "quick_access" to "Quick Access",
    "quote" to "Daily Heart Line"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    snapshot: AreeAppSnapshot,
    onToggleReminder: (String, Boolean) -> Unit,
    onUpdateLayout: (List<String>, List<String>) -> Unit,
    onOpenTab: (String) -> Unit,
    onOpenPresets: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val spec = LocalAreeThemeSpec.current
    val logo = AreeLogos.byId(snapshot.preferences.logoId)
    var showCustomize by remember { mutableStateOf(false) }

    val order = snapshot.preferences.dashboardOrder.ifEmpty { cardTitles.keys.toList() }
    val hidden = snapshot.preferences.hiddenCards.toSet()
    val visibleCards = order.filterNot { it in hidden }

    val hourNow = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val greeting = when (hourNow) {
        in 4..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..20 -> "Good evening"
        else -> "Peaceful night"
    }
    val dateLabel = remember { SimpleDateFormat("EEEE · d MMMM yyyy", Locale.getDefault()).format(Date()) }

    val enabledReminders = snapshot.reminders.filter { it.enabled }
    val upcoming = enabledReminders
        .mapNotNull { r -> ReminderScheduler.computeNextTriggerMillis(r)?.let { r to it } }
        .sortedBy { it.second }
    val nextPrayer = upcoming.firstOrNull { it.first.category == ReminderCategory.NAMAZ.name }
        ?: snapshot.reminders.firstOrNull { it.category == ReminderCategory.NAMAZ.name }?.let { it to 0L }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Image(
                        painter = painterResource(logo.previewRes),
                        contentDescription = "Aree logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, spec.cardBorder, RoundedCornerShape(12.dp))
                    )
                    Column {
                        Text("Aree", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
                        Text(dateLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Row {
                    IconButton(
                        onClick = { showCustomize = true },
                        modifier = Modifier.testTag("home_customize_button")
                    ) {
                        Icon(Icons.Outlined.DashboardCustomize, contentDescription = "Customize dashboard", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("home_settings_button")
                    ) {
                        Icon(Icons.Outlined.Settings, contentDescription = "Open settings", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        items(visibleCards, key = { it }) { cardId ->
            when (cardId) {
                "greeting" -> Surface(
                    shape = RoundedCornerShape(26.dp),
                    border = BorderStroke(1.dp, spec.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f),
                                        MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.92f)
                                    )
                                )
                            )
                            .padding(22.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "$greeting, ${snapshot.preferences.userName}",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Everything for u my heart",
                                style = MaterialTheme.typography.titleLarge.copy(fontFamily = DancingScriptFamily),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${enabledReminders.size} active reminders · ${snapshot.mediaItems.count { !it.deleted }} private memories · ${snapshot.tracks.size} tracks",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                "prayer" -> nextPrayer?.let { (prayer, triggerMs) ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.92f),
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, spec.cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenTab("reminders") }
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.tertiaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Outlined.NightsStay, null, tint = MaterialTheme.colorScheme.tertiary)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("NEXT NAMAZ", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary)
                                Text(prayer.title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                                Text(
                                    text = if (prayer.enabled && triggerMs > 0L) {
                                        SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(triggerMs))
                                    } else {
                                        "%02d:%02d · Tap to configure & enable".format(prayer.hour, prayer.minute)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            ToggleSquash(
                                checked = prayer.enabled,
                                onCheckedChange = { onToggleReminder(prayer.id, it) }
                            )
                        }
                    }
                }

                "overview" -> Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OverviewStatPill(
                        label = "Active",
                        value = "${enabledReminders.size}",
                        sub = "of ${snapshot.reminders.size} reminders",
                        modifier = Modifier.weight(1f)
                    )
                    OverviewStatPill(
                        label = "Presets",
                        value = "${snapshot.presets.sumOf { it.messages.size }}",
                        sub = "in ${snapshot.presets.size} groups",
                        modifier = Modifier.weight(1f),
                        onClick = onOpenPresets
                    )
                    OverviewStatPill(
                        label = "Journal",
                        value = "${snapshot.entries.size}",
                        sub = "notes & poetry",
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenTab("collections") }
                    )
                }

                "upcoming" -> Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.9f),
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, spec.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Upcoming Reminders", style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = { onOpenTab("reminders") }) { Text("View all") }
                        }
                        if (upcoming.isEmpty()) {
                            Text(
                                "No active reminders yet. Enable your manual Namaz times or create a loving routine.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            upcoming.take(3).forEach { (r, ts) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Outlined.Alarm, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                        Column {
                                            Text(r.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                "${ReminderCategory.fromString(r.category).label} · ${SimpleDateFormat("hh:mm a, EEE", Locale.getDefault()).format(Date(ts))}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    ToggleSquash(checked = r.enabled, onCheckedChange = { onToggleReminder(r.id, it) })
                                }
                            }
                        }
                    }
                }

                "quick_access" -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Quick Access", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 4.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        QuickTile(Icons.Outlined.PhotoLibrary, "Gallery", "Private Vault", Modifier.weight(1f)) { onOpenTab("gallery") }
                        QuickTile(Icons.Outlined.MusicNote, "Music", "${snapshot.tracks.size} Tracks", Modifier.weight(1f)) { onOpenTab("music") }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        QuickTile(Icons.Outlined.AutoStories, "Journal", "Notes & Shayari", Modifier.weight(1f)) { onOpenTab("collections") }
                        QuickTile(Icons.Outlined.ChatBubbleOutline, "Presets", "Message Studio", Modifier.weight(1f), onOpenPresets)
                    }
                }

                "quote" -> {
                    val line = snapshot.entries.firstOrNull {
                        (it.kind == EntryKind.SHAYARI.name || it.kind == EntryKind.QUOTE.name) && it.favorite
                    } ?: snapshot.entries.firstOrNull { it.kind == EntryKind.SHAYARI.name || it.kind == EntryKind.QUOTE.name }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, spec.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("FOR MY HEART", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Text(
                                text = line?.body ?: "Everything for u my heart — keep every gentle moment close.",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = CormorantGaramondFamily,
                                    fontStyle = FontStyle.Italic
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(96.dp)) }
    }

    if (showCustomize) {
        ModalBottomSheet(onDismissRequest = { showCustomize = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Customize Dashboard", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Reorder sections or hide cards you prefer to keep minimal.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                order.forEachIndexed { idx, id ->
                    val isHidden = id in hidden
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(cardTitles[id] ?: id, style = MaterialTheme.typography.titleSmall)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    enabled = idx > 0,
                                    onClick = {
                                        val m = order.toMutableList()
                                        val tmp = m[idx - 1]; m[idx - 1] = m[idx]; m[idx] = tmp
                                        onUpdateLayout(m, hidden.toList())
                                    }
                                ) { Icon(Icons.Outlined.ArrowUpward, contentDescription = "Move up") }
                                IconButton(
                                    enabled = idx < order.lastIndex,
                                    onClick = {
                                        val m = order.toMutableList()
                                        val tmp = m[idx + 1]; m[idx + 1] = m[idx]; m[idx] = tmp
                                        onUpdateLayout(m, hidden.toList())
                                    }
                                ) { Icon(Icons.Outlined.ArrowDownward, contentDescription = "Move down") }
                                IconButton(onClick = {
                                    val h = hidden.toMutableSet()
                                    if (isHidden) h.remove(id) else h.add(id)
                                    onUpdateLayout(order, h.toList())
                                }) {
                                    Icon(
                                        if (isHidden) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                        contentDescription = "Toggle visibility",
                                        tint = if (isHidden) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun OverviewStatPill(
    label: String,
    value: String,
    sub: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val spec = LocalAreeThemeSpec.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.9f),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, spec.cardBorder),
        modifier = if (onClick != null) modifier.clickable(onClick = onClick) else modifier
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            Text(value, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun QuickTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val spec = LocalAreeThemeSpec.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.9f),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, spec.cardBorder),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(20.dp))
            }
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
