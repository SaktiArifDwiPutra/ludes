package com.personalfinance.placeholder.notification.service

import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.personalfinance.placeholder.data.local.AppDatabase
import com.personalfinance.placeholder.data.local.DefaultCategorySeeder
import com.personalfinance.placeholder.data.local.DefaultNotificationSourceSeeder
import com.personalfinance.placeholder.data.repository.AccountRepositoryImpl
import com.personalfinance.placeholder.data.repository.CategoryRepositoryImpl
import com.personalfinance.placeholder.data.repository.CategoryRuleRepositoryImpl
import com.personalfinance.placeholder.data.repository.NotificationRepositoryImpl
import com.personalfinance.placeholder.data.repository.TransactionRepositoryImpl
import com.personalfinance.placeholder.notification.NotificationSettingsStore
import com.personalfinance.placeholder.presentation.notifications.ListenerUiStatus
import com.personalfinance.placeholder.presentation.notifications.NotificationCenterViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class NotificationListenerStateTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val fixedClock = Clock.fixed(Instant.ofEpochMilli(1_780_000_000_000L), ZoneOffset.UTC)

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var settingsStore: NotificationSettingsStore
    private lateinit var stateStore: NotificationListenerStateStore
    private lateinit var viewModel: NotificationCenterViewModel

    @Before
    fun setUp() = runTest {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        db.categoryDao().insertAllIgnore(DefaultCategorySeeder.defaultCategories())
        db.notificationSourceDao().insertAllIgnore(DefaultNotificationSourceSeeder.defaultSources())

        settingsStore = NotificationSettingsStore(context).apply { setDetectionEnabled(true) }
        stateStore = NotificationListenerStateStore()

        val accountRepo = AccountRepositoryImpl(db, db.accountDao(), db.balanceAdjustmentDao(), fixedClock)
        val txRepo = TransactionRepositoryImpl(db, db.transactionDao(), db.accountDao(), db.categoryDao(), fixedClock)
        val notifRepo = NotificationRepositoryImpl(
            database = db,
            sourceDao = db.notificationSourceDao(),
            ownershipDao = db.accountOwnershipDao(),
            candidateDao = db.notificationCandidateDao(),
            dedupDao = db.notificationDedupDao(),
            accountDao = db.accountDao(),
            transactionRepository = txRepo,
            clock = fixedClock
        )
        viewModel = NotificationCenterViewModel(
            notificationRepository = notifRepo,
            accountRepository = accountRepo,
            categoryRepository = CategoryRepositoryImpl(db.categoryDao()),
            categoryRuleRepository = CategoryRuleRepositoryImpl(db, db.categoryRuleDao(), db.categoryDao(), fixedClock),
            settingsStore = settingsStore,
            listenerStateStore = stateStore
        )
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `ui state distinguishes revoked, granted-but-disconnected, connected-disabled, and active-connected`() = runTest {
        // 1. Permission not granted
        viewModel.refreshPermissionStatus(false)
        assertEquals(ListenerUiStatus.ACCESS_NOT_GRANTED, viewModel.uiState.first { !it.isLoading }.listenerUiStatus)

        // 2. Permission granted, listener disconnected
        viewModel.refreshPermissionStatus(true)
        assertEquals(
            ListenerUiStatus.ACCESS_GRANTED_DISCONNECTED,
            viewModel.uiState.first { it.listenerUiStatus == ListenerUiStatus.ACCESS_GRANTED_DISCONNECTED }.listenerUiStatus
        )

        // 3. Listener connects -> active and connected
        stateStore.onConnected(1_000L)
        val connectedState = viewModel.uiState.first { it.listenerUiStatus == ListenerUiStatus.ACTIVE_AND_CONNECTED }
        assertTrue(connectedState.isPermissionGranted)
        assertTrue(connectedState.isListenerConnected)

        // 4. Global detection disabled while connected
        viewModel.setDetectionEnabled(false)
        assertEquals(
            ListenerUiStatus.ACCESS_GRANTED_CONNECTED_DISABLED,
            viewModel.uiState.first { it.listenerUiStatus == ListenerUiStatus.ACCESS_GRANTED_CONNECTED_DISABLED }.listenerUiStatus
        )

        // 5. Listener disconnects while permission stays granted
        viewModel.setDetectionEnabled(true)
        stateStore.onDisconnected(2_000L)
        val disconnectedState = viewModel.uiState.first { !it.isListenerConnected && it.isPermissionGranted }
        assertEquals(ListenerUiStatus.ACCESS_GRANTED_DISCONNECTED, disconnectedState.listenerUiStatus)
        assertFalse(disconnectedState.isListenerConnected)
    }

    @Test
    fun `rebind requests respect permission state, connected state, and cooldown without retry loops`() {
        val listenerComponent = ComponentName(context, FinanceNotificationListenerService::class.java).flattenToString()

        // Revoked -> never calls requestRebind
        Settings.Secure.putString(context.contentResolver, "enabled_notification_listeners", "")
        var invocations = 0
        assertEquals(
            RebindAttemptResult.PERMISSION_NOT_GRANTED,
            NotificationAccessHelper.requestRebindIfNeeded(context, stateStore, 10_000L) { invocations++ }
        )
        assertEquals(0, invocations)

        // Granted & disconnected -> invokes once, blocks repeated auto calls within 30s cooldown
        Settings.Secure.putString(context.contentResolver, "enabled_notification_listeners", listenerComponent)
        assertEquals(
            RebindAttemptResult.REBIND_REQUESTED,
            NotificationAccessHelper.requestRebindIfNeeded(context, stateStore, 10_000L) { invocations++ }
        )
        assertEquals(1, invocations)

        assertEquals(
            RebindAttemptResult.COOLDOWN_SKIPPED,
            NotificationAccessHelper.requestRebindIfNeeded(context, stateStore, 20_000L) { invocations++ }
        )
        assertEquals(1, invocations)

        // Allowed again after 30s auto cooldown
        assertEquals(
            RebindAttemptResult.REBIND_REQUESTED,
            NotificationAccessHelper.requestRebindIfNeeded(context, stateStore, 45_000L) { invocations++ }
        )
        assertEquals(2, invocations)

        // Already connected -> never re-requests
        stateStore.onConnected(46_000L)
        assertEquals(
            RebindAttemptResult.ALREADY_CONNECTED,
            NotificationAccessHelper.requestRebindIfNeeded(context, stateStore, 100_000L, manualRequest = true) { invocations++ }
        )
        assertEquals(2, invocations)
    }
}
