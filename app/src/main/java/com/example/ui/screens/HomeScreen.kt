package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.*
import com.example.ui.components.*
import com.example.ui.theme.*

@Composable
fun HomeScreen(
    activeSeason: Season?,
    seasons: List<Season>,
    approvedTeams: List<Team>,
    myTeams: List<Team>,
    matches: List<Match>,
    announcements: List<Announcement>,
    isAdmin: Boolean,
    pendingTeamsCount: Int = 0,
    databaseErrorMessage: String? = null,
    onNavigateToStandings: () -> Unit,
    onNavigateToMatches: () -> Unit,
    onNavigateToTeams: () -> Unit,
    onNavigateToNews: () -> Unit,
    onNavigateToAdmin: () -> Unit,
    onOpenRegisterTeam: () -> Unit,
    onAnnouncementClick: (Announcement) -> Unit
) {
    val activeMatches = remember(matches, activeSeason) {
        if (activeSeason == null) matches else matches.filter { it.seasonId == activeSeason.id }
    }
    val upcomingMatches = remember(activeMatches) {
        activeMatches.filter { it.statusEnum == MatchStatus.SCHEDULED || it.statusEnum == MatchStatus.LIVE }.take(4)
    }
    val latestAnnouncements = remember(announcements) { announcements.take(3) }
    val activeApprovedCount = remember(approvedTeams, activeSeason) {
        if (activeSeason == null) approvedTeams.size else approvedTeams.count { it.seasonId == activeSeason.id }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicVoid),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Superleague Infinity Hero Card
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.2.dp, InfinityViolet.copy(alpha = 0.6f)),
                color = CosmicSurface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(R.drawable.banner_superleague_infinity),
                        contentDescription = "بنر سوپرلیگ اینفینیتی",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        CosmicVoid.copy(alpha = 0.25f),
                                        CosmicVoid.copy(alpha = 0.78f),
                                        CosmicNavy.copy(alpha = 0.96f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.tm_brand_logo),
                                    contentDescription = "لوگوی TM",
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                                Column {
                                    Text(
                                        text = "TMPROCLUBS",
                                        fontFamily = RajdhaniFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp,
                                        letterSpacing = 1.5.sp,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "SUPERLEAGUE INFINITY",
                                        fontFamily = RajdhaniFontFamily,
                                        fontSize = 11.sp,
                                        letterSpacing = 2.sp,
                                        color = InfinityCyan
                                    )
                                }
                            }
                            if (activeSeason != null) {
                                StatusBadge(
                                    text = activeSeason.statusEnum.labelFa,
                                    color = seasonStatusColor(activeSeason.statusEnum)
                                )
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        if (activeSeason != null) {
                            Text(
                                text = activeSeason.name,
                                style = MaterialTheme.typography.headlineSmall,
                                color = TextPrimary
                            )
                            Text(
                                text = "بازه ثبت‌نام: ${activeSeason.registrationStart.toPersianDigits()} تا ${activeSeason.registrationEnd.toPersianDigits()}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(top = 4.dp)
                            ) {
                                Button(
                                    onClick = onOpenRegisterTeam,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = TmRoyalBlue),
                                    modifier = Modifier
                                        .heightIn(min = 44.dp)
                                        .testTag("home_register_team_button")
                                ) {
                                    Icon(Icons.Rounded.AddCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (activeSeason.statusEnum == SeasonStatus.REGISTRATION_OPEN) "ثبت‌نام تیم" else "ثبت درخواست تیم")
                                }
                                OutlinedButton(
                                    onClick = onNavigateToStandings,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, InfinityCyan.copy(alpha = 0.6f)),
                                    modifier = Modifier
                                        .heightIn(min = 44.dp)
                                        .testTag("home_view_standings_button")
                                ) {
                                    Icon(Icons.Rounded.Leaderboard, contentDescription = null, tint = InfinityCyan, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("جدول سوپرلیگ", color = InfinityCyan)
                                }
                            }
                        } else {
                            Text(
                                text = "به سوپرلیگ رسمی TM ProClubs خوش آمدید",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary
                            )
                            Text(
                                text = if (isAdmin) {
                                    "هنوز فصلی ایجاد نشده است. از پنل مدیریت اولین فصل سوپرلیگ را راه‌اندازی کنید."
                                } else {
                                    "به محض آغاز ثبت‌نام فصل جدید توسط مدیریت مسابقات، امکان ثبت تیم فعال خواهد شد."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(top = 4.dp)
                            ) {
                                if (isAdmin) {
                                    Button(
                                        onClick = onNavigateToAdmin,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("home_create_first_season_button")
                                    ) {
                                        Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text("راه‌اندازی فصل در پنل ادمین")
                                    }
                                } else {
                                    Button(
                                        onClick = onOpenRegisterTeam,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("home_register_team_button")
                                    ) {
                                        Icon(Icons.Rounded.AddBusiness, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text("ثبت‌نام تیم و ارسال برای ادمین")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Admin Database Schema Alert Banner
        if (isAdmin && !databaseErrorMessage.isNullOrBlank()) {
            item {
                Surface(
                    onClick = onNavigateToAdmin,
                    shape = RoundedCornerShape(18.dp),
                    color = AlertCrimson.copy(alpha = 0.14f),
                    border = BorderStroke(1.2.dp, AlertCrimson.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_admin_db_error_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Storage,
                            contentDescription = null,
                            tint = WarningAmber,
                            modifier = Modifier.size(28.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "جداول دیتابیس Supabase هنوز ساخته نشده است",
                                style = MaterialTheme.typography.titleSmall,
                                color = WarningAmber,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "برای ثبت فصل، تیم و مسابقه وارد پنل مدیریت شوید و دکمه دیتابیس (کپی SQL) را بزنید.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary
                            )
                        }
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = null, tint = WarningAmber)
                    }
                }
            }
        }

        // Admin Pending Team Registrations Alert Banner
        if (isAdmin && pendingTeamsCount > 0) {
            item {
                Surface(
                    onClick = onNavigateToAdmin,
                    shape = RoundedCornerShape(18.dp),
                    color = ChampionGold.copy(alpha = 0.14f),
                    border = BorderStroke(1.2.dp, ChampionGold.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_admin_pending_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MarkEmailUnread,
                            contentDescription = null,
                            tint = ChampionGold,
                            modifier = Modifier.size(28.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${pendingTeamsCount.toFa()} درخواست ثبت تیم جدید دریافت شده است",
                                style = MaterialTheme.typography.titleSmall,
                                color = ChampionGold,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "برای بررسی لیست بازیکنان و تأیید یا رد تیم‌ها وارد پنل ادمین شوید.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary
                            )
                        }
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = null, tint = ChampionGold)
                    }
                }
            }
        }

        // Manager Team Registration Callout Card when user hasn't registered any club yet
        if (!isAdmin && myTeams.isEmpty()) {
            item {
                Surface(
                    onClick = onOpenRegisterTeam,
                    shape = RoundedCornerShape(18.dp),
                    color = PitchEmerald.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, PitchEmerald.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_manager_register_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddBusiness,
                            contentDescription = null,
                            tint = PitchEmerald,
                            modifier = Modifier.size(28.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ثبت‌نام تیم جدید در سوپرلیگ",
                                style = MaterialTheme.typography.titleSmall,
                                color = PitchEmerald,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "اطلاعات باشگاه خود را ثبت کنید تا مستقیماً در پایگاه داده Supabase برای تأیید ادمین ارسال شود.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary
                            )
                        }
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = null, tint = PitchEmerald)
                    }
                }
            }
        }

        // Live Competition Stats Strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(
                    label = "تیم‌های تأیید شده",
                    value = activeApprovedCount.toFa(),
                    accent = TmRoyalBlue,
                    icon = Icons.Rounded.Shield,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "مسابقات فصل",
                    value = activeMatches.size.toFa(),
                    accent = InfinityViolet,
                    icon = Icons.Rounded.SportsSoccer,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "کل فصل‌ها",
                    value = seasons.size.toFa(),
                    accent = ChampionGold,
                    icon = Icons.Rounded.EmojiEvents,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Quick Persian Navigation Shortcuts
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(title = "دسترسی سریع", subtitle = "بخش‌های اصلی سوپرلیگ")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        QuickShortcutChip("جدول رده‌بندی", Icons.Rounded.Leaderboard, ChampionGold, onNavigateToStandings, "shortcut_standings")
                    }
                    item {
                        QuickShortcutChip("برنامه مسابقات", Icons.Rounded.CalendarMonth, InfinityCyan, onNavigateToMatches, "shortcut_matches")
                    }
                    item {
                        QuickShortcutChip("تیم‌های من (${myTeams.size.toFa()})", Icons.Rounded.Groups, PitchEmerald, onNavigateToTeams, "shortcut_teams")
                    }
                    item {
                        QuickShortcutChip("ثبت‌نام تیم", Icons.Rounded.AddBusiness, TmRoyalBlue, onOpenRegisterTeam, "shortcut_register")
                    }
                    if (isAdmin) {
                        item {
                            QuickShortcutChip("پنل مدیریت", Icons.Rounded.AdminPanelSettings, InfinityViolet, onNavigateToAdmin, "shortcut_admin")
                        }
                    }
                }
            }
        }

        // Upcoming Matches Section
        item {
            SectionHeader(
                title = "مسابقات پیش رو",
                subtitle = activeSeason?.name ?: "سوپرلیگ",
                actionText = "همه بازی‌ها",
                onActionClick = onNavigateToMatches
            )
        }

        if (upcomingMatches.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Rounded.SportsSoccer,
                    title = "مسابقه‌ای برنامه‌ریزی نشده است",
                    message = "پس از قرعه‌کشی و انتشار برنامه توسط مدیر مسابقات، بازی‌های پیش رو در این بخش نمایش داده می‌شوند."
                )
            }
        } else {
            items(upcomingMatches, key = { it.id }) { match ->
                MatchCompactCard(match = match, onClick = onNavigateToMatches)
            }
        }

        // Latest News & Announcements
        item {
            SectionHeader(
                title = "آخرین اخبار و اطلاعیه‌ها",
                subtitle = "اطلاعیه‌های رسمی مدیریت مسابقات",
                actionText = "مشاهده همه",
                onActionClick = onNavigateToNews
            )
        }

        if (latestAnnouncements.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Rounded.Campaign,
                    title = "اطلاعیه‌ای منتشر نشده است",
                    message = "اخبار رسمی، قوانین مسابقات و زمان‌بندی‌ها از طریق این بخش به اطلاع مدیران تیم‌ها می‌رسد.",
                    actionLabel = if (isAdmin) "انتشار اولین اطلاعیه" else null,
                    onActionClick = if (isAdmin) onNavigateToAdmin else null
                )
            }
        } else {
            items(latestAnnouncements, key = { it.id }) { ann ->
                AnnouncementPreviewCard(announcement = ann, onClick = { onAnnouncementClick(ann) })
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    accent: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = CosmicSurface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickShortcutChip(
    label: String,
    icon: ImageVector,
    color: Color,
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f)),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary
            )
        }
    }
}

@Composable
fun MatchCompactCard(
    match: Match,
    onClick: () -> Unit
) {
    CosmicCard(
        onClick = onClick,
        accentBorder = matchStatusColor(match.statusEnum).copy(alpha = 0.45f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "هفته ${match.matchweek.toFa()} • ${match.scheduledDateText.toPersianDigits()} ساعت ${match.scheduledTimeText.toPersianDigits()}",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
            StatusBadge(
                text = match.statusEnum.labelFa,
                color = matchStatusColor(match.statusEnum)
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TeamCrest(match.homeTeamTag, "#1D6BFF", null, size = 38.dp)
                Text(
                    text = match.homeTeamName,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = CosmicNavy,
                border = BorderStroke(1.dp, CosmicBorder)
            ) {
                Text(
                    text = if (match.statusEnum == MatchStatus.COMPLETED || match.statusEnum == MatchStatus.LIVE) {
                        "${match.homeScore.toFa()}  -  ${match.awayScore.toFa()}"
                    } else {
                        "VS"
                    },
                    fontFamily = if (match.statusEnum == MatchStatus.SCHEDULED) RajdhaniFontFamily else VazirmatnFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = if (match.statusEnum == MatchStatus.COMPLETED) ChampionGold else InfinityCyan,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TeamCrest(match.awayTeamTag, "#8B5CF6", null, size = 38.dp)
                Text(
                    text = match.awayTeamName,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun AnnouncementPreviewCard(
    announcement: Announcement,
    onClick: () -> Unit
) {
    val coverBitmap = remember(announcement.imageBase64) {
        ImageUtils.decodeBase64ToImageBitmap(announcement.imageBase64)
    }
    CosmicCard(
        onClick = onClick,
        accentBorder = if (announcement.pinned) ChampionGold.copy(alpha = 0.6f) else CosmicBorder
    ) {
        if (coverBitmap != null) {
            Image(
                bitmap = coverBitmap,
                contentDescription = announcement.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
            Spacer(Modifier.height(10.dp))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                StatusBadge(
                    text = announcement.categoryEnum.labelFa,
                    color = if (announcement.categoryEnum == AnnouncementCategory.URGENT) AlertCrimson else InfinityViolet
                )
                if (announcement.pinned) {
                    StatusBadge(text = "مهم", color = ChampionGold, icon = Icons.Rounded.PushPin)
                }
            }
            Text(
                text = formatTimestampFa(announcement.createdAt),
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = announcement.title,
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = announcement.description,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
