package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.cloud.onGoogleSignInClicked
import com.example.ui.components.AreeBackdrop
import com.example.ui.components.BreathingLiquidHeart
import com.example.ui.components.MagneticButton
import com.example.ui.theme.AreeLogos
import com.example.ui.theme.CormorantGaramondFamily
import com.example.ui.theme.DancingScriptFamily
import com.example.ui.theme.LocalAreeThemeSpec
import kotlinx.coroutines.delay

@Composable
fun WelcomeOnboardingScreen(
    logoId: String,
    initialName: String,
    onFinish: (String) -> Unit
) {
    var step by remember { mutableIntStateOf(0) } // 0=Splash/Welcome, 1=Features, 2=Permissions, 3=Personalize & Optional Cloud
    var nameInput by remember { mutableStateOf(initialName) }
    var notifGranted by remember { mutableStateOf(Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) }
    var authStatus by remember { mutableStateOf<String?>(null) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> notifGranted = granted }

    AreeBackdrop(showPetals = true) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    (fadeIn() + slideInHorizontally { it / 5 }) togetherWith
                        (fadeOut() + slideOutHorizontally { -it / 5 })
                },
                label = "onboarding_step",
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
            ) { page ->
                when (page) {
                    0 -> WelcomeHeroPage(
                        logoId = logoId,
                        onGetStarted = { step = 1 }
                    )
                    1 -> OnboardingFeaturesPage(
                        onNext = { step = 2 },
                        onSkip = { onFinish(nameInput) }
                    )
                    2 -> OnboardingPermissionsPage(
                        notifGranted = notifGranted,
                        onRequestNotif = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                        onOpenExactAlarm = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                runCatching {
                                    context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
                                }
                            }
                        },
                        onNext = { step = 3 },
                        onSkip = { step = 3 }
                    )
                    else -> OnboardingPersonalizePage(
                        name = nameInput,
                        onNameChange = { nameInput = it },
                        authStatus = authStatus,
                        onSignIn = {
                            authStatus = "Opening Google Sign-In..."
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                scope = scope,
                                onAuthSuccess = { user -> authStatus = "Signed in as ${user.email ?: user.displayName}" },
                                onAuthError = { msg -> authStatus = msg },
                                onAuthCancelled = { authStatus = "Cancelled — you can sign in anytime in Settings." }
                            )
                        },
                        onEnterAree = { onFinish(nameInput) }
                    )
                }
            }
        }
    }
}

@Composable
private fun WelcomeHeroPage(
    logoId: String,
    onGetStarted: () -> Unit
) {
    val spec = LocalAreeThemeSpec.current
    val logo = AreeLogos.byId(logoId)
    var reveal by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(120)
        reveal = true
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Image(
                painter = painterResource(logo.previewRes),
                contentDescription = stringResource(R.string.cd_app_logo),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, spec.cardBorder, RoundedCornerShape(10.dp))
            )
            Text(
                text = "Aree",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            AnimatedVisibility(visible = reveal, enter = fadeIn() + slideInVertically { it / 4 }) {
                BreathingLiquidHeart()
            }

            AnimatedVisibility(visible = reveal, enter = fadeIn() + slideInVertically { it / 3 }) {
                Text(
                    text = stringResource(R.string.welcome_exact_text),
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("welcome_exact_text")
                )
            }

            AnimatedVisibility(visible = reveal, enter = fadeIn()) {
                Text(
                    text = "A warm, private space crafted for reminders, sacred routines, locked memories, melodies, poetry & every small moment.",
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = CormorantGaramondFamily,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            MagneticButton(
                onClick = onGetStarted,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("welcome_get_started_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.welcome_get_started),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Text(
                text = "12 themes · 6 logos · Encrypted vault · Offline-first",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
            )
        }
    }
}

@Composable
private fun OnboardingFeaturesPage(
    onNext: () -> Unit,
    onSkip: () -> Unit
) {
    val spec = LocalAreeThemeSpec.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StepDots(current = 1, total = 3)
            TextButton(onClick = onSkip) { Text("Skip") }
        }
        Text(
            text = "Crafted just for u",
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "Every corner of Aree is designed to feel warm, personal, and genuinely yours.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FeatureCard(Icons.Outlined.Alarm, "Sacred & Daily Reminders", "Manual Namaz times, Gym, Routine, Madarsa, Hifz, Wake-up, Sleep & rotating message presets.", spec.cardBorder)
        FeatureCard(Icons.Outlined.Lock, "Encrypted Private Vault", "AES-256 encrypted photo & video gallery locked behind PIN, biometrics & screenshot protection.", spec.cardBorder)
        FeatureCard(Icons.Outlined.MusicNote, "Local Music Sanctuary", "Import your tracks, create playlists, sleep timer, equalizer & background playback controls.", spec.cardBorder)
        FeatureCard(Icons.Outlined.Palette, "12 Themes & 6 Logos", "Switch complete palettes, launcher logos, typography & custom home screen widgets anytime.", spec.cardBorder)
        FeatureCard(Icons.Outlined.Widgets, "Real Home Widgets", "Minimal clock, next reminder, romantic quote & music controller right on your launcher.", spec.cardBorder)

        Spacer(modifier = Modifier.height(6.dp))
        MagneticButton(onClick = onNext, modifier = Modifier.fillMaxWidth()) {
            Text("Continue", style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun OnboardingPermissionsPage(
    notifGranted: Boolean,
    onRequestNotif: () -> Unit,
    onOpenExactAlarm: () -> Unit,
    onNext: () -> Unit,
    onSkip: () -> Unit
) {
    val spec = LocalAreeThemeSpec.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StepDots(current = 2, total = 3)
            TextButton(onClick = onSkip) { Text("Skip") }
        }
        Text(
            text = "Gentle permissions",
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "Aree only asks for what keeps your reminders reliable and never asks for broad storage permissions.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, spec.cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Outlined.NotificationsActive, null, tint = MaterialTheme.colorScheme.primary)
                    Text("Notifications", style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    text = "Delivers your Namaz, Hifz, wake-up, and custom loving reminders even when Aree is closed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(onClick = onRequestNotif, enabled = !notifGranted) {
                    Text(if (notifGranted) "Notifications enabled" else "Allow notifications")
                }
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, spec.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Outlined.Alarm, null, tint = MaterialTheme.colorScheme.primary)
                        Text("Exact Alarm Timing", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Ensures prayer and wake-up alarms fire at the exact minute you choose.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(onClick = onOpenExactAlarm) {
                        Text("Review exact alarms")
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        MagneticButton(onClick = onNext, modifier = Modifier.fillMaxWidth()) {
            Text("Next", style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun OnboardingPersonalizePage(
    name: String,
    onNameChange: (String) -> Unit,
    authStatus: String?,
    onSignIn: () -> Unit,
    onEnterAree: () -> Unit
) {
    val spec = LocalAreeThemeSpec.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        StepDots(current = 3, total = 3)
        Text(
            text = "Make it yours",
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "Everything for u my heart",
            style = MaterialTheme.typography.headlineMedium.copy(fontFamily = DancingScriptFamily),
            color = MaterialTheme.colorScheme.primary
        )

        OutlinedTextField(
            value = name,
            onValueChange = onNameChange,
            label = { Text("How should Aree greet you?") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, spec.cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Outlined.CloudSync, null, tint = MaterialTheme.colorScheme.primary)
                    Text("Optional Google Cloud Sync", style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    text = "Back up your reminders, presets, themes, notes & metadata safely to Firebase. Aree works 100% offline too.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(onClick = onSignIn) {
                    Text("Sign in with Google")
                }
                if (authStatus != null) {
                    Text(authStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        MagneticButton(
            onClick = onEnterAree,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("onboarding_enter_aree_button")
        ) {
            Text("Enter Aree", style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun FeatureCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    borderColor: androidx.compose.ui.graphics.Color
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.88f),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(22.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun StepDots(current: Int, total: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        for (i in 1..total) {
            Box(
                modifier = Modifier
                    .height(7.dp)
                    .width(if (i == current) 22.dp else 7.dp)
                    .clip(CircleShape)
                    .background(
                        if (i == current) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                    )
            )
        }
    }
}
