package com.example.ui.viewmodel

import android.util.Base64
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ActivityLog
import com.example.data.model.AdminBootstrap
import com.example.data.model.AdminInvitation
import com.example.data.model.AdminRole
import com.example.data.model.AdminRoleType
import com.example.data.model.Announcement
import com.example.data.model.ConfigReport
import com.example.data.model.ConfigStatus
import com.example.data.model.ConfigurationPayload
import com.example.data.model.DownloadEvent
import com.example.data.model.FormatRegistryEntry
import com.example.data.model.FormatType
import com.example.data.model.PlatformSettings
import com.example.data.model.SubmissionMode
import com.example.data.model.UiState
import com.example.data.model.UserNotification
import com.example.data.model.UserProfile
import com.example.data.model.VpnConfiguration
import com.example.data.repository.KingAmigoRepository
import com.example.domain.ConfigDecoder
import com.example.domain.DecodeResult
import com.example.domain.DetectedFormatResult
import com.example.domain.FormatRegistry
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ConfigSortOption(val label: String) {
    NEWEST("Newest"),
    MOST_DOWNLOADED("Most Downloaded"),
    RECENTLY_UPDATED("Recently Updated"),
    ALPHABETICAL("Alphabetical")
}

data class ConfigFilterState(
    val query: String = "",
    val country: String? = null,
    val networkProvider: String? = null,
    val vpnApp: String? = null,
    val protocol: String? = null,
    val device: String? = null,
    val formatIdentifier: String? = null,
    val formatTypeFilter: FormatType? = null,
    val verifiedOnly: Boolean = false,
    val sortOption: ConfigSortOption = ConfigSortOption.NEWEST
)

data class UploadQueueItem(
    val localId: String,
    val title: String,
    val description: String,
    val country: String,
    val networkProvider: String,
    val vpnApp: String,
    val protocol: String,
    val deviceCompatibility: String,
    val submissionMode: SubmissionMode,
    val formatType: FormatType,
    val formatIdentifier: String,
    val originalFileName: String?,
    val mimeType: String?,
    val rawText: String?,
    val rawBytes: ByteArray?,
    val fileSizeBytes: Long,
    val sha256Hash: String,
    val instructions: String,
    val detection: DetectedFormatResult,
    val isLikelyDuplicate: Boolean,
    val uploadState: String = "READY" // READY, UPLOADING, SUCCESS, FAILED
)

@OptIn(ExperimentalCoroutinesApi::class)
class KingAmigoViewModel(
    private val repository: KingAmigoRepository,
    val currentUserId: String,
    val currentUserEmail: String
) : ViewModel() {

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _filterState = MutableStateFlow(ConfigFilterState())
    val filterState: StateFlow<ConfigFilterState> = _filterState.asStateFlow()

    private val _uploadQueue = MutableStateFlow<List<UploadQueueItem>>(emptyList())
    val uploadQueue: StateFlow<List<UploadQueueItem>> = _uploadQueue.asStateFlow()

    private val _isUploading = MutableStateFlow(false)
    val isUploading: StateFlow<Boolean> = _isUploading.asStateFlow()

    private val _selectedConfigPayload = MutableStateFlow<UiState<ConfigurationPayload>?>(null)
    val selectedConfigPayload: StateFlow<UiState<ConfigurationPayload>?> = _selectedConfigPayload.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile()
        }
    }

    private fun <T> Flow<T>.toUiState(tag: String): Flow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(tag, "Error observing Firestore stream", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load data"))
            }

    val userProfile: StateFlow<UserProfile?> = repository.observeUserProfile(currentUserId)
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val bootstrapStatus: StateFlow<AdminBootstrap?> = repository.observeBootstrapStatus()
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val myAdminRole: StateFlow<AdminRole?> = repository.observeMyAdminRole(currentUserId)
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val pendingInvitations: StateFlow<List<AdminInvitation>> =
        repository.observePendingInvitationsForEmail(currentUserEmail)
            .catch { if (it is CancellationException) throw it }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val platformSettings: StateFlow<PlatformSettings> = repository.observePlatformSettings()
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), PlatformSettings())

    val customFormats: StateFlow<List<FormatRegistryEntry>> = repository.observeFormatRegistry()
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val mergedFormats: StateFlow<List<FormatRegistryEntry>> = customFormats
        .map { FormatRegistry.mergedRegistry(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), FormatRegistry.mergedRegistry(emptyList()))

    val announcements: StateFlow<List<Announcement>> = repository.observeAnnouncements()
        .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val approvedConfigsState: StateFlow<UiState<List<VpnConfiguration>>> =
        repository.observeApprovedConfigurations()
            .toUiState("ApprovedConfigsVM")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val filteredApprovedConfigs: StateFlow<UiState<List<VpnConfiguration>>> =
        combine(approvedConfigsState, _filterState) { state, filter ->
            when (state) {
                is UiState.Loading -> UiState.Loading
                is UiState.Error -> state
                is UiState.Success -> {
                    val q = filter.query.trim().lowercase()
                    val filtered = state.data.filter { cfg ->
                        (q.isEmpty() ||
                            cfg.title.lowercase().contains(q) ||
                            cfg.description.lowercase().contains(q) ||
                            cfg.vpnApp.lowercase().contains(q) ||
                            cfg.networkProvider.lowercase().contains(q) ||
                            cfg.country.lowercase().contains(q) ||
                            cfg.formatIdentifier.lowercase().contains(q)) &&
                            (filter.country == null || cfg.country.equals(filter.country, true)) &&
                            (filter.networkProvider == null || cfg.networkProvider.equals(filter.networkProvider, true)) &&
                            (filter.vpnApp == null || cfg.vpnApp.equals(filter.vpnApp, true)) &&
                            (filter.protocol == null || cfg.protocol.equals(filter.protocol, true)) &&
                            (filter.device == null || cfg.deviceCompatibility.contains(filter.device, true)) &&
                            (filter.formatIdentifier == null || cfg.formatIdentifier.equals(filter.formatIdentifier, true)) &&
                            (filter.formatTypeFilter == null || cfg.formatTypeEnum() == filter.formatTypeFilter) &&
                            (!filter.verifiedOnly || cfg.verified)
                    }
                    val sorted = when (filter.sortOption) {
                        ConfigSortOption.NEWEST -> filtered.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                        ConfigSortOption.MOST_DOWNLOADED -> filtered.sortedByDescending { it.downloadCount }
                        ConfigSortOption.RECENTLY_UPDATED -> filtered.sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                        ConfigSortOption.ALPHABETICAL -> filtered.sortedBy { it.title.lowercase() }
                    }
                    UiState.Success(sorted)
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val myConfigsState: StateFlow<UiState<List<VpnConfiguration>>> =
        repository.observeMyConfigurations(currentUserId)
            .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
            .toUiState("MyConfigsVM")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val myNotifications: StateFlow<List<UserNotification>> =
        repository.observeMyNotifications(currentUserId)
            .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
            .catch { if (it is CancellationException) throw it }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val myDownloads: StateFlow<List<DownloadEvent>> =
        repository.observeMyDownloads(currentUserId)
            .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
            .catch { if (it is CancellationException) throw it }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // ---- Admin-Gated Streams (only attach when myAdminRole != null) ----

    val adminAllConfigs: StateFlow<List<VpnConfiguration>> = myAdminRole
        .flatMapLatest { role ->
            if (role == null) flowOf(emptyList())
            else repository.observeAllConfigurationsForAdmin()
                .map { it.sortedByDescending { c -> c.createdAt ?: Timestamp(0, 0) } }
                .catch { emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val adminAllReports: StateFlow<List<ConfigReport>> = myAdminRole
        .flatMapLatest { role ->
            if (role == null) flowOf(emptyList())
            else repository.observeAllReportsForAdmin()
                .map { it.sortedByDescending { r -> r.createdAt ?: Timestamp(0, 0) } }
                .catch { emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val adminAllUsers: StateFlow<List<UserProfile>> = myAdminRole
        .flatMapLatest { role ->
            if (role?.roleEnum() in setOf(AdminRoleType.SUPER_ADMIN, AdminRoleType.ADMIN)) {
                repository.observeAllUsersForAdmin().catch { emit(emptyList()) }
            } else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val adminAllRoles: StateFlow<List<AdminRole>> = myAdminRole
        .flatMapLatest { role ->
            if (role?.roleEnum() in setOf(AdminRoleType.SUPER_ADMIN, AdminRoleType.ADMIN)) {
                repository.observeAllAdminRolesForAdmin().catch { emit(emptyList()) }
            } else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val adminAllInvitations: StateFlow<List<AdminInvitation>> = myAdminRole
        .flatMapLatest { role ->
            if (role?.roleEnum() in setOf(AdminRoleType.SUPER_ADMIN, AdminRoleType.ADMIN)) {
                repository.observeAllInvitationsForAdmin().catch { emit(emptyList()) }
            } else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val adminActivityLogs: StateFlow<List<ActivityLog>> = myAdminRole
        .flatMapLatest { role ->
            if (role?.roleEnum() in setOf(AdminRoleType.SUPER_ADMIN, AdminRoleType.ADMIN)) {
                repository.observeActivityLogsForAdmin().catch { emit(emptyList()) }
            } else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // ---- Actions ----

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun updateFilter(transform: (ConfigFilterState) -> ConfigFilterState) {
        _filterState.update(transform)
    }

    fun resetFilters() {
        _filterState.value = ConfigFilterState()
    }

    fun addFilesToUploadQueue(
        files: List<Triple<String, String?, ByteArray>>,
        defaultCountry: String,
        defaultProvider: String,
        defaultDevice: String
    ) {
        val custom = customFormats.value
        val existingHashes = buildSet {
            (approvedConfigsState.value as? UiState.Success)?.data?.forEach { add(it.sha256Hash) }
            (myConfigsState.value as? UiState.Success)?.data?.forEach { add(it.sha256Hash) }
            _uploadQueue.value.forEach { add(it.sha256Hash) }
        }
        val maxBytes = platformSettings.value.maxUploadKb * 1024L
        val newItems = mutableListOf<UploadQueueItem>()

        for ((fileName, mime, bytes) in files) {
            if (bytes.size > maxBytes) {
                showMessage("$fileName exceeds max upload limit (${platformSettings.value.maxUploadKb} KB).")
                continue
            }
            val detection = FormatRegistry.detectFromFile(fileName, bytes, custom)
            val hash = FormatRegistry.sha256Hex(bytes)
            val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            val rawTextIfText = if (detection.identifier in setOf(".ovpn", ".conf", ".json", ".txt")) {
                bytes.toString(Charsets.UTF_8)
            } else null

            newItems += UploadQueueItem(
                localId = "${System.nanoTime()}_${fileName.hashCode()}",
                title = fileName.substringBeforeLast('.').ifBlank { fileName }.take(120),
                description = "${detection.displayName} configuration for $defaultCountry ($defaultProvider)",
                country = defaultCountry,
                networkProvider = defaultProvider,
                vpnApp = if (detection.known) detection.family else "HTTP Injector",
                protocol = if (detection.known) detection.protocol else "Proprietary Tunnel",
                deviceCompatibility = defaultDevice,
                submissionMode = SubmissionMode.FILE,
                formatType = detection.formatType,
                formatIdentifier = detection.identifier,
                originalFileName = fileName,
                mimeType = mime ?: "application/octet-stream",
                rawText = rawTextIfText,
                rawBytes = bytes,
                fileSizeBytes = bytes.size.toLong(),
                sha256Hash = hash,
                instructions = "",
                detection = detection,
                isLikelyDuplicate = hash in existingHashes
            )
        }
        if (newItems.isNotEmpty()) {
            _uploadQueue.update { it + newItems }
        }
    }

    fun addTextLinksToUploadQueue(
        rawInput: String,
        defaultCountry: String,
        defaultProvider: String,
        defaultDevice: String
    ) {
        val custom = customFormats.value
        val detectedItems = FormatRegistry.detectFromTextLines(rawInput, custom)
        if (detectedItems.isEmpty()) {
            showMessage("Paste at least one VPN configuration link or text payload.")
            return
        }
        val existingHashes = buildSet {
            (approvedConfigsState.value as? UiState.Success)?.data?.forEach { add(it.sha256Hash) }
            (myConfigsState.value as? UiState.Success)?.data?.forEach { add(it.sha256Hash) }
            _uploadQueue.value.forEach { add(it.sha256Hash) }
        }
        val maxBytes = platformSettings.value.maxUploadKb * 1024L
        val additions = mutableListOf<UploadQueueItem>()
        for ((index, item) in detectedItems.withIndex()) {
            val byteSize = item.rawLine.toByteArray(Charsets.UTF_8).size.toLong()
            if (byteSize > maxBytes) {
                showMessage("Item ${index + 1} exceeds max upload size (${platformSettings.value.maxUploadKb} KB).")
                continue
            }
            val d = item.detection
            additions += UploadQueueItem(
                localId = "${System.nanoTime()}_$index",
                title = "${d.displayName} — $defaultProvider".take(120),
                description = "${d.displayName} link for $defaultCountry ($defaultProvider)",
                country = defaultCountry,
                networkProvider = defaultProvider,
                vpnApp = if (d.known) d.family else "V2Box",
                protocol = if (d.known) d.protocol else "VLESS",
                deviceCompatibility = defaultDevice,
                submissionMode = SubmissionMode.TEXT,
                formatType = d.formatType,
                formatIdentifier = d.identifier,
                originalFileName = null,
                mimeType = "text/plain",
                rawText = item.rawLine,
                rawBytes = null,
                fileSizeBytes = byteSize,
                sha256Hash = item.sha256Hash,
                instructions = "",
                detection = d,
                isLikelyDuplicate = item.sha256Hash in existingHashes
            )
        }
        if (additions.isNotEmpty()) {
            _uploadQueue.update { it + additions }
        }
    }

    fun updateQueueItem(localId: String, transform: (UploadQueueItem) -> UploadQueueItem) {
        _uploadQueue.update { list -> list.map { if (it.localId == localId) transform(it) else it } }
    }

    fun removeQueueItem(localId: String) {
        _uploadQueue.update { list -> list.filterNot { it.localId == localId } }
    }

    fun clearQueue() {
        _uploadQueue.value = emptyList()
    }

    fun submitUploadQueue() {
        val items = _uploadQueue.value.filter { it.uploadState != "SUCCESS" }
        if (items.isEmpty()) {
            showMessage("No pending items in upload queue.")
            return
        }
        if (userProfile.value?.suspended == true || userProfile.value?.uploadRestricted == true) {
            showMessage("Your upload privileges are currently restricted by an administrator.")
            return
        }
        viewModelScope.launch {
            _isUploading.value = true
            var successCount = 0
            var failCount = 0
            for (item in items) {
                updateQueueItem(item.localId) { it.copy(uploadState = "UPLOADING") }
                val b64 = item.rawBytes?.let { Base64.encodeToString(it, Base64.NO_WRAP) }
                val res = repository.submitConfiguration(
                    title = item.title,
                    description = item.description,
                    country = item.country,
                    networkProvider = item.networkProvider,
                    vpnApp = item.vpnApp,
                    protocol = item.protocol,
                    deviceCompatibility = item.deviceCompatibility,
                    submissionMode = item.submissionMode,
                    formatType = item.formatType,
                    formatIdentifier = item.formatIdentifier,
                    originalFileName = item.originalFileName,
                    mimeType = item.mimeType,
                    rawText = item.rawText,
                    rawBytesBase64 = b64,
                    fileSizeBytes = item.fileSizeBytes,
                    sha256Hash = item.sha256Hash,
                    instructions = item.instructions
                )
                if (res.isSuccess) {
                    successCount++
                    updateQueueItem(item.localId) { it.copy(uploadState = "SUCCESS") }
                } else {
                    failCount++
                    updateQueueItem(item.localId) { it.copy(uploadState = "FAILED") }
                }
            }
            _isUploading.value = false
            showMessage("Submitted $successCount configuration(s) for approval" +
                if (failCount > 0) " ($failCount failed)." else ".")
        }
    }

    fun loadConfigurationPayload(configId: String) {
        viewModelScope.launch {
            _selectedConfigPayload.value = UiState.Loading
            val result = repository.fetchConfigurationPayload(configId)
            _selectedConfigPayload.value = result.fold(
                onSuccess = { UiState.Success(it) },
                onFailure = { UiState.Error(it.localizedMessage ?: "Failed to load payload") }
            )
        }
    }

    fun decodePayload(config: VpnConfiguration, payload: ConfigurationPayload): DecodeResult {
        val rawBytes = payload.rawBytesBase64?.let {
            try {
                Base64.decode(it, Base64.DEFAULT)
            } catch (_: Exception) {
                null
            }
        }
        return ConfigDecoder.inspect(
            identifier = config.formatIdentifier,
            formatType = config.formatTypeEnum(),
            rawText = payload.rawText,
            rawBytes = rawBytes
        )
    }

    fun recordDownload(config: VpnConfiguration) {
        viewModelScope.launch {
            repository.recordDownload(config)
        }
    }

    fun submitReport(configId: String, configTitle: String, reason: String, details: String) {
        viewModelScope.launch {
            val res = repository.submitReport(configId, configTitle, reason, details)
            showMessage(
                if (res.isSuccess) "Report submitted to moderators."
                else "Failed to submit report: ${res.exceptionOrNull()?.localizedMessage}"
            )
        }
    }

    fun deleteMyConfiguration(configId: String) {
        viewModelScope.launch {
            val res = repository.deleteConfiguration(configId)
            showMessage(
                if (res.isSuccess) "Configuration deleted."
                else "Could not delete configuration."
            )
        }
    }

    fun updatePendingConfiguration(
        configId: String,
        title: String,
        description: String,
        country: String,
        networkProvider: String,
        vpnApp: String,
        protocol: String,
        deviceCompatibility: String,
        instructions: String?
    ) {
        viewModelScope.launch {
            val res = repository.updatePendingConfiguration(
                configId, title, description, country, networkProvider,
                vpnApp, protocol, deviceCompatibility, instructions
            )
            showMessage(
                if (res.isSuccess) "Pending configuration updated."
                else "Failed to update: ${res.exceptionOrNull()?.localizedMessage}"
            )
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(notificationId)
        }
    }

    fun updateDisplayName(name: String) {
        viewModelScope.launch {
            val res = repository.updateDisplayName(name)
            showMessage(if (res.isSuccess) "Profile updated." else "Update failed.")
        }
    }

    // ---- Admin Operations ----

    fun bootstrapFirstSuperAdmin() {
        viewModelScope.launch {
            val res = repository.bootstrapFirstSuperAdmin()
            showMessage(
                if (res.isSuccess) "Super Administrator initialized securely."
                else "Initialization denied: ${res.exceptionOrNull()?.localizedMessage}"
            )
        }
    }

    fun acceptAdminInvitation(invitation: AdminInvitation) {
        viewModelScope.launch {
            val res = repository.acceptAdminInvitation(invitation)
            showMessage(
                if (res.isSuccess) "Administrator role activated (${invitation.role})."
                else "Could not accept invitation: ${res.exceptionOrNull()?.localizedMessage}"
            )
        }
    }

    fun moderateConfiguration(
        config: VpnConfiguration,
        newStatus: ConfigStatus,
        verified: Boolean,
        note: String
    ) {
        viewModelScope.launch {
            val res = repository.moderateConfiguration(config, newStatus, verified, note)
            showMessage(
                if (res.isSuccess) "Updated \"${config.title}\" to ${newStatus.label}."
                else "Moderation failed: ${res.exceptionOrNull()?.localizedMessage}"
            )
        }
    }

    fun upsertFormatEntry(entry: FormatRegistryEntry, isNew: Boolean) {
        viewModelScope.launch {
            val res = repository.upsertFormatEntry(entry, isNew)
            showMessage(
                if (res.isSuccess) "Format registry saved (${entry.identifier})."
                else "Failed to save format: ${res.exceptionOrNull()?.localizedMessage}"
            )
        }
    }

    fun deleteFormatEntry(formatId: String) {
        viewModelScope.launch {
            val res = repository.deleteFormatEntry(formatId)
            showMessage(if (res.isSuccess) "Custom format removed." else "Delete failed.")
        }
    }

    fun updateUserModeration(targetUid: String, suspended: Boolean, uploadRestricted: Boolean) {
        viewModelScope.launch {
            val res = repository.updateUserModeration(targetUid, suspended, uploadRestricted)
            showMessage(if (res.isSuccess) "User privileges updated." else "Update failed.")
        }
    }

    fun createAdminInvitation(email: String, role: AdminRoleType) {
        viewModelScope.launch {
            val res = repository.createAdminInvitation(email, role)
            showMessage(
                if (res.isSuccess) "Invitation sent to $email."
                else "Failed: ${res.exceptionOrNull()?.localizedMessage}"
            )
        }
    }

    fun updateAdminRole(targetUid: String, role: AdminRoleType) {
        viewModelScope.launch {
            val res = repository.updateAdminRole(targetUid, role)
            showMessage(if (res.isSuccess) "Role updated." else "Role update failed.")
        }
    }

    fun revokeAdminRole(targetUid: String) {
        viewModelScope.launch {
            val res = repository.revokeAdminRole(targetUid)
            showMessage(
                if (res.isSuccess) "Administrator privileges revoked."
                else "Revoke failed: ${res.exceptionOrNull()?.localizedMessage}"
            )
        }
    }

    fun savePlatformSettings(settings: PlatformSettings) {
        viewModelScope.launch {
            val res = repository.savePlatformSettings(settings)
            showMessage(if (res.isSuccess) "Platform settings saved." else "Save failed.")
        }
    }

    fun createAnnouncement(title: String, body: String, severity: String) {
        viewModelScope.launch {
            val res = repository.createAnnouncement(title, body, severity)
            showMessage(if (res.isSuccess) "Announcement published." else "Failed to post announcement.")
        }
    }

    fun deleteAnnouncement(id: String) {
        viewModelScope.launch {
            val res = repository.deleteAnnouncement(id)
            showMessage(if (res.isSuccess) "Announcement deleted." else "Failed to delete announcement.")
        }
    }

    fun resolveReport(report: ConfigReport, status: String, note: String) {
        viewModelScope.launch {
            val res = repository.resolveReport(report, status, note)
            showMessage(if (res.isSuccess) "Report marked $status." else "Failed to update report.")
        }
    }
}
