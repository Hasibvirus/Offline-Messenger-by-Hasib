package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.model.MemberRole
import com.example.model.MessageStatus
import com.example.model.RoomType
import com.example.model.TransferStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface UserProfileDao {
  @Query("SELECT * FROM user_profile LIMIT 1")
  fun observeProfile(): Flow<UserProfileEntity?>

  @Query("SELECT * FROM user_profile LIMIT 1")
  suspend fun getProfileOnce(): UserProfileEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertProfile(profile: UserProfileEntity)
}

@Dao
interface ChatRoomDao {
  @Query("SELECT * FROM chat_rooms ORDER BY lastMessageTime DESC")
  fun observeAllRooms(): Flow<List<ChatRoomEntity>>

  @Query("SELECT * FROM chat_rooms WHERE roomType = :type ORDER BY lastMessageTime DESC")
  fun observeRoomsByType(type: RoomType): Flow<List<ChatRoomEntity>>

  @Query("SELECT * FROM chat_rooms WHERE roomId = :roomId LIMIT 1")
  fun observeRoom(roomId: String): Flow<ChatRoomEntity?>

  @Query("SELECT * FROM chat_rooms WHERE roomId = :roomId LIMIT 1")
  suspend fun getRoomOnce(roomId: String): ChatRoomEntity?

  @Query("SELECT * FROM chat_rooms")
  suspend fun getAllRoomsOnce(): List<ChatRoomEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertRoom(room: ChatRoomEntity)

  @Query(
    "UPDATE chat_rooms SET lastMessagePreview = :preview, lastMessageTime = :time, unreadCount = unreadCount + :unreadDelta WHERE roomId = :roomId"
  )
  suspend fun updateRoomActivity(roomId: String, preview: String, time: Long, unreadDelta: Int)

  @Query("UPDATE chat_rooms SET unreadCount = 0 WHERE roomId = :roomId")
  suspend fun clearUnread(roomId: String)

  @Query("UPDATE chat_rooms SET isMuted = :muted WHERE roomId = :roomId")
  suspend fun setMuted(roomId: String, muted: Boolean)

  @Query("UPDATE chat_rooms SET name = :name WHERE roomId = :roomId")
  suspend fun renameRoom(roomId: String, name: String)

  @Query("DELETE FROM chat_rooms WHERE roomId = :roomId")
  suspend fun deleteRoom(roomId: String)
}

@Dao
interface ChatMessageDao {
  @Query("SELECT * FROM chat_messages WHERE roomId = :roomId ORDER BY timestamp ASC")
  fun observeMessagesForRoom(roomId: String): Flow<List<ChatMessageEntity>>

  @Query("SELECT * FROM chat_messages WHERE messageType = 'VOICE' ORDER BY timestamp DESC")
  fun observeAllVoiceMessages(): Flow<List<ChatMessageEntity>>

  @Query("SELECT * FROM chat_messages ORDER BY timestamp DESC")
  fun observeAllMessages(): Flow<List<ChatMessageEntity>>

  @Query(
    "SELECT * FROM chat_messages WHERE textContent LIKE '%' || :query || '%' OR senderName LIKE '%' || :query || '%' OR fileName LIKE '%' || :query || '%' ORDER BY timestamp DESC"
  )
  fun searchMessages(query: String): Flow<List<ChatMessageEntity>>

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertMessage(message: ChatMessageEntity): Long

  @Query("UPDATE chat_messages SET status = :status WHERE messageId = :messageId")
  suspend fun updateMessageStatus(messageId: String, status: MessageStatus)

  @Query("DELETE FROM chat_messages WHERE messageId = :messageId")
  suspend fun deleteMessage(messageId: String)

  @Query("DELETE FROM chat_messages WHERE roomId = :roomId")
  suspend fun clearRoomHistory(roomId: String)

  @Query("DELETE FROM chat_messages")
  suspend fun clearAllHistory()
}

@Dao
interface GroupMemberDao {
  @Query("SELECT * FROM group_members WHERE roomId = :roomId ORDER BY role ASC, isConnected DESC, displayName ASC")
  fun observeMembers(roomId: String): Flow<List<GroupMemberEntity>>

  @Query("SELECT * FROM group_members WHERE roomId = :roomId")
  suspend fun getMembersOnce(roomId: String): List<GroupMemberEntity>

  @Query("SELECT * FROM group_members WHERE roomId = :roomId AND memberId = :memberId LIMIT 1")
  suspend fun getMember(roomId: String, memberId: String): GroupMemberEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertMember(member: GroupMemberEntity)

  @Query(
    "UPDATE group_members SET isConnected = :connected, endpointId = :endpointId, lastSeenAt = :seenAt WHERE memberId = :memberId"
  )
  suspend fun updateMemberConnectionByMemberId(
    memberId: String,
    connected: Boolean,
    endpointId: String?,
    seenAt: Long,
  )

  @Query(
    "UPDATE group_members SET isConnected = 0, endpointId = NULL WHERE endpointId = :endpointId"
  )
  suspend fun markEndpointDisconnected(endpointId: String)

  @Query("UPDATE group_members SET isConnected = 0, endpointId = NULL")
  suspend fun markAllDisconnected()

  @Query("UPDATE group_members SET role = :role WHERE roomId = :roomId AND memberId = :memberId")
  suspend fun updateRole(roomId: String, memberId: String, role: MemberRole)

  @Query("DELETE FROM group_members WHERE roomId = :roomId AND memberId = :memberId")
  suspend fun removeMember(roomId: String, memberId: String)
}

@Dao
interface PollDao {
  @Query("SELECT * FROM polls ORDER BY createdAt DESC")
  fun observeAllPolls(): Flow<List<PollEntity>>

  @Query("SELECT * FROM polls WHERE roomId = :roomId ORDER BY createdAt DESC")
  fun observePollsForRoom(roomId: String): Flow<List<PollEntity>>

  @Query("SELECT * FROM polls WHERE pollId = :pollId LIMIT 1")
  suspend fun getPollOnce(pollId: String): PollEntity?

  @Query("SELECT * FROM poll_options WHERE pollId = :pollId ORDER BY sortOrder ASC")
  fun observeOptionsForPoll(pollId: String): Flow<List<PollOptionEntity>>

  @Query("SELECT * FROM poll_options")
  fun observeAllOptions(): Flow<List<PollOptionEntity>>

  @Query("SELECT * FROM poll_votes")
  fun observeAllVotes(): Flow<List<PollVoteEntity>>

  @Query("SELECT * FROM poll_votes WHERE pollId = :pollId")
  suspend fun getVotesForPollOnce(pollId: String): List<PollVoteEntity>

  @Query("SELECT * FROM poll_votes WHERE syncedToHost = 0")
  suspend fun getUnsyncedVotesOnce(): List<PollVoteEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertPoll(poll: PollEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertOptions(options: List<PollOptionEntity>)

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertVoteIgnoreDuplicate(vote: PollVoteEntity): Long

  @Query("UPDATE poll_votes SET syncedToHost = 1 WHERE pollId = :pollId AND voterId = :voterId")
  suspend fun markVoteSynced(pollId: String, voterId: String)

  @Query("UPDATE polls SET isClosed = 1 WHERE pollId = :pollId")
  suspend fun closePoll(pollId: String)

  @Query("UPDATE polls SET pendingSync = :pending WHERE pollId = :pollId")
  suspend fun setPollPendingSync(pollId: String, pending: Boolean)
}

@Dao
interface SosAlertDao {
  @Query("SELECT * FROM sos_alerts ORDER BY isResolved ASC, createdAt DESC")
  fun observeAllAlerts(): Flow<List<SosAlertEntity>>

  @Query("SELECT * FROM sos_alerts WHERE isResolved = 0 ORDER BY createdAt DESC")
  fun observeActiveAlerts(): Flow<List<SosAlertEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAlert(alert: SosAlertEntity)

  @Query("UPDATE sos_alerts SET isResolved = 1, resolvedAt = :resolvedAt WHERE alertId = :alertId")
  suspend fun resolveAlert(alertId: String, resolvedAt: Long)
}

@Dao
interface FileTransferDao {
  @Query("SELECT * FROM file_transfers ORDER BY updatedAt DESC")
  fun observeAllTransfers(): Flow<List<FileTransferEntity>>

  @Query("SELECT * FROM file_transfers WHERE nearbyPayloadId = :payloadId LIMIT 1")
  suspend fun getByNearbyPayloadId(payloadId: Long): FileTransferEntity?

  @Query("SELECT * FROM file_transfers WHERE transferId = :transferId LIMIT 1")
  suspend fun getById(transferId: String): FileTransferEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertTransfer(transfer: FileTransferEntity)

  @Query(
    "UPDATE file_transfers SET status = :status, bytesTransferred = :bytes, localFilePath = COALESCE(:localPath, localFilePath), updatedAt = :updatedAt WHERE transferId = :transferId"
  )
  suspend fun updateProgress(
    transferId: String,
    status: TransferStatus,
    bytes: Long,
    localPath: String?,
    updatedAt: Long,
  )
}

@Dao
interface SeenMessageDao {
  @Query("SELECT EXISTS(SELECT 1 FROM seen_messages WHERE messageId = :messageId)")
  suspend fun isSeen(messageId: String): Boolean

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun markSeen(entity: SeenMessageEntity)

  @Query("DELETE FROM seen_messages WHERE seenAt < :cutoffMs")
  suspend fun pruneOlderThan(cutoffMs: Long)
}
