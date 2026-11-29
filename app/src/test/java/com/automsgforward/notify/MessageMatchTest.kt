package com.automsgforward.notify

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MessageMatchTest {

    private val otp = "【百度】验证码：482913，用于登录，5分钟内有效。如非本人操作，请忽略本短信。"
    private val t0 = 1_800_000_000_000L

    @Test
    fun `same text by sms and notification is a match`() {
        val sms = seenMessage(MessageSource.SMS, t0, otp)
        val notification = seenMessage(MessageSource.NOTIFICATION, t0 + 20_000, "  $otp\n")

        assertTrue(isCoveredBy(notification, listOf(sms), MessageSource.SMS))
    }

    @Test
    fun `truncated notification text still matches the full sms`() {
        val sms = seenMessage(MessageSource.SMS, t0, otp)
        val notification = seenMessage(MessageSource.NOTIFICATION, t0, otp.take(45) + "…")

        assertTrue(isCoveredBy(notification, listOf(sms), MessageSource.SMS))
    }

    @Test
    fun `different code from the same sender is not a match`() {
        val sms = seenMessage(MessageSource.SMS, t0, otp)
        val other = seenMessage(MessageSource.NOTIFICATION, t0, otp.replace("482913", "907155"))

        assertFalse(isCoveredBy(other, listOf(sms), MessageSource.SMS))
    }

    @Test
    fun `match only counts within the time window`() {
        val sms = seenMessage(MessageSource.SMS, t0, otp)
        val late = seenMessage(MessageSource.NOTIFICATION, t0 + MATCH_WINDOW_MILLIS + 1_000, otp)

        assertFalse(isCoveredBy(late, listOf(sms), MessageSource.SMS))
    }

    @Test
    fun `match only counts against the other source`() {
        val earlierNotification = seenMessage(MessageSource.NOTIFICATION, t0, otp)
        val notification = seenMessage(MessageSource.NOTIFICATION, t0, otp)

        assertFalse(isCoveredBy(notification, listOf(earlierNotification), MessageSource.SMS))
        assertTrue(isCoveredBy(notification, listOf(earlierNotification), MessageSource.NOTIFICATION))
    }

    @Test
    fun `seen messages survive a round trip through storage`() {
        val seen = listOf(
            seenMessage(MessageSource.SMS, t0, otp),
            seenMessage(MessageSource.NOTIFICATION, t0 + 1_000, "hello"),
        )

        assertEquals(seen, decodeSeen(encodeSeen(seen)))
    }

    @Test
    fun `corrupt stored lines are ignored`() {
        assertEquals(emptyList<SeenMessage>(), decodeSeen("garbage\nS|x|1|2\n"))
    }

    @Test
    fun `pruning drops old entries and keeps the newest`() {
        val old = seenMessage(MessageSource.SMS, t0, "old")
        val fresh = seenMessage(MessageSource.SMS, t0 + SEEN_RETENTION_MILLIS, "fresh")

        assertEquals(listOf(fresh), pruneSeen(listOf(old, fresh), nowMillis = t0 + SEEN_RETENTION_MILLIS + 1))
    }

    @Test
    fun `notification key ignores whitespace and differs by text`() {
        val a = notificationKey("com.android.mms", "百度", otp, timestampMillis = null)
        val b = notificationKey("com.android.mms", "百度", " $otp ", timestampMillis = null)
        val c = notificationKey("com.android.mms", "百度", otp + "x", timestampMillis = null)

        assertEquals(a, b)
        assertNotEquals(a, c)
        assertTrue(a.startsWith("n|"))
    }

    @Test
    fun `notification key includes the message time when known`() {
        assertNotEquals(
            notificationKey("pkg", "百度", otp, timestampMillis = t0),
            notificationKey("pkg", "百度", otp, timestampMillis = t0 + 5_000),
        )
    }

    @Test
    fun `notification messages from before the app could read notifications are stale`() {
        val since = 1_000_000_000L
        assertTrue(isStale(since - 1, listeningSinceMillis = since, nowMillis = since + 60_000))
        assertFalse(isStale(since + 1, listeningSinceMillis = since, nowMillis = since + 60_000))
    }

    @Test
    fun `notification messages older than the matching memory are stale`() {
        val now = 10_000_000_000L
        assertTrue(isStale(now - SEEN_RETENTION_MILLIS - 1, listeningSinceMillis = 0, nowMillis = now))
        assertFalse(isStale(now - 60_000, listeningSinceMillis = 0, nowMillis = now))
    }
}
