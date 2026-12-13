package com.pocketzip.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.core.content.IntentCompat
import com.pocketzip.app.ui.PocketZipScreen
import com.pocketzip.app.ui.PocketZipViewModel
import com.pocketzip.app.ui.theme.PocketZipTheme

class MainActivity : ComponentActivity() {

    private val viewModel: PocketZipViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            PocketZipTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                val zipFilePicker = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri ->
                    if (uri != null) {
                        viewModel.onZipFilePicked(uri)
                    }
                }

                val extractFolderPicker = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocumentTree()
                ) { uri ->
                    if (uri != null) {
                        viewModel.onDestinationFolderPicked(uri)
                    }
                }

                val filesToZipPicker = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenMultipleDocuments()
                ) { uris ->
                    if (uris.isNotEmpty()) {
                        viewModel.onFilesAdded(uris)
                    }
                }

                val folderToZipPicker = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocumentTree()
                ) { uri ->
                    if (uri != null) {
                        viewModel.onFolderAdded(uri)
                    }
                }

                val createZipPicker = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.CreateDocument("application/zip")
                ) { uri ->
                    if (uri != null) {
                        viewModel.createZipAt(uri)
                    }
                }

                PocketZipScreen(
                    state = uiState,
                    onSelectTab = viewModel::selectTab,
                    onPickZipFile = {
                        zipFilePicker.launch(
                            arrayOf(
                                "application/zip",
                                "application/x-zip-compressed",
                                "application/octet-stream"
                            )
                        )
                    },
                    onPickDestinationFolder = {
                        extractFolderPicker.launch(null)
                    },
                    onSetOverwriteExisting = viewModel::setOverwriteExisting,
                    onStartExtraction = viewModel::startExtraction,
                    onPickFilesToZip = {
                        filesToZipPicker.launch(arrayOf("*/*"))
                    },
                    onPickFolderToZip = {
                        folderToZipPicker.launch(null)
                    },
                    onRemoveSource = viewModel::removeSource,
                    onClearSources = viewModel::clearSources,
                    onChangeOutputFileName = viewModel::setOutputFileName,
                    onSelectCompressionLevel = viewModel::setCompressionLevel,
                    onSaveZipArchive = {
                        createZipPicker.launch(viewModel.normalizedZipTargetName())
                    },
                    onShareCreatedZip = ::shareZipFile,
                    onCancelOperation = viewModel::cancelActiveTask
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_VIEW -> {
                intent.data?.let { zipUri ->
                    viewModel.onZipFilePicked(zipUri)
                }
            }
            Intent.ACTION_SEND -> {
                val sharedUri = IntentCompat.getParcelableExtra(
                    intent,
                    Intent.EXTRA_STREAM,
                    Uri::class.java
                )
                if (sharedUri != null) {
                    viewModel.onFilesAdded(listOf(sharedUri), switchToZipTab = true)
                }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val sharedUris = IntentCompat.getParcelableArrayListExtra(
                    intent,
                    Intent.EXTRA_STREAM,
                    Uri::class.java
                )
                if (!sharedUris.isNullOrEmpty()) {
                    viewModel.onFilesAdded(sharedUris, switchToZipTab = true)
                }
            }
        }
    }

    private fun shareZipFile(uri: Uri) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/zip"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(shareIntent, "Share ZIP Archive"))
    }
}
