package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.CustomStaticWidget
import com.example.model.LiveDeviceSnapshot
import com.example.model.ThemeFamily
import com.example.model.WidgetCategory
import com.example.model.WidgetConfig
import com.example.model.WidgetTheme
import com.example.widget.render.WidgetCanvasRenderer

@Composable
fun RenderedWidgetCanvas(
    category: WidgetCategory,
    config: WidgetConfig,
    snapshot: LiveDeviceSnapshot,
    widthDp: Int,
    heightDp: Int,
    modifier: Modifier = Modifier,
    maxHeight: Dp = 240.dp,
    iconVersion: Int = 0
) {
    val context = LocalContext.current
    val needsSecondTick = config.showSeconds ||
        (category == WidgetCategory.CLOCK && config.variantIndex == 1) ||
        (category == WidgetCategory.COUNTDOWN && config.countdownFormat.ticksEverySecond)
    val secondKey = if (needsSecondTick) snapshot.second else -1
    val usageKey = if (category == WidgetCategory.RECENT_APPS || category == WidgetCategory.SCREEN_TIME) {
        "${snapshot.hasUsagePermission}|${snapshot.screenTimeTotalMins}|${snapshot.recentApps.joinToString(",") { it.packageName }}|$iconVersion"
    } else {
        ""
    }
    val bitmap = remember(
        category,
        config,
        snapshot.hour24,
        snapshot.minute,
        secondKey,
        snapshot.dayOfMonth,
        snapshot.batteryLevel,
        snapshot.isCharging,
        snapshot.batteryTempC,
        snapshot.batteryVoltageMv,
        snapshot.ramPercent,
        snapshot.storagePercent,
        snapshot.quoteText,
        usageKey,
        widthDp,
        heightDp
    ) {
        WidgetCanvasRenderer.renderWidgetBitmap(
            context = context,
            category = category,
            config = config,
            snapshot = snapshot,
            widthDp = widthDp,
            heightDp = heightDp,
            forRemoteViews = false
        ).asImageBitmap()
    }

    val aspect = (widthDp.toFloat() / heightDp.coerceAtLeast(1).toFloat()).coerceIn(0.18f, 6.5f)

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        val imageModifier = if (aspect < 1.0f) {
            Modifier
                .height(maxHeight)
                .aspectRatio(aspect, matchHeightConstraintsFirst = true)
        } else {
            Modifier
                .fillMaxWidth()
                .height(maxHeight)
                .aspectRatio(aspect, matchHeightConstraintsFirst = aspect < 1.35f)
        }
        Image(
            bitmap = bitmap,
            contentDescription = "${category.title} preview in ${config.theme.title} style",
            contentScale = ContentScale.Fit,
            modifier = imageModifier
        )
    }
}

@Composable
fun RenderedCustomStaticCanvas(
    item: CustomStaticWidget,
    widthDp: Int = item.defaultWidthDp,
    heightDp: Int = item.defaultHeightDp,
    modifier: Modifier = Modifier,
    maxHeight: Dp = 250.dp
) {
    val context = LocalContext.current
    val bitmap = remember(item, widthDp, heightDp) {
        WidgetCanvasRenderer.renderCustomStaticBitmap(
            context = context,
            item = item,
            widthDp = widthDp,
            heightDp = heightDp,
            forRemoteViews = false
        ).asImageBitmap()
    }

    val aspect = (widthDp.toFloat() / heightDp.coerceAtLeast(1).toFloat()).coerceIn(0.6f, 2.2f)

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Image(
            bitmap = bitmap,
            contentDescription = "${item.title} static widget preview",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth()
                .height(maxHeight)
                .aspectRatio(aspect, matchHeightConstraintsFirst = aspect < 1.35f)
        )
    }
}

@Composable
fun WallpaperStageContainer(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val bgTop = Color(0xFF121722)
    val bgBot = Color(0xFF0A0D14)
    val dotColor = Color(0x26E2BE78)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(bgTop, bgBot)))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f), RoundedCornerShape(22.dp))
            .drawBehind {
                val spacing = 22.dp.toPx()
                var x = spacing
                while (x < size.width) {
                    var y = spacing
                    while (y < size.height) {
                        drawCircle(color = dotColor, radius = 1.2.dp.toPx(), center = Offset(x, y))
                        y += spacing
                    }
                    x += spacing
                }
            }
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
fun AtelierThemeSwatchChip(
    theme: WidgetTheme,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        animationSpec = spring(),
        label = "swatch_border"
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        animationSpec = spring(),
        label = "swatch_bg"
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bgColor,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
        modifier = modifier
            .testTag("theme_chip_${theme.id}")
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(Color(theme.bezelStart), Color(theme.bezelEnd))
                        )
                    )
                    .padding(4.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Color(theme.faceStart)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(Color(theme.accentPrimary))
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = theme.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = theme.tagline,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun ThemeFamilySelectorCard(
    family: ThemeFamily,
    previewTheme: WidgetTheme,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        animationSpec = spring(),
        label = "family_border"
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        animationSpec = spring(),
        label = "family_bg"
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = bgColor,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
        modifier = modifier
            .testTag("theme_family_${family.id}")
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(Color(previewTheme.bezelStart), Color(previewTheme.bezelEnd))
                        )
                    )
                    .padding(4.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Color(previewTheme.faceStart)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(Color(previewTheme.accentPrimary))
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = family.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (family == ThemeFamily.ATELIER_CLASSIC) {
                        previewTheme.title
                    } else {
                        "3D Cobalt & Gold"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

