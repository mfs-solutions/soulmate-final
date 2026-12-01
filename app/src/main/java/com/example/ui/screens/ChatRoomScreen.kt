package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ShareLocation
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.os.ConfigurationCompat
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AttachmentBatchValidator
import com.example.data.ChatMessage
import com.example.data.ChatMessageUiItem
import com.example.data.ChatRoom
import com.example.data.ChatTimestampFormatter
import com.example.data.MediaAttachmentKind
import com.example.data.MessageDeliveryStatus
import com.example.data.MessageType
import com.example.data.PendingMediaAttachment
import com.example.data.TypingStatus
import com.example.data.UserPresence
import com.example.data.UserProfile
import com.example.data.toUiItem
import com.example.ui.UiState
import com.example.ui.components.createCameraMediaUri
import com.example.ui.components.formatDuration
import com.example.ui.components.formatFileSize
import com.example.ui.components.resolvePendingMedia
import com.example.ui.theme.CoralRose
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.HairlineDivider
import com.example.ui.theme.HotPinkAccent
import com.example.ui.theme.OledBlack
import com.example.ui.theme.OnlineGreen
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.Locale

private val QUICK_EMOJIS = listOf(
    "👋", "😊", "😂", "❤️", "💖", "🎉", "🔥", "😍",
    "🥰", "👍", "🙏", "✨", "🥳", "😭", "😎", "🤩",
    "🙌", "💯", "🌹", "🫶", "🤗", "😉", "😇", "☕",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatRoomPane(
    chatRoom: ChatRoom,
    profile: UserProfile,
    messagesState: UiState<List<ChatMessage>>,
    peerPresence: UserPresence?,
    typingUsers: List<TypingStatus>,
    isPeerBlocked: Boolean,
    pendingMedia: List<PendingMediaAttachment>,
    activeLiveLocationMessageId: String?,
    isSubmitting: Boolean,
    isOpeningMedia: Boolean,
    bannerMessage: String?,
    bannerIsError: Boolean,
    showBackButton: Boolean,
    onBackClick: () -> Unit,
    onClearBanner: () -> Unit,
    onShowError: (String) -> Unit,
    onDraftChanged: (String) -> Unit,
    onClearTyping: () -> Unit,
    onSendMessage: (String, () -> Unit) -> Unit,
    onDeleteMessage: (String) -> Unit,
    onSetPendingMedia: (List<PendingMediaAttachment>) -> Unit,
    onClearPendingMedia: () -> Unit,
    onOpenMediaPreview: () -> Unit,
    onSendDocumentsOrAudio: (List<PendingMediaAttachment>) -> Unit,
    onOpenMediaViewer: (ChatMessage) -> Unit,
    onSendLocation: (Double, Double, String?, Boolean, Int) -> Unit,
    onUpdateLiveLocation: (String, Double, Double, String?) -> Unit,
    onStopLiveLocation: (String) -> Unit,
    onClearChat: () -> Unit,
    onDeleteChat: () -> Unit,
    onReportUser: (String, String, () -> Unit) -> Unit,
    onToggleBlockUser: () -> Unit,
    onViewProfileClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    if (showBackButton) {
        BackHandler(onBack = onBackClick)
    }

    var draft by rememberSaveable(chatRoom.id) { mutableStateOf("") }
    var typingClockMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    DisposableEffect(chatRoom.id) {
        onDispose {
            onClearTyping()
        }
    }

    LaunchedEffect(typingUsers) {
        if (typingUsers.isNotEmpty()) {
            typingClockMillis = System.currentTimeMillis()
            while (isActive) {
                delay(1000L)
                typingClockMillis = System.currentTimeMillis()
            }
        }
    }

    val activeTypers = remember(typingUsers, typingClockMillis, isPeerBlocked) {
        if (isPeerBlocked) {
            emptyList()
        } else {
            typingUsers.filter { it.isActiveAt(nowMillis = typingClockMillis) }
        }
    }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showAttachmentSheet by remember { mutableStateOf(false) }
    var showEmojiTray by remember { mutableStateOf(false) }
    var showCameraChoiceDialog by remember { mutableStateOf(false) }
    var showLocationDialog by remember { mutableStateOf(false) }
    var showProfileModal by remember { mutableStateOf(false) }
    var showClearChatDialog by remember { mutableStateOf(false) }
    var showDeleteChatDialog by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var showBlockConfirmDialog by remember { mutableStateOf(false) }
    var messagePendingDelete by remember { mutableStateOf<ChatMessage?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val listState = rememberLazyListState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val configuration = LocalConfiguration.current
    val locale = remember(configuration) {
        ConfigurationCompat.getLocales(configuration)[0] ?: Locale.getDefault()
    }
    val is24Hour = DateFormat.is24HourFormat(context)

    val peerUid = remember(chatRoom.memberUids, profile.userId) {
        chatRoom.memberUids.firstOrNull { it != profile.userId }
    }
    val isDirectChat = peerUid != null && chatRoom.memberUids.size == 2

    val currentMessages = (messagesState as? UiState.Success)?.data.orEmpty()
    val messageItems = remember(currentMessages, profile.userId, locale, is24Hour) {
        val nowMillis = System.currentTimeMillis()
        currentMessages.map { message ->
            message.toUiItem(
                currentUserId = profile.userId,
                locale = locale,
                is24Hour = is24Hour,
                nowMillis = nowMillis,
                bestPatternResolver = { loc, skeleton ->
                    DateFormat.getBestDateTimePattern(loc, skeleton)
                },
            )
        }
    }

    // Real-time live location pinger while sharing is active
    LaunchedEffect(activeLiveLocationMessageId, chatRoom.id) {
        val activeMsgId = activeLiveLocationMessageId ?: return@LaunchedEffect
        while (isActive) {
            delay(15_000L)
            val hasLoc = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED
            if (hasLoc) {
                @SuppressLint("MissingPermission")
                val loc = runCatching {
                    val cts = CancellationTokenSource()
                    LocationServices.getFusedLocationProviderClient(context)
                        .getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token)
                        .await()
                }.getOrNull()
                if (loc != null) {
                    onUpdateLiveLocation(activeMsgId, loc.latitude, loc.longitude, null)
                }
            }
        }
    }

    // Gallery multi-picker (Play Policy zero-permission Photo Picker, max 25 items)
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(AttachmentBatchValidator.MAX_BATCH_SIZE),
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val resolved = resolvePendingMedia(context, uris)
                if (resolved.isNotEmpty()) {
                    onSetPendingMedia(resolved)
                }
            }
        }
    }

    // Camera capture launchers
    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { saved ->
        val uri = pendingCameraUri
        pendingCameraUri = null
        if (saved && uri != null) {
            scope.launch {
                val resolved = resolvePendingMedia(context, listOf(uri), MediaAttachmentKind.IMAGE)
                if (resolved.isNotEmpty()) {
                    onSetPendingMedia(pendingMedia + resolved)
                }
            }
        }
    }

    val captureVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CaptureVideo(),
    ) { saved ->
        val uri = pendingCameraUri
        pendingCameraUri = null
        if (saved && uri != null) {
            scope.launch {
                val resolved = resolvePendingMedia(context, listOf(uri), MediaAttachmentKind.VIDEO)
                if (resolved.isNotEmpty()) {
                    onSetPendingMedia(pendingMedia + resolved)
                }
            }
        }
    }

    val cameraPhotoPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            val uri = createCameraMediaUri(context, isVideo = false)
            pendingCameraUri = uri
            takePictureLauncher.launch(uri)
        } else {
            onShowError(context.getString(R.string.permission_camera_denied))
        }
    }

    val cameraVideoPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        val camOk = results[Manifest.permission.CAMERA] == true
        val micOk = results[Manifest.permission.RECORD_AUDIO] == true
        if (camOk && micOk) {
            val uri = createCameraMediaUri(context, isVideo = true)
            pendingCameraUri = uri
            captureVideoLauncher.launch(uri)
        } else {
            onShowError(context.getString(R.string.permission_camera_audio_denied))
        }
    }

    // Documents & Audio multi-picker
    val documentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            if (uris.size > AttachmentBatchValidator.MAX_BATCH_SIZE) {
                onShowError(context.getString(R.string.error_max_25_items))
                return@rememberLauncherForActivityResult
            }
            scope.launch {
                val resolved = resolvePendingMedia(context, uris)
                if (resolved.isNotEmpty()) {
                    onSendDocumentsOrAudio(resolved)
                }
            }
        }
    }

    // Location runtime permission
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        val granted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            showLocationDialog = true
        } else {
            onShowError(context.getString(R.string.permission_location_denied))
        }
    }

    LaunchedEffect(messageItems.size) {
        if (messageItems.isNotEmpty()) {
            listState.animateScrollToItem(messageItems.lastIndex)
        }
    }

    Scaffold(
        modifier = modifier
            .background(OledBlack)
            .testTag("chat_room_screen"),
        containerColor = OledBlack,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            ChatScreenHeader(
                chatRoom = chatRoom,
                peerPresence = peerPresence,
                activeTypers = activeTypers,
                isDirectChat = isDirectChat,
                isPeerBlocked = isPeerBlocked,
                showBackButton = showBackButton,
                showOverflowMenu = showOverflowMenu,
                onToggleMenu = { showOverflowMenu = it },
                onBackClick = onBackClick,
                onViewProfileClick = {
                    showOverflowMenu = false
                    if (onViewProfileClick != null) {
                        onViewProfileClick()
                    } else {
                        showProfileModal = true
                    }
                },
                onClearChatClick = {
                    showOverflowMenu = false
                    showClearChatDialog = true
                },
                onDeleteChatClick = {
                    showOverflowMenu = false
                    showDeleteChatDialog = true
                },
                onReportUserClick = {
                    showOverflowMenu = false
                    showReportDialog = true
                },
                onBlockUserClick = {
                    showOverflowMenu = false
                    showBlockConfirmDialog = true
                },
            )
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF050507))
                    .navigationBarsPadding()
                    .imePadding(),
            ) {
                // Quick bar showing selected gallery/camera items + Preview button
                AnimatedVisibility(visible = pendingMedia.isNotEmpty()) {
                    SelectedMediaPreviewBar(
                        items = pendingMedia,
                        onPreviewClick = onOpenMediaPreview,
                        onClearClick = onClearPendingMedia,
                    )
                }

                // Inline emoji tray
                AnimatedVisibility(visible = showEmojiTray) {
                    Surface(
                        color = Color(0xFF101015),
                        border = BorderStroke(1.dp, Color(0xFF24242C)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(8),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp),
                        ) {
                            items(QUICK_EMOJIS) { emoji ->
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            if (draft.length + emoji.length <= 1000) {
                                                val next = draft + emoji
                                                draft = next
                                                onDraftChanged(next)
                                            }
                                        }
                                        .padding(vertical = 4.dp),
                                ) {
                                    Text(text = emoji, fontSize = 22.sp)
                                }
                            }
                        }
                    }
                }

                if (isPeerBlocked && isDirectChat) {
                    Surface(
                        color = Color(0xFF14141A),
                        border = BorderStroke(1.dp, Color(0xFF2A2A34)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        shape = RoundedCornerShape(20.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = stringResource(id = R.string.chat_blocked_banner),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFB5B5C0),
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = onToggleBlockUser) {
                                Text(
                                    text = stringResource(id = R.string.action_unblock),
                                    color = HotPinkAccent,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        // Pill Composer Box matching reference
                        Surface(
                            shape = RoundedCornerShape(26.dp),
                            color = Color(0xFF16161B),
                            border = BorderStroke(1.dp, Color(0xFF2D2D36)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                IconButton(
                                    onClick = { showEmojiTray = !showEmojiTray },
                                    modifier = Modifier
                                        .size(40.dp)
                                        .testTag("chat_emoji_button"),
                                ) {
                                    Icon(
                                        imageVector = if (showEmojiTray) Icons.Rounded.Keyboard else Icons.Outlined.EmojiEmotions,
                                        contentDescription = stringResource(id = R.string.cd_emoji),
                                        tint = if (showEmojiTray) HotPinkAccent else Color(0xFFC5C5CE),
                                        modifier = Modifier.size(23.dp),
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.CenterStart,
                                ) {
                                    if (draft.isEmpty()) {
                                        Text(
                                            text = stringResource(id = R.string.chat_type_message_placeholder),
                                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.5.sp),
                                            color = Color(0xFF8C8C96),
                                        )
                                    }
                                    BasicTextField(
                                        value = draft,
                                        onValueChange = { rawNext ->
                                            val next = rawNext.take(1000)
                                            draft = next
                                            onDraftChanged(next)
                                        },
                                        maxLines = 4,
                                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                                            fontSize = 15.5.sp,
                                            color = Color.White,
                                        ),
                                        cursorBrush = SolidColor(HotPinkAccent),
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                        keyboardActions = KeyboardActions(
                                            onSend = {
                                                if (draft.isNotBlank() && !isSubmitting) {
                                                    onClearTyping()
                                                    onSendMessage(draft) { draft = "" }
                                                }
                                            },
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("message_input"),
                                    )
                                }

                                IconButton(
                                    onClick = { showAttachmentSheet = true },
                                    enabled = !isSubmitting,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .testTag("chat_attach_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AttachFile,
                                        contentDescription = stringResource(id = R.string.cd_attach),
                                        tint = Color(0xFFC5C5CE),
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        FilledIconButton(
                            onClick = {
                                if (pendingMedia.isNotEmpty() && draft.isBlank()) {
                                    onOpenMediaPreview()
                                } else if (draft.isNotBlank() && !isSubmitting) {
                                    onClearTyping()
                                    onSendMessage(draft) { draft = "" }
                                }
                            },
                            enabled = (draft.isNotBlank() || pendingMedia.isNotEmpty()) && !isSubmitting,
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = HotPinkAccent,
                                contentColor = Color.White,
                                disabledContainerColor = HotPinkAccent.copy(alpha = 0.65f),
                                disabledContentColor = Color.White.copy(alpha = 0.85f),
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("send_message_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = stringResource(id = R.string.cd_send_message),
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(OledBlack),
        ) {
            // Subtle WhatsApp-style dark doodle canvas
            SoulmateChatDoodleWallpaper(modifier = Modifier.fillMaxSize())

            Column(modifier = Modifier.fillMaxSize()) {
                AnimatedVisibility(visible = !bannerMessage.isNullOrBlank()) {
                    Surface(
                        color = (if (bannerIsError) CoralRose else EmeraldGreen).copy(alpha = 0.16f),
                        border = BorderStroke(
                            1.dp,
                            (if (bannerIsError) CoralRose else EmeraldGreen).copy(alpha = 0.45f),
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                            .clickable { onClearBanner() },
                    ) {
                        Text(
                            text = bannerMessage.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (bannerIsError) CoralRose else EmeraldGreen,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when (messagesState) {
                        UiState.Loading -> {
                            CircularProgressIndicator(
                                color = HotPinkAccent,
                                modifier = Modifier.align(Alignment.Center),
                            )
                        }
                        is UiState.Error -> {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = CoralRose.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, CoralRose.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(24.dp),
                            ) {
                                Text(
                                    text = messagesState.message,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = CoralRose,
                                    modifier = Modifier.padding(20.dp),
                                )
                            }
                        }
                        is UiState.Success -> {
                            if (messagesState.data.isEmpty()) {
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .padding(32.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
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
                                        text = stringResource(id = R.string.chat_empty_heading),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = Color.White,
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = stringResource(id = R.string.chat_empty_body),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color(0xFF9898A2),
                                    )
                                }
                            } else {
                                LazyColumn(
                                    state = listState,
                                    contentPadding = PaddingValues(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 100.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxSize(),
                                ) {
                                    itemsIndexed(
                                        items = messageItems,
                                        key = { _, item -> item.message.id },
                                    ) { index, item ->
                                        val prevDay = if (index > 0) {
                                            ChatTimestampFormatter.formatDayHeader(
                                                timestamp = messageItems[index - 1].message.createdAt,
                                                locale = locale,
                                            )
                                        } else {
                                            null
                                        }
                                        val currentDay = ChatTimestampFormatter.formatDayHeader(
                                            timestamp = item.message.createdAt,
                                            locale = locale,
                                        )
                                        if (index == 0 || prevDay != currentDay) {
                                            DateSeparatorPill(label = currentDay)
                                            Spacer(modifier = Modifier.height(6.dp))
                                        }

                                        ChatMessageBubble(
                                            item = item,
                                            onMediaClick = { onOpenMediaViewer(item.message) },
                                            onOpenDocument = { url ->
                                                runCatching {
                                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                                }
                                            },
                                            onOpenMap = { lat, lng ->
                                                val geoUri = Uri.parse("geo:$lat,$lng?q=$lat,$lng")
                                                val mapIntent = Intent(Intent.ACTION_VIEW, geoUri)
                                                runCatching { context.startActivity(mapIntent) }
                                            },
                                            onStopLiveLocation = { onStopLiveLocation(item.message.id) },
                                            onLongPress = {
                                                if (item.isMine) {
                                                    messagePendingDelete = item.message
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (isOpeningMedia) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.45f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = HotPinkAccent)
                        }
                    }
                }
            }
        }
    }

    // Attachment Picker Bottom Sheet
    if (showAttachmentSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAttachmentSheet = false },
            containerColor = Color(0xFF14141A),
            contentColor = Color.White,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                Text(
                    text = stringResource(id = R.string.attach_sheet_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                )
                Spacer(modifier = Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround,
                ) {
                    AttachmentOptionTile(
                        icon = Icons.Outlined.PhotoLibrary,
                        label = stringResource(id = R.string.attach_gallery),
                        badgeColor = Color(0xFF8B5CF6),
                        onClick = {
                            showAttachmentSheet = false
                            galleryLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo),
                            )
                        },
                        testTag = "attach_gallery_option",
                    )
                    AttachmentOptionTile(
                        icon = Icons.Outlined.PhotoCamera,
                        label = stringResource(id = R.string.attach_camera),
                        badgeColor = HotPinkAccent,
                        onClick = {
                            showAttachmentSheet = false
                            showCameraChoiceDialog = true
                        },
                        testTag = "attach_camera_option",
                    )
                    AttachmentOptionTile(
                        icon = Icons.Outlined.Description,
                        label = stringResource(id = R.string.attach_document),
                        badgeColor = Color(0xFF3B82F6),
                        onClick = {
                            showAttachmentSheet = false
                            documentLauncher.launch(arrayOf("application/*", "text/*", "audio/*"))
                        },
                        testTag = "attach_document_option",
                    )
                    AttachmentOptionTile(
                        icon = Icons.Rounded.LocationOn,
                        label = stringResource(id = R.string.attach_location),
                        badgeColor = EmeraldGreen,
                        onClick = {
                            showAttachmentSheet = false
                            val hasPerm = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.ACCESS_FINE_LOCATION,
                            ) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.ACCESS_COARSE_LOCATION,
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasPerm) {
                                showLocationDialog = true
                            } else {
                                locationPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION,
                                    ),
                                )
                            }
                        },
                        testTag = "attach_location_option",
                    )
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    // Camera Photo vs Video Dialog
    if (showCameraChoiceDialog) {
        AlertDialog(
            onDismissRequest = { showCameraChoiceDialog = false },
            title = { Text(stringResource(id = R.string.camera_choice_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            showCameraChoiceDialog = false
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                                PackageManager.PERMISSION_GRANTED
                            ) {
                                val uri = createCameraMediaUri(context, isVideo = false)
                                pendingCameraUri = uri
                                takePictureLauncher.launch(uri)
                            } else {
                                cameraPhotoPermissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.PhotoCamera, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(id = R.string.camera_take_photo))
                    }
                    OutlinedButton(
                        onClick = {
                            showCameraChoiceDialog = false
                            val camGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                                PackageManager.PERMISSION_GRANTED
                            val micGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                                PackageManager.PERMISSION_GRANTED
                            if (camGranted && micGranted) {
                                val uri = createCameraMediaUri(context, isVideo = true)
                                pendingCameraUri = uri
                                captureVideoLauncher.launch(uri)
                            } else {
                                cameraVideoPermissionLauncher.launch(
                                    arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO),
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.Videocam, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(id = R.string.camera_record_video))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCameraChoiceDialog = false }) {
                    Text(stringResource(id = R.string.crop_cancel))
                }
            },
        )
    }

    if (showLocationDialog) {
        LocationShareScreen(
            isSubmitting = isSubmitting,
            onBack = { showLocationDialog = false },
            onSendLocation = { lat, lng, addr, isLive, durationMins ->
                showLocationDialog = false
                onSendLocation(lat, lng, addr, isLive, durationMins)
            },
        )
    }

    // View Profile modal (placeholders until explicit navigation screen added later)
    if (showProfileModal) {
        AlertDialog(
            onDismissRequest = { showProfileModal = false },
            icon = {
                Icon(Icons.Rounded.Person, contentDescription = null, tint = HotPinkAccent)
            },
            title = { Text(chatRoom.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val statusText = when {
                        !isDirectChat -> stringResource(id = R.string.chat_members_count, chatRoom.memberUids.size)
                        peerPresence?.isOnline == true -> stringResource(id = R.string.status_online)
                        else -> stringResource(id = R.string.status_offline)
                    }
                    Text(
                        text = statusText,
                        color = if (peerPresence?.isOnline == true) OnlineGreen else Color(0xFF9898A2),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    if (isDirectChat && peerUid != null) {
                        Text(
                            text = "Participants: ${chatRoom.memberUids.size}",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showProfileModal = false }) {
                    Text(stringResource(id = R.string.status_dismiss))
                }
            },
        )
    }

    var alsoDeleteForPeer by remember { mutableStateOf(true) }
    var isClearingHistory by remember { mutableStateOf(false) }
    var clearedSuccessMessage by remember { mutableStateOf(false) }

    if (showClearChatDialog) {
        AlertDialog(
            onDismissRequest = { if (!isClearingHistory) showClearChatDialog = false },
            title = { Text(stringResource(id = R.string.menu_clear_chat)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(id = R.string.clear_chat_confirm_body))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { alsoDeleteForPeer = !alsoDeleteForPeer }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = alsoDeleteForPeer,
                            onCheckedChange = { alsoDeleteForPeer = it },
                            colors = CheckboxDefaults.colors(checkedColor = HotPinkAccent),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Also delete for ${chatRoom.title.ifBlank { "User" }}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White,
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearChatDialog = false
                        isClearingHistory = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CoralRose),
                    enabled = !isClearingHistory,
                ) {
                    Text(stringResource(id = R.string.menu_clear_chat))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearChatDialog = false }, enabled = !isClearingHistory) {
                    Text(stringResource(id = R.string.crop_cancel))
                }
            },
        )
    }

    if (isClearingHistory) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.75f))
                .clickable(enabled = false) {},
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF16161C),
                border = BorderStroke(1.dp, Color(0xFF2E2E38)),
                modifier = Modifier.padding(32.dp),
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    CircularProgressIndicator(color = HotPinkAccent)
                    Text(
                        text = "clearing history",
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = Color.White,
                    )
                }
            }
        }

        LaunchedEffect(Unit) {
            delay(1200L)
            onClearChat()
            isClearingHistory = false
            clearedSuccessMessage = true
        }
    }

    if (clearedSuccessMessage) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 80.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color(0xFF0F2C1A),
                border = BorderStroke(1.dp, EmeraldGreen.copy(alpha = 0.5f)),
                modifier = Modifier.padding(horizontal = 24.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = EmeraldGreen,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "Chat cleared",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                    )
                }
            }
        }

        LaunchedEffect(Unit) {
            delay(2000L)
            clearedSuccessMessage = false
        }
    }

    if (showDeleteChatDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteChatDialog = false },
            title = { Text(stringResource(id = R.string.menu_delete_chat)) },
            text = { Text(stringResource(id = R.string.delete_chat_confirm_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteChatDialog = false
                        onDeleteChat()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CoralRose),
                ) {
                    Text(stringResource(id = R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteChatDialog = false }) {
                    Text(stringResource(id = R.string.crop_cancel))
                }
            },
        )
    }

    if (showReportDialog) {
        ReportUserDialog(
            targetTitle = chatRoom.title,
            isSubmitting = isSubmitting,
            onDismiss = { showReportDialog = false },
            onSubmit = { reason, details ->
                onReportUser(reason, details) {
                    showReportDialog = false
                }
            },
        )
    }

    if (showBlockConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showBlockConfirmDialog = false },
            title = {
                Text(
                    if (isPeerBlocked) stringResource(id = R.string.menu_unblock_user)
                    else stringResource(id = R.string.menu_block_user),
                )
            },
            text = {
                Text(
                    if (isPeerBlocked) stringResource(id = R.string.unblock_user_confirm_body, chatRoom.title)
                    else stringResource(id = R.string.block_user_confirm_body, chatRoom.title),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showBlockConfirmDialog = false
                        onToggleBlockUser()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isPeerBlocked) HotPinkAccent else CoralRose,
                    ),
                ) {
                    Text(
                        if (isPeerBlocked) stringResource(id = R.string.action_unblock)
                        else stringResource(id = R.string.action_block),
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showBlockConfirmDialog = false }) {
                    Text(stringResource(id = R.string.crop_cancel))
                }
            },
        )
    }

    messagePendingDelete?.let { targetMsg ->
        AlertDialog(
            onDismissRequest = { messagePendingDelete = null },
            title = { Text(stringResource(id = R.string.delete_message_confirm_title)) },
            text = { Text(stringResource(id = R.string.delete_message_confirm_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        val id = targetMsg.id
                        messagePendingDelete = null
                        onDeleteMessage(id)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CoralRose),
                ) {
                    Text(stringResource(id = R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { messagePendingDelete = null }) {
                    Text(stringResource(id = R.string.crop_cancel))
                }
            },
        )
    }
}

@Composable
private fun ChatScreenHeader(
    chatRoom: ChatRoom,
    peerPresence: UserPresence?,
    activeTypers: List<TypingStatus>,
    isDirectChat: Boolean,
    isPeerBlocked: Boolean,
    showBackButton: Boolean,
    showOverflowMenu: Boolean,
    onToggleMenu: (Boolean) -> Unit,
    onBackClick: () -> Unit,
    onViewProfileClick: () -> Unit,
    onClearChatClick: () -> Unit,
    onDeleteChatClick: () -> Unit,
    onReportUserClick: () -> Unit,
    onBlockUserClick: () -> Unit,
) {
    Surface(
        color = OledBlack,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showBackButton) {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("chat_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(id = R.string.cd_back),
                            tint = Color.White,
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(12.dp))
                }

                // Avatar + Green Online Indicator Dot
                Box(modifier = Modifier.size(44.dp)) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF1E1E26),
                        border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.85f)),
                        modifier = Modifier.size(42.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (chatRoom.memberUids.size <= 1) {
                                Icon(
                                    imageVector = Icons.Rounded.Tag,
                                    contentDescription = null,
                                    tint = HotPinkAccent,
                                    modifier = Modifier.size(20.dp),
                                )
                            } else {
                                Text(
                                    text = chatInitials(chatRoom.title),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                    ),
                                )
                            }
                        }
                    }

                    if (isDirectChat && peerPresence?.isOnline == true) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(OledBlack)
                                .padding(1.5.dp)
                                .clip(CircleShape)
                                .background(OnlineGreen),
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = chatRoom.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 17.5.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val isSomeoneTyping = activeTypers.isNotEmpty() && !isPeerBlocked && chatRoom.memberUids.size > 1
                    val subtitle = when {
                        isSomeoneTyping -> {
                            if (activeTypers.size == 1) {
                                val typerName = activeTypers.first().userName
                                    .takeIf { it.isNotBlank() }
                                    ?: chatRoom.title
                                stringResource(id = R.string.status_user_typing, typerName)
                            } else {
                                stringResource(id = R.string.status_users_typing_many, activeTypers.size)
                            }
                        }
                        chatRoom.memberUids.size <= 1 -> stringResource(id = R.string.chat_personal_subtitle)
                        isDirectChat -> {
                            when {
                                isPeerBlocked -> stringResource(id = R.string.status_blocked)
                                peerPresence?.isOnline == true -> stringResource(id = R.string.status_online)
                                else -> stringResource(id = R.string.status_offline)
                            }
                        }
                        else -> stringResource(id = R.string.chat_members_count, chatRoom.memberUids.size)
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.5.sp,
                            fontWeight = if (isSomeoneTyping) FontWeight.SemiBold else FontWeight.Normal,
                        ),
                        color = when {
                            isSomeoneTyping -> HotPinkAccent
                            isDirectChat && peerPresence?.isOnline == true && !isPeerBlocked -> Color(0xFFC8C8D2)
                            else -> Color(0xFF9898A2)
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("chat_header_subtitle"),
                    )
                }

                // Only 3-dot menu on far right (NO audio/video call buttons!)
                Box {
                    IconButton(
                        onClick = { onToggleMenu(true) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("chat_header_menu_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = stringResource(id = R.string.cd_more_options),
                            tint = Color.White,
                        )
                    }

                    DropdownMenu(
                        expanded = showOverflowMenu,
                        onDismissRequest = { onToggleMenu(false) },
                        modifier = Modifier
                            .widthIn(min = 190.dp)
                            .background(Color(0xFF16161D))
                            .border(1.dp, Color(0xFF2B2B36), RoundedCornerShape(4.dp)),
                    ) {
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(Icons.Rounded.Person, contentDescription = null, tint = Color.White)
                            },
                            text = { Text(stringResource(id = R.string.menu_view_profile), color = Color.White) },
                            onClick = onViewProfileClick,
                            modifier = Modifier.testTag("menu_view_profile"),
                        )
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(Icons.Rounded.DeleteSweep, contentDescription = null, tint = Color.White)
                            },
                            text = { Text(stringResource(id = R.string.menu_clear_chat), color = Color.White) },
                            onClick = onClearChatClick,
                            modifier = Modifier.testTag("menu_clear_chat"),
                        )
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = CoralRose)
                            },
                            text = { Text(stringResource(id = R.string.menu_delete_chat), color = CoralRose) },
                            onClick = onDeleteChatClick,
                            modifier = Modifier.testTag("menu_delete_chat"),
                        )
                        if (isDirectChat) {
                            HorizontalDivider(color = HairlineDivider)
                            DropdownMenuItem(
                                leadingIcon = {
                                    Icon(Icons.Rounded.Flag, contentDescription = null, tint = Color(0xFFFFB088))
                                },
                                text = { Text(stringResource(id = R.string.menu_report_user), color = Color(0xFFFFB088)) },
                                onClick = onReportUserClick,
                                modifier = Modifier.testTag("menu_report_user"),
                            )
                            DropdownMenuItem(
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.Block,
                                        contentDescription = null,
                                        tint = if (isPeerBlocked) EmeraldGreen else CoralRose,
                                    )
                                },
                                text = {
                                    Text(
                                        text = if (isPeerBlocked) {
                                            stringResource(id = R.string.menu_unblock_user)
                                        } else {
                                            stringResource(id = R.string.menu_block_user)
                                        },
                                        color = if (isPeerBlocked) EmeraldGreen else CoralRose,
                                    )
                                },
                                onClick = onBlockUserClick,
                                modifier = Modifier.testTag("menu_block_user"),
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = Color(0xFF18181F), thickness = 0.8.dp)
        }
    }
}

@Composable
private fun SelectedMediaPreviewBar(
    items: List<PendingMediaAttachment>,
    onPreviewClick: () -> Unit,
    onClearClick: () -> Unit,
) {
    Surface(
        color = Color(0xFF121218),
        border = BorderStroke(1.dp, Color(0xFF282834)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f),
            ) {
                items(items, key = { it.id }) { item ->
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.dp, Color(0xFF343440), RoundedCornerShape(8.dp)),
                    ) {
                        AsyncImage(
                            model = item.uri,
                            contentDescription = item.fileName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        if (item.mediaType == MediaAttachmentKind.VIDEO) {
                            Icon(
                                imageVector = Icons.Rounded.PlayCircle,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier
                                    .size(16.dp)
                                    .align(Alignment.Center),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Button(
                onClick = onPreviewClick,
                colors = ButtonDefaults.buttonColors(containerColor = HotPinkAccent),
                shape = RoundedCornerShape(20.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                modifier = Modifier.testTag("chat_preview_media_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Visibility,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(id = R.string.action_preview_count, items.size),
                    style = MaterialTheme.typography.labelLarge,
                )
            }

            IconButton(
                onClick = onClearClick,
                modifier = Modifier.size(34.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(id = R.string.crop_cancel),
                    tint = Color(0xFF9898A2),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun DateSeparatorPill(label: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF1F1F24),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = Color(0xFFCECED6),
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatMessageBubble(
    item: ChatMessageUiItem,
    onMediaClick: () -> Unit,
    onOpenDocument: (String) -> Unit,
    onOpenMap: (Double, Double) -> Unit,
    onStopLiveLocation: () -> Unit,
    onLongPress: () -> Unit,
) {
    val message = item.message
    val isMine = item.isMine
    val alignment = if (isMine) Alignment.End else Alignment.Start
    val bubbleColor = if (isMine) HotPinkAccent else Color(0xFF262629)
    val timestampColor = if (isMine) Color.White.copy(alpha = 0.88f) else Color(0xFFA0A0A8)
    val timeLabel = if (item.isPendingTimestamp) {
        stringResource(id = R.string.message_sending_timestamp)
    } else {
        item.formattedTimestamp
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = alignment,
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = if (isMine) 18.dp else 4.dp,
                topEnd = if (isMine) 4.dp else 18.dp,
                bottomStart = 18.dp,
                bottomEnd = 18.dp,
            ),
            color = bubbleColor,
            modifier = Modifier
                .widthIn(max = 310.dp)
                .combinedClickable(
                    onClick = {
                        when (message.resolvedType) {
                            MessageType.IMAGE, MessageType.VIDEO -> onMediaClick()
                            MessageType.DOCUMENT -> message.mediaUrl?.let(onOpenDocument)
                            MessageType.LOCATION, MessageType.LIVE_LOCATION -> {
                                val lat = message.latitude
                                val lng = message.longitude
                                if (lat != null && lng != null) onOpenMap(lat, lng)
                            }
                            else -> Unit
                        }
                    },
                    onLongClick = onLongPress,
                ),
        ) {
            Column(
                modifier = Modifier.padding(
                    start = 12.dp,
                    end = 12.dp,
                    top = 8.dp,
                    bottom = 6.dp,
                ),
            ) {
                when (message.resolvedType) {
                    MessageType.IMAGE, MessageType.VIDEO -> {
                        if (message.viewOnce) {
                            ViewOnceBubbleContent(
                                message = message,
                                isMine = isMine,
                            )
                        } else {
                            StandardMediaBubbleContent(
                                message = message,
                                onClick = onMediaClick,
                            )
                        }
                    }
                    MessageType.DOCUMENT -> {
                        DocumentBubbleContent(
                            message = message,
                            isMine = isMine,
                        )
                    }
                    MessageType.AUDIO -> {
                        AudioBubbleContent(
                            message = message,
                            isMine = isMine,
                        )
                    }
                    MessageType.LOCATION, MessageType.LIVE_LOCATION -> {
                        LocationBubbleContent(
                            message = message,
                            isMine = isMine,
                            onStopLive = onStopLiveLocation,
                        )
                    }
                    MessageType.TEXT -> {
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = 15.5.sp,
                                lineHeight = 21.sp,
                            ),
                            color = Color.White,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(3.dp))

                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = timestampColor,
                        modifier = Modifier.testTag("message_timestamp_${message.id.ifBlank { "pending" }}"),
                    )
                    if (isMine) {
                        val (receiptIcon, receiptTint, receiptCd) = when (item.deliveryStatus) {
                            MessageDeliveryStatus.SENDING -> Triple(
                                Icons.Rounded.Schedule,
                                Color.White.copy(alpha = 0.72f),
                                stringResource(id = R.string.cd_status_sending),
                            )
                            MessageDeliveryStatus.SENT -> Triple(
                                Icons.Rounded.Check,
                                Color.White.copy(alpha = 0.85f),
                                stringResource(id = R.string.cd_status_sent),
                            )
                            MessageDeliveryStatus.DELIVERED -> Triple(
                                Icons.Rounded.DoneAll,
                                Color.White.copy(alpha = 0.88f),
                                stringResource(id = R.string.cd_status_delivered),
                            )
                            MessageDeliveryStatus.READ -> Triple(
                                Icons.Rounded.DoneAll,
                                Color(0xFF53E0FF),
                                stringResource(id = R.string.cd_status_read),
                            )
                        }
                        Icon(
                            imageVector = receiptIcon,
                            contentDescription = receiptCd,
                            tint = receiptTint,
                            modifier = Modifier
                                .size(15.dp)
                                .testTag("message_receipt_${message.id.ifBlank { "pending" }}"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ViewOnceBubbleContent(
    message: ChatMessage,
    isMine: Boolean,
) {
    val opened = message.viewOnceOpened
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .padding(vertical = 4.dp)
            .testTag("view_once_bubble_${message.id}"),
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .border(
                    width = 1.8.dp,
                    color = if (opened) Color.White.copy(alpha = 0.5f) else Color.White,
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (opened) "✓" else "1",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (opened) Color.White.copy(alpha = 0.6f) else Color.White,
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = when {
                opened -> stringResource(id = R.string.view_once_opened_text)
                message.resolvedType == MessageType.VIDEO -> stringResource(id = R.string.view_once_video_text)
                else -> stringResource(id = R.string.view_once_photo_text)
            },
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = if (opened) FontWeight.Normal else FontWeight.SemiBold,
            ),
            color = if (opened) Color.White.copy(alpha = 0.72f) else Color.White,
        )
    }
}

@Composable
private fun StandardMediaBubbleContent(
    message: ChatMessage,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .widthIn(min = 180.dp, max = 260.dp)
            .height(210.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF141418))
            .clickable(onClick = onClick)
            .testTag("media_bubble_${message.id}"),
    ) {
        AsyncImage(
            model = message.mediaUrl,
            contentDescription = message.fileName ?: message.text,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        if (message.resolvedType == MessageType.VIDEO) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayCircle,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(46.dp),
                )
            }
            if (message.durationMillis != null && message.durationMillis > 0L) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Black.copy(alpha = 0.65f),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp),
                ) {
                    Text(
                        text = formatDuration(message.durationMillis),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun DocumentBubbleContent(
    message: ChatMessage,
    isMine: Boolean,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isMine) Color.Black.copy(alpha = 0.2f) else Color(0xFF1A1A1F),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = if (isMine) Color.White.copy(alpha = 0.22f) else HotPinkAccent.copy(alpha = 0.2f),
                modifier = Modifier.size(38.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.Description,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = message.fileName ?: message.text,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val sizeLabel = formatFileSize(message.fileSizeBytes)
                if (sizeLabel.isNotBlank()) {
                    Text(
                        text = sizeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.78f),
                    )
                }
            }
        }
    }
}

@Composable
private fun AudioBubbleContent(
    message: ChatMessage,
    isMine: Boolean,
) {
    val context = LocalContext.current
    var isPlaying by remember { mutableStateOf(false) }
    var player by remember { mutableStateOf<ExoPlayer?>(null) }

    DisposableEffect(message.id) {
        onDispose {
            player?.release()
            player = null
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .widthIn(min = 190.dp)
            .padding(vertical = 2.dp),
    ) {
        IconButton(
            onClick = {
                val url = message.mediaUrl ?: return@IconButton
                if (player == null) {
                    player = ExoPlayer.Builder(context).build().apply {
                        setMediaItem(MediaItem.fromUri(url))
                        prepare()
                    }
                }
                val p = player ?: return@IconButton
                if (isPlaying) {
                    p.pause()
                    isPlaying = false
                } else {
                    p.play()
                    isPlaying = true
                }
            },
            modifier = Modifier.size(38.dp),
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = message.fileName ?: "Audio",
                tint = Color.White,
            )
        }
        Icon(
            imageVector = Icons.Rounded.AudioFile,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.85f),
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = message.fileName ?: "Audio clip",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = formatDuration(message.durationMillis),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.78f),
            )
        }
    }
}

@Composable
private fun LocationBubbleContent(
    message: ChatMessage,
    isMine: Boolean,
    onStopLive: () -> Unit,
) {
    val isLive = message.resolvedType == MessageType.LIVE_LOCATION
    val latText = message.latitude?.let { String.format(Locale.US, "%.4f", it) } ?: "--"
    val lngText = message.longitude?.let { String.format(Locale.US, "%.4f", it) } ?: "--"

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isMine) Color(0xFF075E54).copy(alpha = 0.35f) else Color(0xFF1F2C34),
        modifier = Modifier
            .widthIn(min = 220.dp, max = 280.dp)
            .clip(RoundedCornerShape(12.dp)),
    ) {
        Column {
            // Map thumbnail preview box matching WhatsApp structure
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .background(Color(0xFF111B21)),
                contentAlignment = Alignment.Center,
            ) {
                // Subtle map grid representation lines
                Column(
                    modifier = Modifier.fillMaxSize().padding(8.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Box(modifier = Modifier.width(40.dp).height(2.dp).background(Color.White.copy(alpha = 0.15f)))
                        Box(modifier = Modifier.width(60.dp).height(2.dp).background(Color.White.copy(alpha = 0.15f)))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Box(modifier = Modifier.width(50.dp).height(2.dp).background(Color.White.copy(alpha = 0.15f)))
                        Box(modifier = Modifier.width(30.dp).height(2.dp).background(Color.White.copy(alpha = 0.15f)))
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = CoralRose,
                    modifier = Modifier.size(36.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isLive) Icons.Rounded.ShareLocation else Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            // Details section
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = when {
                        isLive && message.liveLocationActive -> stringResource(id = R.string.location_live_active)
                        isLive -> stringResource(id = R.string.location_live_ended)
                        else -> stringResource(id = R.string.location_current)
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                )
                Text(
                    text = message.locationAddress?.takeIf { it.isNotBlank() } ?: "$latText, $lngText",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.8f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (isMine && isLive && message.liveLocationActive) {
                    Spacer(modifier = Modifier.height(4.dp))
                    TextButton(
                        onClick = onStopLive,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = stringResource(id = R.string.location_stop_sharing),
                            color = HotPinkAccent,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AttachmentOptionTile(
    icon: ImageVector,
    label: String,
    badgeColor: Color,
    onClick: () -> Unit,
    testTag: String,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(8.dp)
            .testTag(testTag),
    ) {
        Surface(
            shape = CircleShape,
            color = badgeColor,
            modifier = Modifier.size(54.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = Color.White,
                    modifier = Modifier.size(25.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = Color(0xFFDADAE2),
        )
    }
}

@Composable
private fun ReportUserDialog(
    targetTitle: String,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String, String) -> Unit,
) {
    val reasons = listOf(
        "Harassment or abuse",
        "Spam or unwanted messages",
        "Inappropriate media",
        "Fake or impersonation account",
    )
    var selectedReason by remember { mutableStateOf(reasons.first()) }
    var details by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = { Text(stringResource(id = R.string.report_user_title, targetTitle)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                reasons.forEach { reason ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isSubmitting) { selectedReason = reason },
                    ) {
                        RadioButton(
                            selected = selectedReason == reason,
                            onClick = { if (!isSubmitting) selectedReason = reason },
                            colors = RadioButtonDefaults.colors(selectedColor = HotPinkAccent),
                        )
                        Text(text = reason, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it.take(500) },
                    label = { Text(stringResource(id = R.string.report_details_label)) },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(selectedReason, details) },
                enabled = !isSubmitting,
                colors = ButtonDefaults.buttonColors(containerColor = HotPinkAccent),
            ) {
                Text(stringResource(id = R.string.action_submit_report))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) {
                Text(stringResource(id = R.string.crop_cancel))
            }
        },
    )
}

@Composable
private fun SoulmateChatDoodleWallpaper(modifier: Modifier = Modifier) {
    val strokeColor = Color(0xFF151519)
    Canvas(modifier = modifier) {
        val step = 78.dp.toPx()
        val stroke = Stroke(width = 1.4.dp.toPx())
        val cols = (size.width / step).toInt() + 2
        val rows = (size.height / step).toInt() + 2

        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val xOffset = if (r % 2 == 1) step * 0.5f else 0f
                val cx = c * step + xOffset
                val cy = r * step
                val patternIndex = (r * 3 + c) % 4
                when (patternIndex) {
                    0 -> {
                        // Speech bubble outline
                        val w = 22.dp.toPx()
                        val h = 15.dp.toPx()
                        drawRoundRect(
                            color = strokeColor,
                            topLeft = Offset(cx - w / 2f, cy - h / 2f),
                            size = Size(w, h),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                            style = stroke,
                        )
                    }
                    1 -> {
                        // Minimal heart outline
                        val s = 10.dp.toPx()
                        val heart = Path().apply {
                            moveTo(cx, cy + s * 0.6f)
                            cubicTo(cx - s * 1.1f, cy - s * 0.1f, cx - s * 0.6f, cy - s * 0.9f, cx, cy - s * 0.35f)
                            cubicTo(cx + s * 0.6f, cy - s * 0.9f, cx + s * 1.1f, cy - s * 0.1f, cx, cy + s * 0.6f)
                        }
                        drawPath(heart, color = strokeColor, style = stroke)
                    }
                    2 -> {
                        // Small circle / smiley outline
                        val rad = 9.dp.toPx()
                        drawCircle(
                            color = strokeColor,
                            radius = rad,
                            center = Offset(cx, cy),
                            style = stroke,
                        )
                    }
                    else -> {
                        // Subtle sparkle cross
                        val arm = 8.dp.toPx()
                        drawLine(strokeColor, Offset(cx - arm, cy), Offset(cx + arm, cy), strokeWidth = 1.3.dp.toPx())
                        drawLine(strokeColor, Offset(cx, cy - arm), Offset(cx, cy + arm), strokeWidth = 1.3.dp.toPx())
                    }
                }
            }
        }
    }
}

private fun chatInitials(title: String): String {
    val parts = title.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    return when {
        parts.isEmpty() -> "S"
        parts.size == 1 -> parts[0].take(1).uppercase(Locale.US)
        else -> (parts[0].take(1) + parts[1].take(1)).uppercase(Locale.US)
    }
}
