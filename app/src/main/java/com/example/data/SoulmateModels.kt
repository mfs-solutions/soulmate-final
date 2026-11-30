package com.example.data

import android.net.Uri
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class MessageType {
    TEXT,
    IMAGE,
    VIDEO,
    DOCUMENT,
    AUDIO,
    LOCATION,
    LIVE_LOCATION,
}

enum class MediaAttachmentKind {
    IMAGE,
    VIDEO,
    DOCUMENT,
    AUDIO,
}

enum class MessageDeliveryStatus {
    SENDING,
    SENT,
    DELIVERED,
    READ,
}

enum class FriendshipStatus {
    NONE,
    REQUEST_SENT,
    REQUEST_RECEIVED,
    FRIENDS,
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val email: String = "",
    val emailVerified: Boolean = false,
    val profileCompleted: Boolean = false,
    val username: String = "",
    val usernameNormalized: String = "",
    val gender: String = "",
    val dateOfBirth: String = "",
    val bio: String? = null,
    val photoUrl: String? = null,
    val friendCount: Int = 0,
    @ServerTimestamp val lastLoginAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UserPresence(
    @DocumentId val id: String = "",
    val userId: String = "",
    @get:PropertyName("isOnline")
    @PropertyName("isOnline")
    val isOnline: Boolean = false,
    @ServerTimestamp val lastSeenAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class TypingStatus(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val userId: String = "",
    val userName: String = "",
    val typing: Boolean = false,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    @Exclude
    fun isActiveAt(
        nowMillis: Long = System.currentTimeMillis(),
        ttlMillis: Long = TYPING_TTL_MILLIS,
    ): Boolean {
        if (!typing) return false
        val updatedMs = updatedAt?.toDate()?.time ?: return true
        return (nowMillis - updatedMs) <= ttlMillis
    }

    companion object {
        const val TYPING_TTL_MILLIS = 8_000L
    }
}

@Keep
@IgnoreExtraProperties
data class UsernameClaim(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val displayName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChatRoom(
    @DocumentId val id: String = "",
    val title: String = "",
    val createdBy: String = "",
    val memberUids: List<String> = emptyList(),
    val lastMessage: String = "",
    val lastSenderName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun formattedActivityTimestamp(
        locale: Locale = Locale.getDefault(),
        is24Hour: Boolean? = null,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        bestPatternResolver: ((Locale, String) -> String)? = null,
    ): String = ChatTimestampFormatter.formatConversationTimestamp(
        timestamp = updatedAt ?: createdAt,
        locale = locale,
        is24Hour = is24Hour,
        nowMillis = nowMillis,
        timeZone = timeZone,
        bestPatternResolver = bestPatternResolver,
    )
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderUsername: String = "",
    val text: String = "",
    val messageType: String = MessageType.TEXT.name,
    val mediaUrl: String? = null,
    val storagePath: String? = null,
    val fileName: String? = null,
    val mimeType: String? = null,
    val fileSizeBytes: Long? = null,
    val durationMillis: Long? = null,
    val viewOnce: Boolean = false,
    val viewOnceOpened: Boolean = false,
    val viewOnceOpenedBy: String? = null,
    val batchId: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val locationAddress: String? = null,
    val liveLocationActive: Boolean = false,
    val liveLocationExpiresAt: Timestamp? = null,
    val deliveredTo: List<String> = emptyList(),
    val readBy: List<String> = emptyList(),
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    @get:Exclude
    val resolvedType: MessageType
        get() = runCatching { MessageType.valueOf(messageType.uppercase(Locale.US)) }
            .getOrDefault(MessageType.TEXT)

    @get:Exclude
    val deliveryStatus: MessageDeliveryStatus
        get() {
            if (createdAt == null) return MessageDeliveryStatus.SENDING
            val recipients = memberUids.filter { it != senderId }
            if (recipients.isEmpty()) return MessageDeliveryStatus.SENT
            return if (recipients.size == 1) {
                val peerUid = recipients.first()
                when {
                    peerUid in readBy -> MessageDeliveryStatus.READ
                    peerUid in deliveredTo -> MessageDeliveryStatus.DELIVERED
                    else -> MessageDeliveryStatus.SENT
                }
            } else {
                when {
                    recipients.all { it in readBy } -> MessageDeliveryStatus.READ
                    recipients.any { it in deliveredTo || it in readBy } -> MessageDeliveryStatus.DELIVERED
                    else -> MessageDeliveryStatus.SENT
                }
            }
        }

    @get:Exclude
    val sentAt: Timestamp?
        get() = createdAt

    @get:Exclude
    val sentAtMillis: Long?
        get() = createdAt?.toDate()?.time

    fun formattedSentTimestamp(
        locale: Locale = Locale.getDefault(),
        is24Hour: Boolean? = null,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        bestPatternResolver: ((Locale, String) -> String)? = null,
    ): String = ChatTimestampFormatter.formatMessageTimestamp(
        timestamp = createdAt,
        locale = locale,
        is24Hour = is24Hour,
        nowMillis = nowMillis,
        timeZone = timeZone,
        bestPatternResolver = bestPatternResolver,
    )
}

data class PendingMediaAttachment(
    val id: String,
    val uri: Uri,
    val mediaType: MediaAttachmentKind,
    val fileName: String,
    val mimeType: String,
    val fileSizeBytes: Long,
    val durationMillis: Long? = null,
    val caption: String = "",
)

data class OpenedViewOnceMedia(
    val chatId: String,
    val messageId: String,
    val mediaUrl: String,
    val storagePath: String,
    val messageType: String,
    val fileName: String,
    val mimeType: String,
)

data class ActiveMediaViewerPayload(
    val chatId: String,
    val messageId: String,
    val mediaUrl: String,
    val messageType: String,
    val fileName: String,
    val mimeType: String,
    val senderName: String,
    val isMine: Boolean,
    val isViewOnce: Boolean,
)

object AttachmentBatchValidator {
    const val MAX_BATCH_SIZE = 25
    const val MAX_FILE_BYTES = 50L * 1024L * 1024L

    fun validateBatchCount(count: Int, viewOnce: Boolean = false, types: List<MediaAttachmentKind> = emptyList()): String? {
        if (count <= 0) return "Select at least 1 item to send."
        if (count > MAX_BATCH_SIZE) return "You can send up to $MAX_BATCH_SIZE items at once."
        if (viewOnce && types.any { it != MediaAttachmentKind.IMAGE && it != MediaAttachmentKind.VIDEO }) {
            return "View once is only supported for photos and videos."
        }
        return null
    }
}

data class ChatMessageUiItem(
    val message: ChatMessage,
    val isMine: Boolean,
    val formattedTimestamp: String,
    val isPendingTimestamp: Boolean,
    val deliveryStatus: MessageDeliveryStatus = message.deliveryStatus,
)

fun ChatMessage.toUiItem(
    currentUserId: String,
    locale: Locale = Locale.getDefault(),
    is24Hour: Boolean? = null,
    nowMillis: Long = System.currentTimeMillis(),
    timeZone: TimeZone = TimeZone.getDefault(),
    bestPatternResolver: ((Locale, String) -> String)? = null,
): ChatMessageUiItem {
    val formatted = formattedSentTimestamp(
        locale = locale,
        is24Hour = is24Hour,
        nowMillis = nowMillis,
        timeZone = timeZone,
        bestPatternResolver = bestPatternResolver,
    )
    return ChatMessageUiItem(
        message = this,
        isMine = senderId == currentUserId,
        formattedTimestamp = formatted,
        isPendingTimestamp = sentAtMillis == null || formatted.isEmpty(),
        deliveryStatus = deliveryStatus,
    )
}

object ChatTimestampFormatter {
    fun formatDayHeader(
        timestamp: Timestamp?,
        locale: Locale = Locale.getDefault(),
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): String {
        val sentDate = timestamp?.toDate() ?: return "Today"
        val nowCal = Calendar.getInstance(timeZone, locale).apply { timeInMillis = nowMillis }
        val sentCal = Calendar.getInstance(timeZone, locale).apply { time = sentDate }
        val sameYear = nowCal.get(Calendar.YEAR) == sentCal.get(Calendar.YEAR)
        val sameDay = sameYear && nowCal.get(Calendar.DAY_OF_YEAR) == sentCal.get(Calendar.DAY_OF_YEAR)
        if (sameDay) return "Today"

        val yesterdayCal = Calendar.getInstance(timeZone, locale).apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, -1)
        }
        if (yesterdayCal.get(Calendar.YEAR) == sentCal.get(Calendar.YEAR) &&
            yesterdayCal.get(Calendar.DAY_OF_YEAR) == sentCal.get(Calendar.DAY_OF_YEAR)
        ) {
            return "Yesterday"
        }

        return DateFormat.getDateInstance(DateFormat.MEDIUM, locale).apply {
            this.timeZone = timeZone
        }.format(sentDate)
    }

    fun formatMessageTimestamp(
        timestamp: Timestamp?,
        locale: Locale = Locale.getDefault(),
        is24Hour: Boolean? = null,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        bestPatternResolver: ((Locale, String) -> String)? = null,
    ): String {
        val sentDate = timestamp?.toDate() ?: return ""
        val nowCal = Calendar.getInstance(timeZone, locale).apply { timeInMillis = nowMillis }
        val sentCal = Calendar.getInstance(timeZone, locale).apply { time = sentDate }
        val sameYear = nowCal.get(Calendar.YEAR) == sentCal.get(Calendar.YEAR)
        val sameDay = sameYear && nowCal.get(Calendar.DAY_OF_YEAR) == sentCal.get(Calendar.DAY_OF_YEAR)

        val timeSkeleton = when (is24Hour) {
            true -> "Hm"
            false -> "hm"
            null -> "jm"
        }

        val resolvedPattern = bestPatternResolver?.let { resolver ->
            val skeleton = when {
                sameDay -> timeSkeleton
                sameYear -> "MMMd$timeSkeleton"
                else -> "yMMMd$timeSkeleton"
            }
            runCatching { resolver(locale, skeleton) }.getOrNull()?.takeIf { it.isNotBlank() }
        }

        if (resolvedPattern != null) {
            return SimpleDateFormat(resolvedPattern, locale).apply {
                this.timeZone = timeZone
            }.format(sentDate)
        }

        return formatWithJavaDateFormat(
            date = sentDate,
            sameDay = sameDay,
            locale = locale,
            is24Hour = is24Hour,
            timeZone = timeZone,
        )
    }

    fun formatConversationTimestamp(
        timestamp: Timestamp?,
        locale: Locale = Locale.getDefault(),
        is24Hour: Boolean? = null,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        bestPatternResolver: ((Locale, String) -> String)? = null,
    ): String {
        val date = timestamp?.toDate() ?: return ""
        val nowCal = Calendar.getInstance(timeZone, locale).apply { timeInMillis = nowMillis }
        val msgCal = Calendar.getInstance(timeZone, locale).apply { time = date }
        val sameYear = nowCal.get(Calendar.YEAR) == msgCal.get(Calendar.YEAR)
        val sameDay = sameYear && nowCal.get(Calendar.DAY_OF_YEAR) == msgCal.get(Calendar.DAY_OF_YEAR)

        val timeSkeleton = when (is24Hour) {
            true -> "Hm"
            false -> "hm"
            null -> "jm"
        }
        val resolvedPattern = bestPatternResolver?.let { resolver ->
            val skeleton = when {
                sameDay -> timeSkeleton
                sameYear -> "MMMd"
                else -> "yMMMd"
            }
            runCatching { resolver(locale, skeleton) }.getOrNull()?.takeIf { it.isNotBlank() }
        }

        if (resolvedPattern != null) {
            return SimpleDateFormat(resolvedPattern, locale).apply {
                this.timeZone = timeZone
            }.format(date)
        }

        val formatter = if (sameDay) {
            resolveTimeFormatter(locale, is24Hour)
        } else {
            DateFormat.getDateInstance(DateFormat.MEDIUM, locale)
        }
        formatter.timeZone = timeZone
        return formatter.format(date)
    }

    private fun formatWithJavaDateFormat(
        date: Date,
        sameDay: Boolean,
        locale: Locale,
        is24Hour: Boolean?,
        timeZone: TimeZone,
    ): String {
        val timeText = resolveTimeFormatter(locale, is24Hour).apply {
            this.timeZone = timeZone
        }.format(date)
        if (sameDay) {
            return timeText
        }
        val dateText = DateFormat.getDateInstance(DateFormat.MEDIUM, locale).apply {
            this.timeZone = timeZone
        }.format(date)
        return "$dateText, $timeText"
    }

    private fun resolveTimeFormatter(
        locale: Locale,
        is24Hour: Boolean?,
    ): DateFormat = when (is24Hour) {
        true -> SimpleDateFormat("HH:mm", locale)
        false -> SimpleDateFormat("h:mm a", locale)
        null -> DateFormat.getTimeInstance(DateFormat.SHORT, locale)
    }
}
