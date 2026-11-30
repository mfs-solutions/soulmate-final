package com.example.ui.components

import android.app.Activity
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import com.example.data.MediaAttachmentKind
import com.example.data.PendingMediaAttachment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.URL
import java.util.Locale
import java.util.UUID
import java.util.function.Consumer

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Enforces hardware/window-level FLAG_SECURE plus API 34+ screenshot detection
 * and API 35+ active screen recording detection for View Once media.
 */
@Composable
fun ViewOnceWindowProtection(
    enabled: Boolean,
    onScreenshotDetected: () -> Unit,
    onScreenRecordingChanged: (Boolean) -> Unit,
) {
    val context = LocalContext.current

    DisposableEffect(context, enabled) {
        val activity = context.findActivity()
        val window = activity?.window
        if (!enabled || activity == null || window == null) {
            onScreenRecordingChanged(false)
            return@DisposableEffect onDispose {}
        }

        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)

        var screenshotCallback: Any? = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val cb = Activity.ScreenCaptureCallback {
                onScreenshotDetected()
            }
            screenshotCallback = cb
            runCatching {
                activity.registerScreenCaptureCallback(context.mainExecutor, cb)
            }
        }

        var recordingCallback: Consumer<Int>? = null
        val wm = activity.windowManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            val cb = Consumer<Int> { state ->
                val isRecording = state == WindowManager.SCREEN_RECORDING_STATE_VISIBLE
                onScreenRecordingChanged(isRecording)
            }
            recordingCallback = cb
            val initialState = wm.addScreenRecordingCallback(context.mainExecutor, cb)
            onScreenRecordingChanged(initialState == WindowManager.SCREEN_RECORDING_STATE_VISIBLE)
        }

        onDispose {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                (screenshotCallback as? Activity.ScreenCaptureCallback)?.let { cb ->
                    runCatching { activity.unregisterScreenCaptureCallback(cb) }
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                recordingCallback?.let { cb ->
                    runCatching { wm.removeScreenRecordingCallback(cb) }
                }
            }
            onScreenRecordingChanged(false)
        }
    }
}

fun createCameraMediaUri(context: Context, isVideo: Boolean): Uri {
    val dir = File(context.cacheDir, "camera").apply { mkdirs() }
    val ext = if (isVideo) "mp4" else "jpg"
    val prefix = if (isVideo) "VID_" else "IMG_"
    val file = File(dir, "$prefix${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.$ext")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

suspend fun saveCroppedBitmapToCache(
    context: Context,
    bitmap: Bitmap,
): Pair<Uri, Long> = withContext(Dispatchers.IO) {
    val dir = File(context.cacheDir, "cropped").apply { mkdirs() }
    val file = File(dir, "crop_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.jpg")
    FileOutputStream(file).use { out ->
        bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    uri to file.length()
}

suspend fun resolvePendingMedia(
    context: Context,
    uris: List<Uri>,
    forcedKind: MediaAttachmentKind? = null,
): List<PendingMediaAttachment> = withContext(Dispatchers.IO) {
    val resolver = context.contentResolver
    uris.mapNotNull { uri ->
        runCatching {
            val mime = resolver.getType(uri) ?: "application/octet-stream"
            val (name, size) = queryDisplayNameAndSize(resolver, uri)
            val kind = forcedKind ?: when {
                mime.startsWith("image/") -> MediaAttachmentKind.IMAGE
                mime.startsWith("video/") -> MediaAttachmentKind.VIDEO
                mime.startsWith("audio/") -> MediaAttachmentKind.AUDIO
                else -> MediaAttachmentKind.DOCUMENT
            }
            val durationMillis = if (kind == MediaAttachmentKind.VIDEO || kind == MediaAttachmentKind.AUDIO) {
                extractDurationMillis(context, uri)
            } else {
                null
            }
            PendingMediaAttachment(
                id = UUID.randomUUID().toString(),
                uri = uri,
                mediaType = kind,
                fileName = name,
                mimeType = mime,
                fileSizeBytes = size,
                durationMillis = durationMillis,
            )
        }.getOrNull()
    }
}

private fun queryDisplayNameAndSize(resolver: ContentResolver, uri: Uri): Pair<String, Long> {
    var name = uri.lastPathSegment?.substringAfterLast('/') ?: "attachment"
    var size = 0L
    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
        ?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) {
                    cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { name = it }
                }
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                    size = cursor.getLong(sizeIdx)
                }
            }
        }
    if (size <= 0L) {
        size = runCatching {
            resolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L
        }.getOrDefault(0L)
    }
    return name to size.coerceAtLeast(0L)
}

private fun extractDurationMillis(context: Context, uri: Uri): Long? {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
    } catch (_: Exception) {
        null
    } finally {
        runCatching { retriever.release() }
    }
}

suspend fun saveMediaToDeviceGallery(
    context: Context,
    mediaUrl: String,
    fileName: String,
    mimeType: String,
    isVideo: Boolean,
): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
        val cleanName = fileName
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .ifBlank { if (isVideo) "soulmate_video.mp4" else "soulmate_photo.jpg" }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val collection = if (isVideo) {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            }
            val relativeDir = if (isVideo) {
                "${Environment.DIRECTORY_MOVIES}/Soulmate"
            } else {
                "${Environment.DIRECTORY_PICTURES}/Soulmate"
            }

            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, cleanName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativeDir)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }

            val itemUri = resolver.insert(collection, values)
                ?: throw IllegalStateException("Could not create MediaStore entry.")

            try {
                resolver.openOutputStream(itemUri)?.use { output ->
                    URL(mediaUrl).openStream().use { input ->
                        input.copyTo(output)
                    }
                } ?: throw IllegalStateException("Could not open gallery output stream.")

                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(itemUri, values, null, null)
            } catch (e: Exception) {
                resolver.delete(itemUri, null, null)
                throw e
            }
            "Saved to $relativeDir/$cleanName"
        } else {
            val targetDir = File(
                Environment.getExternalStoragePublicDirectory(
                    if (isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES,
                ),
                "Soulmate",
            ).apply { mkdirs() }
            val destFile = File(targetDir, cleanName)
            FileOutputStream(destFile).use { output ->
                URL(mediaUrl).openStream().use { input ->
                    input.copyTo(output)
                }
            }
            MediaScannerConnection.scanFile(
                context,
                arrayOf(destFile.absolutePath),
                arrayOf(mimeType),
                null,
            )
            "Saved to ${destFile.absolutePath}"
        }
    }
}

fun formatFileSize(bytes: Long?): String {
    if (bytes == null || bytes <= 0L) return ""
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.0f KB", kb.coerceAtLeast(1.0))
    val mb = kb / 1024.0
    return String.format(Locale.US, "%.1f MB", mb)
}

fun formatDuration(millis: Long?): String {
    if (millis == null || millis <= 0L) return "0:00"
    val totalSec = millis / 1000L
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%d:%02d", mins, secs)
}
