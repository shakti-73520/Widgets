package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Launch
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.WallpaperApplyRoute
import com.example.data.WallpaperItem
import com.example.data.WallpaperStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class WallpaperFilter(val label: String) {
    ALL("All"),
    BUILT_IN("Atelier Suite"),
    CUSTOM("My Gallery")
}

@Composable
fun WallpapersScreen(
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var refreshKey by remember { mutableIntStateOf(0) }
    var customWallpapers by remember { mutableStateOf<List<WallpaperItem>>(emptyList()) }
    var activeFilter by remember { mutableStateOf(WallpaperFilter.ALL) }
    var isBusy by remember { mutableStateOf(false) }

    var previewItem by remember { mutableStateOf<WallpaperItem?>(null) }
    var routeDialogItem by remember { mutableStateOf<WallpaperItem?>(null) }
    var pendingSaveItem by remember { mutableStateOf<WallpaperItem?>(null) }
    var pendingDeleteItem by remember { mutableStateOf<WallpaperItem?>(null) }
    var pendingGalleryImportUri by remember { mutableStateOf<Uri?>(null) }
    var importTitleDraft by remember { mutableStateOf("") }

    LaunchedEffect(refreshKey) {
        customWallpapers = withContext(Dispatchers.IO) {
            WallpaperStore.loadCustomWallpapers(context)
        }
    }

    val builtIns = WallpaperStore.BUILT_IN_WALLPAPERS
    val visibleItems = remember(activeFilter, customWallpapers, builtIns) {
        when (activeFilter) {
            WallpaperFilter.ALL -> customWallpapers + builtIns
            WallpaperFilter.BUILT_IN -> builtIns
            WallpaperFilter.CUSTOM -> customWallpapers
        }
    }

    // Zero-permission Android Photo Picker for importing custom Gallery wallpapers
    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            importTitleDraft = "My Wallpaper #${customWallpapers.size + 1}"
            pendingGalleryImportUri = uri
        }
    }

    // Per-wallpaper SAF Save-to-Mobile launcher (PNG)
    val savePngLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        val item = pendingSaveItem
        pendingSaveItem = null
        if (uri != null && item != null) {
            isBusy = true
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    WallpaperStore.saveWallpaperToSafUri(context, item, uri)
                }
                isBusy = false
                onShowMessage(res.message)
            }
        }
    }

    // Per-wallpaper SAF Save-to-Mobile launcher (JPEG)
    val saveJpgLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/jpeg")
    ) { uri ->
        val item = pendingSaveItem
        pendingSaveItem = null
        if (uri != null && item != null) {
            isBusy = true
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    WallpaperStore.saveWallpaperToSafUri(context, item, uri)
                }
                isBusy = false
                onShowMessage(res.message)
            }
        }
    }

    val triggerSafSave: (WallpaperItem) -> Unit = { item ->
        pendingSaveItem = item
        if (item.suggestedMimeType == "image/jpeg") {
            saveJpgLauncher.launch(item.suggestedSafFileName)
        } else {
            savePngLauncher.launch(item.suggestedSafFileName)
        }
    }

    // SAF Export Custom Wallpapers Backup (.zip)
    val exportZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            isBusy = true
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    WallpaperStore.exportCustomBackupZip(context, uri)
                }
                isBusy = false
                onShowMessage(res.message)
            }
        }
    }

    // SAF Restore Custom Wallpapers Backup (.zip)
    val restoreZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            isBusy = true
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    WallpaperStore.restoreCustomBackupZip(context, uri)
                }
                isBusy = false
                refreshKey++
                onShowMessage(res.message)
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val columns = if (maxWidth >= 600.dp) 3 else 2
        val chunkedRows = remember(visibleItems, columns) {
            visibleItems.chunked(columns)
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header & Actions Card
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "ATELIER WALLPAPERS",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Curated & Custom Gallery",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = "${builtIns.size} Suite • ${customWallpapers.size} Custom",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }

                        Text(
                            text = "Route full-HD wallpapers directly to Smart Launcher 6 or Android's wallpaper preview, save any wallpaper to your phone via SAF, or add & back up your own Gallery wallpapers.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Button(
                            onClick = {
                                galleryPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("wallpaper_add_gallery_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AddPhotoAlternate,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Add Custom Wallpaper from Gallery")
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    if (customWallpapers.isEmpty()) {
                                        onShowMessage("Add at least one custom wallpaper from Gallery before exporting a backup.")
                                    } else {
                                        val stamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
                                        exportZipLauncher.launch("atelier-wallpapers-backup-$stamp.zip")
                                    }
                                },
                                enabled = !isBusy,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("wallpaper_export_backup_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Backup,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Export Backup", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }

                            OutlinedButton(
                                onClick = {
                                    restoreZipLauncher.launch(
                                        arrayOf("application/zip", "application/octet-stream", "*/*")
                                    )
                                },
                                enabled = !isBusy,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("wallpaper_restore_backup_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Restore,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Restore Backup", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            // Filter Chips
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WallpaperFilter.entries.forEach { filter ->
                        val count = when (filter) {
                            WallpaperFilter.ALL -> builtIns.size + customWallpapers.size
                            WallpaperFilter.BUILT_IN -> builtIns.size
                            WallpaperFilter.CUSTOM -> customWallpapers.size
                        }
                        FilterChip(
                            selected = activeFilter == filter,
                            onClick = { activeFilter = filter },
                            label = { Text("${filter.label} ($count)", maxLines = 1) },
                            modifier = Modifier.testTag("wallpaper_filter_${filter.name.lowercase()}"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }
            }

            if (visibleItems.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Wallpaper,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = "No Custom Wallpapers Yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Tap 'Add Custom Wallpaper from Gallery' above or restore a saved backup archive.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(chunkedRows, key = { row -> row.joinToString("|") { it.id } }) { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        rowItems.forEach { item ->
                            WallpaperShowcaseCard(
                                item = item,
                                onPreview = { previewItem = item },
                                onApplyRoute = { routeDialogItem = item },
                                onSaveViaSaf = { triggerSafSave(item) },
                                onDelete = if (!item.isBuiltIn) {
                                    { pendingDeleteItem = item }
                                } else null,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(columns - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        if (isBusy) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                        Text("Working…", style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }
    }

    // Full-Screen Wallpaper Preview Dialog
    val activePreview = previewItem
    if (activePreview != null) {
        WallpaperFullPreviewDialog(
            item = activePreview,
            onDismiss = { previewItem = null },
            onApplyRoute = {
                previewItem = null
                routeDialogItem = activePreview
            },
            onSaveViaSaf = { triggerSafSave(activePreview) }
        )
    }

    // Apply Wallpaper Router Dialog (Smart Launcher 6 / System Crop & Set / Chooser)
    val activeRouteItem = routeDialogItem
    if (activeRouteItem != null) {
        ApplyWallpaperRouterDialog(
            item = activeRouteItem,
            onDismiss = { routeDialogItem = null },
            onSelectRoute = { route ->
                routeDialogItem = null
                isBusy = true
                scope.launch {
                    val res = withContext(Dispatchers.IO) {
                        WallpaperStore.launchWallpaperRoute(context, activeRouteItem, route)
                    }
                    isBusy = false
                    onShowMessage(res.message)
                }
            }
        )
    }

    // Gallery Import Naming Confirmation Dialog
    val importUri = pendingGalleryImportUri
    if (importUri != null) {
        AlertDialog(
            onDismissRequest = { pendingGalleryImportUri = null },
            title = { Text("Save Custom Wallpaper") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "This wallpaper is copied into Atelier Widgets so it stays safe even if removed from Gallery and can be included in your backup ZIP.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = importTitleDraft,
                        onValueChange = { importTitleDraft = it.take(32) },
                        label = { Text("Wallpaper Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("wallpaper_import_name_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val chosenUri = importUri
                        val chosenTitle = importTitleDraft
                        pendingGalleryImportUri = null
                        isBusy = true
                        scope.launch {
                            val saved = withContext(Dispatchers.IO) {
                                WallpaperStore.importFromGalleryUri(context, chosenUri, chosenTitle)
                            }
                            isBusy = false
                            if (saved != null) {
                                refreshKey++
                                onShowMessage("Added \"${saved.title}\" to Wallpapers.")
                            } else {
                                onShowMessage("Could not import selected image.")
                            }
                        }
                    },
                    modifier = Modifier.testTag("wallpaper_import_confirm_button")
                ) {
                    Text("Save Wallpaper")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingGalleryImportUri = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Delete Custom Wallpaper Confirmation Dialog
    val delItem = pendingDeleteItem
    if (delItem != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteItem = null },
            title = { Text("Delete Wallpaper?") },
            text = {
                Text("Remove \"${delItem.title}\" from your custom wallpapers? Any copy already set on your home screen or saved via SAF stays intact.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDeleteItem = null
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                WallpaperStore.deleteCustomWallpaper(context, delItem.id)
                            }
                            refreshKey++
                            onShowMessage("Deleted \"${delItem.title}\".")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteItem = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun WallpaperShowcaseCard(
    item: WallpaperItem,
    onPreview: () -> Unit,
    onApplyRoute: () -> Unit,
    onSaveViaSaf: () -> Unit,
    onDelete: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val thumb by produceState<Bitmap?>(initialValue = null, item.id, item.fileName) {
        value = withContext(Dispatchers.IO) {
            WallpaperStore.loadPreviewBitmap(context, item, maxSidePx = 560)
        }
    }

    Card(
        modifier = modifier.testTag("wallpaper_card_${item.id}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.62f)
                    .clickable(onClick = onPreview)
                    .background(MaterialTheme.colorScheme.surface)
            ) {
                if (thumb != null) {
                    Image(
                        bitmap = thumb!!.asImageBitmap(),
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                    }
                }

                // Top badge + optional delete icon on custom items
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color.Black.copy(alpha = 0.58f)
                    ) {
                        Text(
                            text = if (item.isBuiltIn) "SUITE" else "GALLERY",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFF3D79A),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                    if (onDelete != null) {
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f))
                                .testTag("wallpaper_delete_${item.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "Delete ${item.title}",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Bottom title gradient overlay
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                            )
                        )
                        .padding(horizontal = 10.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Card Bottom Action Bar: Apply Route + Save to Mobile via SAF icon
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    onClick = onApplyRoute,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("wallpaper_apply_${item.id}"),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Filled.Wallpaper,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Apply", maxLines = 1, style = MaterialTheme.typography.labelLarge)
                }

                FilledTonalIconButton(
                    onClick = onSaveViaSaf,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("wallpaper_save_saf_${item.id}"),
                    shape = RoundedCornerShape(12.dp),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Filled.SaveAlt,
                        contentDescription = "Save ${item.title} to mobile via SAF",
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun WallpaperFullPreviewDialog(
    item: WallpaperItem,
    onDismiss: () -> Unit,
    onApplyRoute: () -> Unit,
    onSaveViaSaf: () -> Unit
) {
    val context = LocalContext.current
    val fullBmp by produceState<Bitmap?>(initialValue = null, item.id) {
        value = withContext(Dispatchers.IO) {
            WallpaperStore.loadPreviewBitmap(context, item, maxSidePx = 1280)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 460.dp),
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = item.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(imageVector = Icons.Filled.Close, contentDescription = "Close preview")
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(0.625f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    if (fullBmp != null) {
                        Image(
                            bitmap = fullBmp!!.asImageBitmap(),
                            contentDescription = item.title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        CircularProgressIndicator()
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onSaveViaSaf,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("wallpaper_preview_save_saf"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Filled.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save (SAF)")
                    }
                    Button(
                        onClick = onApplyRoute,
                        modifier = Modifier
                            .weight(1.25f)
                            .height(48.dp)
                            .testTag("wallpaper_preview_apply"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Launch, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Apply Route")
                    }
                }
            }
        }
    }
}

@Composable
private fun ApplyWallpaperRouterDialog(
    item: WallpaperItem,
    onDismiss: () -> Unit,
    onSelectRoute: (WallpaperApplyRoute) -> Unit
) {
    val context = LocalContext.current
    val routes = remember(item.id) { WallpaperStore.queryWallpaperRoutes(context) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 500.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Apply \"${item.title}\"",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Hands off the full-HD wallpaper directly to Smart Launcher or Android's wallpaper preview so it handles cropping and Home / Lock selection.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close apply dialog")
                    }
                }

                routes.forEach { route ->
                    Surface(
                        onClick = { onSelectRoute(route) },
                        shape = RoundedCornerShape(16.dp),
                        color = if (route.isSmartLauncher) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        border = BorderStroke(
                            width = if (route.isSmartLauncher) 1.5.dp else 1.dp,
                            color = if (route.isSmartLauncher) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outline
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("wallpaper_route_${route.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Launch,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = route.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = route.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Close")
                    }
                }
            }
        }
    }
}
