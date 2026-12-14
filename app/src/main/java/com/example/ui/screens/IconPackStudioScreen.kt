package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Interests
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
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
import com.example.data.IconPackManager
import com.example.data.InstalledIconPack
import com.example.data.RecentAppsEngine
import com.example.data.StandaloneIconEntry
import com.example.data.StandaloneIconPackStore
import com.example.data.UserCustomWidgetStore
import com.example.model.RecentAppEntry
import com.example.ui.components.ApplyIconPackRouterDialog
import com.example.ui.components.BulkImportIconPackDialog
import com.example.ui.components.StandalonePackDrawablePickerDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class IconFilterMode(val label: String) {
    ALL("All Apps"),
    SAVED("In My Pack"),
    UNSAVED("Not Saved")
}

@Composable
fun IconPackStudioScreen(
    iconVersion: Int,
    onIconsChanged: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var allApps by remember { mutableStateOf<List<RecentAppEntry>>(emptyList()) }
    var installedPacks by remember { mutableStateOf<List<InstalledIconPack>>(emptyList()) }
    var savedEntries by remember { mutableStateOf<List<StandaloneIconEntry>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var localRefreshTick by remember { mutableIntStateOf(0) }

    var searchQuery by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf(IconFilterMode.ALL) }

    var showBulkImportDialog by remember { mutableStateOf(false) }
    var showApplyRouterDialog by remember { mutableStateOf(false) }
    var isImporting by remember { mutableStateOf(false) }
    var importProcessed by remember { mutableIntStateOf(0) }
    var importTotal by remember { mutableIntStateOf(0) }
    var lastUnmatchedCount by remember { mutableIntStateOf(0) }

    var pendingGalleryTargetApp by remember { mutableStateOf<RecentAppEntry?>(null) }
    var pickingExtraGalleryIcon by remember { mutableStateOf(false) }
    var packPickerTargetApp by remember { mutableStateOf<RecentAppEntry?>(null) }

    fun reloadSavedState() {
        scope.launch {
            savedEntries = withContext(Dispatchers.IO) {
                StandaloneIconPackStore.loadAllEntries(context)
            }
            localRefreshTick++
            onIconsChanged()
        }
    }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val apps = RecentAppsEngine.queryAllLaunchableApps(
                context = context,
                includeLaunchersAndKeyboards = true
            )
            val packs = IconPackManager.discoverInstalledIconPacks(context)
            val entries = StandaloneIconPackStore.loadAllEntries(context)
            allApps = apps
            installedPacks = packs
            savedEntries = entries
        }
        isLoading = false
    }

    // Zero-permission Photo Picker for picking an app icon or an extra standalone icon
    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val targetApp = pendingGalleryTargetApp
        val isExtra = pickingExtraGalleryIcon
        pendingGalleryTargetApp = null
        pickingExtraGalleryIcon = false

        if (uri != null) {
            scope.launch {
                val resultMsg = withContext(Dispatchers.IO) {
                    val bmp = UserCustomWidgetStore.decodeUriPreservingAlpha(context, uri)
                        ?: return@withContext "Could not decode selected image."
                    val saved = if (targetApp != null) {
                        StandaloneIconPackStore.saveAppIconBitmap(
                            context = context,
                            packageName = targetApp.packageName,
                            appLabel = targetApp.appLabel,
                            bitmap = bmp,
                            sourceLabel = "Gallery"
                        )
                    } else if (isExtra) {
                        StandaloneIconPackStore.saveExtraGalleryIcon(
                            context = context,
                            label = "Gallery Icon",
                            bitmap = bmp
                        )
                    } else null
                    bmp.recycle()
                    if (saved != null) {
                        if (targetApp != null) "Saved gallery icon for ${targetApp.appLabel}."
                        else "Added standalone gallery icon to your pack."
                    } else {
                        "Failed to save icon."
                    }
                }
                reloadSavedState()
                onShowMessage(resultMsg)
            }
        }
    }

    // Export standalone icon pack to a portable .zip backup file (zero-permission SAF)
    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    StandaloneIconPackStore.exportBackupZip(context, uri)
                }
                onShowMessage(result.message)
            }
        }
    }

    // Restore standalone icon pack from a previously exported .zip backup file (zero-permission SAF)
    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    StandaloneIconPackStore.importBackupZip(context, uri)
                }
                if (result.success) {
                    reloadSavedState()
                }
                onShowMessage(result.message)
            }
        }
    }

    val savedByPackage = remember(savedEntries) {
        savedEntries.mapNotNull { e -> e.packageName?.let { it to e } }.toMap()
    }
    val extraGalleryEntries = remember(savedEntries) {
        savedEntries.filter { it.packageName.isNullOrBlank() }
    }

    val filteredApps = remember(allApps, savedByPackage, searchQuery, filterMode) {
        val q = searchQuery.trim().lowercase()
        allApps.filter { app ->
            val inPack = savedByPackage.containsKey(app.packageName)
            val matchesMode = when (filterMode) {
                IconFilterMode.ALL -> true
                IconFilterMode.SAVED -> inPack
                IconFilterMode.UNSAVED -> !inPack
            }
            val matchesQuery = q.isBlank() ||
                app.appLabel.lowercase().contains(q) ||
                app.packageName.lowercase().contains(q)
            matchesMode && matchesQuery
        }
    }

    val notSavedCount = remember(allApps, savedByPackage) {
        allApps.count { !savedByPackage.containsKey(it.packageName) }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("icon_pack_studio_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Hero Command Card
        item(key = "hero_card") {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Interests,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Standalone Icon Pack",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${savedEntries.size} saved icons • ${allApps.size} phone apps",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "Copy icons from installed packs or pick from Gallery. Every icon is stored locally inside Atelier Widgets so uninstalling source icon packs never loses your icons.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (isImporting) {
                        Spacer(modifier = Modifier.height(12.dp))
                        val progress = if (importTotal > 0) {
                            (importProcessed.toFloat() / importTotal.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Copying icons ($importProcessed / $importTotal)…",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Full-width Primary CTA: Auto-Import All Available App Icons from any installed Icon Pack
                    Button(
                        onClick = {
                            scope.launch {
                                installedPacks = withContext(Dispatchers.IO) {
                                    IconPackManager.discoverInstalledIconPacks(context)
                                }
                                showBulkImportDialog = true
                            }
                        },
                        enabled = !isImporting,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("icons_import_pack_button"),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Auto-Import All Icons from Icon Pack",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Secondary row: + Gallery Icon + Apply Icon Pack (Smart Launcher Route)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                pendingGalleryTargetApp = null
                                pickingExtraGalleryIcon = true
                                galleryPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !isImporting,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("icons_add_gallery_button"),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AddPhotoAlternate,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("+ Gallery", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }

                        FilledTonalButton(
                            onClick = { showApplyRouterDialog = true },
                            enabled = !isImporting,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("icons_request_sl6_button"),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.RocketLaunch,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Apply Pack", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Backup row: Export ZIP + Restore ZIP
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                exportBackupLauncher.launch("AtelierIconPack-Backup.zip")
                            },
                            enabled = !isImporting && savedEntries.isNotEmpty(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("icons_export_backup_button"),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FileUpload,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Export Backup", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }

                        OutlinedButton(
                            onClick = {
                                restoreBackupLauncher.launch(
                                    arrayOf("application/zip", "application/octet-stream", "*/*")
                                )
                            },
                            enabled = !isImporting,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("icons_restore_backup_button"),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FileDownload,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Restore Backup", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    if (lastUnmatchedCount > 0 && notSavedCount > 0) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                filterMode = IconFilterMode.UNSAVED
                                lastUnmatchedCount = 0
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("icons_review_unmatched_button")
                        ) {
                            Text("Review $notSavedCount Unmatched Apps (Update Manually)")
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Tip: Use 'Auto-Import All Icons' first, then switch to 'Not Saved' to pick Gallery or Pack icons for any remaining apps. In Smart Launcher 6, tap 'Apply Pack' or Edit Icon -> Atelier Picker / Atelier Icon Pack.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 2. Extra standalone gallery icons strip (if any)
        if (extraGalleryEntries.isNotEmpty()) {
            item(key = "extra_gallery_strip") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Extra Gallery Icons (${extraGalleryEntries.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(extraGalleryEntries, key = { it.id }) { entry ->
                            ExtraGalleryIconCard(
                                entry = entry,
                                onDelete = {
                                    scope.launch {
                                        withContext(Dispatchers.IO) {
                                            StandaloneIconPackStore.deleteEntry(context, entry.id)
                                        }
                                        reloadSavedState()
                                        onShowMessage("Removed extra gallery icon.")
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        // 3. Search & Filter bar
        item(key = "search_and_filter") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("icons_search_input"),
                    placeholder = { Text("Search all installed apps…") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear search")
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(IconFilterMode.entries) { mode ->
                        val count = when (mode) {
                            IconFilterMode.ALL -> allApps.size
                            IconFilterMode.SAVED -> savedByPackage.size
                            IconFilterMode.UNSAVED -> notSavedCount
                        }
                        FilterChip(
                            selected = filterMode == mode,
                            onClick = { filterMode = mode },
                            label = { Text("${mode.label} ($count)") },
                            modifier = Modifier.testTag("icons_filter_${mode.name.lowercase()}")
                        )
                    }
                }
            }
        }

        // 4. Apps List
        if (isLoading) {
            item(key = "loading_apps") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
        } else if (filteredApps.isEmpty()) {
            item(key = "empty_apps") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No apps match your filter.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(filteredApps, key = { it.packageName }) { app ->
                val savedEntry = savedByPackage[app.packageName]
                StandaloneAppIconRow(
                    app = app,
                    savedEntry = savedEntry,
                    hasInstalledPacks = installedPacks.isNotEmpty(),
                    refreshKey = iconVersion + localRefreshTick,
                    onPickGallery = {
                        pickingExtraGalleryIcon = false
                        pendingGalleryTargetApp = app
                        galleryPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onPickFromPack = {
                        packPickerTargetApp = app
                    },
                    onDeleteSaved = {
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                StandaloneIconPackStore.deleteByPackage(context, app.packageName)
                            }
                            reloadSavedState()
                            onShowMessage("Removed saved icon for ${app.appLabel}.")
                        }
                    }
                )
            }
        }
    }

    // Apply Icon Pack Launcher Router Dialog (Build & Install Exported Pack -> Smart Launcher OPEN APPLY ROUTE)
    if (showApplyRouterDialog) {
        ApplyIconPackRouterDialog(
            savedIconCount = savedByPackage.size,
            totalAppCount = allApps.size,
            onDismiss = { showApplyRouterDialog = false },
            onShowMessage = onShowMessage
        )
    }

    // Bulk Import Dialog
    if (showBulkImportDialog) {
        BulkImportIconPackDialog(
            installedPacks = installedPacks,
            installedAppPackages = remember(allApps) { allApps.map { it.packageName } },
            onDismiss = { showBulkImportDialog = false },
            onConfirmImport = { pack, overwriteExisting, includeMasked ->
                showBulkImportDialog = false
                isImporting = true
                importProcessed = 0
                importTotal = allApps.size
                scope.launch {
                    val result = withContext(Dispatchers.IO) {
                        StandaloneIconPackStore.importAllFromIconPack(
                            context = context,
                            iconPackPkg = pack.packageName,
                            iconPackLabel = pack.label,
                            overwriteExisting = overwriteExisting,
                            includeMaskedUnthemed = includeMasked,
                            onProgress = { done, total ->
                                importProcessed = done
                                importTotal = total
                            }
                        )
                    }
                    isImporting = false
                    lastUnmatchedCount = result.unmatchedCount
                    reloadSavedState()
                    val summary = buildString {
                        append("Imported ${result.importedCount} icons from ${result.packLabel}.")
                        if (result.unmatchedCount > 0) {
                            append(" ${result.unmatchedCount} apps not in pack — tap 'Not Saved' to pick manually.")
                        }
                        if (result.skippedExistingCount > 0) {
                            append(" (${result.skippedExistingCount} custom kept)")
                        }
                    }
                    onShowMessage(summary)
                }
            }
        )
    }

    // Single App Pack Drawable Picker Dialog
    val targetForPack = packPickerTargetApp
    if (targetForPack != null) {
        StandalonePackDrawablePickerDialog(
            targetApp = targetForPack,
            installedPacks = installedPacks,
            onDismiss = { packPickerTargetApp = null },
            onSelectDrawable = { pack, drawableName ->
                val app = targetForPack
                packPickerTargetApp = null
                scope.launch {
                    val ok = withContext(Dispatchers.IO) {
                        val bmp = IconPackManager.loadIconPackDrawableBitmap(
                            context = context,
                            iconPackPkg = pack.packageName,
                            drawableName = drawableName,
                            sizePx = 256
                        ) ?: return@withContext false
                        val saved = StandaloneIconPackStore.saveAppIconBitmap(
                            context = context,
                            packageName = app.packageName,
                            appLabel = app.appLabel,
                            bitmap = bmp,
                            sourceLabel = "Imported: ${pack.label}"
                        )
                        bmp.recycle()
                        saved != null
                    }
                    reloadSavedState()
                    onShowMessage(
                        if (ok) "Copied ${pack.label} icon for ${app.appLabel}."
                        else "Could not load selected icon."
                    )
                }
            }
        )
    }
}

@Composable
private fun StandaloneAppIconRow(
    app: RecentAppEntry,
    savedEntry: StandaloneIconEntry?,
    hasInstalledPacks: Boolean,
    refreshKey: Int,
    onPickGallery: () -> Unit,
    onPickFromPack: () -> Unit,
    onDeleteSaved: () -> Unit
) {
    val context = LocalContext.current
    val previewBmp by produceState<Bitmap?>(
        initialValue = null,
        app.packageName,
        savedEntry?.updatedAtMs,
        refreshKey
    ) {
        value = withContext(Dispatchers.IO) {
            if (savedEntry != null) {
                StandaloneIconPackStore.loadEntryBitmap(context, savedEntry, sizePx = 112)
            } else {
                IconPackManager.loadSystemAppIcon(context, app.packageName, sizePx = 112)
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            width = 1.dp,
            color = if (savedEntry != null) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center
            ) {
                val bmp = previewBmp
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = app.appLabel,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.appLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (savedEntry != null) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "Saved in standalone pack",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Text(
                        text = savedEntry?.sourceLabel ?: "System icon",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (savedEntry != null) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(
                onClick = onPickGallery,
                modifier = Modifier.testTag("app_icon_gallery_${app.packageName}")
            ) {
                Icon(
                    imageVector = Icons.Filled.Image,
                    contentDescription = "Pick ${app.appLabel} icon from Gallery",
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            if (hasInstalledPacks) {
                IconButton(
                    onClick = onPickFromPack,
                    modifier = Modifier.testTag("app_icon_pack_${app.packageName}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Palette,
                        contentDescription = "Copy ${app.appLabel} icon from installed Icon Pack",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (savedEntry != null) {
                IconButton(
                    onClick = onDeleteSaved,
                    modifier = Modifier.testTag("app_icon_delete_${app.packageName}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Remove ${app.appLabel} from standalone pack",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun ExtraGalleryIconCard(
    entry: StandaloneIconEntry,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val bmp by produceState<Bitmap?>(initialValue = null, entry.id, entry.updatedAtMs) {
        value = withContext(Dispatchers.IO) {
            StandaloneIconPackStore.loadEntryBitmap(context, entry, sizePx = 112)
        }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.size(74.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            val b = bmp
            if (b != null) {
                Image(
                    bitmap = b.asImageBitmap(),
                    contentDescription = entry.appLabel,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp)
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(3.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)),
                contentAlignment = Alignment.Center
            ) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(22.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Delete extra icon",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}
