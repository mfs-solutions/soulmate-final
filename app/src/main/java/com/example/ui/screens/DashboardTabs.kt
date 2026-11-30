package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.collectAsState
import coil.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.flow.Flow
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.text.format.DateFormat
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.core.os.ConfigurationCompat
import com.example.R
import com.example.data.ChatRoom
import com.example.data.UserProfile
import com.example.ui.theme.CoralRose
import com.example.ui.theme.HairlineDivider
import com.example.ui.theme.HotPinkAccent
import com.example.ui.theme.NavBarSurface
import com.example.ui.theme.OledBlack
import com.example.ui.theme.PacificoFontFamily
import com.example.ui.theme.SearchSurface
import java.util.Locale

enum class DashboardTab {
    CHAT,
    FRIENDS,
    SETTINGS,
    PROFILE,
}

@Composable
fun SoulmateBottomNavBar(
    selectedTab: DashboardTab,
    onSelectTab: (DashboardTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val navShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    Surface(
        shape = navShape,
        color = NavBarSurface,
        border = BorderStroke(1.dp, Color(0xFF202028)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("dashboard_bottom_nav"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BottomNavTabItem(
                    label = stringResource(id = R.string.tab_chat),
                    selected = selectedTab == DashboardTab.CHAT,
                    selectedIcon = Icons.Filled.ChatBubble,
                    unselectedIcon = Icons.Outlined.ChatBubbleOutline,
                    onClick = { onSelectTab(DashboardTab.CHAT) },
                    testTag = "nav_tab_chat",
                    modifier = Modifier.weight(1f),
                )
                BottomNavTabItem(
                    label = stringResource(id = R.string.tab_friends),
                    selected = selectedTab == DashboardTab.FRIENDS,
                    selectedIcon = Icons.Rounded.People,
                    unselectedIcon = Icons.Outlined.People,
                    onClick = { onSelectTab(DashboardTab.FRIENDS) },
                    testTag = "nav_tab_friends",
                    modifier = Modifier.weight(1f),
                )
                BottomNavTabItem(
                    label = stringResource(id = R.string.tab_settings),
                    selected = selectedTab == DashboardTab.SETTINGS,
                    selectedIcon = Icons.Rounded.Settings,
                    unselectedIcon = Icons.Outlined.Settings,
                    onClick = { onSelectTab(DashboardTab.SETTINGS) },
                    testTag = "nav_tab_settings",
                    modifier = Modifier.weight(1f),
                )
                BottomNavTabItem(
                    label = stringResource(id = R.string.tab_profile),
                    selected = selectedTab == DashboardTab.PROFILE,
                    selectedIcon = Icons.Filled.AccountCircle,
                    unselectedIcon = Icons.Outlined.AccountCircle,
                    onClick = { onSelectTab(DashboardTab.PROFILE) },
                    testTag = "nav_tab_profile",
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun BottomNavTabItem(
    label: String,
    selected: Boolean,
    selectedIcon: ImageVector,
    unselectedIcon: ImageVector,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val contentColor = if (selected) HotPinkAccent else Color(0xFFA8A8B3)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp)
            .testTag(testTag),
    ) {
        Icon(
            imageVector = if (selected) selectedIcon else unselectedIcon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(25.dp),
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                letterSpacing = 0.1.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = contentColor,
            maxLines = 1,
        )
    }
}

@Composable
fun ChatTabHeader(
    onNewDirectChatClick: () -> Unit,
    onNewChannelClick: () -> Unit,
    onOpenSettingsClick: () -> Unit,
    onSignOutClick: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 20.dp, end = 6.dp, top = 8.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(id = R.string.app_name),
            fontFamily = PacificoFontFamily,
            fontSize = 26.sp,
            color = Color.White,
            modifier = Modifier.testTag("dashboard_header_title"),
        )

        Box {
            IconButton(
                onClick = { menuExpanded = true },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("chat_overflow_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = stringResource(id = R.string.cd_more_options),
                    tint = Color.White,
                )
            }

            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                modifier = Modifier.background(Color(0xFF18181F)),
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(id = R.string.menu_new_direct_chat), color = Color.White) },
                    onClick = {
                        menuExpanded = false
                        onNewDirectChatClick()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(id = R.string.menu_new_channel), color = Color.White) },
                    onClick = {
                        menuExpanded = false
                        onNewChannelClick()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(id = R.string.tab_settings), color = Color.White) },
                    onClick = {
                        menuExpanded = false
                        onOpenSettingsClick()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(id = R.string.dashboard_sign_out), color = CoralRose) },
                    onClick = {
                        menuExpanded = false
                        onSignOutClick()
                    },
                )
            }
        }
    }
}

@Composable
fun ChatSearchBox(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = SearchSurface,
        border = BorderStroke(1.dp, Color(0xFF272730)),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .height(46.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = Color(0xFF8E8E93),
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = stringResource(id = R.string.search_chats_placeholder),
                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                        color = Color(0xFF8E8E93),
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 15.sp,
                        color = Color.White,
                    ),
                    cursorBrush = SolidColor(HotPinkAccent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_chats_input"),
                )
            }
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(id = R.string.cd_clear_search),
                        tint = Color(0xFF8E8E93),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun WhatsAppChatListRow(
    room: ChatRoom,
    selected: Boolean,
    showDivider: Boolean,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (selected) Color(0xFF15151C) else OledBlack),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .testTag("chat_card_${room.id}"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val isChannel = room.memberUids.size <= 1
            Surface(
                shape = CircleShape,
                color = Color(0xFF1F1F26),
                border = BorderStroke(1.dp, Color(0xFF33333E)),
                modifier = Modifier.size(52.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isChannel) {
                        Icon(
                            imageVector = Icons.Rounded.Tag,
                            contentDescription = null,
                            tint = HotPinkAccent,
                            modifier = Modifier.size(22.dp),
                        )
                    } else {
                        Text(
                            text = initialsFor(room.title),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            ),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = room.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    val context = LocalContext.current
                    val configuration = LocalConfiguration.current
                    val locale = remember(configuration) {
                        ConfigurationCompat.getLocales(configuration)[0] ?: Locale.getDefault()
                    }
                    val is24Hour = DateFormat.is24HourFormat(context)
                    val formattedTime = remember(room.updatedAt, room.createdAt, locale, is24Hour) {
                        room.formattedActivityTimestamp(
                            locale = locale,
                            is24Hour = is24Hour,
                            bestPatternResolver = { loc, skeleton ->
                                DateFormat.getBestDateTimePattern(loc, skeleton)
                            },
                        )
                    }
                    Text(
                        text = formattedTime,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 12.sp,
                            letterSpacing = 0.sp,
                            fontWeight = FontWeight.Normal,
                        ),
                        color = Color(0xFF8E8E93),
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = room.lastMessage.ifBlank { "No messages yet" },
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                    color = Color(0xFF9898A2),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (showDivider) {
            HorizontalDivider(
                color = HairlineDivider,
                thickness = 0.8.dp,
                modifier = Modifier.padding(start = 82.dp, end = 16.dp),
            )
        }
    }
}

@Composable
fun FriendsTabContent(
    currentUserId: String,
    observeFriends: (String) -> Flow<List<UserProfile>>,
    observeIncomingFriendRequests: (String) -> Flow<List<UserProfile>>,
    onAcceptFriendRequest: (String) -> Unit,
    onRejectFriendRequest: (String) -> Unit,
    onViewProfile: (String) -> Unit,
    onFindFriendClick: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedSubTab by remember { mutableStateOf(0) } // 0: Friends, 1: Requests
    val friends by observeFriends(currentUserId).collectAsState(initial = emptyList())
    val requests by observeIncomingFriendRequests(currentUserId).collectAsState(initial = emptyList())

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(OledBlack)
            .statusBarsPadding(),
    ) {
        // Manage Friends Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier.testTag("manage_friends_back_btn"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Manage Friends",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                    ),
                    color = Color.White,
                )
            }

            IconButton(
                onClick = onFindFriendClick,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("manage_friends_search_btn"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Search Friends",
                    tint = Color.White,
                    modifier = Modifier.size(26.dp),
                )
            }
        }

        // Pill Tabs: Friends (N) vs Requests (M)
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = Color(0xFF14141A),
            border = BorderStroke(1.dp, Color(0xFF252530)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp)
                .height(48.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp),
            ) {
                // Friends tab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clip(RoundedCornerShape(24.dp))
                        .background(if (selectedSubTab == 0) HotPinkAccent else Color.Transparent)
                        .clickable { selectedSubTab = 0 }
                        .testTag("friends_subtab_friends"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Friends (${friends.size})",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                        ),
                        color = if (selectedSubTab == 0) Color.White else Color(0xFF9E9EA8),
                    )
                }

                // Requests tab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clip(RoundedCornerShape(24.dp))
                        .background(if (selectedSubTab == 1) HotPinkAccent else Color.Transparent)
                        .clickable { selectedSubTab = 1 }
                        .testTag("friends_subtab_requests"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Requests (${requests.size})",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                        ),
                        color = if (selectedSubTab == 1) Color.White else Color(0xFF9E9EA8),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (selectedSubTab == 0) {
            // Friends List
            if (friends.isEmpty()) {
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
                                imageVector = Icons.Rounded.People,
                                contentDescription = null,
                                tint = HotPinkAccent,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "No friends yet",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Search for friends by name or username to connect and chat!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFF9898A2),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        Button(
                            onClick = onFindFriendClick,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = HotPinkAccent,
                                contentColor = Color.White,
                            ),
                            shape = RoundedCornerShape(24.dp),
                        ) {
                            Text("Find Friends")
                        }
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 24.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(friends, key = { it.userId }) { friend ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onViewProfile(friend.userId) }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (!friend.photoUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = friend.photoUrl,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(CircleShape),
                                )
                            } else {
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFF22222B),
                                    border = BorderStroke(1.dp, Color(0xFF33333E)),
                                    modifier = Modifier.size(52.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = friend.name.take(1).uppercase().ifBlank { "U" },
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = HotPinkAccent,
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.width(14.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = friend.name.ifBlank { friend.username },
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "@${friend.username}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                                    color = Color(0xFF8E8E93),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            OutlinedButton(
                                onClick = { onViewProfile(friend.userId) },
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(1.dp, HotPinkAccent),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = HotPinkAccent),
                                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 0.dp),
                                modifier = Modifier.height(36.dp),
                            ) {
                                Text("View", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        HorizontalDivider(
                            color = HairlineDivider,
                            thickness = 0.5.dp,
                            modifier = Modifier.padding(start = 82.dp, end = 16.dp),
                        )
                    }
                }
            }
        } else {
            // Requests List
            if (requests.isEmpty()) {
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
                                imageVector = Icons.Rounded.PersonAdd,
                                contentDescription = null,
                                tint = HotPinkAccent,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "No pending requests",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "When someone sends you a friend request, it will show up here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFF9898A2),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 24.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(requests, key = { it.userId }) { req ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onViewProfile(req.userId) }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (!req.photoUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = req.photoUrl,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(CircleShape),
                                )
                            } else {
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFF22222B),
                                    border = BorderStroke(1.dp, Color(0xFF33333E)),
                                    modifier = Modifier.size(52.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = req.name.take(1).uppercase().ifBlank { "U" },
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = HotPinkAccent,
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.width(14.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = req.name.ifBlank { req.username },
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "@${req.username}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                                    color = Color(0xFF8E8E93),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.People,
                                        contentDescription = null,
                                        tint = Color(0xFF8E8E93),
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "${req.friendCount} friends",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF8E8E93),
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(6.dp))

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Button(
                                    onClick = { onAcceptFriendRequest(req.userId) },
                                    shape = RoundedCornerShape(20.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = HotPinkAccent,
                                        contentColor = Color.White,
                                    ),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                    modifier = Modifier.height(36.dp),
                                ) {
                                    Text("Accept", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }

                                Button(
                                    onClick = { onRejectFriendRequest(req.userId) },
                                    shape = RoundedCornerShape(20.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF22222B),
                                        contentColor = Color.White,
                                    ),
                                    border = BorderStroke(1.dp, Color(0xFF353542)),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                    modifier = Modifier.height(36.dp),
                                ) {
                                    Text("Reject", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }

                        HorizontalDivider(
                            color = HairlineDivider,
                            thickness = 0.5.dp,
                            modifier = Modifier.padding(start = 82.dp, end = 16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsTabContent(
    profile: UserProfile,
    onEditProfileClick: () -> Unit,
    onSignOutClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(OledBlack)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState()),
    ) {
        Text(
            text = stringResource(id = R.string.tab_settings),
            style = MaterialTheme.typography.headlineMedium,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
        )

        HorizontalDivider(color = HairlineDivider, thickness = 0.8.dp)

        Text(
            text = stringResource(id = R.string.settings_account_section),
            style = MaterialTheme.typography.labelLarge,
            color = HotPinkAccent,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 8.dp),
        )

        SettingsActionRow(
            icon = Icons.Rounded.VerifiedUser,
            title = "@${profile.username}",
            subtitle = profile.email,
            onClick = onEditProfileClick,
        )
        HorizontalDivider(color = HairlineDivider, thickness = 0.8.dp, modifier = Modifier.padding(horizontal = 20.dp))

        SettingsActionRow(
            icon = Icons.Rounded.Edit,
            title = stringResource(id = R.string.settings_edit_profile),
            subtitle = profile.bio?.takeIf { it.isNotBlank() } ?: profile.name,
            onClick = onEditProfileClick,
        )
        HorizontalDivider(color = HairlineDivider, thickness = 0.8.dp, modifier = Modifier.padding(horizontal = 20.dp))

        SettingsActionRow(
            icon = Icons.AutoMirrored.Rounded.Logout,
            title = stringResource(id = R.string.dashboard_sign_out),
            subtitle = "Sign out of Soulmate on this device",
            tint = CoralRose,
            onClick = onSignOutClick,
            testTag = "sign_out_button",
        )
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    tint: Color = Color.White,
    testTag: String = "",
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(24.dp),
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = tint,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF9898A2),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun initialsFor(title: String): String {
    val parts = title.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    return when {
        parts.isEmpty() -> "S"
        parts.size == 1 -> parts[0].take(1).uppercase(Locale.US)
        else -> (parts[0].take(1) + parts[1].take(1)).uppercase(Locale.US)
    }
}
