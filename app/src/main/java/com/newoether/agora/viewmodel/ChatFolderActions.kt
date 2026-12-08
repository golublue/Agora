package com.newoether.agora.viewmodel

/**
 * Drawer-folder commands. They live outside [ChatViewModel]'s file to keep that file inside the
 * handwritten-source line budget; the view model still owns the folder flow and client identity.
 */

internal fun ChatViewModel.createChatFolder(name: String, onCreated: (String) -> Unit = {}) =
    chatRuntime.conversationLifecycle.createFolder(name, onCreated)

internal fun ChatViewModel.renameChatFolder(folderId: String, name: String) =
    chatRuntime.conversationLifecycle.renameFolder(folderId, name)

internal fun ChatViewModel.setChatFolderPinned(folderId: String, pinned: Boolean) =
    chatRuntime.conversationLifecycle.setFolderPinned(folderId, pinned)

/** [anchor] is a manual drawer position; null returns the folder to newest-chat ordering. */
internal fun ChatViewModel.moveChatFolder(folderId: String, anchor: Double?) =
    chatRuntime.conversationLifecycle.moveFolder(folderId, anchor)

internal fun ChatViewModel.moveConversationToFolder(conversationId: String, folderId: String?) =
    chatRuntime.conversationLifecycle.moveConversationToFolder(conversationId, folderId)

internal fun ChatViewModel.removeConversationFromFolder(conversationId: String) =
    chatRuntime.conversationLifecycle.moveConversationToFolder(conversationId, null)

internal fun ChatViewModel.deleteChatFolder(
    folderId: String,
    deleteChats: Boolean,
    onResult: (Boolean) -> Unit = {},
) = chatRuntime.conversationLifecycle.deleteFolder(phoneClient, folderId, deleteChats, onResult)

internal fun ChatViewModel.applyPinnedOrder(
    chatKeys: List<Pair<String, Long>>,
    folderKeys: List<Pair<String, Double>>,
) = chatRuntime.conversationLifecycle.applyPinnedOrder(chatKeys, folderKeys)

internal fun ChatViewModel.movePinnedChat(conversationId: String, pinnedAt: Long) =
    chatRuntime.conversationLifecycle.movePinnedChat(conversationId, pinnedAt)
