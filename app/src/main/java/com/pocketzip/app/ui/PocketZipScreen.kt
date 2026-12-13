package com.pocketzip.app.ui

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pocketzip.app.BuildConfig
import com.pocketzip.app.util.Formatters
import com.pocketzip.app.zip.CompressionLevel
import com.pocketzip.app.zip.ZipProgress

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PocketZipScreen(
    state: PocketZipUiState,
    onSelectTab: (AppTab) -> Unit,
    onPickZipFile: () -> Unit,
    onPickDestinationFolder: () -> Unit,
    onSetOverwriteExisting: (Boolean) -> Unit,
    onStartExtraction: () -> Unit,
    onPickFilesToZip: () -> Unit,
    onPickFolderToZip: () -> Unit,
    onRemoveSource: (String) -> Unit,
    onClearSources: () -> Unit,
    onChangeOutputFileName: (String) -> Unit,
    onSelectCompressionLevel: (CompressionLevel) -> Unit,
    onSaveZipArchive: () -> Unit,
    onShareCreatedZip: (Uri) -> Unit,
    onCancelOperation: () -> Unit
) {
    var showAboutDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.FolderZip,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "PocketZip",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showAboutDialog = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = "About PocketZip"
                        )
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = state.activeTab == AppTab.UNZIP,
                    onClick = { onSelectTab(AppTab.UNZIP) },
                    icon = { Icon(Icons.Rounded.Unarchive, contentDescription = null) },
                    label = { Text(AppTab.UNZIP.label) }
                )
                NavigationBarItem(
                    selected = state.activeTab == AppTab.ZIP,
                    onClick = { onSelectTab(AppTab.ZIP) },
                    icon = { Icon(Icons.Rounded.Archive, contentDescription = null) },
                    label = { Text(AppTab.ZIP.label) }
                )
            }
        }
    ) { innerPadding ->
        when (state.activeTab) {
            AppTab.UNZIP -> UnzipTabContent(
                state = state.unzip,
                modifier = Modifier.padding(innerPadding),
                onPickZipFile = onPickZipFile,
                onPickDestinationFolder = onPickDestinationFolder,
                onSetOverwriteExisting = onSetOverwriteExisting,
                onStartExtraction = onStartExtraction,
                onCancelOperation = onCancelOperation
            )

            AppTab.ZIP -> CreateZipTabContent(
                state = state.zip,
                modifier = Modifier.padding(innerPadding),
                onPickFilesToZip = onPickFilesToZip,
                onPickFolderToZip = onPickFolderToZip,
                onRemoveSource = onRemoveSource,
                onClearSources = onClearSources,
                onChangeOutputFileName = onChangeOutputFileName,
                onSelectCompressionLevel = onSelectCompressionLevel,
                onSaveZipArchive = onSaveZipArchive,
                onShareCreatedZip = onShareCreatedZip,
                onCancelOperation = onCancelOperation
            )
        }
    }

    if (showAboutDialog) {
        AboutDialog(onDismiss = { showAboutDialog = false })
    }
}

@Composable
private fun UnzipTabContent(
    state: UnzipUiState,
    modifier: Modifier = Modifier,
    onPickZipFile: () -> Unit,
    onPickDestinationFolder: () -> Unit,
    onSetOverwriteExisting: (Boolean) -> Unit,
    onStartExtraction: () -> Unit,
    onCancelOperation: () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Step 1: Select ZIP file
        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "1. Select ZIP Archive",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                if (state.selectedZipName != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.FolderZip,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.selectedZipName,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val sizeLabel = if (state.selectedZipSizeBytes >= 0) {
                                Formatters.formatBytes(state.selectedZipSizeBytes)
                            } else {
                                "Unknown size"
                            }
                            Text(
                                text = "$sizeLabel • ${state.entries.size} entries",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    Text(
                        text = "Choose a .zip file from your device storage using Android's secure file picker.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                FilledTonalButton(
                    onClick = onPickZipFile,
                    enabled = !state.isExtracting,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (state.selectedZipName == null) "Choose ZIP File" else "Change ZIP File")
                }
            }
        }

        // Archive Preview
        if (state.isInspecting) {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Reading archive contents...", style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        } else if (state.entries.isNotEmpty()) {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Archive Contents (${state.entries.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (state.totalUncompressedBytes > 0L) {
                            Text(
                                text = Formatters.formatBytes(state.totalUncompressedBytes),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    if (state.skippedUnsafeInPreview > 0) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${state.skippedUnsafeInPreview} unsafe path entry(s) blocked",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }

                    HorizontalDivider()

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 180.dp),
                        contentPadding = PaddingValues(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(state.entries) { entry ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (entry.isDirectory) Icons.Rounded.Folder else Icons.Rounded.InsertDriveFile,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = if (entry.isDirectory) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = entry.path,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!entry.isDirectory && entry.sizeBytes >= 0L) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = Formatters.formatBytes(entry.sizeBytes),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Step 2: Destination folder & conflict option
        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "2. Destination Folder",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = state.destinationFolderName ?: "No folder selected yet",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (state.destinationFolderName != null) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
                FilledTonalButton(
                    onClick = onPickDestinationFolder,
                    enabled = !state.isExtracting,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.CreateNewFolder, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (state.destinationFolderName == null) "Choose Destination Folder" else "Change Folder")
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Overwrite existing files",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = if (state.overwriteExisting) {
                                "Replaces files with matching names"
                            } else {
                                "Safely renames conflicts (e.g. file (1).txt)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = state.overwriteExisting,
                        onCheckedChange = onSetOverwriteExisting,
                        enabled = !state.isExtracting
                    )
                }
            }
        }

        // Progress card
        AnimatedVisibility(visible = state.isExtracting && state.progress != null) {
            state.progress?.let { progress ->
                OperationProgressCard(
                    title = "Extracting files...",
                    progress = progress,
                    onCancel = onCancelOperation
                )
            }
        }

        // Extract Button
        Button(
            onClick = onStartExtraction,
            enabled = state.selectedZipUri != null &&
                state.destinationTreeUri != null &&
                state.entries.isNotEmpty() &&
                !state.isExtracting &&
                !state.isInspecting,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            Icon(Icons.Rounded.Unarchive, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Extract Archive")
        }

        // Result / Error banners
        state.lastResult?.let { result ->
            val unsafeNote = if (result.skippedUnsafeEntries > 0) {
                " (${result.skippedUnsafeEntries} unsafe skipped)"
            } else ""
            StatusBanner(
                isError = false,
                title = "Extraction Complete",
                message = "Extracted ${result.extractedFiles} file(s) and ${result.createdDirectories} folder(s) (${Formatters.formatBytes(result.totalBytesExtracted)})$unsafeNote."
            )
        }

        state.errorMessage?.let { error ->
            StatusBanner(
                isError = true,
                title = "Notice",
                message = error
            )
        }
    }
}

@Composable
private fun CreateZipTabContent(
    state: ZipUiState,
    modifier: Modifier = Modifier,
    onPickFilesToZip: () -> Unit,
    onPickFolderToZip: () -> Unit,
    onRemoveSource: (String) -> Unit,
    onClearSources: () -> Unit,
    onChangeOutputFileName: (String) -> Unit,
    onSelectCompressionLevel: (CompressionLevel) -> Unit,
    onSaveZipArchive: () -> Unit,
    onShareCreatedZip: (Uri) -> Unit,
    onCancelOperation: () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Step 1: Pick files or folder
        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "1. Choose Files or Folder",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (state.selectedSources.isNotEmpty() && !state.isCompressing) {
                        TextButton(onClick = onClearSources) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Clear")
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalButton(
                        onClick = onPickFilesToZip,
                        enabled = !state.isCompressing && !state.isScanningFolder,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Files")
                    }
                    FilledTonalButton(
                        onClick = onPickFolderToZip,
                        enabled = !state.isCompressing && !state.isScanningFolder,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.CreateNewFolder, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Folder")
                    }
                }

                if (state.isScanningFolder) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(
                        text = "Scanning folder contents...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (state.selectedSources.isNotEmpty()) {
                    val totalSize = state.selectedSources.sumOf { it.sizeBytes }
                    Text(
                        text = "${state.selectedSources.size} item(s) selected • ${Formatters.formatBytes(totalSize)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    HorizontalDivider()

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 190.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(state.selectedSources, key = { it.id }) { item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (item.isDirectory) Icons.Rounded.Folder else Icons.Rounded.InsertDriveFile,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.relativePath,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (!item.isDirectory) {
                                        Text(
                                            text = Formatters.formatBytes(item.sizeBytes),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onRemoveSource(item.id) },
                                    enabled = !state.isCompressing
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Remove",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                } else if (!state.isScanningFolder) {
                    Text(
                        text = "Select normal files (photos, PDFs, documents, APKs) or an entire folder to pack into a .zip archive.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Step 2: Archive Name & Compression Level
        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "2. ZIP Settings",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )

                OutlinedTextField(
                    value = state.outputFileName,
                    onValueChange = onChangeOutputFileName,
                    label = { Text("Archive file name") },
                    singleLine = true,
                    enabled = !state.isCompressing,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Compression Level",
                    style = MaterialTheme.typography.labelLarge
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CompressionLevel.entries.forEach { level ->
                        FilterChip(
                            selected = state.compressionLevel == level,
                            onClick = { onSelectCompressionLevel(level) },
                            enabled = !state.isCompressing,
                            label = { Text(level.label) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Text(
                    text = state.compressionLevel.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Progress card
        AnimatedVisibility(visible = state.isCompressing && state.progress != null) {
            state.progress?.let { progress ->
                OperationProgressCard(
                    title = "Creating ZIP archive...",
                    progress = progress,
                    onCancel = onCancelOperation
                )
            }
        }

        // Create ZIP button
        Button(
            onClick = onSaveZipArchive,
            enabled = state.selectedSources.isNotEmpty() && !state.isCompressing && !state.isScanningFolder,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            Icon(Icons.Rounded.Archive, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Create & Save ZIP")
        }

        // Result / Share banner
        state.lastResult?.let { result ->
            ElevatedCard(
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "ZIP Created: ${state.createdZipName ?: "archive.zip"}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Text(
                        text = "Packed ${result.archivedFiles} file(s) (${Formatters.formatBytes(result.totalInputBytes)} input).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    state.createdZipUri?.let { uri ->
                        OutlinedButton(onClick = { onShareCreatedZip(uri) }) {
                            Icon(Icons.Rounded.Share, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share ZIP")
                        }
                    }
                }
            }
        }

        state.errorMessage?.let { error ->
            StatusBanner(
                isError = true,
                title = "Notice",
                message = error
            )
        }
    }
}

@Composable
private fun OperationProgressCard(
    title: String,
    progress: ZipProgress,
    onCancel: () -> Unit
) {
    val fraction = if (progress.totalItems > 0) {
        (progress.processedItems.toFloat() / progress.totalItems.toFloat()).coerceIn(0f, 1f)
    } else 0f

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${progress.processedItems}/${progress.totalItems}",
                    style = MaterialTheme.typography.labelMedium
                )
            }
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = progress.currentItemName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onCancel) {
                    Text("Cancel")
                }
            }
        }
    }
}

@Composable
private fun StatusBanner(
    isError: Boolean,
    title: String,
    message: String
) {
    val containerColor = if (isError) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val contentColor = if (isError) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }

    ElevatedCard(
        colors = CardDefaults.elevatedCardColors(containerColor = containerColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = if (isError) Icons.Rounded.ErrorOutline else Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = contentColor
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor
                )
            }
        }
    }
}

@Composable
private fun AboutDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Security,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("PocketZip v${BuildConfig.VERSION_NAME}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Open-source Android ZIP & Unzip utility licensed under the MIT License.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "• Uses Android Storage Access Framework (SAF)\n" +
                        "• Zero broad storage permissions\n" +
                        "• 100% offline, no ads or analytics\n" +
                        "• Built-in Zip-Slip path traversal protection",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
