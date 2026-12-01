package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.*
import com.example.ui.components.ErrorBanner
import com.example.ui.components.EventCoverImage
import com.example.ui.components.toFa
import com.example.ui.theme.*

data class EventEditorResult(
    val name: String,
    val code: String,
    val eventType: EventType,
    val customTypeLabel: String?,
    val status: SeasonStatus,
    val registrationEnabled: Boolean,
    val registrationStart: String,
    val registrationEnd: String,
    val maxTeams: Int,
    val minPlayers: Int,
    val maxPlayers: Int,
    val platformRequirement: PlatformType,
    val formatLabel: String?,
    val entryInfo: String?,
    val prizeInfo: String?,
    val rulesSummary: String?,
    val description: String?,
    val featuredOnHome: Boolean,
    val displayOrder: Int,
    val coverImageBytes: ByteArray?,
    val removeCoverImage: Boolean
)

@Composable
fun EventEditorDialog(
    existing: Season? = null,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (EventEditorResult) -> Unit
) {
    val context = LocalContext.current

    var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
    var code by remember(existing) { mutableStateOf(existing?.code ?: "TM1") }
    var eventType by remember(existing) { mutableStateOf(existing?.eventTypeEnum ?: EventType.LEAGUE) }
    var customTypeLabel by remember(existing) { mutableStateOf(existing?.customTypeLabel.orEmpty()) }
    var status by remember(existing) { mutableStateOf(existing?.statusEnum ?: SeasonStatus.REGISTRATION_OPEN) }
    var registrationEnabled by remember(existing) { mutableStateOf(existing?.registrationEnabled ?: true) }
    var regStart by remember(existing) { mutableStateOf(existing?.registrationStart ?: "۱۴۰۵/۰۹/۱۰") }
    var regEnd by remember(existing) { mutableStateOf(existing?.registrationEnd ?: "۱۴۰۵/۰۹/۲۵") }
    var maxTeamsText by remember(existing) { mutableStateOf((existing?.maxTeams ?: 16L).toString()) }
    var minPlayersText by remember(existing) { mutableStateOf((existing?.minPlayers ?: 5).toString()) }
    var maxPlayersText by remember(existing) { mutableStateOf((existing?.maxPlayers ?: 23).toString()) }
    var platformReq by remember(existing) { mutableStateOf(existing?.platformEnum ?: PlatformType.CROSSPLAY) }
    var formatLabel by remember(existing) { mutableStateOf(existing?.formatLabel.orEmpty()) }
    var entryInfo by remember(existing) { mutableStateOf(existing?.entryInfo.orEmpty()) }
    var prizeInfo by remember(existing) { mutableStateOf(existing?.prizeInfo.orEmpty()) }
    var rulesSummary by remember(existing) { mutableStateOf(existing?.rulesSummary.orEmpty()) }
    var description by remember(existing) { mutableStateOf(existing?.description.orEmpty()) }
    var featuredOnHome by remember(existing) { mutableStateOf(existing?.featuredOnHome ?: (existing == null)) }
    var displayOrderText by remember(existing) { mutableStateOf((existing?.displayOrder ?: 0).toString()) }

    var pickedCoverBytes by remember(existing) { mutableStateOf<ByteArray?>(null) }
    var removeCoverImage by remember(existing) { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val pickedPreviewBitmap = remember(pickedCoverBytes) {
        ImageUtils.decodeBytesToImageBitmap(pickedCoverBytes)
    }

    // Zero-permission Android Photo Picker (Google Play compliant)
    val coverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val jpegBytes = ImageUtils.compressUriToJpegBytes(context, uri)
            if (jpegBytes != null) {
                pickedCoverBytes = jpegBytes
                removeCoverImage = false
                error = null
            } else {
                error = "خطا در پردازش تصویر انتخاب‌شده. لطفاً تصویر دیگری انتخاب کنید."
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.92f),
            shape = RoundedCornerShape(22.dp),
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
                        text = if (existing == null) "ایجاد رویداد جدید" else "ویرایش رویداد",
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
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Cover Image Section (Supabase Storage)
                    Text("تصویر کاور رویداد (آپلود در Supabase Storage)", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(165.dp)
                            .clip(RoundedCornerShape(14.dp))
                    ) {
                        when {
                            pickedPreviewBitmap != null -> {
                                Image(
                                    bitmap = pickedPreviewBitmap,
                                    contentDescription = "پیش‌نمایش کاور جدید",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            !removeCoverImage && !existing?.coverImageUrl.isNullOrBlank() -> {
                                EventCoverImage(
                                    coverImageUrl = existing?.coverImageUrl,
                                    title = name.ifBlank { existing?.name.orEmpty() },
                                    eventType = eventType,
                                    eventCode = code,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            else -> {
                                EventCoverImage(
                                    coverImageUrl = null,
                                    title = name,
                                    eventType = eventType,
                                    eventCode = code,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                coverPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pick_event_cover_button")
                        ) {
                            Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            val hasAnyImage = pickedPreviewBitmap != null || (!removeCoverImage && !existing?.coverImageUrl.isNullOrBlank())
                            Text(if (hasAnyImage) "تغییر تصویر کاور" else "انتخاب تصویر از گالری")
                        }
                        val canRemoveCover = pickedPreviewBitmap != null || (!removeCoverImage && !existing?.coverImageUrl.isNullOrBlank())
                        if (canRemoveCover) {
                            OutlinedButton(
                                onClick = {
                                    pickedCoverBytes = null
                                    removeCoverImage = true
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, AlertCrimson.copy(alpha = 0.6f)),
                                modifier = Modifier.testTag("remove_event_cover_button")
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = AlertCrimson, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("حذف عکس", color = AlertCrimson)
                            }
                        }
                    }

                    HorizontalDivider(color = CosmicBorder.copy(alpha = 0.5f))

                    // Event Type Selector
                    Text("نوع رقابت / رویداد", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(EventType.entries) { type ->
                            FilterChip(
                                selected = eventType == type,
                                onClick = { eventType = type },
                                label = { Text(type.labelFa) }
                            )
                        }
                    }
                    if (eventType == EventType.CUSTOM) {
                        OutlinedTextField(
                            value = customTypeLabel,
                            onValueChange = { if (it.length <= 40) customTypeLabel = it },
                            label = { Text("عنوان نوع رقابت سفارشی *") },
                            placeholder = { Text("مثلاً لیگ شبانه یا انتخابی تیم ملی") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    OutlinedTextField(
                        value = name,
                        onValueChange = { if (it.length <= 90) name = it },
                        label = { Text("عنوان رویداد *") },
                        placeholder = { Text("مثلاً جام باشگاه‌های TMPROCLUBS") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("event_name_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = code,
                            onValueChange = { if (it.length <= 16) code = it.uppercase() },
                            label = { Text("کد اختصاری *") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = displayOrderText,
                            onValueChange = { displayOrderText = it.filter(Char::isDigit).take(3) },
                            label = { Text("ترتیب نمایش") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Status Selector
                    Text("وضعیت فعلی رویداد", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(SeasonStatus.entries) { st ->
                            FilterChip(
                                selected = status == st,
                                onClick = { status = st },
                                label = { Text(st.labelFa) }
                            )
                        }
                    }

                    // Registration & Featured switches
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CosmicSurface,
                        border = BorderStroke(1.dp, CosmicBorder)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("امکان ثبت‌نام تیم‌ها فعال باشد", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                Switch(checked = registrationEnabled, onCheckedChange = { registrationEnabled = it })
                            }
                            HorizontalDivider(color = CosmicBorder.copy(alpha = 0.4f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("نمایش در بخش ویژه صفحه اصلی", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                Switch(checked = featuredOnHome, onCheckedChange = { featuredOnHome = it })
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = regStart,
                            onValueChange = { if (it.length <= 40) regStart = it },
                            label = { Text("شروع ثبت‌نام *") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = regEnd,
                            onValueChange = { if (it.length <= 40) regEnd = it },
                            label = { Text("پایان ثبت‌نام *") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = maxTeamsText,
                            onValueChange = { maxTeamsText = it.filter(Char::isDigit).take(3) },
                            label = { Text("سقف تیم (۲-۱۲۸)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = minPlayersText,
                            onValueChange = { minPlayersText = it.filter(Char::isDigit).take(2) },
                            label = { Text("حداقل بازیکن") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = maxPlayersText,
                            onValueChange = { maxPlayersText = it.filter(Char::isDigit).take(2) },
                            label = { Text("حداکثر بازیکن") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Platform Requirement
                    Text("پلتفرم مجاز", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(PlatformType.entries) { p ->
                            FilterChip(
                                selected = platformReq == p,
                                onClick = { platformReq = p },
                                label = { Text(p.labelFa) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = formatLabel,
                        onValueChange = { if (it.length <= 60) formatLabel = it },
                        label = { Text("فرمت برگزاری (اختیاری)") },
                        placeholder = { Text("مثلاً لیگ رفت و برگشت / حذفی دوحذفی / ۱۱ به ۱۱") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = entryInfo,
                            onValueChange = { if (it.length <= 120) entryInfo = it },
                            label = { Text("ورودی / شرایط (اختیاری)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = prizeInfo,
                            onValueChange = { if (it.length <= 120) prizeInfo = it },
                            label = { Text("جوایز (اختیاری)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = description,
                        onValueChange = { if (it.length <= 600) description = it },
                        label = { Text("توضیحات رویداد (اختیاری)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = rulesSummary,
                        onValueChange = { if (it.length <= 800) rulesSummary = it },
                        label = { Text("خلاصه قوانین و مقررات (اختیاری)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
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
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) { Text("انصراف") }

                    Button(
                        onClick = {
                            val maxT = maxTeamsText.toIntOrNull()
                            val minP = minPlayersText.toIntOrNull() ?: 5
                            val maxP = maxPlayersText.toIntOrNull() ?: 23
                            val orderVal = displayOrderText.toIntOrNull() ?: 0
                            when {
                                name.trim().length < 2 -> error = "عنوان رویداد باید حداقل ۲ کاراکتر باشد."
                                code.trim().isEmpty() -> error = "کد اختصاری رویداد الزامی است."
                                eventType == EventType.CUSTOM && customTypeLabel.trim().length < 2 ->
                                    error = "عنوان نوع رقابت سفارشی را وارد کنید."
                                regStart.trim().length < 2 || regEnd.trim().length < 2 ->
                                    error = "بازه زمانی ثبت‌نام را وارد کنید."
                                maxT == null || maxT !in 2..128 ->
                                    error = "سقف تیم‌ها باید بین ۲ تا ۱۲۸ باشد."
                                minP < 1 || maxP < minP ->
                                    error = "بازه حداقل و حداکثر بازیکن معتبر نیست."
                                else -> onSubmit(
                                    EventEditorResult(
                                        name = name.trim(),
                                        code = code.trim().uppercase(),
                                        eventType = eventType,
                                        customTypeLabel = if (eventType == EventType.CUSTOM) customTypeLabel.trim() else null,
                                        status = status,
                                        registrationEnabled = registrationEnabled,
                                        registrationStart = regStart.trim(),
                                        registrationEnd = regEnd.trim(),
                                        maxTeams = maxT,
                                        minPlayers = minP,
                                        maxPlayers = maxP,
                                        platformRequirement = platformReq,
                                        formatLabel = formatLabel.trim().takeIf { it.isNotEmpty() },
                                        entryInfo = entryInfo.trim().takeIf { it.isNotEmpty() },
                                        prizeInfo = prizeInfo.trim().takeIf { it.isNotEmpty() },
                                        rulesSummary = rulesSummary.trim().takeIf { it.isNotEmpty() },
                                        description = description.trim().takeIf { it.isNotEmpty() },
                                        featuredOnHome = featuredOnHome,
                                        displayOrder = orderVal,
                                        coverImageBytes = pickedCoverBytes,
                                        removeCoverImage = removeCoverImage
                                    )
                                )
                            }
                        },
                        enabled = !isBusy,
                        modifier = Modifier
                            .weight(1.4f)
                            .height(48.dp)
                            .testTag("confirm_save_event_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("در حال ذخیره...")
                        } else {
                            Text(if (existing == null) "ایجاد و انتشار رویداد" else "ذخیره تغییرات", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CreateGroupDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (name: String, maxTeams: Int) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var maxTeamsText by remember { mutableStateOf("8") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CosmicNavy,
        title = { Text("ایجاد گروه / دسته جدید") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 60) name = it },
                    label = { Text("نام گروه (مثلاً دسته اول یا گروه A) *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("group_name_input")
                )
                OutlinedTextField(
                    value = maxTeamsText,
                    onValueChange = { maxTeamsText = it.filter(Char::isDigit).take(2) },
                    label = { Text("ظرفیت تیم‌های گروه *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) ErrorBanner(error!!)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cap = maxTeamsText.toIntOrNull()
                    when {
                        name.trim().isEmpty() -> error = "نام گروه را وارد کنید."
                        cap == null || cap !in 2..64 -> error = "ظرفیت باید بین ۲ تا ۶۴ تیم باشد."
                        else -> onSubmit(name.trim(), cap)
                    }
                },
                enabled = !isBusy,
                modifier = Modifier.testTag("confirm_create_group_button")
            ) { Text("ایجاد گروه") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}

@Composable
fun ReviewTeamDialog(
    team: Team,
    targetStatus: TeamStatus,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (note: String?) -> Unit
) {
    var note by remember { mutableStateOf(team.reviewNote.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    val requiresNote = targetStatus == TeamStatus.NEEDS_CORRECTION || targetStatus == TeamStatus.REJECTED

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CosmicNavy,
        title = { Text("${targetStatus.labelFa}: ${team.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "این تصمیم بلافاصله در پایگاه داده ثبت و اعلان درون‌برنامه‌ای برای مدیر تیم (${team.managerName}) ارسال می‌شود.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 400) note = it },
                    label = { Text(if (requiresNote) "توضیح / موارد اصلاحی *" else "توضیحات تکمیلی (اختیاری)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) ErrorBanner(error!!)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (requiresNote && note.trim().length < 3) {
                        error = "لطفاً دلیل رد یا موارد نیازمند اصلاح را بنویسید."
                    } else {
                        onConfirm(note.trim().takeIf { it.isNotEmpty() })
                    }
                },
                enabled = !isBusy
            ) { Text("تأیید و ارسال اعلان") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}

@Composable
fun AssignGroupDialog(
    team: Team,
    groups: List<LeagueGroup>,
    onDismiss: () -> Unit,
    onSelectGroup: (LeagueGroup?) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CosmicNavy,
        title = { Text("تخصیص گروه برای ${team.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (groups.isEmpty()) {
                    Text("هنوز گروهی برای این رویداد ایجاد نشده است.", color = TextSecondary)
                } else {
                    groups.forEach { grp ->
                        OutlinedButton(
                            onClick = { onSelectGroup(grp) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(grp.name)
                        }
                    }
                    if (!team.groupId.isNullOrBlank()) {
                        TextButton(
                            onClick = { onSelectGroup(null) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("حذف از گروه فعلی", color = AlertCrimson)
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("بستن") } }
    )
}

@Composable
fun CreateMatchDialog(
    groups: List<LeagueGroup>,
    approvedTeams: List<Team>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (groupId: String, week: Int, home: Team, away: Team, date: String, time: String, notes: String?) -> Unit
) {
    var selectedGroupId by remember(groups) { mutableStateOf(groups.firstOrNull()?.id.orEmpty()) }
    val groupTeams = remember(approvedTeams, selectedGroupId) {
        val inGroup = approvedTeams.filter { it.groupId == selectedGroupId }
        if (inGroup.size >= 2) inGroup else approvedTeams
    }
    var homeTeam by remember(groupTeams) { mutableStateOf(groupTeams.getOrNull(0)) }
    var awayTeam by remember(groupTeams) { mutableStateOf(groupTeams.getOrNull(1)) }
    var weekText by remember { mutableStateOf("1") }
    var dateText by remember { mutableStateOf("۱۴۰۵/۱۰/۰۵") }
    var timeText by remember { mutableStateOf("۲۲:۰۰") }
    var notes by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CosmicNavy,
        title = { Text("ثبت مسابقه جدید") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("انتخاب گروه", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(groups, key = { it.id }) { g ->
                        FilterChip(
                            selected = selectedGroupId == g.id,
                            onClick = { selectedGroupId = g.id },
                            label = { Text(g.name) }
                        )
                    }
                }
                if (groupTeams.size < 2) {
                    ErrorBanner("برای ایجاد مسابقه حداقل ۲ تیم تأییدشده نیاز است.")
                } else {
                    Text("تیم میزبان", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(groupTeams, key = { it.id }) { t ->
                            FilterChip(
                                selected = homeTeam?.id == t.id,
                                onClick = { homeTeam = t },
                                label = { Text(t.name) }
                            )
                        }
                    }
                    Text("تیم میهمان", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(groupTeams, key = { it.id }) { t ->
                            FilterChip(
                                selected = awayTeam?.id == t.id,
                                onClick = { awayTeam = t },
                                label = { Text(t.name) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = weekText,
                    onValueChange = { weekText = it.filter(Char::isDigit).take(2) },
                    label = { Text("شماره هفته *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dateText,
                    onValueChange = { if (it.length <= 40) dateText = it },
                    label = { Text("تاریخ برگزاری *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = timeText,
                    onValueChange = { if (it.length <= 20) timeText = it },
                    label = { Text("ساعت برگزاری *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { if (it.length <= 300) notes = it },
                    label = { Text("توضیحات مسابقه (اختیاری)") },
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) ErrorBanner(error!!)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val h = homeTeam
                    val a = awayTeam
                    val w = weekText.toIntOrNull()
                    when {
                        selectedGroupId.isBlank() -> error = "گروه انتخاب نشده است."
                        h == null || a == null -> error = "تیم میزبان و میهمان را انتخاب کنید."
                        h.id == a.id -> error = "تیم میزبان و میهمان نمی‌توانند یکسان باشند."
                        w == null || w !in 1..99 -> error = "شماره هفته معتبر نیست."
                        dateText.trim().length < 2 || timeText.trim().length < 2 -> error = "تاریخ و ساعت را وارد کنید."
                        else -> onSubmit(selectedGroupId, w, h, a, dateText.trim(), timeText.trim(), notes.trim().takeIf { it.isNotEmpty() })
                    }
                },
                enabled = !isBusy && groupTeams.size >= 2
            ) { Text("ثبت مسابقه") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}

@Composable
fun AutoFixturesDialog(
    groups: List<LeagueGroup>,
    approvedTeams: List<Team>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onGenerate: (groupId: String, groupTeams: List<Team>, date: String, time: String, doubleRound: Boolean) -> Unit
) {
    var selectedGroupId by remember(groups) { mutableStateOf(groups.firstOrNull()?.id.orEmpty()) }
    val groupTeams = remember(approvedTeams, selectedGroupId) {
        approvedTeams.filter { it.groupId == selectedGroupId }
    }
    var defaultDate by remember { mutableStateOf("۱۴۰۵/۱۰/۰۱") }
    var defaultTime by remember { mutableStateOf("۲۲:۰۰") }
    var doubleRound by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CosmicNavy,
        title = { Text("تولید خودکار برنامه مسابقات") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("گروه مورد نظر را انتخاب کنید:", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(groups, key = { it.id }) { g ->
                        FilterChip(
                            selected = selectedGroupId == g.id,
                            onClick = { selectedGroupId = g.id },
                            label = { Text(g.name) }
                        )
                    }
                }
                Text(
                    text = "تعداد تیم‌های تخصیص‌یافته به این گروه: ${groupTeams.size.toFa()} تیم",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (groupTeams.size >= 2) PitchEmerald else WarningAmber
                )
                OutlinedTextField(
                    value = defaultDate,
                    onValueChange = { if (it.length <= 40) defaultDate = it },
                    label = { Text("تاریخ پیش‌فرض شروع") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = defaultTime,
                    onValueChange = { if (it.length <= 20) defaultTime = it },
                    label = { Text("ساعت پیش‌فرض بازی‌ها") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = doubleRound, onCheckedChange = { doubleRound = it })
                    Text("برگزاری رفت و برگشت (دو دور)")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onGenerate(selectedGroupId, groupTeams, defaultDate.trim(), defaultTime.trim(), doubleRound)
                },
                enabled = !isBusy && groupTeams.size >= 2
            ) { Text("تولید برنامه") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}

@Composable
fun ConfirmResultDialog(
    match: Match,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (homeScore: Int, awayScore: Int, status: MatchStatus, reason: String?) -> Unit
) {
    var homeScoreText by remember(match) { mutableStateOf(match.homeScore.toString()) }
    var awayScoreText by remember(match) { mutableStateOf(match.awayScore.toString()) }
    var status by remember(match) { mutableStateOf(MatchStatus.COMPLETED) }
    var reason by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CosmicNavy,
        title = { Text("ثبت و تأیید نتیجه رسمی") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${match.homeTeamName}  مقابل  ${match.awayTeamName}", style = MaterialTheme.typography.titleSmall, color = InfinityCyan)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = homeScoreText,
                        onValueChange = { homeScoreText = it.filter(Char::isDigit).take(2) },
                        label = { Text("گل ${match.homeTeamTag}") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = awayScoreText,
                        onValueChange = { awayScoreText = it.filter(Char::isDigit).take(2) },
                        label = { Text("گل ${match.awayTeamTag}") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf(MatchStatus.COMPLETED, MatchStatus.LIVE)) { st ->
                        FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st.labelFa) })
                    }
                }
                OutlinedTextField(
                    value = reason,
                    onValueChange = { if (it.length <= 300) reason = it },
                    label = { Text("یادداشت ثبت / دلیل تغییر (ثبت در تاریخچه)") },
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) ErrorBanner(error!!)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val hs = homeScoreText.toIntOrNull()
                    val as_ = awayScoreText.toIntOrNull()
                    if (hs == null || as_ == null || hs !in 0..99 || as_ !in 0..99) {
                        error = "نتیجه معتبر بین ۰ تا ۹۹ وارد کنید."
                    } else {
                        onConfirm(hs, as_, status, reason.trim().takeIf { it.isNotEmpty() })
                    }
                },
                enabled = !isBusy
            ) { Text("تأیید رسمی نتیجه") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}

@Composable
fun EditMatchScheduleDialog(
    match: Match,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (date: String, time: String, week: Int, status: MatchStatus, notes: String?) -> Unit
) {
    var dateText by remember(match) { mutableStateOf(match.scheduledDateText) }
    var timeText by remember(match) { mutableStateOf(match.scheduledTimeText) }
    var weekText by remember(match) { mutableStateOf(match.matchweek.toString()) }
    var status by remember(match) { mutableStateOf(match.statusEnum) }
    var notes by remember(match) { mutableStateOf(match.notes.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CosmicNavy,
        title = { Text("ویرایش زمان‌بندی مسابقه") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${match.homeTeamName} - ${match.awayTeamName}", color = InfinityCyan)
                OutlinedTextField(
                    value = weekText,
                    onValueChange = { weekText = it.filter(Char::isDigit).take(2) },
                    label = { Text("شماره هفته") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dateText,
                    onValueChange = { if (it.length <= 40) dateText = it },
                    label = { Text("تاریخ جدید") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = timeText,
                    onValueChange = { if (it.length <= 20) timeText = it },
                    label = { Text("ساعت جدید") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(MatchStatus.entries) { st ->
                        FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st.labelFa) })
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { if (it.length <= 300) notes = it },
                    label = { Text("یادداشت") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val w = weekText.toIntOrNull()?.coerceIn(1, 99) ?: match.matchweek.toInt()
                    onSave(dateText.trim(), timeText.trim(), w, status, notes.trim().takeIf { it.isNotEmpty() })
                },
                enabled = !isBusy
            ) { Text("ذخیره و اطلاع‌رسانی") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}

@Composable
fun PublishAnnouncementDialog(
    seasons: List<Season>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onPublish: (title: String, desc: String, cat: AnnouncementCategory, pinned: Boolean, seasonId: String?, img: String?, broadcast: Boolean) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(AnnouncementCategory.TOURNAMENT) }
    var pinned by remember { mutableStateOf(false) }
    var broadcast by remember { mutableStateOf(true) }
    var imageBase64 by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            imageBase64 = ImageUtils.compressUriToBase64(context, uri, maxDimension = 480, maxBase64Length = 190_000)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CosmicNavy,
        title = { Text("انتشار خبر / اطلاعیه جدید") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 120) title = it },
                    label = { Text("عنوان اطلاعیه *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("announcement_title_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { if (it.length <= 2000) description = it },
                    label = { Text("متن کامل اطلاعیه *") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("announcement_body_input")
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(AnnouncementCategory.entries) { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat.labelFa) })
                    }
                }
                OutlinedButton(
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (imageBase64 == null) "افزودن تصویر کاور (اختیاری)" else "تصویر انتخاب شد (تغییر)")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = pinned, onCheckedChange = { pinned = it })
                    Text("سنجاق در بالای صفحه اخبار")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = broadcast, onCheckedChange = { broadcast = it })
                    Text("ارسال اعلان درون‌برنامه‌ای به مدیران تیم‌ها")
                }
                if (error != null) ErrorBanner(error!!)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        title.trim().length < 3 -> error = "عنوان باید حداقل ۳ کاراکتر باشد."
                        description.trim().length < 5 -> error = "متن اطلاعیه باید حداقل ۵ کاراکتر باشد."
                        else -> onPublish(
                            title.trim(),
                            description.trim(),
                            category,
                            pinned,
                            seasons.firstOrNull()?.id,
                            imageBase64,
                            broadcast
                        )
                    }
                },
                enabled = !isBusy,
                modifier = Modifier.testTag("confirm_publish_news_button")
            ) { Text("انتشار") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}

@Composable
fun SupabaseDatabaseSetupDialog(
    tableHealth: List<SupabaseClientManager.TableHealthItem>,
    isChecking: Boolean,
    onRefreshCheck: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var copiedSql by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (tableHealth.isEmpty()) {
            onRefreshCheck()
        }
    }

    val readyCount = tableHealth.count { it.state == SupabaseClientManager.TableHealthState.READY }
    val allReady = tableHealth.isNotEmpty() && readyCount == tableHealth.size

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CosmicNavy,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (allReady) Icons.Rounded.CloudDone else Icons.Rounded.Storage,
                    contentDescription = null,
                    tint = if (allReady) PitchEmerald else WarningAmber
                )
                Text("وضعیت دیتابیس و Storage در Supabase")
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = (if (allReady) PitchEmerald else WarningAmber).copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, (if (allReady) PitchEmerald else WarningAmber).copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = when {
                            isChecking && tableHealth.isEmpty() -> "در حال بررسی جداول و باکت Storage در Supabase..."
                            allReady -> "همه ${tableHealth.size.toFa()} بخش (۱۱ جدول پلتفرم TMPROCLUBS + فضای تصاویر event-covers) فعال و آماده هستند."
                            else -> "تعداد ${readyCount.toFa()} از ${tableHealth.size.toFa()} بخش آماده است. برای به‌روزرسانی ساختار جداول و ساخت باکت event-covers، اسکریپت کامل SQL را کپی کرده و در SQL Editor سوپابیس اجرا (Run) کنید."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                        modifier = Modifier.padding(12.dp)
                    )
                }

                Button(
                    onClick = {
                        val sqlText = try {
                            context.assets.open("supabase_schema.sql").bufferedReader().use { it.readText() }
                        } catch (_: Exception) {
                            "-- فایل کامل supabase_schema.sql در ریشه پروژه قرار دارد."
                        }
                        clipboard.setText(AnnotatedString(sqlText))
                        copiedSql = true
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = TmRoyalBlue),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("copy_full_sql_schema_button")
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (copiedSql) "اسکریپت کامل SQL کپی شد!" else "کپی اسکریپت کامل SQL (۱۱ جدول + Storage)")
                }

                OutlinedButton(
                    onClick = {
                        val sqlText = try {
                            context.assets.open("supabase_schema.sql").bufferedReader().use { it.readText() }
                        } catch (_: Exception) {
                            ""
                        }
                        if (sqlText.isNotBlank()) {
                            clipboard.setText(AnnotatedString(sqlText))
                            copiedSql = true
                        }
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(SupabaseClientManager.getSupabaseSqlEditorUrl()))
                        runCatching { context.startActivity(intent) }
                    },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, InfinityCyan.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.OpenInNew, contentDescription = null, tint = InfinityCyan, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("کپی SQL و باز کردن SQL Editor سوپابیس", color = InfinityCyan)
                }

                if (tableHealth.isNotEmpty()) {
                    HorizontalDivider(color = CosmicBorder)
                    Text("وضعیت تک‌تک بخش‌ها:", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    tableHealth.forEach { item ->
                        val isOk = item.state == SupabaseClientManager.TableHealthState.READY
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (isOk) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
                                    contentDescription = null,
                                    tint = if (isOk) PitchEmerald else AlertCrimson,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(item.labelFa, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                            }
                            Text(
                                text = if (isOk) "آماده" else (item.detail ?: "خطا"),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isOk) PitchEmerald else AlertCrimson
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onRefreshCheck,
                enabled = !isChecking,
                colors = ButtonDefaults.buttonColors(containerColor = PitchEmerald, contentColor = Color.Black)
            ) {
                if (isChecking) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(6.dp))
                }
                Text("بررسی مجدد", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("بستن") }
        }
    )
}
