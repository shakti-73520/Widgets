package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AddToHomeScreen
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.UserCustomStaticWidget
import com.example.data.UserCustomWidgetStore
import com.example.model.CustomStaticWidget
import com.example.ui.components.RenderedCustomStaticCanvas
import com.example.ui.components.WallpaperStageContainer
import com.example.widget.render.WidgetCanvasRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private sealed class RotationDialogTarget {
    data class NewImport(
        val bitmap: Bitmap,
        val initialTitle: String
    ) : RotationDialogTarget()

    data class ExistingUserWidget(
        val item: UserCustomStaticWidget,
        val bitmap: Bitmap
    ) : RotationDialogTarget()

    data class BuiltInWidget(
        val item: CustomStaticWidget,
        val bitmap: Bitmap
    ) : RotationDialogTarget()
}

@Composable
fun CustomWidgetsScreen(
    userCustomWidgets: List<UserCustomStaticWidget>,
    hiddenBuiltInIds: Set<String>,
    onPinBuiltInStaticWidget: (CustomStaticWidget, Float) -> Unit,
    onDeleteBuiltInStaticWidget: (CustomStaticWidget) -> Unit,
    onRestoreBuiltInStaticWidgets: () -> Unit,
    onImportAndSaveCustomWidget: (Bitmap, String, Float, Boolean) -> Unit,
    onUpdateUserCustomWidget: (String, Float, String, Boolean) -> Unit,
    onDeleteUserCustomWidget: (String) -> Unit,
    onPinUserCustomWidget: (UserCustomStaticWidget, Float) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var activeDialog by remember { mutableStateOf<RotationDialogTarget?>(null) }
    var showSourceChooser by remember { mutableStateOf(false) }

    val visibleBuiltIns = remember(hiddenBuiltInIds) {
        CustomStaticWidget.entries.filterNot { it.id in hiddenBuiltInIds }
    }

    fun loadPickedUri(uri: Uri?) {
        if (uri == null) return
        scope.launch {
            val decoded = withContext(Dispatchers.IO) {
                UserCustomWidgetStore.decodeUriPreservingAlpha(context, uri)
            }
            if (decoded == null) {
                onShowMessage("Could not read that image. Please choose a valid PNG or WebP image.")
                return@launch
            }
            val suggestedTitle = withContext(Dispatchers.IO) {
                UserCustomWidgetStore.queryDisplayTitle(context, uri, userCustomWidgets.size + 1)
            }
            activeDialog = RotationDialogTarget.NewImport(
                bitmap = decoded,
                initialTitle = suggestedTitle
            )
        }
    }

    // Zero-permission Android Photo Picker (Play Policy compliant)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        loadPickedUri(uri)
    }

    // Zero-permission Storage Access Framework picker for raw lossless PNG files
    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        loadPickedUri(uri)
    }

    if (showSourceChooser) {
        AddCustomImageSourceDialog(
            onPickFromPhotos = {
                showSourceChooser = false
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onPickRawPngFile = {
                showSourceChooser = false
                documentPickerLauncher.launch(arrayOf("image/png", "image/webp", "image/*"))
            },
            onDismiss = { showSourceChooser = false }
        )
    }

    val dialogTarget = activeDialog
    if (dialogTarget != null) {
        CustomImageRotatorDialog(
            target = dialogTarget,
            onDismiss = { activeDialog = null },
            onSaveOnly = { title, rotation ->
                when (dialogTarget) {
                    is RotationDialogTarget.NewImport -> {
                        onImportAndSaveCustomWidget(dialogTarget.bitmap, title, rotation, false)
                    }
                    is RotationDialogTarget.ExistingUserWidget -> {
                        onUpdateUserCustomWidget(dialogTarget.item.id, rotation, title, false)
                    }
                    is RotationDialogTarget.BuiltInWidget -> Unit
                }
                activeDialog = null
            },
            onPin = { title, rotation ->
                when (dialogTarget) {
                    is RotationDialogTarget.NewImport -> {
                        onImportAndSaveCustomWidget(dialogTarget.bitmap, title, rotation, true)
                    }
                    is RotationDialogTarget.ExistingUserWidget -> {
                        // Pin this exact copy independently at chosen rotation (never overrides already-pinned copies)
                        if (title.trim() != dialogTarget.item.title || rotation != dialogTarget.item.rotationDegrees) {
                            onUpdateUserCustomWidget(dialogTarget.item.id, rotation, title, true)
                        } else {
                            onPinUserCustomWidget(dialogTarget.item, rotation)
                        }
                    }
                    is RotationDialogTarget.BuiltInWidget -> {
                        onPinBuiltInStaticWidget(dialogTarget.item, rotation)
                    }
                }
                activeDialog = null
            }
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "CUSTOMIZED WIDGETS",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Standalone Static Plaques",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Every widget you pin is saved as its own independent full-HD copy—pin as many different plaques or rotated duplicates as you like with zero overrides.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // User-Imported Transparent Static Widgets
                if (userCustomWidgets.isNotEmpty()) {
                    item {
                        Text(
                            text = "MY SAVED TRANSPARENT WIDGETS (${userCustomWidgets.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    items(userCustomWidgets, key = { it.id }) { item ->
                        UserCustomStaticCard(
                            item = item,
                            onDelete = { onDeleteUserCustomWidget(item.id) },
                            onRequestRotateAndPin = {
                                scope.launch {
                                    val bmp = withContext(Dispatchers.IO) {
                                        UserCustomWidgetStore.loadStoredBitmap(context, item)
                                    }
                                    if (bmp != null) {
                                        activeDialog = RotationDialogTarget.ExistingUserWidget(item, bmp)
                                    } else {
                                        onShowMessage("Image file could not be loaded.")
                                    }
                                }
                            }
                        )
                    }
                }

                // Built-in Standalone Signature Plaques
                if (visibleBuiltIns.isNotEmpty()) {
                    item {
                        Text(
                            text = "SIGNATURE STATIC PLAQUES",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    items(visibleBuiltIns, key = { it.id }) { item ->
                        BuiltInCustomStaticCard(
                            item = item,
                            onDelete = { onDeleteBuiltInStaticWidget(item) },
                            onRequestRotateAndPin = {
                                scope.launch {
                                    val bmp = withContext(Dispatchers.IO) {
                                        UserCustomWidgetStore.loadBuiltInBitmap(context, item)
                                    }
                                    if (bmp != null) {
                                        activeDialog = RotationDialogTarget.BuiltInWidget(item, bmp)
                                    } else {
                                        onPinBuiltInStaticWidget(item, 0f)
                                    }
                                }
                            }
                        )
                    }
                }

                // Empty state when all cards were deleted
                if (userCustomWidgets.isEmpty() && visibleBuiltIns.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "No custom plaques here yet",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Tap + Add Image below to import any transparent PNG at full HD resolution.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (hiddenBuiltInIds.isNotEmpty()) {
                    item {
                        OutlinedButton(
                            onClick = onRestoreBuiltInStaticWidgets,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("restore_builtin_custom_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Restore Default Bhagavad Gita 6.5 Plaque")
                        }
                    }
                }
            }
        }

        // Primary '+' FAB to add transparent static PNG images
        ExtendedFloatingActionButton(
            onClick = { showSourceChooser = true },
            icon = { Icon(Icons.Filled.Add, contentDescription = "Add transparent image widget") },
            text = { Text("Add Image") },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("add_custom_image_fab")
        )
    }
}

@Composable
private fun BuiltInCustomStaticCard(
    item: CustomStaticWidget,
    onDelete: () -> Unit,
    onRequestRotateAndPin: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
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
                        text = item.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Full-HD transparent plaque • Pin multiple copies at any angle",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = item.badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_builtin_${item.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = "Delete ${item.title}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            WallpaperStageContainer(modifier = Modifier.fillMaxWidth()) {
                RenderedCustomStaticCanvas(
                    item = item,
                    widthDp = item.defaultWidthDp,
                    heightDp = item.defaultHeightDp,
                    maxHeight = 240.dp
                )
            }

            Button(
                onClick = onRequestRotateAndPin,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("pin_custom_${item.id}"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.AddToHomeScreen,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Rotate & Pin to Smart Launcher 6")
            }
        }
    }
}

@Composable
private fun UserCustomStaticCard(
    item: UserCustomStaticWidget,
    onDelete: () -> Unit,
    onRequestRotateAndPin: () -> Unit
) {
    val rotInt = item.rotationDegrees.roundToInt()
    val rotLabel = if (rotInt == 0) "FULL HD PNG" else "${rotInt}°"

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${item.naturalWidth}×${item.naturalHeight} px  •  Full-HD transparent static",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = rotLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_user_custom_${item.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = "Delete ${item.title}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            WallpaperStageContainer(modifier = Modifier.fillMaxWidth()) {
                RenderedUserCustomCanvas(
                    item = item,
                    maxHeight = 230.dp
                )
            }

            Button(
                onClick = onRequestRotateAndPin,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("pin_user_custom_${item.id}"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.AddToHomeScreen,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Rotate & Pin to Smart Launcher 6")
            }
        }
    }
}

@Composable
private fun RenderedUserCustomCanvas(
    item: UserCustomStaticWidget,
    maxHeight: Dp = 230.dp
) {
    val context = LocalContext.current
    val (rotW, rotH) = remember(item.naturalWidth, item.naturalHeight, item.rotationDegrees) {
        UserCustomWidgetStore.rotatedNaturalDimensions(
            item.naturalWidth,
            item.naturalHeight,
            item.rotationDegrees
        )
    }
    val bitmap = remember(item.id, item.fileName, item.rotationDegrees) {
        WidgetCanvasRenderer.renderCustomStaticById(
            context = context,
            customId = item.id,
            rotationDegrees = item.rotationDegrees,
            widthDp = 320,
            heightDp = 320,
            forRemoteViews = false
        ).asImageBitmap()
    }
    val aspect = (rotW.toFloat() / rotH.coerceAtLeast(1).toFloat()).coerceIn(0.45f, 2.2f)
    Box(contentAlignment = Alignment.Center) {
        Image(
            bitmap = bitmap,
            contentDescription = "${item.title} transparent widget preview",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth()
                .height(maxHeight)
                .aspectRatio(aspect, matchHeightConstraintsFirst = aspect < 1.35f)
        )
    }
}

@Composable
private fun AddCustomImageSourceDialog(
    onPickFromPhotos: () -> Unit,
    onPickRawPngFile: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Add Transparent Image",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Pick any transparent PNG or WebP. Full original resolution and transparency are preserved without downscaling.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Button(
                    onClick = onPickFromPhotos,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("pick_photo_gallery_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Choose from Photos")
                }

                OutlinedButton(
                    onClick = onPickRawPngFile,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("pick_raw_png_file_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Browse Raw PNG / Files (Lossless)")
                }
            }
        }
    }
}

@Composable
private fun CustomImageRotatorDialog(
    target: RotationDialogTarget,
    onDismiss: () -> Unit,
    onSaveOnly: (title: String, rotationDegrees: Float) -> Unit,
    onPin: (title: String, rotationDegrees: Float) -> Unit
) {
    val context = LocalContext.current
    val srcBitmap = when (target) {
        is RotationDialogTarget.NewImport -> target.bitmap
        is RotationDialogTarget.ExistingUserWidget -> target.bitmap
        is RotationDialogTarget.BuiltInWidget -> target.bitmap
    }
    val initialTitle = when (target) {
        is RotationDialogTarget.NewImport -> target.initialTitle
        is RotationDialogTarget.ExistingUserWidget -> target.item.title
        is RotationDialogTarget.BuiltInWidget -> target.item.title
    }
    val initialRotation = when (target) {
        is RotationDialogTarget.NewImport -> 0f
        is RotationDialogTarget.ExistingUserWidget -> target.item.rotationDegrees
        is RotationDialogTarget.BuiltInWidget -> 0f
    }
    val canEditTitle = target !is RotationDialogTarget.BuiltInWidget

    var title by remember(target) { mutableStateOf(initialTitle) }
    var rotation by remember(target) { mutableFloatStateOf(initialRotation) }

    val (outPxW, outPxH) = remember(srcBitmap, rotation) {
        UserCustomWidgetStore.rotatedNaturalDimensions(srcBitmap.width, srcBitmap.height, rotation)
    }
    val orientationLabel = when {
        outPxH > outPxW -> "Portrait HD"
        outPxW > outPxH -> "Landscape HD"
        else -> "Square HD"
    }

    val previewBitmap = remember(srcBitmap, rotation) {
        WidgetCanvasRenderer.renderRotatedTransparentBitmap(
            context = context,
            src = srcBitmap,
            rotationDegrees = rotation,
            widthDp = 320,
            heightDp = 320,
            forRemoteViews = false
        ).asImageBitmap()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .widthIn(max = 560.dp),
            shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when (target) {
                                is RotationDialogTarget.NewImport -> "NEW TRANSPARENT WIDGET"
                                is RotationDialogTarget.ExistingUserWidget -> "ROTATE BEFORE PINNING"
                                is RotationDialogTarget.BuiltInWidget -> "ROTATE BEFORE PINNING"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = if (canEditTitle) "Set Angle & Add Widget" else target.item.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close")
                    }
                }

                WallpaperStageContainer(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        bitmap = previewBitmap,
                        contentDescription = "Rotated transparent widget preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(235.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Rotation Angle",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${outPxW}×${outPxH} px • $orientationLabel (Lossless)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = "${rotation.roundToInt()}°",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }

                Slider(
                    value = rotation.coerceIn(-180f, 180f),
                    onValueChange = { rotation = it.roundToInt().toFloat() },
                    valueRange = -180f..180f,
                    modifier = Modifier.testTag("custom_rotation_slider"),
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary
                    )
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = rotation.roundToInt() == -90,
                        onClick = { rotation = UserCustomWidgetStore.normalizeDegrees(rotation - 90f) },
                        label = { Text("-90°") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = false,
                        onClick = { rotation = UserCustomWidgetStore.normalizeDegrees(rotation - 15f) },
                        label = { Text("-15°") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = rotation.roundToInt() == 0,
                        onClick = { rotation = 0f },
                        label = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("0°")
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = false,
                        onClick = { rotation = UserCustomWidgetStore.normalizeDegrees(rotation + 15f) },
                        label = { Text("+15°") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = rotation.roundToInt() == 90,
                        onClick = { rotation = UserCustomWidgetStore.normalizeDegrees(rotation + 90f) },
                        label = { Text("+90°") },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (canEditTitle) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it.take(28) },
                        label = { Text("Label in Custom Tab") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_image_title_input")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (canEditTitle) {
                        OutlinedButton(
                            onClick = { onSaveOnly(title, rotation) },
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("save_custom_only_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save", maxLines = 1)
                        }
                    }

                    Button(
                        onClick = { onPin(title, rotation) },
                        modifier = Modifier
                            .weight(if (canEditTitle) 1.35f else 1f)
                            .height(50.dp)
                            .testTag("save_and_pin_custom_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Icon(Icons.AutoMirrored.Filled.AddToHomeScreen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (target is RotationDialogTarget.NewImport) "Save & Pin SL6" else "Pin to Smart Launcher 6",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
