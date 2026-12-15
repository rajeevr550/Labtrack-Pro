package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.automirrored.outlined.ListAlt
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Biotech
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.example.data.repository.FirestoreLabRepository
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DoctorStatementScreen
import com.example.ui.screens.MastersSettingsScreen
import com.example.ui.screens.NewSampleScreen
import com.example.ui.screens.ReceiptPreviewDialog
import com.example.ui.screens.TrackingScreen
import com.example.ui.screens.signOutUser
import com.example.ui.theme.ClinicalTeal
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.EmeraldSuccessBg
import com.example.ui.theme.LabTrackTheme
import com.example.ui.viewmodel.LabViewModel
import com.example.ui.viewmodel.SyncState
import com.example.util.AppUpdateChecker
import com.example.util.AppUpdateInfo
import com.example.util.UpdateCheckResult
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

object Routes {
    const val DASHBOARD = "dashboard"
    const val TRACKING = "tracking"
    const val NEW_ENTRY = "new_entry"
    const val MASTERS = "masters"
}

private data class NavDestinationItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LabTrackTheme {
                AppNavigation()
            }
        }
    }
}

private fun authStateFlow(auth: FirebaseAuth): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        trySend(firebaseAuth.currentUser)
    }
    auth.addAuthStateListener(listener)
    trySend(auth.currentUser)
    awaitClose { auth.removeAuthStateListener(listener) }
}

@Composable
fun AppNavigation() {
    val context = LocalContext.current
    val firebaseInitialized = remember(context) {
        FirebaseApp.getApps(context).isNotEmpty() || FirebaseApp.initializeApp(context) != null
    }
    if (!firebaseInitialized) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                modifier = Modifier
                    .widthIn(max = 440.dp)
                    .fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f))
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Firebase Config Missing in APK",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "This APK was built without app/google-services.json. Add google-services.json to GitHub (or set the GOOGLE_SERVICES_JSON secret) and rebuild the APK.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
        return
    }

    val auth = remember { Firebase.auth }
    val currentUser by remember(auth) { authStateFlow(auth) }
        .collectAsStateWithLifecycle(initialValue = auth.currentUser)

    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    var detectedUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }
    var showUpdateDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val result = AppUpdateChecker.checkForUpdate()
        if (result is UpdateCheckResult.UpdateAvailable) {
            detectedUpdate = result.info
            showUpdateDialog = true
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            val viewModel: LabViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        LabViewModel(
                            repository = FirestoreLabRepository(app.applicationContext),
                            currentUserId = user.uid
                        )
                    }
                }
            )
            val syncState by viewModel.syncState.collectAsStateWithLifecycle()

            when (val state = syncState) {
                SyncState.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularProgressIndicator(color = ClinicalTeal)
                            Text(
                                text = "Syncing LabTrack Pro workspace...",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                is SyncState.Error -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Card(
                            modifier = Modifier
                                .widthIn(max = 420.dp)
                                .fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f))
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Workspace Sync Error",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                OutlinedButton(
                                    onClick = { signOutUser(credentialManager, scope) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Sign Out & Switch Account")
                                }
                            }
                        }
                    }
                }

                is SyncState.Ready -> {
                    LabTrackApp(
                        viewModel = viewModel,
                        currentUserEmail = user.email.orEmpty(),
                        detectedUpdate = detectedUpdate,
                        onOpenUpdateDialog = { info ->
                            detectedUpdate = info
                            showUpdateDialog = true
                        },
                        onSignOut = { signOutUser(credentialManager, scope) }
                    )
                }
            }
        }
    }

    if (showUpdateDialog) {
        detectedUpdate?.let { info ->
            AlertDialog(
                onDismissRequest = { showUpdateDialog = false },
                modifier = Modifier.testTag("app_update_dialog"),
                icon = {
                    Icon(
                        imageVector = Icons.Default.SystemUpdate,
                        contentDescription = null,
                        tint = ClinicalTeal
                    )
                },
                title = {
                    Text(
                        text = "New Update Available (v${info.versionName})",
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Installed: v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})\n" +
                                "Latest on GitHub: v${info.versionName} (Build ${info.versionCode})" +
                                if (info.publishedAt.isNotBlank()) " • ${info.publishedAt}" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Tap 'Download Update' to download LabTrack-Pro.apk in your browser, then open it and tap 'Update' — your Google login and data stay intact.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val opened = AppUpdateChecker.openApkDownloadInBrowser(context, info.downloadUrl)
                            if (!opened) {
                                AppUpdateChecker.openApkDownloadInBrowser(context, info.releasePageUrl)
                            }
                            showUpdateDialog = false
                        },
                        modifier = Modifier.testTag("download_update_button")
                    ) {
                        Text("Download Update")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { showUpdateDialog = false },
                        modifier = Modifier.testTag("dismiss_update_button")
                    ) {
                        Text("Later")
                    }
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LabTrackApp(
    viewModel: LabViewModel,
    currentUserEmail: String,
    detectedUpdate: AppUpdateInfo?,
    onOpenUpdateDialog: (AppUpdateInfo) -> Unit,
    onSignOut: () -> Unit
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Routes.DASHBOARD

    val snackbarHostState = remember { SnackbarHostState() }
    var requestedMastersTab by remember { mutableStateOf<Int?>(null) }

    val samples by viewModel.samples.collectAsStateWithLifecycle()
    val filteredSamples by viewModel.filteredSamples.collectAsStateWithLifecycle()
    val tests by viewModel.tests.collectAsStateWithLifecycle()
    val doctors by viewModel.doctors.collectAsStateWithLifecycle()
    val doctorPayments by viewModel.doctorPayments.collectAsStateWithLifecycle()
    val partnerLabs by viewModel.partnerLabs.collectAsStateWithLifecycle()
    val centerSettings by viewModel.centerSettings.collectAsStateWithLifecycle()
    val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
    val doctorSummaries by viewModel.doctorReferralSummaries.collectAsStateWithLifecycle()
    val labSummaries by viewModel.labForwardSummaries.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val selectedReceiptSample by viewModel.selectedSampleForReceipt.collectAsStateWithLifecycle()
    val selectedDoctorForStatement by viewModel.selectedDoctorForStatement.collectAsStateWithLifecycle()
    val editingSample by viewModel.editingSample.collectAsStateWithLifecycle()
    val suggestedSampleId by viewModel.suggestedSampleId.collectAsStateWithLifecycle()
    val streamError by viewModel.streamError.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.uiMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(streamError) {
        streamError?.let { msg ->
            snackbarHostState.showSnackbar("Sync alert: $msg")
        }
    }

    val navItems = listOf(
        NavDestinationItem(
            route = Routes.DASHBOARD,
            label = "Overview",
            selectedIcon = Icons.Filled.Dashboard,
            unselectedIcon = Icons.Outlined.Dashboard
        ),
        NavDestinationItem(
            route = Routes.TRACKING,
            label = "Samples",
            selectedIcon = Icons.AutoMirrored.Filled.ListAlt,
            unselectedIcon = Icons.AutoMirrored.Outlined.ListAlt
        ),
        NavDestinationItem(
            route = Routes.NEW_ENTRY,
            label = "New Entry",
            selectedIcon = Icons.Filled.AddCircle,
            unselectedIcon = Icons.Outlined.AddCircleOutline
        ),
        NavDestinationItem(
            route = Routes.MASTERS,
            label = "Masters",
            selectedIcon = Icons.Filled.Settings,
            unselectedIcon = Icons.Outlined.Settings
        )
    )

    fun navigateToRoute(route: String) {
        if (route == Routes.NEW_ENTRY) {
            viewModel.startNewSample()
        }
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = route != Routes.NEW_ENTRY
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 720.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                if (currentRoute != Routes.NEW_ENTRY) {
                    TopAppBar(
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Biotech,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "  LabTrack Pro",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        },
                        actions = {
                            if (detectedUpdate != null) {
                                IconButton(
                                    onClick = { onOpenUpdateDialog(detectedUpdate) },
                                    modifier = Modifier.testTag("topbar_update_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.SystemUpdate,
                                        contentDescription = "New app update available",
                                        tint = EmeraldSuccess
                                    )
                                }
                            }
                            if (centerSettings.joinCode.isNotBlank()) {
                                Surface(
                                    onClick = {
                                        requestedMastersTab = 3
                                        navigateToRoute(Routes.MASTERS)
                                    },
                                    color = EmeraldSuccessBg,
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.padding(end = 12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CloudDone,
                                            contentDescription = "Multi-device cloud sync active",
                                            tint = EmeraldSuccess,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = centerSettings.joinCode,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = EmeraldSuccess,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    )
                }
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        navItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToRoute(item.route) },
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
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        navItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToRoute(item.route) },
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

                NavHost(
                    navController = navController,
                    startDestination = Routes.DASHBOARD,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(Routes.DASHBOARD) {
                        DashboardScreen(
                            metrics = metrics,
                            centerSettings = centerSettings,
                            recentSamples = samples,
                            onNewSampleClick = { navigateToRoute(Routes.NEW_ENTRY) },
                            onNavigateToTracking = { filter ->
                                viewModel.setSelectedFilter(filter)
                                navigateToRoute(Routes.TRACKING)
                            },
                            onNavigateToDoctorCommissions = {
                                requestedMastersTab = 1
                                navigateToRoute(Routes.MASTERS)
                            },
                            onToggleReportDelivery = viewModel::toggleReportDelivery,
                            onOpenReceipt = viewModel::openReceipt
                        )
                    }

                    composable(Routes.TRACKING) {
                        TrackingScreen(
                            allSamples = samples,
                            filteredSamples = filteredSamples,
                            searchQuery = searchQuery,
                            selectedFilter = selectedFilter,
                            centerSettings = centerSettings,
                            onSearchQueryChange = viewModel::setSearchQuery,
                            onFilterChange = viewModel::setSelectedFilter,
                            onToggleReportDelivery = viewModel::toggleReportDelivery,
                            onUpdateDispatchStatus = viewModel::updateDispatchStatus,
                            onCollectBalanceDue = viewModel::collectBalanceDue,
                            onToggleCommissionPaid = viewModel::toggleSampleCommissionPaid,
                            onOpenReceipt = viewModel::openReceipt,
                            onEditSample = { sample ->
                                viewModel.startEditSample(sample)
                                navController.navigate(Routes.NEW_ENTRY) {
                                    launchSingleTop = true
                                }
                            },
                            onChangeSampleId = viewModel::updateSampleId,
                            onDeleteSample = viewModel::deleteSample,
                            onNewSampleClick = { navigateToRoute(Routes.NEW_ENTRY) },
                            onShowMessage = viewModel::emitMessage
                        )
                    }

                    composable(Routes.NEW_ENTRY) {
                        NewSampleScreen(
                            suggestedSampleId = suggestedSampleId,
                            editingSample = editingSample,
                            doctors = doctors,
                            partnerLabs = partnerLabs,
                            testCatalog = tests,
                            onBack = {
                                navController.popBackStack(Routes.DASHBOARD, inclusive = false)
                                navigateToRoute(Routes.TRACKING)
                            },
                            onAddDoctor = viewModel::saveDoctor,
                            onAddPartnerLab = viewModel::savePartnerLab,
                            onAddCatalogTest = viewModel::saveTest,
                            onSaveSample = { record, openReceipt ->
                                viewModel.saveSample(record, openReceiptAfterSave = openReceipt) {
                                    navigateToRoute(Routes.TRACKING)
                                }
                            }
                        )
                    }

                    composable(Routes.MASTERS) {
                        MastersSettingsScreen(
                            tests = tests,
                            doctorSummaries = doctorSummaries,
                            labSummaries = labSummaries,
                            centerSettings = centerSettings,
                            currentUserId = viewModel.currentUserId,
                            currentUserEmail = currentUserEmail,
                            detectedUpdate = detectedUpdate,
                            onOpenUpdateDialog = onOpenUpdateDialog,
                            initialTab = requestedMastersTab ?: 0,
                            onConsumeInitialTab = { requestedMastersTab = null },
                            onSaveTest = { test -> viewModel.saveTest(test) },
                            onDeleteTest = viewModel::deleteTest,
                            onSaveDoctor = { doc -> viewModel.saveDoctor(doc) },
                            onDeleteDoctor = viewModel::deleteDoctor,
                            onSettleDoctorCommission = { doc -> viewModel.settleDoctorCommission(doc) },
                            onManualPayDoctor = { doc, amount, mode, notes ->
                                viewModel.recordManualDoctorPayment(doc, amount, mode, notes)
                            },
                            onOpenDoctorStatement = viewModel::openDoctorStatement,
                            onSaveLab = { lab -> viewModel.savePartnerLab(lab) },
                            onDeleteLab = viewModel::deletePartnerLab,
                            onSaveCenterSettings = viewModel::saveCenterSettings,
                            onJoinCenterByCode = viewModel::joinCenterByCode,
                            onSwitchToOwnCenter = viewModel::switchToOwnCenter,
                            onSignOut = onSignOut,
                            onGenerateCsv = viewModel::generateCsvContent,
                            onGenerateBackupJson = viewModel::generateBackupJson,
                            onRestoreBackupJson = viewModel::restoreFromBackupJson,
                            onShowMessage = viewModel::emitMessage
                        )
                    }
                }
            }
        }
    }

        selectedReceiptSample?.let { sample ->
            ReceiptPreviewDialog(
                sample = sample,
                center = centerSettings,
                onDismiss = viewModel::closeReceipt,
                onError = viewModel::emitMessage
            )
        }

        selectedDoctorForStatement?.let { doc ->
            val currentDoc = doctors.firstOrNull { it.id == doc.id } ?: doc
            val doctorSamples = samples.filter {
                it.doctorId == currentDoc.id || it.doctorName == currentDoc.name
            }
            val currentDoctorPayments = doctorPayments.filter {
                it.doctorId == currentDoc.id || (it.doctorId.isBlank() && it.doctorName == currentDoc.name)
            }
            DoctorStatementScreen(
                doctor = currentDoc,
                center = centerSettings,
                doctorSamples = doctorSamples,
                doctorPayments = currentDoctorPayments,
                onToggleCaseCommission = viewModel::toggleSampleCommissionPaid,
                onSettlePendingCases = { pendingCases, pendingAmount ->
                    viewModel.settleDoctorCommission(
                        doctor = currentDoc,
                        targetSamples = pendingCases,
                        targetPendingAmount = pendingAmount
                    )
                },
                onRecordManualPayment = { amount, mode, notes ->
                    viewModel.recordManualDoctorPayment(currentDoc, amount, mode, notes)
                },
                onDeleteManualPayment = viewModel::deleteDoctorPayment,
                onDismiss = viewModel::closeDoctorStatement,
                onError = viewModel::emitMessage
            )
        }
    }
}
