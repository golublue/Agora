package com.newoether.agora.ui.chat

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import com.newoether.agora.data.CustomProviderConfig
import com.newoether.agora.ui.chat.interaction.InteractionKind
import com.newoether.agora.ui.components.AgoraDropdownMenu
import com.newoether.agora.ui.components.AgoraDropdownMenuItem
import com.newoether.agora.ui.motion.MotionAwareCircularProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.newoether.agora.R
import com.newoether.agora.model.ChatConversation
import com.newoether.agora.model.ChatFolder
import com.newoether.agora.model.ChatFolderGroup
import com.newoether.agora.data.replaceCustomProviderIdsForDisplay
import com.newoether.agora.ui.chat.search.DrawerSearchBar
import com.newoether.agora.ui.chat.search.SearchResultItem
import com.newoether.agora.ui.chat.search.rememberDrawerSearchState
import com.newoether.agora.ui.components.clearFocusOnTap
import com.newoether.agora.ui.common.LocalAgoraHaptics
import com.newoether.agora.ui.motion.LocalAgoraMotionPolicy
import com.newoether.agora.ui.theme.ChatType
import com.newoether.agora.util.verticalEdgeFade
import com.newoether.agora.viewmodel.ChatViewModel
import com.newoether.agora.viewmodel.applyPinnedOrder
import com.newoether.agora.viewmodel.moveConversationToFolder
import com.newoether.agora.viewmodel.removeConversationFromFolder
import com.newoether.agora.viewmodel.setChatFolderPinned
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

internal val DrawerEdgeFadeTolerance = 2.dp

/** Tonal elevation of the drawer sheet; the header gradient starts from the same colour. */
private val DrawerTonalElevation = 1.dp

/** 12 dp above the bar, then the 56 dp search bar itself. */
private val DrawerHeaderTopPadding = 12.dp
private val DrawerHeaderBarHeight = 56.dp
private val DrawerHeaderContentTop = DrawerHeaderTopPadding + DrawerHeaderBarHeight

/** How far the gradient fades the list once the list has scrolled away from its top. */
private val DrawerHeaderFadeHeight = 40.dp

/** How far the floating header paints; the list scrolls under it and fades out inside it. */
private val DrawerHeaderScrimHeight = DrawerHeaderContentTop + DrawerHeaderFadeHeight

/** 8 dp of breathing room below the bar before the first row. */
private val DrawerListTopInset = DrawerHeaderBarHeight + 8.dp

/** Tasks / Remote / New Chat own the first list row, so every list index moves by this much. */
private const val DrawerActionRows = 1

internal fun isDrawerListAtTop(
    firstVisibleItemIndex: Int,
    firstVisibleItemScrollOffsetPx: Int,
    tolerancePx: Int,
): Boolean =
    firstVisibleItemIndex == 0 &&
        firstVisibleItemScrollOffsetPx <= tolerancePx.coerceAtLeast(0)

internal fun isDrawerListAtBottom(
    totalItemsCount: Int,
    lastVisibleItemIndex: Int?,
    lastVisibleItemEndOffsetPx: Int?,
    viewportEndOffsetPx: Int,
    tolerancePx: Int,
): Boolean {
    if (totalItemsCount == 0) return true
    return lastVisibleItemIndex == totalItemsCount - 1 &&
        lastVisibleItemEndOffsetPx != null &&
        lastVisibleItemEndOffsetPx <= viewportEndOffsetPx + tolerancePx.coerceAtLeast(0)
}

/**
 * The conversation navigation drawer: search box, new-chat button, conversation list with
 * per-item context menu, and the settings button. Reads its own flows from [viewModel];
 * shared host state (drawer slide progress, settings-button position, dialog requests) is
 * written back through callbacks so [ChatApp] keeps owning it.
 *
 * Folder rows and loose conversations share one list: pinned entries first in pin order, then
 * folders and chats interleaved by activity. A folder's activity is its newest chat unless a
 * manual drag stored an anchor.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
internal fun ChatDrawerContent(
    viewModel: ChatViewModel,
    drawerWidth: Dp,
    scope: CoroutineScope,
    inputFocusRequester: FocusRequester,
    drawerVisible: Boolean,
    onRequestClose: suspend () -> Unit,
    onSettingsButtonTop: (Float) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTasks: () -> Unit,
    onOpenRemote: () -> Unit,
    onRequestRename: (String, String) -> Unit,
    onRequestDelete: (String) -> Unit,
    onRequestNewFolder: () -> Unit,
    onRequestRenameFolder: (String, String) -> Unit,
    onRequestDeleteFolder: (String) -> Unit,
) {
    val motionPolicy = LocalAgoraMotionPolicy.current
    val focusManager = LocalFocusManager.current
    val density = LocalDensity.current
    val windowHeightPx = LocalWindowInfo.current.containerSize.height.toFloat()

    val conversationList by viewModel.conversations.collectAsState()
    val conversations = conversationList.orEmpty()
    val folderList by viewModel.folders.collectAsState()
    val folders = folderList.orEmpty()
    var expandedFolderIds by remember { mutableStateOf(emptySet<String>()) }
    var lastRevealedConversationId by remember { mutableStateOf<String?>(null) }
    val entries = remember(folders, conversations, expandedFolderIds) {
        buildDrawerEntries(folders, conversations, expandedFolderIds)
    }
    val entryKeys = remember(entries) { drawerEntryKeys(entries) }
    val conversationsByKey = remember(conversations) {
        conversations.associateBy { "conversation:${it.id}" }
    }
    val isConversationListLoading = conversationList == null
    val currentConversationId by viewModel.currentConversationId.collectAsState()
    val selectedConversation by viewModel.currentConversation.collectAsState()
    val drawerConversationId = selectedConversation?.takeIf { it.id == currentConversationId }
        ?.parentConversationId ?: currentConversationId
    val isSwitching by viewModel.isSwitching.collectAsState()
    val generatingConversationIds by viewModel.generatingConversationIds.collectAsState()
    val drawerInteractions by viewModel.drawerInteractions.collectAsState()
    val customProviders by viewModel.settings.customProviders.collectAsState()
    val search = rememberDrawerSearchState(viewModel)
    val dragState = rememberDrawerDragState()
    var drawerOrigin by remember { mutableStateOf(Offset.Zero) }

    // Reveal a folder only when the open conversation changes, never on every list emission:
    // otherwise a manual collapse would immediately re-open.
    LaunchedEffect(drawerConversationId, folders, conversations) {
        val conversationId = drawerConversationId ?: return@LaunchedEffect
        if (conversationId == lastRevealedConversationId) return@LaunchedEffect
        val folderId = conversations.firstOrNull { it.id == conversationId }?.folderId
            ?: return@LaunchedEffect
        lastRevealedConversationId = conversationId
        if (folderId in folders.map { it.id } && folderId !in expandedFolderIds) {
            expandedFolderIds = expandedFolderIds + folderId
        }
    }

    // What the sheet actually paints: surface raised by its tonal elevation. The header gradient uses
    // the same value, so its solid end matches the list background without changing the drawer tone.
    val drawerSurface = MaterialTheme.colorScheme.surfaceColorAtElevation(DrawerTonalElevation)

    ModalDrawerSheet(
        drawerShape = RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp),
        drawerContainerColor = MaterialTheme.colorScheme.surface,
        drawerTonalElevation = DrawerTonalElevation,
        modifier = Modifier
            .width(drawerWidth)
            .graphicsLayer {
                clip = true
            }
    ) {
        val conversationListState = rememberLazyListState()
        fun finishDrop(drop: DrawerDrop) {
            when (drop) {
                is DrawerDrop.Conversation -> {
                    val folderId = drop.folderId
                    if (folderId != null) {
                        viewModel.moveConversationToFolder(drop.conversationId, folderId)
                    } else {
                        dragState.pendingPinnedOrder?.let { order ->
                            viewModel.applyPinnedOrder(order.chatKeys, order.folderKeys)
                        }
                    }
                }

                is DrawerDrop.Folder -> {
                    dragState.pendingPinnedOrder?.let { order ->
                        viewModel.applyPinnedOrder(order.chatKeys, order.folderKeys)
                    }
                }
            }
            dragState.clearPendingPinnedOrder()
        }
        val searchListState = rememberLazyListState()
        val activeListState = if (search.isActive) searchListState else conversationListState
        val edgeFadeTolerancePx = with(density) { DrawerEdgeFadeTolerance.roundToPx() }
        val latestEntries by rememberUpdatedState(entries)
        val latestMotionPolicy by rememberUpdatedState(motionPolicy)
        val submittingConversationIds by viewModel.conversationComposerSubmission
            .activeOwnerIds
            .collectAsState()
        LaunchedEffect(viewModel, conversationListState) {
            viewModel.firstMessageCommitted.collect { conversationId ->
                if (viewModel.currentConversationId.value != conversationId) return@collect
                val key = "conversation:$conversationId"
                val entryIndex = snapshotFlow {
                    val currentEntries = latestEntries
                    val index = currentEntries.indexOfFirst { it.key == key }
                    val ready = index >= 0 &&
                        conversationListState.layoutInfo.totalItemsCount ==
                            currentEntries.size + DrawerActionRows
                    if (ready) index else -1
                }.first { it >= 0 }
                if (viewModel.currentConversationId.value != conversationId) return@collect
                if (latestMotionPolicy.allowProgrammaticScrollMotion) {
                    conversationListState.animateScrollToItem(entryIndex + DrawerActionRows)
                } else {
                    conversationListState.scrollToItem(entryIndex + DrawerActionRows)
                }
            }
        }
        val requestPinScroll = rememberDrawerPinScroll(
            listState = conversationListState,
            conversations = conversations,
            itemCount = entries.size + DrawerActionRows,
            searchActive = search.isActive,
        )
        val draggedKey = dragState.draggedConversationId?.let { "conversation:$it" }
            ?: dragState.draggedFolderId?.let { "folder:$it" }
        val conversationOverFolder =
            dragState.draggedConversationId != null && dragState.hoveredFolderId != null
        val draggedScope = draggedKey
            ?.let { key -> entries.firstOrNull { it.key == key } }
            ?.pinnedScope()
        val pinnedInsertion = if (
            dragState.isDragging && !conversationOverFolder && !search.isActive &&
            draggedKey != null && draggedScope != null
        ) {
            computePinnedInsertion(
                entries = entries,
                draggedKey = draggedKey,
                pointerY = dragState.pointer.y,
                rowBounds = dragState.rowBounds,
                scope = draggedScope,
            )
        } else {
            null
        }
        val pinnedOrder = if (pinnedInsertion != null && draggedKey != null && draggedScope != null) {
            pinnedOrderAction(entries, draggedKey, pinnedInsertion.index, draggedScope)
        } else {
            null
        }
        SideEffect { dragState.updatePendingPinnedOrder(pinnedOrder) }
        SideEffect {
            val firstVisibleIndex = conversationListState.firstVisibleItemIndex
            val firstVisibleConversationId = conversationListState.layoutInfo.visibleItemsInfo
                .firstOrNull { it.index == firstVisibleIndex }
                ?.key
                ?.toString()
            val indexedConversationId = entryKeys.getOrNull(firstVisibleIndex - DrawerActionRows)
            if (
                !search.isActive &&
                conversationListState.layoutInfo.totalItemsCount == entries.size + DrawerActionRows &&
                firstVisibleConversationId != null &&
                indexedConversationId != null &&
                indexedConversationId != firstVisibleConversationId &&
                firstVisibleConversationId in entryKeys
            ) {
                conversationListState.requestScrollToItem(
                    firstVisibleIndex,
                    conversationListState.firstVisibleItemScrollOffset,
                )
            }
        }
        val atTop by remember(activeListState, edgeFadeTolerancePx) {
            derivedStateOf {
                isDrawerListAtTop(
                    firstVisibleItemIndex = activeListState.firstVisibleItemIndex,
                    firstVisibleItemScrollOffsetPx =
                        activeListState.firstVisibleItemScrollOffset,
                    tolerancePx = edgeFadeTolerancePx,
                )
            }
        }
        val atBottom by remember(activeListState, edgeFadeTolerancePx) {
            derivedStateOf {
                val layoutInfo = activeListState.layoutInfo
                val lastVisibleItem = layoutInfo.visibleItemsInfo.maxByOrNull { it.index }
                isDrawerListAtBottom(
                    totalItemsCount = layoutInfo.totalItemsCount,
                    lastVisibleItemIndex = lastVisibleItem?.index,
                    lastVisibleItemEndOffsetPx = lastVisibleItem?.let { it.offset + it.size },
                    viewportEndOffsetPx = layoutInfo.viewportEndOffset,
                    tolerancePx = edgeFadeTolerancePx,
                )
            }
        }
        val stw by animateFloatAsState(if (atTop) 0f else 1f, tween(200))
        val sbw by animateFloatAsState(if (atBottom) 0f else 1f, tween(200))
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .imePadding()
                .onGloballyPositioned { drawerOrigin = it.positionInWindow() }
        ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = DrawerHeaderTopPadding,
                    bottom = 20.dp,
                )
                .clearFocusOnTap()
        ) {
            Crossfade(
                targetState = search.results.takeIf { search.isActive }
                    ?.filter { "conversation:${it.first.conversationId}" in conversationsByKey },
                animationSpec = tween(180),
                label = "DrawerConversationContentTransition",
                modifier = Modifier.weight(1f),
            ) { targetResults ->
                if (targetResults == null) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Box(modifier = Modifier.weight(1f)) {
                            androidx.compose.animation.AnimatedVisibility(
                                visible = !isConversationListLoading,
                                modifier = Modifier.fillMaxSize(),
                                enter = fadeIn(tween(180)),
                                exit = fadeOut(tween(180)),
                            ) {
                                LazyColumn(
                                    state = conversationListState,
                                    contentPadding = PaddingValues(top = DrawerListTopInset),
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalEdgeFade(
                                            edgeFadeDp = 40f,
                                            topWeight = stw,
                                            bottomWeight = sbw,
                                        ),
                                ) {
                                    item(key = "drawer:actions", contentType = "actions") {
                                        DrawerPrimaryActions(
                                            isSwitching = isSwitching,
                                            onTasks = {
                                                focusManager.clearFocus()
                                                onOpenTasks()
                                                scope.launch { onRequestClose() }
                                            },
                                            onRemote = {
                                                focusManager.clearFocus()
                                                onOpenRemote()
                                                scope.launch { onRequestClose() }
                                            },
                                            onNewChat = {
                                                if (!isSwitching) {
                                                    viewModel.createNewChat()
                                                    scope.launch {
                                                        onRequestClose()
                                                        inputFocusRequester.requestFocus()
                                                    }
                                                }
                                            },
                                        )
                                    }
                                    items(
                                        entries,
                                        key = { it.key },
                                        contentType = { entry ->
                                            when (entry) {
                                                is DrawerEntry.Section -> "section"
                                                is DrawerEntry.FolderEntry -> "folder"
                                                is DrawerEntry.ConversationEntry -> "conversation"
                                                is DrawerEntry.FolderChatEntry -> "folder-conversation"
                                            }
                                        },
                                    ) { entry ->
                                        when (entry) {
                                            is DrawerEntry.Section -> DrawerSectionHeader(
                                                pinned = entry.pinned,
                                                onAddFolder = {
                                                    focusManager.clearFocus()
                                                    onRequestNewFolder()
                                                },
                                            )

                                            is DrawerEntry.FolderEntry -> {
                                                val folder = entry.group.folder
                                                Box(
                                                    modifier = Modifier.animateItem(
                                                        fadeInSpec = null,
                                                        placementSpec = if (
                                                            motionPolicy.allowSpatialTransitions
                                                        ) {
                                                            tween(400)
                                                        } else {
                                                            null
                                                        },
                                                        fadeOutSpec = tween(180),
                                                    ),
                                                ) {
                                                    DrawerFolderRow(
                                                        group = entry.group,
                                                        expanded = entry.expanded,
                                                        dragState = dragState,
                                                        onDragDrop = ::finishDrop,
                                                        onToggleExpand = {
                                                            expandedFolderIds =
                                                                if (entry.expanded) {
                                                                    expandedFolderIds - folder.id
                                                                } else {
                                                                    expandedFolderIds + folder.id
                                                                }
                                                        },
                                                        onTogglePin = {
                                                            viewModel.setChatFolderPinned(
                                                                folder.id, !folder.isPinned,
                                                            )
                                                        },
                                                        onRename = {
                                                            onRequestRenameFolder(folder.id, folder.name)
                                                        },
                                                        onDelete = {
                                                            onRequestDeleteFolder(folder.id)
                                                        },
                                                    )
                                                }
                                            }

                                            is DrawerEntry.FolderChatEntry -> {
                                                val conversation = entry.conversation
                                                Box(
                                                    modifier = Modifier.animateItem(
                                                        fadeInSpec = null,
                                                        placementSpec = if (
                                                            motionPolicy.allowSpatialTransitions
                                                        ) {
                                                            tween(400)
                                                        } else {
                                                            null
                                                        },
                                                        fadeOutSpec = tween(180),
                                                    ),
                                                ) {
                                                    DrawerConversationRow(
                                                        conversation = conversation,
                                                        inFolder = true,
                                                        isSelected = conversation.id == drawerConversationId,
                                                        isGenerating = conversation.id in generatingConversationIds,
                                                        interaction = drawerInteractions.drawerInteraction(conversation.id),
                                                        customProviders = customProviders,
                                                        isSwitching = isSwitching,
                                                        deleteEnabled = !isSwitching &&
                                                            conversation.id !in submittingConversationIds,
                                                        dragState = dragState,
                                                        onDragDrop = ::finishDrop,
                                                        onClick = {
                                                            if (conversation.id != drawerConversationId) {
                                                                viewModel.selectConversation(conversation.id)
                                                            }
                                                            scope.launch { onRequestClose() }
                                                        },
                                                        onTogglePin = {
                                                            // A chat inside a folder reorders inside that folder; nothing moves out.
                                                            viewModel.setConversationPinned(
                                                                conversation.id, !conversation.isPinned,
                                                            )
                                                        },
                                                        onGenerateTitle = {
                                                            viewModel.generateTitle(conversation.id)
                                                        },
                                                        onRename = {
                                                            onRequestRename(
                                                                conversation.id,
                                                                conversation.title,
                                                            )
                                                        },
                                                        onDelete = {
                                                            onRequestDelete(conversation.id)
                                                        },
                                                        onRemoveFromFolder = {
                                                            viewModel.removeConversationFromFolder(
                                                                conversation.id,
                                                            )
                                                        },
                                                    )
                                                }
                                            }

                                            is DrawerEntry.ConversationEntry -> {
                                                val conversation = entry.conversation
                                                Box(
                                                    modifier = Modifier.animateItem(
                                                        fadeInSpec = null,
                                                        placementSpec = if (
                                                            motionPolicy.allowSpatialTransitions
                                                        ) {
                                                            tween(400)
                                                        } else {
                                                            null
                                                        },
                                                        fadeOutSpec = tween(180),
                                                    ),
                                                ) {
                                                    DrawerConversationRow(
                                                        conversation = conversation,
                                                        inFolder = false,
                                                        isSelected = conversation.id == drawerConversationId,
                                                        isGenerating = conversation.id in generatingConversationIds,
                                                        interaction = drawerInteractions.drawerInteraction(conversation.id),
                                                        customProviders = customProviders,
                                                        isSwitching = isSwitching,
                                                        deleteEnabled = !isSwitching &&
                                                            conversation.id !in submittingConversationIds,
                                                        dragState = dragState,
                                                        onDragDrop = ::finishDrop,
                                                        onClick = {
                                                            if (conversation.id != drawerConversationId) {
                                                                viewModel.selectConversation(conversation.id)
                                                            }
                                                            scope.launch { onRequestClose() }
                                                        },
                                                        onTogglePin = {
                                                            if (!conversation.isPinned) {
                                                                requestPinScroll(conversation.id)
                                                            }
                                                            viewModel.setConversationPinned(
                                                                conversation.id, !conversation.isPinned,
                                                            )
                                                        },
                                                        onGenerateTitle = {
                                                            viewModel.generateTitle(conversation.id)
                                                        },
                                                        onRename = {
                                                            onRequestRename(
                                                                conversation.id,
                                                                conversation.title,
                                                            )
                                                        },
                                                        onDelete = {
                                                            onRequestDelete(conversation.id)
                                                        },
                                                        onRemoveFromFolder = {},
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            androidx.compose.animation.AnimatedVisibility(
                                visible = isConversationListLoading,
                                modifier = Modifier.fillMaxSize(),
                                enter = fadeIn(tween(180)),
                                exit = fadeOut(tween(180)),
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(36.dp),
                                        strokeWidth = 4.dp,
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (targetResults.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.TopCenter,
                            ) {
                                Text(
                                    stringResource(R.string.search_no_results),
                                    modifier = Modifier.padding(vertical = 24.dp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        } else {
                            val grouped = targetResults.groupBy { it.first.conversationId }
                            val titleMap = conversations.associate { it.id to it.title }
                            LazyColumn(
                                state = searchListState,
                                contentPadding = PaddingValues(top = DrawerListTopInset),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalEdgeFade(
                                        edgeFadeDp = 40f,
                                        topWeight = stw,
                                        bottomWeight = sbw,
                                    ),
                            ) {
                                items(
                                    grouped.entries.toList(),
                                    key = { "search:${it.key}" },
                                ) { (convId, entries) ->
                                    val bestScore = entries.maxOfOrNull { it.second } ?: 0f
                                    Box(modifier = Modifier.fillMaxWidth()) {
                                        SearchResultItem(
                                            title = titleMap[convId]
                                                ?: stringResource(R.string.unknown),
                                            messages = entries.map { it.first },
                                            score = bestScore,
                                            query = search.query,
                                            customProviders = customProviders,
                                            onClick = {
                                                if (convId != drawerConversationId) viewModel.selectConversation(convId)
                                                scope.launch {
                                                    onRequestClose()
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))

            FilledTonalButton(
                onClick = {
                    focusManager.clearFocus()
                    onOpenSettings()
                    scope.launch { onRequestClose() }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .onGloballyPositioned { coords ->
                        val buttonTopPx = coords.positionInWindow().y
                        onSettingsButtonTop((windowHeightPx - buttonTopPx) / density.density)
                    },
                shape = CircleShape
            ) {
                Icon(Icons.Rounded.Settings, null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.settings), style = ChatType.drawerButton)
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(DrawerHeaderScrimHeight)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(DrawerHeaderContentTop)
                    .background(drawerSurface)
            ) {
                Spacer(modifier = Modifier.height(DrawerHeaderTopPadding))
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    DrawerSearchBar(
                        query = search.query,
                        onQueryChange = { search.query = it },
                        searching = search.isSearching,
                        drawerVisible = drawerVisible,
                    )
                }
            }
            // Only once the content has scrolled up under the bar does the fade band appear.
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(DrawerHeaderFadeHeight)
                    .background(
                        Brush.verticalGradient(
                            0f to drawerSurface.copy(alpha = stw),
                            1f to drawerSurface.copy(alpha = 0f),
                        )
                    )
            )
        }
        // Ghost of the row being dragged; follows the pointer inside the sheet.
        if (dragState.isDragging) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .zIndex(4f)
                    .offset {
                        IntOffset(
                            (dragState.pointer.x - drawerOrigin.x).roundToInt() - 16.dp.roundToPx(),
                            (dragState.pointer.y - drawerOrigin.y).roundToInt() - 22.dp.roundToPx(),
                        )
                    },
            ) {
                Text(
                    text = dragState.label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
        pinnedInsertion?.takeIf { pinnedOrder != null }?.let { PinnedInsertionLine(it, drawerOrigin) }
        }
    }
}
