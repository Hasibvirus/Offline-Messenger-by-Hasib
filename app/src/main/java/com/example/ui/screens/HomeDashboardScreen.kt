package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.FolderShared
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.HowToVote
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ChatRoom
import com.example.model.ConnectionState
import com.example.model.LanguageMode
import com.example.model.LocalConnectivityInfo
import com.example.model.PeerDevice
import com.example.model.RoomType
import com.example.model.SosAlertItem
import com.example.model.UserProfile
import com.example.ui.components.AvatarBadge
import com.example.ui.components.OfflineNoticeBanner
import com.example.ui.components.StatusPill
import com.example.ui.components.formatTimeShort
import com.example.util.AppStrings

/** Screen 4: Home Dashboard */
@Composable
fun HomeDashboardScreen(
  profile: UserProfile?,
  languageMode: LanguageMode,
  connectivity: LocalConnectivityInfo,
  peers: List<PeerDevice>,
  rooms: List<ChatRoom>,
  activeSosAlerts: List<SosAlertItem>,
  isScanning: Boolean,
  onOpenNearbyDevices: () -> Unit,
  onOpenPrivateChats: () -> Unit,
  onOpenGroups: () -> Unit,
  onOpenRoom: (ChatRoom) -> Unit,
  onOpenWalkie: () -> Unit,
  onOpenFileSharing: () -> Unit,
  onOpenSos: () -> Unit,
  onOpenPolls: () -> Unit,
  onOpenVoiceNotes: () -> Unit,
  onOpenHistory: () -> Unit,
  onOpenPermissions: () -> Unit,
  onOpenSettings: () -> Unit,
) {
  val copy = AppStrings.get(languageMode)
  val connectedCount = peers.count { it.state == ConnectionState.CONNECTED }

  Scaffold(
    bottomBar = {
      NavigationBar {
        NavigationBarItem(
          selected = true,
          onClick = {},
          icon = { Icon(Icons.Default.Radar, contentDescription = copy.dashboard) },
          label = { Text(copy.dashboard, maxLines = 1) },
        )
        NavigationBarItem(
          selected = false,
          onClick = onOpenNearbyDevices,
          icon = { Icon(Icons.Default.Bluetooth, contentDescription = copy.nearby) },
          label = { Text(copy.nearby, maxLines = 1) },
        )
        NavigationBarItem(
          selected = false,
          onClick = onOpenGroups,
          icon = { Icon(Icons.Default.Group, contentDescription = copy.chats) },
          label = { Text(copy.chats, maxLines = 1) },
        )
        NavigationBarItem(
          selected = false,
          onClick = onOpenWalkie,
          icon = { Icon(Icons.Default.RecordVoiceOver, contentDescription = copy.walkie) },
          label = { Text(copy.walkie, maxLines = 1) },
        )
        NavigationBarItem(
          selected = false,
          onClick = onOpenSettings,
          icon = { Icon(Icons.Default.Settings, contentDescription = copy.settings) },
          label = { Text(copy.settings, maxLines = 1) },
        )
      }
    }
  ) { innerPadding ->
    LazyColumn(
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
      modifier = Modifier.fillMaxSize().padding(innerPadding),
    ) {
      // Tactical Header Card
      item {
        Surface(
          shape = RoundedCornerShape(24.dp),
          tonalElevation = 4.dp,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Box(
            modifier =
              Modifier.background(
                  Brush.linearGradient(
                    listOf(
                      MaterialTheme.colorScheme.primaryContainer,
                      MaterialTheme.colorScheme.surfaceVariant,
                    )
                  )
                )
                .padding(18.dp)
          ) {
            Column {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  AvatarBadge(
                    name = profile?.displayName ?: "OM",
                    sizeDp = 48,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                  )
                  Spacer(Modifier.width(12.dp))
                  Column {
                    Text(
                      text = profile?.displayName ?: copy.appName,
                      style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                      text = profile?.memberId ?: copy.offlineReady,
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
                Row {
                  IconButton(
                    onClick = onOpenPermissions,
                    modifier = Modifier.testTag("dashboard_permissions_btn"),
                  ) {
                    Icon(Icons.Default.Security, contentDescription = copy.permissionsGuide)
                  }
                  IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("dashboard_settings_btn"),
                  ) {
                    Icon(Icons.Default.Settings, contentDescription = copy.settings)
                  }
                }
              }

              Spacer(Modifier.height(14.dp))
              Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                StatusPill(
                  text = "$connectedCount ${copy.connected}",
                  containerColor =
                    if (connectedCount > 0) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surface,
                  contentColor =
                    if (connectedCount > 0) MaterialTheme.colorScheme.onSecondaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                  icon = Icons.Default.Bluetooth,
                )
                StatusPill(
                  text = connectivity.wifiSsidOrHint,
                  containerColor = MaterialTheme.colorScheme.surface,
                  contentColor = MaterialTheme.colorScheme.onSurface,
                  icon = Icons.Default.Wifi,
                )
              }
            }
          }
        }
      }

      // Active SOS Banner if any
      if (activeSosAlerts.isNotEmpty()) {
        item {
          val latest = activeSosAlerts.first()
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
            modifier =
              Modifier.fillMaxWidth().clickable { onOpenSos() }.testTag("dashboard_sos_banner"),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(14.dp)) {
              Icon(
                Icons.Default.NotificationsActive,
                contentDescription = "Active SOS",
                tint = MaterialTheme.colorScheme.error,
              )
              Spacer(Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "ACTIVE SOS • ${latest.senderName}",
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                  fontWeight = FontWeight.Bold,
                )
                Text(
                  text = latest.message,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }
      }

      if (connectedCount == 0 && !isScanning) {
        item { OfflineNoticeBanner(message = copy.noNearbyPeers) }
      }

      // Required 6 Core Home Dashboard Tiles (2x3 Grid)
      item {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            DashboardTileCard(
              title = copy.nearbyDevices,
              subtitle = "${peers.size} found • $connectedCount live",
              icon = Icons.Default.Radar,
              accent = MaterialTheme.colorScheme.primary,
              onClick = onOpenNearbyDevices,
              modifier = Modifier.weight(1f).testTag("tile_nearby_devices"),
            )
            DashboardTileCard(
              title = copy.privateChats,
              subtitle = "${rooms.count { it.roomType == RoomType.PRIVATE }} rooms",
              icon = Icons.Default.Lock,
              accent = MaterialTheme.colorScheme.secondary,
              onClick = onOpenPrivateChats,
              modifier = Modifier.weight(1f).testTag("tile_private_chats"),
            )
          }
          Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            DashboardTileCard(
              title = copy.myGroups,
              subtitle = "${rooms.count { it.roomType == RoomType.GROUP }} groups",
              icon = Icons.Default.Group,
              accent = MaterialTheme.colorScheme.primary,
              onClick = onOpenGroups,
              modifier = Modifier.weight(1f).testTag("tile_my_groups"),
            )
            DashboardTileCard(
              title = copy.walkieTalkie,
              subtitle = "Push-to-Talk",
              icon = Icons.Default.RecordVoiceOver,
              accent = MaterialTheme.colorScheme.tertiary,
              onClick = onOpenWalkie,
              modifier = Modifier.weight(1f).testTag("tile_walkie_talkie"),
            )
          }
          Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            DashboardTileCard(
              title = copy.fileSharing,
              subtitle = "Photos, PDF, Video",
              icon = Icons.Default.FolderShared,
              accent = MaterialTheme.colorScheme.secondary,
              onClick = onOpenFileSharing,
              modifier = Modifier.weight(1f).testTag("tile_file_sharing"),
            )
            DashboardTileCard(
              title = copy.emergencySos,
              subtitle = "${activeSosAlerts.size} active alerts",
              icon = Icons.Default.Warning,
              accent = MaterialTheme.colorScheme.error,
              onClick = onOpenSos,
              modifier = Modifier.weight(1f).testTag("tile_emergency_sos"),
            )
          }
        }
      }

      // Secondary Feature Chips: Polls, Voice Notes, Message History
      item {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
          QuickToolPill(
            label = copy.groupPolls,
            icon = Icons.Default.HowToVote,
            onClick = onOpenPolls,
            modifier = Modifier.weight(1f).testTag("tool_polls"),
          )
          QuickToolPill(
            label = copy.voiceMessages,
            icon = Icons.Default.Mic,
            onClick = onOpenVoiceNotes,
            modifier = Modifier.weight(1f).testTag("tool_voice"),
          )
          QuickToolPill(
            label = copy.messageHistory,
            icon = Icons.Default.History,
            onClick = onOpenHistory,
            modifier = Modifier.weight(1f).testTag("tool_history"),
          )
        }
      }

      // Recent Local Rooms
      if (rooms.isNotEmpty()) {
        item {
          Text(
            text = "Recent Channels",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 4.dp),
          )
        }
        items(rooms.take(5), key = { it.roomId }) { room ->
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().clickable { onOpenRoom(room) },
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(14.dp)) {
              AvatarBadge(
                name = room.name,
                containerColor =
                  if (room.roomType == RoomType.PRIVATE) MaterialTheme.colorScheme.secondaryContainer
                  else MaterialTheme.colorScheme.primaryContainer,
                contentColor =
                  if (room.roomType == RoomType.PRIVATE) MaterialTheme.colorScheme.onSecondaryContainer
                  else MaterialTheme.colorScheme.onPrimaryContainer,
              )
              Spacer(Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Row(
                  horizontalArrangement = Arrangement.SpaceBetween,
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Text(room.name, style = MaterialTheme.typography.titleMedium)
                  Text(
                    formatTimeShort(room.lastMessageTime),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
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
      }
    }
  }
}

@Composable
private fun DashboardTileCard(
  title: String,
  subtitle: String,
  icon: ImageVector,
  accent: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = RoundedCornerShape(20.dp),
    modifier = modifier.height(124.dp).clip(RoundedCornerShape(20.dp)).clickable(onClick = onClick),
  ) {
    Column(
      verticalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier.fillMaxSize().padding(14.dp),
    ) {
      Surface(
        color = accent.copy(alpha = 0.16f),
        shape = CircleShape,
        modifier = Modifier.size(40.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(22.dp))
        }
      }
      Column {
        Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
        Text(
          subtitle,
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
private fun QuickToolPill(
  label: String,
  icon: ImageVector,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceVariant,
    shape = RoundedCornerShape(14.dp),
    modifier = modifier.height(56.dp).clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick),
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
      modifier = Modifier.padding(6.dp),
    ) {
      Icon(icon, contentDescription = label, modifier = Modifier.size(18.dp))
      Spacer(Modifier.height(3.dp))
      Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
  }
}
