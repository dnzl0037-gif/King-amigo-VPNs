package com.example.ui.screens

import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.data.model.ConfigurationPayload
import com.example.data.model.PlatformSettings
import com.example.data.model.SubmissionMode
import com.example.data.model.UiState
import com.example.data.model.VpnConfiguration
import com.example.domain.DecodeResult
import com.example.ui.components.ConfigCard
import com.example.ui.components.DecodeResultCard
import com.example.ui.components.DropdownSelector
import com.example.ui.components.FormatBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.formatBytes
import com.example.ui.components.formatTimestampShort

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfigurationDetailScreen(
    config: VpnConfiguration,
    payloadState: UiState<ConfigurationPayload>?,
    settings: PlatformSettings,
    relatedConfigs: List<VpnConfiguration>,
    onBack: () -> Unit,
    onLoadPayload: (String) -> Unit,
    onDecode: (VpnConfiguration, ConfigurationPayload) -> DecodeResult,
    onRecordDownload: (VpnConfiguration) -> Unit,
    onSubmitReport: (String, String, String, String) -> Unit,
    onShowMessage: (String) -> Unit,
    onSelectRelated: (VpnConfiguration) -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var decodeResult by remember(config.id) { mutableStateOf<DecodeResult?>(null) }
    var showReportDialog by remember { mutableStateOf(false) }

    LaunchedEffect(config.id) {
        onLoadPayload(config.id)
    }

    val payload = (payloadState as? UiState.Success)?.data

    // SAF CreateDocument launcher so exact original bytes/text are saved without broad storage permissions
    val saveDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null && payload != null) {
            try {
                val bytesToWrite: ByteArray = when {
                    payload.rawBytesBase64 != null -> Base64.decode(payload.rawBytesBase64, Base64.DEFAULT)
                    payload.rawText != null -> payload.rawText.toByteArray(Charsets.UTF_8)
                    else -> ByteArray(0)
                }
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(bytesToWrite)
                }
                onRecordDownload(config)
                onShowMessage("Saved original file (${formatBytes(bytesToWrite.size.toLong())}).")
            } catch (e: Exception) {
                onShowMessage("Save failed: ${e.localizedMessage}")
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Configuration Details", maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showReportDialog = true },
                        modifier = Modifier.testTag("report_config_button")
                    ) {
                        Icon(Icons.Default.Flag, contentDescription = "Report configuration")
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 860.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header card
                item {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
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
                                FormatBadge(config.formatIdentifier, config.formatTypeEnum())
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (config.verified) {
                                        Icon(
                                            imageVector = Icons.Default.Verified,
                                            contentDescription = "Verified",
                                            tint = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    StatusPill(config.statusEnum())
                                }
                            }

                            Text(
                                text = config.title,
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (config.description.isNotBlank()) {
                                Text(
                                    text = config.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            DetailRow("Application", config.vpnApp)
                            DetailRow("Protocol", config.protocol)
                            DetailRow("Format Type", "${config.formatTypeEnum().label} (${config.formatIdentifier})")
                            DetailRow("Country & Network", "${config.country} — ${config.networkProvider}")
                            DetailRow("Device Compatibility", config.deviceCompatibility)
                            DetailRow("Size", formatBytes(config.fileSizeBytes))
                            DetailRow("Uploaded By", config.uploaderName)
                            DetailRow("Uploaded / Updated", "${formatTimestampShort(config.createdAt)} / ${formatTimestampShort(config.updatedAt)}")
                            DetailRow("Downloads", config.downloadCount.toString())
                        }
                    }
                }

                // Instructions
                if (!config.instructions.isNullOrBlank()) {
                    item {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Setup Instructions",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = config.instructions,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                // Download / Copy / Decode Actions
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        when (payloadState) {
                            null, is UiState.Loading -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                    Text("Loading configuration payload...")
                                }
                            }

                            is UiState.Error -> {
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = MaterialTheme.shapes.medium
                                ) {
                                    Text(
                                        text = payloadState.message,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp)
                                    )
                                }
                            }

                            is UiState.Success -> {
                                val loadedPayload = payloadState.data
                                if (!settings.publicDownloadsEnabled) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        shape = MaterialTheme.shapes.medium
                                    ) {
                                        Text(
                                            text = "Public downloads are currently paused by an administrator.",
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp)
                                        )
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        val downloadFilename = config.originalFileName?.takeIf { it.isNotBlank() }
                                            ?: "${config.title.replace(Regex("[^a-zA-Z0-9._-]"), "_")}.txt"

                                        Button(
                                            onClick = { saveDocumentLauncher.launch(downloadFilename) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("download_original_button")
                                        ) {
                                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                if (config.modeEnum() == SubmissionMode.FILE) "Download File"
                                                else "Save .txt"
                                            )
                                        }

                                        val rawText = loadedPayload.rawText
                                        if (!rawText.isNullOrBlank()) {
                                            OutlinedButton(
                                                onClick = {
                                                    clipboard.setText(AnnotatedString(rawText))
                                                    onRecordDownload(config)
                                                    onShowMessage("Exact configuration text copied to clipboard.")
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                                    .testTag("copy_config_button")
                                            ) {
                                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Copy Link")
                                            }
                                        }
                                    }
                                }

                                OutlinedButton(
                                    onClick = { decodeResult = onDecode(config, loadedPayload) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("decode_inspect_button")
                                ) {
                                    Icon(Icons.Default.Terminal, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Decode / Inspect Configuration")
                                }

                                decodeResult?.let { result ->
                                    DecodeResultCard(result = result)
                                }
                            }
                        }
                    }
                }

                // Related Configurations
                if (relatedConfigs.isNotEmpty()) {
                    item {
                        Text(
                            text = "Related Configurations",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    items(relatedConfigs, key = { it.id }) { rel ->
                        ConfigCard(config = rel, onClick = { onSelectRelated(rel) })
                    }
                }
            }
        }
    }

    if (showReportDialog) {
        ReportDialog(
            configTitle = config.title,
            onDismiss = { showReportDialog = false },
            onSubmit = { reason, details ->
                onSubmitReport(config.id, config.title, reason, details)
                showReportDialog = false
            }
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.4f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.6f)
        )
    }
}

@Composable
private fun ReportDialog(
    configTitle: String,
    onDismiss: () -> Unit,
    onSubmit: (String, String) -> Unit
) {
    val reasons = listOf(
        "Broken / Non-working File",
        "Incorrect Metadata",
        "Malicious Content",
        "Spam / Duplicate",
        "Copyright Concern",
        "Other"
    )
    var selectedReason by remember { mutableStateOf(reasons.first()) }
    var details by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Report Configuration") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Reporting: $configTitle",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                DropdownSelector(
                    label = "Reason",
                    selected = selectedReason,
                    options = reasons,
                    onSelected = { selectedReason = it }
                )
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it },
                    label = { Text("Additional details") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSubmit(selectedReason, details) }) {
                Text("Submit Report")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
