package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.UserProfile
import com.example.ui.components.OfflineTopBar
import kotlinx.coroutines.delay

/** Screen 1: Splash Screen */
@Composable
fun SplashScreen(
  onboardingCompleted: Boolean?,
  hasProfile: Boolean,
  onNavigateNext: (onboardingDone: Boolean, hasProfile: Boolean) -> Unit,
) {
  val transition = rememberInfiniteTransition(label = "pulse")
  val scale by
    transition.animateFloat(
      initialValue = 0.94f,
      targetValue = 1.06f,
      animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
      label = "pulseScale",
    )

  LaunchedEffect(onboardingCompleted, hasProfile) {
    if (onboardingCompleted != null) {
      delay(850)
      onNavigateNext(onboardingCompleted, hasProfile)
    }
  }

  Box(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier.fillMaxSize()
        .background(
          Brush.verticalGradient(
            listOf(
              MaterialTheme.colorScheme.background,
              MaterialTheme.colorScheme.surfaceVariant,
            )
          )
        )
        .safeDrawingPadding(),
  ) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
      Image(
        painter = painterResource(id = R.drawable.ic_launcher_art),
        contentDescription = "Offline Messenger emblem",
        contentScale = ContentScale.Crop,
        modifier = Modifier.size(116.dp).scale(scale).clip(RoundedCornerShape(28.dp)),
      )
      Spacer(Modifier.height(20.dp))
      Text(
        text = "Offline Messenger",
        style = MaterialTheme.typography.headlineLarge,
        fontWeight = FontWeight.Bold,
      )
      Spacer(Modifier.height(6.dp))
      Text(
        text = "Zero-Internet Peer-to-Peer Comms",
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.primary,
      )
    }
  }
}

/** Screen 2: Onboarding Screen */
@Composable
fun OnboardingScreen(onContinue: () -> Unit) {
  Scaffold { innerPadding ->
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier =
        Modifier.fillMaxSize()
          .padding(innerPadding)
          .padding(24.dp)
          .verticalScroll(rememberScrollState()),
    ) {
      Box(modifier = Modifier.widthIn(max = 560.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Image(
            painter = painterResource(id = R.drawable.img_onboarding_mesh),
            contentDescription = "Peer-to-peer mesh communication",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(24.dp)),
          )
          Spacer(Modifier.height(24.dp))
          Text(
            text = "Communicate Anywhere Off-Grid",
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
          )
          Spacer(Modifier.height(8.dp))
          Text(
            text =
              "Connect directly with nearby teammates over Wi-Fi, mobile hotspot, and Bluetooth without mobile data, SIM cards, or cloud servers.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
          Spacer(Modifier.height(20.dp))

          OnboardingFeatureRow(
            icon = Icons.Default.WifiOff,
            title = "100% Offline Peer-to-Peer",
            desc = "Uses Google Nearby Connections over local Wi-Fi, Hotspot, and Bluetooth.",
          )
          Spacer(Modifier.height(12.dp))
          OnboardingFeatureRow(
            icon = Icons.Default.Lock,
            title = "AES-256-GCM & Challenge Auth",
            desc = "Secret invite codes, QR join verification, and ECDSA sender signatures.",
          )
          Spacer(Modifier.height(12.dp))
          OnboardingFeatureRow(
            icon = Icons.Default.Mic,
            title = "Live Walkie-Talkie & SOS",
            desc = "Push-to-Talk voice streaming, group polls, file sharing, and emergency alerts.",
          )
          Spacer(Modifier.height(28.dp))
          Button(
            onClick = onContinue,
            modifier = Modifier.fillMaxWidth().height(54.dp).testTag("onboarding_continue_btn"),
          ) {
            Text("Get Started", style = MaterialTheme.typography.titleMedium)
          }
        }
      }
    }
  }
}

@Composable
private fun OnboardingFeatureRow(icon: ImageVector, title: String, desc: String) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = RoundedCornerShape(16.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(14.dp)) {
      Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = CircleShape,
        modifier = Modifier.size(44.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
      }
      Spacer(Modifier.width(14.dp))
      Column {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(
          desc,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

/** Screen 3: Local Profile Setup */
@Composable
fun LocalProfileSetupScreen(
  existingProfile: UserProfile?,
  isEditMode: Boolean,
  onSaveProfile: (name: String, bio: String, avatarUri: String?) -> Unit,
  onBack: (() -> Unit)? = null,
) {
  var displayName by remember(existingProfile) { mutableStateOf(existingProfile?.displayName ?: "") }
  var bio by
    remember(existingProfile) {
      mutableStateOf(existingProfile?.statusBio ?: "Available offline")
    }
  var avatarUri by remember(existingProfile) { mutableStateOf(existingProfile?.avatarUri) }

  val photoPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
      if (uri != null) avatarUri = uri.toString()
    }

  Scaffold(
    topBar = {
      OfflineTopBar(
        title = if (isEditMode) "Edit Local Profile" else "Create Local Profile",
        subtitle = "Stored strictly on this device",
        onBack = onBack,
      )
    }
  ) { innerPadding ->
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier =
        Modifier.fillMaxSize()
          .padding(innerPadding)
          .padding(20.dp)
          .verticalScroll(rememberScrollState()),
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(),
      ) {
        Box(contentAlignment = Alignment.BottomEnd) {
          if (!avatarUri.isNullOrBlank()) {
            AsyncImage(
              model = avatarUri,
              contentDescription = "Profile avatar",
              contentScale = ContentScale.Crop,
              modifier = Modifier.size(104.dp).clip(CircleShape),
            )
          } else {
            Surface(
              color = MaterialTheme.colorScheme.primaryContainer,
              shape = CircleShape,
              modifier = Modifier.size(104.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  Icons.Default.BluetoothConnected,
                  contentDescription = "Default avatar",
                  tint = MaterialTheme.colorScheme.onPrimaryContainer,
                  modifier = Modifier.size(44.dp),
                )
              }
            }
          }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
          onClick = {
            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
          },
          modifier = Modifier.testTag("pick_avatar_button"),
        ) {
          Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text("Choose Avatar Photo")
        }

        Spacer(Modifier.height(20.dp))
        OutlinedTextField(
          value = displayName,
          onValueChange = { displayName = it },
          label = { Text("Display Name") },
          placeholder = { Text("e.g., Coordinator Rafiq") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("profile_name_input"),
        )
        Spacer(Modifier.height(14.dp))
        OutlinedTextField(
          value = bio,
          onValueChange = { bio = it },
          label = { Text("Status / Unit Role") },
          placeholder = { Text("Field Operations • Team Alpha") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("profile_bio_input"),
        )

        if (existingProfile != null) {
          Spacer(Modifier.height(16.dp))
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(14.dp)) {
              Text("Local Member ID", style = MaterialTheme.typography.labelLarge)
              Text(
                text = existingProfile.memberId,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
              )
            }
          }
        }

        Spacer(Modifier.height(24.dp))
        Button(
          onClick = {
            onSaveProfile(displayName.ifBlank { "Member" }, bio.ifBlank { "Available offline" }, avatarUri)
          },
          enabled = displayName.isNotBlank() || isEditMode,
          modifier = Modifier.fillMaxWidth().height(54.dp).testTag("save_profile_button"),
        ) {
          Text(if (isEditMode) "Save Changes" else "Save & Enter Dashboard")
        }
      }
    }
  }
}
