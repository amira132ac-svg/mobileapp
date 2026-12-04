package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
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
import com.example.data.PlatformType
import com.example.data.SupabaseClientManager
import com.example.data.SupabaseSessionUser
import com.example.data.toPersianErrorMessage
import com.example.ui.components.ErrorBanner
import com.example.ui.components.toFa
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class AuthTab(val labelFa: String) {
    LOGIN("ورود به حساب"),
    REGISTER("ثبت‌نام")
}

private const val MSG_CONFIRM_LINK_SENT =
    "لینک تأیید حساب برای شما ارسال شد. لطفاً وارد ایمیل خود شوید و روی دکمه Confirm کلیک کنید."

private const val MSG_EMAIL_CONFIRMED_LOCALHOST_REASSURANCE =
    "ایمیل شما با موفقیت تأیید شد. اگر بعد از کلیک روی لینک با خطای localhost مواجه شدید، نگران نباشید؛ تأیید ایمیل انجام شده و مشکلی وجود ندارد. اکنون می‌توانید وارد حساب کاربری خود شوید."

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

    // Register state (1. نام، نام خانوادگی، گیمرتگ، پلتفرم بازی، ایمیل و رمز عبور)
    var regFirstName by remember { mutableStateOf("") }
    var regLastName by remember { mutableStateOf("") }
    var regGamertag by remember { mutableStateOf("") }
    var regPlatform by remember { mutableStateOf(PlatformType.PS5) }
    var regEmail by remember { mutableStateOf("") }
    var regPassword by remember { mutableStateOf("") }
    var showRegPassword by remember { mutableStateOf(false) }

    // Email confirmation link verification state
    var pendingConfirmationEmail by remember { mutableStateOf<String?>(null) }
    var pendingPassword by remember { mutableStateOf("") }
    var pendingFirstName by remember { mutableStateOf("") }
    var pendingLastName by remember { mutableStateOf("") }
    var pendingGamertag by remember { mutableStateOf("") }
    var pendingPlatform by remember { mutableStateOf(PlatformType.PS5.name) }
    var isEmailVerifiedInSupabase by remember { mutableStateOf(false) }
    var confirmedSessionCandidate by remember { mutableStateOf<SupabaseSessionUser?>(null) }
    var isCheckingConfirmation by remember { mutableStateOf(false) }
    var resendCooldownSeconds by remember { mutableIntStateOf(0) }

    LaunchedEffect(resendCooldownSeconds) {
        if (resendCooldownSeconds > 0) {
            delay(1000L)
            resendCooldownSeconds -= 1
        }
    }

    // Poll Supabase confirmation status while awaiting email verification click
    LaunchedEffect(pendingConfirmationEmail, isEmailVerifiedInSupabase) {
        val emailToCheck = pendingConfirmationEmail
        if (emailToCheck != null && !isEmailVerifiedInSupabase && pendingPassword.isNotBlank()) {
            while (pendingConfirmationEmail == emailToCheck && !isEmailVerifiedInSupabase) {
                delay(4000L)
                val checkRes = SupabaseClientManager.checkEmailConfirmationStatus(
                    email = emailToCheck,
                    password = pendingPassword,
                    fallbackUsername = pendingGamertag,
                    fallbackDisplayName = "$pendingFirstName $pendingLastName".trim(),
                    fallbackFirstName = pendingFirstName,
                    fallbackLastName = pendingLastName,
                    fallbackGamertag = pendingGamertag,
                    fallbackPlatform = pendingPlatform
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

    // Re-check immediately when user returns from email client / browser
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
                        fallbackUsername = pendingGamertag,
                        fallbackDisplayName = "$pendingFirstName $pendingLastName".trim(),
                        fallbackFirstName = pendingFirstName,
                        fallbackLastName = pendingLastName,
                        fallbackGamertag = pendingGamertag,
                        fallbackPlatform = pendingPlatform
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicVoid)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 28.dp)
                .widthIn(max = 480.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            // Editorial Official TMPROCLUBS Masthead
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(top = 8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = CosmicSurface,
                    border = BorderStroke(1.dp, CosmicBorder),
                    shadowElevation = 6.dp
                ) {
                    Image(
                        painter = painterResource(R.drawable.tm_brand_logo),
                        contentDescription = "لوگوی رسمی TMPROCLUBS",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(20.dp))
                    )
                }

                Text(
                    text = "TMPROCLUBS",
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 30.sp,
                    letterSpacing = 3.5.sp,
                    color = TextPrimary
                )

                Surface(
                    shape = RoundedCornerShape(50),
                    color = CosmicSurface,
                    border = BorderStroke(1.dp, CosmicBorder)
                ) {
                    Text(
                        text = "OFFICIAL FOOTBALL & ESPORTS PLATFORM",
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.sp,
                        letterSpacing = 1.6.sp,
                        color = InfinityCyan,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                    )
                }

                Text(
                    text = "پلتفرم رسمی مسابقات، لیگ‌ها و مدیریت باشگاه‌های پروکلابز",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )
            }

            val confirmingEmail = pendingConfirmationEmail
            if (confirmingEmail != null) {
                // Dedicated Email Verification Card
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = CosmicSurface,
                    border = BorderStroke(
                        1.dp,
                        if (isEmailVerifiedInSupabase) PitchEmerald.copy(alpha = 0.65f) else CosmicBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("email_confirmation_card")
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isEmailVerifiedInSupabase) PitchEmerald.copy(alpha = 0.14f)
                                    else TmRoyalBlue.copy(alpha = 0.16f)
                                )
                                .border(
                                    1.dp,
                                    if (isEmailVerifiedInSupabase) PitchEmerald.copy(alpha = 0.55f)
                                    else TmRoyalBlue.copy(alpha = 0.55f),
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isEmailVerifiedInSupabase) Icons.Rounded.Verified else Icons.Rounded.MarkEmailUnread,
                                contentDescription = null,
                                tint = if (isEmailVerifiedInSupabase) PitchEmerald else InfinityCyan,
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        Text(
                            text = if (isEmailVerifiedInSupabase) "تأیید ایمیل با موفقیت انجام شد" else "در انتظار تأیید ایمیل",
                            style = MaterialTheme.typography.titleLarge,
                            color = if (isEmailVerifiedInSupabase) PitchEmerald else TextPrimary,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )

                        Surface(
                            shape = RoundedCornerShape(10.dp),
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
                                    color = TextPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        if (isEmailVerifiedInSupabase) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = PitchEmerald.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, PitchEmerald.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = PitchEmerald,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Text(
                                        text = MSG_EMAIL_CONFIRMED_LOCALHOST_REASSURANCE,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextPrimary
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    loginEmail = confirmingEmail
                                    loginPassword = pendingPassword
                                    pendingConfirmationEmail = null
                                    isEmailVerifiedInSupabase = false
                                    errorMessage = null
                                    infoMessage = MSG_EMAIL_CONFIRMED_LOCALHOST_REASSURANCE
                                    selectedTab = AuthTab.LOGIN
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PitchEmerald,
                                    contentColor = Color.Black
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("go_to_login_after_confirm_button")
                            ) {
                                Icon(Icons.Rounded.Login, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("ورود به حساب کاربری", fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = CosmicNavy,
                                border = BorderStroke(1.dp, CosmicBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = MSG_CONFIRM_LINK_SENT,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextPrimary,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = "اگر پس از کلیک روی Confirm در ایمیل صفحه مرورگر خطای localhost داد، نگران نباشید؛ به برنامه برگردید و دکمه بررسی وضعیت را بزنید.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }

                            AnimatedVisibility(visible = errorMessage != null) {
                                errorMessage?.let { ErrorBanner(message = it) }
                            }

                            AnimatedVisibility(visible = infoMessage != null) {
                                infoMessage?.let { InfoNoticeBanner(message = it) }
                            }

                            Button(
                                onClick = {
                                    errorMessage = null
                                    infoMessage = null
                                    isCheckingConfirmation = true
                                    scope.launch {
                                        val checkRes = SupabaseClientManager.checkEmailConfirmationStatus(
                                            email = confirmingEmail,
                                            password = pendingPassword,
                                            fallbackUsername = pendingGamertag,
                                            fallbackDisplayName = "$pendingFirstName $pendingLastName".trim(),
                                            fallbackFirstName = pendingFirstName,
                                            fallbackLastName = pendingLastName,
                                            fallbackGamertag = pendingGamertag,
                                            fallbackPlatform = pendingPlatform
                                        )
                                        isCheckingConfirmation = false
                                        when (checkRes) {
                                            is SupabaseClientManager.EmailConfirmationCheckResult.Confirmed -> {
                                                confirmedSessionCandidate = checkRes.session
                                                isEmailVerifiedInSupabase = true
                                            }
                                            is SupabaseClientManager.EmailConfirmationCheckResult.NotConfirmedYet -> {
                                                errorMessage = "ایمیل شما هنوز تأیید نشده است. لطفاً روی لینک Confirm داخل ایمیل خود کلیک کنید."
                                            }
                                            is SupabaseClientManager.EmailConfirmationCheckResult.Error -> {
                                                errorMessage = checkRes.message
                                            }
                                        }
                                    }
                                },
                                enabled = !isCheckingConfirmation && !isLoading,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = TmRoyalBlue,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("check_email_confirmation_button")
                            ) {
                                if (isCheckingConfirmation) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text("در حال بررسی وضعیت...")
                                } else {
                                    Icon(Icons.Rounded.MarkEmailRead, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("روی لینک Confirm کلیک کردم", fontWeight = FontWeight.Bold)
                                }
                            }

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
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (resendCooldownSeconds > 0) {
                                            "ارسال مجدد (${resendCooldownSeconds.toFa()} ثانیه)"
                                        } else {
                                            "ارسال مجدد لینک"
                                        }
                                    )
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
                                    Text("بازگشت به ورود", color = InfinityCyan)
                                }
                            }
                        }
                    }
                }
            } else {
                // Main Login / Register Card
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = CosmicSurface,
                    border = BorderStroke(1.dp, CosmicBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Clean Segmented Switch
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CosmicNavy,
                            border = BorderStroke(1.dp, CosmicBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                AuthTab.entries.forEach { tab ->
                                    val isSelected = selectedTab == tab
                                    Surface(
                                        onClick = {
                                            if (!isLoading) {
                                                selectedTab = tab
                                                errorMessage = null
                                                infoMessage = null
                                            }
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isSelected) TmRoyalBlue else Color.Transparent,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .testTag("auth_tab_${tab.name.lowercase()}")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = tab.labelFa,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isSelected) Color.White else TextSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = errorMessage != null,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            errorMessage?.let { ErrorBanner(message = it) }
                        }

                        AnimatedVisibility(
                            visible = infoMessage != null,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            infoMessage?.let { InfoNoticeBanner(message = it) }
                        }

                        when (selectedTab) {
                            AuthTab.LOGIN -> {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    OutlinedTextField(
                                        value = loginEmail,
                                        onValueChange = {
                                            loginEmail = it
                                            errorMessage = null
                                        },
                                        label = { Text("ایمیل") },
                                        placeholder = { Text("name@example.com") },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.Email, contentDescription = null, tint = TextSecondary)
                                        },
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Email,
                                            imeAction = ImeAction.Next
                                        ),
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("login_email_input")
                                    )

                                    OutlinedTextField(
                                        value = loginPassword,
                                        onValueChange = {
                                            loginPassword = it
                                            errorMessage = null
                                        },
                                        label = { Text("رمز عبور") },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = TextSecondary)
                                        },
                                        trailingIcon = {
                                            IconButton(onClick = { showLoginPassword = !showLoginPassword }) {
                                                Icon(
                                                    imageVector = if (showLoginPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                    contentDescription = "نمایش یا مخفی کردن رمز عبور"
                                                )
                                            }
                                        },
                                        visualTransformation = if (showLoginPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Password,
                                            imeAction = ImeAction.Done
                                        ),
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("login_password_input")
                                    )

                                    Spacer(Modifier.height(2.dp))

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
                                                        errorMessage = "ایمیل شما هنوز تأیید نشده است. لطفاً وارد ایمیل خود شوید و روی لینک تأیید کلیک کنید."
                                                    } else {
                                                        errorMessage = toPersianErrorMessage(e)
                                                    }
                                                }
                                            }
                                        },
                                        enabled = !isLoading,
                                        shape = RoundedCornerShape(12.dp),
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
                                                modifier = Modifier.size(20.dp),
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

                                    TextButton(
                                        onClick = {
                                            val cleanEmail = loginEmail.trim().lowercase()
                                            if (!cleanEmail.contains("@") || !cleanEmail.contains(".")) {
                                                errorMessage = "برای بررسی وضعیت تأیید ایمیل، ابتدا ایمیل و رمز عبور خود را وارد کنید."
                                                return@TextButton
                                            }
                                            if (loginPassword.length < 6) {
                                                errorMessage = "لطفاً رمز عبور خود را نیز وارد کنید."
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
                                        Icon(
                                            Icons.Rounded.VerifiedUser,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                            tint = InfinityCyan
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("بررسی وضعیت تأیید ایمیل", color = InfinityCyan)
                                    }
                                }
                            }

                            AuthTab.REGISTER -> {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedTextField(
                                            value = regFirstName,
                                            onValueChange = { if (it.length <= 35) regFirstName = it },
                                            label = { Text("نام *") },
                                            leadingIcon = {
                                                Icon(Icons.Rounded.Person, contentDescription = null, tint = TextSecondary)
                                            },
                                            singleLine = true,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("register_first_name_input")
                                        )
                                        OutlinedTextField(
                                            value = regLastName,
                                            onValueChange = { if (it.length <= 40) regLastName = it },
                                            label = { Text("نام خانوادگی *") },
                                            singleLine = true,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("register_last_name_input")
                                        )
                                    }

                                    OutlinedTextField(
                                        value = regGamertag,
                                        onValueChange = { if (it.length <= 40) regGamertag = it },
                                        label = { Text("گیمرتگ (Gamer Tag) *") },
                                        placeholder = { Text("شناسه بازی PSN / Xbox / EA ID") },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.SportsEsports, contentDescription = null, tint = InfinityCyan)
                                        },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("register_gamertag_input")
                                    )

                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = "پلتفرم بازی *",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = TextSecondary
                                        )
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            items(PlatformType.playerSelectablePlatforms) { p ->
                                                val selected = regPlatform == p
                                                FilterChip(
                                                    selected = selected,
                                                    onClick = { regPlatform = p },
                                                    label = {
                                                        Text(
                                                            text = p.shortLabel,
                                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                        )
                                                    },
                                                    leadingIcon = {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Gamepad,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    },
                                                    colors = FilterChipDefaults.filterChipColors(
                                                        selectedContainerColor = TmRoyalBlue,
                                                        selectedLabelColor = Color.White,
                                                        selectedLeadingIconColor = Color.White
                                                    ),
                                                    modifier = Modifier.testTag("register_platform_${p.name.lowercase()}")
                                                )
                                            }
                                        }
                                    }

                                    OutlinedTextField(
                                        value = regEmail,
                                        onValueChange = { if (it.length <= 80) regEmail = it },
                                        label = { Text("ایمیل *") },
                                        placeholder = { Text("name@example.com") },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.Email, contentDescription = null, tint = TextSecondary)
                                        },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("register_email_input")
                                    )

                                    OutlinedTextField(
                                        value = regPassword,
                                        onValueChange = { regPassword = it },
                                        label = { Text("رمز عبور (حداقل ۶ کاراکتر) *") },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = TextSecondary)
                                        },
                                        trailingIcon = {
                                            IconButton(onClick = { showRegPassword = !showRegPassword }) {
                                                Icon(
                                                    imageVector = if (showRegPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                    contentDescription = "نمایش یا مخفی کردن رمز عبور"
                                                )
                                            }
                                        },
                                        visualTransformation = if (showRegPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("register_password_input")
                                    )

                                    Spacer(Modifier.height(2.dp))

                                    Button(
                                        onClick = {
                                            val cleanFirst = regFirstName.trim()
                                            val cleanLast = regLastName.trim()
                                            val cleanGamertag = regGamertag.trim()
                                            val cleanEmail = regEmail.trim().lowercase()

                                            if (cleanFirst.length < 2) {
                                                errorMessage = "لطفاً نام خود را وارد کنید (حداقل ۲ کاراکتر)."
                                                return@Button
                                            }
                                            if (cleanLast.length < 2) {
                                                errorMessage = "لطفاً نام خانوادگی خود را وارد کنید (حداقل ۲ کاراکتر)."
                                                return@Button
                                            }
                                            if (cleanGamertag.length < 2) {
                                                errorMessage = "لطفاً گیمرتگ (Gamer Tag) خود را وارد کنید."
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
                                                            username = cleanGamertag,
                                                            firstName = cleanFirst,
                                                            lastName = cleanLast,
                                                            gamertag = cleanGamertag,
                                                            platform = regPlatform,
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
                                                            pendingFirstName = cleanFirst
                                                            pendingLastName = cleanLast
                                                            pendingGamertag = cleanGamertag
                                                            pendingPlatform = regPlatform.name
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
                                        shape = RoundedCornerShape(12.dp),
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
                                                modifier = Modifier.size(20.dp),
                                                color = Color.Black,
                                                strokeWidth = 2.5.dp
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Text("در حال ثبت‌نام...")
                                        } else {
                                            Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(20.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text("ثبت‌نام در پلتفرم TMPROCLUBS", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Text(
                text = "TMPROCLUBS • دسترسی مستقیم و امن به اطلاعات مسابقات و باشگاه‌ها",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun InfoNoticeBanner(message: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = PitchEmerald.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, PitchEmerald.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = PitchEmerald, modifier = Modifier.size(20.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary
            )
        }
    }
}
