package com.newoether.agora.model

import androidx.compose.runtime.Immutable

/**
 * A user-created group of conversations shown in the drawer next to loose chats.
 *
 * Ordering is deliberately not a stored index: the drawer sorts pinned entries by [pinnedAt] and
 * everything else by activity, where a folder's activity is its newest chat. A manual drag writes
 * [positionAnchor], which then replaces that computed activity for the folder; clearing the anchor
 * returns the folder to the automatic newest-chat order.
 */
@Immutable
data class ChatFolder(
    val id: String,
    val name: String,
    val isPinned: Boolean = false,
    /** When the folder was pinned; drives the position inside the pinned section. */
    val pinnedAt: Long = 0L,
    /** Manual drawer position; null = follow the newest chat's recency. */
    val positionAnchor: Double? = null,
    val createdAt: Long = 0L,
)

/** A folder together with its chats, as assembled for one drawer pass. */
@Immutable
data class ChatFolderGroup(
    val folder: ChatFolder,
    val conversations: List<ChatConversation>,
) {
    /** Newest activity in the folder, used for recency placement and as the empty-folder fallback. */
    val newestActivityAt: Long
        get() = conversations.maxOfOrNull { it.lastUpdated } ?: folder.createdAt
}
