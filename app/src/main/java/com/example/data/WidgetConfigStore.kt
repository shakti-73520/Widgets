package com.example.data

import android.content.Context
import com.example.model.CountdownFormat
import com.example.model.WidgetCategory
import com.example.model.WidgetConfig
import com.example.model.WidgetTheme

object WidgetConfigStore {

    private const val PREFS_NAME = "atelier_widget_configs_v1"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveWidgetConfig(context: Context, appWidgetId: Int, config: WidgetConfig) {
        prefs(context).edit()
            .putString("w_${appWidgetId}_theme", config.theme.id)
            .putInt("w_${appWidgetId}_variant", config.variantIndex)
            .putBoolean("w_${appWidgetId}_24h", config.use24Hour)
            .putBoolean("w_${appWidgetId}_sec", config.showSeconds)
            .putBoolean("w_${appWidgetId}_detail", config.showDetailRow)
            .putFloat("w_${appWidgetId}_corner", config.cornerRadiusFactor)
            .putFloat("w_${appWidgetId}_opacity", config.surfaceOpacity)
            .putInt("w_${appWidgetId}_quote", config.quoteIndex)
            .putString("w_${appWidgetId}_cd_title", config.countdownTitle)
            .putString("w_${appWidgetId}_cd_date", config.countdownTargetDate)
            .putString("w_${appWidgetId}_cd_fmt", config.countdownFormat.id)
            .putInt("w_${appWidgetId}_recent_cnt", config.recentAppCount.coerceIn(3, 8))
            .putBoolean("w_${appWidgetId}_app_labels", config.showAppLabels)
            .putInt("w_${appWidgetId}_st_goal", config.screenTimeGoalMins.coerceIn(30, 720))
            .putString("w_${appWidgetId}_habit_title", config.habitTitle)
            .putInt("w_${appWidgetId}_habit_cnt", config.habitCount.coerceAtLeast(0))
            .putInt("w_${appWidgetId}_habit_tgt", config.habitTarget.coerceIn(1, 99))
            .putInt("w_${appWidgetId}_habit_streak", config.habitStreak.coerceAtLeast(0))
            .putString("w_${appWidgetId}_habit_date", config.habitLastDateIso)
            .putString("w_${appWidgetId}_note_title", config.noteTitle)
            .putString("w_${appWidgetId}_note_body", config.noteBody)
            .putBoolean("w_${appWidgetId}_configured", true)
            .apply()
    }

    fun hasWidgetConfig(context: Context, appWidgetId: Int): Boolean =
        prefs(context).getBoolean("w_${appWidgetId}_configured", false)

    fun loadWidgetConfig(
        context: Context,
        appWidgetId: Int,
        fallbackCategory: WidgetCategory,
        fallbackVariantIndex: Int = 0
    ): WidgetConfig {
        val p = prefs(context)
        if (!p.getBoolean("w_${appWidgetId}_configured", false)) {
            return consumeOrReadPendingPinConfig(
                context = context,
                category = fallbackCategory,
                consume = false,
                fallbackVariantIndex = fallbackVariantIndex
            )
        }
        val maxVariant = fallbackCategory.variants.lastIndex.coerceAtLeast(0)
        val loaded = WidgetConfig(
            theme = WidgetTheme.fromId(p.getString("w_${appWidgetId}_theme", WidgetTheme.ROYAL_HELM.id)),
            variantIndex = p.getInt("w_${appWidgetId}_variant", fallbackVariantIndex).coerceIn(0, maxVariant),
            use24Hour = p.getBoolean("w_${appWidgetId}_24h", false),
            showSeconds = p.getBoolean("w_${appWidgetId}_sec", false),
            showDetailRow = p.getBoolean("w_${appWidgetId}_detail", true),
            cornerRadiusFactor = p.getFloat("w_${appWidgetId}_corner", 0.65f).coerceIn(0.2f, 1.0f),
            surfaceOpacity = p.getFloat("w_${appWidgetId}_opacity", 1.0f).coerceIn(0.65f, 1.0f),
            quoteIndex = p.getInt("w_${appWidgetId}_quote", 0),
            countdownTitle = p.getString("w_${appWidgetId}_cd_title", "NEET")?.takeIf { it.isNotBlank() } ?: "NEET",
            countdownTargetDate = p.getString("w_${appWidgetId}_cd_date", "2027-05-02")?.takeIf { it.isNotBlank() } ?: "2027-05-02",
            countdownFormat = CountdownFormat.fromId(p.getString("w_${appWidgetId}_cd_fmt", CountdownFormat.DAYS.id)),
            recentAppCount = p.getInt("w_${appWidgetId}_recent_cnt", 5).coerceIn(3, 8),
            showAppLabels = p.getBoolean("w_${appWidgetId}_app_labels", false),
            screenTimeGoalMins = p.getInt("w_${appWidgetId}_st_goal", 240).coerceIn(30, 720),
            habitTitle = p.getString("w_${appWidgetId}_habit_title", "Study Sessions")?.takeIf { it.isNotBlank() } ?: "Study Sessions",
            habitCount = p.getInt("w_${appWidgetId}_habit_cnt", 0).coerceAtLeast(0),
            habitTarget = p.getInt("w_${appWidgetId}_habit_tgt", 8).coerceIn(1, 99),
            habitStreak = p.getInt("w_${appWidgetId}_habit_streak", 0).coerceAtLeast(0),
            habitLastDateIso = p.getString("w_${appWidgetId}_habit_date", "").orEmpty(),
            noteTitle = p.getString("w_${appWidgetId}_note_title", "Daily Focus")?.takeIf { it.isNotBlank() } ?: "Daily Focus",
            noteBody = p.getString("w_${appWidgetId}_note_body", "Revise Physics formulas\nSolve 45 Biology MCQs\nReview Organic reactions").orEmpty()
        )
        return if (fallbackCategory == WidgetCategory.HABIT_COUNTER) {
            rolloverHabitIfNewDay(context, appWidgetId, loaded)
        } else {
            loaded
        }
    }

    fun deleteWidgetConfig(context: Context, appWidgetId: Int) {
        prefs(context).edit()
            .remove("w_${appWidgetId}_theme")
            .remove("w_${appWidgetId}_variant")
            .remove("w_${appWidgetId}_24h")
            .remove("w_${appWidgetId}_sec")
            .remove("w_${appWidgetId}_detail")
            .remove("w_${appWidgetId}_corner")
            .remove("w_${appWidgetId}_opacity")
            .remove("w_${appWidgetId}_quote")
            .remove("w_${appWidgetId}_cd_title")
            .remove("w_${appWidgetId}_cd_date")
            .remove("w_${appWidgetId}_cd_fmt")
            .remove("w_${appWidgetId}_recent_cnt")
            .remove("w_${appWidgetId}_app_labels")
            .remove("w_${appWidgetId}_st_goal")
            .remove("w_${appWidgetId}_habit_title")
            .remove("w_${appWidgetId}_habit_cnt")
            .remove("w_${appWidgetId}_habit_tgt")
            .remove("w_${appWidgetId}_habit_streak")
            .remove("w_${appWidgetId}_habit_date")
            .remove("w_${appWidgetId}_note_title")
            .remove("w_${appWidgetId}_note_body")
            .remove("w_${appWidgetId}_configured")
            .remove("w_${appWidgetId}_custom_static")
            .remove("w_${appWidgetId}_custom_rot")
            .remove("w_${appWidgetId}_custom_token")
            .remove("w_${appWidgetId}_custom_bound")
            .apply()
    }

    fun savePendingPinConfig(context: Context, category: WidgetCategory, config: WidgetConfig) {
        val k = "pending_${category.id}"
        prefs(context).edit()
            .putString("${k}_theme", config.theme.id)
            .putInt("${k}_variant", config.variantIndex)
            .putBoolean("${k}_24h", config.use24Hour)
            .putBoolean("${k}_sec", config.showSeconds)
            .putBoolean("${k}_detail", config.showDetailRow)
            .putFloat("${k}_corner", config.cornerRadiusFactor)
            .putFloat("${k}_opacity", config.surfaceOpacity)
            .putInt("${k}_quote", config.quoteIndex)
            .putString("${k}_cd_title", config.countdownTitle)
            .putString("${k}_cd_date", config.countdownTargetDate)
            .putString("${k}_cd_fmt", config.countdownFormat.id)
            .putInt("${k}_recent_cnt", config.recentAppCount.coerceIn(3, 8))
            .putBoolean("${k}_app_labels", config.showAppLabels)
            .putInt("${k}_st_goal", config.screenTimeGoalMins.coerceIn(30, 720))
            .putString("${k}_habit_title", config.habitTitle)
            .putInt("${k}_habit_cnt", config.habitCount.coerceAtLeast(0))
            .putInt("${k}_habit_tgt", config.habitTarget.coerceIn(1, 99))
            .putInt("${k}_habit_streak", config.habitStreak.coerceAtLeast(0))
            .putString("${k}_habit_date", todayIsoDate())
            .putString("${k}_note_title", config.noteTitle)
            .putString("${k}_note_body", config.noteBody)
            .putLong("${k}_ts", System.currentTimeMillis())
            .apply()
    }

    fun consumeOrReadPendingPinConfig(
        context: Context,
        category: WidgetCategory,
        consume: Boolean,
        fallbackVariantIndex: Int = 0
    ): WidgetConfig {
        val p = prefs(context)
        val k = "pending_${category.id}"
        val maxVariant = category.variants.lastIndex.coerceAtLeast(0)
        val safeFallbackVariant = fallbackVariantIndex.coerceIn(0, maxVariant)
        val ts = p.getLong("${k}_ts", 0L)
        if (ts == 0L) {
            return WidgetConfig(
                variantIndex = safeFallbackVariant,
                habitLastDateIso = todayIsoDate()
            )
        }
        val config = WidgetConfig(
            theme = WidgetTheme.fromId(p.getString("${k}_theme", WidgetTheme.ROYAL_HELM.id)),
            variantIndex = p.getInt("${k}_variant", safeFallbackVariant).coerceIn(0, maxVariant),
            use24Hour = p.getBoolean("${k}_24h", false),
            showSeconds = p.getBoolean("${k}_sec", false),
            showDetailRow = p.getBoolean("${k}_detail", true),
            cornerRadiusFactor = p.getFloat("${k}_corner", 0.65f).coerceIn(0.2f, 1.0f),
            surfaceOpacity = p.getFloat("${k}_opacity", 1.0f).coerceIn(0.65f, 1.0f),
            quoteIndex = p.getInt("${k}_quote", 0),
            countdownTitle = p.getString("${k}_cd_title", "NEET")?.takeIf { it.isNotBlank() } ?: "NEET",
            countdownTargetDate = p.getString("${k}_cd_date", "2027-05-02")?.takeIf { it.isNotBlank() } ?: "2027-05-02",
            countdownFormat = CountdownFormat.fromId(p.getString("${k}_cd_fmt", CountdownFormat.DAYS.id)),
            recentAppCount = p.getInt("${k}_recent_cnt", 5).coerceIn(3, 8),
            showAppLabels = p.getBoolean("${k}_app_labels", false),
            screenTimeGoalMins = p.getInt("${k}_st_goal", 240).coerceIn(30, 720),
            habitTitle = p.getString("${k}_habit_title", "Study Sessions")?.takeIf { it.isNotBlank() } ?: "Study Sessions",
            habitCount = p.getInt("${k}_habit_cnt", 0).coerceAtLeast(0),
            habitTarget = p.getInt("${k}_habit_tgt", 8).coerceIn(1, 99),
            habitStreak = p.getInt("${k}_habit_streak", 0).coerceAtLeast(0),
            habitLastDateIso = p.getString("${k}_habit_date", todayIsoDate()).orEmpty(),
            noteTitle = p.getString("${k}_note_title", "Daily Focus")?.takeIf { it.isNotBlank() } ?: "Daily Focus",
            noteBody = p.getString("${k}_note_body", "Revise Physics formulas\nSolve 45 Biology MCQs\nReview Organic reactions").orEmpty()
        )
        if (consume) {
            p.edit().remove("${k}_ts").apply()
        }
        return config
    }

    fun stepHabitCounter(context: Context, appWidgetId: Int, delta: Int): WidgetConfig {
        val current = loadWidgetConfig(context, appWidgetId, WidgetCategory.HABIT_COUNTER)
        val today = todayIsoDate()
        val prevCount = current.habitCount
        val nextCount = (prevCount + delta).coerceIn(0, 999)
        var nextStreak = current.habitStreak
        if (prevCount < current.habitTarget && nextCount >= current.habitTarget) {
            nextStreak += 1
        } else if (prevCount >= current.habitTarget && nextCount < current.habitTarget && nextStreak > 0) {
            nextStreak -= 1
        }
        val updated = current.copy(
            habitCount = nextCount,
            habitStreak = nextStreak,
            habitLastDateIso = today
        )
        saveWidgetConfig(context, appWidgetId, updated)
        return updated
    }

    private fun rolloverHabitIfNewDay(
        context: Context,
        appWidgetId: Int,
        config: WidgetConfig
    ): WidgetConfig {
        val today = todayIsoDate()
        if (config.habitLastDateIso.isBlank() || config.habitLastDateIso == today) {
            return config
        }
        val nextStreak = if (config.habitCount >= config.habitTarget) config.habitStreak else 0
        val rolled = config.copy(
            habitCount = 0,
            habitStreak = nextStreak,
            habitLastDateIso = today
        )
        saveWidgetConfig(context, appWidgetId, rolled)
        return rolled
    }

    fun todayIsoDate(): String =
        java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())

    fun hasCustomStaticBinding(context: Context, appWidgetId: Int): Boolean =
        prefs(context).getBoolean("w_${appWidgetId}_custom_bound", false)

    fun saveCustomStaticWidget(
        context: Context,
        appWidgetId: Int,
        customId: String,
        rotationDegrees: Float = 0f,
        token: Long = System.currentTimeMillis()
    ) {
        prefs(context).edit()
            .putString("w_${appWidgetId}_custom_static", customId)
            .putFloat("w_${appWidgetId}_custom_rot", rotationDegrees)
            .putLong("w_${appWidgetId}_custom_token", token)
            .putBoolean("w_${appWidgetId}_custom_bound", true)
            .apply()
    }

    fun loadCustomStaticWidget(context: Context, appWidgetId: Int): String {
        val p = prefs(context)
        return p.getString("w_${appWidgetId}_custom_static", null)
            ?: p.getString("pending_custom_static_id", null)
            ?: com.example.model.CustomStaticWidget.BHAGAVAD_GITA_6_5.id
    }

    fun loadCustomStaticRotation(context: Context, appWidgetId: Int): Float {
        val p = prefs(context)
        return if (p.contains("w_${appWidgetId}_custom_rot")) {
            p.getFloat("w_${appWidgetId}_custom_rot", 0f)
        } else if (p.contains("pending_custom_static_rot")) {
            p.getFloat("pending_custom_static_rot", 0f)
        } else {
            0f
        }
    }

    fun loadCustomStaticToken(context: Context, appWidgetId: Int): Long {
        val p = prefs(context)
        return if (p.contains("w_${appWidgetId}_custom_token")) {
            p.getLong("w_${appWidgetId}_custom_token", 1L)
        } else {
            p.getLong("pending_custom_static_token", 1L)
        }
    }

    fun savePendingCustomStaticWidget(
        context: Context,
        customId: String,
        rotationDegrees: Float = 0f,
        token: Long = System.currentTimeMillis()
    ) {
        prefs(context).edit()
            .putString("pending_custom_static_id", customId)
            .putFloat("pending_custom_static_rot", rotationDegrees)
            .putLong("pending_custom_static_token", token)
            .apply()
    }

    fun readPendingCustomStaticWidget(context: Context): Triple<String, Float, Long> {
        val p = prefs(context)
        val id = p.getString("pending_custom_static_id", null)
            ?: com.example.model.CustomStaticWidget.BHAGAVAD_GITA_6_5.id
        val rot = p.getFloat("pending_custom_static_rot", 0f)
        val tok = p.getLong("pending_custom_static_token", System.currentTimeMillis())
        return Triple(id, rot, tok)
    }

    fun cycleQuoteIndex(context: Context, appWidgetId: Int, category: WidgetCategory): WidgetConfig {
        val current = loadWidgetConfig(context, appWidgetId, category)
        val next = current.copy(quoteIndex = (current.quoteIndex + 1) % DeviceTelemetryReader.MANTRAS.size)
        saveWidgetConfig(context, appWidgetId, next)
        return next
    }

    fun isLiveSyncEnabled(context: Context): Boolean =
        prefs(context).getBoolean("live_sync_enabled", true)

    fun setLiveSyncEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("live_sync_enabled", enabled).apply()
    }
}
