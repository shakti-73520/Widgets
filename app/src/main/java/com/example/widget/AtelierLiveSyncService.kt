package com.example.widget

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.DeviceTelemetryReader
import com.example.data.WidgetConfigStore
import com.example.model.WidgetCategory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Calendar
import kotlin.math.roundToInt

/**
 * Battery-smart, second-by-second real-time sync engine for Atelier Widgets.
 *
 * - Registers live runtime system broadcasts blocked from static manifests
 *   (ACTION_BATTERY_CHANGED, ACTION_TIME_TICK, ACTION_SCREEN_ON/OFF, ACTION_USER_PRESENT).
 * - While the screen is interactive, runs a wall-clock-aligned 1.000s loop (+15ms) that
 *   selectively pushes updates ONLY to widgets whose live data actually changed.
 * - Immediately suspends ticking when the screen turns OFF so standby battery draw is near zero,
 *   then triggers an instant sub-50ms full sync the moment the screen wakes or unlocks.
 */
class AtelierLiveSyncService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var tickJob: Job? = null
    private var isReceiverRegistered = false

    @Volatile
    private var lastMinuteKey: Long = -1L

    @Volatile
    private var lastDayKey: Int = -1

    @Volatile
    private var lastBatterySignature: String = ""

    @Volatile
    private var lastTelemetrySignature: String = ""

    @Volatile
    private var lastRecentAppsSignature: String = ""

    private val liveSystemReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_BATTERY_CHANGED -> {
                    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
                    val pct = if (level >= 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else -1
                    val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                    val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                        status == BatteryManager.BATTERY_STATUS_FULL
                    val temp = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)
                    val voltage = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) / 20 // 20mV bucket to avoid micro-jitter
                    val sig = "$pct|$charging|$temp|$voltage"
                    if (sig != lastBatterySignature) {
                        lastBatterySignature = sig
                        serviceScope.launch {
                            AtelierWidgetUpdater.refreshCategories(
                                applicationContext,
                                setOf(WidgetCategory.BATTERY, WidgetCategory.COCKPIT, WidgetCategory.TELEMETRY)
                            )
                            AtelierLiveSyncController.recordSyncTick()
                        }
                    }
                }

                Intent.ACTION_POWER_CONNECTED,
                Intent.ACTION_POWER_DISCONNECTED -> {
                    lastBatterySignature = ""
                    serviceScope.launch {
                        AtelierWidgetUpdater.refreshCategories(
                            applicationContext,
                            setOf(WidgetCategory.BATTERY, WidgetCategory.COCKPIT, WidgetCategory.TELEMETRY)
                        )
                        AtelierLiveSyncController.recordSyncTick()
                    }
                }

                Intent.ACTION_TIME_TICK,
                Intent.ACTION_TIME_CHANGED,
                Intent.ACTION_TIMEZONE_CHANGED -> {
                    lastMinuteKey = System.currentTimeMillis() / 60_000L
                    serviceScope.launch {
                        AtelierWidgetUpdater.refreshCategories(
                            applicationContext,
                            setOf(WidgetCategory.CLOCK, WidgetCategory.COCKPIT, WidgetCategory.CALENDAR)
                        )
                        AtelierLiveSyncController.recordSyncTick()
                    }
                }

                Intent.ACTION_DATE_CHANGED -> {
                    serviceScope.launch {
                        AtelierWidgetUpdater.refreshCategories(
                            applicationContext,
                            setOf(WidgetCategory.CALENDAR, WidgetCategory.CLOCK, WidgetCategory.COCKPIT)
                        )
                        AtelierLiveSyncController.recordSyncTick()
                    }
                }

                Intent.ACTION_SCREEN_ON,
                Intent.ACTION_USER_PRESENT -> {
                    serviceScope.launch {
                        DeviceTelemetryReader.invalidateUsageCache()
                        AtelierWidgetUpdater.refreshAllWidgets(applicationContext)
                        AtelierLiveSyncController.recordSyncTick()
                    }
                    startInteractiveSecondLoop()
                }

                Intent.ACTION_SCREEN_OFF -> {
                    stopInteractiveSecondLoop()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
        promoteToForeground()
        registerLiveBroadcasts()
        AtelierLiveSyncController.setServiceRunning(true)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_SYNC) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (!WidgetConfigStore.isLiveSyncEnabled(applicationContext)) {
            stopSelf()
            return START_NOT_STICKY
        }

        promoteToForeground()

        // Immediate sync on start so widgets are 100% up-to-date right away
        serviceScope.launch {
            if (AtelierWidgetUpdater.countPlacedWidgets(applicationContext) == 0 &&
                intent?.getBooleanExtra(EXTRA_ALLOW_IDLE_KEEPALIVE, false) != true
            ) {
                // Keep service light if user just enabled live sync before pinning their first widget
                AtelierLiveSyncController.recordSyncTick()
            } else {
                AtelierWidgetUpdater.refreshAllWidgets(applicationContext)
                AtelierLiveSyncController.recordSyncTick()
            }
        }

        if (isScreenInteractive()) {
            startInteractiveSecondLoop()
        }

        return START_STICKY
    }

    override fun onDestroy() {
        stopInteractiveSecondLoop()
        unregisterLiveBroadcasts()
        AtelierLiveSyncController.setServiceRunning(false)
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun isScreenInteractive(): Boolean {
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
        return pm.isInteractive
    }

    private fun startInteractiveSecondLoop() {
        if (tickJob?.isActive == true) return
        tickJob = serviceScope.launch {
            var tickCounter = 0L
            while (isActive) {
                if (!isScreenInteractive()) {
                    break
                }
                val now = System.currentTimeMillis()
                val sleepMs = (1000L - (now % 1000L) + 15L).coerceIn(100L, 1050L)
                delay(sleepMs)

                if (!isScreenInteractive()) {
                    break
                }

                tickCounter++
                val currentMs = System.currentTimeMillis()
                val minuteKey = currentMs / 60_000L
                val cal = Calendar.getInstance().apply { timeInMillis = currentMs }
                val dayKey = cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)

                val placedCount = AtelierWidgetUpdater.countPlacedWidgets(applicationContext)
                if (placedCount == 0) {
                    AtelierLiveSyncController.recordSyncTick()
                    continue
                }

                var didUpdateAny = false

                // 1. Exact minute rollover -> refresh Clock, Cockpit, Countdown & Screen Time within 15ms of :00
                if (minuteKey != lastMinuteKey) {
                    lastMinuteKey = minuteKey
                    DeviceTelemetryReader.invalidateUsageCache()
                    AtelierWidgetUpdater.refreshCategories(
                        applicationContext,
                        setOf(
                            WidgetCategory.CLOCK,
                            WidgetCategory.COCKPIT,
                            WidgetCategory.COUNTDOWN,
                            WidgetCategory.SCREEN_TIME
                        )
                    )
                    didUpdateAny = true
                } else {
                    // 2. Second-by-second sync for Clock/Cockpit/Countdown widgets displaying seconds or sweeping analog hand
                    val updatedSec = AtelierWidgetUpdater.refreshSecondTickWidgets(applicationContext)
                    if (updatedSec) didUpdateAny = true
                }

                // 3. Midnight / date rollover -> refresh Calendar, Countdown, Screen Time & Habit Tally
                if (dayKey != lastDayKey) {
                    lastDayKey = dayKey
                    AtelierWidgetUpdater.refreshCategories(
                        applicationContext,
                        setOf(
                            WidgetCategory.CALENDAR,
                            WidgetCategory.COUNTDOWN,
                            WidgetCategory.SCREEN_TIME,
                            WidgetCategory.HABIT_COUNTER
                        )
                    )
                    didUpdateAny = true
                }

                // 4. Every second: verify battery level/charging/temp directly (bulletproof on OEM ROMs)
                val snap = DeviceTelemetryReader.readSnapshot(applicationContext, 0)
                val batSig = "${snap.batteryLevel}|${snap.isCharging}|${(snap.batteryTempC * 10f).roundToInt()}|${snap.batteryVoltageMv / 20}"
                if (batSig != lastBatterySignature) {
                    lastBatterySignature = batSig
                    AtelierWidgetUpdater.refreshCategories(
                        applicationContext,
                        setOf(WidgetCategory.BATTERY, WidgetCategory.COCKPIT, WidgetCategory.TELEMETRY)
                    )
                    didUpdateAny = true
                }

                // 5. Every 2 seconds: check RAM/Storage/Uptime AND Live Recent Apps switch detection
                if (tickCounter % 2L == 0L) {
                    val ramTenths = (snap.ramUsedGb * 10f).roundToInt()
                    val telSig = "${snap.ramPercent}|$ramTenths|${snap.storagePercent}|${snap.uptimeFormatted}"
                    if (telSig != lastTelemetrySignature) {
                        lastTelemetrySignature = telSig
                        AtelierWidgetUpdater.refreshCategories(
                            applicationContext,
                            setOf(WidgetCategory.TELEMETRY, WidgetCategory.COCKPIT)
                        )
                        didUpdateAny = true
                    }

                    val recentSig = com.example.data.RecentAppsEngine.computeRecentAppsSignature(applicationContext, 8)
                    if (recentSig != lastRecentAppsSignature) {
                        lastRecentAppsSignature = recentSig
                        DeviceTelemetryReader.invalidateUsageCache()
                        AtelierWidgetUpdater.refreshCategories(
                            applicationContext,
                            setOf(WidgetCategory.RECENT_APPS, WidgetCategory.SCREEN_TIME)
                        )
                        didUpdateAny = true
                    }
                }

                if (didUpdateAny) {
                    AtelierLiveSyncController.recordSyncTick()
                }
            }
        }
    }

    private fun stopInteractiveSecondLoop() {
        tickJob?.cancel()
        tickJob = null
    }

    private fun registerLiveBroadcasts() {
        if (isReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(
            this,
            liveSystemReceiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED
        )
        isReceiverRegistered = true
    }

    private fun unregisterLiveBroadcasts() {
        if (!isReceiverRegistered) return
        try {
            unregisterReceiver(liveSystemReceiver)
        } catch (_: IllegalArgumentException) {
            // Already unregistered
        }
        isReceiverRegistered = false
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.live_sync_channel_name),
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                description = getString(R.string.live_sync_channel_desc)
                setShowBadge(false)
                setSound(null, null)
                enableLights(false)
                enableVibration(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            this,
            901,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, AtelierLiveSyncService::class.java).apply {
            action = ACTION_STOP_SYNC
        }
        val stopPi = PendingIntent.getService(
            this,
            902,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(getString(R.string.live_sync_notif_title))
            .setContentText(getString(R.string.live_sync_notif_body))
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setSilent(true)
            .setOngoing(true)
            .setShowWhen(false)
            .setContentIntent(contentPi)
            .addAction(0, getString(R.string.live_sync_notif_pause), stopPi)
            .build()
    }

    private fun promoteToForeground() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        private const val CHANNEL_ID = "atelier_live_widget_sync_v1"
        private const val NOTIFICATION_ID = 4812
        const val ACTION_START_SYNC = "com.example.action.START_ATELIER_LIVE_SYNC"
        const val ACTION_STOP_SYNC = "com.example.action.STOP_ATELIER_LIVE_SYNC"
        const val EXTRA_ALLOW_IDLE_KEEPALIVE = "extra_allow_idle_keepalive"
    }
}

data class LiveSyncDiagnostics(
    val isLiveSyncEnabled: Boolean,
    val isServiceRunning: Boolean,
    val isBatteryUnrestricted: Boolean,
    val canScheduleExactAlarms: Boolean,
    val lastSyncTimestampMs: Long
)

object AtelierLiveSyncController {

    private val _isServiceRunning = MutableStateFlow(false)
    val isServiceRunning: StateFlow<Boolean> = _isServiceRunning.asStateFlow()

    private val _lastSyncTimestampMs = MutableStateFlow(System.currentTimeMillis())
    val lastSyncTimestampMs: StateFlow<Long> = _lastSyncTimestampMs.asStateFlow()

    internal fun setServiceRunning(running: Boolean) {
        _isServiceRunning.value = running
    }

    internal fun recordSyncTick() {
        _lastSyncTimestampMs.value = System.currentTimeMillis()
    }

    fun inspect(context: Context): LiveSyncDiagnostics {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val batteryUnrestricted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            pm?.isIgnoringBatteryOptimizations(context.packageName) ?: true
        } else {
            true
        }
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        val exactAlarms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager?.canScheduleExactAlarms() ?: false
        } else {
            true
        }
        return LiveSyncDiagnostics(
            isLiveSyncEnabled = WidgetConfigStore.isLiveSyncEnabled(context),
            isServiceRunning = _isServiceRunning.value,
            isBatteryUnrestricted = batteryUnrestricted,
            canScheduleExactAlarms = exactAlarms,
            lastSyncTimestampMs = _lastSyncTimestampMs.value
        )
    }

    fun startLiveSync(context: Context, allowIdleKeepAlive: Boolean = true): Boolean {
        val appCtx = context.applicationContext
        WidgetConfigStore.setLiveSyncEnabled(appCtx, true)
        val intent = Intent(appCtx, AtelierLiveSyncService::class.java).apply {
            action = AtelierLiveSyncService.ACTION_START_SYNC
            putExtra(AtelierLiveSyncService.EXTRA_ALLOW_IDLE_KEEPALIVE, allowIdleKeepAlive)
        }
        return try {
            ContextCompat.startForegroundService(appCtx, intent)
            true
        } catch (_: Exception) {
            // Android 12+ background FGS restriction fallback -> exact alarm watchdog handles updates
            AtelierWidgetUpdater.scheduleNextMinuteTick(appCtx)
            false
        }
    }

    fun stopLiveSync(context: Context) {
        val appCtx = context.applicationContext
        WidgetConfigStore.setLiveSyncEnabled(appCtx, false)
        try {
            appCtx.stopService(Intent(appCtx, AtelierLiveSyncService::class.java))
        } catch (_: Exception) {
            // Ignore if already stopped
        }
        _isServiceRunning.value = false
    }

    /**
     * Safe auto-starter called from foreground activities, pinning, and widget updates.
     * Never crashes under Android 12–16 FGS background restrictions.
     */
    fun ensureRunningIfEnabled(context: Context, fromForeground: Boolean = false) {
        val appCtx = context.applicationContext
        if (!WidgetConfigStore.isLiveSyncEnabled(appCtx)) return
        val hasWidgets = AtelierWidgetUpdater.countPlacedWidgets(appCtx) > 0
        if (!hasWidgets && !fromForeground) return
        if (_isServiceRunning.value) return
        if (hasWidgets) {
            startLiveSync(appCtx, allowIdleKeepAlive = fromForeground)
        }
    }

    fun openBatteryOptimizationSettings(context: Context): Boolean {
        val intents = listOf(
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
        )
        for (intent in intents) {
            try {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                return true
            } catch (_: Exception) {
                // Try next fallback intent
            }
        }
        return false
    }

    fun openExactAlarmSettings(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
        return try {
            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.fromParts("package", context.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}

class AtelierSystemEventReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            "android.intent.action.QUICKBOOT_POWERON",
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_POWER_CONNECTED,
            Intent.ACTION_POWER_DISCONNECTED,
            Intent.ACTION_BATTERY_LOW,
            Intent.ACTION_BATTERY_OKAY -> {
                AtelierWidgetUpdater.refreshAllWidgets(context)
                if (AtelierWidgetUpdater.countPlacedWidgets(context) > 0) {
                    AtelierWidgetUpdater.scheduleNextMinuteTick(context)
                    AtelierLiveSyncController.ensureRunningIfEnabled(context, fromForeground = false)
                }
            }
        }
    }
}
