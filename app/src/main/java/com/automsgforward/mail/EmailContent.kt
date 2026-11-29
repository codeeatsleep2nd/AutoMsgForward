package com.automsgforward.mail

import com.automsgforward.notify.MessageSource
import com.automsgforward.sms.IncomingSms
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class EmailContent(val subject: String, val body: String)

private const val SUBJECT_PREVIEW_CHARS = 40

private val MessageSource.subjectLabel: String
    get() = when (this) {
        MessageSource.SMS -> "SMS"
        MessageSource.NOTIFICATION -> "Message"
    }

fun buildForwardEmail(
    sms: IncomingSms,
    deviceName: String,
    timeZone: TimeZone = TimeZone.getDefault(),
    source: MessageSource = MessageSource.SMS,
): EmailContent {
    val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss zzz", Locale.US).apply {
        this.timeZone = timeZone
    }
    val received = formatter.format(Date(sms.timestampMillis))
    val preview = sms.body.replace(Regex("\\s+"), " ").trim().let {
        if (it.length > SUBJECT_PREVIEW_CHARS) it.take(SUBJECT_PREVIEW_CHARS).trimEnd() + "…" else it
    }

    return EmailContent(
        subject = "${source.subjectLabel} from ${sms.sender}: $preview",
        body = buildString {
            appendLine("From: ${sms.sender}")
            appendLine("Received: $received")
            appendLine("Device: $deviceName")
            if (source == MessageSource.NOTIFICATION) {
                appendLine("Via: Messages app notification (not an SMS, e.g. a 5G message / RCS)")
            }
            appendLine()
            append(sms.body)
        },
    )
}
