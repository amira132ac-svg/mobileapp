package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.SupabaseClientManager
import com.example.data.SupabaseSessionUser
import com.example.data.toPersianErrorMessage
import com.example.ui.components.ErrorBanner
import com.example.ui.components.StatusBadge
import com.example.ui.components.toFa
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class AuthTab(val labelFa: String) {
    LOGIN("ورود به حساب"),
    REGISTER("ثبت‌نام حساب جدید")
}

private const val MSG_CONFIRM_LINK_SENT =
    "لینک تأیید حساب برای شما ارسال شد. لطفاً وارد ایمیل خود شوید و روی دکمه Confirm کلیک کنید."

private const val MSG_EMAIL_CONFIRMED_LOCALHOST_REASSURANCE =
    "ایمیل شما با موفقیت تأیید شد. اگر بعد از کلیک روی لینک با خطای localhost مواجه شدید، نگران نباشید؛ تأیید ایمیل انجام شده و مشکلی وجود ندارد. اکنون میتوانید وارد سایت شوید."

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    var selectedTab by remember { mutableStateOf(AuthTab.LOGIN) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }

    // Login state
    var loginEmail by remember { mutableStateOf("") }
    var loginPassword by remember { mutableStateOf("") }
    var showLoginPassword by remember { mutableStateOf(false) }

    // Register state
    var regDisplayName by remember { mutableStateOf("") }
    var regUsername by remember { mutableStateOf("") }
    var regEmail by remember { mutableStateOf("") }
    var regPassword by remember { mutableStateOf("") }
    var showRegPassword by remember { mutableStateOf(false) }

    // Email Confirmation Link verification state
    var pendingConfirmationEmail by remember { mutableStateOf<String?>(null) }
    var pendingPassword by remember { mutableStateOf("") }
    var pendingUsername by remember { mutableStateOf("") }
    var pendingDisplayName by remember { mutableStateOf("") }
    var isEmailVerifiedInSupabase by remember { mutableStateOf(false) }
    var confirmedSessionCandidate by remember { mutableStateOf<SupabaseSessionUser?>(null) }
    var isCheckingConfirmation by remember { mutableStateOf(false) }
    var resendCooldownSeconds by remember { mutableIntStateOf(0) }

    // Cooldown countdown timer (60 seconds)
    LaunchedEffect(resendCooldownSeconds) {
        if (resendCooldownSeconds > 0) {
            delay(1000L)
            resendCooldownSeconds -= 1
        }
    }

    // Automatically poll Supabase every 4 seconds while waiting for the user to click Confirm in their email
    LaunchedEffect(pendingConfirmationEmail, isEmailVerifiedInSupabase) {
        val emailToCheck = pendingConfirmationEmail
        if (emailToCheck != null && !isEmailVerifiedInSupabase && pendingPassword.isNotBlank()) {
            while (pendingConfirmationEmail == emailToCheck && !isEmailVerifiedInSupabase) {
                delay(4000L)
                val checkRes = SupabaseClientManager.checkEmailConfirmationStatus(
                    email = emailToCheck,
                    password = pendingPassword,
                    fallbackUsername = pendingUsername,
                    fallbackDisplayName = pendingDisplayName
                )
                if (checkRes is SupabaseClientManager.EmailConfirmationCheckResult.Confirmed) {
                    confirmedSessionCandidate = checkRes.session
                    isEmailVerifiedInSupabase = true
                    errorMessage = null
                    infoMessage = null
                }
            }
        }
    }

    // Also immediately re-check Supabase when the user returns to the app from their email/browser
    DisposableEffect(lifecycleOwner, pendingConfirmationEmail, isEmailVerifiedInSupabase) {
        val observer = LifecycleEventObserver { _, event ->
            val emailToCheck = pendingConfirmationEmail
            if (event == Lifecycle.Event.ON_RESUME &&
                emailToCheck != null &&
                !isEmailVerifiedInSupabase &&
                pendingPassword.isNotBlank()
            ) {
                scope.launch {
                    val checkRes = SupabaseClientManager.checkEmailConfirmationStatus(
                        email = emailToCheck,
                        password = pendingPassword,
                        fallbackUsername = pendingUsername,
                        fallbackDisplayName = pendingDisplayName
                    )
                    if (checkRes is SupabaseClientManager.EmailConfirmationCheckResult.Confirmed) {
                        confirmedSessionCandidate = checkRes.session
                        isEmailVerifiedInSupabase = true
                        errorMessage = null
                        infoMessage = null
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Supabase connection configuration dialog
    var isSupabaseConfigured by remember { mutableStateOf(SupabaseClientManager.isConfigured()) }
    var showConfigDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicVoid)
    ) {
        // Cosmic background hero image
        Image(
            painter = painterResource(R.drawable.banner_superleague_infinity),
            contentDescription = "پس‌زمینه سوپرلیگ اینفینیتی",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Transparent,
                            0.28f to CosmicVoid.copy(alpha = 0.78f),
                            0.50f to CosmicVoid,
                            1.0f to CosmicVoid
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .widthIn(max = 520.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top bar with Supabase connection status
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusBadge(
                    text = if (isSupabaseConfigured) "متصل به سرور Supabase" else "نیاز به تنظیم کلید Supabase",
                    color = if (isSupabaseConfigured) PitchEmerald else WarningAmber,
                    icon = if (isSupabaseConfigured) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff
                )

                TextButton(
                    onClick = { showConfigDialog = true },
                    modifier = Modifier.testTag("open_supabase_config_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SettingsEthernet,
                        contentDescription = "تنظیمات اتصال Supabase",
                        tint = InfinityCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("تنظیمات سرور", color = InfinityCyan, style = MaterialTheme.typography.labelLarge)
                }
            }

            // Brand Emblem & Title
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    shadowElevation = 16.dp,
                    border = BorderStroke(2.dp, InfinityCyan.copy(alpha = 0.75f)),
                    color = TmDeepBlue
                ) {
                    Image(
                        painter = painterResource(R.drawable.tm_brand_logo),
                        contentDescription = "لوگوی رسمی TM ProClubs",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(80.dp)
                    )
                }

                Text(
                    text = "TMPROCLUBS",
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 30.sp,
                    letterSpacing = 3.sp,
                    color = TextPrimary
                )

                Text(
                    text = "SUPERLEAGUE INFINITY",
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp,
                    letterSpacing = 4.sp,
                    color = InfinityCyan
                )

                Text(
                    text = "پلتفرم رسمی مدیریت رقابت‌ها، ثبت‌نام تیم‌ها و سوپرلیگ پروکلابز",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )
            }

            if (!isSupabaseConfigured) {
                Surface(
                    onClick = { showConfigDialog = true },
                    shape = RoundedCornerShape(16.dp),
                    color = WarningAmber.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Rounded.Storage, contentDescription = null, tint = WarningAmber)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "اتصال پروژه Supabase شما",
                                style = MaterialTheme.typography.titleSmall,
                                color = WarningAmber,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "برای فعال‌سازی ثبت‌نام و دیتابیس، آدرس پروژه (SUPABASE_URL) و کلید (SUPABASE_ANON_KEY) را در پنل Secrets یا از این بخش وارد کنید.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary
                            )
                        }
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = null, tint = WarningAmber)
                    }
                }
            }

            val confirmingEmail = pendingConfirmationEmail
            if (confirmingEmail != null) {
                // --- DEDICATED EMAIL CONFIRMATION LINK & LOCALHOST REASSURANCE SCREEN ---
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = CosmicSurface.copy(alpha = 0.96f),
                    border = BorderStroke(
                        1.5.dp,
                        if (isEmailVerifiedInSupabase) PitchEmerald.copy(alpha = 0.75f)
                        else InfinityCyan.copy(alpha = 0.65f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("email_confirmation_card")
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isEmailVerifiedInSupabase) PitchEmerald.copy(alpha = 0.16f)
                                    else InfinityCyan.copy(alpha = 0.15f)
                                )
                                .border(
                                    1.2.dp,
                                    if (isEmailVerifiedInSupabase) PitchEmerald.copy(alpha = 0.6f)
                                    else InfinityCyan.copy(alpha = 0.5f),
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isEmailVerifiedInSupabase) Icons.Rounded.Verified else Icons.Rounded.MarkEmailUnread,
                                contentDescription = null,
                                tint = if (isEmailVerifiedInSupabase) PitchEmerald else InfinityCyan,
                                modifier = Modifier.size(32.dp)
                            )
                        }

                        Text(
                            text = if (isEmailVerifiedInSupabase) "تأیید ایمیل با موفقیت انجام شد" else "در انتظار تأیید ایمیل",
                            style = MaterialTheme.typography.titleLarge,
                            color = if (isEmailVerifiedInSupabase) PitchEmerald else TextPrimary,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )

                        // Display user's email chip
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CosmicNavy,
                            border = BorderStroke(1.dp, CosmicBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Email,
                                    contentDescription = null,
                                    tint = InfinityCyan,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = confirmingEmail,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = InfinityCyan,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        if (isEmailVerifiedInSupabase) {
                            // Confirmed in Supabase: show exact required reassurance message & login redirect button
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = PitchEmerald.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, PitchEmerald.copy(alpha = 0.55f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = PitchEmerald,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Text(
                                        text = MSG_EMAIL_CONFIRMED_LOCALHOST_REASSURANCE,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextPrimary,
                                        textAlign = TextAlign.Start
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    // Redirect user to the login page pre-filled with their confirmed email
                                    loginEmail = confirmingEmail
                                    loginPassword = pendingPassword
                                    pendingConfirmationEmail = null
                                    isEmailVerifiedInSupabase = false
                                    errorMessage = null
                                    infoMessage = MSG_EMAIL_CONFIRMED_LOCALHOST_REASSURANCE
                                    selectedTab = AuthTab.LOGIN
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PitchEmerald,
                                    contentColor = Color.Black
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("go_to_login_after_confirm_button")
                            ) {
                                Icon(Icons.Rounded.Login, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("ورود به حساب کاربری", fontWeight = FontWeight.Bold)
                            }
                        } else {
                            // Pending confirmation: show exact required confirmation link sent message
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = TmRoyalBlue.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, InfinityCyan.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = MSG_CONFIRM_LINK_SENT,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Medium,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = "نکته: اگر پس از کلیک روی دکمه Confirm در ایمیل، صفحه مرورگر با آدرس localhost باز شد و خطا نشان داد، نگران نباشید؛ کافی است به همین صفحه برگردید و دکمه «بررسی وضعیت تأیید ایمیل» را بزنید.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }

                            if (errorMessage != null) {
                                ErrorBanner(message = errorMessage!!)
                            }

                            if (infoMessage != null) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = PitchEmerald.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, PitchEmerald.copy(alpha = 0.5f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = PitchEmerald)
                                        Text(
                                            text = infoMessage!!,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextPrimary
                                        )
                                    }
                                }
                            }

                            // Check actual confirmation status in Supabase
                            Button(
                                onClick = {
                                    errorMessage = null
                                    infoMessage = null
                                    isCheckingConfirmation = true
                                    scope.launch {
                                        val checkRes = SupabaseClientManager.checkEmailConfirmationStatus(
                                            email = confirmingEmail,
                                            password = pendingPassword,
                                            fallbackUsername = pendingUsername,
                                            fallbackDisplayName = pendingDisplayName
                                        )
                                        isCheckingConfirmation = false
                                        when (checkRes) {
                                            is SupabaseClientManager.EmailConfirmationCheckResult.Confirmed -> {
                                                confirmedSessionCandidate = checkRes.session
                                                isEmailVerifiedInSupabase = true
                                                errorMessage = null
                                                infoMessage = null
                                            }
                                            is SupabaseClientManager.EmailConfirmationCheckResult.NotConfirmedYet -> {
                                                errorMessage = "ایمیل شما هنوز در Supabase تأیید نشده است. لطفاً وارد ایمیل خود شوید و روی دکمه Confirm کلیک کنید."
                                            }
                                            is SupabaseClientManager.EmailConfirmationCheckResult.Error -> {
                                                errorMessage = checkRes.message
                                            }
                                        }
                                    }
                                },
                                enabled = !isCheckingConfirmation && !isLoading,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = TmRoyalBlue,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("check_email_confirmation_button")
                            ) {
                                if (isCheckingConfirmation) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        color = Color.White,
                                        strokeWidth = 2.5.dp
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text("در حال استعلام از سرور Supabase...")
                                } else {
                                    Icon(Icons.Rounded.MarkEmailRead, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("روی لینک Confirm کلیک کردم (بررسی وضعیت)", fontWeight = FontWeight.Bold)
                                }
                            }

                            // Resend confirmation link + Return to login page
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = {
                                        errorMessage = null
                                        infoMessage = null
                                        isLoading = true
                                        scope.launch {
                                            try {
                                                SupabaseClientManager.resendConfirmationLink(confirmingEmail)
                                                isLoading = false
                                                resendCooldownSeconds = 60
                                                infoMessage = MSG_CONFIRM_LINK_SENT
                                            } catch (e: Exception) {
                                                isLoading = false
                                                errorMessage = toPersianErrorMessage(e)
                                            }
                                        }
                                    },
                                    enabled = !isLoading && !isCheckingConfirmation && resendCooldownSeconds == 0,
                                    modifier = Modifier.testTag("resend_confirmation_link_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    if (resendCooldownSeconds > 0) {
                                        Text("ارسال مجدد لینک (${resendCooldownSeconds.toFa()} ثانیه)")
                                    } else {
                                        Text("ارسال مجدد لینک تأیید", fontWeight = FontWeight.Bold)
                                    }
                                }

                                TextButton(
                                    onClick = {
                                        loginEmail = confirmingEmail
                                        loginPassword = pendingPassword
                                        pendingConfirmationEmail = null
                                        isEmailVerifiedInSupabase = false
                                        errorMessage = null
                                        infoMessage = null
                                        selectedTab = AuthTab.LOGIN
                                    },
                                    enabled = !isLoading && !isCheckingConfirmation,
                                    modifier = Modifier.testTag("back_to_login_button")
                                ) {
                                    Text("ورود به حساب کاربری", color = InfinityCyan, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            } else {
                // --- LOGIN & REGISTRATION TABS ---
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = CosmicSurface.copy(alpha = 0.95f),
                    border = BorderStroke(1.dp, CosmicBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        PrimaryTabRow(
                            selectedTabIndex = selectedTab.ordinal,
                            containerColor = CosmicNavy,
                            contentColor = InfinityCyan,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            AuthTab.entries.forEach { tab ->
                                Tab(
                                    selected = selectedTab == tab,
                                    onClick = {
                                        selectedTab = tab
                                        errorMessage = null
                                        infoMessage = null
                                    },
                                    text = {
                                        Text(
                                            text = tab.labelFa,
                                            fontWeight = if (selectedTab == tab) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    modifier = Modifier.testTag("auth_tab_${tab.name.lowercase()}")
                                )
                            }
                        }

                        if (errorMessage != null) {
                            ErrorBanner(message = errorMessage!!)
                        }

                        if (infoMessage != null) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = PitchEmerald.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, PitchEmerald.copy(alpha = 0.55f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = PitchEmerald)
                                    Text(
                                        text = infoMessage!!,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextPrimary
                                    )
                                }
                            }
                        }

                        when (selectedTab) {
                            AuthTab.LOGIN -> {
                                OutlinedTextField(
                                    value = loginEmail,
                                    onValueChange = { loginEmail = it },
                                    label = { Text("ایمیل") },
                                    placeholder = { Text("example@gmail.com") },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Email, contentDescription = null, tint = InfinityCyan)
                                    },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("login_email_input")
                                )

                                OutlinedTextField(
                                    value = loginPassword,
                                    onValueChange = { loginPassword = it },
                                    label = { Text("رمز عبور") },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = InfinityCyan)
                                    },
                                    trailingIcon = {
                                        IconButton(onClick = { showLoginPassword = !showLoginPassword }) {
                                            Icon(
                                                imageVector = if (showLoginPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                contentDescription = "نمایش رمز عبور"
                                            )
                                        }
                                    },
                                    visualTransformation = if (showLoginPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("login_password_input")
                                )

                                Button(
                                    onClick = {
                                        val cleanEmail = loginEmail.trim().lowercase()
                                        if (cleanEmail.length < 3 || !cleanEmail.contains("@")) {
                                            errorMessage = "لطفاً ایمیل معتبر خود را وارد کنید."
                                            return@Button
                                        }
                                        if (loginPassword.length < 6) {
                                            errorMessage = "رمز عبور باید حداقل ۶ کاراکتر باشد."
                                            return@Button
                                        }
                                        errorMessage = null
                                        infoMessage = null
                                        isLoading = true
                                        scope.launch {
                                            try {
                                                SupabaseClientManager.signInWithCredentials(
                                                    context = context,
                                                    identifier = cleanEmail,
                                                    password = loginPassword
                                                )
                                                isLoading = false
                                                onAuthSuccess()
                                            } catch (e: Exception) {
                                                isLoading = false
                                                val msgLower = e.message?.lowercase().orEmpty()
                                                if ("email not confirmed" in msgLower || "email_not_confirmed" in msgLower) {
                                                    pendingConfirmationEmail = cleanEmail
                                                    pendingPassword = loginPassword
                                                    isEmailVerifiedInSupabase = false
                                                    errorMessage = "ایمیل شما هنوز تأیید نشده است. لطفاً وارد ایمیل خود شوید و روی دکمه Confirm کلیک کنید یا گزینه ارسال مجدد لینک تأیید را بزنید."
                                                } else {
                                                    errorMessage = toPersianErrorMessage(e)
                                                }
                                            }
                                        }
                                    },
                                    enabled = !isLoading,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = TmRoyalBlue,
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("login_submit_button")
                                ) {
                                    if (isLoading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(22.dp),
                                            color = Color.White,
                                            strokeWidth = 2.5.dp
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text("در حال ورود...")
                                    } else {
                                        Icon(Icons.Rounded.Login, contentDescription = null, modifier = Modifier.size(20.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("ورود به حساب کاربری", fontWeight = FontWeight.Bold)
                                    }
                                }

                                // Helper button for users who clicked Confirm link in email and saw localhost error
                                TextButton(
                                    onClick = {
                                        val cleanEmail = loginEmail.trim().lowercase()
                                        if (!cleanEmail.contains("@") || !cleanEmail.contains(".")) {
                                            errorMessage = "لطفاً ایمیل و رمز عبور خود را در کادرهای بالا وارد کنید تا وضعیت تأیید ایمیل از سرور Supabase استعلام شود."
                                            return@TextButton
                                        }
                                        if (loginPassword.length < 6) {
                                            errorMessage = "لطفاً رمز عبور خود را نیز وارد کنید تا وضعیت تأیید ایمیل بررسی شود."
                                            return@TextButton
                                        }
                                        errorMessage = null
                                        infoMessage = null
                                        isLoading = true
                                        scope.launch {
                                            val checkRes = SupabaseClientManager.checkEmailConfirmationStatus(
                                                email = cleanEmail,
                                                password = loginPassword
                                            )
                                            isLoading = false
                                            when (checkRes) {
                                                is SupabaseClientManager.EmailConfirmationCheckResult.Confirmed -> {
                                                    infoMessage = MSG_EMAIL_CONFIRMED_LOCALHOST_REASSURANCE
                                                }
                                                is SupabaseClientManager.EmailConfirmationCheckResult.NotConfirmedYet -> {
                                                    pendingConfirmationEmail = cleanEmail
                                                    pendingPassword = loginPassword
                                                    isEmailVerifiedInSupabase = false
                                                    errorMessage = "ایمیل شما هنوز تأیید نشده است. می‌توانید لینک تأیید را مجدداً ارسال کنید."
                                                }
                                                is SupabaseClientManager.EmailConfirmationCheckResult.Error -> {
                                                    errorMessage = checkRes.message
                                                }
                                            }
                                        }
                                    },
                                    enabled = !isLoading,
                                    modifier = Modifier.align(Alignment.CenterHorizontally)
                                ) {
                                    Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp), tint = InfinityCyan)
                                    Spacer(Modifier.width(6.dp))
                                    Text("بررسی وضعیت تأیید ایمیل / ارسال مجدد لینک", color = InfinityCyan)
                                }
                            }

                            AuthTab.REGISTER -> {
                                OutlinedTextField(
                                    value = regDisplayName,
                                    onValueChange = { if (it.length <= 50) regDisplayName = it },
                                    label = { Text("نام و نام خانوادگی / نام مدیر تیم *") },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Badge, contentDescription = null, tint = InfinityCyan)
                                    },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("register_display_name_input")
                                )

                                OutlinedTextField(
                                    value = regEmail,
                                    onValueChange = { if (it.length <= 80) regEmail = it },
                                    label = { Text("ایمیل *") },
                                    placeholder = { Text("example@gmail.com") },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Email, contentDescription = null, tint = InfinityCyan)
                                    },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("register_email_input")
                                )

                                OutlinedTextField(
                                    value = regUsername,
                                    onValueChange = { if (it.length <= 32) regUsername = it },
                                    label = { Text("نام کاربری (اختیاری)") },
                                    placeholder = { Text("مثال: manager_tm") },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.AlternateEmail, contentDescription = null, tint = InfinityCyan)
                                    },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("register_username_input")
                                )

                                OutlinedTextField(
                                    value = regPassword,
                                    onValueChange = { regPassword = it },
                                    label = { Text("رمز عبور (حداقل ۶ کاراکتر) *") },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = InfinityCyan)
                                    },
                                    trailingIcon = {
                                        IconButton(onClick = { showRegPassword = !showRegPassword }) {
                                            Icon(
                                                imageVector = if (showRegPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                contentDescription = "نمایش رمز عبور"
                                            )
                                        }
                                    },
                                    visualTransformation = if (showRegPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("register_password_input")
                                )

                                Button(
                                    onClick = {
                                        val cleanDisplay = regDisplayName.trim()
                                        val cleanEmail = regEmail.trim().lowercase()
                                        val cleanUser = regUsername.trim().lowercase()

                                        if (cleanDisplay.length < 2) {
                                            errorMessage = "نام نمایشی باید حداقل ۲ کاراکتر باشد."
                                            return@Button
                                        }
                                        if (!cleanEmail.contains("@") || !cleanEmail.contains(".")) {
                                            errorMessage = "لطفاً یک آدرس ایمیل معتبر وارد کنید."
                                            return@Button
                                        }
                                        if (regPassword.length < 6) {
                                            errorMessage = "رمز عبور باید حداقل ۶ کاراکتر باشد."
                                            return@Button
                                        }

                                        errorMessage = null
                                        infoMessage = null
                                        isLoading = true
                                        scope.launch {
                                            try {
                                                when (
                                                    val outcome = SupabaseClientManager.signUpWithCredentials(
                                                        context = context,
                                                        email = cleanEmail,
                                                        username = cleanUser,
                                                        displayName = cleanDisplay,
                                                        password = regPassword
                                                    )
                                                ) {
                                                    is SupabaseClientManager.SignUpOutcome.LoggedIn -> {
                                                        isLoading = false
                                                        onAuthSuccess()
                                                    }
                                                    is SupabaseClientManager.SignUpOutcome.ConfirmationLinkSent -> {
                                                        isLoading = false
                                                        pendingConfirmationEmail = outcome.email
                                                        pendingPassword = regPassword
                                                        pendingUsername = cleanUser
                                                        pendingDisplayName = cleanDisplay
                                                        isEmailVerifiedInSupabase = false
                                                        confirmedSessionCandidate = null
                                                        resendCooldownSeconds = 60
                                                    }
                                                }
                                            } catch (e: Exception) {
                                                isLoading = false
                                                errorMessage = toPersianErrorMessage(e)
                                            }
                                        }
                                    },
                                    enabled = !isLoading,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = PitchEmerald,
                                        contentColor = Color.Black
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("register_submit_button")
                                ) {
                                    if (isLoading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(22.dp),
                                            color = Color.Black,
                                            strokeWidth = 2.5.dp
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text("در حال ثبت‌نام و ارسال لینک تأیید...")
                                    } else {
                                        Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(20.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("ثبت‌نام و دریافت لینک تأیید ایمیل", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Text(
                text = "بدون نیاز به تحریم‌شکن یا سرویس‌های گوگل • متصل به پایگاه داده ابری Supabase",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
                textAlign = TextAlign.Center
            )
        }
    }

    if (showConfigDialog) {
        SupabaseConfigDialog(
            onDismiss = { showConfigDialog = false },
            onSaved = {
                isSupabaseConfigured = SupabaseClientManager.isConfigured()
                showConfigDialog = false
                infoMessage = "اطلاعات اتصال Supabase با موفقیت ذخیره شد."
            }
        )
    }
}

@Composable
private fun SupabaseConfigDialog(
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var urlInput by remember { mutableStateOf(SupabaseClientManager.getConfiguredUrl()) }
    var anonKeyInput by remember { mutableStateOf(SupabaseClientManager.getConfiguredAnonKey()) }
    var dialogError by remember { mutableStateOf<String?>(null) }
    var testSuccessMsg by remember { mutableStateOf<String?>(null) }
    var isTesting by remember { mutableStateOf(false) }
    var copiedNotice by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CosmicSurface,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Rounded.SettingsEthernet, contentDescription = null, tint = InfinityCyan)
                Text("تنظیمات اتصال به Supabase", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "۱. وارد پنل Supabase پروژه خود شوید و از بخش Project Settings -> API، مقدار Project URL و کلید anon public را کپی کنید:",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                OutlinedTextField(
                    value = urlInput,
                    onValueChange = {
                        urlInput = it
                        dialogError = null
                        testSuccessMsg = null
                    },
                    label = { Text("Project URL (SUPABASE_URL)") },
                    placeholder = { Text("https://xxxx.supabase.co") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("supabase_url_input")
                )

                OutlinedTextField(
                    value = anonKeyInput,
                    onValueChange = {
                        anonKeyInput = it
                        dialogError = null
                        testSuccessMsg = null
                    },
                    label = { Text("Anon Public Key (SUPABASE_ANON_KEY)") },
                    placeholder = { Text("eyJhbGciOiJIUzI1NiIsInR5cCI...") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("supabase_key_input")
                )

                OutlinedButton(
                    onClick = {
                        dialogError = null
                        testSuccessMsg = null
                        isTesting = true
                        scope.launch {
                            val res = SupabaseClientManager.testConnection(urlInput, anonKeyInput)
                            isTesting = false
                            res.onSuccess { msg ->
                                testSuccessMsg = msg
                            }.onFailure { err ->
                                dialogError = toPersianErrorMessage(err)
                            }
                        }
                    },
                    enabled = !isTesting,
                    modifier = Modifier.fillMaxWidth().testTag("test_supabase_connection_button")
                ) {
                    if (isTesting) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = InfinityCyan)
                        Spacer(Modifier.width(8.dp))
                        Text("در حال تست اتصال به سرور...")
                    } else {
                        Icon(Icons.Rounded.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp), tint = InfinityCyan)
                        Spacer(Modifier.width(8.dp))
                        Text("تست اتصال به سرور Supabase", color = InfinityCyan)
                    }
                }

                if (testSuccessMsg != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = PitchEmerald.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, PitchEmerald.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = testSuccessMsg!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (dialogError != null) {
                    ErrorBanner(dialogError!!)
                }

                HorizontalDivider(color = CosmicBorder)

                Text(
                    text = "۲. اسکریپت زیر را در بخش SQL Editor پنل Supabase اجرا (Run) کنید تا تمام جداول مسابقات، ثبت‌نام تیم‌ها و اعلان‌های ادمین ساخته شوند:",
                    style = MaterialTheme.typography.bodySmall,
                    color = InfinityCyan
                )

                OutlinedButton(
                    onClick = {
                        val sqlText = try {
                            context.assets.open("supabase_schema.sql").bufferedReader().use { it.readText() }
                        } catch (_: Exception) {
                            "-- فایل کامل supabase_schema.sql در ریشه پروژه قرار دارد."
                        }
                        clipboard.setText(AnnotatedString(sqlText))
                        copiedNotice = true
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (copiedNotice) "اسکریپت کامل SQL کپی شد!" else "کپی کد کامل SQL برای Supabase SQL Editor")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    dialogError = null
                    isTesting = true
                    scope.launch {
                        val res = SupabaseClientManager.testConnection(urlInput, anonKeyInput)
                        isTesting = false
                        res.onSuccess {
                            SupabaseClientManager.saveCustomCredentials(context, urlInput, anonKeyInput)
                            onSaved()
                        }.onFailure { err ->
                            dialogError = toPersianErrorMessage(err)
                        }
                    }
                },
                enabled = !isTesting,
                colors = ButtonDefaults.buttonColors(containerColor = TmRoyalBlue, contentColor = Color.White),
                modifier = Modifier.testTag("save_supabase_config_button")
            ) {
                Text("تأیید و ذخیره اتصال", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("بستن", color = TextSecondary)
            }
        }
    )
}
