package com.example.network

import com.example.model.ConnectionState
import com.example.model.PeerDevice
import com.example.model.TransportQuality
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class ConnectionManager {

  private val _peers = MutableStateFlow<Map<String, PeerDevice>>(emptyMap())
  val peers: StateFlow<Map<String, PeerDevice>> = _peers.asStateFlow()

  private val _reconnectAttempts = MutableStateFlow<Map<String, Int>>(emptyMap())

  fun onEndpointFound(endpointId: String, deviceName: String) {
    _peers.update { current ->
      val existing = current[endpointId]
      val updated =
        if (existing != null) {
          existing.copy(
            deviceName = deviceName,
            lastSeenAt = System.currentTimeMillis(),
            state =
              if (existing.state == ConnectionState.DISCONNECTED ||
                existing.state == ConnectionState.ERROR
              ) {
                ConnectionState.DISCOVERED
              } else {
                existing.state
              },
          )
        } else {
          PeerDevice(
            endpointId = endpointId,
            deviceName = deviceName,
            state = ConnectionState.DISCOVERED,
          )
        }
      // Prevent duplicate entries sharing the same non-connected device name if an old endpoint vanished
      val deduplicated =
        current.filterValues { peer ->
          peer.endpointId == endpointId ||
            peer.state == ConnectionState.CONNECTED ||
            peer.deviceName != deviceName
        }
      deduplicated + (endpointId to updated)
    }
  }

  fun onEndpointLost(endpointId: String) {
    _peers.update { current ->
      val existing = current[endpointId] ?: return@update current
      if (existing.state == ConnectionState.CONNECTED) {
        current
      } else {
        current - endpointId
      }
    }
  }

  fun onRequestingConnection(endpointId: String) {
    updatePeer(endpointId) {
      it.copy(state = ConnectionState.REQUESTING, errorMessage = null)
    }
  }

  fun onConnectionInitiated(
    endpointId: String,
    endpointName: String,
    authDigits: String,
    isIncoming: Boolean,
  ) {
    _peers.update { current ->
      val existing = current[endpointId]
      val peer =
        (existing
            ?: PeerDevice(endpointId = endpointId, deviceName = endpointName))
          .copy(
            deviceName = endpointName,
            state = ConnectionState.AWAITING_ACCEPTANCE,
            authToken = authDigits,
            isIncomingRequest = isIncoming,
            errorMessage = null,
            lastSeenAt = System.currentTimeMillis(),
          )
      current + (endpointId to peer)
    }
  }

  fun onConnectionSuccess(endpointId: String) {
    _reconnectAttempts.update { it - endpointId }
    updatePeer(endpointId) {
      it.copy(
        state = ConnectionState.CONNECTED,
        isIncomingRequest = false,
        errorMessage = null,
        lastSeenAt = System.currentTimeMillis(),
      )
    }
  }

  fun onConnectionRejected(endpointId: String) {
    updatePeer(endpointId) {
      it.copy(
        state = ConnectionState.DISCONNECTED,
        isIncomingRequest = false,
        errorMessage = "Connection rejected",
      )
    }
  }

  fun onConnectionError(endpointId: String, error: String) {
    updatePeer(endpointId) {
      it.copy(
        state = ConnectionState.ERROR,
        isIncomingRequest = false,
        errorMessage = error,
      )
    }
  }

  fun onDisconnected(endpointId: String): Boolean {
    val existing = _peers.value[endpointId] ?: return false
    val attempts = _reconnectAttempts.value[endpointId] ?: 0
    val shouldRetry = attempts < 2 && existing.state == ConnectionState.CONNECTED
    if (shouldRetry) {
      _reconnectAttempts.update { it + (endpointId to (attempts + 1)) }
      updatePeer(endpointId) {
        it.copy(state = ConnectionState.RECONNECTING, lastSeenAt = System.currentTimeMillis())
      }
    } else {
      updatePeer(endpointId) {
        it.copy(state = ConnectionState.DISCONNECTED, lastSeenAt = System.currentTimeMillis())
      }
    }
    return shouldRetry
  }

  fun onBandwidthUpdated(endpointId: String, quality: TransportQuality) {
    updatePeer(endpointId) { it.copy(quality = quality) }
  }

  fun attachIdentity(endpointId: String, memberId: String, displayName: String, publicKey: String) {
    updatePeer(endpointId) {
      it.copy(
        memberId = memberId,
        deviceName = displayName.ifBlank { it.deviceName },
        publicKeyBase64 = publicKey,
      )
    }
  }

  fun connectedEndpointIds(): List<String> =
    _peers.value.values.filter { it.state == ConnectionState.CONNECTED }.map { it.endpointId }

  fun connectedPeers(): List<PeerDevice> =
    _peers.value.values.filter { it.state == ConnectionState.CONNECTED }

  fun endpointForMember(memberId: String): String? =
    _peers.value.values
      .firstOrNull { it.memberId == memberId && it.state == ConnectionState.CONNECTED }
      ?.endpointId

  fun bestQuality(): TransportQuality {
    val qualities = connectedPeers().map { it.quality }
    return when {
      qualities.any { it == TransportQuality.HIGH_WIFI } -> TransportQuality.HIGH_WIFI
      qualities.any { it == TransportQuality.BLUETOOTH_LOW_BANDWIDTH } ->
        TransportQuality.BLUETOOTH_LOW_BANDWIDTH
      else -> TransportQuality.UNKNOWN
    }
  }

  fun resetAllToDisconnected() {
    _peers.update { current ->
      current.mapValues { (_, peer) -> peer.copy(state = ConnectionState.DISCONNECTED) }
    }
  }

  private fun updatePeer(endpointId: String, transform: (PeerDevice) -> PeerDevice) {
    _peers.update { current ->
      val existing = current[endpointId] ?: return@update current
      current + (endpointId to transform(existing))
    }
  }
}
