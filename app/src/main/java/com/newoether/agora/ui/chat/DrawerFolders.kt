package com.newoether.agora.ui.chat

import com.newoether.agora.model.ChatConversation
import com.newoether.agora.model.ChatFolder
import com.newoether.agora.model.ChatFolderGroup

/**
 * One top-level drawer row. Folders are interleaved with loose conversations: pinned entries come
 * first in pin order, then everything else by activity. A folder's activity is its newest chat
 * unless a manual drag stored a [ChatFolder.positionAnchor].
 */
internal sealed interface DrawerEntry {
    val key: String

    data class Section(override val key: String, val pinned: Boolean) : DrawerEntry

    data class FolderEntry(
        val group: ChatFolderGroup,
        val expanded: Boolean,
        val pinnedSection: Boolean,
    ) : DrawerEntry {
        override val key: String get() = "folder:${group.folder.id}"
    }

    data class ConversationEntry(val conversation: ChatConversation) : DrawerEntry {
        override val key: String get() = "conversation:${conversation.id}"
    }

    /** An expanded folder contributes one indented row per member chat. */
    data class FolderChatEntry(val conversation: ChatConversation) : DrawerEntry {
        override val key: String get() = "conversation:${conversation.id}"
    }
}

private data class DrawerSortEntry(
    val entry: DrawerEntry,
    val key: Double,
)

/** Stable keys for the drawer LazyColumn; also used by tests and scroll restoration. */
internal fun drawerEntryKeys(entries: List<DrawerEntry>): List<String> = entries.map { it.key }

internal fun ChatFolder.sortKey(newestActivityAt: Long): Double =
    positionAnchor ?: newestActivityAt.toDouble()

/** Pinned chats keep pin order; everything else follows the newest message. */
internal fun conversationOrder(a: ChatConversation, b: ChatConversation): Int {
    if (a.isPinned != b.isPinned) return if (a.isPinned) -1 else 1
    if (a.isPinned) {
        val byPin = b.pinnedAt.compareTo(a.pinnedAt)
        if (byPin != 0) return byPin
    }
    val byUpdated = b.lastUpdated.compareTo(a.lastUpdated)
    if (byUpdated != 0) return byUpdated
    return a.id.compareTo(b.id)
}

private val ConversationOrderComparator = Comparator<ChatConversation> { a, b ->
    conversationOrder(a, b)
}

private fun ChatConversation.drawerActivity(): Double = lastUpdated.toDouble()

/** Builds the interleaved drawer sequence from folders and their chats. */
internal fun buildDrawerEntries(
    folders: List<ChatFolder>,
    conversations: List<ChatConversation>,
    expandedFolderIds: Set<String>,
): List<DrawerEntry> {
    val knownFolders = folders.associateBy { it.id }
    val chatsByFolder = conversations
        .filter { it.folderId != null && it.folderId in knownFolders }
        .groupBy { requireNotNull(it.folderId) }
    val groups = folders.map { folder ->
        ChatFolderGroup(
            folder = folder,
            conversations = chatsByFolder[folder.id].orEmpty().sortedWith(ConversationOrderComparator),
        )
    }
    val loose = conversations
        .filter { it.folderId == null || it.folderId !in knownFolders }
        .sortedWith(ConversationOrderComparator)

    val pinned = buildList {
        groups.filter { it.folder.isPinned }.forEach { group ->
            val pinnedKey = if (group.folder.pinnedAt > 0L) {
                group.folder.pinnedAt
            } else {
                group.folder.createdAt
            }
            add(
                DrawerSortEntry(
                    entry = folderEntry(group, expandedFolderIds, pinnedSection = true),
                    key = group.folder.positionAnchor ?: pinnedKey.toDouble(),
                ),
            )
        }
        loose.filter { it.isPinned }.forEach { conversation ->
            val key = if (conversation.pinnedAt > 0L) conversation.pinnedAt else conversation.lastUpdated
            add(
                DrawerSortEntry(
                    entry = DrawerEntry.ConversationEntry(conversation),
                    key = key.toDouble(),
                ),
            )
        }
    }.sortedWith(compareByDescending<DrawerSortEntry> { it.key }.thenBy { it.entry.key })

    val ordinary = buildList {
        groups.filterNot { it.folder.isPinned }.forEach { group ->
            add(
                DrawerSortEntry(
                    entry = folderEntry(group, expandedFolderIds, pinnedSection = false),
                    key = group.folder.sortKey(group.newestActivityAt),
                ),
            )
        }
        loose.filterNot { it.isPinned }.forEach { conversation ->
            add(
                DrawerSortEntry(
                    entry = DrawerEntry.ConversationEntry(conversation),
                    key = conversation.drawerActivity(),
                ),
            )
        }
    }.sortedWith(compareByDescending<DrawerSortEntry> { it.key }.thenBy { it.entry.key })

    return buildList {
        if (pinned.isNotEmpty()) {
            add(DrawerEntry.Section(key = "section:pinned", pinned = true))
            pinned.flatMapTo(this) { flatten(it.entry) }
        }
        // Always present: it carries the "new folder" affordance.
        add(DrawerEntry.Section(key = "section:conversations", pinned = false))
        ordinary.flatMapTo(this) { flatten(it.entry) }
    }
}

private fun flatten(entry: DrawerEntry): List<DrawerEntry> = when (entry) {
    is DrawerEntry.FolderEntry ->
        if (entry.expanded) {
            listOf(entry) + entry.group.conversations.map { DrawerEntry.FolderChatEntry(it) }
        } else {
            listOf(entry)
        }

    else -> listOf(entry)
}

private fun folderEntry(
    group: ChatFolderGroup,
    expandedFolderIds: Set<String>,
    pinnedSection: Boolean,
): DrawerEntry.FolderEntry = DrawerEntry.FolderEntry(
    group = group,
    expanded = group.folder.id in expandedFolderIds,
    pinnedSection = pinnedSection,
)

/**
 * The anchor that drops [draggedFolderId] before/after [targetFolderId] among folders of the same
 * pinned section. Returns null when the move is not allowed, for example across the pin boundary.
 */
internal fun folderDropAnchor(
    entries: List<DrawerEntry>,
    draggedFolderId: String,
    targetFolderId: String,
    placeAfterTarget: Boolean,
): Double? {
    val folders = entries.filterIsInstance<DrawerEntry.FolderEntry>()
    val dragged = folders.firstOrNull { it.group.folder.id == draggedFolderId } ?: return null
    val target = folders.firstOrNull { it.group.folder.id == targetFolderId } ?: return null
    if (dragged.pinnedSection != target.pinnedSection) return null
    if (dragged.key == target.key) return null

    val siblings = folders
        .filter { it.pinnedSection == dragged.pinnedSection }
        .toMutableList()
        .apply { removeAll { it.key == dragged.key } }
    val targetIndex = siblings.indexOfFirst { it.key == target.key }
    if (targetIndex < 0) return null
    val insertIndex = (if (placeAfterTarget) targetIndex + 1 else targetIndex)
        .coerceIn(0, siblings.size)
    siblings.add(insertIndex, dragged)

    fun keyOf(entry: DrawerEntry.FolderEntry): Double {
        val folder = entry.group.folder
        return if (entry.pinnedSection) {
            folder.positionAnchor ?: (if (folder.pinnedAt > 0L) {
                folder.pinnedAt
            } else {
                folder.createdAt
            }).toDouble()
        } else {
            folder.sortKey(entry.group.newestActivityAt)
        }
    }

    val above = siblings.getOrNull(insertIndex - 1)?.let(::keyOf)
    val below = siblings.getOrNull(insertIndex + 1)?.let(::keyOf)
    return when {
        above == null && below == null -> null
        above == null -> requireNotNull(below) + 1.0
        below == null -> above - 1.0
        above > below -> (above + below) / 2.0
        else -> above + 0.5
    }
}
