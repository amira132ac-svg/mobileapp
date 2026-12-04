package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.components.*
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeamsScreen(
    currentUserId: String,
    userProfile: UserProfile?,
    seasons: List<Season>,
    groups: List<LeagueGroup>,
    approvedTeams: List<Team>,
    myTeams: List<Team>,
    allPlayers: List<Player>,
    joinRequests: List<TeamJoinRequest>,
    playerContracts: List<PlayerContract>,
    clubMessages: List<ClubMessage>,
    playerAccountsDirectory: List<PlayerAccountDirectoryItem> = emptyList(),
    isBusy: Boolean,
    initialTab: Int = 0,
    onOpenRegisterTeam: () -> Unit,
    onEditTeam: (Team) -> Unit,
    onDeleteTeam: (Team) -> Unit,
    onTeamClick: (Team) -> Unit,
    onUpdateTeamRecruitment: (
        team: Team,
        isRecruiting: Boolean,
        recruitingPositions: List<PlayerPosition>,
        recruitingNote: String?
    ) -> Unit = { _, _, _, _ -> },
    onSubmitJoinRequest: (team: Team, preferredPosition: PlayerPosition, note: String?) -> Unit,
    onRespondToJoinRequest: (request: TeamJoinRequest, team: Team, approve: Boolean, existingTeamPlayers: List<Player>) -> Unit,
    onSendContractOffer: (
        team: Team,
        playerUserId: String,
        playerName: String,
        playerGamertag: String,
        platform: PlatformType,
        position: PlayerPosition,
        durationText: String,
        termsText: String,
        description: String
    ) -> Unit,
    onRespondToContract: (contract: PlayerContract, accept: Boolean) -> Unit,
    onSendClubMessage: (
        team: Team,
        targetPlayerUserId: String,
        targetPlayerName: String,
        targetPlayerGamertag: String,
        messageText: String
    ) -> Unit
) {
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) } // 0 = Active Teams Directory, 1 = Team Manager Panel
    var searchQuery by remember { mutableStateOf("") }
    var onlyRecruitingTeams by remember { mutableStateOf(false) }
    var filterRecruitingPosition by remember { mutableStateOf<PlayerPosition?>(null) }

    // Role-based access check: ONLY teams where managerId == currentUserId belong to this manager
    val ownedTeams = remember(myTeams, currentUserId) {
        myTeams.filter { it.managerId == currentUserId }
    }
    val isTeamManager = ownedTeams.isNotEmpty()

    var selectedManagedTeamId by remember(ownedTeams) {
        mutableStateOf(ownedTeams.firstOrNull()?.id.orEmpty())
    }
    val activeManagedTeam = remember(ownedTeams, selectedManagedTeamId) {
        ownedTeams.firstOrNull { it.id == selectedManagedTeamId } ?: ownedTeams.firstOrNull()
    }

    // Manager panel sub-sections: 0 = مشخصات و بازیکنان, 1 = درخواست‌های عضویت, 2 = قراردادها, 3 = پیام‌های بازیکنان
    var managerSubTab by remember { mutableIntStateOf(0) }

    // Dialog states
    var requestingJoinTeam by remember { mutableStateOf<Team?>(null) }
    var messagingManagerTeam by remember { mutableStateOf<Team?>(null) }
    var managerMessagingThread by remember { mutableStateOf<PlayerThreadSummary?>(null) }
    var showSendContractDialogForTeam by remember { mutableStateOf<Team?>(null) }
    var contractPrefillPlayer by remember { mutableStateOf<ContractPrefillData?>(null) }
    var inspectingContract by remember { mutableStateOf<PlayerContract?>(null) }

    val seasonNameMap = remember(seasons) { seasons.associate { it.id to it.name } }
    val groupNameMap = remember(groups) { groups.associate { it.id to it.name } }
    val playerCountByTeam = remember(allPlayers) { allPlayers.groupingBy { it.teamId }.eachCount() }

    val myJoinRequestsByTeam = remember(joinRequests, currentUserId) {
        joinRequests.filter { it.playerUserId == currentUserId }.associateBy { it.teamId }
    }

    val recruitingTeamsCount = remember(approvedTeams) {
        approvedTeams.count { it.isRecruiting }
    }

    val filteredApproved = remember(approvedTeams, searchQuery, onlyRecruitingTeams, filterRecruitingPosition) {
        approvedTeams.filter { team ->
            val matchesQuery = searchQuery.isBlank() ||
                team.name.contains(searchQuery, ignoreCase = true) ||
                team.shortTag.contains(searchQuery, ignoreCase = true) ||
                team.managerName.contains(searchQuery, ignoreCase = true) ||
                (team.recruitingNote?.contains(searchQuery, ignoreCase = true) == true)
            val matchesRecruiting = !onlyRecruitingTeams || team.isRecruiting
            val matchesPos = filterRecruitingPosition == null ||
                (team.isRecruiting && (team.recruitingPositions.isEmpty() || filterRecruitingPosition in team.recruitingPositions))
            matchesQuery && matchesRecruiting && matchesPos
        }
    }

    val playerFullName = remember(userProfile) {
        userProfile?.fullName?.ifBlank { "بازیکن" } ?: "بازیکن"
    }
    val playerGamertag = remember(userProfile) {
        userProfile?.effectiveGamertag.orEmpty()
    }

    val managedTeamPlayers = remember(allPlayers, activeManagedTeam?.id) {
        val teamId = activeManagedTeam?.id ?: return@remember emptyList()
        allPlayers.filter { it.teamId == teamId }
    }
    val managedTeamRequests = remember(joinRequests, activeManagedTeam?.id) {
        val teamId = activeManagedTeam?.id ?: return@remember emptyList()
        joinRequests.filter { it.teamId == teamId }
    }
    val pendingRequestsCount = remember(managedTeamRequests) {
        managedTeamRequests.count { it.statusEnum == JoinRequestStatus.PENDING }
    }
    val managedTeamContracts = remember(playerContracts, activeManagedTeam?.id) {
        val teamId = activeManagedTeam?.id ?: return@remember emptyList()
        playerContracts.filter { it.teamId == teamId }
    }
    val managedTeamMessages = remember(clubMessages, activeManagedTeam?.id) {
        val teamId = activeManagedTeam?.id ?: return@remember emptyList()
        clubMessages.filter { it.teamId == teamId }
    }
    val playerThreads = remember(managedTeamMessages, activeManagedTeam?.managerId) {
        val mgrId = activeManagedTeam?.managerId.orEmpty()
        managedTeamMessages
            .groupBy { it.playerUserId.ifBlank { it.senderId } }
            .mapNotNull { (pUid, msgs) ->
                if (pUid.isBlank() || pUid == mgrId) return@mapNotNull null
                val latest = msgs.maxByOrNull { it.createdAt ?: 0L } ?: return@mapNotNull null
                val pName = msgs.firstOrNull { it.playerName.isNotBlank() }?.playerName
                    ?: msgs.firstOrNull { it.senderId == pUid }?.senderName
                    ?: "بازیکن"
                val pTag = msgs.firstOrNull { it.playerGamertag.isNotBlank() }?.playerGamertag.orEmpty()
                PlayerThreadSummary(
                    playerUserId = pUid,
                    playerName = pName,
                    playerGamertag = pTag,
                    lastMessage = latest.messageText,
                    messageCount = msgs.size
                )
            }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicVoid)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            PrimaryTabRow(
                selectedTabIndex = selectedTab,
                containerColor = CosmicNavy,
                contentColor = InfinityCyan
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("تیم‌های فعال (${approvedTeams.size.toFa()})") },
                    modifier = Modifier.testTag("teams_tab_approved")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = {
                        Text(
                            if (isTeamManager) "پنل مدیر تیم (${ownedTeams.size.toFa()})"
                            else "پنل مدیران تیم"
                        )
                    },
                    modifier = Modifier.testTag("teams_tab_my_dashboard")
                )
            }

            if (selectedTab == 0) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("جستجوی نام تیم، کد اختصاری، مدیر یا شرایط جذب...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "جستجو") },
                        trailingIcon = if (searchQuery.isNotEmpty()) {
                            {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "پاک کردن")
                                }
                            }
                        } else null,
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("teams_search_input")
                    )

                    // Recruiting Teams Filter Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = !onlyRecruitingTeams && filterRecruitingPosition == null,
                            onClick = {
                                onlyRecruitingTeams = false
                                filterRecruitingPosition = null
                            },
                            label = { Text("همه تیم‌ها (${approvedTeams.size.toFa()})") },
                            leadingIcon = {
                                Icon(Icons.Rounded.Groups, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            modifier = Modifier.testTag("filter_all_teams_chip")
                        )
                        FilterChip(
                            selected = onlyRecruitingTeams,
                            onClick = {
                                onlyRecruitingTeams = !onlyRecruitingTeams
                                if (!onlyRecruitingTeams) filterRecruitingPosition = null
                            },
                            label = {
                                Text(
                                    text = "تیم‌های نیازمند بازیکن (${recruitingTeamsCount.toFa()})",
                                    fontWeight = if (onlyRecruitingTeams) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.PersonSearch,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PitchEmerald.copy(alpha = 0.24f),
                                selectedLabelColor = PitchEmerald,
                                selectedLeadingIconColor = PitchEmerald
                            ),
                            modifier = Modifier.testTag("filter_recruiting_teams_chip")
                        )

                        PlayerPosition.entries.forEach { pos ->
                            val isPosSelected = filterRecruitingPosition == pos
                            FilterChip(
                                selected = isPosSelected,
                                onClick = {
                                    if (isPosSelected) {
                                        filterRecruitingPosition = null
                                    } else {
                                        onlyRecruitingTeams = true
                                        filterRecruitingPosition = pos
                                    }
                                },
                                label = { Text("نیاز به ${pos.shortCode}") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = positionColor(pos).copy(alpha = 0.24f),
                                    selectedLabelColor = positionColor(pos)
                                )
                            )
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (selectedTab == 0) {
                    if (filteredApproved.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                icon = Icons.Rounded.Shield,
                                title = "هنوز تیم تأییدشده‌ای وجود ندارد",
                                message = "مدیران تیم‌ها می‌توانند از دکمه ثبت‌نام تیم جدید برای حضور در رویدادهای باز پلتفرم اقدام کنند.",
                                actionLabel = "ثبت‌نام تیم جدید",
                                onActionClick = onOpenRegisterTeam
                            )
                        }
                    } else {
                        items(filteredApproved, key = { it.id }) { team ->
                            val myReq = myJoinRequestsByTeam[team.id]
                            val isOwnTeam = team.managerId == currentUserId
                            TeamCardItem(
                                team = team,
                                seasonName = seasonNameMap[team.seasonId] ?: "TMPROCLUBS",
                                groupName = team.groupId?.let { groupNameMap[it] },
                                actualPlayerCount = playerCountByTeam[team.id] ?: team.playerCount.toInt(),
                                isManagerView = false,
                                isOwnTeam = isOwnTeam,
                                myJoinRequest = myReq,
                                onClick = { onTeamClick(team) },
                                onEdit = { if (isOwnTeam) onEditTeam(team) },
                                onDelete = { if (isOwnTeam) onDeleteTeam(team) },
                                onRequestJoin = { requestingJoinTeam = team },
                                onMessageManager = { messagingManagerTeam = team },
                                onOpenManagerPanel = {
                                    selectedManagedTeamId = team.id
                                    selectedTab = 1
                                }
                            )
                        }
                    }
                } else {
                    // TAB 1: DEDICATED TEAM MANAGER PANEL (STRICT ROLE-BASED ACCESS)
                    if (!isTeamManager || activeManagedTeam == null) {
                        item {
                            CosmicCard(accentBorder = WarningAmber.copy(alpha = 0.6f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = null,
                                        tint = WarningAmber,
                                        modifier = Modifier.size(32.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "پنل اختصاصی مدیران تیم",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = TextPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "دسترسی به پنل مدیریت تیم‌ها، ارسال فرم قرارداد و مدیریت درخواست‌های عضویت فقط مخصوص مدیران تیم‌ها است. کاربران عادی به پنل مدیریتی سایر تیم‌ها دسترسی ندارند.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary
                                        )
                                    }
                                }
                                Spacer(Modifier.height(14.dp))
                                Button(
                                    onClick = onOpenRegisterTeam,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = TmRoyalBlue),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.AddBusiness, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("ثبت تیم جدید و دریافت پنل مدیریت تیم", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    } else {
                        // Multi-team selector if manager owns multiple teams across seasons
                        if (ownedTeams.size > 1) {
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ownedTeams.forEach { t ->
                                        val selected = t.id == activeManagedTeam.id
                                        FilterChip(
                                            selected = selected,
                                            onClick = { selectedManagedTeamId = t.id },
                                            label = {
                                                Text(
                                                    text = "${t.name} [${t.shortTag}]",
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                )
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Rounded.Shield,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        val managedTeam = activeManagedTeam

                        // Team Manager Header Card
                        item {
                            TeamCardItem(
                                team = managedTeam,
                                seasonName = seasonNameMap[managedTeam.seasonId] ?: "TMPROCLUBS",
                                groupName = managedTeam.groupId?.let { groupNameMap[it] },
                                actualPlayerCount = managedTeamPlayers.size,
                                isManagerView = true,
                                isOwnTeam = true,
                                myJoinRequest = null,
                                onClick = { onTeamClick(managedTeam) },
                                onEdit = { onEditTeam(managedTeam) },
                                onDelete = { onDeleteTeam(managedTeam) },
                                onRequestJoin = {},
                                onMessageManager = {},
                                onOpenManagerPanel = {}
                            )
                        }

                        // Manager Recruitment Toggle & Position Needs Card
                        item {
                            ManagerRecruitmentControlCard(
                                team = managedTeam,
                                isBusy = isBusy,
                                onSaveRecruitment = { isRecruiting, positions, note ->
                                    onUpdateTeamRecruitment(managedTeam, isRecruiting, positions, note)
                                }
                            )
                        }

                        // Manager Panel Sub-Navigation
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ManagerSubTabChip(
                                    title = "ترکیب و بازیکنان (${managedTeamPlayers.size.toFa()})",
                                    icon = Icons.Rounded.Groups,
                                    selected = managerSubTab == 0,
                                    badgeCount = 0,
                                    onClick = { managerSubTab = 0 }
                                )
                                ManagerSubTabChip(
                                    title = "درخواست‌های عضویت (${managedTeamRequests.size.toFa()})",
                                    icon = Icons.Rounded.PersonAdd,
                                    selected = managerSubTab == 1,
                                    badgeCount = pendingRequestsCount,
                                    onClick = { managerSubTab = 1 }
                                )
                                ManagerSubTabChip(
                                    title = "سیستم قراردادها (${managedTeamContracts.size.toFa()})",
                                    icon = Icons.Rounded.Description,
                                    selected = managerSubTab == 2,
                                    badgeCount = 0,
                                    onClick = { managerSubTab = 2 }
                                )
                                ManagerSubTabChip(
                                    title = "پیام‌های بازیکنان (${playerThreads.size.toFa()})",
                                    icon = Icons.Rounded.Forum,
                                    selected = managerSubTab == 3,
                                    badgeCount = 0,
                                    onClick = { managerSubTab = 3 }
                                )
                            }
                        }

                        when (managerSubTab) {
                            0 -> {
                                // Squad & Quick Contract Action
                                item {
                                    CosmicCard(accentBorder = PitchEmerald.copy(alpha = 0.45f)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "بازیکنان تیم ${managedTeam.name}",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = TextPrimary,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "می‌توانید ترکیب تیم را مدیریت کنید یا برای هر بازیکن فرم قرارداد رسمی ارسال نمایید.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = TextSecondary
                                                )
                                            }
                                            Button(
                                                onClick = { onTeamClick(managedTeam) },
                                                shape = RoundedCornerShape(10.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = TmRoyalBlue)
                                            ) {
                                                Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("مدیریت ترکیب")
                                            }
                                        }
                                    }
                                }

                                if (managedTeamPlayers.isEmpty()) {
                                    item {
                                        EmptyStatePanel(
                                            icon = Icons.Rounded.PeopleOutline,
                                            title = "هنوز بازیکنی در ترکیب ثبت نشده است",
                                            message = "از بخش «مدیریت ترکیب» یا با تأیید درخواست‌های عضویت و قراردادها، بازیکنان تیم را اضافه کنید.",
                                            actionLabel = "افزودن بازیکن",
                                            onActionClick = { onTeamClick(managedTeam) }
                                        )
                                    }
                                } else {
                                    items(managedTeamPlayers, key = { it.id }) { player ->
                                        CosmicCard {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = player.fullName,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        color = TextPrimary,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Text(
                                                        text = "گیمرتگ: ${player.gamertag} • پست: ${player.positionEnum.labelFa} • شماره ${player.jerseyNumber.toFa()}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = InfinityCyan
                                                    )
                                                }
                                                OutlinedButton(
                                                    onClick = {
                                                        contractPrefillPlayer = ContractPrefillData(
                                                            playerUserId = "",
                                                            playerName = player.fullName,
                                                            playerGamertag = player.gamertag,
                                                            platform = managedTeam.platformEnum.let {
                                                                if (it == PlatformType.CROSSPLAY) PlatformType.PS5 else it
                                                            },
                                                            position = player.positionEnum
                                                        )
                                                        showSendContractDialogForTeam = managedTeam
                                                    },
                                                    shape = RoundedCornerShape(10.dp)
                                                ) {
                                                    Icon(Icons.Rounded.Assignment, contentDescription = null, modifier = Modifier.size(16.dp), tint = ChampionGold)
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("ارسال قرارداد", color = ChampionGold, style = MaterialTheme.typography.labelMedium)
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            1 -> {
                                // Incoming Membership Requests for this Team
                                if (managedTeamRequests.isEmpty()) {
                                    item {
                                        EmptyStatePanel(
                                            icon = Icons.Rounded.MarkEmailRead,
                                            title = "درخواست عضویتی ثبت نشده است",
                                            message = "وقتی بازیکنان از بخش «تیم‌ها» برای تیم شما درخواست عضویت ارسال کنند، در این پنل قابل بررسی و تأیید خواهد بود."
                                        )
                                    }
                                } else {
                                    items(managedTeamRequests, key = { it.id }) { req ->
                                        val statusColor = when (req.statusEnum) {
                                            JoinRequestStatus.PENDING -> WarningAmber
                                            JoinRequestStatus.APPROVED -> PitchEmerald
                                            JoinRequestStatus.REJECTED -> AlertCrimson
                                        }
                                        CosmicCard(accentBorder = statusColor.copy(alpha = 0.55f)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = req.playerName,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = TextPrimary,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Text(
                                                        text = "گیمرتگ: ${req.playerGamertag} • پلتفرم: ${req.platformEnum.shortLabel}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = InfinityCyan
                                                    )
                                                    Text(
                                                        text = "پست تخصصی: ${req.positionEnum.labelFa}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = TextSecondary
                                                    )
                                                }
                                                StatusBadge(req.statusEnum.labelFa, statusColor)
                                            }

                                            if (!req.note.isNullOrBlank()) {
                                                Spacer(Modifier.height(8.dp))
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = CosmicSurface.copy(alpha = 0.7f),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Text(
                                                        text = "توضیحات بازیکن: ${req.note}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = TextPrimary,
                                                        modifier = Modifier.padding(10.dp)
                                                    )
                                                }
                                            }

                                            Spacer(Modifier.height(10.dp))
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                if (req.statusEnum == JoinRequestStatus.PENDING) {
                                                    Button(
                                                        onClick = {
                                                            onRespondToJoinRequest(req, managedTeam, true, managedTeamPlayers)
                                                        },
                                                        enabled = !isBusy,
                                                        shape = RoundedCornerShape(10.dp),
                                                        colors = ButtonDefaults.buttonColors(containerColor = PitchEmerald, contentColor = Color.Black),
                                                        modifier = Modifier.weight(1f)
                                                    ) {
                                                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text("تأیید عضویت", fontWeight = FontWeight.Bold)
                                                    }
                                                    OutlinedButton(
                                                        onClick = {
                                                            onRespondToJoinRequest(req, managedTeam, false, managedTeamPlayers)
                                                        },
                                                        enabled = !isBusy,
                                                        shape = RoundedCornerShape(10.dp),
                                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AlertCrimson),
                                                        border = BorderStroke(1.dp, AlertCrimson.copy(alpha = 0.6f))
                                                    ) {
                                                        Text("رد")
                                                    }
                                                }

                                                OutlinedButton(
                                                    onClick = {
                                                        contractPrefillPlayer = ContractPrefillData(
                                                            playerUserId = req.playerUserId,
                                                            playerName = req.playerName,
                                                            playerGamertag = req.playerGamertag,
                                                            platform = req.platformEnum,
                                                            position = req.positionEnum
                                                        )
                                                        showSendContractDialogForTeam = managedTeam
                                                    },
                                                    shape = RoundedCornerShape(10.dp),
                                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ChampionGold),
                                                    border = BorderStroke(1.dp, ChampionGold.copy(alpha = 0.6f))
                                                ) {
                                                    Icon(Icons.Rounded.Assignment, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("فرم قرارداد")
                                                }

                                                if (req.playerUserId.isNotBlank()) {
                                                    IconButton(
                                                        onClick = {
                                                            managerMessagingThread = PlayerThreadSummary(
                                                                playerUserId = req.playerUserId,
                                                                playerName = req.playerName,
                                                                playerGamertag = req.playerGamertag,
                                                                lastMessage = "",
                                                                messageCount = 0
                                                            )
                                                        }
                                                    ) {
                                                        Icon(Icons.Rounded.Chat, contentDescription = "پیام به بازیکن", tint = InfinityCyan)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            2 -> {
                                // Contract System & Sent Contracts Tracker
                                item {
                                    CosmicCard(accentBorder = ChampionGold.copy(alpha = 0.55f)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "سیستم قرارداد باشگاه ${managedTeam.name}",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = ChampionGold,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "فرم قرارداد رسمی شامل نام تیم، نام بازیکن، گیمرتگ، مدت و شرایط قرارداد را ارسال و وضعیت امضای آن را پیگیری کنید.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = TextSecondary
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(12.dp))
                                        Button(
                                            onClick = {
                                                contractPrefillPlayer = null
                                                showSendContractDialogForTeam = managedTeam
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = ChampionGold, contentColor = Color.Black),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("manager_open_send_contract_button")
                                        ) {
                                            Icon(Icons.Rounded.Assignment, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text("ارسال فرم قرارداد جدید برای بازیکن", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }

                                if (managedTeamContracts.isEmpty()) {
                                    item {
                                        EmptyStatePanel(
                                            icon = Icons.Rounded.Description,
                                            title = "هنوز قراردادی ارسال نشده است",
                                            message = "با کلیک روی «ارسال فرم قرارداد جدید»، اولین قرارداد رسمی تیم خود را برای بازیکن مورد نظر ارسال کنید."
                                        )
                                    }
                                } else {
                                    items(managedTeamContracts, key = { it.id }) { contract ->
                                        val statusColor = when (contract.statusEnum) {
                                            ContractStatus.PENDING -> WarningAmber
                                            ContractStatus.ACCEPTED -> PitchEmerald
                                            ContractStatus.REJECTED -> AlertCrimson
                                        }
                                        CosmicCard(
                                            onClick = { inspectingContract = contract },
                                            accentBorder = statusColor.copy(alpha = 0.55f)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "${contract.playerName} (${contract.playerGamertag})",
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = TextPrimary,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Text(
                                                        text = "مدت قرارداد: ${contract.durationText} • پست: ${contract.positionEnum.labelFa}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = InfinityCyan
                                                    )
                                                }
                                                StatusBadge(contract.statusEnum.labelFa, statusColor)
                                            }
                                            Spacer(Modifier.height(6.dp))
                                            Text(
                                                text = "شرایط: ${contract.termsText}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextSecondary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            3 -> {
                                // Player Messages Inbox for Team Manager
                                if (playerThreads.isEmpty()) {
                                    item {
                                        EmptyStatePanel(
                                            icon = Icons.Rounded.Forum,
                                            title = "پیامی از سوی بازیکنان دریافت نشده است",
                                            message = "وقتی بازیکنان از پروفایل تیم به شما پیام بدهند، گفتگوها در این بخش نمایش داده می‌شوند. همچنین می‌توانید از بخش درخواست‌های عضویت به بازیکنان پیام بدهید."
                                        )
                                    }
                                } else {
                                    items(playerThreads, key = { it.playerUserId }) { thread ->
                                        CosmicCard(
                                            onClick = { managerMessagingThread = thread },
                                            accentBorder = InfinityCyan.copy(alpha = 0.45f)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = thread.playerName,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = TextPrimary,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    if (thread.playerGamertag.isNotBlank()) {
                                                        Text(
                                                            text = "گیمرتگ: ${thread.playerGamertag}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = InfinityCyan
                                                        )
                                                    }
                                                    Spacer(Modifier.height(4.dp))
                                                    Text(
                                                        text = thread.lastMessage,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = TextSecondary,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                FilledTonalButton(
                                                    onClick = { managerMessagingThread = thread },
                                                    shape = RoundedCornerShape(10.dp)
                                                ) {
                                                    Icon(Icons.Rounded.Reply, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("پاسخ (${thread.messageCount.toFa()})")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = onOpenRegisterTeam,
            containerColor = TmRoyalBlue,
            contentColor = Color.White,
            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
            text = { Text("ثبت تیم جدید", fontWeight = FontWeight.Bold) },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("register_team_fab")
        )
    }

    // --- DIALOGS ---

    // 1. Player sending Join Request to an active team
    requestingJoinTeam?.let { targetTeam ->
        SendJoinRequestDialog(
            teamName = targetTeam.name,
            isBusy = isBusy,
            onDismiss = { requestingJoinTeam = null },
            onSubmit = { pos, note ->
                onSubmitJoinRequest(targetTeam, pos, note)
                requestingJoinTeam = null
            }
        )
    }

    // 2. Player messaging a team manager
    messagingManagerTeam?.let { targetTeam ->
        val conversation = remember(clubMessages, targetTeam.id, currentUserId) {
            clubMessages.filter {
                it.teamId == targetTeam.id &&
                    (it.playerUserId == currentUserId || it.senderId == currentUserId)
            }
        }
        TeamConversationDialog(
            title = "گفتگو با مدیر تیم ${targetTeam.name}",
            subtitle = "مدیر تیم: ${targetTeam.managerName}",
            currentUserId = currentUserId,
            messages = conversation,
            isBusy = isBusy,
            onDismiss = { messagingManagerTeam = null },
            onSendMessage = { text ->
                onSendClubMessage(
                    targetTeam,
                    currentUserId,
                    playerFullName,
                    playerGamertag,
                    text
                )
            }
        )
    }

    // 3. Team Manager messaging a specific player
    val currentManaged = activeManagedTeam
    if (managerMessagingThread != null && currentManaged != null && currentManaged.managerId == currentUserId) {
        val thread = managerMessagingThread!!
        val conversation = remember(clubMessages, currentManaged.id, thread.playerUserId) {
            clubMessages.filter {
                it.teamId == currentManaged.id &&
                    (it.playerUserId == thread.playerUserId || it.senderId == thread.playerUserId)
            }
        }
        TeamConversationDialog(
            title = "گفتگو با بازیکن • ${currentManaged.name}",
            subtitle = "${thread.playerName} (${thread.playerGamertag})",
            currentUserId = currentUserId,
            messages = conversation,
            isBusy = isBusy,
            onDismiss = { managerMessagingThread = null },
            onSendMessage = { text ->
                onSendClubMessage(
                    currentManaged,
                    thread.playerUserId,
                    thread.playerName,
                    thread.playerGamertag,
                    text
                )
            }
        )
    }

    // 4. Team Manager sending a Contract Form to a player
    showSendContractDialogForTeam?.let { managerTeam ->
        if (managerTeam.managerId == currentUserId) {
            val prefill = contractPrefillPlayer
            SendContractFormDialog(
                team = managerTeam,
                availablePlayerAccounts = playerAccountsDirectory,
                initialPlayerUserId = prefill?.playerUserId.orEmpty(),
                initialPlayerName = prefill?.playerName.orEmpty(),
                initialPlayerGamertag = prefill?.playerGamertag.orEmpty(),
                initialPlatform = prefill?.platform ?: managerTeam.platformEnum.let {
                    if (it == PlatformType.CROSSPLAY) PlatformType.PS5 else it
                },
                initialPosition = prefill?.position ?: PlayerPosition.MID,
                isBusy = isBusy,
                onDismiss = {
                    showSendContractDialogForTeam = null
                    contractPrefillPlayer = null
                },
                onSubmit = { pUid, pName, pTag, plat, pos, dur, terms, desc ->
                    onSendContractOffer(managerTeam, pUid, pName, pTag, plat, pos, dur, terms, desc)
                    showSendContractDialogForTeam = null
                    contractPrefillPlayer = null
                }
            )
        }
    }

    // 5. Inspecting a Contract
    inspectingContract?.let { contract ->
        ContractDetailDialog(
            contract = contract,
            isPlayerRecipient = contract.playerUserId == currentUserId ||
                (playerGamertag.isNotBlank() && contract.playerGamertag.equals(playerGamertag, ignoreCase = true)),
            isBusy = isBusy,
            onDismiss = { inspectingContract = null },
            onAccept = {
                onRespondToContract(contract, true)
                inspectingContract = null
            },
            onReject = {
                onRespondToContract(contract, false)
                inspectingContract = null
            }
        )
    }
}

private data class PlayerThreadSummary(
    val playerUserId: String,
    val playerName: String,
    val playerGamertag: String,
    val lastMessage: String,
    val messageCount: Int
)

private data class ContractPrefillData(
    val playerUserId: String,
    val playerName: String,
    val playerGamertag: String,
    val platform: PlatformType,
    val position: PlayerPosition
)

@Composable
private fun ManagerSubTabChip(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    badgeCount: Int,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                )
                if (badgeCount > 0) {
                    Spacer(Modifier.width(6.dp))
                    Badge(containerColor = ChampionGold, contentColor = Color.Black) {
                        Text(badgeCount.toFa())
                    }
                }
            }
        },
        leadingIcon = {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
        },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = TmRoyalBlue.copy(alpha = 0.28f),
            selectedLabelColor = InfinityCyan,
            selectedLeadingIconColor = InfinityCyan
        )
    )
}

@Composable
private fun ManagerRecruitmentControlCard(
    team: Team,
    isBusy: Boolean,
    onSaveRecruitment: (isRecruiting: Boolean, positions: List<PlayerPosition>, note: String?) -> Unit
) {
    var isRecruiting by remember(team.id, team.isRecruiting) { mutableStateOf(team.isRecruiting) }
    var selectedPositions by remember(team.id, team.recruitingPositions) {
        mutableStateOf(team.recruitingPositions.toSet())
    }
    var recruitingNote by remember(team.id, team.recruitingNote) {
        mutableStateOf(team.recruitingNote.orEmpty())
    }
    val hasChanges = isRecruiting != team.isRecruiting ||
        selectedPositions != team.recruitingPositions.toSet() ||
        recruitingNote.trim() != team.recruitingNote.orEmpty().trim()

    CosmicCard(
        accentBorder = if (isRecruiting) PitchEmerald.copy(alpha = 0.65f) else CosmicBorder
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PersonSearch,
                        contentDescription = null,
                        tint = if (isRecruiting) PitchEmerald else TextMuted,
                        modifier = Modifier.size(24.dp)
                    )
                    Column {
                        Text(
                            text = "اعلام نیاز به بازیکن (جذب بازیکن جدید)",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isRecruiting) {
                                "فعال: بازیکنان در جستجوی تیم‌ها می‌توانند به شما پیام بدهند و درخواست عضویت بفرستند"
                            } else {
                                "غیرفعال: فقط تیم‌هایی که این گزینه را فعال کنند در لیست جذب بازیکن پیام دریافت می‌کنند"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isRecruiting) PitchEmerald else TextSecondary
                        )
                    }
                }
                Switch(
                    checked = isRecruiting,
                    onCheckedChange = { enabled ->
                        isRecruiting = enabled
                        onSaveRecruitment(
                            enabled,
                            selectedPositions.toList(),
                            recruitingNote.trim().takeIf { it.isNotEmpty() }
                        )
                    },
                    enabled = !isBusy,
                    modifier = Modifier.testTag("manager_recruiting_switch")
                )
            }

            AnimatedVisibility(
                visible = isRecruiting,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    HorizontalDivider(color = CosmicBorder.copy(alpha = 0.6f))
                    Text(
                        text = "پست‌های مورد نیاز تیم:",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PlayerPosition.entries.forEach { pos ->
                            val selected = pos in selectedPositions
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    selectedPositions = if (selected) selectedPositions - pos else selectedPositions + pos
                                },
                                label = { Text("${pos.labelFa} (${pos.shortCode})") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = positionColor(pos).copy(alpha = 0.24f),
                                    selectedLabelColor = positionColor(pos)
                                )
                            )
                        }
                    }

                    OutlinedTextField(
                        value = recruitingNote,
                        onValueChange = { if (it.length <= 160) recruitingNote = it },
                        label = { Text("توضیحات جذب بازیکن (ساعت تمرین، شرایط تست و...)") },
                        placeholder = { Text("مثلاً: نیازمند دروازه‌بان و مدافع آنلاین هر شب ساعت ۲۲ تا ۲۴") },
                        singleLine = false,
                        maxLines = 2,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("manager_recruiting_note_input")
                    )

                    if (hasChanges) {
                        Button(
                            onClick = {
                                onSaveRecruitment(
                                    isRecruiting,
                                    selectedPositions.toList(),
                                    recruitingNote.trim().takeIf { it.isNotEmpty() }
                                )
                            },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PitchEmerald, contentColor = Color.Black),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("save_recruitment_settings_btn")
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("ذخیره شرایط جذب بازیکن", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TeamCardItem(
    team: Team,
    seasonName: String,
    groupName: String?,
    actualPlayerCount: Int,
    isManagerView: Boolean,
    isOwnTeam: Boolean,
    myJoinRequest: TeamJoinRequest?,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onRequestJoin: () -> Unit,
    onMessageManager: () -> Unit,
    onOpenManagerPanel: () -> Unit
) {
    CosmicCard(
        onClick = onClick,
        accentBorder = when {
            team.isRecruiting && !isManagerView -> PitchEmerald.copy(alpha = 0.65f)
            else -> teamStatusColor(team.statusEnum).copy(alpha = 0.5f)
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TeamCrest(team.shortTag, team.accentColorHex, team.logoBase64, size = 50.dp)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = team.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Text(
                        text = "[${team.shortTag}]",
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = InfinityCyan
                    )
                }
                Text(
                    text = "$seasonName • ${team.platformEnum.labelFa}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "مدیر: ${team.managerName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                    Text(
                        text = "• ${actualPlayerCount.toFa()} بازیکن",
                        style = MaterialTheme.typography.labelSmall,
                        color = InfinityCyan
                    )
                    if (!groupName.isNullOrBlank()) {
                        Text(
                            text = "• $groupName",
                            style = MaterialTheme.typography.labelSmall,
                            color = ChampionGold
                        )
                    }
                }
            }
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (myJoinRequest != null && !isManagerView) {
                    val reqColor = when (myJoinRequest.statusEnum) {
                        JoinRequestStatus.PENDING -> WarningAmber
                        JoinRequestStatus.APPROVED -> PitchEmerald
                        JoinRequestStatus.REJECTED -> AlertCrimson
                    }
                    StatusBadge(
                        text = myJoinRequest.statusEnum.labelFa,
                        color = reqColor
                    )
                } else {
                    StatusBadge(
                        text = team.statusEnum.labelFa,
                        color = teamStatusColor(team.statusEnum)
                    )
                }

                StatusBadge(
                    text = if (team.isRecruiting) "نیازمند بازیکن" else "لیست تکمیل",
                    color = if (team.isRecruiting) PitchEmerald else TextMuted,
                    icon = if (team.isRecruiting) Icons.Rounded.PersonSearch else Icons.Rounded.LockPerson
                )
            }
        }

        // Recruitment Positions & Note Strip when team is actively looking for players
        if (team.isRecruiting) {
            Spacer(Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = PitchEmerald.copy(alpha = 0.11f),
                border = BorderStroke(1.dp, PitchEmerald.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Campaign,
                            contentDescription = null,
                            tint = PitchEmerald,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (team.recruitingPositions.isNotEmpty()) {
                                "پست‌های مورد نیاز: " + team.recruitingPositions.joinToString(" ، ") { "${it.labelFa} (${it.shortCode})" }
                            } else {
                                "پذیرش بازیکن در تمام پست‌ها فعال است"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = PitchEmerald,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (!team.recruitingNote.isNullOrBlank()) {
                        Text(
                            text = team.recruitingNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (isManagerView && !team.reviewNote.isNullOrBlank()) {
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = teamStatusColor(team.statusEnum).copy(alpha = 0.12f),
                border = BorderStroke(1.dp, teamStatusColor(team.statusEnum).copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = teamStatusColor(team.statusEnum),
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "یادداشت مدیر مسابقات: ${team.reviewNote}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        if (isManagerView) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onClick,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.People, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("لیست بازیکنان")
                }
                if (team.statusEnum != TeamStatus.REJECTED) {
                    Button(
                        onClick = onEdit,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (team.statusEnum == TeamStatus.NEEDS_CORRECTION) InfinityCyan else TmRoyalBlue
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (team.statusEnum == TeamStatus.NEEDS_CORRECTION) "اصلاح مشخصات" else "ویرایش مشخصات تیم")
                    }
                }
                if (team.statusEnum == TeamStatus.PENDING || team.statusEnum == TeamStatus.REJECTED) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف تیم", tint = AlertCrimson)
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onClick,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("پروفایل تیم", style = MaterialTheme.typography.labelMedium)
                }
                if (!isOwnTeam) {
                    // Only teams that have requested players (isRecruiting == true) allow messaging and join requests
                    if (team.isRecruiting || myJoinRequest != null) {
                        OutlinedButton(
                            onClick = onMessageManager,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = InfinityCyan),
                            border = BorderStroke(1.dp, InfinityCyan.copy(alpha = 0.5f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("پیام به مدیر", style = MaterialTheme.typography.labelMedium)
                        }
                        Button(
                            onClick = onRequestJoin,
                            enabled = team.isRecruiting && (myJoinRequest == null || myJoinRequest.statusEnum == JoinRequestStatus.REJECTED),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PitchEmerald, contentColor = Color.Black),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = when (myJoinRequest?.statusEnum) {
                                    JoinRequestStatus.PENDING -> "در انتظار"
                                    JoinRequestStatus.APPROVED -> "عضو شدید"
                                    else -> "درخواست عضویت"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = CosmicSurfaceHigh,
                            border = BorderStroke(1.dp, CosmicBorder),
                            modifier = Modifier.weight(1.3f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LockPerson,
                                    contentDescription = null,
                                    tint = TextMuted,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "عدم درخواست جذب بازیکن",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                            }
                        }
                    }
                } else {
                    Button(
                        onClick = onOpenManagerPanel,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PitchEmerald, contentColor = Color.Black),
                        modifier = Modifier.weight(1.4f)
                    ) {
                        Icon(Icons.Rounded.ManageAccounts, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("پنل مدیریت تیم من", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
