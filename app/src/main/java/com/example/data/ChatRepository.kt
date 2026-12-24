package com.example.data

import kotlinx.coroutines.flow.Flow

class ChatRepository(private val dao: ChatDao) {
    val conversations: Flow<List<ConversationEntity>> = dao.observeConversations()

    fun observeMessages(conversationId: Long): Flow<List<MessageEntity>> =
        dao.observeMessages(conversationId)

    suspend fun getConversation(id: Long): ConversationEntity? = dao.getConversation(id)

    suspend fun getMessagesOnce(conversationId: Long): List<MessageEntity> =
        dao.getMessagesOnce(conversationId)

    suspend fun createConversation(title: String, personaId: String): Long =
        dao.insertConversation(
            ConversationEntity(
                title = title.trim().ifEmpty { "New Conversation" }.take(56),
                personaId = personaId,
                updatedAt = System.currentTimeMillis(),
            )
        )

    suspend fun appendMessage(
        conversationId: Long,
        role: String,
        content: String,
        hasImage: Boolean = false,
    ): Long {
        val id = dao.insertMessage(
            MessageEntity(
                conversationId = conversationId,
                role = role,
                content = content,
                hasImageAttachment = hasImage,
                timestamp = System.currentTimeMillis(),
            )
        )
        val all = dao.getMessagesOnce(conversationId)
        val preview = content.replace('\n', ' ').trim().take(90)
        dao.updateConversationSummary(
            id = conversationId,
            previewText = preview,
            messageCount = all.size,
            updatedAt = System.currentTimeMillis(),
        )
        return id
    }

    suspend fun renameConversation(id: Long, title: String) {
        val cleaned = title.trim().take(60)
        if (cleaned.isNotEmpty()) {
            dao.renameConversation(id, cleaned)
        }
    }

    suspend fun setPinned(id: Long, pinned: Boolean) = dao.setPinned(id, pinned)

    suspend fun updatePersona(id: Long, personaId: String) = dao.updatePersona(id, personaId)

    suspend fun markReported(messageId: Long) = dao.markMessageReported(messageId)

    suspend fun deleteConversation(id: Long) = dao.deleteConversation(id)

    suspend fun clearAll() = dao.clearAllConversations()

    suspend fun buildExportText(): String {
        val allMessages = dao.getAllMessagesOnce().groupBy { it.conversationId }
        if (allMessages.isEmpty()) return "PR Smartbot AI — No saved conversations."
        return buildString {
            appendLine("PR Smartbot AI — Exported Chat History")
            appendLine("=======================================")
            allMessages.forEach { (convId, msgs) ->
                val title = dao.getConversation(convId)?.title ?: "Conversation #$convId"
                appendLine()
                appendLine("## $title")
                msgs.forEach { m ->
                    val speaker = if (m.role == "user") "You" else "PR Smartbot AI"
                    appendLine("[$speaker]: ${m.content}")
                    appendLine()
                }
            }
        }
    }
}
