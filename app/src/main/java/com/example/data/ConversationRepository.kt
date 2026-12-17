package com.example.data

import com.example.database.ConversationDao
import com.example.database.ConversationEntity
import com.example.database.MessageDao
import com.example.database.MessageEntity
import kotlinx.coroutines.flow.Flow

class ConversationRepository(
    private val conversationDao: ConversationDao,
    private val messageDao: MessageDao
) {
    val conversations: Flow<List<ConversationEntity>> = conversationDao.observeAllConversations()
    val conversationCount: Flow<Int> = conversationDao.observeConversationCount()
    val totalMessageCount: Flow<Int> = messageDao.observeTotalMessageCount()
    val userMessageCount: Flow<Int> = messageDao.observeUserMessageCount()
    val errorMessageCount: Flow<Int> = messageDao.observeErrorMessageCount()

    fun observeMessages(conversationId: Long): Flow<List<MessageEntity>> =
        messageDao.observeMessagesForConversation(conversationId)

    suspend fun getMessages(conversationId: Long): List<MessageEntity> =
        messageDao.getMessagesForConversation(conversationId)

    suspend fun createConversation(
        title: String,
        languageCode: String,
        modelId: String
    ): Long {
        val now = System.currentTimeMillis()
        return conversationDao.insert(
            ConversationEntity(
                title = title.take(64).ifBlank { "New Conversation" },
                languageCode = languageCode,
                modelId = modelId,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun addMessage(
        conversationId: Long,
        role: String,
        content: String,
        isError: Boolean = false
    ): Long {
        val now = System.currentTimeMillis()
        val id = messageDao.insert(
            MessageEntity(
                conversationId = conversationId,
                role = role,
                content = content,
                timestamp = now,
                isError = isError
            )
        )
        conversationDao.touchUpdatedAt(conversationId, now)
        return id
    }

    suspend fun updateConversationTitle(conversationId: Long, title: String) {
        conversationDao.updateTitleAndTimestamp(
            id = conversationId,
            title = title.take(64),
            updatedAt = System.currentTimeMillis()
        )
    }

    suspend fun deleteMessage(messageId: Long) {
        messageDao.deleteById(messageId)
    }

    suspend fun deleteConversation(conversationId: Long) {
        conversationDao.deleteById(conversationId)
    }

    suspend fun clearAllHistory() {
        messageDao.clearAll()
        conversationDao.clearAll()
    }
}
