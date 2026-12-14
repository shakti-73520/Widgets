package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AddToHomeScreen
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.DeviceTelemetryReader
import com.example.model.CountdownFormat
import com.example.model.LiveDeviceSnapshot
import com.example.model.ThemeFamily
import com.example.model.WIDGET_SIZE_PRESETS
import com.example.model.WidgetCategory
import com.example.model.WidgetConfig
import com.example.model.WidgetTheme
import com.example.model.classifyWidgetSize
import com.example.ui.components.AtelierThemeSwatchChip
import com.example.ui.components.HabitCounterStudioSection
import com.example.ui.components.QuickNoteStudioSection
import com.example.ui.components.RecentAppsStudioSection
import com.example.ui.components.RenderedWidgetCanvas
import com.example.ui.components.ScreenTimeStudioSection
import com.example.ui.components.ThemeFamilySelectorCard
import com.example.ui.components.WallpaperStageContainer
import com.example.widget.render.WidgetTelemetryAndCockpitRenderers.computeCountdownBreakdown
import com.example.widget.render.WidgetTelemetryAndCockpitRenderers.parseIsoDateLocalMidnight
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

private val COUNTDOWN_TITLE_PRESETS = listOf("NEET", "JEE", "EXAM", "LAUNCH", "GOAL")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WidgetStudioScreen(
    category: WidgetCategory,
    config: WidgetConfig,
    snapshot: LiveDeviceSnapshot,
    previewWidthDp: Int,
    previewHeightDp: Int,
    primaryActionLabel: String,
    isConfigureMode: Boolean,
    onBack: () -> Unit,
    onConfigChange: ((WidgetConfig) -> WidgetConfig) -> Unit,
    onPreviewSizeChange: (Int, Int) -> Unit,
    onPrimaryAction: () -> Unit,
    iconVersion: Int = 0,
    onIconsChanged: () -> Unit = {}
) {
    BackHandler(onBack = onBack)

    val sizeClass = classifyWidgetSize(previewWidthDp, previewHeightDp)
    var showDatePicker by remember { mutableStateOf(false) }
    var rememberedClassicFinish by remember {
        mutableStateOf(
            if (config.theme.family == ThemeFamily.ATELIER_CLASSIC) config.theme else WidgetTheme.HOROLOGIUM
        )
    }
    if (config.theme.family == ThemeFamily.ATELIER_CLASSIC && rememberedClassicFinish != config.theme) {
        rememberedClassicFinish = config.theme
    }

    if (showDatePicker) {
        val initialUtcMillis = remember(config.countdownTargetDate) {
            isoDateToUtcMillis(config.countdownTargetDate)
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialUtcMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val selected = datePickerState.selectedDateMillis
                        if (selected != null) {
                            val formatted = utcMillisToIsoDate(selected)
                            onConfigChange { it.copy(countdownTargetDate = formatted) }
                        }
                        showDatePicker = false
                    },
                    modifier = Modifier.testTag("countdown_date_confirm")
                ) {
                    Text("Apply Date")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = category.title,
                            style = MaterialTheme.typography.titleLarge
                        )
                        val themeLabel = if (config.theme.family == ThemeFamily.ATELIER_CLASSIC) {
                            "Atelier Classic • ${config.theme.title}"
                        } else {
                            config.theme.title
                        }
                        val activeVariantName = category.variants
                            .getOrElse(config.variantIndex) { category.variants.first() }.name
                        Text(
                            text = "$themeLabel • $activeVariantName",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("studio_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Button(
                        onClick = onPrimaryAction,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 560.dp)
                            .height(54.dp)
                            .testTag("studio_primary_pin_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Icon(
                            imageVector = if (isConfigureMode) Icons.Filled.Check else Icons.AutoMirrored.Filled.AddToHomeScreen,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = primaryActionLabel,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Live Sculpted Preview Stage
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "LIVE ADAPTIVE STAGE",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = "${sizeClass.label}  •  ${previewWidthDp}×${previewHeightDp} dp",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }

                        WallpaperStageContainer(modifier = Modifier.fillMaxWidth()) {
                            RenderedWidgetCanvas(
                                category = category,
                                config = config,
                                snapshot = snapshot,
                                widthDp = previewWidthDp,
                                heightDp = previewHeightDp,
                                maxHeight = when {
                                    category == WidgetCategory.RECENT_APPS && previewHeightDp > previewWidthDp -> 256.dp
                                    category == WidgetCategory.RECENT_APPS && previewHeightDp <= 105 -> 96.dp
                                    category == WidgetCategory.RECENT_APPS -> 164.dp
                                    category == WidgetCategory.COUNTDOWN && previewHeightDp <= 150 -> 172.dp
                                    else -> 250.dp
                                },
                                iconVersion = iconVersion
                            )
                        }
                    }
                }

                // Live Recent Apps Dock Configuration (3–8 apps, Usage Access, Icon Pack & Custom App Icons)
                if (category == WidgetCategory.RECENT_APPS) {
                    item {
                        RecentAppsStudioSection(
                            config = config,
                            snapshot = snapshot,
                            iconVersion = iconVersion,
                            onConfigChange = onConfigChange,
                            onIconsChanged = onIconsChanged
                        )
                    }
                }

                // Daily Screen Time & Focus Budget
                if (category == WidgetCategory.SCREEN_TIME) {
                    item {
                        ScreenTimeStudioSection(
                            config = config,
                            snapshot = snapshot,
                            onConfigChange = onConfigChange
                        )
                    }
                }

                // Interactive Daily Habit Tally
                if (category == WidgetCategory.HABIT_COUNTER) {
                    item {
                        HabitCounterStudioSection(
                            config = config,
                            onConfigChange = onConfigChange
                        )
                    }
                }

                // Sculpted Sticky Note
                if (category == WidgetCategory.QUICK_NOTE) {
                    item {
                        QuickNoteStudioSection(
                            config = config,
                            onConfigChange = onConfigChange
                        )
                    }
                }

                // Event Countdown Target Setup (Name & Date)
                if (category == WidgetCategory.COUNTDOWN) {
                    item {
                        val targetCal = remember(config.countdownTargetDate) {
                            parseIsoDateLocalMidnight(config.countdownTargetDate)
                        }
                        val prettyDate = remember(config.countdownTargetDate) {
                            SimpleDateFormat("EEE, dd MMM yyyy", Locale.US).format(targetCal.time)
                        }
                        StudioSectionCard(title = "EVENT NAME & TARGET DATE") {
                            OutlinedTextField(
                                value = config.countdownTitle,
                                onValueChange = { raw ->
                                    val cleaned = raw.take(24)
                                    onConfigChange { it.copy(countdownTitle = cleaned) }
                                },
                                label = { Text("Event Name (e.g. NEET, JEE, Exam)") },
                                singleLine = true,
                                leadingIcon = {
                                    Icon(Icons.Filled.Event, contentDescription = null)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("countdown_title_input"),
                                shape = RoundedCornerShape(14.dp)
                            )

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(COUNTDOWN_TITLE_PRESETS) { preset ->
                                    FilterChip(
                                        selected = config.countdownTitle.equals(preset, ignoreCase = true),
                                        onClick = { onConfigChange { it.copy(countdownTitle = preset) } },
                                        label = { Text(preset) },
                                        modifier = Modifier.testTag("countdown_preset_$preset"),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                        )
                                    )
                                }
                            }

                            OutlinedButton(
                                onClick = { showDatePicker = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("countdown_pick_date_button"),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f))
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CalendarMonth,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Target Date: $prettyDate")
                            }

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val quickOffsets = listOf(
                                    "+30 Days" to 30,
                                    "+90 Days" to 90,
                                    "+180 Days" to 180,
                                    "+1 Year" to 365
                                )
                                items(quickOffsets) { (label, daysAhead) ->
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            val iso = offsetDaysToIsoDate(daysAhead)
                                            onConfigChange { it.copy(countdownTargetDate = iso) }
                                        },
                                        label = { Text(label) },
                                        modifier = Modifier.testTag("countdown_offset_$daysAhead")
                                    )
                                }
                            }
                        }
                    }

                    // Countdown Unit Format Selector (Separate Single Units + All Multi-Unit Combinations)
                    item {
                        val targetCal = remember(config.countdownTargetDate) {
                            parseIsoDateLocalMidnight(config.countdownTargetDate)
                        }
                        val breakdown = remember(config.countdownTargetDate, snapshot.minute, snapshot.hour24, snapshot.dayOfMonth) {
                            computeCountdownBreakdown(snapshot.timeMillis, targetCal)
                        }
                        StudioSectionCard(title = "COUNTDOWN UNIT FORMAT") {
                            Text(
                                text = "SEPARATE (SINGLE UNIT)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(CountdownFormat.singleUnitFormats(), key = { it.id }) { format ->
                                    val selected = config.countdownFormat == format
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onConfigChange { it.copy(countdownFormat = format) } },
                                        label = { Text(format.label) },
                                        modifier = Modifier.testTag("countdown_format_${format.id}"),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                        )
                                    )
                                }
                            }

                            Text(
                                text = "COMBINED FORMATS",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(CountdownFormat.combinedFormats(), key = { it.id }) { format ->
                                    val selected = config.countdownFormat == format
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onConfigChange { it.copy(countdownFormat = format) } },
                                        label = { Text(format.label) },
                                        modifier = Modifier.testTag("countdown_format_${format.id}"),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                        )
                                    )
                                }
                            }

                            Text(
                                text = "${config.countdownFormat.description}  •  ${breakdown.calendarMonths}m ${breakdown.weeksAfterMonths}w ${breakdown.daysAfterMonthsAndWeeks}d (${breakdown.totalDays}d total)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Responsive Size Simulator
                item {
                    StudioSectionCard(title = "ADAPTIVE SIZE MORPHING") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(WIDGET_SIZE_PRESETS, key = { it.cellsLabel }) { preset ->
                                val isSelected = previewWidthDp == preset.widthDp && previewHeightDp == preset.heightDp
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { onPreviewSizeChange(preset.widthDp, preset.heightDp) },
                                    label = { Text("${preset.cellsLabel} ${preset.label}") },
                                    modifier = Modifier.testTag("size_preset_${preset.cellsLabel}"),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        LabeledSlider(
                            label = "Simulated Width",
                            valueText = "${previewWidthDp} dp",
                            value = previewWidthDp.toFloat(),
                            range = if (category == WidgetCategory.RECENT_APPS) 52f..360f else 72f..360f,
                            onValueChange = { onPreviewSizeChange(it.roundToInt(), previewHeightDp) }
                        )
                        LabeledSlider(
                            label = "Simulated Height",
                            valueText = "${previewHeightDp} dp",
                            value = previewHeightDp.toFloat(),
                            range = if (category == WidgetCategory.RECENT_APPS) 44f..320f else 72f..275f,
                            onValueChange = { onPreviewSizeChange(previewWidthDp, it.roundToInt()) }
                        )
                    }
                }

                // Layout Variants
                item {
                    StudioSectionCard(title = "LAYOUT EDITION") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            category.variants.forEach { variant ->
                                val selected = config.variantIndex == variant.index
                                Surface(
                                    onClick = { onConfigChange { it.copy(variantIndex = variant.index) } },
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("studio_variant_${variant.index}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = variant.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = variant.description,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (selected) {
                                            Icon(
                                                imageVector = Icons.Filled.Check,
                                                contentDescription = "Selected variant",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Unified Theme Family Selector + Inline Color Finish for Atelier Classic
                item {
                    StudioSectionCard(title = "THEME STYLE") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ThemeFamily.entries.forEach { family ->
                                val selected = config.theme.family == family
                                val swatchTheme = if (family == ThemeFamily.ROYAL_HELM) {
                                    WidgetTheme.ROYAL_HELM
                                } else {
                                    rememberedClassicFinish
                                }
                                ThemeFamilySelectorCard(
                                    family = family,
                                    previewTheme = swatchTheme,
                                    selected = selected,
                                    onClick = {
                                        val nextTheme = if (family == ThemeFamily.ROYAL_HELM) {
                                            WidgetTheme.ROYAL_HELM
                                        } else {
                                            rememberedClassicFinish
                                        }
                                        onConfigChange { it.copy(theme = nextTheme) }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        if (config.theme.family == ThemeFamily.ATELIER_CLASSIC) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "COLOR FINISH",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(ThemeFamily.ATELIER_CLASSIC.themes(), key = { it.id }) { finish ->
                                    AtelierThemeSwatchChip(
                                        theme = finish,
                                        selected = config.theme == finish,
                                        onClick = {
                                            rememberedClassicFinish = finish
                                            onConfigChange { it.copy(theme = finish) }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Fine Craft Tuning
                item {
                    StudioSectionCard(title = "CRAFT & PRECISION") {
                        LabeledSlider(
                            label = "Bezel Corner Contour",
                            valueText = "${(config.cornerRadiusFactor * 100).roundToInt()}%",
                            value = config.cornerRadiusFactor,
                            range = 0.2f..1.0f,
                            onValueChange = { v -> onConfigChange { it.copy(cornerRadiusFactor = v) } }
                        )
                        LabeledSlider(
                            label = "Chassis Opacity",
                            valueText = "${(config.surfaceOpacity * 100).roundToInt()}%",
                            value = config.surfaceOpacity,
                            range = 0.72f..1.0f,
                            onValueChange = { v -> onConfigChange { it.copy(surfaceOpacity = v) } }
                        )

                        if (category == WidgetCategory.CLOCK || category == WidgetCategory.COCKPIT) {
                            ToggleSettingRow(
                                title = "24-Hour Chronometer",
                                subtitle = "Display military 00:00–23:59 format",
                                checked = config.use24Hour,
                                testTagName = "toggle_24h",
                                onCheckedChange = { checked -> onConfigChange { it.copy(use24Hour = checked) } }
                            )
                            ToggleSettingRow(
                                title = "Live Seconds (1s Tick)",
                                subtitle = "Display live HH:MM:SS synchronized every second",
                                checked = config.showSeconds,
                                testTagName = "toggle_show_seconds",
                                onCheckedChange = { checked -> onConfigChange { it.copy(showSeconds = checked) } }
                            )
                        }

                        ToggleSettingRow(
                            title = "Secondary Detail Strip",
                            subtitle = "Show target date, date ribbon, thermal readout, or author credit",
                            checked = config.showDetailRow,
                            testTagName = "toggle_detail_row",
                            onCheckedChange = { checked -> onConfigChange { it.copy(showDetailRow = checked) } }
                        )

                        if (category == WidgetCategory.MANTRA) {
                            OutlinedButton(
                                onClick = {
                                    onConfigChange {
                                        it.copy(quoteIndex = (it.quoteIndex + 1) % DeviceTelemetryReader.MANTRAS.size)
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("cycle_mantra_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Filled.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Cycle Curated Mantra (#${config.quoteIndex + 1}/${DeviceTelemetryReader.MANTRAS.size})")
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun isoDateToUtcMillis(iso: String): Long {
    val cal = parseIsoDateLocalMidnight(iso)
    val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    utc.clear()
    utc.set(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH), 0, 0, 0)
    return utc.timeInMillis
}

private fun utcMillisToIsoDate(utcMillis: Long): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    sdf.timeZone = TimeZone.getTimeZone("UTC")
    return sdf.format(Date(utcMillis))
}

private fun offsetDaysToIsoDate(daysAhead: Int): String {
    val cal = Calendar.getInstance()
    cal.add(Calendar.DAY_OF_YEAR, daysAhead)
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
}

@Composable
private fun StudioSectionCard(
    title: String,
    content: @Composable () -> Unit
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
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            content()
        }
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(text = valueText, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.outline
            )
        )
    }
}

@Composable
private fun ToggleSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTagName: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTagName)
        )
    }
}
