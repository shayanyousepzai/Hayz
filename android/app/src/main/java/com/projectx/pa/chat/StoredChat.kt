package com.projectx.pa.chat

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

// How a chat is kept on the phone (docs/05-ARCHITECTURE.md §8). Changing these tables later needs a
// database migration; the shape of each version is recorded in android/app/schemas.

@Entity(tableName = "conversation")
data class ConversationRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    val provider: String?,
)

@Entity(
    tableName = "message",
    primaryKeys = ["conversation_id", "id"],
    foreignKeys = [
        ForeignKey(
            entity = ConversationRow::class,
            parentColumns = ["id"],
            childColumns = ["conversation_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class MessageRow(
    @ColumnInfo(name = "conversation_id") val conversationId: Long,
    val id: Long,
    val position: Int,
    val role: String,
    val text: String,
    /** True for turns handled on the phone, which are never sent to the AI. */
    @ColumnInfo(name = "local_only") val localOnly: Boolean,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    val suggestions: String,
    val failure: String?,
)

data class StoredChat(val conversation: ConversationRow, val messages: List<MessageRow>)

/** One saved chat as History lists it. [firstText] may be only the beginning of the first message. */
data class ChatSummary(
    val id: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "first_text") val firstText: String,
) {
    /** The first line of what was said first. */
    fun title(): String = firstText.trim().lineSequence().first().trim()
}

private val SAVED_FAILURES = mapOf(
    ChatFailure.Unreachable to "unreachable",
    ChatFailure.AiNotAnswering to "ai_not_answering",
    ChatFailure.Quota to "quota",
    ChatFailure.Blocked to "blocked",
    ChatFailure.NotSetUp to "not_set_up",
    ChatFailure.Other to "other",
    ChatFailure.Interrupted to "interrupted",
    ChatFailure.AiOff to "ai_off",
    ChatFailure.KeptOnPhone to "kept_on_phone",
)

fun toStored(chat: ChatState): StoredChat = StoredChat(
    ConversationRow(
        id = chat.conversationId,
        createdAt = chat.messages.minOfOrNull { it.createdAt } ?: 0,
        updatedAt = chat.messages.maxOfOrNull { it.createdAt } ?: 0,
        provider = chat.provider,
    ),
    chat.messages.mapIndexed { position, message ->
        // If the app closes now, a message still waiting will have had no reply.
        val failure = if (message.id == chat.waitingFor) ChatFailure.Interrupted else message.failure
        MessageRow(
            conversationId = chat.conversationId,
            id = message.id,
            position = position,
            role = message.role.name,
            text = message.text,
            localOnly = message.local || message.failure == ChatFailure.KeptOnPhone,
            createdAt = message.createdAt,
            suggestions = suggestionsToText(message.suggestions),
            // "Try again in 48 seconds" would be wrong tomorrow, so that wait is not kept.
            failure = failure?.let { SAVED_FAILURES[it] ?: "interrupted" },
        )
    },
)

fun fromStored(chat: StoredChat): ChatState = ChatState(
    messages = chat.messages.sortedBy { it.position }.map { row ->
        ChatMessage(
            id = row.id,
            role = if (row.role == Role.USER.name) Role.USER else Role.ASSISTANT,
            text = row.text,
            suggestions = suggestionsFromText(row.suggestions),
            failure = if (row.localOnly && row.failure != null) {
                // Whatever else was saved, a phone-only message must never become sendable.
                ChatFailure.KeptOnPhone
            } else {
                row.failure?.let { saved ->
                    SAVED_FAILURES.entries.find { it.value == saved }?.key ?: ChatFailure.Interrupted
                }
            },
            createdAt = row.createdAt,
            // A command handled on the phone, or its answer: never sent either.
            local = row.localOnly && row.failure == null,
        )
    },
    provider = chat.conversation.provider,
    conversationId = chat.conversation.id,
)
