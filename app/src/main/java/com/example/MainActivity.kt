package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.components.AreeBackdrop
import com.example.ui.screens.CollectionsScreen
import com.example.ui.screens.GalleryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MusicScreen
import com.example.ui.screens.PresetsScreen
import com.example.ui.screens.RemindersScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WelcomeOnboardingScreen
import com.example.ui.theme.AreeTheme
import com.example.ui.theme.AreeThemes

private data class NavTab(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val activeIcon: ImageVector
)

private val mainTabs = listOf(
    NavTab("home", "Home", Icons.Outlined.Home, Icons.Filled.Home),
    NavTab("reminders", "Alarms", Icons.Outlined.Alarm, Icons.Filled.Alarm),
    NavTab("gallery", "Gallery", Icons.Outlined.PhotoLibrary, Icons.Filled.PhotoLibrary),
    NavTab("music", "Music", Icons.Outlined.MusicNote, Icons.Filled.MusicNote),
    NavTab("collections", "Journal", Icons.Outlined.AutoStories, Icons.Filled.AutoStories)
)

/**
 * Uses FragmentActivity (required by BiometricPrompt) with edge-to-edge system bars.
 */
class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        setContent {
            AreeAppRoot()
        }
    }
}

@Composable
private fun AreeAppRoot(
    vm: AreeViewModel = viewModel()
) {
    val snapshot by vm.snapshot.collectAsStateWithLifecycle()
    val syncStatus by vm.syncStatus.collectAsStateWithLifecycle()
    val toast by vm.toastMessage.collectAsStateWithLifecycle()
    val galleryUnlocked by vm.galleryUnlocked.collectAsStateWithLifecycle()
    val themeSpec = remember(snapshot.preferences.themeId) {
        AreeThemes.byId(snapshot.preferences.themeId)
    }

    val snackbarHost = remember { SnackbarHostState() }
    LaunchedEffect(toast) {
        val msg = toast ?: return@LaunchedEffect
        snackbarHost.currentSnackbarData?.dismiss()
        snackbarHost.showSnackbar(msg)
        vm.clearToast()
    }

    var currentRoute by remember { mutableStateOf("home") } // home, reminders, gallery, music, collections, presets, settings

    AreeTheme(themeSpec = themeSpec, fontStyle = snapshot.preferences.fontStyle) {
        if (!snapshot.preferences.onboardingDone) {
            WelcomeOnboardingScreen(
                logoId = snapshot.preferences.logoId,
                initialName = snapshot.preferences.userName,
                onFinish = { name -> vm.completeOnboarding(name) }
            )
        } else {
            val showBottomBar = currentRoute in mainTabs.map { it.id }
            AreeBackdrop(showPetals = currentRoute == "home") {
                Scaffold(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHost) },
                    bottomBar = {
                        if (showBottomBar) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                                modifier = Modifier.navigationBarsPadding()
                            ) {
                                mainTabs.forEach { tab ->
                                    val selected = currentRoute == tab.id
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { currentRoute = tab.id },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.activeIcon else tab.icon,
                                                contentDescription = tab.label
                                            )
                                        },
                                        label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        AnimatedContent(
                            targetState = currentRoute,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "aree_route"
                        ) { route ->
                            when (route) {
                                "home" -> HomeScreen(
                                    snapshot = snapshot,
                                    onToggleReminder = vm::toggleReminder,
                                    onUpdateLayout = vm::updateDashboardLayout,
                                    onOpenTab = { currentRoute = it },
                                    onOpenPresets = { currentRoute = "presets" },
                                    onOpenSettings = { currentRoute = "settings" }
                                )

                                "reminders" -> RemindersScreen(
                                    reminders = snapshot.reminders,
                                    presets = snapshot.presets,
                                    onSave = vm::saveReminder,
                                    onToggle = vm::toggleReminder,
                                    onDelete = vm::deleteReminder,
                                    onOpenPresets = { currentRoute = "presets" }
                                )

                                "gallery" -> GalleryScreen(
                                    snapshot = snapshot,
                                    unlocked = galleryUnlocked,
                                    hasPin = vm.hasGalleryPin(),
                                    onEnterGallery = vm::checkGalleryAutoLockOnEnter,
                                    onLeaveGallery = vm::onLeftGallery,
                                    onSetPin = vm::setGalleryPin,
                                    onVerifyPin = vm::verifyAndUnlock,
                                    onBiometricUnlock = vm::unlockViaBiometric,
                                    onLockNow = vm::lockGalleryNow,
                                    onImportUri = vm::importMediaUri,
                                    onSaveAlbum = vm::saveAlbum,
                                    onToggleFavorite = vm::toggleMediaFavorite,
                                    onMoveToAlbum = vm::moveMediaToAlbum,
                                    onMoveToTrash = vm::moveMediaToTrash,
                                    onRestore = vm::restoreMedia,
                                    onPermanentDelete = vm::permanentlyDeleteMedia
                                )

                                "music" -> MusicScreen(
                                    tracks = snapshot.tracks,
                                    playlists = snapshot.playlists,
                                    onImportAudio = vm::importAudioUri,
                                    onToggleFavorite = vm::toggleTrackFavorite,
                                    onDeleteTrack = vm::deleteTrack,
                                    onSavePlaylist = vm::savePlaylist,
                                    onDeletePlaylist = vm::deletePlaylist
                                )

                                "collections" -> CollectionsScreen(
                                    entries = snapshot.entries,
                                    voiceNotes = snapshot.voiceNotes,
                                    diaryLockEnabled = snapshot.preferences.diaryLockEnabled,
                                    hasPin = vm.hasGalleryPin(),
                                    onVerifyPin = vm::verifyAndUnlock,
                                    onSaveEntry = vm::saveEntry,
                                    onDeleteEntry = vm::deleteEntry,
                                    onAddVoiceNote = vm::addVoiceNote,
                                    onDeleteVoiceNote = vm::deleteVoiceNote,
                                    onToast = vm::showToast
                                )

                                "presets" -> PresetsScreen(
                                    presets = snapshot.presets,
                                    onSaveCategory = vm::savePresetCategory,
                                    onDeleteCategory = vm::deletePresetCategory,
                                    onExportJson = vm::exportPresetsJson,
                                    onImportJson = vm::importPresetsJson,
                                    onToast = vm::showToast,
                                    onBack = { currentRoute = "reminders" }
                                )

                                "settings" -> SettingsScreen(
                                    snapshot = snapshot,
                                    syncStatus = syncStatus,
                                    vaultBytes = vm.vaultSizeBytes(),
                                    musicBytes = vm.musicSizeBytes(),
                                    voiceBytes = vm.voiceSizeBytes(),
                                    onApplyTheme = vm::applyTheme,
                                    onApplyLogo = vm::applyLogo,
                                    onFontStyle = vm::updateFontStyle,
                                    onUpdateNotifSetting = vm::updateNotifSetting,
                                    onUpdateWidgetPrefs = vm::updateWidgetPrefs,
                                    onUpdatePrefs = { p -> vm.updatePreferences { p } },
                                    onSetPin = vm::setGalleryPin,
                                    onRunCloudSync = vm::runCloudSync,
                                    onExportBackup = vm::exportFullBackup,
                                    onImportBackup = vm::importFullBackup,
                                    onToast = vm::showToast,
                                    onBack = { currentRoute = "home" }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
