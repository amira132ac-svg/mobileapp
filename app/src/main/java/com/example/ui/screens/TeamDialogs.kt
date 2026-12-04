package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.*
import com.example.ui.components.*
import com.example.ui.theme.*

@Composable
fun TeamRegistrationDialog(
    openSeasons: List<Season>,
    editingTeam: Team?,
    isBusy: Boolean,
    isAdmin: Boolean = false,
    onOpenAdmin: () -> Unit = {},
    onDismiss: () -> Unit,
    onSubmitNew: (
        seasonId: String,
        name: String,
        shortTag: String,
        platform: PlatformType,
        accentHex: String,
        clubBio: String?,
        logoBase64: String?
    ) -> Unit,
    onSubmitEdit: (
        team: Team,
        name: String,
        shortTag: String,
        platform: PlatformType,
        accentHex: String,
        clubBio: String?,
        logoBase64: String?,
        resubmit: Boolean
    ) -> Unit
) {
    val context = LocalContext.current
    var selectedSeasonId by remember(openSeasons, editingTeam) {
        mutableStateOf(editingTeam?.seasonId ?: openSeasons.firstOrNull()?.id.orEmpty())
    }
    var name by remember(editingTeam) { mutableStateOf(editingTeam?.name.orEmpty()) }
    var shortTag by remember(editingTeam) { mutableStateOf(editingTeam?.shortTag.orEmpty()) }
    var platform by remember(editingTeam) { mutableStateOf(editingTeam?.platformEnum ?: PlatformType.CROSSPLAY) }
    var accentHex by remember(editingTeam) { mutableStateOf(editingTeam?.accentColorHex ?: TEAM_ACCENT_PRESETS.first()) }
    var clubBio by remember(editingTeam) { mutableStateOf(editingTeam?.cleanClubBio.orEmpty()) }
    var logoBase64 by remember(editingTeam) { mutableStateOf(editingTeam?.logoBase64) }
    var resubmit by remember(editingTeam) { mutableStateOf(editingTeam?.statusEnum == TeamStatus.NEEDS_CORRECTION) }
    var localError by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val encoded = ImageUtils.compressUriToBase64(context, uri, maxDimension = 256, maxBase64Length = 140_000)
            if (encoded != null) {
                logoBase64 = encoded
                localError = null
            } else {
                localError = "خطا در پردازش تصویر لوگو. لطفاً تصویر دیگری انتخاب کنید."
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.88f),
            shape = RoundedCornerShape(24.dp),
            color = CosmicNavy,
            border = BorderStroke(1.dp, CosmicBorder)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (editingTeam == null) "ثبت‌نام تیم جدید" else "ویرایش اطلاعات تیم",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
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
                    if (editingTeam == null && openSeasons.isEmpty()) {
                        ErrorBanner("در حال حاضر هیچ رویدادی با ثبت‌نام باز وجود ندارد. مدیر مسابقات باید ابتدا رویداد را ایجاد یا امکان ثبت‌نام آن را فعال کند.")
                        if (isAdmin) {
                            OutlinedButton(
                                onClick = {
                                    onDismiss()
                                    onOpenAdmin()
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("باز کردن پنل مدیریت برای ایجاد/باز کردن رویداد")
                            }
                        }
                    } else if (editingTeam == null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = TmRoyalBlue.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, InfinityCyan.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Rounded.CloudUpload, contentDescription = null, tint = InfinityCyan, modifier = Modifier.size(20.dp))
                                Text(
                                    text = "اطلاعات تیم پس از ثبت در Supabase ذخیره شده و بلافاصله برای بررسی و تأیید به دست ادمین می‌رسد.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary
                                )
                            }
                        }
                    }

                    if (editingTeam == null && openSeasons.isNotEmpty()) {
                        Text("انتخاب رویداد / رقابت", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(openSeasons, key = { it.id }) { s ->
                                FilterChip(
                                    selected = selectedSeasonId == s.id,
                                    onClick = { selectedSeasonId = s.id },
                                    label = { Text(s.name) }
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        TeamCrest(
                            shortTag = shortTag.ifBlank { "TM" },
                            accentColorHex = accentHex,
                            logoBase64 = logoBase64,
                            size = 64.dp
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("pick_team_logo_button")
                            ) {
                                Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (logoBase64 == null) "انتخاب لوگوی باشگاه" else "تغییر لوگو")
                            }
                            if (logoBase64 != null) {
                                TextButton(onClick = { logoBase64 = null }) {
                                    Text("حذف لوگو", color = AlertCrimson)
                                }
                            }
                        }
                    }

                    Text("رنگ اختصاصی باشگاه", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TEAM_ACCENT_PRESETS.forEach { hex ->
                            val selected = accentHex == hex
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(parseHexColor(hex))
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) Color.White else CosmicBorder,
                                        shape = CircleShape
                                    )
                                    .clickable { accentHex = hex }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = name,
                        onValueChange = { if (it.length <= 50) name = it },
                        label = { Text("نام رسمی تیم *") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("team_name_input")
                    )

                    OutlinedTextField(
                        value = shortTag,
                        onValueChange = { if (it.length <= 5) shortTag = it.uppercase() },
                        label = { Text("کد اختصاری (۲ تا ۵ حرف، مثلاً TMP) *") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("team_tag_input")
                    )

                    Text("پلتفرم بازی", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(PlatformType.entries) { p ->
                            FilterChip(
                                selected = platform == p,
                                onClick = { platform = p },
                                label = { Text(p.labelFa) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = clubBio,
                        onValueChange = { if (it.length <= 300) clubBio = it },
                        label = { Text("معرفی کوتاه باشگاه (اختیاری)") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (editingTeam?.statusEnum == TeamStatus.NEEDS_CORRECTION) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Checkbox(checked = resubmit, onCheckedChange = { resubmit = it })
                            Text(
                                text = "ارسال مجدد تیم برای بررسی مدیر مسابقات",
                                style = MaterialTheme.typography.bodyMedium,
                                color = InfinityCyan
                            )
                        }
                    }

                    if (localError != null) {
                        ErrorBanner(localError!!)
                    }
                }

                HorizontalDivider(color = CosmicBorder)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("انصراف")
                    }
                    Button(
                        onClick = {
                            val cleanName = name.trim()
                            val cleanTag = shortTag.trim().uppercase()
                            when {
                                editingTeam == null && selectedSeasonId.isBlank() ->
                                    localError = "هیچ فصل فعالی برای ثبت‌نام انتخاب نشده است."
                                cleanName.length < 2 ->
                                    localError = "نام تیم باید حداقل ۲ کاراکتر باشد."
                                cleanTag.length < 2 ->
                                    localError = "کد اختصاری تیم باید حداقل ۲ حرف باشد."
                                else -> {
                                    localError = null
                                    if (editingTeam == null) {
                                        onSubmitNew(selectedSeasonId, cleanName, cleanTag, platform, accentHex, clubBio, logoBase64)
                                    } else {
                                        onSubmitEdit(editingTeam, cleanName, cleanTag, platform, accentHex, clubBio, logoBase64, resubmit)
                                    }
                                }
                            }
                        },
                        enabled = !isBusy && (editingTeam != null || openSeasons.isNotEmpty()),
                        modifier = Modifier
                            .weight(1.4f)
                            .height(48.dp)
                            .testTag("submit_team_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Text(if (editingTeam == null) "ثبت درخواست تیم" else "ذخیره تغییرات", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TeamDetailDialog(
    team: Team,
    seasonName: String,
    groupName: String?,
    players: List<Player>,
    canManageRoster: Boolean,
    currentUserId: String,
    existingJoinRequest: TeamJoinRequest?,
    teamMessages: List<ClubMessage>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onAddPlayer: (fullName: String, gamertag: String, pos: PlayerPosition, number: Int, role: PlayerRole) -> Unit,
    onUpdatePlayer: (player: Player, fullName: String, gamertag: String, pos: PlayerPosition, number: Int, role: PlayerRole) -> Unit,
    onRemovePlayer: (Player) -> Unit,
    onSendJoinRequest: (pos: PlayerPosition, note: String?) -> Unit = { _, _ -> },
    onSendMessageToManager: (messageText: String) -> Unit = {}
) {
    var showPlayerForm by remember { mutableStateOf(false) }
    var editingPlayer by remember { mutableStateOf<Player?>(null) }
    var showJoinRequestModal by remember { mutableStateOf(false) }
    var showChatModal by remember { mutableStateOf(false) }

    val isOwnTeam = team.managerId == currentUserId

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.92f),
            shape = RoundedCornerShape(24.dp),
            color = CosmicNavy,
            border = BorderStroke(1.dp, CosmicBorder)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TeamCrest(team.shortTag, team.accentColorHex, team.logoBase64, size = 54.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(team.name, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        Text(
                            text = "$seasonName • ${groupName ?: "بدون گروه"} • ${team.platformEnum.labelFa}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "بستن")
                    }
                }
                HorizontalDivider(color = CosmicBorder)

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        CosmicCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("مدیر تیم: ${team.managerName}", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                StatusBadge(team.statusEnum.labelFa, teamStatusColor(team.statusEnum))
                            }
                            if (!team.cleanClubBio.isNullOrBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(team.cleanClubBio!!, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                            if (!team.reviewNote.isNullOrBlank()) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "توضیحات مدیریت: ${team.reviewNote}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = WarningAmber
                                )
                            }

                            // Team Recruitment Status Banner
                            Spacer(Modifier.height(10.dp))
                            if (team.isRecruiting) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = PitchEmerald.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, PitchEmerald.copy(alpha = 0.55f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.PersonSearch,
                                                contentDescription = null,
                                                tint = PitchEmerald,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = "در حال جذب بازیکن (نیازمند بازیکن)",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = PitchEmerald,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        if (team.recruitingPositions.isNotEmpty()) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "پست‌های مورد نیاز:",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = TextSecondary
                                                )
                                                team.recruitingPositions.forEach { pos ->
                                                    StatusBadge(
                                                        text = "${pos.labelFa} (${pos.shortCode})",
                                                        color = positionColor(pos)
                                                    )
                                                }
                                            }
                                        }
                                        if (!team.recruitingNote.isNullOrBlank()) {
                                            Text(
                                                text = team.recruitingNote,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextPrimary
                                            )
                                        }
                                    }
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = CosmicSurfaceHigh.copy(alpha = 0.65f),
                                    border = BorderStroke(1.dp, CosmicBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.LockPerson,
                                            contentDescription = null,
                                            tint = TextMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "لیست تیم تکمیل است (این تیم در حال حاضر درخواست جذب بازیکن ثبت نکرده است)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary
                                        )
                                    }
                                }
                            }

                            // Player actions when viewing another manager's team profile
                            if (!isOwnTeam && team.statusEnum == TeamStatus.APPROVED) {
                                Spacer(Modifier.height(12.dp))
                                HorizontalDivider(color = CosmicBorder.copy(alpha = 0.5f))
                                Spacer(Modifier.height(12.dp))

                                if (existingJoinRequest != null) {
                                    val reqColor = when (existingJoinRequest.statusEnum) {
                                        JoinRequestStatus.APPROVED -> PitchEmerald
                                        JoinRequestStatus.REJECTED -> AlertCrimson
                                        JoinRequestStatus.PENDING -> WarningAmber
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = reqColor.copy(alpha = 0.13f),
                                        border = BorderStroke(1.dp, reqColor.copy(alpha = 0.5f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "وضعیت درخواست عضویت شما",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = TextSecondary
                                                )
                                                Text(
                                                    text = existingJoinRequest.statusEnum.labelFa,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = reqColor,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            StatusBadge(
                                                text = "پست: ${existingJoinRequest.positionEnum.shortCode}",
                                                color = InfinityCyan
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(10.dp))
                                }

                                if (team.isRecruiting || teamMessages.isNotEmpty() || existingJoinRequest != null) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (team.isRecruiting && (existingJoinRequest == null || existingJoinRequest.statusEnum == JoinRequestStatus.REJECTED)) {
                                            Button(
                                                onClick = { showJoinRequestModal = true },
                                                shape = RoundedCornerShape(12.dp),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = PitchEmerald,
                                                    contentColor = Color.Black
                                                ),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(46.dp)
                                                    .testTag("team_send_join_request_btn")
                                            ) {
                                                Icon(Icons.Rounded.PersonAddAlt1, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("درخواست عضویت", fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        if (team.isRecruiting || teamMessages.isNotEmpty()) {
                                            OutlinedButton(
                                                onClick = { showChatModal = true },
                                                shape = RoundedCornerShape(12.dp),
                                                border = BorderStroke(1.dp, InfinityCyan.copy(alpha = 0.7f)),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(46.dp)
                                                    .testTag("team_message_manager_btn")
                                            ) {
                                                Icon(Icons.Rounded.Chat, contentDescription = null, tint = InfinityCyan, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    text = if (teamMessages.isNotEmpty()) {
                                                        "پیام به مدیر (${teamMessages.size.toFa()})"
                                                    } else {
                                                        "پیام به مدیر تیم"
                                                    },
                                                    color = InfinityCyan
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        SectionHeader(
                            title = "لیست بازیکنان (${players.size.toFa()})",
                            subtitle = "ترکیب رسمی ثبت‌شده باشگاه",
                            actionText = if (canManageRoster) "افزودن بازیکن +" else null,
                            onActionClick = if (canManageRoster) {
                                {
                                    editingPlayer = null
                                    showPlayerForm = true
                                }
                            } else null
                        )
                    }

                    if (players.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                icon = Icons.Rounded.PersonAdd,
                                title = "هنوز بازیکنی ثبت نشده است",
                                message = if (canManageRoster) {
                                    "بازیکنان تیم خود را همراه با شناسه بازی (Gamertag)، پست و شماره پیراهن اضافه کنید."
                                } else {
                                    "مدیر این تیم هنوز لیست بازیکنان را تکمیل نکرده است."
                                },
                                actionLabel = if (canManageRoster) "افزودن اولین بازیکن" else null,
                                onActionClick = if (canManageRoster) {
                                    {
                                        editingPlayer = null
                                        showPlayerForm = true
                                    }
                                } else null
                            )
                        }
                    } else {
                        items(players, key = { it.id }) { player ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = CosmicSurface,
                                border = BorderStroke(1.dp, positionColor(player.positionEnum).copy(alpha = 0.45f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(positionColor(player.positionEnum).copy(alpha = 0.18f))
                                            .border(1.dp, positionColor(player.positionEnum), RoundedCornerShape(10.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = player.jerseyNumber.toFa(),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = positionColor(player.positionEnum),
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(player.fullName, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                            if (player.roleEnum != PlayerRole.PLAYER) {
                                                StatusBadge(player.roleEnum.labelFa, ChampionGold)
                                            }
                                        }
                                        Text(
                                            text = "${player.gamertag} • ${player.positionEnum.labelFa} (${player.positionEnum.shortCode})",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary
                                        )
                                    }
                                    if (canManageRoster) {
                                        IconButton(onClick = {
                                            editingPlayer = player
                                            showPlayerForm = true
                                        }) {
                                            Icon(Icons.Rounded.Edit, contentDescription = "ویرایش بازیکن", tint = InfinityCyan)
                                        }
                                        IconButton(onClick = { onRemovePlayer(player) }) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف بازیکن", tint = AlertCrimson)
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

    if (showPlayerForm) {
        PlayerFormDialog(
            editingPlayer = editingPlayer,
            isBusy = isBusy,
            onDismiss = { showPlayerForm = false },
            onSave = { fullName, gamertag, pos, num, role ->
                val current = editingPlayer
                if (current == null) {
                    onAddPlayer(fullName, gamertag, pos, num, role)
                } else {
                    onUpdatePlayer(current, fullName, gamertag, pos, num, role)
                }
                showPlayerForm = false
            }
        )
    }

    if (showJoinRequestModal) {
        SendJoinRequestDialog(
            teamName = team.name,
            isBusy = isBusy,
            onDismiss = { showJoinRequestModal = false },
            onSubmit = { pos, note ->
                onSendJoinRequest(pos, note)
                showJoinRequestModal = false
            }
        )
    }

    if (showChatModal) {
        TeamConversationDialog(
            title = "گفتگو با مدیر تیم ${team.name}",
            subtitle = "مدیر تیم: ${team.managerName}",
            currentUserId = currentUserId,
            messages = teamMessages,
            isBusy = isBusy,
            onDismiss = { showChatModal = false },
            onSendMessage = { text ->
                onSendMessageToManager(text)
            }
        )
    }
}

@Composable
fun SendJoinRequestDialog(
    teamName: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (position: PlayerPosition, note: String?) -> Unit
) {
    var position by remember { mutableStateOf(PlayerPosition.MID) }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CosmicNavy,
        title = { Text("درخواست عضویت در «$teamName»") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "مشخصات پروفایل شما (نام، گیمرتگ و پلتفرم بازی) به‌صورت خودکار برای مدیر تیم ارسال می‌شود.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Text("پست تخصصی شما در زمین:", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PlayerPosition.entries.forEach { p ->
                        FilterChip(
                            selected = position == p,
                            onClick = { position = p },
                            label = { Text("${p.labelFa} (${p.shortCode})") }
                        )
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 240) note = it },
                    label = { Text("پیام یا توضیحات برای مدیر تیم (اختیاری)") },
                    placeholder = { Text("مثلاً سابقه بازی، ساعت‌های آنلاین بودن و...") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("join_request_note_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(position, note.trim().takeIf { it.isNotEmpty() }) },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = PitchEmerald, contentColor = Color.Black),
                modifier = Modifier.testTag("confirm_join_request_btn")
            ) {
                Text("ارسال درخواست عضویت", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}

@Composable
fun TeamConversationDialog(
    title: String,
    subtitle: String,
    currentUserId: String,
    messages: List<ClubMessage>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSendMessage: (String) -> Unit
) {
    var messageInput by remember { mutableStateOf("") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.84f),
            shape = RoundedCornerShape(22.dp),
            color = CosmicNavy,
            border = BorderStroke(1.dp, CosmicBorder)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary, fontWeight = FontWeight.Bold)
                        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = InfinityCyan)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "بستن")
                    }
                }
                HorizontalDivider(color = CosmicBorder)

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (messages.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                icon = Icons.Rounded.ChatBubbleOutline,
                                title = "هنوز پیامی ارسال نشده است",
                                message = "اولین پیام را برای هماهنگی تست فنی، شرایط عضویت یا قرارداد ارسال کنید."
                            )
                        }
                    } else {
                        items(messages, key = { it.id.ifBlank { "${it.senderId}_${it.createdAt}" } }) { msg ->
                            val isMine = msg.senderId == currentUserId
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = if (isMine) Alignment.Start else Alignment.End
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isMine) TmRoyalBlue.copy(alpha = 0.25f) else CosmicSurface,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isMine) TmRoyalBlue.copy(alpha = 0.65f) else CosmicBorder
                                    ),
                                    modifier = Modifier.widthIn(max = 310.dp)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = if (msg.isFromManager) "${msg.senderName} (مدیر تیم)" else msg.senderName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (msg.isFromManager) ChampionGold else InfinityCyan,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "• ${formatTimestampFa(msg.createdAt)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextMuted
                                            )
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = msg.messageText,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = CosmicBorder)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = messageInput,
                        onValueChange = { if (it.length <= 400) messageInput = it },
                        placeholder = { Text("متن پیام را بنویسید...") },
                        singleLine = false,
                        maxLines = 3,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("club_chat_input")
                    )
                    Button(
                        onClick = {
                            val clean = messageInput.trim()
                            if (clean.isNotEmpty()) {
                                onSendMessage(clean)
                                messageInput = ""
                            }
                        },
                        enabled = !isBusy && messageInput.trim().isNotEmpty(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("club_chat_send_btn")
                    ) {
                        Icon(Icons.Rounded.Send, contentDescription = "ارسال پیام")
                    }
                }
            }
        }
    }
}

@Composable
fun SendContractFormDialog(
    team: Team,
    availablePlayerAccounts: List<PlayerAccountDirectoryItem> = emptyList(),
    initialPlayerUserId: String = "",
    initialPlayerName: String = "",
    initialPlayerGamertag: String = "",
    initialPlatform: PlatformType = PlatformType.PS5,
    initialPosition: PlayerPosition = PlayerPosition.MID,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (
        playerUserId: String,
        playerName: String,
        playerGamertag: String,
        platform: PlatformType,
        position: PlayerPosition,
        durationText: String,
        termsText: String,
        description: String
    ) -> Unit
) {
    var selectedPlayerUserId by remember(initialPlayerUserId) { mutableStateOf(initialPlayerUserId) }
    var playerName by remember(initialPlayerName) { mutableStateOf(initialPlayerName) }
    var playerGamertag by remember(initialPlayerGamertag) { mutableStateOf(initialPlayerGamertag) }
    var platform by remember(initialPlatform) { mutableStateOf(initialPlatform) }
    var position by remember(initialPosition) { mutableStateOf(initialPosition) }
    var durationText by remember { mutableStateOf("۱ فصل رسمی (کامل)") }
    var termsText by remember { mutableStateOf("حضور منظم در تمرینات و مسابقات رسمی باشگاه و رعایت قوانین TMPROCLUBS") }
    var description by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    // Autocomplete search state: tracks whether suggestions dropdown is open as manager types name or gamertag
    var showAccountSuggestions by remember { mutableStateOf(initialPlayerName.isBlank() && initialPlayerGamertag.isBlank()) }
    var activeSearchKeyword by remember { mutableStateOf("") }

    val matchingAccounts = remember(availablePlayerAccounts, playerName, playerGamertag, activeSearchKeyword) {
        val query = activeSearchKeyword.trim().ifBlank {
            playerName.trim().ifBlank { playerGamertag.trim() }
        }
        val filtered = if (query.isBlank()) {
            availablePlayerAccounts.take(8)
        } else {
            availablePlayerAccounts.filter { acc ->
                acc.fullName.contains(query, ignoreCase = true) ||
                    acc.gamertag.contains(query, ignoreCase = true) ||
                    acc.username.contains(query, ignoreCase = true)
            }.take(8)
        }
        filtered
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.90f),
            shape = RoundedCornerShape(24.dp),
            color = CosmicNavy,
            border = BorderStroke(1.dp, ChampionGold.copy(alpha = 0.6f))
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.Assignment, contentDescription = null, tint = ChampionGold)
                        Column {
                            Text("ارسال فرم قرارداد رسمی باشگاه", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                            Text("تیم: ${team.name} [${team.shortTag}]", style = MaterialTheme.typography.bodySmall, color = ChampionGold)
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "بستن")
                    }
                }
                HorizontalDivider(color = CosmicBorder)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(18.dp)
                        .animateContentSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Readonly Team Name Header
                    OutlinedTextField(
                        value = "${team.name} [${team.shortTag}]",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("نام تیم") },
                        leadingIcon = { Icon(Icons.Rounded.Shield, contentDescription = null, tint = ChampionGold) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Live Account Autocomplete & Search Header
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = CosmicSurface,
                        border = BorderStroke(
                            1.dp,
                            if (selectedPlayerUserId.isNotBlank()) PitchEmerald.copy(alpha = 0.65f)
                            else InfinityCyan.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PersonSearch,
                                        contentDescription = null,
                                        tint = InfinityCyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "جستجوی خودکار اکانت بازیکن",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = InfinityCyan,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                if (selectedPlayerUserId.isNotBlank()) {
                                    StatusBadge("اکانت متصل شد", PitchEmerald, Icons.Rounded.VerifiedUser)
                                } else {
                                    TextButton(
                                        onClick = { showAccountSuggestions = !showAccountSuggestions },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = if (showAccountSuggestions) "بستن لیست" else "نمایش اکانت‌ها (${availablePlayerAccounts.size.toFa()})",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = ChampionGold
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "با تایپ نام یا گیمرتگ بازیکن در کادرهای زیر، اکانت‌های ثبت‌شده بالا می‌آیند؛ با انتخاب هر اکانت اطلاعات قرارداد خودکار پر می‌شود.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }

                    OutlinedTextField(
                        value = playerName,
                        onValueChange = {
                            if (it.length <= 60) {
                                playerName = it
                                activeSearchKeyword = it
                                showAccountSuggestions = true
                                val exactMatch = availablePlayerAccounts.firstOrNull { acc ->
                                    acc.fullName.equals(it.trim(), ignoreCase = true)
                                }
                                if (exactMatch != null) {
                                    selectedPlayerUserId = exactMatch.userId
                                }
                            }
                        },
                        label = { Text("نام و نام خانوادگی بازیکن (تایپ برای جستجوی اکانت) *") },
                        leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = { showAccountSuggestions = !showAccountSuggestions }) {
                                Icon(
                                    imageVector = if (showAccountSuggestions) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = "لیست اکانت‌های بازیکن"
                                )
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("contract_player_name_input")
                    )

                    OutlinedTextField(
                        value = playerGamertag,
                        onValueChange = {
                            if (it.length <= 45) {
                                playerGamertag = it
                                activeSearchKeyword = it
                                showAccountSuggestions = true
                                val exactMatch = availablePlayerAccounts.firstOrNull { acc ->
                                    acc.gamertag.equals(it.trim(), ignoreCase = true)
                                }
                                if (exactMatch != null) {
                                    selectedPlayerUserId = exactMatch.userId
                                }
                            }
                        },
                        label = { Text("گیمرتگ بازیکن (Gamer Tag) *") },
                        leadingIcon = { Icon(Icons.Rounded.SportsEsports, contentDescription = null, tint = InfinityCyan) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("contract_gamertag_input")
                    )

                    // Live Matching Player Accounts Autocomplete Dropdown List
                    AnimatedVisibility(
                        visible = showAccountSuggestions && matchingAccounts.isNotEmpty(),
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = CosmicSurfaceHigh,
                            border = BorderStroke(1.dp, InfinityCyan.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("contract_account_suggestions_list")
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp, vertical = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "اکانت‌های پیشنهادی (${matchingAccounts.size.toFa()}) — برای انتخاب لمس کنید:",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ChampionGold,
                                        fontWeight = FontWeight.Bold
                                    )
                                    IconButton(
                                        onClick = { showAccountSuggestions = false },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "بستن پیشنهادها",
                                            tint = TextMuted,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }

                                matchingAccounts.forEach { account ->
                                    val isSelectedAccount = selectedPlayerUserId.isNotBlank() && selectedPlayerUserId == account.userId
                                    Surface(
                                        onClick = {
                                            selectedPlayerUserId = account.userId
                                            playerName = account.fullName
                                            if (account.gamertag.isNotBlank()) {
                                                playerGamertag = account.gamertag
                                            }
                                            platform = account.platform.let {
                                                if (it == PlatformType.CROSSPLAY) PlatformType.PS5 else it
                                            }
                                            account.preferredPosition?.let { position = it }
                                            showAccountSuggestions = false
                                            error = null
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (isSelectedAccount) PitchEmerald.copy(alpha = 0.18f) else CosmicNavy.copy(alpha = 0.85f),
                                        border = BorderStroke(
                                            1.dp,
                                            if (isSelectedAccount) PitchEmerald else CosmicBorder
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(36.dp)
                                                        .clip(CircleShape)
                                                        .background(TmRoyalBlue.copy(alpha = 0.22f))
                                                        .border(1.dp, InfinityCyan.copy(alpha = 0.5f), CircleShape),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Person,
                                                        contentDescription = null,
                                                        tint = InfinityCyan,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = account.fullName,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        color = TextPrimary,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    val sub = buildString {
                                                        if (account.gamertag.isNotBlank()) append("گیمرتگ: ${account.gamertag}")
                                                        if (account.username.isNotBlank() && !account.username.equals(account.gamertag, ignoreCase = true)) {
                                                            if (isNotEmpty()) append(" • ")
                                                            append("@${account.username}")
                                                        }
                                                        if (!account.currentTeamName.isNullOrBlank()) {
                                                            if (isNotEmpty()) append(" • ")
                                                            append("تیم: ${account.currentTeamName}")
                                                        }
                                                    }
                                                    Text(
                                                        text = sub.ifBlank { "اکانت رسمی TMPROCLUBS" },
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = InfinityCyan,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                StatusBadge(account.platform.shortLabel, InfinityViolet)
                                                account.preferredPosition?.let { pos ->
                                                    StatusBadge(pos.shortCode, positionColor(pos))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Text("پلتفرم بازیکن:", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(PlatformType.playerSelectablePlatforms) { p ->
                            FilterChip(
                                selected = platform == p,
                                onClick = { platform = p },
                                label = { Text(p.shortLabel) }
                            )
                        }
                    }

                    Text("پست بازیکن در ترکیب:", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PlayerPosition.entries.forEach { pos ->
                            FilterChip(
                                selected = position == pos,
                                onClick = { position = pos },
                                label = { Text("${pos.labelFa} (${pos.shortCode})") }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = durationText,
                        onValueChange = { if (it.length <= 80) durationText = it },
                        label = { Text("مدت قرارداد *") },
                        placeholder = { Text("مثلاً ۱ فصل کامل / ۶ ماه / تورنمنت جاری") },
                        leadingIcon = { Icon(Icons.Rounded.DateRange, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("contract_duration_input")
                    )

                    OutlinedTextField(
                        value = termsText,
                        onValueChange = { if (it.length <= 500) termsText = it },
                        label = { Text("شرایط قرارداد *") },
                        placeholder = { Text("تعهدات بازیکن، پست بازی، حضور در تمرینات و مسابقات...") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth().testTag("contract_terms_input")
                    )

                    OutlinedTextField(
                        value = description,
                        onValueChange = { if (it.length <= 500) description = it },
                        label = { Text("توضیحات تکمیلی (اختیاری)") },
                        placeholder = { Text("توضیحات، پاداش‌ها یا نکات مدنظر مدیر تیم...") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth().testTag("contract_desc_input")
                    )

                    if (error != null) ErrorBanner(error!!)
                }

                HorizontalDivider(color = CosmicBorder)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("انصراف") }

                    Button(
                        onClick = {
                            val resolvedAccount = availablePlayerAccounts.firstOrNull { acc ->
                                (selectedPlayerUserId.isNotBlank() && acc.userId == selectedPlayerUserId) ||
                                    (playerGamertag.isNotBlank() && acc.gamertag.equals(playerGamertag.trim(), ignoreCase = true)) ||
                                    (playerName.isNotBlank() && acc.fullName.equals(playerName.trim(), ignoreCase = true))
                            }
                            val finalUserId = selectedPlayerUserId.ifBlank { resolvedAccount?.userId.orEmpty() }
                            when {
                                playerName.trim().length < 2 -> error = "نام بازیکن را وارد کنید یا از لیست اکانت‌ها انتخاب نمایید."
                                playerGamertag.trim().length < 2 -> error = "گیمرتگ بازیکن را وارد کنید."
                                durationText.trim().length < 2 -> error = "مدت قرارداد را مشخص کنید."
                                termsText.trim().length < 3 -> error = "شرایط قرارداد را وارد کنید."
                                else -> {
                                    error = null
                                    onSubmit(
                                        finalUserId,
                                        playerName.trim(),
                                        playerGamertag.trim(),
                                        platform,
                                        position,
                                        durationText.trim(),
                                        termsText.trim(),
                                        description.trim()
                                    )
                                }
                            }
                        },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = ChampionGold, contentColor = Color.Black),
                        modifier = Modifier.weight(1.4f).height(48.dp).testTag("submit_contract_offer_btn")
                    ) {
                        Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("ارسال قرارداد برای بازیکن", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun ContractDetailDialog(
    contract: PlayerContract,
    isPlayerRecipient: Boolean,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onAccept: () -> Unit,
    onReject: () -> Unit
) {
    val statusColor = when (contract.statusEnum) {
        ContractStatus.ACCEPTED -> PitchEmerald
        ContractStatus.REJECTED -> AlertCrimson
        ContractStatus.PENDING -> ChampionGold
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CosmicNavy,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Description, contentDescription = null, tint = ChampionGold)
                Text("فرم قرارداد رسمی باشگاه")
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatusBadge(contract.statusEnum.labelFa, statusColor, Icons.Rounded.Verified)

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CosmicSurface,
                    border = BorderStroke(1.dp, CosmicBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ContractFieldRow("نام تیم:", "${contract.teamName} [${contract.teamTag}]")
                        ContractFieldRow("مدیر تیم:", contract.managerName.ifBlank { "مدیر باشگاه" })
                        ContractFieldRow("نام بازیکن:", contract.playerName)
                        ContractFieldRow("گیمرتگ:", contract.playerGamertag)
                        ContractFieldRow("پلتفرم و پست:", "${contract.platformEnum.shortLabel} • ${contract.positionEnum.labelFa}")
                        ContractFieldRow("مدت قرارداد:", contract.durationText)
                    }
                }

                Text("شرایط قرارداد:", style = MaterialTheme.typography.labelLarge, color = InfinityCyan)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = CosmicSurface,
                    border = BorderStroke(1.dp, CosmicBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = contract.termsText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                if (contract.description.isNotBlank()) {
                    Text("توضیحات:", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = CosmicSurface,
                        border = BorderStroke(1.dp, CosmicBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = contract.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (isPlayerRecipient && contract.statusEnum == ContractStatus.PENDING) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onReject,
                        enabled = !isBusy,
                        border = BorderStroke(1.dp, AlertCrimson),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AlertCrimson),
                        modifier = Modifier.testTag("reject_contract_btn")
                    ) {
                        Text("رد قرارداد")
                    }
                    Button(
                        onClick = onAccept,
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = PitchEmerald, contentColor = Color.Black),
                        modifier = Modifier.testTag("accept_contract_btn")
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("تأیید و امضای قرارداد", fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                TextButton(onClick = onDismiss) { Text("بستن") }
            }
        },
        dismissButton = {
            if (isPlayerRecipient && contract.statusEnum == ContractStatus.PENDING) {
                TextButton(onClick = onDismiss) { Text("بستن") }
            }
        }
    )
}

@Composable
private fun ContractFieldRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PlayerFormDialog(
    editingPlayer: Player?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, PlayerPosition, Int, PlayerRole) -> Unit
) {
    var fullName by remember(editingPlayer) { mutableStateOf(editingPlayer?.fullName.orEmpty()) }
    var gamertag by remember(editingPlayer) { mutableStateOf(editingPlayer?.gamertag.orEmpty()) }
    var position by remember(editingPlayer) { mutableStateOf(editingPlayer?.positionEnum ?: PlayerPosition.MID) }
    var jerseyText by remember(editingPlayer) { mutableStateOf(editingPlayer?.jerseyNumber?.toString() ?: "10") }
    var role by remember(editingPlayer) { mutableStateOf(editingPlayer?.roleEnum ?: PlayerRole.PLAYER) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CosmicNavy,
        title = {
            Text(if (editingPlayer == null) "افزودن بازیکن جدید" else "ویرایش بازیکن")
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { if (it.length <= 60) fullName = it },
                    label = { Text("نام و نام خانوادگی *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("player_name_input")
                )
                OutlinedTextField(
                    value = gamertag,
                    onValueChange = { if (it.length <= 40) gamertag = it },
                    label = { Text("گیمرتگ (Gamer Tag) *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("player_gamertag_input")
                )
                OutlinedTextField(
                    value = jerseyText,
                    onValueChange = { jerseyText = it.filter { ch -> ch.isDigit() }.take(2) },
                    label = { Text("شماره پیراهن (۱ تا ۹۹) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("player_number_input")
                )
                Text("پست بازی", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PlayerPosition.entries.forEach { p ->
                        FilterChip(
                            selected = position == p,
                            onClick = { position = p },
                            label = { Text(p.shortCode) }
                        )
                    }
                }
                Text("نقش در تیم", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PlayerRole.entries) { r ->
                        FilterChip(
                            selected = role == r,
                            onClick = { role = r },
                            label = { Text(r.labelFa) }
                        )
                    }
                }
                if (error != null) ErrorBanner(error!!)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val num = jerseyText.toIntOrNull()
                    when {
                        fullName.trim().length < 2 -> error = "نام بازیکن باید حداقل ۲ کاراکتر باشد."
                        gamertag.trim().length < 2 -> error = "گیمرتگ باید حداقل ۲ کاراکتر باشد."
                        num == null || num !in 1..99 -> error = "شماره پیراهن معتبر بین ۱ تا ۹۹ وارد کنید."
                        else -> onSave(fullName.trim(), gamertag.trim(), position, num, role)
                    }
                },
                enabled = !isBusy,
                modifier = Modifier.testTag("save_player_button")
            ) {
                Text("ذخیره")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}
