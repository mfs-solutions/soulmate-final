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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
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
import com.example.ui.OtpPurpose
import com.example.data.SoulmateRepository
import com.example.data.authStateFlow
import com.example.ui.AuthNavEvent
import com.example.ui.AuthViewModel
import com.example.ui.SoulmateSessionViewModel
import com.example.ui.UiState
import com.example.ui.components.SoulmateAtmosphere
import com.example.ui.screens.ForgotPasswordScreen
import com.example.ui.screens.LandingScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.NewPasswordScreen
import com.example.ui.screens.OtpVerificationScreen
import com.example.ui.screens.OtherProfileImageViewerScreen
import com.example.ui.screens.OtherUserProfileScreen
import com.example.ui.screens.SignupDetailsScreen
import com.example.ui.screens.SignupScreen
import com.example.ui.screens.SoulmateHomeScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.UserSearchScreen
import com.example.ui.screens.UsernameScreen
import com.example.ui.theme.CoralRose
import com.example.ui.theme.EmeraldGreen
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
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
const val ROUTE_OTHER_PROFILE = "other_profile/{userId}"
const val ROUTE_OTHER_PROFILE_IMAGE_VIEWER = "other_profile_image_viewer/{userId}"
const val ROUTE_USER_SEARCH = "user_search"

@Composable
fun SoulmateAppRoot() {
    val navController = rememberNavController()
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    val authViewModel: AuthViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                AuthViewModel(authRepository = FirebaseAuthRepository(db = db, auth = auth))
            }
        },
    )

    val uiState by authViewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(authViewModel) {
        authViewModel.navEvents.collect { event ->
            when (event) {
                AuthNavEvent.ToLanding -> {
                    navController.navigate(ROUTE_LANDING) {
                        popUpTo(0) { inclusive = true }
                        launchSingleTop = true
                    }
                }
                AuthNavEvent.ToSignup -> {
                    if (!navController.popBackStack(ROUTE_SIGNUP, inclusive = false)) {
                        navController.navigate(ROUTE_SIGNUP) { launchSingleTop = true }
                    }
                }
                AuthNavEvent.ToSignupOtp -> {
                    navController.navigate(ROUTE_SIGNUP_OTP) { launchSingleTop = true }
                }
                AuthNavEvent.ToSignupDetails -> {
                    navController.navigate(ROUTE_SIGNUP_DETAILS) {
                        popUpTo(ROUTE_SIGNUP_OTP) { inclusive = true }
                        launchSingleTop = true
                    }
                }
                AuthNavEvent.ToUsername -> {
                    navController.navigate(ROUTE_USERNAME) { launchSingleTop = true }
                }
                AuthNavEvent.ToLogin -> {
                    navController.navigate(ROUTE_LOGIN) {
                        popUpTo(ROUTE_LANDING) { inclusive = false }
                        launchSingleTop = true
                    }
                }
                AuthNavEvent.ToForgotPassword -> {
                    if (!navController.popBackStack(ROUTE_FORGOT_PASSWORD, inclusive = false)) {
                        navController.navigate(ROUTE_FORGOT_PASSWORD) { launchSingleTop = true }
                    }
                }
                AuthNavEvent.ToForgotOtp -> {
                    navController.navigate(ROUTE_FORGOT_OTP) { launchSingleTop = true }
                }
                AuthNavEvent.ToNewPassword -> {
                    navController.navigate(ROUTE_NEW_PASSWORD) {
                        popUpTo(ROUTE_FORGOT_OTP) { inclusive = true }
                        launchSingleTop = true
                    }
                }
                AuthNavEvent.ToDashboard -> {
                    navController.navigate(ROUTE_DASHBOARD) {
                        popUpTo(0) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = ROUTE_SPLASH,
    ) {
        composable(route = ROUTE_SPLASH) {
            val app = LocalContext.current.applicationContext
            LaunchedEffect(Unit) {
                delay(1600L)
                val user = auth.currentUser
                var canEnterDashboard = false
                if (user != null) {
                    val databaseId = app.getString(R.string.firestore_database_id)
                    val repo = FirebaseAuthRepository(
                        db = FirebaseFirestore.getInstance(databaseId),
                        auth = auth,
                    )
                    val profile = repo.verifyActiveSession(user.uid).getOrNull()
                    if (profile != null && profile.emailVerified && profile.profileCompleted) {
                        canEnterDashboard = true
                    } else {
                        auth.signOut()
                    }
                }
                val target = if (canEnterDashboard) ROUTE_DASHBOARD else ROUTE_LANDING
                navController.navigate(target) {
                    popUpTo(ROUTE_SPLASH) { inclusive = true }
                    launchSingleTop = true
                }
            }
            SplashScreen()
        }

        composable(route = ROUTE_LANDING) {
            LandingScreen(
                onGetStartedClick = {
                    navController.navigate(ROUTE_SIGNUP) { launchSingleTop = true }
                },
                onExistingAccountClick = {
                    navController.navigate(ROUTE_LOGIN) { launchSingleTop = true }
                },
            )
        }

        composable(route = ROUTE_SIGNUP) {
            SignupScreen(
                uiState = uiState,
                onNameChange = authViewModel::onSignupNameChange,
                onEmailChange = authViewModel::onSignupEmailChange,
                onPasswordChange = authViewModel::onSignupPasswordChange,
                onNextClick = authViewModel::submitSignupStep1,
                onAlreadyHaveAccountClick = {
                    navController.navigate(ROUTE_LOGIN) {
                        popUpTo(ROUTE_LANDING) { inclusive = false }
                        launchSingleTop = true
                    }
                },
                onBackClick = { navController.popBackStack() },
            )
        }

        composable(route = ROUTE_SIGNUP_OTP) {
            OtpVerificationScreen(
                purpose = OtpPurpose.SIGNUP,
                targetEmail = uiState.signupMaskedEmail.ifBlank { uiState.email },
                otp = uiState.otp,
                otpError = uiState.otpError,
                secondsRemaining = uiState.otpSecondsRemaining,
                isResendEnabled = uiState.isResendEnabled,
                inlineStatusMessage = uiState.otpInlineMessage,
                inlineIsError = uiState.otpInlineIsError,
                overlayState = uiState.overlay,
                onOtpChange = authViewModel::onOtpChange,
                onResendClick = { authViewModel.resendOtp(OtpPurpose.SIGNUP) },
                onEditEmailClick = { authViewModel.editEmailFromOtp(OtpPurpose.SIGNUP) },
                onVerifyClick = { authViewModel.verifyOtp(OtpPurpose.SIGNUP) },
                onAlreadyHaveAccountClick = {
                    navController.navigate(ROUTE_LOGIN) {
                        popUpTo(ROUTE_LANDING) { inclusive = false }
                        launchSingleTop = true
                    }
                },
                onBackClick = { authViewModel.editEmailFromOtp(OtpPurpose.SIGNUP) },
            )
        }

        composable(route = ROUTE_SIGNUP_DETAILS) {
            SignupDetailsScreen(
                uiState = uiState,
                onGenderSelected = authViewModel::onGenderSelected,
                onDateOfBirthChange = authViewModel::onDateOfBirthChange,
                onNextClick = authViewModel::submitSignupDetails,
                onAlreadyHaveAccountClick = {
                    navController.navigate(ROUTE_LOGIN) {
                        popUpTo(ROUTE_LANDING) { inclusive = false }
                        launchSingleTop = true
                    }
                },
                onBackClick = {
                    if (!navController.popBackStack()) {
                        navController.navigate(ROUTE_SIGNUP) { launchSingleTop = true }
                    }
                },
            )
        }

        composable(route = ROUTE_USERNAME) {
            UsernameScreen(
                uiState = uiState,
                onUsernameChange = authViewModel::onUsernameChange,
                onNextClick = authViewModel::submitUsernameAndComplete,
                onAlreadyHaveAccountClick = {
                    navController.navigate(ROUTE_LOGIN) {
                        popUpTo(ROUTE_LANDING) { inclusive = false }
                        launchSingleTop = true
                    }
                },
                onBackClick = { navController.popBackStack() },
            )
        }

        composable(route = ROUTE_LOGIN) {
            LoginScreen(
                uiState = uiState,
                onIdentifierChange = authViewModel::onLoginIdentifierChange,
                onPasswordChange = authViewModel::onLoginPasswordChange,
                onForgotPasswordClick = {
                    navController.navigate(ROUTE_FORGOT_PASSWORD) { launchSingleTop = true }
                },
                onLoginClick = authViewModel::submitLogin,
                onCreateAccountClick = {
                    navController.navigate(ROUTE_SIGNUP) {
                        popUpTo(ROUTE_LANDING) { inclusive = false }
                        launchSingleTop = true
                    }
                },
                onBackClick = {
                    if (!navController.popBackStack(ROUTE_LANDING, inclusive = false)) {
                        navController.navigate(ROUTE_LANDING) { launchSingleTop = true }
                    }
                },
            )
        }

        composable(route = ROUTE_FORGOT_PASSWORD) {
            ForgotPasswordScreen(
                uiState = uiState,
                onIdentifierChange = authViewModel::onForgotIdentifierChange,
                onNextClick = authViewModel::submitForgotPassword,
                onBackToLoginClick = {
                    if (!navController.popBackStack(ROUTE_LOGIN, inclusive = false)) {
                        navController.navigate(ROUTE_LOGIN) { launchSingleTop = true }
                    }
                },
                onBackClick = { navController.popBackStack() },
            )
        }

        composable(route = ROUTE_FORGOT_OTP) {
            OtpVerificationScreen(
                purpose = OtpPurpose.FORGOT_PASSWORD,
                targetEmail = uiState.forgotMaskedTarget.ifBlank { uiState.forgotIdentifier },
                otp = uiState.otp,
                otpError = uiState.otpError,
                secondsRemaining = uiState.otpSecondsRemaining,
                isResendEnabled = uiState.isResendEnabled,
                inlineStatusMessage = uiState.otpInlineMessage,
                inlineIsError = uiState.otpInlineIsError,
                overlayState = uiState.overlay,
                onOtpChange = authViewModel::onOtpChange,
                onResendClick = { authViewModel.resendOtp(OtpPurpose.FORGOT_PASSWORD) },
                onEditEmailClick = { authViewModel.editEmailFromOtp(OtpPurpose.FORGOT_PASSWORD) },
                onVerifyClick = { authViewModel.verifyOtp(OtpPurpose.FORGOT_PASSWORD) },
                onAlreadyHaveAccountClick = null,
                onBackClick = { authViewModel.editEmailFromOtp(OtpPurpose.FORGOT_PASSWORD) },
            )
        }

        composable(route = ROUTE_NEW_PASSWORD) {
            NewPasswordScreen(
                uiState = uiState,
                onNewPasswordChange = authViewModel::onNewPasswordChange,
                onConfirmPasswordChange = authViewModel::onConfirmNewPasswordChange,
                onResetPasswordClick = authViewModel::submitNewPassword,
                onBackToLoginClick = {
                    if (!navController.popBackStack(ROUTE_LOGIN, inclusive = false)) {
                        navController.navigate(ROUTE_LOGIN) { launchSingleTop = true }
                    }
                },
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
                SplashScreen()
            } else {
                key(uid) {
                    AuthenticatedDashboardSession(
                        userId = uid,
                        onSignOutClick = authViewModel::signOut,
                        onViewUserProfile = { targetUid ->
                            navController.navigate("other_profile/$targetUid")
                        },
                        onSearchUsersClick = {
                            navController.navigate(ROUTE_USER_SEARCH)
                        },
                    )
                }
            }
        }

        composable(
            route = ROUTE_OTHER_PROFILE,
            arguments = listOf(navArgument("userId") { type = NavType.StringType }),
        ) { backStackEntry ->
            val targetUserId = backStackEntry.arguments?.getString("userId") ?: return@composable
            val currentAuthUser = auth.currentUser
            if (currentAuthUser == null) {
                LaunchedEffect(Unit) {
                    navController.navigate(ROUTE_LOGIN) {
                        popUpTo(ROUTE_LANDING) { inclusive = true }
                    }
                }
                return@composable
            }
            val userId = currentAuthUser.uid
            val app = LocalContext.current.applicationContext as Application
            val databaseId = app.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(databaseId)
            val sessionViewModel: SoulmateSessionViewModel = viewModel(
                key = "session_$userId",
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
            val profile = (profileState as? UiState.Success)?.data ?: return@composable

            OtherUserProfileScreen(
                targetUserId = targetUserId,
                currentUser = profile,
                onBackClick = { navController.popBackStack() },
                onOpenChat = { peerUid ->
                    sessionViewModel.startDirectChat(peerUid, profile) {
                        navController.popBackStack()
                    }
                },
                onOpenImageViewer = { uid ->
                    navController.navigate("other_profile_image_viewer/$uid")
                },
                onReportUser = { targetUid, reason, details ->
                    sessionViewModel.reportUser(targetUid, "", reason, details) {}
                },
                onBlockUser = { targetUid ->
                    sessionViewModel.toggleBlockUser(targetUid, "", false)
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
            route = ROUTE_OTHER_PROFILE_IMAGE_VIEWER,
            arguments = listOf(navArgument("userId") { type = NavType.StringType }),
        ) { backStackEntry ->
            val targetUserId = backStackEntry.arguments?.getString("userId") ?: return@composable
            val currentAuthUser = auth.currentUser ?: return@composable
            val userId = currentAuthUser.uid
            val app = LocalContext.current.applicationContext as Application
            val databaseId = app.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(databaseId)
            val sessionViewModel: SoulmateSessionViewModel = viewModel(
                key = "session_$userId",
                factory = viewModelFactory {
                    initializer {
                        SoulmateSessionViewModel(
                            repository = SoulmateRepository(db),
                            currentUserId = userId,
                        )
                    }
                },
            )

            OtherProfileImageViewerScreen(
                targetUserId = targetUserId,
                observeUserProfile = sessionViewModel::observeUserProfile,
                onBackClick = { navController.popBackStack() },
            )
        }

        composable(route = ROUTE_USER_SEARCH) {
            val currentAuthUser = auth.currentUser ?: return@composable
            val userId = currentAuthUser.uid
            val app = LocalContext.current.applicationContext as Application
            val databaseId = app.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(databaseId)
            val sessionViewModel: SoulmateSessionViewModel = viewModel(
                key = "session_$userId",
                factory = viewModelFactory {
                    initializer {
                        SoulmateSessionViewModel(
                            repository = SoulmateRepository(db),
                            currentUserId = userId,
                        )
                    }
                },
            )

            UserSearchScreen(
                currentUserId = userId,
                onBackClick = { navController.popBackStack() },
                onViewProfile = { targetUid ->
                    navController.navigate("other_profile/$targetUid")
                },
                onSearchUsers = sessionViewModel::searchUsers,
                observeFriendshipStatus = sessionViewModel::observeFriendshipStatus,
                onSendFriendRequest = sessionViewModel::sendFriendRequest,
                onCancelFriendRequest = sessionViewModel::cancelFriendRequest,
            )
        }
    }
}

@Composable
private fun AuthenticatedDashboardSession(
    userId: String,
    onSignOutClick: () -> Unit,
    onViewUserProfile: (String) -> Unit,
    onSearchUsersClick: () -> Unit,
) {
    val sessionViewModel: SoulmateSessionViewModel = viewModel(
        key = userId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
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
            SoulmateAtmosphere(showOrbitalRings = false) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = EmeraldGreen)
                }
            }
        }
        is UiState.Error -> {
            SoulmateAtmosphere(showOrbitalRings = false) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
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
        }
        is UiState.Success -> {
            val profile = state.data
            if (profile == null || !profile.emailVerified || !profile.profileCompleted) {
                LaunchedEffect(Unit) {
                    onSignOutClick()
                }
                SoulmateAtmosphere(showOrbitalRings = false) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = EmeraldGreen)
                    }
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
                    onViewUserProfile = onViewUserProfile,
                    onSearchUsersClick = onSearchUsersClick,
                    observeFriends = sessionViewModel::observeFriends,
                    observeIncomingFriendRequests = sessionViewModel::observeIncomingFriendRequests,
                    onAcceptFriendRequest = sessionViewModel::acceptFriendRequest,
                    onRejectFriendRequest = sessionViewModel::rejectFriendRequest,
                )
            }
        }
    }
}
