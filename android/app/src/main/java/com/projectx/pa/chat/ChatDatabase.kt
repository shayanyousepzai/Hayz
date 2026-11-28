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

@Dao
abstract class ChatDao {
    @Query("SELECT * FROM conversation ORDER BY updated_at DESC, id DESC LIMIT 1")
    protected abstract suspend fun latestConversation(): ConversationRow?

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

    @Transaction
    open suspend fun latest(): StoredChat? =
        latestConversation()?.let { StoredChat(it, messagesOf(it.id)) }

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
                .build()
                .also { open = it }
        }
    }
}

class RoomChatStore(private val dao: ChatDao) : ChatStore {
    override suspend fun latest(): StoredChat? = dao.latest()

    override suspend fun save(chat: StoredChat): Long = dao.save(chat)
}
