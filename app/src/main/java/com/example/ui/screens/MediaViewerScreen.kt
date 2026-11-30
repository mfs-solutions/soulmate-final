package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Forward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ActiveMediaViewerPayload
import com.example.data.ChatRoom
import com.example.data.MessageType
import com.example.ui.components.ViewOnceWindowProtection
import com.example.ui.components.saveMediaToDeviceGallery
import com.example.ui.theme.CoralRose
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.HairlineDivider
import com.example.ui.theme.HotPinkAccent
import com.example.ui.theme.OledBlack
import kotlinx.coroutines.launch

@Composable
fun MediaViewerScreen(
    payload: ActiveMediaViewerPayload,
    availableChats: List<ChatRoom>,
    isSubmitting: Boolean,
    onCloseClick: () -> Unit,
    onForwardToChat: (String, () -> Unit) -> Unit,
    onDeleteMessage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onCloseClick)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showForwardDialog by remember { mutableStateOf(false) }
    var isSavingMedia by remember { mutableStateOf(false) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var statusIsError by remember { mutableStateOf(false) }
    var isScreenRecordingActive by remember { mutableStateOf(false) }
    var screenshotAlertVisible by remember { mutableStateOf(false) }

    val isVideo = payload.messageType.equals(MessageType.VIDEO.name, ignoreCase = true)

    // Strict View Once hardware FLAG_SECURE + API 34 screenshot alert + API 35 active recording black-out
    ViewOnceWindowProtection(
        enabled = payload.isViewOnce,
        onScreenshotDetected = { screenshotAlertVisible = true },
        onScreenRecordingChanged = { active -> isScreenRecordingActive = active },
    )

    val triggerDownload = {
        if (!isSavingMedia) {
            isSavingMedia = true
            statusBanner = null
            scope.launch {
                val res = saveMediaToDeviceGallery(
                    context = context,
                    mediaUrl = payload.mediaUrl,
                    fileName = payload.fileName,
                    mimeType = payload.mimeType,
                    isVideo = isVideo,
                )
                isSavingMedia = false
                res.fold(
                    onSuccess = { msg ->
                        statusBanner = msg
                        statusIsError = false
                    },
                    onFailure = { err ->
                        statusBanner = err.localizedMessage ?: "Failed to save media."
                        statusIsError = true
                    },
                )
            }
        }
    }

    val legacyWritePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            triggerDownload()
        } else {
            statusBanner = context.getString(R.string.permission_storage_denied)
            statusIsError = true
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(OledBlack)
            .testTag("media_viewer_screen"),
    ) {
        // When View Once + active screen recording is detected, render ONLY pure black screen
        if (payload.isViewOnce && isScreenRecordingActive) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .testTag("view_once_recording_blackout"),
            )
            return@Box
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            // Header: Back on left; Download, Forward, Delete on right (hidden for View Once!)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.88f))
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    IconButton(
                        onClick = onCloseClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("viewer_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(id = R.string.cd_back),
                            tint = Color.White,
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Column {
                        Text(
                            text = payload.senderName.ifBlank { "Media" },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (payload.isViewOnce) {
                            Text(
                                text = stringResource(id = R.string.view_once_protected_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = HotPinkAccent,
                            )
                        }
                    }
                }

                if (!payload.isViewOnce) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.WRITE_EXTERNAL_STORAGE,
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) triggerDownload()
                                    else legacyWritePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                                } else {
                                    triggerDownload()
                                }
                            },
                            enabled = !isSavingMedia,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("viewer_download_button"),
                        ) {
                            if (isSavingMedia) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(20.dp),
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = stringResource(id = R.string.cd_download_media),
                                    tint = Color.White,
                                )
                            }
                        }

                        IconButton(
                            onClick = { showForwardDialog = true },
                            enabled = !isSubmitting,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("viewer_forward_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Forward,
                                contentDescription = stringResource(id = R.string.cd_forward_media),
                                tint = Color.White,
                            )
                        }

                        if (payload.isMine) {
                            IconButton(
                                onClick = { showDeleteConfirm = true },
                                enabled = !isSubmitting,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("viewer_delete_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = stringResource(id = R.string.cd_delete_message),
                                    tint = CoralRose,
                                )
                            }
                        }
                    }
                }
            }

            if (statusBanner != null) {
                Surface(
                    color = (if (statusIsError) CoralRose else EmeraldGreen).copy(alpha = 0.2f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .clickable { statusBanner = null },
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(
                        text = statusBanner!!,
                        color = if (statusIsError) CoralRose else EmeraldGreen,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }

            // Full-Screen Media Content
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(OledBlack),
                contentAlignment = Alignment.Center,
            ) {
                if (isVideo) {
                    RemoteVideoPlayer(
                        videoUrl = payload.mediaUrl,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    var scale by remember { mutableFloatStateOf(1f) }
                    var offset by remember { mutableStateOf(Offset.Zero) }
                    val transformableState = rememberTransformableState { zoomChange, panChange, _ ->
                        val nextScale = (scale * zoomChange).coerceIn(1f, 4f)
                        scale = nextScale
                        offset = if (nextScale > 1f) offset + panChange else Offset.Zero
                    }
                    AsyncImage(
                        model = payload.mediaUrl,
                        contentDescription = payload.fileName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(
                                scaleX = scale,
                                scaleY = scale,
                                translationX = offset.x,
                                translationY = offset.y,
                            )
                            .transformable(state = transformableState),
                    )
                }
            }
        }
    }

    if (screenshotAlertVisible) {
        AlertDialog(
            onDismissRequest = { screenshotAlertVisible = false },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = HotPinkAccent,
                )
            },
            title = { Text(stringResource(id = R.string.screenshot_prevented_title)) },
            text = { Text(stringResource(id = R.string.screenshot_prevented_body)) },
            confirmButton = {
                Button(
                    onClick = { screenshotAlertVisible = false },
                    colors = ButtonDefaults.buttonColors(containerColor = HotPinkAccent),
                ) {
                    Text(stringResource(id = R.string.status_dismiss))
                }
            },
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(stringResource(id = R.string.delete_message_confirm_title)) },
            text = { Text(stringResource(id = R.string.delete_message_confirm_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteMessage()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CoralRose),
                    modifier = Modifier.testTag("confirm_delete_viewer_media"),
                ) {
                    Text(stringResource(id = R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(id = R.string.crop_cancel))
                }
            },
        )
    }

    if (showForwardDialog) {
        val targets = remember(availableChats, payload.chatId) {
            availableChats.filter { it.id != payload.chatId }
        }
        AlertDialog(
            onDismissRequest = { if (!isSubmitting) showForwardDialog = false },
            title = { Text(stringResource(id = R.string.forward_to_title)) },
            text = {
                if (targets.isEmpty()) {
                    Text(stringResource(id = R.string.forward_no_other_chats))
                } else {
                    LazyColumn(modifier = Modifier.height(260.dp)) {
                        items(targets, key = { it.id }) { room ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !isSubmitting) {
                                        onForwardToChat(room.id) {
                                            showForwardDialog = false
                                            statusBanner = "Forwarded to ${room.title}"
                                            statusIsError = false
                                        }
                                    }
                                    .padding(vertical = 12.dp, horizontal = 6.dp),
                            ) {
                                Text(
                                    text = room.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                )
                                Text(
                                    text = room.lastMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF9898A2),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            HorizontalDivider(color = HairlineDivider)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showForwardDialog = false }) {
                    Text(stringResource(id = R.string.crop_cancel))
                }
            },
        )
    }
}

@Composable
private fun RemoteVideoPlayer(
    videoUrl: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val player = remember(context) {
        ExoPlayer.Builder(context).build()
    }

    LaunchedEffect(videoUrl) {
        player.setMediaItem(MediaItem.fromUri(videoUrl))
        player.prepare()
        player.playWhenReady = true
    }

    DisposableEffect(player) {
        onDispose {
            player.release()
        }
    }

    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                useController = true
                this.player = player
            }
        },
        update = { view ->
            if (view.player !== player) view.player = player
        },
        modifier = modifier,
    )
}
