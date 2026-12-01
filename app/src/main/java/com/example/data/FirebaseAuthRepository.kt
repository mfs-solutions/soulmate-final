package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import com.google.firebase.functions.functions
import kotlinx.coroutines.tasks.await
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

internal fun unauthenticatedMessage(rawMessage: String): String =
    if (rawMessage.isBlank() || rawMessage.equals("unauthenticated", ignoreCase = true)) {
        "We couldn't verify the app. Please try again later."
    } else {
        rawMessage
    }

data class OtpDispatchResult(
    val challengeId: String,
    val maskedTarget: String,
    val expiresInSeconds: Int,
    val cooldownSeconds: Int,
)

data class OtpVerifyResult(
    val verificationToken: String,
    val purpose: String,
    val expiresInSeconds: Int,
)

interface AuthRepository {
    fun currentUid(): String?
    suspend fun initiateSignup(name: String, email: String, password: String): Result<OtpDispatchResult>
    suspend fun resendOtp(challengeId: String, purpose: String): Result<OtpDispatchResult>
    suspend fun verifyOtp(challengeId: String, purpose: String, otp: String): Result<OtpVerifyResult>
    suspend fun saveSignupDetails(verificationToken: String, gender: String, dateOfBirth: String): Result<Unit>
    suspend fun completeSignup(
        verificationToken: String,
        name: String,
        email: String,
        password: String,
        gender: String,
        dateOfBirth: String,
        username: String,
    ): Result<String>
    suspend fun loginWithIdentifier(identifier: String, password: String): Result<String>
    suspend fun initiateForgotPassword(identifier: String): Result<OtpDispatchResult>
    suspend fun resetPasswordWithToken(
        verificationToken: String,
        newPassword: String,
        confirmPassword: String,
    ): Result<Unit>
    suspend fun verifyActiveSession(uid: String): Result<UserProfile?>
    fun signOut()
}

class FirebaseAuthRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val functions: FirebaseFunctions = Firebase.functions(FUNCTIONS_REGION),
) : AuthRepository {

    override fun currentUid(): String? = auth.currentUser?.uid?.takeIf { it.isNotBlank() }

    override suspend fun initiateSignup(
        name: String,
        email: String,
        password: String,
    ): Result<OtpDispatchResult> = callFunction(
        name = "initiateSignup",
        payload = mapOf(
            "name" to name.trim(),
            "email" to email.trim(),
            "password" to password,
        ),
    ) { map ->
        OtpDispatchResult(
            challengeId = map["challengeId"] as? String
                ?: throw IllegalStateException("Missing challenge ID from server."),
            maskedTarget = map["maskedEmail"] as? String ?: email.trim(),
            expiresInSeconds = (map["expiresInSeconds"] as? Number)?.toInt() ?: 300,
            cooldownSeconds = (map["cooldownSeconds"] as? Number)?.toInt() ?: 60,
        )
    }

    override suspend fun resendOtp(
        challengeId: String,
        purpose: String,
    ): Result<OtpDispatchResult> = callFunction(
        name = "resendOtp",
        payload = mapOf(
            "challengeId" to challengeId,
            "purpose" to purpose,
        ),
    ) { map ->
        OtpDispatchResult(
            challengeId = map["challengeId"] as? String ?: challengeId,
            maskedTarget = "",
            expiresInSeconds = (map["expiresInSeconds"] as? Number)?.toInt() ?: 300,
            cooldownSeconds = (map["cooldownSeconds"] as? Number)?.toInt() ?: 60,
        )
    }

    override suspend fun verifyOtp(
        challengeId: String,
        purpose: String,
        otp: String,
    ): Result<OtpVerifyResult> = callFunction(
        name = "verifyOtp",
        payload = mapOf(
            "challengeId" to challengeId,
            "purpose" to purpose,
            "otp" to otp.trim(),
        ),
    ) { map ->
        OtpVerifyResult(
            verificationToken = map["verificationToken"] as? String
                ?: throw IllegalStateException("Missing verification token from server."),
            purpose = map["purpose"] as? String ?: purpose,
            expiresInSeconds = (map["expiresInSeconds"] as? Number)?.toInt() ?: 900,
        )
    }

    override suspend fun saveSignupDetails(
        verificationToken: String,
        gender: String,
        dateOfBirth: String,
    ): Result<Unit> = callFunction(
        name = "saveSignupDetails",
        payload = mapOf(
            "verificationToken" to verificationToken,
            "gender" to gender.trim(),
            "dateOfBirth" to dateOfBirth.trim(),
        ),
    ) {
        Unit
    }

    override suspend fun completeSignup(
        verificationToken: String,
        name: String,
        email: String,
        password: String,
        gender: String,
        dateOfBirth: String,
        username: String,
    ): Result<String> {
        val result = callFunction(
            name = "completeSignup",
            payload = mapOf(
                "verificationToken" to verificationToken,
                "name" to name.trim(),
                "email" to email.trim(),
                "password" to password,
                "gender" to gender.trim(),
                "dateOfBirth" to dateOfBirth.trim(),
                "username" to username.trim(),
            ),
        ) { map ->
            // The account exists at this point even if the server could not mint a
            // custom token (IAM/signBlob outage) — treat it as created with a null token.
            val customToken = map["customToken"] as? String
            val uid = map["uid"] as? String
                ?: throw IllegalStateException("Account created but UID was missing.")
            customToken to uid
        }

        val (customToken, uid) = result.getOrElse { return Result.failure(it) }
        return try {
            if (!customToken.isNullOrBlank()) {
                auth.signInWithCustomToken(customToken).await()
            } else {
                // Server could not mint a custom token but the account was created —
                // fall back to normal credential sign-in so the user is never stranded.
                auth.signInWithEmailAndPassword(email.trim(), password).await()
            }
            Result.success(uid)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapAuthException(e)))
        }
    }

    override suspend fun loginWithIdentifier(
        identifier: String,
        password: String,
    ): Result<String> {
        val trimmed = identifier.trim()
        val result = callFunction(
            name = "loginWithIdentifier",
            payload = mapOf(
                "identifier" to trimmed,
                "password" to password,
            ),
        ) { map ->
            val customToken = map["customToken"] as? String
                ?: throw IllegalStateException("Login session token was missing.")
            val uid = map["uid"] as? String
                ?: throw IllegalStateException("User ID was missing.")
            customToken to uid
        }

        val (customToken, uid) = result.getOrElse { return Result.failure(it) }
        return try {
            auth.signInWithCustomToken(customToken).await()
            val profile = verifyActiveSession(uid).getOrNull()
            if (profile == null || !profile.emailVerified || !profile.profileCompleted) {
                auth.signOut()
                return Result.failure(IllegalStateException("Account registration or verification is incomplete."))
            }
            Result.success(uid)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            auth.signOut()
            Result.failure(IllegalStateException(mapAuthException(e)))
        }
    }

    override suspend fun initiateForgotPassword(identifier: String): Result<OtpDispatchResult> =
        callFunction(
            name = "initiateForgotPassword",
            payload = mapOf("identifier" to identifier.trim()),
        ) { map ->
            OtpDispatchResult(
                challengeId = map["challengeId"] as? String
                    ?: throw IllegalStateException("Missing verification session ID."),
                maskedTarget = map["maskedDestination"] as? String ?: identifier.trim(),
                expiresInSeconds = (map["expiresInSeconds"] as? Number)?.toInt() ?: 300,
                cooldownSeconds = (map["cooldownSeconds"] as? Number)?.toInt() ?: 60,
            )
        }

    override suspend fun resetPasswordWithToken(
        verificationToken: String,
        newPassword: String,
        confirmPassword: String,
    ): Result<Unit> = callFunction(
        name = "resetPasswordWithToken",
        payload = mapOf(
            "verificationToken" to verificationToken,
            "newPassword" to newPassword,
            "confirmPassword" to confirmPassword,
        ),
    ) {
        Unit
    }

    override suspend fun verifyActiveSession(uid: String): Result<UserProfile?> {
        return try {
            val currentUser = auth.currentUser
            if (currentUser == null || currentUser.uid != uid) {
                return Result.success(null)
            }
            currentUser.reload().await()
            val snapshot = db.collection("users").document(uid).get().await()
            if (!snapshot.exists()) {
                return Result.success(null)
            }
            val profile = snapshot.toObject(
                UserProfile::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
            if (profile == null || !profile.emailVerified || !profile.profileCompleted) {
                Result.success(null)
            } else {
                Result.success(profile)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "users/$uid")
            Result.failure(IllegalStateException(mapAuthException(e)))
        }
    }

    override fun signOut() {
        auth.signOut()
    }

    private suspend fun <T> callFunction(
        name: String,
        payload: Map<String, Any?>,
        parser: (Map<*, *>) -> T,
    ): Result<T> {
        return try {
            val callableResult = functions
                .getHttpsCallable(name)
                .call(payload)
                .await()
            val dataMap = callableResult.getData() as? Map<*, *>
                ?: return Result.failure(IllegalStateException("Unexpected empty server response."))
            Result.success(parser(dataMap))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapAuthException(e)))
        }
    }

    private fun mapAuthException(error: Throwable): String {
        return when (error) {
            is FirebaseFunctionsException -> {
                val rawMessage = error.message?.trim().orEmpty()
                when (error.code) {
                    FirebaseFunctionsException.Code.UNAVAILABLE ->
                        rawMessage.ifBlank { "Verification service unavailable. Please try again shortly." }
                    FirebaseFunctionsException.Code.DEADLINE_EXCEEDED ->
                        rawMessage.ifBlank { "OTP expired. Please request a new code." }
                    FirebaseFunctionsException.Code.RESOURCE_EXHAUSTED ->
                        rawMessage.ifBlank { "Too many attempts. Please wait and try again." }
                    FirebaseFunctionsException.Code.INVALID_ARGUMENT,
                    FirebaseFunctionsException.Code.ALREADY_EXISTS,
                    FirebaseFunctionsException.Code.NOT_FOUND,
                    FirebaseFunctionsException.Code.PERMISSION_DENIED,
                    FirebaseFunctionsException.Code.FAILED_PRECONDITION ->
                        rawMessage.ifBlank { "Unable to complete request. Please check your details." }
                    FirebaseFunctionsException.Code.UNAUTHENTICATED ->
                        unauthenticatedMessage(rawMessage)
                    FirebaseFunctionsException.Code.INTERNAL,
                    FirebaseFunctionsException.Code.UNKNOWN,
                    FirebaseFunctionsException.Code.DATA_LOSS ->
                        sanitizeServerMessage(rawMessage)
                            ?: "Something went wrong on our side. Please try again."
                    else -> {
                        if (error.cause is IOException) {
                            "Network connection failed. Please check your internet connection."
                        } else {
                            sanitizeServerMessage(rawMessage)
                                ?: "Service temporarily unavailable. Please try again."
                        }
                    }
                }
            }
            is FirebaseNetworkException -> "Network connection failed. Please check your internet connection."
            is FirebaseAuthInvalidCredentialsException,
            is FirebaseAuthInvalidUserException -> "Invalid email/username or password."
            else -> {
                if (error.cause is IOException) {
                    "Network connection failed. Please check your internet connection."
                } else {
                    sanitizeServerMessage(error.message.orEmpty())
                        ?: "Something went wrong. Please try again."
                }
            }
        }
    }

    /**
     * Servers send human-readable messages; bare gRPC code strings ("INTERNAL",
     * "UNKNOWN", single words) are transport artifacts and must never reach the UI.
     */
    private fun sanitizeServerMessage(raw: String): String? {
        val t = raw.trim()
        if (t.isEmpty()) return null
        if (t.equals("INTERNAL", ignoreCase = true)) return null
        if (t.equals("UNKNOWN", ignoreCase = true)) return null
        if (t.startsWith("INTERNAL:") || t.startsWith("UNKNOWN:")) return null
        // A single token with no spaces is a code, not a message
        if (!t.contains(' ')) return null
        return t
    }

    companion object {
        private const val FUNCTIONS_REGION = "us-central1"
    }
}
