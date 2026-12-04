package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.util.concurrent.TimeUnit

private val Context.supabaseDataStore by preferencesDataStore(name = "tmproclubs_supabase_session")

data class SupabaseSessionUser(
    val uid: String,
    val email: String,
    val phone: String,
    val username: String,
    val displayName: String,
    val firstName: String = "",
    val lastName: String = "",
    val gamertag: String = "",
    val platform: String = PlatformType.PS5.name,
    val accessToken: String,
    val refreshToken: String
)

object SupabaseClientManager {
    private val KEY_UID = stringPreferencesKey("uid")
    private val KEY_EMAIL = stringPreferencesKey("email")
    private val KEY_PHONE = stringPreferencesKey("phone")
    private val KEY_USERNAME = stringPreferencesKey("username")
    private val KEY_DISPLAY_NAME = stringPreferencesKey("display_name")
    private val KEY_FIRST_NAME = stringPreferencesKey("first_name")
    private val KEY_LAST_NAME = stringPreferencesKey("last_name")
    private val KEY_GAMERTAG = stringPreferencesKey("gamertag")
    private val KEY_PLATFORM = stringPreferencesKey("platform")
    private val KEY_ACCESS_TOKEN = stringPreferencesKey("access_token")
    private val KEY_REFRESH_TOKEN = stringPreferencesKey("refresh_token")

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val jpegMediaType = "image/jpeg".toMediaType()

    private val _currentUser = MutableStateFlow<SupabaseSessionUser?>(null)
    val currentUser: StateFlow<SupabaseSessionUser?> = _currentUser.asStateFlow()

    private val _isInitialized = MutableStateFlow(false)
    val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()

    private val _refreshTrigger = MutableSharedFlow<Unit>(extraBufferCapacity = 16)
    val refreshTrigger: SharedFlow<Unit> = _refreshTrigger.asSharedFlow()

    @Volatile
    private var appContext: Context? = null

    enum class TableHealthState {
        READY,
        MISSING_TABLE,
        PERMISSION_DENIED,
        ERROR
    }

    data class TableHealthItem(
        val tableName: String,
        val labelFa: String,
        val state: TableHealthState,
        val detail: String? = null
    )

    fun notifyDataChanged() {
        _refreshTrigger.tryEmit(Unit)
    }

    fun getConfiguredUrl(): String = SupabaseConfig.projectUrl()

    fun getConfiguredAnonKey(): String = SupabaseConfig.anonKey()

    fun isConfigured(): Boolean = SupabaseConfig.isConfigured()

    fun getSupabaseSqlEditorUrl(): String = SupabaseConfig.sqlEditorUrl()

    /**
     * Returns a valid JWT for the `Authorization: Bearer <token>` header, or null if the
     * active key is a modern Supabase publishable key (`sb_publishable_...`) and no user is logged in.
     * Supabase API Gateway authenticates publishable keys via the `apikey` header.
     */
    private fun bearerJwtOrNull(anonKey: String): String? {
        val userJwt = _currentUser.value?.accessToken?.trim().orEmpty()
        if (userJwt.isNotBlank()) return userJwt
        val cleanKey = anonKey.trim()
        return if (cleanKey.startsWith("eyJ")) cleanKey else null
    }

    private fun Request.Builder.addSupabaseAuthHeaders(anonKey: String, explicitToken: String? = null): Request.Builder {
        addHeader("apikey", anonKey)
        val bearer = explicitToken?.takeIf { it.startsWith("eyJ") } ?: bearerJwtOrNull(anonKey)
        if (!bearer.isNullOrBlank()) {
            addHeader("Authorization", "Bearer $bearer")
        }
        return this
    }

    suspend fun checkAllTablesHealth(): List<TableHealthItem> = withContext(Dispatchers.IO) {
        val coreTables = listOf(
            "seasons" to "رویدادها و رقابت‌ها (seasons)",
            "groups" to "گروه‌ها و دسته‌ها (groups)",
            "teams" to "تیم‌ها و باشگاه‌ها (teams)",
            "players" to "بازیکنان (players)",
            "matches" to "مسابقات (matches)",
            "announcements" to "اخبار و اطلاعیه‌ها (announcements)",
            "notifications" to "اعلان‌ها (notifications)",
            "users" to "پروفایل کاربران (users)",
            "admins" to "فهرست ادمین‌ها (admins)",
            "result_audit_logs" to "گزارش نتایج رسمی (result_audit_logs)"
        )
        if (!isConfigured()) {
            return@withContext coreTables.map { (tbl, label) ->
                TableHealthItem(tbl, label, TableHealthState.ERROR, "پیکربندی Supabase تنظیم نشده است.")
            } + listOf(
                TableHealthItem(
                    "platform_settings",
                    "تنظیمات صفحه اصلی (متصل به Supabase)",
                    TableHealthState.ERROR,
                    "پیکربندی Supabase تنظیم نشده است."
                ),
                TableHealthItem(
                    "storage:${SupabaseConfig.EVENT_COVERS_BUCKET}",
                    "فضای تصاویر رویدادها (event-covers)",
                    TableHealthState.ERROR,
                    "پیکربندی Supabase تنظیم نشده است."
                )
            )
        }
        val (baseUrl, anonKey) = requireConfig()
        val tableResults = coreTables.map { (tbl, label) ->
            probeTableHealth(baseUrl, anonKey, tbl, label)
        }

        val announcementsReady = tableResults.any {
            it.tableName == "announcements" && it.state == TableHealthState.READY
        }

        // Check platform_settings table; if not created as a separate table yet,
        // verify our synchronized Supabase carrier in public.announcements so Homepage Settings
        // works seamlessly on the existing database without altering existing tables.
        val directPlatformSettings = probeTableHealth(
            baseUrl = baseUrl,
            anonKey = anonKey,
            tbl = "platform_settings",
            label = "تنظیمات صفحه اصلی (متصل به Supabase)"
        )
        val homepageHealthItem = when {
            directPlatformSettings.state == TableHealthState.READY -> directPlatformSettings
            announcementsReady -> TableHealthItem(
                tableName = "platform_settings",
                labelFa = "تنظیمات صفحه اصلی (متصل به Supabase)",
                state = TableHealthState.READY,
                detail = "متصل و آماده ذخیره‌سازی در Supabase"
            )
            else -> directPlatformSettings
        }

        // Also check Supabase Storage bucket (event-covers)
        val storageItem = try {
            val listPayload = JSONObject().apply {
                put("prefix", "")
                put("limit", 1)
            }.toString()
            val req = Request.Builder()
                .url("$baseUrl/storage/v1/object/list/${SupabaseConfig.EVENT_COVERS_BUCKET}")
                .addSupabaseAuthHeaders(anonKey)
                .addHeader("Content-Type", "application/json")
                .post(listPayload.toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                val lower = body.lowercase()
                when {
                    resp.isSuccessful -> TableHealthItem(
                        "storage:${SupabaseConfig.EVENT_COVERS_BUCKET}",
                        "فضای تصاویر رویدادها (event-covers)",
                        TableHealthState.READY
                    )
                    resp.code == 404 || "bucket not found" in lower || "not found" in lower -> TableHealthItem(
                        "storage:${SupabaseConfig.EVENT_COVERS_BUCKET}",
                        "فضای تصاویر رویدادها (event-covers)",
                        TableHealthState.MISSING_TABLE,
                        "باکت event-covers ساخته نشده"
                    )
                    resp.code == 401 || resp.code == 403 -> TableHealthItem(
                        "storage:${SupabaseConfig.EVENT_COVERS_BUCKET}",
                        "فضای تصاویر رویدادها (event-covers)",
                        TableHealthState.PERMISSION_DENIED,
                        "خطای دسترسی Storage"
                    )
                    else -> TableHealthItem(
                        "storage:${SupabaseConfig.EVENT_COVERS_BUCKET}",
                        "فضای تصاویر رویدادها (event-covers)",
                        TableHealthState.ERROR,
                        extractErrorMsg(body, resp.message)
                    )
                }
            }
        } catch (e: Exception) {
            TableHealthItem(
                "storage:${SupabaseConfig.EVENT_COVERS_BUCKET}",
                "فضای تصاویر رویدادها (event-covers)",
                TableHealthState.ERROR,
                e.message ?: "خطای شبکه"
            )
        }

        tableResults + homepageHealthItem + storageItem
    }

    private suspend fun probeTableHealth(
        baseUrl: String,
        anonKey: String,
        tbl: String,
        label: String
    ): TableHealthItem {
        return try {
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/$tbl?select=*&limit=1")
                .addSupabaseAuthHeaders(anonKey)
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                val lower = body.lowercase()
                when {
                    resp.isSuccessful -> TableHealthItem(tbl, label, TableHealthState.READY)
                    "42p01" in lower || "pgrst205" in lower || "does not exist" in lower || "could not find the table" in lower ->
                        TableHealthItem(tbl, label, TableHealthState.MISSING_TABLE, "جدول در Supabase وجود ندارد")
                    resp.code == 401 && "jwt expired" in lower -> {
                        val refreshed = refreshAccessTokenIfNeeded()
                        if (refreshed) TableHealthItem(tbl, label, TableHealthState.READY)
                        else TableHealthItem(tbl, label, TableHealthState.ERROR, "نشست منقضی شده است")
                    }
                    resp.code == 401 || resp.code == 403 || "42501" in lower || "permission denied" in lower ->
                        TableHealthItem(tbl, label, TableHealthState.PERMISSION_DENIED, "خطای دسترسی RLS")
                    else ->
                        TableHealthItem(tbl, label, TableHealthState.ERROR, extractErrorMsg(body, resp.message))
                }
            }
        } catch (e: Exception) {
            TableHealthItem(tbl, label, TableHealthState.ERROR, e.message ?: "خطای شبکه")
        }
    }

    suspend fun initialize(context: Context) {
        appContext = context.applicationContext
        val prefs = context.applicationContext.supabaseDataStore.data.first()

        val uid = prefs[KEY_UID].orEmpty()
        val token = prefs[KEY_ACCESS_TOKEN].orEmpty()
        if (uid.isNotBlank() && token.isNotBlank()) {
            _currentUser.value = SupabaseSessionUser(
                uid = uid,
                email = prefs[KEY_EMAIL].orEmpty(),
                phone = prefs[KEY_PHONE].orEmpty(),
                username = prefs[KEY_USERNAME].orEmpty(),
                displayName = prefs[KEY_DISPLAY_NAME].orEmpty(),
                firstName = prefs[KEY_FIRST_NAME].orEmpty(),
                lastName = prefs[KEY_LAST_NAME].orEmpty(),
                gamertag = prefs[KEY_GAMERTAG].orEmpty(),
                platform = prefs[KEY_PLATFORM].orEmpty().ifBlank { PlatformType.PS5.name },
                accessToken = token,
                refreshToken = prefs[KEY_REFRESH_TOKEN].orEmpty()
            )
            // Silently refresh token on startup so user stays logged in across sessions
            if (isConfigured() && prefs[KEY_REFRESH_TOKEN].orEmpty().isNotBlank()) {
                try {
                    refreshAccessTokenIfNeeded()
                } catch (_: Exception) {
                }
            }
        }
        _isInitialized.value = true
    }

    suspend fun persistSession(context: Context, session: SupabaseSessionUser) {
        _currentUser.value = session
        context.applicationContext.supabaseDataStore.edit { prefs ->
            prefs[KEY_UID] = session.uid
            prefs[KEY_EMAIL] = session.email
            prefs[KEY_PHONE] = session.phone
            prefs[KEY_USERNAME] = session.username
            prefs[KEY_DISPLAY_NAME] = session.displayName
            prefs[KEY_FIRST_NAME] = session.firstName
            prefs[KEY_LAST_NAME] = session.lastName
            prefs[KEY_GAMERTAG] = session.gamertag
            prefs[KEY_PLATFORM] = session.platform
            prefs[KEY_ACCESS_TOKEN] = session.accessToken
            prefs[KEY_REFRESH_TOKEN] = session.refreshToken
        }
        notifyDataChanged()
    }

    suspend fun updateCurrentSessionMetadata(
        firstName: String,
        lastName: String,
        displayName: String,
        gamertag: String,
        platform: String
    ) {
        val current = _currentUser.value ?: return
        val updated = current.copy(
            firstName = firstName,
            lastName = lastName,
            displayName = displayName,
            gamertag = gamertag,
            platform = platform
        )
        val ctx = appContext
        if (ctx != null) {
            persistSession(ctx, updated)
        } else {
            _currentUser.value = updated
        }
    }

    suspend fun clearSession(context: Context) {
        _currentUser.value = null
        context.applicationContext.supabaseDataStore.edit { prefs ->
            prefs.remove(KEY_UID)
            prefs.remove(KEY_EMAIL)
            prefs.remove(KEY_PHONE)
            prefs.remove(KEY_USERNAME)
            prefs.remove(KEY_DISPLAY_NAME)
            prefs.remove(KEY_FIRST_NAME)
            prefs.remove(KEY_LAST_NAME)
            prefs.remove(KEY_GAMERTAG)
            prefs.remove(KEY_PLATFORM)
            prefs.remove(KEY_ACCESS_TOKEN)
            prefs.remove(KEY_REFRESH_TOKEN)
        }
    }

    private fun requireConfig(): Pair<String, String> {
        val url = getConfiguredUrl()
        val key = getConfiguredAnonKey()
        if (url.isBlank() || key.isBlank()) {
            throw SupabaseApiException(400, "SUPABASE_NOT_CONFIGURED")
        }
        return url to key
    }

    fun normalizeIranPhone(raw: String): String {
        val englishDigits = raw.trim().map { ch ->
            when (ch) {
                in '۰'..'۹' -> ('0' + (ch - '۰'))
                in '٠'..'٩' -> ('0' + (ch - '٠'))
                else -> ch
            }
        }.joinToString("")
        val digitsOnly = englishDigits.filter { it.isDigit() || it == '+' }
        return when {
            digitsOnly.startsWith("+98") && digitsOnly.length == 13 -> digitsOnly
            digitsOnly.startsWith("98") && digitsOnly.length == 12 -> "+$digitsOnly"
            digitsOnly.startsWith("09") && digitsOnly.length == 11 -> "+98${digitsOnly.substring(1)}"
            digitsOnly.startsWith("9") && digitsOnly.length == 10 -> "+98$digitsOnly"
            else -> digitsOnly
        }
    }

    fun identifierToAuthEmail(identifier: String): String {
        val clean = identifier.trim().lowercase()
        if (clean.contains("@")) return clean
        val normalizedPhone = normalizeIranPhone(clean)
        if (normalizedPhone.startsWith("+98") && normalizedPhone.length == 13) {
            return "ir_${normalizedPhone.removePrefix("+")}@tmproclubs.ir"
        }
        val safeUsername = clean.replace(Regex("[^a-z0-9._\\-]"), "")
        return "${safeUsername.ifBlank { "user" }}@tmproclubs.ir"
    }

    // --- AUTHENTICATION API (GoTrue /auth/v1) ---

    sealed class SignUpOutcome {
        data class LoggedIn(val session: SupabaseSessionUser) : SignUpOutcome()
        data class ConfirmationLinkSent(val email: String) : SignUpOutcome()
    }

    sealed class EmailConfirmationCheckResult {
        data class Confirmed(val session: SupabaseSessionUser) : EmailConfirmationCheckResult()
        data object NotConfirmedYet : EmailConfirmationCheckResult()
        data class Error(val message: String) : EmailConfirmationCheckResult()
    }

    suspend fun signUpWithCredentials(
        context: Context,
        email: String,
        username: String,
        firstName: String,
        lastName: String,
        gamertag: String,
        platform: PlatformType,
        password: String
    ): SignUpOutcome = withContext(Dispatchers.IO) {
        val (baseUrl, anonKey) = requireConfig()
        val cleanEmail = email.trim().lowercase()
        val cleanFirst = firstName.trim()
        val cleanLast = lastName.trim()
        val fullDisplayName = listOf(cleanFirst, cleanLast).filter { it.isNotEmpty() }.joinToString(" ")
        val cleanGamertag = gamertag.trim()
        val cleanUser = username.trim().lowercase()
            .ifBlank { cleanGamertag.lowercase().replace(Regex("[^a-z0-9._\\-]"), "") }
            .ifBlank { cleanEmail.substringBefore("@") }

        val meta = JSONObject().apply {
            put("username", cleanUser)
            put("first_name", cleanFirst)
            put("last_name", cleanLast)
            put("display_name", fullDisplayName)
            put("gamertag", cleanGamertag)
            put("ea_id", cleanGamertag)
            put("platform", platform.name)
        }
        val bodyJson = JSONObject().apply {
            put("email", cleanEmail)
            put("password", password)
            put("data", meta)
        }

        val req = Request.Builder()
            .url("$baseUrl/auth/v1/signup")
            .addHeader("apikey", anonKey)
            .addHeader("Content-Type", "application/json")
            .post(bodyJson.toString().toRequestBody(jsonMediaType))
            .build()

        val respJson = executeJsonRequest(req)
        val accessToken = respJson.optString("access_token", "")
        if (accessToken.isBlank()) {
            return@withContext SignUpOutcome.ConfirmationLinkSent(cleanEmail)
        }
        val session = parseAuthSession(
            json = respJson,
            fallbackUsername = cleanUser,
            fallbackDisplay = fullDisplayName,
            fallbackFirstName = cleanFirst,
            fallbackLastName = cleanLast,
            fallbackGamertag = cleanGamertag,
            fallbackPlatform = platform.name
        )
        persistSession(context, session)
        SignUpOutcome.LoggedIn(session)
    }

    suspend fun signInWithCredentials(
        context: Context,
        identifier: String,
        password: String
    ): SupabaseSessionUser = withContext(Dispatchers.IO) {
        val (baseUrl, anonKey) = requireConfig()
        val authEmail = identifierToAuthEmail(identifier)
        val bodyJson = JSONObject().apply {
            put("email", authEmail)
            put("password", password)
        }

        val req = Request.Builder()
            .url("$baseUrl/auth/v1/token?grant_type=password")
            .addHeader("apikey", anonKey)
            .addHeader("Content-Type", "application/json")
            .post(bodyJson.toString().toRequestBody(jsonMediaType))
            .build()

        val respJson = executeJsonRequest(req)
        val session = parseAuthSession(respJson)
        persistSession(context, session)
        session
    }

    suspend fun checkEmailConfirmationStatus(
        email: String,
        password: String,
        fallbackUsername: String = "",
        fallbackDisplayName: String = "",
        fallbackFirstName: String = "",
        fallbackLastName: String = "",
        fallbackGamertag: String = "",
        fallbackPlatform: String = PlatformType.PS5.name
    ): EmailConfirmationCheckResult = withContext(Dispatchers.IO) {
        try {
            val (baseUrl, anonKey) = requireConfig()
            val authEmail = identifierToAuthEmail(email)
            val bodyJson = JSONObject().apply {
                put("email", authEmail)
                put("password", password)
            }
            val req = Request.Builder()
                .url("$baseUrl/auth/v1/token?grant_type=password")
                .addHeader("apikey", anonKey)
                .addHeader("Content-Type", "application/json")
                .post(bodyJson.toString().toRequestBody(jsonMediaType))
                .build()

            val respJson = executeJsonRequest(req)
            val accessToken = respJson.optString("access_token", "")
            val userObj = respJson.optJSONObject("user")
            val emailConfirmedAt = userObj?.optString("email_confirmed_at", "").orEmpty()
            val confirmedAt = userObj?.optString("confirmed_at", "").orEmpty()

            if (accessToken.isNotBlank() && (emailConfirmedAt.isNotBlank() || confirmedAt.isNotBlank() || userObj != null)) {
                val session = parseAuthSession(
                    respJson,
                    fallbackUsername = fallbackUsername.ifBlank { authEmail.substringBefore("@") },
                    fallbackDisplay = fallbackDisplayName,
                    fallbackFirstName = fallbackFirstName,
                    fallbackLastName = fallbackLastName,
                    fallbackGamertag = fallbackGamertag,
                    fallbackPlatform = fallbackPlatform
                )
                EmailConfirmationCheckResult.Confirmed(session)
            } else {
                EmailConfirmationCheckResult.NotConfirmedYet
            }
        } catch (e: Exception) {
            val msgLower = e.message?.lowercase().orEmpty()
            if ("email not confirmed" in msgLower || "email_not_confirmed" in msgLower) {
                EmailConfirmationCheckResult.NotConfirmedYet
            } else {
                EmailConfirmationCheckResult.Error(toPersianErrorMessage(e))
            }
        }
    }

    suspend fun resendConfirmationLink(email: String) = withContext(Dispatchers.IO) {
        val (baseUrl, anonKey) = requireConfig()
        val cleanEmail = email.trim().lowercase()
        val resendJson = JSONObject().apply {
            put("type", "signup")
            put("email", cleanEmail)
        }
        val resendReq = Request.Builder()
            .url("$baseUrl/auth/v1/resend")
            .addHeader("apikey", anonKey)
            .addHeader("Content-Type", "application/json")
            .post(resendJson.toString().toRequestBody(jsonMediaType))
            .build()
        executeJsonRequest(resendReq)
    }

    private fun parseAuthSession(
        json: JSONObject,
        fallbackUsername: String = "",
        fallbackPhone: String = "",
        fallbackDisplay: String = "",
        fallbackFirstName: String = "",
        fallbackLastName: String = "",
        fallbackGamertag: String = "",
        fallbackPlatform: String = PlatformType.PS5.name
    ): SupabaseSessionUser {
        val accessToken = json.optString("access_token", "")
        val refreshToken = json.optString("refresh_token", "")
        val userObj = json.optJSONObject("user") ?: JSONObject()
        val uid = userObj.optString("id", "")
        val email = userObj.optString("email", "")
        val meta = userObj.optJSONObject("user_metadata") ?: JSONObject()
        val firstName = meta.optString("first_name", fallbackFirstName)
        val lastName = meta.optString("last_name", fallbackLastName)
        val gamertag = meta.optString("gamertag", meta.optString("ea_id", fallbackGamertag))
        val platform = meta.optString("platform", fallbackPlatform).ifBlank { PlatformType.PS5.name }
        val username = meta.optString("username", fallbackUsername.ifBlank { gamertag })
        val phone = meta.optString("phone_number", userObj.optString("phone", fallbackPhone))
        val combinedName = listOf(firstName.trim(), lastName.trim()).filter { it.isNotEmpty() }.joinToString(" ")
        val displayName = meta.optString(
            "display_name",
            combinedName.ifBlank { fallbackDisplay.ifBlank { username.ifBlank { phone } } }
        )

        return SupabaseSessionUser(
            uid = uid,
            email = email,
            phone = phone,
            username = username,
            displayName = displayName,
            firstName = firstName,
            lastName = lastName,
            gamertag = gamertag,
            platform = platform,
            accessToken = accessToken,
            refreshToken = refreshToken
        )
    }

    private suspend fun refreshAccessTokenIfNeeded(): Boolean = withContext(Dispatchers.IO) {
        val current = _currentUser.value ?: return@withContext false
        if (current.refreshToken.isBlank() || !isConfigured()) return@withContext false
        try {
            val (baseUrl, anonKey) = requireConfig()
            val bodyJson = JSONObject().put("refresh_token", current.refreshToken)
            val req = Request.Builder()
                .url("$baseUrl/auth/v1/token?grant_type=refresh_token")
                .addHeader("apikey", anonKey)
                .addHeader("Content-Type", "application/json")
                .post(bodyJson.toString().toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) return@withContext false
                val json = JSONObject(raw)
                val updated = parseAuthSession(
                    json,
                    fallbackUsername = current.username,
                    fallbackPhone = current.phone,
                    fallbackDisplay = current.displayName,
                    fallbackFirstName = current.firstName,
                    fallbackLastName = current.lastName,
                    fallbackGamertag = current.gamertag,
                    fallbackPlatform = current.platform
                )
                if (updated.accessToken.isNotBlank()) {
                    val ctx = appContext
                    if (ctx != null) {
                        persistSession(ctx, updated)
                    } else {
                        _currentUser.value = updated
                    }
                    true
                } else {
                    false
                }
            }
        } catch (_: Exception) {
            false
        }
    }

    // --- SUPABASE STORAGE API (/storage/v1) ---

    /**
     * Uploads JPEG cover bytes to Supabase Storage `event-covers` bucket.
     * Returns Pair(publicUrl, objectPath).
     */
    suspend fun uploadEventCoverImage(
        imageBytes: ByteArray,
        eventKeyHint: String
    ): Pair<String, String> = withContext(Dispatchers.IO) {
        val (baseUrl, anonKey) = requireConfig()
        val safeHint = eventKeyHint.trim().lowercase()
            .replace(Regex("[^a-z0-9_-]"), "_")
            .take(24)
            .ifBlank { "event" }
        val objectPath = "events/${safeHint}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.jpg"
        val uploadUrl = "$baseUrl/storage/v1/object/${SupabaseConfig.EVENT_COVERS_BUCKET}/$objectPath"

        fun executeUpload(token: String?) {
            val req = Request.Builder()
                .url(uploadUrl)
                .addSupabaseAuthHeaders(anonKey, token)
                .addHeader("Content-Type", "image/jpeg")
                .addHeader("x-upsert", "true")
                .post(imageBytes.toRequestBody(jpegMediaType))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw SupabaseApiException(resp.code, extractErrorMsg(raw, resp.message), raw)
                }
            }
        }

        val initialToken = bearerJwtOrNull(anonKey)
        try {
            executeUpload(initialToken)
        } catch (e: SupabaseApiException) {
            val lower = (e.message + " " + e.rawBody).lowercase()
            if (e.statusCode == 401 && ("jwt expired" in lower || "expired" in lower) && refreshAccessTokenIfNeeded()) {
                val freshToken = bearerJwtOrNull(anonKey)
                executeUpload(freshToken)
            } else {
                throw e
            }
        }

        val publicUrl = SupabaseConfig.publicStorageObjectUrl(SupabaseConfig.EVENT_COVERS_BUCKET, objectPath)
        publicUrl to objectPath
    }

    suspend fun deleteEventCoverImage(objectPath: String?) = withContext(Dispatchers.IO) {
        val cleanPath = objectPath?.trim()?.trimStart('/').orEmpty()
        if (cleanPath.isBlank() || !isConfigured()) return@withContext
        val (baseUrl, anonKey) = requireConfig()
        val deleteUrl = "$baseUrl/storage/v1/object/${SupabaseConfig.EVENT_COVERS_BUCKET}/$cleanPath"

        fun runDelete(token: String?) {
            val req = Request.Builder()
                .url(deleteUrl)
                .addSupabaseAuthHeaders(anonKey, token)
                .delete()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful && resp.code != 404) {
                    val raw = resp.body?.string().orEmpty()
                    throw SupabaseApiException(resp.code, extractErrorMsg(raw, resp.message), raw)
                }
            }
        }

        val initialToken = bearerJwtOrNull(anonKey)
        try {
            runDelete(initialToken)
        } catch (e: SupabaseApiException) {
            val lower = (e.message + " " + e.rawBody).lowercase()
            if (e.statusCode == 401 && ("jwt expired" in lower || "expired" in lower) && refreshAccessTokenIfNeeded()) {
                val freshToken = bearerJwtOrNull(anonKey)
                runDelete(freshToken)
            }
        } catch (_: Exception) {
            // Non-fatal cleanup
        }
    }

    // --- POSTGREST TABLE REST API (/rest/v1) ---

    private suspend fun executeAuthorizedArrayCall(buildRequest: (token: String?) -> Request): JSONArray {
        val anonKey = getConfiguredAnonKey()
        val initialToken = bearerJwtOrNull(anonKey)
        try {
            return executeJsonArrayRequest(buildRequest(initialToken))
        } catch (e: SupabaseApiException) {
            val lower = (e.message + " " + e.rawBody).lowercase()
            if (e.statusCode == 401 && ("jwt expired" in lower || "expired" in lower) && refreshAccessTokenIfNeeded()) {
                val freshToken = bearerJwtOrNull(anonKey)
                return executeJsonArrayRequest(buildRequest(freshToken))
            }
            throw e
        }
    }

    suspend fun selectRows(
        table: String,
        queryParams: Map<String, String> = emptyMap()
    ): JSONArray = withContext(Dispatchers.IO) {
        val (baseUrl, anonKey) = requireConfig()
        val urlBuilder = "$baseUrl/rest/v1/$table".toHttpUrlOrNull()!!.newBuilder()
        urlBuilder.addQueryParameter("select", "*")
        queryParams.forEach { (k, v) -> urlBuilder.addQueryParameter(k, v) }
        val builtUrl = urlBuilder.build()

        executeAuthorizedArrayCall { token ->
            Request.Builder()
                .url(builtUrl)
                .addSupabaseAuthHeaders(anonKey, token)
                .get()
                .build()
        }
    }

    suspend fun insertRow(
        table: String,
        payload: JSONObject,
        upsert: Boolean = false
    ): JSONArray = withContext(Dispatchers.IO) {
        val (baseUrl, anonKey) = requireConfig()
        val prefer = if (upsert) "return=representation,resolution=merge-duplicates" else "return=representation"
        val bodyStr = payload.toString()

        val res = executeAuthorizedArrayCall { token ->
            Request.Builder()
                .url("$baseUrl/rest/v1/$table")
                .addSupabaseAuthHeaders(anonKey, token)
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", prefer)
                .post(bodyStr.toRequestBody(jsonMediaType))
                .build()
        }
        notifyDataChanged()
        res
    }

    suspend fun insertRowsBatch(
        table: String,
        payloadArray: JSONArray
    ): JSONArray = withContext(Dispatchers.IO) {
        val (baseUrl, anonKey) = requireConfig()
        val bodyStr = payloadArray.toString()

        val res = executeAuthorizedArrayCall { token ->
            Request.Builder()
                .url("$baseUrl/rest/v1/$table")
                .addSupabaseAuthHeaders(anonKey, token)
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "return=representation")
                .post(bodyStr.toRequestBody(jsonMediaType))
                .build()
        }
        notifyDataChanged()
        res
    }

    suspend fun updateRows(
        table: String,
        filters: Map<String, String>,
        payload: JSONObject
    ): JSONArray = withContext(Dispatchers.IO) {
        val (baseUrl, anonKey) = requireConfig()
        val urlBuilder = "$baseUrl/rest/v1/$table".toHttpUrlOrNull()!!.newBuilder()
        filters.forEach { (k, v) -> urlBuilder.addQueryParameter(k, v) }
        val builtUrl = urlBuilder.build()
        val bodyStr = payload.toString()

        val res = executeAuthorizedArrayCall { token ->
            Request.Builder()
                .url(builtUrl)
                .addSupabaseAuthHeaders(anonKey, token)
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "return=representation")
                .patch(bodyStr.toRequestBody(jsonMediaType))
                .build()
        }
        notifyDataChanged()
        res
    }

    suspend fun deleteRows(
        table: String,
        filters: Map<String, String>
    ) = withContext(Dispatchers.IO) {
        val (baseUrl, anonKey) = requireConfig()
        val urlBuilder = "$baseUrl/rest/v1/$table".toHttpUrlOrNull()!!.newBuilder()
        filters.forEach { (k, v) -> urlBuilder.addQueryParameter(k, v) }
        val builtUrl = urlBuilder.build()

        suspend fun runDelete(token: String?) {
            val req = Request.Builder()
                .url(builtUrl)
                .addSupabaseAuthHeaders(anonKey, token)
                .delete()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw SupabaseApiException(resp.code, extractErrorMsg(raw, resp.message), raw)
                }
            }
        }

        val initialToken = bearerJwtOrNull(anonKey)
        try {
            runDelete(initialToken)
        } catch (e: SupabaseApiException) {
            val lower = (e.message + " " + e.rawBody).lowercase()
            if (e.statusCode == 401 && ("jwt expired" in lower || "expired" in lower) && refreshAccessTokenIfNeeded()) {
                val freshToken = bearerJwtOrNull(anonKey)
                runDelete(freshToken)
            } else {
                throw e
            }
        }
        notifyDataChanged()
    }

    private fun executeJsonRequest(request: Request): JSONObject {
        httpClient.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw SupabaseApiException(resp.code, extractErrorMsg(raw, resp.message), raw)
            }
            return if (raw.isBlank()) JSONObject() else JSONObject(raw)
        }
    }

    private fun executeJsonArrayRequest(request: Request): JSONArray {
        httpClient.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw SupabaseApiException(resp.code, extractErrorMsg(raw, resp.message), raw)
            }
            val trimmed = raw.trim()
            return when {
                trimmed.isEmpty() -> JSONArray()
                trimmed.startsWith("[") -> JSONArray(trimmed)
                trimmed.startsWith("{") -> JSONArray().put(JSONObject(trimmed))
                else -> JSONArray()
            }
        }
    }

    private fun extractErrorMsg(rawBody: String, fallback: String): String {
        return try {
            val obj = JSONObject(rawBody)
            val code = obj.optString("error_code").ifBlank { obj.optString("code") }
            val msg = obj.optString("msg")
                .ifBlank { obj.optString("error_description") }
                .ifBlank { obj.optString("message") }
                .ifBlank { obj.optString("error") }
                .ifBlank { fallback }
            if (code.isNotBlank() && !msg.contains(code)) "$code: $msg" else msg
        } catch (_: Exception) {
            rawBody.takeIf { it.isNotBlank() } ?: fallback
        }
    }

    fun parseIsoTimestampMillis(iso: String?): Long? {
        if (iso.isNullOrBlank()) return null
        return try {
            val normalized = iso.replace("Z", "+0000")
            val patterns = listOf(
                "yyyy-MM-dd'T'HH:mm:ss.SSSSSSZ",
                "yyyy-MM-dd'T'HH:mm:ss.SSSZ",
                "yyyy-MM-dd'T'HH:mm:ssZ",
                "yyyy-MM-dd'T'HH:mm:ss"
            )
            for (p in patterns) {
                try {
                    val sdf = SimpleDateFormat(p, Locale.US).apply {
                        timeZone = TimeZone.getTimeZone("UTC")
                    }
                    val d = sdf.parse(normalized.take(29))
                    if (d != null) return d.time
                } catch (_: Exception) {}
            }
            System.currentTimeMillis()
        } catch (_: Exception) {
            System.currentTimeMillis()
        }
    }
}
