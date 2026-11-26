package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.model.MemberRole
import com.example.model.MessageStatus
import com.example.model.MessageType
import com.example.model.RoomType
import com.example.model.TransferDirection
import com.example.model.TransferStatus

@Entity(tableName = "user_profile")
data class UserProfileEntity(
  @PrimaryKey val memberId: String,
  val displayName: String,
  val avatarUri: String? = null,
  val statusBio: String = "Available offline",
  val publicKeyBase64: String,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "chat_rooms")
data class ChatRoomEntity(
  @PrimaryKey val roomId: String,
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

@Entity(
  tableName = "chat_messages",
  foreignKeys =
    [
      ForeignKey(
        entity = ChatRoomEntity::class,
        parentColumns = ["roomId"],
        childColumns = ["roomId"],
        onDelete = ForeignKey.CASCADE,
      )
    ],
  indices = [Index("roomId"), Index("timestamp")],
)
data class ChatMessageEntity(
  @PrimaryKey val messageId: String,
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

@Entity(
  tableName = "group_members",
  primaryKeys = ["roomId", "memberId"],
  foreignKeys =
    [
      ForeignKey(
        entity = ChatRoomEntity::class,
        parentColumns = ["roomId"],
        childColumns = ["roomId"],
        onDelete = ForeignKey.CASCADE,
      )
    ],
  indices = [Index("roomId")],
)
data class GroupMemberEntity(
  val roomId: String,
  val memberId: String,
  val displayName: String,
  val publicKeyBase64: String,
  val role: MemberRole,
  val isConnected: Boolean,
  val lastSeenAt: Long,
  val endpointId: String? = null,
)

@Entity(tableName = "polls", indices = [Index("roomId")])
data class PollEntity(
  @PrimaryKey val pollId: String,
  val roomId: String,
  val question: String,
  val createdBy: String,
  val createdByName: String,
  val createdAt: Long,
  val isClosed: Boolean = false,
  val pendingSync: Boolean = false,
)

@Entity(
  tableName = "poll_options",
  foreignKeys =
    [
      ForeignKey(
        entity = PollEntity::class,
        parentColumns = ["pollId"],
        childColumns = ["pollId"],
        onDelete = ForeignKey.CASCADE,
      )
    ],
  indices = [Index("pollId")],
)
data class PollOptionEntity(
  @PrimaryKey val optionId: String,
  val pollId: String,
  val text: String,
  val sortOrder: Int,
)

@Entity(
  tableName = "poll_votes",
  primaryKeys = ["pollId", "voterId"],
  foreignKeys =
    [
      ForeignKey(
        entity = PollEntity::class,
        parentColumns = ["pollId"],
        childColumns = ["pollId"],
        onDelete = ForeignKey.CASCADE,
      )
    ],
  indices = [Index("pollId"), Index("optionId")],
)
data class PollVoteEntity(
  val pollId: String,
  val optionId: String,
  val voterId: String,
  val voterName: String,
  val votedAt: Long,
  val syncedToHost: Boolean = true,
)

@Entity(tableName = "sos_alerts", indices = [Index("roomId"), Index("createdAt")])
data class SosAlertEntity(
  @PrimaryKey val alertId: String,
  val roomId: String,
  val roomName: String,
  val senderId: String,
  val senderName: String,
  val message: String,
  val createdAt: Long,
  val isResolved: Boolean = false,
  val resolvedAt: Long? = null,
)

@Entity(tableName = "file_transfers", indices = [Index("roomId"), Index("nearbyPayloadId")])
data class FileTransferEntity(
  @PrimaryKey val transferId: String,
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

@Entity(tableName = "seen_messages")
data class SeenMessageEntity(
  @PrimaryKey val messageId: String,
  val seenAt: Long = System.currentTimeMillis(),
)
