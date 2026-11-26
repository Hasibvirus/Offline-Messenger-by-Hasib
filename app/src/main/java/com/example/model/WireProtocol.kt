package com.example.model

import kotlinx.serialization.Serializable

@Serializable
enum class WirePacketType {
  HANDSHAKE_HELLO,
  JOIN_REQUEST,
  JOIN_CHALLENGE,
  JOIN_PROOF,
  JOIN_ACCEPTED,
  JOIN_REJECTED,
  CHAT_MESSAGE,
  DELIVERY_ACK,
  POLL_CREATE,
  POLL_VOTE,
  POLL_CLOSE,
  SOS_ALERT,
  SOS_RESOLVE,
  PTT_LOCK_REQUEST,
  PTT_LOCK_GRANTED,
  PTT_LOCK_DENIED,
  PTT_LOCK_RELEASE,
  MEMBER_UPDATE,
  MEMBER_KICK,
  FILE_META,
}

@Serializable
data class WireEnvelope(
  val messageId: String,
  val roomId: String,
  val roomType: RoomType,
  val senderId: String,
  val senderName: String,
  val senderPublicKey: String,
  val timestamp: Long,
  val packetType: WirePacketType,
  val encryptedPayload: String? = null,
  val iv: String? = null,
  val plainPayload: String? = null,
  val signature: String,
)

@Serializable
data class HandshakeHelloPayload(
  val memberId: String,
  val displayName: String,
  val publicKeyBase64: String,
  val deviceLabel: String,
)

@Serializable
data class JoinRequestPayload(
  val roomIdHint: String = "",
  val inviteCodePrefix: String = "",
  val requesterId: String,
  val requesterName: String,
  val requesterPublicKey: String,
)

@Serializable
data class JoinChallengePayload(
  val roomId: String,
  val roomName: String,
  val roomType: RoomType,
  val hostId: String,
  val hostName: String,
  val challengeNonce: String,
  val roomSaltBase64: String,
)

@Serializable
data class JoinProofPayload(
  val roomId: String,
  val challengeNonce: String,
  val proofHmacBase64: String,
  val memberId: String,
  val memberName: String,
  val memberPublicKey: String,
)

@Serializable
data class MemberWireSummary(
  val memberId: String,
  val displayName: String,
  val publicKeyBase64: String,
  val role: MemberRole,
)

@Serializable
data class JoinAcceptedPayload(
  val roomId: String,
  val roomName: String,
  val roomType: RoomType,
  val hostId: String,
  val roomSaltBase64: String,
  val members: List<MemberWireSummary>,
)

@Serializable
data class JoinRejectedPayload(
  val roomId: String,
  val reason: String,
)

@Serializable
data class ChatContentPayload(
  val messageId: String,
  val messageType: MessageType,
  val text: String,
  val fileName: String? = null,
  val fileSizeBytes: Long = 0L,
  val mimeType: String? = null,
  val durationMs: Long = 0L,
  val relatedTransferId: String? = null,
)

@Serializable
data class DeliveryAckPayload(
  val ackMessageId: String,
  val receiverId: String,
)

@Serializable
data class PollOptionWire(
  val optionId: String,
  val text: String,
)

@Serializable
data class PollCreatePayload(
  val pollId: String,
  val question: String,
  val options: List<PollOptionWire>,
  val createdBy: String,
  val createdByName: String,
  val createdAt: Long,
)

@Serializable
data class PollVotePayload(
  val pollId: String,
  val optionId: String,
  val voterId: String,
  val voterName: String,
  val votedAt: Long,
)

@Serializable
data class PollClosePayload(
  val pollId: String,
  val closedBy: String,
)

@Serializable
data class SosPayload(
  val alertId: String,
  val roomName: String,
  val senderId: String,
  val senderName: String,
  val message: String,
  val createdAt: Long,
)

@Serializable
data class SosResolvePayload(
  val alertId: String,
  val resolvedBy: String,
  val resolvedAt: Long,
)

@Serializable
data class PttLockPayload(
  val roomId: String,
  val speakerId: String,
  val speakerName: String,
  val reason: String = "",
)

@Serializable
data class MemberUpdatePayload(
  val roomId: String,
  val targetMemberId: String,
  val targetMemberName: String,
  val role: MemberRole,
  val removed: Boolean = false,
)

@Serializable
data class FileMetaPayload(
  val transferId: String,
  val messageId: String,
  val roomId: String,
  val senderName: String,
  val fileName: String,
  val fileSizeBytes: Long,
  val mimeType: String,
  val nearbyPayloadId: Long,
  val sha256: String,
)

@Serializable
data class QrInvitePayload(
  val version: Int = 1,
  val roomId: String,
  val roomName: String,
  val roomType: RoomType,
  val inviteCode: String,
  val hostId: String,
  val hostName: String,
)
