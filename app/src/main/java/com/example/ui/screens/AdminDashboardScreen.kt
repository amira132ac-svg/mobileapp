package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.*
import com.example.ui.TmProClubsViewModel
import com.example.ui.components.*
import com.example.ui.theme.*

enum class AdminTab(val labelFa: String) {
    REGISTRATIONS("تأیید تیم‌ها"),
    SEASONS("فصل‌ها"),
    COMPETITION("گروه‌ها و مسابقات"),
    NEWS("اطلاعیه‌ها"),
    AUDIT("گزارش نتایج")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    viewModel: TmProClubsViewModel,
    seasons: List<Season>,
    groups: List<LeagueGroup>,
    allTeams: List<Team>,
    allPlayers: List<Player>,
    matches: List<Match>,
    announcements: List<Announcement>,
    auditLogs: List<ResultAuditLog>,
    isBusy: Boolean,
    onInspectTeam: (Team) -> Unit,
    onBack: () -> Unit
) {
    var activeTab by remember { mutableStateOf(AdminTab.REGISTRATIONS) }
    var statusFilter by remember { mutableStateOf<TeamStatus?>(TeamStatus.PENDING) }
    var selectedSeasonId by remember(seasons) {
        mutableStateOf(
            seasons.firstOrNull { it.statusEnum == SeasonStatus.ACTIVE || it.statusEnum == SeasonStatus.REGISTRATION_OPEN }?.id
                ?: seasons.firstOrNull()?.id.orEmpty()
        )
    }

    // Modal triggers
    var showCreateSeason by remember { mutableStateOf(false) }
    var showCreateGroup by remember { mutableStateOf(false) }
    var showCreateMatch by remember { mutableStateOf(false) }
    var showAutoFixtures by remember { mutableStateOf(false) }
    var showPublishAnnouncement by remember { mutableStateOf(false) }
    var reviewTarget by remember { mutableStateOf<Pair<Team, TeamStatus>?>(null) }
    var assignGroupTeam by remember { mutableStateOf<Team?>(null) }
    var confirmResultMatch by remember { mutableStateOf<Match?>(null) }
    var editScheduleMatch by remember { mutableStateOf<Match?>(null) }
    var deleteSeasonTarget by remember { mutableStateOf<Season?>(null) }
    var deleteTeamTarget by remember { mutableStateOf<Team?>(null) }
    var showDbSetupDialog by remember { mutableStateOf(false) }

    val databaseErrorMessage by viewModel.databaseErrorMessage.collectAsStateWithLifecycle()
    val tableHealth by viewModel.tableHealth.collectAsStateWithLifecycle()
    val isCheckingTables by viewModel.isCheckingTables.collectAsStateWithLifecycle()

    val seasonNameMap = remember(seasons) { seasons.associate { it.id to it.name } }
    val groupNameMap = remember(groups) { groups.associate { it.id to it.name } }
    val playerCountByTeam = remember(allPlayers) { allPlayers.groupingBy { it.teamId }.eachCount() }

    val pendingCount = remember(allTeams) { allTeams.count { it.statusEnum == TeamStatus.PENDING } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicVoid)
    ) {
        // Admin Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CosmicNavy)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("admin_back_button")) {
                    Icon(Icons.Rounded.ArrowForward, contentDescription = "بازگشت")
                }
                Column {
                    Text("پنل مدیریت سوپرلیگ", style = MaterialTheme.typography.titleLarge, color = ChampionGold)
                    Text(
                        text = "${pendingCount.toFa()} درخواست در انتظار بررسی • ${seasons.size.toFa()} فصل",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(
                    onClick = {
                        viewModel.checkDatabaseHealth()
                        showDbSetupDialog = true
                    },
                    modifier = Modifier.testTag("admin_db_setup_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Storage,
                        contentDescription = "وضعیت جداول دیتابیس Supabase",
                        tint = if (!databaseErrorMessage.isNullOrBlank()) WarningAmber else PitchEmerald
                    )
                }
                IconButton(
                    onClick = { viewModel.refreshData() },
                    modifier = Modifier.testTag("admin_refresh_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "بروزرسانی لحظه‌ای از Supabase", tint = InfinityCyan)
                }
                StatusBadge("ادمین", ChampionGold, Icons.Rounded.AdminPanelSettings)
            }
        }

        // Admin Tabs
        PrimaryScrollableTabRow(
            selectedTabIndex = activeTab.ordinal,
            containerColor = CosmicNavy,
            contentColor = ChampionGold,
            edgePadding = 12.dp
        ) {
            AdminTab.entries.forEach { tab ->
                Tab(
                    selected = activeTab == tab,
                    onClick = { activeTab = tab },
                    text = {
                        Text(
                            text = if (tab == AdminTab.REGISTRATIONS && pendingCount > 0) {
                                "${tab.labelFa} (${pendingCount.toFa()})"
                            } else tab.labelFa,
                            color = if (activeTab == tab) ChampionGold else TextSecondary,
                            fontWeight = if (activeTab == tab) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    modifier = Modifier.testTag("admin_tab_${tab.name.lowercase()}")
                )
            }
        }

        if (!databaseErrorMessage.isNullOrBlank()) {
            Surface(
                onClick = {
                    viewModel.checkDatabaseHealth()
                    showDbSetupDialog = true
                },
                color = WarningAmber.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.6f)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("admin_db_error_banner")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = WarningAmber)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "نیاز به تکمیل جداول دیتابیس Supabase",
                            style = MaterialTheme.typography.titleSmall,
                            color = WarningAmber,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = databaseErrorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary
                        )
                    }
                    Text(
                        text = "نصب SQL",
                        style = MaterialTheme.typography.labelMedium,
                        color = InfinityCyan,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (activeTab) {
                AdminTab.REGISTRATIONS -> {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = statusFilter == null,
                                    onClick = { statusFilter = null },
                                    label = { Text("همه (${allTeams.size.toFa()})") }
                                )
                            }
                            items(TeamStatus.entries) { st ->
                                val count = allTeams.count { it.statusEnum == st }
                                FilterChip(
                                    selected = statusFilter == st,
                                    onClick = { statusFilter = st },
                                    label = { Text("${st.labelFa} (${count.toFa()})") }
                                )
                            }
                        }
                    }

                    val filteredTeams = if (statusFilter == null) allTeams else allTeams.filter { it.statusEnum == statusFilter }
                    if (filteredTeams.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                icon = Icons.Rounded.FactCheck,
                                title = "درخواستی در این بخش وجود ندارد",
                                message = "به محض ثبت‌نام تیم جدید توسط مدیران، درخواست‌ها برای بررسی و تأیید در این لیست قرار می‌گیرند."
                            )
                        }
                    } else {
                        items(filteredTeams, key = { it.id }) { team ->
                            AdminTeamReviewCard(
                                team = team,
                                seasonName = seasonNameMap[team.seasonId] ?: "سوپرلیگ",
                                groupName = team.groupId?.let { groupNameMap[it] },
                                playersCount = playerCountByTeam[team.id] ?: team.playerCount.toInt(),
                                onInspect = { onInspectTeam(team) },
                                onApprove = { reviewTarget = team to TeamStatus.APPROVED },
                                onCorrection = { reviewTarget = team to TeamStatus.NEEDS_CORRECTION },
                                onReject = { reviewTarget = team to TeamStatus.REJECTED },
                                onAssignGroup = { assignGroupTeam = team },
                                onDelete = { deleteTeamTarget = team }
                            )
                        }
                    }
                }

                AdminTab.SEASONS -> {
                    item {
                        Button(
                            onClick = { showCreateSeason = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("admin_create_season_button")
                        ) {
                            Icon(Icons.Rounded.AddCircleOutline, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("ایجاد فصل جدید سوپرلیگ", fontWeight = FontWeight.Bold)
                        }
                    }
                    if (seasons.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                icon = Icons.Rounded.EmojiEvents,
                                title = "هنوز فصلی ساخته نشده است",
                                message = "اولین فصل سوپرلیگ را بسازید و بازه ثبت‌نام آن را مشخص کنید تا مدیران بتوانند تیم‌های خود را ثبت کنند.",
                                actionLabel = if (!databaseErrorMessage.isNullOrBlank()) "بررسی و ساخت جداول Supabase" else null,
                                onActionClick = if (!databaseErrorMessage.isNullOrBlank()) {
                                    {
                                        viewModel.checkDatabaseHealth()
                                        showDbSetupDialog = true
                                    }
                                } else null
                            )
                        }
                    } else {
                        items(seasons, key = { it.id }) { season ->
                            CosmicCard(accentBorder = seasonStatusColor(season.statusEnum).copy(alpha = 0.6f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(season.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                        Text(
                                            text = "کد: ${season.code} • سقف تیم‌ها: ${season.maxTeams.toFa()}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary
                                        )
                                        Text(
                                            text = "ثبت‌نام: ${season.registrationStart.toPersianDigits()} تا ${season.registrationEnd.toPersianDigits()}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextMuted
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        StatusBadge(season.statusEnum.labelFa, seasonStatusColor(season.statusEnum))
                                        IconButton(onClick = { deleteSeasonTarget = season }) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف فصل", tint = AlertCrimson)
                                        }
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                Text("تغییر وضعیت فصل:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                Spacer(Modifier.height(6.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(SeasonStatus.entries) { st ->
                                        FilterChip(
                                            selected = season.statusEnum == st,
                                            onClick = {
                                                if (season.statusEnum != st) {
                                                    viewModel.updateSeasonStatus(season.id, st)
                                                }
                                            },
                                            label = { Text(st.labelFa) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                AdminTab.COMPETITION -> {
                    if (seasons.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                icon = Icons.Rounded.EventNote,
                                title = "ابتدا یک فصل ایجاد کنید",
                                message = "برای ساخت گروه‌ها و برنامه‌ریزی مسابقات، ابتدا از تب «فصل‌ها» یک فصل جدید بسازید."
                            )
                        }
                    } else {
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(seasons, key = { it.id }) { s ->
                                    FilterChip(
                                        selected = selectedSeasonId == s.id,
                                        onClick = { selectedSeasonId = s.id },
                                        label = { Text(s.name) }
                                    )
                                }
                            }
                        }

                        val seasonGroups = groups.filter { it.seasonId == selectedSeasonId }
                        val seasonMatches = matches.filter { it.seasonId == selectedSeasonId }

                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { showCreateGroup = true },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).testTag("admin_create_group_button")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("گروه جدید")
                                }
                                OutlinedButton(
                                    onClick = { showCreateMatch = true },
                                    enabled = seasonGroups.isNotEmpty(),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).testTag("admin_create_match_button")
                                ) {
                                    Icon(Icons.Rounded.SportsSoccer, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("مسابقه جدید")
                                }
                            }
                        }

                        if (seasonGroups.isNotEmpty()) {
                            item {
                                OutlinedButton(
                                    onClick = { showAutoFixtures = true },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, InfinityCyan.copy(alpha = 0.6f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(46.dp)
                                        .testTag("admin_auto_fixtures_button")
                                ) {
                                    Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, tint = InfinityCyan, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("تولید خودکار برنامه مسابقات (قرعه‌کشی گروه)", color = InfinityCyan)
                                }
                            }
                        }

                        // Groups List
                        item {
                            SectionHeader("گروه‌های فصل (${seasonGroups.size.toFa()})")
                        }
                        if (seasonGroups.isEmpty()) {
                            item {
                                Text("گروهی ثبت نشده است.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                            }
                        } else {
                            items(seasonGroups, key = { it.id }) { grp ->
                                val teamCount = allTeams.count { it.seasonId == selectedSeasonId && it.groupId == grp.id && it.statusEnum == TeamStatus.APPROVED }
                                CosmicCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(grp.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                            Text("${teamCount.toFa()} تیم تخصیص‌یافته از ${grp.maxTeams.toFa()}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                        }
                                        IconButton(onClick = { viewModel.deleteGroup(grp.id) }) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف گروه", tint = AlertCrimson)
                                        }
                                    }
                                }
                            }
                        }

                        // Matches List with Official Result Controls
                        item {
                            SectionHeader("مسابقات و ثبت نتایج رسمی (${seasonMatches.size.toFa()})")
                        }
                        if (seasonMatches.isEmpty()) {
                            item {
                                EmptyStatePanel(
                                    icon = Icons.Rounded.SportsSoccer,
                                    title = "مسابقه‌ای در این فصل ثبت نشده است",
                                    message = "تیم‌های تأییدشده را به گروه‌ها تخصیص دهید و سپس مسابقه بسازید یا برنامه خودکار تولید کنید."
                                )
                            }
                        } else {
                            items(seasonMatches, key = { it.id }) { match ->
                                CosmicCard(accentBorder = matchStatusColor(match.statusEnum).copy(alpha = 0.55f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "هفته ${match.matchweek.toFa()} • ${groupNameMap[match.groupId] ?: ""}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = InfinityCyan
                                        )
                                        StatusBadge(match.statusEnum.labelFa, matchStatusColor(match.statusEnum))
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = "${match.homeTeamName}   ${match.homeScore.toFa()} - ${match.awayScore.toFa()}   ${match.awayTeamName}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${match.scheduledDateText.toPersianDigits()} ساعت ${match.scheduledTimeText.toPersianDigits()}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { confirmResultMatch = match },
                                            shape = RoundedCornerShape(10.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = PitchEmerald),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("ثبت نتیجه رسمی")
                                        }
                                        OutlinedButton(
                                            onClick = { editScheduleMatch = match },
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("تغییر زمان")
                                        }
                                        IconButton(onClick = { viewModel.deleteMatch(match.id) }) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف مسابقه", tint = AlertCrimson)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                AdminTab.NEWS -> {
                    item {
                        Button(
                            onClick = { showPublishAnnouncement = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("admin_publish_news_button")
                        ) {
                            Icon(Icons.Rounded.Campaign, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("انتشار خبر یا اطلاعیه جدید", fontWeight = FontWeight.Bold)
                        }
                    }
                    if (announcements.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                icon = Icons.Rounded.Newspaper,
                                title = "اطلاعیه‌ای منتشر نشده است",
                                message = "اطلاعیه‌های رسمی را به همراه تصویر و گزینه ارسال اعلان به مدیران تیم‌ها منتشر کنید."
                            )
                        }
                    } else {
                        items(announcements, key = { it.id }) { ann ->
                            CosmicCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(ann.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                        Text(
                                            text = "${ann.categoryEnum.labelFa} • ${formatTimestampFa(ann.createdAt)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextMuted
                                        )
                                    }
                                    IconButton(onClick = { viewModel.deleteAnnouncement(ann.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف اطلاعیه", tint = AlertCrimson)
                                    }
                                }
                            }
                        }
                    }
                }

                AdminTab.AUDIT -> {
                    if (auditLogs.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                icon = Icons.Rounded.History,
                                title = "تغییر نتیجه‌ای ثبت نشده است",
                                message = "هر بار که نتیجه رسمی مسابقه‌ای ثبت یا ویرایش شود، سابقه غیرقابل‌تغییر آن با جزئیات کامل در اینجا ثبت می‌گردد."
                            )
                        }
                    } else {
                        items(auditLogs, key = { it.id }) { log ->
                            CosmicCard(accentBorder = ChampionGold.copy(alpha = 0.45f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(log.matchLabel, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                    Text(formatTimestampFa(log.createdAt), style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "نتیجه قبلی: ${log.previousHomeScore.toFa()}-${log.previousAwayScore.toFa()} (${MatchStatus.fromRaw(log.previousStatus).labelFa})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMuted
                                )
                                Text(
                                    text = "نتیجه جدید: ${log.newHomeScore.toFa()}-${log.newAwayScore.toFa()} (${MatchStatus.fromRaw(log.newStatus).labelFa})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = PitchEmerald,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "توسط: ${log.changedByEmail}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InfinityCyan
                                )
                                if (!log.reason.isNullOrBlank()) {
                                    Text("توضیح: ${log.reason}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    // --- ADMIN DIALOGS ---

    if (showCreateSeason) {
        CreateSeasonDialog(
            isBusy = isBusy,
            onDismiss = { showCreateSeason = false },
            onSubmit = { name, code, start, end, maxTeams, desc ->
                viewModel.createSeason(name, code, start, end, maxTeams, desc) {
                    showCreateSeason = false
                }
            }
        )
    }

    if (showCreateGroup && selectedSeasonId.isNotBlank()) {
        val nextIndex = groups.count { it.seasonId == selectedSeasonId }
        CreateGroupDialog(
            isBusy = isBusy,
            onDismiss = { showCreateGroup = false },
            onSubmit = { name, maxTeams ->
                viewModel.createGroup(selectedSeasonId, name, nextIndex, maxTeams) {
                    showCreateGroup = false
                }
            }
        )
    }

    reviewTarget?.let { (team, targetStatus) ->
        ReviewTeamDialog(
            team = team,
            targetStatus = targetStatus,
            isBusy = isBusy,
            onDismiss = { reviewTarget = null },
            onConfirm = { note ->
                viewModel.reviewTeam(team, targetStatus, note) {
                    reviewTarget = null
                }
            }
        )
    }

    assignGroupTeam?.let { team ->
        val seasonGroups = groups.filter { it.seasonId == team.seasonId }
        AssignGroupDialog(
            team = team,
            groups = seasonGroups,
            onDismiss = { assignGroupTeam = null },
            onSelectGroup = { grp ->
                viewModel.assignTeamToGroup(team, grp?.id, grp?.name)
                assignGroupTeam = null
            }
        )
    }

    if (showCreateMatch && selectedSeasonId.isNotBlank()) {
        val seasonGroups = groups.filter { it.seasonId == selectedSeasonId }
        val seasonApproved = allTeams.filter { it.seasonId == selectedSeasonId && it.statusEnum == TeamStatus.APPROVED }
        CreateMatchDialog(
            groups = seasonGroups,
            approvedTeams = seasonApproved,
            isBusy = isBusy,
            onDismiss = { showCreateMatch = false },
            onSubmit = { groupId, week, home, away, dateText, timeText, notes ->
                viewModel.createMatch(selectedSeasonId, groupId, week, home, away, dateText, timeText, notes) {
                    showCreateMatch = false
                }
            }
        )
    }

    if (showAutoFixtures && selectedSeasonId.isNotBlank()) {
        val seasonGroups = groups.filter { it.seasonId == selectedSeasonId }
        val seasonApproved = allTeams.filter { it.seasonId == selectedSeasonId && it.statusEnum == TeamStatus.APPROVED }
        AutoFixturesDialog(
            groups = seasonGroups,
            approvedTeams = seasonApproved,
            isBusy = isBusy,
            onDismiss = { showAutoFixtures = false },
            onGenerate = { groupId, grpTeams, defaultDate, defaultTime, doubleRound ->
                viewModel.generateRoundRobin(selectedSeasonId, groupId, grpTeams, defaultDate, defaultTime, doubleRound) {
                    showAutoFixtures = false
                }
            }
        )
    }

    confirmResultMatch?.let { match ->
        ConfirmResultDialog(
            match = match,
            isBusy = isBusy,
            onDismiss = { confirmResultMatch = null },
            onConfirm = { homeScore, awayScore, status, reason ->
                viewModel.confirmOfficialMatchResult(match, homeScore, awayScore, status, reason) {
                    confirmResultMatch = null
                }
            }
        )
    }

    editScheduleMatch?.let { match ->
        EditMatchScheduleDialog(
            match = match,
            isBusy = isBusy,
            onDismiss = { editScheduleMatch = null },
            onSave = { date, time, week, status, notes ->
                viewModel.updateMatchSchedule(match, date, time, week, status, notes) {
                    editScheduleMatch = null
                }
            }
        )
    }

    if (showPublishAnnouncement) {
        PublishAnnouncementDialog(
            seasons = seasons,
            isBusy = isBusy,
            onDismiss = { showPublishAnnouncement = false },
            onPublish = { title, desc, cat, pinned, seasonId, img, broadcast ->
                viewModel.publishAnnouncement(title, desc, cat, pinned, seasonId, img, broadcast) {
                    showPublishAnnouncement = false
                }
            }
        )
    }

    deleteSeasonTarget?.let { season ->
        AlertDialog(
            onDismissRequest = { deleteSeasonTarget = null },
            containerColor = CosmicNavy,
            title = { Text("حذف فصل ${season.name}") },
            text = { Text("آیا مطمئن هستید که می‌خواهید این فصل و تمام گروه‌ها و تیم‌های زیرمجموعه آن را از Supabase حذف کنید؟ این عمل قابل بازگشت نیست.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteSeason(season.id)
                        deleteSeasonTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AlertCrimson)
                ) { Text("حذف کامل") }
            },
            dismissButton = {
                TextButton(onClick = { deleteSeasonTarget = null }) { Text("انصراف") }
            }
        )
    }

    deleteTeamTarget?.let { team ->
        AlertDialog(
            onDismissRequest = { deleteTeamTarget = null },
            containerColor = CosmicNavy,
            title = { Text("حذف تیم ${team.name}") },
            text = { Text("آیا می‌خواهید تیم «${team.name}» و بازیکنان ثبت‌شده آن را به‌طور کامل از دیتابیس Supabase حذف کنید؟") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteTeam(team)
                        deleteTeamTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AlertCrimson)
                ) { Text("حذف تیم") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTeamTarget = null }) { Text("انصراف") }
            }
        )
    }

    if (showDbSetupDialog) {
        SupabaseDatabaseSetupDialog(
            tableHealth = tableHealth,
            isChecking = isCheckingTables,
            onRefreshCheck = { viewModel.refreshData() },
            onDismiss = { showDbSetupDialog = false }
        )
    }
}

@Composable
private fun AdminTeamReviewCard(
    team: Team,
    seasonName: String,
    groupName: String?,
    playersCount: Int,
    onInspect: () -> Unit,
    onApprove: () -> Unit,
    onCorrection: () -> Unit,
    onReject: () -> Unit,
    onAssignGroup: () -> Unit,
    onDelete: () -> Unit
) {
    CosmicCard(accentBorder = teamStatusColor(team.statusEnum).copy(alpha = 0.6f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TeamCrest(team.shortTag, team.accentColorHex, team.logoBase64, size = 46.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text("${team.name} [${team.shortTag}]", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text("مدیر: ${team.managerName} • $seasonName", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Text(
                    text = "${playersCount.toFa()} بازیکن • ${groupName ?: "بدون گروه"} • ${team.platformEnum.labelFa}",
                    style = MaterialTheme.typography.labelSmall,
                    color = InfinityCyan
                )
            }
            StatusBadge(team.statusEnum.labelFa, teamStatusColor(team.statusEnum))
        }
        if (!team.reviewNote.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text("یادداشت: ${team.reviewNote}", style = MaterialTheme.typography.bodySmall, color = WarningAmber)
        }
        Spacer(Modifier.height(10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                OutlinedButton(onClick = onInspect, shape = RoundedCornerShape(10.dp)) {
                    Text("بررسی ترکیب")
                }
            }
            item {
                Button(
                    onClick = onApprove,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PitchEmerald)
                ) {
                    Text("تأیید")
                }
            }
            item {
                OutlinedButton(
                    onClick = onCorrection,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, WarningAmber)
                ) {
                    Text("درخواست اصلاح", color = WarningAmber)
                }
            }
            item {
                OutlinedButton(
                    onClick = onReject,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, AlertCrimson)
                ) {
                    Text("رد", color = AlertCrimson)
                }
            }
            if (team.statusEnum == TeamStatus.APPROVED) {
                item {
                    Button(
                        onClick = onAssignGroup,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = InfinityViolet)
                    ) {
                        Text("تخصیص گروه")
                    }
                }
            }
            item {
                OutlinedButton(
                    onClick = onDelete,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, AlertCrimson.copy(alpha = 0.6f))
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = AlertCrimson, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("حذف", color = AlertCrimson)
                }
            }
        }
    }
}
