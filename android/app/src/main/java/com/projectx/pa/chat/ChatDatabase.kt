package com.projectx.pa.chat

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert
import androidx.sqlite.db.SupportSQLiteDatabase

@Dao
abstract class ChatDao {
    @Query("SELECT * FROM conversation ORDER BY updated_at DESC, id DESC LIMIT 1")
    protected abstract suspend fun latestConversation(): ConversationRow?

    @Query("SELECT * FROM conversation WHERE id = :id")
    protected abstract suspend fun conversation(id: Long): ConversationRow?

    @Query("SELECT * FROM message WHERE conversation_id = :conversationId ORDER BY position")
    protected abstract suspend fun messagesOf(conversationId: Long): List<MessageRow>

    @Insert
    protected abstract suspend fun insert(conversation: ConversationRow): Long

    @Upsert
    protected abstract suspend fun upsert(conversation: ConversationRow)

    @Query("DELETE FROM message WHERE conversation_id = :conversationId")
    protected abstract suspend fun deleteMessagesOf(conversationId: Long)

    @Insert
    protected abstract suspend fun insert(messages: List<MessageRow>)

    @Query(
        "SELECT conversation.id, conversation.updated_at, substr(message.text, 1, 200) AS first_text " +
            "FROM conversation JOIN message " +
            "ON message.conversation_id = conversation.id AND message.position = 0 " +
            "ORDER BY conversation.updated_at DESC, conversation.id DESC",
    )
    abstract suspend fun list(): List<ChatSummary>

    /** Its messages go with it (the database removes them). */
    @Query("DELETE FROM conversation WHERE id = :id")
    abstract suspend fun delete(id: Long)

    @Query("DELETE FROM conversation")
    abstract suspend fun deleteAll()

    @Transaction
    open suspend fun latest(): StoredChat? =
        latestConversation()?.let { StoredChat(it, messagesOf(it.id)) }

    @Transaction
    open suspend fun chat(id: Long): StoredChat? =
        conversation(id)?.let { StoredChat(it, messagesOf(it.id)) }

    /** All or nothing, so closing the app halfway cannot leave half a chat. */
    @Transaction
    open suspend fun save(chat: StoredChat): Long {
        val id = if (chat.conversation.id == 0L) {
            insert(chat.conversation)
        } else {
            upsert(chat.conversation)
            chat.conversation.id
        }
        deleteMessagesOf(id)
        insert(chat.messages.map { it.copy(conversationId = id) })
        return id
    }
}

/** The chats kept on the phone. It is left out of phone backups (res/xml/data_extraction_rules.xml). */
@Database(entities = [ConversationRow::class, MessageRow::class], version = 1)
abstract class ChatDatabase : RoomDatabase() {
    abstract fun chats(): ChatDao

    companion object {
        @Volatile private var open: ChatDatabase? = null

        /** One shared database for the whole app. */
        fun of(context: Context): ChatDatabase = open ?: synchronized(this) {
            open ?: Room.databaseBuilder(context.applicationContext, ChatDatabase::class.java, "chats.db")
                // Deleted chats must really be gone: no side file keeps old copies, and the space
                // they used is overwritten.
                .setJournalMode(JournalMode.TRUNCATE)
                .addCallback(OverwriteDeleted)
                .build()
                .also { open = it }
        }
    }
}

private object OverwriteDeleted : RoomDatabase.Callback() {
    override fun onOpen(db: SupportSQLiteDatabase) {
        db.query("PRAGMA secure_delete = ON").use { it.moveToFirst() }
    }
}

class RoomChatStore(private val dao: ChatDao) : ChatStore {
    override suspend fun latest(): StoredChat? = dao.latest()

    override suspend fun save(chat: StoredChat): Long = dao.save(chat)

    override suspend fun list(): List<ChatSummary> = dao.list()

    override suspend fun chat(id: Long): StoredChat? = dao.chat(id)

    override suspend fun delete(id: Long) = dao.delete(id)

    override suspend fun deleteAll() = dao.deleteAll()
}
