package com.example.ui.screens

import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothDisabled
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.ConnectionState
import com.example.model.LocalConnectivityInfo
import com.example.model.PeerDevice
import com.example.model.TransportQuality
import com.example.ui.components.AvatarBadge
import com.example.ui.components.EmptyRadarState
import com.example.ui.components.OfflineTopBar
import com.example.ui.components.StatusPill
import com.example.util.PermissionHelper

/** Screen 5: Nearby Devices Screen */
@Composable
fun NearbyDevicesScreen(
  peers: List<PeerDevice>,
  connectivity: LocalConnectivityInfo,
  isAdvertising: Boolean,
  isDiscovering: Boolean,
  nearbyError: String?,
  onStartMesh: (useStarHost: Boolean) -> Unit,
  onStopMesh: () -> Unit,
  onConnect: (String) -> Unit,
  onAccept: (String) -> Unit,
  onReject: (String) -> Unit,
  onDisconnect: (String) -> Unit,
  onRefreshConnectivity: () -> Unit,
  onOpenPermissionsGuide: () -> Unit,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  var useStarHost by remember { mutableStateOf(false) }
  var hasPerms by remember { mutableStateOf(PermissionHelper.hasNearbyPermissions(context)) }

  val permLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
      hasPerms = PermissionHelper.hasNearbyPermissions(context)
      if (hasPerms) onStartMesh(useStarHost)
    }

  val btEnableLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
      onRefreshConnectivity()
    }

  Scaffold(
    topBar = {
      OfflineTopBar(
        title = "Nearby Devices",
        subtitle = if (isDiscovering || isAdvertising) "P2P Radar Active" else "Radar Paused",
        onBack = onBack,
      )
    }
  ) { innerPadding ->
    LazyColumn(
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.fillMaxSize().padding(innerPadding),
    ) {
      // Local Hardware & Network Transport Card (Wi-Fi / Hotspot / Bluetooth)
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = RoundedCornerShape(18.dp),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Row(
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text("Local Radio & Transport", style = MaterialTheme.typography.titleMedium)
              TextButton(onClick = onRefreshConnectivity) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Refresh")
              }
            }
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              StatusPill(
                text = connectivity.wifiSsidOrHint,
                containerColor =
                  if (connectivity.isConnectedToLocalWifi || connectivity.isHotspotLikelyActive)
                    MaterialTheme.colorScheme.secondaryContainer
                  else MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurface,
                icon =
                  if (connectivity.isHotspotLikelyActive) Icons.Default.WifiTethering
                  else Icons.Default.Wifi,
              )
              StatusPill(
                text = if (connectivity.isBluetoothEnabled) "Bluetooth On" else "Bluetooth Off",
                containerColor =
                  if (connectivity.isBluetoothEnabled) MaterialTheme.colorScheme.primaryContainer
                  else MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onSurface,
                icon =
                  if (connectivity.isBluetoothEnabled) Icons.Default.Bluetooth
                  else Icons.Default.BluetoothDisabled,
              )
            }
            if (!connectivity.isBluetoothEnabled) {
              Spacer(Modifier.height(10.dp))
              OutlinedButton(
                onClick = {
                  runCatching {
                    btEnableLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                  }.onFailure {
                    context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                  }
                },
                modifier = Modifier.fillMaxWidth(),
              ) {
                Icon(Icons.Default.Bluetooth, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Enable Bluetooth for Nearby Discovery")
              }
            }
            Spacer(Modifier.height(8.dp))
            Text(
              text =
                "Works with Wi-Fi / Mobile Hotspot (no internet needed) and Bluetooth. Nearby Connections automatically upgrades large file transfers to Wi-Fi Direct/LAN when available.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // Scan & Advertise Controls
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = RoundedCornerShape(18.dp),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("Host Star Hub Mode", style = MaterialTheme.typography.titleMedium)
                Text(
                  "Use P2P_STAR when acting as a Group Host; P2P_CLUSTER for open peer chats.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = useStarHost,
                onCheckedChange = { useStarHost = it },
              )
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
              val active = isAdvertising || isDiscovering
              Button(
                onClick = {
                  if (active) {
                    onStopMesh()
                  } else if (hasPerms) {
                    onStartMesh(useStarHost)
                  } else {
                    permLauncher.launch(PermissionHelper.requiredNearbyPermissions().toTypedArray())
                  }
                },
                modifier = Modifier.weight(1f).height(50.dp).testTag("toggle_nearby_scan_btn"),
              ) {
                Icon(
                  if (active) Icons.Default.Close else Icons.Default.Radar,
                  contentDescription = null,
                )
                Spacer(Modifier.width(8.dp))
                Text(if (active) "Stop Radar" else "Scan & Advertise")
              }
            }
            if (!hasPerms) {
              Spacer(Modifier.height(8.dp))
              TextButton(onClick = onOpenPermissionsGuide) {
                Text("Nearby permissions missing — open Permissions Guide")
              }
            }
            if (!nearbyError.isNullOrBlank()) {
              Spacer(Modifier.height(8.dp))
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                  Icons.Default.ErrorOutline,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.error,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                  text = nearbyError,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.error,
                )
              }
            }
          }
        }
      }

      if (peers.isEmpty()) {
        item {
          EmptyRadarState(
            title = "No Nearby Devices Yet",
            subtitle =
              "Start scanning on both Android devices with Wi-Fi or Bluetooth enabled to discover teammates nearby.",
          )
        }
      } else {
        items(peers, key = { it.endpointId }) { peer ->
          PeerDeviceCard(
            peer = peer,
            onConnect = { onConnect(peer.endpointId) },
            onAccept = { onAccept(peer.endpointId) },
            onReject = { onReject(peer.endpointId) },
            onDisconnect = { onDisconnect(peer.endpointId) },
          )
        }
      }
    }
  }
}

@Composable
private fun PeerDeviceCard(
  peer: PeerDevice,
  onConnect: () -> Unit,
  onAccept: () -> Unit,
  onReject: () -> Unit,
  onDisconnect: () -> Unit,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = RoundedCornerShape(18.dp),
    modifier = Modifier.fillMaxWidth().testTag("peer_card_${peer.endpointId}"),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        AvatarBadge(name = peer.deviceName)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(peer.deviceName, style = MaterialTheme.typography.titleMedium)
          Text(
            text =
              when (peer.quality) {
                TransportQuality.HIGH_WIFI -> "High-Bandwidth Wi-Fi Link"
                TransportQuality.BLUETOOTH_LOW_BANDWIDTH -> "Bluetooth / BLE Link"
                TransportQuality.UNKNOWN -> "Endpoint: ${peer.endpointId}"
              },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        StatusPill(
          text = peer.state.name,
          containerColor =
            when (peer.state) {
              ConnectionState.CONNECTED -> MaterialTheme.colorScheme.secondaryContainer
              ConnectionState.ERROR -> MaterialTheme.colorScheme.errorContainer
              ConnectionState.AWAITING_ACCEPTANCE -> MaterialTheme.colorScheme.tertiaryContainer
              else -> MaterialTheme.colorScheme.surfaceVariant
            },
          contentColor = MaterialTheme.colorScheme.onSurface,
        )
      }

      if (!peer.authToken.isNullOrBlank() && peer.state == ConnectionState.AWAITING_ACCEPTANCE) {
        Spacer(Modifier.height(8.dp))
        Text(
          text = "Verification Code: ${peer.authToken}",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
        )
      }

      if (!peer.errorMessage.isNullOrBlank()) {
        Spacer(Modifier.height(6.dp))
        Text(
          text = peer.errorMessage,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.error,
        )
      }

      Spacer(Modifier.height(10.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        when (peer.state) {
          ConnectionState.DISCOVERED,
          ConnectionState.DISCONNECTED,
          ConnectionState.ERROR -> {
            Button(
              onClick = onConnect,
              modifier = Modifier.weight(1f).testTag("connect_peer_btn_${peer.endpointId}"),
            ) {
              Icon(Icons.Default.Hub, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text(if (peer.state == ConnectionState.ERROR) "Retry Connect" else "Connect")
            }
          }
          ConnectionState.AWAITING_ACCEPTANCE -> {
            Button(onClick = onAccept, modifier = Modifier.weight(1f)) {
              Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(4.dp))
              Text("Accept")
            }
            OutlinedButton(onClick = onReject, modifier = Modifier.weight(1f)) {
              Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(4.dp))
              Text("Reject")
            }
          }
          ConnectionState.CONNECTED -> {
            OutlinedButton(
              onClick = onDisconnect,
              colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
              modifier = Modifier.weight(1f),
            ) {
              Text("Disconnect")
            }
          }
          ConnectionState.REQUESTING,
          ConnectionState.RECONNECTING -> {
            FilterChip(
              selected = true,
              onClick = {},
              label = { Text(if (peer.state == ConnectionState.RECONNECTING) "Reconnecting..." else "Handshaking...") },
            )
          }
        }
      }
    }
  }
}
