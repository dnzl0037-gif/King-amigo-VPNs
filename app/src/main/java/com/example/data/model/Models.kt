package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class AdminRoleType(val displayName: String) {
    SUPER_ADMIN("Super Administrator"),
    ADMIN("Administrator"),
    MODERATOR("Moderator");

    companion object {
        fun fromRaw(raw: String?): AdminRoleType? =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
    }
}

enum class ConfigStatus(val label: String) {
    PENDING("Pending Approval"),
    APPROVED("Approved"),
    CHANGES_REQUESTED("Changes Requested"),
    REJECTED("Rejected"),
    REMOVED("Removed");

    companion object {
        fun fromRaw(raw: String?): ConfigStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class SubmissionMode(val label: String) {
    FILE("File Upload"),
    TEXT("Text / URI Link");

    companion object {
        fun fromRaw(raw: String?): SubmissionMode =
            entries.firstOrNull { it.name == raw } ?: TEXT
    }
}

enum class FormatType(val label: String) {
    EXTENSION("File Extension"),
    URI_SCHEME("URI Scheme"),
    UNKNOWN("Unknown Format");

    companion object {
        fun fromRaw(raw: String?): FormatType =
            entries.firstOrNull { it.name == raw } ?: UNKNOWN
    }
}

enum class ReportStatus(val label: String) {
    OPEN("Open"),
    RESOLVED("Resolved"),
    DISMISSED("Dismissed");

    companion object {
        fun fromRaw(raw: String?): ReportStatus =
            entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

enum class AnnouncementSeverity(val label: String) {
    INFO("Info"),
    WARNING("Warning"),
    CRITICAL("Critical");

    companion object {
        fun fromRaw(raw: String?): AnnouncementSeverity =
            entries.firstOrNull { it.name == raw } ?: INFO
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val suspended: Boolean = false,
    val uploadRestricted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminBootstrap(
    @DocumentId val id: String = "",
    val initialized: Boolean = false,
    val superAdminUid: String = "",
    val ownerEmail: String = "",
    @ServerTimestamp val initializedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminRole(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val role: String = "MODERATOR",
    val grantedBy: String = "",
    val inviteId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun roleEnum(): AdminRoleType? = AdminRoleType.fromRaw(role)
}

@Keep
@IgnoreExtraProperties
data class AdminInvitation(
    @DocumentId val id: String = "",
    val targetEmail: String = "",
    val role: String = "MODERATOR",
    val invitedBy: String = "",
    val invitedByName: String = "",
    val status: String = "PENDING",
    val acceptedByUid: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VpnConfiguration(
    @DocumentId val id: String = "",
    val uploaderId: String = "",
    val uploaderName: String = "",
    val title: String = "",
    val description: String = "",
    val country: String = "",
    val networkProvider: String = "",
    val vpnApp: String = "",
    val protocol: String = "",
    val deviceCompatibility: String = "",
    val submissionMode: String = "TEXT",
    val formatType: String = "UNKNOWN",
    val formatIdentifier: String = "",
    val originalFileName: String? = null,
    val fileSizeBytes: Long = 0L,
    val sha256Hash: String = "",
    val instructions: String? = null,
    val status: String = "PENDING",
    val verified: Boolean = false,
    val moderationNote: String? = null,
    val downloadCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun statusEnum(): ConfigStatus = ConfigStatus.fromRaw(status)
    fun modeEnum(): SubmissionMode = SubmissionMode.fromRaw(submissionMode)
    fun formatTypeEnum(): FormatType = FormatType.fromRaw(formatType)
}

@Keep
@IgnoreExtraProperties
data class ConfigurationPayload(
    @DocumentId val id: String = "",
    val uploaderId: String = "",
    val submissionMode: String = "TEXT",
    val originalFileName: String? = null,
    val mimeType: String? = null,
    val rawText: String? = null,
    val rawBytesBase64: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FormatRegistryEntry(
    @DocumentId val id: String = "",
    val formatType: String = "EXTENSION",
    val identifier: String = "",
    val displayName: String = "",
    val family: String = "",
    val protocol: String = "",
    val description: String = "",
    val acceptsFile: Boolean = true,
    val acceptsText: Boolean = false,
    val enabled: Boolean = true,
    val documentation: String? = null,
    val isCustom: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun formatTypeEnum(): FormatType = FormatType.fromRaw(formatType)
}

@Keep
@IgnoreExtraProperties
data class PlatformSettings(
    @DocumentId val id: String = "global",
    val siteName: String = "KING AMIGO VPNS",
    val siteDescription: String = "Mobile-first platform to share, inspect, and download VPN configuration files and links.",
    val maxUploadKb: Long = 512L,
    val publicDownloadsEnabled: Boolean = true,
    val requireApproval: Boolean = true,
    val maintenanceMode: Boolean = false,
    val countries: List<String> = DEFAULT_COUNTRIES,
    val networkProviders: List<String> = DEFAULT_NETWORK_PROVIDERS,
    val vpnApplications: List<String> = DEFAULT_VPN_APPS,
    val protocols: List<String> = DEFAULT_PROTOCOLS,
    val supportedDevices: List<String> = DEFAULT_DEVICES,
    val supportEmail: String = "dnzl0037@gmail.com",
    val telegramUrl: String = "https://t.me/kingamigovpns",
    val whatsappUrl: String = "https://whatsapp.com/channel/kingamigovpns",
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun providersForCountry(country: String): List<String> {
        val prefix = "$country|"
        val matched = networkProviders.filter { it.startsWith(prefix, ignoreCase = true) }
            .map { it.substringAfter("|").trim() }
            .filter { it.isNotBlank() }
        return if (matched.isNotEmpty()) matched else networkProviders.map {
            it.substringAfter("|", it).trim()
        }.distinct()
    }

    companion object {
        val DEFAULT_COUNTRIES = listOf("Zimbabwe", "South Africa")
        val DEFAULT_NETWORK_PROVIDERS = listOf(
            "Zimbabwe|Econet",
            "Zimbabwe|NetOne",
            "Zimbabwe|Telecel",
            "South Africa|Vodacom",
            "South Africa|MTN",
            "South Africa|Cell C",
            "South Africa|Telkom",
            "South Africa|Rain"
        )
        val DEFAULT_VPN_APPS = listOf(
            "HTTP Injector", "HTTP Custom", "NapsternetV", "Dark Tunnel",
            "SocksIP", "HA Tunnel Plus", "NetMod", "OpenTunnel",
            "SlipNet", "TLS Tunnel", "LinkLayer VPN", "Mina VPN",
            "Sandok Series", "Renz Series", "Prince Series", "Stark VPN",
            "ZIVPN", "WYR Tunnel", "INT Tunnel", "EUT VPN",
            "NoobDev", "V2Box", "ArMod Tunnel", "Howdy",
            "XrayPB", "Happ", "OpenVPN Connect", "WireGuard",
            "eV2Ray", "HTTP Tweak", "SSC Tunnel", "SylNet"
        )
        val DEFAULT_PROTOCOLS = listOf(
            "VLESS", "VMess", "Trojan", "OpenVPN", "WireGuard",
            "SSH / SSL", "DNSTT / DNS", "HTTP Payload", "Shadowsocks",
            "Socks5", "UDP / Hysteria", "Proprietary Tunnel"
        )
        val DEFAULT_DEVICES = listOf("Android", "iOS", "Windows", "macOS", "Linux", "All Devices")
    }
}

@Keep
@IgnoreExtraProperties
data class Announcement(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val severity: String = "INFO",
    val active: Boolean = true,
    val authorId: String = "",
    val authorName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun severityEnum(): AnnouncementSeverity = AnnouncementSeverity.fromRaw(severity)
}

@Keep
@IgnoreExtraProperties
data class ConfigReport(
    @DocumentId val id: String = "",
    val configId: String = "",
    val configTitle: String = "",
    val reporterId: String = "",
    val reason: String = "",
    val details: String = "",
    val status: String = "OPEN",
    val resolutionNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun statusEnum(): ReportStatus = ReportStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class UserNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val message: String = "",
    val type: String = "INFO",
    val relatedConfigId: String? = null,
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DownloadEvent(
    @DocumentId val id: String = "",
    val userId: String = "",
    val configId: String = "",
    val configTitle: String = "",
    val formatIdentifier: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ActivityLog(
    @DocumentId val id: String = "",
    val actorId: String = "",
    val actorName: String = "",
    val action: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)
