package com.example.ui.screens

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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.example.data.model.AdminRole
import com.example.data.model.ConfigStatus
import com.example.data.model.DownloadEvent
import com.example.data.model.FormatRegistryEntry
import com.example.data.model.PlatformSettings
import com.example.data.model.UiState
import com.example.data.model.UserNotification
import com.example.data.model.UserProfile
import com.example.data.model.VpnConfiguration
import com.example.domain.ConfigDecoder
import com.example.domain.DecodeResult
import com.example.domain.FormatRegistry
import com.example.ui.components.ConfigCard
import com.example.ui.components.DecodeResultCard
import com.example.ui.components.EmptyStateView
import com.example.ui.components.formatTimestampShort

@Composable
fun AccountAndHubScreen(
    userProfile: UserProfile?,
    currentUserEmail: String,
    adminRole: AdminRole?,
    settings: PlatformSettings,
    customFormats: List<FormatRegistryEntry>,
    myConfigsState: UiState<List<VpnConfiguration>>,
    notifications: List<UserNotification>,
    downloads: List<DownloadEvent>,
    onOpenConfig: (VpnConfiguration) -> Unit,
    onEditPending: (VpnConfiguration, String, String, String) -> Unit,
    onDeleteMyConfig: (String) -> Unit,
    onMarkNotificationRead: (String) -> Unit,
    onUpdateDisplayName: (String) -> Unit,
    onOpenAdminPortal: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(0) } // 0: Account, 1: Inspector, 2: About & Contact
    var editingConfig by remember { mutableStateOf<VpnConfiguration?>(null) }
    var inspectText by remember { mutableStateOf("") }
    var inspectResult by remember { mutableStateOf<DecodeResult?>(null) }
    var editingProfileName by remember { mutableStateOf(false) }

    val inspectFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@rememberLauncherForActivityResult
            val name = uri.lastPathSegment ?: "file"
            val detected = FormatRegistry.detectFromFile(name, bytes, customFormats)
            inspectResult = ConfigDecoder.inspect(
                identifier = detected.identifier,
                formatType = detected.formatType,
                rawText = if (detected.identifier in setOf(".ovpn", ".conf", ".json", ".txt")) bytes.toString(Charsets.UTF_8) else null,
                rawBytes = bytes
            )
        }
    }

    val myConfigs = (myConfigsState as? UiState.Success)?.data.orEmpty()

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 860.dp)
                .fillMaxSize()
        ) {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                listOf("My Account", "Inspector", "About & Contact").forEachIndexed { idx, label ->
                    SegmentedButton(
                        selected = tab == idx,
                        onClick = { tab = idx },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = 3)
                    ) {
                        Text(label, maxLines = 1)
                    }
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when (tab) {
                    0 -> {
                        // Profile Card + Admin Button
                        item {
                            Surface(
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = userProfile?.displayName ?: "Authenticated User",
                                                style = MaterialTheme.typography.titleLarge
                                            )
                                            Text(
                                                text = currentUserEmail,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(onClick = { editingProfileName = true }) {
                                            Icon(Icons.Default.Edit, contentDescription = "Edit display name")
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = onOpenAdminPortal,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.secondary,
                                                contentColor = MaterialTheme.colorScheme.onSecondary
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("hub_admin_portal_button")
                                        ) {
                                            Icon(Icons.Default.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(if (adminRole != null) "Admin (${adminRole.role})" else "Admin Login")
                                        }
                                        OutlinedButton(
                                            onClick = onSignOut,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Sign Out")
                                        }
                                    }
                                }
                            }
                        }

                        // Notifications
                        item {
                            Text(
                                text = "Notifications (${notifications.count { !it.read }} unread)",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        if (notifications.isEmpty()) {
                            item {
                                Text(
                                    text = "No notifications yet.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            items(notifications.take(10), key = { it.id }) { notif ->
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = if (notif.read) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(notif.title, style = MaterialTheme.typography.titleSmall)
                                            Text(notif.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        if (!notif.read) {
                                            TextButton(onClick = { onMarkNotificationRead(notif.id) }) {
                                                Text("Mark Read")
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // My Submissions
                        item {
                            Text(
                                text = "My Submissions (${myConfigs.size})",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        if (myConfigs.isEmpty()) {
                            item {
                                EmptyStateView(
                                    title = "No submissions yet",
                                    subtitle = "Configurations you upload will appear here with real-time moderation status.",
                                    icon = Icons.Default.Notifications
                                )
                            }
                        } else {
                            items(myConfigs, key = { it.id }) { cfg ->
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    ConfigCard(
                                        config = cfg,
                                        onClick = { onOpenConfig(cfg) },
                                        showStatusPill = true
                                    )
                                    if (!cfg.moderationNote.isNullOrBlank()) {
                                        Text(
                                            text = "Moderator note: ${cfg.moderationNote}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.padding(horizontal = 8.dp)
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        if (cfg.statusEnum() in setOf(ConfigStatus.PENDING, ConfigStatus.CHANGES_REQUESTED)) {
                                            TextButton(onClick = { editingConfig = cfg }) {
                                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Edit")
                                            }
                                        }
                                        TextButton(onClick = { onDeleteMyConfig(cfg.id) }) {
                                            Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Delete", color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }

                        // Download History
                        item {
                            Text(
                                text = "Download History (${downloads.size})",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        items(downloads.take(15), key = { it.id }) { dl ->
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(dl.configTitle, style = MaterialTheme.typography.titleSmall)
                                        Text(dl.formatIdentifier, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                    Text(
                                        text = formatTimestampShort(dl.createdAt),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    1 -> {
                        // Standalone Decode / Inspect Tool
                        item {
                            Surface(
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text("Local Configuration Inspector", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "Inspect OpenVPN (.ovpn), WireGuard (.conf), Xray JSON, vmess://, vless://, trojan://, ZIP archives, or check proprietary formats honestly without altering files or leaking secrets.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    OutlinedTextField(
                                        value = inspectText,
                                        onValueChange = { inspectText = it },
                                        label = { Text("Paste URI link or configuration text") },
                                        minLines = 3,
                                        maxLines = 6,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                val det = FormatRegistry.detectSingleText(inspectText, customFormats)
                                                inspectResult = ConfigDecoder.inspect(
                                                    identifier = det.identifier,
                                                    formatType = det.formatType,
                                                    rawText = inspectText
                                                )
                                            },
                                            enabled = inspectText.isNotBlank(),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Default.Terminal, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Inspect Text")
                                        }
                                        OutlinedButton(
                                            onClick = { inspectFileLauncher.launch(arrayOf("*/*")) },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("Inspect File")
                                        }
                                    }
                                }
                            }
                        }
                        inspectResult?.let { res ->
                            item { DecodeResultCard(result = res) }
                        }
                    }

                    else -> {
                        // About & Contact
                        item {
                            Surface(
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Text("About ${settings.siteName}", style = MaterialTheme.typography.titleMedium)
                                    }
                                    Text(
                                        text = settings.siteDescription,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "Security & Policy: All uploaded configurations are treated as untrusted, moderated prior to publication, never executed by the platform, and inspected with sensitive credentials redacted by default. Carrier terms apply; configurations are not guaranteed to provide free or unlimited data.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        item {
                            Surface(
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Default.Email, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                        Text("Contact & Support", style = MaterialTheme.typography.titleMedium)
                                    }
                                    Text("Support Email: ${settings.supportEmail}", style = MaterialTheme.typography.bodyMedium)
                                    if (settings.telegramUrl.isNotBlank()) {
                                        Text("Telegram: ${settings.telegramUrl}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                    if (settings.whatsappUrl.isNotBlank()) {
                                        Text("WhatsApp: ${settings.whatsappUrl}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingConfig?.let { cfg ->
        var newTitle by remember { mutableStateOf(cfg.title) }
        var newDesc by remember { mutableStateOf(cfg.description) }
        var newInstructions by remember { mutableStateOf(cfg.instructions ?: "") }
        AlertDialog(
            onDismissRequest = { editingConfig = null },
            title = { Text("Edit Pending Submission") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = newTitle, onValueChange = { newTitle = it }, label = { Text("Title") })
                    OutlinedTextField(value = newDesc, onValueChange = { newDesc = it }, label = { Text("Description") })
                    OutlinedTextField(value = newInstructions, onValueChange = { newInstructions = it }, label = { Text("Instructions") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    onEditPending(cfg, newTitle, newDesc, newInstructions)
                    editingConfig = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingConfig = null }) { Text("Cancel") }
            }
        )
    }

    if (editingProfileName) {
        var nameInput by remember { mutableStateOf(userProfile?.displayName ?: "") }
        AlertDialog(
            onDismissRequest = { editingProfileName = false },
            title = { Text("Update Display Name") },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Display Name") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateDisplayName(nameInput)
                    editingProfileName = false
                }) { Text("Update") }
            },
            dismissButton = {
                TextButton(onClick = { editingProfileName = false }) { Text("Cancel") }
            }
        )
    }
}
