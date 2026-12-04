package com.personalfinance.placeholder.notification.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.personalfinance.placeholder.notification.parser.NotificationInput
import com.personalfinance.placeholder.notification.pipeline.NotificationProcessor
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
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

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val statusBarNotification = sbn ?: return
        val pkg = statusBarNotification.packageName ?: return
        if (pkg == applicationContext.packageName) return

        val notification = statusBarNotification.notification ?: return
        if ((notification.flags and Notification.FLAG_ONGOING_EVENT) != 0 ||
            (notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0
        ) {
            return
        }

        val extras = notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()

        val effectiveBody = bigText?.takeIf { it.isNotBlank() } ?: text
        if (title.isNullOrBlank() && effectiveBody.isNullOrBlank()) return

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
}

