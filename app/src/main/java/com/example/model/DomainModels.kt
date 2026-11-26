package com.example.model

import kotlinx.serialization.Serializable

@Serializable
enum class RoomType {
  PRIVATE,
  GROUP,
}

@Serializable
enum class MessageType {
  TEXT,
  VOICE,
  FILE,
  IMAGE,
  VIDEO,
  ANNOUNCEMENT,
  POLL_REF,
  SOS_ALERT,
  SYSTEM,
}

@Serializable
enum class MessageStatus {
  SENDING,
  SENT,
  DELIVERED,
  FAILED,
}

@Serializable
enum class MemberRole {
  HOST,
  ADMIN,
  MEMBER,
}

enum class ConnectionState {
  DISCOVERED,
  REQUESTING,
  AWAITING_ACCEPTANCE,
  CONNECTED,
  RECONNECTING,
  DISCONNECTED,
  ERROR,
}

enum class TransportQuality {
  HIGH_WIFI,
  BLUETOOTH_LOW_BANDWIDTH,
  UNKNOWN,
}

enum class ThemeMode {
  SYSTEM,
  DARK,
  LIGHT,
}

enum class LanguageMode(val code: String, val displayName: String) {
  ENGLISH("en", "English"),
  BENGALI("bn", "বাংলা"),
}

data class UserProfile(
  val memberId: String,
  val displayName: String,
  val avatarUri: String? = null,
  val statusBio: String = "Available offline",
  val publicKeyBase64: String,
  val createdAt: Long = System.currentTimeMillis(),
)

data class PeerDevice(
  val endpointId: String,
  val deviceName: String,
  val memberId: String? = null,
  val publicKeyBase64: String? = null,
  val state: ConnectionState = ConnectionState.DISCOVERED,
  val authToken: String? = null,
  val quality: TransportQuality = TransportQuality.UNKNOWN,
  val lastSeenAt: Long = System.currentTimeMillis(),
  val errorMessage: String? = null,
  val isIncomingRequest: Boolean = false,
)

data class ChatRoom(
  val roomId: String,
  val name: String,
  val roomType: RoomType,
  val inviteCode: String,
  val roomSaltBase64: String,
  val hostId: String,
  val isHost: Boolean,
  val lastMessagePreview: String = "",
  val lastMessageTime: Long = System.currentTimeMillis(),
  val unreadCount: Int = 0,
  val isMuted: Boolean = false,
  val createdAt: Long = System.currentTimeMillis(),
)

data class ChatMessage(
  val messageId: String,
  val roomId: String,
  val senderId: String,
  val senderName: String,
  val messageType: MessageType,
  val textContent: String,
  val localFilePath: String? = null,
  val fileName: String? = null,
  val fileSizeBytes: Long = 0L,
  val mimeType: String? = null,
  val durationMs: Long = 0L,
  val status: MessageStatus = MessageStatus.SENT,
  val timestamp: Long = System.currentTimeMillis(),
  val isOutgoing: Boolean = true,
)

data class GroupMember(
  val roomId: String,
  val memberId: String,
  val displayName: String,
  val publicKeyBase64: String,
  val role: MemberRole,
  val isConnected: Boolean,
  val lastSeenAt: Long,
  val endpointId: String? = null,
)

data class PollOptionItem(
  val optionId: String,
  val text: String,
  val voteCount: Int,
  val voterNames: List<String> = emptyList(),
)

data class PollWithOptions(
  val pollId: String,
  val roomId: String,
  val question: String,
  val options: List<PollOptionItem>,
  val createdBy: String,
  val createdByName: String,
  val createdAt: Long,
  val isClosed: Boolean,
  val myVotedOptionId: String? = null,
  val totalVotes: Int = 0,
  val pendingSync: Boolean = false,
)

data class SosAlertItem(
  val alertId: String,
  val roomId: String,
  val roomName: String,
  val senderId: String,
  val senderName: String,
  val message: String,
  val createdAt: Long,
  val isResolved: Boolean,
  val resolvedAt: Long? = null,
)

enum class TransferDirection {
  OUTGOING,
  INCOMING,
}

enum class TransferStatus {
  PENDING_ACCEPTANCE,
  IN_PROGRESS,
  COMPLETED,
  FAILED,
  REJECTED,
  CANCELLED,
}

data class FileTransferItem(
  val transferId: String,
  val roomId: String,
  val peerEndpointId: String,
  val senderName: String,
  val fileName: String,
  val fileSizeBytes: Long,
  val mimeType: String,
  val nearbyPayloadId: Long,
  val direction: TransferDirection,
  val status: TransferStatus,
  val bytesTransferred: Long,
  val localFilePath: String? = null,
  val sha256: String? = null,
  val updatedAt: Long = System.currentTimeMillis(),
)

data class LocalConnectivityInfo(
  val isWifiEnabled: Boolean = false,
  val isConnectedToLocalWifi: Boolean = false,
  val wifiSsidOrHint: String = "Disconnected",
  val isHotspotLikelyActive: Boolean = false,
  val isBluetoothEnabled: Boolean = false,
  val hasInternet: Boolean = false,
)

data class WalkieState(
  val activeRoomId: String? = null,
  val isTransmitting: Boolean = false,
  val isReceiving: Boolean = false,
  val isMuted: Boolean = false,
  val currentSpeakerId: String? = null,
  val currentSpeakerName: String? = null,
  val quality: TransportQuality = TransportQuality.UNKNOWN,
  val errorMessage: String? = null,
)
