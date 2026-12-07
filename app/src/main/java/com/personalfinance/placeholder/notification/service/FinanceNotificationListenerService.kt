package com.personalfinance.placeholder.notification.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.personalfinance.placeholder.notification.parser.NotificationInput
import com.personalfinance.placeholder.notification.pipeline.NotificationProcessor
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.time.Clock
import javax.inject.Inject

/**
 * Local-only Android NotificationListenerService.
 * Extracts minimal text fields from enabled financial applications and hands off
 * to [NotificationProcessor] without logging or transmitting notification payloads.
 */
@AndroidEntryPoint
class FinanceNotificationListenerService : NotificationListenerService() {

    @Inject
    lateinit var notificationProcessor: NotificationProcessor

    @Inject
    lateinit var listenerStateStore: NotificationListenerStateStore

    @Inject
    lateinit var clock: Clock

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onListenerConnected() {
        super.onListenerConnected()
        val now = if (::clock.isInitialized) clock.millis() else System.currentTimeMillis()
        if (::listenerStateStore.isInitialized) {
            listenerStateStore.onConnected(now)
        }
        Log.d(TAG, "Stage=LISTENER_CONNECTED")
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        val now = if (::clock.isInitialized) clock.millis() else System.currentTimeMillis()
        if (::listenerStateStore.isInitialized) {
            listenerStateStore.onDisconnected(now)
            Log.d(TAG, "Stage=LISTENER_DISCONNECTED")
            NotificationAccessHelper.requestRebindIfNeeded(
                context = applicationContext,
                stateStore = listenerStateStore,
                nowMillis = now,
                manualRequest = false
            )
        } else {
            Log.d(TAG, "Stage=LISTENER_DISCONNECTED")
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val statusBarNotification = sbn ?: return
        val pkg = statusBarNotification.packageName ?: return
        if (pkg == applicationContext.packageName) return

        val notification = statusBarNotification.notification
        if (notification == null) {
            Log.d(TAG, "Stage=FILTERED_LISTENER pkg=$pkg reason=null_notification")
            return
        }

        val isOngoing = (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0
        val isGroupSummary = (notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0
        val keyHash = statusBarNotification.key?.hashCode()?.let { Integer.toHexString(it) } ?: "none"

        if (isOngoing) {
            Log.d(TAG, "Stage=FILTERED_LISTENER pkg=$pkg keyHash=$keyHash reason=ongoing_event")
            return
        }

        val extras = notification.extras
        if (extras == null) {
            Log.d(TAG, "Stage=FILTERED_LISTENER pkg=$pkg keyHash=$keyHash reason=null_extras")
            return
        }

        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()
        val textLines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.mapNotNull { it?.toString()?.takeIf { line -> line.isNotBlank() } }
            ?.joinToString(" ")

        val effectiveBody = bigText?.takeIf { it.isNotBlank() }
            ?: text?.takeIf { it.isNotBlank() }
            ?: textLines?.takeIf { it.isNotBlank() }

        if (isGroupSummary && effectiveBody.isNullOrBlank()) {
            Log.d(TAG, "Stage=FILTERED_LISTENER pkg=$pkg keyHash=$keyHash reason=empty_group_summary")
            return
        }

        if (title.isNullOrBlank() && effectiveBody.isNullOrBlank()) {
            Log.d(TAG, "Stage=FILTERED_LISTENER pkg=$pkg keyHash=$keyHash reason=empty_content")
            return
        }

        Log.d(
            TAG,
            "Stage=RECEIVED pkg=$pkg keyHash=$keyHash groupSummary=$isGroupSummary hasTitle=${!title.isNullOrBlank()} hasBody=${!effectiveBody.isNullOrBlank()} hasSubText=${!subText.isNullOrBlank()}"
        )

        val input = NotificationInput(
            packageName = pkg,
            notificationKey = statusBarNotification.key,
            postedAt = statusBarNotification.postTime,
            title = title,
            body = effectiveBody,
            subText = subText
        )

        serviceScope.launch {
            runCatching {
                notificationProcessor.process(input)
            }.onFailure { throwable ->
                // Log only non-sensitive metadata (never log title, body, amounts, or account IDs).
                Log.w(TAG, "Stage=ERROR pkg=$pkg keyHash=$keyHash error=${throwable::class.java.simpleName}")
            }
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        // Intentionally a no-op: removing a status bar notification must never undo or alter
        // recorded financial transactions or pending review candidates.
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    private companion object {
        const val TAG = "LudesNotifPipeline"
    }
}
