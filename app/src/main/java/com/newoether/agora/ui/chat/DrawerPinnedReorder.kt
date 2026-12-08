package com.newoether.agora.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt

/** Which pinned sequence a reorder belongs to. */
internal sealed interface PinnedScope {
    data object TopLevel : PinnedScope
    data class InsideFolder(val folderId: String) : PinnedScope
}

/** Where the insertion line for a pinned reorder is drawn and which slot it addresses. */
internal data class DrawerInsertion(val index: Int, val y: Float)

/** A concrete repository action produced from the line currently shown under the pointer. */
internal sealed interface DrawerDropAction {
    /**
     * Rewrites the whole affected pinned sequence with spaced keys. Chats use [pinnedAt] and folders
     * use [positionAnchor]; assigning both from one descending sequence keeps mixed rows strictly
     * ordered and avoids Long truncation putting a chat on the wrong side of a folder.
     */
    data class PinnedOrder(
        val chatKeys: List<Pair<String, Long>>,
        val folderKeys: List<Pair<String, Double>>,
    ) : DrawerDropAction
}

/** Pinned rows are the only rows whose order is manual. */
internal fun DrawerEntry.isPinnedTopLevel(): Boolean = when (this) {
    is DrawerEntry.FolderEntry -> pinnedSection
    is DrawerEntry.ConversationEntry -> conversation.isPinned
    else -> false
}

/** The pinned sequence this row can be reordered in, or null when its order is recency-only. */
internal fun DrawerEntry.pinnedScope(): PinnedScope? = when (this) {
    is DrawerEntry.FolderEntry -> PinnedScope.TopLevel.takeIf { pinnedSection }
    is DrawerEntry.ConversationEntry -> PinnedScope.TopLevel.takeIf { conversation.isPinned }
    is DrawerEntry.FolderChatEntry -> {
        val folderId = conversation.folderId
        if (conversation.isPinned && folderId != null) {
            PinnedScope.InsideFolder(folderId)
        } else {
            null
        }
    }

    else -> null
}

private fun scopeEntries(entries: List<DrawerEntry>, scope: PinnedScope): List<DrawerEntry> =
    when (scope) {
        PinnedScope.TopLevel -> entries.filter { it.isPinnedTopLevel() }
        is PinnedScope.InsideFolder -> entries
            .filterIsInstance<DrawerEntry.FolderChatEntry>()
            .filter {
                it.conversation.folderId == scope.folderId && it.conversation.isPinned
            }
    }

/**
 * Resolves the slot between pinned rows of [scope] under the pointer, using the rows' real window
 * bounds. The gap that keeps the dragged row where it already is is not a "new place", so the line
 * is hidden there instead of promising a move that would do nothing.
 */
internal fun computePinnedInsertion(
    entries: List<DrawerEntry>,
    draggedKey: String,
    pointerY: Float,
    rowBounds: Map<String, Rect>,
    scope: PinnedScope,
): DrawerInsertion? {
    val items = scopeEntries(entries, scope)
    if (items.none { it.key == draggedKey }) return null
    val remaining = items.filter { it.key != draggedKey }
    if (remaining.isEmpty()) return null
    val bounds = remaining.mapNotNull { entry ->
        rowBounds[entry.key]?.let { entry.key to it }
    }.toMap()
    if (bounds.size != remaining.size) return null
    val firstTop = bounds.getValue(remaining.first().key).top
    val lastBottom = bounds.getValue(remaining.last().key).bottom
    val tolerance = 12f
    if (pointerY < firstTop - tolerance || pointerY > lastBottom + tolerance) return null
    var insert = 0
    for (entry in remaining) {
        val rect = bounds.getValue(entry.key)
        if (pointerY > rect.center.y) insert++
    }
    val currentIndex = items.indexOfFirst { it.key == draggedKey }
    if (insert == currentIndex) return null
    val lineY = if (insert < remaining.size) {
        bounds.getValue(remaining[insert].key).top
    } else {
        bounds.getValue(remaining.last().key).bottom
    }
    return DrawerInsertion(index = insert, y = lineY)
}

/**
 * Builds the write that lands the dragged row at [insertIndex]. All rows of the scope get fresh
 * spaced keys in one descending sequence; the dragged row is inserted at the requested slot. This
 * is what makes the drop land exactly at the line, regardless of whether the layout moved.
 */
internal fun pinnedOrderAction(
    entries: List<DrawerEntry>,
    draggedKey: String,
    insertIndex: Int,
    scope: PinnedScope,
): DrawerDropAction.PinnedOrder? {
    val items = scopeEntries(entries, scope)
    val dragged = items.firstOrNull { it.key == draggedKey } ?: return null
    val others = items.filter { it.key != draggedKey }
    val order = others.toMutableList().apply {
        add(insertIndex.coerceIn(0, size), dragged)
    }
    val step = 1_000_000.0
    val chatKeys = mutableListOf<Pair<String, Long>>()
    val folderKeys = mutableListOf<Pair<String, Double>>()
    order.forEachIndexed { index, entry ->
        val key = (order.size - index) * step
        when (entry) {
            is DrawerEntry.FolderEntry -> folderKeys += entry.group.folder.id to key
            is DrawerEntry.ConversationEntry -> chatKeys += entry.conversation.id to key.toLong()
            is DrawerEntry.FolderChatEntry -> chatKeys += entry.conversation.id to key.toLong()
            else -> Unit
        }
    }
    return DrawerDropAction.PinnedOrder(chatKeys = chatKeys, folderKeys = folderKeys)
}

/** A 2 dp line across the drawer at the pinned slot under the pointer. */
@Composable
internal fun PinnedInsertionLine(insertion: DrawerInsertion, drawerOrigin: Offset) {
    Box(
        modifier = Modifier
            .zIndex(5f)
            .offset { IntOffset(0, (insertion.y - drawerOrigin.y).roundToInt() - 1) }
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .height(2.dp)
            .background(MaterialTheme.colorScheme.primary, CircleShape),
    )
}
