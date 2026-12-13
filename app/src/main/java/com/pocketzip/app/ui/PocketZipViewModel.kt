package com.pocketzip.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pocketzip.app.util.Formatters
import com.pocketzip.app.zip.CompressionLevel
import com.pocketzip.app.zip.CompressionResult
import com.pocketzip.app.zip.ConflictPolicy
import com.pocketzip.app.zip.ExtractionResult
import com.pocketzip.app.zip.SafZipRepository
import com.pocketzip.app.zip.SelectedSource
import com.pocketzip.app.zip.ZipEntryInfo
import com.pocketzip.app.zip.ZipProgress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.CancellationException

enum class AppTab(val label: String) {
    UNZIP("Unzip"),
    ZIP("Create Zip")
}

data class UnzipUiState(
    val selectedZipUri: Uri? = null,
    val selectedZipName: String? = null,
    val selectedZipSizeBytes: Long = -1L,
    val isInspecting: Boolean = false,
    val entries: List<ZipEntryInfo> = emptyList(),
    val skippedUnsafeInPreview: Int = 0,
    val totalUncompressedBytes: Long = 0L,
    val destinationTreeUri: Uri? = null,
    val destinationFolderName: String? = null,
    val overwriteExisting: Boolean = false,
    val isExtracting: Boolean = false,
    val progress: ZipProgress? = null,
    val lastResult: ExtractionResult? = null,
    val errorMessage: String? = null
)

data class ZipUiState(
    val selectedSources: List<SelectedSource> = emptyList(),
    val isScanningFolder: Boolean = false,
    val outputFileName: String = Formatters.defaultZipFileName(),
    val compressionLevel: CompressionLevel = CompressionLevel.BALANCED,
    val isCompressing: Boolean = false,
    val progress: ZipProgress? = null,
    val createdZipUri: Uri? = null,
    val createdZipName: String? = null,
    val lastResult: CompressionResult? = null,
    val errorMessage: String? = null
)

data class PocketZipUiState(
    val activeTab: AppTab = AppTab.UNZIP,
    val unzip: UnzipUiState = UnzipUiState(),
    val zip: ZipUiState = ZipUiState()
)

class PocketZipViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = SafZipRepository(application)

    private val _uiState = MutableStateFlow(PocketZipUiState())
    val uiState: StateFlow<PocketZipUiState> = _uiState.asStateFlow()

    private var activeTaskJob: Job? = null

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun onZipFilePicked(uri: Uri) {
        val meta = repository.queryMetadata(uri)
        _uiState.update {
            it.copy(
                activeTab = AppTab.UNZIP,
                unzip = it.unzip.copy(
                    selectedZipUri = uri,
                    selectedZipName = meta.displayName,
                    selectedZipSizeBytes = meta.sizeBytes,
                    isInspecting = true,
                    entries = emptyList(),
                    skippedUnsafeInPreview = 0,
                    totalUncompressedBytes = 0L,
                    lastResult = null,
                    errorMessage = null
                )
            )
        }

        viewModelScope.launch(Dispatchers.IO) {
            runCatching { repository.inspectZip(uri) }
                .onSuccess { result ->
                    _uiState.update {
                        it.copy(
                            unzip = it.unzip.copy(
                                isInspecting = false,
                                entries = result.entries,
                                skippedUnsafeInPreview = result.skippedUnsafeCount,
                                totalUncompressedBytes = result.totalKnownUncompressedBytes,
                                errorMessage = if (result.entries.isEmpty()) {
                                    "Archive appears empty or contains no readable ZIP entries."
                                } else null
                            )
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            unzip = it.unzip.copy(
                                isInspecting = false,
                                errorMessage = error.message ?: "Failed to read ZIP archive."
                            )
                        )
                    }
                }
        }
    }

    fun onDestinationFolderPicked(treeUri: Uri) {
        val folderName = repository.getTreeDisplayName(treeUri)
        _uiState.update {
            it.copy(
                unzip = it.unzip.copy(
                    destinationTreeUri = treeUri,
                    destinationFolderName = folderName,
                    lastResult = null,
                    errorMessage = null
                )
            )
        }
    }

    fun setOverwriteExisting(overwrite: Boolean) {
        _uiState.update {
            it.copy(unzip = it.unzip.copy(overwriteExisting = overwrite))
        }
    }

    fun startExtraction() {
        val current = _uiState.value.unzip
        val zipUri = current.selectedZipUri ?: return
        val destUri = current.destinationTreeUri ?: return
        if (current.isExtracting) return

        val policy = if (current.overwriteExisting) ConflictPolicy.OVERWRITE else ConflictPolicy.RENAME

        activeTaskJob?.cancel()
        activeTaskJob = viewModelScope.launch(Dispatchers.IO) {
            _uiState.update {
                it.copy(
                    unzip = it.unzip.copy(
                        isExtracting = true,
                        progress = null,
                        lastResult = null,
                        errorMessage = null
                    )
                )
            }

            try {
                val result = repository.extractZip(
                    zipUri = zipUri,
                    destinationTreeUri = destUri,
                    conflictPolicy = policy,
                    onProgress = { progress ->
                        _uiState.update { it.copy(unzip = it.unzip.copy(progress = progress)) }
                    },
                    isCancelled = { !isActive }
                )
                _uiState.update {
                    it.copy(
                        unzip = it.unzip.copy(
                            isExtracting = false,
                            progress = null,
                            lastResult = result
                        )
                    )
                }
            } catch (_: CancellationException) {
                _uiState.update {
                    it.copy(
                        unzip = it.unzip.copy(
                            isExtracting = false,
                            progress = null,
                            errorMessage = "Extraction cancelled."
                        )
                    )
                }
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        unzip = it.unzip.copy(
                            isExtracting = false,
                            progress = null,
                            errorMessage = t.message ?: "Extraction failed."
                        )
                    )
                }
            }
        }
    }

    fun onFilesAdded(uris: List<Uri>, switchToZipTab: Boolean = false) {
        if (uris.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val newSources = repository.collectSourcesFromFileUris(uris)
            _uiState.update { state ->
                val existingIds = state.zip.selectedSources.mapTo(HashSet()) { it.id }
                val merged = state.zip.selectedSources + newSources.filter { it.id !in existingIds }
                state.copy(
                    activeTab = if (switchToZipTab) AppTab.ZIP else state.activeTab,
                    zip = state.zip.copy(
                        selectedSources = merged,
                        lastResult = null,
                        createdZipUri = null,
                        errorMessage = null
                    )
                )
            }
        }
    }

    fun onFolderAdded(treeUri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update {
                it.copy(zip = it.zip.copy(isScanningFolder = true, errorMessage = null))
            }
            runCatching { repository.collectSourcesFromFolder(treeUri) }
                .onSuccess { folderSources ->
                    _uiState.update { state ->
                        val existingIds = state.zip.selectedSources.mapTo(HashSet()) { it.id }
                        val merged = state.zip.selectedSources + folderSources.filter { it.id !in existingIds }
                        state.copy(
                            zip = state.zip.copy(
                                selectedSources = merged,
                                isScanningFolder = false,
                                lastResult = null,
                                createdZipUri = null,
                                errorMessage = if (folderSources.isEmpty()) "Selected folder is empty." else null
                            )
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            zip = it.zip.copy(
                                isScanningFolder = false,
                                errorMessage = error.message ?: "Failed to read folder."
                            )
                        )
                    }
                }
        }
    }

    fun removeSource(id: String) {
        _uiState.update { state ->
            state.copy(
                zip = state.zip.copy(
                    selectedSources = state.zip.selectedSources.filterNot { it.id == id },
                    lastResult = null,
                    createdZipUri = null
                )
            )
        }
    }

    fun clearSources() {
        _uiState.update { state ->
            state.copy(
                zip = state.zip.copy(
                    selectedSources = emptyList(),
                    lastResult = null,
                    createdZipUri = null,
                    errorMessage = null
                )
            )
        }
    }

    fun setOutputFileName(name: String) {
        _uiState.update { it.copy(zip = it.zip.copy(outputFileName = name)) }
    }

    fun setCompressionLevel(level: CompressionLevel) {
        _uiState.update { it.copy(zip = it.zip.copy(compressionLevel = level)) }
    }

    fun normalizedZipTargetName(): String {
        val trimmed = _uiState.value.zip.outputFileName.trim()
        val base = trimmed.ifEmpty { Formatters.defaultZipFileName() }
        return if (base.endsWith(".zip", ignoreCase = true)) base else "$base.zip"
    }

    fun createZipAt(destinationZipUri: Uri) {
        val current = _uiState.value.zip
        if (current.selectedSources.isEmpty() || current.isCompressing) return

        val outputMeta = repository.queryMetadata(destinationZipUri)

        activeTaskJob?.cancel()
        activeTaskJob = viewModelScope.launch(Dispatchers.IO) {
            _uiState.update {
                it.copy(
                    zip = it.zip.copy(
                        isCompressing = true,
                        progress = null,
                        lastResult = null,
                        createdZipUri = null,
                        errorMessage = null
                    )
                )
            }

            try {
                val result = repository.createZip(
                    sources = current.selectedSources,
                    destinationZipUri = destinationZipUri,
                    compressionLevel = current.compressionLevel,
                    onProgress = { progress ->
                        _uiState.update { it.copy(zip = it.zip.copy(progress = progress)) }
                    },
                    isCancelled = { !isActive }
                )
                _uiState.update {
                    it.copy(
                        zip = it.zip.copy(
                            isCompressing = false,
                            progress = null,
                            createdZipUri = destinationZipUri,
                            createdZipName = outputMeta.displayName,
                            lastResult = result
                        )
                    )
                }
            } catch (_: CancellationException) {
                _uiState.update {
                    it.copy(
                        zip = it.zip.copy(
                            isCompressing = false,
                            progress = null,
                            errorMessage = "Compression cancelled."
                        )
                    )
                }
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        zip = it.zip.copy(
                            isCompressing = false,
                            progress = null,
                            errorMessage = t.message ?: "Failed to create ZIP archive."
                        )
                    )
                }
            }
        }
    }

    fun cancelActiveTask() {
        activeTaskJob?.cancel()
        activeTaskJob = null
    }
}
