package com.example

import com.example.data.ChatMessage
import com.example.data.MessageDeliveryStatus
import com.example.data.TypingStatus
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class ChatReadReceiptsAndTypingTest {

    @Test
    fun deliveryStatus_directChatTransitionsFromSendingToSentDeliveredRead() {
        val members = listOf("alice", "bob")
        val now = Timestamp(Date(1_700_000_000_000L))

        val sending = ChatMessage(
            id = "m1",
            senderId = "alice",
            memberUids = members,
            createdAt = null,
        )
        assertEquals(MessageDeliveryStatus.SENDING, sending.deliveryStatus)

        val sent = sending.copy(createdAt = now)
        assertEquals(MessageDeliveryStatus.SENT, sent.deliveryStatus)

        val delivered = sent.copy(deliveredTo = listOf("bob"))
        assertEquals(MessageDeliveryStatus.DELIVERED, delivered.deliveryStatus)

        val read = delivered.copy(readBy = listOf("bob"))
        assertEquals(MessageDeliveryStatus.READ, read.deliveryStatus)

        // Even if deliveredTo omitted due to race, readBy implies READ
        val readDirect = sent.copy(readBy = listOf("bob"))
        assertEquals(MessageDeliveryStatus.READ, readDirect.deliveryStatus)
    }

    @Test
    fun deliveryStatus_groupChatRequiresAllRecipientsForReadAndAnyForDelivered() {
        val members = listOf("alice", "bob", "charlie")
        val now = Timestamp(Date(1_700_000_000_000L))

        val base = ChatMessage(
            id = "m_grp",
            senderId = "alice",
            memberUids = members,
            createdAt = now,
        )
        assertEquals(MessageDeliveryStatus.SENT, base.deliveryStatus)

        val oneDelivered = base.copy(deliveredTo = listOf("bob"))
        assertEquals(MessageDeliveryStatus.DELIVERED, oneDelivered.deliveryStatus)

        val oneRead = base.copy(deliveredTo = listOf("bob"), readBy = listOf("bob"))
        assertEquals(MessageDeliveryStatus.DELIVERED, oneRead.deliveryStatus)

        val allRead = base.copy(
            deliveredTo = listOf("bob", "charlie"),
            readBy = listOf("bob", "charlie"),
        )
        assertEquals(MessageDeliveryStatus.READ, allRead.deliveryStatus)
    }

    @Test
    fun typingStatus_expiresCleanlyAfterTtlWindow() {
        val nowMs = 1_700_000_010_000L
        val fresh = TypingStatus(
            userId = "bob",
            userName = "Bob",
            typing = true,
            updatedAt = Timestamp(Date(nowMs - 2_500L)),
        )
        assertTrue(fresh.isActiveAt(nowMillis = nowMs))

        val stale = TypingStatus(
            userId = "bob",
            userName = "Bob",
            typing = true,
            updatedAt = Timestamp(Date(nowMs - TypingStatus.TYPING_TTL_MILLIS - 1L)),
        )
        assertFalse(stale.isActiveAt(nowMillis = nowMs))

        val stopped = fresh.copy(typing = false)
        assertFalse(stopped.isActiveAt(nowMillis = nowMs))
    }
}
