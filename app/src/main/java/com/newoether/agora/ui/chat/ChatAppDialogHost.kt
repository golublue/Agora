package com.newoether.agora.ui.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.res.stringResource
import com.newoether.agora.R
import com.newoether.agora.data.CustomProviderConfig
import com.newoether.agora.data.replaceCustomProviderIdsForDisplay
import com.newoether.agora.ui.common.AgoraHaptics
import com.newoether.agora.viewmodel.ChatViewModel
import com.newoether.agora.viewmodel.createChatFolder
import com.newoether.agora.viewmodel.deleteChatFolder
import com.newoether.agora.viewmodel.renameChatFolder
import kotlinx.coroutines.launch

internal enum class ChatDeleteDialogPhase {
    CONFIRM,
    PENDING,
    FAILED,
}

@Stable
internal class ChatAppDialogState internal constructor(
    private val manualCompactVisibleState: MutableState<Boolean>,
) {
    var renameConversationId by mutableStateOf<String?>(null)
        private set
    var renameInitialName by mutableStateOf("")
        private set
    var deleteConversationId by mutableStateOf<String?>(null)
        private set
    var deleteConversationPhase by mutableStateOf(ChatDeleteDialogPhase.CONFIRM)
        private set
    var newFolderVisible by mutableStateOf(false)
        private set
    var renameFolderId by mutableStateOf<String?>(null)
        private set
    var renameFolderInitialName by mutableStateOf("")
        private set
    var deleteFolderId by mutableStateOf<String?>(null)
        private set
    var deleteFolderWithChats by mutableStateOf(false)
        private set
    var deleteFolderPending by mutableStateOf(false)
        private set
    var deleteFolderFailed by mutableStateOf(false)
        private set
    var promptVisible by mutableStateOf(false)
        private set
    var advancedVisible by mutableStateOf(false)
        private set
    var toolsVisible by mutableStateOf(false)
        private set
    val manualCompactVisible: Boolean
        get() = manualCompactVisibleState.value

    fun requestRename(conversationId: String, initialName: String) {
        renameConversationId = conversationId
        renameInitialName = initialName
    }

    fun dismissRename() {
        renameConversationId = null
    }

    fun requestDelete(conversationId: String) {
        if (deleteConversationPhase == ChatDeleteDialogPhase.PENDING) return
        deleteConversationId = conversationId
        deleteConversationPhase = ChatDeleteDialogPhase.CONFIRM
    }

    fun beginDelete(conversationId: String): Boolean {
        if (
            deleteConversationId != conversationId ||
            deleteConversationPhase == ChatDeleteDialogPhase.PENDING
        ) {
            return false
        }
        deleteConversationPhase = ChatDeleteDialogPhase.PENDING
        return true
    }

    fun isDeletePending(conversationId: String): Boolean =
        deleteConversationId == conversationId &&
            deleteConversationPhase == ChatDeleteDialogPhase.PENDING

    fun completeDelete(conversationId: String) {
        if (deleteConversationId != conversationId) return
        deleteConversationId = null
        deleteConversationPhase = ChatDeleteDialogPhase.CONFIRM
    }

    fun failDelete(conversationId: String) {
        if (deleteConversationId == conversationId) {
            deleteConversationPhase = ChatDeleteDialogPhase.FAILED
        }
    }

    fun dismissDelete() {
        if (deleteConversationPhase == ChatDeleteDialogPhase.PENDING) return
        deleteConversationId = null
        deleteConversationPhase = ChatDeleteDialogPhase.CONFIRM
    }

    // ── Folders ──────────────────────────────────────────────

    fun requestNewFolder() {
        newFolderVisible = true
    }

    fun dismissNewFolder() {
        newFolderVisible = false
    }

    fun requestRenameFolder(folderId: String, initialName: String) {
        renameFolderId = folderId
        renameFolderInitialName = initialName
    }

    fun dismissRenameFolder() {
        renameFolderId = null
    }

    fun requestDeleteFolder(folderId: String) {
        if (deleteFolderPending) return
        deleteFolderId = folderId
        deleteFolderWithChats = false
        deleteFolderFailed = false
    }

    fun updateDeleteFolderChats(value: Boolean) {
        if (deleteFolderPending) return
        deleteFolderWithChats = value
    }

    fun beginDeleteFolder(folderId: String): Boolean {
        if (deleteFolderId != folderId || deleteFolderPending) return false
        deleteFolderPending = true
        return true
    }

    fun completeDeleteFolder(folderId: String) {
        if (deleteFolderId != folderId) return
        deleteFolderId = null
        deleteFolderPending = false
        deleteFolderWithChats = false
    }

    fun failDeleteFolder(folderId: String) {
        if (deleteFolderId != folderId) return
        deleteFolderPending = false
        deleteFolderFailed = true
    }

    fun dismissDeleteFolder() {
        if (deleteFolderPending) return
        deleteFolderId = null
        deleteFolderWithChats = false
        deleteFolderFailed = false
    }

    fun showPrompt() {
        promptVisible = true
    }

    fun dismissPrompt() {
        promptVisible = false
    }

    fun showAdvanced() {
        advancedVisible = true
    }

    fun dismissAdvanced() {
        advancedVisible = false
    }

    fun showTools() {
        toolsVisible = true
    }

    fun dismissTools() {
        toolsVisible = false
    }

    fun showManualCompact() {
        manualCompactVisibleState.value = true
    }

    fun dismissManualCompact() {
        manualCompactVisibleState.value = false
    }
}

@Composable
internal fun rememberChatAppDialogState(
    manualCompactVisibleState: MutableState<Boolean>,
): ChatAppDialogState = remember(manualCompactVisibleState) {
    ChatAppDialogState(manualCompactVisibleState)
}

@Composable
internal fun ChatAppDialogHost(
    state: ChatAppDialogState,
    viewModel: ChatViewModel,
    haptics: AgoraHaptics,
    compactModel: String?,
    selectedModel: String,
    compactPrompt: String,
    compactRetainCount: Int,
    enabledModels: Set<String>,
    modelAliases: Map<String, String>,
    modelProviderNames: Map<String, Boolean>,
    customProviders: List<CustomProviderConfig>,
    isCompacting: Boolean,
    preserveContext: Boolean = false,
) {
    val promptEditorScope = rememberCoroutineScope()
    val currentConversationId by viewModel.currentConversationId.collectAsState()

    state.renameConversationId?.let { id ->
        ChatRenameDialog(
            initialName = state.renameInitialName,
            initialDisplayName = replaceCustomProviderIdsForDisplay(
                state.renameInitialName,
                customProviders,
            ),
            onSave = { newName ->
                viewModel.renameConversation(id, newName)
                state.dismissRename()
            },
            onDismiss = state::dismissRename,
        )
    }

    if (state.newFolderVisible) {
        ChatFolderNameDialog(
            title = stringResource(R.string.new_folder),
            initialName = stringResource(R.string.new_folder),
            selectAll = true,
            onSave = { name ->
                if (name.isNotBlank()) viewModel.createChatFolder(name)
                state.dismissNewFolder()
            },
            onDismiss = state::dismissNewFolder,
        )
    }

    state.renameFolderId?.let { id ->
        ChatFolderNameDialog(
            title = stringResource(R.string.rename_folder),
            initialName = state.renameFolderInitialName,
            onSave = { name ->
                viewModel.renameChatFolder(id, name)
                state.dismissRenameFolder()
            },
            onDismiss = state::dismissRenameFolder,
        )
    }

    state.deleteFolderId?.let { id ->
        ChatFolderDeleteDialog(
            pending = state.deleteFolderPending,
            failed = state.deleteFolderFailed,
            deleteChats = state.deleteFolderWithChats,
            onDeleteChatsChange = state::updateDeleteFolderChats,
            onConfirm = {
                if (state.beginDeleteFolder(id)) {
                    viewModel.deleteChatFolder(
                        id,
                        state.deleteFolderWithChats,
                    ) { deleted ->
                        if (deleted) {
                            state.completeDeleteFolder(id)
                        } else {
                            state.failDeleteFolder(id)
                        }
                    }
                }
            },
            onDismiss = state::dismissDeleteFolder,
        )
    }

    state.deleteConversationId?.let { id ->
        val deleteConversation = {
            val accepted = viewModel.deleteConversation(id) { deleted ->
                if (deleted) {
                    state.completeDelete(id)
                    haptics.destructiveConfirmed()
                } else {
                    state.failDelete(id)
                }
            }
            if (!accepted) state.failDelete(id)
        }
        ChatDeleteConfirmDialog(
            phase = state.deleteConversationPhase,
            onConfirm = {
                if (state.beginDelete(id)) {
                    promptEditorScope.launch {
                        // Keep the confirmation window blocking until the result arrives.
                        withFrameNanos { }
                        if (!state.isDeletePending(id)) return@launch
                        deleteConversation()
                    }
                }
            },
            onDismiss = state::dismissDelete,
        )
    }

    if (state.promptVisible) {
        ChatSystemPromptDialog(viewModel = viewModel, onDismiss = state::dismissPrompt)
    }

    if (state.advancedVisible) {
        ChatAdvancedSettingsDialog(viewModel = viewModel, onDismiss = state::dismissAdvanced)
    }

    if (state.toolsVisible) {
        ChatSessionToolsDialog(viewModel = viewModel, onDismiss = state::dismissTools)
    }

    if (state.manualCompactVisible) {
        ChatManualCompactDialog(
            initialModel = if (preserveContext) selectedModel else compactModel ?: selectedModel,
            initialPrompt = compactPrompt,
            initialRetainCount = compactRetainCount,
            enabledModels = enabledModels,
            modelAliases = modelAliases,
            modelProviderNames = modelProviderNames,
            customProviders = customProviders,
            isCompacting = isCompacting,
            preserveContext = preserveContext,
            onCompact = { model, prompt, retainCount ->
                state.dismissManualCompact()
                viewModel.compactUi.startManual(model, prompt, retainCount)
            },
            onDismiss = state::dismissManualCompact,
        )
    }
}
