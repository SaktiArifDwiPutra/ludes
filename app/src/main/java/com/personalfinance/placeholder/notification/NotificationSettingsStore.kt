package com.personalfinance.placeholder.notification

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Local-only preference store for global notification detection toggle.
 */
@Singleton
class NotificationSettingsStore @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _isDetectionEnabled = MutableStateFlow(prefs.getBoolean(KEY_ENABLED, false))
    val isDetectionEnabled: StateFlow<Boolean> = _isDetectionEnabled.asStateFlow()

    fun isEnabledSync(): Boolean = prefs.getBoolean(KEY_ENABLED, false)

    fun setDetectionEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
        _isDetectionEnabled.value = enabled
    }

    private companion object {
        const val PREFS_NAME = "notification_detection_prefs"
        const val KEY_ENABLED = "detection_enabled"
    }
}

