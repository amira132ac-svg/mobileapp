package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.Team
import com.example.data.UserProfile
import com.example.ui.components.*
import com.example.ui.theme.*

@Composable
fun AccountScreen(
    userProfile: UserProfile?,
    userEmail: String,
    userUsername: String,
    userPhone: String,
    isAdmin: Boolean,
    myTeams: List<Team>,
    unreadNotifications: Int,
    isBusy: Boolean,
    onSaveProfile: (displayName: String, eaId: String, contactHandle: String?) -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenMyTeams: () -> Unit,
    onOpenAdminDashboard: () -> Unit,
    onSignOut: () -> Unit
) {
    var displayName by remember(userProfile) { mutableStateOf(userProfile?.displayName.orEmpty()) }
    var eaId by remember(userProfile) { mutableStateOf(userProfile?.eaId.orEmpty()) }
    var contactHandle by remember(userProfile) { mutableStateOf(userProfile?.contactHandle.orEmpty()) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val effectiveUsername = userProfile?.username?.takeIf { it.isNotBlank() } ?: userUsername
    val effectivePhone = userProfile?.phone?.takeIf { it.isNotBlank() } ?: userPhone

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicVoid)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Identity Banner
        CosmicCard(accentBorder = if (isAdmin) ChampionGold.copy(alpha = 0.65f) else TmRoyalBlue.copy(alpha = 0.6f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .background(if (isAdmin) ChampionGold.copy(alpha = 0.18f) else TmRoyalBlue.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isAdmin) Icons.Rounded.AdminPanelSettings else Icons.Rounded.Person,
                        contentDescription = null,
                        tint = if (isAdmin) ChampionGold else InfinityCyan,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = userProfile?.displayName?.ifBlank { "مدیر تیم" } ?: "مدیر تیم",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    val identitySubtitle = buildString {
                        if (effectiveUsername.isNotBlank()) append("@$effectiveUsername")
                        if (effectivePhone.isNotBlank()) {
                            if (isNotEmpty()) append(" • ")
                            append(effectivePhone)
                        }
                        if (isEmpty() && userEmail.isNotBlank()) append(userEmail)
                    }
                    if (identitySubtitle.isNotBlank()) {
                        Text(
                            text = identitySubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusBadge(
                            text = if (isAdmin) "مدیر ارشد مسابقات" else "مدیر تیم",
                            color = if (isAdmin) ChampionGold else PitchEmerald,
                            icon = if (isAdmin) Icons.Rounded.VerifiedUser else Icons.Rounded.Shield
                        )
                        StatusBadge(
                            text = "${myTeams.size.toFa()} تیم من",
                            color = InfinityCyan
                        )
                    }
                }
            }
        }

        // Quick Role Action Cards
        if (isAdmin) {
            Surface(
                onClick = onOpenAdminDashboard,
                shape = RoundedCornerShape(18.dp),
                color = ChampionGold.copy(alpha = 0.14f),
                border = BorderStroke(1.2.dp, ChampionGold.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("account_open_admin_dashboard")
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = ChampionGold, modifier = Modifier.size(28.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("پنل مدیریت TMPROCLUBS", style = MaterialTheme.typography.titleMedium, color = ChampionGold, fontWeight = FontWeight.Bold)
                        Text(
                            text = "ساخت و ویرایش رویدادها، آپلود کاور، مدیریت صفحه اصلی، تأیید تیم‌ها و ثبت نتایج رسمی",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = null, tint = ChampionGold)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CosmicCard(
                onClick = onOpenMyTeams,
                modifier = Modifier.weight(1f).testTag("account_my_teams_card")
            ) {
                Icon(Icons.Rounded.Groups, contentDescription = null, tint = PitchEmerald)
                Spacer(Modifier.height(6.dp))
                Text("داشبورد تیم‌های من", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Text("${myTeams.size.toFa()} تیم ثبت‌شده", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            CosmicCard(
                onClick = onOpenNotifications,
                modifier = Modifier.weight(1f).testTag("account_notifications_card")
            ) {
                Icon(Icons.Rounded.Notifications, contentDescription = null, tint = InfinityCyan)
                Spacer(Modifier.height(6.dp))
                Text("اعلان‌های من", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Text(
                    text = if (unreadNotifications > 0) "${unreadNotifications.toFa()} خوانده‌نشده" else "به‌روز است",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (unreadNotifications > 0) InfinityCyan else TextSecondary
                )
            }
        }

        // Manager Profile Form
        CosmicCard {
            Text("مشخصات مدیر تیم", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Spacer(Modifier.height(4.dp))
            Text(
                text = "اطلاعات شما به‌صورت امن در پایگاه داده ابری Supabase ذخیره شده و برای هماهنگی مسابقات استفاده می‌شود.",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = displayName,
                onValueChange = { if (it.length <= 60) displayName = it },
                label = { Text("نام نمایشی مدیر *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("profile_name_input")
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = eaId,
                onValueChange = { if (it.length <= 50) eaId = it },
                label = { Text("شناسه بازی (EA ID / PSN / Xbox)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("profile_ea_input")
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = contactHandle,
                onValueChange = { if (it.length <= 60) contactHandle = it },
                label = { Text("آیدی تلگرام یا راه ارتباطی (اختیاری)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("profile_contact_input")
            )

            if (validationError != null) {
                Spacer(Modifier.height(10.dp))
                ErrorBanner(validationError!!)
            }

            Spacer(Modifier.height(14.dp))
            Button(
                onClick = {
                    val clean = displayName.trim()
                    if (clean.length < 2) {
                        validationError = "نام نمایشی باید حداقل ۲ کاراکتر باشد."
                    } else {
                        validationError = null
                        onSaveProfile(clean, eaId.trim(), contactHandle.trim().takeIf { it.isNotEmpty() })
                    }
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("save_profile_button")
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("ذخیره مشخصات", fontWeight = FontWeight.Bold)
            }
        }

        // Sign Out
        OutlinedButton(
            onClick = onSignOut,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, AlertCrimson.copy(alpha = 0.65f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = AlertCrimson),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("sign_out_button")
        ) {
            Icon(Icons.Rounded.Logout, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("خروج از حساب کاربری", fontWeight = FontWeight.Bold)
        }

        Spacer(Modifier.height(20.dp))
    }
}
