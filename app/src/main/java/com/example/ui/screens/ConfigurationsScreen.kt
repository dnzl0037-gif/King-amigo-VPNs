package com.example.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.FormatRegistryEntry
import com.example.data.model.FormatType
import com.example.data.model.PlatformSettings
import com.example.data.model.UiState
import com.example.data.model.VpnConfiguration
import com.example.ui.components.ConfigCard
import com.example.ui.components.DropdownSelector
import com.example.ui.components.EmptyStateView
import com.example.ui.viewmodel.ConfigFilterState
import com.example.ui.viewmodel.ConfigSortOption

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfigurationsScreen(
    filteredState: UiState<List<VpnConfiguration>>,
    filterState: ConfigFilterState,
    settings: PlatformSettings,
    formats: List<FormatRegistryEntry>,
    onUpdateFilter: ((ConfigFilterState) -> ConfigFilterState) -> Unit,
    onResetFilters: () -> Unit,
    onConfigClick: (VpnConfiguration) -> Unit
) {
    var showFilterSheet by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }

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
                OutlinedTextField(
                    value = filterState.query,
                    onValueChange = { q -> onUpdateFilter { it.copy(query = q) } },
                    placeholder = { Text("Search approved configurations...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (filterState.query.isNotEmpty()) {
                            IconButton(onClick = { onUpdateFilter { it.copy(query = "") } }) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("directory_search_input")
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = showFilterSheet,
                        onClick = { showFilterSheet = true },
                        label = { Text("Filters") },
                        leadingIcon = {
                            Icon(Icons.Default.FilterList, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        modifier = Modifier.testTag("directory_filter_button")
                    )

                    Box {
                        FilterChip(
                            selected = false,
                            onClick = { showSortMenu = true },
                            label = { Text("Sort: ${filterState.sortOption.label}") },
                            leadingIcon = {
                                Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        )
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false }
                        ) {
                            ConfigSortOption.entries.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option.label) },
                                    onClick = {
                                        onUpdateFilter { it.copy(sortOption = option) }
                                        showSortMenu = false
                                    }
                                )
                            }
                        }
                    }

                    FilterChip(
                        selected = filterState.verifiedOnly,
                        onClick = { onUpdateFilter { it.copy(verifiedOnly = !it.verifiedOnly) } },
                        label = { Text("Verified") },
                        leadingIcon = {
                            Icon(Icons.Default.Verified, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    )

                    filterState.country?.let { c ->
                        FilterChip(
                            selected = true,
                            onClick = { onUpdateFilter { it.copy(country = null) } },
                            label = { Text("$c ×") }
                        )
                    }
                    filterState.networkProvider?.let { p ->
                        FilterChip(
                            selected = true,
                            onClick = { onUpdateFilter { it.copy(networkProvider = null) } },
                            label = { Text("$p ×") }
                        )
                    }
                    filterState.vpnApp?.let { a ->
                        FilterChip(
                            selected = true,
                            onClick = { onUpdateFilter { it.copy(vpnApp = null) } },
                            label = { Text("$a ×") }
                        )
                    }
                    filterState.protocol?.let { pr ->
                        FilterChip(
                            selected = true,
                            onClick = { onUpdateFilter { it.copy(protocol = null) } },
                            label = { Text("$pr ×") }
                        )
                    }
                    filterState.formatIdentifier?.let { f ->
                        FilterChip(
                            selected = true,
                            onClick = { onUpdateFilter { it.copy(formatIdentifier = null) } },
                            label = { Text("$f ×") }
                        )
                    }
                }
            }

            when (filteredState) {
                is UiState.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }

                is UiState.Error -> {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = filteredState.message,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }

                is UiState.Success -> {
                    if (filteredState.data.isEmpty()) {
                        Box(modifier = Modifier.padding(16.dp)) {
                            EmptyStateView(
                                title = "No matching configurations",
                                subtitle = "Try clearing active filters or upload a new configuration.",
                                icon = Icons.Default.Search,
                                action = {
                                    TextButton(onClick = onResetFilters) {
                                        Text("Reset All Filters")
                                    }
                                }
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item {
                                Text(
                                    text = "${filteredState.data.size} approved configuration(s)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            items(filteredState.data, key = { it.id }) { cfg ->
                                ConfigCard(config = cfg, onClick = { onConfigClick(cfg) })
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFilterSheet) {
        ModalBottomSheet(onDismissRequest = { showFilterSheet = false }) {
            val allProviders = listOf("All") + (if (filterState.country != null) {
                settings.providersForCountry(filterState.country)
            } else {
                settings.networkProviders.map { it.substringAfter("|", it) }.distinct()
            })
            val extensions = listOf("All") + formats.filter { it.formatTypeEnum() == FormatType.EXTENSION }.map { it.identifier }
            val schemes = listOf("All") + formats.filter { it.formatTypeEnum() == FormatType.URI_SCHEME }.map { it.identifier }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Filter Configurations", style = MaterialTheme.typography.titleLarge)

                DropdownSelector(
                    label = "Country",
                    selected = filterState.country ?: "All",
                    options = listOf("All") + settings.countries,
                    onSelected = { sel ->
                        onUpdateFilter { it.copy(country = if (sel == "All") null else sel, networkProvider = null) }
                    }
                )
                DropdownSelector(
                    label = "Network Provider",
                    selected = filterState.networkProvider ?: "All",
                    options = allProviders,
                    onSelected = { sel ->
                        onUpdateFilter { it.copy(networkProvider = if (sel == "All") null else sel) }
                    }
                )
                DropdownSelector(
                    label = "VPN Application",
                    selected = filterState.vpnApp ?: "All",
                    options = listOf("All") + settings.vpnApplications,
                    onSelected = { sel ->
                        onUpdateFilter { it.copy(vpnApp = if (sel == "All") null else sel) }
                    }
                )
                DropdownSelector(
                    label = "Protocol",
                    selected = filterState.protocol ?: "All",
                    options = listOf("All") + settings.protocols,
                    onSelected = { sel ->
                        onUpdateFilter { it.copy(protocol = if (sel == "All") null else sel) }
                    }
                )
                DropdownSelector(
                    label = "Device Compatibility",
                    selected = filterState.device ?: "All",
                    options = listOf("All") + settings.supportedDevices,
                    onSelected = { sel ->
                        onUpdateFilter { it.copy(device = if (sel == "All") null else sel) }
                    }
                )
                DropdownSelector(
                    label = "File Extension",
                    selected = if (filterState.formatTypeFilter == FormatType.EXTENSION) (filterState.formatIdentifier ?: "All") else "All",
                    options = extensions,
                    onSelected = { sel ->
                        onUpdateFilter {
                            if (sel == "All") it.copy(formatIdentifier = null, formatTypeFilter = null)
                            else it.copy(formatIdentifier = sel, formatTypeFilter = FormatType.EXTENSION)
                        }
                    }
                )
                DropdownSelector(
                    label = "URI Scheme",
                    selected = if (filterState.formatTypeFilter == FormatType.URI_SCHEME) (filterState.formatIdentifier ?: "All") else "All",
                    options = schemes,
                    onSelected = { sel ->
                        onUpdateFilter {
                            if (sel == "All") it.copy(formatIdentifier = null, formatTypeFilter = null)
                            else it.copy(formatIdentifier = sel, formatTypeFilter = FormatType.URI_SCHEME)
                        }
                    }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onResetFilters()
                            showFilterSheet = false
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Reset")
                    }
                    Button(
                        onClick = { showFilterSheet = false },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Apply")
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}
