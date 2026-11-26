package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.ChatMessage
import com.example.model.ChatRoom
import com.example.model.GroupMember
import com.example.model.MemberRole
import com.example.ui.components.AvatarBadge
import com.example.ui.components.EmptyRadarState
import com.example.ui.components.OfflineTopBar
import com.example.ui.components.RoomInviteQrDialog
import com.example.ui.components.StatusPill
import com.example.ui.components.formatDateTime

/** Screen 15: Message History Screen */
@Composable
fun MessageHistoryScreen(
  query: String,
  messages: List<ChatMessage>,
  onQueryChange: (String) -> Unit,
  onDeleteMessage: (ChatMessage) -> Unit,
  onBack: () -> Unit,
) {
  Scaffold(
    topBar = {
      OfflineTopBar(
        title = "Message History",
        subtitle = "Local Room Database (${messages.size} records)",
        onBack = onBack,
      )
    }
  ) { innerPadding ->
    Column(modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp)) {
      Spacer(Modifier.height(8.dp))
      OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        label = { Text("Search messages, senders, or files") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("history_search_input"),
      )
      Spacer(Modifier.height(10.dp))

      if (messages.isEmpty()) {
        EmptyRadarState(
          title = "No Matching History",
          subtitle = "Local messages stay persisted offline even after closing the app.",
        )
      } else {
        LazyColumn(
          contentPadding = PaddingValues(vertical = 8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxSize(),
        ) {
          items(messages, key = { it.messageId }) { msg ->
            Card(
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              shape = RoundedCornerShape(14.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(12.dp),
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    Text(
                      "${msg.senderName} • ${msg.messageType.name}",
                      style = MaterialTheme.typography.labelLarge,
                      color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                      formatDateTime(msg.timestamp),
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Spacer(Modifier.height(4.dp))
                  Text(msg.textContent, style = MaterialTheme.typography.bodyLarge)
                }
                IconButton(onClick = { onDeleteMessage(msg) }) {
                  Icon(Icons.Default.Delete, contentDescription = "Delete message")
                }
              }
            }
          }
        }
      }
    }
  }
}

/** Screen 16: Member Management Screen */
@Composable
fun MemberManagementScreen(
  room: ChatRoom?,
  members: List<GroupMember>,
  localMemberId: String?,
  localDisplayName: String,
  onSetRole: (memberId: String, role: MemberRole) -> Unit,
  onKickMember: (memberId: String) -> Unit,
  onBack: () -> Unit,
) {
  var showQrDialog by remember { mutableStateOf(false) }
  val canManage =
    members.firstOrNull { it.memberId == localMemberId }?.role != MemberRole.MEMBER

  val connectedMembers = members.filter { it.isConnected }
  val offlineMembers = members.filter { !it.isConnected }

  Scaffold(
    topBar = {
      OfflineTopBar(
        title = "Members",
        subtitle = "${connectedMembers.size} online • ${offlineMembers.size} offline",
        onBack = onBack,
        actions = {
          if (room != null) {
            IconButton(onClick = { showQrDialog = true }) {
              Icon(Icons.Default.QrCode2, contentDescription = "Share invite QR")
            }
          }
        },
      )
    }
  ) { innerPadding ->
    LazyColumn(
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.fillMaxSize().padding(innerPadding),
    ) {
      if (connectedMembers.isNotEmpty()) {
        item { Text("Connected Members", style = MaterialTheme.typography.titleMedium) }
        items(connectedMembers, key = { it.memberId }) { member ->
          MemberRowCard(
            member = member,
            isSelf = member.memberId == localMemberId,
            canManage = canManage,
            onToggleAdmin = {
              val nextRole =
                if (member.role == MemberRole.ADMIN) MemberRole.MEMBER else MemberRole.ADMIN
              onSetRole(member.memberId, nextRole)
            },
            onKick = { onKickMember(member.memberId) },
          )
        }
      }

      if (offlineMembers.isNotEmpty()) {
        item { Text("Previously Known (Offline)", style = MaterialTheme.typography.titleMedium) }
        items(offlineMembers, key = { it.memberId }) { member ->
          MemberRowCard(
            member = member,
            isSelf = member.memberId == localMemberId,
            canManage = canManage,
            onToggleAdmin = {
              val nextRole =
                if (member.role == MemberRole.ADMIN) MemberRole.MEMBER else MemberRole.ADMIN
              onSetRole(member.memberId, nextRole)
            },
            onKick = { onKickMember(member.memberId) },
          )
        }
      }
    }
  }

  if (showQrDialog && room != null) {
    RoomInviteQrDialog(room = room, hostName = localDisplayName, onDismiss = { showQrDialog = false })
  }
}

@Composable
private fun MemberRowCard(
  member: GroupMember,
  isSelf: Boolean,
  canManage: Boolean,
  onToggleAdmin: () -> Unit,
  onKick: () -> Unit,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = RoundedCornerShape(16.dp),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(14.dp)) {
      AvatarBadge(name = member.displayName)
      Spacer(Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = if (isSelf) "${member.displayName} (You)" else member.displayName,
          style = MaterialTheme.typography.titleMedium,
        )
        Text(
          text =
            "${member.role.name} • ${if (member.isConnected) "Online" else "Last seen ${formatDateTime(member.lastSeenAt)}"}",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      StatusPill(
        text = if (member.isConnected) "Live" else "Offline",
        containerColor =
          if (member.isConnected) MaterialTheme.colorScheme.secondaryContainer
          else MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurface,
      )
      if (canManage && !isSelf && member.role != MemberRole.HOST) {
        IconButton(onClick = onToggleAdmin) {
          Icon(Icons.Default.AdminPanelSettings, contentDescription = "Toggle admin role")
        }
        IconButton(onClick = onKick) {
          Icon(
            Icons.Default.PersonRemove,
            contentDescription = "Remove member",
            tint = MaterialTheme.colorScheme.error,
          )
        }
      }
    }
  }
}

/** Screen 17: Group Settings Screen */
@Composable
fun GroupSettingsScreen(
  room: ChatRoom?,
  localDisplayName: String,
  onRenameRoom: (String) -> Unit,
  onSetMuted: (Boolean) -> Unit,
  onClearHistory: () -> Unit,
  onLeaveOrDelete: () -> Unit,
  onOpenMembers: () -> Unit,
  onBack: () -> Unit,
) {
  if (room == null) {
    Scaffold(topBar = { OfflineTopBar(title = "Group Settings", onBack = onBack) }) { p ->
      EmptyRadarState(
        title = "Group Removed",
        subtitle = "This group is no longer on this device.",
        modifier = Modifier.padding(p),
      )
    }
    return
  }

  var renameText by remember(room.name) { mutableStateOf(room.name) }
  var showQr by remember { mutableStateOf(false) }
  var confirmLeave by remember { mutableStateOf(false) }

  Scaffold(
    topBar = {
      OfflineTopBar(
        title = "Group Settings",
        subtitle = room.name,
        onBack = onBack,
      )
    }
  ) { innerPadding ->
    Column(
      verticalArrangement = Arrangement.spacedBy(14.dp),
      modifier =
        Modifier.fillMaxSize()
          .padding(innerPadding)
          .padding(16.dp)
          .verticalScroll(rememberScrollState()),
    ) {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
      ) {
        Column(modifier = Modifier.padding(16.dp)) {
          Text("Group Identity & Invite", style = MaterialTheme.typography.titleMedium)
          Spacer(Modifier.height(10.dp))
          OutlinedTextField(
            value = renameText,
            onValueChange = { renameText = it },
            label = { Text("Group Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          Spacer(Modifier.height(8.dp))
          Button(
            onClick = { onRenameRoom(renameText) },
            enabled = renameText.isNotBlank() && renameText != room.name,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("Save Name")
          }
          Spacer(Modifier.height(8.dp))
          OutlinedButton(onClick = { showQr = true }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Show Code & QR (${room.inviteCode})")
          }
          Spacer(Modifier.height(8.dp))
          OutlinedButton(onClick = onOpenMembers, modifier = Modifier.fillMaxWidth()) {
            Text("Manage Group Members")
          }
        }
      }

      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth().padding(16.dp),
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Mute Notifications", style = MaterialTheme.typography.titleMedium)
            Text(
              "Silence regular chat alerts for this group",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(checked = room.isMuted, onCheckedChange = onSetMuted)
        }
      }

      OutlinedButton(
        onClick = onClearHistory,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text("Clear Local Message History")
      }

      Button(
        onClick = { confirmLeave = true },
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
        modifier = Modifier.fillMaxWidth().height(52.dp),
      ) {
        Text(if (room.isHost) "Delete Group" else "Leave Group")
      }
    }
  }

  if (showQr) {
    RoomInviteQrDialog(room = room, hostName = localDisplayName, onDismiss = { showQr = false })
  }

  if (confirmLeave) {
    AlertDialog(
      onDismissRequest = { confirmLeave = false },
      title = { Text(if (room.isHost) "Delete Group?" else "Leave Group?") },
      text = { Text("Removes ${room.name} and its local chat messages from this device.") },
      confirmButton = {
        Button(
          onClick = {
            confirmLeave = false
            onLeaveOrDelete()
          },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
        ) {
          Text(if (room.isHost) "Delete" else "Leave")
        }
      },
      dismissButton = { TextButton(onClick = { confirmLeave = false }) { Text("Cancel") } },
    )
  }
}
