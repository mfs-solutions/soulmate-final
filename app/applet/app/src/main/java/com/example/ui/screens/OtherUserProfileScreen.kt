package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Message
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.FriendshipStatus
import com.example.data.UserProfile
import com.example.ui.theme.HotPinkAccent
import com.example.ui.theme.OledBlack
import com.example.ui.theme.CoralRose
import com.example.ui.theme.HairlineDivider
import kotlinx.coroutines.flow.Flow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OtherUserProfileScreen(
    targetUserId: String,
    currentUser: UserProfile,
    onBackClick: () -> Unit,
    onOpenChat: (String) -> Unit,
    onOpenImageViewer: (String) -> Unit,
    onReportUser: (String, String, String) -> Unit,
    onBlockUser: (String, String) -> Unit,
    observeUserProfile: (String) -> Flow<UserProfile?>,
    observeFriendshipStatus: (String, String) -> Flow<FriendshipStatus>,
    observeFriendCount: (String) -> Flow<Int>,
    onSendFriendRequest: (String) -> Unit,
    onCancelFriendRequest: (String) -> Unit,
    onAcceptFriendRequest: (String) -> Unit,
    onUnfriendUser: (String) -> Unit,
) {
    val context = LocalContext.current
    val targetProfile by observeUserProfile(targetUserId).collectAsState(initial = null)
    val friendshipStatus by observeFriendshipStatus(currentUser.id, targetUserId).collectAsState(initial = FriendshipStatus.NONE)
    val friendCount by observeFriendCount(targetUserId).collectAsState(initial = 0)

    var menuExpanded by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var showBlockDialog by remember { mutableStateOf(false) }
    var reportReason by remember { mutableStateOf("Harassment") }
    val reportDetails by remember { mutableStateOf("") }

    val usernameDisplay = targetProfile?.username?.takeIf { it.isNotBlank() } ?: "soulmate_user"
    val nameDisplay = targetProfile?.name?.takeIf { it.isNotBlank() } ?: usernameDisplay
    val bioDisplay = targetProfile?.bio?.takeIf { it.isNotBlank() } ?: "Coffee, music and meaningful conversations. Introvert with a curious mind."
    val photoUrl = targetProfile?.photoUrl

    fun shareProfile() {
        val intent = Intent().apply {
            action = Intent.ACTION_SEND
            putExtra(Intent.EXTRA_TEXT, "Check out $nameDisplay (@$usernameDisplay) on Soulmate!")
            type = "text/plain"
        }
        context.startActivity(Intent.createChooser(intent, "Share Profile"))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBlack)
            .statusBarsPadding(),
    ) {
        TopAppBar(
            title = {
                Text(
                    text = "@$usernameDisplay",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                )
            },
            navigationIcon = {
                IconButton(onClick = onBackClick) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                    )
                }
            },
            actions = {
                IconButton(onClick = ::shareProfile) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "Share Profile",
                        tint = Color.White,
                    )
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Menu",
                            tint = Color.White,
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        modifier = Modifier.background(Color(0xFF1E1E24)),
                    ) {
                        DropdownMenuItem(
                            text = { Text("Report", color = Color.White) },
                            onClick = {
                                menuExpanded = false
                                showReportDialog = true
                            },
                            leadingIcon = {
                                Icon(Icons.Rounded.Flag, contentDescription = null, tint = CoralRose)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Block", color = CoralRose) },
                            onClick = {
                                menuExpanded = false
                                showBlockDialog = true
                            },
                            leadingIcon = {
                                Icon(Icons.Rounded.Block, contentDescription = null, tint = CoralRose)
                            },
                        )
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = OledBlack),
        )

        HorizontalDivider(color = HairlineDivider, thickness = 0.8.dp)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .size(136.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(HotPinkAccent, Color(0xFFFF5252), Color(0xFF9C27B0))
                        )
                    )
                    .padding(3.dp)
                    .clip(CircleShape)
                    .clickable {
                        if (!photoUrl.isNullOrBlank()) {
                            onOpenImageViewer(targetUserId)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (!photoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = photoUrl,
                        contentDescription = "Profile Photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape),
                    )
                } else {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF2C2C35),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = nameDisplay.take(1).uppercase(),
                                style = MaterialTheme.typography.headlineLarge,
                                color = HotPinkAccent,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = nameDisplay,
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                )
                if (targetProfile?.emailVerified == true) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Rounded.Verified,
                        contentDescription = "Verified",
                        tint = HotPinkAccent,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "@$usernameDisplay",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF9898A2),
            )

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "$friendCount friends",
                style = MaterialTheme.typography.bodyMedium,
                color = HotPinkAccent,
                fontWeight = FontWeight.SemiBold,
            )

            Spacer(modifier = Modifier.height(24.dp))

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF141418),
                border = BorderStroke(1.dp, HairlineDivider),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Description,
                        contentDescription = null,
                        tint = HotPinkAccent,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column {
                        Text(
                            text = "Bio",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = bioDisplay,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFC0C0C8),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (friendshipStatus) {
                    FriendshipStatus.FRIENDS -> {
                        Button(
                            onClick = { onUnfriendUser(targetUserId) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(24.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2C2C35), contentColor = CoralRose),
                            border = BorderStroke(1.dp, CoralRose),
                        ) {
                            Icon(Icons.Rounded.PersonRemove, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Unfriend", fontWeight = FontWeight.SemiBold)
                        }
                    }
                    FriendshipStatus.REQUEST_SENT -> {
                        Button(
                            onClick = { onCancelFriendRequest(targetUserId) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(24.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2C2C35), contentColor = Color.White),
                            border = BorderStroke(1.dp, HairlineDivider),
                        ) {
                            Icon(Icons.Rounded.PersonRemove, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Cancel Request", fontWeight = FontWeight.SemiBold)
                        }
                    }
                    FriendshipStatus.REQUEST_RECEIVED -> {
                        Button(
                            onClick = { onAcceptFriendRequest(targetUserId) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(24.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = HotPinkAccent, contentColor = Color.White),
                        ) {
                            Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Accept", fontWeight = FontWeight.SemiBold)
                        }
                    }
                    FriendshipStatus.NONE -> {
                        Button(
                            onClick = { onSendFriendRequest(targetUserId) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(24.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = HotPinkAccent, contentColor = Color.White),
                        ) {
                            Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Add Friend", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                OutlinedButton(
                    onClick = { onOpenChat(targetUserId) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    border = BorderStroke(1.dp, HotPinkAccent),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Message, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Message", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    if (showReportDialog) {
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            title = { Text("Report User") },
            text = {
                Column {
                    Text("Please select a reason for reporting this user:")
                    Spacer(modifier = Modifier.height(12.dp))
                    listOf("Harassment", "Spam", "Inappropriate Content", "Fake Account", "Other").forEach { reason ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { reportReason = reason }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = reportReason == reason, onClick = { reportReason = reason })
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(reason, color = Color.White)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showReportDialog = false
                        onReportUser(targetUserId, reportReason, reportDetails)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CoralRose),
                ) {
                    Text("Submit Report")
                }
            },
            dismissButton = {
                TextButton(onClick = { showReportDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    if (showBlockDialog) {
        AlertDialog(
            onDismissRequest = { showBlockDialog = false },
            title = { Text("Block User") },
            text = { Text("Are you sure you want to block @$usernameDisplay? They will no longer be able to message you or view your profile.") },
            confirmButton = {
                Button(
                    onClick = {
                        showBlockDialog = false
                        onBlockUser(targetUserId, "")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CoralRose),
                ) {
                    Text("Block")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBlockDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}
