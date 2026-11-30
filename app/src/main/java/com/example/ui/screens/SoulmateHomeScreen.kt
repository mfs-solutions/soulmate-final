package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import kotlinx.coroutines.flow.Flow
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.ChatMessage
import com.example.data.ChatRoom
import com.example.data.PendingMediaAttachment
import com.example.data.TypingStatus
import com.example.data.UserPresence
import com.example.data.UserProfile
import com.example.ui.HomeActionState
import com.example.ui.UiState
import com.example.ui.theme.CoralRose
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.HairlineDivider
import com.example.ui.theme.HotPinkAccent
import com.example.ui.theme.NavBarSurface
import com.example.ui.theme.OledBlack

@Composable
fun SoulmateHomeScreen(
    profile: UserProfile,
    chatsState: UiState<List<ChatRoom>>,
    messagesState: UiState<List<ChatMessage>>,
    actionState: HomeActionState,
    peerPresence: UserPresence?,
    typingUsers: List<TypingStatus>,
    isPeerBlocked: Boolean,
    pendingMedia: List<PendingMediaAttachment>,
    onSelectChat: (String?) -> Unit,
    onStartDirectChat: (String, () -> Unit) -> Unit,
    onCreateChannel: (String, () -> Unit) -> Unit,
    onDraftChanged: (ChatRoom, String) -> Unit,
    onClearTyping: (ChatRoom) -> Unit,
    onSendMessage: (ChatRoom, String, () -> Unit) -> Unit,
    onDeleteMessage: (String, String) -> Unit,
    onSetOwnPresence: (Boolean) -> Unit,
    onSetPendingMedia: (List<PendingMediaAttachment>) -> Unit,
    onAddPendingMedia: (List<PendingMediaAttachment>) -> Unit,
    onRemovePendingMedia: (Set<String>) -> Unit,
    onClearPendingMedia: () -> Unit,
    onOpenMediaPreview: () -> Unit,
    onCloseMediaPreview: () -> Unit,
    onOpenImageCrop: (String) -> Unit,
    onCloseImageCrop: () -> Unit,
    onApplyCroppedImage: (String, Uri, Long) -> Unit,
    onTogglePreviewViewOnce: () -> Unit,
    onSendPendingMedia: (ChatRoom) -> Unit,
    onSendDirectAttachments: (ChatRoom, List<PendingMediaAttachment>) -> Unit,
    onOpenMediaViewer: (ChatMessage) -> Unit,
    onCloseMediaViewer: () -> Unit,
    onForwardViewerMedia: (String, () -> Unit) -> Unit,
    onSendLocation: (ChatRoom, Double, Double, String?, Boolean, Int) -> Unit,
    onUpdateLiveLocation: (String, String, Double, Double, String?) -> Unit,
    onStopLiveLocation: (String, String) -> Unit,
    onClearChat: (String) -> Unit,
    onDeleteChat: (String) -> Unit,
    onReportUser: (String, String, String, String, () -> Unit) -> Unit,
    onToggleBlockUser: (String, String, Boolean) -> Unit,
    onUpdateProfile: (String, String?, () -> Unit) -> Unit,
    onUpdateName: (String, () -> Unit) -> Unit,
    onUpdateUsername: (String, () -> Unit) -> Unit,
    onUpdateGender: (String, () -> Unit) -> Unit,
    onUpdateDateOfBirth: (String, () -> Unit) -> Unit,
    onUpdateBio: (String, () -> Unit) -> Unit,
    onUpdatePhotoUrl: (String, () -> Unit) -> Unit,
    onRefreshVerification: ((Boolean) -> Unit) -> Unit,
    onShowError: (String) -> Unit,
    onClearBanner: () -> Unit,
    onSignOutClick: () -> Unit,
    onViewUserProfile: (String) -> Unit = {},
    onSearchUsersClick: () -> Unit = {},
    observeFriends: (String) -> Flow<List<UserProfile>> = { kotlinx.coroutines.flow.flowOf(emptyList()) },
    observeIncomingFriendRequests: (String) -> Flow<List<UserProfile>> = { kotlinx.coroutines.flow.flowOf(emptyList()) },
    onAcceptFriendRequest: (String) -> Unit = {},
    onRejectFriendRequest: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var activeTab by rememberSaveable { mutableStateOf(DashboardTab.CHAT) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showNewChatDialog by rememberSaveable { mutableStateOf(false) }
    var initialNewChatChannelMode by rememberSaveable { mutableStateOf(false) }
    var showProfileDialog by rememberSaveable { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> onSetOwnPresence(true)
                Lifecycle.Event.ON_STOP -> onSetOwnPresence(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            onSetOwnPresence(false)
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val chatsList = (chatsState as? UiState.Success)?.data.orEmpty()
    val selectedChat = chatsList.firstOrNull { it.id == actionState.selectedChatId }

    BackHandler(enabled = selectedChat == null && activeTab != DashboardTab.CHAT) {
        activeTab = DashboardTab.CHAT
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(OledBlack)
            .testTag("soulmate_home_screen"),
    ) {
        val isWideScreen = maxWidth >= 760.dp

        if (isWideScreen) {
            Row(modifier = Modifier.fillMaxSize()) {
                NavigationRail(
                    containerColor = NavBarSurface,
                    contentColor = Color.White,
                ) {
                    Spacer(modifier = Modifier.height(16.dp))
                    NavigationRailItem(
                        selected = activeTab == DashboardTab.CHAT,
                        onClick = { activeTab = DashboardTab.CHAT },
                        icon = {
                            Icon(
                                imageVector = if (activeTab == DashboardTab.CHAT) Icons.Filled.ChatBubble else Icons.Outlined.ChatBubbleOutline,
                                contentDescription = stringResource(id = R.string.tab_chat),
                            )
                        },
                        label = { Text(stringResource(id = R.string.tab_chat)) },
                        colors = NavigationRailItemDefaults.colors(
                            selectedIconColor = HotPinkAccent,
                            selectedTextColor = HotPinkAccent,
                            indicatorColor = HotPinkAccent.copy(alpha = 0.16f),
                            unselectedIconColor = Color(0xFFA8A8B3),
                            unselectedTextColor = Color(0xFFA8A8B3),
                        ),
                    )
                    NavigationRailItem(
                        selected = activeTab == DashboardTab.FRIENDS,
                        onClick = { activeTab = DashboardTab.FRIENDS },
                        icon = {
                            Icon(
                                imageVector = if (activeTab == DashboardTab.FRIENDS) Icons.Rounded.People else Icons.Outlined.People,
                                contentDescription = stringResource(id = R.string.tab_friends),
                            )
                        },
                        label = { Text(stringResource(id = R.string.tab_friends)) },
                        colors = NavigationRailItemDefaults.colors(
                            selectedIconColor = HotPinkAccent,
                            selectedTextColor = HotPinkAccent,
                            indicatorColor = HotPinkAccent.copy(alpha = 0.16f),
                            unselectedIconColor = Color(0xFFA8A8B3),
                            unselectedTextColor = Color(0xFFA8A8B3),
                        ),
                    )
                    NavigationRailItem(
                        selected = activeTab == DashboardTab.SETTINGS,
                        onClick = { activeTab = DashboardTab.SETTINGS },
                        icon = {
                            Icon(
                                imageVector = if (activeTab == DashboardTab.SETTINGS) Icons.Rounded.Settings else Icons.Outlined.Settings,
                                contentDescription = stringResource(id = R.string.tab_settings),
                            )
                        },
                        label = { Text(stringResource(id = R.string.tab_settings)) },
                        colors = NavigationRailItemDefaults.colors(
                            selectedIconColor = HotPinkAccent,
                            selectedTextColor = HotPinkAccent,
                            indicatorColor = HotPinkAccent.copy(alpha = 0.16f),
                            unselectedIconColor = Color(0xFFA8A8B3),
                            unselectedTextColor = Color(0xFFA8A8B3),
                        ),
                    )
                    NavigationRailItem(
                        selected = activeTab == DashboardTab.PROFILE,
                        onClick = { activeTab = DashboardTab.PROFILE },
                        icon = {
                            Icon(
                                imageVector = if (activeTab == DashboardTab.PROFILE) Icons.Filled.AccountCircle else Icons.Outlined.AccountCircle,
                                contentDescription = stringResource(id = R.string.tab_profile),
                            )
                        },
                        label = { Text(stringResource(id = R.string.tab_profile)) },
                        colors = NavigationRailItemDefaults.colors(
                            selectedIconColor = HotPinkAccent,
                            selectedTextColor = HotPinkAccent,
                            indicatorColor = HotPinkAccent.copy(alpha = 0.16f),
                            unselectedIconColor = Color(0xFFA8A8B3),
                            unselectedTextColor = Color(0xFFA8A8B3),
                        ),
                    )
                }

                Box(
                    modifier = Modifier
                        .width(360.dp)
                        .fillMaxHeight(),
                ) {
                    DashboardTabHost(
                        activeTab = activeTab,
                        profile = profile,
                        chatsState = chatsState,
                        chatsList = chatsList,
                        selectedChatId = selectedChat?.id,
                        searchQuery = searchQuery,
                        actionState = actionState,
                        onSearchQueryChange = { searchQuery = it },
                        onSelectChat = { onSelectChat(it.id) },
                        onOpenNewChat = { channelMode ->
                            initialNewChatChannelMode = channelMode
                            showNewChatDialog = true
                        },
                        onSwitchTab = { activeTab = it },
                        onEditProfileClick = { showProfileDialog = true },
                        onUpdateName = onUpdateName,
                        onUpdateUsername = onUpdateUsername,
                        onUpdateGender = onUpdateGender,
                        onUpdateDateOfBirth = onUpdateDateOfBirth,
                        onUpdateBio = onUpdateBio,
                        onUpdatePhotoUrl = onUpdatePhotoUrl,
                        onRefreshVerification = onRefreshVerification,
                        onClearBanner = onClearBanner,
                        onSignOutClick = onSignOutClick,
                        onViewUserProfile = onViewUserProfile,
                        onSearchUsersClick = onSearchUsersClick,
                        observeFriends = observeFriends,
                        observeIncomingFriendRequests = observeIncomingFriendRequests,
                        onAcceptFriendRequest = onAcceptFriendRequest,
                        onRejectFriendRequest = onRejectFriendRequest,
                    )
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(HairlineDivider),
                )

                if (selectedChat != null) {
                    val peerUid = selectedChat.memberUids.firstOrNull { it != profile.userId }
                    ChatRoomPane(
                        chatRoom = selectedChat,
                        profile = profile,
                        messagesState = messagesState,
                        peerPresence = peerPresence,
                        typingUsers = typingUsers,
                        isPeerBlocked = isPeerBlocked,
                        pendingMedia = pendingMedia,
                        activeLiveLocationMessageId = actionState.activeLiveLocationMessageId,
                        isSubmitting = actionState.isSubmitting,
                        isOpeningMedia = actionState.isOpeningMedia,
                        bannerMessage = actionState.bannerMessage,
                        bannerIsError = actionState.isBannerError,
                        showBackButton = false,
                        onBackClick = { onSelectChat(null) },
                        onClearBanner = onClearBanner,
                        onShowError = onShowError,
                        onDraftChanged = { draft -> onDraftChanged(selectedChat, draft) },
                        onClearTyping = { onClearTyping(selectedChat) },
                        onSendMessage = { text, clear -> onSendMessage(selectedChat, text, clear) },
                        onDeleteMessage = { msgId -> onDeleteMessage(selectedChat.id, msgId) },
                        onSetPendingMedia = onSetPendingMedia,
                        onClearPendingMedia = onClearPendingMedia,
                        onOpenMediaPreview = onOpenMediaPreview,
                        onSendDocumentsOrAudio = { items -> onSendDirectAttachments(selectedChat, items) },
                        onOpenMediaViewer = onOpenMediaViewer,
                        onSendLocation = { lat, lng, addr, isLive, dur ->
                            onSendLocation(selectedChat, lat, lng, addr, isLive, dur)
                        },
                        onUpdateLiveLocation = { msgId, lat, lng, addr ->
                            onUpdateLiveLocation(selectedChat.id, msgId, lat, lng, addr)
                        },
                        onStopLiveLocation = { msgId -> onStopLiveLocation(selectedChat.id, msgId) },
                        onClearChat = { onClearChat(selectedChat.id) },
                        onDeleteChat = { onDeleteChat(selectedChat.id) },
                        onReportUser = { reason, details, onDone ->
                            if (peerUid != null) onReportUser(peerUid, selectedChat.id, reason, details, onDone)
                        },
                        onToggleBlockUser = {
                            if (peerUid != null) onToggleBlockUser(peerUid, selectedChat.id, isPeerBlocked)
                        },
                        onViewProfileClick = {
                            if (peerUid != null) onViewUserProfile(peerUid)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(id = R.string.chat_select_prompt),
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFF8E8E93),
                        )
                    }
                }
            }
        } else {
            if (selectedChat != null) {
                val peerUid = selectedChat.memberUids.firstOrNull { it != profile.userId }
                ChatRoomPane(
                    chatRoom = selectedChat,
                    profile = profile,
                    messagesState = messagesState,
                    peerPresence = peerPresence,
                    typingUsers = typingUsers,
                    isPeerBlocked = isPeerBlocked,
                    pendingMedia = pendingMedia,
                    activeLiveLocationMessageId = actionState.activeLiveLocationMessageId,
                    isSubmitting = actionState.isSubmitting,
                    isOpeningMedia = actionState.isOpeningMedia,
                    bannerMessage = actionState.bannerMessage,
                    bannerIsError = actionState.isBannerError,
                    showBackButton = true,
                    onBackClick = { onSelectChat(null) },
                    onClearBanner = onClearBanner,
                    onShowError = onShowError,
                    onDraftChanged = { draft -> onDraftChanged(selectedChat, draft) },
                    onClearTyping = { onClearTyping(selectedChat) },
                    onSendMessage = { text, clear -> onSendMessage(selectedChat, text, clear) },
                    onDeleteMessage = { msgId -> onDeleteMessage(selectedChat.id, msgId) },
                    onSetPendingMedia = onSetPendingMedia,
                    onClearPendingMedia = onClearPendingMedia,
                    onOpenMediaPreview = onOpenMediaPreview,
                    onSendDocumentsOrAudio = { items -> onSendDirectAttachments(selectedChat, items) },
                    onOpenMediaViewer = onOpenMediaViewer,
                    onSendLocation = { lat, lng, addr, isLive, dur ->
                        onSendLocation(selectedChat, lat, lng, addr, isLive, dur)
                    },
                    onUpdateLiveLocation = { msgId, lat, lng, addr ->
                        onUpdateLiveLocation(selectedChat.id, msgId, lat, lng, addr)
                    },
                    onStopLiveLocation = { msgId -> onStopLiveLocation(selectedChat.id, msgId) },
                    onClearChat = { onClearChat(selectedChat.id) },
                    onDeleteChat = { onDeleteChat(selectedChat.id) },
                    onReportUser = { reason, details, onDone ->
                        if (peerUid != null) onReportUser(peerUid, selectedChat.id, reason, details, onDone)
                    },
                    onToggleBlockUser = {
                        if (peerUid != null) onToggleBlockUser(peerUid, selectedChat.id, isPeerBlocked)
                    },
                    onViewProfileClick = {
                        if (peerUid != null) onViewUserProfile(peerUid)
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Scaffold(
                    containerColor = OledBlack,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    bottomBar = {
                        SoulmateBottomNavBar(
                            selectedTab = activeTab,
                            onSelectTab = { activeTab = it },
                        )
                    },
                    floatingActionButton = {
                        if (activeTab == DashboardTab.CHAT) {
                            FloatingActionButton(
                                onClick = {
                                    initialNewChatChannelMode = false
                                    showNewChatDialog = true
                                },
                                shape = CircleShape,
                                containerColor = HotPinkAccent,
                                contentColor = Color.White,
                                modifier = Modifier
                                    .size(58.dp)
                                    .testTag("new_chat_fab"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AddComment,
                                    contentDescription = stringResource(id = R.string.cd_new_chat),
                                )
                            }
                        }
                    },
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = innerPadding.calculateBottomPadding()),
                    ) {
                        DashboardTabHost(
                            activeTab = activeTab,
                            profile = profile,
                            chatsState = chatsState,
                            chatsList = chatsList,
                            selectedChatId = null,
                            searchQuery = searchQuery,
                            actionState = actionState,
                            onSearchQueryChange = { searchQuery = it },
                            onSelectChat = { onSelectChat(it.id) },
                            onOpenNewChat = { channelMode ->
                                initialNewChatChannelMode = channelMode
                                showNewChatDialog = true
                            },
                            onSwitchTab = { activeTab = it },
                            onEditProfileClick = { showProfileDialog = true },
                            onUpdateName = onUpdateName,
                            onUpdateUsername = onUpdateUsername,
                            onUpdateGender = onUpdateGender,
                            onUpdateDateOfBirth = onUpdateDateOfBirth,
                            onUpdateBio = onUpdateBio,
                            onUpdatePhotoUrl = onUpdatePhotoUrl,
                            onRefreshVerification = onRefreshVerification,
                            onClearBanner = onClearBanner,
                            onSignOutClick = onSignOutClick,
                            onViewUserProfile = onViewUserProfile,
                            onSearchUsersClick = onSearchUsersClick,
                            observeFriends = observeFriends,
                            observeIncomingFriendRequests = observeIncomingFriendRequests,
                            onAcceptFriendRequest = onAcceptFriendRequest,
                            onRejectFriendRequest = onRejectFriendRequest,
                        )
                    }
                }
            }
        }

        // Full-Screen Media Overlays (MediaViewer -> ImageCrop -> MediaPreview)
        val activeViewer = actionState.activeViewer
        val cropAttachment = actionState.activeCropAttachmentId?.let { targetId ->
            pendingMedia.firstOrNull { it.id == targetId }
        }

        if (activeViewer != null) {
            MediaViewerScreen(
                payload = activeViewer,
                availableChats = chatsList,
                isSubmitting = actionState.isSubmitting,
                onCloseClick = onCloseMediaViewer,
                onForwardToChat = { targetChatId, onDone ->
                    onForwardViewerMedia(targetChatId, onDone)
                },
                onDeleteMessage = {
                    onDeleteMessage(activeViewer.chatId, activeViewer.messageId)
                    onCloseMediaViewer()
                },
            )
        } else if (cropAttachment != null) {
            ImageCropScreen(
                sourceUri = cropAttachment.uri,
                onCancel = onCloseImageCrop,
                onCropped = { croppedUri, sizeBytes ->
                    onApplyCroppedImage(cropAttachment.id, croppedUri, sizeBytes)
                },
            )
        } else if (actionState.showMediaPreview && selectedChat != null && pendingMedia.isNotEmpty()) {
            MediaPreviewScreen(
                items = pendingMedia,
                isViewOnce = actionState.previewViewOnce,
                isSubmitting = actionState.isSubmitting,
                onBackClick = onCloseMediaPreview,
                onCropImageClick = { attachment -> onOpenImageCrop(attachment.id) },
                onDeleteItems = onRemovePendingMedia,
                onAddMoreItems = onAddPendingMedia,
                onToggleViewOnce = onTogglePreviewViewOnce,
                onSendClick = { onSendPendingMedia(selectedChat) },
                onLimitError = onShowError,
            )
        }
    }

    if (showNewChatDialog) {
        NewConversationDialog(
            initialChannelMode = initialNewChatChannelMode,
            isSubmitting = actionState.isSubmitting,
            onDismiss = { showNewChatDialog = false },
            onStartDirect = { handle ->
                onStartDirectChat(handle) { showNewChatDialog = false }
            },
            onCreateChannel = { title ->
                onCreateChannel(title) { showNewChatDialog = false }
            },
        )
    }

    if (showProfileDialog) {
        ProfileAccountDialog(
            profile = profile,
            isSubmitting = actionState.isSubmitting,
            onDismiss = { showProfileDialog = false },
            onSaveProfile = { nextName, nextBio ->
                onUpdateProfile(nextName, nextBio) { showProfileDialog = false }
            },
            onSignOutClick = {
                showProfileDialog = false
                onSignOutClick()
            },
        )
    }
}

@Composable
private fun DashboardTabHost(
    activeTab: DashboardTab,
    profile: UserProfile,
    chatsState: UiState<List<ChatRoom>>,
    chatsList: List<ChatRoom>,
    selectedChatId: String?,
    searchQuery: String,
    actionState: HomeActionState,
    onSearchQueryChange: (String) -> Unit,
    onSelectChat: (ChatRoom) -> Unit,
    onOpenNewChat: (Boolean) -> Unit,
    onSwitchTab: (DashboardTab) -> Unit,
    onEditProfileClick: () -> Unit,
    onUpdateName: (String, () -> Unit) -> Unit,
    onUpdateUsername: (String, () -> Unit) -> Unit,
    onUpdateGender: (String, () -> Unit) -> Unit,
    onUpdateDateOfBirth: (String, () -> Unit) -> Unit,
    onUpdateBio: (String, () -> Unit) -> Unit,
    onUpdatePhotoUrl: (String, () -> Unit) -> Unit,
    onRefreshVerification: ((Boolean) -> Unit) -> Unit,
    onClearBanner: () -> Unit,
    onSignOutClick: () -> Unit,
    onViewUserProfile: (String) -> Unit,
    onSearchUsersClick: () -> Unit,
    observeFriends: (String) -> Flow<List<UserProfile>>,
    observeIncomingFriendRequests: (String) -> Flow<List<UserProfile>>,
    onAcceptFriendRequest: (String) -> Unit,
    onRejectFriendRequest: (String) -> Unit,
) {
    when (activeTab) {
        DashboardTab.CHAT -> {
            ChatTabPane(
                chatsState = chatsState,
                selectedChatId = selectedChatId,
                searchQuery = searchQuery,
                actionState = actionState,
                onSearchQueryChange = onSearchQueryChange,
                onSelectChat = onSelectChat,
                onNewDirectChatClick = { onOpenNewChat(false) },
                onNewChannelClick = { onOpenNewChat(true) },
                onOpenSettingsClick = { onSwitchTab(DashboardTab.SETTINGS) },
                onClearBanner = onClearBanner,
                onSignOutClick = onSignOutClick,
            )
        }
        DashboardTab.FRIENDS -> {
            FriendsTabContent(
                currentUserId = profile.userId,
                observeFriends = observeFriends,
                observeIncomingFriendRequests = observeIncomingFriendRequests,
                onAcceptFriendRequest = onAcceptFriendRequest,
                onRejectFriendRequest = onRejectFriendRequest,
                onViewProfile = onViewUserProfile,
                onFindFriendClick = onSearchUsersClick,
                onBackClick = { onSwitchTab(DashboardTab.CHAT) },
            )
        }
        DashboardTab.SETTINGS -> {
            SettingsTabContent(
                profile = profile,
                onEditProfileClick = onEditProfileClick,
                onSignOutClick = onSignOutClick,
            )
        }
        DashboardTab.PROFILE -> {
            ProfileTabContent(
                profile = profile,
                actionState = actionState,
                onBackClick = { onSwitchTab(DashboardTab.CHAT) },
                onSignOutClick = onSignOutClick,
                onUpdateName = onUpdateName,
                onUpdateUsername = onUpdateUsername,
                onUpdateGender = onUpdateGender,
                onUpdateDateOfBirth = onUpdateDateOfBirth,
                onUpdateBio = onUpdateBio,
                onUpdatePhotoUrl = onUpdatePhotoUrl,
                onRefreshVerification = onRefreshVerification,
                onClearBanner = onClearBanner,
            )
        }
    }
}

@Composable
private fun ChatTabPane(
    chatsState: UiState<List<ChatRoom>>,
    selectedChatId: String?,
    searchQuery: String,
    actionState: HomeActionState,
    onSearchQueryChange: (String) -> Unit,
    onSelectChat: (ChatRoom) -> Unit,
    onNewDirectChatClick: () -> Unit,
    onNewChannelClick: () -> Unit,
    onOpenSettingsClick: () -> Unit,
    onClearBanner: () -> Unit,
    onSignOutClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBlack),
    ) {
        ChatTabHeader(
            onNewDirectChatClick = onNewDirectChatClick,
            onNewChannelClick = onNewChannelClick,
            onOpenSettingsClick = onOpenSettingsClick,
            onSignOutClick = onSignOutClick,
        )

        ChatSearchBox(
            query = searchQuery,
            onQueryChange = onSearchQueryChange,
        )

        Spacer(modifier = Modifier.height(4.dp))

        AnimatedVisibility(visible = !actionState.bannerMessage.isNullOrBlank()) {
            val isErr = actionState.isBannerError
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = (if (isErr) CoralRose else EmeraldGreen).copy(alpha = 0.14f),
                border = BorderStroke(
                    1.dp,
                    (if (isErr) CoralRose else EmeraldGreen).copy(alpha = 0.45f),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .clickable { onClearBanner() },
            ) {
                Text(
                    text = actionState.bannerMessage.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isErr) CoralRose else EmeraldGreen,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }

        when (chatsState) {
            UiState.Loading -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = HotPinkAccent)
                }
            }
            is UiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = chatsState.message,
                        style = MaterialTheme.typography.bodyLarge,
                        color = CoralRose,
                    )
                }
            }
            is UiState.Success -> {
                val filteredChats = remember(chatsState.data, searchQuery) {
                    val q = searchQuery.trim()
                    if (q.isEmpty()) {
                        chatsState.data
                    } else {
                        chatsState.data.filter { room ->
                            room.title.contains(q, ignoreCase = true) ||
                                room.lastMessage.contains(q, ignoreCase = true)
                        }
                    }
                }

                if (filteredChats.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.widthIn(max = 320.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = HotPinkAccent.copy(alpha = 0.14f),
                                modifier = Modifier.size(64.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Forum,
                                    contentDescription = null,
                                    tint = HotPinkAccent,
                                    modifier = Modifier.padding(16.dp),
                                )
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = if (searchQuery.isNotBlank()) {
                                    stringResource(id = R.string.search_no_results, searchQuery.trim())
                                } else {
                                    stringResource(id = R.string.chats_empty_heading)
                                },
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                            )
                            if (searchQuery.isBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = stringResource(id = R.string.chats_empty_body),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFF9898A2),
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(top = 4.dp, bottom = 92.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        itemsIndexed(
                            items = filteredChats,
                            key = { _, room -> room.id },
                        ) { index, room ->
                            WhatsAppChatListRow(
                                room = room,
                                selected = room.id == selectedChatId,
                                showDivider = index < filteredChats.lastIndex,
                                onClick = { onSelectChat(room) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NewConversationDialog(
    initialChannelMode: Boolean,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onStartDirect: (String) -> Unit,
    onCreateChannel: (String) -> Unit,
) {
    var modeIsChannel by remember(initialChannelMode) { mutableStateOf(initialChannelMode) }
    var inputValue by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = {
            Text(
                text = if (modeIsChannel) {
                    stringResource(id = R.string.dialog_new_channel_title)
                } else {
                    stringResource(id = R.string.dialog_new_chat_title)
                },
            )
        },
        text = {
            Column {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedButton(
                        onClick = { modeIsChannel = false; inputValue = "" },
                        border = BorderStroke(
                            1.dp,
                            if (!modeIsChannel) HotPinkAccent else MaterialTheme.colorScheme.outline,
                        ),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(id = R.string.dialog_tab_direct))
                    }
                    OutlinedButton(
                        onClick = { modeIsChannel = true; inputValue = "" },
                        border = BorderStroke(
                            1.dp,
                            if (modeIsChannel) HotPinkAccent else MaterialTheme.colorScheme.outline,
                        ),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(id = R.string.dialog_tab_channel))
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = inputValue,
                    onValueChange = { inputValue = it.take(if (modeIsChannel) 80 else 41) },
                    label = {
                        Text(
                            text = if (modeIsChannel) {
                                stringResource(id = R.string.field_channel_title)
                            } else {
                                stringResource(id = R.string.field_peer_username)
                            },
                        )
                    },
                    placeholder = {
                        Text(
                            text = if (modeIsChannel) {
                                "e.g. Weekend Plans"
                            } else {
                                "e.g. alex_morgan"
                            },
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (modeIsChannel) Icons.Rounded.Tag else Icons.Rounded.AlternateEmail,
                            contentDescription = null,
                        )
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_chat_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (modeIsChannel) onCreateChannel(inputValue) else onStartDirect(inputValue)
                },
                enabled = inputValue.isNotBlank() && !isSubmitting,
                colors = ButtonDefaults.buttonColors(containerColor = HotPinkAccent),
                modifier = Modifier.testTag("confirm_new_chat_button"),
            ) {
                Text(stringResource(id = R.string.action_start))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) {
                Text(stringResource(id = R.string.status_dismiss))
            }
        },
    )
}

@Composable
private fun ProfileAccountDialog(
    profile: UserProfile,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSaveProfile: (String, String?) -> Unit,
    onSignOutClick: () -> Unit,
) {
    var name by remember(profile.name) { mutableStateOf(profile.name) }
    var bio by remember(profile.bio) { mutableStateOf(profile.bio.orEmpty()) }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = { Text(stringResource(id = R.string.profile_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "@${profile.username} • ${profile.email}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "${profile.gender} • DOB ${profile.dateOfBirth}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                HorizontalDivider()
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    label = { Text(stringResource(id = R.string.field_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it.take(200) },
                    label = { Text(stringResource(id = R.string.field_bio_label)) },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(
                    onClick = onSignOutClick,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_sign_out_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(id = R.string.dashboard_sign_out))
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSaveProfile(name, bio) },
                enabled = name.trim().length >= 2 && !isSubmitting,
                colors = ButtonDefaults.buttonColors(containerColor = HotPinkAccent),
            ) {
                Text(stringResource(id = R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) {
                Text(stringResource(id = R.string.status_dismiss))
            }
        },
    )
}
