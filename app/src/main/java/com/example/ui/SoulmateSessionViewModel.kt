package com.example.ui

import kotlinx.coroutines.flow.Flow
import com.example.data.FriendshipStatus

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ActiveMediaViewerPayload
import com.example.data.AttachmentBatchValidator
import com.example.data.ChatMessage
import com.example.data.ChatRoom
import com.example.data.MediaAttachmentKind
import com.example.data.MessageType
import com.example.data.PendingMediaAttachment
import com.example.data.SoulmateRepository
import com.example.data.TypingStatus
import com.example.data.UserPresence
import com.example.data.UserProfile
import com.example.data.unwrapFirestoreError
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class HomeActionState(
    val selectedChatId: String? = null,
    val isSubmitting: Boolean = false,
    val bannerMessage: String? = null,
    val isBannerError: Boolean = false,
    val showMediaPreview: Boolean = false,
    val activeCropAttachmentId: String? = null,
    val previewViewOnce: Boolean = false,
    val activeViewer: ActiveMediaViewerPayload? = null,
    val isOpeningMedia: Boolean = false,
    val activeLiveLocationMessageId: String? = null,
)

class SoulmateSessionViewModel(
    private val repository: SoulmateRepository,
    private val currentUserId: String,
) : ViewModel() {

    private val _selectedChatId = MutableStateFlow<String?>(null)
    private val _actionState = MutableStateFlow(HomeActionState())
    val actionState: StateFlow<HomeActionState> = _actionState.asStateFlow()

    private val _pendingMedia = MutableStateFlow<List<PendingMediaAttachment>>(emptyList())
    val pendingMedia: StateFlow<List<PendingMediaAttachment>> = _pendingMedia.asStateFlow()

    private val inFlightReadReceipts = mutableMapOf<String, MutableSet<String>>()
    private val lastDeliveredSyncMs = mutableMapOf<String, Long>()
    private var typingIdleJob: Job? = null
    private var lastTypingSent = false
    private var lastTypingHeartbeatMs = 0L
    private var activeTypingRoom: ChatRoom? = null
    private var activeTypingSenderName: String = ""

    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val rootError = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing profile", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load your Soulmate profile."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    val chatsState: StateFlow<UiState<List<ChatRoom>>> = repository.observeChats(currentUserId)
        .map<List<ChatRoom>, UiState<List<ChatRoom>>> { UiState.Success(it) }
        .catch { error ->
            val rootError = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing chats", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load conversations."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val messagesState: StateFlow<UiState<List<ChatMessage>>> = _selectedChatId
        .flatMapLatest { chatId ->
            if (chatId.isNullOrBlank()) {
                flowOf<UiState<List<ChatMessage>>>(UiState.Success(emptyList()))
            } else {
                repository.observeMessages(chatId, currentUserId)
                    .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
                    .catch { error ->
                        val rootError = unwrapFirestoreError(error)
                        Log.w(TAG, "Error observing messages", rootError)
                        emit(UiState.Error(rootError.localizedMessage ?: "Failed to load messages."))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    private val selectedPeerUid: StateFlow<String?> = combine(_selectedChatId, chatsState) { chatId, state ->
        val rooms = (state as? UiState.Success)?.data.orEmpty()
        val room = rooms.firstOrNull { it.id == chatId }
        room?.memberUids?.firstOrNull { it != currentUserId }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = null,
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val peerPresence: StateFlow<UserPresence?> = selectedPeerUid
        .flatMapLatest { peerUid ->
            if (peerUid.isNullOrBlank()) flowOf(null)
            else repository.observePresence(peerUid)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null,
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val isPeerBlocked: StateFlow<Boolean> = selectedPeerUid
        .flatMapLatest { peerUid ->
            if (peerUid.isNullOrBlank()) flowOf(false)
            else repository.observeBlockedStatus(peerUid)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = false,
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val typingUsers: StateFlow<List<TypingStatus>> = _selectedChatId
        .flatMapLatest { chatId ->
            if (chatId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeTypingUsers(chatId, currentUserId)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList(),
        )

    init {
        // Real-time read & delivery acknowledgement while viewing an active chat room
        viewModelScope.launch {
            combine(_selectedChatId, messagesState, isPeerBlocked) { chatId, state, blocked ->
                Triple(chatId, state, blocked)
            }.collect { (chatId, state, blocked) ->
                if (chatId.isNullOrBlank() || blocked) return@collect
                val messages = (state as? UiState.Success)?.data ?: return@collect
                val unreadIncomingIds = messages.filter { msg ->
                    msg.id.isNotBlank() &&
                        msg.chatId == chatId &&
                        msg.senderId != currentUserId &&
                        (currentUserId !in msg.readBy || currentUserId !in msg.deliveredTo)
                }.map { it.id }

                val trackedSet = inFlightReadReceipts.getOrPut(chatId) { mutableSetOf() }
                val idsToMark = unreadIncomingIds.filter { it !in trackedSet }
                if (idsToMark.isNotEmpty()) {
                    trackedSet.addAll(idsToMark)
                    repository.markMessagesRead(chatId, idsToMark).onFailure {
                        trackedSet.removeAll(idsToMark.toSet())
                    }
                }
            }
        }

        // Real-time delivery acknowledgement for incoming messages on dashboard chat list
        viewModelScope.launch {
            chatsState.collect { state ->
                val rooms = (state as? UiState.Success)?.data ?: return@collect
                val activeChatId = _selectedChatId.value
                rooms.forEach { room ->
                    if (room.id.isNotBlank() && room.memberUids.size > 1 && room.id != activeChatId) {
                        val updatedMs = room.updatedAt?.toDate()?.time ?: 0L
                        val prevMs = lastDeliveredSyncMs[room.id] ?: -1L
                        if (updatedMs > prevMs) {
                            lastDeliveredSyncMs[room.id] = updatedMs
                            launch {
                                repository.markChatIncomingDelivered(room.id)
                            }
                        }
                    }
                }
            }
        }
    }

    fun setOwnPresence(isOnline: Boolean) {
        viewModelScope.launch {
            repository.updateOwnPresence(isOnline)
        }
        if (!isOnline) {
            stopActiveTypingIfAny()
        }
    }

    fun selectChat(chatId: String?) {
        if (_selectedChatId.value != chatId) {
            stopActiveTypingIfAny()
        }
        _selectedChatId.value = chatId
        _pendingMedia.value = emptyList()
        _actionState.update {
            it.copy(
                selectedChatId = chatId,
                showMediaPreview = false,
                activeCropAttachmentId = null,
                previewViewOnce = false,
                activeViewer = null,
            )
        }
    }

    fun onDraftChanged(chatRoom: ChatRoom, senderProfile: UserProfile, draft: String) {
        if (chatRoom.id.isBlank() || chatRoom.memberUids.size <= 1 || isPeerBlocked.value) {
            return
        }
        val senderName = senderProfile.name.ifBlank { senderProfile.username }.ifBlank { "Soulmate User" }
        typingIdleJob?.cancel()

        if (draft.isEmpty()) {
            clearTypingStatus(chatRoom.id, chatRoom.memberUids, senderName)
            return
        }

        val now = System.currentTimeMillis()
        val switchingRoom = activeTypingRoom?.id != chatRoom.id
        if (switchingRoom) {
            stopActiveTypingIfAny()
        }
        activeTypingRoom = chatRoom
        activeTypingSenderName = senderName

        if (!lastTypingSent || switchingRoom || (now - lastTypingHeartbeatMs) >= TYPING_HEARTBEAT_INTERVAL_MS) {
            lastTypingSent = true
            lastTypingHeartbeatMs = now
            viewModelScope.launch {
                repository.updateTypingStatus(
                    chatId = chatRoom.id,
                    memberUids = chatRoom.memberUids,
                    senderName = senderName,
                    isTyping = true,
                )
            }
        }

        typingIdleJob = viewModelScope.launch {
            delay(TYPING_IDLE_TIMEOUT_MS)
            clearTypingStatus(chatRoom.id, chatRoom.memberUids, senderName)
        }
    }

    fun clearTypingStatus(chatId: String, memberUids: List<String>, senderName: String) {
        typingIdleJob?.cancel()
        typingIdleJob = null
        val shouldNotify = lastTypingSent || activeTypingRoom?.id == chatId
        lastTypingSent = false
        lastTypingHeartbeatMs = 0L
        if (activeTypingRoom?.id == chatId) {
            activeTypingRoom = null
        }
        if (shouldNotify && chatId.isNotBlank()) {
            viewModelScope.launch {
                repository.updateTypingStatus(
                    chatId = chatId,
                    memberUids = memberUids,
                    senderName = senderName,
                    isTyping = false,
                )
            }
        }
    }

    private fun stopActiveTypingIfAny() {
        val room = activeTypingRoom ?: return
        val name = activeTypingSenderName
        clearTypingStatus(room.id, room.memberUids, name)
    }

    override fun onCleared() {
        typingIdleJob?.cancel()
        super.onCleared()
    }

    fun clearBanner() {
        _actionState.update { it.copy(bannerMessage = null, isBannerError = false) }
    }

    fun showErrorBanner(message: String) {
        _actionState.update {
            it.copy(bannerMessage = message, isBannerError = true)
        }
    }

    fun setPendingMedia(items: List<PendingMediaAttachment>) {
        val capped = items.take(AttachmentBatchValidator.MAX_BATCH_SIZE)
        _pendingMedia.value = capped
        if (items.size > AttachmentBatchValidator.MAX_BATCH_SIZE) {
            showErrorBanner("Maximum ${AttachmentBatchValidator.MAX_BATCH_SIZE} items allowed per send.")
        }
    }

    fun appendPendingMedia(items: List<PendingMediaAttachment>) {
        val existing = _pendingMedia.value
        val remaining = (AttachmentBatchValidator.MAX_BATCH_SIZE - existing.size).coerceAtLeast(0)
        if (remaining == 0) {
            showErrorBanner("Maximum ${AttachmentBatchValidator.MAX_BATCH_SIZE} items allowed per send.")
            return
        }
        val accepted = items.take(remaining)
        _pendingMedia.value = existing + accepted
        if (items.size > remaining) {
            showErrorBanner("Only $remaining more items could be added (25 max).")
        }
    }

    fun removePendingMedia(idsToRemove: Set<String>) {
        val next = _pendingMedia.value.filterNot { it.id in idsToRemove }
        _pendingMedia.value = next
        if (next.isEmpty()) {
            _actionState.update {
                it.copy(
                    showMediaPreview = false,
                    activeCropAttachmentId = null,
                    previewViewOnce = false,
                )
            }
        }
    }

    fun clearPendingMedia() {
        _pendingMedia.value = emptyList()
        _actionState.update {
            it.copy(
                showMediaPreview = false,
                activeCropAttachmentId = null,
                previewViewOnce = false,
            )
        }
    }

    fun openMediaPreview() {
        if (_pendingMedia.value.isNotEmpty()) {
            _actionState.update { it.copy(showMediaPreview = true, activeCropAttachmentId = null) }
        }
    }

    fun closeMediaPreview() {
        _actionState.update { it.copy(showMediaPreview = false, activeCropAttachmentId = null) }
    }

    fun openImageCrop(attachmentId: String) {
        _actionState.update { it.copy(activeCropAttachmentId = attachmentId) }
    }

    fun closeImageCrop() {
        _actionState.update { it.copy(activeCropAttachmentId = null) }
    }

    fun applyCroppedImage(attachmentId: String, croppedUri: Uri, croppedSizeBytes: Long) {
        _pendingMedia.update { list ->
            list.map { item ->
                if (item.id == attachmentId) {
                    item.copy(
                        uri = croppedUri,
                        mimeType = "image/jpeg",
                        fileSizeBytes = croppedSizeBytes,
                    )
                } else {
                    item
                }
            }
        }
        _actionState.update { it.copy(activeCropAttachmentId = null) }
    }

    fun togglePreviewViewOnce() {
        _actionState.update { it.copy(previewViewOnce = !it.previewViewOnce) }
    }

    fun sendPendingMediaBatch(
        context: Context,
        chatRoom: ChatRoom,
        onSent: () -> Unit,
    ) {
        val items = _pendingMedia.value
        val viewOnce = _actionState.value.previewViewOnce
        AttachmentBatchValidator.validateBatchCount(
            count = items.size,
            viewOnce = viewOnce,
            types = items.map { it.mediaType },
        )?.let { err ->
            showErrorBanner(err)
            return
        }

        viewModelScope.launch {
            _actionState.update { it.copy(isSubmitting = true, bannerMessage = null) }
            repository.uploadAndSendAttachmentBatch(
                context = context,
                chatRoom = chatRoom,
                items = items,
                viewOnce = viewOnce,
            ).fold(
                onSuccess = {
                    _pendingMedia.value = emptyList()
                    _actionState.update {
                        it.copy(
                            isSubmitting = false,
                            showMediaPreview = false,
                            activeCropAttachmentId = null,
                            previewViewOnce = false,
                        )
                    }
                    onSent()
                },
                onFailure = { err ->
                    _actionState.update {
                        it.copy(
                            isSubmitting = false,
                            bannerMessage = err.localizedMessage ?: "Failed to send attachments.",
                            isBannerError = true,
                        )
                    }
                },
            )
        }
    }

    fun sendDirectAttachmentBatch(
        context: Context,
        chatRoom: ChatRoom,
        items: List<PendingMediaAttachment>,
        onSent: () -> Unit = {},
    ) {
        AttachmentBatchValidator.validateBatchCount(
            count = items.size,
            viewOnce = false,
            types = items.map { it.mediaType },
        )?.let { err ->
            showErrorBanner(err)
            return
        }

        viewModelScope.launch {
            _actionState.update { it.copy(isSubmitting = true, bannerMessage = null) }
            repository.uploadAndSendAttachmentBatch(
                context = context,
                chatRoom = chatRoom,
                items = items,
                viewOnce = false,
            ).fold(
                onSuccess = {
                    _actionState.update { it.copy(isSubmitting = false) }
                    onSent()
                },
                onFailure = { err ->
                    _actionState.update {
                        it.copy(
                            isSubmitting = false,
                            bannerMessage = err.localizedMessage ?: "Failed to send file.",
                            isBannerError = true,
                        )
                    }
                },
            )
        }
    }

    fun openMediaViewer(message: ChatMessage) {
        val isMine = message.senderId == currentUserId
        if (message.viewOnce) {
            if (message.viewOnceOpened) {
                showErrorBanner("This view-once media has already been opened and removed.")
                return
            }
            viewModelScope.launch {
                _actionState.update { it.copy(isOpeningMedia = true, bannerMessage = null) }
                repository.openViewOnceMedia(message.chatId, message.id).fold(
                    onSuccess = { opened ->
                        _actionState.update {
                            it.copy(
                                isOpeningMedia = false,
                                activeViewer = ActiveMediaViewerPayload(
                                    chatId = opened.chatId,
                                    messageId = opened.messageId,
                                    mediaUrl = opened.mediaUrl,
                                    messageType = opened.messageType,
                                    fileName = opened.fileName,
                                    mimeType = opened.mimeType,
                                    senderName = message.senderName,
                                    isMine = isMine,
                                    isViewOnce = true,
                                ),
                            )
                        }
                    },
                    onFailure = { err ->
                        _actionState.update {
                            it.copy(
                                isOpeningMedia = false,
                                bannerMessage = err.localizedMessage ?: "View-once media unavailable.",
                                isBannerError = true,
                            )
                        }
                    },
                )
            }
        } else {
            val url = message.mediaUrl?.takeIf { it.isNotBlank() } ?: return
            _actionState.update {
                it.copy(
                    activeViewer = ActiveMediaViewerPayload(
                        chatId = message.chatId,
                        messageId = message.id,
                        mediaUrl = url,
                        messageType = message.messageType,
                        fileName = message.fileName ?: "soulmate_media",
                        mimeType = message.mimeType ?: if (message.resolvedType == MessageType.VIDEO) "video/mp4" else "image/jpeg",
                        senderName = message.senderName,
                        isMine = isMine,
                        isViewOnce = false,
                    ),
                )
            }
        }
    }

    fun closeMediaViewer() {
        val currentViewer = _actionState.value.activeViewer
        _actionState.update { it.copy(activeViewer = null) }
        if (currentViewer != null && currentViewer.isViewOnce) {
            viewModelScope.launch {
                repository.finalizeViewOnceCleanup(currentViewer.chatId, currentViewer.messageId)
            }
        }
    }

    fun forwardViewerMedia(targetChatId: String, onForwarded: () -> Unit) {
        val viewer = _actionState.value.activeViewer ?: return
        if (viewer.isViewOnce) {
            showErrorBanner("View-once media cannot be forwarded.")
            return
        }
        viewModelScope.launch {
            _actionState.update { it.copy(isSubmitting = true, bannerMessage = null) }
            repository.forwardMessage(
                sourceChatId = viewer.chatId,
                sourceMessageId = viewer.messageId,
                targetChatId = targetChatId,
            ).fold(
                onSuccess = {
                    _actionState.update {
                        it.copy(
                            isSubmitting = false,
                            bannerMessage = "Media forwarded",
                            isBannerError = false,
                        )
                    }
                    onForwarded()
                },
                onFailure = { err ->
                    _actionState.update {
                        it.copy(
                            isSubmitting = false,
                            bannerMessage = err.localizedMessage ?: "Could not forward media.",
                            isBannerError = true,
                        )
                    }
                },
            )
        }
    }

    fun sendLocation(
        chatRoom: ChatRoom,
        senderProfile: UserProfile,
        latitude: Double,
        longitude: Double,
        locationAddress: String?,
        isLive: Boolean,
        durationMinutes: Int,
        onSent: (String) -> Unit,
    ) {
        viewModelScope.launch {
            _actionState.update { it.copy(isSubmitting = true, bannerMessage = null) }
            repository.sendLocationMessage(
                chatRoom = chatRoom,
                senderProfile = senderProfile,
                latitude = latitude,
                longitude = longitude,
                locationAddress = locationAddress,
                isLive = isLive,
                durationMinutes = durationMinutes,
            ).fold(
                onSuccess = { messageId ->
                    _actionState.update {
                        it.copy(
                            isSubmitting = false,
                            activeLiveLocationMessageId = if (isLive) messageId else it.activeLiveLocationMessageId,
                        )
                    }
                    onSent(messageId)
                },
                onFailure = { err ->
                    _actionState.update {
                        it.copy(
                            isSubmitting = false,
                            bannerMessage = err.localizedMessage ?: "Failed to share location.",
                            isBannerError = true,
                        )
                    }
                },
            )
        }
    }

    fun updateLiveLocation(
        chatId: String,
        messageId: String,
        latitude: Double,
        longitude: Double,
        locationAddress: String?,
    ) {
        viewModelScope.launch {
            repository.updateLiveLocationCoordinates(chatId, messageId, latitude, longitude, locationAddress)
        }
    }

    fun stopLiveLocation(chatId: String, messageId: String) {
        viewModelScope.launch {
            repository.stopLiveLocation(chatId, messageId).onSuccess {
                _actionState.update {
                    if (it.activeLiveLocationMessageId == messageId) {
                        it.copy(activeLiveLocationMessageId = null)
                    } else {
                        it
                    }
                }
            }
        }
    }

    fun clearChat(chatId: String) {
        viewModelScope.launch {
            _actionState.update { it.copy(isSubmitting = true, bannerMessage = null) }
            repository.clearChatMessages(chatId).fold(
                onSuccess = {
                    _actionState.update {
                        it.copy(
                            isSubmitting = false,
                            bannerMessage = "Chat cleared",
                            isBannerError = false,
                        )
                    }
                },
                onFailure = { err ->
                    _actionState.update {
                        it.copy(
                            isSubmitting = false,
                            bannerMessage = err.localizedMessage ?: "Could not clear chat.",
                            isBannerError = true,
                        )
                    }
                },
            )
        }
    }

    fun deleteChat(chatId: String, onDeleted: () -> Unit) {
        viewModelScope.launch {
            _actionState.update { it.copy(isSubmitting = true, bannerMessage = null) }
            repository.deleteChatRoom(chatId).fold(
                onSuccess = {
                    _selectedChatId.value = null
                    _actionState.update {
                        it.copy(
                            isSubmitting = false,
                            selectedChatId = null,
                            bannerMessage = "Chat deleted",
                            isBannerError = false,
                        )
                    }
                    onDeleted()
                },
                onFailure = { err ->
                    _actionState.update {
                        it.copy(
                            isSubmitting = false,
                            bannerMessage = err.localizedMessage ?: "Could not delete chat.",
                            isBannerError = true,
                        )
                    }
                },
            )
        }
    }

    fun reportUser(targetUid: String, chatId: String, reason: String, details: String, onReported: () -> Unit) {
        viewModelScope.launch {
            _actionState.update { it.copy(isSubmitting = true, bannerMessage = null) }
            repository.reportUser(targetUid, chatId, reason, details).fold(
                onSuccess = {
                    _actionState.update {
                        it.copy(
                            isSubmitting = false,
                            bannerMessage = "Report submitted",
                            isBannerError = false,
                        )
                    }
                    onReported()
                },
                onFailure = { err ->
                    _actionState.update {
                        it.copy(
                            isSubmitting = false,
                            bannerMessage = err.localizedMessage ?: "Could not submit report.",
                            isBannerError = true,
                        )
                    }
                },
            )
        }
    }

    fun toggleBlockUser(targetUid: String, chatId: String, currentlyBlocked: Boolean) {
        viewModelScope.launch {
            _actionState.update { it.copy(isSubmitting = true, bannerMessage = null) }
            val result = if (currentlyBlocked) {
                repository.unblockUser(targetUid)
            } else {
                repository.blockUser(targetUid, chatId)
            }
            result.fold(
                onSuccess = {
                    _actionState.update {
                        it.copy(
                            isSubmitting = false,
                            bannerMessage = if (currentlyBlocked) "User unblocked" else "User blocked",
                            isBannerError = false,
                        )
                    }
                },
                onFailure = { err ->
                    _actionState.update {
                        it.copy(
                            isSubmitting = false,
                            bannerMessage = err.localizedMessage ?: "Action failed.",
                            isBannerError = true,
                        )
                    }
                },
            )
        }
    }

    fun startDirectChat(usernameInput: String, profile: UserProfile, onOpened: (String) -> Unit) {
        viewModelScope.launch {
            _actionState.update { it.copy(isSubmitting = true, bannerMessage = null) }
            repository.startDirectChatByUsername(usernameInput, profile).fold(
                onSuccess = { chatId ->
                    _actionState.update {
                        it.copy(
                            isSubmitting = false,
                            selectedChatId = chatId,
                            bannerMessage = null,
                        )
                    }
                    _selectedChatId.value = chatId
                    onOpened(chatId)
                },
                onFailure = { error ->
                    _actionState.update {
                        it.copy(
                            isSubmitting = false,
                            bannerMessage = error.localizedMessage ?: "Could not start chat.",
                            isBannerError = true,
                        )
                    }
                },
            )
        }
    }

    fun createChannel(title: String, profile: UserProfile, onCreated: (String) -> Unit) {
        viewModelScope.launch {
            _actionState.update { it.copy(isSubmitting = true, bannerMessage = null) }
            repository.createPersonalChannel(title, profile).fold(
                onSuccess = { chatId ->
                    _actionState.update {
                        it.copy(
                            isSubmitting = false,
                            selectedChatId = chatId,
                            bannerMessage = "Channel created",
                            isBannerError = false,
                        )
                    }
                    _selectedChatId.value = chatId
                    onCreated(chatId)
                },
                onFailure = { error ->
                    _actionState.update {
                        it.copy(
                            isSubmitting = false,
                            bannerMessage = error.localizedMessage ?: "Could not create channel.",
                            isBannerError = true,
                        )
                    }
                },
            )
        }
    }

    fun sendMessage(chatRoom: ChatRoom, senderProfile: UserProfile, text: String, onSent: () -> Unit) {
        if (text.isBlank()) return
        if (isPeerBlocked.value) {
            showErrorBanner("Unblock this user before sending messages.")
            return
        }
        val senderName = senderProfile.name.ifBlank { senderProfile.username }.ifBlank { "Soulmate User" }
        clearTypingStatus(chatRoom.id, chatRoom.memberUids, senderName)
        viewModelScope.launch {
            _actionState.update { it.copy(isSubmitting = true, bannerMessage = null) }
            repository.sendMessage(chatRoom, senderProfile, text).fold(
                onSuccess = {
                    _actionState.update { it.copy(isSubmitting = false) }
                    onSent()
                },
                onFailure = { error ->
                    _actionState.update {
                        it.copy(
                            isSubmitting = false,
                            bannerMessage = error.localizedMessage ?: "Failed to send message.",
                            isBannerError = true,
                        )
                    }
                },
            )
        }
    }

    fun deleteMessage(chatId: String, messageId: String) {
        viewModelScope.launch {
            repository.deleteMessage(chatId, messageId).onFailure { error ->
                _actionState.update {
                    it.copy(
                        bannerMessage = error.localizedMessage ?: "Could not delete message.",
                        isBannerError = true,
                    )
                }
            }
        }
    }

    fun updateProfile(name: String, bio: String?, onUpdated: () -> Unit) {
        viewModelScope.launch {
            _actionState.update { it.copy(isSubmitting = true, bannerMessage = null) }
            repository.updateProfile(name, bio).fold(
                onSuccess = {
                    _actionState.update {
                        it.copy(
                            isSubmitting = false,
                            bannerMessage = "Profile updated",
                            isBannerError = false,
                        )
                    }
                    onUpdated()
                },
                onFailure = { error ->
                    _actionState.update {
                        it.copy(
                            isSubmitting = false,
                            bannerMessage = error.localizedMessage ?: "Failed to update profile.",
                            isBannerError = true,
                        )
                    }
                },
            )
        }
    }

    fun updateName(name: String, onUpdated: () -> Unit) = runProfileUpdate(
        action = { repository.updateName(name) },
        successMessage = "Name updated",
        fallbackError = "Failed to update name.",
        onUpdated = onUpdated,
    )

    fun updateBio(bio: String, onUpdated: () -> Unit) = runProfileUpdate(
        action = { repository.updateBio(bio) },
        successMessage = "Bio updated",
        fallbackError = "Failed to update bio.",
        onUpdated = onUpdated,
    )

    fun updateGender(gender: String, onUpdated: () -> Unit) = runProfileUpdate(
        action = { repository.updateGender(gender) },
        successMessage = "Gender updated",
        fallbackError = "Failed to update gender.",
        onUpdated = onUpdated,
    )

    fun updateDateOfBirth(dateOfBirth: String, onUpdated: () -> Unit) = runProfileUpdate(
        action = { repository.updateDateOfBirth(dateOfBirth).map {} },
        successMessage = "Date of birth updated",
        fallbackError = "Failed to update date of birth.",
        onUpdated = onUpdated,
    )

    fun updateUsername(username: String, onUpdated: () -> Unit) = runProfileUpdate(
        action = { repository.updateUsername(username).map {} },
        successMessage = "Username updated",
        fallbackError = "Failed to update username.",
        onUpdated = onUpdated,
    )

    fun updatePhotoUrl(photoDataUrl: String, onUpdated: () -> Unit = {}) = runProfileUpdate(
        action = { repository.updatePhotoUrl(photoDataUrl) },
        successMessage = "Profile photo updated",
        fallbackError = "Failed to update profile photo.",
        onUpdated = onUpdated,
    )

    fun refreshVerificationStatus(onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            _actionState.update { it.copy(isSubmitting = true, bannerMessage = null) }
            repository.refreshVerificationStatus().fold(
                onSuccess = { verified ->
                    _actionState.update {
                        it.copy(
                            isSubmitting = false,
                            bannerMessage = if (verified) "Account is verified" else "Verification pending",
                            isBannerError = !verified,
                        )
                    }
                    onResult(verified)
                },
                onFailure = { error ->
                    _actionState.update {
                        it.copy(
                            isSubmitting = false,
                            bannerMessage = error.localizedMessage ?: "Unable to verify status right now.",
                            isBannerError = true,
                        )
                    }
                },
            )
        }
    }

    private fun runProfileUpdate(
        action: suspend () -> Result<Unit>,
        successMessage: String,
        fallbackError: String,
        onUpdated: () -> Unit,
    ) {
        viewModelScope.launch {
            _actionState.update { it.copy(isSubmitting = true, bannerMessage = null) }
            action().fold(
                onSuccess = {
                    _actionState.update {
                        it.copy(
                            isSubmitting = false,
                            bannerMessage = successMessage,
                            isBannerError = false,
                        )
                    }
                    onUpdated()
                },
                onFailure = { error ->
                    _actionState.update {
                        it.copy(
                            isSubmitting = false,
                            bannerMessage = error.localizedMessage ?: fallbackError,
                            isBannerError = true,
                        )
                    }
                },
            )
        }
    }

    fun observeUserProfile(targetUserId: String): Flow<UserProfile?> = repository.observeUserProfile(targetUserId)
    fun observeFriendshipStatus(currentUid: String, targetUid: String): Flow<FriendshipStatus> = repository.observeFriendshipStatus(currentUid, targetUid)
    fun observeFriendCount(targetUid: String): Flow<Int> = repository.observeFriendCount(targetUid)
    fun observeFriends(userId: String): Flow<List<UserProfile>> = repository.observeFriends(userId)
    fun observeIncomingFriendRequests(userId: String): Flow<List<UserProfile>> = repository.observeIncomingFriendRequests(userId)

    fun sendFriendRequest(targetUid: String) {
        viewModelScope.launch {
            repository.sendFriendRequest(targetUid).onFailure { error ->
                showErrorBanner(error.localizedMessage ?: "Could not send friend request.")
            }
        }
    }

    fun cancelFriendRequest(targetUid: String) {
        viewModelScope.launch {
            repository.cancelFriendRequest(targetUid).onFailure { error ->
                showErrorBanner(error.localizedMessage ?: "Could not cancel friend request.")
            }
        }
    }

    fun acceptFriendRequest(senderUid: String) {
        viewModelScope.launch {
            repository.acceptFriendRequest(senderUid).onFailure { error ->
                showErrorBanner(error.localizedMessage ?: "Could not accept friend request.")
            }
        }
    }

    fun rejectFriendRequest(senderUid: String) {
        viewModelScope.launch {
            repository.rejectFriendRequest(senderUid).onFailure { error ->
                showErrorBanner(error.localizedMessage ?: "Could not reject friend request.")
            }
        }
    }

    fun unfriendUser(targetUid: String) {
        viewModelScope.launch {
            repository.unfriendUser(targetUid).onFailure { error ->
                showErrorBanner(error.localizedMessage ?: "Could not unfriend user.")
            }
        }
    }

    fun searchUsers(keyword: String, onResult: (List<UserProfile>) -> Unit) {
        viewModelScope.launch {
            val res = repository.searchUsers(keyword)
            onResult(res.getOrDefault(emptyList()))
        }
    }

    private companion object {
        const val TAG = "SoulmateSessionVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
        const val TYPING_HEARTBEAT_INTERVAL_MS = 3000L
        const val TYPING_IDLE_TIMEOUT_MS = 3500L
    }
}
