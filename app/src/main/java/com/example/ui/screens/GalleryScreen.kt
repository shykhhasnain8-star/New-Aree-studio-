package com.example.ui.screens

import android.graphics.BitmapFactory
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.cloud.findActivity
import com.example.data.AreeAppSnapshot
import com.example.data.GalleryAlbum
import com.example.data.GalleryMediaItem
import com.example.security.VaultCrypto
import com.example.ui.components.GlidingTabBar
import com.example.ui.components.HoldToConfirmButton
import com.example.ui.components.LiquidHeartButton
import com.example.ui.components.MagneticButton
import com.example.ui.theme.LocalAreeThemeSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

@Composable
fun GalleryScreen(
    snapshot: AreeAppSnapshot,
    unlocked: Boolean,
    hasPin: Boolean,
    onEnterGallery: () -> Unit,
    onLeaveGallery: () -> Unit,
    onSetPin: (String) -> Unit,
    onVerifyPin: (String) -> Boolean,
    onBiometricUnlock: () -> Unit,
    onLockNow: () -> Unit,
    onImportUri: (android.net.Uri, String) -> Unit,
    onSaveAlbum: (GalleryAlbum) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onMoveToAlbum: (String, String) -> Unit,
    onMoveToTrash: (String) -> Unit,
    onRestore: (String) -> Unit,
    onPermanentDelete: (GalleryMediaItem) -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val spec = LocalAreeThemeSpec.current

    // Enforce screenshot & screen recording protection inside private gallery
    DisposableEffect(snapshot.preferences.screenshotProtection) {
        onEnterGallery()
        if (snapshot.preferences.screenshotProtection) {
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose {
            onLeaveGallery()
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    if (!unlocked) {
        GalleryLockView(
            hasPin = hasPin,
            biometricEnabled = snapshot.preferences.biometricEnabled,
            onSetPin = onSetPin,
            onVerifyPin = onVerifyPin,
            onBiometricUnlock = onBiometricUnlock
        )
        return
    }

    var sectionTab by remember { mutableIntStateOf(0) } // 0=All, 1=Favorites, 2=Trash
    var selectedAlbumId by remember { mutableStateOf<String?>(null) }
    var search by remember { mutableStateOf("") }
    var showCreateAlbum by remember { mutableStateOf(false) }
    var viewingItem by remember { mutableStateOf<GalleryMediaItem?>(null) }
    var slideshowActive by remember { mutableStateOf(false) }
    var movingItem by remember { mutableStateOf<GalleryMediaItem?>(null) }
    var renamingAlbum by remember { mutableStateOf<GalleryAlbum?>(null) }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        val targetAlbum = selectedAlbumId ?: snapshot.albums.firstOrNull()?.id ?: "default_memories"
        uris.forEach { uri -> onImportUri(uri, targetAlbum) }
    }

    val items = remember(snapshot.mediaItems, sectionTab, selectedAlbumId, search) {
        snapshot.mediaItems.filter { item ->
            val tabOk = when (sectionTab) {
                1 -> !item.deleted && item.favorite
                2 -> item.deleted
                else -> !item.deleted
            }
            val albumOk = sectionTab == 2 || selectedAlbumId == null || item.albumId == selectedAlbumId
            val searchOk = search.isBlank() || item.displayName.contains(search, ignoreCase = true)
            tabOk && albumOk && searchOk
        }
    }

    // Slideshow auto-advance
    LaunchedEffect(slideshowActive, viewingItem, items) {
        if (slideshowActive && viewingItem != null && items.isNotEmpty()) {
            delay(3200L)
            val idx = items.indexOfFirst { it.id == viewingItem?.id }
            val next = if (idx < 0 || idx == items.lastIndex) 0 else idx + 1
            viewingItem = items[next]
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Private Gallery", style = MaterialTheme.typography.displaySmall)
                Text("AES-256 encrypted local vault", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row {
                if (items.any { !it.isVideo && !it.deleted }) {
                    IconButton(onClick = {
                        val first = items.firstOrNull { !it.isVideo && !it.deleted }
                        if (first != null) {
                            viewingItem = first
                            slideshowActive = true
                        }
                    }) {
                        Icon(Icons.Outlined.Slideshow, contentDescription = "Start slideshow", tint = MaterialTheme.colorScheme.primary)
                    }
                }
                IconButton(onClick = { showCreateAlbum = true }) {
                    Icon(Icons.Outlined.CreateNewFolder, contentDescription = "New album")
                }
                IconButton(onClick = {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                }, modifier = Modifier.testTag("gallery_import_button")) {
                    Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = "Import media", tint = MaterialTheme.colorScheme.primary)
                }
                if (hasPin) {
                    IconButton(onClick = onLockNow) {
                        Icon(Icons.Outlined.Lock, contentDescription = "Lock gallery")
                    }
                }
            }
        }

        GlidingTabBar(
            tabs = listOf("Vault", "Favorites", "Trash"),
            selectedIndex = sectionTab,
            onSelect = { sectionTab = it }
        )

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            leadingIcon = { Icon(Icons.Outlined.Search, null) },
            placeholder = { Text("Search private memories...") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        )

        if (sectionTab != 2) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedAlbumId == null,
                    onClick = { selectedAlbumId = null },
                    label = { Text("All Albums") }
                )
                snapshot.albums.forEach { album ->
                    FilterChip(
                        selected = selectedAlbumId == album.id,
                        onClick = { selectedAlbumId = album.id },
                        label = { Text(album.name) }
                    )
                }
                selectedAlbumId?.let { selId ->
                    snapshot.albums.firstOrNull { it.id == selId }?.let { selAlbum ->
                        IconButton(onClick = { renamingAlbum = selAlbum }) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Rename album", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        if (items.isEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, spec.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Outlined.Lock, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
                    Text(
                        if (sectionTab == 2) "Recently Deleted is empty" else "Your encrypted vault is quiet",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        "Import photos or videos with the zero-permission Android Photo Picker. Files are encrypted inside Aree and hidden from the phone gallery.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (sectionTab == 0) {
                        OutlinedButton(onClick = {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                        }) {
                            Text("Import from Photo Picker")
                        }
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(items, key = { it.id }) { item ->
                    EncryptedMediaTile(
                        item = item,
                        onClick = {
                            viewingItem = item
                            slideshowActive = false
                        }
                    )
                }
                item { Spacer(modifier = Modifier.height(92.dp)) }
            }
        }
    }

    if (showCreateAlbum) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateAlbum = false },
            title = { Text("Create Album") },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Album name") }, singleLine = true) },
            dismissButton = { TextButton(onClick = { showCreateAlbum = false }) { Text("Cancel") } },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) onSaveAlbum(GalleryAlbum(id = UUID.randomUUID().toString(), name = name.trim()))
                    showCreateAlbum = false
                }) { Text("Create") }
            }
        )
    }

    viewingItem?.let { item ->
        val decryptedBitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, item.id) {
            if (!item.isVideo) {
                value = withContext(Dispatchers.IO) {
                    val file = File(VaultCrypto.vaultDir(context), item.encryptedFileName)
                    val bytes = VaultCrypto.decryptFileToBytes(file) ?: return@withContext null
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                }
            }
        }
        val tempVideoFile by produceState<File?>(null, item.id) {
            if (item.isVideo) {
                value = withContext(Dispatchers.IO) {
                    val encFile = File(VaultCrypto.vaultDir(context), item.encryptedFileName)
                    val ext = if (item.mimeType.contains("webm")) ".webm" else ".mp4"
                    VaultCrypto.decryptFileToTempCache(context, encFile, ext)
                }
            }
        }
        DisposableEffect(item.id) {
            onDispose {
                if (item.isVideo) VaultCrypto.clearPreviewCache(context)
            }
        }
        AlertDialog(
            onDismissRequest = {
                viewingItem = null
                slideshowActive = false
            },
            title = {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(item.displayName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    IconButton(onClick = { viewingItem = null; slideshowActive = false }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close")
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.Black.copy(alpha = 0.4f)),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            item.isVideo && tempVideoFile != null -> AndroidView(
                                factory = { ctx ->
                                    VideoView(ctx).apply {
                                        val mc = MediaController(ctx)
                                        mc.setAnchorView(this)
                                        setMediaController(mc)
                                        setVideoURI(Uri.fromFile(tempVideoFile))
                                        setOnPreparedListener { mp ->
                                            mp.isLooping = false
                                            start()
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                            item.isVideo -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Outlined.PlayCircleOutline, null, tint = Color.White, modifier = Modifier.size(56.dp))
                                Text("Decrypting private video...", color = Color.White, style = MaterialTheme.typography.bodySmall)
                            }
                            decryptedBitmap != null -> Image(
                                bitmap = decryptedBitmap!!,
                                contentDescription = item.displayName,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                            else -> Text("Decrypting...", color = Color.White)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (!item.deleted) {
                            LiquidHeartButton(isFavorite = item.favorite, onToggle = { onToggleFavorite(item.id) })
                            IconButton(onClick = { movingItem = item }) {
                                Icon(Icons.Outlined.DriveFileMove, contentDescription = "Move album")
                            }
                            IconButton(onClick = {
                                onMoveToTrash(item.id)
                                viewingItem = null
                            }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Move to trash")
                            }
                        } else {
                            OutlinedButton(onClick = {
                                onRestore(item.id)
                                viewingItem = null
                            }) {
                                Icon(Icons.Outlined.RestoreFromTrash, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Restore")
                            }
                        }
                    }
                    if (item.deleted) {
                        HoldToConfirmButton(
                            label = "Hold to permanently delete",
                            onConfirmed = {
                                onPermanentDelete(item)
                                viewingItem = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewingItem = null; slideshowActive = false }) { Text("Done") }
            }
        )
    }

    movingItem?.let { item ->
        AlertDialog(
            onDismissRequest = { movingItem = null },
            title = { Text("Move to Album") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    snapshot.albums.forEach { album ->
                        OutlinedButton(
                            onClick = {
                                onMoveToAlbum(item.id, album.id)
                                movingItem = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(album.name) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { movingItem = null }) { Text("Close") } }
        )
    }

    renamingAlbum?.let { album ->
        var newName by remember(album.id) { mutableStateOf(album.name) }
        AlertDialog(
            onDismissRequest = { renamingAlbum = null },
            title = { Text("Rename Album") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Album name") },
                    singleLine = true
                )
            },
            dismissButton = { TextButton(onClick = { renamingAlbum = null }) { Text("Cancel") } },
            confirmButton = {
                TextButton(onClick = {
                    if (newName.isNotBlank()) {
                        onSaveAlbum(album.copy(name = newName.trim(), updatedAtMillis = System.currentTimeMillis()))
                    }
                    renamingAlbum = null
                }) { Text("Save") }
            }
        )
    }
}

@Composable
private fun EncryptedMediaTile(
    item: GalleryMediaItem,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val thumb by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, item.id) {
        if (!item.isVideo) {
            value = withContext(Dispatchers.IO) {
                val file = File(VaultCrypto.vaultDir(context), item.encryptedFileName)
                val bytes = VaultCrypto.decryptFileToBytes(file) ?: return@withContext null
                val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.asImageBitmap()
            }
        }
    }

    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (item.isVideo) {
            Icon(Icons.Outlined.Videocam, contentDescription = item.displayName, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
        } else if (thumb != null) {
            Image(
                bitmap = thumb!!,
                contentDescription = item.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        if (item.favorite) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(LocalAreeThemeSpec.current.heartColor)
            )
        }
    }
}

@Composable
private fun GalleryLockView(
    hasPin: Boolean,
    biometricEnabled: Boolean,
    onSetPin: (String) -> Unit,
    onVerifyPin: (String) -> Boolean,
    onBiometricUnlock: () -> Unit
) {
    val context = LocalContext.current
    var pinInput by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.Lock, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            if (hasPin) "Private Gallery Locked" else "Set Your Vault PIN",
            style = MaterialTheme.typography.headlineSmall
        )
        Text(
            if (hasPin) "Enter your 4+ digit PIN to decrypt private memories." else "Create a PIN to protect your encrypted photos, videos & diary.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(18.dp))
        OutlinedTextField(
            value = pinInput,
            onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) pinInput = it },
            label = { Text("PIN (4–8 digits)") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        )
        if (error != null) {
            Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
        }
        Spacer(modifier = Modifier.height(16.dp))
        MagneticButton(
            onClick = {
                if (pinInput.length < 4) {
                    error = "PIN must be at least 4 digits"
                } else if (!hasPin) {
                    onSetPin(pinInput)
                } else if (!onVerifyPin(pinInput)) {
                    error = "Incorrect PIN — try again"
                    pinInput = ""
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (hasPin) "Unlock Vault" else "Save PIN & Enter", fontWeight = FontWeight.SemiBold)
        }

        if (hasPin && biometricEnabled) {
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(onClick = {
                val fa = context.findActivity() as? FragmentActivity
                val bm = BiometricManager.from(context)
                if (fa != null && bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS) {
                    val prompt = BiometricPrompt(
                        fa,
                        ContextCompat.getMainExecutor(context),
                        object : BiometricPrompt.AuthenticationCallback() {
                            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                                onBiometricUnlock()
                            }
                        }
                    )
                    val info = BiometricPrompt.PromptInfo.Builder()
                        .setTitle("Unlock Aree Vault")
                        .setNegativeButtonText("Use PIN")
                        .build()
                    prompt.authenticate(info)
                } else {
                    error = "Biometric authentication unavailable on this device"
                }
            }) {
                Icon(Icons.Outlined.Fingerprint, null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(8.dp))
                Text("Use Biometrics")
            }
        }
    }
}
