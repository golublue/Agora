package com.newoether.agora.data.repository

import com.newoether.agora.data.local.ChatDao
import com.newoether.agora.data.local.ChatFolderEntity
import com.newoether.agora.data.local.toFolder
import com.newoether.agora.model.ChatFolder
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Durable drawer-folder state, split from the conversation read/write surface. */
internal class ConversationFolderStore(private val chatDao: ChatDao) {
    fun observeFolders(): Flow<List<ChatFolder>> =
        chatDao.observeFolders().map { rows -> rows.map { it.toFolder() } }

    suspend fun getFolders(): List<ChatFolder> = chatDao.getFolders().map { it.toFolder() }

    suspend fun createFolder(name: String): String {
        val id = UUID.randomUUID().toString()
        chatDao.upsertFolder(ChatFolderEntity(id = id, name = name, createdAt = System.currentTimeMillis()))
        return id
    }

    suspend fun renameFolder(folderId: String, name: String): Boolean {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return false
        return chatDao.renameFolder(folderId, trimmed) == 1
    }

    suspend fun setFolderPinned(folderId: String, pinned: Boolean): Boolean {
        val now = System.currentTimeMillis()
        return chatDao.setFolderPinned(folderId, pinned, pinnedAt = if (pinned) now else 0L) == 1
    }

    /** [anchor] replaces the folder's recency position; null restores automatic ordering. */
    suspend fun setFolderPositionAnchor(folderId: String, anchor: Double?): Boolean =
        chatDao.setFolderPositionAnchor(folderId, anchor) == 1

    suspend fun applyPinnedOrder(
        chatKeys: List<Pair<String, Long>>,
        folderKeys: List<Pair<String, Double>>,
    ) = chatDao.applyPinnedOrder(chatKeys, folderKeys)

    suspend fun setConversationFolder(conversationId: String, folderId: String?): Boolean =
        chatDao.setConversationFolder(conversationId, folderId, System.currentTimeMillis()) == 1

    suspend fun getConversationIdsInFolder(folderId: String): List<String> =
        chatDao.getConversationIdsInFolder(folderId)

    /** Deletes the folder row. Chats are detached, or already deleted, by the caller. */
    suspend fun deleteFolderRow(folderId: String): Boolean = chatDao.deleteFolderRow(folderId) == 1

    /** Moves every chat out of a folder before the folder row disappears. */
    suspend fun detachConversationsFromFolder(folderId: String): Int =
        chatDao.detachConversationsFromFolder(folderId, System.currentTimeMillis())
}
