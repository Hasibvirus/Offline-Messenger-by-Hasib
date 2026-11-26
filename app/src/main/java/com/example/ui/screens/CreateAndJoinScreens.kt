package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.model.ChatRoom
import com.example.ui.components.OfflineNoticeBanner
import com.example.ui.components.OfflineTopBar
import com.example.ui.components.RoomInviteQrDialog
import com.example.util.PermissionHelper
import com.example.util.QrCodeUtils
import java.util.concurrent.Executors

/** Screen 8: Create Group Screen */
@Composable
fun CreateGroupScreen(
  localDisplayName: String,
  onCreateGroup: (name: String, onCreated: (ChatRoom) -> Unit) -> Unit,
  onOpenGroupChat: (String) -> Unit,
  onBack: () -> Unit,
) {
  var groupName by remember { mutableStateOf("") }
  var createdRoom by remember { mutableStateOf<ChatRoom?>(null) }

  Scaffold(
    topBar = {
      OfflineTopBar(
        title = "Create Offline Group",
        subtitle = "Act as Star-Topology Host",
        onBack = onBack,
      )
    }
  ) { innerPadding ->
    Column(
      verticalArrangement = Arrangement.spacedBy(16.dp),
      modifier =
        Modifier.fillMaxSize()
          .padding(innerPadding)
          .padding(20.dp)
          .verticalScroll(rememberScrollState()),
    ) {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
      ) {
        Column(modifier = Modifier.padding(16.dp)) {
          Text("Group Details", style = MaterialTheme.typography.titleMedium)
          Spacer(Modifier.height(10.dp))
          OutlinedTextField(
            value = groupName,
            onValueChange = { groupName = it },
            label = { Text("Group Name") },
            placeholder = { Text("e.g., Field Rescue Team A") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("create_group_name_input"),
          )
          Spacer(Modifier.height(12.dp))
          Text(
            text =
              "Generates a unique 10-character cryptographic secret code and QR invitation. Messages are AES-256-GCM encrypted and relayed through you as Host.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(Modifier.height(16.dp))
          Button(
            onClick = {
              onCreateGroup(groupName.ifBlank { "Offline Group" }) { room -> createdRoom = room }
            },
            enabled = groupName.isNotBlank(),
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("create_group_submit_btn"),
          ) {
            Icon(Icons.Default.GroupAdd, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Create Group & Invite Code")
          }
        }
      }

      createdRoom?.let { room ->
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
          shape = RoundedCornerShape(18.dp),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Text("Group Ready!", style = MaterialTheme.typography.titleLarge)
            Text(
              "Invite Code: ${room.inviteCode}",
              style = MaterialTheme.typography.titleMedium,
              fontFamily = com.example.ui.theme.JetBrainsMonoFontFamily,
            )
            Spacer(Modifier.height(12.dp))
            Button(
              onClick = { onOpenGroupChat(room.roomId) },
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text("Open Group Chat")
            }
          }
        }
        RoomInviteQrDialog(
          room = room,
          hostName = localDisplayName,
          onDismiss = { onOpenGroupChat(room.roomId) },
        )
      }
    }
  }
}

/** Screen 9: Join Group / Private Room Screen (Code + CameraX QR Scanner) */
@Composable
fun JoinGroupScreen(
  isPrivateRoom: Boolean,
  connectedPeerCount: Int,
  onJoinWithCode: (code: String, roomIdHint: String, onDone: (Boolean) -> Unit) -> Unit,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  var inviteCode by remember { mutableStateOf("") }
  var roomIdHint by remember { mutableStateOf("") }
  var showScanner by remember { mutableStateOf(false) }
  var statusMsg by remember { mutableStateOf<String?>(null) }

  val camPermLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) showScanner = true
      else statusMsg = "Camera permission is required only to scan QR invitations."
    }

  Scaffold(
    topBar = {
      OfflineTopBar(
        title = if (isPrivateRoom) "Join Private Room" else "Join Offline Group",
        subtitle = "Challenge-Response Authentication",
        onBack = onBack,
      )
    }
  ) { innerPadding ->
    Column(
      verticalArrangement = Arrangement.spacedBy(14.dp),
      modifier =
        Modifier.fillMaxSize()
          .padding(innerPadding)
          .padding(20.dp)
          .verticalScroll(rememberScrollState()),
    ) {
      if (connectedPeerCount == 0) {
        OfflineNoticeBanner(
          "Connect to the room host in Nearby Devices first so your join proof can be verified."
        )
      }

      OutlinedTextField(
        value = inviteCode,
        onValueChange = { inviteCode = it.uppercase() },
        label = { Text("Secret Invitation Code") },
        placeholder = { Text("XXXXX-XXXXX") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("join_invite_code_input"),
      )

      Button(
        onClick = {
          onJoinWithCode(inviteCode, roomIdHint) { started ->
            statusMsg =
              if (started) "Cryptographic join request sent! Waiting for host verification..."
              else "Verify the 10-character code and ensure a nearby host is connected."
          }
        },
        enabled = inviteCode.isNotBlank(),
        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("join_room_submit_btn"),
      ) {
        Text("Authenticate & Join")
      }

      OutlinedButton(
        onClick = {
          if (PermissionHelper.hasCameraPermission(context)) {
            showScanner = !showScanner
          } else {
            camPermLauncher.launch(Manifest.permission.CAMERA)
          }
        },
        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("toggle_qr_scanner_btn"),
      ) {
        Icon(Icons.Default.QrCodeScanner, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(if (showScanner) "Close QR Scanner" else "Scan Invitation QR Code")
      }

      if (showScanner) {
        QrCameraScannerBox(
          onDecoded = { raw ->
            val parsed = QrCodeUtils.decodeInviteQrContent(raw)
            if (parsed != null) {
              inviteCode = parsed.inviteCode
              roomIdHint = parsed.roomId
              showScanner = false
              statusMsg = "QR recognized for '${parsed.roomName}'. Tap Authenticate & Join."
            }
          }
        )
      }

      statusMsg?.let { msg ->
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
          Text(msg, modifier = Modifier.padding(14.dp), style = MaterialTheme.typography.bodyMedium)
        }
      }
    }
  }
}

@Composable
private fun QrCameraScannerBox(onDecoded: (String) -> Unit) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val analyzerExecutor = remember { Executors.newSingleThreadExecutor() }

  DisposableEffect(Unit) { onDispose { analyzerExecutor.shutdown() } }

  Box(modifier = Modifier.fillMaxWidth().height(260.dp).clip(RoundedCornerShape(18.dp))) {
    AndroidView(
      factory = { ctx ->
        val previewView = PreviewView(ctx)
        val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
        cameraProviderFuture.addListener(
          {
            val cameraProvider = cameraProviderFuture.get()
            val preview =
              Preview.Builder().build().also {
                it.surfaceProvider = previewView.surfaceProvider
              }
            val analysis =
              ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
            analysis.setAnalyzer(analyzerExecutor) { imageProxy ->
              val buffer = imageProxy.planes[0].buffer
              val bytes = ByteArray(buffer.remaining())
              buffer.get(bytes)
              val decoded = QrCodeUtils.decodeQrFromYuv(bytes, imageProxy.width, imageProxy.height)
              if (decoded != null) {
                previewView.post { onDecoded(decoded) }
              }
              imageProxy.close()
            }
            runCatching {
              cameraProvider.unbindAll()
              cameraProvider.bindToLifecycle(
                lifecycleOwner,
                CameraSelector.DEFAULT_BACK_CAMERA,
                preview,
                analysis,
              )
            }
          },
          ContextCompat.getMainExecutor(ctx),
        )
        previewView
      },
      modifier = Modifier.fillMaxSize(),
    )
  }
}
