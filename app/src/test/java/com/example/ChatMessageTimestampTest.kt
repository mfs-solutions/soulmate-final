package com.example

import com.example.data.ChatMessage
import com.example.data.ChatRoom
import com.example.data.toUiItem
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class ChatMessageTimestampTest {

    private val utc: TimeZone = TimeZone.getTimeZone("UTC")

    private fun utcTimestamp(year: Int, monthZeroBased: Int, day: Int, hour24: Int, minute: Int): Timestamp {
        val cal = Calendar.getInstance(utc, Locale.US).apply {
            clear()
            set(year, monthZeroBased, day, hour24, minute, 0)
        }
        return Timestamp(cal.time)
    }

    @Test
    fun `same-day message formats localized time for 12-hour and 24-hour preferences`() {
        val now = utcTimestamp(2026, Calendar.NOVEMBER, 29, 18, 0).toDate().time
        val message = ChatMessage(
            id = "msg_1",
            chatId = "chat_1",
            senderId = "user_1",
            text = "Hello!",
            createdAt = utcTimestamp(2026, Calendar.NOVEMBER, 29, 17, 42),
        )

        val us12h = message.formattedSentTimestamp(
            locale = Locale.US,
            is24Hour = false,
            nowMillis = now,
            timeZone = utc,
        )
        val us24h = message.formattedSentTimestamp(
            locale = Locale.US,
            is24Hour = true,
            nowMillis = now,
            timeZone = utc,
        )
        val frDefault = message.formattedSentTimestamp(
            locale = Locale.FRANCE,
            is24Hour = null,
            nowMillis = now,
            timeZone = utc,
        )

        assertTrue("Expected 5:42 PM in en_US 12h, got $us12h", us12h.contains("5:42"))
        assertEquals("17:42", us24h)
        assertEquals("17:42", frDefault)
    }

    @Test
    fun `earlier-day message includes localized date and time indicating exact send time`() {
        val now = utcTimestamp(2026, Calendar.NOVEMBER, 29, 18, 0).toDate().time
        val earlierMessage = ChatMessage(
            id = "msg_2",
            chatId = "chat_1",
            senderId = "user_2",
            text = "Yesterday evening",
            createdAt = utcTimestamp(2026, Calendar.NOVEMBER, 28, 21, 15),
        )

        val formattedUs = earlierMessage.formattedSentTimestamp(
            locale = Locale.US,
            is24Hour = false,
            nowMillis = now,
            timeZone = utc,
        )
        val formattedFr = earlierMessage.formattedSentTimestamp(
            locale = Locale.FRANCE,
            is24Hour = true,
            nowMillis = now,
            timeZone = utc,
        )

        assertTrue("Expected date and time for earlier day in US locale, got $formattedUs", formattedUs.contains("28") && formattedUs.contains("9:15"))
        assertTrue("Expected date and 24h time for earlier day in FR locale, got $formattedFr", formattedFr.contains("28") && formattedFr.contains("21:15"))
    }

    @Test
    fun `toUiItem maps pending and confirmed timestamps accurately`() {
        val now = utcTimestamp(2026, Calendar.NOVEMBER, 29, 18, 0).toDate().time
        val pendingMessage = ChatMessage(
            id = "msg_pending",
            chatId = "chat_1",
            senderId = "me",
            text = "On my way",
            createdAt = null,
        )
        val pendingItem = pendingMessage.toUiItem(
            currentUserId = "me",
            locale = Locale.US,
            is24Hour = false,
            nowMillis = now,
            timeZone = utc,
        )

        assertNull(pendingMessage.sentAtMillis)
        assertTrue(pendingItem.isMine)
        assertTrue(pendingItem.isPendingTimestamp)
        assertEquals("", pendingItem.formattedTimestamp)

        val confirmedMessage = pendingMessage.copy(
            id = "msg_confirmed",
            senderId = "peer",
            createdAt = utcTimestamp(2026, Calendar.NOVEMBER, 29, 9, 5),
        )
        val confirmedItem = confirmedMessage.toUiItem(
            currentUserId = "me",
            locale = Locale.US,
            is24Hour = true,
            nowMillis = now,
            timeZone = utc,
        )

        assertFalse(confirmedItem.isMine)
        assertFalse(confirmedItem.isPendingTimestamp)
        assertEquals("09:05", confirmedItem.formattedTimestamp)
    }

    @Test
    fun `chat room activity timestamp localizes same-day and prior-day dates`() {
        val now = utcTimestamp(2026, Calendar.NOVEMBER, 29, 18, 0).toDate().time
        val todayRoom = ChatRoom(
            id = "room_1",
            title = "Alex",
            updatedAt = utcTimestamp(2026, Calendar.NOVEMBER, 29, 14, 30),
        )
        val olderRoom = ChatRoom(
            id = "room_2",
            title = "Sam",
            updatedAt = utcTimestamp(2026, Calendar.NOVEMBER, 25, 8, 0),
        )

        assertEquals(
            "14:30",
            todayRoom.formattedActivityTimestamp(locale = Locale.US, is24Hour = true, nowMillis = now, timeZone = utc),
        )
        val olderFormatted = olderRoom.formattedActivityTimestamp(locale = Locale.US, is24Hour = true, nowMillis = now, timeZone = utc)
        assertTrue("Expected Nov 25 date string, got $olderFormatted", olderFormatted.contains("25"))
    }
}
