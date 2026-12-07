package com.personalfinance.placeholder.notification.service

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.util.Log
import androidx.core.app.NotificationManagerCompat

enum class RebindAttemptResult {
    PERMISSION_NOT_GRANTED,
    ALREADY_CONNECTED,
    COOLDOWN_SKIPPED,
    REBIND_REQUESTED,
    REBIND_FAILED
}

object NotificationAccessHelper {

    private const val TAG = "LudesNotifPipeline"

    fun listenerComponentName(context: Context): ComponentName =
        ComponentName(context, FinanceNotificationListenerService::class.java)

    fun isNotificationAccessGranted(context: Context): Boolean {
        val enabledPackages = NotificationManagerCompat.getEnabledListenerPackages(context)
        return context.packageName in enabledPackages
    }

    /**
     * Requests Android to re-bind [FinanceNotificationListenerService] when Notification Access
     * is granted in system settings but the service is not currently connected.
     * Protected by [NotificationListenerStateStore.tryAcquireRebindSlot] to prevent retry loops.
     */
    fun requestRebindIfNeeded(
        context: Context,
        stateStore: NotificationListenerStateStore,
        nowMillis: Long,
        manualRequest: Boolean = false,
        rebindInvoker: (ComponentName) -> Unit = { component ->
            NotificationListenerService.requestRebind(component)
        }
    ): RebindAttemptResult {
        if (!isNotificationAccessGranted(context)) {
            return RebindAttemptResult.PERMISSION_NOT_GRANTED
        }
        if (stateStore.isCurrentlyConnected) {
            return RebindAttemptResult.ALREADY_CONNECTED
        }
        if (!stateStore.tryAcquireRebindSlot(isPermissionGranted = true, nowMillis = nowMillis, manualRequest = manualRequest)) {
            return RebindAttemptResult.COOLDOWN_SKIPPED
        }

        val component = listenerComponentName(context)
        return runCatching {
            rebindInvoker(component)
            Log.d(TAG, "Stage=LISTENER_REBIND_REQUESTED manual=$manualRequest sdk=${Build.VERSION.SDK_INT}")
            RebindAttemptResult.REBIND_REQUESTED
        }.getOrElse { throwable ->
            Log.w(TAG, "Stage=LISTENER_REBIND_FAILED error=${throwable::class.java.simpleName}")
            RebindAttemptResult.REBIND_FAILED
        }
    }

    fun openNotificationListenerSettings(context: Context): Boolean =
        startSafeSettingsActivity(context, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))

    fun openAppDetailsSettings(context: Context): Boolean {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }
        return startSafeSettingsActivity(context, intent)
    }

    fun openBackgroundOrBatterySettings(context: Context): Boolean {
        val batteryIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        return startSafeSettingsActivity(context, batteryIntent) || openAppDetailsSettings(context)
    }

    /**
     * Attempts Xiaomi/HyperOS Security Center Autostart management screen when present on the
     * device, falling back gracefully to LUDES App Details settings on other devices/ROMs.
     */
    fun openAutostartOrAppSettings(context: Context): Boolean {
        val miuiCandidates = listOf(
            ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
            ComponentName("com.miui.securitycenter", "com.miui.powercenter.PowerSettings")
        )
        for (component in miuiCandidates) {
            val intent = Intent().setComponent(component)
            if (startSafeSettingsActivity(context, intent)) {
                return true
            }
        }
        return openAppDetailsSettings(context)
    }

    private fun startSafeSettingsActivity(context: Context, intent: Intent): Boolean {
        return try {
            val launchIntent = Intent(intent).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (launchIntent.resolveActivity(context.packageManager) == null) {
                return false
            }
            context.startActivity(launchIntent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }
}

