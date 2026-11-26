package com.example

import com.example.model.ChatContentPayload
import com.example.model.ChatMessage
import com.example.model.ChatRoom
import com.example.model.FileMetaPayload
import com.example.model.GroupMember
import com.example.model.HandshakeHelloPayload
import com.example.model.MemberRole
import com.example.model.MessageStatus
import com.example.model.MessageType
import com.example.model.PollCreatePayload
import com.example.model.PollOptionWire
import com.example.model.PollVotePayload
import com.example.model.PttLockPayload
import com.example.model.QrInvitePayload
import com.example.model.RoomType
import com.example.model.SosPayload
import com.example.model.UserProfile
import com.example.model.WireEnvelope
import com.example.model.WirePacketType
import com.example.network.MessageRouter
import com.example.security.CryptoManager
import com.example.util.QrCodeUtils
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MessageRouterAndPollTest {

  private val json = Json { ignoreUnknownKeys = true }

  private class FakeStore(
    val localProfile: UserProfile,
    val rooms: MutableMap<String, ChatRoom> = mutableMapOf(),
    val members: MutableMap<String, MutableList<GroupMember>> = mutableMapOf(),
  ) : MessageRouter.RouterStore {
    val seen = mutableSetOf<String>()
    val savedMessages = mutableListOf<ChatMessage>()
    val savedVotes = mutableListOf<PollVotePayload>()
    val sosAlerts = mutableListOf<SosPayload>()

    override suspend fun getLocalProfile() = localProfile
    override suspend fun getRoom(roomId: String) = rooms[roomId]
    override suspend fun getAllRooms() = rooms.values.toList()
    override suspend fun saveRoom(room: ChatRoom) { rooms[room.roomId] = room }
    override suspend fun getMembers(roomId: String) = members[roomId].orEmpty()
    override suspend fun upsertMember(member: GroupMember) {
      val list = members.getOrPut(member.roomId) { mutableListOf() }
      list.removeAll { it.memberId == member.memberId }
      list.add(member)
    }
    override suspend fun removeMember(roomId: String, memberId: String) {
      members[roomId]?.removeAll { it.memberId == memberId }
    }
    override suspend fun isMessageSeen(messageId: String) = messageId in seen
    override suspend fun markMessageSeen(messageId: String) { seen.add(messageId) }
    override suspend fun saveIncomingMessage(message: ChatMessage) { savedMessages.add(message) }
    override suspend fun updateMessageStatus(messageId: String, status: MessageStatus) {}
    override suspend fun saveIncomingPoll(roomId: String, payload: PollCreatePayload) {}
    override suspend fun saveIncomingPollVote(roomId: String, payload: PollVotePayload): Boolean {
      if (savedVotes.any { it.pollId == payload.pollId && it.voterId == payload.voterId }) {
        return false
      }
      savedVotes.add(payload)
      return true
    }
    override suspend fun closePoll(pollId: String) {}
    override suspend fun saveSosAlert(roomId: String, payload: SosPayload) { sosAlerts.add(payload) }
    override suspend fun resolveSosAlert(alertId: String, resolvedAt: Long) {}
    override suspend fun registerIncomingFileMeta(endpointId: String, payload: FileMetaPayload) {}
    override suspend fun onPeerIdentity(endpointId: String, hello: HandshakeHelloPayload) {}
    override suspend fun onPttLockPacket(
      endpointId: String,
      envelope: WireEnvelope,
      payload: PttLockPayload,
    ) {}
  }

  private class FakeTransport : MessageRouter.RouterTransport {
    val unicast = mutableListOf<Pair<String, ByteArray>>()
    val broadcasts = mutableListOf<Triple<String, String?, ByteArray>>()

    override fun sendToEndpoint(endpointId: String, bytes: ByteArray) {
      unicast.add(endpointId to bytes)
    }

    override fun broadcastToRoom(roomId: String, excludeEndpointId: String?, bytes: ByteArray) {
      broadcasts.add(Triple(roomId, excludeEndpointId, bytes))
    }
  }

  @Test
  fun `router accepts valid group message, blocks duplicates, and relays via star host`() = runTest {
    val hostCrypto = CryptoManager()
    val peerCrypto = CryptoManager()

    val hostProfile =
      UserProfile(
        memberId = "host_1",
        displayName = "Host",
        publicKeyBase64 = hostCrypto.getOrCreateIdentityPublicKeyBase64(),
      )
    val peerProfile =
      UserProfile(
        memberId = "peer_1",
        displayName = "Peer",
        publicKeyBase64 = peerCrypto.getOrCreateIdentityPublicKeyBase64(),
      )

    val inviteCode = hostCrypto.generateSecureInviteCode()
    val salt = hostCrypto.generateRandomSaltBase64()
    val room =
      ChatRoom(
        roomId = "grp_1",
        name = "Field Team",
        roomType = RoomType.GROUP,
        inviteCode = inviteCode,
        roomSaltBase64 = salt,
        hostId = hostProfile.memberId,
        isHost = true,
      )

    val store = FakeStore(hostProfile)
    store.saveRoom(room)
    store.upsertMember(
      GroupMember("grp_1", peerProfile.memberId, "Peer", peerProfile.publicKeyBase64, MemberRole.MEMBER, true, 1L)
    )
    val transport = FakeTransport()
    val hostRouter = MessageRouter(hostCrypto, store, transport)
    val peerRouter = MessageRouter(peerCrypto, FakeStore(peerProfile), FakeTransport())

    val roomKey = peerCrypto.deriveRoomKeyBytes(inviteCode, salt)
    val content = ChatContentPayload("msg_100", MessageType.TEXT, "Team check-in")
    val env =
      peerRouter.buildEnvelope(
        profile = peerProfile,
        roomId = "grp_1",
        roomType = RoomType.GROUP,
        packetType = WirePacketType.CHAT_MESSAGE,
        plainJson = json.encodeToString(content),
        roomKeyBytes = roomKey,
        messageId = "env_100",
      )
    val raw = peerRouter.encodeEnvelope(env)

    assertTrue(hostRouter.onBytesReceived("ep_peer_1", raw))
    assertEquals(1, store.savedMessages.size)
    assertEquals("Team check-in", store.savedMessages.first().textContent)
    // Star relay must broadcast to other members excluding ep_peer_1
    assertEquals(1, transport.broadcasts.size)
    assertEquals("ep_peer_1", transport.broadcasts.first().second)
    // ACK sent back to ep_peer_1
    assertEquals(1, transport.unicast.size)

    // Duplicate packet must be rejected
    assertFalse(hostRouter.onBytesReceived("ep_peer_1", raw))
    assertEquals(1, store.savedMessages.size)
  }

  @Test
  fun `router rejects unauthorized sender not registered in room`() = runTest {
    val hostCrypto = CryptoManager()
    val intruderCrypto = CryptoManager()
    val hostProfile =
      UserProfile("host_1", "Host", publicKeyBase64 = hostCrypto.getOrCreateIdentityPublicKeyBase64())
    val intruderProfile =
      UserProfile("intruder", "Intruder", publicKeyBase64 = intruderCrypto.getOrCreateIdentityPublicKeyBase64())

    val inviteCode = hostCrypto.generateSecureInviteCode()
    val salt = hostCrypto.generateRandomSaltBase64()
    val room = ChatRoom("priv_1", "Private", RoomType.PRIVATE, inviteCode, salt, "host_1", true)
    val store = FakeStore(hostProfile)
    store.saveRoom(room)

    val hostRouter = MessageRouter(hostCrypto, store, FakeTransport())
    val intruderRouter = MessageRouter(intruderCrypto, FakeStore(intruderProfile), FakeTransport())
    val roomKey = intruderCrypto.deriveRoomKeyBytes(inviteCode, salt)
    val env =
      intruderRouter.buildEnvelope(
        profile = intruderProfile,
        roomId = "priv_1",
        roomType = RoomType.PRIVATE,
        packetType = WirePacketType.CHAT_MESSAGE,
        plainJson = json.encodeToString(ChatContentPayload("m1", MessageType.TEXT, "Unauthorized")),
        roomKeyBytes = roomKey,
      )
    assertFalse(hostRouter.onBytesReceived("ep_x", intruderRouter.encodeEnvelope(env)))
    assertTrue(store.savedMessages.isEmpty())
  }

  @Test
  fun `qr invite encoding and decoding preserves room metadata`() {
    val payload =
      QrInvitePayload(
        roomId = "room_99",
        roomName = "Alpha Squad",
        roomType = RoomType.GROUP,
        inviteCode = "ABCDE-FGHJK",
        hostId = "om_host",
        hostName = "Leader",
      )
    val encoded = QrCodeUtils.encodeInviteQrContent(payload)
    val decoded = QrCodeUtils.decodeInviteQrContent(encoded)
    assertNotNull(decoded)
    assertEquals("room_99", decoded?.roomId)
    assertEquals("ABCDE-FGHJK", decoded?.inviteCode)
    assertEquals(RoomType.GROUP, decoded?.roomType)
  }
}
