package com.example.ui.navigation

import android.app.Application
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.data.FirebaseAuthRepository
import com.example.data.SoulmateRepository
import com.example.data.UserProfile
import com.example.data.authStateFlow
import com.example.ui.AuthNavEvent
import com.example.ui.AuthViewModel
import com.example.ui.SoulmateSessionViewModel
import com.example.ui.UiState
import com.example.ui.screens.*
import com.example.ui.theme.CoralRose
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.HotPinkAccent
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay

const val ROUTE_SPLASH = "splash"
const val ROUTE_LANDING = "landing"
const val ROUTE_SIGNUP = "signup"
const val ROUTE_SIGNUP_OTP = "signup_otp"
const val ROUTE_SIGNUP_DETAILS = "signup_details"
const val ROUTE_USERNAME = "username"
const val ROUTE_LOGIN = "login"
const val ROUTE_FORGOT_PASSWORD = "forgot_password"
const val ROUTE_FORGOT_OTP = "forgot_otp"
const val ROUTE_NEW_PASSWORD = "new_password"
const val ROUTE_DASHBOARD = "dashboard"

@Composable
fun SoulmateAppRoot() {
    val navController = rememberNavController()
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val authViewModel: AuthViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                AuthViewModel(FirebaseAuthRepository(db))
            }
        }
    )

    val navEvent by authViewModel.navEvent.collectAsStateWithLifecycle()
    LaunchedEffect(navEvent) {
        when (val event = navEvent) {
            null -> {}
            is AuthNavEvent.ToLanding -> {
                navController.navigate(ROUTE_LANDING) {
                    popUpTo(0) { inclusive = true }
                    launchSingleTop = true
                }
                authViewModel.consumeNavEvent()
            }
            is AuthNavEvent.ToSignup -> {
                navController.navigate(ROUTE_SIGNUP) { launchSingleTop = true }
                authViewModel.consumeNavEvent()
            }
            is AuthNavEvent.ToSignupOtp -> {
                navController.navigate(ROUTE_SIGNUP_OTP) { launchSingleTop = true }
                authViewModel.consumeNavEvent()
            }
            is AuthNavEvent.ToSignupDetails -> {
                navController.navigate(ROUTE_SIGNUP_DETAILS) {
                    popUpTo(ROUTE_SIGNUP_OTP) { inclusive = true }
                    launchSingleTop = true
                }
                authViewModel.consumeNavEvent()
            }
            is AuthNavEvent.ToUsername -> {
                navController.navigate(ROUTE_USERNAME) { launchSingleTop = true }
                authViewModel.consumeNavEvent()
            }
            is AuthNavEvent.ToLogin -> {
                navController.navigate(ROUTE_LOGIN) {
                    popUpTo(ROUTE_LANDING) { inclusive = false }
                    launchSingleTop = true
                }
                authViewModel.consumeNavEvent()
            }
            is AuthNavEvent.ToForgotPassword -> {
                navController.navigate(ROUTE_FORGOT_PASSWORD) { launchSingleTop = true }
                authViewModel.consumeNavEvent()
            }
            is AuthNavEvent.ToForgotOtp -> {
                navController.navigate(ROUTE_FORGOT_OTP) { launchSingleTop = true }
                authViewModel.consumeNavEvent()
            }
            is AuthNavEvent.ToNewPassword -> {
                navController.navigate(ROUTE_NEW_PASSWORD) {
                    popUpTo(ROUTE_FORGOT_OTP) { inclusive = true }
                    launchSingleTop = true
                }
                authViewModel.consumeNavEvent()
            }
            is AuthNavEvent.ToDashboard -> {
                navController.navigate(ROUTE_DASHBOARD) {
                    popUpTo(0) { inclusive = true }
                    launchSingleTop = true
                }
                authViewModel.consumeNavEvent()
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = ROUTE_SPLASH,
    ) {
        composable(route = ROUTE_SPLASH) {
            var canEnterDashboard by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                delay(600)
                canEnterDashboard = currentUser != null
            }
            SplashScreen(
                onTimeout = {
                    val target = if (canEnterDashboard) ROUTE_DASHBOARD else ROUTE_LANDING
                    navController.navigate(target) {
                        popUpTo(ROUTE_SPLASH) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(route = ROUTE_LANDING) {
            LandingScreen(
                onGetStartedClick = { navController.navigate(ROUTE_SIGNUP) { launchSingleTop = true } },
                onSignInClick = { navController.navigate(ROUTE_LOGIN) { launchSingleTop = true } },
            )
        }

        composable(route = ROUTE_SIGNUP) {
            SignupScreen(
                viewModel = authViewModel,
                onBackClick = { navController.popBackStack() },
                onNavigateToLogin = { navController.navigate(ROUTE_LOGIN) { popUpTo(ROUTE_LANDING) { inclusive = false }; launchSingleTop = true } },
            )
        }

        composable(route = ROUTE_SIGNUP_OTP) {
            OtpVerificationScreen(
                viewModel = authViewModel,
                purpose = OtpPurpose.SIGNUP,
                onBackClick = { navController.popBackStack() },
            )
        }

        composable(route = ROUTE_SIGNUP_DETAILS) {
            SignupDetailsScreen(
                viewModel = authViewModel,
                onBackClick = {
                    if (!navController.popBackStack()) {
                        navController.navigate(ROUTE_SIGNUP) { launchSingleTop = true }
                    }
                },
            )
        }

        composable(route = ROUTE_USERNAME) {
            UsernameScreen(
                viewModel = authViewModel,
                onBackClick = { navController.popBackStack() },
            )
        }

        composable(route = ROUTE_LOGIN) {
            LoginScreen(
                viewModel = authViewModel,
                onBackClick = { navController.popBackStack() },
                onForgotPasswordClick = { navController.navigate(ROUTE_FORGOT_PASSWORD) { launchSingleTop = true } },
                onRegisterClick = { navController.navigate(ROUTE_SIGNUP) { popUpTo(ROUTE_LANDING) { inclusive = false }; launchSingleTop = true } },
            )
        }

        composable(route = ROUTE_FORGOT_PASSWORD) {
            ForgotPasswordScreen(
                viewModel = authViewModel,
                onBackClick = { navController.popBackStack() },
            )
        }

        composable(route = ROUTE_FORGOT_OTP) {
            OtpVerificationScreen(
                viewModel = authViewModel,
                purpose = OtpPurpose.FORGOT_PASSWORD,
                onBackClick = { navController.popBackStack() },
            )
        }

        composable(route = ROUTE_NEW_PASSWORD) {
            NewPasswordScreen(
                viewModel = authViewModel,
                onBackClick = { navController.popBackStack() },
            )
        }

        composable(route = ROUTE_DASHBOARD) {
            val uid = currentUser?.uid
            if (uid == null) {
                LaunchedEffect(Unit) {
                    navController.navigate(ROUTE_LANDING) {
                        popUpTo(0) { inclusive = true }
                        launchSingleTop = true
                    }
                }
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = EmeraldGreen)
                }
            } else {
                key(uid) {
                    AuthenticatedDashboardSession(
                        userId = uid,
                        onSignOutClick = {
                            auth.signOut()
                            navController.navigate(ROUTE_LANDING) {
                                popUpTo(0) { inclusive = true }
                                launchSingleTop = true
                            }
                        },
                        onOpenOtherProfile = { peerUid ->
                            navController.navigate("other_profile/$peerUid")
                        },
                    )
                }
            }
        }

        composable(
            route = "other_profile/{userId}",
            arguments = listOf(navArgument("userId") { type = NavType.StringType }),
        ) { backStackEntry ->
            val targetUserId = backStackEntry.arguments?.getString("userId") ?: return@composable
            val currentAuthUser = FirebaseAuth.getInstance().currentUser
            if (currentAuthUser == null) {
                LaunchedEffect(Unit) { navController.navigate(ROUTE_LOGIN) { popUpTo(ROUTE_LANDING) { inclusive = true }; launchSingleTop = true } }
                return@composable
            }
            val userId = currentAuthUser.uid
            val app = LocalContext.current.applicationContext as Application
            val databaseId = app.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(databaseId)
            val sessionViewModel: SoulmateSessionViewModel = viewModel(
                factory = object : ViewModelProvider.Factory {
                    override fun <T : ViewModel> create(modelClass: Class<T>): T {
                        @Suppress("UNCHECKED_CAST")
                        return SoulmateSessionViewModel(
                            repository = SoulmateRepository(db),
                            currentUserId = userId,
                        ) as T
                    }
                }
            )
            val profileState by sessionViewModel.profileState.collectAsStateWithLifecycle()
            val profile = (profileState as? UiState.Success)?.data ?: return@composable

            OtherUserProfileScreen(
                targetUserId = targetUserId,
                currentUser = profile,
                onBackClick = { navController.popBackStack() },
                onOpenChat = { peerUid ->
                    sessionViewModel.startDirectChat(peerUid, profile) { chatId ->
                        navController.popBackStack()
                    }
                },
                onOpenImageViewer = { uid ->
                    navController.navigate("other_profile_image_viewer/$uid")
                },
                onReportUser = sessionViewModel::reportUser,
                onBlockUser = { targetUid, chatId ->
                    sessionViewModel.toggleBlockUser(targetUid, chatId)
                },
                observeUserProfile = sessionViewModel::observeUserProfile,
                observeFriendshipStatus = sessionViewModel::observeFriendshipStatus,
                observeFriendCount = sessionViewModel::observeFriendCount,
                onSendFriendRequest = sessionViewModel::sendFriendRequest,
                onCancelFriendRequest = sessionViewModel::cancelFriendRequest,
                onAcceptFriendRequest = sessionViewModel::acceptFriendRequest,
                onUnfriendUser = sessionViewModel::unfriendUser,
            )
        }

        composable(
            route = "other_profile_image_viewer/{userId}",
            arguments = listOf(navArgument("userId") { type = NavType.StringType }),
        ) { backStackEntry ->
            val targetUserId = backStackEntry.arguments?.getString("userId") ?: return@composable
            val currentAuthUser = FirebaseAuth.getInstance().currentUser ?: return@composable
            val userId = currentAuthUser.uid
            val app = LocalContext.current.applicationContext as Application
            val databaseId = app.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(databaseId)
            val sessionViewModel: SoulmateSessionViewModel = viewModel(
                factory = object : ViewModelProvider.Factory {
                    override fun <T : ViewModel> create(modelClass: Class<T>): T {
                        @Suppress("UNCHECKED_CAST")
                        return SoulmateSessionViewModel(
                            repository = SoulmateRepository(db),
                            currentUserId = userId,
                        ) as T
                    }
                }
            )

            OtherProfileImageViewerScreen(
                targetUserId = targetUserId,
                observeUserProfile = sessionViewModel::observeUserProfile,
                onBackClick = { navController.popBackStack() },
            )
        }
    }
}

@Composable
private fun AuthenticatedDashboardSession(
    userId: String,
    onSignOutClick: () -> Unit,
    onOpenOtherProfile: (String) -> Unit,
) {
    val app = LocalContext.current.applicationContext as Application
    val databaseId = app.getString(R.string.firestore_database_id)
    val db = FirebaseFirestore.getInstance(databaseId)
    val sessionViewModel: SoulmateSessionViewModel = viewModel(
        key = userId,
        factory = viewModelFactory {
            initializer {
                SoulmateSessionViewModel(
                    repository = SoulmateRepository(db),
                    currentUserId = userId,
                )
            }
        },
    )

    val profileState by sessionViewModel.profileState.collectAsStateWithLifecycle()
    when (val state = profileState) {
        UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = EmeraldGreen)
            }
        }
        is UiState.Error -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, CoralRose.copy(alpha = 0.5f)),
                    modifier = Modifier.widthIn(max = 420.dp),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(24.dp),
                    ) {
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodyLarge,
                            color = CoralRose,
                            textAlign = TextAlign.Center,
                        )
                        Button(
                            onClick = onSignOutClick,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen),
                        ) {
                            Text(stringResource(id = R.string.dashboard_sign_out))
                        }
                    }
                }
            }
        }
        is UiState.Success -> {
            val profile = state.data
            if (profile == null || !profile.emailVerified || !profile.profileCompleted) {
                LaunchedEffect(Unit) {
                    onSignOutClick()
                }
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = EmeraldGreen)
                }
            } else {
                val context = LocalContext.current
                val chatsState by sessionViewModel.chatsState.collectAsStateWithLifecycle()
                val messagesState by sessionViewModel.messagesState.collectAsStateWithLifecycle()
                val actionState by sessionViewModel.actionState.collectAsStateWithLifecycle()
                val peerPresence by sessionViewModel.peerPresence.collectAsStateWithLifecycle()
                val typingUsers by sessionViewModel.typingUsers.collectAsStateWithLifecycle()
                val isPeerBlocked by sessionViewModel.isPeerBlocked.collectAsStateWithLifecycle()
                val pendingMedia by sessionViewModel.pendingMedia.collectAsStateWithLifecycle()

                SoulmateHomeScreen(
                    profile = profile,
                    chatsState = chatsState,
                    messagesState = messagesState,
                    actionState = actionState,
                    peerPresence = peerPresence,
                    typingUsers = typingUsers,
                    isPeerBlocked = isPeerBlocked,
                    pendingMedia = pendingMedia,
                    onSelectChat = sessionViewModel::selectChat,
                    onStartDirectChat = { handle, onOpened ->
                        sessionViewModel.startDirectChat(handle, profile) { onOpened() }
                    },
                    onCreateChannel = { title, onCreated ->
                        sessionViewModel.createChannel(title, profile) { onCreated() }
                    },
                    onDraftChanged = { room, draft ->
                        sessionViewModel.onDraftChanged(room, profile, draft)
                    },
                    onClearTyping = { room ->
                        sessionViewModel.clearTypingStatus(
                            chatId = room.id,
                            memberUids = room.memberUids,
                            senderName = profile.name.ifBlank { profile.username },
                        )
                    },
                    onSendMessage = { room, text, onSent ->
                        sessionViewModel.sendMessage(room, profile, text, onSent)
                    },
                    onDeleteMessage = sessionViewModel::deleteMessage,
                    onSetOwnPresence = sessionViewModel::setOwnPresence,
                    onSetPendingMedia = sessionViewModel::setPendingMedia,
                    onAddPendingMedia = sessionViewModel::appendPendingMedia,
                    onRemovePendingMedia = sessionViewModel::removePendingMedia,
                    onClearPendingMedia = sessionViewModel::clearPendingMedia,
                    onOpenMediaPreview = sessionViewModel::openMediaPreview,
                    onCloseMediaPreview = sessionViewModel::closeMediaPreview,
                    onOpenImageCrop = sessionViewModel::openImageCrop,
                    onCloseImageCrop = sessionViewModel::closeImageCrop,
                    onApplyCroppedImage = sessionViewModel::applyCroppedImage,
                    onTogglePreviewViewOnce = sessionViewModel::togglePreviewViewOnce,
                    onSendPendingMedia = { room ->
                        sessionViewModel.sendPendingMediaBatch(context, room) {}
                    },
                    onSendDirectAttachments = { room, items ->
                        sessionViewModel.sendDirectAttachmentBatch(context, room, items)
                    },
                    onOpenMediaViewer = sessionViewModel::openMediaViewer,
                    onCloseMediaViewer = sessionViewModel::closeMediaViewer,
                    onForwardViewerMedia = sessionViewModel::forwardViewerMedia,
                    onSendLocation = { room, lat, lng, addr, isLive, dur ->
                        sessionViewModel.sendLocation(room, profile, lat, lng, addr, isLive, dur) {}
                    },
                    onUpdateLiveLocation = sessionViewModel::updateLiveLocation,
                    onStopLiveLocation = sessionViewModel::stopLiveLocation,
                    onClearChat = sessionViewModel::clearChat,
                    onDeleteChat = { chatId -> sessionViewModel.deleteChat(chatId) {} },
                    onReportUser = sessionViewModel::reportUser,
                    onToggleBlockUser = sessionViewModel::toggleBlockUser,
                    onUpdateProfile = sessionViewModel::updateProfile,
                    onUpdateName = sessionViewModel::updateName,
                    onUpdateUsername = sessionViewModel::updateUsername,
                    onUpdateGender = sessionViewModel::updateGender,
                    onUpdateDateOfBirth = sessionViewModel::updateDateOfBirth,
                    onUpdateBio = sessionViewModel::updateBio,
                    onUpdatePhotoUrl = sessionViewModel::updatePhotoUrl,
                    onRefreshVerification = sessionViewModel::refreshVerificationStatus,
                    onShowError = sessionViewModel::showErrorBanner,
                    onClearBanner = sessionViewModel::clearBanner,
                    onSignOutClick = onSignOutClick,
                    onOpenOtherProfile = onOpenOtherProfile,
                )
            }
        }
    }
}
