package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    val detailFa: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val accentColor: Color
) {
    HOME("خانه", "پلتفرم", Icons.Rounded.Home, Icons.Outlined.Home, InfinityCyan),
    EVENTS("رویدادها", "جدول و بازی", Icons.Rounded.EmojiEvents, Icons.Outlined.EmojiEvents, ChampionGold),
    TEAMS("تیم‌ها", "جذب و قرارداد", Icons.Rounded.Groups, Icons.Outlined.Groups, PitchEmerald),
    NEWS("اخبار", "اطلاعیه‌ها", Icons.Rounded.Newspaper, Icons.Outlined.Newspaper, InfinityViolet),
    ACCOUNT("حساب", "پروفایل", Icons.Rounded.Person, Icons.Outlined.Person, TmRoyalBlue)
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
                currentUserDisplayName = user.displayName,
                currentUserFirstName = user.firstName,
                currentUserLastName = user.lastName,
                currentUserGamertag = user.gamertag,
                currentUserPlatform = user.platform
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
    currentUserDisplayName: String,
    currentUserFirstName: String,
    currentUserLastName: String,
    currentUserGamertag: String,
    currentUserPlatform: String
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
                    currentUserDisplayName = currentUserDisplayName,
                    currentUserFirstName = currentUserFirstName,
                    currentUserLastName = currentUserLastName,
                    currentUserGamertag = currentUserGamertag,
                    currentUserPlatform = currentUserPlatform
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
    val joinRequestsState by viewModel.joinRequestsState.collectAsStateWithLifecycle()
    val playerContractsState by viewModel.playerContractsState.collectAsStateWithLifecycle()
    val clubMessagesState by viewModel.clubMessagesState.collectAsStateWithLifecycle()
    val matchesState by viewModel.matchesState.collectAsStateWithLifecycle()
    val announcementsState by viewModel.announcementsState.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val auditLogsState by viewModel.auditLogsState.collectAsStateWithLifecycle()
    val unreadCount by viewModel.unreadNotificationsCount.collectAsStateWithLifecycle()
    val pendingTeamsCount by viewModel.pendingTeamsCount.collectAsStateWithLifecycle()
    val platformHomeConfig by viewModel.platformHomeConfig.collectAsStateWithLifecycle()
    val activeSeason by viewModel.activeOrSelectedSeason.collectAsStateWithLifecycle()
    val selectedGroupId by viewModel.selectedGroupId.collectAsStateWithLifecycle()
    val playerAccountsDirectory by viewModel.playerAccountsDirectory.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val databaseErrorMessage by viewModel.databaseErrorMessage.collectAsStateWithLifecycle()

    val userProfile = (userProfileState as? UiState.Success)?.data
    val seasons = (seasonsState as? UiState.Success)?.data.orEmpty()
    val groups = (groupsState as? UiState.Success)?.data.orEmpty()
    val approvedTeams = (approvedTeamsState as? UiState.Success)?.data.orEmpty()
    val myTeams = (myTeamsState as? UiState.Success)?.data.orEmpty()
    val adminAllTeams = (adminTeamsState as? UiState.Success)?.data.orEmpty()
    val players = (playersState as? UiState.Success)?.data.orEmpty()
    val joinRequests = (joinRequestsState as? UiState.Success)?.data.orEmpty()
    val playerContracts = (playerContractsState as? UiState.Success)?.data.orEmpty()
    val clubMessages = (clubMessagesState as? UiState.Success)?.data.orEmpty()
    val matches = (matchesState as? UiState.Success)?.data.orEmpty()
    val announcements = (announcementsState as? UiState.Success)?.data.orEmpty()
    val notifications = (notificationsState as? UiState.Success)?.data.orEmpty()
    val auditLogs = (auditLogsState as? UiState.Success)?.data.orEmpty()

    var currentDest by remember { mutableStateOf(PrimaryDestination.HOME) }
    var superleagueInitialTab by remember { mutableStateOf(SuperleagueTab.STANDINGS) }
    var teamsInitialTab by remember { mutableIntStateOf(0) }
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

    val allKnownTeams = remember(approvedTeams, myTeams, adminAllTeams) {
        (adminAllTeams + myTeams + approvedTeams).distinctBy { it.id }
    }

    val inspectingTeam = remember(inspectingTeamId, allKnownTeams) {
        val id = inspectingTeamId ?: return@remember null
        allKnownTeams.firstOrNull { it.id == id }
    }

    val effectiveUserFullName = remember(userProfile, currentUserFirstName, currentUserLastName, currentUserDisplayName) {
        userProfile?.fullName?.ifBlank {
            listOf(currentUserFirstName, currentUserLastName).filter { it.isNotBlank() }.joinToString(" ")
                .ifBlank { currentUserDisplayName.ifBlank { "بازیکن" } }
        } ?: currentUserDisplayName.ifBlank { "بازیکن" }
    }
    val effectiveUserGamertag = remember(userProfile, currentUserGamertag) {
        userProfile?.effectiveGamertag?.ifBlank { currentUserGamertag } ?: currentUserGamertag
    }

    val recruitingTeamsCount = remember(approvedTeams) {
        approvedTeams.count { it.isRecruiting }
    }
    val myPendingContractsCount = remember(playerContracts, currentUserId, effectiveUserGamertag) {
        playerContracts.count {
            it.statusEnum == ContractStatus.PENDING &&
                (it.playerUserId == currentUserId ||
                    (effectiveUserGamertag.isNotBlank() && it.playerGamertag.equals(effectiveUserGamertag, ignoreCase = true)))
        }
    }
    val managerPendingRequestsCount = remember(joinRequests, myTeams, currentUserId) {
        val ownedIds = myTeams.filter { it.managerId == currentUserId }.map { it.id }.toSet()
        joinRequests.count { it.teamId in ownedIds && it.statusEnum == JoinRequestStatus.PENDING }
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
                    TmDetailedBottomBar(
                        currentDest = currentDest,
                        eventsBadgeCount = openSeasons.size,
                        teamsBadgeCount = if (managerPendingRequestsCount > 0) managerPendingRequestsCount else recruitingTeamsCount,
                        newsBadgeCount = announcements.count { it.pinned },
                        accountBadgeCount = myPendingContractsCount,
                        onSelectDestination = { dest ->
                            if (dest == PrimaryDestination.TEAMS) teamsInitialTab = 0
                            currentDest = dest
                        }
                    )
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
                                onClick = {
                                    if (dest == PrimaryDestination.TEAMS) teamsInitialTab = 0
                                    currentDest = dest
                                },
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
                            AnimatedContent(
                                targetState = currentDest,
                                transitionSpec = {
                                    fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(160))
                                },
                                label = "main_destination_transition"
                            ) { dest ->
                                when (dest) {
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
                                        onNavigateToTeams = {
                                            teamsInitialTab = 0
                                            currentDest = PrimaryDestination.TEAMS
                                        },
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
                                        currentUserId = currentUserId,
                                        userProfile = userProfile,
                                        seasons = seasons,
                                        groups = groups,
                                        approvedTeams = approvedTeams,
                                        myTeams = myTeams,
                                        allPlayers = players,
                                        joinRequests = joinRequests,
                                        playerContracts = playerContracts,
                                        clubMessages = clubMessages,
                                        playerAccountsDirectory = playerAccountsDirectory,
                                        isBusy = isBusy,
                                        initialTab = teamsInitialTab,
                                        onOpenRegisterTeam = {
                                            editingTeam = null
                                            showRegisterTeamDialog = true
                                        },
                                        onEditTeam = {
                                            editingTeam = it
                                            showRegisterTeamDialog = true
                                        },
                                        onDeleteTeam = { viewModel.deleteTeam(it) },
                                        onTeamClick = { inspectingTeamId = it.id },
                                        onUpdateTeamRecruitment = { team, isRecruiting, positions, note ->
                                            viewModel.updateTeamRecruitmentStatus(team, isRecruiting, positions, note)
                                        },
                                        onSubmitJoinRequest = { team, pos, note ->
                                            viewModel.submitTeamJoinRequest(team, pos, note)
                                        },
                                        onRespondToJoinRequest = { req, team, approve, teamPlayers ->
                                            val newStatus = if (approve) JoinRequestStatus.APPROVED else JoinRequestStatus.REJECTED
                                            viewModel.respondToJoinRequestByManager(req, team, newStatus, teamPlayers)
                                        },
                                        onSendContractOffer = { team, pUid, pName, pTag, plat, pos, dur, terms, desc ->
                                            viewModel.sendContractOfferByManager(
                                                team = team,
                                                playerUserId = pUid,
                                                playerName = pName,
                                                playerGamertag = pTag,
                                                playerPlatform = plat,
                                                position = pos,
                                                durationText = dur,
                                                termsText = terms,
                                                description = desc
                                            )
                                        },
                                        onRespondToContract = { contract, accept ->
                                            val newStatus = if (accept) ContractStatus.ACCEPTED else ContractStatus.REJECTED
                                            val contractTeam = allKnownTeams.firstOrNull { it.id == contract.teamId }
                                            val contractTeamPlayers = players.filter { it.teamId == contract.teamId }
                                            viewModel.respondToContractByPlayer(
                                                contract = contract,
                                                newStatus = newStatus,
                                                team = contractTeam,
                                                existingTeamPlayers = contractTeamPlayers
                                            )
                                        },
                                        onSendClubMessage = { team, targetUid, targetName, targetTag, msg ->
                                            viewModel.sendClubMessage(
                                                team = team,
                                                targetPlayerUserId = targetUid,
                                                targetPlayerName = targetName,
                                                targetPlayerGamertag = targetTag,
                                                messageText = msg
                                            )
                                        }
                                    )

                                    PrimaryDestination.NEWS -> NewsScreen(
                                        announcements = announcements,
                                        isAdmin = isAdmin,
                                        onOpenAdminNews = { overlay = OverlayScreen.ADMIN_DASHBOARD },
                                        onSelectAnnouncement = { readingAnnouncement = it }
                                    )

                                    PrimaryDestination.ACCOUNT -> AccountScreen(
                                        currentUserId = currentUserId,
                                        userProfile = userProfile,
                                        userEmail = currentUserEmail,
                                        userUsername = currentUserUsername,
                                        userPhone = currentUserPhone,
                                        userFirstNameFallback = currentUserFirstName,
                                        userLastNameFallback = currentUserLastName,
                                        userGamertagFallback = currentUserGamertag,
                                        userPlatformFallback = currentUserPlatform,
                                        isAdmin = isAdmin,
                                        approvedTeams = approvedTeams,
                                        myTeams = myTeams,
                                        seasons = seasons,
                                        joinRequests = joinRequests,
                                        playerContracts = playerContracts,
                                        clubMessages = clubMessages,
                                        unreadNotifications = unreadCount,
                                        isBusy = isBusy,
                                        onSaveProfile = { first, last, tag, plat, contact ->
                                            viewModel.updateProfile(
                                                firstName = first,
                                                lastName = last,
                                                gamertag = tag,
                                                platform = plat,
                                                contactHandle = contact
                                            )
                                        },
                                        onInspectTeam = { inspectingTeamId = it.id },
                                        onSubmitJoinRequest = { team, pos, note ->
                                            viewModel.submitTeamJoinRequest(team, pos, note)
                                        },
                                        onSendClubMessage = { team, targetUid, targetName, targetTag, msg ->
                                            viewModel.sendClubMessage(
                                                team = team,
                                                targetPlayerUserId = targetUid,
                                                targetPlayerName = targetName,
                                                targetPlayerGamertag = targetTag,
                                                messageText = msg
                                            )
                                        },
                                        onRespondToContract = { contract, accept ->
                                            val newStatus = if (accept) ContractStatus.ACCEPTED else ContractStatus.REJECTED
                                            val contractTeam = allKnownTeams.firstOrNull { it.id == contract.teamId }
                                            val contractTeamPlayers = players.filter { it.teamId == contract.teamId }
                                            viewModel.respondToContractByPlayer(
                                                contract = contract,
                                                newStatus = newStatus,
                                                team = contractTeam,
                                                existingTeamPlayers = contractTeamPlayers
                                            )
                                        },
                                        onOpenNotifications = { overlay = OverlayScreen.NOTIFICATIONS },
                                        onOpenTeamManagerPanel = {
                                            teamsInitialTab = 1
                                            currentDest = PrimaryDestination.TEAMS
                                        },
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
        val myJoinReq = joinRequests.firstOrNull { it.teamId == team.id && it.playerUserId == currentUserId }
        val teamConversation = clubMessages.filter {
            it.teamId == team.id &&
                (it.playerUserId == currentUserId || it.senderId == currentUserId)
        }

        TeamDetailDialog(
            team = team,
            seasonName = seasonName,
            groupName = groupName,
            players = teamPlayers,
            canManageRoster = canManageRoster,
            currentUserId = currentUserId,
            existingJoinRequest = myJoinReq,
            teamMessages = teamConversation,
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
            },
            onSendJoinRequest = { pos, note ->
                viewModel.submitTeamJoinRequest(team, pos, note)
            },
            onSendMessageToManager = { text ->
                viewModel.sendClubMessage(
                    team = team,
                    targetPlayerUserId = currentUserId,
                    targetPlayerName = effectiveUserFullName,
                    targetPlayerGamertag = effectiveUserGamertag,
                    messageText = text
                )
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

@Composable
private fun TmDetailedBottomBar(
    currentDest: PrimaryDestination,
    eventsBadgeCount: Int,
    teamsBadgeCount: Int,
    newsBadgeCount: Int,
    accountBadgeCount: Int,
    onSelectDestination: (PrimaryDestination) -> Unit
) {
    Surface(
        color = CosmicNavy,
        tonalElevation = 8.dp,
        shadowElevation = 16.dp,
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.horizontalGradient(
                listOf(
                    CosmicBorder,
                    currentDest.accentColor.copy(alpha = 0.65f),
                    CosmicBorder
                )
            )
        ),
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PrimaryDestination.entries.forEach { dest ->
                val selected = currentDest == dest
                val badgeCount = when (dest) {
                    PrimaryDestination.HOME -> 0
                    PrimaryDestination.EVENTS -> eventsBadgeCount
                    PrimaryDestination.TEAMS -> teamsBadgeCount
                    PrimaryDestination.NEWS -> newsBadgeCount
                    PrimaryDestination.ACCOUNT -> accountBadgeCount
                }
                val interactionSource = remember { MutableInteractionSource() }
                val isHovered by interactionSource.collectIsHoveredAsState()
                val isPressed by interactionSource.collectIsPressedAsState()

                val scale by animateFloatAsState(
                    targetValue = when {
                        isPressed -> 0.93f
                        selected -> 1.03f
                        isHovered -> 1.02f
                        else -> 1f
                    },
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    ),
                    label = "bottom_nav_scale_${dest.name}"
                )

                val pillColor by animateColorAsState(
                    targetValue = when {
                        selected -> dest.accentColor.copy(alpha = 0.20f)
                        isHovered || isPressed -> CosmicSurfaceHigh
                        else -> Color.Transparent
                    },
                    label = "bottom_nav_pill_${dest.name}"
                )

                val borderColor by animateColorAsState(
                    targetValue = when {
                        selected -> dest.accentColor.copy(alpha = 0.65f)
                        isHovered -> dest.accentColor.copy(alpha = 0.35f)
                        else -> Color.Transparent
                    },
                    label = "bottom_nav_border_${dest.name}"
                )

                val contentColor by animateColorAsState(
                    targetValue = when {
                        selected -> dest.accentColor
                        isHovered -> TextPrimary
                        else -> TextSecondary
                    },
                    label = "bottom_nav_content_${dest.name}"
                )

                Box(
                    modifier = Modifier
                        .weight(if (selected) 1.22f else 1f)
                        .heightIn(min = 58.dp)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                        .clip(RoundedCornerShape(16.dp))
                        .background(pillColor)
                        .border(1.dp, borderColor, RoundedCornerShape(16.dp))
                        .hoverable(interactionSource = interactionSource)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = { onSelectDestination(dest) }
                        )
                        .padding(horizontal = 4.dp, vertical = 6.dp)
                        .testTag("nav_${dest.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        // Top glowing indicator dot for active tab
                        Box(
                            modifier = Modifier
                                .width(if (selected) 20.dp else 6.dp)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(
                                    if (selected) dest.accentColor
                                    else if (isHovered) dest.accentColor.copy(alpha = 0.4f)
                                    else Color.Transparent
                                )
                        )

                        BadgedBox(
                            badge = {
                                if (badgeCount > 0) {
                                    Badge(
                                        containerColor = if (selected) dest.accentColor else CosmicSurfaceHigh,
                                        contentColor = if (selected) Color.Black else dest.accentColor
                                    ) {
                                        Text(
                                            text = badgeCount.coerceAtMost(99).toFa(),
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                contentDescription = dest.labelFa,
                                tint = contentColor,
                                modifier = Modifier.size(if (selected) 22.dp else 20.dp)
                            )
                        }

                        Text(
                            text = dest.labelFa,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) TextPrimary else contentColor,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Text(
                            text = dest.detailFa,
                            fontSize = 9.sp,
                            color = if (selected) dest.accentColor else TextMuted,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
