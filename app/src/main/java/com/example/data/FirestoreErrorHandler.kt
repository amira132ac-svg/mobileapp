package com.example.data

import android.util.Log

class SupabaseApiException(
    val statusCode: Int,
    override val message: String,
    val rawBody: String = ""
) : Exception(message)

fun toPersianErrorMessage(throwable: Throwable): String {
    val apiEx = generateSequence(throwable) { it.cause }
        .filterIsInstance<SupabaseApiException>()
        .firstOrNull()

    val raw = generateSequence(throwable) { it.cause }
        .mapNotNull { it.message }
        .joinToString(" | ")
    val lower = raw.lowercase()
    val statusCode = apiEx?.statusCode ?: 0
    Log.e("SupabaseError", "Error (HTTP $statusCode): $raw | rawBody=${apiEx?.rawBody}", throwable)

    return when {
        "supabase_not_configured" in lower ->
            "کلیدهای اتصال Supabase هنوز تنظیم نشده‌اند. لطفاً از دکمه «تنظیمات سرور» در بالای صفحه، آدرس پروژه (SUPABASE_URL) و کلید (SUPABASE_ANON_KEY) را وارد کنید."
        "invalid login credentials" in lower || "invalid_grant" in lower ->
            "ایمیل یا رمز عبور اشتباه است."
        "user already registered" in lower || "already been registered" in lower || "email_exists" in lower ->
            "این ایمیل قبلاً ثبت‌نام شده است. از تب «ورود با ایمیل» وارد شوید."
        "email not confirmed" in lower || "email_not_confirmed" in lower ->
            "ایمیل شما هنوز تأیید نشده است. لطفاً وارد ایمیل خود شوید و روی دکمه Confirm کلیک کنید یا دکمه «ارسال مجدد لینک تأیید» را بزنید."
        "over_email_send_rate_limit" in lower || "rate limit" in lower || statusCode == 429 ->
            "لینک تأیید به تازگی ارسال شده است. لطفاً ۶۰ ثانیه صبر کنید و دوباره تلاش نمایید."
        "email_provider_disabled" in lower || "email logins are disabled" in lower || "signups not allowed" in lower ->
            "ورود با ایمیل در پنل Supabase غیرفعال است. در بخش Authentication -> Providers -> Email آن را فعال کنید."
        "invalid api key" in lower || "invalid jwt" in lower || ("apikey" in lower && "invalid" in lower) || statusCode == 401 ->
            "کلید SUPABASE_ANON_KEY واردشده نامعتبر است. لطفاً کلید anon public را از بخش Project Settings -> API در پنل Supabase کپی کنید."
        "duplicate key value" in lower || "duplicate_team" in lower || "teams_season_id_normalized_name_key" in lower ->
            "تیمی با این نام قبلاً در این فصل ثبت شده است."
        "row-level security" in lower || "42501" in lower || "permission denied" in lower ->
            "دسترسی لازم در دیتابیس وجود ندارد. مطمئن شوید کد فایل supabase_schema.sql را در SQL Editor اجرا کرده‌اید."
        "42p01" in lower || "pgrst205" in lower || "pgrst204" in lower || ("relation" in lower && "does not exist" in lower) || ("could not find the table" in lower) || ("schema cache" in lower) ->
            "جدول یا ستون مورد نظر هنوز در Supabase ساخته یا بروزرسانی نشده است. از دکمه «وضعیت دیتابیس Supabase» کد کامل SQL را کپی کرده و در SQL Editor پنل Supabase اجرا کنید."
        "unable to resolve host" in lower || "unknownhostexception" in lower ->
            "آدرس SUPABASE_URL یافت نشد یا اینترنت قطع است. مطمئن شوید آدرس پروژه دقیقاً به فرمت https://xxxx.supabase.co باشد."
        "failed to connect" in lower || "timeout" in lower || "sockettimeout" in lower || "sslhandshake" in lower ->
            "اتصال شبکه به سرور Supabase برقرار نشد (Timeout). اینترنت خود را بررسی کنید."
        raw.isNotBlank() && raw.any { it in '\u0600'..'\u06FF' } ->
            throwable.message ?: "خطا در انجام عملیات."
        else -> {
            val detail = raw.take(140).ifBlank { "نامشخص" }
            "خطای سرور Supabase: $detail"
        }
    }
}
