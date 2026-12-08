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
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.material.icons.rounded.DragIndicator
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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.window.PopupProperties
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun DrawerConversationRow(
    conversation: ChatConversation,
    inFolder: Boolean,
    isSelected: Boolean,
    isGenerating: Boolean,
    interaction: InteractionKind?,
    customProviders: List<CustomProviderConfig>,
    isSwitching: Boolean,
    deleteEnabled: Boolean,
    dragState: DrawerDragState,
    onDragDrop: (DrawerDrop) -> Unit,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onGenerateTitle: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onRemoveFromFolder: () -> Unit,
) {
    val haptics = LocalAgoraHaptics.current
    val density = LocalDensity.current
    val visibleConversationTitle = replaceCustomProviderIdsForDisplay(
        conversation.title,
        customProviders,
    )
    val indicator = resolveDrawerConversationIndicator(
        isGenerating = isGenerating,
        isSelected = isSelected,
        hasUnreadGeneration = conversation.hasUnreadGeneration,
        interaction = interaction,
    )
    val menuEnabled = !isSwitching
    var showMenu by remember { mutableStateOf(false) }
    var handleVisible by remember { mutableStateOf(false) }
    var handleDragging by remember { mutableStateOf(false) }
    var handleOrigin by remember { mutableStateOf(Offset.Zero) }
    var pressOffset by remember { mutableStateOf(DpOffset.Zero) }
    var lastPosition by remember { mutableStateOf(Offset.Zero) }
    var rowOrigin by remember { mutableStateOf(Offset.Zero) }
    val selectionContainerColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            Color.Transparent
        },
        animationSpec = tween(durationMillis = 250),
        label = "drawerConversationSelectionContainer",
    )
    val selectionContentColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = tween(durationMillis = 250),
        label = "drawerConversationSelectionContent",
    )
    val selectionIndicatorColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.primary
        },
        animationSpec = tween(durationMillis = 250),
        label = "drawerConversationSelectionIndicator",
    )

    BackHandler(enabled = showMenu) { showMenu = false }
    LaunchedEffect(showMenu, handleVisible) {
        if (handleVisible && !showMenu && !handleDragging) {
            delay(1_500)
            if (!showMenu && !handleDragging) handleVisible = false
        }
    }

    DisposableEffect(conversation.id) {
        onDispose { dragState.rowBounds.remove("conversation:${conversation.id}") }
    }

    val rowContent: @Composable () -> Unit = {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .padding(vertical = 2.dp)
                .clip(CircleShape)
                .onGloballyPositioned { coords ->
                    rowOrigin = coords.positionInWindow()
                    dragState.rowBounds["conversation:${conversation.id}"] = Rect(
                        offset = rowOrigin,
                        size = Size(coords.size.width.toFloat(), coords.size.height.toFloat()),
                    )
                }
                .pointerInput(showMenu) {
                    if (!showMenu) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(
                                    PointerEventPass.Initial,
                                )
                                lastPosition = event.changes.first().position
                            }
                        }
                    }
                }
                .combinedClickable(
                    enabled = !isSwitching && !handleVisible,
                    hapticFeedbackEnabled = false,
                    onClick = onClick,
                    onLongClick = {
                        haptics.longPress()
                        pressOffset = with(density) {
                            DpOffset(
                                lastPosition.x.toDp().coerceIn(96.dp, 200.dp),
                                lastPosition.y.toDp() - 28.dp,
                            )
                        }
                        showMenu = true
                        handleVisible = true
                    },
                ),
            color = selectionContainerColor,
            shape = CircleShape,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = if (inFolder) 28.dp else 16.dp, end = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (handleVisible) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .onGloballyPositioned { handleOrigin = it.positionInWindow() }
                            .pointerInput(conversation.id) {
                                detectDragGestures(
                                    onDragStart = { local ->
                                        handleDragging = true
                                        showMenu = false
                                        dragState.startConversation(
                                            conversationId = conversation.id,
                                            title = visibleConversationTitle,
                                            position = handleOrigin + local,
                                        )
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        dragState.updatePointer(handleOrigin + change.position)
                                    },
                                    onDragEnd = {
                                        handleDragging = false
                                        handleVisible = false
                                        dragState.finish()?.let(onDragDrop)
                                    },
                                    onDragCancel = {
                                        handleDragging = false
                                        handleVisible = false
                                        dragState.cancel()
                                        dragState.clearPendingPinnedOrder()
                                    },
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.DragIndicator,
                            contentDescription = null,
                            tint = selectionIndicatorColor,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Crossfade(
                    targetState = visibleConversationTitle,
                    animationSpec = tween(
                        durationMillis = 200,
                        easing = FastOutSlowInEasing,
                    ),
                    modifier = Modifier.weight(1f),
                    label = "DrawerConversationTitleCrossfade",
                ) { title ->
                    Text(
                        text = title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyLarge,
                        color = selectionContentColor,
                    )
                }
                if (conversation.isPinned) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        Icons.Rounded.PushPin,
                        contentDescription = null,
                        tint = selectionContentColor.copy(alpha = 0.3f),
                        modifier = Modifier.size(14.dp),
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier.size(18.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    DrawerStatus(indicator, selectionIndicatorColor)
                }
            }
        }

        AgoraDropdownMenu(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = 16.dp,
            expanded = showMenu,
            onDismissRequest = { showMenu = false },
            offset = pressOffset,
            properties = PopupProperties(focusable = false),
        ) {
            AgoraDropdownMenuItem(
                text = {
                    Text(
                        stringResource(
                            if (conversation.isPinned) {
                                R.string.unpin_conversation
                            } else {
                                R.string.pin_conversation
                            },
                        ),
                    )
                },
                leadingIcon = {
                    Icon(
                        if (conversation.isPinned) Icons.Outlined.PushPin
                        else Icons.Rounded.PushPin,
                        contentDescription = null,
                    )
                },
                enabled = menuEnabled,
                onClick = {
                    showMenu = false
                    onTogglePin()
                },
            )
            AgoraDropdownMenuItem(
                text = {
                    Text(stringResource(R.string.generate_title))
                },
                leadingIcon = {
                    Icon(
                        Icons.Rounded.Refresh,
                        contentDescription = null,
                    )
                },
                enabled = menuEnabled,
                onClick = {
                    showMenu = false
                    onGenerateTitle()
                },
            )
            AgoraDropdownMenuItem(
                text = { Text(stringResource(R.string.rename)) },
                leadingIcon = {
                    Icon(
                        Icons.Rounded.Edit,
                        contentDescription = null,
                    )
                },
                enabled = menuEnabled,
                onClick = {
                    showMenu = false
                    onRename()
                },
            )
            if (inFolder) {
                AgoraDropdownMenuItem(
                    text = { Text(stringResource(R.string.remove_from_folder)) },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.Folder,
                            contentDescription = null,
                        )
                    },
                    enabled = menuEnabled,
                    onClick = {
                        showMenu = false
                        onRemoveFromFolder()
                    },
                )
            }
            AgoraDropdownMenuItem(
                text = {
                    Text(
                        stringResource(R.string.delete),
                        color = if (deleteEnabled) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.error.copy(
                                alpha = 0.5f,
                            )
                        },
                    )
                },
                leadingIcon = {
                    Icon(
                        Icons.Rounded.Delete,
                        contentDescription = null,
                        tint = if (deleteEnabled) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.error.copy(
                                alpha = 0.5f,
                            )
                        },
                    )
                },
                enabled = deleteEnabled,
                onClick = {
                    showMenu = false
                    onDelete()
                },
            )
        }
    }

    if (inFolder) {
        SwipeToRemoveFromFolder(
            enabled = !isSwitching,
            onRemove = onRemoveFromFolder,
        ) {
            rowContent()
        }
    } else {
        rowContent()
    }
}
