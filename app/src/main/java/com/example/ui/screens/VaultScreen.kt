package com.example.ui.screens

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.MiniApp
import com.example.data.VaultItem
import com.example.data.VaultMediaType
import com.example.ui.SecretClockUiState
import com.example.ui.SecretClockViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultScreen(
    uiState: SecretClockUiState,
    viewModel: SecretClockViewModel,
    onLockToClock: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var activeViewerItem by remember { mutableStateOf<VaultItem?>(null) }
    var activeMiniApp by remember { mutableStateOf<MiniApp?>(null) }
    var showAddSiteDialog by remember { mutableStateOf(false) }
    var showSecurityDialog by remember { mutableStateOf(false) }
    var pendingSafExportItem by remember { mutableStateOf<VaultItem?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importMedia(uris, VaultMediaType.PHOTO)
        }
    }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importMedia(uris, VaultMediaType.VIDEO)
        }
    }

    val safExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { destUri ->
        val item = pendingSafExportItem
        pendingSafExportItem = null
        if (item != null && destUri != null) {
            viewModel.exportToSafUri(item, destUri)
        }
    }

    fun triggerExport(item: VaultItem) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            viewModel.exportToGallery(item)
        } else {
            pendingSafExportItem = item
            safExportLauncher.launch(viewModel.storageRepository.sanitizeExportName(item))
        }
    }

    BackHandler(enabled = activeViewerItem == null && activeMiniApp == null) {
        onLockToClock()
    }

    if (activeMiniApp != null) {
        MiniAppBrowserScreen(
            miniApp = activeMiniApp!!,
            onShowMessage = { viewModel.notifyMessage(it) },
            onClose = { activeMiniApp = null }
        )
        return
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "Private Vault",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = if (uiState.isClockDisguised) "Disguised as Clock" else "Disguise Inactive",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    actions = {
                        IconButton(
                            onClick = { showSecurityDialog = true },
                            modifier = Modifier.testTag("vault_security_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Security,
                                contentDescription = "Vault security settings"
                            )
                        }
                        IconButton(
                            onClick = onLockToClock,
                            modifier = Modifier.testTag("vault_lock_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = "Lock vault",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                )
            },
            floatingActionButton = {
                FloatingActionButton(
                    onClick = {
                        when (selectedTab) {
                            0 -> photoPickerLauncher.launch(arrayOf("image/*"))
                            1 -> videoPickerLauncher.launch(arrayOf("video/*"))
                            else -> showAddSiteDialog = true
                        }
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("vault_add_fab")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = when (selectedTab) {
                            0 -> "Import photos"
                            1 -> "Import videos"
                            else -> "Add website"
                        }
                    )
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                PrimaryTabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.background
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Photos") },
                        icon = { Icon(Icons.Outlined.PhotoLibrary, contentDescription = null) },
                        modifier = Modifier.testTag("tab_photos")
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Videos") },
                        icon = { Icon(Icons.Outlined.VideoLibrary, contentDescription = null) },
                        modifier = Modifier.testTag("tab_videos")
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text("Mini Apps") },
                        icon = { Icon(Icons.Outlined.Apps, contentDescription = null) },
                        modifier = Modifier.testTag("tab_mini_apps")
                    )
                }

                if (uiState.isBusy) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                when (selectedTab) {
                    0 -> {
                        val photos = remember(uiState.vaultItems) {
                            uiState.vaultItems.filter { it.mediaType == VaultMediaType.PHOTO }
                        }
                        MediaGridContent(
                            items = photos,
                            emptyTitle = "No Hidden Photos",
                            emptySubtitle = "Tap + to import photos into private obfuscated storage.",
                            isVideo = false,
                            viewModel = viewModel,
                            onItemClick = { activeViewerItem = it }
                        )
                    }
                    1 -> {
                        val videos = remember(uiState.vaultItems) {
                            uiState.vaultItems.filter { it.mediaType == VaultMediaType.VIDEO }
                        }
                        MediaGridContent(
                            items = videos,
                            emptyTitle = "No Hidden Videos",
                            emptySubtitle = "Tap + to import videos privately. They will never appear in Gallery.",
                            isVideo = true,
                            viewModel = viewModel,
                            onItemClick = { activeViewerItem = it }
                        )
                    }
                    2 -> {
                        MiniAppsGridContent(
                            miniApps = uiState.miniApps,
                            onOpenApp = { activeMiniApp = it },
                            onDeleteCustom = { viewModel.removeCustomMiniApp(it.id) }
                        )
                    }
                }
            }
        }

        val viewerItem = activeViewerItem
        if (viewerItem != null) {
            val file = viewModel.getVaultFile(viewerItem)
            if (viewerItem.mediaType == VaultMediaType.PHOTO) {
                PhotoViewerOverlay(
                    item = viewerItem,
                    file = file,
                    onExport = { triggerExport(it) },
                    onDelete = { viewModel.deleteVaultItem(it) },
                    onDismiss = { activeViewerItem = null }
                )
            } else {
                VideoPlayerOverlay(
                    item = viewerItem,
                    file = file,
                    onExport = { triggerExport(it) },
                    onDelete = { viewModel.deleteVaultItem(it) },
                    onDismiss = { activeViewerItem = null }
                )
            }
        }
    }

    if (showAddSiteDialog) {
        AddMiniAppDialog(
            onDismiss = { showAddSiteDialog = false },
            onAdd = { name, url ->
                viewModel.addCustomMiniApp(name, url)
                showAddSiteDialog = false
            }
        )
    }

    if (showSecurityDialog) {
        AlertDialog(
            onDismissRequest = { showSecurityDialog = false },
            title = { Text("Vault & Disguise") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text("Clock Icon Disguise", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Shows \"Clock\" in your launcher instead of \"Secret Clock\".",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = uiState.isClockDisguised,
                            onCheckedChange = { viewModel.toggleDisguise(it) },
                            modifier = Modifier.testTag("disguise_switch")
                        )
                    }
                    Text(
                        text = "Imported photos and videos are stored inside private app storage without media file extensions and hidden with .nomedia.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showSecurityDialog = false }) {
                    Text("Done")
                }
            }
        )
    }
}

@Composable
private fun MediaGridContent(
    items: List<VaultItem>,
    emptyTitle: String,
    emptySubtitle: String,
    isVideo: Boolean,
    viewModel: SecretClockViewModel,
    onItemClick: (VaultItem) -> Unit
) {
    if (items.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = CircleShape,
                    modifier = Modifier.size(72.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isVideo) Icons.Outlined.VideoLibrary else Icons.Outlined.PhotoLibrary,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = emptyTitle,
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = emptySubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    val context = LocalContext.current
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 112.dp),
        contentPadding = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(items, key = { it.id }) { item ->
            val modelFile = if (item.mediaType == VaultMediaType.PHOTO) {
                viewModel.getVaultFile(item)
            } else {
                viewModel.getThumbFile(item)
            }

            Box(
                modifier = Modifier
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .clickable { onItemClick(item) }
                    .testTag("vault_media_${item.id}")
            ) {
                if (modelFile != null && modelFile.exists()) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(modelFile)
                            .crossfade(true)
                            .build(),
                        contentDescription = item.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.surfaceContainer,
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.VideoLibrary,
                            contentDescription = item.displayName,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (item.mediaType == VaultMediaType.VIDEO) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.58f),
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.PlayArrow,
                                contentDescription = "Play video",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    if (item.durationMs > 0L) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.68f),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(6.dp)
                        ) {
                            Text(
                                text = formatDuration(item.durationMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniAppsGridContent(
    miniApps: List<MiniApp>,
    onOpenApp: (MiniApp) -> Unit,
    onDeleteCustom: (MiniApp) -> Unit
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 156.dp),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(miniApps, key = { it.id }) { app ->
            val accent = Color(app.accentHex)
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onOpenApp(app) }
                    .testTag("mini_app_${app.id}")
            ) {
                Box(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                    if (!app.isBuiltIn) {
                        IconButton(
                            onClick = { onDeleteCustom(app) },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Remove ${app.name}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                    ) {
                        Surface(
                            color = accent.copy(alpha = 0.18f),
                            shape = CircleShape,
                            modifier = Modifier.size(52.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = app.name.take(1).uppercase(),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = accent,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = app.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = app.url.removePrefix("https://").removePrefix("http://").substringBefore("/"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AddMiniAppDialog(
    onDismiss: () -> Unit,
    onAdd: (name: String, url: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Private Website") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        errorText = null
                    },
                    label = { Text("Name") },
                    placeholder = { Text("e.g. Wikipedia") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("mini_app_name_input")
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = {
                        url = it
                        errorText = null
                    },
                    label = { Text("Website URL") },
                    placeholder = { Text("https://example.com") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("mini_app_url_input")
                )
                if (errorText != null) {
                    Text(
                        text = errorText!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (name.isBlank() || url.isBlank() || !url.contains('.')) {
                        errorText = "Enter a valid website name and URL"
                    } else {
                        onAdd(name, url)
                    }
                },
                modifier = Modifier.testTag("confirm_add_mini_app")
            ) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
