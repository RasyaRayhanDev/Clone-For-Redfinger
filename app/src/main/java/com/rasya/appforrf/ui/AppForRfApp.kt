package com.rasya.appforrf.ui

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.rasya.appforrf.data.CloneProfile
import com.rasya.appforrf.data.CloneIdentity
import com.rasya.appforrf.data.ProfileNameFormatter
import com.rasya.appforrf.data.ProfileStore
import com.rasya.appforrf.runtime.BlackBoxCloneEngine
import com.rasya.appforrf.runtime.CloneLaunchOutcome
import com.rasya.appforrf.runtime.ClonePreviewStore
import com.rasya.appforrf.runtime.ContainerIdentity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

private val DockShape = RoundedCornerShape(8.dp)
private val InnerShape = RoundedCornerShape(6.dp)

private data class LaunchableApp(
    val label: String,
    val packageName: String,
    val icon: Drawable
)

private data class ProfileStatus(
    val label: String,
    val color: Color
)

@Composable
fun AppForRfApp(
    darkMode: Boolean,
    previewRevision: Int,
    onDarkModeChanged: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val store = remember { ProfileStore(context.applicationContext) }
    val blackBoxEngine = remember { BlackBoxCloneEngine(context.applicationContext) }
    val previewStore = remember { ClonePreviewStore() }
    var profiles by remember {
        mutableStateOf(store.load().sortedByDescending { it.lastLaunchedAt ?: it.createdAt })
    }
    var route by rememberSaveable { mutableStateOf("dashboard") }
    var selectedApp by remember { mutableStateOf<LaunchableApp?>(null) }
    var showSettings by remember { mutableStateOf(false) }
    var launchingProfileIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun persist(updated: List<CloneProfile>) {
        profiles = updated.sortedByDescending { it.lastLaunchedAt ?: it.createdAt }
        store.save(profiles)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        when (route) {
            "add" -> AddAppScreen(
                modifier = Modifier.padding(padding),
                apps = rememberLaunchableApps(context),
                onBack = { route = "dashboard" },
                onAppSelected = { selectedApp = it }
            )

            else -> DashboardScreen(
                modifier = Modifier.padding(padding),
                profiles = profiles,
                launchingProfileIds = launchingProfileIds,
                previewStore = previewStore,
                previewRevision = previewRevision,
                runtimeLabel = "Independent clone containers",
                onAdd = { route = "add" },
                onSettings = { showSettings = true },
                onLaunch = launch@{ profile ->
                    if (profile.id in launchingProfileIds) return@launch
                    launchingProfileIds = launchingProfileIds + profile.id
                    scope.launch {
                        try {
                            val result = withContext(Dispatchers.IO) {
                                blackBoxEngine.launch(profile)
                            }
                            result.onSuccess { outcome ->
                                val containerPackage = ContainerIdentity.packageName(profile)
                                when (outcome) {
                                    CloneLaunchOutcome.GuestStarted -> {
                                        persist(profiles.map {
                                            if (it.id == profile.id) {
                                                it.copy(
                                                    lastLaunchedAt = System.currentTimeMillis(),
                                                    runtimeState = BlackBoxCloneEngine.STATE_RUNNING,
                                                    containerPackage = containerPackage
                                                )
                                            } else {
                                                it
                                            }
                                        })
                                        snackbar.showSnackbar(
                                            "${CloneIdentity.taskLabel(profile)} launched in its own container."
                                        )
                                    }

                                    CloneLaunchOutcome.ContainerInstallRequested -> {
                                        persist(profiles.map {
                                            if (it.id == profile.id) {
                                                it.copy(
                                                    runtimeState = BlackBoxCloneEngine.STATE_CONTAINER_PENDING,
                                                    containerPackage = containerPackage
                                                )
                                            } else {
                                                it
                                            }
                                        })
                                        snackbar.showSnackbar(
                                            "Install ${CloneIdentity.taskLabel(profile)}, then return and launch it again."
                                        )
                                    }

                                    CloneLaunchOutcome.InstallPermissionRequested -> {
                                        snackbar.showSnackbar(
                                            "Allow AppForRF to install clone containers, then launch again."
                                        )
                                    }
                                }
                            }.onFailure { error ->
                                snackbar.showSnackbar(error.message ?: "Guest runtime unavailable.")
                            }
                        } finally {
                            launchingProfileIds = launchingProfileIds - profile.id
                        }
                    }
                },
                onRename = { profile, name ->
                    persist(profiles.map { if (it.id == profile.id) it.copy(displayName = name) else it })
                },
                onRemove = { profile ->
                    blackBoxEngine.remove(profile)
                    persist(profiles.filterNot { it.id == profile.id })
                }
            )
        }
    }

    selectedApp?.let { app ->
        CreateProfileDialog(
            app = app,
            existingNames = profiles.map { it.displayName },
            onDismiss = { selectedApp = null },
            onConfirm = { name ->
                blackBoxEngine.importInstalledApp(
                    app.packageName,
                    name,
                    CloneIdentity.nextCloneNumber(profiles, app.packageName)
                )
                    .onSuccess { profile ->
                        persist(profiles + profile)
                        scope.launch {
                            snackbar.showSnackbar(
                                "${CloneIdentity.taskLabel(profile)} is ready. Tap Launch to install its container."
                            )
                        }
                    }
                    .onFailure { error ->
                        scope.launch {
                            snackbar.showSnackbar(error.message ?: "Unable to import app.")
                        }
                    }
                selectedApp = null
                route = "dashboard"
            }
        )
    }

    if (showSettings) {
        RuntimeInfoDialog(
            darkMode = darkMode,
            onDarkModeChanged = onDarkModeChanged,
            onDismiss = { showSettings = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DashboardScreen(
    modifier: Modifier,
    profiles: List<CloneProfile>,
    launchingProfileIds: Set<String>,
    previewStore: ClonePreviewStore,
    previewRevision: Int,
    runtimeLabel: String,
    onAdd: () -> Unit,
    onSettings: () -> Unit,
    onLaunch: (CloneProfile) -> Unit,
    onRename: (CloneProfile, String) -> Unit,
    onRemove: (CloneProfile) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var profileForRename by remember { mutableStateOf<CloneProfile?>(null) }
    var profileForRemoval by remember { mutableStateOf<CloneProfile?>(null) }
    val visibleProfiles = profiles.filter {
        it.displayName.contains(query, true) ||
            it.sourceLabel.contains(query, true) ||
            it.sourcePackage.contains(query, true)
    }
    val readyCount = profiles.count {
        it.runtimeState == BlackBoxCloneEngine.STATE_INSTALLED ||
            it.runtimeState == BlackBoxCloneEngine.STATE_RUNNING
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        BrandBar(onSettings = onSettings)

        Column(Modifier.padding(horizontal = 16.dp)) {
            Spacer(Modifier.height(14.dp))
            WorkspaceHeader(runtimeLabel = runtimeLabel)
            Spacer(Modifier.height(14.dp))
            SummaryBand(
                profileCount = profiles.size,
                activeCount = profiles.count { it.lastLaunchedAt != null },
                readyCount = readyCount
            )
            Spacer(Modifier.height(14.dp))
            SearchAndAdd(
                query = query,
                onQueryChanged = { query = it },
                onAdd = onAdd
            )
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "DEVICE SLOTS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${visibleProfiles.size} visible",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(8.dp))
        }

        if (visibleProfiles.isEmpty()) {
            EmptyDashboard(
                modifier = Modifier.weight(1f),
                hasProfiles = profiles.isNotEmpty(),
                onAdd = onAdd
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(152.dp),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(visibleProfiles, key = { it.id }) { profile ->
                    ProfileCard(
                        profile = profile,
                        isLaunching = profile.id in launchingProfileIds,
                        previewStore = previewStore,
                        previewRevision = previewRevision,
                        onLaunch = onLaunch,
                        onRename = { profileForRename = profile },
                        onRemove = { profileForRemoval = profile }
                    )
                }
            }
        }
    }

    profileForRename?.let { profile ->
        RenameDialog(
            profile = profile,
            onDismiss = { profileForRename = null },
            onConfirm = {
                onRename(profile, it)
                profileForRename = null
            }
        )
    }
    profileForRemoval?.let { profile ->
        RemoveDialog(
            profile = profile,
            onDismiss = { profileForRemoval = null },
            onConfirm = {
                onRemove(profile)
                profileForRemoval = null
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BrandBar(onSettings: () -> Unit) {
    TopAppBar(
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(InnerShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Layers,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = "AppForRF",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "LOCAL CLONE DOCK",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        },
        actions = {
            IconButton(onClick = onSettings) {
                Icon(Icons.Default.Settings, contentDescription = "Open settings")
            }
            Spacer(Modifier.width(4.dp))
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    )
}

@Composable
private fun WorkspaceHeader(runtimeLabel: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = "Clone workspace",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Isolated apps, ready to launch",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(12.dp))
        Row(
            modifier = Modifier
                .clip(InnerShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
                .padding(horizontal = 9.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (runtimeLabel.isNotBlank()) "RUNTIME LIVE" else "OFFLINE",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SummaryBand(
    profileCount: Int,
    activeCount: Int,
    readyCount: Int
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = DockShape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(88.dp)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SummaryMetric(
                modifier = Modifier.weight(1f),
                value = profileCount.toString(),
                label = "CLONES",
                icon = Icons.Default.Layers
            )
            SummaryDivider()
            SummaryMetric(
                modifier = Modifier.weight(1f),
                value = activeCount.toString(),
                label = "OPENED",
                icon = Icons.Default.PlayArrow
            )
            SummaryDivider()
            SummaryMetric(
                modifier = Modifier.weight(1f),
                value = readyCount.toString(),
                label = "READY",
                icon = Icons.Default.CheckCircle
            )
        }
    }
}

@Composable
private fun SummaryMetric(
    modifier: Modifier,
    value: String,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(15.dp),
                tint = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.76f),
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun SummaryDivider() {
    Box(
        Modifier
            .width(1.dp)
            .height(42.dp)
            .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.22f))
    )
}

@Composable
private fun SearchAndAdd(
    query: String,
    onQueryChanged: (String) -> Unit,
    onAdd: () -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChanged,
            modifier = Modifier
                .weight(1f)
                .height(52.dp),
            placeholder = { Text("Search clones") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = if (query.isNotEmpty()) {
                {
                    IconButton(onClick = { onQueryChanged("") }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear search")
                    }
                }
            } else {
                null
            },
            singleLine = true,
            shape = DockShape
        )
        Spacer(Modifier.width(10.dp))
        IconButton(
            onClick = onAdd,
            modifier = Modifier.size(52.dp),
            colors = IconButtonDefaults.iconButtonColors(
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary
            )
        ) {
            Icon(Icons.Default.Add, contentDescription = "Add application")
        }
    }
}

@Composable
private fun ProfileCard(
    profile: CloneProfile,
    isLaunching: Boolean,
    previewStore: ClonePreviewStore,
    previewRevision: Int,
    onLaunch: (CloneProfile) -> Unit,
    onRename: () -> Unit,
    onRemove: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    val status = profileStatus(profile)
    val taskLabel = CloneIdentity.taskLabel(profile)
    val previewPainter by produceState<BitmapPainter?>(
        initialValue = null,
        profile.id,
        previewRevision
    ) {
        value = withContext(Dispatchers.IO) {
            previewStore.load(profile)
                ?.asImageBitmap()
                ?.let(::BitmapPainter)
        }
    }

    Card(
        shape = DockShape,
        modifier = Modifier
            .fillMaxWidth()
            .height(260.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(status.color)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(11.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(106.dp)
                        .clip(InnerShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    if (previewPainter != null) {
                        Image(
                            painter = previewPainter!!,
                            contentDescription = "Last screen from $taskLabel",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        AppIcon(
                            packageName = profile.sourcePackage,
                            modifier = Modifier
                                .size(48.dp)
                                .align(Alignment.Center)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.9f))
                            .padding(horizontal = 7.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = taskLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Box(Modifier.align(Alignment.TopEnd)) {
                        IconButton(
                            onClick = { menuOpen = true },
                            modifier = Modifier.size(48.dp),
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                                contentColor = MaterialTheme.colorScheme.onSurface
                            )
                        ) {
                            Icon(
                                Icons.Default.MoreVert,
                                contentDescription = "Profile menu",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = menuOpen,
                            onDismissRequest = { menuOpen = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Rename") },
                                onClick = {
                                    menuOpen = false
                                    onRename()
                                },
                                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) }
                            )
                            DropdownMenuItem(
                                text = { Text("Remove") },
                                onClick = {
                                    menuOpen = false
                                    onRemove()
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = null)
                                }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(9.dp))
                Text(
                    text = profile.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${status.label}  |  USER ${profile.virtualUserId}",
                    style = MaterialTheme.typography.bodySmall,
                    color = status.color,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(Modifier.weight(1f))
                Text(
                    text = lastOpened(profile.lastLaunchedAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(9.dp))
                Button(
                    onClick = { onLaunch(profile) },
                    enabled = !isLaunching,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp),
                    shape = InnerShape,
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                ) {
                    Icon(
                        Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = if (isLaunching) "PREPARING" else "LAUNCH",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun profileStatus(profile: CloneProfile): ProfileStatus = when (profile.runtimeState) {
    BlackBoxCloneEngine.STATE_RUNNING -> ProfileStatus("Guest active", MaterialTheme.colorScheme.tertiary)
    BlackBoxCloneEngine.STATE_INSTALLED -> ProfileStatus("Guest ready", MaterialTheme.colorScheme.primary)
    BlackBoxCloneEngine.STATE_CONTAINER_PENDING -> ProfileStatus(
        "Install container",
        MaterialTheme.colorScheme.secondary
    )
    else -> ProfileStatus("Re-import", MaterialTheme.colorScheme.secondary)
}

@Composable
private fun AppIcon(packageName: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val painter = remember(packageName) {
        runCatching {
            context.packageManager
                .getApplicationIcon(packageName)
                .toBitmap(96, 96)
                .asImageBitmap()
                .let(::BitmapPainter)
        }.getOrNull()
    }

    if (painter != null) {
        Image(
            painter = painter,
            contentDescription = null,
            modifier = modifier,
            contentScale = ContentScale.Fit
        )
    } else {
        Icon(
            imageVector = Icons.Default.Apps,
            contentDescription = null,
            modifier = modifier.padding(6.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun EmptyDashboard(
    modifier: Modifier,
    hasProfiles: Boolean,
    onAdd: () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.widthIn(max = 300.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(DockShape)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, DockShape)
                    .background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (hasProfiles) Icons.Default.Search else Icons.Default.Apps,
                    contentDescription = null,
                    modifier = Modifier.size(31.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Box(
                    Modifier
                        .align(Alignment.CenterStart)
                        .width(4.dp)
                        .height(38.dp)
                        .background(MaterialTheme.colorScheme.secondary)
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = if (hasProfiles) "No matching slots" else "Dock is empty",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(5.dp))
            Text(
                text = if (hasProfiles) {
                    "Try another clone name or package."
                } else {
                    "Add your first isolated application."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!hasProfiles) {
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = onAdd,
                    shape = InnerShape,
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(7.dp))
                    Text("ADD APP", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddAppScreen(
    modifier: Modifier,
    apps: List<LaunchableApp>,
    onBack: () -> Unit,
    onAppSelected: (LaunchableApp) -> Unit
) {
    var search by rememberSaveable { mutableStateOf("") }
    val visible = apps.filter {
        it.label.contains(search, true) || it.packageName.contains(search, true)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        TopAppBar(
            title = {
                Column {
                    Text(
                        text = "Add application",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${apps.size} launchable apps",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        )

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .height(52.dp),
            placeholder = { Text("Search installed apps") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = if (search.isNotEmpty()) {
                {
                    IconButton(onClick = { search = "" }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear search")
                    }
                }
            } else {
                null
            },
            singleLine = true,
            shape = DockShape
        )

        if (visible.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.Search,
                        contentDescription = null,
                        modifier = Modifier.size(34.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    Text("No installed apps found", fontWeight = FontWeight.SemiBold)
                }
            }
        } else {
            Text(
                text = "AVAILABLE APPS",
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold
            )
            LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                items(visible, key = { it.packageName }) { app ->
                    InstalledAppRow(app = app, onClick = { onAppSelected(app) })
                }
            }
        }
    }
}

@Composable
private fun InstalledAppRow(app: LaunchableApp, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(InnerShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = app.icon.toBitmap(88, 88).asImageBitmap().let(::BitmapPainter),
                contentDescription = null,
                modifier = Modifier.size(37.dp)
            )
        }
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = app.label,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = app.packageName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(InnerShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.Add,
                contentDescription = "Choose ${app.label}",
                modifier = Modifier.size(19.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
    HorizontalDivider(
        modifier = Modifier.padding(start = 79.dp),
        color = MaterialTheme.colorScheme.outlineVariant
    )
}

@Composable
private fun CreateProfileDialog(
    app: LaunchableApp,
    existingNames: List<String>,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember(app.packageName) {
        mutableStateOf(ProfileNameFormatter.defaultName(app.label, existingNames))
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = DockShape,
        icon = { Icon(Icons.Default.Layers, contentDescription = null) },
        title = { Text("Create virtual slot") },
        text = {
            Column {
                Text(app.label, fontWeight = FontWeight.SemiBold)
                Text(
                    text = app.packageName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Clone name") },
                    singleLine = true,
                    shape = DockShape
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(InnerShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Tune,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Virtual user • Isolated app data",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name.trim().ifBlank { app.label }) }) {
                Text("Create")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun RenameDialog(
    profile: CloneProfile,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember(profile.id) { mutableStateOf(profile.displayName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = DockShape,
        title = { Text("Rename clone") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Clone name") },
                singleLine = true,
                shape = DockShape
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name.trim().ifBlank { profile.displayName }) }) {
                Text("Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun RemoveDialog(
    profile: CloneProfile,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = DockShape,
        title = { Text("Remove clone?") },
        text = {
            Text(
                "${profile.displayName} will be removed from this dock. The source application stays installed."
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Remove", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun RuntimeInfoDialog(
    darkMode: Boolean,
    onDarkModeChanged: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = DockShape,
        icon = { Icon(Icons.Default.Settings, contentDescription = null) },
        title = { Text("Settings") },
        text = {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(InnerShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.DarkMode,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Dark mode", fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "Use the low-light dock palette",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = darkMode, onCheckedChange = onDarkModeChanged)
                }

                Spacer(Modifier.height(18.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(16.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Info,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.tertiary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Guest runtime",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(Modifier.height(7.dp))
                Text(
                    text = "Each clone uses an independently installed container package so Android can show its own name in Recent Apps. Android asks for install permission once and confirmation for each container. Existing single-host clone data stays untouched and is not copied automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )
}

@Composable
private fun rememberLaunchableApps(context: Context): List<LaunchableApp> = remember {
    val packageManager = context.packageManager
    val apps = if (Build.VERSION.SDK_INT >= 33) {
        packageManager.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0))
    } else {
        @Suppress("DEPRECATION")
        packageManager.getInstalledApplications(0)
    }
    apps.mapNotNull { info ->
        packageManager.getLaunchIntentForPackage(info.packageName)?.let {
            LaunchableApp(
                label = info.loadLabel(packageManager).toString(),
                packageName = info.packageName,
                icon = info.loadIcon(packageManager)
            )
        }
    }.sortedBy { it.label.lowercase() }
}

private fun lastOpened(time: Long?): String = time?.let {
    "Opened " + DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(it))
} ?: "Never opened"
