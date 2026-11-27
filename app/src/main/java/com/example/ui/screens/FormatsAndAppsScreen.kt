package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.data.model.FormatRegistryEntry
import com.example.data.model.FormatType
import com.example.data.model.PlatformSettings
import com.example.data.model.VpnConfiguration
import com.example.ui.components.FormatBadge
import com.example.ui.viewmodel.ConfigFilterState

@Composable
fun FormatsAndAppsScreen(
    settings: PlatformSettings,
    formats: List<FormatRegistryEntry>,
    approvedConfigs: List<VpnConfiguration>,
    onBrowseWithFilter: (ConfigFilterState) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var search by remember { mutableStateOf("") }

    val extensions = remember(formats, search) {
        formats.filter {
            it.enabled && it.formatTypeEnum() == FormatType.EXTENSION &&
                (search.isBlank() ||
                    it.identifier.contains(search, true) ||
                    it.displayName.contains(search, true) ||
                    it.family.contains(search, true))
        }
    }
    val uriSchemes = remember(formats, search) {
        formats.filter {
            it.enabled && it.formatTypeEnum() == FormatType.URI_SCHEME &&
                (search.isBlank() ||
                    it.identifier.contains(search, true) ||
                    it.displayName.contains(search, true) ||
                    it.family.contains(search, true))
        }
    }
    val apps = remember(settings.vpnApplications, search) {
        settings.vpnApplications.filter { search.isBlank() || it.contains(search, true) }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 900.dp)
                .fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    listOf(
                        "Apps (${settings.vpnApplications.size})",
                        "Extensions (${extensions.size})",
                        "URI Schemes (${uriSchemes.size})"
                    ).forEachIndexed { idx, label ->
                        SegmentedButton(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = 3),
                            modifier = Modifier.testTag("formats_tab_$idx")
                        ) {
                            Text(label, maxLines = 1)
                        }
                    }
                }

                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Filter apps, .extensions, or scheme://...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (selectedTab) {
                    0 -> {
                        items(apps) { appName ->
                            val appFormats = formats.filter { it.enabled && it.family.equals(appName, true) }
                            val configCount = approvedConfigs.count { it.vpnApp.equals(appName, true) }
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onBrowseWithFilter(ConfigFilterState(vpnApp = appName)) },
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Shield,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = appName,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = if (appFormats.isEmpty()) "Compatible VPN client"
                                                else appFormats.take(5).joinToString(", ") { it.identifier },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Text(
                                        text = "$configCount configs",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    1 -> {
                        items(extensions, key = { it.id }) { entry ->
                            FormatRegistryCard(
                                entry = entry,
                                onClick = {
                                    onBrowseWithFilter(
                                        ConfigFilterState(
                                            formatIdentifier = entry.identifier,
                                            formatTypeFilter = FormatType.EXTENSION
                                        )
                                    )
                                }
                            )
                        }
                    }

                    else -> {
                        items(uriSchemes, key = { it.id }) { entry ->
                            FormatRegistryCard(
                                entry = entry,
                                onClick = {
                                    onBrowseWithFilter(
                                        ConfigFilterState(
                                            formatIdentifier = entry.identifier,
                                            formatTypeFilter = FormatType.URI_SCHEME
                                        )
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FormatRegistryCard(
    entry: FormatRegistryEntry,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FormatBadge(entry.identifier, entry.formatTypeEnum())
                Text(
                    text = "${entry.family} • ${entry.protocol}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = entry.displayName,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (entry.description.isNotBlank()) {
                Text(
                    text = entry.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            val modes = buildList {
                if (entry.acceptsFile) add("File Upload")
                if (entry.acceptsText) add("Text / URI")
            }.joinToString(" & ")
            Text(
                text = "Accepted modes: $modes",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
