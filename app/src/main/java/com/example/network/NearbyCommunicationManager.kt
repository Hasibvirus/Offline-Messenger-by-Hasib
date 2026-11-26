package com.example.network

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.example.model.TransportQuality
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.AdvertisingOptions
import com.google.android.gms.nearby.connection.BandwidthInfo
import com.google.android.gms.nearby.connection.ConnectionInfo
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback
import com.google.android.gms.nearby.connection.ConnectionResolution
import com.google.android.gms.nearby.connection.ConnectionsClient
import com.google.android.gms.nearby.connection.ConnectionsStatusCodes
import com.google.android.gms.nearby.connection.DiscoveredEndpointInfo
import com.google.android.gms.nearby.connection.DiscoveryOptions
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback
import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadCallback
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import com.google.android.gms.nearby.connection.Strategy
import java.io.File
import java.io.InputStream
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface NearbyEvent {
  data class EndpointFound(val endpointId: String, val endpointName: String) : NearbyEvent
  data class EndpointLost(val endpointId: String) : NearbyEvent
  data class ConnectionInitiated(
    val endpointId: String,
    val endpointName: String,
    val authDigits: String,
    val isIncoming: Boolean,
  ) : NearbyEvent
  data class ConnectionSuccess(val endpointId: String) : NearbyEvent
  data class ConnectionRejected(val endpointId: String) : NearbyEvent
  data class ConnectionError(val endpointId: String, val message: String) : NearbyEvent
  data class Disconnected(val endpointId: String) : NearbyEvent
  data class BandwidthUpdated(val endpointId: String, val quality: TransportQuality) : NearbyEvent
  data class BytesReceived(val endpointId: String, val bytes: ByteArray) : NearbyEvent
  data class StreamReceived(
    val endpointId: String,
    val payloadId: Long,
    val inputStream: InputStream,
  ) : NearbyEvent
  data class FilePayloadReceived(
    val endpointId: String,
    val payloadId: Long,
    val tempPayload: Payload,
  ) : NearbyEvent
  data class PayloadProgress(
    val endpointId: String,
    val payloadId: Long,
    val bytesTransferred: Long,
    val totalBytes: Long,
    val status: Int,
  ) : NearbyEvent
}

class NearbyCommunicationManager(private val context: Context) {

  companion object {
    const val SERVICE_ID = "com.aistudio.offlinemessenger.p2p"
  }

  private val client: ConnectionsClient by lazy { Nearby.getConnectionsClient(context) }

  private val _events = MutableSharedFlow<NearbyEvent>(extraBufferCapacity = 128)
  val events: SharedFlow<NearbyEvent> = _events.asSharedFlow()

  private val _isAdvertising = MutableStateFlow(false)
  val isAdvertising: StateFlow<Boolean> = _isAdvertising.asStateFlow()

  private val _isDiscovering = MutableStateFlow(false)
  val isDiscovering: StateFlow<Boolean> = _isDiscovering.asStateFlow()

  private val _lastError = MutableStateFlow<String?>(null)
  val lastError: StateFlow<String?> = _lastError.asStateFlow()

  private val incomingFilePayloads = ConcurrentHashMap<Long, Payload>()

  private val payloadCallback =
    object : PayloadCallback() {
      override fun onPayloadReceived(endpointId: String, payload: Payload) {
        when (payload.type) {
          Payload.Type.BYTES -> {
            payload.asBytes()?.let { bytes ->
              _events.tryEmit(NearbyEvent.BytesReceived(endpointId, bytes))
            }
          }
          Payload.Type.STREAM -> {
            payload.asStream()?.asInputStream()?.let { stream ->
              _events.tryEmit(NearbyEvent.StreamReceived(endpointId, payload.id, stream))
            }
          }
          Payload.Type.FILE -> {
            incomingFilePayloads[payload.id] = payload
            _events.tryEmit(NearbyEvent.FilePayloadReceived(endpointId, payload.id, payload))
          }
        }
      }

      override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) {
        _events.tryEmit(
          NearbyEvent.PayloadProgress(
            endpointId = endpointId,
            payloadId = update.payloadId,
            bytesTransferred = update.bytesTransferred,
            totalBytes = update.totalBytes,
            status = update.status,
          )
        )
      }
    }

  private val connectionLifecycleCallback =
    object : ConnectionLifecycleCallback() {
      override fun onConnectionInitiated(endpointId: String, info: ConnectionInfo) {
        _events.tryEmit(
          NearbyEvent.ConnectionInitiated(
            endpointId = endpointId,
            endpointName = info.endpointName,
            authDigits = info.authenticationDigits,
            isIncoming = info.isIncomingConnection,
          )
        )
      }

      override fun onConnectionResult(endpointId: String, result: ConnectionResolution) {
        when (result.status.statusCode) {
          ConnectionsStatusCodes.STATUS_OK -> {
            _events.tryEmit(NearbyEvent.ConnectionSuccess(endpointId))
          }
          ConnectionsStatusCodes.STATUS_CONNECTION_REJECTED -> {
            _events.tryEmit(NearbyEvent.ConnectionRejected(endpointId))
          }
          else -> {
            val msg = result.status.statusMessage ?: "Connection failed (${result.status.statusCode})"
            _events.tryEmit(NearbyEvent.ConnectionError(endpointId, msg))
          }
        }
      }

      override fun onDisconnected(endpointId: String) {
        _events.tryEmit(NearbyEvent.Disconnected(endpointId))
      }

      override fun onBandwidthChanged(endpointId: String, bandwidthInfo: BandwidthInfo) {
        val quality =
          when (bandwidthInfo.quality) {
            BandwidthInfo.Quality.HIGH -> TransportQuality.HIGH_WIFI
            BandwidthInfo.Quality.MEDIUM,
            BandwidthInfo.Quality.LOW -> TransportQuality.BLUETOOTH_LOW_BANDWIDTH
            else -> TransportQuality.UNKNOWN
          }
        _events.tryEmit(NearbyEvent.BandwidthUpdated(endpointId, quality))
      }
    }

  private val discoveryCallback =
    object : EndpointDiscoveryCallback() {
      override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
        _events.tryEmit(NearbyEvent.EndpointFound(endpointId, info.endpointName))
      }

      override fun onEndpointLost(endpointId: String) {
        _events.tryEmit(NearbyEvent.EndpointLost(endpointId))
      }
    }

  fun startAdvertising(localDisplayName: String, useStarStrategy: Boolean = false) {
    val strategy = if (useStarStrategy) Strategy.P2P_STAR else Strategy.P2P_CLUSTER
    val options = AdvertisingOptions.Builder().setStrategy(strategy).build()
    _lastError.value = null
    client
      .startAdvertising(localDisplayName, SERVICE_ID, connectionLifecycleCallback, options)
      .addOnSuccessListener { _isAdvertising.value = true }
      .addOnFailureListener { e ->
        _isAdvertising.value = false
        _lastError.value = e.localizedMessage ?: "Failed to start advertising"
      }
  }

  fun stopAdvertising() {
    runCatching { client.stopAdvertising() }
    _isAdvertising.value = false
  }

  fun startDiscovery(useStarStrategy: Boolean = false) {
    val strategy = if (useStarStrategy) Strategy.P2P_STAR else Strategy.P2P_CLUSTER
    val options = DiscoveryOptions.Builder().setStrategy(strategy).build()
    _lastError.value = null
    client
      .startDiscovery(SERVICE_ID, discoveryCallback, options)
      .addOnSuccessListener { _isDiscovering.value = true }
      .addOnFailureListener { e ->
        _isDiscovering.value = false
        _lastError.value = e.localizedMessage ?: "Failed to start discovery"
      }
  }

  fun stopDiscovery() {
    runCatching { client.stopDiscovery() }
    _isDiscovering.value = false
  }

  fun requestConnection(localDisplayName: String, endpointId: String) {
    client
      .requestConnection(localDisplayName, endpointId, connectionLifecycleCallback)
      .addOnFailureListener { e ->
        _events.tryEmit(
          NearbyEvent.ConnectionError(
            endpointId,
            e.localizedMessage ?: "Connection request failed",
          )
        )
      }
  }

  fun acceptConnection(endpointId: String) {
    client.acceptConnection(endpointId, payloadCallback).addOnFailureListener { e ->
      _events.tryEmit(
        NearbyEvent.ConnectionError(endpointId, e.localizedMessage ?: "Accept failed")
      )
    }
  }

  fun rejectConnection(endpointId: String) {
    runCatching { client.rejectConnection(endpointId) }
  }

  fun disconnectFromEndpoint(endpointId: String) {
    runCatching { client.disconnectFromEndpoint(endpointId) }
  }

  fun stopAllEndpoints() {
    runCatching { client.stopAllEndpoints() }
    _isAdvertising.value = false
    _isDiscovering.value = false
  }

  fun sendBytes(endpointIds: List<String>, data: ByteArray) {
    if (endpointIds.isEmpty()) return
    client.sendPayload(endpointIds, Payload.fromBytes(data))
  }

  fun sendFileFromUri(endpointIds: List<String>, uri: Uri): Long? {
    if (endpointIds.isEmpty()) return null
    val pfd: ParcelFileDescriptor =
      context.contentResolver.openFileDescriptor(uri, "r") ?: return null
    val payload = Payload.fromFile(pfd)
    client.sendPayload(endpointIds, payload)
    return payload.id
  }

  fun sendFile(endpointIds: List<String>, file: File): Long? {
    if (endpointIds.isEmpty() || !file.exists()) return null
    val payload = Payload.fromFile(file)
    client.sendPayload(endpointIds, payload)
    return payload.id
  }

  fun sendStream(endpointIds: List<String>, inputStream: InputStream): Long? {
    if (endpointIds.isEmpty()) return null
    val payload = Payload.fromStream(inputStream)
    client.sendPayload(endpointIds, payload)
    return payload.id
  }

  fun cancelPayload(payloadId: Long) {
    runCatching { client.cancelPayload(payloadId) }
    incomingFilePayloads.remove(payloadId)
  }

  fun consumeIncomingFilePayload(payloadId: Long): Payload? =
    incomingFilePayloads.remove(payloadId)
}
