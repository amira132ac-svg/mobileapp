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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.components.*
import com.example.ui.theme.*

enum class SuperleagueTab(val labelFa: String) {
    STANDINGS("جدول"),
    MATCHES("مسابقات"),
    GROUPS("گروه‌ها"),
    HISTORY("آرشیو فصل‌ها")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuperleagueScreen(
    seasons: List<Season>,
    activeSeason: Season?,
    groups: List<LeagueGroup>,
    approvedTeams: List<Team>,
    matches: List<Match>,
    selectedGroupId: String?,
    initialTab: SuperleagueTab = SuperleagueTab.STANDINGS,
    onSelectSeason: (String) -> Unit,
    onSelectGroup: (String?) -> Unit,
    onTeamClick: (Team) -> Unit
) {
    var currentTab by remember(initialTab) { mutableStateOf(initialTab) }
    var matchFilter by remember { mutableStateOf<MatchStatus?>(null) }

    val seasonGroups = remember(groups, activeSeason) {
        if (activeSeason == null) emptyList()
        else groups.filter { it.seasonId == activeSeason.id }
    }

    val seasonMatches = remember(matches, activeSeason, selectedGroupId, matchFilter) {
        if (activeSeason == null) emptyList()
        else matches.filter { m ->
            m.seasonId == activeSeason.id &&
                (selectedGroupId == null || m.groupId == selectedGroupId) &&
                (matchFilter == null || m.statusEnum == matchFilter)
        }
    }

    val standings = remember(approvedTeams, matches, activeSeason, selectedGroupId) {
        if (activeSeason == null) emptyList()
        else StandingsCalculator.computeStandings(
            teams = approvedTeams,
            matches = matches,
            seasonId = activeSeason.id,
            groupId = selectedGroupId
        )
    }

    val historicalSummaries = remember(seasons, approvedTeams, matches) {
        StandingsCalculator.computeHistoricalSummaries(seasons, approvedTeams, matches)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicVoid)
    ) {
        // Season Selector Strip
        if (seasons.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(seasons, key = { it.id }) { season ->
                    val selected = season.id == activeSeason?.id
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectSeason(season.id) },
                        label = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(season.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = "• ${season.statusEnum.labelFa}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) Color.White else seasonStatusColor(season.statusEnum)
                                )
                            }
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = TmRoyalBlue,
                            selectedLabelColor = Color.White,
                            containerColor = CosmicSurface,
                            labelColor = TextSecondary
                        ),
                        border = BorderStroke(1.dp, if (selected) TmRoyalBlue else CosmicBorder),
                        modifier = Modifier.testTag("season_chip_${season.id}")
                    )
                }
            }
        }

        // Sub-Tabs: جدول / مسابقات / گروه‌ها / آرشیو
        PrimaryScrollableTabRow(
            selectedTabIndex = currentTab.ordinal,
            containerColor = CosmicNavy,
            contentColor = InfinityCyan,
            edgePadding = 12.dp,
            divider = { HorizontalDivider(color = CosmicBorder.copy(alpha = 0.5f)) }
        ) {
            SuperleagueTab.entries.forEach { tab ->
                Tab(
                    selected = currentTab == tab,
                    onClick = { currentTab = tab },
                    text = {
                        Text(
                            text = tab.labelFa,
                            fontWeight = if (currentTab == tab) FontWeight.Bold else FontWeight.Normal,
                            color = if (currentTab == tab) InfinityCyan else TextSecondary
                        )
                    },
                    modifier = Modifier.testTag("superleague_tab_${tab.name.lowercase()}")
                )
            }
        }

        // Group Filter Chips (for Standings & Matches)
        if (activeSeason != null && seasonGroups.isNotEmpty() &&
            (currentTab == SuperleagueTab.STANDINGS || currentTab == SuperleagueTab.MATCHES)
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedGroupId == null,
                        onClick = { onSelectGroup(null) },
                        label = { Text("همه گروه‌ها") }
                    )
                }
                items(seasonGroups, key = { it.id }) { grp ->
                    FilterChip(
                        selected = selectedGroupId == grp.id,
                        onClick = { onSelectGroup(grp.id) },
                        label = { Text(grp.name) }
                    )
                }
            }
        }

        // Tab Body
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (seasons.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Rounded.EmojiEvents,
                        title = "فصلی در سوپرلیگ ثبت نشده است",
                        message = "پس از ایجاد اولین فصل توسط مدیر مسابقات، جدول رده‌بندی، گروه‌ها و برنامه بازی‌ها در این بخش فعال می‌شوند."
                    )
                }
            } else {
                when (currentTab) {
                    SuperleagueTab.STANDINGS -> {
                        if (standings.isEmpty()) {
                            item {
                                EmptyStatePanel(
                                    icon = Icons.Rounded.Leaderboard,
                                    title = "جدول رده‌بندی هنوز خالی است",
                                    message = "با تأیید تیم‌ها و ثبت نتایج رسمی مسابقات توسط مدیر، جدول رده‌بندی به‌صورت خودکار محاسبه و نمایش داده می‌شود."
                                )
                            }
                        } else {
                            item {
                                StandingsTableCard(
                                    rows = standings,
                                    onRowClick = { row ->
                                        approvedTeams.firstOrNull { it.id == row.teamId }?.let(onTeamClick)
                                    }
                                )
                            }
                        }
                    }

                    SuperleagueTab.MATCHES -> {
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    FilterChip(
                                        selected = matchFilter == null,
                                        onClick = { matchFilter = null },
                                        label = { Text("همه وضعیت‌ها") }
                                    )
                                }
                                items(MatchStatus.entries) { st ->
                                    FilterChip(
                                        selected = matchFilter == st,
                                        onClick = { matchFilter = st },
                                        label = { Text(st.labelFa) }
                                    )
                                }
                            }
                        }
                        if (seasonMatches.isEmpty()) {
                            item {
                                EmptyStatePanel(
                                    icon = Icons.Rounded.CalendarMonth,
                                    title = "مسابقه‌ای یافت نشد",
                                    message = "برنامه بازی‌های این فصل یا گروه هنوز منتشر نشده است."
                                )
                            }
                        } else {
                            items(seasonMatches, key = { it.id }) { match ->
                                MatchCompactCard(match = match, onClick = {})
                            }
                        }
                    }

                    SuperleagueTab.GROUPS -> {
                        if (seasonGroups.isEmpty()) {
                            item {
                                EmptyStatePanel(
                                    icon = Icons.Rounded.GridView,
                                    title = "گروهی برای این فصل تعریف نشده است",
                                    message = "مدیر مسابقات می‌تواند گروه‌ها و لیگ‌های این فصل را از پنل مدیریت ایجاد کند."
                                )
                            }
                        } else {
                            items(seasonGroups, key = { it.id }) { grp ->
                                val grpTeams = approvedTeams.filter {
                                    it.seasonId == activeSeason?.id && it.groupId == grp.id
                                }
                                CosmicCard(accentBorder = InfinityViolet.copy(alpha = 0.55f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = grp.name,
                                            style = MaterialTheme.typography.titleLarge,
                                            color = TextPrimary
                                        )
                                        StatusBadge(
                                            text = "${grpTeams.size.toFa()} / ${grp.maxTeams.toFa()} تیم",
                                            color = InfinityCyan
                                        )
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    if (grpTeams.isEmpty()) {
                                        Text(
                                            text = "هنوز تیمی به این گروه تخصیص داده نشده است.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextMuted
                                        )
                                    } else {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            grpTeams.forEach { team ->
                                                Surface(
                                                    onClick = { onTeamClick(team) },
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = CosmicNavy,
                                                    border = BorderStroke(1.dp, CosmicBorder.copy(alpha = 0.6f))
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(10.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                    ) {
                                                        TeamCrest(team.shortTag, team.accentColorHex, team.logoBase64, size = 36.dp)
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(team.name, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                                            Text(
                                                                text = "مدیر: ${team.managerName} • ${team.playerCount.toFa()} بازیکن",
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = TextSecondary
                                                            )
                                                        }
                                                        Icon(Icons.Rounded.ChevronLeft, contentDescription = null, tint = TextMuted)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    SuperleagueTab.HISTORY -> {
                        items(historicalSummaries, key = { it.season.id }) { summary ->
                            CosmicCard(
                                onClick = {
                                    onSelectSeason(summary.season.id)
                                    currentTab = SuperleagueTab.STANDINGS
                                },
                                accentBorder = seasonStatusColor(summary.season.statusEnum).copy(alpha = 0.5f)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(summary.season.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                        Text(
                                            text = "کد فصل: ${summary.season.code}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextMuted
                                        )
                                    }
                                    StatusBadge(
                                        text = summary.season.statusEnum.labelFa,
                                        color = seasonStatusColor(summary.season.statusEnum)
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("تیم‌ها: ${summary.approvedTeamsCount.toFa()}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                    Text("بازی‌های رسمی: ${summary.completedMatchesCount.toFa()}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                    Text("کل گل‌ها: ${summary.totalGoals.toFa()}", style = MaterialTheme.typography.bodySmall, color = InfinityCyan)
                                }
                                if (!summary.leaderName.isNullOrBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = ChampionGold, modifier = Modifier.size(16.dp))
                                        Text(
                                            text = "صدرنشین / قهرمان: ${summary.leaderName}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = ChampionGold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(20.dp)) }
        }
    }
}

@Composable
private fun StandingsTableCard(
    rows: List<StandingRow>,
    onRowClick: (StandingRow) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = CosmicSurface,
        border = BorderStroke(1.dp, CosmicBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // Header Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("#", style = MaterialTheme.typography.labelSmall, color = TextMuted, modifier = Modifier.width(24.dp), textAlign = TextAlign.Center)
                Text("تیم", style = MaterialTheme.typography.labelSmall, color = TextMuted, modifier = Modifier.weight(1f))
                TableHeaderCell("بازی")
                TableHeaderCell("ب")
                TableHeaderCell("م")
                TableHeaderCell("ش")
                TableHeaderCell("تفاضل")
                Text("امتیاز", style = MaterialTheme.typography.labelSmall, color = ChampionGold, fontWeight = FontWeight.Bold, modifier = Modifier.width(38.dp), textAlign = TextAlign.Center)
            }
            HorizontalDivider(color = CosmicBorder.copy(alpha = 0.7f))

            rows.forEachIndexed { index, row ->
                val rankColor = when (row.rank) {
                    1 -> ChampionGold
                    2 -> InfinityCyan
                    else -> TextSecondary
                }
                Surface(
                    onClick = { onRowClick(row) },
                    color = if (index % 2 == 0) Color.Transparent else CosmicNavy.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Column(modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = row.rank.toFa(),
                                style = MaterialTheme.typography.labelLarge,
                                color = rankColor,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.width(24.dp),
                                textAlign = TextAlign.Center
                            )
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TeamCrest(row.teamTag, row.accentColorHex, row.logoBase64, size = 28.dp)
                                Text(
                                    text = row.teamName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TableValueCell(row.played.toFa())
                            TableValueCell(row.won.toFa(), PitchEmerald)
                            TableValueCell(row.drawn.toFa())
                            TableValueCell(row.lost.toFa(), AlertCrimson)
                            TableValueCell(
                                text = (if (row.goalDifference > 0) "+" else "") + row.goalDifference.toFa(),
                                color = when {
                                    row.goalDifference > 0 -> PitchEmerald
                                    row.goalDifference < 0 -> AlertCrimson
                                    else -> TextSecondary
                                }
                            )
                            Text(
                                text = row.points.toFa(),
                                style = MaterialTheme.typography.titleSmall,
                                color = ChampionGold,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.width(38.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                        if (row.form.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp, start = 28.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("فرم اخیر:", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                row.form.forEach { FormDot(it) }
                                Spacer(Modifier.weight(1f))
                                Text(
                                    text = "گل زده/خورده: ${row.goalsFor.toFa()}:${row.goalsAgainst.toFa()}",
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

@Composable
private fun TableHeaderCell(label: String) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = TextMuted,
        modifier = Modifier.width(30.dp),
        textAlign = TextAlign.Center
    )
}

@Composable
private fun TableValueCell(text: String, color: Color = TextPrimary) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = color,
        modifier = Modifier.width(30.dp),
        textAlign = TextAlign.Center
    )
}
