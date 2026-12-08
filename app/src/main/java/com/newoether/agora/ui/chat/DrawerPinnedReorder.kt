package com.newoether.agora.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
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

/** A concrete repository action produced by releasing a drawer drag. */
internal sealed interface DrawerDropAction {
    data class MoveToFolder(val conversationId: String, val folderId: String) : DrawerDropAction
    data class PinnedChat(val conversationId: String, val pinnedAt: Long) : DrawerDropAction
    data class PinnedFolder(val folderId: String, val anchor: Double) : DrawerDropAction
}

/** Pinned rows are the only rows whose order is manual; children of a pinned folder are not. */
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

private fun DrawerEntry.pinnedOrderKey(): Double? = when (this) {
    is DrawerEntry.FolderEntry -> {
        val folder = group.folder
        folder.positionAnchor
            ?: (if (folder.pinnedAt > 0L) folder.pinnedAt else folder.createdAt).toDouble()
    }

    is DrawerEntry.ConversationEntry ->
        (if (conversation.pinnedAt > 0L) conversation.pinnedAt else conversation.lastUpdated).toDouble()

    is DrawerEntry.FolderChatEntry ->
        (if (conversation.pinnedAt > 0L) conversation.pinnedAt else conversation.lastUpdated).toDouble()

    else -> null
}

/** Sort key that puts [draggedKey] into [insertIndex] among the other rows of [scope]. */
internal fun pinnedReorderAnchor(
    entries: List<DrawerEntry>,
    draggedKey: String,
    insertIndex: Int,
    scope: PinnedScope,
): Double? {
    val keys = scopeEntries(entries, scope)
        .filter { it.key != draggedKey }
        .mapNotNull { it.pinnedOrderKey() }
    if (keys.isEmpty()) return null
    val index = insertIndex.coerceIn(0, keys.size)
    val above = keys.getOrNull(index - 1)
    val below = keys.getOrNull(index)
    return when {
        above == null && below == null -> null
        above == null -> below!! + 1.0
        below == null -> above - 1.0
        above > below -> (above + below) / 2.0
        else -> above + 0.5
    }
}

/** Pinned chats store their order as an epoch-millisecond key. */
internal fun pinnedChatTime(anchor: Double): Long = anchor.toLong().coerceAtLeast(1L)

/**
 * Resolves the slot between pinned rows of [scope] under the pointer. Every row of the scope must
 * be composed so the index is exact; otherwise the indicator is hidden instead of lying.
 */
internal fun computePinnedInsertion(
    entries: List<DrawerEntry>,
    draggedKey: String,
    pointerY: Float,
    listOriginY: Float,
    layoutInfo: LazyListLayoutInfo,
    actionRows: Int,
    scope: PinnedScope,
): DrawerInsertion? {
    val items = scopeEntries(entries, scope)
    if (items.none { it.key == draggedKey }) return null
    val remaining = items.filter { it.key != draggedKey }
    if (remaining.isEmpty()) return null
    val scopeKeys = items.mapTo(mutableSetOf()) { it.key }
    val bounds = layoutInfo.visibleItemsInfo.mapNotNull { info ->
        val entry = entries.getOrNull(info.index - actionRows) ?: return@mapNotNull null
        if (entry.key !in scopeKeys || entry.key == draggedKey) return@mapNotNull null
        val top = listOriginY + info.offset
        entry.key to (top to top + info.size)
    }.toMap()
    if (remaining.any { it.key !in bounds }) return null
    val firstTop = bounds.getValue(remaining.first().key).first
    val lastBottom = bounds.getValue(remaining.last().key).second
    val tolerance = 12f
    if (pointerY < firstTop - tolerance || pointerY > lastBottom + tolerance) return null
    var insert = 0
    for (entry in remaining) {
        val (top, bottom) = bounds.getValue(entry.key)
        if (pointerY > (top + bottom) / 2f) insert++
    }
    val lineY = if (insert < remaining.size) {
        bounds.getValue(remaining[insert].key).first
    } else {
        bounds.getValue(remaining.last().key).second
    }
    return DrawerInsertion(index = insert, y = lineY)
}

/** Maps a finished drag to the single write the drawer should perform. */
internal fun resolveDrawerDrop(
    drop: DrawerDrop,
    entries: List<DrawerEntry>,
    pointerY: Float,
    listOriginY: Float,
    layoutInfo: LazyListLayoutInfo,
    actionRows: Int,
): DrawerDropAction? {
    when (drop) {
        is DrawerDrop.Conversation -> {
            val folderId = drop.folderId
            if (folderId != null) {
                return DrawerDropAction.MoveToFolder(drop.conversationId, folderId)
            }
            val key = "conversation:${drop.conversationId}"
            val entry = entries.firstOrNull { it.key == key } ?: return null
            val scope = entry.pinnedScope() ?: return null
            val insertion = computePinnedInsertion(
                entries, key, pointerY, listOriginY, layoutInfo, actionRows, scope,
            ) ?: return null
            val anchor = pinnedReorderAnchor(entries, key, insertion.index, scope)
                ?: return null
            return DrawerDropAction.PinnedChat(drop.conversationId, pinnedChatTime(anchor))
        }

        is DrawerDrop.Folder -> {
            val key = "folder:${drop.folderId}"
            val entry = entries.firstOrNull { it.key == key } as? DrawerEntry.FolderEntry
                ?: return null
            if (!entry.pinnedSection) return null
            val insertion = computePinnedInsertion(
                entries, key, pointerY, listOriginY, layoutInfo, actionRows, PinnedScope.TopLevel,
            ) ?: return null
            val anchor = pinnedReorderAnchor(entries, key, insertion.index, PinnedScope.TopLevel)
                ?: return null
            return DrawerDropAction.PinnedFolder(drop.folderId, anchor)
        }
    }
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
