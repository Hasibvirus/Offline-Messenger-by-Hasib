package com.example.data.repository

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.audio.VoicePlaybackState
import com.example.audio.VoiceRecorderPlayer
import com.example.audio.VoiceRecordingState
import com.example.audio.WalkieTalkieAudioEngine
import com.example.data.local.AppDatabase
import com.example.data.local.FileTransferEntity
import com.example.data.local.PollEntity
import com.example.data.local.PollOptionEntity
import com.example.data.local.PollVoteEntity
import com.example.data.local.PreferencesRepository
import com.example.data.local.SeenMessageEntity
import com.example.data.local.SosAlertEntity
import com.example.model.ChatContentPayload
import com.example.model.ChatMessage
import com.example.model.ChatRoom
import com.example.model.FileMetaPayload
import com.example.model.FileTransferItem
import com.example.model.GroupMember
import com.example.model.HandshakeHelloPayload
import com.example.model.JoinRequestPayload
import com.example.model.LanguageMode
import com.example.model.LocalConnectivityInfo
import com.example.model.MemberRole
import com.example.model.MemberUpdatePayload
import com.example.model.MessageStatus
import com.example.model.MessageType
import com.example.model.PeerDevice
import com.example.model.PollClosePayload
import com.example.model.PollCreatePayload
import com.example.model.PollOptionItem
import com.example.model.PollOptionWire
import com.example.model.PollVotePayload
import com.example.model.PollWithOptions
import com.example.model.PttLockPayload
import com.example.model.RoomType
import com.example.model.SosAlertItem
import com.example.model.SosPayload
import com.example.model.SosResolvePayload
import com.example.model.ThemeMode
import com.example.model.TransferDirection
import com.example.model.TransferStatus
import com.example.model.UserProfile
import com.example.model.WalkieState
import com.example.model.WireEnvelope
import com.example.model.WirePacketType
import com.example.network.ConnectionManager
import com.example.network.LocalConnectivityMonitor
import com.example.network.MessageRouter
import com.example.network.NearbyCommunicationManager
import com.example.network.NearbyEvent
import com.example.security.CryptoManager
import com.example.service.OfflineMeshForegroundService
import com.example.util.PermissionHelper
import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class MessagingRepository(
  private val context: Context,
  private val db: AppDatabase,
  val prefs: PreferencesRepository,
  val crypto: CryptoManager,
  val nearby: NearbyCommunicationManager,
  val connectionManager: ConnectionManager,
  val connectivityMonitor: LocalConnectivityMonitor,
  val walkieAudio: WalkieTalkieAudioEngine,
  val voiceRecorderPlayer: VoiceRecorderPlayer,
) : MessageRouter.RouterStore, MessageRouter.RouterTransport {

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val json = Json { ignoreUnknownKeys = true }

  private val router = MessageRouter(crypto, this, this)
  private val pendingFilePayloads = ConcurrentHashMap<Long, Pair<String, Payload>>()

  private val _walkieState = MutableStateFlow(WalkieState())
  val walkieState: StateFlow<WalkieState> = _walkieState.asStateFlow()

  private val _statusBanner = MutableStateFlow<String?>(null)
  val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

  val profile: Flow<UserProfile?> = db.userProfileDao().observeProfile().map { it?.toDomain() }
  val allRooms: Flow<List<ChatRoom>> =
    db.chatRoomDao().observeAllRooms().map { list -> list.map { it.toDomain() } }
  val privateRooms: Flow<List<ChatRoom>> =
    db.chatRoomDao().observeRoomsByType(RoomType.PRIVATE).map { list -> list.map { it.toDomain() } }
  val groupRooms: Flow<List<ChatRoom>> =
    db.chatRoomDao().observeRoomsByType(RoomType.GROUP).map { list -> list.map { it.toDomain() } }
  val peers: StateFlow<Map<String, PeerDevice>> = connectionManager.peers
  val connectivityInfo: StateFlow<LocalConnectivityInfo> = connectivityMonitor.info
  val isAdvertising: StateFlow<Boolean> = nearby.isAdvertising
  val isDiscovering: StateFlow<Boolean> = nearby.isDiscovering
  val nearbyError: StateFlow<String?> = nearby.lastError
  val sosAlerts: Flow<List<SosAlertItem>> =
    db.sosAlertDao().observeAllAlerts().map { list -> list.map { it.toDomain() } }
  val activeSosAlerts: Flow<List<SosAlertItem>> =
    db.sosAlertDao().observeActiveAlerts().map { list -> list.map { it.toDomain() } }
  val fileTransfers: Flow<List<FileTransferItem>> =
    db.fileTransferDao().observeAllTransfers().map { list -> list.map { it.toDomain() } }
  val allMessages: Flow<List<ChatMessage>> =
    db.chatMessageDao().observeAllMessages().map { list -> list.map { it.toDomain() } }
  val voiceMessages: Flow<List<ChatMessage>> =
    db.chatMessageDao().observeAllVoiceMessages().map { list -> list.map { it.toDomain() } }
  val voiceRecordingState: StateFlow<VoiceRecordingState> = voiceRecorderPlayer.recordingState
  val voicePlaybackState: StateFlow<VoicePlaybackState> = voiceRecorderPlayer.playbackState

  val onboardingCompleted: Flow<Boolean> = prefs.onboardingCompleted
  val themeMode: Flow<ThemeMode> = prefs.themeMode
  val languageMode: Flow<LanguageMode> = prefs.languageMode

  val allPolls: StateFlow<List<PollWithOptions>> =
    combine(
        db.pollDao().observeAllPolls(),
        db.pollDao().observeAllOptions(),
        db.pollDao().observeAllVotes(),
        profile,
      ) { polls, options, votes, myProfile ->
        polls.map { poll ->
          val pollOpts = options.filter { it.pollId == poll.pollId }
          val pollVotes = votes.filter { it.pollId == poll.pollId }
          val optionItems =
            pollOpts.map { opt ->
              val v = pollVotes.filter { it.optionId == opt.optionId }
              PollOptionItem(
                optionId = opt.optionId,
                text = opt.text,
                voteCount = v.size,
                voterNames = v.map { it.voterName },
              )
            }
          val myVote = pollVotes.firstOrNull { it.voterId == myProfile?.memberId }?.optionId
          PollWithOptions(
            pollId = poll.pollId,
            roomId = poll.roomId,
            question = poll.question,
            options = optionItems,
            createdBy = poll.createdBy,
            createdByName = poll.createdByName,
            createdAt = poll.createdAt,
            isClosed = poll.isClosed,
            myVotedOptionId = myVote,
            totalVotes = pollVotes.size,
            pendingSync = poll.pendingSync,
          )
        }
      }
      .stateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList())

  init {
    connectivityMonitor.start()
    observeNearbyEvents()
  }

  private fun observeNearbyEvents() {
    scope.launch {
      nearby.events.collect { event ->
        when (event) {
          is NearbyEvent.EndpointFound ->
            connectionManager.onEndpointFound(event.endpointId, event.endpointName)
          is NearbyEvent.EndpointLost -> connectionManager.onEndpointLost(event.endpointId)
          is NearbyEvent.ConnectionInitiated -> {
            connectionManager.onConnectionInitiated(
              event.endpointId,
              event.endpointName,
              event.authDigits,
              event.isIncoming,
            )
            if (prefs.autoAcceptTrusted.first() && !event.isIncoming) {
              nearby.acceptConnection(event.endpointId)
            }
          }
          is NearbyEvent.ConnectionSuccess -> {
            connectionManager.onConnectionSuccess(event.endpointId)
            sendHelloIdentity(event.endpointId)
            syncUnsyncedPollVotes()
            updateForegroundMeshStatus()
          }
          is NearbyEvent.ConnectionRejected -> connectionManager.onConnectionRejected(event.endpointId)
          is NearbyEvent.ConnectionError -> connectionManager.onConnectionError(event.endpointId, event.message)
          is NearbyEvent.Disconnected -> {
            db.groupMemberDao().markEndpointDisconnected(event.endpointId)
            val shouldReconnect = connectionManager.onDisconnected(event.endpointId)
            handleWalkieEndpointDisconnect(event.endpointId)
            updateForegroundMeshStatus()
            if (shouldReconnect) {
              val localName = db.userProfileDao().getProfileOnce()?.displayName ?: "Offline Peer"
              delay(1500)
              nearby.requestConnection(localName, event.endpointId)
            }
          }
          is NearbyEvent.BandwidthUpdated -> {
            connectionManager.onBandwidthUpdated(event.endpointId, event.quality)
            _walkieState.update { it.copy(quality = connectionManager.bestQuality()) }
          }
          is NearbyEvent.BytesReceived -> {
            router.onBytesReceived(event.endpointId, event.bytes)
          }
          is NearbyEvent.StreamReceived -> handleIncomingWalkieStream(event)
          is NearbyEvent.FilePayloadReceived -> {
            pendingFilePayloads[event.payloadId] = event.endpointId to event.tempPayload
          }
          is NearbyEvent.PayloadProgress -> handlePayloadProgress(event)
        }
      }
    }
  }

  private suspend fun sendHelloIdentity(endpointId: String) {
    val profile = getLocalProfile() ?: return
    val hello =
      HandshakeHelloPayload(
        memberId = profile.memberId,
        displayName = profile.displayName,
        publicKeyBase64 = profile.publicKeyBase64,
        deviceLabel = android.os.Build.MODEL ?: "Android",
      )
    val env =
      router.buildEnvelope(
        profile = profile,
        roomId = "_handshake_",
        roomType = RoomType.PRIVATE,
        packetType = WirePacketType.HANDSHAKE_HELLO,
        plainJson = json.encodeToString(hello),
      )
    sendToEndpoint(endpointId, router.encodeEnvelope(env))
  }

  fun clearStatusBanner() {
    _statusBanner.value = null
  }

  // --- Profile & Settings ---

  suspend fun saveProfile(displayName: String, statusBio: String, avatarUri: String?) {
    val existing = db.userProfileDao().getProfileOnce()
    val memberId = existing?.memberId ?: crypto.generateMemberId()
    val pubKey = existing?.publicKeyBase64 ?: crypto.getOrCreateIdentityPublicKeyBase64()
    val entity =
      UserProfile(
          memberId = memberId,
          displayName = displayName.trim().ifBlank { "Member" },
          avatarUri = avatarUri,
          statusBio = statusBio.trim().ifBlank { "Available offline" },
          publicKeyBase64 = pubKey,
          createdAt = existing?.createdAt ?: System.currentTimeMillis(),
        )
        .toEntity()
    db.userProfileDao().upsertProfile(entity)
  }

  // --- Nearby Discovery & Connections ---

  fun startNearbyMesh(useStarHostMode: Boolean = false) {
    if (!PermissionHelper.hasNearbyPermissions(context)) {
      _statusBanner.value = "Nearby permissions required before scanning."
      return
    }
    scope.launch {
      val name = db.userProfileDao().getProfileOnce()?.displayName ?: "Offline Peer"
      nearby.startAdvertising(name, useStarHostMode)
      nearby.startDiscovery(useStarHostMode)
      OfflineMeshForegroundService.startOrUpdate(context, "Nearby P2P active ($name)")
    }
  }

  fun stopNearbyMesh() {
    nearby.stopAdvertising()
    nearby.stopDiscovery()
    if (connectionManager.connectedEndpointIds().isEmpty()) {
      OfflineMeshForegroundService.stop(context)
    }
  }

  fun connectToPeer(endpointId: String) {
    scope.launch {
      val name = db.userProfileDao().getProfileOnce()?.displayName ?: "Offline Peer"
      connectionManager.onRequestingConnection(endpointId)
      nearby.requestConnection(name, endpointId)
    }
  }

  fun acceptPeerConnection(endpointId: String) = nearby.acceptConnection(endpointId)
  fun rejectPeerConnection(endpointId: String) = nearby.rejectConnection(endpointId)

  fun disconnectPeer(endpointId: String) {
    nearby.disconnectFromEndpoint(endpointId)
    scope.launch {
      db.groupMemberDao().markEndpointDisconnected(endpointId)
      connectionManager.onDisconnected(endpointId)
      updateForegroundMeshStatus()
    }
  }

  private fun updateForegroundMeshStatus() {
    val count = connectionManager.connectedEndpointIds().size
    if (count > 0 || nearby.isAdvertising.value || nearby.isDiscovering.value) {
      OfflineMeshForegroundService.startOrUpdate(context, "$count peer(s) connected offline")
    } else {
      OfflineMeshForegroundService.stop(context)
    }
  }

  // --- Rooms: Private & Group ---

  suspend fun createRoom(name: String, roomType: RoomType): ChatRoom {
    val profile =
      getLocalProfile()
        ?: run {
          saveProfile("Field Member", "Available offline", null)
          getLocalProfile()!!
        }
    val roomId = "room_${UUID.randomUUID().toString().take(12)}"
    val inviteCode = crypto.generateSecureInviteCode()
    val salt = crypto.generateRandomSaltBase64()
    val room =
      ChatRoom(
        roomId = roomId,
        name = name.trim().ifBlank { if (roomType == RoomType.PRIVATE) "Private Room" else "Team Group" },
        roomType = roomType,
        inviteCode = inviteCode,
        roomSaltBase64 = salt,
        hostId = profile.memberId,
        isHost = true,
        lastMessagePreview = "Room created • Code: $inviteCode",
        lastMessageTime = System.currentTimeMillis(),
      )
    db.chatRoomDao().upsertRoom(room.toEntity())
    db.groupMemberDao().upsertMember(
      GroupMember(
        roomId = roomId,
        memberId = profile.memberId,
        displayName = profile.displayName,
        publicKeyBase64 = profile.publicKeyBase64,
        role = MemberRole.HOST,
        isConnected = true,
        lastSeenAt = System.currentTimeMillis(),
      ).toEntity()
    )
    return room
  }

  suspend fun requestJoinRoomWithCode(inviteCode: String, roomIdHint: String = ""): Boolean {
    val profile = getLocalProfile() ?: return false
    if (!crypto.isValidInviteCodeFormat(inviteCode)) {
      _statusBanner.value = "Invalid invitation code format."
      return false
    }
    val connected = connectionManager.connectedEndpointIds()
    if (connected.isEmpty()) {
      _statusBanner.value = "Connect to at least one nearby peer first."
      return false
    }
    val cleanCode = crypto.normalizeInviteCode(inviteCode)
    val hintKey = roomIdHint.ifBlank { cleanCode }
    router.registerPendingJoinSecret(hintKey, inviteCode.trim().uppercase())
    val req =
      JoinRequestPayload(
        roomIdHint = roomIdHint,
        inviteCodePrefix = cleanCode.take(4),
        requesterId = profile.memberId,
        requesterName = profile.displayName,
        requesterPublicKey = profile.publicKeyBase64,
      )
    val env =
      router.buildEnvelope(
        profile = profile,
        roomId = roomIdHint.ifBlank { "_join_" },
        roomType = RoomType.GROUP,
        packetType = WirePacketType.JOIN_REQUEST,
        plainJson = json.encodeToString(req),
      )
    val bytes = router.encodeEnvelope(env)
    connected.forEach { sendToEndpoint(it, bytes) }
    return true
  }

  suspend fun leaveOrDeleteRoom(roomId: String) {
    val room = getRoom(roomId) ?: return
    val profile = getLocalProfile()
    if (profile != null && !room.isHost) {
      val update =
        MemberUpdatePayload(
          roomId = roomId,
          targetMemberId = profile.memberId,
          targetMemberName = profile.displayName,
          role = MemberRole.MEMBER,
          removed = true,
        )
      sendEncryptedRoomPacket(room, WirePacketType.MEMBER_UPDATE, json.encodeToString(update))
    }
    db.chatRoomDao().deleteRoom(roomId)
  }

  suspend fun renameRoom(roomId: String, newName: String) {
    if (newName.isNotBlank()) db.chatRoomDao().renameRoom(roomId, newName.trim())
  }

  suspend fun setRoomMuted(roomId: String, muted: Boolean) = db.chatRoomDao().setMuted(roomId, muted)
  suspend fun clearRoomUnread(roomId: String) = db.chatRoomDao().clearUnread(roomId)

  suspend fun setMemberRole(roomId: String, memberId: String, role: MemberRole) {
    val room = getRoom(roomId) ?: return
    val member = db.groupMemberDao().getMember(roomId, memberId) ?: return
    db.groupMemberDao().updateRole(roomId, memberId, role)
    val payload =
      MemberUpdatePayload(
        roomId = roomId,
        targetMemberId = memberId,
        targetMemberName = member.displayName,
        role = role,
        removed = false,
      )
    sendEncryptedRoomPacket(room, WirePacketType.MEMBER_UPDATE, json.encodeToString(payload))
  }

  suspend fun kickMember(roomId: String, memberId: String) {
    val room = getRoom(roomId) ?: return
    val member = db.groupMemberDao().getMember(roomId, memberId) ?: return
    db.groupMemberDao().removeMember(roomId, memberId)
    val payload =
      MemberUpdatePayload(
        roomId = roomId,
        targetMemberId = memberId,
        targetMemberName = member.displayName,
        role = member.role,
        removed = true,
      )
    sendEncryptedRoomPacket(room, WirePacketType.MEMBER_KICK, json.encodeToString(payload))
  }

  // --- Messaging & Voice Notes ---

  fun observeRoom(roomId: String): Flow<ChatRoom?> =
    db.chatRoomDao().observeRoom(roomId).map { it?.toDomain() }

  fun observeMessages(roomId: String): Flow<List<ChatMessage>> =
    db.chatMessageDao().observeMessagesForRoom(roomId).map { list -> list.map { it.toDomain() } }

  fun observeMembers(roomId: String): Flow<List<GroupMember>> =
    db.groupMemberDao().observeMembers(roomId).map { list -> list.map { it.toDomain() } }

  fun searchMessages(query: String): Flow<List<ChatMessage>> =
    db.chatMessageDao().searchMessages(query).map { list -> list.map { it.toDomain() } }

  suspend fun sendTextMessage(roomId: String, text: String, isAnnouncement: Boolean = false) {
    val clean = text.trim()
    if (clean.isBlank()) return
    val room = getRoom(roomId) ?: return
    val profile = getLocalProfile() ?: return
    val msgId = UUID.randomUUID().toString()
    val type = if (isAnnouncement) MessageType.ANNOUNCEMENT else MessageType.TEXT
    val connectedTargets = targetEndpointsForRoom(room)
    val initialStatus = if (connectedTargets.isEmpty()) MessageStatus.SENDING else MessageStatus.SENT

    val localMsg =
      ChatMessage(
        messageId = msgId,
        roomId = roomId,
        senderId = profile.memberId,
        senderName = profile.displayName,
        messageType = type,
        textContent = clean,
        status = initialStatus,
        timestamp = System.currentTimeMillis(),
        isOutgoing = true,
      )
    db.chatMessageDao().insertMessage(localMsg.toEntity())
    db.chatRoomDao().updateRoomActivity(roomId, clean, localMsg.timestamp, 0)

    val content = ChatContentPayload(messageId = msgId, messageType = type, text = clean)
    sendEncryptedRoomPacket(room, WirePacketType.CHAT_MESSAGE, json.encodeToString(content), msgId)
  }

  suspend fun sendVoiceMessage(roomId: String, audioFile: File, durationMs: Long) {
    val room = getRoom(roomId) ?: return
    val profile = getLocalProfile() ?: return
    val msgId = UUID.randomUUID().toString()
    val localMsg =
      ChatMessage(
        messageId = msgId,
        roomId = roomId,
        senderId = profile.memberId,
        senderName = profile.displayName,
        messageType = MessageType.VOICE,
        textContent = "Voice note (${(durationMs / 1000).coerceAtLeast(1)}s)",
        localFilePath = audioFile.absolutePath,
        fileName = audioFile.name,
        fileSizeBytes = audioFile.length(),
        mimeType = "audio/mp4",
        durationMs = durationMs,
        status = MessageStatus.SENT,
        timestamp = System.currentTimeMillis(),
        isOutgoing = true,
      )
    db.chatMessageDao().insertMessage(localMsg.toEntity())
    db.chatRoomDao().updateRoomActivity(roomId, "Voice message", localMsg.timestamp, 0)

    val targets = targetEndpointsForRoom(room)
    if (targets.isNotEmpty()) {
      val payloadId = nearby.sendFile(targets, audioFile) ?: return
      val sha = withContext(Dispatchers.IO) { FileInputStream(audioFile).use { crypto.sha256OfStream(it) } }
      val meta =
        FileMetaPayload(
          transferId = UUID.randomUUID().toString(),
          messageId = msgId,
          roomId = roomId,
          senderName = profile.displayName,
          fileName = audioFile.name,
          fileSizeBytes = audioFile.length(),
          mimeType = "audio/mp4",
          nearbyPayloadId = payloadId,
          sha256 = sha,
        )
      sendEncryptedRoomPacket(room, WirePacketType.FILE_META, json.encodeToString(meta))
      val content =
        ChatContentPayload(
          messageId = msgId,
          messageType = MessageType.VOICE,
          text = localMsg.textContent,
          fileName = audioFile.name,
          fileSizeBytes = audioFile.length(),
          mimeType = "audio/mp4",
          durationMs = durationMs,
        )
      sendEncryptedRoomPacket(room, WirePacketType.CHAT_MESSAGE, json.encodeToString(content), msgId)
    }
  }

  suspend fun deleteMessage(message: ChatMessage) {
    if (message.messageType == MessageType.VOICE) {
      voiceRecorderPlayer.deleteVoiceFile(message.localFilePath)
    }
    db.chatMessageDao().deleteMessage(message.messageId)
  }

  suspend fun clearRoomHistory(roomId: String) = db.chatMessageDao().clearRoomHistory(roomId)

  // --- File Sharing (Zero-RAM Streaming via ContentResolver & Nearby FILE payloads) ---

  suspend fun sendFileUri(roomId: String, uri: Uri) {
    val room = getRoom(roomId) ?: return
    val profile = getLocalProfile() ?: return
    val (fileName, fileSize, mimeType) = queryFileMeta(uri)
    val targets = targetEndpointsForRoom(room)
    if (targets.isEmpty()) {
      _statusBanner.value = "No connected peers in ${room.name} to receive $fileName."
      return
    }
    val msgId = UUID.randomUUID().toString()
    val transferId = UUID.randomUUID().toString()
    val payloadId = nearby.sendFileFromUri(targets, uri)
    if (payloadId == null) {
      _statusBanner.value = "Unable to open selected file."
      return
    }

    val msgType =
      when {
        mimeType.startsWith("image/") -> MessageType.IMAGE
        mimeType.startsWith("video/") -> MessageType.VIDEO
        else -> MessageType.FILE
      }

    db.fileTransferDao().upsertTransfer(
      FileTransferEntity(
        transferId = transferId,
        roomId = roomId,
        peerEndpointId = targets.first(),
        senderName = profile.displayName,
        fileName = fileName,
        fileSizeBytes = fileSize,
        mimeType = mimeType,
        nearbyPayloadId = payloadId,
        direction = TransferDirection.OUTGOING,
        status = TransferStatus.IN_PROGRESS,
        bytesTransferred = 0L,
        localFilePath = uri.toString(),
      )
    )

    val sha =
      withContext(Dispatchers.IO) {
        context.contentResolver.openInputStream(uri)?.use { crypto.sha256OfStream(it) } ?: ""
      }
    val meta =
      FileMetaPayload(
        transferId = transferId,
        messageId = msgId,
        roomId = roomId,
        senderName = profile.displayName,
        fileName = fileName,
        fileSizeBytes = fileSize,
        mimeType = mimeType,
        nearbyPayloadId = payloadId,
        sha256 = sha,
      )
    sendEncryptedRoomPacket(room, WirePacketType.FILE_META, json.encodeToString(meta))

    val chatMsg =
      ChatMessage(
        messageId = msgId,
        roomId = roomId,
        senderId = profile.memberId,
        senderName = profile.displayName,
        messageType = msgType,
        textContent = fileName,
        localFilePath = uri.toString(),
        fileName = fileName,
        fileSizeBytes = fileSize,
        mimeType = mimeType,
        status = MessageStatus.SENT,
        timestamp = System.currentTimeMillis(),
        isOutgoing = true,
      )
    db.chatMessageDao().insertMessage(chatMsg.toEntity())
    db.chatRoomDao().updateRoomActivity(roomId, "File: $fileName", chatMsg.timestamp, 0)
  }

  suspend fun acceptIncomingTransfer(transferId: String) {
    val item = db.fileTransferDao().getById(transferId) ?: return
    db.fileTransferDao().updateProgress(
      transferId = transferId,
      status = TransferStatus.IN_PROGRESS,
      bytes = item.bytesTransferred,
      localPath = item.localFilePath,
      updatedAt = System.currentTimeMillis(),
    )
    finalizePayloadIfReady(item.nearbyPayloadId)
  }

  suspend fun rejectIncomingTransfer(transferId: String) {
    val item = db.fileTransferDao().getById(transferId) ?: return
    nearby.cancelPayload(item.nearbyPayloadId)
    pendingFilePayloads.remove(item.nearbyPayloadId)
    db.fileTransferDao().updateProgress(
      transferId = transferId,
      status = TransferStatus.REJECTED,
      bytes = 0L,
      localPath = null,
      updatedAt = System.currentTimeMillis(),
    )
  }

  suspend fun exportFileToUserUri(sourcePath: String, destinationUri: Uri): Boolean =
    withContext(Dispatchers.IO) {
      runCatching {
          val input =
            if (sourcePath.startsWith("content://")) {
              context.contentResolver.openInputStream(Uri.parse(sourcePath))
            } else {
              FileInputStream(File(sourcePath))
            }
          input?.use { src ->
            context.contentResolver.openOutputStream(destinationUri)?.use { dst ->
              src.copyTo(dst, bufferSize = 8192)
            }
          }
          true
        }
        .getOrDefault(false)
    }

  private suspend fun handlePayloadProgress(event: NearbyEvent.PayloadProgress) {
    val transfer = db.fileTransferDao().getByNearbyPayloadId(event.payloadId) ?: return
    when (event.status) {
      PayloadTransferUpdate.Status.IN_PROGRESS -> {
        if (transfer.status != TransferStatus.REJECTED) {
          val nextStatus =
            if (transfer.status == TransferStatus.PENDING_ACCEPTANCE) {
              TransferStatus.PENDING_ACCEPTANCE
            } else {
              TransferStatus.IN_PROGRESS
            }
          db.fileTransferDao().updateProgress(
            transferId = transfer.transferId,
            status = nextStatus,
            bytes = event.bytesTransferred,
            localPath = transfer.localFilePath,
            updatedAt = System.currentTimeMillis(),
          )
        }
      }
      PayloadTransferUpdate.Status.SUCCESS -> {
        if (transfer.direction == TransferDirection.OUTGOING) {
          db.fileTransferDao().updateProgress(
            transferId = transfer.transferId,
            status = TransferStatus.COMPLETED,
            bytes = event.totalBytes,
            localPath = transfer.localFilePath,
            updatedAt = System.currentTimeMillis(),
          )
        } else {
          finalizePayloadIfReady(event.payloadId)
        }
      }
      PayloadTransferUpdate.Status.FAILURE,
      PayloadTransferUpdate.Status.CANCELED -> {
        db.fileTransferDao().updateProgress(
          transferId = transfer.transferId,
          status = TransferStatus.FAILED,
          bytes = event.bytesTransferred,
          localPath = transfer.localFilePath,
          updatedAt = System.currentTimeMillis(),
        )
      }
    }
  }

  private suspend fun finalizePayloadIfReady(payloadId: Long) {
    val transfer = db.fileTransferDao().getByNearbyPayloadId(payloadId) ?: return
    if (transfer.status == TransferStatus.PENDING_ACCEPTANCE || transfer.status == TransferStatus.REJECTED) {
      return
    }
    val entry = pendingFilePayloads.remove(payloadId) ?: return
    val payload = entry.second
    val pfd = payload.asFile()?.asParcelFileDescriptor() ?: return
    withContext(Dispatchers.IO) {
      val destDir =
        if (transfer.mimeType == "audio/mp4") voiceRecorderPlayer.voiceNotesDir()
        else File(context.filesDir, "shared_files").apply { if (!exists()) mkdirs() }
      val safeFile = crypto.resolveSafeFile(destDir, transfer.fileName)
      FileInputStream(pfd.fileDescriptor).use { input ->
        FileOutputStream(safeFile).use { output -> input.copyTo(output, bufferSize = 8192) }
      }
      runCatching { pfd.close() }
      db.fileTransferDao().updateProgress(
        transferId = transfer.transferId,
        status = TransferStatus.COMPLETED,
        bytes = safeFile.length(),
        localPath = safeFile.absolutePath,
        updatedAt = System.currentTimeMillis(),
      )
      val msgType =
        when {
          transfer.mimeType == "audio/mp4" -> MessageType.VOICE
          transfer.mimeType.startsWith("image/") -> MessageType.IMAGE
          transfer.mimeType.startsWith("video/") -> MessageType.VIDEO
          else -> MessageType.FILE
        }
      db.chatMessageDao().insertMessage(
        ChatMessage(
          messageId = "file_${transfer.transferId}",
          roomId = transfer.roomId,
          senderId = transfer.peerEndpointId,
          senderName = transfer.senderName,
          messageType = msgType,
          textContent = safeFile.name,
          localFilePath = safeFile.absolutePath,
          fileName = safeFile.name,
          fileSizeBytes = safeFile.length(),
          mimeType = transfer.mimeType,
          status = MessageStatus.DELIVERED,
          timestamp = System.currentTimeMillis(),
          isOutgoing = false,
        ).toEntity()
      )
    }
  }

  private fun queryFileMeta(uri: Uri): Triple<String, Long, String> {
    var name = "shared_file_${System.currentTimeMillis()}"
    var size = 0L
    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
      val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
      val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
      if (cursor.moveToFirst()) {
        if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: name
        if (sizeIdx >= 0) size = cursor.getLong(sizeIdx)
      }
    }
    val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
    return Triple(crypto.sanitizeFileName(name), size, mime)
  }

  // --- Polls ---

  suspend fun createPoll(roomId: String, question: String, options: List<String>) {
    val cleanQ = question.trim()
    val cleanOpts = options.map { it.trim() }.filter { it.isNotBlank() }.distinct()
    if (cleanQ.isBlank() || cleanOpts.size < 2) return
    val room = getRoom(roomId) ?: return
    val profile = getLocalProfile() ?: return
    val pollId = "poll_${UUID.randomUUID().toString().take(10)}"
    val createdAt = System.currentTimeMillis()
    val wireOpts =
      cleanOpts.mapIndexed { idx, text ->
        PollOptionWire(optionId = "${pollId}_opt_$idx", text = text)
      }

    db.pollDao().upsertPoll(
      PollEntity(
        pollId = pollId,
        roomId = roomId,
        question = cleanQ,
        createdBy = profile.memberId,
        createdByName = profile.displayName,
        createdAt = createdAt,
      )
    )
    db.pollDao().insertOptions(
      wireOpts.mapIndexed { idx, o ->
        PollOptionEntity(optionId = o.optionId, pollId = pollId, text = o.text, sortOrder = idx)
      }
    )

    val payload =
      PollCreatePayload(
        pollId = pollId,
        question = cleanQ,
        options = wireOpts,
        createdBy = profile.memberId,
        createdByName = profile.displayName,
        createdAt = createdAt,
      )
    sendEncryptedRoomPacket(room, WirePacketType.POLL_CREATE, json.encodeToString(payload))
    sendTextMessage(roomId, "Poll: $cleanQ", isAnnouncement = false)
  }

  suspend fun voteOnPoll(pollId: String, optionId: String): Boolean {
    val poll = db.pollDao().getPollOnce(pollId) ?: return false
    if (poll.isClosed) return false
    val profile = getLocalProfile() ?: return false
    val room = getRoom(poll.roomId) ?: return false
    val targets = targetEndpointsForRoom(room)
    val synced = targets.isNotEmpty() || room.isHost

    val inserted =
      db.pollDao().insertVoteIgnoreDuplicate(
        PollVoteEntity(
          pollId = pollId,
          optionId = optionId,
          voterId = profile.memberId,
          voterName = profile.displayName,
          votedAt = System.currentTimeMillis(),
          syncedToHost = synced,
        )
      )
    if (inserted == -1L) return false // Duplicate vote prevented!
    if (!synced) db.pollDao().setPollPendingSync(pollId, true)

    val payload =
      PollVotePayload(
        pollId = pollId,
        optionId = optionId,
        voterId = profile.memberId,
        voterName = profile.displayName,
        votedAt = System.currentTimeMillis(),
      )
    sendEncryptedRoomPacket(room, WirePacketType.POLL_VOTE, json.encodeToString(payload))
    return true
  }

  suspend fun closePollByCreator(pollId: String) {
    val poll = db.pollDao().getPollOnce(pollId) ?: return
    val profile = getLocalProfile() ?: return
    if (poll.createdBy != profile.memberId) return
    val room = getRoom(poll.roomId) ?: return
    db.pollDao().closePoll(pollId)
    val payload = PollClosePayload(pollId = pollId, closedBy = profile.memberId)
    sendEncryptedRoomPacket(room, WirePacketType.POLL_CLOSE, json.encodeToString(payload))
  }

  private suspend fun syncUnsyncedPollVotes() {
    val unsynced = db.pollDao().getUnsyncedVotesOnce()
    for (vote in unsynced) {
      val poll = db.pollDao().getPollOnce(vote.pollId) ?: continue
      val room = getRoom(poll.roomId) ?: continue
      val targets = targetEndpointsForRoom(room)
      if (targets.isNotEmpty()) {
        val payload =
          PollVotePayload(
            pollId = vote.pollId,
            optionId = vote.optionId,
            voterId = vote.voterId,
            voterName = vote.voterName,
            votedAt = vote.votedAt,
          )
        sendEncryptedRoomPacket(room, WirePacketType.POLL_VOTE, json.encodeToString(payload))
        db.pollDao().markVoteSynced(vote.pollId, vote.voterId)
        db.pollDao().setPollPendingSync(vote.pollId, false)
      }
    }
  }

  // --- Emergency SOS ---

  suspend fun sendSosAlert(roomId: String?, optionalMessage: String) {
    val profile = getLocalProfile() ?: return
    val rooms =
      if (roomId != null) listOfNotNull(getRoom(roomId)) else db.chatRoomDao().getAllRoomsOnce().map { it.toDomain() }
    val now = System.currentTimeMillis()
    val cleanMsg = optionalMessage.trim().ifBlank { "Emergency SOS Alert! Assistance needed nearby." }

    for (room in rooms) {
      val alertId = "sos_${UUID.randomUUID().toString().take(10)}"
      db.sosAlertDao().upsertAlert(
        SosAlertEntity(
          alertId = alertId,
          roomId = room.roomId,
          roomName = room.name,
          senderId = profile.memberId,
          senderName = profile.displayName,
          message = cleanMsg,
          createdAt = now,
          isResolved = false,
        )
      )
      val payload =
        SosPayload(
          alertId = alertId,
          roomName = room.name,
          senderId = profile.memberId,
          senderName = profile.displayName,
          message = cleanMsg,
          createdAt = now,
        )
      sendEncryptedRoomPacket(room, WirePacketType.SOS_ALERT, json.encodeToString(payload))
      db.chatMessageDao().insertMessage(
        ChatMessage(
          messageId = "msg_$alertId",
          roomId = room.roomId,
          senderId = profile.memberId,
          senderName = profile.displayName,
          messageType = MessageType.SOS_ALERT,
          textContent = cleanMsg,
          status = MessageStatus.SENT,
          timestamp = now,
          isOutgoing = true,
        ).toEntity()
      )
    }
  }

  suspend fun resolveSosAlert(alert: SosAlertItem) {
    val profile = getLocalProfile() ?: return
    val now = System.currentTimeMillis()
    db.sosAlertDao().resolveAlert(alert.alertId, now)
    val room = getRoom(alert.roomId) ?: return
    val payload = SosResolvePayload(alert.alertId, profile.memberId, now)
    sendEncryptedRoomPacket(room, WirePacketType.SOS_RESOLVE, json.encodeToString(payload))
  }

  // --- Walkie-Talkie Push-To-Talk ---

  fun selectWalkieRoom(roomId: String) {
    _walkieState.update {
      it.copy(
        activeRoomId = roomId,
        quality = connectionManager.bestQuality(),
        errorMessage = null,
      )
    }
  }

  fun toggleWalkieMute() {
    val next = !_walkieState.value.isMuted
    walkieAudio.setMuted(next)
    _walkieState.update { it.copy(isMuted = next) }
  }

  fun startPushToTalk(roomId: String) {
    if (!PermissionHelper.hasAudioPermission(context)) {
      _walkieState.update { it.copy(errorMessage = "Microphone permission required for Walkie-Talkie.") }
      return
    }
    val current = _walkieState.value
    if (current.isReceiving && current.currentSpeakerId != null) {
      _walkieState.update {
        it.copy(errorMessage = "${current.currentSpeakerName ?: "Someone"} is currently speaking.")
      }
      return
    }
    scope.launch {
      val room = getRoom(roomId) ?: return@launch
      val profile = getLocalProfile() ?: return@launch
      val targets = targetEndpointsForRoom(room)
      if (targets.isEmpty()) {
        _walkieState.update {
          it.copy(errorMessage = "No connected peers in ${room.name} to transmit to.")
        }
        return@launch
      }
      val lockPayload =
        PttLockPayload(roomId = roomId, speakerId = profile.memberId, speakerName = profile.displayName)
      sendEncryptedRoomPacket(room, WirePacketType.PTT_LOCK_REQUEST, json.encodeToString(lockPayload))

      val audioStream =
        walkieAudio.startTransmission(
          onAudioInterrupted = { stopPushToTalk() }
        )
      if (audioStream == null) {
        _walkieState.update { it.copy(errorMessage = "Could not initialize microphone audio.") }
        return@launch
      }
      nearby.sendStream(targets, audioStream)
      _walkieState.update {
        it.copy(
          activeRoomId = roomId,
          isTransmitting = true,
          currentSpeakerId = profile.memberId,
          currentSpeakerName = profile.displayName,
          quality = connectionManager.bestQuality(),
          errorMessage = null,
        )
      }
    }
  }

  fun stopPushToTalk() {
    val state = _walkieState.value
    if (!state.isTransmitting) return
    walkieAudio.stopTransmission()
    val roomId = state.activeRoomId
    _walkieState.update {
      it.copy(isTransmitting = false, currentSpeakerId = null, currentSpeakerName = null)
    }
    if (roomId != null) {
      scope.launch {
        val room = getRoom(roomId) ?: return@launch
        val profile = getLocalProfile() ?: return@launch
        val release =
          PttLockPayload(roomId = roomId, speakerId = profile.memberId, speakerName = profile.displayName)
        sendEncryptedRoomPacket(room, WirePacketType.PTT_LOCK_RELEASE, json.encodeToString(release))
      }
    }
  }

  private fun handleIncomingWalkieStream(event: NearbyEvent.StreamReceived) {
    val peer = connectionManager.peers.value[event.endpointId]
    _walkieState.update {
      it.copy(
        isReceiving = true,
        currentSpeakerId = peer?.memberId ?: event.endpointId,
        currentSpeakerName = peer?.deviceName ?: "Nearby Speaker",
        quality = connectionManager.bestQuality(),
        errorMessage = null,
      )
    }
    walkieAudio.playIncomingStream(event.inputStream) {
      _walkieState.update {
        it.copy(isReceiving = false, currentSpeakerId = null, currentSpeakerName = null)
      }
    }
  }

  private fun handleWalkieEndpointDisconnect(endpointId: String) {
    val state = _walkieState.value
    if (state.isTransmitting && connectionManager.connectedEndpointIds().isEmpty()) {
      walkieAudio.stopTransmission()
      _walkieState.update {
        it.copy(
          isTransmitting = false,
          currentSpeakerId = null,
          currentSpeakerName = null,
          errorMessage = "Connection lost during transmission.",
        )
      }
    } else if (state.isReceiving) {
      _walkieState.update {
        it.copy(isReceiving = false, currentSpeakerId = null, currentSpeakerName = null)
      }
    }
  }

  // --- Encrypted Send Helpers ---

  private suspend fun sendEncryptedRoomPacket(
    room: ChatRoom,
    packetType: WirePacketType,
    plainJson: String,
    messageId: String = UUID.randomUUID().toString(),
  ) {
    val profile = getLocalProfile() ?: return
    val targets = targetEndpointsForRoom(room)
    if (targets.isEmpty()) return
    val roomKey = crypto.deriveRoomKeyBytes(room.inviteCode, room.roomSaltBase64)
    val env =
      router.buildEnvelope(
        profile = profile,
        roomId = room.roomId,
        roomType = room.roomType,
        packetType = packetType,
        plainJson = plainJson,
        roomKeyBytes = roomKey,
        messageId = messageId,
      )
    val bytes = router.encodeEnvelope(env)
    nearby.sendBytes(targets, bytes)
  }

  private suspend fun targetEndpointsForRoom(room: ChatRoom): List<String> {
    val connected = connectionManager.connectedEndpointIds()
    if (connected.isEmpty()) return emptyList()
    val members = getMembers(room.roomId)
    val memberEndpoints =
      members.mapNotNull { m ->
        m.endpointId?.takeIf { it in connected } ?: connectionManager.endpointForMember(m.memberId)
      }
    return memberEndpoints.ifEmpty { connected }.distinct()
  }

  // --- RouterStore Implementation ---

  override suspend fun getLocalProfile(): UserProfile? =
    db.userProfileDao().getProfileOnce()?.toDomain()

  override suspend fun getRoom(roomId: String): ChatRoom? =
    db.chatRoomDao().getRoomOnce(roomId)?.toDomain()

  override suspend fun getAllRooms(): List<ChatRoom> =
    db.chatRoomDao().getAllRoomsOnce().map { it.toDomain() }

  override suspend fun saveRoom(room: ChatRoom) = db.chatRoomDao().upsertRoom(room.toEntity())

  override suspend fun getMembers(roomId: String): List<GroupMember> =
    db.groupMemberDao().getMembersOnce(roomId).map { it.toDomain() }

  override suspend fun upsertMember(member: GroupMember) =
    db.groupMemberDao().upsertMember(member.toEntity())

  override suspend fun removeMember(roomId: String, memberId: String) =
    db.groupMemberDao().removeMember(roomId, memberId)

  override suspend fun isMessageSeen(messageId: String): Boolean =
    db.seenMessageDao().isSeen(messageId)

  override suspend fun markMessageSeen(messageId: String) =
    db.seenMessageDao().markSeen(SeenMessageEntity(messageId))

  override suspend fun saveIncomingMessage(message: ChatMessage) {
    db.chatMessageDao().insertMessage(message.toEntity())
    db.chatRoomDao().updateRoomActivity(message.roomId, message.textContent, message.timestamp, 1)
  }

  override suspend fun updateMessageStatus(messageId: String, status: MessageStatus) =
    db.chatMessageDao().updateMessageStatus(messageId, status)

  override suspend fun saveIncomingPoll(roomId: String, payload: PollCreatePayload) {
    db.pollDao().upsertPoll(
      PollEntity(
        pollId = payload.pollId,
        roomId = roomId,
        question = payload.question,
        createdBy = payload.createdBy,
        createdByName = payload.createdByName,
        createdAt = payload.createdAt,
      )
    )
    db.pollDao().insertOptions(
      payload.options.mapIndexed { idx, opt ->
        PollOptionEntity(opt.optionId, payload.pollId, opt.text, idx)
      }
    )
  }

  override suspend fun saveIncomingPollVote(roomId: String, payload: PollVotePayload): Boolean {
    val poll = db.pollDao().getPollOnce(payload.pollId) ?: return false
    if (poll.isClosed) return false
    val res =
      db.pollDao().insertVoteIgnoreDuplicate(
        PollVoteEntity(
          pollId = payload.pollId,
          optionId = payload.optionId,
          voterId = payload.voterId,
          voterName = payload.voterName,
          votedAt = payload.votedAt,
          syncedToHost = true,
        )
      )
    return res != -1L
  }

  override suspend fun closePoll(pollId: String) = db.pollDao().closePoll(pollId)

  override suspend fun saveSosAlert(roomId: String, payload: SosPayload) {
    db.sosAlertDao().upsertAlert(
      SosAlertEntity(
        alertId = payload.alertId,
        roomId = roomId,
        roomName = payload.roomName,
        senderId = payload.senderId,
        senderName = payload.senderName,
        message = payload.message,
        createdAt = payload.createdAt,
      )
    )
    val vibrate = prefs.sosVibrate.first()
    OfflineMeshForegroundService.showSosNotification(
      context = context,
      senderName = payload.senderName,
      roomName = payload.roomName,
      message = payload.message,
      vibrate = vibrate,
    )
  }

  override suspend fun resolveSosAlert(alertId: String, resolvedAt: Long) =
    db.sosAlertDao().resolveAlert(alertId, resolvedAt)

  override suspend fun registerIncomingFileMeta(endpointId: String, payload: FileMetaPayload) {
    db.fileTransferDao().upsertTransfer(
      FileTransferEntity(
        transferId = payload.transferId,
        roomId = payload.roomId,
        peerEndpointId = endpointId,
        senderName = payload.senderName,
        fileName = crypto.sanitizeFileName(payload.fileName),
        fileSizeBytes = payload.fileSizeBytes,
        mimeType = payload.mimeType,
        nearbyPayloadId = payload.nearbyPayloadId,
        direction = TransferDirection.INCOMING,
        status = TransferStatus.PENDING_ACCEPTANCE,
        bytesTransferred = 0L,
        sha256 = payload.sha256,
      )
    )
  }

  override suspend fun onPeerIdentity(endpointId: String, hello: HandshakeHelloPayload) {
    connectionManager.attachIdentity(
      endpointId = endpointId,
      memberId = hello.memberId,
      displayName = hello.displayName,
      publicKey = hello.publicKeyBase64,
    )
    db.groupMemberDao().updateMemberConnectionByMemberId(
      memberId = hello.memberId,
      connected = true,
      endpointId = endpointId,
      seenAt = System.currentTimeMillis(),
    )
  }

  override suspend fun onPttLockPacket(
    endpointId: String,
    envelope: WireEnvelope,
    payload: PttLockPayload,
  ) {
    val state = _walkieState.value
    when (envelope.packetType) {
      WirePacketType.PTT_LOCK_REQUEST -> {
        if (state.isTransmitting || (state.isReceiving && state.currentSpeakerId != payload.speakerId)) {
          val room = getRoom(payload.roomId) ?: return
          val denied =
            PttLockPayload(
              roomId = payload.roomId,
              speakerId = state.currentSpeakerId ?: "",
              speakerName = state.currentSpeakerName ?: "Another member",
              reason = "Channel busy",
            )
          sendEncryptedRoomPacket(room, WirePacketType.PTT_LOCK_DENIED, json.encodeToString(denied))
        } else {
          _walkieState.update {
            it.copy(
              activeRoomId = payload.roomId,
              currentSpeakerId = payload.speakerId,
              currentSpeakerName = payload.speakerName,
            )
          }
        }
      }
      WirePacketType.PTT_LOCK_DENIED -> {
        if (state.isTransmitting) {
          walkieAudio.stopTransmission()
          _walkieState.update {
            it.copy(
              isTransmitting = false,
              errorMessage = "${payload.speakerName} already holds the Walkie channel.",
            )
          }
        }
      }
      WirePacketType.PTT_LOCK_RELEASE -> {
        if (state.currentSpeakerId == payload.speakerId) {
          _walkieState.update {
            it.copy(isReceiving = false, currentSpeakerId = null, currentSpeakerName = null)
          }
        }
      }
      else -> Unit
    }
  }

  // --- RouterTransport Implementation ---

  override fun sendToEndpoint(endpointId: String, bytes: ByteArray) {
    nearby.sendBytes(listOf(endpointId), bytes)
  }

  override fun broadcastToRoom(roomId: String, excludeEndpointId: String?, bytes: ByteArray) {
    scope.launch {
      val room = getRoom(roomId) ?: return@launch
      val targets = targetEndpointsForRoom(room).filter { it != excludeEndpointId }
      if (targets.isNotEmpty()) {
        nearby.sendBytes(targets, bytes)
      }
    }
  }
}
