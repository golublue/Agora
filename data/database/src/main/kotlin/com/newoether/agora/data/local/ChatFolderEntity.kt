package com.newoether.agora.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.newoether.agora.model.ChatFolder

/** A user-created conversation folder. Ordering lives in [positionAnchor] and [pinnedAt]. */
@Entity(tableName = "chat_folders")
data class ChatFolderEntity(
    @PrimaryKey val id: String,
    val name: String,
    @ColumnInfo(defaultValue = "0") val isPinned: Boolean = false,
    @ColumnInfo(defaultValue = "0") val pinnedAt: Long = 0L,
    /** Manual drawer position; null keeps the folder on its newest-chat recency. */
    val positionAnchor: Double? = null,
    @ColumnInfo(defaultValue = "0") val createdAt: Long = 0L,
)

fun ChatFolderEntity.toFolder() = ChatFolder(
    id = id,
    name = name,
    isPinned = isPinned,
    pinnedAt = pinnedAt,
    positionAnchor = positionAnchor,
    createdAt = createdAt,
)
