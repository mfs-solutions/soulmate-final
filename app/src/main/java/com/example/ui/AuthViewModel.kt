package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AuthRepository
import com.example.ui.validation.AuthValidators
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class OtpPurpose {
    SIGNUP,
    FORGOT_PASSWORD,
}

sealed interface AuthOverlayState {
    data object Hidden : AuthOverlayState

    data class Loading(
        val title: String,
        val subtitle: String = "Please wait while we connect securely…",
    ) : AuthOverlayState

    data class Success(
        val title: String,
        val message: String,
        val buttonLabel: String = "Continue",
        val autoAdvanceDelayMs: Long? = 1100L,
        val onProceed: () -> Unit,
    ) : AuthOverlayState

    data class Error(
        val title: String,
        val message: String,
        val primaryLabel: String = "Try Again",
        val onRetry: () -> Unit,
        val onDismiss: () -> Unit,
    ) : AuthOverlayState
}

sealed interface AuthNavEvent {
    data object ToSignup : AuthNavEvent
    data object ToSignupOtp : AuthNavEvent
    data object ToSignupDetails : AuthNavEvent
    data object ToUsername : AuthNavEvent
    data object ToLogin : AuthNavEvent
    data object ToForgotPassword : AuthNavEvent
    data object ToForgotOtp : AuthNavEvent
    data object ToNewPassword : AuthNavEvent
    data object ToDashboard : AuthNavEvent
    data object ToLanding : AuthNavEvent
}

data class AuthUiState(
    // Signup step 1
    val name: String = "",
    val nameError: String? = null,
    val email: String = "",
    val emailError: String? = null,
    val password: String = "",
    val passwordError: String? = null,

    // OTP shared fields
    val otp: String = "",
    val otpError: String? = null,
    val otpSecondsRemaining: Int = 60,
    val isResendEnabled: Boolean = false,
    val otpInlineMessage: String? = null,
    val otpInlineIsError: Boolean = false,

    // Signup OTP backend handles (in-memory only)
    val signupChallengeId: String = "",
    val signupMaskedEmail: String = "",
    val signupVerificationToken: String = "",

    // Forgot Password OTP backend handles (in-memory only)
    val forgotChallengeId: String = "",
    val forgotMaskedTarget: String = "",
    val forgotVerificationToken: String = "",

    // Signup step 3 (Details)
    val gender: String = "",
    val genderError: String? = null,
    val dateOfBirth: String = "",
    val dateOfBirthError: String? = null,

    // Signup step 4 (Username)
    val username: String = "",
    val usernameError: String? = null,

    // Login
    val loginIdentifier: String = "",
    val loginIdentifierError: String? = null,
    val loginPassword: String = "",
    val loginPasswordError: String? = null,

    // Forgot Password
    val forgotIdentifier: String = "",
    val forgotIdentifierError: String? = null,

    // New Password
    val newPassword: String = "",
    val newPasswordError: String? = null,
    val confirmNewPassword: String = "",
    val confirmNewPasswordError: String? = null,

    // Overlay
    val overlay: AuthOverlayState = AuthOverlayState.Hidden,
)

class AuthViewModel(
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    private val _navEvents = MutableSharedFlow<AuthNavEvent>(extraBufferCapacity = 8)
    val navEvents: SharedFlow<AuthNavEvent> = _navEvents.asSharedFlow()

    private var countdownJob: Job? = null

    private fun isBusy(): Boolean = _uiState.value.overlay is AuthOverlayState.Loading

    fun dismissOverlay() {
        _uiState.update { it.copy(overlay = AuthOverlayState.Hidden) }
    }

    // --- Signup Step 1 ---

    fun onSignupNameChange(value: String) {
        _uiState.update { it.copy(name = value.take(60), nameError = null) }
    }

    fun onSignupEmailChange(value: String) {
        _uiState.update { it.copy(email = value.trimStart(), emailError = null) }
    }

    fun onSignupPasswordChange(value: String) {
        _uiState.update { it.copy(password = value, passwordError = null) }
    }

    fun submitSignupStep1() {
        if (isBusy()) return
        val state = _uiState.value
        val nameErr = AuthValidators.validateName(state.name)
        val emailErr = AuthValidators.validateEmail(state.email)
        val passwordErr = AuthValidators.validateStrongPassword(state.password)

        if (nameErr != null || emailErr != null || passwordErr != null) {
            _uiState.update {
                it.copy(
                    nameError = nameErr,
                    emailError = emailErr,
                    passwordError = passwordErr,
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    overlay = AuthOverlayState.Loading(
                        title = "Sending verification code",
                        subtitle = "Delivering a 6-digit OTP to ${state.email.trim()}…",
                    ),
                )
            }

            authRepository.initiateSignup(
                name = state.name,
                email = state.email,
                password = state.password,
            ).fold(
                onSuccess = { dispatch ->
                    _uiState.update {
                        it.copy(
                            signupChallengeId = dispatch.challengeId,
                            signupMaskedEmail = dispatch.maskedTarget.ifBlank { state.email.trim() },
                            signupVerificationToken = "",
                            otp = "",
                            otpError = null,
                            otpInlineMessage = "We sent a 6-digit verification code to your email.",
                            otpInlineIsError = false,
                            overlay = AuthOverlayState.Hidden,
                        )
                    }
                    startResendCountdown(dispatch.cooldownSeconds)
                    _navEvents.tryEmit(AuthNavEvent.ToSignupOtp)
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            overlay = AuthOverlayState.Error(
                                title = "Could not send code",
                                message = error.localizedMessage ?: "Unable to initiate registration.",
                                onRetry = { submitSignupStep1() },
                                onDismiss = { dismissOverlay() },
                            ),
                        )
                    }
                },
            )
        }
    }

    // --- OTP Shared Handlers ---

    fun onOtpChange(value: String) {
        val digitsOnly = value.filter { it.isDigit() }.take(6)
        _uiState.update {
            it.copy(
                otp = digitsOnly,
                otpError = null,
                otpInlineMessage = null,
                otpInlineIsError = false,
            )
        }
    }

    fun editEmailFromOtp(purpose: OtpPurpose) {
        countdownJob?.cancel()
        when (purpose) {
            OtpPurpose.SIGNUP -> {
                // Keep name & email populated for quick correction, but clear password and tokens safely
                _uiState.update {
                    it.copy(
                        password = "",
                        passwordError = null,
                        otp = "",
                        otpError = null,
                        otpInlineMessage = null,
                        signupChallengeId = "",
                        signupVerificationToken = "",
                        overlay = AuthOverlayState.Hidden,
                    )
                }
                _navEvents.tryEmit(AuthNavEvent.ToSignup)
            }
            OtpPurpose.FORGOT_PASSWORD -> {
                _uiState.update {
                    it.copy(
                        otp = "",
                        otpError = null,
                        otpInlineMessage = null,
                        forgotChallengeId = "",
                        forgotVerificationToken = "",
                        overlay = AuthOverlayState.Hidden,
                    )
                }
                _navEvents.tryEmit(AuthNavEvent.ToForgotPassword)
            }
        }
    }

    fun resendOtp(purpose: OtpPurpose) {
        if (isBusy()) return
        val state = _uiState.value
        if (!state.isResendEnabled) return

        val challengeId = when (purpose) {
            OtpPurpose.SIGNUP -> state.signupChallengeId
            OtpPurpose.FORGOT_PASSWORD -> state.forgotChallengeId
        }
        if (challengeId.isBlank()) {
            _uiState.update {
                it.copy(
                    otpInlineMessage = "Verification session expired. Please restart.",
                    otpInlineIsError = true,
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    overlay = AuthOverlayState.Loading(
                        title = "Resending verification code",
                        subtitle = "Generating a fresh 6-digit code…",
                    ),
                )
            }

            authRepository.resendOtp(challengeId, purpose.name).fold(
                onSuccess = { dispatch ->
                    _uiState.update {
                        it.copy(
                            otp = "",
                            otpError = null,
                            otpInlineMessage = "A new 6-digit code has been sent. Previous codes are invalid.",
                            otpInlineIsError = false,
                            overlay = AuthOverlayState.Hidden,
                        )
                    }
                    startResendCountdown(dispatch.cooldownSeconds)
                },
                onFailure = { error ->
                    val message = error.localizedMessage ?: "Could not resend OTP."
                    _uiState.update {
                        it.copy(
                            otpInlineMessage = message,
                            otpInlineIsError = true,
                            overlay = AuthOverlayState.Error(
                                title = "Resend failed",
                                message = message,
                                onRetry = { resendOtp(purpose) },
                                onDismiss = { dismissOverlay() },
                            ),
                        )
                    }
                },
            )
        }
    }

    fun verifyOtp(purpose: OtpPurpose) {
        if (isBusy()) return
        val state = _uiState.value
        val otpErr = AuthValidators.validateOtp(state.otp)
        if (otpErr != null) {
            _uiState.update { it.copy(otpError = otpErr) }
            return
        }

        val challengeId = when (purpose) {
            OtpPurpose.SIGNUP -> state.signupChallengeId
            OtpPurpose.FORGOT_PASSWORD -> state.forgotChallengeId
        }
        if (challengeId.isBlank()) {
            _uiState.update {
                it.copy(
                    otpError = "Verification session expired. Please request a new code.",
                    otpInlineMessage = "Verification session expired. Please request a new code.",
                    otpInlineIsError = true,
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    overlay = AuthOverlayState.Loading(
                        title = "Verifying your code",
                        subtitle = "Checking verification code securely…",
                    ),
                )
            }

            authRepository.verifyOtp(challengeId, purpose.name, state.otp).fold(
                onSuccess = { verified ->
                    countdownJob?.cancel()
                    when (purpose) {
                        OtpPurpose.SIGNUP -> {
                            _uiState.update {
                                it.copy(
                                    signupVerificationToken = verified.verificationToken,
                                    otpError = null,
                                    otpInlineMessage = null,
                                    overlay = AuthOverlayState.Success(
                                        title = "Email verified",
                                        message = "Your email is confirmed. Let's complete your profile.",
                                        onProceed = {
                                            dismissOverlay()
                                            _navEvents.tryEmit(AuthNavEvent.ToSignupDetails)
                                        },
                                    ),
                                )
                            }
                        }
                        OtpPurpose.FORGOT_PASSWORD -> {
                            _uiState.update {
                                it.copy(
                                    forgotVerificationToken = verified.verificationToken,
                                    otpError = null,
                                    otpInlineMessage = null,
                                    overlay = AuthOverlayState.Success(
                                        title = "Account verified",
                                        message = "Set a strong new password for your account.",
                                        onProceed = {
                                            dismissOverlay()
                                            _navEvents.tryEmit(AuthNavEvent.ToNewPassword)
                                        },
                                    ),
                                )
                            }
                        }
                    }
                },
                onFailure = { error ->
                    val message = error.localizedMessage ?: "Verification failed."
                    _uiState.update {
                        it.copy(
                            otpError = message,
                            otpInlineMessage = message,
                            otpInlineIsError = true,
                            overlay = AuthOverlayState.Hidden,
                        )
                    }
                },
            )
        }
    }

    // --- Signup Step 3 (Details) ---

    fun onGenderSelected(gender: String) {
        _uiState.update { it.copy(gender = gender, genderError = null) }
    }

    fun onDateOfBirthChange(input: String) {
        val formatted = AuthValidators.formatDobDigits(input)
        _uiState.update { it.copy(dateOfBirth = formatted, dateOfBirthError = null) }
    }

    fun submitSignupDetails() {
        if (isBusy()) return
        val state = _uiState.value
        val genderErr = AuthValidators.validateGender(state.gender)
        val dobErr = AuthValidators.validateDateOfBirth(state.dateOfBirth)

        if (genderErr != null || dobErr != null) {
            _uiState.update {
                it.copy(
                    genderError = genderErr,
                    dateOfBirthError = dobErr,
                )
            }
            return
        }

        if (state.signupVerificationToken.isBlank()) {
            _uiState.update {
                it.copy(
                    overlay = AuthOverlayState.Error(
                        title = "Verification required",
                        message = "Please verify your email first before continuing.",
                        primaryLabel = "Back to Signup",
                        onRetry = {
                            dismissOverlay()
                            _navEvents.tryEmit(AuthNavEvent.ToSignup)
                        },
                        onDismiss = { dismissOverlay() },
                    ),
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    overlay = AuthOverlayState.Loading(
                        title = "Saving your details",
                        subtitle = "Validating profile details…",
                    ),
                )
            }
            authRepository.saveSignupDetails(
                verificationToken = state.signupVerificationToken,
                gender = state.gender,
                dateOfBirth = state.dateOfBirth,
            ).fold(
                onSuccess = {
                    _uiState.update { it.copy(overlay = AuthOverlayState.Hidden) }
                    _navEvents.tryEmit(AuthNavEvent.ToUsername)
                },
                onFailure = { error ->
                    val message = error.localizedMessage ?: "Please check your details."
                    val sessionGone = message.contains("session expired", ignoreCase = true) ||
                        message.contains("session is invalid", ignoreCase = true)
                    _uiState.update {
                        it.copy(
                            overlay = if (sessionGone) {
                                AuthOverlayState.Error(
                                    title = "Verification session ended",
                                    message = "Your verification session is no longer valid. Please start signup again from the beginning.",
                                    primaryLabel = "Start Signup Again",
                                    onRetry = {
                                        dismissOverlay()
                                        _navEvents.tryEmit(AuthNavEvent.ToSignup)
                                    },
                                    onDismiss = { dismissOverlay() },
                                )
                            } else {
                                AuthOverlayState.Error(
                                    title = "Could not save details",
                                    message = message,
                                    onRetry = { submitSignupDetails() },
                                    onDismiss = { dismissOverlay() },
                                )
                            },
                        )
                    }
                },
            )
        }
    }

    // --- Signup Step 4 (Username & Account Creation) ---

    fun onUsernameChange(raw: String) {
        val sanitized = AuthValidators.sanitizeUsernameInput(raw)
        _uiState.update { it.copy(username = sanitized, usernameError = null) }
    }

    fun submitUsernameAndComplete() {
        if (isBusy()) return
        val state = _uiState.value
        val usernameErr = AuthValidators.validateUsername(state.username)
        if (usernameErr != null) {
            _uiState.update { it.copy(usernameError = usernameErr) }
            return
        }

        if (state.signupVerificationToken.isBlank() || state.password.isBlank()) {
            _uiState.update {
                it.copy(
                    overlay = AuthOverlayState.Error(
                        title = "Session expired",
                        message = "Please restart signup so we can verify your account securely.",
                        primaryLabel = "Restart Signup",
                        onRetry = {
                            dismissOverlay()
                            _navEvents.tryEmit(AuthNavEvent.ToSignup)
                        },
                        onDismiss = { dismissOverlay() },
                    ),
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    overlay = AuthOverlayState.Loading(
                        title = "Creating your Soulmate account",
                        subtitle = "Reserving @${state.username.trim()} securely…",
                    ),
                )
            }

            authRepository.completeSignup(
                verificationToken = state.signupVerificationToken,
                name = state.name,
                email = state.email,
                password = state.password,
                gender = state.gender,
                dateOfBirth = state.dateOfBirth,
                username = state.username,
            ).fold(
                onSuccess = {
                    val handle = state.username.trim()
                    // Wipe plaintext credentials from memory immediately
                    _uiState.update {
                        it.copy(
                            password = "",
                            signupChallengeId = "",
                            signupVerificationToken = "",
                            overlay = AuthOverlayState.Success(
                                title = "Welcome to Soulmate",
                                message = "Your account @$handle is verified and ready.",
                                onProceed = {
                                    dismissOverlay()
                                    _navEvents.tryEmit(AuthNavEvent.ToDashboard)
                                },
                            ),
                        )
                    }
                },
                onFailure = { error ->
                    val message = error.localizedMessage ?: "Unable to complete registration."
                    val isTaken = message.contains("Username already used", ignoreCase = true)
                    val alreadyCreated = message.contains("already completed", ignoreCase = true) ||
                        message.contains("already exists. Please sign in", ignoreCase = true)
                    val sessionGone = message.contains("session expired", ignoreCase = true) ||
                        message.contains("session is invalid", ignoreCase = true)
                    _uiState.update {
                        it.copy(
                            usernameError = if (isTaken) message else it.usernameError,
                            overlay = when {
                                alreadyCreated -> AuthOverlayState.Error(
                                    title = "Account already created",
                                    message = "Your signup was completed earlier. Please sign in with your email and password.",
                                    primaryLabel = "Go to Sign In",
                                    onRetry = {
                                        dismissOverlay()
                                        _uiState.update { s ->
                                            s.copy(
                                                loginIdentifier = s.email.trim(),
                                                loginPassword = "",
                                            )
                                        }
                                        _navEvents.tryEmit(AuthNavEvent.ToLogin)
                                    },
                                    onDismiss = { dismissOverlay() },
                                )
                                sessionGone -> AuthOverlayState.Error(
                                    title = "Verification session ended",
                                    message = "Your verification session is no longer valid. Please start signup again from the beginning.",
                                    primaryLabel = "Start Signup Again",
                                    onRetry = {
                                        dismissOverlay()
                                        _navEvents.tryEmit(AuthNavEvent.ToSignup)
                                    },
                                    onDismiss = { dismissOverlay() },
                                )
                                else -> AuthOverlayState.Error(
                                    title = if (isTaken) "Username unavailable" else "Registration failed",
                                    message = message,
                                    onRetry = {
                                        if (isTaken) dismissOverlay() else submitUsernameAndComplete()
                                    },
                                    onDismiss = { dismissOverlay() },
                                )
                            },
                        )
                    }
                },
            )
        }
    }

    // --- Login ---

    fun onLoginIdentifierChange(value: String) {
        _uiState.update { it.copy(loginIdentifier = value.trimStart(), loginIdentifierError = null) }
    }

    fun onLoginPasswordChange(value: String) {
        _uiState.update { it.copy(loginPassword = value, loginPasswordError = null) }
    }

    fun submitLogin() {
        if (isBusy()) return
        val state = _uiState.value
        val idErr = AuthValidators.validateIdentifier(state.loginIdentifier)
        val passErr = AuthValidators.validateLoginPassword(state.loginPassword)

        if (idErr != null || passErr != null) {
            _uiState.update {
                it.copy(
                    loginIdentifierError = idErr,
                    loginPasswordError = passErr,
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    overlay = AuthOverlayState.Loading(
                        title = "Signing you in",
                        subtitle = "Verifying credentials securely…",
                    ),
                )
            }

            authRepository.loginWithIdentifier(
                identifier = state.loginIdentifier,
                password = state.loginPassword,
            ).fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            loginPassword = "",
                            overlay = AuthOverlayState.Success(
                                title = "Welcome back",
                                message = "You are now signed in to Soulmate.",
                                onProceed = {
                                    dismissOverlay()
                                    _navEvents.tryEmit(AuthNavEvent.ToDashboard)
                                },
                            ),
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            overlay = AuthOverlayState.Error(
                                title = "Sign in failed",
                                message = error.localizedMessage
                                    ?: "Invalid email/username or password.",
                                onRetry = { dismissOverlay() },
                                onDismiss = { dismissOverlay() },
                            ),
                        )
                    }
                },
            )
        }
    }

    // --- Forgot Password & Reset ---

    fun onForgotIdentifierChange(value: String) {
        _uiState.update { it.copy(forgotIdentifier = value.trimStart(), forgotIdentifierError = null) }
    }

    fun submitForgotPassword() {
        if (isBusy()) return
        val state = _uiState.value
        val idErr = AuthValidators.validateIdentifier(state.forgotIdentifier)
        if (idErr != null) {
            _uiState.update { it.copy(forgotIdentifierError = idErr) }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    overlay = AuthOverlayState.Loading(
                        title = "Checking account",
                        subtitle = "Sending password reset verification code…",
                    ),
                )
            }

            authRepository.initiateForgotPassword(state.forgotIdentifier).fold(
                onSuccess = { dispatch ->
                    _uiState.update {
                        it.copy(
                            forgotChallengeId = dispatch.challengeId,
                            forgotMaskedTarget = dispatch.maskedTarget.ifBlank { state.forgotIdentifier.trim() },
                            forgotVerificationToken = "",
                            otp = "",
                            otpError = null,
                            otpInlineMessage = "We sent a 6-digit verification code to your email.",
                            otpInlineIsError = false,
                            overlay = AuthOverlayState.Hidden,
                        )
                    }
                    startResendCountdown(dispatch.cooldownSeconds)
                    _navEvents.tryEmit(AuthNavEvent.ToForgotOtp)
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            overlay = AuthOverlayState.Error(
                                title = "Request failed",
                                message = error.localizedMessage ?: "Unable to initiate password reset.",
                                onRetry = { submitForgotPassword() },
                                onDismiss = { dismissOverlay() },
                            ),
                        )
                    }
                },
            )
        }
    }

    fun onNewPasswordChange(value: String) {
        _uiState.update { it.copy(newPassword = value, newPasswordError = null) }
    }

    fun onConfirmNewPasswordChange(value: String) {
        _uiState.update { it.copy(confirmNewPassword = value, confirmNewPasswordError = null) }
    }

    fun submitNewPassword() {
        if (isBusy()) return
        val state = _uiState.value
        val newErr = AuthValidators.validateStrongPassword(state.newPassword)
        val confirmErr = AuthValidators.validateConfirmPassword(state.newPassword, state.confirmNewPassword)

        if (newErr != null || confirmErr != null) {
            _uiState.update {
                it.copy(
                    newPasswordError = newErr,
                    confirmNewPasswordError = confirmErr,
                )
            }
            return
        }

        if (state.forgotVerificationToken.isBlank()) {
            _uiState.update {
                it.copy(
                    overlay = AuthOverlayState.Error(
                        title = "Authorization expired",
                        message = "Please verify your account again before resetting your password.",
                        primaryLabel = "Restart Reset",
                        onRetry = {
                            dismissOverlay()
                            _navEvents.tryEmit(AuthNavEvent.ToForgotPassword)
                        },
                        onDismiss = { dismissOverlay() },
                    ),
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    overlay = AuthOverlayState.Loading(
                        title = "Updating password",
                        subtitle = "Securing your account and revoking old sessions…",
                    ),
                )
            }

            authRepository.resetPasswordWithToken(
                verificationToken = state.forgotVerificationToken,
                newPassword = state.newPassword,
                confirmPassword = state.confirmNewPassword,
            ).fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            newPassword = "",
                            confirmNewPassword = "",
                            forgotChallengeId = "",
                            forgotVerificationToken = "",
                            otp = "",
                            loginPassword = "",
                            overlay = AuthOverlayState.Success(
                                title = "Password updated",
                                message = "Your password has been reset. Please sign in with your new password.",
                                onProceed = {
                                    dismissOverlay()
                                    _navEvents.tryEmit(AuthNavEvent.ToLogin)
                                },
                            ),
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            overlay = AuthOverlayState.Error(
                                title = "Password reset failed",
                                message = error.localizedMessage ?: "Unable to reset password.",
                                onRetry = { submitNewPassword() },
                                onDismiss = { dismissOverlay() },
                            ),
                        )
                    }
                },
            )
        }
    }

    // --- Session ---

    fun signOut() {
        countdownJob?.cancel()
        authRepository.signOut()
        _uiState.value = AuthUiState()
        _navEvents.tryEmit(AuthNavEvent.ToLanding)
    }

    private fun startResendCountdown(initialSeconds: Int = 60) {
        countdownJob?.cancel()
        val start = initialSeconds.coerceAtLeast(1)
        countdownJob = viewModelScope.launch {
            _uiState.update { it.copy(otpSecondsRemaining = start, isResendEnabled = false) }
            for (remaining in (start - 1) downTo 0) {
                delay(1000L)
                _uiState.update {
                    it.copy(
                        otpSecondsRemaining = remaining,
                        isResendEnabled = remaining == 0,
                    )
                }
            }
        }
    }

    override fun onCleared() {
        countdownJob?.cancel()
        super.onCleared()
    }
}
