package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import coil.compose.SubcomposeAsyncImage
import com.example.R
import com.example.data.*
import com.example.ui.components.*
import com.example.ui.theme.*

@Composable
fun HomeScreen(
    platformHomeConfig: PlatformHomeConfig,
    activeSeason: Season?,
    seasons: List<Season>,
    approvedTeams: List<Team>,
    myTeams: List<Team>,
    matches: List<Match>,
    announcements: List<Announcement>,
    isAdmin: Boolean,
    pendingTeamsCount: Int = 0,
    databaseErrorMessage: String? = null,
    onSelectEvent: (Season) -> Unit,
    onNavigateToStandings: () -> Unit,
    onNavigateToMatches: () -> Unit,
    onNavigateToTeams: () -> Unit,
    onNavigateToNews: () -> Unit,
    onNavigateToAdmin: () -> Unit,
    onOpenRegisterTeam: () -> Unit,
    onAnnouncementClick: (Announcement) -> Unit
) {
    val featuredEvent = remember(seasons, platformHomeConfig, activeSeason) {
        seasons.firstOrNull { it.id == platformHomeConfig.featuredEventId }
            ?: seasons.firstOrNull { it.featuredOnHome }
            ?: activeSeason
            ?: seasons.firstOrNull()
    }

    val activeAndOpenEvents = remember(seasons) {
        seasons.filter {
            it.statusEnum == SeasonStatus.REGISTRATION_OPEN || it.statusEnum == SeasonStatus.ACTIVE
        }
    }
    val upcomingAndArchivedEvents = remember(seasons) {
        seasons.filter {
            it.statusEnum == SeasonStatus.UPCOMING ||
                it.statusEnum == SeasonStatus.COMPLETED ||
                it.statusEnum == SeasonStatus.ARCHIVED
        }
    }

    val upcomingMatches = remember(matches, featuredEvent) {
        val pool = if (featuredEvent != null) {
            val forFeatured = matches.filter { it.seasonId == featuredEvent.id }
            if (forFeatured.isNotEmpty()) forFeatured else matches
        } else matches
        pool.filter { it.statusEnum == MatchStatus.SCHEDULED || it.statusEnum == MatchStatus.LIVE }.take(4)
    }

    val latestAnnouncements = remember(announcements) { announcements.take(3) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicVoid)
    ) {
        val isWideScreen = maxWidth >= 720.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(max = 880.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Official TMPROCLUBS Masthead + Optional Admin-Uploaded Hero Banner Image
            item {
                PlatformMasthead(
                    config = platformHomeConfig,
                    isAdmin = isAdmin,
                    onOpenAdmin = onNavigateToAdmin
                )
            }

            // Optional Admin-Controlled Notice Strip
            if (!platformHomeConfig.bannerNotice.isNullOrBlank()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = TmRoyalBlue.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, TmRoyalBlue.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Campaign,
                                contentDescription = null,
                                tint = InfinityCyan,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = platformHomeConfig.bannerNotice.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary
                            )
                        }
                    }
                }
            }

            // Admin-Only System & Pending Alerts
            if (isAdmin && !databaseErrorMessage.isNullOrBlank()) {
                item {
                    Surface(
                        onClick = onNavigateToAdmin,
                        shape = RoundedCornerShape(16.dp),
                        color = AlertCrimson.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, AlertCrimson.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_admin_db_error_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Storage,
                                contentDescription = null,
                                tint = WarningAmber,
                                modifier = Modifier.size(26.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "نیاز به تکمیل جداول یا فضای تصاویر در Supabase",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = WarningAmber,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "برای بررسی سلامت جداول و کپی اسکریپت SQL وارد پنل مدیریت شوید.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary
                                )
                            }
                            Icon(Icons.Rounded.ChevronLeft, contentDescription = null, tint = WarningAmber)
                        }
                    }
                }
            }

            if (isAdmin && pendingTeamsCount > 0) {
                item {
                    Surface(
                        onClick = onNavigateToAdmin,
                        shape = RoundedCornerShape(16.dp),
                        color = ChampionGold.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, ChampionGold.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_admin_pending_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MarkEmailUnread,
                                contentDescription = null,
                                tint = ChampionGold,
                                modifier = Modifier.size(26.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${pendingTeamsCount.toFa()} درخواست ثبت تیم جدید در انتظار بررسی",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ChampionGold,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "برای بررسی لیست بازیکنان و تأیید یا رد تیم‌ها وارد پنل مدیریت شوید.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary
                                )
                            }
                            Icon(Icons.Rounded.ChevronLeft, contentDescription = null, tint = ChampionGold)
                        }
                    }
                }
            }

            // Featured Event Spotlight
            item {
                AnimatedVisibility(
                    visible = true,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    if (featuredEvent != null) {
                        FeaturedEventSpotlightCard(
                            event = featuredEvent,
                            registeredTeamsCount = approvedTeams.count { it.seasonId == featuredEvent.id },
                            onOpenEvent = { onSelectEvent(featuredEvent) },
                            onRegisterTeam = onOpenRegisterTeam
                        )
                    } else {
                        NoEventsSpotlightCard(
                            isAdmin = isAdmin,
                            onNavigateToAdmin = onNavigateToAdmin,
                            onNavigateToNews = onNavigateToNews
                        )
                    }
                }
            }

            // Platform Live Stats Strip
            if (platformHomeConfig.showStatsStrip) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricTile(
                            label = "رویدادهای فعال",
                            value = activeAndOpenEvents.size.toFa(),
                            accent = PitchEmerald,
                            icon = Icons.Rounded.EmojiEvents,
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "باشگاه‌های تأییدشده",
                            value = approvedTeams.size.toFa(),
                            accent = TmRoyalBlue,
                            icon = Icons.Rounded.Shield,
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "کل مسابقات",
                            value = matches.size.toFa(),
                            accent = InfinityCyan,
                            icon = Icons.Rounded.SportsSoccer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Quick Platform Shortcuts
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = "دسترسی سریع پلتفرم",
                        subtitle = "بخش‌های اصلی TMPROCLUBS"
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        item {
                            QuickShortcutChip(
                                label = "رویدادها و جدول",
                                icon = Icons.Rounded.Leaderboard,
                                color = ChampionGold,
                                onClick = onNavigateToStandings,
                                tag = "shortcut_standings"
                            )
                        }
                        item {
                            QuickShortcutChip(
                                label = "برنامه مسابقات",
                                icon = Icons.Rounded.CalendarMonth,
                                color = InfinityCyan,
                                onClick = onNavigateToMatches,
                                tag = "shortcut_matches"
                            )
                        }
                        item {
                            QuickShortcutChip(
                                label = "تیم‌ها و باشگاه‌ها",
                                icon = Icons.Rounded.Groups,
                                color = PitchEmerald,
                                onClick = onNavigateToTeams,
                                tag = "shortcut_teams"
                            )
                        }
                        if (seasons.any { it.isRegistrationAvailable }) {
                            item {
                                QuickShortcutChip(
                                    label = "ثبت‌نام تیم",
                                    icon = Icons.Rounded.AddBusiness,
                                    color = TmRoyalBlue,
                                    onClick = onOpenRegisterTeam,
                                    tag = "shortcut_register"
                                )
                            }
                        }
                        if (isAdmin) {
                            item {
                                QuickShortcutChip(
                                    label = "پنل مدیریت",
                                    icon = Icons.Rounded.AdminPanelSettings,
                                    color = ChampionGold,
                                    onClick = onNavigateToAdmin,
                                    tag = "shortcut_admin"
                                )
                            }
                        }
                    }
                }
            }

            // Active & Open Registration Events Section
            if (platformHomeConfig.showActiveEventsSection) {
                item {
                    SectionHeader(
                        title = "رویدادهای فعال و در حال ثبت‌نام",
                        subtitle = "رقابت‌های جاری در پلتفرم TMPROCLUBS",
                        actionText = if (seasons.isNotEmpty()) "همه رویدادها" else null,
                        onActionClick = if (seasons.isNotEmpty()) onNavigateToStandings else null
                    )
                }

                if (activeAndOpenEvents.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.EmojiEvents,
                            title = "در حال حاضر رویداد فعالی باز نیست",
                            message = if (isAdmin) {
                                "از بخش پنل مدیریت می‌توانید لیگ، جام حذفی، تورنمنت یا رویداد ثبت‌نام جدید ایجاد کنید."
                            } else {
                                "به محض انتشار رقابت جدید توسط مدیریت TMPROCLUBS، جزئیات آن در اینجا نمایش داده می‌شود."
                            },
                            actionLabel = if (isAdmin) "ساخت رویداد در پنل مدیریت" else null,
                            onActionClick = if (isAdmin) onNavigateToAdmin else null
                        )
                    }
                } else if (isWideScreen) {
                    items(activeAndOpenEvents.chunked(2)) { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            pair.forEach { ev ->
                                EventPlatformCard(
                                    event = ev,
                                    approvedTeamCount = approvedTeams.count { it.seasonId == ev.id },
                                    onClick = { onSelectEvent(ev) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                } else {
                    items(activeAndOpenEvents, key = { it.id }) { ev ->
                        EventPlatformCard(
                            event = ev,
                            approvedTeamCount = approvedTeams.count { it.seasonId == ev.id },
                            onClick = { onSelectEvent(ev) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Upcoming & Archived Events
            if (platformHomeConfig.showUpcomingEventsSection && upcomingAndArchivedEvents.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = "رویدادهای پیش‌رو و آرشیو",
                        subtitle = "رقابت‌های برنامه‌ریزی‌شده و ادوار گذشته",
                        actionText = "آرشیو کامل",
                        onActionClick = onNavigateToStandings
                    )
                }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(upcomingAndArchivedEvents, key = { it.id }) { ev ->
                            EventPlatformCard(
                                event = ev,
                                approvedTeamCount = approvedTeams.count { it.seasonId == ev.id },
                                onClick = { onSelectEvent(ev) },
                                modifier = Modifier.width(290.dp)
                            )
                        }
                    }
                }
            }

            // Upcoming Matches Section
            if (platformHomeConfig.showUpcomingMatches) {
                item {
                    SectionHeader(
                        title = "مسابقات پیش رو",
                        subtitle = featuredEvent?.name ?: "برنامه رسمی مسابقات",
                        actionText = "همه بازی‌ها",
                        onActionClick = onNavigateToMatches
                    )
                }

                if (upcomingMatches.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.SportsSoccer,
                            title = "مسابقه‌ای برنامه‌ریزی نشده است",
                            message = "پس از قرعه‌کشی و انتشار برنامه توسط مدیر مسابقات، بازی‌های پیش رو در این بخش قرار می‌گیرند."
                        )
                    }
                } else {
                    items(upcomingMatches, key = { it.id }) { match ->
                        MatchCompactCard(match = match, onClick = onNavigateToMatches)
                    }
                }
            }

            // Latest News & Announcements Section
            if (platformHomeConfig.showNewsSection) {
                item {
                    SectionHeader(
                        title = "آخرین اخبار و اطلاعیه‌ها",
                        subtitle = "اطلاعیه‌های رسمی مدیریت TMPROCLUBS",
                        actionText = "مشاهده همه",
                        onActionClick = onNavigateToNews
                    )
                }

                if (latestAnnouncements.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.Campaign,
                            title = "اطلاعیه‌ای منتشر نشده است",
                            message = "اخبار رسمی، قوانین مسابقات و زمان‌بندی‌ها از این بخش اطلاع‌رسانی می‌شوند.",
                            actionLabel = if (isAdmin) "انتشار اطلاعیه جدید" else null,
                            onActionClick = if (isAdmin) onNavigateToAdmin else null
                        )
                    }
                } else {
                    items(latestAnnouncements, key = { it.id }) { ann ->
                        AnnouncementPreviewCard(announcement = ann, onClick = { onAnnouncementClick(ann) })
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun PlatformMasthead(
    config: PlatformHomeConfig,
    isAdmin: Boolean,
    onOpenAdmin: () -> Unit
) {
    val bannerBitmap = remember(config.heroImageBase64) {
        ImageUtils.decodeBase64ToImageBitmap(config.heroImageBase64)
    }
    val hasBanner = !config.heroImageUrl.isNullOrBlank() || bannerBitmap != null

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CosmicSurface,
        border = BorderStroke(1.dp, CosmicBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (hasBanner) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(175.dp)
                ) {
                    if (!config.heroImageUrl.isNullOrBlank()) {
                        SubcomposeAsyncImage(
                            model = config.heroImageUrl,
                            contentDescription = config.heroTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                            error = {
                                if (bannerBitmap != null) {
                                    Image(
                                        bitmap = bannerBitmap,
                                        contentDescription = config.heroTitle,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        )
                    } else if (bannerBitmap != null) {
                        Image(
                            bitmap = bannerBitmap,
                            contentDescription = config.heroTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Black.copy(alpha = 0.15f),
                                        CosmicSurface.copy(alpha = 0.92f)
                                    )
                                )
                            )
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Image(
                    painter = painterResource(R.drawable.tm_brand_logo),
                    contentDescription = "لوگوی رسمی TMPROCLUBS",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = config.heroTitle.ifBlank { "پلتفرم رسمی TMPROCLUBS" },
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = config.heroSubtitle.ifBlank {
                            "مرکز رسمی مدیریت لیگ‌ها، جام‌ها و رقابت‌های پروکلابز"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (isAdmin) {
                    IconButton(
                        onClick = onOpenAdmin,
                        modifier = Modifier.testTag("home_masthead_admin_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "تنظیمات صفحه اصلی و رویدادها",
                            tint = ChampionGold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FeaturedEventSpotlightCard(
    event: Season,
    registeredTeamsCount: Int,
    onOpenEvent: () -> Unit,
    onRegisterTeam: () -> Unit
) {
    val typeColor = eventTypeColor(event.eventTypeEnum)
    val statusColor = seasonStatusColor(event.statusEnum)

    Surface(
        onClick = onOpenEvent,
        shape = RoundedCornerShape(22.dp),
        color = CosmicSurface,
        border = BorderStroke(1.dp, CosmicBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_featured_event_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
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
                                colorStops = arrayOf(
                                    0.0f to Color.Black.copy(alpha = 0.25f),
                                    0.55f to Color.Black.copy(alpha = 0.35f),
                                    1.0f to CosmicSurface
                                )
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp)
                        .align(Alignment.TopCenter),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusBadge(
                        text = event.displayTypeLabel,
                        color = typeColor,
                        icon = eventTypeIcon(event.eventTypeEnum)
                    )
                    StatusBadge(
                        text = event.statusEnum.labelFa,
                        color = statusColor
                    )
                }
            }

            Column(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = event.name,
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (event.code.isNotBlank()) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = event.code.uppercase(),
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = InfinityCyan
                        )
                    }
                }

                if (!event.description.isNullOrBlank()) {
                    Text(
                        text = event.description.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Event spec pills
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        SpecPill(
                            icon = Icons.Rounded.Groups,
                            text = "${registeredTeamsCount.toFa()} / ${event.maxTeams.toFa()} تیم"
                        )
                    }
                    item {
                        SpecPill(
                            icon = Icons.Rounded.Gamepad,
                            text = event.platformEnum.labelFa
                        )
                    }
                    if (!event.formatLabel.isNullOrBlank()) {
                        item {
                            SpecPill(
                                icon = Icons.Rounded.EmojiEvents,
                                text = event.formatLabel.orEmpty()
                            )
                        }
                    }
                    item {
                        SpecPill(
                            icon = Icons.Rounded.DateRange,
                            text = "${event.registrationStart.toPersianDigits()} تا ${event.registrationEnd.toPersianDigits()}"
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (event.isRegistrationAvailable) {
                        Button(
                            onClick = onRegisterTeam,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PitchEmerald,
                                contentColor = Color.Black
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("home_register_team_button")
                        ) {
                            Icon(Icons.Rounded.AddCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("ثبت‌نام تیم", fontWeight = FontWeight.Bold)
                        }
                    }
                    OutlinedButton(
                        onClick = onOpenEvent,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, TmRoyalBlue.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("home_view_standings_button")
                    ) {
                        Icon(Icons.Rounded.OpenInNew, contentDescription = null, tint = InfinityCyan, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("مشاهده رویداد", color = InfinityCyan)
                    }
                }
            }
        }
    }
}

@Composable
private fun NoEventsSpotlightCard(
    isAdmin: Boolean,
    onNavigateToAdmin: () -> Unit,
    onNavigateToNews: () -> Unit
) {
    CosmicCard(accentBorder = CosmicBorder) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatusBadge(
                text = "TMPROCLUBS PLATFORM",
                color = InfinityCyan,
                icon = Icons.Rounded.EmojiEvents
            )
            Text(
                text = "به پلتفرم رسمی TMPROCLUBS خوش آمدید",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )
            Text(
                text = if (isAdmin) {
                    "هنوز رویدادی تعریف نشده است. از پنل مدیریت می‌توانید اولین لیگ، جام حذفی، لیگ ملت‌ها یا رویداد ثبت‌نام را همراه با تصویر کاور بسازید."
                } else {
                    "به‌محض انتشار مسابقات جدید توسط مدیریت پلتفرم، لیست رویدادها و امکان ثبت‌نام باشگاه‌ها در این صفحه نمایش داده می‌شود."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
                        Text("ساخت رویداد در پنل ادمین")
                    }
                } else {
                    OutlinedButton(
                        onClick = onNavigateToNews,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Newspaper, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("مشاهده اطلاعیه‌ها")
                    }
                }
            }
        }
    }
}

@Composable
fun EventPlatformCard(
    event: Season,
    approvedTeamCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = CosmicSurface,
        border = BorderStroke(1.dp, CosmicBorder),
        modifier = modifier.testTag("event_card_${event.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(145.dp)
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
                                listOf(
                                    Color.Transparent,
                                    CosmicSurface.copy(alpha = 0.88f)
                                )
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp)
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
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (!event.description.isNullOrBlank()) {
                    Text(
                        text = event.description.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${approvedTeamCount.toFa()} / ${event.maxTeams.toFa()} تیم • ${event.platformEnum.shortLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    Text(
                        text = if (event.isRegistrationAvailable) "ثبت‌نام باز" else (event.formatLabel ?: event.code),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (event.isRegistrationAvailable) PitchEmerald else InfinityCyan,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun SpecPill(icon: ImageVector, text: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = CosmicNavy,
        border = BorderStroke(1.dp, CosmicBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = InfinityCyan, modifier = Modifier.size(14.dp))
            Text(text = text, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }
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
        border = BorderStroke(1.dp, CosmicBorder)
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
        shape = RoundedCornerShape(12.dp),
        color = CosmicSurface,
        border = BorderStroke(1.dp, color.copy(alpha = 0.4f)),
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
        accentBorder = CosmicBorder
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
                TeamCrest(match.homeTeamTag, "#2563EB", null, size = 38.dp)
                Text(
                    text = match.homeTeamName,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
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
                TeamCrest(match.awayTeamTag, "#6366F1", null, size = 38.dp)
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
        accentBorder = if (announcement.pinned) ChampionGold.copy(alpha = 0.55f) else CosmicBorder
    ) {
        if (coverBitmap != null) {
            Image(
                bitmap = coverBitmap,
                contentDescription = announcement.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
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
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
    }
}
