package com.example

import com.example.data.AuthRepository
import com.example.data.OtpDispatchResult
import com.example.data.OtpVerifyResult
import com.example.data.UserProfile
import com.example.data.unauthenticatedMessage
import com.example.ui.AuthNavEvent
import com.example.ui.AuthOverlayState
import com.example.ui.AuthViewModel
import com.example.ui.OtpPurpose
import com.example.ui.validation.AuthValidators
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Calendar

@OptIn(ExperimentalCoroutinesApi::class)
class AuthValidatorsAndViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `validateDateOfBirth enforces valid calendar dates, rejects future dates, and enforces minimum age 18`() {
        assertNotNull(AuthValidators.validateDateOfBirth("31/02/1999"))
        assertNotNull(AuthValidators.validateDateOfBirth("01/01/2099"))

        val underageCal = Calendar.getInstance().apply { add(Calendar.YEAR, -17) }
        val underageDob = String.format(
            "%02d/%02d/%04d",
            underageCal.get(Calendar.DAY_OF_MONTH),
            underageCal.get(Calendar.MONTH) + 1,
            underageCal.get(Calendar.YEAR),
        )
        val underageErr = AuthValidators.validateDateOfBirth(underageDob)
        assertTrue(underageErr?.contains("18") == true)

        val adultCal = Calendar.getInstance().apply { add(Calendar.YEAR, -20) }
        val adultDob = String.format(
            "%02d/%02d/%04d",
            adultCal.get(Calendar.DAY_OF_MONTH),
            adultCal.get(Calendar.MONTH) + 1,
            adultCal.get(Calendar.YEAR),
        )
        assertNull(AuthValidators.validateDateOfBirth(adultDob))
    }

    @Test
    fun `validateUsername enforces length 5 to 40 and alphanumeric underscores only`() {
        assertNotNull(AuthValidators.validateUsername("abcd"))
        assertNotNull(AuthValidators.validateUsername("a".repeat(41)))
        assertNotNull(AuthValidators.validateUsername("alex@morgan"))
        assertNull(AuthValidators.validateUsername("alex_morgan_2026"))
        assertEquals("alex_morgan", AuthValidators.sanitizeUsernameInput("alex morgan"))
    }

    @Test
    fun `editEmailFromOtp clears password safely while preserving name and email`() = runTest(testDispatcher) {
        val fakeRepo = FakeAuthRepository()
        val vm = AuthViewModel(fakeRepo)

        vm.onSignupNameChange("Alex Morgan")
        vm.onSignupEmailChange("alex@example.com")
        vm.onSignupPasswordChange("StrongPass1")
        vm.submitSignupStep1()
        testDispatcher.scheduler.runCurrent()

        assertEquals("ch_signup_1", vm.uiState.value.signupChallengeId)
        vm.editEmailFromOtp(OtpPurpose.SIGNUP)

        assertEquals("Alex Morgan", vm.uiState.value.name)
        assertEquals("alex@example.com", vm.uiState.value.email)
        assertEquals("", vm.uiState.value.password)
        assertEquals("", vm.uiState.value.signupChallengeId)
    }

    @Test
    fun `signup workflow completes verification, enforces username uniqueness, and clears password`() = runTest(testDispatcher) {
        val fakeRepo = FakeAuthRepository(takenUsernames = mutableSetOf("taken_user"))
        val vm = AuthViewModel(fakeRepo)

        vm.onSignupNameChange("Alex Morgan")
        vm.onSignupEmailChange("alex@example.com")
        vm.onSignupPasswordChange("StrongPass1")
        vm.submitSignupStep1()
        testDispatcher.scheduler.runCurrent()

        vm.onOtpChange("123456")
        vm.verifyOtp(OtpPurpose.SIGNUP)
        testDispatcher.scheduler.runCurrent()
        assertTrue(vm.uiState.value.signupVerificationToken.isNotBlank())
        vm.dismissOverlay()

        vm.onGenderSelected("Female")
        vm.onDateOfBirthChange("15061998")
        vm.submitSignupDetails()
        testDispatcher.scheduler.runCurrent()

        // Taken username returns backend uniqueness error
        vm.onUsernameChange("Taken_User")
        vm.submitUsernameAndComplete()
        testDispatcher.scheduler.runCurrent()
        assertTrue(vm.uiState.value.overlay is AuthOverlayState.Error)
        assertEquals("Username already used. Create another one.", vm.uiState.value.usernameError)
        vm.dismissOverlay()

        // Available username completes signup and wipes in-memory password
        vm.onUsernameChange("alex_morgan_98")
        vm.submitUsernameAndComplete()
        testDispatcher.scheduler.runCurrent()
        assertTrue(vm.uiState.value.overlay is AuthOverlayState.Success)
        assertEquals("", vm.uiState.value.password)
        assertEquals("", vm.uiState.value.signupVerificationToken)
    }

    @Test
    fun `forgot password workflow clears sensitive state after password reset`() = runTest(testDispatcher) {
        val fakeRepo = FakeAuthRepository()
        val vm = AuthViewModel(fakeRepo)

        vm.onForgotIdentifierChange("alex_morgan")
        vm.submitForgotPassword()
        testDispatcher.scheduler.runCurrent()
        assertEquals("ch_forgot_1", vm.uiState.value.forgotChallengeId)

        vm.onOtpChange("654321")
        vm.verifyOtp(OtpPurpose.FORGOT_PASSWORD)
        testDispatcher.scheduler.runCurrent()
        assertEquals("tok_forgot_1", vm.uiState.value.forgotVerificationToken)
        vm.dismissOverlay()

        vm.onNewPasswordChange("NewStrongPass9")
        vm.onConfirmNewPasswordChange("NewStrongPass9")
        vm.submitNewPassword()
        advanceUntilIdle()

        assertEquals("", vm.uiState.value.newPassword)
        assertEquals("", vm.uiState.value.confirmNewPassword)
        assertEquals("", vm.uiState.value.forgotVerificationToken)
    }

    @Test
    fun `unknown reset account shows error and does not navigate to OTP`() = runTest(testDispatcher) {
        val vm = AuthViewModel(FakeAuthRepository(forgotFailure = "No users found, try again."))
        val events = mutableListOf<AuthNavEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.navEvents.toList(events) }

        vm.onForgotIdentifierChange("unknown@example.com")
        vm.submitForgotPassword()
        testDispatcher.scheduler.runCurrent()

        val overlay = vm.uiState.value.overlay as AuthOverlayState.Error
        assertEquals("No users found, try again.", overlay.message)
        assertTrue(events.isEmpty())
        assertEquals("", vm.uiState.value.forgotChallengeId)
    }

    @Test
    fun `generic unauthenticated message is friendly while credential error is retained`() {
        assertEquals("We couldn't verify the app. Please try again later.", unauthenticatedMessage("Unauthenticated"))
        assertEquals("We couldn't verify the app. Please try again later.", unauthenticatedMessage(""))
        assertEquals("Invalid email/username or password.", unauthenticatedMessage("Invalid email/username or password."))
    }
}

private class FakeAuthRepository(
    private val takenUsernames: MutableSet<String> = mutableSetOf(),
    private val forgotFailure: String? = null,
) : AuthRepository {
    override fun currentUid(): String? = null

    override suspend fun initiateSignup(
        name: String,
        email: String,
        password: String,
    ): Result<OtpDispatchResult> = Result.success(
        OtpDispatchResult("ch_signup_1", email, 300, 60),
    )

    override suspend fun resendOtp(
        challengeId: String,
        purpose: String,
    ): Result<OtpDispatchResult> = Result.success(
        OtpDispatchResult(challengeId, "", 300, 60),
    )

    override suspend fun verifyOtp(
        challengeId: String,
        purpose: String,
        otp: String,
    ): Result<OtpVerifyResult> = Result.success(
        OtpVerifyResult(
            verificationToken = if (purpose == "SIGNUP") "tok_signup_1" else "tok_forgot_1",
            purpose = purpose,
            expiresInSeconds = 900,
        ),
    )

    override suspend fun saveSignupDetails(
        verificationToken: String,
        gender: String,
        dateOfBirth: String,
    ): Result<Unit> = Result.success(Unit)

    override suspend fun completeSignup(
        verificationToken: String,
        name: String,
        email: String,
        password: String,
        gender: String,
        dateOfBirth: String,
        username: String,
    ): Result<String> {
        val normalized = username.lowercase()
        if (!takenUsernames.add(normalized)) {
            return Result.failure(IllegalStateException("Username already used. Create another one."))
        }
        return Result.success("uid_new_1")
    }

    override suspend fun loginWithIdentifier(
        identifier: String,
        password: String,
    ): Result<String> = Result.success("uid_1")

    override suspend fun initiateForgotPassword(identifier: String): Result<OtpDispatchResult> =
        forgotFailure?.let { Result.failure(IllegalStateException(it)) }
            ?: Result.success(OtpDispatchResult("ch_forgot_1", "al***@example.com", 300, 60))

    override suspend fun resetPasswordWithToken(
        verificationToken: String,
        newPassword: String,
        confirmPassword: String,
    ): Result<Unit> = Result.success(Unit)

    override suspend fun verifyActiveSession(uid: String): Result<UserProfile?> =
        Result.success(null)

    override fun signOut() = Unit
}
