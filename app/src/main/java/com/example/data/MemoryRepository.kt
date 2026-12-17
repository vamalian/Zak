package com.example.data

import com.example.database.MemoryDao
import com.example.database.MemoryEntity
import kotlinx.coroutines.flow.Flow

/**
 * Stage 4 extensible local memory repository.
 * Provides full Room CRUD hooks ready for user-approved preference & fact retention.
 */
class MemoryRepository(private val memoryDao: MemoryDao) {
    val allMemories: Flow<List<MemoryEntity>> = memoryDao.observeAllMemories()
    val approvedMemories: Flow<List<MemoryEntity>> = memoryDao.observeApprovedMemories()
    val memoryCount: Flow<Int> = memoryDao.observeMemoryCount()

    suspend fun saveMemory(
        category: String,
        title: String,
        content: String,
        sourceConversationId: Long? = null,
        isApproved: Boolean = true
    ): Long {
        val now = System.currentTimeMillis()
        return memoryDao.insert(
            MemoryEntity(
                category = category,
                title = title,
                content = content,
                sourceConversationId = sourceConversationId,
                isApproved = isApproved,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun updateMemory(memory: MemoryEntity) {
        memoryDao.update(memory.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteMemory(memoryId: Long) {
        memoryDao.deleteById(memoryId)
    }

    suspend fun clearAllMemories() {
        memoryDao.clearAll()
    }
}
