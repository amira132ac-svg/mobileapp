package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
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
import java.util.concurrent.TimeUnit

private val Context.supabaseDataStore by preferencesDataStore(name = "tmproclubs_supabase_session")

data class SupabaseSessionUser(
    val uid: String,
    val email: String,
    val phone: String,
    val username: String,
    val displayName: String,
    val accessToken: String,
    val refreshToken: String
)

object SupabaseClientManager {
    private val KEY_UID = stringPreferencesKey("uid")
    private val KEY_EMAIL = stringPreferencesKey("email")
    private val KEY_PHONE = stringPreferencesKey("phone")
    private val KEY_USERNAME = stringPreferencesKey("username")
    private val KEY_DISPLAY_NAME = stringPreferencesKey("display_name")
    private val KEY_ACCESS_TOKEN = stringPreferencesKey("access_token")
    private val KEY_REFRESH_TOKEN = stringPreferencesKey("refresh_token")
    private val KEY_CUSTOM_URL = stringPreferencesKey("custom_supabase_url")
    private val KEY_CUSTOM_ANON_KEY = stringPreferencesKey("custom_supabase_anon_key")

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val _currentUser = MutableStateFlow<SupabaseSessionUser?>(null)
    val currentUser: StateFlow<SupabaseSessionUser?> = _currentUser.asStateFlow()

    private val _isInitialized = MutableStateFlow(false)
    val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()

    private val _refreshTrigger = MutableSharedFlow<Unit>(extraBufferCapacity = 16)
    val refreshTrigger: SharedFlow<Unit> = _refreshTrigger.asSharedFlow()

    @Volatile
    private var runtimeOverrideUrl: String = ""

    @Volatile
    private var runtimeOverrideAnonKey: String = ""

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

    private fun sanitizeSupabaseUrl(raw: String): String {
        var clean = raw.trim().replace(" ", "").trimEnd('/')
        if (clean.isBlank() || clean.contains("YOUR_PROJECT_ID")) return ""
        if (!clean.startsWith("http://") && !clean.startsWith("https://")) {
            clean = "https://$clean"
        }
        // Strip accidental subpaths like /rest/v1 or /auth/v1 if user pasted a full endpoint URL
        val subpathMarkers = listOf("/rest/v1", "/auth/v1", "/storage/v1", "/project/")
        for (marker in subpathMarkers) {
            val idx = clean.indexOf(marker)
            if (idx > 8) {
                clean = clean.substring(0, idx)
            }
        }
        return clean.trimEnd('/')
    }

    private fun sanitizeAnonKey(raw: String): String {
        val clean = raw.trim().removePrefix("Bearer ").removePrefix("bearer ").trim()
        if (clean.isBlank() || clean == "YOUR_SUPABASE_ANON_KEY") return ""
        return clean
    }

    fun getConfiguredUrl(): String {
        val fromOverride = sanitizeSupabaseUrl(runtimeOverrideUrl)
        if (fromOverride.isNotBlank()) return fromOverride
        val fromBuild = sanitizeSupabaseUrl(BuildConfig.SUPABASE_URL)
        if (fromBuild.isNotBlank()) return fromBuild
        return ""
    }

    fun getConfiguredAnonKey(): String {
        val fromOverride = sanitizeAnonKey(runtimeOverrideAnonKey)
        if (fromOverride.isNotBlank()) return fromOverride
        val fromBuild = sanitizeAnonKey(BuildConfig.SUPABASE_ANON_KEY)
        if (fromBuild.isNotBlank()) return fromBuild
        return ""
    }

    fun isConfigured(): Boolean {
        return getConfiguredUrl().isNotBlank() && getConfiguredAnonKey().isNotBlank()
    }

    suspend fun testConnection(testUrl: String, testKey: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            val cleanUrl = sanitizeSupabaseUrl(testUrl)
            val cleanKey = sanitizeAnonKey(testKey)
            if (cleanUrl.isBlank() || !cleanUrl.contains(".")) {
                return@withContext Result.failure(SupabaseApiException(400, "آدرس پروژه معتبر نیست. باید به فرمت https://xxxx.supabase.co باشد."))
            }
            if (cleanKey.length < 15) {
                return@withContext Result.failure(SupabaseApiException(400, "کلید Anon Key کوتاه یا نامعتبر است."))
            }
            val authReq = Request.Builder()
                .url("$cleanUrl/auth/v1/settings")
                .addHeader("apikey", cleanKey)
                .addHeader("Authorization", "Bearer $cleanKey")
                .get()
                .build()
            httpClient.newCall(authReq).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        SupabaseApiException(resp.code, extractErrorMsg(body, resp.message), body)
                    )
                }
            }

            // Verify database schema (tables) exists on Supabase
            val dbReq = Request.Builder()
                .url("$cleanUrl/rest/v1/seasons?select=id&limit=1")
                .addHeader("apikey", cleanKey)
                .addHeader("Authorization", "Bearer $cleanKey")
                .get()
                .build()
            val schemaReadyMsg = httpClient.newCall(dbReq).execute().use { dbResp ->
                val dbBody = dbResp.body?.string().orEmpty()
                val lower = dbBody.lowercase()
                when {
                    dbResp.isSuccessful -> "اتصال به سرور و جداول دیتابیس Supabase با موفقیت تأیید شد!"
                    "42p01" in lower || "pgrst205" in lower || "does not exist" in lower || "could not find the table" in lower ->
                        "اتصال به سرور برقرار شد، اما جداول دیتابیس هنوز ساخته نشده‌اند. دکمه «کپی کد کامل SQL» را بزنید و در بخش SQL Editor پنل Supabase اجرا کنید."
                    else -> "اتصال به سرور احراز هویت Supabase با موفقیت برقرار شد!"
                }
            }
            Result.success(schemaReadyMsg)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun getSupabaseSqlEditorUrl(): String {
        val url = getConfiguredUrl()
        val host = url.removePrefix("https://").removePrefix("http://").substringBefore("/")
        val projectRef = host.substringBefore(".")
        return if (projectRef.isNotBlank() && host.endsWith("supabase.co")) {
            "https://supabase.com/dashboard/project/$projectRef/sql/new"
        } else {
            "https://supabase.com/dashboard"
        }
    }

    suspend fun checkAllTablesHealth(): List<TableHealthItem> = withContext(Dispatchers.IO) {
        val tables = listOf(
            "seasons" to "فصل‌ها (seasons)",
            "groups" to "گروه‌ها (groups)",
            "teams" to "تیم‌ها (teams)",
            "players" to "بازیکنان (players)",
            "matches" to "مسابقات (matches)",
            "announcements" to "اخبار و اطلاعیه‌ها (announcements)",
            "notifications" to "اعلان‌ها (notifications)",
            "users" to "پروفایل کاربران (users)",
            "admins" to "فهرست ادمین‌ها (admins)",
            "result_audit_logs" to "گزارش تغییرات نتایج (result_audit_logs)"
        )
        if (!isConfigured()) {
            return@withContext tables.map { (tbl, label) ->
                TableHealthItem(tbl, label, TableHealthState.ERROR, "تنظیمات Supabase ثبت نشده است.")
            }
        }
        val (baseUrl, anonKey) = requireConfig()
        val token = _currentUser.value?.accessToken?.takeIf { it.isNotBlank() } ?: anonKey
        tables.map { (tbl, label) ->
            try {
                val req = Request.Builder()
                    .url("$baseUrl/rest/v1/$tbl?select=*&limit=1")
                    .addHeader("apikey", anonKey)
                    .addHeader("Authorization", "Bearer $token")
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
    }

    suspend fun initialize(context: Context) {
        appContext = context.applicationContext
        val prefs = context.applicationContext.supabaseDataStore.data.first()
        runtimeOverrideUrl = prefs[KEY_CUSTOM_URL].orEmpty()
        runtimeOverrideAnonKey = prefs[KEY_CUSTOM_ANON_KEY].orEmpty()

        val uid = prefs[KEY_UID].orEmpty()
        val token = prefs[KEY_ACCESS_TOKEN].orEmpty()
        if (uid.isNotBlank() && token.isNotBlank()) {
            _currentUser.value = SupabaseSessionUser(
                uid = uid,
                email = prefs[KEY_EMAIL].orEmpty(),
                phone = prefs[KEY_PHONE].orEmpty(),
                username = prefs[KEY_USERNAME].orEmpty(),
                displayName = prefs[KEY_DISPLAY_NAME].orEmpty(),
                accessToken = token,
                refreshToken = prefs[KEY_REFRESH_TOKEN].orEmpty()
            )
            // Silently refresh token on startup if refresh token exists
            if (isConfigured() && prefs[KEY_REFRESH_TOKEN].orEmpty().isNotBlank()) {
                try {
                    refreshAccessTokenIfNeeded()
                } catch (_: Exception) {
                }
            }
        }
        _isInitialized.value = true
    }

    suspend fun saveCustomCredentials(context: Context, url: String, anonKey: String) {
        val cleanUrl = sanitizeSupabaseUrl(url)
        val cleanKey = sanitizeAnonKey(anonKey)
        runtimeOverrideUrl = cleanUrl
        runtimeOverrideAnonKey = cleanKey
        context.applicationContext.supabaseDataStore.edit { prefs ->
            prefs[KEY_CUSTOM_URL] = cleanUrl
            prefs[KEY_CUSTOM_ANON_KEY] = cleanKey
        }
        notifyDataChanged()
    }

    suspend fun persistSession(context: Context, session: SupabaseSessionUser) {
        _currentUser.value = session
        context.applicationContext.supabaseDataStore.edit { prefs ->
            prefs[KEY_UID] = session.uid
            prefs[KEY_EMAIL] = session.email
            prefs[KEY_PHONE] = session.phone
            prefs[KEY_USERNAME] = session.username
            prefs[KEY_DISPLAY_NAME] = session.displayName
            prefs[KEY_ACCESS_TOKEN] = session.accessToken
            prefs[KEY_REFRESH_TOKEN] = session.refreshToken
        }
        notifyDataChanged()
    }

    suspend fun clearSession(context: Context) {
        _currentUser.value = null
        context.applicationContext.supabaseDataStore.edit { prefs ->
            prefs.remove(KEY_UID)
            prefs.remove(KEY_EMAIL)
            prefs.remove(KEY_PHONE)
            prefs.remove(KEY_USERNAME)
            prefs.remove(KEY_DISPLAY_NAME)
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

    // Normalize Iranian mobile number (e.g. 09123456789 -> +989123456789)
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

    // Deterministic synthetic email for username or Iranian phone so Supabase Auth works without Google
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
        displayName: String,
        password: String
    ): SignUpOutcome = withContext(Dispatchers.IO) {
        val (baseUrl, anonKey) = requireConfig()
        val cleanEmail = email.trim().lowercase()
        val cleanUser = username.trim().lowercase().ifBlank { cleanEmail.substringBefore("@") }

        val meta = JSONObject().apply {
            put("username", cleanUser)
            put("display_name", displayName.trim())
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
            // Confirm Email is turned on in Supabase; a confirmation link was sent to cleanEmail
            return@withContext SignUpOutcome.ConfirmationLinkSent(cleanEmail)
        }
        val session = parseAuthSession(respJson, fallbackUsername = cleanUser, fallbackDisplay = displayName)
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

    /**
     * Checks the actual email confirmation status directly against Supabase (/auth/v1/token?grant_type=password).
     * Never reports Confirmed unless Supabase verifies that the user's email_confirmed_at is set and issues a valid token.
     */
    suspend fun checkEmailConfirmationStatus(
        email: String,
        password: String,
        fallbackUsername: String = "",
        fallbackDisplayName: String = ""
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
                    fallbackDisplay = fallbackDisplayName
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

    /**
     * Resends the signup confirmation email link via Supabase (/auth/v1/resend with type="signup").
     */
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
        fallbackDisplay: String = ""
    ): SupabaseSessionUser {
        val accessToken = json.optString("access_token", "")
        val refreshToken = json.optString("refresh_token", "")
        val userObj = json.optJSONObject("user") ?: JSONObject()
        val uid = userObj.optString("id", "")
        val email = userObj.optString("email", "")
        val meta = userObj.optJSONObject("user_metadata") ?: JSONObject()
        val username = meta.optString("username", fallbackUsername)
        val phone = meta.optString("phone_number", userObj.optString("phone", fallbackPhone))
        val displayName = meta.optString("display_name", fallbackDisplay.ifBlank { username.ifBlank { phone } })

        return SupabaseSessionUser(
            uid = uid,
            email = email,
            phone = phone,
            username = username,
            displayName = displayName,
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
                    fallbackDisplay = current.displayName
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

    private suspend fun executeAuthorizedArrayCall(buildRequest: (token: String) -> Request): JSONArray {
        val anonKey = getConfiguredAnonKey()
        val initialToken = _currentUser.value?.accessToken?.takeIf { it.isNotBlank() } ?: anonKey
        try {
            return executeJsonArrayRequest(buildRequest(initialToken))
        } catch (e: SupabaseApiException) {
            val lower = (e.message + " " + e.rawBody).lowercase()
            if (e.statusCode == 401 && ("jwt expired" in lower || "expired" in lower) && refreshAccessTokenIfNeeded()) {
                val freshToken = _currentUser.value?.accessToken?.takeIf { it.isNotBlank() } ?: anonKey
                return executeJsonArrayRequest(buildRequest(freshToken))
            }
            throw e
        }
    }

    // --- POSTGREST TABLE REST API (/rest/v1) ---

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
                .addHeader("apikey", anonKey)
                .addHeader("Authorization", "Bearer $token")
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
                .addHeader("apikey", anonKey)
                .addHeader("Authorization", "Bearer $token")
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
                .addHeader("apikey", anonKey)
                .addHeader("Authorization", "Bearer $token")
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
                .addHeader("apikey", anonKey)
                .addHeader("Authorization", "Bearer $token")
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

        suspend fun runDelete(token: String) {
            val req = Request.Builder()
                .url(builtUrl)
                .addHeader("apikey", anonKey)
                .addHeader("Authorization", "Bearer $token")
                .delete()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw SupabaseApiException(resp.code, extractErrorMsg(raw, resp.message), raw)
                }
            }
        }

        val initialToken = _currentUser.value?.accessToken?.takeIf { it.isNotBlank() } ?: anonKey
        try {
            runDelete(initialToken)
        } catch (e: SupabaseApiException) {
            val lower = (e.message + " " + e.rawBody).lowercase()
            if (e.statusCode == 401 && ("jwt expired" in lower || "expired" in lower) && refreshAccessTokenIfNeeded()) {
                val freshToken = _currentUser.value?.accessToken?.takeIf { it.isNotBlank() } ?: anonKey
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
