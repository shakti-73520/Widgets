package com.example.data

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import com.example.model.LiveDeviceSnapshot
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object DeviceTelemetryReader {

    data class MantraQuote(val text: String, val author: String)

    val MANTRAS: List<MantraQuote> = listOf(
        MantraQuote("Good design is as little design as possible.", "Dieter Rams"),
        MantraQuote("Simplicity is the ultimate sophistication.", "Leonardo da Vinci"),
        MantraQuote("Details are not the details. They make the design.", "Charles Eames"),
        MantraQuote("Precision is a quiet form of respect.", "Atelier Motto"),
        MantraQuote("Measure what matters; silence the rest.", "Studio Note"),
        MantraQuote("Craft begins where convenience ends.", "Horology Maxim"),
        MantraQuote("Calm surfaces invite clear thinking.", "Kyoto Principle"),
        MantraQuote("Form follows clarity, and beauty follows honesty.", "Bauhaus Folio"),
        MantraQuote("Time well framed becomes time well lived.", "Chronograph Rule"),
        MantraQuote("Subtract until every remaining mark earns its place.", "Editorial Law"),
        MantraQuote("Make one thing extraordinarily well today.", "Daily Focus"),
        MantraQuote("Patience polishes what haste leaves rough.", "Maker's Creed"),
        MantraQuote("Every great tool disappears into the hand.", "Industrial Ethos"),
        MantraQuote("Order in space creates stillness in mind.", "Atelier Study"),
        MantraQuote("Small daily discipline outlasts sudden bursts.", "Studio Almanac"),
        MantraQuote("Let light, proportion, and restraint speak first.", "Architectural Note")
    )

    fun readSnapshot(context: Context, quoteIndex: Int = 0): LiveDeviceSnapshot {
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance().apply { timeInMillis = now }

        val hour24 = cal.get(Calendar.HOUR_OF_DAY)
        val hour12Raw = cal.get(Calendar.HOUR)
        val hour12 = if (hour12Raw == 0) 12 else hour12Raw
        val minute = cal.get(Calendar.MINUTE)
        val second = cal.get(Calendar.SECOND)
        val amPm = if (cal.get(Calendar.AM_PM) == Calendar.AM) "AM" else "PM"

        val utcFormat = SimpleDateFormat("HH:mm", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val utcTimeFormatted = utcFormat.format(Date(now)) + " UTC"

        val dayOfWeekShort = SimpleDateFormat("EEE", Locale.getDefault()).format(cal.time).uppercase(Locale.getDefault())
        val dayOfWeekFull = SimpleDateFormat("EEEE", Locale.getDefault()).format(cal.time)
        val monthShort = SimpleDateFormat("MMM", Locale.getDefault()).format(cal.time).uppercase(Locale.getDefault())
        val monthFull = SimpleDateFormat("MMMM", Locale.getDefault()).format(cal.time)
        val dayOfMonth = cal.get(Calendar.DAY_OF_MONTH)
        val year = cal.get(Calendar.YEAR)
        val dayOfYear = cal.get(Calendar.DAY_OF_YEAR)
        val totalDaysInYear = cal.getActualMaximum(Calendar.DAY_OF_YEAR)
        val weekOfYear = cal.get(Calendar.WEEK_OF_YEAR)
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)

        val firstOfMonth = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.DAY_OF_MONTH, 1)
        }
        // Sunday = 0 .. Saturday = 6
        val firstDayOfMonthOffset = (firstOfMonth.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY).coerceIn(0, 6)
        val dayProgress = ((hour24 * 60f + minute) / 1440f).coerceIn(0f, 1f)

        // Real Battery telemetry via sticky broadcast
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val rawLevel = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val rawScale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryLevel = if (rawLevel >= 0 && rawScale > 0) {
            ((rawLevel * 100f) / rawScale.toFloat()).toInt().coerceIn(0, 100)
        } else {
            val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
            bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.coerceIn(0, 100) ?: 78
        }
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 300) ?: 300
        val batteryTempC = tempTenths / 10f
        val batteryVoltageMv = batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 3950) ?: 3950
        val healthCode = batteryIntent?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_GOOD)
            ?: BatteryManager.BATTERY_HEALTH_GOOD
        val batteryHealthLabel = when (healthCode) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Optimal"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Warm"
            BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "High V"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Service"
            else -> "Nominal"
        }

        // Real RAM telemetry via ActivityManager
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memInfo)
        val ramTotalBytes = memInfo.totalMem.coerceAtLeast(1L)
        val ramAvailBytes = memInfo.availMem.coerceIn(0L, ramTotalBytes)
        val ramUsedBytes = ramTotalBytes - ramAvailBytes
        val gbDivisor = 1024f * 1024f * 1024f
        val ramTotalGb = ramTotalBytes / gbDivisor
        val ramUsedGb = ramUsedBytes / gbDivisor
        val ramPercent = ((ramUsedBytes.toFloat() / ramTotalBytes.toFloat()) * 100f).toInt().coerceIn(1, 100)

        // Real Internal Storage via StatFs
        val dataDir = Environment.getDataDirectory()
        val statFs = StatFs(dataDir.path)
        val storageTotalBytes = statFs.totalBytes.coerceAtLeast(1L)
        val storageFreeBytes = statFs.availableBytes.coerceIn(0L, storageTotalBytes)
        val storageUsedBytes = storageTotalBytes - storageFreeBytes
        val storageTotalGb = storageTotalBytes / gbDivisor
        val storageFreeGb = storageFreeBytes / gbDivisor
        val storageUsedGb = storageUsedBytes / gbDivisor
        val storagePercent = ((storageUsedBytes.toFloat() / storageTotalBytes.toFloat()) * 100f).toInt().coerceIn(1, 100)

        // Real Uptime
        val uptimeMs = SystemClock.elapsedRealtime()
        val totalMinutes = uptimeMs / 60_000L
        val uptimeHours = (totalMinutes / 60L).toInt()
        val uptimeMins = (totalMinutes % 60L).toInt()
        val uptimeFormatted = if (uptimeHours >= 24) {
            val days = uptimeHours / 24
            val remHours = uptimeHours % 24
            "${days}d ${remHours}h"
        } else {
            "${uptimeHours}h ${uptimeMins}m"
        }

        val resolvedIndex = ((quoteIndex % MANTRAS.size) + MANTRAS.size) % MANTRAS.size
        val mantra = MANTRAS[resolvedIndex]

        val usage = readCachedUsage(context, now)

        return LiveDeviceSnapshot(
            timeMillis = now,
            hour12 = hour12,
            hour24 = hour24,
            minute = minute,
            second = second,
            amPm = amPm,
            utcTimeFormatted = utcTimeFormatted,
            dayOfWeekShort = dayOfWeekShort,
            dayOfWeekFull = dayOfWeekFull,
            monthShort = monthShort,
            monthFull = monthFull,
            dayOfMonth = dayOfMonth,
            year = year,
            dayOfYear = dayOfYear,
            totalDaysInYear = totalDaysInYear,
            weekOfYear = weekOfYear,
            firstDayOfMonthOffset = firstDayOfMonthOffset,
            daysInMonth = daysInMonth,
            dayProgress = dayProgress,
            batteryLevel = batteryLevel,
            isCharging = isCharging,
            batteryTempC = batteryTempC,
            batteryVoltageMv = batteryVoltageMv,
            batteryHealthLabel = batteryHealthLabel,
            ramUsedGb = ramUsedGb,
            ramTotalGb = ramTotalGb,
            ramPercent = ramPercent,
            storageUsedGb = storageUsedGb,
            storageTotalGb = storageTotalGb,
            storageFreeGb = storageFreeGb,
            storagePercent = storagePercent,
            uptimeFormatted = uptimeFormatted,
            quoteText = mantra.text,
            quoteAuthor = mantra.author,
            hasUsagePermission = usage.hasPermission,
            recentApps = usage.recentApps,
            screenTimeTotalMins = usage.screenTimeTotalMins,
            topUsageApps = usage.topApps
        )
    }

    private data class CachedUsage(
        val fetchedAtMs: Long,
        val hasPermission: Boolean,
        val recentApps: List<com.example.model.RecentAppEntry>,
        val screenTimeTotalMins: Int,
        val topApps: List<com.example.model.AppUsageEntry>
    )

    @Volatile
    private var cachedUsage: CachedUsage? = null

    fun invalidateUsageCache() {
        cachedUsage = null
    }

    private fun readCachedUsage(context: Context, nowMs: Long): CachedUsage {
        val existing = cachedUsage
        if (existing != null && (nowMs - existing.fetchedAtMs) in 0L..1_800L) {
            return existing
        }
        val hasPerm = RecentAppsEngine.hasUsageAccessPermission(context)
        val recent = if (hasPerm) RecentAppsEngine.getRecentApps(context, maxCount = 8) else emptyList()
        val screenTime = if (hasPerm) {
            RecentAppsEngine.readTodayScreenTime(context)
        } else {
            ScreenTimeData(hasPermission = false, totalMinutesToday = 0, topApps = emptyList())
        }
        val fresh = CachedUsage(
            fetchedAtMs = nowMs,
            hasPermission = hasPerm,
            recentApps = recent,
            screenTimeTotalMins = screenTime.totalMinutesToday,
            topApps = screenTime.topApps
        )
        cachedUsage = fresh
        return fresh
    }
}
