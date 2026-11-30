package com.example.ui.screens

import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AttachmentBatchValidator
import com.example.data.MediaAttachmentKind
import com.example.data.PendingMediaAttachment
import com.example.ui.components.resolvePendingMedia
import com.example.ui.theme.CoralRose
import com.example.ui.theme.HotPinkAccent
import com.example.ui.theme.OledBlack
import kotlinx.coroutines.launch

@Composable
fun MediaPreviewScreen(
    items: List<PendingMediaAttachment>,
    isViewOnce: Boolean,
    isSubmitting: Boolean,
    onBackClick: () -> Unit,
    onCropImageClick: (PendingMediaAttachment) -> Unit,
    onDeleteItems: (Set<String>) -> Unit,
    onAddMoreItems: (List<PendingMediaAttachment>) -> Unit,
    onToggleViewOnce: () -> Unit,
    onSendClick: () -> Unit,
    onLimitError: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(enabled = !isSubmitting, onBack = onBackClick)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeIndex by remember(items.size) {
        mutableIntStateOf(0.coerceAtMost((items.size - 1).coerceAtLeast(0)))
    }
    var selectedForDelete by remember { mutableStateOf<Set<String>>(emptySet()) }
    var multiSelectMode by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val safeIndex = activeIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
    val currentItem = items.getOrNull(safeIndex)

    val addMoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(AttachmentBatchValidator.MAX_BATCH_SIZE),
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            val remaining = AttachmentBatchValidator.MAX_BATCH_SIZE - items.size
            if (remaining <= 0) {
                onLimitError(context.getString(R.string.error_max_25_items))
                return@rememberLauncherForActivityResult
            }
            scope.launch {
                val resolved = resolvePendingMedia(context, uris)
                onAddMoreItems(resolved)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(OledBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("media_preview_screen"),
    ) {
        // Header: Back on left; Crop + Delete on right
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBackClick,
                    enabled = !isSubmitting,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("preview_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(id = R.string.cd_back),
                        tint = Color.White,
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (multiSelectMode && selectedForDelete.isNotEmpty()) {
                        "${selectedForDelete.size} selected"
                    } else {
                        "${safeIndex + 1} / ${items.size} (max 25)"
                    },
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                    color = Color.White,
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (currentItem?.mediaType == MediaAttachmentKind.IMAGE && !multiSelectMode) {
                    IconButton(
                        onClick = { onCropImageClick(currentItem) },
                        enabled = !isSubmitting,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("preview_crop_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Crop,
                            contentDescription = stringResource(id = R.string.cd_crop_image),
                            tint = Color.White,
                        )
                    }
                }
                IconButton(
                    onClick = {
                        if (currentItem != null || selectedForDelete.isNotEmpty()) {
                            showDeleteConfirm = true
                        }
                    },
                    enabled = !isSubmitting && items.isNotEmpty(),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("preview_delete_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(id = R.string.cd_delete_selected_media),
                        tint = CoralRose,
                    )
                }
            }
        }

        // Media stage
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(OledBlack),
            contentAlignment = Alignment.Center,
        ) {
            if (currentItem != null) {
                if (currentItem.mediaType == MediaAttachmentKind.VIDEO) {
                    LocalVideoPreviewPlayer(
                        videoUri = currentItem.uri,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    AsyncImage(
                        model = currentItem.uri,
                        contentDescription = currentItem.fileName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 8.dp),
                    )
                }
            }

            if (isSubmitting) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.65f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = HotPinkAccent)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(id = R.string.media_uploading_status),
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }

        // Multi-item strip: select, delete via multi-select (long press), or add new item
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0B0B10)),
        ) {
            itemsIndexed(items, key = { _, item -> item.id }) { index, item ->
                val isCurrent = index == safeIndex
                val isMarked = item.id in selectedForDelete
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .border(
                            width = if (isCurrent || isMarked) 2.dp else 1.dp,
                            color = when {
                                isMarked -> CoralRose
                                isCurrent -> HotPinkAccent
                                else -> Color(0xFF2B2B35)
                            },
                            shape = RoundedCornerShape(10.dp),
                        )
                        .clickable(enabled = !isSubmitting) {
                            if (multiSelectMode) {
                                selectedForDelete = if (isMarked) {
                                    selectedForDelete - item.id
                                } else {
                                    selectedForDelete + item.id
                                }
                                if (selectedForDelete.isEmpty()) multiSelectMode = false
                            } else {
                                activeIndex = index
                            }
                        },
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
                                .size(22.dp)
                                .align(Alignment.Center),
                        )
                    }
                    // Selection check toggle in corner for multi-select deletion
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(3.dp)
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(if (isMarked) HotPinkAccent else Color.Black.copy(alpha = 0.55f))
                            .clickable(enabled = !isSubmitting) {
                                multiSelectMode = true
                                selectedForDelete = if (isMarked) {
                                    selectedForDelete - item.id
                                } else {
                                    selectedForDelete + item.id
                                }
                                if (selectedForDelete.isEmpty()) multiSelectMode = false
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = stringResource(id = R.string.cd_select_media_item),
                            tint = if (isMarked) Color.White else Color.White.copy(alpha = 0.6f),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            if (items.size < AttachmentBatchValidator.MAX_BATCH_SIZE) {
                item(key = "add_more") {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF1A1A22),
                        border = BorderStroke(1.dp, Color(0xFF343440)),
                        modifier = Modifier
                            .size(62.dp)
                            .clickable(enabled = !isSubmitting) {
                                addMoreLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo),
                                )
                            }
                            .testTag("preview_add_more_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(id = R.string.cd_add_more_media),
                                tint = Color.White,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                    }
                }
            }
        }

        // Bottom Bar: View Once toggle on Left, Send FAB on Right
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0A0A0E))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = if (isViewOnce) HotPinkAccent.copy(alpha = 0.2f) else Color(0xFF1A1A22),
                border = BorderStroke(
                    width = 1.2.dp,
                    color = if (isViewOnce) HotPinkAccent else Color(0xFF343442),
                ),
                modifier = Modifier
                    .clickable(enabled = !isSubmitting, onClick = onToggleViewOnce)
                    .testTag("view_once_toggle_button"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .border(
                                width = 1.8.dp,
                                color = if (isViewOnce) HotPinkAccent else Color.White,
                                shape = CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "1",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isViewOnce) HotPinkAccent else Color.White,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isViewOnce) {
                            stringResource(id = R.string.view_once_on)
                        } else {
                            stringResource(id = R.string.view_once_label)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isViewOnce) HotPinkAccent else Color.White,
                    )
                }
            }

            FilledIconButton(
                onClick = onSendClick,
                enabled = items.isNotEmpty() && !isSubmitting,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = HotPinkAccent,
                    contentColor = Color.White,
                ),
                modifier = Modifier
                    .size(52.dp)
                    .testTag("preview_send_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = stringResource(id = R.string.cd_send_message),
                )
            }
        }
    }

    if (showDeleteConfirm) {
        val idsToDelete = if (selectedForDelete.isNotEmpty()) {
            selectedForDelete
        } else {
            currentItem?.let { setOf(it.id) } ?: emptySet()
        }
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(stringResource(id = R.string.delete_media_confirm_title)) },
            text = {
                Text(
                    if (idsToDelete.size > 1) {
                        stringResource(id = R.string.delete_media_multiple_confirm_body, idsToDelete.size)
                    } else {
                        stringResource(id = R.string.delete_media_single_confirm_body)
                    },
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteItems(idsToDelete)
                        selectedForDelete = emptySet()
                        multiSelectMode = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CoralRose),
                    modifier = Modifier.testTag("confirm_delete_preview_media"),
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
}

@Composable
private fun LocalVideoPreviewPlayer(
    videoUri: Uri,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val player = remember(context) {
        ExoPlayer.Builder(context).build()
    }

    LaunchedEffect(videoUri) {
        player.setMediaItem(MediaItem.fromUri(videoUri))
        player.prepare()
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
