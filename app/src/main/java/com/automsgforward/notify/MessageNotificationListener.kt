package com.automsgforward.notify

import android.annotation.SuppressLint
import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.provider.Telephony
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.automsgforward.data.SettingsRepository
import com.automsgforward.mail.ForwardWorker
import com.automsgforward.sms.IncomingSms

/**
 * Forwards messages shown in the Messages app's notifications. This covers messages that
 * never reach the app as SMS, such as 5G messages (5G消息) and RCS chat. Plain SMS show up
 * here too; [ForwardWorker] recognises those and emails each message only once.
 */
class MessageNotificationListener : NotificationListenerService() {

    override fun onListenerConnected() {
        SettingsRepository(this).markListeningIfFirst(System.currentTimeMillis())
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        runCatching { handle(sbn) }
            .onFailure { Log.w(TAG, "Could not read notification from ${sbn.packageName}", it) }
    }

    private fun handle(sbn: StatusBarNotification) {
        if (sbn.packageName !in messagingPackages(this)) return
        val notification = sbn.notification
        if (notification.flags and SKIPPED_FLAGS != 0) return
        val repo = SettingsRepository(this)
        if (!repo.load().enabled) return

        val now = System.currentTimeMillis()
        val listeningSince = repo.listeningSince() ?: now
        val arrivedAt = notification.`when`.takeIf { it > 0 } ?: sbn.postTime
        val readable = extractMessages(notification)
        val messages = readable.filterNot { isStale(it.timestampMillis ?: arrivedAt, listeningSince, now) }
        if (readable.isEmpty()) {
            Log.i(TAG, "Skipped a ${sbn.packageName} notification with no readable message (hidden by Android?)")
        }
        messages.forEach { message ->
            ForwardWorker.enqueue(
                this,
                IncomingSms(message.sender, message.text, message.timestampMillis ?: arrivedAt),
                source = MessageSource.NOTIFICATION,
                key = notificationKey(sbn.packageName, message.sender, message.text, message.timestampMillis),
                arrivedAtMillis = message.timestampMillis ?: arrivedAt,
            )
        }
    }

    private data class NotifiedMessage(val sender: String, val text: String, val timestampMillis: Long?)

    /**
     * Messages apps usually use MessagingStyle, which lists each unread message with its sender
     * and time. Otherwise fall back to the title (sender) and text.
     */
    private fun extractMessages(notification: Notification): List<NotifiedMessage> {
        val extras = notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty().trim()
        val style = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(notification)
        if (style != null && style.messages.isNotEmpty()) {
            val conversation = style.conversationTitle?.toString()?.trim().orEmpty().ifEmpty { title }
            return style.messages.mapNotNull { message ->
                // A message without a sender is one the user sent.
                val sender = message.person?.name?.toString()?.trim() ?: return@mapNotNull null
                val text = message.text?.toString()?.trim().orEmpty()
                if (text.isEmpty()) return@mapNotNull null
                NotifiedMessage(sender.ifEmpty { conversation }, text, message.timestamp.takeIf { it > 0 })
            }.filterNot { it.sender.isEmpty() || isRedacted(it.text) }
        }
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: extras.getCharSequence(Notification.EXTRA_TEXT))
            ?.toString()?.trim().orEmpty()
        if (title.isEmpty() || text.isEmpty() || isRedacted(text)) return emptyList()
        return listOf(NotifiedMessage(title, text, timestampMillis = null))
    }

    /**
     * Android 15+ hides notifications it thinks contain a one-time code from apps like this one,
     * replacing the text with a placeholder and removing the sender. There's nothing to forward.
     */
    private fun isRedacted(text: String): Boolean = text in redactedPlaceholders

    private val redactedPlaceholders: Set<String> by lazy {
        REDACTION_STRING_NAMES.mapNotNull(::systemString).toSet()
    }

    // The placeholders are internal strings with no public constant, so they're looked up by name.
    @SuppressLint("DiscouragedApi")
    private fun systemString(name: String): String? {
        val system = android.content.res.Resources.getSystem()
        val id = system.getIdentifier(name, "string", "android")
        return if (id == 0) null else runCatching { system.getString(id).trim() }.getOrNull()
    }

    companion object {
        private const val TAG = "MessageNotifications"

        /** Names of the system's placeholder strings for hidden notification content. */
        private val REDACTION_STRING_NAMES = listOf("redacted_notification_message", "redacted_otp_notification_message")

        /** Summaries repeat the messages already in their group; ongoing ones are progress notices. */
        private const val SKIPPED_FLAGS = Notification.FLAG_GROUP_SUMMARY or Notification.FLAG_ONGOING_EVENT

        /** Messages apps on common phones, in addition to whichever app is the default SMS app. */
        private val KNOWN_MESSAGING_APPS = setOf(
            "com.android.mms", // ColorOS / OxygenOS, MIUI, many others
            "com.google.android.apps.messaging", // Google Messages
            "com.samsung.android.messaging", // Samsung Messages
            "com.android.messaging", // AOSP Messaging
        )

        fun messagingPackages(context: Context): Set<String> =
            KNOWN_MESSAGING_APPS + listOfNotNull(Telephony.Sms.getDefaultSmsPackage(context))

        fun hasAccess(context: Context): Boolean =
            context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)

        fun component(context: Context): ComponentName =
            ComponentName(context, MessageNotificationListener::class.java)
    }
}
