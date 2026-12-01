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
import androidx.compose.ui.graphics.Brush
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
    STANDINGS("جدول رده‌بندی"),
    MATCHES("مسابقات"),
    GROUPS("گروه‌ها"),
    HISTORY("آرشیو رویدادها")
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
    onTeamClick: (Team) -> Unit,
    onOpenRegisterTeam: (Season) -> Unit = {}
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
        // Event Selector Strip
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
                                    text = "• ${season.displayTypeLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) Color.White else eventTypeColor(season.eventTypeEnum)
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

        // Sub-Tabs: جدول / مسابقات / گروه‌ها / آرشیو رویدادها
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
                    modifier = Modifier.testTag("events_tab_${tab.name.lowercase()}")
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
                        title = "هنوز رویدادی در پلتفرم ثبت نشده است",
                        message = "پس از ایجاد اولین رویداد یا رقابت توسط مدیر TMPROCLUBS، جدول رده‌بندی، گروه‌ها و برنامه بازی‌ها در این بخش فعال می‌شوند."
                    )
                }
            } else {
                // Selected Event Hero Header Card
                if (activeSeason != null && currentTab != SuperleagueTab.HISTORY) {
                    item {
                        EventOverviewHeaderCard(
                            event = activeSeason,
                            approvedCount = approvedTeams.count { it.seasonId == activeSeason.id },
                            onRegisterTeam = { onOpenRegisterTeam(activeSeason) }
                        )
                    }
                }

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
                                    message = "برنامه بازی‌های این رویداد یا گروه هنوز منتشر نشده است."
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
                                    title = "گروهی برای این رویداد تعریف نشده است",
                                    message = "مدیر مسابقات می‌تواند گروه‌ها و دسته‌های این رویداد را از پنل مدیریت ایجاد کند."
                                )
                            }
                        } else {
                            items(seasonGroups, key = { it.id }) { grp ->
                                val grpTeams = approvedTeams.filter {
                                    it.seasonId == activeSeason?.id && it.groupId == grp.id
                                }
                                CosmicCard(accentBorder = CosmicBorder) {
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
                                accentBorder = CosmicBorder
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    EventCoverImage(
                                        coverImageUrl = summary.season.coverImageUrl,
                                        title = summary.season.name,
                                        eventType = summary.season.eventTypeEnum,
                                        eventCode = summary.season.code,
                                        modifier = Modifier.size(60.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(summary.season.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                        Text(
                                            text = "${summary.season.displayTypeLabel} • کد: ${summary.season.code}",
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
private fun EventOverviewHeaderCard(
    event: Season,
    approvedCount: Int,
    onRegisterTeam: () -> Unit
) {
    var expandedDetails by remember(event.id) { mutableStateOf(false) }
    val hasExtraInfo = !event.description.isNullOrBlank() ||
        !event.entryInfo.isNullOrBlank() ||
        !event.prizeInfo.isNullOrBlank() ||
        !event.rulesSummary.isNullOrBlank()

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = CosmicSurface,
        border = BorderStroke(1.dp, CosmicBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
            ) {
                EventCoverImage(
                    coverImageUrl = event.coverImageUrl,
                    title = event.name,
                    eventType = event.eventTypeEnum,
                    eventCode = event.code,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.25f), CosmicSurface)
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                        .align(Alignment.TopCenter),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StatusBadge(
                        text = event.displayTypeLabel,
                        color = eventTypeColor(event.eventTypeEnum),
                        icon = eventTypeIcon(event.eventTypeEnum)
                    )
                    StatusBadge(
                        text = event.statusEnum.labelFa,
                        color = seasonStatusColor(event.statusEnum)
                    )
                }
            }

            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = event.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                Text(
                    text = "${approvedCount.toFa()} / ${event.maxTeams.toFa()} تیم • پلتفرم: ${event.platformEnum.labelFa} • ترکیب ${event.minPlayers.toFa()} تا ${event.maxPlayers.toFa()} بازیکن",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Text(
                    text = "بازه ثبت‌نام: ${event.registrationStart.toPersianDigits()} تا ${event.registrationEnd.toPersianDigits()}" +
                        (event.formatLabel?.let { " • فرمت: $it" } ?: ""),
                    style = MaterialTheme.typography.labelSmall,
                    color = InfinityCyan
                )

                if (expandedDetails) {
                    HorizontalDivider(color = CosmicBorder.copy(alpha = 0.6f))
                    event.description?.takeIf { it.isNotBlank() }?.let {
                        Text(it, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    }
                    event.entryInfo?.takeIf { it.isNotBlank() }?.let {
                        Text("ورودی / شرایط شرکت: $it", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    event.prizeInfo?.takeIf { it.isNotBlank() }?.let {
                        Text("جوایز: $it", style = MaterialTheme.typography.bodySmall, color = ChampionGold)
                    }
                    event.rulesSummary?.takeIf { it.isNotBlank() }?.let {
                        Text("قوانین: $it", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (event.isRegistrationAvailable) {
                        Button(
                            onClick = onRegisterTeam,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PitchEmerald, contentColor = Color.Black),
                            modifier = Modifier.weight(1f).heightIn(min = 44.dp)
                        ) {
                            Icon(Icons.Rounded.AddBusiness, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("ثبت‌نام تیم در این رویداد", fontWeight = FontWeight.Bold)
                        }
                    }
                    if (hasExtraInfo) {
                        OutlinedButton(
                            onClick = { expandedDetails = !expandedDetails },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.heightIn(min = 44.dp)
                        ) {
                            Text(if (expandedDetails) "بستن جزئیات" else "اطلاعات و قوانین رویداد")
                        }
                    }
                }
            }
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
