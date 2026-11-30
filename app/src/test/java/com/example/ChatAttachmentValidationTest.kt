package com.example

import com.example.data.AttachmentBatchValidator
import com.example.data.ChatMessage
import com.example.data.ChatTimestampFormatter
import com.example.data.MediaAttachmentKind
import com.example.data.MessageType
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class ChatAttachmentValidationTest {

    @Test
    fun validateBatchCount_rejectsZeroAndAboveMax25() {
        assertNotNull(AttachmentBatchValidator.validateBatchCount(0))
        assertNotNull(AttachmentBatchValidator.validateBatchCount(-1))
        assertNotNull(AttachmentBatchValidator.validateBatchCount(26))
    }

    @Test
    fun validateBatchCount_acceptsBetween1And25() {
        assertNull(AttachmentBatchValidator.validateBatchCount(1, viewOnce = true, types = listOf(MediaAttachmentKind.IMAGE)))
        assertNull(
            AttachmentBatchValidator.validateBatchCount(
                25,
                viewOnce = true,
                types = List(25) { MediaAttachmentKind.VIDEO },
            ),
        )
        assertNull(
            AttachmentBatchValidator.validateBatchCount(
                4,
                viewOnce = false,
                types = listOf(
                    MediaAttachmentKind.IMAGE,
                    MediaAttachmentKind.VIDEO,
                    MediaAttachmentKind.DOCUMENT,
                    MediaAttachmentKind.AUDIO,
                ),
            ),
        )
    }

    @Test
    fun validateBatchCount_rejectsViewOnceForDocumentAndAudio() {
        assertNotNull(
            AttachmentBatchValidator.validateBatchCount(
                1,
                viewOnce = true,
                types = listOf(MediaAttachmentKind.DOCUMENT),
            ),
        )
        assertNotNull(
            AttachmentBatchValidator.validateBatchCount(
                2,
                viewOnce = true,
                types = listOf(MediaAttachmentKind.IMAGE, MediaAttachmentKind.AUDIO),
            ),
        )
    }

    @Test
    fun resolvedType_mapsKnownAndFallbackTypesSafely() {
        assertEquals(MessageType.IMAGE, ChatMessage(messageType = "image").resolvedType)
        assertEquals(MessageType.VIDEO, ChatMessage(messageType = "VIDEO").resolvedType)
        assertEquals(MessageType.DOCUMENT, ChatMessage(messageType = "DOCUMENT").resolvedType)
        assertEquals(MessageType.AUDIO, ChatMessage(messageType = "AUDIO").resolvedType)
        assertEquals(MessageType.LOCATION, ChatMessage(messageType = "LOCATION").resolvedType)
        assertEquals(MessageType.LIVE_LOCATION, ChatMessage(messageType = "LIVE_LOCATION").resolvedType)
        assertEquals(MessageType.TEXT, ChatMessage(messageType = "UNKNOWN_FUTURE_TYPE").resolvedType)
    }

    @Test
    fun formatDayHeader_formatsTodayYesterdayAndOlderDates() {
        val utc = TimeZone.getTimeZone("UTC")
        val nowCal = Calendar.getInstance(utc, Locale.US).apply {
            set(2026, Calendar.NOVEMBER, 29, 15, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val todayTs = Timestamp(Date(nowCal.timeInMillis - 60_000L))
        val yesterdayCal = Calendar.getInstance(utc, Locale.US).apply {
            timeInMillis = nowCal.timeInMillis
            add(Calendar.DAY_OF_YEAR, -1)
        }
        val olderCal = Calendar.getInstance(utc, Locale.US).apply {
            timeInMillis = nowCal.timeInMillis
            add(Calendar.DAY_OF_YEAR, -5)
        }

        assertEquals(
            "Today",
            ChatTimestampFormatter.formatDayHeader(todayTs, Locale.US, nowCal.timeInMillis, utc),
        )
        assertEquals(
            "Yesterday",
            ChatTimestampFormatter.formatDayHeader(
                Timestamp(Date(yesterdayCal.timeInMillis)),
                Locale.US,
                nowCal.timeInMillis,
                utc,
            ),
        )
        val olderFormatted = ChatTimestampFormatter.formatDayHeader(
            Timestamp(Date(olderCal.timeInMillis)),
            Locale.US,
            nowCal.timeInMillis,
            utc,
        )
        assert(olderFormatted != "Today" && olderFormatted != "Yesterday" && olderFormatted.isNotBlank())
    }
}
