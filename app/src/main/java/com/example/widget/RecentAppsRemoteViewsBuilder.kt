package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.provider.Settings
import android.view.View
import android.widget.RemoteViews
import com.example.R
import com.example.WidgetConfigureActivity
import com.example.data.IconPackManager
import com.example.model.LiveDeviceSnapshot
import com.example.model.WidgetCategory
import com.example.model.WidgetConfig
import com.example.model.WidgetTheme
import com.example.widget.render.WidgetUtilityRenderers
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Builds the interactive hybrid RemoteViews for the Live Recent Apps widget so every icon
 * (3 to 8 slots, 1-row dock or 2-row grid) launches its app directly on tap while preserving
 * the sculpted Royal Helm (without chakra) or Atelier Classic theme chassis behind it.
 */
object RecentAppsRemoteViewsBuilder {

    private val ROW1_SLOTS = intArrayOf(
        R.id.recent_slot_0,
        R.id.recent_slot_1,
        R.id.recent_slot_2,
        R.id.recent_slot_3,
        R.id.recent_slot_4,
        R.id.recent_slot_5,
        R.id.recent_slot_6,
        R.id.recent_slot_7
    )
    private val ROW1_ICONS = intArrayOf(
        R.id.recent_icon_0,
        R.id.recent_icon_1,
        R.id.recent_icon_2,
        R.id.recent_icon_3,
        R.id.recent_icon_4,
        R.id.recent_icon_5,
        R.id.recent_icon_6,
        R.id.recent_icon_7
    )
    private val ROW1_LABELS = intArrayOf(
        R.id.recent_label_0,
        R.id.recent_label_1,
        R.id.recent_label_2,
        R.id.recent_label_3,
        R.id.recent_label_4,
        R.id.recent_label_5,
        R.id.recent_label_6,
        R.id.recent_label_7
    )

    private val ROW2_SLOTS = intArrayOf(
        R.id.recent_slot_r2_0,
        R.id.recent_slot_r2_1,
        R.id.recent_slot_r2_2,
        R.id.recent_slot_r2_3
    )
    private val ROW2_ICONS = intArrayOf(
        R.id.recent_icon_r2_0,
        R.id.recent_icon_r2_1,
        R.id.recent_icon_r2_2,
        R.id.recent_icon_r2_3
    )
    private val ROW2_LABELS = intArrayOf(
        R.id.recent_label_r2_0,
        R.id.recent_label_r2_1,
        R.id.recent_label_r2_2,
        R.id.recent_label_r2_3
    )

    fun build(
        context: Context,
        appWidgetId: Int,
        config: WidgetConfig,
        widthDp: Int,
        heightDp: Int,
        snapshot: LiveDeviceSnapshot,
        backgroundBitmap: Bitmap
    ): RemoteViews {
        val count = config.recentAppCount.coerceIn(3, 8)
        val apps = snapshot.recentApps.take(count)
        val grid = WidgetUtilityRenderers.computeRecentAppsGrid(
            count = apps.size.coerceAtLeast(1),
            widthDp = widthDp,
            heightDp = heightDp,
            variantIndex = config.variantIndex
        )
        val isVerticalLayout = if (!snapshot.hasUsagePermission || apps.isEmpty()) {
            WidgetUtilityRenderers.isVerticalRecentAppsLayout(widthDp, heightDp, config.variantIndex)
        } else {
            grid.isVertical
        }

        val layoutRes = if (isVerticalLayout) {
            R.layout.widget_recent_apps_vertical_host
        } else {
            R.layout.widget_recent_apps_host
        }
        val views = RemoteViews(context.packageName, layoutRes)
        views.setImageViewBitmap(R.id.widget_canvas_image, backgroundBitmap)

        // Match inner overlay padding tightly to the sculpted bezel thickness so icons hug the full
        // vertical height on horizontal docks AND the full column width on vertical 1×4 strips.
        val density = context.resources.displayMetrics.density.coerceIn(1.5f, 4f)
        val minDp = min(widthDp, heightDp).coerceAtLeast(36)
        val isRoyal = config.theme == WidgetTheme.ROYAL_HELM
        val tight = config.variantIndex == 2
        val padXdp: Float
        val padYdp: Float
        if (isVerticalLayout) {
            padXdp = (minDp * when {
                isRoyal -> 0.135f
                else -> 0.10f
            }).coerceIn(5f, 16f)
            padYdp = (minDp * when {
                isRoyal -> 0.13f
                else -> 0.095f
            }).coerceIn(6f, 18f)
        } else {
            padXdp = (minDp * when {
                isRoyal && tight -> 0.115f
                isRoyal -> 0.145f
                tight -> 0.08f
                else -> 0.11f
            }).coerceIn(7f, 22f)
            padYdp = (heightDp * when {
                isRoyal && tight -> 0.085f
                isRoyal -> 0.115f
                tight -> 0.07f
                else -> 0.095f
            }).coerceIn(4f, 16f)
        }
        val padXPx = (padXdp * density).roundToInt()
        val padYPx = (padYdp * density).roundToInt()
        views.setViewPadding(R.id.recent_apps_overlay, padXPx, padYPx, padXPx, padYPx)

        // Outer bezel tap opens Widget Configuration (count 3-8, theme, icon pack, custom icons)
        val configIntent = Intent(context, WidgetConfigureActivity::class.java).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            putExtra(WidgetConfigureActivity.EXTRA_CATEGORY_ID, WidgetCategory.RECENT_APPS.id)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val configPi = PendingIntent.getActivity(
            context,
            appWidgetId + 20_000,
            configIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_root, configPi)

        // Permission not granted yet -> show direct 1-tap Usage Access prompt
        if (!snapshot.hasUsagePermission) {
            views.setViewVisibility(R.id.recent_permission_banner, View.VISIBLE)
            views.setTextViewText(
                R.id.recent_permission_banner,
                if (isVerticalLayout) "Tap for\nUsage\nAccess" else "Tap to Grant Usage Access for Live Recent Apps"
            )
            views.setTextColor(R.id.recent_permission_banner, config.theme.primaryInk)
            views.setViewVisibility(R.id.recent_row_1, View.GONE)
            views.setViewVisibility(R.id.recent_row_2, View.GONE)

            val permIntent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val permPi = PendingIntent.getActivity(
                context,
                appWidgetId + 70_000,
                permIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.recent_permission_banner, permPi)
            views.setOnClickPendingIntent(R.id.widget_root, permPi)
            return views
        }

        if (apps.isEmpty()) {
            views.setViewVisibility(R.id.recent_permission_banner, View.VISIBLE)
            views.setTextViewText(
                R.id.recent_permission_banner,
                if (isVerticalLayout) "Open\napps" else "Open a few apps to populate Live Recent Apps"
            )
            views.setTextColor(R.id.recent_permission_banner, config.theme.secondaryInk)
            views.setViewVisibility(R.id.recent_row_1, View.GONE)
            views.setViewVisibility(R.id.recent_row_2, View.GONE)
            return views
        }

        views.setViewVisibility(R.id.recent_permission_banner, View.GONE)
        val availWDp = (widthDp - padXdp * 2f).coerceAtLeast(28f)
        val availHDp = (heightDp - padYdp * 2f).coerceAtLeast(24f)
        val maxPerTrack = maxOf(grid.row1Count, grid.row2Count).coerceAtLeast(1)
        val trackCount = if (grid.useTwoRows) 2 else 1
        val cellSideDp = if (grid.isVertical) {
            min(availWDp / trackCount.toFloat(), availHDp / maxPerTrack.toFloat())
        } else {
            min(availWDp / maxPerTrack.toFloat(), availHDp / trackCount.toFloat())
        }
        val iconPx = (cellSideDp * density).roundToInt().coerceIn(72, 224)

        views.setViewVisibility(R.id.recent_row_1, View.VISIBLE)
        views.setViewVisibility(R.id.recent_row_2, if (grid.useTwoRows) View.VISIBLE else View.GONE)

        // Populate Row 1 slots (0..7) — pure clean icons only (no app names)
        for (i in ROW1_SLOTS.indices) {
            if (i < grid.row1Count && i < apps.size) {
                bindAppSlot(
                    context = context,
                    views = views,
                    appWidgetId = appWidgetId,
                    slotIndex = i,
                    slotId = ROW1_SLOTS[i],
                    iconId = ROW1_ICONS[i],
                    labelId = ROW1_LABELS[i],
                    packageName = apps[i].packageName,
                    iconPx = iconPx
                )
            } else {
                views.setViewVisibility(ROW1_SLOTS[i], View.GONE)
            }
        }

        // Populate Row 2 slots (0..3) — pure clean icons only (no app names)
        for (j in ROW2_SLOTS.indices) {
            val appIndex = grid.row1Count + j
            if (grid.useTwoRows && j < grid.row2Count && appIndex < apps.size) {
                bindAppSlot(
                    context = context,
                    views = views,
                    appWidgetId = appWidgetId,
                    slotIndex = appIndex,
                    slotId = ROW2_SLOTS[j],
                    iconId = ROW2_ICONS[j],
                    labelId = ROW2_LABELS[j],
                    packageName = apps[appIndex].packageName,
                    iconPx = iconPx
                )
            } else {
                views.setViewVisibility(ROW2_SLOTS[j], View.GONE)
            }
        }

        return views
    }

    private fun bindAppSlot(
        context: Context,
        views: RemoteViews,
        appWidgetId: Int,
        slotIndex: Int,
        slotId: Int,
        iconId: Int,
        labelId: Int,
        packageName: String,
        iconPx: Int
    ) {
        views.setViewVisibility(slotId, View.VISIBLE)
        views.setViewVisibility(labelId, View.GONE)

        val iconBitmap = IconPackManager.resolveAppIconBitmap(context, packageName, sizePx = iconPx)
        views.setImageViewBitmap(iconId, iconBitmap)

        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        }
        if (launchIntent != null) {
            val requestCode = (appWidgetId * 31 + slotIndex + 90_000) and 0x7FFFFFFF
            val launchPi = PendingIntent.getActivity(
                context,
                requestCode,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(slotId, launchPi)
        }
    }
}
