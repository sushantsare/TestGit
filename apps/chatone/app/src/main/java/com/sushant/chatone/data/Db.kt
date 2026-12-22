package com.sushant.chatone.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** People this phone knows about (profile cache). */
@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey val id: String,
    val username: String,
    val displayName: String,
    val bio: String = "",
    val avatarPath: String? = null,
    val publicKey: String? = null,
    val lastSeen: Long = 0,
)

@Entity(tableName = "chats")
data class ChatEntity(
    @PrimaryKey val id: String,
    val kind: String,                 // direct | group
    val name: String? = null,         // groups only; direct chats show the other person's name
    val otherUserId: String? = null,  // direct only
    val inviteCode: String? = null,
    val onlyAdminsSend: Boolean = false,
    val myRole: String = "member",
    val myState: String = "accepted", // accepted | request
    val lastMessageAt: Long = 0,
    val lastPreview: String = "",
    val lastSenderId: String? = null,
    val unread: Int = 0,
    val pinned: Boolean = false,
    val archived: Boolean = false,
    val muted: Boolean = false,
    val draft: String = "",
)

@Entity(tableName = "members", primaryKeys = ["chatId", "userId"], indices = [Index("userId")])
data class MemberEntity(
    val chatId: String,
    val userId: String,
    val role: String = "member",
    val state: String = "accepted",
    val lastDeliveredAt: Long = 0,
    val lastReadAt: Long = 0,
)

object MsgStatus {
    const val PENDING = 0
    const val SENT = 1
    const val FAILED = -1
}

@Entity(tableName = "messages", indices = [Index(value = ["chatId", "createdAt"])])
data class MessageEntity(
    @PrimaryKey val id: String,
    val chatId: String,
    val senderId: String,
    val kind: String = "text",
    val text: String = "",
    val replyTo: String? = null,
    val createdAt: Long,
    val status: Int = MsgStatus.SENT,
    val edited: Boolean = false,
    val deleted: Boolean = false,
    val unreadable: Boolean = false,  // no key for this phone
)

@Entity(tableName = "kv")
data class KvEntity(@PrimaryKey val key: String, val value: String)

/** A row of the chat list, with the name and avatar already resolved for direct chats. */
data class ChatListItem(
    val id: String,
    val kind: String,
    val title: String,
    val avatarPath: String?,
    val otherUserId: String?,
    val lastMessageAt: Long,
    val lastPreview: String,
    val lastSenderId: String?,
    val unread: Int,
    val pinned: Boolean,
    val archived: Boolean,
    val muted: Boolean,
    val myState: String,
)

private const val CHAT_ITEM = """
SELECT c.id, c.kind,
  COALESCE(CASE WHEN c.kind = 'group' THEN c.name ELSE u.displayName END, '') AS title,
  CASE WHEN c.kind = 'group' THEN NULL ELSE u.avatarPath END AS avatarPath,
  c.otherUserId, c.lastMessageAt, c.lastPreview, c.lastSenderId, c.unread, c.pinned, c.archived, c.muted, c.myState
FROM chats c LEFT JOIN users u ON u.id = c.otherUserId
"""

@Dao
interface ChatDao {
    @Query("$CHAT_ITEM WHERE c.myState = 'accepted' ORDER BY c.pinned DESC, c.lastMessageAt DESC")
    fun observeList(): Flow<List<ChatListItem>>

    @Query("$CHAT_ITEM WHERE c.myState = 'request' ORDER BY c.lastMessageAt DESC")
    fun observeRequests(): Flow<List<ChatListItem>>

    @Query("$CHAT_ITEM WHERE c.id = :id")
    fun observeItem(id: String): Flow<ChatListItem?>

    @Query("SELECT * FROM chats WHERE id = :id")
    fun observe(id: String): Flow<ChatEntity?>

    @Query("SELECT * FROM chats WHERE id = :id")
    suspend fun get(id: String): ChatEntity?

    @Query("SELECT * FROM chats")
    suspend fun all(): List<ChatEntity>

    @Upsert suspend fun upsert(chat: ChatEntity)

    @Query("UPDATE chats SET lastMessageAt = :at, lastPreview = :preview, lastSenderId = :sender WHERE id = :id AND lastMessageAt <= :at")
    suspend fun setLast(id: String, at: Long, preview: String, sender: String)

    @Query("UPDATE chats SET unread = unread + 1 WHERE id = :id")
    suspend fun bumpUnread(id: String)

    @Query("UPDATE chats SET unread = 0 WHERE id = :id")
    suspend fun clearUnread(id: String)

    @Query("UPDATE chats SET pinned = :on WHERE id = :id") suspend fun setPinned(id: String, on: Boolean)
    @Query("UPDATE chats SET archived = :on WHERE id = :id") suspend fun setArchived(id: String, on: Boolean)
    @Query("UPDATE chats SET muted = :on WHERE id = :id") suspend fun setMuted(id: String, on: Boolean)
    @Query("UPDATE chats SET draft = :text WHERE id = :id") suspend fun setDraft(id: String, text: String)
    @Query("UPDATE chats SET myState = 'accepted' WHERE id = :id") suspend fun accept(id: String)
    @Query("DELETE FROM chats WHERE id = :id") suspend fun delete(id: String)
}

@Dao
interface UserDao {
    @Upsert suspend fun upsert(users: List<UserEntity>)
    @Query("SELECT * FROM users WHERE id = :id") suspend fun get(id: String): UserEntity?
    @Query("SELECT * FROM users WHERE id = :id") fun observe(id: String): Flow<UserEntity?>
    @Query("SELECT * FROM users WHERE id IN (:ids)") suspend fun getAll(ids: List<String>): List<UserEntity>
    @Query("UPDATE users SET lastSeen = :at WHERE id = :id AND lastSeen < :at") suspend fun seen(id: String, at: Long)
}

@Dao
interface MemberDao {
    @Query("SELECT * FROM members WHERE chatId = :chatId") fun observe(chatId: String): Flow<List<MemberEntity>>
    @Query("SELECT * FROM members WHERE chatId = :chatId") suspend fun forChat(chatId: String): List<MemberEntity>
    @Upsert suspend fun upsert(members: List<MemberEntity>)
    @Query("DELETE FROM members WHERE chatId = :chatId") suspend fun clear(chatId: String)

    @Transaction
    suspend fun replace(chatId: String, members: List<MemberEntity>) { clear(chatId); upsert(members) }
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages WHERE chatId = :chatId ORDER BY createdAt DESC LIMIT :limit")
    fun observe(chatId: String, limit: Int): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE id = :id") suspend fun get(id: String): MessageEntity?
    @Query("SELECT * FROM messages WHERE status = 0 ORDER BY createdAt") suspend fun pending(): List<MessageEntity>
    @Query("SELECT COUNT(*) FROM messages WHERE status = 0") fun observePendingCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertIfNew(m: MessageEntity): Long
    @Upsert suspend fun upsert(m: MessageEntity)
    @Query("UPDATE messages SET status = :status, createdAt = :at WHERE id = :id") suspend fun setSent(id: String, status: Int, at: Long)
    @Query("UPDATE messages SET status = :status WHERE id = :id") suspend fun setStatus(id: String, status: Int)
    @Query("DELETE FROM messages WHERE id = :id") suspend fun delete(id: String)

    @Query("SELECT * FROM messages WHERE chatId = :chatId AND text LIKE '%' || :q || '%' AND deleted = 0 ORDER BY createdAt DESC LIMIT 50")
    suspend fun search(chatId: String, q: String): List<MessageEntity>
}

@Dao
interface KvDao {
    @Query("SELECT value FROM kv WHERE `key` = :key") suspend fun get(key: String): String?
    @Upsert suspend fun put(e: KvEntity)
}

@Database(
    entities = [UserEntity::class, ChatEntity::class, MemberEntity::class, MessageEntity::class, KvEntity::class],
    version = 1, exportSchema = true,
)
abstract class AppDb : RoomDatabase() {
    abstract fun chats(): ChatDao
    abstract fun users(): UserDao
    abstract fun members(): MemberDao
    abstract fun messages(): MessageDao
    abstract fun kv(): KvDao

    companion object {
        const val NAME = "chatone.db"
        fun open(context: Context): AppDb = Room.databaseBuilder(context, AppDb::class.java, NAME).build()
    }
}
