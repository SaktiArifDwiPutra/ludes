package com.personalfinance.placeholder.notification.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

data class ListenerConnectionSnapshot(
    val isConnected: Boolean = false,
    val lastConnectedAtMillis: Long? = null,
    val lastDisconnectedAtMillis: Long? = null,
    val lastRebindRequestAtMillis: Long? = null,
    val rebindRequestCount: Int = 0
)

/**
 * Process-scoped state tracker for [FinanceNotificationListenerService]'s actual OS binding
 * lifecycle (`onListenerConnected` / `onListenerDisconnected`), separate from Android's
 * Secure Settings allowlist (`enabled_notification_listeners`).
 */
@Singleton
class NotificationListenerStateStore @Inject constructor() {

    private val _state = MutableStateFlow(ListenerConnectionSnapshot())
    val state: StateFlow<ListenerConnectionSnapshot> = _state.asStateFlow()

    private val rebindLock = Any()
    private val serviceBoundHint = AtomicBoolean(false)

    val isCurrentlyConnected: Boolean
        get() = _state.value.isConnected || serviceBoundHint.get()

    fun onConnected(nowMillis: Long) {
        serviceBoundHint.set(true)
        _state.update {
            it.copy(
                isConnected = true,
                lastConnectedAtMillis = nowMillis
            )
        }
    }

    fun onDisconnected(nowMillis: Long) {
        serviceBoundHint.set(false)
        _state.update {
            it.copy(
                isConnected = false,
                lastDisconnectedAtMillis = nowMillis
            )
        }
    }

    /**
     * Checks whether calling `NotificationListenerService.requestRebind` is allowed without
     * causing retry loops. Enforces [AUTO_REBIND_COOLDOWN_MILLIS] for automatic checks and
     * [MANUAL_REBIND_DEBOUNCE_MILLIS] for manual taps.
     */
    fun tryAcquireRebindSlot(
        isPermissionGranted: Boolean,
        nowMillis: Long,
        manualRequest: Boolean = false
    ): Boolean {
        if (!isPermissionGranted || isCurrentlyConnected) return false
        val cooldown = if (manualRequest) MANUAL_REBIND_DEBOUNCE_MILLIS else AUTO_REBIND_COOLDOWN_MILLIS
        synchronized(rebindLock) {
            val current = _state.value
            if (!isPermissionGranted || current.isConnected) return false
            val lastAttempt = current.lastRebindRequestAtMillis
            if (lastAttempt != null && (nowMillis - lastAttempt) < cooldown) {
                return false
            }
            _state.value = current.copy(
                lastRebindRequestAtMillis = nowMillis,
                rebindRequestCount = current.rebindRequestCount + 1
            )
            return true
        }
    }

    companion object {
        const val AUTO_REBIND_COOLDOWN_MILLIS: Long = 30_000L
        const val MANUAL_REBIND_DEBOUNCE_MILLIS: Long = 3_000L
    }
}
