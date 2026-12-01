package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.*
import com.example.ui.TmProClubsViewModel
import com.example.ui.components.toFa
import com.example.ui.screens.*
import com.example.ui.theme.*
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                TmProClubsTheme {
                    AppRoot()
                }
            }
        }
    }
}

private enum class PrimaryDestination(
    val labelFa: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("خانه", Icons.Rounded.Home, Icons.Outlined.Home),
    EVENTS("رویدادها", Icons.Rounded.EmojiEvents, Icons.Outlined.EmojiEvents),
    TEAMS("تیم‌ها", Icons.Rounded.Groups, Icons.Outlined.Groups),
    NEWS("اخبار", Icons.Rounded.Newspaper, Icons.Outlined.Newspaper),
    ACCOUNT("حساب", Icons.Rounded.Person, Icons.Outlined.Person)
}

private enum class OverlayScreen {
    NONE,
    NOTIFICATIONS,
    ADMIN_DASHBOARD
}

@Composable
private fun AppRoot() {
    val context = LocalContext.current
    val currentUser by SupabaseClientManager.currentUser.collectAsStateWithLifecycle()
    val isInitialized by SupabaseClientManager.isInitialized.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        SupabaseClientManager.initialize(context)
    }

    if (!isInitialized) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(CosmicVoid),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = InfinityCyan)
        }
        return
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            AuthenticatedShell(
                currentUserId = user.uid,
                currentUserEmail = user.email,
                currentUserUsername = user.username,
                currentUserPhone = user.phone,
                currentUserDisplayName = user.displayName
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedShell(
    currentUserId: String,
    currentUserEmail: String,
    currentUserUsername: String,
    currentUserPhone: String,
    currentUserDisplayName: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val viewModel: TmProClubsViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                TmProClubsViewModel(
                    repository = TmProClubsRepository(),
                    adminRepository = AdminCompetitionRepository(),
                    currentUserId = currentUserId,
                    currentUserEmail = currentUserEmail,
                    currentUserUsername = currentUserUsername,
                    currentUserPhone = currentUserPhone,
                    currentUserDisplayName = currentUserDisplayName
                )
            }
        }
    )

    val userProfileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val seasonsState by viewModel.seasonsState.collectAsStateWithLifecycle()
    val groupsState by viewModel.groupsState.collectAsStateWithLifecycle()
    val approvedTeamsState by viewModel.approvedTeamsState.collectAsStateWithLifecycle()
    val myTeamsState by viewModel.myTeamsState.collectAsStateWithLifecycle()
    val adminTeamsState by viewModel.adminAllTeamsState.collectAsStateWithLifecycle()
    val playersState by viewModel.playersState.collectAsStateWithLifecycle()
    val matchesState by viewModel.matchesState.collectAsStateWithLifecycle()
    val announcementsState by viewModel.announcementsState.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val auditLogsState by viewModel.auditLogsState.collectAsStateWithLifecycle()
    val unreadCount by viewModel.unreadNotificationsCount.collectAsStateWithLifecycle()
    val pendingTeamsCount by viewModel.pendingTeamsCount.collectAsStateWithLifecycle()
    val platformHomeConfig by viewModel.platformHomeConfig.collectAsStateWithLifecycle()
    val activeSeason by viewModel.activeOrSelectedSeason.collectAsStateWithLifecycle()
    val selectedGroupId by viewModel.selectedGroupId.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val databaseErrorMessage by viewModel.databaseErrorMessage.collectAsStateWithLifecycle()

    val userProfile = (userProfileState as? UiState.Success)?.data
    val seasons = (seasonsState as? UiState.Success)?.data.orEmpty()
    val groups = (groupsState as? UiState.Success)?.data.orEmpty()
    val approvedTeams = (approvedTeamsState as? UiState.Success)?.data.orEmpty()
    val myTeams = (myTeamsState as? UiState.Success)?.data.orEmpty()
    val adminAllTeams = (adminTeamsState as? UiState.Success)?.data.orEmpty()
    val players = (playersState as? UiState.Success)?.data.orEmpty()
    val matches = (matchesState as? UiState.Success)?.data.orEmpty()
    val announcements = (announcementsState as? UiState.Success)?.data.orEmpty()
    val notifications = (notificationsState as? UiState.Success)?.data.orEmpty()
    val auditLogs = (auditLogsState as? UiState.Success)?.data.orEmpty()

    var currentDest by remember { mutableStateOf(PrimaryDestination.HOME) }
    var superleagueInitialTab by remember { mutableStateOf(SuperleagueTab.STANDINGS) }
    var overlay by remember { mutableStateOf(OverlayScreen.NONE) }

    var showRegisterTeamDialog by remember { mutableStateOf(false) }
    var editingTeam by remember { mutableStateOf<Team?>(null) }
    var inspectingTeamId by remember { mutableStateOf<String?>(null) }
    var readingAnnouncement by remember { mutableStateOf<Announcement?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.snackbarMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
        }
    }

    // Hardware Back navigation for sub-screens and non-Home tabs
    BackHandler(enabled = overlay != OverlayScreen.NONE) {
        overlay = OverlayScreen.NONE
    }
    BackHandler(enabled = overlay == OverlayScreen.NONE && currentDest != PrimaryDestination.HOME) {
        currentDest = PrimaryDestination.HOME
    }

    val openSeasons = remember(seasons) {
        seasons.filter { it.isRegistrationAvailable }
    }

    val inspectingTeam = remember(inspectingTeamId, approvedTeams, myTeams, adminAllTeams) {
        val id = inspectingTeamId ?: return@remember null
        adminAllTeams.firstOrNull { it.id == id }
            ?: myTeams.firstOrNull { it.id == id }
            ?: approvedTeams.firstOrNull { it.id == id }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(CosmicVoid)) {
        val isExpanded = maxWidth >= 840.dp

        Scaffold(
            containerColor = CosmicVoid,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                if (overlay == OverlayScreen.NONE) {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = CosmicNavy,
                            titleContentColor = TextPrimary
                        ),
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.tm_brand_logo),
                                    contentDescription = "لوگوی TM ProClubs",
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                                Column {
                                    Text(
                                        text = currentDest.labelFa,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "TM ProClubs",
                                        fontFamily = RajdhaniFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = InfinityCyan
                                    )
                                }
                            }
                        },
                        actions = {
                            if (isAdmin) {
                                IconButton(
                                    onClick = { overlay = OverlayScreen.ADMIN_DASHBOARD },
                                    modifier = Modifier.testTag("topbar_admin_button")
                                ) {
                                    BadgedBox(
                                        badge = {
                                            if (pendingTeamsCount > 0) {
                                                Badge(containerColor = ChampionGold, contentColor = Color.Black) {
                                                    Text(pendingTeamsCount.coerceAtMost(99).toFa())
                                                }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AdminPanelSettings,
                                            contentDescription = "پنل مدیریت",
                                            tint = ChampionGold
                                        )
                                    }
                                }
                            }
                            IconButton(
                                onClick = { overlay = OverlayScreen.NOTIFICATIONS },
                                modifier = Modifier.testTag("topbar_notifications_button")
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (unreadCount > 0) {
                                            Badge(containerColor = AlertCrimson) {
                                                Text(unreadCount.coerceAtMost(99).toFa(), color = Color.White)
                                            }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Notifications,
                                        contentDescription = "اعلان‌ها",
                                        tint = TextPrimary
                                    )
                                }
                            }
                        }
                    )
                }
            },
            bottomBar = {
                if (!isExpanded && overlay == OverlayScreen.NONE) {
                    NavigationBar(
                        containerColor = CosmicNavy,
                        tonalElevation = 4.dp,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        PrimaryDestination.entries.forEach { dest ->
                            val selected = currentDest == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentDest = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.labelFa
                                    )
                                },
                                label = { Text(dest.labelFa, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = InfinityCyan,
                                    selectedTextColor = InfinityCyan,
                                    indicatorColor = TmRoyalBlue.copy(alpha = 0.22f),
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted
                                ),
                                modifier = Modifier.testTag("nav_${dest.name.lowercase()}")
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
                if (isExpanded && overlay == OverlayScreen.NONE) {
                    NavigationRail(
                        containerColor = CosmicNavy,
                        contentColor = TextPrimary
                    ) {
                        Spacer(Modifier.height(12.dp))
                        PrimaryDestination.entries.forEach { dest ->
                            val selected = currentDest == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentDest = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.labelFa
                                    )
                                },
                                label = { Text(dest.labelFa) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (overlay) {
                        OverlayScreen.NOTIFICATIONS -> {
                            NotificationsScreen(
                                notifications = notifications,
                                onMarkSeen = viewModel::markNotificationSeen,
                                onMarkAllSeen = viewModel::markAllNotificationsSeen,
                                onBack = { overlay = OverlayScreen.NONE }
                            )
                        }

                        OverlayScreen.ADMIN_DASHBOARD -> {
                            if (isAdmin) {
                                AdminDashboardScreen(
                                    viewModel = viewModel,
                                    seasons = seasons,
                                    groups = groups,
                                    allTeams = if (adminAllTeams.isNotEmpty()) adminAllTeams else approvedTeams,
                                    allPlayers = players,
                                    matches = matches,
                                    announcements = announcements,
                                    auditLogs = auditLogs,
                                    isBusy = isBusy,
                                    onInspectTeam = { team -> inspectingTeamId = team.id },
                                    onBack = { overlay = OverlayScreen.NONE }
                                )
                            } else {
                                overlay = OverlayScreen.NONE
                            }
                        }

                        OverlayScreen.NONE -> {
                            when (currentDest) {
                                PrimaryDestination.HOME -> HomeScreen(
                                    platformHomeConfig = platformHomeConfig,
                                    activeSeason = activeSeason,
                                    seasons = seasons,
                                    approvedTeams = approvedTeams,
                                    myTeams = myTeams,
                                    matches = matches,
                                    announcements = announcements,
                                    isAdmin = isAdmin,
                                    pendingTeamsCount = pendingTeamsCount,
                                    databaseErrorMessage = databaseErrorMessage,
                                    onSelectEvent = { ev ->
                                        viewModel.selectSeason(ev.id)
                                        superleagueInitialTab = SuperleagueTab.STANDINGS
                                        currentDest = PrimaryDestination.EVENTS
                                    },
                                    onNavigateToStandings = {
                                        superleagueInitialTab = SuperleagueTab.STANDINGS
                                        currentDest = PrimaryDestination.EVENTS
                                    },
                                    onNavigateToMatches = {
                                        superleagueInitialTab = SuperleagueTab.MATCHES
                                        currentDest = PrimaryDestination.EVENTS
                                    },
                                    onNavigateToTeams = { currentDest = PrimaryDestination.TEAMS },
                                    onNavigateToNews = { currentDest = PrimaryDestination.NEWS },
                                    onNavigateToAdmin = {
                                        if (isAdmin) overlay = OverlayScreen.ADMIN_DASHBOARD
                                    },
                                    onOpenRegisterTeam = {
                                        editingTeam = null
                                        showRegisterTeamDialog = true
                                    },
                                    onAnnouncementClick = { readingAnnouncement = it }
                                )

                                PrimaryDestination.EVENTS -> SuperleagueScreen(
                                    seasons = seasons,
                                    activeSeason = activeSeason,
                                    groups = groups,
                                    approvedTeams = approvedTeams,
                                    matches = matches,
                                    selectedGroupId = selectedGroupId,
                                    initialTab = superleagueInitialTab,
                                    onSelectSeason = viewModel::selectSeason,
                                    onSelectGroup = viewModel::selectGroup,
                                    onTeamClick = { inspectingTeamId = it.id },
                                    onOpenRegisterTeam = { ev ->
                                        viewModel.selectSeason(ev.id)
                                        editingTeam = null
                                        showRegisterTeamDialog = true
                                    }
                                )

                                PrimaryDestination.TEAMS -> TeamsScreen(
                                    seasons = seasons,
                                    groups = groups,
                                    approvedTeams = approvedTeams,
                                    myTeams = myTeams,
                                    allPlayers = players,
                                    onOpenRegisterTeam = {
                                        editingTeam = null
                                        showRegisterTeamDialog = true
                                    },
                                    onEditTeam = {
                                        editingTeam = it
                                        showRegisterTeamDialog = true
                                    },
                                    onDeleteTeam = { viewModel.deleteTeam(it) },
                                    onTeamClick = { inspectingTeamId = it.id }
                                )

                                PrimaryDestination.NEWS -> NewsScreen(
                                    announcements = announcements,
                                    isAdmin = isAdmin,
                                    onOpenAdminNews = { overlay = OverlayScreen.ADMIN_DASHBOARD },
                                    onSelectAnnouncement = { readingAnnouncement = it }
                                )

                                PrimaryDestination.ACCOUNT -> AccountScreen(
                                    userProfile = userProfile,
                                    userEmail = currentUserEmail,
                                    userUsername = currentUserUsername,
                                    userPhone = currentUserPhone,
                                    isAdmin = isAdmin,
                                    myTeams = myTeams,
                                    unreadNotifications = unreadCount,
                                    isBusy = isBusy,
                                    onSaveProfile = { name, ea, contact ->
                                        viewModel.updateProfile(name, ea, contact)
                                    },
                                    onOpenNotifications = { overlay = OverlayScreen.NOTIFICATIONS },
                                    onOpenMyTeams = { currentDest = PrimaryDestination.TEAMS },
                                    onOpenAdminDashboard = { overlay = OverlayScreen.ADMIN_DASHBOARD },
                                    onSignOut = {
                                        scope.launch {
                                            SupabaseClientManager.clearSession(context)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // --- GLOBAL MODALS ---

    if (showRegisterTeamDialog) {
        TeamRegistrationDialog(
            openSeasons = openSeasons,
            editingTeam = editingTeam,
            isBusy = isBusy,
            isAdmin = isAdmin,
            onOpenAdmin = { overlay = OverlayScreen.ADMIN_DASHBOARD },
            onDismiss = {
                showRegisterTeamDialog = false
                editingTeam = null
            },
            onSubmitNew = { seasonId, name, tag, platform, accent, bio, logo ->
                viewModel.registerTeam(seasonId, name, tag, platform, accent, bio, logo) {
                    showRegisterTeamDialog = false
                    editingTeam = null
                }
            },
            onSubmitEdit = { team, name, tag, platform, accent, bio, logo, resubmit ->
                viewModel.updateTeamByManager(team, name, tag, platform, accent, bio, logo, resubmit) {
                    showRegisterTeamDialog = false
                    editingTeam = null
                }
            }
        )
    }

    inspectingTeam?.let { team ->
        val teamPlayers = players.filter { it.teamId == team.id }
        val seasonName = seasons.firstOrNull { it.id == team.seasonId }?.name ?: "TMPROCLUBS"
        val groupName = groups.firstOrNull { it.id == team.groupId }?.name
        val canManageRoster = isAdmin || (team.managerId == currentUserId && team.statusEnum != TeamStatus.REJECTED)
        TeamDetailDialog(
            team = team,
            seasonName = seasonName,
            groupName = groupName,
            players = teamPlayers,
            canManageRoster = canManageRoster,
            isBusy = isBusy,
            onDismiss = { inspectingTeamId = null },
            onAddPlayer = { fullName, gamertag, pos, num, role ->
                viewModel.addPlayer(team, fullName, gamertag, pos, num, role, teamPlayers)
            },
            onUpdatePlayer = { player, fullName, gamertag, pos, num, role ->
                viewModel.updatePlayer(player, fullName, gamertag, pos, num, role, teamPlayers)
            },
            onRemovePlayer = { player ->
                viewModel.removePlayer(team, player, teamPlayers.size)
            }
        )
    }

    readingAnnouncement?.let { ann ->
        AnnouncementDetailDialog(
            announcement = ann,
            onDismiss = { readingAnnouncement = null }
        )
    }
}
