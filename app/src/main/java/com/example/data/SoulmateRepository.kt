package com.example.data

import android.content.Context
import com.example.ui.validation.AuthValidators
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import com.google.firebase.functions.functions
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.storage
import com.google.firebase.storage.storageMetadata
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        trySend(firebaseAuth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class SoulmateRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val functions: FirebaseFunctions = Firebase.functions(FUNCTIONS_REGION),
    private val storage: FirebaseStorage = Firebase.storage,
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in before accessing Firestore.")
    }

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Refusing cross-user profile observation." }
        val docRef = db.collection("users").document(uid)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) {
                        null
                    } else {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        )
                    }
                }
                .catch { error ->
                    val rootError = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(rootError, OperationType.GET, docRef.path)
                    }
                    throw rootError
                },
        )
    }

    fun observePresence(targetUserId: String): Flow<UserPresence?> = flow {
        requireUserId()
        if (targetUserId.isBlank()) {
            emit(null)
            return@flow
        }
        val docRef = db.collection("presence").document(targetUserId)
        emitAll(
            docRef.snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(UserPresence::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { emit(null) },
        )
    }

    suspend fun updateOwnPresence(isOnline: Boolean): Result<Unit> {
        return try {
            val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() } ?: return Result.success(Unit)
            db.collection("presence").document(uid).set(
                mapOf(
                    "userId" to uid,
                    "isOnline" to isOnline,
                    "lastSeenAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeBlockedStatus(targetUserId: String): Flow<Boolean> = flow {
        val uid = requireUserId()
        if (targetUserId.isBlank() || targetUserId == uid) {
            emit(false)
            return@flow
        }
        val docRef = db.collection("users").document(uid).collection("blocked").document(targetUserId)
        emitAll(
            docRef.snapshots()
                .map { snap -> snap.exists() }
                .catch { emit(false) },
        )
    }

    fun observeChats(userId: String): Flow<List<ChatRoom>> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Refusing cross-user chat list observation." }
        val path = "chats"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatRoom::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val rootError = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(rootError, OperationType.LIST, path)
                    }
                    throw rootError
                },
        )
    }

    fun observeMessages(chatId: String, userId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Refusing cross-user message observation." }
        require(chatId.isNotBlank()) { "Chat ID must not be blank." }
        val path = "chats/$chatId/messages"
        emitAll(
            db.collection("chats")
                .document(chatId)
                .collection("messages")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val rootError = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(rootError, OperationType.LIST, path)
                    }
                    throw rootError
                },
        )
    }

    fun observeTypingUsers(chatId: String, userId: String): Flow<List<TypingStatus>> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Refusing cross-user typing observation." }
        if (chatId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "chats/$chatId/typing"
        emitAll(
            db.collection("chats")
                .document(chatId)
                .collection("typing")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TypingStatus::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).filter { it.userId != uid && it.typing }
                }
                .catch { error ->
                    val rootError = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(rootError, OperationType.LIST, path)
                    }
                    emit(emptyList())
                },
        )
    }

    suspend fun updateTypingStatus(
        chatId: String,
        memberUids: List<String>,
        senderName: String,
        isTyping: Boolean,
    ): Result<Unit> {
        val path = "chats/$chatId/typing"
        return try {
            val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() } ?: return Result.success(Unit)
            if (chatId.isBlank() || uid !in memberUids) return Result.success(Unit)
            val cleanName = senderName.trim().ifBlank { "Soulmate User" }.take(60)
            db.collection("chats")
                .document(chatId)
                .collection("typing")
                .document(uid)
                .set(
                    mapOf(
                        "chatId" to chatId,
                        "userId" to uid,
                        "userName" to cleanName,
                        "typing" to isTyping,
                        "memberUids" to memberUids,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun markMessagesDelivered(chatId: String, messageIds: List<String>): Result<Unit> {
        if (chatId.isBlank() || messageIds.isEmpty()) return Result.success(Unit)
        val path = "chats/$chatId/messages"
        return try {
            val uid = requireUserId()
            val messagesCol = db.collection("chats").document(chatId).collection("messages")
            messageIds.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { messageId ->
                    batch.update(
                        messagesCol.document(messageId),
                        mapOf("deliveredTo" to FieldValue.arrayUnion(uid)),
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markChatIncomingDelivered(chatId: String): Result<Unit> {
        if (chatId.isBlank()) return Result.success(Unit)
        val path = "chats/$chatId/messages"
        return try {
            val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() } ?: return Result.success(Unit)
            val messagesCol = db.collection("chats").document(chatId).collection("messages")
            val docs = messagesCol
                .whereArrayContains("memberUids", uid)
                .get()
                .await()
                .toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val undeliveredIds = docs
                .filter { it.id.isNotBlank() && it.senderId != uid && uid !in it.deliveredTo }
                .map { it.id }
            if (undeliveredIds.isNotEmpty()) {
                markMessagesDelivered(chatId, undeliveredIds)
            } else {
                Result.success(Unit)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markMessagesRead(chatId: String, messageIds: List<String>): Result<Unit> {
        if (chatId.isBlank() || messageIds.isEmpty()) return Result.success(Unit)
        val path = "chats/$chatId/messages"
        return try {
            val uid = requireUserId()
            val messagesCol = db.collection("chats").document(chatId).collection("messages")
            messageIds.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { messageId ->
                    batch.update(
                        messagesCol.document(messageId),
                        mapOf(
                            "deliveredTo" to FieldValue.arrayUnion(uid),
                            "readBy" to FieldValue.arrayUnion(uid),
                        ),
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        name: String,
        bio: String?,
    ): Result<Unit> {
        val trimmedName = name.trim()
        val trimmedBio = bio?.trim()?.takeIf { it.isNotEmpty() }
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val docPath = "users/$uid"
        return try {
            val verifiedUid = requireUserId()
            require(trimmedName.length in 2..60) { "Full name must be 2–60 characters." }
            if (trimmedBio != null) {
                require(trimmedBio.length <= 200) { "Bio cannot exceed 200 characters." }
            }
            val payload = mapOf<String, Any?>(
                "name" to trimmedName,
                "bio" to trimmedBio,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("users").document(verifiedUid).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateName(name: String): Result<Unit> {
        val trimmed = name.trim()
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val docPath = "users/$uid"
        return try {
            val verifiedUid = requireUserId()
            AuthValidators.validateName(trimmed)?.let { throw IllegalArgumentException(it) }
            db.collection("users").document(verifiedUid).update(
                mapOf(
                    "name" to trimmed,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateBio(bio: String): Result<Unit> {
        val trimmed = bio.trim()
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val docPath = "users/$uid"
        return try {
            val verifiedUid = requireUserId()
            require(trimmed.length <= 200) { "Bio cannot exceed 200 characters." }
            db.collection("users").document(verifiedUid).update(
                mapOf<String, Any?>(
                    "bio" to trimmed.takeIf { it.isNotEmpty() },
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateGender(gender: String): Result<Unit> {
        val trimmed = gender.trim()
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val docPath = "users/$uid"
        return try {
            val verifiedUid = requireUserId()
            AuthValidators.validateGender(trimmed)?.let { throw IllegalArgumentException(it) }
            db.collection("users").document(verifiedUid).update(
                mapOf(
                    "gender" to trimmed,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updatePhotoUrl(photoDataUrl: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val docPath = "users/$uid"
        return try {
            val verifiedUid = requireUserId()
            require(photoDataUrl.isNotBlank() && photoDataUrl.length <= 160_000) {
                "Selected image is too large. Please choose another photo."
            }
            db.collection("users").document(verifiedUid).update(
                mapOf(
                    "photoUrl" to photoDataUrl,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateUsername(newUsername: String): Result<String> {
        val sanitized = newUsername.trim()
        return try {
            requireUserId()
            AuthValidators.validateUsername(sanitized)?.let { throw IllegalArgumentException(it) }
            val result = functions
                .getHttpsCallable("updateUsername")
                .call(mapOf("username" to sanitized))
                .await()
            val data = result.getData() as? Map<*, *>
            val updatedHandle = data?.get("username") as? String ?: sanitized
            Result.success(updatedHandle)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFunctionsException) {
            Result.failure(IllegalStateException(e.message?.takeIf { it.isNotBlank() } ?: "Could not update username."))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateDateOfBirth(dateOfBirth: String): Result<String> {
        val trimmed = dateOfBirth.trim()
        return try {
            requireUserId()
            AuthValidators.validateDateOfBirth(trimmed)?.let { throw IllegalArgumentException(it) }
            val result = functions
                .getHttpsCallable("updateDateOfBirth")
                .call(mapOf("dateOfBirth" to trimmed))
                .await()
            val data = result.getData() as? Map<*, *>
            val updatedDob = data?.get("dateOfBirth") as? String ?: trimmed
            Result.success(updatedDob)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFunctionsException) {
            Result.failure(IllegalStateException(e.message?.takeIf { it.isNotBlank() } ?: "Could not update date of birth."))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun refreshVerificationStatus(): Result<Boolean> {
        return try {
            val user = auth.currentUser
                ?: throw IllegalStateException("Please sign in again to check verification status.")
            user.reload().await()
            val snap = db.collection("users").document(user.uid).get().await()
            val profileVerified = snap.getBoolean("emailVerified") == true
            Result.success(profileVerified && user.isEmailVerified)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun startDirectChatByUsername(
        targetUsername: String,
        currentUserProfile: UserProfile,
    ): Result<String> {
        val normalizedKey = targetUsername.trim().removePrefix("@").lowercase(Locale.US)
        val lookupPath = "usernames/$normalizedKey"
        return try {
            val uid = requireUserId()
            require(USERNAME_LOWER_REGEX.matches(normalizedKey)) {
                "Enter a valid @username (5–40 letters, numbers, or underscores)."
            }
            val claimSnap = db.collection("usernames").document(normalizedKey).get().await()
            if (!claimSnap.exists()) {
                return Result.failure(IllegalArgumentException("No Soulmate user found for @$normalizedKey."))
            }
            val peerUid = claimSnap.getString("userId").orEmpty()
            val peerName = claimSnap.getString("displayName")?.takeIf { it.isNotBlank() } ?: "@$normalizedKey"
            if (peerUid.isBlank()) {
                return Result.failure(IllegalStateException("User record for @$normalizedKey is incomplete."))
            }
            if (peerUid == uid) {
                return Result.failure(IllegalArgumentException("Enter another person's @username, or create a Channel."))
            }

            val existingChats = db.collection("chats")
                .whereArrayContains("memberUids", uid)
                .get()
                .await()
                .toObjects(ChatRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val existingDirect = existingChats.firstOrNull { room ->
                room.memberUids.size == 2 && room.memberUids.containsAll(listOf(uid, peerUid))
            }
            if (existingDirect != null) {
                return Result.success(existingDirect.id)
            }

            val chatRef = db.collection("chats").document()
            val title = peerName.take(80)
            val payload = mapOf(
                "title" to title,
                "createdBy" to uid,
                "memberUids" to listOf(uid, peerUid),
                "lastMessage" to "Started a conversation with @$normalizedKey",
                "lastSenderName" to currentUserProfile.name.ifBlank { currentUserProfile.username },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            chatRef.set(payload).await()
            Result.success(chatRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, lookupPath)
            Result.failure(e)
        }
    }

    suspend fun createPersonalChannel(
        title: String,
        currentUserProfile: UserProfile,
    ): Result<String> {
        val trimmedTitle = title.trim()
        val path = "chats"
        return try {
            val uid = requireUserId()
            require(trimmedTitle.length in 1..80) { "Channel title must be 1–80 characters." }
            val chatRef = db.collection("chats").document()
            val payload = mapOf(
                "title" to trimmedTitle,
                "createdBy" to uid,
                "memberUids" to listOf(uid),
                "lastMessage" to "Channel created",
                "lastSenderName" to currentUserProfile.name.ifBlank { currentUserProfile.username },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            chatRef.set(payload).await()
            Result.success(chatRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        chatRoom: ChatRoom,
        senderProfile: UserProfile,
        rawText: String,
    ): Result<Unit> {
        val trimmedText = rawText.trim()
        val path = "chats/${chatRoom.id}/messages"
        return try {
            val uid = requireUserId()
            require(chatRoom.id.isNotBlank()) { "Chat room ID must not be blank." }
            require(uid in chatRoom.memberUids) { "You are not a member of this conversation." }
            require(trimmedText.length in 1..1000) { "Message must be 1–1000 characters." }

            val chatRef = db.collection("chats").document(chatRoom.id)
            val messageRef = chatRef.collection("messages").document()
            val senderName = senderProfile.name.ifBlank { "Soulmate User" }.take(60)
            val senderUsername = senderProfile.username.ifBlank { "soulmate_user" }.take(40)

            val messagePayload = mapOf(
                "chatId" to chatRoom.id,
                "senderId" to uid,
                "senderName" to senderName,
                "senderUsername" to senderUsername,
                "text" to trimmedText,
                "messageType" to MessageType.TEXT.name,
                "deliveredTo" to emptyList<String>(),
                "readBy" to emptyList<String>(),
                "memberUids" to chatRoom.memberUids,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            val chatUpdatePayload = mapOf(
                "lastMessage" to trimmedText.take(500),
                "lastSenderName" to senderName,
                "updatedAt" to FieldValue.serverTimestamp(),
            )

            db.runBatch { batch ->
                batch.set(messageRef, messagePayload)
                batch.update(chatRef, chatUpdatePayload)
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun uploadAndSendAttachmentBatch(
        context: Context,
        chatRoom: ChatRoom,
        items: List<PendingMediaAttachment>,
        viewOnce: Boolean,
    ): Result<Int> {
        return try {
            val uid = requireUserId()
            require(chatRoom.id.isNotBlank() && uid in chatRoom.memberUids) {
                "You are not a member of this conversation."
            }
            AttachmentBatchValidator.validateBatchCount(
                count = items.size,
                viewOnce = viewOnce,
                types = items.map { it.mediaType },
            )?.let { throw IllegalArgumentException(it) }

            val resolver = context.contentResolver
            val serializedItems = ArrayList<Map<String, Any?>>(items.size)

            for (item in items) {
                if (item.fileSizeBytes > AttachmentBatchValidator.MAX_FILE_BYTES) {
                    throw IllegalArgumentException("${item.fileName} exceeds the 50 MB size limit.")
                }
                val safeName = item.fileName
                    .replace(Regex("[^A-Za-z0-9._-]"), "_")
                    .take(80)
                    .ifBlank { "media_${UUID.randomUUID().toString().take(8)}" }
                val storagePath = "chat_media/${chatRoom.id}/$uid/${UUID.randomUUID().toString().take(12)}_$safeName"
                val ref = storage.reference.child(storagePath)
                val meta = storageMetadata {
                    contentType = item.mimeType
                }

                val uploadSuccess = resolver.openInputStream(item.uri)?.use { stream ->
                    ref.putStream(stream, meta).await()
                    true
                } ?: false
                if (!uploadSuccess) {
                    throw IllegalStateException("Could not open ${item.fileName} for upload.")
                }

                val downloadUrl = ref.downloadUrl.await().toString()
                serializedItems.add(
                    mapOf(
                        "messageType" to item.mediaType.name,
                        "mediaUrl" to downloadUrl,
                        "storagePath" to storagePath,
                        "fileName" to item.fileName,
                        "mimeType" to item.mimeType,
                        "fileSizeBytes" to item.fileSizeBytes,
                        "durationMillis" to item.durationMillis,
                        "caption" to item.caption,
                    ),
                )
            }

            val result = functions
                .getHttpsCallable("sendAttachmentBatch")
                .call(
                    mapOf(
                        "chatId" to chatRoom.id,
                        "viewOnce" to viewOnce,
                        "items" to serializedItems,
                    ),
                )
                .await()
            val data = result.getData() as? Map<*, *>
            val sentCount = (data?.get("count") as? Number)?.toInt() ?: items.size
            Result.success(sentCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFunctionsException) {
            Result.failure(IllegalStateException(e.message?.takeIf { it.isNotBlank() } ?: "Failed to send attachments."))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun openViewOnceMedia(
        chatId: String,
        messageId: String,
    ): Result<OpenedViewOnceMedia> {
        return try {
            requireUserId()
            val result = functions
                .getHttpsCallable("openViewOnceMedia")
                .call(
                    mapOf(
                        "chatId" to chatId,
                        "messageId" to messageId,
                    ),
                )
                .await()
            val data = result.getData() as? Map<*, *>
                ?: throw IllegalStateException("Empty server response for view-once media.")
            val mediaUrl = data["mediaUrl"] as? String
                ?: throw IllegalStateException("Media URL is no longer available.")
            Result.success(
                OpenedViewOnceMedia(
                    chatId = chatId,
                    messageId = messageId,
                    mediaUrl = mediaUrl,
                    storagePath = (data["storagePath"] as? String).orEmpty(),
                    messageType = (data["messageType"] as? String) ?: MessageType.IMAGE.name,
                    fileName = (data["fileName"] as? String) ?: "view_once",
                    mimeType = (data["mimeType"] as? String) ?: "image/jpeg",
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFunctionsException) {
            Result.failure(IllegalStateException(e.message?.takeIf { it.isNotBlank() } ?: "Could not open view-once media."))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun finalizeViewOnceCleanup(
        chatId: String,
        messageId: String,
    ): Result<Unit> {
        return try {
            requireUserId()
            functions
                .getHttpsCallable("finalizeViewOnceCleanup")
                .call(
                    mapOf(
                        "chatId" to chatId,
                        "messageId" to messageId,
                    ),
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendLocationMessage(
        chatRoom: ChatRoom,
        senderProfile: UserProfile,
        latitude: Double,
        longitude: Double,
        locationAddress: String?,
        isLive: Boolean,
        durationMinutes: Int = 15,
    ): Result<String> {
        val path = "chats/${chatRoom.id}/messages"
        return try {
            val uid = requireUserId()
            require(chatRoom.id.isNotBlank() && uid in chatRoom.memberUids) {
                "You are not a member of this conversation."
            }
            val chatRef = db.collection("chats").document(chatRoom.id)
            val messageRef = chatRef.collection("messages").document()
            val senderName = senderProfile.name.ifBlank { "Soulmate User" }.take(60)
            val senderUsername = senderProfile.username.ifBlank { "soulmate_user" }.take(40)
            val summaryText = if (isLive) {
                "Sharing live location ($durationMinutes min)"
            } else {
                locationAddress?.takeIf { it.isNotBlank() } ?: "Current location"
            }

            val expiresAt = if (isLive) {
                Timestamp(Date(System.currentTimeMillis() + durationMinutes.coerceIn(5, 480) * 60_000L))
            } else {
                null
            }

            val messagePayload = mapOf<String, Any?>(
                "chatId" to chatRoom.id,
                "senderId" to uid,
                "senderName" to senderName,
                "senderUsername" to senderUsername,
                "text" to summaryText.take(1000),
                "messageType" to if (isLive) MessageType.LIVE_LOCATION.name else MessageType.LOCATION.name,
                "latitude" to latitude,
                "longitude" to longitude,
                "locationAddress" to locationAddress?.take(300),
                "liveLocationActive" to isLive,
                "liveLocationExpiresAt" to expiresAt,
                "deliveredTo" to emptyList<String>(),
                "readBy" to emptyList<String>(),
                "memberUids" to chatRoom.memberUids,
                "createdAt" to FieldValue.serverTimestamp(),
            )

            db.runBatch { batch ->
                batch.set(messageRef, messagePayload)
                batch.update(
                    chatRef,
                    mapOf(
                        "lastMessage" to summaryText.take(500),
                        "lastSenderName" to senderName,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }.await()

            Result.success(messageRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateLiveLocationCoordinates(
        chatId: String,
        messageId: String,
        latitude: Double,
        longitude: Double,
        locationAddress: String?,
    ): Result<Unit> {
        val path = "chats/$chatId/messages/$messageId"
        return try {
            requireUserId()
            db.collection("chats")
                .document(chatId)
                .collection("messages")
                .document(messageId)
                .update(
                    mapOf<String, Any?>(
                        "latitude" to latitude,
                        "longitude" to longitude,
                        "locationAddress" to locationAddress?.take(300),
                        "liveLocationActive" to true,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun stopLiveLocation(chatId: String, messageId: String): Result<Unit> {
        val path = "chats/$chatId/messages/$messageId"
        return try {
            requireUserId()
            db.collection("chats")
                .document(chatId)
                .collection("messages")
                .document(messageId)
                .update(
                    mapOf(
                        "liveLocationActive" to false,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun forwardMessage(
        sourceChatId: String,
        sourceMessageId: String,
        targetChatId: String,
    ): Result<Unit> {
        return try {
            requireUserId()
            functions
                .getHttpsCallable("forwardMessage")
                .call(
                    mapOf(
                        "sourceChatId" to sourceChatId,
                        "sourceMessageId" to sourceMessageId,
                        "targetChatId" to targetChatId,
                    ),
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFunctionsException) {
            Result.failure(IllegalStateException(e.message?.takeIf { it.isNotBlank() } ?: "Could not forward media."))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun clearChatMessages(chatId: String): Result<Unit> {
        return try {
            requireUserId()
            functions.getHttpsCallable("clearChatMessages").call(mapOf("chatId" to chatId)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFunctionsException) {
            Result.failure(IllegalStateException(e.message?.takeIf { it.isNotBlank() } ?: "Could not clear chat."))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteChatRoom(chatId: String): Result<Unit> {
        return try {
            requireUserId()
            functions.getHttpsCallable("deleteChatRoom").call(mapOf("chatId" to chatId)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFunctionsException) {
            Result.failure(IllegalStateException(e.message?.takeIf { it.isNotBlank() } ?: "Could not delete chat."))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun reportUser(
        targetUid: String,
        chatId: String,
        reason: String,
        details: String = "",
    ): Result<Unit> {
        return try {
            requireUserId()
            functions.getHttpsCallable("reportUser").call(
                mapOf(
                    "targetUid" to targetUid,
                    "chatId" to chatId,
                    "reason" to reason.trim(),
                    "details" to details.trim(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFunctionsException) {
            Result.failure(IllegalStateException(e.message?.takeIf { it.isNotBlank() } ?: "Could not submit report."))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun blockUser(targetUid: String, chatId: String): Result<Unit> {
        return try {
            requireUserId()
            functions.getHttpsCallable("blockUser").call(
                mapOf("targetUid" to targetUid, "chatId" to chatId),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFunctionsException) {
            Result.failure(IllegalStateException(e.message?.takeIf { it.isNotBlank() } ?: "Could not block user."))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun unblockUser(targetUid: String): Result<Unit> {
        return try {
            requireUserId()
            functions.getHttpsCallable("unblockUser").call(
                mapOf("targetUid" to targetUid),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFunctionsException) {
            Result.failure(IllegalStateException(e.message?.takeIf { it.isNotBlank() } ?: "Could not unblock user."))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteMessage(chatId: String, messageId: String): Result<Unit> {
        val path = "chats/$chatId/messages/$messageId"
        return try {
            requireUserId()
            require(chatId.isNotBlank() && messageId.isNotBlank()) { "IDs must not be blank." }
            db.collection("chats")
                .document(chatId)
                .collection("messages")
                .document(messageId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(targetUserId: String): Flow<UserProfile?> = callbackFlow {
        if (targetUserId.isBlank()) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val listener = db.collection("users").document(targetUserId)
            .addSnapshotListener { snapshot, _ ->
                val profile = snapshot?.toObject(UserProfile::class.java)
                trySend(profile)
            }
        awaitClose { listener.remove() }
    }

    fun observeFriendshipStatus(currentUid: String, targetUid: String): Flow<FriendshipStatus> = callbackFlow {
        if (currentUid.isBlank() || targetUid.isBlank() || currentUid == targetUid) {
            trySend(FriendshipStatus.NONE)
            close()
            return@callbackFlow
        }
        val friendDocRef = db.collection("users").document(currentUid).collection("friends").document(targetUid)
        val sentReqId = "${currentUid}_${targetUid}"
        val receivedReqId = "${targetUid}_${currentUid}"
        val sentReqRef = db.collection("friend_requests").document(sentReqId)
        val receivedReqRef = db.collection("friend_requests").document(receivedReqId)

        var isFriend = false
        var sentPending = false
        var receivedPending = false

        fun update() {
            val status = when {
                isFriend -> FriendshipStatus.FRIENDS
                sentPending -> FriendshipStatus.REQUEST_SENT
                receivedPending -> FriendshipStatus.REQUEST_RECEIVED
                else -> FriendshipStatus.NONE
            }
            trySend(status)
        }

        val reg1 = friendDocRef.addSnapshotListener { snap, _ ->
            isFriend = snap?.exists() == true
            update()
        }
        val reg2 = sentReqRef.addSnapshotListener { snap, _ ->
            sentPending = snap?.exists() == true && snap.getString("status") == "pending"
            update()
        }
        val reg3 = receivedReqRef.addSnapshotListener { snap, _ ->
            receivedPending = snap?.exists() == true && snap.getString("status") == "pending"
            update()
        }

        awaitClose {
            reg1.remove()
            reg2.remove()
            reg3.remove()
        }
    }

    fun observeFriendCount(targetUid: String): Flow<Int> = callbackFlow {
        if (targetUid.isBlank()) {
            trySend(0)
            close()
            return@callbackFlow
        }
        val listener = db.collection("users").document(targetUid)
            .addSnapshotListener { snapshot, _ ->
                val count = snapshot?.getLong("friendCount")?.toInt() ?: 0
                trySend(count)
            }
        awaitClose { listener.remove() }
    }

    suspend fun sendFriendRequest(targetUid: String): Result<Unit> = try {
        val uid = requireUserId()
        require(uid != targetUid) { "Cannot send friend request to yourself." }
        val reqId = "${uid}_${targetUid}"
        val reqRef = db.collection("friend_requests").document(reqId)
        val payload = mapOf(
            "senderUid" to uid,
            "receiverUid" to targetUid,
            "status" to "pending",
            "createdAt" to FieldValue.serverTimestamp(),
        )
        reqRef.set(payload).await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun cancelFriendRequest(targetUid: String): Result<Unit> = try {
        val uid = requireUserId()
        val reqId = "${uid}_${targetUid}"
        db.collection("friend_requests").document(reqId).delete().await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun acceptFriendRequest(senderUid: String): Result<Unit> = try {
        val uid = requireUserId()
        val reqId = "${senderUid}_${uid}"
        val reqRef = db.collection("friend_requests").document(reqId)
        db.runTransaction { transaction ->
            val reqSnap = transaction.get(reqRef)
            if (reqSnap.exists()) {
                transaction.update(reqRef, "status", "accepted")
            }
            val user1FriendRef = db.collection("users").document(uid).collection("friends").document(senderUid)
            val user2FriendRef = db.collection("users").document(senderUid).collection("friends").document(uid)
            transaction.set(user1FriendRef, mapOf("friendUid" to senderUid, "createdAt" to FieldValue.serverTimestamp()))
            transaction.set(user2FriendRef, mapOf("friendUid" to uid, "createdAt" to FieldValue.serverTimestamp()))

            val user1Ref = db.collection("users").document(uid)
            val user2Ref = db.collection("users").document(senderUid)
            val user1Snap = transaction.get(user1Ref)
            val user2Snap = transaction.get(user2Ref)
            val c1 = user1Snap.getLong("friendCount")?.toInt() ?: 0
            val c2 = user2Snap.getLong("friendCount")?.toInt() ?: 0
            transaction.update(user1Ref, "friendCount", c1 + 1)
            transaction.update(user2Ref, "friendCount", c2 + 1)
        }.await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun unfriendUser(targetUid: String): Result<Unit> = try {
        val uid = requireUserId()
        db.runTransaction { transaction ->
            val user1FriendRef = db.collection("users").document(uid).collection("friends").document(targetUid)
            val user2FriendRef = db.collection("users").document(targetUid).collection("friends").document(uid)
            val f1 = transaction.get(user1FriendRef)
            if (f1.exists()) {
                transaction.delete(user1FriendRef)
                transaction.delete(user2FriendRef)

                val user1Ref = db.collection("users").document(uid)
                val user2Ref = db.collection("users").document(targetUid)
                val user1Snap = transaction.get(user1Ref)
                val user2Snap = transaction.get(user2Ref)
                val c1 = (user1Snap.getLong("friendCount")?.toInt() ?: 1) - 1
                val c2 = (user2Snap.getLong("friendCount")?.toInt() ?: 1) - 1
                transaction.update(user1Ref, "friendCount", c1.coerceAtLeast(0))
                transaction.update(user2Ref, "friendCount", c2.coerceAtLeast(0))
            }

            val req1 = db.collection("friend_requests").document("${uid}_${targetUid}")
            val req2 = db.collection("friend_requests").document("${targetUid}_${uid}")
            transaction.delete(req1)
            transaction.delete(req2)
        }.await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun rejectFriendRequest(senderUid: String): Result<Unit> = try {
        val uid = requireUserId()
        val reqId = "${senderUid}_${uid}"
        db.collection("friend_requests").document(reqId).delete().await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun searchUsers(keyword: String): Result<List<UserProfile>> = try {
        val uid = requireUserId()
        val trimmed = keyword.trim().lowercase(Locale.ROOT)
        if (trimmed.isEmpty()) {
            Result.success(emptyList())
        } else {
            val snapshot = db.collection("users")
                .whereEqualTo("profileCompleted", true)
                .limit(500)
                .get()
                .await()
            val list = snapshot.toObjects(UserProfile::class.java).mapNotNull { user ->
                if (user.userId.isBlank() || user.userId == uid) return@mapNotNull null
                val nameLower = user.name.lowercase(Locale.ROOT)
                val usernameLower = user.username.lowercase(Locale.ROOT)
                val normLower = user.usernameNormalized.lowercase(Locale.ROOT)
                val score = when {
                    usernameLower == trimmed || nameLower == trimmed || normLower == trimmed -> 50
                    usernameLower.startsWith(trimmed) || normLower.startsWith(trimmed) -> 40
                    nameLower.startsWith(trimmed) -> 35
                    nameLower.split(Regex("\\s+")).any { it.startsWith(trimmed) } -> 30
                    usernameLower.contains(trimmed) || normLower.contains(trimmed) -> 20
                    nameLower.contains(trimmed) -> 15
                    else -> 0
                }
                if (score > 0) user to score else null
            }.sortedWith(
                compareByDescending<Pair<UserProfile, Int>> { it.second }
                    .thenBy { it.first.name.lowercase(Locale.ROOT) }
                    .thenBy { it.first.username.lowercase(Locale.ROOT) }
            ).map { it.first }

            Result.success(list)
        }
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun observeFriends(userId: String): Flow<List<UserProfile>> = callbackFlow {
        if (userId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val listener = db.collection("users").document(userId).collection("friends")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val friendUids = snapshot.documents.map { it.id }.filter { it.isNotBlank() }
                if (friendUids.isEmpty()) {
                    trySend(emptyList())
                } else {
                    db.collection("users")
                        .whereIn(com.google.firebase.firestore.FieldPath.documentId(), friendUids.take(30))
                        .get()
                        .addOnSuccessListener { usersSnap ->
                            val profiles = usersSnap.toObjects(UserProfile::class.java)
                            trySend(profiles)
                        }
                        .addOnFailureListener {
                            trySend(emptyList())
                        }
                }
            }
        awaitClose { listener.remove() }
    }

    fun observeIncomingFriendRequests(userId: String): Flow<List<UserProfile>> = callbackFlow {
        if (userId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val listener = db.collection("friend_requests")
            .whereEqualTo("receiverUid", userId)
            .whereEqualTo("status", "pending")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val senderUids = snapshot.documents.mapNotNull { it.getString("senderUid") }.filter { it.isNotBlank() }
                if (senderUids.isEmpty()) {
                    trySend(emptyList())
                } else {
                    db.collection("users")
                        .whereIn(com.google.firebase.firestore.FieldPath.documentId(), senderUids.take(30))
                        .get()
                        .addOnSuccessListener { usersSnap ->
                            val profiles = usersSnap.toObjects(UserProfile::class.java)
                            trySend(profiles)
                        }
                        .addOnFailureListener {
                            trySend(emptyList())
                        }
                }
            }
        awaitClose { listener.remove() }
    }

    private companion object {
        const val FUNCTIONS_REGION = "us-central1"
        val USERNAME_LOWER_REGEX = Regex("^[a-z0-9_]{5,40}$")
    }
}
