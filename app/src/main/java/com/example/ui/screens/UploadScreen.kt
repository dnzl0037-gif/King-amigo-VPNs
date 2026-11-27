package com.example.ui.screens

import android.provider.OpenableColumns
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
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.PlatformSettings
import com.example.data.model.UserProfile
import com.example.domain.ConfigDecoder
import com.example.domain.DecodeResult
import com.example.ui.components.DecodeResultCard
import com.example.ui.components.DropdownSelector
import com.example.ui.components.FormatBadge
import com.example.ui.components.formatBytes
import com.example.ui.viewmodel.UploadQueueItem

@Composable
fun UploadScreen(
    settings: PlatformSettings,
    userProfile: UserProfile?,
    queue: List<UploadQueueItem>,
    isUploading: Boolean,
    onAddFiles: (List<Triple<String, String?, ByteArray>>, String, String, String) -> Unit,
    onAddTextLinks: (String, String, String, String) -> Unit,
    onUpdateItem: (String, (UploadQueueItem) -> UploadQueueItem) -> Unit,
    onRemoveItem: (String) -> Unit,
    onClearQueue: () -> Unit,
    onSubmitQueue: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var modeIndex by remember { mutableIntStateOf(0) } // 0 = File, 1 = Text
    var defaultCountry by remember(settings.countries) {
        mutableStateOf(settings.countries.firstOrNull() ?: "Zimbabwe")
    }
    val availableProviders = settings.providersForCountry(defaultCountry)
    var defaultProvider by remember(defaultCountry, availableProviders) {
        mutableStateOf(availableProviders.firstOrNull() ?: "Econet")
    }
    var defaultDevice by remember(settings.supportedDevices) {
        mutableStateOf(settings.supportedDevices.firstOrNull() ?: "Android")
    }
    var pastedText by remember { mutableStateOf("") }
    var previewResults by remember { mutableStateOf<Map<String, DecodeResult>>(emptyMap()) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        val loaded = mutableListOf<Triple<String, String?, ByteArray>>()
        for (uri in uris) {
            try {
                var fileName = "config.bin"
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0 && cursor.moveToFirst()) {
                        fileName = cursor.getString(idx) ?: fileName
                    }
                }
                val mime = context.contentResolver.getType(uri)
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                if (bytes != null) {
                    loaded += Triple(fileName, mime, bytes)
                }
            } catch (e: Exception) {
                onShowMessage("Could not read file: ${e.localizedMessage}")
            }
        }
        if (loaded.isNotEmpty()) {
            onAddFiles(loaded, defaultCountry, defaultProvider, defaultDevice)
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 860.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Submit VPN Configurations",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "All public submissions enter Pending Approval. Original bytes and exact text links are preserved without alteration.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (userProfile?.suspended == true || userProfile?.uploadRestricted == true) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Text(
                            text = "Upload privileges are restricted on your account. Contact an administrator.",
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp)
                        )
                    }
                }
            }

            // Default market selectors
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Target Market & Defaults", style = MaterialTheme.typography.titleSmall)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            DropdownSelector(
                                label = "Country",
                                selected = defaultCountry,
                                options = settings.countries,
                                onSelected = { c ->
                                    defaultCountry = c
                                    defaultProvider = settings.providersForCountry(c).firstOrNull() ?: ""
                                },
                                modifier = Modifier.weight(1f)
                            )
                            DropdownSelector(
                                label = "Network",
                                selected = defaultProvider,
                                options = availableProviders,
                                onSelected = { defaultProvider = it },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        DropdownSelector(
                            label = "Device Compatibility",
                            selected = defaultDevice,
                            options = settings.supportedDevices,
                            onSelected = { defaultDevice = it }
                        )
                    }
                }
            }

            // Mode switch
            item {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = modeIndex == 0,
                        onClick = { modeIndex = 0 },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        modifier = Modifier.testTag("upload_mode_file")
                    ) {
                        Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Upload File(s)")
                    }
                    SegmentedButton(
                        selected = modeIndex == 1,
                        onClick = { modeIndex = 1 },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        modifier = Modifier.testTag("upload_mode_text")
                    ) {
                        Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Paste Link / Text")
                    }
                }
            }

            // Input area
            item {
                if (modeIndex == 0) {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudUpload,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(40.dp)
                            )
                            Text(
                                text = "Select one or more configuration files",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Max ${settings.maxUploadKb} KB per file. Supports .ovpn, .ehi, .hc, .npvt, .dark, .ssc, .v2, .ht, .nm, .tnl, Sandok, Renz, Prince & more.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = { filePicker.launch(arrayOf("*/*")) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("pick_files_button")
                            ) {
                                Text("Choose Files from Device")
                            }
                        }
                    }
                } else {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = pastedText,
                                onValueChange = { pastedText = it },
                                label = { Text("Paste VPN URI link(s) or text configuration") },
                                placeholder = { Text("vless://..., vmess://..., nm-vless://..., httptweak://..., v2box://locked=...") },
                                minLines = 4,
                                maxLines = 8,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("paste_config_input")
                            )
                            Text(
                                text = "Multiple URI links pasted on separate lines are automatically detected individually.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = {
                                    onAddTextLinks(pastedText, defaultCountry, defaultProvider, defaultDevice)
                                    pastedText = ""
                                },
                                enabled = pastedText.isNotBlank(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("detect_add_text_button")
                            ) {
                                Text("Detect & Add to Review Queue")
                            }
                        }
                    }
                }
            }

            // Review Queue
            if (queue.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Review Queue (${queue.size})",
                            style = MaterialTheme.typography.titleMedium
                        )
                        TextButton(onClick = onClearQueue, enabled = !isUploading) {
                            Text("Clear All")
                        }
                    }
                }

                items(queue, key = { it.localId }) { item ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FormatBadge(item.formatIdentifier, item.formatType)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "${formatBytes(item.fileSizeBytes)} • ${item.uploadState}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    IconButton(
                                        onClick = { onRemoveItem(item.localId) },
                                        enabled = !isUploading
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Remove item")
                                    }
                                }
                            }

                            Text(
                                text = item.detection.statusLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (item.detection.known) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary
                            )

                            if (item.isLikelyDuplicate) {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Default.Warning,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Likely duplicate detected (matching SHA-256 hash).",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = item.title,
                                onValueChange = { v -> onUpdateItem(item.localId) { it.copy(title = v) } },
                                label = { Text("Configuration Title (min 3 chars)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = item.description,
                                onValueChange = { v -> onUpdateItem(item.localId) { it.copy(description = v) } },
                                label = { Text("Description") },
                                maxLines = 3,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DropdownSelector(
                                    label = "VPN App",
                                    selected = item.vpnApp,
                                    options = settings.vpnApplications,
                                    onSelected = { v -> onUpdateItem(item.localId) { it.copy(vpnApp = v) } },
                                    modifier = Modifier.weight(1f)
                                )
                                DropdownSelector(
                                    label = "Protocol",
                                    selected = item.protocol,
                                    options = settings.protocols,
                                    onSelected = { v -> onUpdateItem(item.localId) { it.copy(protocol = v) } },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            OutlinedTextField(
                                value = item.instructions,
                                onValueChange = { v -> onUpdateItem(item.localId) { it.copy(instructions = v) } },
                                label = { Text("Optional Setup Instructions") },
                                maxLines = 3,
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedButton(
                                onClick = {
                                    val decoded = ConfigDecoder.inspect(
                                        identifier = item.formatIdentifier,
                                        formatType = item.formatType,
                                        rawText = item.rawText,
                                        rawBytes = item.rawBytes
                                    )
                                    previewResults = previewResults + (item.localId to decoded)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Terminal, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Preview Decode / Inspection")
                            }

                            previewResults[item.localId]?.let { res ->
                                DecodeResultCard(result = res)
                            }
                        }
                    }
                }

                item {
                    Button(
                        onClick = onSubmitQueue,
                        enabled = !isUploading && queue.any { it.uploadState != "SUCCESS" },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("submit_upload_queue_button")
                    ) {
                        if (isUploading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("Submitting for Approval...")
                        } else {
                            Text("Submit All for Approval")
                        }
                    }
                }
            }
        }
    }
}
