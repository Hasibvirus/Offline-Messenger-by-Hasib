package com.example.network

import com.example.model.ChatContentPayload
import com.example.model.ChatMessage
import com.example.model.ChatRoom
import com.example.model.DeliveryAckPayload
import com.example.model.FileMetaPayload
import com.example.model.GroupMember
import com.example.model.HandshakeHelloPayload
import com.example.model.JoinAcceptedPayload
import com.example.model.JoinChallengePayload
import com.example.model.JoinProofPayload
import com.example.model.JoinRejectedPayload
import com.example.model.JoinRequestPayload
import com.example.model.MemberRole
import com.example.model.MemberUpdatePayload
import com.example.model.MessageStatus
import com.example.model.MessageType
import com.example.model.PollClosePayload
import com.example.model.PollCreatePayload
import com.example.model.PollVotePayload
import com.example.model.PttLockPayload
import com.example.model.RoomType
import com.example.model.SosPayload
import com.example.model.SosResolvePayload
import com.example.model.UserProfile
import com.example.model.WireEnvelope
import com.example.model.WirePacketType
import com.example.security.CryptoManager
import java.nio.charset.StandardCharsets
import java.util.Collections
import java.util.UUID
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Pure, deterministic routing, security verification, duplicate detection,
 * and host-star relay coordinator for Offline Messenger.
 */
class MessageRouter(
  private val cryptoManager: CryptoManager,
  private val store: RouterStore,
  private val transport: RouterTransport,
) {

  interface RouterStore {
    suspend fun getLocalProfile(): UserProfile?
    suspend fun getRoom(roomId: String): ChatRoom?
    suspend fun getAllRooms(): List<ChatRoom>
    suspend fun saveRoom(room: ChatRoom)
    suspend fun getMembers(roomId: String): List<GroupMember>
    suspend fun upsertMember(member: GroupMember)
    suspend fun removeMember(roomId: String, memberId: String)
    suspend fun isMessageSeen(messageId: String): Boolean
    suspend fun markMessageSeen(messageId: String)
    suspend fun saveIncomingMessage(message: ChatMessage)
    suspend fun updateMessageStatus(messageId: String, status: MessageStatus)
    suspend fun saveIncomingPoll(roomId: String, payload: PollCreatePayload)
    suspend fun saveIncomingPollVote(roomId: String, payload: PollVotePayload): Boolean
    suspend fun closePoll(pollId: String)
    suspend fun saveSosAlert(roomId: String, payload: SosPayload)
    suspend fun resolveSosAlert(alertId: String, resolvedAt: Long)
    suspend fun registerIncomingFileMeta(endpointId: String, payload: FileMetaPayload)
    suspend fun onPeerIdentity(endpointId: String, hello: HandshakeHelloPayload)
    suspend fun onPttLockPacket(endpointId: String, envelope: WireEnvelope, payload: PttLockPayload)
  }

  interface RouterTransport {
    fun sendToEndpoint(endpointId: String, bytes: ByteArray)
    fun broadcastToRoom(roomId: String, excludeEndpointId: String?, bytes: ByteArray)
  }

  private val json = Json { ignoreUnknownKeys = true }

  // Tracks active join challenges issued by this host: challengeNonce -> (roomId, createdAt)
  private val activeChallenges =
    Collections.synchronizedMap(mutableMapOf<String, Pair<String, Long>>())

  // Tracks pending join invite secrets on the joiner side: roomId -> inviteCode
  private val pendingJoinInviteCodes =
    Collections.synchronizedMap(mutableMapOf<String, String>())

  fun registerPendingJoinSecret(roomIdHint: String, inviteCode: String) {
    pendingJoinInviteCodes[roomIdHint] = inviteCode
  }

  fun buildEnvelope(
    profile: UserProfile,
    roomId: String,
    roomType: RoomType,
    packetType: WirePacketType,
    plainJson: String? = null,
    roomKeyBytes: ByteArray? = null,
    messageId: String = UUID.randomUUID().toString(),
    timestamp: Long = System.currentTimeMillis(),
  ): WireEnvelope {
    val encryptedData =
      if (roomKeyBytes != null && plainJson != null) {
        val aad = "$roomId|${profile.memberId}|$messageId"
        cryptoManager.encryptMessage(plainJson, roomKeyBytes, aad)
      } else {
        null
      }
    val payloadBody = encryptedData?.ciphertextBase64 ?: plainJson.orEmpty()
    val signature =
      cryptoManager.signEnvelopeCanonical(
        messageId = messageId,
        roomId = roomId,
        senderId = profile.memberId,
        timestamp = timestamp,
        packetTypeName = packetType.name,
        payloadBody = payloadBody,
      )
    return WireEnvelope(
      messageId = messageId,
      roomId = roomId,
      roomType = roomType,
      senderId = profile.memberId,
      senderName = profile.displayName,
      senderPublicKey = profile.publicKeyBase64,
      timestamp = timestamp,
      packetType = packetType,
      encryptedPayload = encryptedData?.ciphertextBase64,
      iv = encryptedData?.ivBase64,
      plainPayload = if (encryptedData == null) plainJson else null,
      signature = signature,
    )
  }

  fun encodeEnvelope(envelope: WireEnvelope): ByteArray =
    json.encodeToString(envelope).toByteArray(StandardCharsets.UTF_8)

  suspend fun onBytesReceived(endpointId: String, rawBytes: ByteArray): Boolean {
    val envelope =
      runCatching {
          json.decodeFromString<WireEnvelope>(String(rawBytes, StandardCharsets.UTF_8))
        }
        .getOrNull() ?: return false

    // 1. Verify ECDSA sender signature to prevent spoofing and malformed payloads
    if (!cryptoManager.verifyEnvelopeSignature(envelope)) {
      return false
    }

    // 2. Duplicate payload protection
    if (store.isMessageSeen(envelope.messageId)) {
      return false
    }
    store.markMessageSeen(envelope.messageId)

    val localProfile = store.getLocalProfile() ?: return false
    if (envelope.senderId == localProfile.memberId) {
      return false
    }

    // 3. Handle pre-membership handshake & join challenge-response packets
    when (envelope.packetType) {
      WirePacketType.HANDSHAKE_HELLO -> {
        val hello = decodePlain<HandshakeHelloPayload>(envelope) ?: return false
        if (hello.memberId != envelope.senderId) return false
        store.onPeerIdentity(endpointId, hello)
        return true
      }
      WirePacketType.JOIN_REQUEST -> {
        val req = decodePlain<JoinRequestPayload>(envelope) ?: return false
        handleJoinRequest(endpointId, localProfile, envelope, req)
        return true
      }
      WirePacketType.JOIN_CHALLENGE -> {
        val ch = decodePlain<JoinChallengePayload>(envelope) ?: return false
        handleJoinChallenge(endpointId, localProfile, ch)
        return true
      }
      WirePacketType.JOIN_PROOF -> {
        val proof = decodePlain<JoinProofPayload>(envelope) ?: return false
        handleJoinProof(endpointId, localProfile, proof)
        return true
      }
      WirePacketType.JOIN_ACCEPTED -> {
        val accepted = decodePlain<JoinAcceptedPayload>(envelope) ?: return false
        handleJoinAccepted(endpointId, localProfile, accepted)
        return true
      }
      WirePacketType.JOIN_REJECTED -> {
        return true
      }
      else -> Unit
    }

    // 4. For all room-scoped packets, verify room exists and sender is an authorized member
    val room = store.getRoom(envelope.roomId) ?: return false
    val members = store.getMembers(room.roomId)
    val senderMember = members.firstOrNull { it.memberId == envelope.senderId } ?: return false
    // Prevent key impersonation: sender public key must match registered member key
    if (senderMember.publicKeyBase64 != envelope.senderPublicKey) {
      return false
    }

    // 5. Decrypt payload using room's derived AES-256-GCM key
    val roomKey = cryptoManager.deriveRoomKeyBytes(room.inviteCode, room.roomSaltBase64)
    val decryptedJson =
      if (envelope.encryptedPayload != null && envelope.iv != null) {
        val aad = "${envelope.roomId}|${envelope.senderId}|${envelope.messageId}"
        cryptoManager.decryptMessage(envelope.encryptedPayload, envelope.iv, roomKey, aad)
          ?: return false
      } else {
        // Require encryption for room messages
        return false
      }

    // 6. Process packet by type
    when (envelope.packetType) {
      WirePacketType.CHAT_MESSAGE -> {
        val chat = runCatching { json.decodeFromString<ChatContentPayload>(decryptedJson) }.getOrNull()
          ?: return false
        store.saveIncomingMessage(
          ChatMessage(
            messageId = chat.messageId,
            roomId = room.roomId,
            senderId = envelope.senderId,
            senderName = envelope.senderName,
            messageType = chat.messageType,
            textContent = chat.text,
            fileName = chat.fileName,
            fileSizeBytes = chat.fileSizeBytes,
            mimeType = chat.mimeType,
            durationMs = chat.durationMs,
            status = MessageStatus.DELIVERED,
            timestamp = envelope.timestamp,
            isOutgoing = false,
          )
        )
        sendDeliveryAck(endpointId, localProfile, room, roomKey, chat.messageId)
      }
      WirePacketType.DELIVERY_ACK -> {
        val ack = runCatching { json.decodeFromString<DeliveryAckPayload>(decryptedJson) }.getOrNull()
          ?: return false
        store.updateMessageStatus(ack.ackMessageId, MessageStatus.DELIVERED)
        return true
      }
      WirePacketType.POLL_CREATE -> {
        val poll = runCatching { json.decodeFromString<PollCreatePayload>(decryptedJson) }.getOrNull()
          ?: return false
        store.saveIncomingPoll(room.roomId, poll)
      }
      WirePacketType.POLL_VOTE -> {
        val vote = runCatching { json.decodeFromString<PollVotePayload>(decryptedJson) }.getOrNull()
          ?: return false
        if (vote.voterId != envelope.senderId) return false
        store.saveIncomingPollVote(room.roomId, vote)
      }
      WirePacketType.POLL_CLOSE -> {
        val close = runCatching { json.decodeFromString<PollClosePayload>(decryptedJson) }.getOrNull()
          ?: return false
        store.closePoll(close.pollId)
      }
      WirePacketType.SOS_ALERT -> {
        val sos = runCatching { json.decodeFromString<SosPayload>(decryptedJson) }.getOrNull()
          ?: return false
        store.saveSosAlert(room.roomId, sos)
        store.saveIncomingMessage(
          ChatMessage(
            messageId = envelope.messageId,
            roomId = room.roomId,
            senderId = envelope.senderId,
            senderName = envelope.senderName,
            messageType = MessageType.SOS_ALERT,
            textContent = sos.message.ifBlank { "EMERGENCY SOS ALERT" },
            status = MessageStatus.DELIVERED,
            timestamp = sos.createdAt,
            isOutgoing = false,
          )
        )
      }
      WirePacketType.SOS_RESOLVE -> {
        val resolve = runCatching { json.decodeFromString<SosResolvePayload>(decryptedJson) }.getOrNull()
          ?: return false
        store.resolveSosAlert(resolve.alertId, resolve.resolvedAt)
      }
      WirePacketType.PTT_LOCK_REQUEST,
      WirePacketType.PTT_LOCK_GRANTED,
      WirePacketType.PTT_LOCK_DENIED,
      WirePacketType.PTT_LOCK_RELEASE -> {
        val ptt = runCatching { json.decodeFromString<PttLockPayload>(decryptedJson) }.getOrNull()
          ?: return false
        store.onPttLockPacket(endpointId, envelope, ptt)
      }
      WirePacketType.MEMBER_UPDATE,
      WirePacketType.MEMBER_KICK -> {
        val update = runCatching { json.decodeFromString<MemberUpdatePayload>(decryptedJson) }.getOrNull()
          ?: return false
        // Only Host or Admin may mutate roles/remove members
        if (senderMember.role == MemberRole.MEMBER) return false
        if (update.removed) {
          store.removeMember(room.roomId, update.targetMemberId)
        } else {
          val target = members.firstOrNull { it.memberId == update.targetMemberId }
          if (target != null) {
            store.upsertMember(target.copy(role = update.role))
          }
        }
      }
      WirePacketType.FILE_META -> {
        val meta = runCatching { json.decodeFromString<FileMetaPayload>(decryptedJson) }.getOrNull()
          ?: return false
        store.registerIncomingFileMeta(endpointId, meta)
      }
      else -> Unit
    }

    // 7. Star topology Host relay for Group rooms (do not relay ACKs or join packets)
    if (room.roomType == RoomType.GROUP && room.isHost && shouldRelayPacket(envelope.packetType)) {
      transport.broadcastToRoom(room.roomId, endpointId, rawBytes)
    }

    return true
  }

  private fun shouldRelayPacket(type: WirePacketType): Boolean {
    return type == WirePacketType.CHAT_MESSAGE ||
      type == WirePacketType.POLL_CREATE ||
      type == WirePacketType.POLL_VOTE ||
      type == WirePacketType.POLL_CLOSE ||
      type == WirePacketType.SOS_ALERT ||
      type == WirePacketType.SOS_RESOLVE ||
      type == WirePacketType.MEMBER_UPDATE ||
      type == WirePacketType.MEMBER_KICK ||
      type == WirePacketType.PTT_LOCK_RELEASE ||
      type == WirePacketType.FILE_META
  }

  private suspend fun handleJoinRequest(
    endpointId: String,
    localProfile: UserProfile,
    envelope: WireEnvelope,
    req: JoinRequestPayload,
  ) {
    val rooms = store.getAllRooms()
    val matchingRoom =
      rooms.firstOrNull { room ->
        room.isHost &&
          ((req.roomIdHint.isNotBlank() && room.roomId == req.roomIdHint) ||
            (req.inviteCodePrefix.isNotBlank() &&
              cryptoManager.normalizeInviteCode(room.inviteCode)
                .startsWith(req.inviteCodePrefix.uppercase())))
      } ?: return

    val nonce = cryptoManager.generateChallengeNonce()
    activeChallenges[nonce] = matchingRoom.roomId to System.currentTimeMillis()
    val challenge =
      JoinChallengePayload(
        roomId = matchingRoom.roomId,
        roomName = matchingRoom.name,
        roomType = matchingRoom.roomType,
        hostId = localProfile.memberId,
        hostName = localProfile.displayName,
        challengeNonce = nonce,
        roomSaltBase64 = matchingRoom.roomSaltBase64,
      )
    val reply =
      buildEnvelope(
        profile = localProfile,
        roomId = matchingRoom.roomId,
        roomType = matchingRoom.roomType,
        packetType = WirePacketType.JOIN_CHALLENGE,
        plainJson = json.encodeToString(challenge),
      )
    transport.sendToEndpoint(endpointId, encodeEnvelope(reply))
  }

  private suspend fun handleJoinChallenge(
    endpointId: String,
    localProfile: UserProfile,
    challenge: JoinChallengePayload,
  ) {
    val inviteCode =
      pendingJoinInviteCodes[challenge.roomId]
        ?: pendingJoinInviteCodes.entries.firstOrNull()?.value
        ?: return
    val key = cryptoManager.deriveRoomKeyBytes(inviteCode, challenge.roomSaltBase64)
    val proof =
      cryptoManager.computeJoinProof(
        roomKeyBytes = key,
        roomId = challenge.roomId,
        challengeNonce = challenge.challengeNonce,
        memberId = localProfile.memberId,
      )
    // Pre-save room locally so we can verify JOIN_ACCEPTED
    pendingJoinInviteCodes[challenge.roomId] = inviteCode
    val proofPayload =
      JoinProofPayload(
        roomId = challenge.roomId,
        challengeNonce = challenge.challengeNonce,
        proofHmacBase64 = proof,
        memberId = localProfile.memberId,
        memberName = localProfile.displayName,
        memberPublicKey = localProfile.publicKeyBase64,
      )
    val reply =
      buildEnvelope(
        profile = localProfile,
        roomId = challenge.roomId,
        roomType = challenge.roomType,
        packetType = WirePacketType.JOIN_PROOF,
        plainJson = json.encodeToString(proofPayload),
      )
    transport.sendToEndpoint(endpointId, encodeEnvelope(reply))
  }

  private suspend fun handleJoinProof(
    endpointId: String,
    localProfile: UserProfile,
    proof: JoinProofPayload,
  ) {
    val challengeRecord = activeChallenges.remove(proof.challengeNonce) ?: return
    val (roomId, issuedAt) = challengeRecord
    if (roomId != proof.roomId || System.currentTimeMillis() - issuedAt > 120_000L) return

    val room = store.getRoom(roomId) ?: return
    val roomKey = cryptoManager.deriveRoomKeyBytes(room.inviteCode, room.roomSaltBase64)
    val valid =
      cryptoManager.verifyJoinProof(
        roomKeyBytes = roomKey,
        roomId = room.roomId,
        challengeNonce = proof.challengeNonce,
        memberId = proof.memberId,
        proofBase64 = proof.proofHmacBase64,
      )
    if (!valid) {
      val rejected =
        buildEnvelope(
          profile = localProfile,
          roomId = room.roomId,
          roomType = room.roomType,
          packetType = WirePacketType.JOIN_REJECTED,
          plainJson = json.encodeToString(JoinRejectedPayload(room.roomId, "Invalid invitation proof")),
        )
      transport.sendToEndpoint(endpointId, encodeEnvelope(rejected))
      return
    }

    store.upsertMember(
      GroupMember(
        roomId = room.roomId,
        memberId = proof.memberId,
        displayName = proof.memberName,
        publicKeyBase64 = proof.memberPublicKey,
        role = MemberRole.MEMBER,
        isConnected = true,
        lastSeenAt = System.currentTimeMillis(),
        endpointId = endpointId,
      )
    )

    val members = store.getMembers(room.roomId)
    val acceptedPayload =
      JoinAcceptedPayload(
        roomId = room.roomId,
        roomName = room.name,
        roomType = room.roomType,
        hostId = room.hostId,
        roomSaltBase64 = room.roomSaltBase64,
        members =
          members.map {
            com.example.model.MemberWireSummary(
              memberId = it.memberId,
              displayName = it.displayName,
              publicKeyBase64 = it.publicKeyBase64,
              role = it.role,
            )
          },
      )
    val reply =
      buildEnvelope(
        profile = localProfile,
        roomId = room.roomId,
        roomType = room.roomType,
        packetType = WirePacketType.JOIN_ACCEPTED,
        plainJson = json.encodeToString(acceptedPayload),
      )
    transport.sendToEndpoint(endpointId, encodeEnvelope(reply))
  }

  private suspend fun handleJoinAccepted(
    endpointId: String,
    localProfile: UserProfile,
    accepted: JoinAcceptedPayload,
  ) {
    val inviteCode = pendingJoinInviteCodes.remove(accepted.roomId) ?: return
    store.saveRoom(
      ChatRoom(
        roomId = accepted.roomId,
        name = accepted.roomName,
        roomType = accepted.roomType,
        inviteCode = inviteCode,
        roomSaltBase64 = accepted.roomSaltBase64,
        hostId = accepted.hostId,
        isHost = false,
        lastMessagePreview = "Joined offline room",
        lastMessageTime = System.currentTimeMillis(),
      )
    )
    accepted.members.forEach { m ->
      store.upsertMember(
        GroupMember(
          roomId = accepted.roomId,
          memberId = m.memberId,
          displayName = m.displayName,
          publicKeyBase64 = m.publicKeyBase64,
          role = m.role,
          isConnected = m.memberId == accepted.hostId || m.memberId == localProfile.memberId,
          lastSeenAt = System.currentTimeMillis(),
          endpointId = if (m.memberId == accepted.hostId) endpointId else null,
        )
      )
    }
  }

  private fun sendDeliveryAck(
    endpointId: String,
    localProfile: UserProfile,
    room: ChatRoom,
    roomKey: ByteArray,
    ackMessageId: String,
  ) {
    val ack = DeliveryAckPayload(ackMessageId = ackMessageId, receiverId = localProfile.memberId)
    val env =
      buildEnvelope(
        profile = localProfile,
        roomId = room.roomId,
        roomType = room.roomType,
        packetType = WirePacketType.DELIVERY_ACK,
        plainJson = json.encodeToString(ack),
        roomKeyBytes = roomKey,
      )
    transport.sendToEndpoint(endpointId, encodeEnvelope(env))
  }

  private inline fun <reified T> decodePlain(envelope: WireEnvelope): T? {
    val raw = envelope.plainPayload ?: return null
    return runCatching { json.decodeFromString<T>(raw) }.getOrNull()
  }
}
