package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
    seasons: List<Season>,
    groups: List<LeagueGroup>,
    approvedTeams: List<Team>,
    myTeams: List<Team>,
    allPlayers: List<Player>,
    onOpenRegisterTeam: () -> Unit,
    onEditTeam: (Team) -> Unit,
    onDeleteTeam: (Team) -> Unit,
    onTeamClick: (Team) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Approved Directory, 1 = My Teams (Manager Dashboard)
    var searchQuery by remember { mutableStateOf("") }

    val seasonNameMap = remember(seasons) { seasons.associate { it.id to it.name } }
    val groupNameMap = remember(groups) { groups.associate { it.id to it.name } }
    val playerCountByTeam = remember(allPlayers) { allPlayers.groupingBy { it.teamId }.eachCount() }

    val filteredApproved = remember(approvedTeams, searchQuery) {
        if (searchQuery.isBlank()) approvedTeams
        else approvedTeams.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
                it.shortTag.contains(searchQuery, ignoreCase = true) ||
                it.managerName.contains(searchQuery, ignoreCase = true)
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
                    text = { Text("تیم‌های تأیید شده (${approvedTeams.size.toFa()})") },
                    modifier = Modifier.testTag("teams_tab_approved")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("تیم‌های من (${myTeams.size.toFa()})") },
                    modifier = Modifier.testTag("teams_tab_my_dashboard")
                )
            }

            if (selectedTab == 0) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("جستجوی نام تیم، کد اختصاری یا مدیر...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "جستجو") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .testTag("teams_search_input")
                )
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
                            TeamCardItem(
                                team = team,
                                seasonName = seasonNameMap[team.seasonId] ?: "TMPROCLUBS",
                                groupName = team.groupId?.let { groupNameMap[it] },
                                actualPlayerCount = playerCountByTeam[team.id] ?: team.playerCount.toInt(),
                                isManagerView = false,
                                onClick = { onTeamClick(team) },
                                onEdit = {},
                                onDelete = {}
                            )
                        }
                    }
                } else {
                    if (myTeams.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                icon = Icons.Rounded.AddBusiness,
                                title = "شما هنوز تیمی ثبت نکرده‌اید",
                                message = "تیم خود را در رویدادهای باز پلتفرم TMPROCLUBS ثبت کنید، لیست بازیکنان را اضافه نمایید و وضعیت تأیید را به‌صورت لحظه‌ای دنبال کنید.",
                                actionLabel = "ثبت اولین تیم",
                                onActionClick = onOpenRegisterTeam
                            )
                        }
                    } else {
                        items(myTeams, key = { it.id }) { team ->
                            TeamCardItem(
                                team = team,
                                seasonName = seasonNameMap[team.seasonId] ?: "TMPROCLUBS",
                                groupName = team.groupId?.let { groupNameMap[it] },
                                actualPlayerCount = playerCountByTeam[team.id] ?: team.playerCount.toInt(),
                                isManagerView = true,
                                onClick = { onTeamClick(team) },
                                onEdit = { onEditTeam(team) },
                                onDelete = { onDeleteTeam(team) }
                            )
                        }
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = onOpenRegisterTeam,
            containerColor = TmRoyalBlue,
            contentColor = androidx.compose.ui.graphics.Color.White,
            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
            text = { Text("ثبت تیم جدید", fontWeight = FontWeight.Bold) },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("register_team_fab")
        )
    }
}

@Composable
private fun TeamCardItem(
    team: Team,
    seasonName: String,
    groupName: String?,
    actualPlayerCount: Int,
    isManagerView: Boolean,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    CosmicCard(
        onClick = onClick,
        accentBorder = teamStatusColor(team.statusEnum).copy(alpha = 0.5f)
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
            StatusBadge(
                text = team.statusEnum.labelFa,
                color = teamStatusColor(team.statusEnum)
            )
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

        if (isManagerView) {
            Spacer(Modifier.height(10.dp))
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
                    Text("بازیکنان")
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
                        Text(if (team.statusEnum == TeamStatus.NEEDS_CORRECTION) "اصلاح و ارسال" else "ویرایش")
                    }
                }
                if (team.statusEnum == TeamStatus.PENDING || team.statusEnum == TeamStatus.REJECTED) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف تیم", tint = AlertCrimson)
                    }
                }
            }
        }
    }
}
