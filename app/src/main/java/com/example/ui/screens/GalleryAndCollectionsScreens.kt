package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AddToHomeScreen
import androidx.compose.material.icons.automirrored.filled.Launch
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import java.util.Locale
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CountdownFormat
import com.example.model.ThemeFamily
import com.example.model.WidgetCategory
import com.example.model.WidgetConfig
import com.example.model.WidgetTheme
import com.example.ui.components.AtelierThemeSwatchChip
import com.example.ui.components.RenderedWidgetCanvas
import com.example.ui.components.ThemeFamilySelectorCard
import com.example.ui.components.WallpaperStageContainer
import com.example.viewmodel.StudioUiState

@Composable
fun GalleryScreen(
    state: StudioUiState,
    onSelectCategoryFilter: (WidgetCategory?) -> Unit,
    onSelectThemeFamily: (ThemeFamily) -> Unit,
    onSelectGlobalTheme: (WidgetTheme) -> Unit,
    onSelectGalleryVariant: (WidgetCategory, Int) -> Unit,
    onSelectCountdownFormat: (CountdownFormat) -> Unit,
    onSelectRecentAppCount: (Int) -> Unit,
    onOpenStudio: (WidgetCategory) -> Unit,
    onQuickPin: (WidgetCategory, WidgetConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    val visibleCategories = if (state.selectedCategoryFilter == null) {
        WidgetCategory.entries
    } else {
        listOf(state.selectedCategoryFilter)
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                AtelierHeroBanner(state = state)
            }

            // Horizontal Theme World Selector; Atelier Classic color finishes appear ONLY when Atelier Classic is active
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "THEME WORLDS (${ThemeFamily.entries.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(ThemeFamily.entries, key = { it.id }) { family ->
                            val selected = state.activeGlobalTheme.family == family
                            val previewTheme = if (family == ThemeFamily.ATELIER_CLASSIC) {
                                state.lastAtelierClassicTheme
                            } else {
                                family.defaultTheme()
                            }
                            ThemeFamilySelectorCard(
                                family = family,
                                previewTheme = previewTheme,
                                selected = selected,
                                onClick = { onSelectThemeFamily(family) },
                                modifier = Modifier.width(184.dp)
                            )
                        }
                    }

                    if (state.activeGlobalTheme.family == ThemeFamily.ATELIER_CLASSIC) {
                        Text(
                            text = "ATELIER CLASSIC COLOR FINISH",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp)
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(ThemeFamily.ATELIER_CLASSIC.themes(), key = { it.id }) { finish ->
                                AtelierThemeSwatchChip(
                                    theme = finish,
                                    selected = state.activeGlobalTheme == finish,
                                    onClick = { onSelectGlobalTheme(finish) }
                                )
                            }
                        }
                    }
                }
            }

            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = state.selectedCategoryFilter == null,
                            onClick = { onSelectCategoryFilter(null) },
                            label = { Text("All Widgets") },
                            modifier = Modifier.testTag("filter_all"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                    items(WidgetCategory.entries, key = { it.id }) { category ->
                        FilterChip(
                            selected = state.selectedCategoryFilter == category,
                            onClick = { onSelectCategoryFilter(category) },
                            label = { Text(category.shortTitle) },
                            modifier = Modifier.testTag("filter_${category.id}"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }
            }

            items(visibleCategories, key = { it.id }) { category ->
                val variantIdx = state.galleryVariants[category] ?: 0
                val config = WidgetConfig(
                    theme = state.activeGlobalTheme,
                    variantIndex = variantIdx,
                    countdownTitle = state.defaultCountdownTitle,
                    countdownTargetDate = state.defaultCountdownDate,
                    countdownFormat = state.defaultCountdownFormat,
                    recentAppCount = state.defaultRecentAppCount
                )
                WidgetShowcaseCard(
                    category = category,
                    config = config,
                    state = state,
                    onSelectVariant = { idx -> onSelectGalleryVariant(category, idx) },
                    onSelectCountdownFormat = onSelectCountdownFormat,
                    onSelectRecentAppCount = onSelectRecentAppCount,
                    onCustomize = { onOpenStudio(category) },
                    onPin = { onQuickPin(category, config) },
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }
        }
    }
}

@Composable
private fun AtelierHeroBanner(state: StudioUiState) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(216.dp)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_studio_hero_1797202348415),
            contentDescription = "Atelier Widgets dark drafting studio backdrop",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0x660A0C10),
                            Color(0xB80A0C10),
                            MaterialTheme.colorScheme.background
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(
                                if (state.launcherStatus.isSmartLauncherInstalled)
                                    MaterialTheme.colorScheme.tertiary
                                else
                                    MaterialTheme.colorScheme.primary
                            )
                    )
                    Text(
                        text = if (state.launcherStatus.isSmartLauncherDefault) {
                            "SMART LAUNCHER 6 READY"
                        } else if (state.launcherStatus.isSmartLauncherInstalled) {
                            "SMART LAUNCHER 6 DETECTED"
                        } else {
                            "SMART LAUNCHER 6 PIN BRIDGE"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Text(
                text = "ATELIER WIDGETS",
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Royal Helm & Atelier Classic adaptive suites — with live 1s sync, compact countdowns, and standalone static plaques.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun WidgetShowcaseCard(
    category: WidgetCategory,
    config: WidgetConfig,
    state: StudioUiState,
    onSelectVariant: (Int) -> Unit,
    onSelectCountdownFormat: (CountdownFormat) -> Unit,
    onSelectRecentAppCount: (Int) -> Unit,
    onCustomize: () -> Unit,
    onPin: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = category.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = category.variants.getOrElse(config.variantIndex) { category.variants.first() }.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    val badgeLabel = when (category) {
                        WidgetCategory.COUNTDOWN -> "COMPACT"
                        WidgetCategory.RECENT_APPS -> if (config.variantIndex == 3) "1×4 VERTICAL" else "LIVE • 3–8 APPS"
                        WidgetCategory.SCREEN_TIME -> "LIVE USAGE"
                        WidgetCategory.HABIT_COUNTER -> "INTERACTIVE +/−"
                        WidgetCategory.QUICK_NOTE -> "MULTI-NOTE"
                        else -> "ADAPTIVE"
                    }
                    Text(
                        text = badgeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            val isVerticalRecent = (category == WidgetCategory.RECENT_APPS && config.variantIndex == 3)
            WallpaperStageContainer(modifier = Modifier.fillMaxWidth()) {
                RenderedWidgetCanvas(
                    category = category,
                    config = config,
                    snapshot = state.snapshot,
                    widthDp = if (isVerticalRecent) 74 else category.defaultWidthDp,
                    heightDp = if (isVerticalRecent) 248 else category.defaultHeightDp,
                    maxHeight = when {
                        isVerticalRecent -> 220.dp
                        category == WidgetCategory.CALENDAR -> 220.dp
                        category == WidgetCategory.RECENT_APPS -> 84.dp
                        category == WidgetCategory.COUNTDOWN || category == WidgetCategory.HABIT_COUNTER -> 144.dp
                        else -> 172.dp
                    },
                    iconVersion = state.iconVersion
                )
            }

            if (category.variants.size > 3) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(category.variants, key = { it.index }) { variant ->
                        val selected = config.variantIndex == variant.index
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectVariant(variant.index) },
                            label = {
                                Text(
                                    text = variant.name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            modifier = Modifier.testTag("variant_${category.id}_${variant.index}"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    category.variants.forEach { variant ->
                        val selected = config.variantIndex == variant.index
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectVariant(variant.index) },
                            label = {
                                Text(
                                    text = variant.name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("variant_${category.id}_${variant.index}"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                }
            }

            if (category == WidgetCategory.COUNTDOWN) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(CountdownFormat.entries, key = { it.id }) { format ->
                        val selected = config.countdownFormat == format
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectCountdownFormat(format) },
                            label = {
                                Text(
                                    text = format.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1
                                )
                            },
                            modifier = Modifier.testTag("gallery_countdown_fmt_${format.id}"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }
            }

            if (category == WidgetCategory.RECENT_APPS) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items((3..8).toList()) { count ->
                        val selected = config.recentAppCount == count
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectRecentAppCount(count) },
                            label = {
                                Text(
                                    text = "$count Apps",
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1
                                )
                            },
                            modifier = Modifier.testTag("gallery_recent_count_$count"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onCustomize,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("customize_${category.id}"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    val customizeLabel = when (category) {
                        WidgetCategory.COUNTDOWN -> "Set Event"
                        WidgetCategory.RECENT_APPS -> "Icons & Setup"
                        WidgetCategory.SCREEN_TIME -> "Focus Goal"
                        WidgetCategory.HABIT_COUNTER -> "Set Habit"
                        WidgetCategory.QUICK_NOTE -> "Edit Note"
                        else -> "Resize & Style"
                    }
                    Text(
                        text = customizeLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Button(
                    onClick = onPin,
                    modifier = Modifier
                        .weight(1.15f)
                        .height(48.dp)
                        .testTag("pin_${category.id}"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.AddToHomeScreen,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Pin to SL6", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
fun CollectionsLookbookScreen(
    state: StudioUiState,
    onSelectColorFinish: (WidgetTheme) -> Unit,
    onApplyThemeAndBrowse: (WidgetTheme) -> Unit,
    onOpenStudioWithTheme: (WidgetCategory, WidgetTheme) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "THEME COLLECTIONS",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "8 Sculpted Theme Worlds",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Each Theme World has its own 3D tactile widget chassis, matching Sanskrit Shloka plaque in Custom, and sculpted-dock wallpaper in Walls.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            items(ThemeFamily.entries, key = { it.id }) { family ->
                val activeThemeForFamily = if (family == ThemeFamily.ATELIER_CLASSIC) {
                    state.lastAtelierClassicTheme
                } else {
                    family.defaultTheme()
                }
                val isSelectedFamily = state.activeGlobalTheme.family == family

                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    border = BorderStroke(
                        width = if (isSelectedFamily) 1.5.dp else 1.dp,
                        color = if (isSelectedFamily) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = family.title,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer
                                    ) {
                                        Text(
                                            text = family.badge,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = family.subtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isSelectedFamily) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = "Active theme",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        WallpaperStageContainer(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RenderedWidgetCanvas(
                                        category = WidgetCategory.CLOCK,
                                        config = WidgetConfig(theme = activeThemeForFamily, variantIndex = 0),
                                        snapshot = state.snapshot,
                                        widthDp = 280,
                                        heightDp = 150,
                                        maxHeight = 108.dp,
                                        modifier = Modifier.weight(1.35f)
                                    )
                                    RenderedWidgetCanvas(
                                        category = WidgetCategory.COUNTDOWN,
                                        config = WidgetConfig(
                                            theme = activeThemeForFamily,
                                            variantIndex = 0,
                                            countdownTitle = state.defaultCountdownTitle,
                                            countdownTargetDate = state.defaultCountdownDate,
                                            countdownFormat = state.defaultCountdownFormat
                                        ),
                                        snapshot = state.snapshot,
                                        widthDp = 165,
                                        heightDp = 128,
                                        maxHeight = 108.dp,
                                        modifier = Modifier.weight(0.95f)
                                    )
                                }
                            }
                        }

                        // Color finishes appear ONLY inside Atelier Classic (never as separate themes)
                        if (family.supportsColorPalette) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "COLOR FINISH  •  ${activeThemeForFamily.title.uppercase(Locale.US)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(family.themes(), key = { it.id }) { finish ->
                                        AtelierThemeSwatchChip(
                                            theme = finish,
                                            selected = activeThemeForFamily == finish,
                                            onClick = { onSelectColorFinish(finish) }
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onOpenStudioWithTheme(WidgetCategory.COUNTDOWN, activeThemeForFamily) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("collection_countdown_${family.id}"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Countdown", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Button(
                                onClick = { onApplyThemeAndBrowse(activeThemeForFamily) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("apply_collection_${family.id}"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            ) {
                                Text("Open Suite")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SmartLauncherHubScreen(
    state: StudioUiState,
    onRefreshAllWidgets: () -> Unit,
    onOpenSmartLauncher: () -> Unit,
    onOpenStudio: (WidgetCategory) -> Unit,
    onToggleLiveSync: (Boolean) -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onOpenUsageAccessSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "SMART LAUNCHER 6 BRIDGE",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Live 1s Sync & Adaptive Grid",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            item {
                val live = state.liveSync
                val snap = state.snapshot
                val syncActive = live.isLiveSyncEnabled && live.isServiceRunning
                val statusAccent = if (syncActive) Color(0xFF00E676) else MaterialTheme.colorScheme.primary
                val liveClockText = String.format(
                    Locale.US,
                    "%02d:%02d:%02d",
                    snap.hour24,
                    snap.minute,
                    snap.second
                )
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    border = BorderStroke(
                        width = 1.5.dp,
                        color = statusAccent.copy(alpha = 0.65f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = statusAccent.copy(alpha = 0.16f),
                                    modifier = Modifier.size(46.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Filled.Bolt,
                                            contentDescription = null,
                                            tint = statusAccent
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = if (syncActive) "Real-Time 1s Sync Active" else "Live 1s Sync Engine",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "$liveClockText  •  ${snap.batteryLevel}%${if (snap.isCharging) " ⚡" else ""}  •  RAM ${snap.ramPercent}%",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = statusAccent
                                    )
                                }
                            }
                            Switch(
                                checked = live.isLiveSyncEnabled,
                                onCheckedChange = onToggleLiveSync,
                                modifier = Modifier.testTag("toggle_live_sync_engine")
                            )
                        }

                        Text(
                            text = "Syncs clock, analog seconds, 1% battery changes, charging, and RAM in real time while your screen is on—and pauses automatically when screen turns off to save battery.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onOpenBatterySettings,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("battery_unrestricted_button"),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (live.isBatteryUnrestricted) Color(0xFF00E676).copy(alpha = 0.65f) else MaterialTheme.colorScheme.outline
                                )
                            ) {
                                Icon(
                                    imageVector = if (live.isBatteryUnrestricted) Icons.Filled.CheckCircle else Icons.Filled.BatteryChargingFull,
                                    contentDescription = null,
                                    tint = if (live.isBatteryUnrestricted) Color(0xFF00E676) else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (live.isBatteryUnrestricted) "Unrestricted" else "Keep Alive",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            OutlinedButton(
                                onClick = onOpenExactAlarmSettings,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("exact_alarm_button"),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (live.canScheduleExactAlarms) Color(0xFF00E676).copy(alpha = 0.65f) else MaterialTheme.colorScheme.outline
                                )
                            ) {
                                Icon(
                                    imageVector = if (live.canScheduleExactAlarms) Icons.Filled.CheckCircle else Icons.Filled.Alarm,
                                    contentDescription = null,
                                    tint = if (live.canScheduleExactAlarms) Color(0xFF00E676) else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (live.canScheduleExactAlarms) "Exact Clock" else "Exact Alarm",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = onOpenUsageAccessSettings,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("hub_usage_access_button"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.dp,
                                if (snap.hasUsagePermission) Color(0xFF00E676).copy(alpha = 0.65f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                            )
                        ) {
                            Icon(
                                imageVector = if (snap.hasUsagePermission) Icons.Filled.CheckCircle else Icons.Filled.Security,
                                contentDescription = null,
                                tint = if (snap.hasUsagePermission) Color(0xFF00E676) else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (snap.hasUsagePermission) {
                                    "Usage Access Active (Recent Apps & Screen Time)"
                                } else {
                                    "Grant Usage Access (Required for Recent Apps)"
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.Widgets,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (state.launcherStatus.isSmartLauncherDefault) {
                                        "Smart Launcher 6 Active"
                                    } else if (state.launcherStatus.isSmartLauncherInstalled) {
                                        "Smart Launcher 6 Installed"
                                    } else {
                                        "Active Home: ${state.launcherStatus.activeLauncherLabel}"
                                    },
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${state.placedWidgetCount} Atelier widgets placed • Direct Pin ${if (state.launcherStatus.supportsDirectPin) "Supported" else "Manual"}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onRefreshAllWidgets,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("refresh_all_widgets_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Refresh All")
                            }
                            Button(
                                onClick = onOpenSmartLauncher,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("open_smart_launcher_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Launch, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Open SL6")
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AspectRatio,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Live Multi-Size Morphing Preview",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "Every Atelier widget listens to Smart Launcher 6 fine-positioning resize handles and restructures its typography, dials, and ornaments automatically.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        val demoConfig = WidgetConfig(theme = state.activeGlobalTheme, variantIndex = 0)
                        WallpaperStageContainer(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.weight(0.75f),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        RenderedWidgetCanvas(
                                            category = WidgetCategory.BATTERY,
                                            config = demoConfig,
                                            snapshot = state.snapshot,
                                            widthDp = 104,
                                            heightDp = 104,
                                            maxHeight = 94.dp
                                        )
                                        Text("1×1 Micro", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Column(
                                        modifier = Modifier.weight(1.45f),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        RenderedWidgetCanvas(
                                            category = WidgetCategory.CLOCK,
                                            config = demoConfig,
                                            snapshot = state.snapshot,
                                            widthDp = 220,
                                            heightDp = 96,
                                            maxHeight = 94.dp
                                        )
                                        Text("2×1 Pill", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    RenderedWidgetCanvas(
                                        category = WidgetCategory.COCKPIT,
                                        config = demoConfig,
                                        snapshot = state.snapshot,
                                        widthDp = 330,
                                        heightDp = 185,
                                        maxHeight = 165.dp
                                    )
                                    Text("4×2 Master Plaque", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }

                        Button(
                            onClick = { onOpenStudio(WidgetCategory.CLOCK) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("launch_resize_simulator_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.primary
                            )
                        ) {
                            Text("Open Interactive Resize Simulator")
                        }
                    }
                }
            }
        }
    }
}
