package com.example.ui.components

import android.graphics.Bitmap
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Interests
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.IconPackManager
import com.example.data.LauncherApplyRoute
import com.example.data.StandaloneIconPackStore
import com.example.iconpackexport.ExportedPackStatus
import com.example.iconpackexport.IconPackApkBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Full 2-Step Apply Icon Pack Launcher Router:
 *  Step 1: Compiles & installs/updates a pure resource-only Exported Icon Pack APK containing
 *          every saved standalone icon + crisp non-adaptive system icons for unsaved apps.
 *  Step 2: Detects installed launchers ("Smart Launcher • Apply route available") and opens the
 *          confirmation dialog ("CLOSE | OPEN APPLY ROUTE") that hands the exported pack directly
 *          to Smart Launcher 6 so its native Apply Preview displays 100% of your icons!
 */
@Composable
fun ApplyIconPackRouterDialog(
    savedIconCount: Int,
    totalAppCount: Int,
    onDismiss: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var statusTick by remember { mutableIntStateOf(0) }
    var isBuildingApk by remember { mutableStateOf(false) }
    var buildDone by remember { mutableIntStateOf(0) }
    var buildTotal by remember { mutableIntStateOf(0) }
    var selectedRoute by remember { mutableStateOf<LauncherApplyRoute?>(null) }

    // Automatically refresh installed exported-pack status when returning from Android's Installer
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                statusTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val exportStatus by produceState(
        initialValue = ExportedPackStatus(
            isInstalled = false,
            installedVersionCode = 0L,
            lastBuiltVersionCode = 0L,
            hasPendingApkToInstall = false,
            needsUpdate = true
        ),
        statusTick
    ) {
        value = withContext(Dispatchers.IO) { IconPackApkBuilder.inspectStatus(context) }
    }

    val installedLaunchers by produceState<List<LauncherApplyRoute>>(initialValue = emptyList(), statusTick) {
        value = withContext(Dispatchers.IO) {
            StandaloneIconPackStore.inspectInstalledLauncherRoutes(context)
        }
    }

    fun triggerBuildAndInstall() {
        if (isBuildingApk) return
        isBuildingApk = true
        buildDone = 0
        buildTotal = totalAppCount.coerceAtLeast(1)
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                IconPackApkBuilder.buildExportedIconPackApk(
                    context = context,
                    onProgress = { d, t ->
                        buildDone = d
                        buildTotal = t
                    }
                )
            }
            isBuildingApk = false
            statusTick++
            if (res.success && res.apkFile != null) {
                val installErr = IconPackApkBuilder.launchInstallExportedApk(context, res.apkFile)
                if (installErr != null) {
                    onShowMessage(installErr)
                } else {
                    onShowMessage(res.message)
                }
            } else {
                onShowMessage(res.message)
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.93f)
                .widthIn(max = 520.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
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
                            text = "Apply icon pack",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "$savedIconCount saved + ${(totalAppCount - savedIconCount).coerceAtLeast(0)} non-adaptive system icons",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(imageVector = Icons.Filled.Close, contentDescription = "Close")
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // STEP 1: Build & Install / Update Exported Resource-Only Icon Pack APK
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(
                        1.dp,
                        if (!exportStatus.needsUpdate && exportStatus.isInstalled) {
                            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.65f)
                        } else {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (!exportStatus.needsUpdate && exportStatus.isInstalled) {
                                    Icons.Filled.CheckCircle
                                } else {
                                    Icons.Filled.InstallMobile
                                },
                                contentDescription = null,
                                tint = if (!exportStatus.needsUpdate && exportStatus.isInstalled) {
                                    MaterialTheme.colorScheme.tertiary
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = when {
                                    !exportStatus.isInstalled -> "Step 1: Build & Install Icon Pack"
                                    exportStatus.needsUpdate -> "Step 1: Update Exported Pack with Latest Icons"
                                    else -> "Exported Icon Pack Ready for Smart Launcher"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = "Compiles all your current saved icons + non-adaptive system icons for unsaved apps into a lightweight zero-permission pack that Smart Launcher 6 previews and applies natively.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (isBuildingApk) {
                            Spacer(modifier = Modifier.height(10.dp))
                            val pct = if (buildTotal > 0) (buildDone.toFloat() / buildTotal.toFloat()).coerceIn(0f, 1f) else 0f
                            LinearProgressIndicator(
                                progress = { pct },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Packing icons ($buildDone / $buildTotal) & signing pack…",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (exportStatus.needsUpdate || !exportStatus.isInstalled) {
                                Button(
                                    onClick = { triggerBuildAndInstall() },
                                    enabled = !isBuildingApk,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("export_build_install_button"),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Build,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        if (exportStatus.isInstalled) "Rebuild & Update Pack"
                                        else "Build & Install Pack"
                                    )
                                }
                            } else {
                                FilledTonalButton(
                                    onClick = { triggerBuildAndInstall() },
                                    enabled = !isBuildingApk,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("export_rebuild_button"),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Build,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Rebuild & Update Pack")
                                }
                            }

                            if (exportStatus.hasPendingApkToInstall && !isBuildingApk) {
                                OutlinedButton(
                                    onClick = {
                                        val err = IconPackApkBuilder.launchInstallExportedApk(
                                            context,
                                            IconPackApkBuilder.exportApkFile(context)
                                        )
                                        if (err != null) onShowMessage(err)
                                    },
                                    modifier = Modifier.testTag("export_install_pending_button")
                                ) {
                                    Text("Install")
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // STEP 2: Installed Launchers (Smart Launcher Apply Route)
                Text(
                    text = "Step 2: Apply in installed launcher",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(8.dp))

                if (installedLaunchers.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No compatible launchers detected.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        installedLaunchers.forEach { route ->
                            InstalledLauncherRouteRow(
                                route = route,
                                isExportedPackReady = exportStatus.isInstalled,
                                onClick = { selectedRoute = route }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedButton(
                    onClick = {
                        val ok = StandaloneIconPackStore.openDefaultLauncherSettings(context)
                        if (!ok) onShowMessage("Open Android Settings -> Default apps -> Home app.")
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("apply_router_default_launcher_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Default launcher settings")
                }
            }
        }
    }

    val activeRoute = selectedRoute
    if (activeRoute != null) {
        AlertDialog(
            onDismissRequest = { selectedRoute = null },
            title = {
                Text(
                    text = activeRoute.label,
                    style = MaterialTheme.typography.headlineSmall
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (activeRoute.isSmartLauncher) {
                        if (!exportStatus.isInstalled) {
                            Text(
                                text = "Build & Install Step 1 first so Smart Launcher 6 can read all $savedIconCount of your saved icons and non-adaptive system icons!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Text(
                                text = "Open Smart Launcher's native Apply Preview for your exported Atelier Icon Pack and tap Confirm to apply across Home screen & App page.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "This app has not changed your default launcher. Smart Launcher handles applying the icon pack from here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        Text(
                            text = "Open ${activeRoute.label} settings and select \"Atelier Icon Pack\" under its Icon Pack settings.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { selectedRoute = null },
                    modifier = Modifier.testTag("apply_route_close_button")
                ) {
                    Text("CLOSE")
                }
            },
            confirmButton = {
                if (activeRoute.isSmartLauncher) {
                    TextButton(
                        onClick = {
                            selectedRoute = null
                            if (!exportStatus.isInstalled) {
                                triggerBuildAndInstall()
                            } else {
                                onDismiss()
                                val res = StandaloneIconPackStore.requestSmartLauncherIconPack(context)
                                onShowMessage(res.message)
                            }
                        },
                        modifier = Modifier.testTag("apply_route_open_button")
                    ) {
                        Text(if (exportStatus.isInstalled) "OPEN APPLY ROUTE" else "BUILD & INSTALL NOW")
                    }
                } else {
                    TextButton(
                        onClick = {
                            selectedRoute = null
                            onDismiss()
                            StandaloneIconPackStore.openDefaultLauncherSettings(context)
                        }
                    ) {
                        Text("OPEN SETTINGS")
                    }
                }
            }
        )
    }
}

@Composable
private fun InstalledLauncherRouteRow(
    route: LauncherApplyRoute,
    isExportedPackReady: Boolean,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val iconBmp by produceState<Bitmap?>(initialValue = null, route.packageName) {
        value = withContext(Dispatchers.IO) {
            IconPackManager.loadSystemAppIcon(context, route.packageName, sizePx = 96)
        }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            width = 1.dp,
            color = if (route.hasDirectApplyRoute) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outline
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("installed_launcher_route_${route.packageName}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center
            ) {
                val bmp = iconBmp
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = route.label,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(3.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = route.label,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when {
                        route.hasDirectApplyRoute && isExportedPackReady -> "Apply route available • Ready"
                        route.hasDirectApplyRoute -> "Apply route available (install Step 1 first)"
                        else -> "Manual setup"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (route.hasDirectApplyRoute) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
