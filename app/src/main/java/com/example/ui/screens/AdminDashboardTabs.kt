package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.model.ActivityLog
import com.example.data.model.AdminInvitation
import com.example.data.model.AdminRole
import com.example.data.model.AdminRoleType
import com.example.data.model.Announcement
import com.example.data.model.ConfigReport
import com.example.data.model.ConfigStatus
import com.example.data.model.FormatRegistryEntry
import com.example.data.model.FormatType
import com.example.data.model.PlatformSettings
import com.example.data.model.UserProfile
import com.example.data.model.VpnConfiguration
import com.example.ui.components.DropdownSelector
import com.example.ui.components.FormatBadge
import com.example.ui.components.StatTile
import com.example.ui.components.StatusPill
import com.example.ui.components.formatBytes
import com.example.ui.components.formatTimestampShort

@Composable
fun AdminOverviewTab(
    allConfigs: List<VpnConfiguration>,
    allUsers: List<UserProfile>,
    allReports: List<ConfigReport>,
    activityLogs: List<ActivityLog>
) {
    val approved = allConfigs.count { it.statusEnum() == ConfigStatus.APPROVED }
    val pending = allConfigs.count { it.statusEnum() == ConfigStatus.PENDING }
    val rejected = allConfigs.count { it.statusEnum() == ConfigStatus.REJECTED }
    val removed = allConfigs.count { it.statusEnum() == ConfigStatus.REMOVED }
    val totalDownloads = allConfigs.sumOf { it.downloadCount }
    val storageBytes = allConfigs.sumOf { it.fileSizeBytes }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("Users", allUsers.size.toString(), Icons.Default.People, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                StatTile("Submissions", allConfigs.size.toString(), Icons.Default.Shield, MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("Downloads", totalDownloads.toString(), Icons.Default.Download, MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
                StatTile("Storage Used", formatBytes(storageBytes), Icons.Default.Storage, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
            }
        }
        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Moderation Breakdown", style = MaterialTheme.typography.titleSmall)
                    Text("Approved: $approved • Pending: $pending • Rejected: $rejected • Removed: $removed", style = MaterialTheme.typography.bodySmall)
                    Text("Open Reports: ${allReports.count { it.status == "OPEN" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                }
            }
        }
        item { Text("Recent Activity", style = MaterialTheme.typography.titleMedium) }
        items(activityLogs.take(20), key = { it.id }) { log ->
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(Modifier.fillMaxWidth().padding(12.dp)) {
                    Text("${log.action} • ${log.actorName}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Text(log.details, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
fun AdminModerationTab(
    allConfigs: List<VpnConfiguration>,
    allReports: List<ConfigReport>,
    onModerateConfig: (VpnConfiguration, ConfigStatus, Boolean, String) -> Unit,
    onDeleteConfig: (String) -> Unit,
    onResolveReport: (ConfigReport, String, String) -> Unit
) {
    var statusFilter by remember { mutableStateOf<ConfigStatus?>(ConfigStatus.PENDING) }
    var moderatingConfig by remember { mutableStateOf<VpnConfiguration?>(null) }
    val filtered = remember(allConfigs, statusFilter) {
        if (statusFilter == null) allConfigs else allConfigs.filter { it.statusEnum() == statusFilter }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = statusFilter == null,
                    onClick = { statusFilter = null },
                    label = { Text("All (${allConfigs.size})") }
                )
                ConfigStatus.entries.forEach { st ->
                    FilterChip(
                        selected = statusFilter == st,
                        onClick = { statusFilter = st },
                        label = { Text("${st.label} (${allConfigs.count { it.statusEnum() == st }})") }
                    )
                }
            }
        }

        items(filtered, key = { it.id }) { cfg ->
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FormatBadge(cfg.formatIdentifier, cfg.formatTypeEnum())
                        StatusPill(cfg.statusEnum())
                    }
                    Text(cfg.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${cfg.country}/${cfg.networkProvider} • ${cfg.vpnApp} • By ${cfg.uploaderName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onModerateConfig(cfg, ConfigStatus.APPROVED, true, "Approved & Verified") }) {
                            Icon(Icons.Default.Check, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Approve")
                        }
                        OutlinedButton(onClick = { moderatingConfig = cfg }) {
                            Text("Moderate")
                        }
                        IconButton(onClick = { onDeleteConfig(cfg.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        if (allReports.isNotEmpty()) {
            item {
                Spacer(Modifier.height(8.dp))
                Text("User Reports (${allReports.size})", style = MaterialTheme.typography.titleMedium)
            }
            items(allReports, key = { it.id }) { rpt ->
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${rpt.reason} (${rpt.status})", style = MaterialTheme.typography.titleSmall)
                            Icon(Icons.Default.Report, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        }
                        Text("Config: ${rpt.configTitle}", style = MaterialTheme.typography.bodySmall)
                        if (rpt.details.isNotBlank()) {
                            Text(rpt.details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (rpt.status == "OPEN") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { onResolveReport(rpt, "RESOLVED", "Reviewed and actioned") }) {
                                    Text("Resolve")
                                }
                                OutlinedButton(onClick = { onResolveReport(rpt, "DISMISSED", "No policy issue found") }) {
                                    Text("Dismiss")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    moderatingConfig?.let { cfg ->
        var selectedStatus by remember { mutableStateOf(cfg.statusEnum()) }
        var verified by remember { mutableStateOf(cfg.verified) }
        var note by remember { mutableStateOf(cfg.moderationNote ?: "") }
        AlertDialog(
            onDismissRequest = { moderatingConfig = null },
            title = { Text("Moderate: ${cfg.title}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    DropdownSelector(
                        label = "Status",
                        selected = selectedStatus.name,
                        options = ConfigStatus.entries.map { it.name },
                        onSelected = { selectedStatus = ConfigStatus.fromRaw(it) }
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = verified, onCheckedChange = { verified = it })
                        Text("Mark as Verified")
                    }
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Moderation Note") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onModerateConfig(cfg, selectedStatus, verified, note)
                    moderatingConfig = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { moderatingConfig = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun AdminFormatsTab(
    mergedFormats: List<FormatRegistryEntry>,
    onUpsertFormat: (FormatRegistryEntry, Boolean) -> Unit,
    onDeleteFormat: (String) -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    val filtered = remember(mergedFormats, search) {
        mergedFormats.filter {
            search.isBlank() || it.identifier.contains(search, true) || it.family.contains(search, true)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search formats...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = { showAddDialog = true }, modifier = Modifier.height(54.dp)) {
                    Icon(Icons.Default.Add, contentDescription = "Add Format")
                }
            }
        }
        items(filtered.take(80), key = { it.id }) { entry ->
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        FormatBadge(entry.identifier, entry.formatTypeEnum())
                        Text("${entry.displayName} (${entry.family})", style = MaterialTheme.typography.bodySmall)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(
                            checked = entry.enabled,
                            onCheckedChange = { enabled ->
                                onUpsertFormat(entry.copy(enabled = enabled), !entry.isCustom)
                            }
                        )
                        if (entry.isCustom) {
                            IconButton(onClick = { onDeleteFormat(entry.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Remove custom format", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var fmtType by remember { mutableStateOf(FormatType.EXTENSION.name) }
        var identifier by remember { mutableStateOf("") }
        var displayName by remember { mutableStateOf("") }
        var family by remember { mutableStateOf("") }
        var protocol by remember { mutableStateOf("Proprietary Tunnel") }
        var acceptsFile by remember { mutableStateOf(true) }
        var acceptsText by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Format to Registry") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DropdownSelector(
                        label = "Format Type",
                        selected = fmtType,
                        options = listOf(FormatType.EXTENSION.name, FormatType.URI_SCHEME.name),
                        onSelected = {
                            fmtType = it
                            if (it == FormatType.URI_SCHEME.name) {
                                acceptsFile = false
                                acceptsText = true
                            }
                        }
                    )
                    OutlinedTextField(value = identifier, onValueChange = { identifier = it }, label = { Text("Identifier (e.g. .xyz or xyz://)") })
                    OutlinedTextField(value = displayName, onValueChange = { displayName = it }, label = { Text("Display Name") })
                    OutlinedTextField(value = family, onValueChange = { family = it }, label = { Text("VPN Application / Family") })
                    OutlinedTextField(value = protocol, onValueChange = { protocol = it }, label = { Text("Protocol") })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = acceptsFile, onCheckedChange = { acceptsFile = it })
                        Text("File")
                        Spacer(Modifier.width(12.dp))
                        Checkbox(checked = acceptsText, onCheckedChange = { acceptsText = it })
                        Text("Text")
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = identifier.isNotBlank() && displayName.isNotBlank() && family.isNotBlank(),
                    onClick = {
                        onUpsertFormat(
                            FormatRegistryEntry(
                                formatType = fmtType,
                                identifier = identifier.trim(),
                                displayName = displayName.trim(),
                                family = family.trim(),
                                protocol = protocol.trim(),
                                description = "Admin-added format",
                                acceptsFile = acceptsFile,
                                acceptsText = acceptsText,
                                enabled = true,
                                isCustom = true
                            ),
                            true
                        )
                        showAddDialog = false
                    }
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun AdminUsersTab(
    allUsers: List<UserProfile>,
    allConfigs: List<VpnConfiguration>,
    onUpdateUserModeration: (String, Boolean, Boolean) -> Unit
) {
    var search by remember { mutableStateOf("") }
    val filtered = remember(allUsers, search) {
        allUsers.filter {
            search.isBlank() || it.displayName.contains(search, true) || it.email.contains(search, true)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search users by name or email...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        items(filtered, key = { it.userId }) { user ->
            val uploads = allConfigs.count { it.uploaderId == user.userId }
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(user.displayName, style = MaterialTheme.typography.titleMedium)
                    Text("${user.email} • $uploads submissions • Joined ${formatTimestampShort(user.createdAt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Suspended", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = user.suspended, onCheckedChange = { onUpdateUserModeration(user.userId, it, user.uploadRestricted) })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Restrict Uploads", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = user.uploadRestricted, onCheckedChange = { onUpdateUserModeration(user.userId, user.suspended, it) })
                    }
                }
            }
        }
    }
}

@Composable
fun AdminRolesTab(
    myRole: AdminRoleType,
    allAdminRoles: List<AdminRole>,
    allInvitations: List<AdminInvitation>,
    activityLogs: List<ActivityLog>,
    onInviteAdmin: (String, AdminRoleType) -> Unit,
    onUpdateAdminRole: (String, AdminRoleType) -> Unit,
    onRevokeAdminRole: (String) -> Unit
) {
    var inviteEmail by remember { mutableStateOf("") }
    var inviteRole by remember { mutableStateOf(AdminRoleType.MODERATOR) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Invite Administrator / Moderator", style = MaterialTheme.typography.titleSmall)
                    OutlinedTextField(
                        value = inviteEmail,
                        onValueChange = { inviteEmail = it },
                        label = { Text("Google Email Address") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    DropdownSelector(
                        label = "Role",
                        selected = inviteRole.name,
                        options = listOf(AdminRoleType.ADMIN.name, AdminRoleType.MODERATOR.name),
                        onSelected = { inviteRole = AdminRoleType.fromRaw(it) ?: AdminRoleType.MODERATOR }
                    )
                    Button(
                        onClick = {
                            onInviteAdmin(inviteEmail, inviteRole)
                            inviteEmail = ""
                        },
                        enabled = inviteEmail.contains("@"),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Send Invitation")
                    }
                }
            }
        }

        item { Text("Active Administrators (${allAdminRoles.size})", style = MaterialTheme.typography.titleMedium) }
        items(allAdminRoles, key = { it.userId }) { role ->
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(role.displayName, style = MaterialTheme.typography.titleSmall)
                        Text("${role.email} • ${role.role}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                    if (myRole == AdminRoleType.SUPER_ADMIN && role.roleEnum() != AdminRoleType.SUPER_ADMIN) {
                        Row {
                            val nextRole = if (role.roleEnum() == AdminRoleType.ADMIN) AdminRoleType.MODERATOR else AdminRoleType.ADMIN
                            TextButton(onClick = { onUpdateAdminRole(role.userId, nextRole) }) {
                                Text("Set ${nextRole.name}")
                            }
                            IconButton(onClick = { onRevokeAdminRole(role.userId) }) {
                                Icon(Icons.Default.Close, contentDescription = "Revoke", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }

        if (allInvitations.isNotEmpty()) {
            item { Text("Invitations (${allInvitations.size})", style = MaterialTheme.typography.titleMedium) }
            items(allInvitations, key = { it.id }) { inv ->
                Text("${inv.targetEmail} — ${inv.role} (${inv.status})", style = MaterialTheme.typography.bodySmall)
            }
        }

        item { Text("Audit Log (${activityLogs.size})", style = MaterialTheme.typography.titleMedium) }
        items(activityLogs.take(15), key = { it.id }) { log ->
            Text("[${log.action}] ${log.actorName}: ${log.details}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun AdminSettingsTab(
    settings: PlatformSettings,
    announcements: List<Announcement>,
    onSaveSettings: (PlatformSettings) -> Unit,
    onCreateAnnouncement: (String, String, String) -> Unit,
    onDeleteAnnouncement: (String) -> Unit
) {
    var draft by remember(settings) { mutableStateOf(settings) }
    var newCountry by remember { mutableStateOf("") }
    var newProvider by remember { mutableStateOf("") }
    var selectedCountryForProvider by remember(draft.countries) { mutableStateOf(draft.countries.firstOrNull() ?: "Zimbabwe") }
    var annTitle by remember { mutableStateOf("") }
    var annBody by remember { mutableStateOf("") }
    var annSeverity by remember { mutableStateOf("INFO") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Platform Configuration", style = MaterialTheme.typography.titleSmall)
                    OutlinedTextField(value = draft.siteName, onValueChange = { draft = draft.copy(siteName = it) }, label = { Text("Site Name") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = draft.siteDescription, onValueChange = { draft = draft.copy(siteDescription = it) }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = draft.maxUploadKb.toString(),
                        onValueChange = { v -> v.toLongOrNull()?.let { draft = draft.copy(maxUploadKb = it) } },
                        label = { Text("Max Upload Size (KB, 16-512)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Public Downloads Enabled")
                        Switch(checked = draft.publicDownloadsEnabled, onCheckedChange = { draft = draft.copy(publicDownloadsEnabled = it) })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Maintenance Mode")
                        Switch(checked = draft.maintenanceMode, onCheckedChange = { draft = draft.copy(maintenanceMode = it) })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = newCountry, onValueChange = { newCountry = it }, label = { Text("Add Country") }, modifier = Modifier.weight(1f))
                        Button(onClick = {
                            if (newCountry.isNotBlank()) {
                                draft = draft.copy(countries = (draft.countries + newCountry.trim()).distinct())
                                newCountry = ""
                            }
                        }) { Text("Add") }
                    }
                    DropdownSelector(
                        label = "Country for New Carrier",
                        selected = selectedCountryForProvider,
                        options = draft.countries,
                        onSelected = { selectedCountryForProvider = it }
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = newProvider, onValueChange = { newProvider = it }, label = { Text("Add Network Provider") }, modifier = Modifier.weight(1f))
                        Button(onClick = {
                            if (newProvider.isNotBlank()) {
                                val entry = "$selectedCountryForProvider|${newProvider.trim()}"
                                draft = draft.copy(networkProviders = (draft.networkProviders + entry).distinct())
                                newProvider = ""
                            }
                        }) { Text("Add") }
                    }
                    OutlinedTextField(value = draft.supportEmail, onValueChange = { draft = draft.copy(supportEmail = it) }, label = { Text("Support Email") }, modifier = Modifier.fillMaxWidth())
                    Button(onClick = { onSaveSettings(draft) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Save Platform Settings")
                    }
                }
            }
        }

        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Publish Announcement", style = MaterialTheme.typography.titleSmall)
                    OutlinedTextField(value = annTitle, onValueChange = { annTitle = it }, label = { Text("Title") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = annBody, onValueChange = { annBody = it }, label = { Text("Message") }, modifier = Modifier.fillMaxWidth())
                    DropdownSelector(label = "Severity", selected = annSeverity, options = listOf("INFO", "WARNING", "CRITICAL"), onSelected = { annSeverity = it })
                    Button(
                        onClick = {
                            onCreateAnnouncement(annTitle, annBody, annSeverity)
                            annTitle = ""
                            annBody = ""
                        },
                        enabled = annTitle.length >= 2 && annBody.length >= 2,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Post Announcement") }
                }
            }
        }

        items(announcements, key = { it.id }) { ann ->
            Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceVariant) {
                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(ann.title, style = MaterialTheme.typography.titleSmall)
                        Text(ann.body, style = MaterialTheme.typography.bodySmall)
                    }
                    IconButton(onClick = { onDeleteAnnouncement(ann.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete announcement", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}
