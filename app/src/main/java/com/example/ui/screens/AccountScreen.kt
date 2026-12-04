package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
fun AccountScreen(
    currentUserId: String,
    userProfile: UserProfile?,
    userEmail: String,
    userUsername: String,
    userPhone: String,
    userFirstNameFallback: String,
    userLastNameFallback: String,
    userGamertagFallback: String,
    userPlatformFallback: String,
    isAdmin: Boolean,
    approvedTeams: List<Team>,
    myTeams: List<Team>,
    seasons: List<Season>,
    joinRequests: List<TeamJoinRequest>,
    playerContracts: List<PlayerContract>,
    clubMessages: List<ClubMessage>,
    unreadNotifications: Int,
    isBusy: Boolean,
    onSaveProfile: (
        firstName: String,
        lastName: String,
        gamertag: String,
        platform: PlatformType,
        contactHandle: String?
    ) -> Unit,
    onInspectTeam: (Team) -> Unit,
    onSubmitJoinRequest: (team: Team, preferredPosition: PlayerPosition, note: String?) -> Unit,
    onSendClubMessage: (
        team: Team,
        targetPlayerUserId: String,
        targetPlayerName: String,
        targetPlayerGamertag: String,
        messageText: String
    ) -> Unit,
    onRespondToContract: (contract: PlayerContract, accept: Boolean) -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenTeamManagerPanel: () -> Unit,
    onOpenAdminDashboard: () -> Unit,
    onSignOut: () -> Unit
) {
    var selectedSubTab by remember { mutableIntStateOf(0) } // 0 = Profile Settings, 1 = Teams (تیم‌ها), 2 = My Requests & Contracts

    val initialFirstName = remember(userProfile, userFirstNameFallback) {
        userProfile?.firstName?.ifBlank { userFirstNameFallback } ?: userFirstNameFallback
    }
    val initialLastName = remember(userProfile, userLastNameFallback) {
        userProfile?.lastName?.ifBlank { userLastNameFallback } ?: userLastNameFallback
    }
    val initialGamertag = remember(userProfile, userGamertagFallback) {
        userProfile?.effectiveGamertag?.ifBlank { userGamertagFallback } ?: userGamertagFallback
    }
    val initialPlatform = remember(userProfile, userPlatformFallback) {
        val raw = userProfile?.platform?.ifBlank { userPlatformFallback } ?: userPlatformFallback
        PlatformType.fromRaw(raw).let {
            if (it == PlatformType.CROSSPLAY) PlatformType.PS5 else it
        }
    }

    var firstName by remember(initialFirstName) { mutableStateOf(initialFirstName) }
    var lastName by remember(initialLastName) { mutableStateOf(initialLastName) }
    var gamertag by remember(initialGamertag) { mutableStateOf(initialGamertag) }
    var selectedPlatform by remember(initialPlatform) { mutableStateOf(initialPlatform) }
    var contactHandle by remember(userProfile) { mutableStateOf(userProfile?.contactHandle.orEmpty()) }
    var validationError by remember { mutableStateOf<String?>(null) }

    var teamSearchQuery by remember { mutableStateOf("") }
    var onlyRecruitingInAccount by remember { mutableStateOf(false) }
    var requestingTeam by remember { mutableStateOf<Team?>(null) }
    var messagingTeam by remember { mutableStateOf<Team?>(null) }
    var inspectingContract by remember { mutableStateOf<PlayerContract?>(null) }

    val effectiveUsername = userProfile?.username?.takeIf { it.isNotBlank() } ?: userUsername
    val seasonNameMap = remember(seasons) { seasons.associate { it.id to it.name } }

    val isTeamManager = remember(myTeams, currentUserId) {
        myTeams.any { it.managerId == currentUserId }
    }

    val myJoinRequests = remember(joinRequests, currentUserId) {
        joinRequests.filter { it.playerUserId == currentUserId }
    }

    val myReceivedContracts = remember(playerContracts, currentUserId, initialGamertag) {
        playerContracts.filter {
            it.playerUserId == currentUserId ||
                (initialGamertag.isNotBlank() && it.playerGamertag.equals(initialGamertag, ignoreCase = true))
        }
    }

    val pendingContractsCount = remember(myReceivedContracts) {
        myReceivedContracts.count { it.statusEnum == ContractStatus.PENDING }
    }

    val recruitingCount = remember(approvedTeams) {
        approvedTeams.count { it.isRecruiting }
    }

    val filteredActiveTeams = remember(approvedTeams, teamSearchQuery, onlyRecruitingInAccount) {
        approvedTeams.filter { team ->
            val matchesSearch = teamSearchQuery.isBlank() ||
                team.name.contains(teamSearchQuery, ignoreCase = true) ||
                team.shortTag.contains(teamSearchQuery, ignoreCase = true) ||
                team.managerName.contains(teamSearchQuery, ignoreCase = true) ||
                (team.recruitingNote?.contains(teamSearchQuery, ignoreCase = true) == true)
            val matchesRecruiting = !onlyRecruitingInAccount || team.isRecruiting
            matchesSearch && matchesRecruiting
        }
    }

    val effectiveFullName = remember(firstName, lastName, userProfile) {
        listOf(firstName.trim(), lastName.trim()).filter { it.isNotEmpty() }.joinToString(" ")
            .ifBlank { userProfile?.fullName?.ifBlank { "کاربر TMPROCLUBS" } ?: "کاربر TMPROCLUBS" }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicVoid)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Identity Banner
        CosmicCard(accentBorder = if (isAdmin) ChampionGold.copy(alpha = 0.65f) else TmRoyalBlue.copy(alpha = 0.6f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .background(if (isAdmin) ChampionGold.copy(alpha = 0.18f) else TmRoyalBlue.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = when {
                            isAdmin -> Icons.Rounded.AdminPanelSettings
                            isTeamManager -> Icons.Rounded.Shield
                            else -> Icons.Rounded.SportsEsports
                        },
                        contentDescription = null,
                        tint = if (isAdmin) ChampionGold else InfinityCyan,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = effectiveFullName,
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    val identitySubtitle = buildString {
                        if (gamertag.isNotBlank()) append("گیمرتگ: ${gamertag.trim()}")
                        if (effectiveUsername.isNotBlank()) {
                            if (isNotEmpty()) append(" • ")
                            append("@$effectiveUsername")
                        } else if (userEmail.isNotBlank()) {
                            if (isNotEmpty()) append(" • ")
                            append(userEmail)
                        }
                    }
                    if (identitySubtitle.isNotBlank()) {
                        Text(
                            text = identitySubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusBadge(
                            text = when {
                                isAdmin -> "مدیر کل پلتفرم"
                                isTeamManager -> "مدیر تیم"
                                else -> "بازیکن رسمی"
                            },
                            color = when {
                                isAdmin -> ChampionGold
                                isTeamManager -> PitchEmerald
                                else -> InfinityCyan
                            },
                            icon = when {
                                isAdmin -> Icons.Rounded.VerifiedUser
                                isTeamManager -> Icons.Rounded.Shield
                                else -> Icons.Rounded.SportsEsports
                            }
                        )
                        StatusBadge(
                            text = selectedPlatform.shortLabel,
                            color = InfinityViolet
                        )
                        if (isTeamManager) {
                            StatusBadge(
                                text = "${myTeams.size.toFa()} تیم تحت مدیریت",
                                color = PitchEmerald
                            )
                        }
                    }
                }
            }
        }

        // Quick Role Action Cards
        if (isAdmin) {
            Surface(
                onClick = onOpenAdminDashboard,
                shape = RoundedCornerShape(18.dp),
                color = ChampionGold.copy(alpha = 0.14f),
                border = BorderStroke(1.2.dp, ChampionGold.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("account_open_admin_dashboard")
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = ChampionGold, modifier = Modifier.size(28.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("پنل مدیریت کل TMPROCLUBS", style = MaterialTheme.typography.titleMedium, color = ChampionGold, fontWeight = FontWeight.Bold)
                        Text(
                            text = "ساخت و ویرایش رویدادها، آپلود بنر و کاور، مدیریت صفحه اصلی، تأیید تیم‌ها و ثبت نتایج",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = null, tint = ChampionGold)
                }
            }
        }

        if (isTeamManager) {
            Surface(
                onClick = onOpenTeamManagerPanel,
                shape = RoundedCornerShape(18.dp),
                color = PitchEmerald.copy(alpha = 0.14f),
                border = BorderStroke(1.2.dp, PitchEmerald.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("account_open_team_manager_panel")
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = PitchEmerald, modifier = Modifier.size(28.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("پنل اختصاصی مدیر تیم (${myTeams.first().name})", style = MaterialTheme.typography.titleMedium, color = PitchEmerald, fontWeight = FontWeight.Bold)
                        Text(
                            text = "مدیریت مشخصات تیم، بررسی درخواست‌های عضویت، پیام به بازیکنان و ارسال فرم قرارداد رسمی",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = null, tint = PitchEmerald)
                }
            }
        }

        // Profile Settings Section Tabs: 1. مشخصات پروفایل | 2. تیم‌ها | 3. قراردادها و درخواست‌ها
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = CosmicNavy,
            border = BorderStroke(1.dp, CosmicBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ProfileTabButton(
                    title = "مشخصات پروفایل",
                    icon = Icons.Rounded.Person,
                    selected = selectedSubTab == 0,
                    badgeCount = 0,
                    onClick = { selectedSubTab = 0 },
                    modifier = Modifier.weight(1f).testTag("account_subtab_profile")
                )
                ProfileTabButton(
                    title = "تیم‌ها (${approvedTeams.size.toFa()})",
                    icon = Icons.Rounded.Groups,
                    selected = selectedSubTab == 1,
                    badgeCount = 0,
                    onClick = { selectedSubTab = 1 },
                    modifier = Modifier.weight(1f).testTag("account_subtab_teams")
                )
                ProfileTabButton(
                    title = "قراردادها",
                    icon = Icons.Rounded.Description,
                    selected = selectedSubTab == 2,
                    badgeCount = pendingContractsCount,
                    onClick = { selectedSubTab = 2 },
                    modifier = Modifier.weight(1f).testTag("account_subtab_contracts")
                )
            }
        }

        when (selectedSubTab) {
            0 -> {
                // Quick shortcuts row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CosmicCard(
                        onClick = { selectedSubTab = 1 },
                        modifier = Modifier.weight(1f).testTag("account_quick_teams_card")
                    ) {
                        Icon(Icons.Rounded.Groups, contentDescription = null, tint = PitchEmerald)
                        Spacer(Modifier.height(6.dp))
                        Text("بخش «تیم‌ها»", style = MaterialTheme.typography.titleSmall, color = TextPrimary, fontWeight = FontWeight.Bold)
                        Text(
                            "${approvedTeams.size.toFa()} تیم فعال • درخواست عضویت",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    CosmicCard(
                        onClick = onOpenNotifications,
                        modifier = Modifier.weight(1f).testTag("account_notifications_card")
                    ) {
                        Icon(Icons.Rounded.Notifications, contentDescription = null, tint = InfinityCyan)
                        Spacer(Modifier.height(6.dp))
                        Text("اعلان‌های من", style = MaterialTheme.typography.titleSmall, color = TextPrimary, fontWeight = FontWeight.Bold)
                        Text(
                            text = if (unreadNotifications > 0) "${unreadNotifications.toFa()} خوانده‌نشده" else "به‌روز است",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (unreadNotifications > 0) InfinityCyan else TextSecondary
                        )
                    }
                }

                // Editable User Profile Form (First Name, Last Name, Gamer Tag, Platform, Contact)
                CosmicCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "ویرایش مشخصات پروفایل کاربری",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        StatusBadge("همگام با Supabase", PitchEmerald, Icons.Rounded.CloudDone)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "نام، نام خانوادگی، گیمرتگ و پلتفرم بازی شما در پروفایل کاربری و فرم‌های قرارداد و عضویت در تیم‌ها نمایش داده می‌شود.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                    Spacer(Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = firstName,
                            onValueChange = {
                                if (it.length <= 40) firstName = it
                                validationError = null
                            },
                            label = { Text("نام *") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_first_name_input")
                        )
                        OutlinedTextField(
                            value = lastName,
                            onValueChange = {
                                if (it.length <= 40) lastName = it
                                validationError = null
                            },
                            label = { Text("نام خانوادگی *") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_last_name_input")
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = gamertag,
                        onValueChange = {
                            if (it.length <= 50) gamertag = it
                            validationError = null
                        },
                        label = { Text("گیمرتگ (Gamer Tag) *") },
                        placeholder = { Text("PSN ID / Xbox Gamertag / EA ID") },
                        leadingIcon = { Icon(Icons.Rounded.SportsEsports, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_gamertag_input")
                    )

                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "پلتفرم بازی *",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PlatformType.playerSelectablePlatforms.forEach { platform ->
                            val isSelected = selectedPlatform == platform
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedPlatform = platform },
                                label = {
                                    Text(
                                        text = platform.shortLabel,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                leadingIcon = if (isSelected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else null,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = TmRoyalBlue.copy(alpha = 0.28f),
                                    selectedLabelColor = InfinityCyan,
                                    selectedLeadingIconColor = InfinityCyan
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("profile_platform_${platform.name.lowercase()}")
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = contactHandle,
                        onValueChange = { if (it.length <= 60) contactHandle = it },
                        label = { Text("آیدی تلگرام یا راه ارتباطی (اختیاری)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_contact_input")
                    )

                    if (validationError != null) {
                        Spacer(Modifier.height(10.dp))
                        ErrorBanner(validationError!!)
                    }

                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = {
                            val cleanFirst = firstName.trim()
                            val cleanLast = lastName.trim()
                            val cleanTag = gamertag.trim()
                            when {
                                cleanFirst.length < 2 -> validationError = "لطفاً نام خود را وارد کنید (حداقل ۲ کاراکتر)."
                                cleanLast.length < 2 -> validationError = "لطفاً نام خانوادگی خود را وارد کنید (حداقل ۲ کاراکتر)."
                                cleanTag.length < 2 -> validationError = "لطفاً گیمرتگ (Gamer Tag) خود را وارد کنید."
                                else -> {
                                    validationError = null
                                    onSaveProfile(
                                        cleanFirst,
                                        cleanLast,
                                        cleanTag,
                                        selectedPlatform,
                                        contactHandle.trim().takeIf { it.isNotEmpty() }
                                    )
                                }
                            }
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("save_profile_button")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("ذخیره مشخصات پروفایل", fontWeight = FontWeight.Bold)
                    }
                }
            }

            1 -> {
                // «تیم‌ها» Section inside User Profile Settings
                CosmicCard(accentBorder = InfinityCyan.copy(alpha = 0.45f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "بخش «تیم‌ها» — جستجوی تیم‌های نیازمند بازیکن",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "تیم‌های فعال را جستجو کنید. برای تیم‌هایی که اعلام نیاز به بازیکن کرده‌اند می‌توانید پیام بفرستید و درخواست عضویت ثبت نمایید.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = teamSearchQuery,
                        onValueChange = { teamSearchQuery = it },
                        placeholder = { Text("جستجوی نام تیم، تگ، مدیر یا پست مورد نیاز...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_teams_search_input")
                    )

                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = !onlyRecruitingInAccount,
                            onClick = { onlyRecruitingInAccount = false },
                            label = { Text("همه تیم‌های فعال (${approvedTeams.size.toFa()})") }
                        )
                        FilterChip(
                            selected = onlyRecruitingInAccount,
                            onClick = { onlyRecruitingInAccount = !onlyRecruitingInAccount },
                            label = {
                                Text(
                                    text = "فقط تیم‌های نیازمند بازیکن (${recruitingCount.toFa()})",
                                    fontWeight = if (onlyRecruitingInAccount) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            leadingIcon = {
                                Icon(Icons.Rounded.PersonSearch, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PitchEmerald.copy(alpha = 0.24f),
                                selectedLabelColor = PitchEmerald,
                                selectedLeadingIconColor = PitchEmerald
                            )
                        )
                    }
                }

                // My Join Requests Summary Strip (if any)
                if (myJoinRequests.isNotEmpty()) {
                    CosmicCard(accentBorder = InfinityViolet.copy(alpha = 0.5f)) {
                        Text(
                            text = "وضعیت درخواست‌های عضویت من (${myJoinRequests.size.toFa()})",
                            style = MaterialTheme.typography.titleSmall,
                            color = InfinityCyan,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(8.dp))
                        myJoinRequests.forEach { req ->
                            val statusColor = when (req.statusEnum) {
                                JoinRequestStatus.PENDING -> WarningAmber
                                JoinRequestStatus.APPROVED -> PitchEmerald
                                JoinRequestStatus.REJECTED -> AlertCrimson
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = CosmicSurface.copy(alpha = 0.7f),
                                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "تیم: ${req.teamName.ifBlank { "باشگاه" }}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = TextPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "پست: ${req.positionEnum.labelFa} • گیمرتگ: ${req.playerGamertag}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary
                                        )
                                    }
                                    StatusBadge(req.statusEnum.labelFa, statusColor)
                                }
                            }
                        }
                    }
                }

                if (filteredActiveTeams.isEmpty()) {
                    EmptyStatePanel(
                        icon = Icons.Rounded.Shield,
                        title = "تیم فعالی یافت نشد",
                        message = "در حال حاضر تیم فعالی با این فیلتر در لیست وجود ندارد."
                    )
                } else {
                    filteredActiveTeams.forEach { team ->
                        val myReqForTeam = myJoinRequests.firstOrNull { it.teamId == team.id }
                        val isOwnTeam = team.managerId == currentUserId
                        CosmicCard(
                            onClick = { onInspectTeam(team) },
                            accentBorder = when {
                                myReqForTeam != null -> InfinityCyan.copy(alpha = 0.55f)
                                team.isRecruiting -> PitchEmerald.copy(alpha = 0.55f)
                                else -> CosmicBorder
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                TeamCrest(team.shortTag, team.accentColorHex, team.logoBase64, size = 48.dp)
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = team.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = TextPrimary,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "[${team.shortTag}]",
                                            fontFamily = RajdhaniFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            color = InfinityCyan
                                        )
                                    }
                                    Text(
                                        text = "${seasonNameMap[team.seasonId] ?: "TMPROCLUBS"} • مدیر: ${team.managerName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                    Text(
                                        text = "پلتفرم: ${team.platformEnum.labelFa} • ${team.playerCount.toInt().toFa()} بازیکن",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted
                                    )
                                }
                                Column(
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (myReqForTeam != null) {
                                        val badgeColor = when (myReqForTeam.statusEnum) {
                                            JoinRequestStatus.PENDING -> WarningAmber
                                            JoinRequestStatus.APPROVED -> PitchEmerald
                                            JoinRequestStatus.REJECTED -> AlertCrimson
                                        }
                                        StatusBadge(myReqForTeam.statusEnum.labelFa, badgeColor)
                                    }
                                    StatusBadge(
                                        text = if (team.isRecruiting) "نیازمند بازیکن" else "لیست تکمیل",
                                        color = if (team.isRecruiting) PitchEmerald else TextMuted,
                                        icon = if (team.isRecruiting) Icons.Rounded.PersonSearch else Icons.Rounded.LockPerson
                                    )
                                }
                            }

                            if (team.isRecruiting) {
                                Spacer(Modifier.height(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = PitchEmerald.copy(alpha = 0.11f),
                                    border = BorderStroke(1.dp, PitchEmerald.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = if (team.recruitingPositions.isNotEmpty()) {
                                                "پست‌های مورد نیاز: " + team.recruitingPositions.joinToString(" ، ") { "${it.labelFa} (${it.shortCode})" }
                                            } else {
                                                "پذیرش بازیکن در تمام پست‌ها فعال است"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = PitchEmerald,
                                            fontWeight = FontWeight.Bold
                                        )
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

                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = { onInspectTeam(team) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("پروفایل تیم", style = MaterialTheme.typography.labelMedium)
                                }

                                if (!isOwnTeam) {
                                    if (team.isRecruiting || myReqForTeam != null) {
                                        OutlinedButton(
                                            onClick = { messagingTeam = team },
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
                                            onClick = { requestingTeam = team },
                                            enabled = team.isRecruiting && (myReqForTeam == null || myReqForTeam.statusEnum == JoinRequestStatus.REJECTED),
                                            shape = RoundedCornerShape(10.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = PitchEmerald, contentColor = Color.Black),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = when (myReqForTeam?.statusEnum) {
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
                                        onClick = onOpenTeamManagerPanel,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = PitchEmerald, contentColor = Color.Black),
                                        modifier = Modifier.weight(1.4f)
                                    ) {
                                        Icon(Icons.Rounded.ManageAccounts, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("مدیریت تیم من", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                // Player Contracts & Membership Requests Tab
                CosmicCard(accentBorder = ChampionGold.copy(alpha = 0.55f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "قراردادهای ارسال‌شده برای من (${myReceivedContracts.size.toFa()})",
                                style = MaterialTheme.typography.titleMedium,
                                color = ChampionGold,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "فرم‌های قراردادی که مدیران تیم‌ها برای شما ارسال کرده‌اند را مشاهده و تأیید یا رد کنید.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    if (myReceivedContracts.isEmpty()) {
                        Text(
                            text = "هنوز فرم قراردادی برای شما ارسال نشده است.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    } else {
                        myReceivedContracts.forEach { contract ->
                            val statusColor = when (contract.statusEnum) {
                                ContractStatus.PENDING -> WarningAmber
                                ContractStatus.ACCEPTED -> PitchEmerald
                                ContractStatus.REJECTED -> AlertCrimson
                            }
                            Surface(
                                onClick = { inspectingContract = contract },
                                shape = RoundedCornerShape(14.dp),
                                color = CosmicSurface.copy(alpha = 0.8f),
                                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 5.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "باشگاه ${contract.teamName}",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = TextPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        StatusBadge(contract.statusEnum.labelFa, statusColor)
                                    }
                                    Text(
                                        text = "نام بازیکن: ${contract.playerName} • گیمرتگ: ${contract.playerGamertag}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = InfinityCyan
                                    )
                                    Text(
                                        text = "مدت قرارداد: ${contract.durationText} • پست: ${contract.positionEnum.labelFa}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = { inspectingContract = contract },
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("مشاهده متن کامل قرارداد")
                                        }
                                        if (contract.statusEnum == ContractStatus.PENDING) {
                                            Button(
                                                onClick = { onRespondToContract(contract, true) },
                                                enabled = !isBusy,
                                                shape = RoundedCornerShape(10.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = PitchEmerald, contentColor = Color.Black)
                                            ) {
                                                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("تأیید", fontWeight = FontWeight.Bold)
                                            }
                                            OutlinedButton(
                                                onClick = { onRespondToContract(contract, false) },
                                                enabled = !isBusy,
                                                shape = RoundedCornerShape(10.dp),
                                                colors = ButtonDefaults.outlinedButtonColors(contentColor = AlertCrimson),
                                                border = BorderStroke(1.dp, AlertCrimson.copy(alpha = 0.6f))
                                            ) {
                                                Text("رد")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // My Membership Requests List
                CosmicCard(accentBorder = InfinityCyan.copy(alpha = 0.45f)) {
                    Text(
                        text = "درخواست‌های عضویت من (${myJoinRequests.size.toFa()})",
                        style = MaterialTheme.typography.titleMedium,
                        color = InfinityCyan,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    if (myJoinRequests.isEmpty()) {
                        Text(
                            text = "شما هنوز درخواستی برای عضویت در تیم‌ها ارسال نکرده‌اید. از تب «تیم‌ها» می‌توانید درخواست عضویت بفرستید.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    } else {
                        myJoinRequests.forEach { req ->
                            val statusColor = when (req.statusEnum) {
                                JoinRequestStatus.PENDING -> WarningAmber
                                JoinRequestStatus.APPROVED -> PitchEmerald
                                JoinRequestStatus.REJECTED -> AlertCrimson
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = CosmicSurface.copy(alpha = 0.7f),
                                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = req.teamName.ifBlank { "باشگاه" },
                                            style = MaterialTheme.typography.titleSmall,
                                            color = TextPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        StatusBadge(req.statusEnum.labelFa, statusColor)
                                    }
                                    Text(
                                        text = "پست انتخابی: ${req.positionEnum.labelFa} • پلتفرم: ${req.platformEnum.shortLabel}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                    if (!req.note.isNullOrBlank()) {
                                        Text(
                                            text = "پیام شما: ${req.note}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextMuted
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Sign Out
        OutlinedButton(
            onClick = onSignOut,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, AlertCrimson.copy(alpha = 0.65f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = AlertCrimson),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("sign_out_button")
        ) {
            Icon(Icons.Rounded.Logout, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("خروج از حساب کاربری", fontWeight = FontWeight.Bold)
        }

        Spacer(Modifier.height(20.dp))
    }

    // Join Request Modal from Profile "Teams" Tab
    requestingTeam?.let { targetTeam ->
        SendJoinRequestDialog(
            teamName = targetTeam.name,
            isBusy = isBusy,
            onDismiss = { requestingTeam = null },
            onSubmit = { pos, note ->
                onSubmitJoinRequest(targetTeam, pos, note)
                requestingTeam = null
            }
        )
    }

    // Message Manager Modal from Profile "Teams" Tab
    messagingTeam?.let { targetTeam ->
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
            onDismiss = { messagingTeam = null },
            onSendMessage = { text ->
                onSendClubMessage(
                    targetTeam,
                    currentUserId,
                    effectiveFullName,
                    gamertag,
                    text
                )
            }
        )
    }

    // Contract Detail Modal
    inspectingContract?.let { contract ->
        ContractDetailDialog(
            contract = contract,
            isPlayerRecipient = contract.playerUserId == currentUserId ||
                (gamertag.isNotBlank() && contract.playerGamertag.equals(gamertag, ignoreCase = true)),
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

@Composable
private fun ProfileTabButton(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    badgeCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) TmRoyalBlue else Color.Transparent,
        contentColor = if (selected) Color.White else TextSecondary,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (badgeCount > 0) {
                Spacer(Modifier.width(4.dp))
                Badge(containerColor = ChampionGold, contentColor = Color.Black) {
                    Text(badgeCount.toFa())
                }
            }
        }
    }
}
