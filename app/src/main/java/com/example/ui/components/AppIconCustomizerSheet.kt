package com.example.ui.components

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.IconPackManager
import com.example.data.InstalledIconPack
import com.example.data.RecentAppsEngine
import com.example.data.UserCustomWidgetStore
import com.example.model.RecentAppEntry
import com.example.model.WidgetCategory
import com.example.widget.AtelierWidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AppIconCustomizerDialog(
    recentApps: List<RecentAppEntry>,
    onDismiss: () -> Unit,
    onIconsChanged: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var installedPacks by remember { mutableStateOf<List<InstalledIconPack>>(emptyList()) }
    var allApps by remember { mutableStateOf<List<RecentAppEntry>>(emptyList()) }
    var activePackPkg by remember { mutableStateOf(IconPackManager.getActiveIconPackPackage(context)) }
    var searchQuery by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(true) }
    var localIconTick by remember { mutableIntStateOf(0) }
    var pendingPhotoTargetPkg by remember { mutableStateOf<String?>(null) }
    var packPickerTargetApp by remember { mutableStateOf<RecentAppEntry?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val targetPkg = pendingPhotoTargetPkg
        pendingPhotoTargetPkg = null
        if (uri != null && !targetPkg.isNullOrBlank()) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    val bmp = UserCustomWidgetStore.decodeUriPreservingAlpha(context, uri)
                        ?: return@withContext false
                    val saved = IconPackManager.saveCustomImageOverride(context, targetPkg, bmp)
                    bmp.recycle()
                    saved
                }
                if (ok) {
                    localIconTick++
                    AtelierWidgetUpdater.refreshCategories(context, setOf(WidgetCategory.RECENT_APPS))
                    onIconsChanged()
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val packs = IconPackManager.discoverInstalledIconPacks(context)
            val apps = RecentAppsEngine.queryAllLaunchableApps(context)
            withContext(Dispatchers.Main) {
                installedPacks = packs
                allApps = apps
                isLoading = false
            }
        }
    }

    val recentPkgSet = remember(recentApps) { recentApps.map { it.packageName }.toSet() }
    val orderedApps = remember(recentApps, allApps, searchQuery) {
        val merged = LinkedHashMap<String, RecentAppEntry>()
        recentApps.forEach { merged[it.packageName] = it }
        allApps.forEach { if (!merged.containsKey(it.packageName)) merged[it.packageName] = it }
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            merged.values.toList()
        } else {
            merged.values.filter {
                it.appLabel.contains(q, ignoreCase = true) ||
                    it.packageName.contains(q, ignoreCase = true)
            }
        }
    }

    if (packPickerTargetApp != null && installedPacks.isNotEmpty()) {
        IconPackDrawablePickerDialog(
            targetApp = packPickerTargetApp!!,
            installedPacks = installedPacks,
            initialPackPkg = activePackPkg ?: installedPacks.first().packageName,
            onDismiss = { packPickerTargetApp = null },
            onSelectDrawable = { packPkg, drawableName ->
                val targetPkg = packPickerTargetApp?.packageName ?: return@IconPackDrawablePickerDialog
                IconPackManager.saveIconPackDrawableOverride(context, targetPkg, packPkg, drawableName)
                localIconTick++
                AtelierWidgetUpdater.refreshCategories(context, setOf(WidgetCategory.RECENT_APPS))
                onIconsChanged()
                packPickerTargetApp = null
            }
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 620.dp)
                .fillMaxHeight(0.88f),
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Icon Packs & Custom Icons",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Apply your Smart Launcher icon pack or edit individual app icons",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_icon_customizer")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close icon customizer")
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

                if (isLoading) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Section 1: Installed Icon Packs
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "INSTALLED ICON PACKS (${installedPacks.size})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Android keeps Smart Launcher's internal icon edits private, so select the same Icon Pack here or set a custom PNG / pack icon for any app below.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    item(key = "pack_system") {
                                        IconPackOptionChip(
                                            label = "System Icons",
                                            packageName = null,
                                            selected = activePackPkg == null,
                                            onClick = {
                                                activePackPkg = null
                                                IconPackManager.setActiveIconPackPackage(context, null)
                                                localIconTick++
                                                AtelierWidgetUpdater.refreshCategories(
                                                    context,
                                                    setOf(WidgetCategory.RECENT_APPS)
                                                )
                                                onIconsChanged()
                                            }
                                        )
                                    }
                                    items(installedPacks, key = { it.packageName }) { pack ->
                                        IconPackOptionChip(
                                            label = pack.label,
                                            packageName = pack.packageName,
                                            selected = activePackPkg == pack.packageName,
                                            onClick = {
                                                activePackPkg = pack.packageName
                                                IconPackManager.setActiveIconPackPackage(context, pack.packageName)
                                                localIconTick++
                                                AtelierWidgetUpdater.refreshCategories(
                                                    context,
                                                    setOf(WidgetCategory.RECENT_APPS)
                                                )
                                                onIconsChanged()
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        // Section 2: Search & Per-App Custom Override List
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "PER-APP MANUAL CUSTOM ICONS",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = { Text("Search apps to customize icon...") },
                                    singleLine = true,
                                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("icon_customizer_search"),
                                    shape = RoundedCornerShape(14.dp)
                                )
                            }
                        }

                        items(orderedApps, key = { it.packageName }) { app ->
                            val isRecent = app.packageName in recentPkgSet
                            AppIconOverrideRow(
                                app = app,
                                isRecent = isRecent,
                                activePackPkg = activePackPkg,
                                iconTick = localIconTick,
                                hasInstalledPacks = installedPacks.isNotEmpty(),
                                onPickImage = {
                                    pendingPhotoTargetPkg = app.packageName
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onPickFromPack = { packPickerTargetApp = app },
                                onReset = {
                                    IconPackManager.clearOverride(context, app.packageName)
                                    localIconTick++
                                    AtelierWidgetUpdater.refreshCategories(
                                        context,
                                        setOf(WidgetCategory.RECENT_APPS)
                                    )
                                    onIconsChanged()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IconPackOptionChip(
    label: String,
    packageName: String?,
    selected: Boolean,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val packIcon = remember(packageName) {
        if (packageName == null) null
        else IconPackManager.resolveAppIconBitmap(context, packageName, 72).asImageBitmap()
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier.testTag("icon_pack_chip_${packageName ?: "system"}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (packIcon != null) {
                Image(
                    bitmap = packIcon,
                    contentDescription = label,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.Palette,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (selected) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Selected",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun AppIconOverrideRow(
    app: RecentAppEntry,
    isRecent: Boolean,
    activePackPkg: String?,
    iconTick: Int,
    hasInstalledPacks: Boolean,
    onPickImage: () -> Unit,
    onPickFromPack: () -> Unit,
    onReset: () -> Unit
) {
    val context = LocalContext.current
    val resolvedBmp = remember(app.packageName, activePackPkg, iconTick) {
        IconPackManager.resolveAppIconBitmap(context, app.packageName, 112).asImageBitmap()
    }
    val overrideLabel = remember(app.packageName, iconTick) {
        IconPackManager.getCustomOverrideLabel(context, app.packageName)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            width = 1.dp,
            color = if (overrideLabel != null) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Image(
                bitmap = resolvedBmp,
                contentDescription = app.appLabel,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.appLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isRecent) {
                        Text(
                            text = "RECENT",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (overrideLabel != null) {
                        Text(
                            text = "• $overrideLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
            }

            // Pick Custom Transparent PNG / Image from Gallery
            IconButton(
                onClick = onPickImage,
                modifier = Modifier.testTag("pick_custom_png_${app.packageName}")
            ) {
                Icon(
                    imageVector = Icons.Filled.Image,
                    contentDescription = "Choose custom image icon for ${app.appLabel}",
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            // Pick Specific Icon from Installed Icon Pack
            if (hasInstalledPacks) {
                IconButton(
                    onClick = onPickFromPack,
                    modifier = Modifier.testTag("pick_pack_icon_${app.packageName}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Apps,
                        contentDescription = "Choose icon pack drawable for ${app.appLabel}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (overrideLabel != null) {
                IconButton(
                    onClick = onReset,
                    modifier = Modifier.testTag("reset_icon_${app.packageName}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.RestartAlt,
                        contentDescription = "Reset icon for ${app.appLabel}",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun IconPackDrawablePickerDialog(
    targetApp: RecentAppEntry,
    installedPacks: List<InstalledIconPack>,
    initialPackPkg: String,
    onDismiss: () -> Unit,
    onSelectDrawable: (packPkg: String, drawableName: String) -> Unit
) {
    val context = LocalContext.current
    var selectedPackPkg by remember { mutableStateOf(initialPackPkg) }
    var filterQuery by remember { mutableStateOf("") }
    var drawableNames by remember { mutableStateOf<List<String>>(emptyList()) }
    var loadingPack by remember { mutableStateOf(true) }

    LaunchedEffect(selectedPackPkg) {
        loadingPack = true
        val names = withContext(Dispatchers.IO) {
            IconPackManager.getParsedIconPack(context, selectedPackPkg)?.allDrawableNames ?: emptyList()
        }
        drawableNames = names
        loadingPack = false
    }

    val filteredDrawables = remember(drawableNames, filterQuery) {
        val q = filterQuery.trim()
        val list = if (q.isEmpty()) drawableNames else drawableNames.filter { it.contains(q, ignoreCase = true) }
        list.take(240)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 580.dp)
                .fillMaxHeight(0.82f),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Icon for ${targetApp.appLabel}",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Tap any icon from your installed Icon Packs",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close pack icon picker")
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(installedPacks, key = { it.packageName }) { pack ->
                        FilterChip(
                            selected = selectedPackPkg == pack.packageName,
                            onClick = { selectedPackPkg = pack.packageName },
                            label = { Text(pack.label, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = filterQuery,
                    onValueChange = { filterQuery = it },
                    placeholder = { Text("Filter icons (e.g. chrome, mail, notes)...") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )

                if (loadingPack) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                } else if (filteredDrawables.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "No matching icons in this pack.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 64.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filteredDrawables, key = { "$selectedPackPkg|$it" }) { drawableName ->
                            PackDrawableTile(
                                packPkg = selectedPackPkg,
                                drawableName = drawableName,
                                onClick = { onSelectDrawable(selectedPackPkg, drawableName) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PackDrawableTile(
    packPkg: String,
    drawableName: String,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    var bmp by remember(packPkg, drawableName) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(packPkg, drawableName) {
        bmp = withContext(Dispatchers.IO) {
            IconPackManager.loadIconPackDrawableBitmap(context, packPkg, drawableName, 96)
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        modifier = Modifier
            .aspectRatio(1f)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            contentAlignment = Alignment.Center
        ) {
            val loaded = bmp
            if (loaded != null) {
                Image(
                    bitmap = loaded.asImageBitmap(),
                    contentDescription = drawableName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                )
            }
        }
    }
}
