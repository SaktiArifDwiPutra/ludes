package com.personalfinance.placeholder

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.personalfinance.placeholder.notification.service.NotificationAccessHelper
import com.personalfinance.placeholder.notification.service.NotificationListenerStateStore
import com.personalfinance.placeholder.presentation.navigation.FinanceAppScaffold
import com.personalfinance.placeholder.presentation.theme.PersonalFinanceTheme
import dagger.hilt.android.AndroidEntryPoint
import java.time.Clock
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var listenerStateStore: NotificationListenerStateStore

    @Inject
    lateinit var clock: Clock

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PersonalFinanceTheme {
                FinanceAppScaffold()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::listenerStateStore.isInitialized && ::clock.isInitialized) {
            NotificationAccessHelper.requestRebindIfNeeded(
                context = applicationContext,
                stateStore = listenerStateStore,
                nowMillis = clock.millis(),
                manualRequest = false
            )
        }
    }
}

