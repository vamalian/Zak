package com.example.database

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Stage 4 extensible local memory table.
 * Stores approved user preferences, facts, and conversation summaries locally.
 */
@Entity(tableName = "memories")
data class MemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val category: String, // "preference", "fact", "summary"
    val title: String,
    val content: String,
    val sourceConversationId: Long? = null,
    val isApproved: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
