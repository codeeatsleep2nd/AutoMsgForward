package com.automsgforward.mail

import android.content.Context
import android.os.Build
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.automsgforward.data.SettingsRepository
import com.automsgforward.notify.MessageSource
import com.automsgforward.notify.SeenMessage
import com.automsgforward.notify.isCoveredBy
import com.automsgforward.notify.seenMessage
import com.automsgforward.sms.IncomingSms
import com.automsgforward.sms.forwardKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit
import javax.mail.AuthenticationFailedException

class ForwardWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val repo = SettingsRepository(applicationContext)
        val settings = repo.load()
        val sms = inputData.toSms() ?: return Result.failure()
        val key = inputData.getString(KEY_FORWARD_KEY) ?: forwardKey(sms)
        val source = inputData.toSource()
        // The broadcast and the inbox catch-up can both enqueue the same text.
        if (key in repo.forwardedKeys()) return Result.success()

        // An ordinary text reaches the app both as an SMS and as a Messages-app notification.
        val seen = inputData.toSeen(source, sms)
        if (isCoveredBy(seen, repo.seenMessages(), source.other)) {
            repo.markForwarded(key)
            return Result.success()
        }

        val label = "${source.noun} from ${sms.sender}"
        if (!settings.isConfigured) {
            repo.recordStatus("Not forwarded ($label): Gmail account not configured")
            return Result.failure()
        }

        val email = buildForwardEmail(
            sms,
            deviceName = "${Build.MANUFACTURER} ${Build.MODEL}",
            source = source,
        )
        return try {
            withContext(Dispatchers.IO) {
                GmailSender(settings.gmailAddress, settings.appPassword)
                    .send(settings.effectiveRecipient, email)
            }
            repo.markForwarded(key)
            if (source == MessageSource.NOTIFICATION) repo.recordSeen(seen)
            repo.recordLoginCheck(settings, succeeded = true)
            repo.recordStatus("Forwarded $label")
            Result.success()
        } catch (e: AuthenticationFailedException) {
            Log.e(TAG, "Gmail rejected credentials", e)
            repo.recordLoginCheck(settings, succeeded = false)
            repo.recordStatus("Failed ($label): Gmail rejected the app password")
            Result.failure()
        } catch (e: Exception) {
            Log.w(TAG, "Send failed on attempt ${runAttemptCount + 1}", e)
            if (runAttemptCount + 1 >= MAX_ATTEMPTS) {
                repo.recordStatus("Failed ($label) after $MAX_ATTEMPTS attempts: ${e.message}")
                Result.failure()
            } else {
                repo.recordStatus("Retrying ($label): ${e.message}")
                Result.retry()
            }
        }
    }

    companion object {
        private const val TAG = "ForwardWorker"
        private const val MAX_ATTEMPTS = 10
        private const val BACKOFF_SECONDS = 30L
        /** WorkManager input Data is capped at 10 KB; keep well under it. */
        private const val MAX_BODY_CHARS = 2500

        /**
         * Notification copies wait this long so the SMS copy of the same text, which usually
         * arrives within seconds, is seen first and the notification is skipped.
         */
        private const val NOTIFICATION_DELAY_SECONDS = 120L

        private const val KEY_SENDER = "sender"
        private const val KEY_BODY = "body"
        private const val KEY_TIMESTAMP = "timestamp"
        private const val KEY_FORWARD_KEY = "forward_key"
        private const val KEY_SOURCE = "source"
        private const val KEY_FULL_HASH = "full_hash"
        private const val KEY_PREFIX_HASH = "prefix_hash"
        private const val KEY_ARRIVED_AT = "arrived_at"

        fun enqueue(
            context: Context,
            sms: IncomingSms,
            source: MessageSource = MessageSource.SMS,
            // Computed from the full body, before truncation, so it matches the inbox copy.
            key: String = forwardKey(sms),
            // When the phone got it. Not the SMS's own timestamp, which is when the carrier sent
            // it and can be hours earlier if the phone was off.
            arrivedAtMillis: Long = System.currentTimeMillis(),
        ) {
            val repo = SettingsRepository(context)
            val seen = seenMessage(source, arrivedAtMillis, sms.body)
            // Record SMS immediately so a notification copy arriving later is recognised.
            if (source == MessageSource.SMS) repo.recordSeen(seen)

            val request = OneTimeWorkRequestBuilder<ForwardWorker>()
                .setInputData(
                    workDataOf(
                        KEY_SENDER to sms.sender,
                        KEY_BODY to sms.body.take(MAX_BODY_CHARS),
                        KEY_TIMESTAMP to sms.timestampMillis,
                        KEY_FORWARD_KEY to key,
                        KEY_SOURCE to source.code,
                        KEY_FULL_HASH to seen.fullHash,
                        KEY_PREFIX_HASH to seen.prefixHash,
                        KEY_ARRIVED_AT to arrivedAtMillis,
                    ),
                )
                .setConstraints(
                    Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build(),
                )
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_SECONDS, TimeUnit.SECONDS)
                .apply {
                    if (source == MessageSource.NOTIFICATION) {
                        setInitialDelay(NOTIFICATION_DELAY_SECONDS, TimeUnit.SECONDS)
                    }
                }
                .build()

            // Overwritten by the worker once it runs; until then, explain why nothing was sent.
            // Not shown for notifications: most turn out to be copies of an SMS and are skipped.
            if (source == MessageSource.SMS) {
                repo.recordStatus("Queued SMS from ${sms.sender} — sends when the phone is online")
            }
            // Unique name dedupes a redelivered broadcast, or a catch-up racing the broadcast.
            WorkManager.getInstance(context)
                .enqueueUniqueWork("forward-$key", ExistingWorkPolicy.KEEP, request)
        }

        private val MessageSource.noun: String
            get() = when (this) {
                MessageSource.SMS -> "SMS"
                MessageSource.NOTIFICATION -> "message"
            }

        private val MessageSource.other: MessageSource
            get() = when (this) {
                MessageSource.SMS -> MessageSource.NOTIFICATION
                MessageSource.NOTIFICATION -> MessageSource.SMS
            }

        private fun Data.toSms(): IncomingSms? {
            val sender = getString(KEY_SENDER) ?: return null
            val body = getString(KEY_BODY) ?: return null
            return IncomingSms(sender, body, getLong(KEY_TIMESTAMP, System.currentTimeMillis()))
        }

        /** Work queued by older versions has no source; it was always an SMS. */
        private fun Data.toSource(): MessageSource =
            MessageSource.entries.firstOrNull { it.code == getString(KEY_SOURCE) } ?: MessageSource.SMS

        private fun Data.toSeen(source: MessageSource, sms: IncomingSms): SeenMessage =
            if (keyValueMap.containsKey(KEY_FULL_HASH)) {
                SeenMessage(
                    source,
                    getLong(KEY_ARRIVED_AT, sms.timestampMillis),
                    getInt(KEY_FULL_HASH, 0),
                    getInt(KEY_PREFIX_HASH, 0),
                )
            } else {
                seenMessage(source, sms.timestampMillis, sms.body)
            }
    }
}
