package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.AccessTimeFilled
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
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
import androidx.compose.runtime.Composable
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
import com.example.data.firebase.FirestoreProvider
import com.example.data.firebase.NetworkMonitor
import com.example.data.firebase.SessionIdentityCache
import com.example.data.firebase.TimeClockRepository
import com.example.data.firebase.authStateFlow
import com.example.data.firebase.signOutUser
import com.example.data.model.ApprovalStatus
import com.example.data.model.CappuccinoRosterDefaults
import com.example.data.model.ShiftStatus
import com.example.notifications.ApprovalNotificationManager
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.NexusLoadingScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.PayStubsScreen
import com.example.ui.screens.PickupChatScreen
import com.example.ui.screens.TimeClockScreen
import com.example.ui.theme.CappuccinoClockTheme
import com.example.ui.viewmodel.TimeClockViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Initialize unlimited offline persistent cache early so data never drops offline
        FirestoreProvider.getInstance(this)
        ApprovalNotificationManager.ensureChannel(this)
        setContent {
            CappuccinoClockTheme {
                CappuccinoClockApp()
            }
        }
    }
}

private enum class AppTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    CLOCK("Clock", Icons.Rounded.AccessTimeFilled, Icons.Outlined.AccessTime, "nav_clock"),
    CHAT("Pick-Up", Icons.Rounded.DirectionsCar, Icons.Outlined.DirectionsCar, "nav_chat"),
    PAYROLL("Pay Stubs", Icons.AutoMirrored.Rounded.ReceiptLong, Icons.AutoMirrored.Outlined.ReceiptLong, "nav_payroll"),
    ADMIN("Admin", Icons.Rounded.AdminPanelSettings, Icons.Outlined.AdminPanelSettings, "nav_admin"),
    ALERTS("Alerts", Icons.Rounded.Notifications, Icons.Outlined.Notifications, "nav_alerts")
}

@Composable
fun CappuccinoClockApp() {
    val context = LocalContext.current
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    var pendingRosterKey by remember {
        mutableStateOf(SessionIdentityCache.getLastRosterKey(context))
    }
    var pendingEmployeeName by remember {
        mutableStateOf(SessionIdentityCache.getLastEmployeeName(context))
    }

    if (user == null) {
        AuthScreen(
            onRosterSelected = { key, name ->
                pendingRosterKey = key
                pendingEmployeeName = name
            },
            onAuthSuccess = {}
        )
    } else {
        val uid = user.uid
        // EXCLUSIVE ADMIN LOCK: ONLY Manuel Cappuccino (verified manutoa1@gmail.com) gets Admin panel access
        val isManuelAdmin = user.isEmailVerified &&
            user.email?.lowercase(Locale.US) == CappuccinoRosterDefaults.MANUEL_ADMIN_EMAIL
        val fallbackName = pendingEmployeeName.ifBlank {
            if (isManuelAdmin) "Manuel Cappuccino"
            else user.displayName?.takeIf { it.isNotBlank() }
                ?: user.email?.substringBefore("@")?.replaceFirstChar { it.uppercase() }
                ?: "Team Member"
        }

        key(uid) {
            AuthenticatedAppShell(
                currentUserId = uid,
                isManuelAdmin = isManuelAdmin,
                initialRosterKey = pendingRosterKey.ifBlank { null },
                initialEmployeeName = fallbackName
            )
        }
    }
}

@Composable
private fun AuthenticatedAppShell(
    currentUserId: String,
    isManuelAdmin: Boolean,
    initialRosterKey: String?,
    initialEmployeeName: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val isOnline by remember(context) { NetworkMonitor.observeOnlineState(context) }
        .collectAsStateWithLifecycle(initialValue = NetworkMonitor.isCurrentlyOnline(context))

    val viewModel: TimeClockViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val db = FirestoreProvider.getInstance(app)
                TimeClockViewModel(
                    repository = TimeClockRepository(db),
                    currentUserId = currentUserId,
                    isManuelAdmin = isManuelAdmin,
                    initialSelectedRosterKey = initialRosterKey
                )
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val myEntriesState by viewModel.myEntriesState.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val pickupMessagesState by viewModel.pickupMessagesState.collectAsStateWithLifecycle()
    val adminRosterState by viewModel.adminRosterState.collectAsStateWithLifecycle()
    val adminEntriesState by viewModel.adminEntriesState.collectAsStateWithLifecycle()
    val myBankDetailsState by viewModel.myBankDetailsState.collectAsStateWithLifecycle()
    val adminBankDetailsState by viewModel.adminBankDetailsState.collectAsStateWithLifecycle()
    val selectedWeekStart by viewModel.selectedWeekStart.collectAsStateWithLifecycle()
    val lastClockedOutEntry by viewModel.lastClockedOutEntry.collectAsStateWithLifecycle()
    val isMutating by viewModel.isMutating.collectAsStateWithLifecycle()
    val isBootstrapping by viewModel.isBootstrapping.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()

    val resolvedProfile = (profileState as? UiState.Success)?.data

    // Cache employee identity locally so Login & Nexus Loading always greet them by name even offline
    LaunchedEffect(resolvedProfile) {
        resolvedProfile?.let { profile ->
            SessionIdentityCache.saveEmployeeIdentity(
                context = context,
                name = profile.fullName,
                email = profile.email,
                rosterKey = profile.rosterKey
            )
        }
    }

    // Nexus Clock In App branded loading screen showing employee's name while profile initializes
    if (isBootstrapping && resolvedProfile == null) {
        NexusLoadingScreen(
            employeeName = initialEmployeeName,
            subtitle = if (isOnline) {
                "Connecting $initialEmployeeName to Cappuccino Family LLC…"
            } else {
                "Loading offline cache for $initialEmployeeName…"
            }
        )
        return
    }

    // Admin tab is NEVER exposed to anyone except Manuel Cappuccino
    val visibleTabs = remember(isManuelAdmin) {
        if (isManuelAdmin) {
            listOf(AppTab.CLOCK, AppTab.CHAT, AppTab.PAYROLL, AppTab.ADMIN, AppTab.ALERTS)
        } else {
            listOf(AppTab.CLOCK, AppTab.CHAT, AppTab.PAYROLL, AppTab.ALERTS)
        }
    }
    var selectedTab by remember { mutableStateOf(AppTab.CLOCK) }

    BackHandler(enabled = selectedTab != AppTab.CLOCK) {
        selectedTab = AppTab.CLOCK
    }

    LaunchedEffect(statusBanner) {
        statusBanner?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }
    LaunchedEffect(errorMessage) {
        errorMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearError()
        }
    }

    // Dispatch local Android notification for newly arriving unread approval alerts
    val dispatchedIds = remember(currentUserId) { mutableSetOf<String>() }
    var initializedNotificationBaseline by remember(currentUserId) { mutableStateOf(false) }
    val notificationsList = (notificationsState as? UiState.Success)?.data.orEmpty()
    LaunchedEffect(notificationsList) {
        if (!initializedNotificationBaseline) {
            notificationsList.forEach { dispatchedIds.add(it.id) }
            initializedNotificationBaseline = true
        } else {
            notificationsList
                .filter { !it.readStatus && it.id.isNotBlank() && dispatchedIds.add(it.id) }
                .forEach { newAlert ->
                    ApprovalNotificationManager.showLocalApprovalAlert(context, newAlert)
                }
        }
    }

    val unreadAlertsCount = notificationsList.count { !it.readStatus }
    val pendingAdminCount = (adminEntriesState as? UiState.Success)?.data.orEmpty().count {
        it.shiftStatusEnum == ShiftStatus.CLOCKED_OUT && it.approvalStatusEnum == ApprovalStatus.PENDING
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        visibleTabs.forEach { tab ->
                            val badgeCount = when (tab) {
                                AppTab.ALERTS -> unreadAlertsCount
                                AppTab.ADMIN -> pendingAdminCount
                                else -> 0
                            }
                            NavigationBarItem(
                                selected = selectedTab == tab,
                                onClick = { selectedTab = tab },
                                modifier = Modifier.testTag(tab.tag),
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (badgeCount > 0) {
                                                Badge { Text(badgeCount.toString()) }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selectedTab == tab) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    }
                                },
                                label = { Text(tab.label, maxLines = 1) }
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
                        visibleTabs.forEach { tab ->
                            val badgeCount = when (tab) {
                                AppTab.ALERTS -> unreadAlertsCount
                                AppTab.ADMIN -> pendingAdminCount
                                else -> 0
                            }
                            NavigationRailItem(
                                selected = selectedTab == tab,
                                onClick = { selectedTab = tab },
                                modifier = Modifier.testTag(tab.tag),
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (badgeCount > 0) {
                                                Badge { Text(badgeCount.toString()) }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selectedTab == tab) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    }
                                },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (selectedTab) {
                        AppTab.CLOCK -> TimeClockScreen(
                            profileState = profileState,
                            entriesState = myEntriesState,
                            bankDetailsState = myBankDetailsState,
                            lastClockedOutEntry = lastClockedOutEntry,
                            isOnline = isOnline,
                            isMutating = isMutating,
                            onClockIn = viewModel::clockIn,
                            onStartBreak = viewModel::startOneHourBreak,
                            onEndBreak = viewModel::endOneHourBreak,
                            onClockOut = viewModel::clockOut,
                            onUpdateProfileAndPhone = viewModel::updateOwnProfileAndPhone,
                            onSaveOwnBankDetails = viewModel::saveOwnBankDetails,
                            onSelectShiftChart = viewModel::selectShiftForChart,
                            onSignOut = {
                                signOutUser(credentialManager, scope)
                            }
                        )

                        AppTab.CHAT -> PickupChatScreen(
                            currentUserId = currentUserId,
                            isManuelAdmin = isManuelAdmin,
                            isOnline = isOnline,
                            profile = resolvedProfile,
                            rosterState = adminRosterState,
                            messagesState = pickupMessagesState,
                            isMutating = isMutating,
                            onSendMessage = viewModel::sendPickupMessage,
                            onBroadcastTeamMessage = viewModel::broadcastPickupMessageToTeam
                        )

                        AppTab.PAYROLL -> PayStubsScreen(
                            profileState = profileState,
                            entriesState = myEntriesState,
                            bankDetailsState = myBankDetailsState,
                            selectedWeekStart = selectedWeekStart,
                            onPreviousWeek = viewModel::selectPreviousWeek,
                            onNextWeek = viewModel::selectNextWeek,
                            onCurrentWeek = viewModel::selectCurrentWeek,
                            onToggleAutoExport = viewModel::toggleAutoExport,
                            onSaveOwnBankDetails = viewModel::saveOwnBankDetails,
                            onExportFeedback = { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            },
                            onPayStubExportedNotification = viewModel::recordPayStubExported
                        )

                        AppTab.ADMIN -> {
                            if (isManuelAdmin) {
                                AdminDashboardScreen(
                                    adminProfile = resolvedProfile,
                                    rosterState = adminRosterState,
                                    allEntriesState = adminEntriesState,
                                    bankDetailsState = adminBankDetailsState,
                                    selectedWeekStart = selectedWeekStart,
                                    isMutating = isMutating,
                                    onPreviousWeek = viewModel::selectPreviousWeek,
                                    onNextWeek = viewModel::selectNextWeek,
                                    onAddRosterMember = viewModel::addRosterMember,
                                    onDeleteRosterMember = viewModel::deleteRosterMember,
                                    onUpdateRosterMember = viewModel::updateRosterMember,
                                    onSaveEmployeeBankDetails = viewModel::saveEmployeeBankDetailsAsAdmin,
                                    onToggleBankVerified = viewModel::setBankDetailsVerifiedAsAdmin,
                                    onLogShiftAsAdmin = viewModel::logShiftAsAdmin,
                                    onReviewTimesheet = viewModel::reviewTimesheet,
                                    onExportFeedback = { msg ->
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    }
                                )
                            } else {
                                // Defense-in-depth: never render admin panel for non-Manuel users
                                selectedTab = AppTab.CLOCK
                            }
                        }

                        AppTab.ALERTS -> NotificationsScreen(
                            notificationsState = notificationsState,
                            onMarkRead = viewModel::markNotificationRead,
                            onMarkAllRead = viewModel::markAllNotificationsRead
                        )
                    }
                }
            }
        }
    }
}
