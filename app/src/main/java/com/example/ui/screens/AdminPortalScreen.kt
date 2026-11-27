package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.ActivityLog
import com.example.data.model.AdminBootstrap
import com.example.data.model.AdminInvitation
import com.example.data.model.AdminRole
import com.example.data.model.AdminRoleType
import com.example.data.model.Announcement
import com.example.data.model.ConfigReport
import com.example.data.model.ConfigStatus
import com.example.data.model.FormatRegistryEntry
import com.example.data.model.PlatformSettings
import com.example.data.model.UserProfile
import com.example.data.model.VpnConfiguration

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminPortalScreen(
    currentUserEmail: String,
    bootstrapStatus: AdminBootstrap?,
    myAdminRole: AdminRole?,
    pendingInvitations: List<AdminInvitation>,
    allConfigs: List<VpnConfiguration>,
    allReports: List<ConfigReport>,
    allUsers: List<UserProfile>,
    allAdminRoles: List<AdminRole>,
    allInvitations: List<AdminInvitation>,
    activityLogs: List<ActivityLog>,
    mergedFormats: List<FormatRegistryEntry>,
    platformSettings: PlatformSettings,
    announcements: List<Announcement>,
    onBack: () -> Unit,
    onBootstrapSuperAdmin: () -> Unit,
    onAcceptInvitation: (AdminInvitation) -> Unit,
    onModerateConfig: (VpnConfiguration, ConfigStatus, Boolean, String) -> Unit,
    onDeleteConfig: (String) -> Unit,
    onResolveReport: (ConfigReport, String, String) -> Unit,
    onUpsertFormat: (FormatRegistryEntry, Boolean) -> Unit,
    onDeleteFormat: (String) -> Unit,
    onUpdateUserModeration: (String, Boolean, Boolean) -> Unit,
    onInviteAdmin: (String, AdminRoleType) -> Unit,
    onUpdateAdminRole: (String, AdminRoleType) -> Unit,
    onRevokeAdminRole: (String) -> Unit,
    onSaveSettings: (PlatformSettings) -> Unit,
    onCreateAnnouncement: (String, String, String) -> Unit,
    onDeleteAnnouncement: (String) -> Unit
) {
    BackHandler { onBack() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (myAdminRole != null) "Admin Dashboard (${myAdminRole.role})"
                        else "Admin Portal"
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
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
            if (myAdminRole == null) {
                AdminGateContent(
                    currentUserEmail = currentUserEmail,
                    bootstrapStatus = bootstrapStatus,
                    pendingInvitations = pendingInvitations,
                    onBootstrapSuperAdmin = onBootstrapSuperAdmin,
                    onAcceptInvitation = onAcceptInvitation
                )
            } else {
                var selectedTab by remember { mutableIntStateOf(0) }
                val roleType = myAdminRole.roleEnum() ?: AdminRoleType.MODERATOR
                val tabs = buildList {
                    add("Overview")
                    add("Moderation")
                    if (roleType in setOf(AdminRoleType.SUPER_ADMIN, AdminRoleType.ADMIN)) {
                        add("Formats")
                        add("Users")
                        add("Admins")
                        add("Settings")
                    }
                }

                Column(
                    modifier = Modifier
                        .widthIn(max = 980.dp)
                        .fillMaxSize()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        tabs.forEachIndexed { idx, label ->
                            FilterChip(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                label = { Text(label) },
                                modifier = Modifier.testTag("admin_tab_$label")
                            )
                        }
                    }

                    when (tabs.getOrElse(selectedTab) { "Overview" }) {
                        "Overview" -> AdminOverviewTab(
                            allConfigs = allConfigs,
                            allUsers = allUsers,
                            allReports = allReports,
                            activityLogs = activityLogs
                        )
                        "Moderation" -> AdminModerationTab(
                            allConfigs = allConfigs,
                            allReports = allReports,
                            onModerateConfig = onModerateConfig,
                            onDeleteConfig = onDeleteConfig,
                            onResolveReport = onResolveReport
                        )
                        "Formats" -> AdminFormatsTab(
                            mergedFormats = mergedFormats,
                            onUpsertFormat = onUpsertFormat,
                            onDeleteFormat = onDeleteFormat
                        )
                        "Users" -> AdminUsersTab(
                            allUsers = allUsers,
                            allConfigs = allConfigs,
                            onUpdateUserModeration = onUpdateUserModeration
                        )
                        "Admins" -> AdminRolesTab(
                            myRole = roleType,
                            allAdminRoles = allAdminRoles,
                            allInvitations = allInvitations,
                            activityLogs = activityLogs,
                            onInviteAdmin = onInviteAdmin,
                            onUpdateAdminRole = onUpdateAdminRole,
                            onRevokeAdminRole = onRevokeAdminRole
                        )
                        "Settings" -> AdminSettingsTab(
                            settings = platformSettings,
                            announcements = announcements,
                            onSaveSettings = onSaveSettings,
                            onCreateAnnouncement = onCreateAnnouncement,
                            onDeleteAnnouncement = onDeleteAnnouncement
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminGateContent(
    currentUserEmail: String,
    bootstrapStatus: AdminBootstrap?,
    pendingInvitations: List<AdminInvitation>,
    onBootstrapSuperAdmin: () -> Unit,
    onAcceptInvitation: (AdminInvitation) -> Unit
) {
    Column(
        modifier = Modifier
            .widthIn(max = 560.dp)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AdminPanelSettings,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(28.dp)
                    )
                    Text("Administrator Access", style = MaterialTheme.typography.headlineSmall)
                }
                Text(
                    text = "Signed in as: $currentUserEmail",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )

                val initialized = bootstrapStatus?.initialized == true
                if (!initialized) {
                    Text(
                        text = "One-Time Super Administrator Bootstrap is available exclusively for the authorized project owner and is enforced server-side in Firestore Security Rules.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onBootstrapSuperAdmin,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("bootstrap_super_admin_button")
                    ) {
                        Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Initialize Super Administrator")
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = "Public admin initialization is permanently locked. Additional administrators must be invited by an existing administrator.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (pendingInvitations.isNotEmpty()) {
            Text("Pending Administrator Invitations", style = MaterialTheme.typography.titleMedium)
            pendingInvitations.forEach { invite ->
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Role: ${invite.role}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "Invited by ${invite.invitedByName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Button(
                            onClick = { onAcceptInvitation(invite) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Accept Role")
                        }
                    }
                }
            }
        }
    }
}
