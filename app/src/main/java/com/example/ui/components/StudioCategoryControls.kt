package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.IconPackManager
import com.example.data.RecentAppsEngine
import com.example.model.LiveDeviceSnapshot
import com.example.model.WidgetConfig
import com.example.model.WidgetTheme
import kotlin.math.roundToInt

private val HABIT_PRESETS = listOf("Study Sessions", "Water Cups", "Mock Tests", "Pages Read", "Revision")
private val NOTE_TITLE_PRESETS = listOf("Focus Note", "Today's Plan", "Formula List", "Reminder")

@Composable
fun UsageAccessPermissionBanner(
    hasPermission: Boolean,
    reasonText: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val accent = if (hasPermission) Color(0xFF00E676) else Color(0xFFFFB74D)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (hasPermission) Icons.Filled.CheckCircle else Icons.Filled.Security,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (hasPermission) "Usage Access Active" else "Usage Access Permission Required",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (hasPermission) {
                            "Live tracking active. Smart Launcher 6 & keyboards are automatically excluded."
                        } else {
                            reasonText
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!hasPermission) {
                Button(
                    onClick = { RecentAppsEngine.openUsageAccessSettings(context) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("grant_usage_access_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(Icons.Filled.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Grant Usage Access")
                }
            }
        }
    }
}

@Composable
fun RecentAppsStudioSection(
    config: WidgetConfig,
    snapshot: LiveDeviceSnapshot,
    iconVersion: Int,
    onConfigChange: ((WidgetConfig) -> WidgetConfig) -> Unit,
    onIconsChanged: () -> Unit
) {
    val context = LocalContext.current
    var showIconCustomizer by remember { mutableStateOf(false) }

    val activePackLabel = remember(iconVersion) {
        val pkg = IconPackManager.getActiveIconPackPackage(context)
        if (pkg.isNullOrBlank()) {
            "System Icons"
        } else {
            IconPackManager.discoverInstalledIconPacks(context)
                .firstOrNull { it.packageName == pkg }?.label ?: pkg.substringAfterLast('.')
        }
    }

    if (showIconCustomizer) {
        AppIconCustomizerDialog(
            recentApps = snapshot.recentApps,
            onDismiss = { showIconCustomizer = false },
            onIconsChanged = onIconsChanged
        )
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "LIVE RECENT APPS DOCK",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )

            UsageAccessPermissionBanner(
                hasPermission = snapshot.hasUsagePermission,
                reasonText = "Enable Usage Access so this widget updates live whenever you switch apps (excludes Smart Launcher 6 & keyboards)."
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "NUMBER OF RECENT APPS (${config.recentAppCount})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items((3..8).toList()) { count ->
                        val selected = config.recentAppCount == count
                        FilterChip(
                            selected = selected,
                            onClick = { onConfigChange { it.copy(recentAppCount = count) } },
                            label = { Text("$count Apps") },
                            modifier = Modifier.testTag("recent_count_$count"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }
            }

            // Icon Pack & Per-App Custom Icon Editor Button
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Palette,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Icon Style: $activePackLabel",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Use your installed Icon Pack or assign custom PNG / pack icons per app",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { showIconCustomizer = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("open_icon_customizer_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                    ) {
                        Icon(Icons.Filled.Palette, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Choose Icon Pack & Edit App Icons")
                    }
                }
            }

            if (config.theme == WidgetTheme.ROYAL_HELM) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = "Royal Helm Clean Mode: Top wheel/chakra is hidden on Recent Apps for a symmetrical royal dock.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ScreenTimeStudioSection(
    config: WidgetConfig,
    snapshot: LiveDeviceSnapshot,
    onConfigChange: ((WidgetConfig) -> WidgetConfig) -> Unit
) {
    val goalH = config.screenTimeGoalMins / 60
    val goalM = config.screenTimeGoalMins % 60
    val goalLabel = if (goalM == 0) "${goalH}h" else "${goalH}h ${goalM}m"

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "DAILY SCREEN TIME & FOCUS GOAL",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )

            UsageAccessPermissionBanner(
                hasPermission = snapshot.hasUsagePermission,
                reasonText = "Grant Usage Access to display live daily screen time and your top used apps."
            )

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Daily Focus Budget",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = goalLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = config.screenTimeGoalMins.toFloat().coerceIn(60f, 480f),
                    onValueChange = { v ->
                        val snapped = ((v / 30f).roundToInt() * 30).coerceIn(60, 480)
                        onConfigChange { it.copy(screenTimeGoalMins = snapped) }
                    },
                    valueRange = 60f..480f,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = MaterialTheme.colorScheme.outline
                    )
                )
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val presets = listOf("2h" to 120, "3h" to 180, "4h" to 240, "6h" to 360)
                items(presets) { (label, mins) ->
                    FilterChip(
                        selected = config.screenTimeGoalMins == mins,
                        onClick = { onConfigChange { it.copy(screenTimeGoalMins = mins) } },
                        label = { Text(label) },
                        modifier = Modifier.testTag("screen_time_goal_$mins"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                }
            }
        }
    }
}

@Composable
fun HabitCounterStudioSection(
    config: WidgetConfig,
    onConfigChange: ((WidgetConfig) -> WidgetConfig) -> Unit
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "INTERACTIVE DAILY HABIT TALLY",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )

            OutlinedTextField(
                value = config.habitTitle,
                onValueChange = { raw ->
                    onConfigChange { it.copy(habitTitle = raw.take(24)) }
                },
                label = { Text("Habit Name (e.g. Study Sessions, Water)") },
                singleLine = true,
                leadingIcon = { Icon(Icons.Filled.TrackChanges, contentDescription = null) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("habit_title_input"),
                shape = RoundedCornerShape(14.dp)
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(HABIT_PRESETS) { preset ->
                    FilterChip(
                        selected = config.habitTitle.equals(preset, ignoreCase = true),
                        onClick = { onConfigChange { it.copy(habitTitle = preset) } },
                        label = { Text(preset) },
                        modifier = Modifier.testTag("habit_preset_$preset"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                }
            }

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Daily Target",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${config.habitTarget} / day",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = config.habitTarget.toFloat().coerceIn(1f, 20f),
                    onValueChange = { v ->
                        onConfigChange { it.copy(habitTarget = v.roundToInt().coerceIn(1, 20)) }
                    },
                    valueRange = 1f..20f,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = MaterialTheme.colorScheme.outline
                    )
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        onConfigChange { it.copy(habitCount = (it.habitCount - 1).coerceAtLeast(0)) }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("habit_preview_minus"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Filled.Remove, contentDescription = "Decrease count", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("-1")
                }

                Button(
                    onClick = {
                        onConfigChange { it.copy(habitCount = (it.habitCount + 1).coerceAtMost(999)) }
                    },
                    modifier = Modifier
                        .weight(1.2f)
                        .height(48.dp)
                        .testTag("habit_preview_plus"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Increase count", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("+1 (${config.habitCount}/${config.habitTarget})")
                }

                OutlinedButton(
                    onClick = { onConfigChange { it.copy(habitCount = 0) } },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("habit_preview_reset"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Filled.RestartAlt, contentDescription = "Reset today's tally", modifier = Modifier.size(18.dp))
                }
            }

            Text(
                text = "Tap − or + directly on your home screen widget to log progress. Counts reset automatically at midnight and track your streak.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun QuickNoteStudioSection(
    config: WidgetConfig,
    onConfigChange: ((WidgetConfig) -> WidgetConfig) -> Unit
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "SCULPTED STICKY NOTE",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )

            OutlinedTextField(
                value = config.noteTitle,
                onValueChange = { raw ->
                    onConfigChange { it.copy(noteTitle = raw.take(28)) }
                },
                label = { Text("Note Header") },
                singleLine = true,
                leadingIcon = { Icon(Icons.Filled.EditNote, contentDescription = null) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("note_title_input"),
                shape = RoundedCornerShape(14.dp)
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(NOTE_TITLE_PRESETS) { preset ->
                    FilterChip(
                        selected = config.noteTitle.equals(preset, ignoreCase = true),
                        onClick = { onConfigChange { it.copy(noteTitle = preset) } },
                        label = { Text(preset) },
                        modifier = Modifier.testTag("note_preset_$preset"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                }
            }

            OutlinedTextField(
                value = config.noteBody,
                onValueChange = { raw ->
                    onConfigChange { it.copy(noteBody = raw.take(260)) }
                },
                label = { Text("Note Content (separate lines become bullet/check items)") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("note_body_input"),
                shape = RoundedCornerShape(14.dp)
            )

            Text(
                text = "Add multiple independent Sticky Notes on your home screen—tap any placed note to edit it immediately.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
