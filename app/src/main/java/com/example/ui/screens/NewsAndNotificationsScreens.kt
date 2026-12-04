package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.*
import com.example.ui.components.*
import com.example.ui.theme.*

@Composable
fun NewsScreen(
    announcements: List<Announcement>,
    isAdmin: Boolean,
    onOpenAdminNews: () -> Unit,
    onSelectAnnouncement: (Announcement) -> Unit
) {
    var selectedCategory by remember { mutableStateOf<AnnouncementCategory?>(null) }

    val filtered = remember(announcements, selectedCategory) {
        if (selectedCategory == null) announcements
        else announcements.filter { it.categoryEnum == selectedCategory }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicVoid)
    ) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text("همه اخبار") }
                )
            }
            items(AnnouncementCategory.entries) { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat.labelFa) }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (filtered.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Rounded.Newspaper,
                        title = "خبری در این دسته‌بندی وجود ندارد",
                        message = "اخبار رسمی و اطلاعیه‌های پلتفرم TMPROCLUBS توسط مدیریت مسابقات منتشر می‌شوند.",
                        actionLabel = if (isAdmin) "انتشار اطلاعیه جدید" else null,
                        onActionClick = if (isAdmin) onOpenAdminNews else null
                    )
                }
            } else {
                items(filtered, key = { it.id }) { ann ->
                    AnnouncementPreviewCard(
                        announcement = ann,
                        onClick = { onSelectAnnouncement(ann) }
                    )
                }
            }
            item { Spacer(Modifier.height(20.dp)) }
        }
    }
}

@Composable
fun AnnouncementDetailDialog(
    announcement: Announcement,
    onDismiss: () -> Unit
) {
    val cover = remember(announcement.imageBase64) {
        ImageUtils.decodeBase64ToImageBitmap(announcement.imageBase64)
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.84f),
            shape = RoundedCornerShape(24.dp),
            color = CosmicNavy,
            border = BorderStroke(1.dp, CosmicBorder)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusBadge(
                        text = announcement.categoryEnum.labelFa,
                        color = if (announcement.categoryEnum == AnnouncementCategory.URGENT) AlertCrimson else InfinityViolet
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "بستن")
                    }
                }
                HorizontalDivider(color = CosmicBorder)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (cover != null) {
                        Image(
                            bitmap = cover,
                            contentDescription = announcement.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp)
                                .clip(RoundedCornerShape(16.dp))
                        )
                    }
                    Text(
                        text = announcement.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary
                    )
                    Text(
                        text = "منتشر شده توسط ${announcement.authorName} • ${formatTimestampFa(announcement.createdAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                    HorizontalDivider(color = CosmicBorder.copy(alpha = 0.5f))
                    Text(
                        text = announcement.description,
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
fun NotificationsScreen(
    notifications: List<NotificationItem>,
    onMarkSeen: (String) -> Unit,
    onMarkAllSeen: () -> Unit,
    onBack: () -> Unit
) {
    val unreadCount = remember(notifications) { notifications.count { !it.seen } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicVoid)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CosmicNavy)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("notifications_back_button")) {
                    Icon(Icons.Rounded.ArrowForward, contentDescription = "بازگشت")
                }
                Column {
                    Text("اعلان‌های من", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    Text(
                        text = if (unreadCount > 0) "${unreadCount.toFa()} اعلان خوانده‌نشده" else "همه اعلان‌ها خوانده شده‌اند",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
            if (unreadCount > 0) {
                TextButton(
                    onClick = onMarkAllSeen,
                    modifier = Modifier.testTag("mark_all_read_button")
                ) {
                    Text("خواندن همه", color = InfinityCyan)
                }
            }
        }
        HorizontalDivider(color = CosmicBorder)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (notifications.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Rounded.NotificationsNone,
                        title = "اعلانی دریافت نشده است",
                        message = "نتیجه بررسی ثبت‌نام تیم، زمان‌بندی مسابقات، تغییرات ساعت بازی، نتایج تأییدشده و اطلاعیه‌های مهم در اینجا نمایش داده می‌شوند."
                    )
                }
            } else {
                items(notifications, key = { it.id }) { notif ->
                    val (icon, color) = notificationStyle(notif.typeEnum)
                    CosmicCard(
                        onClick = { if (!notif.seen) onMarkSeen(notif.id) },
                        accentBorder = if (!notif.seen) color.copy(alpha = 0.75f) else CosmicBorder.copy(alpha = 0.4f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(color.copy(alpha = 0.16f))
                                    .border(1.dp, color.copy(alpha = 0.5f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = notif.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = TextPrimary,
                                        fontWeight = if (!notif.seen) FontWeight.Bold else FontWeight.Medium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (!notif.seen) {
                                        Box(
                                            modifier = Modifier
                                                .size(9.dp)
                                                .clip(CircleShape)
                                                .background(InfinityCyan)
                                        )
                                    }
                                }
                                Text(
                                    text = notif.body,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(notif.typeEnum.labelFa, style = MaterialTheme.typography.labelSmall, color = color)
                                    Text(formatTimestampFa(notif.createdAt), style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun notificationStyle(type: NotificationType): Pair<ImageVector, Color> = when (type) {
    NotificationType.NEW_TEAM_REGISTRATION -> Icons.Rounded.AddBusiness to ChampionGold
    NotificationType.REGISTRATION_APPROVED -> Icons.Rounded.Verified to PitchEmerald
    NotificationType.REGISTRATION_REJECTED -> Icons.Rounded.Cancel to AlertCrimson
    NotificationType.CORRECTION_REQUIRED -> Icons.Rounded.EditNote to WarningAmber
    NotificationType.MATCH_SCHEDULED -> Icons.Rounded.CalendarMonth to TmRoyalBlue
    NotificationType.MATCH_TIME_CHANGED -> Icons.Rounded.Schedule to InfinityCyan
    NotificationType.RESULT_CONFIRMED -> Icons.Rounded.EmojiEvents to ChampionGold
    NotificationType.ANNOUNCEMENT -> Icons.Rounded.Campaign to InfinityViolet
    NotificationType.JOIN_REQUEST -> Icons.Rounded.PersonAdd to PitchEmerald
    NotificationType.CONTRACT_OFFER -> Icons.Rounded.Description to ChampionGold
    NotificationType.TEAM_MESSAGE -> Icons.Rounded.Forum to InfinityCyan
}
