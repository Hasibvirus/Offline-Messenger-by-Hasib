package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.VoicePlaybackState
import com.example.audio.VoiceRecordingState
import com.example.model.ChatMessage
import com.example.model.ChatRoom
import com.example.model.TransportQuality
import com.example.model.WalkieState
import com.example.ui.components.EmptyRadarState
import com.example.ui.components.OfflineNoticeBanner
import com.example.ui.components.OfflineTopBar
import com.example.ui.components.StatusPill
import com.example.ui.components.formatDurationMs
import com.example.ui.components.formatTimeShort
import com.example.util.PermissionHelper

/** Screen 10: Walkie-Talkie Screen */
@Composable
fun WalkieTalkieScreen(
  initialRoomId: String?,
  rooms: List<ChatRoom>,
  walkieState: WalkieState,
  connectedPeerCount: Int,
  onSelectRoom: (String) -> Unit,
  onStartPtt: (String) -> Unit,
  onStopPtt: () -> Unit,
  onToggleMute: () -> Unit,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  var selectedRoomId by remember(initialRoomId, rooms) {
    mutableStateOf(initialRoomId ?: walkieState.activeRoomId ?: rooms.firstOrNull()?.roomId)
  }
  var hasMicPerm by remember { mutableStateOf(PermissionHelper.hasAudioPermission(context)) }
  val micPermLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      hasMicPerm = granted
    }

  LaunchedEffect(selectedRoomId) {
    selectedRoomId?.let(onSelectRoom)
  }

  val pulse = rememberInfiniteTransition(label = "pttPulse")
  val activeScale by
    pulse.animateFloat(
      initialValue = 1.0f,
      targetValue = if (walkieState.isTransmitting || walkieState.isReceiving) 1.09f else 1.0f,
      animationSpec = infiniteRepeatable(tween(550), RepeatMode.Reverse),
      label = "pttScale",
    )

  Scaffold(
    topBar = {
      OfflineTopBar(
        title = "Walkie-Talkie",
        subtitle = "Low-Latency Nearby Audio Stream",
        onBack = onBack,
        actions = {
          IconButton(onClick = onToggleMute, modifier = Modifier.testTag("walkie_mute_btn")) {
            Icon(
              imageVector = if (walkieState.isMuted) Icons.Default.MicOff else Icons.Default.Mic,
              contentDescription = if (walkieState.isMuted) "Unmute microphone" else "Mute microphone",
              tint = if (walkieState.isMuted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
          }
        },
      )
    }
  ) { innerPadding ->
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(14.dp),
      modifier = Modifier.fillMaxSize().padding(innerPadding).padding(16.dp),
    ) {
      Image(
        painter = painterResource(id = R.drawable.img_walkie_hero),
        contentDescription = "Walkie-Talkie waveform",
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(20.dp)),
      )

      // Room channel selector
      if (rooms.isEmpty()) {
        OfflineNoticeBanner("Create or join a Group / Private Room first to select a Walkie-Talkie channel.")
      } else {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          items(rooms, key = { it.roomId }) { room ->
            FilterChip(
              selected = room.roomId == selectedRoomId,
              onClick = {
                selectedRoomId = room.roomId
                onSelectRoom(room.roomId)
              },
              label = { Text(room.name) },
            )
          }
        }
      }

      // Live Speaker & Link Quality Card
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(16.dp)) {
          Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
          ) {
            StatusPill(
              text =
                when {
                  walkieState.isTransmitting -> "TRANSMITTING"
                  walkieState.isReceiving -> "RECEIVING"
                  else -> "CHANNEL STANDBY"
                },
              containerColor =
                when {
                  walkieState.isTransmitting -> MaterialTheme.colorScheme.tertiaryContainer
                  walkieState.isReceiving -> MaterialTheme.colorScheme.secondaryContainer
                  else -> MaterialTheme.colorScheme.surfaceVariant
                },
              contentColor = MaterialTheme.colorScheme.onSurface,
              icon = Icons.Default.GraphicEq,
            )
            StatusPill(
              text =
                when (walkieState.quality) {
                  TransportQuality.HIGH_WIFI -> "Wi-Fi High"
                  TransportQuality.BLUETOOTH_LOW_BANDWIDTH -> "Bluetooth"
                  TransportQuality.UNKNOWN -> "$connectedPeerCount peer(s)"
                },
              containerColor = MaterialTheme.colorScheme.primaryContainer,
              contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
          Spacer(Modifier.height(10.dp))
          Text(
            text =
              if (walkieState.currentSpeakerName != null) {
                "Active Speaker: ${walkieState.currentSpeakerName}"
              } else {
                "Active Speaker: None (Speaking Lock Free)"
              },
            style = MaterialTheme.typography.titleMedium,
          )
          if (walkieState.isMuted) {
            Text(
              text = "Microphone is muted (transmitting silence)",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.error,
            )
          }
          walkieState.errorMessage?.let { err ->
            Spacer(Modifier.height(4.dp))
            Text(err, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
          }
        }
      }

      if (!hasMicPerm) {
        Button(onClick = { micPermLauncher.launch(Manifest.permission.RECORD_AUDIO) }) {
          Text("Grant Microphone Permission")
        }
      }

      Spacer(Modifier.weight(1f))

      // Large Press-and-Hold Push-To-Talk Button
      val activeRoom = selectedRoomId
      val pttColor =
        when {
          walkieState.isTransmitting -> MaterialTheme.colorScheme.tertiary
          walkieState.isReceiving -> MaterialTheme.colorScheme.secondary
          else -> MaterialTheme.colorScheme.primary
        }

      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(204.dp)
            .scale(activeScale)
            .clip(CircleShape)
            .background(pttColor.copy(alpha = 0.22f))
            .padding(16.dp)
            .clip(CircleShape)
            .background(pttColor)
            .pointerInput(activeRoom, hasMicPerm) {
              detectTapGestures(
                onPress = {
                  if (!hasMicPerm) {
                    micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    return@detectTapGestures
                  }
                  if (activeRoom != null) {
                    onStartPtt(activeRoom)
                    tryAwaitRelease()
                    onStopPtt()
                  }
                }
              )
            }
            .testTag("walkie_ptt_button"),
      ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Icon(
            imageVector = Icons.Default.RecordVoiceOver,
            contentDescription = "Hold to speak",
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(56.dp),
          )
          Spacer(Modifier.height(8.dp))
          Text(
            text = if (walkieState.isTransmitting) "RELEASE\nTO STOP" else "HOLD TO\nSPEAK",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimary,
            textAlign = TextAlign.Center,
          )
        }
      }

      Spacer(Modifier.weight(1f))
    }
  }
}

/** Screen 12: Voice Message Screen */
@Composable
fun VoiceMessageScreen(
  initialRoomId: String?,
  rooms: List<ChatRoom>,
  voiceMessages: List<ChatMessage>,
  recordingState: VoiceRecordingState,
  playbackState: VoicePlaybackState,
  onStartRecording: () -> Unit,
  onCancelRecording: () -> Unit,
  onStopAndSend: (roomId: String) -> Unit,
  onTogglePlay: (messageId: String, filePath: String) -> Unit,
  onDeleteVoiceMessage: (ChatMessage) -> Unit,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  var selectedRoomId by remember(initialRoomId, rooms) {
    mutableStateOf(initialRoomId ?: rooms.firstOrNull()?.roomId)
  }
  var hasMicPerm by remember { mutableStateOf(PermissionHelper.hasAudioPermission(context)) }
  val micLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      hasMicPerm = granted
      if (granted) onStartRecording()
    }

  Scaffold(
    topBar = {
      OfflineTopBar(
        title = "Voice Notes",
        subtitle = "Record, Playback & Offline Send",
        onBack = onBack,
      )
    }
  ) { innerPadding ->
    LazyColumn(
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.fillMaxSize().padding(innerPadding),
    ) {
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = RoundedCornerShape(18.dp),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Text("Target Channel", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            if (rooms.isEmpty()) {
              Text(
                "Create or join a chat room first to send voice notes.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            } else {
              LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(rooms, key = { it.roomId }) { room ->
                  FilterChip(
                    selected = room.roomId == selectedRoomId,
                    onClick = { selectedRoomId = room.roomId },
                    label = { Text(room.name) },
                  )
                }
              }
            }

            Spacer(Modifier.height(14.dp))
            if (recordingState.isRecording) {
              Text(
                text = "Recording: ${formatDurationMs(recordingState.durationMs)}",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.error,
                fontFamily = com.example.ui.theme.JetBrainsMonoFontFamily,
              )
              Spacer(Modifier.height(10.dp))
              Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                  onClick = { selectedRoomId?.let(onStopAndSend) },
                  enabled = selectedRoomId != null,
                  modifier = Modifier.weight(1f).testTag("voice_send_btn"),
                ) {
                  Icon(Icons.Default.Send, contentDescription = null)
                  Spacer(Modifier.width(6.dp))
                  Text("Stop & Send")
                }
                OutlinedButton(
                  onClick = onCancelRecording,
                  colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                  Icon(Icons.Default.Stop, contentDescription = null)
                  Spacer(Modifier.width(4.dp))
                  Text("Discard")
                }
              }
            } else {
              Button(
                onClick = {
                  if (hasMicPerm) onStartRecording()
                  else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                },
                enabled = selectedRoomId != null,
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("voice_record_btn"),
              ) {
                Icon(Icons.Default.Mic, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Start Recording Voice Note")
              }
            }
          }
        }
      }

      if (voiceMessages.isEmpty()) {
        item {
          EmptyRadarState(
            title = "No Saved Voice Notes",
            subtitle = "Recorded and received voice notes are stored locally for offline playback.",
          )
        }
      } else {
        items(voiceMessages, key = { it.messageId }) { msg ->
          val isThisPlaying =
            playbackState.playingMessageId == msg.messageId && playbackState.isPlaying
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
              IconButton(
                onClick = { msg.localFilePath?.let { onTogglePlay(msg.messageId, it) } },
                enabled = !msg.localFilePath.isNullOrBlank(),
              ) {
                Icon(
                  if (isThisPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                  contentDescription = "Play or pause voice note",
                )
              }
              Column(modifier = Modifier.weight(1f)) {
                Text("${msg.senderName} • ${formatDurationMs(msg.durationMs)}", style = MaterialTheme.typography.titleMedium)
                Text(formatTimeShort(msg.timestamp), style = MaterialTheme.typography.labelSmall)
                if (playbackState.playingMessageId == msg.messageId && playbackState.durationMs > 0) {
                  LinearProgressIndicator(
                    progress = {
                      (playbackState.positionMs.toFloat() / playbackState.durationMs.toFloat())
                        .coerceIn(0f, 1f)
                    },
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                  )
                }
              }
              IconButton(onClick = { onDeleteVoiceMessage(msg) }) {
                Icon(Icons.Default.Delete, contentDescription = "Delete voice note")
              }
            }
          }
        }
      }
    }
  }
}
