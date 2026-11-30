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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.FriendshipStatus
import com.example.data.UserProfile
import com.example.ui.theme.HairlineDivider
import com.example.ui.theme.HotPinkAccent
import com.example.ui.theme.OledBlack
import com.example.ui.theme.SearchSurface
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

@Composable
fun UserSearchScreen(
    currentUserId: String,
    onBackClick: () -> Unit,
    onViewProfile: (String) -> Unit,
    onSearchUsers: (String, (List<UserProfile>) -> Unit) -> Unit,
    observeFriendshipStatus: (String, String) -> Flow<FriendshipStatus>,
    onSendFriendRequest: (String) -> Unit,
    onCancelFriendRequest: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<UserProfile>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    var visibleLimit by remember { mutableIntStateOf(20) }
    var loadingActionUserIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val scope = rememberCoroutineScope()
    var searchJob by remember { mutableStateOf<Job?>(null) }

    fun performSearch(query: String) {
        searchJob?.cancel()
        if (query.trim().isEmpty()) {
            searchResults = emptyList()
            isSearching = false
            return
        }
        searchJob = scope.launch {
            delay(250L) // debounce input typing
            isSearching = true
            onSearchUsers(query) { results ->
                searchResults = results
                visibleLimit = 20
                isSearching = false
            }
        }
    }

    LaunchedEffect(searchQuery) {
        performSearch(searchQuery)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(OledBlack)
            .statusBarsPadding(),
    ) {
        // Search Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier.testTag("user_search_back_btn"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White,
                )
            }

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = SearchSurface,
                border = BorderStroke(1.dp, Color(0xFF272730)),
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp),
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
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Search by name or @username...",
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                                color = Color(0xFF8E8E93),
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 15.sp,
                                color = Color.White,
                            ),
                            cursorBrush = SolidColor(HotPinkAccent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("user_search_input"),
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { searchQuery = "" },
                            modifier = Modifier.size(30.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear",
                                tint = Color(0xFF8E8E93),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = HairlineDivider, thickness = 0.8.dp)

        if (isSearching) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    color = HotPinkAccent,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(40.dp),
                )
            }
        } else if (searchQuery.isNotBlank() && searchResults.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "No users found for \"$searchQuery\"",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Try searching by exact name or handle",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF8E8E93),
                    )
                }
            }
        } else if (searchQuery.isBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Type a name or username to find new friends",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color(0xFF8E8E93),
                )
            }
        } else {
            val visibleItems = searchResults.take(visibleLimit)
            val hasMore = searchResults.size > visibleLimit

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 8.dp),
            ) {
                items(visibleItems, key = { it.userId }) { user ->
                    val status by observeFriendshipStatus(currentUserId, user.userId)
                        .collectAsState(initial = FriendshipStatus.NONE)
                    val isLoading = loadingActionUserIds.contains(user.userId)

                    UserSearchResultRow(
                        user = user,
                        friendshipStatus = status,
                        isLoadingAction = isLoading,
                        onClick = { onViewProfile(user.userId) },
                        onViewClick = { onViewProfile(user.userId) },
                        onAddFriendClick = {
                            loadingActionUserIds = loadingActionUserIds + user.userId
                            onSendFriendRequest(user.userId)
                            scope.launch {
                                delay(600L)
                                loadingActionUserIds = loadingActionUserIds - user.userId
                            }
                        },
                        onCancelRequestClick = {
                            loadingActionUserIds = loadingActionUserIds + user.userId
                            onCancelFriendRequest(user.userId)
                            scope.launch {
                                delay(600L)
                                loadingActionUserIds = loadingActionUserIds - user.userId
                            }
                        },
                    )
                    HorizontalDivider(
                        color = HairlineDivider,
                        thickness = 0.5.dp,
                        modifier = Modifier.padding(start = 76.dp, end = 16.dp),
                    )
                }

                if (hasMore) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Button(
                                onClick = { visibleLimit += 20 },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF22222B),
                                    contentColor = Color.White,
                                ),
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier.testTag("see_more_users_btn"),
                            ) {
                                Text(
                                    text = "See more (${searchResults.size - visibleLimit} remaining)",
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UserSearchResultRow(
    user: UserProfile,
    friendshipStatus: FriendshipStatus,
    isLoadingAction: Boolean,
    onClick: () -> Unit,
    onViewClick: () -> Unit,
    onAddFriendClick: () -> Unit,
    onCancelRequestClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // User Avatar
        if (!user.photoUrl.isNullOrBlank()) {
            AsyncImage(
                model = user.photoUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape),
            )
        } else {
            Surface(
                shape = CircleShape,
                color = Color(0xFF22222B),
                border = BorderStroke(1.dp, Color(0xFF33333E)),
                modifier = Modifier.size(50.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = user.name.take(1).uppercase().ifBlank { user.username.take(1).uppercase() }.ifBlank { "U" },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = HotPinkAccent,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = user.name.ifBlank { user.username },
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
                text = "@${user.username}",
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                color = Color(0xFF8E8E93),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        // Action Button: View (if friends), Cancel (if requested), Add Friend (if not friends)
        when (friendshipStatus) {
            FriendshipStatus.FRIENDS -> {
                OutlinedButton(
                    onClick = onViewClick,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.2.dp, HotPinkAccent),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = HotPinkAccent),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(36.dp)
                        .defaultMinSize(minWidth = 92.dp)
                        .testTag("search_view_btn_${user.userId}"),
                ) {
                    Text("View", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
            FriendshipStatus.REQUEST_SENT -> {
                Button(
                    onClick = onCancelRequestClick,
                    enabled = !isLoadingAction,
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF22222B),
                        contentColor = Color.White,
                        disabledContainerColor = Color(0xFF22222B),
                        disabledContentColor = Color.White,
                    ),
                    border = BorderStroke(1.dp, Color(0xFF383848)),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(36.dp)
                        .defaultMinSize(minWidth = 92.dp)
                        .testTag("search_cancel_btn_${user.userId}"),
                ) {
                    if (isLoadingAction) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp),
                        )
                    } else {
                        Text("Cancel", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            FriendshipStatus.REQUEST_RECEIVED -> {
                OutlinedButton(
                    onClick = onViewClick,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, HotPinkAccent),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = HotPinkAccent),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(36.dp)
                        .defaultMinSize(minWidth = 92.dp)
                        .testTag("search_review_btn_${user.userId}"),
                ) {
                    Text("Review", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
            FriendshipStatus.NONE -> {
                Button(
                    onClick = onAddFriendClick,
                    enabled = !isLoadingAction,
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = HotPinkAccent,
                        contentColor = Color.White,
                        disabledContainerColor = HotPinkAccent.copy(alpha = 0.8f),
                        disabledContentColor = Color.White,
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(36.dp)
                        .defaultMinSize(minWidth = 92.dp)
                        .testTag("search_add_friend_btn_${user.userId}"),
                ) {
                    if (isLoadingAction) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp),
                        )
                    } else {
                        Icon(
                            Icons.Rounded.PersonAdd,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Add Friend", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
