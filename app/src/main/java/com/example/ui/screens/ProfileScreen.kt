package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.math.MathUtils.clamp
import com.example.R
import com.example.data.UserProfile
import com.example.ui.HomeActionState
import com.example.ui.theme.CoralRose
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.HotPinkAccent
import com.example.ui.theme.OledBlack
import com.example.ui.validation.AuthValidators
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.Locale
import kotlin.math.min

private enum class ActiveProfileDialog {
    NAME,
    USERNAME,
    GENDER,
    DOB,
    BIO,
    VERIFY_ACCOUNT,
}

@Composable
fun ProfileTabContent(
    profile: UserProfile,
    actionState: HomeActionState,
    onBackClick: () -> Unit,
    onSignOutClick: () -> Unit,
    onUpdateName: (String, () -> Unit) -> Unit,
    onUpdateUsername: (String, () -> Unit) -> Unit,
    onUpdateGender: (String, () -> Unit) -> Unit,
    onUpdateDateOfBirth: (String, () -> Unit) -> Unit,
    onUpdateBio: (String, () -> Unit) -> Unit,
    onUpdatePhotoUrl: (String, () -> Unit) -> Unit,
    onRefreshVerification: ((Boolean) -> Unit) -> Unit,
    onClearBanner: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var activeDialog by remember { mutableStateOf<ActiveProfileDialog?>(null) }
    var isProcessingPhoto by remember { mutableStateOf(false) }
    var photoLocalError by remember { mutableStateOf<String?>(null) }
    var verifiedCheckResult by remember(profile.emailVerified) { mutableStateOf(profile.emailVerified) }

    val avatarBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = profile.photoUrl) {
        value = withContext(Dispatchers.IO) {
            decodeDataUriBitmap(profile.photoUrl)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null) {
            photoLocalError = null
            isProcessingPhoto = true
            coroutineScope.launch {
                val encodedResult = withContext(Dispatchers.IO) {
                    encodeAvatarDataUri(context, uri)
                }
                isProcessingPhoto = false
                encodedResult.fold(
                    onSuccess = { dataUrl ->
                        onUpdatePhotoUrl(dataUrl) {}
                    },
                    onFailure = { err ->
                        photoLocalError = err.localizedMessage ?: "Could not load selected photo."
                    },
                )
            }
        }
    }

    val launchPhotoPicker = {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
        )
    }

    val shareProfileText = stringResource(
        id = R.string.profile_share_text_format,
        profile.name,
        profile.username,
    )
    val shareChooserTitle = stringResource(id = R.string.profile_share_chooser_title)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(OledBlack)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Top Navigation Row: Back arrow + "Profile" on left, Sign-out icon on right
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 8.dp, top = 6.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("profile_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(id = R.string.cd_back),
                        tint = Color.White,
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(id = R.string.tab_profile),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = Color.White,
                )
            }

            IconButton(
                onClick = onSignOutClick,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("profile_sign_out_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ExitToApp,
                    contentDescription = stringResource(id = R.string.cd_sign_out),
                    tint = Color.White,
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AnimatedVisibility(visible = !actionState.bannerMessage.isNullOrBlank() || !photoLocalError.isNullOrBlank()) {
                val displayText = photoLocalError ?: actionState.bannerMessage.orEmpty()
                val isErr = photoLocalError != null || actionState.isBannerError
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = (if (isErr) CoralRose else EmeraldGreen).copy(alpha = 0.14f),
                    border = BorderStroke(
                        1.dp,
                        (if (isErr) CoralRose else EmeraldGreen).copy(alpha = 0.45f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 10.dp)
                        .clickable {
                            photoLocalError = null
                            onClearBanner()
                        },
                ) {
                    Text(
                        text = displayText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isErr) CoralRose else EmeraldGreen,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Avatar + Pink Camera Overlay Badge
            Box(
                modifier = Modifier
                    .size(124.dp)
                    .testTag("profile_avatar_picker"),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF1A1A22),
                    border = BorderStroke(2.dp, Color.White),
                    modifier = Modifier
                        .size(116.dp)
                        .clip(CircleShape)
                        .clickable(enabled = !isProcessingPhoto && !actionState.isSubmitting) {
                            launchPhotoPicker()
                        },
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        if (avatarBitmap != null) {
                            Image(
                                bitmap = avatarBitmap!!,
                                contentDescription = profile.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape),
                            )
                        } else {
                            Text(
                                text = profileInitials(profile.name.ifBlank { profile.username }),
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                ),
                            )
                        }
                        if (isProcessingPhoto) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.55f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(
                                    color = HotPinkAccent,
                                    modifier = Modifier.size(28.dp),
                                    strokeWidth = 2.5.dp,
                                )
                            }
                        }
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = HotPinkAccent,
                    border = BorderStroke(2.dp, Color.White),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 2.dp, bottom = 2.dp)
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable(enabled = !isProcessingPhoto && !actionState.isSubmitting) {
                            launchPhotoPicker()
                        }
                        .testTag("profile_camera_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.PhotoCamera,
                            contentDescription = stringResource(id = R.string.cd_change_photo),
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Name + Pencil
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { activeDialog = ActiveProfileDialog.NAME }
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .testTag("profile_edit_name_row"),
            ) {
                Text(
                    text = profile.name,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = stringResource(id = R.string.cd_edit_name),
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
            }

            // @username + Pencil
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { activeDialog = ActiveProfileDialog.USERNAME }
                    .padding(horizontal = 10.dp, vertical = 3.dp)
                    .testTag("profile_edit_username_row"),
            ) {
                Text(
                    text = "@${profile.username}",
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
                    color = Color(0xFFD2D2DC),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = stringResource(id = R.string.cd_edit_username),
                    tint = Color(0xFFD2D2DC),
                    modifier = Modifier.size(15.dp),
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Dark Bordered Details Card: Gender, Date of Birth, Bio
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF0A0A0D),
                border = BorderStroke(1.dp, Color(0xFF282832)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    ProfileDetailRow(
                        icon = Icons.Outlined.PersonOutline,
                        title = stringResource(id = R.string.field_gender_label),
                        value = profile.gender.ifBlank { "-" },
                        trailingIcon = Icons.Rounded.ChevronRight,
                        onClick = { activeDialog = ActiveProfileDialog.GENDER },
                        testTag = "profile_gender_row",
                    )

                    HorizontalDivider(
                        color = Color(0xFF22222A),
                        thickness = 0.8.dp,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )

                    ProfileDetailRow(
                        icon = Icons.Outlined.CalendarToday,
                        title = stringResource(id = R.string.field_dob_label),
                        value = formatDobForDisplay(profile.dateOfBirth),
                        trailingIcon = Icons.Rounded.ChevronRight,
                        onClick = { activeDialog = ActiveProfileDialog.DOB },
                        testTag = "profile_dob_row",
                    )

                    HorizontalDivider(
                        color = Color(0xFF22222A),
                        thickness = 0.8.dp,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )

                    ProfileDetailRow(
                        icon = Icons.Outlined.Description,
                        title = stringResource(id = R.string.field_bio_label),
                        value = profile.bio?.takeIf { it.isNotBlank() }
                            ?: stringResource(id = R.string.profile_bio_empty),
                        valueColor = if (profile.bio.isNullOrBlank()) Color(0xFF767680) else Color(0xFFA8A8B3),
                        trailingIcon = Icons.Outlined.Edit,
                        trailingTint = Color(0xFFD2D2DC),
                        maxValueLines = 3,
                        alignIconTop = true,
                        onClick = { activeDialog = ActiveProfileDialog.BIO },
                        testTag = "profile_bio_row",
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Outlined Dark Pill: Verify My Account
            OutlinedButton(
                onClick = {
                    verifiedCheckResult = profile.emailVerified
                    activeDialog = ActiveProfileDialog.VERIFY_ACCOUNT
                },
                shape = RoundedCornerShape(28.dp),
                border = BorderStroke(1.dp, Color(0xFF32323C)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color(0xFF0A0A0D),
                    contentColor = Color.White,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("profile_verify_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Verified,
                    contentDescription = null,
                    tint = HotPinkAccent,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = stringResource(id = R.string.profile_verify_account),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = Color.White,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Solid Hot Pink Pill: Share My Profile
            Button(
                onClick = {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, shareProfileText)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, shareChooserTitle))
                },
                shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = HotPinkAccent,
                    contentColor = Color.White,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("profile_share_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Share,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = stringResource(id = R.string.profile_share_button),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = Color.White,
                )
            }

            Spacer(modifier = Modifier.height(28.dp))
        }
    }

    when (activeDialog) {
        ActiveProfileDialog.NAME -> {
            EditSingleFieldDialog(
                title = stringResource(id = R.string.profile_edit_name_title),
                label = stringResource(id = R.string.field_name_label),
                initialValue = profile.name,
                maxLength = 60,
                isSubmitting = actionState.isSubmitting,
                validator = AuthValidators::validateName,
                onDismiss = { activeDialog = null },
                onSave = { value ->
                    onUpdateName(value) { activeDialog = null }
                },
            )
        }
        ActiveProfileDialog.USERNAME -> {
            EditSingleFieldDialog(
                title = stringResource(id = R.string.profile_edit_username_title),
                label = stringResource(id = R.string.field_username_label),
                initialValue = profile.username,
                maxLength = 40,
                isSubmitting = actionState.isSubmitting,
                transform = AuthValidators::sanitizeUsernameInput,
                validator = AuthValidators::validateUsername,
                onDismiss = { activeDialog = null },
                onSave = { value ->
                    onUpdateUsername(value) { activeDialog = null }
                },
            )
        }
        ActiveProfileDialog.GENDER -> {
            EditGenderDialog(
                currentGender = profile.gender,
                isSubmitting = actionState.isSubmitting,
                onDismiss = { activeDialog = null },
                onSave = { gender ->
                    onUpdateGender(gender) { activeDialog = null }
                },
            )
        }
        ActiveProfileDialog.DOB -> {
            EditSingleFieldDialog(
                title = stringResource(id = R.string.profile_edit_dob_title),
                label = stringResource(id = R.string.field_dob_label),
                initialValue = profile.dateOfBirth,
                maxLength = 10,
                keyboardType = KeyboardType.Number,
                isSubmitting = actionState.isSubmitting,
                transform = AuthValidators::formatDobDigits,
                validator = AuthValidators::validateDateOfBirth,
                onDismiss = { activeDialog = null },
                onSave = { value ->
                    onUpdateDateOfBirth(value) { activeDialog = null }
                },
            )
        }
        ActiveProfileDialog.BIO -> {
            EditSingleFieldDialog(
                title = stringResource(id = R.string.profile_edit_bio_title),
                label = stringResource(id = R.string.field_bio_label),
                initialValue = profile.bio.orEmpty(),
                maxLength = 200,
                singleLine = false,
                isSubmitting = actionState.isSubmitting,
                validator = { if (it.trim().length > 200) "Bio cannot exceed 200 characters." else null },
                onDismiss = { activeDialog = null },
                onSave = { value ->
                    onUpdateBio(value) { activeDialog = null }
                },
            )
        }
        ActiveProfileDialog.VERIFY_ACCOUNT -> {
            AccountVerificationDialog(
                email = profile.email,
                username = profile.username,
                isVerified = verifiedCheckResult,
                isSubmitting = actionState.isSubmitting,
                onRefresh = {
                    onRefreshVerification { verified -> verifiedCheckResult = verified }
                },
                onDismiss = { activeDialog = null },
            )
        }
        null -> Unit
    }
}

@Composable
private fun ProfileDetailRow(
    icon: ImageVector,
    title: String,
    value: String,
    trailingIcon: ImageVector,
    onClick: () -> Unit,
    testTag: String,
    valueColor: Color = Color(0xFFA8A8B3),
    trailingTint: Color = Color(0xFFD2D2DC),
    maxValueLines: Int = 1,
    alignIconTop: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = if (alignIconTop) Alignment.Top else Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = HotPinkAccent,
            modifier = Modifier
                .padding(top = if (alignIconTop) 2.dp else 0.dp)
                .size(21.dp),
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = Color.White,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 13.5.sp,
                    lineHeight = 19.sp,
                ),
                color = valueColor,
                maxLines = maxValueLines,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Icon(
            imageVector = trailingIcon,
            contentDescription = null,
            tint = trailingTint,
            modifier = Modifier
                .padding(top = if (alignIconTop) 2.dp else 0.dp)
                .size(19.dp),
        )
    }
}

@Composable
private fun EditSingleFieldDialog(
    title: String,
    label: String,
    initialValue: String,
    maxLength: Int,
    isSubmitting: Boolean,
    singleLine: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
    transform: (String) -> String = { it },
    validator: (String) -> String?,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var value by remember(initialValue) { mutableStateOf(initialValue) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = value,
                    onValueChange = { next ->
                        value = transform(next).take(maxLength)
                        errorMessage = null
                    },
                    label = { Text(label) },
                    singleLine = singleLine,
                    maxLines = if (singleLine) 1 else 4,
                    isError = errorMessage != null,
                    keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = CoralRose,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val err = validator(value)
                    if (err != null) {
                        errorMessage = err
                    } else {
                        onSave(value)
                    }
                },
                enabled = !isSubmitting,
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

@Composable
private fun EditGenderDialog(
    currentGender: String,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    val options = listOf(
        stringResource(id = R.string.gender_male),
        stringResource(id = R.string.gender_female),
        stringResource(id = R.string.gender_transmen),
        stringResource(id = R.string.gender_transwomen),
        stringResource(id = R.string.gender_prefer_not_to_say),
    )
    var selected by remember(currentGender) { mutableStateOf(currentGender) }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = { Text(stringResource(id = R.string.profile_edit_gender_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                options.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = !isSubmitting) { selected = option }
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = selected == option,
                            onClick = { if (!isSubmitting) selected = option },
                            colors = RadioButtonDefaults.colors(selectedColor = HotPinkAccent),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = option, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(selected) },
                enabled = selected.isNotBlank() && !isSubmitting,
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

@Composable
private fun AccountVerificationDialog(
    email: String,
    username: String,
    isVerified: Boolean,
    isSubmitting: Boolean,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Rounded.Verified,
                contentDescription = null,
                tint = if (isVerified) HotPinkAccent else CoralRose,
                modifier = Modifier.size(34.dp),
            )
        },
        title = { Text(stringResource(id = R.string.profile_verification_dialog_title)) },
        text = {
            Text(
                text = if (isVerified) {
                    stringResource(id = R.string.profile_verification_status_verified, email, username)
                } else {
                    stringResource(id = R.string.profile_verification_status_pending, email)
                },
                textAlign = TextAlign.Center,
            )
        },
        confirmButton = {
            Button(
                onClick = onRefresh,
                enabled = !isSubmitting,
                colors = ButtonDefaults.buttonColors(containerColor = HotPinkAccent),
            ) {
                Text(stringResource(id = R.string.profile_refresh_status))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) {
                Text(stringResource(id = R.string.status_dismiss))
            }
        },
    )
}

private fun formatDobForDisplay(dob: String): String {
    val parts = dob.trim().split("/")
    return if (parts.size == 3) {
        "${parts[0]} / ${parts[1]} / ${parts[2]}"
    } else {
        dob
    }
}

private fun profileInitials(title: String): String {
    val parts = title.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    return when {
        parts.isEmpty() -> "S"
        parts.size == 1 -> parts[0].take(1).uppercase(Locale.US)
        else -> (parts[0].take(1) + parts[1].take(1)).uppercase(Locale.US)
    }
}

private fun decodeDataUriBitmap(photoUrl: String?): ImageBitmap? {
    if (photoUrl.isNullOrBlank()) return null
    return runCatching {
        val base64Payload = if (photoUrl.startsWith("data:image")) {
            photoUrl.substringAfter("base64,", "")
        } else {
            return null
        }
        if (base64Payload.isBlank()) return null
        val bytes = Base64.decode(base64Payload, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    }.getOrNull()
}

private fun encodeAvatarDataUri(context: Context, uri: Uri): Result<String> {
    return runCatching {
        val rawBitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
        } ?: throw IllegalStateException("Unable to read selected photo.")

        val side = min(rawBitmap.width, rawBitmap.height).coerceAtLeast(1)
        val xOffset = (rawBitmap.width - side) / 2
        val yOffset = (rawBitmap.height - side) / 2
        val targetPx = clamp(side, 1, 256)
        val scale = targetPx.toFloat() / side.toFloat()
        val matrix = Matrix().apply { postScale(scale, scale) }

        val squareScaled = Bitmap.createBitmap(rawBitmap, xOffset, yOffset, side, side, matrix, true)
        if (squareScaled != rawBitmap) {
            rawBitmap.recycle()
        }

        val out = ByteArrayOutputStream()
        squareScaled.compress(Bitmap.CompressFormat.JPEG, 78, out)
        squareScaled.recycle()

        val encoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        "data:image/jpeg;base64,$encoded"
    }
}
