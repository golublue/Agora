package com.newoether.agora.data.local

import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** Durable drawer folders and the conversation-to-folder assignment. */
interface ChatFolderDao {
    @Query("SELECT * FROM chat_folders ORDER BY isPinned DESC, pinnedAt DESC, createdAt DESC")
    fun observeFolders(): Flow<List<ChatFolderEntity>>

    @Query("SELECT * FROM chat_folders")
    suspend fun getFolders(): List<ChatFolderEntity>

    @Query("SELECT * FROM chat_folders WHERE id = :folderId")
    suspend fun getFolder(folderId: String): ChatFolderEntity?

    @Upsert
    suspend fun upsertFolder(folder: ChatFolderEntity)

    @Query("UPDATE chat_folders SET name = :name WHERE id = :folderId")
    suspend fun renameFolder(folderId: String, name: String): Int

    /** Pinning always restarts the pinned section order; unpinning returns to recency. */
    @Query(
        """
        UPDATE chat_folders
        SET isPinned = :pinned, pinnedAt = :pinnedAt, positionAnchor = NULL
        WHERE id = :folderId AND isPinned != :pinned
        """
    )
    suspend fun setFolderPinned(folderId: String, pinned: Boolean, pinnedAt: Long): Int

    @Query("UPDATE chat_folders SET positionAnchor = :anchor WHERE id = :folderId")
    suspend fun setFolderPositionAnchor(folderId: String, anchor: Double?): Int

    @Query(
        """
        UPDATE conversations
        SET folderId = :folderId, dataChangedAt = MAX(dataChangedAt + 1, :at)
        WHERE id = :conversationId AND taskId IS NULL
            AND COALESCE(folderId, '') != COALESCE(:folderId, '')
        """
    )
    suspend fun setConversationFolder(conversationId: String, folderId: String?, at: Long): Int

    @Query(
        """
        SELECT id FROM conversations
        WHERE folderId = :folderId AND taskId IS NULL AND parentConversationId IS NULL
        ORDER BY isPinned DESC, lastUpdated DESC
        """
    )
    suspend fun getConversationIdsInFolder(folderId: String): List<String>

    /** Chats from a folder being deleted return to the unsorted list unless they are deleted too. */
    @Query(
        """
        UPDATE conversations
        SET folderId = NULL, dataChangedAt = MAX(dataChangedAt + 1, :at)
        WHERE folderId = :folderId
        """
    )
    suspend fun detachConversationsFromFolder(folderId: String, at: Long): Int

    @Query("DELETE FROM chat_folders WHERE id = :folderId")
    suspend fun deleteFolderRow(folderId: String): Int

    /** Replace-import clears every folder with the conversations it grouped. */
    @Query("DELETE FROM chat_folders")
    suspend fun deleteAllFolders(): Int
}
