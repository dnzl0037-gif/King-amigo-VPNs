package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.PlatformSettings
import com.example.domain.ConfigDecoder
import com.example.domain.DecodeResult
import com.example.domain.DetectedFormatResult
import com.example.domain.FormatRegistry
import com.example.ui.components.FormatBadge

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfflineSetupScreen(
    onRetryFirebaseInit: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var rawInput by remember { mutableStateOf("") }
    var inspectOutput by remember { mutableStateOf<DecodeResult?>(null) }
    var detectedResult by remember { mutableStateOf<DetectedFormatResult?>(null) }

    val settings = remember { PlatformSettings() }
    val formats = remember { FormatRegistry.mergedRegistry(emptyList()) }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text("King Amigo VPNs", maxLines = 1) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                actions = {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.padding(end = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudOff,
                                contentDescription = "Offline Mode",
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Offline Mode",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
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
            Column(
                modifier = Modifier
                    .widthIn(max = 900.dp)
                    .fillMaxSize()
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .testTag("offline_firebase_notice")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Cloud Sign-In & Sync Not Configured in This Build",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "This APK was built without app/google-services.json, so Firebase Auth and Firestore are disabled. Add app/google-services.json or set GOOGLE_SERVICES_JSON_BASE64 in GitHub Repository Secrets and rebuild to unlock Cloud Sync. Offline inspection and format browsing remain available below.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        FilledTonalButton(
                            onClick = onRetryFirebaseInit,
                            modifier = Modifier.testTag("offline_retry_firebase_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Retry Cloud Initialization")
                        }
                    }
                }

                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    listOf("Config Inspector", "Format Registry (${formats.size})").forEachIndexed { idx, label ->
                        SegmentedButton(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = 2),
                            modifier = Modifier.testTag("offline_tab_$idx")
                        ) {
                            Text(label, maxLines = 1)
                        }
                    }
                }

                if (selectedTab == 0) {
                    val listState = rememberLazyListState()
                    val currentOutput = inspectOutput
                    LaunchedEffect(currentOutput) {
                        if (currentOutput != null) {
                            listState.animateScrollToItem(1)
                        }
                    }
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item {
                            Surface(
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        text = "Inspect VPN Config or URI Link",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Supports ${FormatRegistry.builtInExtensions.size} file extensions and ${FormatRegistry.builtInUriSchemes.size} URI schemes locally without network access.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    OutlinedTextField(
                                        value = rawInput,
                                        onValueChange = { rawInput = it },
                                        label = { Text("Paste vmess://, vless://, trojan://, .ovpn, WireGuard, or JSON") },
                                        minLines = 4,
                                        maxLines = 8,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("offline_inspector_input")
                                    )
                                    Button(
                                        onClick = {
                                            val detection = FormatRegistry.detectSingleText(rawInput)
                                            detectedResult = detection
                                            inspectOutput = ConfigDecoder.inspect(
                                                identifier = detection.identifier,
                                                formatType = detection.formatType,
                                                rawText = rawInput
                                            )
                                        },
                                        enabled = rawInput.isNotBlank(),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("offline_inspect_button")
                                    ) {
                                        Icon(Icons.Default.Search, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Detect & Decode Locally")
                                    }
                                }
                            }
                        }

                        val detection = detectedResult
                        val output = inspectOutput
                        if (detection != null && output != null) {
                            item {
                                Surface(
                                    shape = MaterialTheme.shapes.large,
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier.testTag("offline_result_card")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Shield,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = detection.statusLabel,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.weight(1f)
                                            )
                                            FormatBadge(
                                                identifier = detection.identifier,
                                                formatType = detection.formatType
                                            )
                                        }
                                        when (output) {
                                            is DecodeResult.Decoded -> {
                                                output.summaryPairs.forEach { (k, v) ->
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween
                                                    ) {
                                                        Text(
                                                            text = k,
                                                            style = MaterialTheme.typography.labelMedium,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                        Text(
                                                            text = v,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            fontWeight = FontWeight.Medium
                                                        )
                                                    }
                                                }
                                                if (output.redactedFields.isNotEmpty()) {
                                                    Text(
                                                        text = "Redacted secrets: ${output.redactedFields.joinToString(", ")}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.tertiary
                                                    )
                                                }
                                                Text(
                                                    text = output.notes,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            is DecodeResult.PasswordRequired -> {
                                                Text(output.reason, style = MaterialTheme.typography.bodySmall)
                                            }
                                            is DecodeResult.RecognizedUnavailable -> {
                                                Text(output.reason, style = MaterialTheme.typography.bodySmall)
                                            }
                                            is DecodeResult.UnknownFormat -> {
                                                Text(output.reason, style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    FormatsAndAppsScreen(
                        settings = settings,
                        formats = formats,
                        approvedConfigs = emptyList(),
                        onBrowseWithFilter = { selectedTab = 0 }
                    )
                }
            }
        }
    }
}
