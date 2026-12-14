package com.example.data

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import com.example.model.AppUsageEntry
import com.example.model.RecentAppEntry
import java.util.Calendar

data class ScreenTimeData(
    val hasPermission: Boolean,
    val totalMinutesToday: Int,
    val topApps: List<AppUsageEntry>
)

object RecentAppsEngine {

    private val STATIC_EXCLUDED_PACKAGES = setOf(
        "ginlemon.flowerfree",
        "ginlemon.flowerpro",
        "com.android.systemui",
        "com.android.launcher",
        "com.android.launcher3",
        "com.google.android.apps.nexuslauncher",
        "com.sec.android.app.launcher",
        "com.miui.home",
        "com.oneplus.launcher",
        "com.oppo.launcher",
        "com.google.android.permissioncontroller",
        "com.android.permissioncontroller",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.google.android.inputmethod.latin",
        "com.samsung.android.honeyboard",
        "com.touchtype.swiftkey",
        "com.microsoft.swiftkey",
        "com.baidu.input",
        "com.sohu.inputmethod.sogou",
        "android"
    )

    fun hasUsageAccessPermission(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        if (mode == AppOpsManager.MODE_ALLOWED) return true
        if (mode == AppOpsManager.MODE_DEFAULT) {
            // Some OEMs return MODE_DEFAULT even when granted; verify via lightweight query
            return try {
                val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                    ?: return false
                val now = System.currentTimeMillis()
                val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 3_600_000L, now)
                !stats.isNullOrEmpty()
            } catch (_: Exception) {
                false
            }
        }
        return false
    }

    fun openUsageAccessSettings(context: Context): Boolean {
        val packageIntent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(packageIntent)
            return true
        } catch (_: Exception) {
            // Fallback to general Usage Access list
        }
        return try {
            val generic = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(generic)
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Dynamically collects all Home Launchers (including Smart Launcher 6), the current active IME
     * keyboard, all enabled/installed IME keyboards, and non-app system overlays so they never
     * pollute Recent Apps or Screen Time.
     */
    fun buildExcludedPackages(context: Context): Set<String> {
        val excluded = STATIC_EXCLUDED_PACKAGES.toMutableSet()
        val pm = context.packageManager

        // 1. All installed Home Launchers (Smart Launcher 6 + system launchers)
        try {
            val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val homes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(homeIntent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(homeIntent, 0)
            }
            homes.forEach { info ->
                info.activityInfo?.packageName?.let { excluded.add(it) }
            }
        } catch (_: Exception) {
            // Best-effort
        }

        // 2. Current active default IME keyboard from Settings.Secure
        try {
            val defaultIme = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.DEFAULT_INPUT_METHOD
            )
            if (!defaultIme.isNullOrBlank()) {
                val imePkg = defaultIme.substringBefore('/')
                if (imePkg.isNotBlank()) excluded.add(imePkg)
            }
        } catch (_: Exception) {
            // Ignore on restricted OEMs
        }

        // 3. All enabled & installed InputMethodManager keyboards
        try {
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.enabledInputMethodList?.forEach { info ->
                if (!info.packageName.isNullOrBlank()) excluded.add(info.packageName)
            }
            imm?.inputMethodList?.forEach { info ->
                if (!info.packageName.isNullOrBlank()) excluded.add(info.packageName)
            }
        } catch (_: Exception) {
            // Ignore
        }

        // 4. All declared IME services via PackageManager query
        try {
            val imeIntent = Intent("android.view.InputMethod")
            val imes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentServices(imeIntent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentServices(imeIntent, 0)
            }
            imes.forEach { info ->
                info.serviceInfo?.packageName?.let { excluded.add(it) }
            }
        } catch (_: Exception) {
            // Ignore
        }

        return excluded
    }

    /**
     * Reads up to [maxCount] most recently used launchable apps, strictly excluding Smart Launcher 6,
     * all launchers, current & enabled IME keyboards, and non-launchable system processes.
     */
    fun getRecentApps(
        context: Context,
        maxCount: Int = 8,
        excludeSelf: Boolean = true
    ): List<RecentAppEntry> {
        if (!hasUsageAccessPermission(context)) return emptyList()
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return emptyList()
        val pm = context.packageManager
        val excluded = buildExcludedPackages(context).toMutableSet()
        if (excludeSelf) {
            excluded.add(context.packageName)
        }

        val now = System.currentTimeMillis()
        val latestTimestampByPkg = HashMap<String, Long>(64)

        // 1. High-precision UsageEvents over last 24 hours (instant detection right after switching apps!)
        try {
            val events = usm.queryEvents(now - 24L * 3_600_000L, now)
            val event = UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val type = event.eventType
                val isForeground = type == UsageEvents.Event.ACTIVITY_RESUMED ||
                    @Suppress("DEPRECATION") (type == UsageEvents.Event.MOVE_TO_FOREGROUND)
                if (isForeground) {
                    val pkg = event.packageName ?: continue
                    if (pkg in excluded) continue
                    val ts = event.timeStamp
                    val prev = latestTimestampByPkg[pkg] ?: 0L
                    if (ts > prev) {
                        latestTimestampByPkg[pkg] = ts
                    }
                }
            }
        } catch (_: Exception) {
            // Fallback to UsageStats below
        }

        // 2. Supplement with UsageStats over last 7 days so all 8 slots stay populated even after reboot
        try {
            val stats = usm.queryUsageStats(
                UsageStatsManager.INTERVAL_DAILY,
                now - 7L * 24L * 3_600_000L,
                now
            )
            stats?.forEach { stat ->
                val pkg = stat.packageName ?: return@forEach
                if (pkg in excluded) return@forEach
                val ts = stat.lastTimeUsed
                if (ts <= 0L) return@forEach
                val prev = latestTimestampByPkg[pkg] ?: 0L
                if (ts > prev) {
                    latestTimestampByPkg[pkg] = ts
                }
            }
        } catch (_: Exception) {
            // Ignore
        }

        val sorted = latestTimestampByPkg.entries.sortedByDescending { it.value }
        val results = ArrayList<RecentAppEntry>(maxCount)

        for ((pkg, ts) in sorted) {
            if (results.size >= maxCount) break
            if (!isLaunchableApp(pm, pkg)) continue
            val label = resolveAppLabel(pm, pkg)
            results.add(RecentAppEntry(packageName = pkg, appLabel = label, lastUsedMs = ts))
        }
        return results
    }

    /**
     * Lightweight signature string of the top recent packages so AtelierLiveSyncService
     * only re-renders placed Recent Apps widgets when the order actually changes!
     */
    fun computeRecentAppsSignature(context: Context, maxCount: Int = 8): String {
        val apps = getRecentApps(context, maxCount = maxCount, excludeSelf = true)
        return apps.joinToString("|") { it.packageName }
    }

    /**
     * Computes today's real screen time (from local 00:00:00) and top apps breakdown
     * using the exact same Usage Access permission.
     */
    fun readTodayScreenTime(context: Context): ScreenTimeData {
        if (!hasUsageAccessPermission(context)) {
            return ScreenTimeData(hasPermission = false, totalMinutesToday = 0, topApps = emptyList())
        }
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return ScreenTimeData(hasPermission = false, totalMinutesToday = 0, topApps = emptyList())

        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startOfDay = cal.timeInMillis
        val excluded = buildExcludedPackages(context)
        val pm = context.packageManager

        val durationByPkg = HashMap<String, Long>()
        val activeStartByPkg = HashMap<String, Long>()

        try {
            val events = usm.queryEvents(startOfDay, now)
            val event = UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val pkg = event.packageName ?: continue
                if (pkg in excluded) continue
                when (event.eventType) {
                    UsageEvents.Event.ACTIVITY_RESUMED,
                    @Suppress("DEPRECATION") UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                        activeStartByPkg[pkg] = event.timeStamp
                    }
                    UsageEvents.Event.ACTIVITY_PAUSED,
                    UsageEvents.Event.ACTIVITY_STOPPED,
                    @Suppress("DEPRECATION") UsageEvents.Event.MOVE_TO_BACKGROUND -> {
                        val started = activeStartByPkg.remove(pkg)
                        if (started != null && event.timeStamp > started) {
                            val delta = (event.timeStamp - started).coerceAtMost(4L * 3_600_000L)
                            durationByPkg[pkg] = (durationByPkg[pkg] ?: 0L) + delta
                        }
                    }
                }
            }
            // Add currently open foreground app elapsed time
            activeStartByPkg.forEach { (pkg, started) ->
                if (now > started) {
                    val delta = (now - started).coerceAtMost(2L * 3_600_000L)
                    durationByPkg[pkg] = (durationByPkg[pkg] ?: 0L) + delta
                }
            }
        } catch (_: Exception) {
            // Fallback below
        }

        // Supplement if event log was truncated on OEM
        if (durationByPkg.isEmpty()) {
            try {
                val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startOfDay, now)
                stats?.forEach { st ->
                    val pkg = st.packageName ?: return@forEach
                    if (pkg in excluded) return@forEach
                    if (st.totalTimeInForeground > 0L) {
                        durationByPkg[pkg] = (durationByPkg[pkg] ?: 0L) + st.totalTimeInForeground
                    }
                }
            } catch (_: Exception) {
                // Ignore
            }
        }

        val launchableTotals = durationByPkg.entries
            .filter { (pkg, ms) -> ms >= 15_000L && isLaunchableApp(pm, pkg) }
            .sortedByDescending { it.value }

        val totalMs = launchableTotals.sumOf { it.value }
        val totalMins = (totalMs / 60_000L).toInt().coerceAtLeast(0)

        val topApps = launchableTotals.take(4).map { (pkg, ms) ->
            val mins = (ms / 60_000L).toInt().coerceAtLeast(1)
            val share = if (totalMs > 0L) (ms.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) else 0f
            AppUsageEntry(
                packageName = pkg,
                appLabel = resolveAppLabel(pm, pkg),
                minutesToday = mins,
                shareFraction = share
            )
        }

        return ScreenTimeData(
            hasPermission = true,
            totalMinutesToday = totalMins,
            topApps = topApps
        )
    }

    /**
     * Lists all installed launchable user apps for the Custom Icon Editor and Standalone Icon Pack studio.
     */
    fun queryAllLaunchableApps(
        context: Context,
        includeLaunchersAndKeyboards: Boolean = false
    ): List<RecentAppEntry> {
        val pm = context.packageManager
        val excluded = if (includeLaunchersAndKeyboards) emptySet() else buildExcludedPackages(context)
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(mainIntent, 0)
            }
        } catch (_: Exception) {
            emptyList()
        }

        val seen = HashSet<String>()
        val result = ArrayList<RecentAppEntry>()
        resolved.forEach { info ->
            val pkg = info.activityInfo?.packageName ?: return@forEach
            if (pkg in excluded || !seen.add(pkg)) return@forEach
            val label = info.loadLabel(pm)?.toString()?.trim()?.takeIf { it.isNotBlank() }
                ?: resolveAppLabel(pm, pkg)
            result.add(RecentAppEntry(packageName = pkg, appLabel = label, lastUsedMs = 0L))
        }
        return result.sortedBy { it.appLabel.lowercase() }
    }

    private fun isLaunchableApp(pm: PackageManager, packageName: String): Boolean {
        return try {
            pm.getLaunchIntentForPackage(packageName) != null
        } catch (_: Exception) {
            false
        }
    }

    private fun resolveAppLabel(pm: PackageManager, packageName: String): String {
        return try {
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
            pm.getApplicationLabel(appInfo)?.toString()?.trim()?.takeIf { it.isNotBlank() }
                ?: packageName.substringAfterLast('.')
        } catch (_: Exception) {
            packageName.substringAfterLast('.')
        }
    }
}
