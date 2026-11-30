package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Message
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.FriendshipStatus
import com.example.data.UserProfile
import com.example.ui.theme.CoralRose
import com.example.ui.theme.HairlineDivider
import com.example.ui.theme.HotPinkAccent
import com.example.ui.theme.OledBlack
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
    onBlockUser: (String) -> Unit,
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
    val friendshipStatus by observeFriendshipStatus(currentUser.userId, targetUserId).collectAsState(initial = FriendshipStatus.NONE)
    val friendCount by observeFriendCount(targetUserId).collectAsState(initial = 0)

    var isActionInProgress by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var showBlockDialog by remember { mutableStateOf(false) }
    var reportReason by remember { mutableStateOf("Harassment") }
    val reportDetails by remember { mutableStateOf("") }

    val usernameDisplay = targetProfile?.username?.takeIf { it.isNotBlank() } ?: "soulmate_user"
    val nameDisplay = targetProfile?.name?.takeIf { it.isNotBlank() } ?: usernameDisplay
    val bioDisplay = targetProfile?.bio?.takeIf { it.isNotBlank() }
        ?: "Coffee, music and meaningful conversations. Introvert with a curious mind."
    val photoUrl = targetProfile?.photoUrl

    fun shareProfile() {
        val sendIntent = Intent().apply {
            action = Intent.ACTION_SEND
            putExtra(
                Intent.EXTRA_TEXT,
                "Check out $nameDisplay (@$usernameDisplay) on Soulmate! https://soulmate.app/user/$usernameDisplay"
            )
            type = "text/plain"
        }
        val shareIntent = Intent.createChooser(sendIntent, "Share Profile")
        context.startActivity(shareIntent)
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
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    modifier = Modifier.testTag("other_profile_username_header"),
                )
            },
            navigationIcon = {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier.testTag("other_profile_back_btn"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                    )
                }
            },
            actions = {
                IconButton(
                    onClick = { shareProfile() },
                    modifier = Modifier.testTag("other_profile_share_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "Share Profile",
                        tint = Color.White,
                    )
                }
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.testTag("other_profile_overflow_btn"),
                    ) {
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
                            modifier = Modifier.testTag("menu_report_user"),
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
                            modifier = Modifier.testTag("menu_block_user"),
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
            Spacer(modifier = Modifier.height(8.dp))

            // Profile Avatar with click to open full-screen viewer
            Box(
                modifier = Modifier
                    .size(140.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(HotPinkAccent, Color(0xFFFF5252), Color(0xFF9C27B0))
                        )
                    )
                    .padding(3.dp)
                    .clip(CircleShape)
                    .clickable {
                        onOpenImageViewer(targetUserId)
                    }
                    .testTag("other_profile_avatar"),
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

            // Name + Verified Badge
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = nameDisplay,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    modifier = Modifier.testTag("other_profile_name"),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Verified",
                    tint = Color(0xFF00A3FF),
                    modifier = Modifier.size(22.dp),
                )
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "@$usernameDisplay",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF8E8E93),
                modifier = Modifier.testTag("other_profile_handle"),
            )

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.People,
                    contentDescription = null,
                    tint = HotPinkAccent,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "$friendCount friends",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = HotPinkAccent,
                    modifier = Modifier.testTag("other_profile_friend_count"),
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Bio Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF141418),
                border = BorderStroke(1.dp, Color(0xFF23232C)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("other_profile_bio_card"),
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Description,
                        contentDescription = null,
                        tint = HotPinkAccent,
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column {
                        Text(
                            text = "Bio",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = bioDisplay,
                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                            color = Color(0xFFC0C0C8),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Dynamic Action Buttons: Friendship & Message
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                when (friendshipStatus) {
                    FriendshipStatus.FRIENDS -> {
                        Button(
                            onClick = {
                                isActionInProgress = true
                                onUnfriendUser(targetUserId)
                                isActionInProgress = false
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("unfriend_button"),
                            shape = RoundedCornerShape(25.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF24242F),
                                contentColor = CoralRose,
                            ),
                            border = BorderStroke(1.dp, CoralRose),
                        ) {
                            if (isActionInProgress) {
                                CircularProgressIndicator(color = CoralRose, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Rounded.PersonRemove, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Unfriend", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    FriendshipStatus.REQUEST_SENT -> {
                        Button(
                            onClick = {
                                isActionInProgress = true
                                onCancelFriendRequest(targetUserId)
                                isActionInProgress = false
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("cancel_request_button"),
                            shape = RoundedCornerShape(25.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF24242F),
                                contentColor = Color.White,
                            ),
                            border = BorderStroke(1.dp, Color(0xFF383848)),
                        ) {
                            if (isActionInProgress) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Cancel Request", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    FriendshipStatus.REQUEST_RECEIVED -> {
                        Button(
                            onClick = {
                                isActionInProgress = true
                                onAcceptFriendRequest(targetUserId)
                                isActionInProgress = false
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("accept_request_button"),
                            shape = RoundedCornerShape(25.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = HotPinkAccent,
                                contentColor = Color.White,
                            ),
                        ) {
                            if (isActionInProgress) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Accept", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    FriendshipStatus.NONE -> {
                        Button(
                            onClick = {
                                isActionInProgress = true
                                onSendFriendRequest(targetUserId)
                                isActionInProgress = false
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("add_friend_button"),
                            shape = RoundedCornerShape(25.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = HotPinkAccent,
                                contentColor = Color.White,
                            ),
                        ) {
                            if (isActionInProgress) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Add Friend", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = { onOpenChat(targetUserId) },
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("message_button"),
                    shape = RoundedCornerShape(25.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    border = BorderStroke(1.5.dp, HotPinkAccent),
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Message,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Message", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showReportDialog) {
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            title = { Text("Report User", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text("Select reason for reporting @$usernameDisplay:", color = Color(0xFFC0C0C8))
                    Spacer(modifier = Modifier.height(12.dp))
                    listOf("Harassment", "Spam", "Inappropriate Content", "Fake Account", "Other").forEach { reason ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { reportReason = reason }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = reportReason == reason,
                                onClick = { reportReason = reason },
                            )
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
                    Text("Cancel", color = Color.White)
                }
            },
            containerColor = Color(0xFF1E1E26),
        )
    }

    if (showBlockDialog) {
        AlertDialog(
            onDismissRequest = { showBlockDialog = false },
            title = { Text("Block User", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Are you sure you want to block @$usernameDisplay? They will no longer be able to message you or view your profile.",
                    color = Color(0xFFC0C0C8),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showBlockDialog = false
                        onBlockUser(targetUserId)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CoralRose),
                ) {
                    Text("Block")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBlockDialog = false }) {
                    Text("Cancel", color = Color.White)
                }
            },
            containerColor = Color(0xFF1E1E26),
        )
    }
}
