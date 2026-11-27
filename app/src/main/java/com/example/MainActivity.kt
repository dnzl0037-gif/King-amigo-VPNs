package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.auth.signOut
import com.example.data.model.UiState
import com.example.data.repository.KingAmigoRepository
import com.example.ui.screens.AccountAndHubScreen
import com.example.ui.screens.AdminPortalScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ConfigurationDetailScreen
import com.example.ui.screens.ConfigurationsScreen
import com.example.ui.screens.FormatsAndAppsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OfflineSetupScreen
import com.example.ui.screens.UploadScreen
import com.example.ui.theme.KingAmigoTheme
import com.example.ui.viewmodel.KingAmigoViewModel
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

const val ROUTE_HOME = "home"
const val ROUTE_CONFIGURATIONS = "configurations"
const val ROUTE_FORMATS = "formats"
const val ROUTE_UPLOAD = "upload"
const val ROUTE_HUB = "hub"
const val ROUTE_DETAIL = "detail/{configId}"
const val ROUTE_ADMIN = "admin"

private data class TopNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val TOP_NAV_ITEMS = listOf(
    TopNavItem(ROUTE_HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home),
    TopNavItem(ROUTE_CONFIGURATIONS, "Configs", Icons.Filled.Explore, Icons.Outlined.Explore),
    TopNavItem(ROUTE_FORMATS, "Formats", Icons.Filled.Terminal, Icons.Outlined.Terminal),
    TopNavItem(ROUTE_UPLOAD, "Upload", Icons.Filled.CloudUpload, Icons.Outlined.CloudUpload),
    TopNavItem(ROUTE_HUB, "Hub", Icons.Filled.AccountCircle, Icons.Outlined.AccountCircle)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (FirebaseApp.getApps(this).isEmpty()) {
            runCatching { FirebaseApp.initializeApp(this) }
        }
        enableEdgeToEdge()
        setContent {
            KingAmigoTheme {
                AppNavigation()
            }
        }
    }
}

@Composable
fun AppNavigation() {
    val context = LocalContext.current
    var isFirebaseReady by remember {
        mutableStateOf(
            FirebaseApp.getApps(context).isNotEmpty() ||
                runCatching { FirebaseApp.initializeApp(context) != null }.getOrDefault(false)
        )
    }

    if (!isFirebaseReady) {
        OfflineSetupScreen(
            onRetryFirebaseInit = {
                isFirebaseReady = FirebaseApp.getApps(context).isNotEmpty() ||
                    runCatching { FirebaseApp.initializeApp(context) != null }.getOrDefault(false)
            }
        )
        return
    }

    val firebaseAuth = remember { Firebase.auth }
    var currentUser by remember { mutableStateOf(firebaseAuth.currentUser) }

    DisposableEffect(firebaseAuth) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        firebaseAuth.addAuthStateListener(listener)
        onDispose { firebaseAuth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = firebaseAuth.currentUser })
    } else {
        val uid = user.uid
        val email = user.email.orEmpty()
        key(uid) {
            val viewModel: KingAmigoViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        KingAmigoViewModel(
                            repository = KingAmigoRepository(db),
                            currentUserId = uid,
                            currentUserEmail = email
                        )
                    }
                }
            )
            KingAmigoMainShell(viewModel = viewModel)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KingAmigoMainShell(viewModel: KingAmigoViewModel) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_HOME
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val bootstrapStatus by viewModel.bootstrapStatus.collectAsStateWithLifecycle()
    val myAdminRole by viewModel.myAdminRole.collectAsStateWithLifecycle()
    val pendingInvitations by viewModel.pendingInvitations.collectAsStateWithLifecycle()
    val platformSettings by viewModel.platformSettings.collectAsStateWithLifecycle()
    val mergedFormats by viewModel.mergedFormats.collectAsStateWithLifecycle()
    val customFormats by viewModel.customFormats.collectAsStateWithLifecycle()
    val announcements by viewModel.announcements.collectAsStateWithLifecycle()
    val approvedState by viewModel.approvedConfigsState.collectAsStateWithLifecycle()
    val filteredState by viewModel.filteredApprovedConfigs.collectAsStateWithLifecycle()
    val filterState by viewModel.filterState.collectAsStateWithLifecycle()
    val uploadQueue by viewModel.uploadQueue.collectAsStateWithLifecycle()
    val isUploading by viewModel.isUploading.collectAsStateWithLifecycle()
    val myConfigsState by viewModel.myConfigsState.collectAsStateWithLifecycle()
    val myNotifications by viewModel.myNotifications.collectAsStateWithLifecycle()
    val myDownloads by viewModel.myDownloads.collectAsStateWithLifecycle()
    val selectedPayloadState by viewModel.selectedConfigPayload.collectAsStateWithLifecycle()

    val adminAllConfigs by viewModel.adminAllConfigs.collectAsStateWithLifecycle()
    val adminAllReports by viewModel.adminAllReports.collectAsStateWithLifecycle()
    val adminAllUsers by viewModel.adminAllUsers.collectAsStateWithLifecycle()
    val adminAllRoles by viewModel.adminAllRoles.collectAsStateWithLifecycle()
    val adminAllInvitations by viewModel.adminAllInvitations.collectAsStateWithLifecycle()
    val adminActivityLogs by viewModel.adminActivityLogs.collectAsStateWithLifecycle()

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    val isTopLevelRoute = TOP_NAV_ITEMS.any { it.route == currentRoute }

    fun navigateTop(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                if (isTopLevelRoute) {
                    TopAppBar(
                        title = { Text(platformSettings.siteName, maxLines = 1) },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        actions = {
                            FilledTonalButton(
                                onClick = { navController.navigate(ROUTE_ADMIN) },
                                modifier = Modifier
                                    .padding(end = 8.dp)
                                    .testTag("top_bar_admin_button")
                            ) {
                                Icon(
                                    Icons.Default.AdminPanelSettings,
                                    contentDescription = "Admin Portal",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Admin")
                            }
                        }
                    )
                }
            },
            bottomBar = {
                if (isTopLevelRoute && !useNavRail) {
                    NavigationBar {
                        TOP_NAV_ITEMS.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTop(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${item.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isTopLevelRoute && useNavRail) {
                    NavigationRail {
                        TOP_NAV_ITEMS.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTop(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_HOME
                    ) {
                        composable(ROUTE_HOME) {
                            HomeScreen(
                                settings = platformSettings,
                                approvedState = approvedState,
                                announcements = announcements,
                                formats = mergedFormats,
                                onSearchSubmit = { q ->
                                    viewModel.updateFilter { it.copy(query = q) }
                                    navigateTop(ROUTE_CONFIGURATIONS)
                                },
                                onBrowseClick = { newFilter ->
                                    viewModel.updateFilter { newFilter }
                                    navigateTop(ROUTE_CONFIGURATIONS)
                                },
                                onUploadClick = { navigateTop(ROUTE_UPLOAD) },
                                onConfigClick = { cfg -> navController.navigate("detail/${cfg.id}") }
                            )
                        }

                        composable(ROUTE_CONFIGURATIONS) {
                            ConfigurationsScreen(
                                filteredState = filteredState,
                                filterState = filterState,
                                settings = platformSettings,
                                formats = mergedFormats,
                                onUpdateFilter = viewModel::updateFilter,
                                onResetFilters = viewModel::resetFilters,
                                onConfigClick = { cfg -> navController.navigate("detail/${cfg.id}") }
                            )
                        }

                        composable(ROUTE_FORMATS) {
                            FormatsAndAppsScreen(
                                settings = platformSettings,
                                formats = mergedFormats,
                                approvedConfigs = (approvedState as? UiState.Success)?.data.orEmpty(),
                                onBrowseWithFilter = { newFilter ->
                                    viewModel.updateFilter { newFilter }
                                    navigateTop(ROUTE_CONFIGURATIONS)
                                }
                            )
                        }

                        composable(ROUTE_UPLOAD) {
                            UploadScreen(
                                settings = platformSettings,
                                userProfile = userProfile,
                                queue = uploadQueue,
                                isUploading = isUploading,
                                onAddFiles = viewModel::addFilesToUploadQueue,
                                onAddTextLinks = viewModel::addTextLinksToUploadQueue,
                                onUpdateItem = viewModel::updateQueueItem,
                                onRemoveItem = viewModel::removeQueueItem,
                                onClearQueue = viewModel::clearQueue,
                                onSubmitQueue = viewModel::submitUploadQueue,
                                onShowMessage = viewModel::showMessage
                            )
                        }

                        composable(ROUTE_HUB) {
                            AccountAndHubScreen(
                                userProfile = userProfile,
                                currentUserEmail = viewModel.currentUserEmail,
                                adminRole = myAdminRole,
                                settings = platformSettings,
                                customFormats = customFormats,
                                myConfigsState = myConfigsState,
                                notifications = myNotifications,
                                downloads = myDownloads,
                                onOpenConfig = { cfg -> navController.navigate("detail/${cfg.id}") },
                                onEditPending = { cfg, title, desc, instr ->
                                    viewModel.updatePendingConfiguration(
                                        configId = cfg.id,
                                        title = title,
                                        description = desc,
                                        country = cfg.country,
                                        networkProvider = cfg.networkProvider,
                                        vpnApp = cfg.vpnApp,
                                        protocol = cfg.protocol,
                                        deviceCompatibility = cfg.deviceCompatibility,
                                        instructions = instr
                                    )
                                },
                                onDeleteMyConfig = viewModel::deleteMyConfiguration,
                                onMarkNotificationRead = viewModel::markNotificationRead,
                                onUpdateDisplayName = viewModel::updateDisplayName,
                                onOpenAdminPortal = { navController.navigate(ROUTE_ADMIN) },
                                onSignOut = { signOut(credentialManager, scope) }
                            )
                        }

                        composable(ROUTE_DETAIL) { entry ->
                            val configId = entry.arguments?.getString("configId").orEmpty()
                            val allKnown = (approvedState as? UiState.Success)?.data.orEmpty() +
                                (myConfigsState as? UiState.Success)?.data.orEmpty() +
                                adminAllConfigs
                            val config = allKnown.firstOrNull { it.id == configId }
                            if (config == null) {
                                LaunchedEffect(configId) {
                                    navController.popBackStack()
                                }
                            } else {
                                val related = ((approvedState as? UiState.Success)?.data.orEmpty())
                                    .filter {
                                        it.id != config.id &&
                                            (it.country == config.country || it.vpnApp == config.vpnApp)
                                    }
                                    .take(4)
                                ConfigurationDetailScreen(
                                    config = config,
                                    payloadState = selectedPayloadState,
                                    settings = platformSettings,
                                    relatedConfigs = related,
                                    onBack = { navController.popBackStack() },
                                    onLoadPayload = viewModel::loadConfigurationPayload,
                                    onDecode = viewModel::decodePayload,
                                    onRecordDownload = viewModel::recordDownload,
                                    onSubmitReport = viewModel::submitReport,
                                    onShowMessage = viewModel::showMessage,
                                    onSelectRelated = { rel -> navController.navigate("detail/${rel.id}") }
                                )
                            }
                        }

                        composable(ROUTE_ADMIN) {
                            AdminPortalScreen(
                                currentUserEmail = viewModel.currentUserEmail,
                                bootstrapStatus = bootstrapStatus,
                                myAdminRole = myAdminRole,
                                pendingInvitations = pendingInvitations,
                                allConfigs = adminAllConfigs,
                                allReports = adminAllReports,
                                allUsers = adminAllUsers,
                                allAdminRoles = adminAllRoles,
                                allInvitations = adminAllInvitations,
                                activityLogs = adminActivityLogs,
                                mergedFormats = mergedFormats,
                                platformSettings = platformSettings,
                                announcements = announcements,
                                onBack = { navController.popBackStack() },
                                onBootstrapSuperAdmin = viewModel::bootstrapFirstSuperAdmin,
                                onAcceptInvitation = viewModel::acceptAdminInvitation,
                                onModerateConfig = viewModel::moderateConfiguration,
                                onDeleteConfig = viewModel::deleteMyConfiguration,
                                onResolveReport = viewModel::resolveReport,
                                onUpsertFormat = viewModel::upsertFormatEntry,
                                onDeleteFormat = viewModel::deleteFormatEntry,
                                onUpdateUserModeration = viewModel::updateUserModeration,
                                onInviteAdmin = viewModel::createAdminInvitation,
                                onUpdateAdminRole = viewModel::updateAdminRole,
                                onRevokeAdminRole = viewModel::revokeAdminRole,
                                onSaveSettings = viewModel::savePlatformSettings,
                                onCreateAnnouncement = viewModel::createAnnouncement,
                                onDeleteAnnouncement = viewModel::deleteAnnouncement
                            )
                        }
                    }
                }
            }
        }
    }
}
