package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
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
import com.example.data.model.UserNotification
import com.example.data.model.UserProfile
import com.example.data.model.VpnConfiguration
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class KingAmigoRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun generateSafeId(prefix: String): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(20)}"

    private fun <T> Flow<T>.guardFirestoreStream(operationType: OperationType, path: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && auth.currentUser != null) {
                handleFirestoreError(exceptionToLog, operationType, path)
            }
            throw error
        }

    // ---- Realtime Observers ----

    fun observeApprovedConfigurations(): Flow<List<VpnConfiguration>> {
        if (auth.currentUser?.uid.isNullOrBlank()) return flowOf(emptyList())
        return db.collection("configurations")
            .whereEqualTo("status", "APPROVED")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    VpnConfiguration::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .guardFirestoreStream(OperationType.LIST, "configurations[APPROVED]")
    }

    fun observeMyConfigurations(userId: String): Flow<List<VpnConfiguration>> {
        if (userId.isBlank()) return flowOf(emptyList())
        return db.collection("configurations")
            .whereEqualTo("uploaderId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    VpnConfiguration::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .guardFirestoreStream(OperationType.LIST, "configurations[uploaderId=$userId]")
    }

    fun observeAllConfigurationsForAdmin(): Flow<List<VpnConfiguration>> {
        if (auth.currentUser?.uid.isNullOrBlank()) return flowOf(emptyList())
        return db.collection("configurations")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    VpnConfiguration::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .guardFirestoreStream(OperationType.LIST, "configurations[ALL]")
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> {
        if (userId.isBlank()) return flowOf(null)
        return db.collection("users").document(userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .guardFirestoreStream(OperationType.GET, "users/$userId")
    }

    fun observeBootstrapStatus(): Flow<AdminBootstrap?> {
        if (auth.currentUser?.uid.isNullOrBlank()) return flowOf(null)
        return db.collection("system_config").document("admin_bootstrap")
            .snapshots()
            .map { snapshot ->
                snapshot.toObject(
                    AdminBootstrap::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .guardFirestoreStream(OperationType.GET, "system_config/admin_bootstrap")
    }

    fun observeMyAdminRole(userId: String): Flow<AdminRole?> {
        if (userId.isBlank()) return flowOf(null)
        return db.collection("admin_roles").document(userId)
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) null
                else snapshot.toObject(
                    AdminRole::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .guardFirestoreStream(OperationType.GET, "admin_roles/$userId")
    }

    fun observePendingInvitationsForEmail(email: String): Flow<List<AdminInvitation>> {
        if (email.isBlank() || auth.currentUser?.uid.isNullOrBlank()) return flowOf(emptyList())
        return db.collection("admin_invitations")
            .whereEqualTo("targetEmail", email)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    AdminInvitation::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).filter { it.status == "PENDING" }
            }
            .guardFirestoreStream(OperationType.LIST, "admin_invitations[email]")
    }

    fun observeFormatRegistry(): Flow<List<FormatRegistryEntry>> {
        if (auth.currentUser?.uid.isNullOrBlank()) return flowOf(emptyList())
        return db.collection("format_registry")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    FormatRegistryEntry::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).map { it.copy(isCustom = true) }
            }
            .guardFirestoreStream(OperationType.LIST, "format_registry")
    }

    fun observePlatformSettings(): Flow<PlatformSettings> {
        if (auth.currentUser?.uid.isNullOrBlank()) return flowOf(PlatformSettings())
        return db.collection("platform_settings").document("global")
            .snapshots()
            .map { snapshot ->
                snapshot.toObject(
                    PlatformSettings::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: PlatformSettings()
            }
            .guardFirestoreStream(OperationType.GET, "platform_settings/global")
    }

    fun observeAnnouncements(): Flow<List<Announcement>> {
        if (auth.currentUser?.uid.isNullOrBlank()) return flowOf(emptyList())
        return db.collection("announcements")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    Announcement::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .guardFirestoreStream(OperationType.LIST, "announcements")
    }

    fun observeMyNotifications(userId: String): Flow<List<UserNotification>> {
        if (userId.isBlank()) return flowOf(emptyList())
        return db.collection("notifications")
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    UserNotification::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .guardFirestoreStream(OperationType.LIST, "notifications[userId=$userId]")
    }

    fun observeMyDownloads(userId: String): Flow<List<DownloadEvent>> {
        if (userId.isBlank()) return flowOf(emptyList())
        return db.collection("downloads")
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    DownloadEvent::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .guardFirestoreStream(OperationType.LIST, "downloads[userId=$userId]")
    }

    fun observeAllReportsForAdmin(): Flow<List<ConfigReport>> {
        if (auth.currentUser?.uid.isNullOrBlank()) return flowOf(emptyList())
        return db.collection("reports")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    ConfigReport::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .guardFirestoreStream(OperationType.LIST, "reports[ALL]")
    }

    fun observeAllUsersForAdmin(): Flow<List<UserProfile>> {
        if (auth.currentUser?.uid.isNullOrBlank()) return flowOf(emptyList())
        return db.collection("users")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .guardFirestoreStream(OperationType.LIST, "users[ALL]")
    }

    fun observeAllAdminRolesForAdmin(): Flow<List<AdminRole>> {
        if (auth.currentUser?.uid.isNullOrBlank()) return flowOf(emptyList())
        return db.collection("admin_roles")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    AdminRole::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .guardFirestoreStream(OperationType.LIST, "admin_roles[ALL]")
    }

    fun observeAllInvitationsForAdmin(): Flow<List<AdminInvitation>> {
        if (auth.currentUser?.uid.isNullOrBlank()) return flowOf(emptyList())
        return db.collection("admin_invitations")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    AdminInvitation::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .guardFirestoreStream(OperationType.LIST, "admin_invitations[ALL]")
    }

    fun observeActivityLogsForAdmin(): Flow<List<ActivityLog>> {
        if (auth.currentUser?.uid.isNullOrBlank()) return flowOf(emptyList())
        return db.collection("activity_logs")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(100)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    ActivityLog::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .guardFirestoreStream(OperationType.LIST, "activity_logs")
    }

    // ---- User & Auth Profile Actions ----

    suspend fun ensureUserProfile(): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/${user.uid}"
        return try {
            val docRef = db.collection("users").document(user.uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val display = (user.displayName?.takeIf { it.isNotBlank() } ?: user.email?.substringBefore("@") ?: "User").take(80)
                val email = (user.email ?: "user@example.com").take(150)
                val payload = mapOf(
                    "userId" to user.uid,
                    "displayName" to display,
                    "email" to email,
                    "photoUrl" to user.photoUrl?.toString()?.take(500),
                    "suspended" to false,
                    "uploadRestricted" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDisplayName(newName: String): Result<Unit> {
        val clean = newName.trim()
        require(clean.length in 1..80) { "Display name must be 1 to 80 characters." }
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to clean,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ---- One-Time Atomic Super Admin Bootstrap & Invitations ----

    suspend fun bootstrapFirstSuperAdmin(): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Must be signed in"))
        val email = user.email ?: return Result.failure(IllegalStateException("Verified Google email required"))
        val path = "system_config/admin_bootstrap"
        return try {
            val batch = db.batch()
            val bootstrapRef = db.collection("system_config").document("admin_bootstrap")
            val roleRef = db.collection("admin_roles").document(user.uid)

            val display = (user.displayName?.takeIf { it.isNotBlank() } ?: email.substringBefore("@")).take(80)
            batch.set(
                bootstrapRef,
                mapOf(
                    "initialized" to true,
                    "superAdminUid" to user.uid,
                    "ownerEmail" to email,
                    "initializedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                roleRef,
                mapOf(
                    "userId" to user.uid,
                    "email" to email.take(150),
                    "displayName" to display,
                    "role" to AdminRoleType.SUPER_ADMIN.name,
                    "grantedBy" to user.uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            // Best-effort audit log now that admin_roles/{uid} exists
            runCatching {
                db.collection("activity_logs").document(generateSafeId("log")).set(
                    mapOf(
                        "actorId" to user.uid,
                        "actorName" to display,
                        "action" to "BOOTSTRAP_SUPER_ADMIN",
                        "targetType" to "admin_roles",
                        "targetId" to user.uid,
                        "details" to "One-time Super Administrator initialization completed",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun acceptAdminInvitation(invitation: AdminInvitation): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Must be signed in"))
        val email = user.email ?: return Result.failure(IllegalStateException("Email required"))
        val path = "admin_invitations/${invitation.id}"
        return try {
            val batch = db.batch()
            val inviteRef = db.collection("admin_invitations").document(invitation.id)
            val roleRef = db.collection("admin_roles").document(user.uid)
            val display = (user.displayName?.takeIf { it.isNotBlank() } ?: email.substringBefore("@")).take(80)

            batch.update(
                inviteRef,
                mapOf(
                    "status" to "ACCEPTED",
                    "acceptedByUid" to user.uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                roleRef,
                mapOf(
                    "userId" to user.uid,
                    "email" to email.take(150),
                    "displayName" to display,
                    "role" to invitation.role,
                    "grantedBy" to invitation.invitedBy,
                    "inviteId" to invitation.id,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // ---- Configurations Submission, Inspection, Download, Deletion ----

    suspend fun submitConfiguration(
        title: String,
        description: String,
        country: String,
        networkProvider: String,
        vpnApp: String,
        protocol: String,
        deviceCompatibility: String,
        submissionMode: SubmissionMode,
        formatType: FormatType,
        formatIdentifier: String,
        originalFileName: String?,
        mimeType: String?,
        rawText: String?,
        rawBytesBase64: String?,
        fileSizeBytes: Long,
        sha256Hash: String,
        instructions: String?
    ): Result<String> {
        var path = "configurations"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim()
            require(cleanTitle.length in 3..120) { "Title must be between 3 and 120 characters." }
            require(fileSizeBytes in 0..524288L) { "Configuration exceeds 512 KB limit." }
            require(sha256Hash.length == 64) { "Invalid SHA-256 hash." }

            val configId = generateSafeId("cfg")
            path = "configurations/$configId"
            val userDisplay = (auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
                ?: auth.currentUser?.email?.substringBefore("@")
                ?: "Contributor").take(80)

            val configPayload = mapOf(
                "uploaderId" to uid,
                "uploaderName" to userDisplay,
                "title" to cleanTitle,
                "description" to description.trim().take(1000),
                "country" to country.trim().take(60),
                "networkProvider" to networkProvider.trim().take(60),
                "vpnApp" to vpnApp.trim().take(60),
                "protocol" to protocol.trim().take(40),
                "deviceCompatibility" to deviceCompatibility.trim().take(80),
                "submissionMode" to submissionMode.name,
                "formatType" to formatType.name,
                "formatIdentifier" to formatIdentifier.trim().take(60),
                "originalFileName" to originalFileName?.take(180),
                "fileSizeBytes" to fileSizeBytes,
                "sha256Hash" to sha256Hash,
                "instructions" to instructions?.trim()?.takeIf { it.isNotEmpty() }?.take(1500),
                "status" to ConfigStatus.PENDING.name,
                "verified" to false,
                "downloadCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            val dataPayload = mapOf(
                "uploaderId" to uid,
                "submissionMode" to submissionMode.name,
                "originalFileName" to originalFileName?.take(180),
                "mimeType" to mimeType?.take(100),
                "rawText" to rawText?.take(200000),
                "rawBytesBase64" to rawBytesBase64?.take(720000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            val batch = db.batch()
            batch.set(db.collection("configurations").document(configId), configPayload)
            batch.set(db.collection("configuration_payloads").document(configId), dataPayload)
            batch.commit().await()
            Result.success(configId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePendingConfiguration(
        configId: String,
        title: String,
        description: String,
        country: String,
        networkProvider: String,
        vpnApp: String,
        protocol: String,
        deviceCompatibility: String,
        instructions: String?
    ): Result<Unit> {
        val path = "configurations/$configId"
        return try {
            requireUserId()
            val cleanTitle = title.trim()
            require(cleanTitle.length in 3..120) { "Title must be between 3 and 120 characters." }
            val updates = mapOf(
                "title" to cleanTitle,
                "description" to description.trim().take(1000),
                "country" to country.trim().take(60),
                "networkProvider" to networkProvider.trim().take(60),
                "vpnApp" to vpnApp.trim().take(60),
                "protocol" to protocol.trim().take(40),
                "deviceCompatibility" to deviceCompatibility.trim().take(80),
                "instructions" to (instructions?.trim()?.take(1500) ?: ""),
                "status" to ConfigStatus.PENDING.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("configurations").document(configId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteConfiguration(configId: String): Result<Unit> {
        val path = "configurations/$configId"
        return try {
            requireUserId()
            val batch = db.batch()
            batch.delete(db.collection("configurations").document(configId))
            batch.delete(db.collection("configuration_payloads").document(configId))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchConfigurationPayload(configId: String): Result<ConfigurationPayload> {
        val path = "configuration_payloads/$configId"
        return try {
            requireUserId()
            val snap = db.collection("configuration_payloads").document(configId).get().await()
            val payload = snap.toObject(
                ConfigurationPayload::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: return Result.failure(IllegalStateException("Configuration payload not found."))
            Result.success(payload)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun recordDownload(config: VpnConfiguration): Result<Unit> {
        val path = "configurations/${config.id}"
        return try {
            val uid = requireUserId()
            val downloadId = generateSafeId("dl")
            val batch = db.batch()
            batch.update(
                db.collection("configurations").document(config.id),
                mapOf(
                    "downloadCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("downloads").document(downloadId),
                mapOf(
                    "userId" to uid,
                    "configId" to config.id,
                    "configTitle" to config.title.take(120),
                    "formatIdentifier" to config.formatIdentifier.take(60),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitReport(
        configId: String,
        configTitle: String,
        reason: String,
        details: String
    ): Result<Unit> {
        val reportId = generateSafeId("rpt")
        val path = "reports/$reportId"
        return try {
            val uid = requireUserId()
            db.collection("reports").document(reportId).set(
                mapOf(
                    "configId" to configId,
                    "configTitle" to configTitle.take(120),
                    "reporterId" to uid,
                    "reason" to reason.trim().take(80),
                    "details" to details.trim().take(1000),
                    "status" to "OPEN",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        val path = "notifications/$notificationId"
        return try {
            requireUserId()
            db.collection("notifications").document(notificationId)
                .update("read", true)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ---- Admin & Moderator Operations ----

    suspend fun moderateConfiguration(
        config: VpnConfiguration,
        newStatus: ConfigStatus,
        verified: Boolean,
        note: String
    ): Result<Unit> {
        val path = "configurations/${config.id}"
        return try {
            val uid = requireUserId()
            val actorName = (auth.currentUser?.displayName ?: "Admin").take(80)
            val batch = db.batch()
            val updates = mutableMapOf<String, Any>(
                "status" to newStatus.name,
                "verified" to verified,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (note.isNotBlank()) {
                updates["moderationNote"] = note.trim().take(500)
            }
            batch.update(db.collection("configurations").document(config.id), updates)

            // Notify uploader
            val notifId = generateSafeId("notif")
            batch.set(
                db.collection("notifications").document(notifId),
                mapOf(
                    "userId" to config.uploaderId,
                    "title" to "Config ${newStatus.label}",
                    "message" to ("\"${config.title}\" status changed to ${newStatus.label}." +
                        if (note.isNotBlank()) " Note: ${note.trim()}" else "").take(500),
                    "type" to newStatus.name,
                    "relatedConfigId" to config.id,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            // Audit log
            val logId = generateSafeId("log")
            batch.set(
                db.collection("activity_logs").document(logId),
                mapOf(
                    "actorId" to uid,
                    "actorName" to actorName,
                    "action" to "MODERATE_${newStatus.name}",
                    "targetType" to "configurations",
                    "targetId" to config.id,
                    "details" to "Set ${config.title} to ${newStatus.name} (verified=$verified)".take(500),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertFormatEntry(entry: FormatRegistryEntry, isNew: Boolean): Result<Unit> {
        val docId = if (isNew || entry.id.isBlank()) {
            val clean = entry.identifier.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifEmpty { "fmt" }
            "${if (entry.formatType == FormatType.EXTENSION.name) "ext" else "uri"}_$clean"
        } else {
            entry.id
        }
        val path = "format_registry/$docId"
        return try {
            val uid = requireUserId()
            val actorName = (auth.currentUser?.displayName ?: "Admin").take(80)
            val batch = db.batch()
            val docRef = db.collection("format_registry").document(docId)
            if (isNew) {
                val payload = mapOf(
                    "formatType" to entry.formatType,
                    "identifier" to entry.identifier.trim().take(60),
                    "displayName" to entry.displayName.trim().take(80),
                    "family" to entry.family.trim().take(60),
                    "protocol" to entry.protocol.trim().take(60),
                    "description" to entry.description.trim().take(400),
                    "acceptsFile" to entry.acceptsFile,
                    "acceptsText" to entry.acceptsText,
                    "enabled" to entry.enabled,
                    "documentation" to entry.documentation?.trim()?.takeIf { it.isNotEmpty() }?.take(800),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                batch.set(docRef, payload)
            } else {
                val updates = mapOf(
                    "formatType" to entry.formatType,
                    "identifier" to entry.identifier.trim().take(60),
                    "displayName" to entry.displayName.trim().take(80),
                    "family" to entry.family.trim().take(60),
                    "protocol" to entry.protocol.trim().take(60),
                    "description" to entry.description.trim().take(400),
                    "acceptsFile" to entry.acceptsFile,
                    "acceptsText" to entry.acceptsText,
                    "enabled" to entry.enabled,
                    "documentation" to (entry.documentation?.trim()?.take(800) ?: ""),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.update(docRef, updates)
            }
            batch.set(
                db.collection("activity_logs").document(generateSafeId("log")),
                mapOf(
                    "actorId" to uid,
                    "actorName" to actorName,
                    "action" to if (isNew) "ADD_FORMAT" else "UPDATE_FORMAT",
                    "targetType" to "format_registry",
                    "targetId" to docId,
                    "details" to "${entry.identifier} (${entry.family}) enabled=${entry.enabled}".take(500),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteFormatEntry(formatId: String): Result<Unit> {
        val path = "format_registry/$formatId"
        return try {
            requireUserId()
            db.collection("format_registry").document(formatId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserModeration(
        targetUserId: String,
        suspended: Boolean,
        uploadRestricted: Boolean
    ): Result<Unit> {
        val path = "users/$targetUserId"
        return try {
            val uid = requireUserId()
            val actorName = (auth.currentUser?.displayName ?: "Admin").take(80)
            val batch = db.batch()
            batch.update(
                db.collection("users").document(targetUserId),
                mapOf(
                    "suspended" to suspended,
                    "uploadRestricted" to uploadRestricted,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("activity_logs").document(generateSafeId("log")),
                mapOf(
                    "actorId" to uid,
                    "actorName" to actorName,
                    "action" to "UPDATE_USER_ACCESS",
                    "targetType" to "users",
                    "targetId" to targetUserId,
                    "details" to "suspended=$suspended, uploadRestricted=$uploadRestricted",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createAdminInvitation(targetEmail: String, role: AdminRoleType): Result<Unit> {
        require(role != AdminRoleType.SUPER_ADMIN) { "Invitations support ADMIN or MODERATOR roles only." }
        val cleanEmail = targetEmail.trim().lowercase()
        require(cleanEmail.contains("@") && cleanEmail.length in 3..150) { "Enter a valid email address." }
        val inviteId = generateSafeId("inv")
        val path = "admin_invitations/$inviteId"
        return try {
            val uid = requireUserId()
            val actorName = (auth.currentUser?.displayName ?: "Admin").take(80)
            val batch = db.batch()
            batch.set(
                db.collection("admin_invitations").document(inviteId),
                mapOf(
                    "targetEmail" to cleanEmail,
                    "role" to role.name,
                    "invitedBy" to uid,
                    "invitedByName" to actorName,
                    "status" to "PENDING",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("activity_logs").document(generateSafeId("log")),
                mapOf(
                    "actorId" to uid,
                    "actorName" to actorName,
                    "action" to "INVITE_ADMIN",
                    "targetType" to "admin_invitations",
                    "targetId" to inviteId,
                    "details" to "Invited $cleanEmail as ${role.name}".take(500),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAdminRole(targetUid: String, role: AdminRoleType): Result<Unit> {
        val path = "admin_roles/$targetUid"
        return try {
            val uid = requireUserId()
            val actorName = (auth.currentUser?.displayName ?: "Super Admin").take(80)
            val batch = db.batch()
            batch.update(
                db.collection("admin_roles").document(targetUid),
                mapOf(
                    "role" to role.name,
                    "grantedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("activity_logs").document(generateSafeId("log")),
                mapOf(
                    "actorId" to uid,
                    "actorName" to actorName,
                    "action" to "UPDATE_ADMIN_ROLE",
                    "targetType" to "admin_roles",
                    "targetId" to targetUid,
                    "details" to "Updated role to ${role.name}",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun revokeAdminRole(targetUid: String): Result<Unit> {
        val path = "admin_roles/$targetUid"
        return try {
            val uid = requireUserId()
            require(targetUid != uid) { "Cannot revoke your own Super Administrator role." }
            val actorName = (auth.currentUser?.displayName ?: "Super Admin").take(80)
            val batch = db.batch()
            batch.delete(db.collection("admin_roles").document(targetUid))
            batch.set(
                db.collection("activity_logs").document(generateSafeId("log")),
                mapOf(
                    "actorId" to uid,
                    "actorName" to actorName,
                    "action" to "REVOKE_ADMIN_ROLE",
                    "targetType" to "admin_roles",
                    "targetId" to targetUid,
                    "details" to "Revoked administrator privileges",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun savePlatformSettings(settings: PlatformSettings): Result<Unit> {
        val path = "platform_settings/global"
        return try {
            val uid = requireUserId()
            val actorName = (auth.currentUser?.displayName ?: "Admin").take(80)
            val batch = db.batch()
            batch.set(
                db.collection("platform_settings").document("global"),
                mapOf(
                    "siteName" to settings.siteName.trim().take(80),
                    "siteDescription" to settings.siteDescription.trim().take(500),
                    "maxUploadKb" to settings.maxUploadKb.coerceIn(16L, 512L),
                    "publicDownloadsEnabled" to settings.publicDownloadsEnabled,
                    "requireApproval" to settings.requireApproval,
                    "maintenanceMode" to settings.maintenanceMode,
                    "countries" to settings.countries.take(100),
                    "networkProviders" to settings.networkProviders.take(300),
                    "vpnApplications" to settings.vpnApplications.take(100),
                    "protocols" to settings.protocols.take(50),
                    "supportedDevices" to settings.supportedDevices.take(30),
                    "supportEmail" to settings.supportEmail.trim().take(150),
                    "telegramUrl" to settings.telegramUrl.trim().take(250),
                    "whatsappUrl" to settings.whatsappUrl.trim().take(250),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("activity_logs").document(generateSafeId("log")),
                mapOf(
                    "actorId" to uid,
                    "actorName" to actorName,
                    "action" to "UPDATE_PLATFORM_SETTINGS",
                    "targetType" to "platform_settings",
                    "targetId" to "global",
                    "details" to "Updated site settings, markets, and upload limits",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun createAnnouncement(title: String, body: String, severity: String): Result<Unit> {
        val id = generateSafeId("ann")
        val path = "announcements/$id"
        return try {
            val uid = requireUserId()
            val actorName = (auth.currentUser?.displayName ?: "Admin").take(80)
            db.collection("announcements").document(id).set(
                mapOf(
                    "title" to title.trim().take(120),
                    "body" to body.trim().take(1000),
                    "severity" to severity,
                    "active" to true,
                    "authorId" to uid,
                    "authorName" to actorName,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAnnouncement(announcementId: String): Result<Unit> {
        val path = "announcements/$announcementId"
        return try {
            requireUserId()
            db.collection("announcements").document(announcementId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun resolveReport(
        report: ConfigReport,
        newStatus: String,
        resolutionNote: String
    ): Result<Unit> {
        val path = "reports/${report.id}"
        return try {
            val uid = requireUserId()
            val actorName = (auth.currentUser?.displayName ?: "Moderator").take(80)
            val batch = db.batch()
            batch.update(
                db.collection("reports").document(report.id),
                mapOf(
                    "status" to newStatus,
                    "resolutionNote" to resolutionNote.trim().take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("notifications").document(generateSafeId("notif")),
                mapOf(
                    "userId" to report.reporterId,
                    "title" to "Report $newStatus",
                    "message" to "Your report on \"${report.configTitle}\" was marked $newStatus. ${resolutionNote.trim()}".take(500),
                    "type" to "REPORT_UPDATE",
                    "relatedConfigId" to report.configId,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("activity_logs").document(generateSafeId("log")),
                mapOf(
                    "actorId" to uid,
                    "actorName" to actorName,
                    "action" to "RESOLVE_REPORT",
                    "targetType" to "reports",
                    "targetId" to report.id,
                    "details" to "Marked report $newStatus on ${report.configTitle}".take(500),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
