package com.automsgforward.notify

import kotlin.math.abs

/** How a message reached the app. */
enum class MessageSource(val code: String) {
    SMS("S"),
    NOTIFICATION("N"),
}

/**
 * A message the app has seen, reduced to hashes of its text so the same message arriving both
 * as an SMS and as a Messages-app notification is only emailed once. No text is stored.
 */
data class SeenMessage(
    val source: MessageSource,
    val atMillis: Long,
    val fullHash: Int,
    val prefixHash: Int,
)

/** The same message can be reported a few minutes apart by the SMS broadcast and the notification. */
const val MATCH_WINDOW_MILLIS = 15 * 60 * 1000L

/** How long seen messages are kept for matching. */
const val SEEN_RETENTION_MILLIS = 2 * 24 * 60 * 60 * 1000L

private const val MAX_SEEN = 300

/**
 * Notifications may cut long texts short, so the opening characters are matched too. Long
 * enough to include the code in typical verification texts, which differ only in that code.
 */
private const val PREFIX_CHARS = 40

private val WHITESPACE = Regex("\\s+")

fun normalizeText(text: String): String = text.replace(WHITESPACE, " ").trim()

fun seenMessage(source: MessageSource, atMillis: Long, text: String): SeenMessage {
    val normalized = normalizeText(text).removeSuffix("…").trimEnd()
    return SeenMessage(source, atMillis, normalized.hashCode(), normalized.take(PREFIX_CHARS).hashCode())
}

/** True if [candidate] was already seen from [otherSource] around the same time. */
fun isCoveredBy(candidate: SeenMessage, seen: List<SeenMessage>, otherSource: MessageSource): Boolean =
    seen.any {
        it.source == otherSource &&
            abs(it.atMillis - candidate.atMillis) <= MATCH_WINDOW_MILLIS &&
            (it.fullHash == candidate.fullHash || it.prefixHash == candidate.prefixHash)
    }

/**
 * True if a message read from a notification is too old to forward. Messages apps re-post
 * notifications that are still showing, including ones for messages from before the app could
 * read notifications, which were never recorded and so can't be matched to their SMS. Messages
 * older than [SEEN_RETENTION_MILLIS] can't be matched either.
 */
fun isStale(atMillis: Long, listeningSinceMillis: Long, nowMillis: Long): Boolean =
    atMillis < listeningSinceMillis || nowMillis - atMillis > SEEN_RETENTION_MILLIS

fun pruneSeen(seen: List<SeenMessage>, nowMillis: Long): List<SeenMessage> =
    seen.filter { nowMillis - it.atMillis <= SEEN_RETENTION_MILLIS }.takeLast(MAX_SEEN)

fun encodeSeen(seen: List<SeenMessage>): String =
    seen.joinToString("\n") { "${it.source.code}|${it.atMillis}|${it.fullHash}|${it.prefixHash}" }

fun decodeSeen(stored: String): List<SeenMessage> =
    stored.lineSequence().mapNotNull { line ->
        val parts = line.split("|")
        if (parts.size != 4) return@mapNotNull null
        val source = MessageSource.entries.firstOrNull { it.code == parts[0] } ?: return@mapNotNull null
        val at = parts[1].toLongOrNull() ?: return@mapNotNull null
        val full = parts[2].toIntOrNull() ?: return@mapNotNull null
        val prefix = parts[3].toIntOrNull() ?: return@mapNotNull null
        SeenMessage(source, at, full, prefix)
    }.toList()

/**
 * Identity of a message read from a notification. The Messages app re-posts the same
 * notification as more messages arrive, so this must not depend on the posting time.
 * [timestampMillis] is the message's own time when the notification provides one.
 */
fun notificationKey(packageName: String, sender: String, text: String, timestampMillis: Long?): String {
    val time = timestampMillis?.let { it / 1000 }?.toString().orEmpty()
    return "n|$packageName|$sender|$time|${normalizeText(text).hashCode()}"
}
