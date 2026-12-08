package com.newoether.agora.ui.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect

internal enum class DrawerDragKind { FOLDER, CONVERSATION }

/** Result of releasing a drawer drag; [DrawerDragState] resets when it is produced. */
internal sealed interface DrawerDrop {
    data class Conversation(val conversationId: String, val folderId: String?) : DrawerDrop

    data class Folder(
        val folderId: String,
        val targetFolderId: String?,
        val afterTarget: Boolean,
    ) : DrawerDrop
}

/**
 * Shared drag state for the drawer list. Rows publish their window bounds while dragging a
 * conversation so the pointer can be matched against a folder, and a folder drag resolves the
 * folder row under the pointer.
 */
@Stable
internal class DrawerDragState {
    var kind by mutableStateOf<DrawerDragKind?>(null)
        private set
    var draggedFolderId by mutableStateOf<String?>(null)
        private set
    var draggedConversationId by mutableStateOf<String?>(null)
        private set
    var label by mutableStateOf("")
        private set
    var pointer by mutableStateOf(Offset.Zero)
        private set
    var hoveredFolderId by mutableStateOf<String?>(null)
        private set
    var hoverAfterTarget by mutableStateOf(false)
        private set
    /** Last pinned-order write promised by the visible insertion line. */
    var pendingPinnedOrder by mutableStateOf<DrawerDropAction.PinnedOrder?>(null)
        private set
    /** Window bounds of composed folder rows; read only from drag handlers. */
    val folderBounds: MutableMap<String, Rect> = mutableMapOf()

    /** Window bounds of every composed drawer row, keyed like [DrawerEntry.key]. */
    val rowBounds: MutableMap<String, Rect> = mutableMapOf()

    val isDragging: Boolean
        get() = kind != null

    fun startConversation(conversationId: String, title: String, position: Offset) {
        pendingPinnedOrder = null
        kind = DrawerDragKind.CONVERSATION
        draggedConversationId = conversationId
        draggedFolderId = null
        label = title
        updatePointer(position)
    }

    fun startFolder(folderId: String, title: String, position: Offset) {
        pendingPinnedOrder = null
        kind = DrawerDragKind.FOLDER
        draggedFolderId = folderId
        draggedConversationId = null
        label = title
        updatePointer(position)
    }

    fun updatePendingPinnedOrder(order: DrawerDropAction.PinnedOrder?) {
        pendingPinnedOrder = order
    }

    fun clearPendingPinnedOrder() {
        pendingPinnedOrder = null
    }

    fun updatePointer(position: Offset) {
        pointer = position
        val hit = folderBounds.entries.firstOrNull { it.value.contains(position) }
        hoveredFolderId = hit?.key
        hoverAfterTarget = hit != null && position.y > hit.value.center.y
    }

    fun cancel() {
        kind = null
        draggedFolderId = null
        draggedConversationId = null
        hoveredFolderId = null
    }

    /** Consumes the current drag and returns what the pointer was over. */
    fun finish(): DrawerDrop? {
        val drop = when (kind) {
            DrawerDragKind.CONVERSATION -> draggedConversationId
                ?.let { conversationId ->
                    DrawerDrop.Conversation(conversationId, hoveredFolderId)
                }

            DrawerDragKind.FOLDER -> draggedFolderId
                ?.let { folderId ->
                    DrawerDrop.Folder(
                        folderId = folderId,
                        targetFolderId = hoveredFolderId,
                        afterTarget = hoverAfterTarget,
                    )
                }

            null -> null
        }
        cancel()
        return drop
    }
}

@Composable
internal fun rememberDrawerDragState(): DrawerDragState = remember { DrawerDragState() }
