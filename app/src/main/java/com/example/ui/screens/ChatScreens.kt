package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.HowToVote
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audio.VoicePlaybackState
import com.example.model.ChatMessage
import com.example.model.ChatRoom
import com.example.model.GroupMember
import com.example.model.MessageStatus
import com.example.model.MessageType
import com.example.model.RoomType
import com.example.ui.components.AvatarBadge
import com.example.ui.components.EmptyRadarState
import com.example.ui.components.OfflineNoticeBanner
import com.example.ui.components.OfflineTopBar
import com.example.ui.components.RoomInviteQrDialog
import com.example.ui.components.formatDurationMs
import com.example.ui.components.formatFileSize
import com.example.ui.components.formatTimeShort

/** Screen 6: Private Chat Screen (shows private rooms list/create/join when room == null, or live encrypted chat) */
@Composable
fun PrivateChatScreen(
  selectedRoom: ChatRoom?,
  privateRooms: List<ChatRoom>,
  messages: List<ChatMessage>,
  members: List<GroupMember>,
  connectedPeerCount: Int,
  localDisplayName: String,
  playbackState: VoicePlaybackState,
  onSelectRoom: (String) -> Unit,
  onCreatePrivateRoom: (String) -> Unit,
  onOpenJoinPrivateRoom: () -> Unit,
  onSendMessage: (roomId: String, text: String, isAnnouncement: Boolean) -> Unit,
  onSendFileUri: (roomId: String, uri: Uri) -> Unit,
  onOpenVoiceNotes: (roomId: String) -> Unit,
  onTogglePlayVoice: (messageId: String, filePath: String) -> Unit,
  onDeleteMessage: (ChatMessage) -> Unit,
  onLeaveOrDeleteRoom: (String) -> Unit,
  onClearUnread: (String) -> Unit,
  onBack: () -> Unit,
) {
  if (selectedRoom == null) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var newRoomName by remember { mutableStateOf("") }

    Scaffold(
      topBar = {
        OfflineTopBar(
          title = "Private Chats",
          subtitle = "Secret code + AES-256-GCM",
          onBack = onBack,
        )
      },
      floatingActionButton = {
        FloatingActionButton(
          onClick = { showCreateDialog = true },
          modifier = Modifier.testTag("create_private_room_fab"),
        ) {
          Icon(Icons.Default.Add, contentDescription = "Create private room")
        }
      },
    ) { innerPadding ->
      LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().padding(innerPadding),
      ) {
        item {
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
              onClick = { showCreateDialog = true },
              modifier = Modifier.weight(1f).testTag("create_private_room_btn"),
            ) {
              Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("New Private Room")
            }
            OutlinedButton(
              onClick = onOpenJoinPrivateRoom,
              modifier = Modifier.weight(1f).testTag("join_private_room_btn"),
            ) {
              Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("Join via Code")
            }
          }
        }
        if (privateRooms.isEmpty()) {
          item {
            EmptyRadarState(
              title = "No Private Rooms",
              subtitle =
                "Create a private room to generate a random cryptographic invitation code and QR code.",
            )
          }
        } else {
          items(privateRooms, key = { it.roomId }) { room ->
            RoomListCard(room = room, onClick = { onSelectRoom(room.roomId) })
          }
        }
      }
    }

    if (showCreateDialog) {
      AlertDialog(
        onDismissRequest = { showCreateDialog = false },
        title = { Text("Create Private Room") },
        text = {
          OutlinedTextField(
            value = newRoomName,
            onValueChange = { newRoomName = it },
            label = { Text("Room Name") },
            placeholder = { Text("e.g., Direct Ops Link") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("private_room_name_input"),
          )
        },
        confirmButton = {
          Button(
            onClick = {
              onCreatePrivateRoom(newRoomName.ifBlank { "Private Room" })
              newRoomName = ""
              showCreateDialog = false
            }
          ) {
            Text("Create & Generate Code")
          }
        },
        dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") } },
      )
    }
    return
  }

  ConversationScreenBody(
    room = selectedRoom,
    messages = messages,
    members = members,
    connectedPeerCount = connectedPeerCount,
    localDisplayName = localDisplayName,
    playbackState = playbackState,
    onSendMessage = { text, ann -> onSendMessage(selectedRoom.roomId, text, ann) },
    onSendFileUri = { uri -> onSendFileUri(selectedRoom.roomId, uri) },
    onOpenVoiceNotes = { onOpenVoiceNotes(selectedRoom.roomId) },
    onTogglePlayVoice = onTogglePlayVoice,
    onDeleteMessage = onDeleteMessage,
    onOpenWalkie = null,
    onOpenPolls = null,
    onOpenMembers = null,
    onOpenGroupSettings = null,
    onLeaveOrDelete = { onLeaveOrDeleteRoom(selectedRoom.roomId) },
    onClearUnread = { onClearUnread(selectedRoom.roomId) },
    onBack = onBack,
  )
}

/** Screen 7: Group Chat Screen */
@Composable
fun GroupChatScreen(
  selectedRoom: ChatRoom?,
  groupRooms: List<ChatRoom>,
  messages: List<ChatMessage>,
  members: List<GroupMember>,
  connectedPeerCount: Int,
  localDisplayName: String,
  playbackState: VoicePlaybackState,
  onSelectRoom: (String) -> Unit,
  onOpenCreateGroup: () -> Unit,
  onOpenJoinGroup: () -> Unit,
  onSendMessage: (roomId: String, text: String, isAnnouncement: Boolean) -> Unit,
  onSendFileUri: (roomId: String, uri: Uri) -> Unit,
  onOpenVoiceNotes: (roomId: String) -> Unit,
  onTogglePlayVoice: (messageId: String, filePath: String) -> Unit,
  onDeleteMessage: (ChatMessage) -> Unit,
  onOpenWalkie: (roomId: String) -> Unit,
  onOpenPolls: (roomId: String) -> Unit,
  onOpenMembers: (roomId: String) -> Unit,
  onOpenGroupSettings: (roomId: String) -> Unit,
  onClearUnread: (String) -> Unit,
  onBack: () -> Unit,
) {
  if (selectedRoom == null) {
    Scaffold(
      topBar = {
        OfflineTopBar(
          title = "My Groups",
          subtitle = "Host-Relayed Star Topology",
          onBack = onBack,
        )
      },
      floatingActionButton = {
        FloatingActionButton(
          onClick = onOpenCreateGroup,
          modifier = Modifier.testTag("create_group_fab"),
        ) {
          Icon(Icons.Default.Add, contentDescription = "Create group")
        }
      },
    ) { innerPadding ->
      LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().padding(innerPadding),
      ) {
        item {
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
              onClick = onOpenCreateGroup,
              modifier = Modifier.weight(1f).testTag("open_create_group_btn"),
            ) {
              Icon(Icons.Default.Group, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("Create Group")
            }
            OutlinedButton(
              onClick = onOpenJoinGroup,
              modifier = Modifier.weight(1f).testTag("open_join_group_btn"),
            ) {
              Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("Join Group")
            }
          }
        }
        if (groupRooms.isEmpty()) {
          item {
            EmptyRadarState(
              title = "No Offline Groups Yet",
              subtitle = "Create a group to act as the local Star Host or join a teammate's group via code/QR.",
            )
          }
        } else {
          items(groupRooms, key = { it.roomId }) { room ->
            RoomListCard(room = room, onClick = { onSelectRoom(room.roomId) })
          }
        }
      }
    }
    return
  }

  ConversationScreenBody(
    room = selectedRoom,
    messages = messages,
    members = members,
    connectedPeerCount = connectedPeerCount,
    localDisplayName = localDisplayName,
    playbackState = playbackState,
    onSendMessage = { text, ann -> onSendMessage(selectedRoom.roomId, text, ann) },
    onSendFileUri = { uri -> onSendFileUri(selectedRoom.roomId, uri) },
    onOpenVoiceNotes = { onOpenVoiceNotes(selectedRoom.roomId) },
    onTogglePlayVoice = onTogglePlayVoice,
    onDeleteMessage = onDeleteMessage,
    onOpenWalkie = { onOpenWalkie(selectedRoom.roomId) },
    onOpenPolls = { onOpenPolls(selectedRoom.roomId) },
    onOpenMembers = { onOpenMembers(selectedRoom.roomId) },
    onOpenGroupSettings = { onOpenGroupSettings(selectedRoom.roomId) },
    onLeaveOrDelete = null,
    onClearUnread = { onClearUnread(selectedRoom.roomId) },
    onBack = onBack,
  )
}

@Composable
private fun RoomListCard(room: ChatRoom, onClick: () -> Unit) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = RoundedCornerShape(16.dp),
    modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(14.dp)) {
      AvatarBadge(name = room.name)
      Spacer(Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
          Text(room.name, style = MaterialTheme.typography.titleMedium)
          Text(formatTimeShort(room.lastMessageTime), style = MaterialTheme.typography.labelSmall)
        }
        Text(
          text = room.lastMessagePreview.ifBlank { "Code: ${room.inviteCode}" },
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun ConversationScreenBody(
  room: ChatRoom,
  messages: List<ChatMessage>,
  members: List<GroupMember>,
  connectedPeerCount: Int,
  localDisplayName: String,
  playbackState: VoicePlaybackState,
  onSendMessage: (text: String, isAnnouncement: Boolean) -> Unit,
  onSendFileUri: (Uri) -> Unit,
  onOpenVoiceNotes: () -> Unit,
  onTogglePlayVoice: (messageId: String, filePath: String) -> Unit,
  onDeleteMessage: (ChatMessage) -> Unit,
  onOpenWalkie: (() -> Unit)?,
  onOpenPolls: (() -> Unit)?,
  onOpenMembers: (() -> Unit)?,
  onOpenGroupSettings: (() -> Unit)?,
  onLeaveOrDelete: (() -> Unit)?,
  onClearUnread: () -> Unit,
  onBack: () -> Unit,
) {
  LaunchedEffect(room.roomId) { onClearUnread() }

  var inputText by remember { mutableStateOf("") }
  var announcementMode by remember { mutableStateOf(false) }
  var showQrDialog by remember { mutableStateOf(false) }
  var confirmDelete by remember { mutableStateOf(false) }

  val photoLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) onSendFileUri(uri)
    }
  val docLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) onSendFileUri(uri)
    }

  Scaffold(
    topBar = {
      OfflineTopBar(
        title = room.name,
        subtitle =
          if (room.roomType == RoomType.GROUP)
            "${members.size} members • ${if (room.isHost) "Host" else "Member"}"
          else "Code: ${room.inviteCode}",
        onBack = onBack,
        actions = {
          IconButton(onClick = { showQrDialog = true }) {
            Icon(Icons.Default.QrCode2, contentDescription = "Show QR invitation")
          }
          if (onOpenWalkie != null) {
            IconButton(onClick = onOpenWalkie) {
              Icon(Icons.Default.RecordVoiceOver, contentDescription = "Walkie-Talkie")
            }
          }
          if (onOpenPolls != null) {
            IconButton(onClick = onOpenPolls) {
              Icon(Icons.Default.HowToVote, contentDescription = "Group Polls")
            }
          }
          if (onOpenMembers != null) {
            IconButton(onClick = onOpenMembers) {
              Icon(Icons.Default.Group, contentDescription = "Members")
            }
          }
          if (onOpenGroupSettings != null) {
            IconButton(onClick = onOpenGroupSettings) {
              Icon(Icons.Default.Settings, contentDescription = "Group settings")
            }
          }
          if (onLeaveOrDelete != null) {
            IconButton(onClick = { confirmDelete = true }) {
              Icon(Icons.Default.Delete, contentDescription = "Leave or delete chat")
            }
          }
        },
      )
    }
  ) { innerPadding ->
    Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
      if (connectedPeerCount == 0) {
        Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
          OfflineNoticeBanner(
            "No nearby peer currently connected. Messages are saved locally; connect in Nearby Devices to transmit."
          )
        }
      }

      LazyColumn(
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.weight(1f).fillMaxWidth(),
      ) {
        if (messages.isEmpty()) {
          item {
            EmptyRadarState(
              title = "Encrypted Channel Ready",
              subtitle = "Share invite code ${room.inviteCode} or scan QR to start chatting offline.",
            )
          }
        } else {
          items(messages, key = { it.messageId }) { msg ->
            ChatBubbleItem(
              message = msg,
              playbackState = playbackState,
              onTogglePlayVoice = onTogglePlayVoice,
              onDelete = { onDeleteMessage(msg) },
            )
          }
        }
      }

      // Message Composer Bar
      Surface(tonalElevation = 4.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
              onClick = {
                photoLauncher.launch(
                  PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                )
              }
            ) {
              Icon(Icons.Default.Image, contentDescription = "Send photo or video")
            }
            IconButton(onClick = { docLauncher.launch(arrayOf("*/*")) }) {
              Icon(Icons.Default.AttachFile, contentDescription = "Attach file or PDF")
            }
            IconButton(onClick = onOpenVoiceNotes) {
              Icon(Icons.Default.Mic, contentDescription = "Record voice message")
            }
            if (room.roomType == RoomType.GROUP && room.isHost) {
              IconButton(onClick = { announcementMode = !announcementMode }) {
                Icon(
                  Icons.Default.Campaign,
                  contentDescription = "Toggle announcement",
                  tint =
                    if (announcementMode) MaterialTheme.colorScheme.tertiary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
          Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
              value = inputText,
              onValueChange = { inputText = it },
              placeholder = {
                Text(if (announcementMode) "Broadcast group announcement..." else "Write encrypted message...")
              },
              maxLines = 3,
              modifier = Modifier.weight(1f).testTag("chat_message_input"),
            )
            Spacer(Modifier.width(8.dp))
            Button(
              onClick = {
                onSendMessage(inputText, announcementMode)
                inputText = ""
                announcementMode = false
              },
              enabled = inputText.isNotBlank(),
              modifier = Modifier.height(52.dp).testTag("chat_send_button"),
            ) {
              Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
            }
          }
        }
      }
    }
  }

  if (showQrDialog) {
    RoomInviteQrDialog(room = room, hostName = localDisplayName, onDismiss = { showQrDialog = false })
  }

  if (confirmDelete && onLeaveOrDelete != null) {
    AlertDialog(
      onDismissRequest = { confirmDelete = false },
      title = { Text("Leave & Delete Private Chat?") },
      text = { Text("All local messages for ${room.name} will be permanently deleted.") },
      confirmButton = {
        Button(
          onClick = {
            confirmDelete = false
            onLeaveOrDelete()
          }
        ) {
          Text("Delete")
        }
      },
      dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
    )
  }
}

@Composable
private fun ChatBubbleItem(
  message: ChatMessage,
  playbackState: VoicePlaybackState,
  onTogglePlayVoice: (String, String) -> Unit,
  onDelete: () -> Unit,
) {
  val align = if (message.isOutgoing) Alignment.End else Alignment.Start
  val bubbleColor =
    when {
      message.messageType == MessageType.SOS_ALERT -> MaterialTheme.colorScheme.errorContainer
      message.messageType == MessageType.ANNOUNCEMENT -> MaterialTheme.colorScheme.tertiaryContainer
      message.isOutgoing -> MaterialTheme.colorScheme.primaryContainer
      else -> MaterialTheme.colorScheme.surfaceVariant
    }

  Column(horizontalAlignment = align, modifier = Modifier.fillMaxWidth()) {
    Surface(
      color = bubbleColor,
      shape = RoundedCornerShape(16.dp),
      modifier = Modifier.widthIn(max = 310.dp),
    ) {
      Column(modifier = Modifier.padding(12.dp)) {
        Row(
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text =
              if (message.messageType == MessageType.ANNOUNCEMENT) "ANNOUNCEMENT • ${message.senderName}"
              else message.senderName,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
          )
          IconButton(onClick = onDelete, modifier = Modifier.size(22.dp)) {
            Icon(
              Icons.Default.Delete,
              contentDescription = "Delete message",
              modifier = Modifier.size(14.dp),
            )
          }
        }
        Spacer(Modifier.height(4.dp))

        if (message.messageType == MessageType.VOICE && !message.localFilePath.isNullOrBlank()) {
          val isPlayingThis =
            playbackState.playingMessageId == message.messageId && playbackState.isPlaying
          Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
              onClick = { onTogglePlayVoice(message.messageId, message.localFilePath) },
              modifier = Modifier.size(40.dp),
            ) {
              Icon(
                if (isPlayingThis) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = "Play or pause voice note",
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                "Voice Note • ${formatDurationMs(message.durationMs)}",
                style = MaterialTheme.typography.bodyMedium,
              )
              if (playbackState.playingMessageId == message.messageId && playbackState.durationMs > 0) {
                LinearProgressIndicator(
                  progress = {
                    (playbackState.positionMs.toFloat() / playbackState.durationMs.toFloat())
                      .coerceIn(0f, 1f)
                  },
                  modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                )
              }
            }
          }
        } else {
          Text(text = message.textContent, style = MaterialTheme.typography.bodyLarge)
          if (message.fileSizeBytes > 0L) {
            Text(
              text = formatFileSize(message.fileSizeBytes),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        Spacer(Modifier.height(4.dp))
        Row(
          horizontalArrangement = Arrangement.End,
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = formatTimeShort(message.timestamp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          if (message.isOutgoing) {
            Spacer(Modifier.width(4.dp))
            Icon(
              imageVector =
                if (message.status == MessageStatus.DELIVERED) Icons.Default.DoneAll
                else Icons.Default.Done,
              contentDescription = message.status.name,
              modifier = Modifier.size(14.dp),
            )
          }
        }
      }
    }
  }
}
