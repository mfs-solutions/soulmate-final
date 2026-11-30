package com.example.ui.screens

import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.canhub.cropper.CropImageView
import com.example.R
import com.example.ui.components.saveCroppedBitmapToCache
import com.example.ui.theme.HotPinkAccent
import com.example.ui.theme.OledBlack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ImageCropScreen(
    sourceUri: Uri,
    onCancel: () -> Unit,
    onCropped: (Uri, Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onCancel)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var cropViewRef by remember { mutableStateOf<CropImageView?>(null) }
    var isSavingCrop by remember { mutableStateOf(false) }
    var cropError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(OledBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("image_crop_screen"),
    ) {
        Surface(
            color = Color(0xFF0A0A0E),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TextButton(
                    onClick = onCancel,
                    enabled = !isSavingCrop,
                    colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("crop_cancel_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(id = R.string.crop_cancel),
                        fontWeight = FontWeight.Medium,
                    )
                }

                Text(
                    text = stringResource(id = R.string.crop_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { cropViewRef?.rotateImage(90) },
                        enabled = !isSavingCrop,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("crop_rotate_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.RotateRight,
                            contentDescription = stringResource(id = R.string.cd_rotate_image),
                            tint = Color.White,
                        )
                    }

                    TextButton(
                        onClick = {
                            val view = cropViewRef ?: return@TextButton
                            if (isSavingCrop) return@TextButton
                            isSavingCrop = true
                            cropError = null
                            scope.launch {
                                val croppedBitmap = withContext(Dispatchers.Default) {
                                    view.getCroppedImage()
                                }
                                if (croppedBitmap == null) {
                                    isSavingCrop = false
                                    cropError = "Could not crop selected area."
                                } else {
                                    val (croppedUri, sizeBytes) = saveCroppedBitmapToCache(context, croppedBitmap)
                                    croppedBitmap.recycle()
                                    isSavingCrop = false
                                    onCropped(croppedUri, sizeBytes)
                                }
                            }
                        },
                        enabled = !isSavingCrop,
                        colors = ButtonDefaults.textButtonColors(contentColor = HotPinkAccent),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("crop_done_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(id = R.string.crop_done),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        if (cropError != null) {
            Text(
                text = cropError!!,
                color = Color(0xFFFF5E7E),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(OledBlack),
            contentAlignment = Alignment.Center,
        ) {
            AndroidView(
                factory = { ctx ->
                    CropImageView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        guidelines = CropImageView.Guidelines.ON
                        isAutoZoomEnabled = true
                        setImageUriAsync(sourceUri)
                        cropViewRef = this
                    }
                },
                update = { view ->
                    cropViewRef = view
                },
                modifier = Modifier.fillMaxSize(),
            )

            if (isSavingCrop) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = HotPinkAccent)
                }
            }
        }
    }
}
