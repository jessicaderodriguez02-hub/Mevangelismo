package com.example

import android.Manifest
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.DoorFront
import androidx.compose.material.icons.rounded.EventSeat
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.LockPerson
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.auth.signOut
import com.example.data.AuditoriumHistoryStore
import com.example.data.AuditoriumSeatStore
import com.example.data.EvangelismRepository
import com.example.data.FirestoreProvider
import com.example.model.AccessStatus
import com.example.model.AuditoriumConfig
import com.example.model.DecisionFiltering
import com.example.model.UiState
import com.example.model.UserRole
import com.example.ui.components.AuditoriumPermissionRevokedDialog
import com.example.ui.components.EmptyMinistryState
import com.example.ui.components.LegalDocumentTab
import com.example.ui.components.LegalPolicyDialog
import com.example.ui.components.MyProfileDialog
import com.example.ui.screens.AnnouncementsChatScreen
import com.example.ui.screens.AuditoriumSeatsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DecisionDetailScreen
import com.example.ui.screens.FollowUpListScreen
import com.example.ui.screens.LeaderDashboardScreen
import com.example.ui.screens.QuickRegisterScreen
import com.example.ui.screens.SemillasScreen
import com.example.ui.screens.TeamManagementScreen
import com.example.ui.theme.DawnAmber
import com.example.ui.theme.DawnAmberContainer
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.RedEvangelismoTheme
import com.example.ui.theme.TerracottaRose
import com.example.util.ChatNotificationHelper
import com.example.util.MemberAvatar
import com.example.viewmodel.MinistryViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private object Routes {
    const val REGISTER = "register"
    const val FOLLOW_UP = "follow_up"
    const val SEMILLAS = "semillas"
    const val DASHBOARD = "dashboard"
    const val TEAM = "team"
    const val CHAT = "announcements_chat"
    const val AUDITORIUM = "auditorium_seats"
    const val DETAIL = "detail/{decisionId}"

    fun detail(decisionId: String) = "detail/$decisionId"
}

private data class NavTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val tag: String
)

class MainActivity : ComponentActivity() {
    private var openChatFromNotification by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent?.getBooleanExtra(ChatNotificationHelper.EXTRA_OPEN_CHAT, false) == true) {
            openChatFromNotification = true
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        setContent {
            RedEvangelismoTheme {
                AppContent(
                    openChatRequested = openChatFromNotification,
                    onConsumeOpenChat = { openChatFromNotification = false }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(ChatNotificationHelper.EXTRA_OPEN_CHAT, false)) {
            openChatFromNotification = true
        }
    }
}

@Composable
fun AppContent(
    openChatRequested: Boolean = false,
    onConsumeOpenChat: () -> Unit = {}
) {
    var activeAuth by remember { mutableStateOf<FirebaseAuth?>(null) }
    var currentUser by remember { mutableStateOf<FirebaseUser?>(null) }

    LaunchedEffect(Unit) {
        withFrameNanos { }
        val resolvedAuth = withContext(Dispatchers.IO) { Firebase.auth }
        currentUser = resolvedAuth.currentUser
        activeAuth = resolvedAuth
    }

    val auth = activeAuth
    if (auth == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MidnightNavy)
        )
        return
    }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = auth.currentUser }
        )
    } else {
        val uid = user.uid
        key(uid) {
            EvangelismoShell(
                currentUserId = uid,
                openChatRequested = openChatRequested,
                onConsumeOpenChat = onConsumeOpenChat,
                onSignedOut = { currentUser = null }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun EvangelismoShell(
    currentUserId: String,
    openChatRequested: Boolean,
    onConsumeOpenChat: () -> Unit,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) {
        lazy { CredentialManager.create(context) }
    }

    val viewModel: MinistryViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                MinistryViewModel(
                    repositoryProvider = {
                        val db = FirestoreProvider.getDatabase(app)
                        EvangelismRepository(db)
                    },
                    currentUserId = currentUserId
                )
            }
        }
    )

    val accessStatus by viewModel.accessStatus.collectAsStateWithLifecycle()
    val liveProfile by viewModel.liveProfileState.collectAsStateWithLifecycle()
    val filteredDecisionsState by viewModel.filteredDecisionsState.collectAsStateWithLifecycle()
    val allDecisionsState by viewModel.decisionsState.collectAsStateWithLifecycle()
    val availableEvents by viewModel.availableEventsState.collectAsStateWithLifecycle()
    val followUpReport by viewModel.followUpReportState.collectAsStateWithLifecycle()
    val authorizedEmailsState by viewModel.authorizedEmailsState.collectAsStateWithLifecycle()
    val teamMembersState by viewModel.teamMembersState.collectAsStateWithLifecycle()
    val semillasState by viewModel.semillasState.collectAsStateWithLifecycle()
    val semillaRanking by viewModel.semillaRankingState.collectAsStateWithLifecycle()
    val semillaLogoStyle by viewModel.semillaLogoStyleState.collectAsStateWithLifecycle()
    val auditoriumRemote by viewModel.auditoriumRemoteState.collectAsStateWithLifecycle()
    val announcementsState by viewModel.announcementsState.collectAsStateWithLifecycle()
    val unreadChatCount by viewModel.unreadChatCountState.collectAsStateWithLifecycle()
    val effectiveChatReadAtMillis by viewModel.effectiveChatReadAtMillisState.collectAsStateWithLifecycle()
    val filters by viewModel.filters.collectAsStateWithLifecycle()
    val metrics by viewModel.metricsState.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var legalDialogTab by remember { mutableStateOf<LegalDocumentTab?>(null) }
    var showMyProfileDialog by remember { mutableStateOf(false) }

    var hasNotifPermission by remember {
        mutableStateOf(ChatNotificationHelper.hasNotificationPermission(context))
    }
    var promptedNotifOnce by remember { mutableStateOf(false) }
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
    }

    LaunchedEffect(currentUserId) {
        val localRead = withContext(Dispatchers.IO) {
            ChatNotificationHelper.getLocalLastReadMillis(context, currentUserId)
        }
        if (localRead > 0L) {
            viewModel.seedLocalChatReadMillis(localRead)
        }
    }

    LaunchedEffect(feedbackMessage) {
        val msg = feedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearFeedback()
    }

    legalDialogTab?.let { activeTab ->
        val authorizedProfile = (liveProfile ?: (accessStatus as? AccessStatus.Authorized)?.profile)
        val isAuthorized = accessStatus is AccessStatus.Authorized
        LegalPolicyDialog(
            initialTab = activeTab,
            canDeleteAccountInApp = isAuthorized,
            isSuperAdmin = authorizedProfile?.parsedRole == UserRole.SUPER_ADMIN,
            isSaving = isSaving,
            onDeleteMyAccount = {
                viewModel.deleteOwnAccount {
                    legalDialogTab = null
                    signOut(credentialManager.value, scope, onSignedOut)
                }
            },
            onDismiss = { legalDialogTab = null }
        )
    }

    when (val status = accessStatus) {
        is AccessStatus.Loading -> {
            Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { innerPadding ->
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Verificando autorización de tu cuenta Gmail...",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
            return
        }

        is AccessStatus.Unauthorized -> {
            Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { innerPadding ->
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(24.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.widthIn(max = 480.dp)
                    ) {
                        EmptyMinistryState(
                            icon = Icons.Rounded.LockPerson,
                            title = "Acceso exclusivo del equipo",
                            subtitle = status.reason
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                text = "Cuenta detectada: ${status.email}",
                                style = MaterialTheme.typography.labelMedium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(20.dp))
                        Button(
                            onClick = { signOut(credentialManager.value, scope, onSignedOut) },
                            modifier = Modifier.testTag("unauthorized_sign_out_button")
                        ) {
                            Text("Cambiar cuenta Gmail")
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(onClick = { viewModel.verifyAccessAndProfile() }) {
                            Text("Volver a verificar acceso")
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        androidx.compose.material3.TextButton(
                            onClick = { legalDialogTab = LegalDocumentTab.PRIVACY },
                            modifier = Modifier.testTag("unauthorized_legal_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Policy,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 6.dp)
                            )
                            Text("Ver Términos y Política de Privacidad")
                        }
                    }
                }
            }
            return
        }

        is AccessStatus.Error -> {
            Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { innerPadding ->
                Column(
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(24.dp)
                ) {
                    EmptyMinistryState(
                        icon = Icons.Rounded.Group,
                        title = "Error al verificar cuenta",
                        subtitle = status.message
                    )
                    Button(onClick = { viewModel.verifyAccessAndProfile() }) {
                        Text("Reintentar")
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(onClick = { signOut(credentialManager.value, scope, onSignedOut) }) {
                        Text("Cerrar sesión")
                    }
                }
            }
            return
        }

        is AccessStatus.Authorized -> {
            val profile = liveProfile ?: status.profile
            if (!profile.active) {
                Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { innerPadding ->
                    Column(
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .padding(24.dp)
                    ) {
                        EmptyMinistryState(
                            icon = Icons.Rounded.LockPerson,
                            title = "Acceso deshabilitado",
                            subtitle = "Tu acceso fue suspendido por el Administrador del ministerio."
                        )
                        Button(onClick = { signOut(credentialManager.value, scope, onSignedOut) }) {
                            Text("Cerrar sesión")
                        }
                    }
                }
                return
            }

            val role = profile.parsedRole
            val tabs = remember(role) {
                buildList {
                    add(NavTab(Routes.REGISTER, "Registrar", Icons.Rounded.AddCircle, "nav_register"))
                    add(NavTab(Routes.FOLLOW_UP, "Seguimiento", Icons.Rounded.Checklist, "nav_followup"))
                    add(NavTab(Routes.SEMILLAS, "Semillas", Icons.Rounded.LocationOn, "nav_semillas"))
                    if (role.isAdminOrAbove) {
                        add(NavTab(Routes.DASHBOARD, "Resumen", Icons.Rounded.Analytics, "nav_dashboard"))
                        add(NavTab(Routes.TEAM, "Equipo", Icons.Rounded.Group, "nav_team"))
                    }
                }
            }

            val navController = rememberNavController()
            val navBackStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = navBackStackEntry?.destination?.route
            val isDetailScreen = currentRoute?.startsWith("detail/") == true
            val isChatScreen = currentRoute == Routes.CHAT
            val isAuditoriumScreen = currentRoute == Routes.AUDITORIUM
            val canAccessChat = role != UserRole.MEMBER && role != UserRole.DOOR_SERVER
            val hideChrome = isDetailScreen || isChatScreen || isAuditoriumScreen

            val auditoriumStore = remember(context) {
                AuditoriumSeatStore(
                    context = context,
                    loadImmediately = false,
                    persistAsync = true
                )
            }
            val historyStore = remember(context) {
                AuditoriumHistoryStore(
                    context = context,
                    loadImmediately = false,
                    persistAsync = true
                )
            }
            val auditoriumSeats by auditoriumStore.seatStatuses.collectAsStateWithLifecycle()
            val auditoriumSeatNames by auditoriumStore.seatNames.collectAsStateWithLifecycle()
            val auditoriumWaitingGuests by auditoriumStore.waitingGuests.collectAsStateWithLifecycle()
            val auditoriumSeatGroups by auditoriumStore.seatGroups.collectAsStateWithLifecycle()
            val auditoriumSnapshots by historyStore.snapshots.collectAsStateWithLifecycle()
            val isDoorServer = role == UserRole.DOOR_SERVER
            val canAccessDoorMode = role.isAdminOrAbove || isDoorServer || profile.canAccessDoorMode
            val canEditAuditorium = role.isAdminOrAbove || profile.canEditAuditorium
            val canRegisterDoorQueue = canAccessDoorMode || canEditAuditorium
            var openAuditoriumInDoorMode by remember(currentUserId, isDoorServer) { mutableStateOf(isDoorServer) }
            var showMoreMenu by remember { mutableStateOf(false) }
            var prefilledRegisterName by remember { mutableStateOf<String?>(null) }
            var previousCanEditAuditorium by remember(currentUserId) { mutableStateOf<Boolean?>(null) }
            var showAuditoriumPermissionRevokedOverlay by remember(currentUserId) { mutableStateOf(false) }

            LaunchedEffect(currentUserId, canEditAuditorium) {
                val prev = previousCanEditAuditorium
                if (prev == true && !canEditAuditorium && navController.currentDestination?.route != Routes.AUDITORIUM) {
                    showAuditoriumPermissionRevokedOverlay = true
                }
                previousCanEditAuditorium = canEditAuditorium
            }

            LaunchedEffect(currentUserId, isDoorServer) {
                if (isDoorServer) {
                    openAuditoriumInDoorMode = true
                    if (navController.currentDestination?.route != Routes.AUDITORIUM) {
                        navController.navigate(Routes.AUDITORIUM) {
                            popUpTo(0) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                }
            }

            LaunchedEffect(auditoriumStore) {
                auditoriumStore.loadFromDisk()
            }
            LaunchedEffect(historyStore) {
                historyStore.loadFromDisk()
            }

            LaunchedEffect(
                auditoriumRemote.exists,
                auditoriumRemote.seatStatuses,
                auditoriumRemote.seatNames,
                auditoriumRemote.waitingGuests,
                auditoriumRemote.seatGroups,
                auditoriumRemote.hasPendingWrites
            ) {
                if (auditoriumRemote.exists && !auditoriumRemote.hasPendingWrites) {
                    auditoriumStore.replaceAll(
                        auditoriumRemote.seatStatuses,
                        auditoriumRemote.seatNames,
                        auditoriumRemote.waitingGuests,
                        auditoriumRemote.seatGroups
                    )
                }
            }

            var lastNotifiedUnreadCount by remember(currentUserId) { mutableStateOf(0) }
            var lastReadBeforeOpenChat by remember { mutableStateOf(0L) }

            val lifecycleOwner = LocalLifecycleOwner.current

            // Create notification channel & gently request POST_NOTIFICATIONS after initial window sync completes
            LaunchedEffect(canAccessChat) {
                if (canAccessChat) {
                    withFrameNanos { }
                    withFrameNanos { }
                    withContext(Dispatchers.IO) {
                        ChatNotificationHelper.ensureChannel(context)
                    }
                    if (!promptedNotifOnce &&
                        !hasNotifPermission &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    ) {
                        // Allow Activity SurfaceSyncGroup transaction to finish before presenting system dialog
                        delay(2500L)
                        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                            promptedNotifOnce = true
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                } else {
                    withContext(Dispatchers.IO) {
                        ChatNotificationHelper.clearBadge(context)
                    }
                }
            }

            // Navigate straight to chat when tapping notification
            LaunchedEffect(openChatRequested, canAccessChat) {
                if (openChatRequested) {
                    onConsumeOpenChat()
                    if (canAccessChat) {
                        navController.navigate(Routes.CHAT) {
                            launchSingleTop = true
                        }
                    }
                }
            }

            // Sync phone app icon badge count via Android NotificationChannel(showBadge=true) + setNumber()
            val announcementItems = (announcementsState as? UiState.Success)?.data?.items.orEmpty()
            LaunchedEffect(canAccessChat, isChatScreen, unreadChatCount, announcementItems.size, hasNotifPermission) {
                if (!canAccessChat) {
                    if (lastNotifiedUnreadCount > 0) {
                        withContext(Dispatchers.IO) { ChatNotificationHelper.clearBadge(context) }
                        lastNotifiedUnreadCount = 0
                    }
                    return@LaunchedEffect
                }
                if (isChatScreen) {
                    viewModel.setChatScreenVisible(true)
                    withContext(Dispatchers.IO) { ChatNotificationHelper.clearBadge(context) }
                    lastNotifiedUnreadCount = 0
                    viewModel.markChatAsRead { persistedMillis ->
                        ChatNotificationHelper.saveLocalLastReadMillis(context, currentUserId, persistedMillis)
                    }
                } else {
                    viewModel.setChatScreenVisible(false)
                    if (unreadChatCount == 0 && lastNotifiedUnreadCount == 0) {
                        return@LaunchedEffect
                    }
                    val latestForeign = announcementItems.lastOrNull { it.senderUid != currentUserId }
                    val shouldAlert = unreadChatCount > lastNotifiedUnreadCount
                    withFrameNanos { }
                    withContext(Dispatchers.IO) {
                        ChatNotificationHelper.updateUnreadBadge(
                            context = context,
                            unreadCount = unreadChatCount,
                            latestSenderName = latestForeign?.senderName,
                            latestMessagePreview = latestForeign?.text,
                            shouldAlert = shouldAlert
                        )
                    }
                    lastNotifiedUnreadCount = unreadChatCount
                }
            }

            val teamList = (teamMembersState as? UiState.Success)?.data.orEmpty()
            val semillaList = (semillasState as? UiState.Success)?.data?.items.orEmpty()
            val allDecisionsList = (allDecisionsState as? UiState.Success)?.data?.items.orEmpty()
            val overdueFollowUpCount = remember(allDecisionsList) {
                DecisionFiltering.countOverdueFollowUps(allDecisionsList)
            }
            val ledSemillaNames = remember(semillaList, currentUserId) {
                semillaList.filter { it.leaderUid == currentUserId }.map { it.name }
            }

            if (showMyProfileDialog) {
                MyProfileDialog(
                    profile = profile,
                    ledSemillaNames = ledSemillaNames,
                    isSaving = isSaving,
                    onDismiss = { if (!isSaving) showMyProfileDialog = false },
                    onUpdateProfile = { name, phone, whatsapp, photoBase64, onSuccess ->
                        viewModel.updateOwnProfile(
                            name = name,
                            phone = phone,
                            whatsapp = whatsapp,
                            photoBase64 = photoBase64,
                            onSuccess = onSuccess
                        )
                    }
                )
            }

            BoxWithConstraints(
                modifier = Modifier.fillMaxSize()
            ) {
                val useNavRail = maxWidth >= 600.dp
                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    topBar = {
                        if (!hideChrome) {
                            TopAppBar(
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    titleContentColor = MaterialTheme.colorScheme.onSurface
                                ),
                                title = {
                                    Column(
                                        modifier = Modifier
                                            .clickable { showMyProfileDialog = true }
                                            .padding(vertical = 4.dp)
                                            .testTag("header_profile_trigger")
                                    ) {
                                        Text(
                                            text = stringResource(R.string.app_name),
                                            style = MaterialTheme.typography.titleLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${profile.name} · ${role.labelEs}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                },
                                actions = {
                                    if (canAccessDoorMode) {
                                        IconButton(
                                            onClick = {
                                                openAuditoriumInDoorMode = true
                                                navController.navigate(Routes.AUDITORIUM) {
                                                    launchSingleTop = true
                                                }
                                            },
                                            modifier = Modifier.testTag("open_door_mode_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DoorFront,
                                                contentDescription = "Modo recepción en puerta"
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            openAuditoriumInDoorMode = false
                                            navController.navigate(Routes.AUDITORIUM) {
                                                launchSingleTop = true
                                            }
                                        },
                                        modifier = Modifier.testTag("open_auditorium_seats_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.EventSeat,
                                            contentDescription = stringResource(R.string.auditorium_title)
                                        )
                                    }
                                    if (canAccessChat) {
                                        IconButton(
                                            onClick = {
                                                lastReadBeforeOpenChat = effectiveChatReadAtMillis
                                                navController.navigate(Routes.CHAT) {
                                                    launchSingleTop = true
                                                }
                                            },
                                            modifier = Modifier.testTag("open_chat_button")
                                        ) {
                                            BadgedBox(
                                                badge = {
                                                    if (unreadChatCount > 0) {
                                                        Badge(
                                                            containerColor = TerracottaRose,
                                                            contentColor = MidnightNavy,
                                                            modifier = Modifier.testTag("chat_unread_badge")
                                                        ) {
                                                            Text(
                                                                text = if (unreadChatCount > 99) "99+" else unreadChatCount.toString(),
                                                                fontWeight = FontWeight.Bold
                                                            )
                                                        }
                                                    }
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Forum,
                                                    contentDescription = if (unreadChatCount > 0) {
                                                        "Anuncios y Líderes, $unreadChatCount sin leer"
                                                    } else {
                                                        "Anuncios y Líderes"
                                                    }
                                                )
                                            }
                                        }
                                    }
                                    MemberAvatar(
                                        name = profile.name.ifBlank { role.labelEs },
                                        photoBase64 = profile.photoBase64,
                                        accentColor = if (role == UserRole.SUPER_ADMIN) DawnAmber else MaterialTheme.colorScheme.primary,
                                        containerColor = if (role == UserRole.SUPER_ADMIN) DawnAmberContainer else MaterialTheme.colorScheme.primaryContainer,
                                        size = 32.dp,
                                        showCameraBadge = false,
                                        onClick = { showMyProfileDialog = true },
                                        modifier = Modifier.testTag("my_profile_button")
                                    )
                                    Box {
                                        IconButton(
                                            onClick = { showMoreMenu = true },
                                            modifier = Modifier.testTag("more_options_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.MoreVert,
                                                contentDescription = "Más opciones"
                                            )
                                        }
                                        DropdownMenu(
                                            expanded = showMoreMenu,
                                            onDismissRequest = { showMoreMenu = false }
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text("Términos y políticas de uso") },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Policy,
                                                        contentDescription = null
                                                    )
                                                },
                                                onClick = {
                                                    showMoreMenu = false
                                                    legalDialogTab = LegalDocumentTab.TERMS
                                                },
                                                modifier = Modifier.testTag("legal_policies_button")
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Cerrar sesión") },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                                                        contentDescription = null
                                                    )
                                                },
                                                onClick = {
                                                    showMoreMenu = false
                                                    signOut(credentialManager.value, scope, onSignedOut)
                                                },
                                                modifier = Modifier.testTag("sign_out_button")
                                            )
                                        }
                                    }
                                }
                            )
                        }
                    },
                    bottomBar = {
                        val isImeVisible = WindowInsets.isImeVisible
                        if (!useNavRail && !hideChrome && !isImeVisible) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.testTag("app_navigation_bar")
                            ) {
                                tabs.forEach { tab ->
                                    NavigationBarItem(
                                        selected = currentRoute == tab.route,
                                        onClick = {
                                            navController.navigate(tab.route) {
                                                popUpTo(Routes.REGISTER) { saveState = true }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        },
                                        icon = {
                                            if (tab.route == Routes.FOLLOW_UP && overdueFollowUpCount > 0) {
                                                BadgedBox(
                                                    badge = {
                                                        Badge(
                                                            containerColor = TerracottaRose,
                                                            contentColor = MidnightNavy,
                                                            modifier = Modifier.testTag("followup_overdue_badge")
                                                        ) {
                                                            Text(
                                                                text = if (overdueFollowUpCount > 99) "99+" else overdueFollowUpCount.toString(),
                                                                fontWeight = FontWeight.Bold
                                                            )
                                                        }
                                                    }
                                                ) {
                                                    Icon(tab.icon, contentDescription = "${tab.label}, $overdueFollowUpCount pendientes +48h")
                                                }
                                            } else {
                                                Icon(tab.icon, contentDescription = tab.label)
                                            }
                                        },
                                        label = {
                                            Text(
                                                text = tab.label,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        modifier = Modifier.testTag(tab.tag)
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
                            .consumeWindowInsets(innerPadding)
                    ) {
                        if (useNavRail && !hideChrome) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .verticalScroll(rememberScrollState())
                                    .testTag("app_navigation_rail")
                            ) {
                                Spacer(modifier = Modifier.height(12.dp))
                                tabs.forEach { tab ->
                                    NavigationRailItem(
                                        selected = currentRoute == tab.route,
                                        onClick = {
                                            navController.navigate(tab.route) {
                                                popUpTo(Routes.REGISTER) { saveState = true }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        },
                                        icon = {
                                            if (tab.route == Routes.FOLLOW_UP && overdueFollowUpCount > 0) {
                                                BadgedBox(
                                                    badge = {
                                                        Badge(
                                                            containerColor = TerracottaRose,
                                                            contentColor = MidnightNavy,
                                                            modifier = Modifier.testTag("followup_overdue_badge")
                                                        ) {
                                                            Text(
                                                                text = if (overdueFollowUpCount > 99) "99+" else overdueFollowUpCount.toString(),
                                                                fontWeight = FontWeight.Bold
                                                            )
                                                        }
                                                    }
                                                ) {
                                                    Icon(tab.icon, contentDescription = "${tab.label}, $overdueFollowUpCount pendientes +48h")
                                                }
                                            } else {
                                                Icon(tab.icon, contentDescription = tab.label)
                                            }
                                        },
                                        label = {
                                            Text(
                                                text = tab.label,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        modifier = Modifier.testTag(tab.tag)
                                    )
                                }
                            }
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.background,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            val initialRoute = remember(currentUserId) {
                                if (isDoorServer) Routes.AUDITORIUM else Routes.REGISTER
                            }
                            NavHost(
                                navController = navController,
                                startDestination = initialRoute
                            ) {
                                composable(Routes.REGISTER) {
                                    val availableRegisterSemillas = remember(
                                        semillaList,
                                        role,
                                        currentUserId,
                                        profile.canRegisterInSemilla
                                    ) {
                                        when {
                                            role.isAdminOrAbove -> semillaList.filter { it.active }
                                            role.isSemillaLeader -> semillaList.filter { it.active && it.leaderUid == currentUserId }
                                            profile.canRegisterInSemilla -> semillaList.filter { it.active }
                                            else -> emptyList()
                                        }
                                    }
                                    val defaultRegisterSemillaId = remember(availableRegisterSemillas, currentUserId, role) {
                                        if (role.isSemillaLeader || role.isAdminOrAbove) {
                                            availableRegisterSemillas.firstOrNull { it.leaderUid == currentUserId }?.id
                                        } else {
                                            null
                                        }
                                    }
                                    QuickRegisterScreen(
                                        isSaving = isSaving,
                                        semillas = availableRegisterSemillas,
                                        defaultSemillaId = defaultRegisterSemillaId,
                                        userRole = role,
                                        hasAdminSemillaPermission = profile.canRegisterInSemilla,
                                        prefilledName = prefilledRegisterName,
                                        onConsumePrefilledName = { prefilledRegisterName = null },
                                        onSubmitDecision = { draft, onSuccess ->
                                            viewModel.registerDecision(draft) { decisionId ->
                                                onSuccess(decisionId)
                                            }
                                        },
                                        onViewDecision = { decisionId ->
                                            navController.navigate(Routes.detail(decisionId))
                                        }
                                    )
                                }

                                composable(Routes.FOLLOW_UP) {
                                    FollowUpListScreen(
                                        role = role,
                                        decisionsState = filteredDecisionsState,
                                        filters = filters,
                                        teamMembers = teamList,
                                        semillas = semillaList,
                                        unfilteredDecisions = allDecisionsList,
                                        availableEvents = availableEvents,
                                        followUpReport = followUpReport,
                                        onSearchChange = viewModel::updateSearchQuery,
                                        onSelectMemberTab = viewModel::selectMemberTab,
                                        onTypeFilterChange = viewModel::updateTypeFilter,
                                        onStatusFilterChange = viewModel::updateStatusFilter,
                                        onVolunteerFilterChange = viewModel::updateVolunteerFilter,
                                        onFiltersChange = viewModel::updateFilters,
                                        onClearFilters = viewModel::clearFilters,
                                        onShowFeedback = viewModel::showFeedback,
                                        onDecisionClick = { decisionId ->
                                            navController.navigate(Routes.detail(decisionId))
                                        }
                                    )
                                }

                                composable(Routes.SEMILLAS) {
                                    SemillasScreen(
                                        role = role,
                                        currentUserId = currentUserId,
                                        semillasState = semillasState,
                                        rankedSemillas = semillaRanking,
                                        teamMembers = teamList,
                                        isSaving = isSaving,
                                        onSaveSemilla = viewModel::saveSemilla,
                                        onDeleteSemilla = viewModel::deleteSemilla,
                                        onRegisterDecisionForSemilla = { draft, onSuccess ->
                                            viewModel.registerDecision(draft, onSuccess)
                                        },
                                        onRecalculateStats = viewModel::recalculateSemillaStats,
                                        onShowFeedback = viewModel::showFeedback,
                                        visibleDecisions = (allDecisionsState as? UiState.Success)?.data?.items.orEmpty(),
                                        onOpenDecision = { decisionId ->
                                            navController.navigate(Routes.detail(decisionId))
                                        },
                                        logoStyle = semillaLogoStyle,
                                        onUpdateLogoStyle = viewModel::updateSemillaLogoStyle,
                                        hasAdminSemillaPermission = profile.canRegisterInSemilla
                                    )
                                }

                                composable(Routes.DASHBOARD) {
                                    LeaderDashboardScreen(
                                        metrics = metrics,
                                        decisionsState = allDecisionsState,
                                        semillaRanking = semillaRanking,
                                        onShowFeedback = viewModel::showFeedback
                                    )
                                }

                                composable(Routes.TEAM) {
                                    TeamManagementScreen(
                                        currentRole = role,
                                        currentUserEmail = profile.email,
                                        authorizedEmailsState = authorizedEmailsState,
                                        teamUsersState = teamMembersState,
                                        isSaving = isSaving,
                                        onInviteMember = viewModel::inviteTeamMember,
                                        onUpdateAccess = viewModel::updateAuthorizedAccess,
                                        onRemoveAccess = viewModel::removeAuthorizedAccess,
                                        currentUserProfile = profile,
                                        onInviteMemberWithContact = viewModel::inviteTeamMember,
                                        onUpdateMemberProfile = viewModel::updateTeamMemberProfile,
                                        onUpdateSemillaPermission = viewModel::updateMemberSemillaPermission,
                                        onUpdateAuditoriumPermission = viewModel::updateMemberAuditoriumPermission,
                                        onUpdateDoorModePermission = viewModel::updateMemberDoorModePermission,
                                        onShowFeedback = viewModel::showFeedback
                                    )
                                }

                                composable(Routes.CHAT) {
                                    AnnouncementsChatScreen(
                                        role = role,
                                        currentUserId = currentUserId,
                                        messagesState = announcementsState,
                                        isSaving = isSaving,
                                        lastReadAtBeforeOpenMillis = lastReadBeforeOpenChat,
                                        showNotificationBanner = !hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
                                        onRequestNotificationPermission = {
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            }
                                        },
                                        onBack = { navController.popBackStack() },
                                        onSendMessage = { text, important, onSent ->
                                            viewModel.sendAnnouncement(text, important, onSent)
                                        },
                                        onDeleteMessage = viewModel::deleteAnnouncement,
                                        onDeleteMessagesBulk = viewModel::deleteAnnouncementsBulk
                                    )
                                }

                                composable(Routes.AUDITORIUM) {
                                    AuditoriumSeatsScreen(
                                        seatStatuses = auditoriumSeats,
                                        seatNames = auditoriumSeatNames,
                                        waitingGuests = auditoriumWaitingGuests,
                                        seatGroups = auditoriumSeatGroups,
                                        canEdit = canEditAuditorium,
                                        canRegisterQueue = canRegisterDoorQueue,
                                        startInDoorMode = isDoorServer || (openAuditoriumInDoorMode && canAccessDoorMode),
                                        canUseDoorMode = canAccessDoorMode,
                                        canSendToFollowUp = !isDoorServer,
                                        isDoorServerRole = isDoorServer,
                                        showBackButton = !isDoorServer,
                                        isAdmin = role.isAdminOrAbove,
                                        onSignOut = if (isDoorServer) {
                                            { signOut(credentialManager.value, scope, onSignedOut) }
                                        } else null,
                                        updatedByName = auditoriumRemote.updatedByName,
                                        onCycleSeat = { seatId ->
                                            if (canEditAuditorium) {
                                                auditoriumStore.cycleSeat(seatId)
                                                viewModel.saveAuditoriumSeats(
                                                    auditoriumStore.seatStatuses.value,
                                                    immediate = false,
                                                    seatNames = auditoriumStore.seatNames.value,
                                                    waitingGuests = auditoriumStore.waitingGuests.value,
                                                    seatGroups = auditoriumStore.seatGroups.value
                                                )
                                            }
                                        },
                                        onSetSeatStatus = { seatId, status, friendName ->
                                            if (canEditAuditorium) {
                                                auditoriumStore.setSeatStatus(seatId, status, friendName)
                                                viewModel.saveAuditoriumSeats(
                                                    auditoriumStore.seatStatuses.value,
                                                    immediate = true,
                                                    seatNames = auditoriumStore.seatNames.value,
                                                    waitingGuests = auditoriumStore.waitingGuests.value,
                                                    seatGroups = auditoriumStore.seatGroups.value
                                                )
                                            }
                                        },
                                        onSetSeatWithGroup = { seatId, status, guestName, groupInfo ->
                                            if (canEditAuditorium) {
                                                auditoriumStore.setSeatStatusWithGroup(seatId, status, guestName, groupInfo)
                                                viewModel.saveAuditoriumSeats(
                                                    auditoriumStore.seatStatuses.value,
                                                    immediate = true,
                                                    seatNames = auditoriumStore.seatNames.value,
                                                    waitingGuests = auditoriumStore.waitingGuests.value,
                                                    seatGroups = auditoriumStore.seatGroups.value
                                                )
                                            }
                                        },
                                        onAddWaitingGuest = { name, status ->
                                            if (!canRegisterDoorQueue) {
                                                false
                                            } else {
                                                val added = auditoriumStore.addWaitingGuest(name, status)
                                                if (added != null) {
                                                    viewModel.saveDoorQueue(auditoriumStore.waitingGuests.value)
                                                    true
                                                } else {
                                                    false
                                                }
                                            }
                                        },
                                        onRemoveWaitingGuest = { guestId ->
                                            if (canRegisterDoorQueue) {
                                                auditoriumStore.removeWaitingGuest(guestId)
                                                viewModel.saveDoorQueue(auditoriumStore.waitingGuests.value)
                                            }
                                        },
                                        onAssignWaitingGuest = { guestId, seatId ->
                                            if (canEditAuditorium) {
                                                val assigned = auditoriumStore.assignWaitingGuestToSeat(guestId, seatId)
                                                if (assigned != null) {
                                                    viewModel.saveAuditoriumSeats(
                                                        auditoriumStore.seatStatuses.value,
                                                        immediate = true,
                                                        seatNames = auditoriumStore.seatNames.value,
                                                        waitingGuests = auditoriumStore.waitingGuests.value,
                                                        seatGroups = auditoriumStore.seatGroups.value
                                                    )
                                                    viewModel.saveDoorQueue(auditoriumStore.waitingGuests.value)
                                                }
                                            }
                                        },
                                        onSetRowStatus = { rowLabel, status ->
                                            if (canEditAuditorium) {
                                                auditoriumStore.setRowStatus(rowLabel, status)
                                                viewModel.saveAuditoriumSeats(
                                                    auditoriumStore.seatStatuses.value,
                                                    immediate = true,
                                                    seatNames = auditoriumStore.seatNames.value,
                                                    waitingGuests = auditoriumStore.waitingGuests.value,
                                                    seatGroups = auditoriumStore.seatGroups.value
                                                )
                                            }
                                        },
                                        onCycleRow = { rowLabel ->
                                            if (canEditAuditorium) {
                                                auditoriumStore.cycleRow(rowLabel)
                                                viewModel.saveAuditoriumSeats(
                                                    auditoriumStore.seatStatuses.value,
                                                    immediate = true,
                                                    seatNames = auditoriumStore.seatNames.value,
                                                    waitingGuests = auditoriumStore.waitingGuests.value,
                                                    seatGroups = auditoriumStore.seatGroups.value
                                                )
                                            }
                                        },
                                        onResetAll = {
                                            if (canEditAuditorium) {
                                                auditoriumStore.resetAll(clearWaitingQueue = true)
                                                viewModel.saveAuditoriumSeats(
                                                    emptyMap(),
                                                    immediate = true,
                                                    seatNames = emptyMap(),
                                                    waitingGuests = emptyList(),
                                                    seatGroups = emptyMap()
                                                )
                                                viewModel.saveDoorQueue(emptyList())
                                            }
                                        },
                                        serviceSnapshots = auditoriumSnapshots,
                                        onAddWaitingGroup = { names, status, groupLabel ->
                                            if (!canRegisterDoorQueue) {
                                                0
                                            } else {
                                                val added = auditoriumStore.addWaitingGroup(names, status, groupLabel)
                                                if (added.isNotEmpty()) {
                                                    viewModel.saveDoorQueue(auditoriumStore.waitingGuests.value)
                                                }
                                                added.size
                                            }
                                        },
                                        onAssignWaitingGroup = { guestIds, seatIds ->
                                            if (!canEditAuditorium) {
                                                0
                                            } else {
                                                val count = auditoriumStore.assignWaitingGroupToSeats(guestIds, seatIds)
                                                if (count > 0) {
                                                    viewModel.saveAuditoriumSeats(
                                                        auditoriumStore.seatStatuses.value,
                                                        immediate = true,
                                                        seatNames = auditoriumStore.seatNames.value,
                                                        waitingGuests = auditoriumStore.waitingGuests.value,
                                                        seatGroups = auditoriumStore.seatGroups.value
                                                    )
                                                    viewModel.saveDoorQueue(auditoriumStore.waitingGuests.value)
                                                }
                                                count
                                            }
                                        },
                                        onSaveServiceSnapshot = { title ->
                                            if (role.isAdminOrAbove) {
                                                val snapshot = AuditoriumConfig.buildServiceSnapshot(
                                                    title = title,
                                                    statuses = auditoriumStore.seatStatuses.value,
                                                    seatNames = auditoriumStore.seatNames.value,
                                                    waitingGuests = auditoriumStore.waitingGuests.value
                                                )
                                                historyStore.saveSnapshot(snapshot)
                                            }
                                        },
                                        onDeleteServiceSnapshot = { snapshotId ->
                                            if (role.isAdminOrAbove) {
                                                historyStore.deleteSnapshot(snapshotId)
                                            }
                                        },
                                        onSendGuestToFollowUp = { name ->
                                            prefilledRegisterName = name
                                            navController.navigate(Routes.REGISTER) {
                                                popUpTo(Routes.REGISTER) { saveState = true }
                                                launchSingleTop = true
                                            }
                                        },
                                        onBack = {
                                            openAuditoriumInDoorMode = false
                                            navController.popBackStack()
                                        }
                                    )
                                }

                                composable(
                                    route = Routes.DETAIL,
                                    arguments = listOf(navArgument("decisionId") { type = NavType.StringType })
                                ) { entry ->
                                    val decisionId = entry.arguments?.getString("decisionId").orEmpty()
                                    val detailFlow = remember(decisionId) {
                                        viewModel.observeDecisionDetail(decisionId)
                                    }
                                    val detailState by detailFlow.collectAsStateWithLifecycle(
                                        initialValue = UiState.Loading
                                    )

                                    DecisionDetailScreen(
                                        decisionState = detailState,
                                        role = role,
                                        currentUserId = currentUserId,
                                        canRegisterInSemilla = profile.canRegisterInSemilla,
                                        teamMembers = teamList,
                                        semillas = semillaList,
                                        isSaving = isSaving,
                                        onBack = { navController.popBackStack() },
                                        onStatusChange = viewModel::updateFollowUpStatus,
                                        onUpdateDetails = { decisionIdArg, fullName, phone, email, address, ageRange, decisionType, eventOrService, prayerRequest, semillaId, semillaName, semillaLat, semillaLng, prevType, prevSemillaId, onDone ->
                                            viewModel.updateDecisionDetails(
                                                decisionId = decisionIdArg,
                                                fullName = fullName,
                                                phone = phone,
                                                email = email,
                                                address = address,
                                                ageRange = ageRange,
                                                decisionType = decisionType,
                                                eventOrService = eventOrService,
                                                prayerRequest = prayerRequest,
                                                semillaId = semillaId,
                                                semillaName = semillaName,
                                                semillaLatitude = semillaLat,
                                                semillaLongitude = semillaLng,
                                                previousDecisionType = prevType,
                                                previousSemillaId = prevSemillaId,
                                                onSuccess = onDone
                                            )
                                        },
                                        onAddNote = viewModel::addFollowUpNote,
                                        onDeleteNote = viewModel::deleteFollowUpNote,
                                        onAssignMember = viewModel::assignDecision,
                                        onDeleteDecision = { id, semillaId, type, onDeleted ->
                                            viewModel.deleteDecision(id, semillaId, type, onDeleted)
                                        }
                                    )
                                }
                            }
                        }
                    }
                    if (showAuditoriumPermissionRevokedOverlay) {
                        AuditoriumPermissionRevokedDialog(
                            onDismiss = { showAuditoriumPermissionRevokedOverlay = false }
                        )
                    }
                }
            }
        }
    }
}
