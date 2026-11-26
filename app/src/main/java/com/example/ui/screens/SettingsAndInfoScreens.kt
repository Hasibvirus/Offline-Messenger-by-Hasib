package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.LanguageMode
import com.example.model.ThemeMode
import com.example.model.UserProfile
import com.example.ui.components.OfflineTopBar
import com.example.ui.components.StatusPill
import com.example.util.PermissionHelper

/** Screen 18: App Settings */
@Composable
fun AppSettingsScreen(
  profile: UserProfile?,
  themeMode: ThemeMode,
  languageMode: LanguageMode,
  autoAcceptTrusted: Boolean,
  preferHighBandwidthWifi: Boolean,
  sosVibrate: Boolean,
  onSetTheme: (ThemeMode) -> Unit,
  onSetLanguage: (LanguageMode) -> Unit,
  onSetAutoAccept: (Boolean) -> Unit,
  onSetPreferWifi: (Boolean) -> Unit,
  onSetSosVibrate: (Boolean) -> Unit,
  onEditProfile: () -> Unit,
  onOpenPermissions: () -> Unit,
  onOpenAbout: () -> Unit,
  onBack: () -> Unit,
) {
  Scaffold(
    topBar = {
      OfflineTopBar(
        title = "App Settings",
        subtitle = "Theme, Language & Offline Behavior",
        onBack = onBack,
      )
    }
  ) { innerPadding ->
    Column(
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier =
        Modifier.fillMaxSize()
          .padding(innerPadding)
          .padding(16.dp)
          .verticalScroll(rememberScrollState()),
    ) {
      // Profile Link
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onEditProfile),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(16.dp)) {
          Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Spacer(Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(profile?.displayName ?: "Local Profile", style = MaterialTheme.typography.titleMedium)
            Text(
              profile?.memberId ?: "Tap to edit profile",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Text("Edit", color = MaterialTheme.colorScheme.primary)
        }
      }

      // Theme Selector
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
      ) {
        Column(modifier = Modifier.padding(16.dp)) {
          Text("Appearance Mode", style = MaterialTheme.typography.titleMedium)
          Spacer(Modifier.height(8.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ThemeMode.entries.forEach { mode ->
              FilterChip(
                selected = themeMode == mode,
                onClick = { onSetTheme(mode) },
                label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) },
                modifier = Modifier.testTag("theme_chip_${mode.name}"),
              )
            }
          }
        }
      }

      // Bilingual Language Selector (English / Bengali)
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
      ) {
        Column(modifier = Modifier.padding(16.dp)) {
          Text("Language / ভাষা", style = MaterialTheme.typography.titleMedium)
          Spacer(Modifier.height(8.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LanguageMode.entries.forEach { lang ->
              FilterChip(
                selected = languageMode == lang,
                onClick = { onSetLanguage(lang) },
                label = { Text(lang.displayName) },
                modifier = Modifier.testTag("lang_chip_${lang.code}"),
              )
            }
          }
        }
      }

      // Toggles
      SettingsToggleCard(
        title = "Auto-Accept Outgoing Handshakes",
        subtitle = "Automatically finalize cryptographic peer link after you initiate connection.",
        checked = autoAcceptTrusted,
        onCheckedChange = onSetAutoAccept,
      )
      SettingsToggleCard(
        title = "Prefer High-Bandwidth Wi-Fi",
        subtitle = "Prioritize Wi-Fi Direct / Local Hotspot for file and audio streams.",
        checked = preferHighBandwidthWifi,
        onCheckedChange = onSetPreferWifi,
      )
      SettingsToggleCard(
        title = "SOS Alert Vibration",
        subtitle = "Trigger tactile vibration when a nearby peer broadcasts SOS.",
        checked = sosVibrate,
        onCheckedChange = onSetSosVibrate,
      )

      OutlinedButton(onClick = onOpenPermissions, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Default.Security, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text("Permissions Guide")
      }
      OutlinedButton(onClick = onOpenAbout, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Default.Info, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text("About Offline Messenger")
      }
    }
  }
}

@Composable
private fun SettingsToggleCard(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = RoundedCornerShape(16.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier.fillMaxWidth().padding(16.dp),
    ) {
      Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(
          subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
  }
}

/** Screen 19: Permissions Guide */
@Composable
fun PermissionsGuideScreen(onBack: () -> Unit) {
  val context = LocalContext.current
  var refreshTick by remember { mutableIntStateOf(0) }

  val multiLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
      refreshTick++
    }

  val nearbyGranted = remember(refreshTick) { PermissionHelper.hasNearbyPermissions(context) }
  val audioGranted = remember(refreshTick) { PermissionHelper.hasAudioPermission(context) }
  val cameraGranted = remember(refreshTick) { PermissionHelper.hasCameraPermission(context) }
  val notifGranted = remember(refreshTick) { PermissionHelper.hasNotificationPermission(context) }

  Scaffold(
    topBar = {
      OfflineTopBar(
        title = "Permissions Guide",
        subtitle = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
        onBack = onBack,
      )
    }
  ) { innerPadding ->
    Column(
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier =
        Modifier.fillMaxSize()
          .padding(innerPadding)
          .padding(16.dp)
          .verticalScroll(rememberScrollState()),
    ) {
      Text(
        text =
          "Offline Messenger requests only least-privilege permissions needed for local peer discovery, Walkie-Talkie audio, QR scanning, and SOS alerts. Zero internet or broad storage permissions are used.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      PermissionItemCard(
        title = "Nearby Wi-Fi & Bluetooth",
        reason =
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
            "Required to advertise and discover nearby peers via Wi-Fi Direct, Hotspot, and Bluetooth (neverForLocation)."
          else
            "Required by Android OS <=12L to scan nearby Bluetooth & Wi-Fi peers.",
        granted = nearbyGranted,
        onRequest = {
          multiLauncher.launch(PermissionHelper.requiredNearbyPermissions().toTypedArray())
        },
      )

      PermissionItemCard(
        title = "Microphone (RECORD_AUDIO)",
        reason = "Used only when holding Push-to-Talk or recording a voice note.",
        granted = audioGranted,
        onRequest = { multiLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO)) },
      )

      PermissionItemCard(
        title = "Camera (QR Scanning)",
        reason = "Optional. Used only when opening the offline QR invitation scanner.",
        granted = cameraGranted,
        onRequest = { multiLauncher.launch(arrayOf(Manifest.permission.CAMERA)) },
      )

      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        PermissionItemCard(
          title = "Notifications (POST_NOTIFICATIONS)",
          reason = "Displays Emergency SOS alerts and persistent active mesh connection status.",
          granted = notifGranted,
          onRequest = { multiLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS)) },
        )
      }

      Button(
        onClick = {
          multiLauncher.launch(PermissionHelper.allRecommendedPermissions().toTypedArray())
        },
        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("grant_all_perms_btn"),
      ) {
        Text("Grant All Recommended Permissions")
      }
    }
  }
}

@Composable
private fun PermissionItemCard(
  title: String,
  reason: String,
  granted: Boolean,
  onRequest: () -> Unit,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = RoundedCornerShape(16.dp),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        StatusPill(
          text = if (granted) "Granted" else "Needed",
          containerColor =
            if (granted) MaterialTheme.colorScheme.secondaryContainer
            else MaterialTheme.colorScheme.errorContainer,
          contentColor = MaterialTheme.colorScheme.onSurface,
          icon = if (granted) Icons.Default.CheckCircle else null,
        )
      }
      Spacer(Modifier.height(6.dp))
      Text(
        reason,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      if (!granted) {
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onRequest) { Text("Allow Permission") }
      }
    }
  }
}

/** Screen 20: About Application */
@Composable
fun AboutApplicationScreen(onBack: () -> Unit) {
  Scaffold(
    topBar = {
      OfflineTopBar(
        title = "About Offline Messenger",
        subtitle = "v1.0.0 • Clean MVVM Architecture",
        onBack = onBack,
      )
    }
  ) { innerPadding ->
    Column(
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier =
        Modifier.fillMaxSize()
          .padding(innerPadding)
          .padding(16.dp)
          .verticalScroll(rememberScrollState()),
    ) {
      AboutSectionCard(
        title = "Offline-First Architecture",
        body =
          "Offline Messenger operates without mobile data, SIM internet, cloud servers, or subscriptions. All rooms, messages, voice notes, polls, and SOS history are persisted locally in SQLite via Jetpack Room.",
      )
      AboutSectionCard(
        title = "Google Nearby Connections & Play Services",
        body =
          "Uses com.google.android.gms:play-services-nearby (Nearby Connections API) with P2P_CLUSTER and P2P_STAR strategies. Requires Google Play Services on participating Android devices to negotiate Bluetooth, BLE, Wi-Fi Direct, and Local Hotspot links offline.",
      )
      AboutSectionCard(
        title = "Security & Cryptography",
        body =
          "Rooms use 10-character SecureRandom invitation codes, PBKDF2-HMAC-SHA256 key derivation, HMAC-SHA256 challenge-response join authentication, AES-256-GCM authenticated message encryption, and ECDSA P-256 sender signatures backed by AndroidKeyStore.",
      )
      AboutSectionCard(
        title = "Range & Platform Limitations",
        body =
          "Communication range is physically bounded by local Wi-Fi/Hotspot (~30-100m open space) and Bluetooth (~10-30m). Multi-member group chats use a Star Host relay topology; if the host disconnects, members stay offline until reconnected. Emergency SOS notifies only connected peers and does not call emergency services.",
      )
    }
  }
}

@Composable
private fun AboutSectionCard(title: String, body: String) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = RoundedCornerShape(16.dp),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Text(title, style = MaterialTheme.typography.titleMedium)
      Spacer(Modifier.height(6.dp))
      Text(
        body,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}
