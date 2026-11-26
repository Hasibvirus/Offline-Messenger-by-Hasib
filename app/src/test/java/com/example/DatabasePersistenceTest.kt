package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ChatRoomEntity
import com.example.data.local.PollEntity
import com.example.data.local.PollOptionEntity
import com.example.data.local.PollVoteEntity
import com.example.data.local.SosAlertEntity
import com.example.model.MessageStatus
import com.example.model.MessageType
import com.example.model.RoomType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DatabasePersistenceTest {

  private lateinit var db: AppDatabase

  @Before
  fun setup() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
  }

  @After
  fun tearDown() {
    db.close()
  }

  @Test
  fun `messages persist, search works, and single delete removes only target`() = runTest {
    db.chatRoomDao()
      .upsertRoom(
        ChatRoomEntity(
          roomId = "r1",
          name = "Logistics",
          roomType = RoomType.GROUP,
          inviteCode = "ABCDE-23456",
          roomSaltBase64 = "c2FsdA==",
          hostId = "u1",
          isHost = true,
        )
      )
    db.chatMessageDao()
      .insertMessage(
        ChatMessageEntity(
          messageId = "m1",
          roomId = "r1",
          senderId = "u1",
          senderName = "Host",
          messageType = MessageType.TEXT,
          textContent = "Deliver water bottles to Base Camp",
          status = MessageStatus.DELIVERED,
          timestamp = 100L,
        )
      )
    db.chatMessageDao()
      .insertMessage(
        ChatMessageEntity(
          messageId = "m2",
          roomId = "r1",
          senderId = "u2",
          senderName = "Medic",
          messageType = MessageType.TEXT,
          textContent = "First aid kit ready",
          status = MessageStatus.SENT,
          timestamp = 200L,
        )
      )

    val searched = db.chatMessageDao().searchMessages("water").first()
    assertEquals(1, searched.size)
    assertEquals("m1", searched.first().messageId)

    db.chatMessageDao().deleteMessage("m1")
    val remaining = db.chatMessageDao().observeMessagesForRoom("r1").first()
    assertEquals(1, remaining.size)
    assertEquals("m2", remaining.first().messageId)
  }

  @Test
  fun `poll prevents duplicate votes per voter`() = runTest {
    db.pollDao()
      .upsertPoll(
        PollEntity("p1", "r1", "Next rally point?", "u1", "Host", 1000L, isClosed = false)
      )
    db.pollDao()
      .insertOptions(
        listOf(
          PollOptionEntity("o1", "p1", "North Ridge", 0),
          PollOptionEntity("o2", "p1", "River Bridge", 1),
        )
      )
    val firstInsert =
      db.pollDao().insertVoteIgnoreDuplicate(PollVoteEntity("p1", "o1", "voter_1", "Bob", 1010L))
    val duplicateInsert =
      db.pollDao().insertVoteIgnoreDuplicate(PollVoteEntity("p1", "o2", "voter_1", "Bob", 1020L))

    assertNotEquals(-1L, firstInsert)
    assertEquals(-1L, duplicateInsert)
    assertEquals(1, db.pollDao().getVotesForPollOnce("p1").size)
  }

  @Test
  fun `sos alert persists and resolves`() = runTest {
    db.sosAlertDao()
      .upsertAlert(
        SosAlertEntity("sos1", "r1", "Logistics", "u2", "Medic", "Need backup", 5000L)
      )
    assertEquals(1, db.sosAlertDao().observeActiveAlerts().first().size)
    db.sosAlertDao().resolveAlert("sos1", 6000L)
    assertEquals(0, db.sosAlertDao().observeActiveAlerts().first().size)
  }
}
