package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Announcement
import com.example.data.model.FormatRegistryEntry
import com.example.data.model.FormatType
import com.example.data.model.PlatformSettings
import com.example.data.model.UiState
import com.example.data.model.VpnConfiguration
import com.example.ui.components.AnnouncementBanner
import com.example.ui.components.ConfigCard
import com.example.ui.components.EmptyStateView
import com.example.ui.components.StatTile
import com.example.ui.viewmodel.ConfigFilterState

@Composable
fun HomeScreen(
    settings: PlatformSettings,
    approvedState: UiState<List<VpnConfiguration>>,
    announcements: List<Announcement>,
    formats: List<FormatRegistryEntry>,
    onSearchSubmit: (String) -> Unit,
    onBrowseClick: (ConfigFilterState) -> Unit,
    onUploadClick: () -> Unit,
    onConfigClick: (VpnConfiguration) -> Unit
) {
    var quickQuery by remember { mutableStateOf("") }
    val approvedList = (approvedState as? UiState.Success)?.data.orEmpty()
    val totalDownloads = approvedList.sumOf { it.downloadCount }
    val extensionCount = formats.count { it.enabled && it.formatTypeEnum() == FormatType.EXTENSION }
    val schemeCount = formats.count { it.enabled && it.formatTypeEnum() == FormatType.URI_SCHEME }
    val activeAnnouncements = announcements.filter { it.active }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 900.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            if (settings.maintenanceMode) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Text(
                            text = "Platform is currently in Maintenance Mode. Public uploads or downloads may be temporarily limited.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp)
                        )
                    }
                }
            }

            // Hero Banner
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                        MaterialTheme.colorScheme.surface,
                                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.25f)
                                    )
                                )
                            )
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = settings.siteName,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = settings.siteDescription,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OutlinedTextField(
                            value = quickQuery,
                            onValueChange = { quickQuery = it },
                            placeholder = { Text("Search configs, .ehi, vless://, Econet, MTN...") },
                            leadingIcon = {
                                Icon(Icons.Default.Search, contentDescription = null)
                            },
                            trailingIcon = {
                                if (quickQuery.isNotBlank()) {
                                    Text(
                                        text = "Go",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .clickable { onSearchSubmit(quickQuery) }
                                            .padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_search_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { onBrowseClick(ConfigFilterState(query = quickQuery)) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("home_browse_button")
                            ) {
                                Icon(Icons.Default.Explore, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Browse")
                            }
                            OutlinedButton(
                                onClick = onUploadClick,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("home_upload_button")
                            ) {
                                Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Upload")
                            }
                        }
                    }
                }
            }

            // Real Backend Metrics
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Live Platform Telemetry",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatTile(
                            label = "Approved Configs",
                            value = if (approvedState is UiState.Loading) "—" else approvedList.size.toString(),
                            icon = Icons.Default.Shield,
                            accentColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        StatTile(
                            label = "Total Downloads",
                            value = if (approvedState is UiState.Loading) "—" else totalDownloads.toString(),
                            icon = Icons.Default.Download,
                            accentColor = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatTile(
                            label = "File Extensions",
                            value = extensionCount.toString(),
                            icon = Icons.Default.FolderZip,
                            accentColor = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.weight(1f)
                        )
                        StatTile(
                            label = "URI Schemes",
                            value = schemeCount.toString(),
                            icon = Icons.Default.Terminal,
                            accentColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Active Announcements
            if (activeAnnouncements.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Announcements",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        activeAnnouncements.forEach { ann ->
                            AnnouncementBanner(announcement = ann)
                        }
                    }
                }
            }

            // Browse by Country & Network Provider
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Browse by Market & Network",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        settings.countries.forEach { country ->
                            FilterChip(
                                selected = false,
                                onClick = { onBrowseClick(ConfigFilterState(country = country)) },
                                label = { Text(country) },
                                leadingIcon = {
                                    Icon(Icons.Default.Public, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        settings.networkProviders.forEach { raw ->
                            val country = raw.substringBefore("|", "")
                            val provider = raw.substringAfter("|", raw)
                            FilterChip(
                                selected = false,
                                onClick = {
                                    onBrowseClick(
                                        ConfigFilterState(
                                            country = country.takeIf { it.isNotBlank() },
                                            networkProvider = provider
                                        )
                                    )
                                },
                                label = { Text(if (country.isNotBlank()) "$provider ($country)" else provider) }
                            )
                        }
                    }
                }
            }

            // Browse by Protocol / Format Type
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Browse by Protocol & Format",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = false,
                            onClick = { onBrowseClick(ConfigFilterState(formatTypeFilter = FormatType.EXTENSION)) },
                            label = { Text("File Configs") }
                        )
                        FilterChip(
                            selected = false,
                            onClick = { onBrowseClick(ConfigFilterState(formatTypeFilter = FormatType.URI_SCHEME)) },
                            label = { Text("URI Links") }
                        )
                        settings.protocols.take(8).forEach { proto ->
                            FilterChip(
                                selected = false,
                                onClick = { onBrowseClick(ConfigFilterState(protocol = proto)) },
                                label = { Text(proto) }
                            )
                        }
                    }
                }
            }

            // Recent Approved Configurations
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recent Approved Configurations",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "View All",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clickable { onBrowseClick(ConfigFilterState()) }
                            .padding(8.dp)
                    )
                }
            }

            when (approvedState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }

                is UiState.Error -> {
                    item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer
                        ) {
                            Text(
                                text = approvedState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp)
                            )
                        }
                    }
                }

                is UiState.Success -> {
                    val recent = approvedState.data.take(6)
                    if (recent.isEmpty()) {
                        item {
                            EmptyStateView(
                                title = "No approved configurations yet",
                                subtitle = "Upload a file or paste a VPN link to submit the first configuration for moderation.",
                                icon = Icons.Default.CloudUpload,
                                action = {
                                    Button(onClick = onUploadClick) {
                                        Text("Upload First Config")
                                    }
                                }
                            )
                        }
                    } else {
                        items(recent, key = { it.id }) { cfg ->
                            ConfigCard(config = cfg, onClick = { onConfigClick(cfg) })
                        }
                    }
                }
            }
        }
    }
}
