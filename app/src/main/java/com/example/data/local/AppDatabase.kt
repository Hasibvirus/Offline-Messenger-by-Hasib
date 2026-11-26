package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.model.MemberRole
import com.example.model.MessageStatus
import com.example.model.MessageType
import com.example.model.RoomType
import com.example.model.TransferDirection
import com.example.model.TransferStatus

class RoomTypeConverters {
  @TypeConverter fun fromRoomType(v: RoomType): String = v.name
  @TypeConverter fun toRoomType(v: String): RoomType = RoomType.valueOf(v)

  @TypeConverter fun fromMessageType(v: MessageType): String = v.name
  @TypeConverter fun toMessageType(v: String): MessageType = MessageType.valueOf(v)

  @TypeConverter fun fromMessageStatus(v: MessageStatus): String = v.name
  @TypeConverter fun toMessageStatus(v: String): MessageStatus = MessageStatus.valueOf(v)

  @TypeConverter fun fromMemberRole(v: MemberRole): String = v.name
  @TypeConverter fun toMemberRole(v: String): MemberRole = MemberRole.valueOf(v)

  @TypeConverter fun fromTransferDirection(v: TransferDirection): String = v.name
  @TypeConverter fun toTransferDirection(v: String): TransferDirection = TransferDirection.valueOf(v)

  @TypeConverter fun fromTransferStatus(v: TransferStatus): String = v.name
  @TypeConverter fun toTransferStatus(v: String): TransferStatus = TransferStatus.valueOf(v)
}

@Database(
  entities =
    [
      UserProfileEntity::class,
      ChatRoomEntity::class,
      ChatMessageEntity::class,
      GroupMemberEntity::class,
      PollEntity::class,
      PollOptionEntity::class,
      PollVoteEntity::class,
      SosAlertEntity::class,
      FileTransferEntity::class,
      SeenMessageEntity::class,
    ],
  version = 1,
  exportSchema = false,
)
@TypeConverters(RoomTypeConverters::class)
abstract class AppDatabase : RoomDatabase() {
  abstract fun userProfileDao(): UserProfileDao
  abstract fun chatRoomDao(): ChatRoomDao
  abstract fun chatMessageDao(): ChatMessageDao
  abstract fun groupMemberDao(): GroupMemberDao
  abstract fun pollDao(): PollDao
  abstract fun sosAlertDao(): SosAlertDao
  abstract fun fileTransferDao(): FileTransferDao
  abstract fun seenMessageDao(): SeenMessageDao

  companion object {
    const val DB_NAME = "offline_messenger.db"

    /**
     * Explicit migration example demonstrating non-destructive schema evolution
     * when upgrading past v1 without losing local chat history.
     */
    val MIGRATION_1_2 =
      object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS index_chat_messages_senderId ON chat_messages(senderId)"
          )
        }
      }

    @Volatile private var INSTANCE: AppDatabase? = null

    fun getInstance(context: Context): AppDatabase {
      return INSTANCE
        ?: synchronized(this) {
          INSTANCE
            ?: Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                DB_NAME,
              )
              .addMigrations(MIGRATION_1_2)
              .build()
              .also { INSTANCE = it }
        }
    }
  }
}
