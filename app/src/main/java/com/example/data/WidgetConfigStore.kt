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
            .putBoolean("w_${appWidgetId}_configured", true)
            .apply()
    }

    fun hasWidgetConfig(context: Context, appWidgetId: Int): Boolean =
        prefs(context).getBoolean("w_${appWidgetId}_configured", false)

    fun loadWidgetConfig(context: Context, appWidgetId: Int, fallbackCategory: WidgetCategory): WidgetConfig {
        val p = prefs(context)
        if (!p.getBoolean("w_${appWidgetId}_configured", false)) {
            return consumeOrReadPendingPinConfig(context, fallbackCategory, consume = false)
        }
        return WidgetConfig(
            theme = WidgetTheme.fromId(p.getString("w_${appWidgetId}_theme", WidgetTheme.ROYAL_HELM.id)),
            variantIndex = p.getInt("w_${appWidgetId}_variant", 0).coerceIn(0, 2),
            use24Hour = p.getBoolean("w_${appWidgetId}_24h", false),
            showSeconds = p.getBoolean("w_${appWidgetId}_sec", false),
            showDetailRow = p.getBoolean("w_${appWidgetId}_detail", true),
            cornerRadiusFactor = p.getFloat("w_${appWidgetId}_corner", 0.65f).coerceIn(0.2f, 1.0f),
            surfaceOpacity = p.getFloat("w_${appWidgetId}_opacity", 1.0f).coerceIn(0.65f, 1.0f),
            quoteIndex = p.getInt("w_${appWidgetId}_quote", 0),
            countdownTitle = p.getString("w_${appWidgetId}_cd_title", "NEET")?.takeIf { it.isNotBlank() } ?: "NEET",
            countdownTargetDate = p.getString("w_${appWidgetId}_cd_date", "2027-05-02")?.takeIf { it.isNotBlank() } ?: "2027-05-02",
            countdownFormat = CountdownFormat.fromId(p.getString("w_${appWidgetId}_cd_fmt", CountdownFormat.DAYS.id))
        )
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
            .putLong("${k}_ts", System.currentTimeMillis())
            .apply()
    }

    fun consumeOrReadPendingPinConfig(
        context: Context,
        category: WidgetCategory,
        consume: Boolean
    ): WidgetConfig {
        val p = prefs(context)
        val k = "pending_${category.id}"
        val ts = p.getLong("${k}_ts", 0L)
        if (ts == 0L) {
            return WidgetConfig()
        }
        val config = WidgetConfig(
            theme = WidgetTheme.fromId(p.getString("${k}_theme", WidgetTheme.ROYAL_HELM.id)),
            variantIndex = p.getInt("${k}_variant", 0).coerceIn(0, 2),
            use24Hour = p.getBoolean("${k}_24h", false),
            showSeconds = p.getBoolean("${k}_sec", false),
            showDetailRow = p.getBoolean("${k}_detail", true),
            cornerRadiusFactor = p.getFloat("${k}_corner", 0.65f).coerceIn(0.2f, 1.0f),
            surfaceOpacity = p.getFloat("${k}_opacity", 1.0f).coerceIn(0.65f, 1.0f),
            quoteIndex = p.getInt("${k}_quote", 0),
            countdownTitle = p.getString("${k}_cd_title", "NEET")?.takeIf { it.isNotBlank() } ?: "NEET",
            countdownTargetDate = p.getString("${k}_cd_date", "2027-05-02")?.takeIf { it.isNotBlank() } ?: "2027-05-02",
            countdownFormat = CountdownFormat.fromId(p.getString("${k}_cd_fmt", CountdownFormat.DAYS.id))
        )
        if (consume) {
            p.edit().remove("${k}_ts").apply()
        }
        return config
    }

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
