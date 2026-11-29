package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
    var clubBio by remember(editingTeam) { mutableStateOf(editingTeam?.clubBio.orEmpty()) }
    var logoBase64 by remember(editingTeam) { mutableStateOf(editingTeam?.logoBase64) }
    var resubmit by remember(editingTeam) { mutableStateOf(editingTeam?.statusEnum == TeamStatus.NEEDS_CORRECTION) }
    var localError by remember { mutableStateOf<String?>(null) }

    // Zero-permission Android Photo Picker (Google Play policy compliant)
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
                        ErrorBanner("در حال حاضر هیچ فصلی با وضعیت «ثبت‌نام باز» وجود ندارد. مدیر مسابقات باید ابتدا فصل را ایجاد یا وضعیت آن را به «ثبت‌نام باز» تغییر دهد.")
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
                                Text("باز کردن پنل مدیریت برای ایجاد/باز کردن فصل")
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
                        Text("انتخاب فصل مسابقه", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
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

                    // Live Logo Preview & Photo Picker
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

                    // Accent color picker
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
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onAddPlayer: (fullName: String, gamertag: String, pos: PlayerPosition, number: Int, role: PlayerRole) -> Unit,
    onUpdatePlayer: (player: Player, fullName: String, gamertag: String, pos: PlayerPosition, number: Int, role: PlayerRole) -> Unit,
    onRemovePlayer: (Player) -> Unit
) {
    var showPlayerForm by remember { mutableStateOf(false) }
    var editingPlayer by remember { mutableStateOf<Player?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.90f),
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
                            if (!team.clubBio.isNullOrBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(team.clubBio, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                            if (!team.reviewNote.isNullOrBlank()) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "توضیحات مدیریت: ${team.reviewNote}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = WarningAmber
                                )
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
                    label = { Text("شناسه بازی (EA ID / PSN) *") },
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
                        gamertag.trim().length < 2 -> error = "شناسه بازی باید حداقل ۲ کاراکتر باشد."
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
