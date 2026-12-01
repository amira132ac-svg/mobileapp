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
    val bodyLower = apiEx?.rawBody?.lowercase().orEmpty()
    val combined = "$lower $bodyLower"
    val statusCode = apiEx?.statusCode ?: 0
    Log.e("SupabaseError", "Error (HTTP $statusCode): $raw | rawBody=${apiEx?.rawBody}", throwable)

    return when {
        "supabase_not_configured" in combined ->
            "اتصال Supabase در پیکربندی برنامه تنظیم نشده است. لطفاً مقادیر SUPABASE_URL و SUPABASE_ANON_KEY را در Secrets پروژه (یا فایل .env) قرار دهید."
        "invalid login credentials" in combined || "invalid_grant" in combined ->
            "ایمیل یا رمز عبور اشتباه است."
        "user already registered" in combined || "already been registered" in combined || "email_exists" in combined ->
            "این ایمیل قبلاً ثبت‌نام شده است. از بخش «ورود به حساب» وارد شوید."
        "email not confirmed" in combined || "email_not_confirmed" in combined ->
            "ایمیل شما هنوز تأیید نشده است. لطفاً وارد ایمیل خود شوید و روی دکمه Confirm کلیک کنید یا دکمه «ارسال مجدد لینک تأیید» را بزنید."
        "over_email_send_rate_limit" in combined || "rate limit" in combined || statusCode == 429 ->
            "درخواست به تازگی ارسال شده است. لطفاً ۶۰ ثانیه صبر کنید و دوباره تلاش نمایید."
        "email_provider_disabled" in combined || "email logins are disabled" in combined || "signups not allowed" in combined ->
            "ورود با ایمیل در پنل Supabase غیرفعال است. در بخش Authentication -> Providers -> Email آن را فعال کنید."
        "invalid api key" in combined || "invalid jwt" in combined || ("apikey" in combined && "invalid" in combined) ->
            "کلید SUPABASE_ANON_KEY نامعتبر است. کلید anon public پروژه را بررسی کنید."
        statusCode == 401 ->
            "نشست کاربری شما منقضی شده یا معتبر نیست. لطفاً یک بار خارج شده و مجدداً وارد حساب خود شوید."
        "bucket not found" in combined || ("event-covers" in combined && "not found" in combined) ->
            "فضای ذخیره‌سازی تصاویر (Bucket: event-covers) هنوز در Supabase ایجاد نشده است. از پنل مدیریت -> وضعیت دیتابیس، کد SQL را کپی و اجرا کنید."
        "payload too large" in combined || "entity too large" in combined || statusCode == 413 ->
            "حجم تصویر انتخاب‌شده بیش از حد مجاز است. لطفاً تصویر کوچک‌تری انتخاب کنید."
        "duplicate key value" in combined || "duplicate_team" in combined || "teams_season_id_normalized_name_key" in combined ->
            "تیمی با این نام قبلاً در این رویداد ثبت شده است."
        "row-level security" in combined || "42501" in combined || "permission denied" in combined || statusCode == 403 ->
            "دسترسی لازم در سرور وجود ندارد. تنها ادمین‌های مجاز اجازه تغییر این بخش را دارند."
        "42p01" in combined || "pgrst205" in combined || "pgrst204" in combined ||
            ("relation" in combined && "does not exist" in combined) ||
            ("could not find the table" in combined) ||
            ("could not find the" in combined && "column" in combined) ||
            ("schema cache" in combined) ->
            "ساختار جداول دیتابیس Supabase نیاز به بروزرسانی دارد. از پنل مدیریت -> وضعیت دیتابیس، کد SQL را کپی و در SQL Editor اجرا کنید."
        "unable to resolve host" in combined || "unknownhostexception" in combined ->
            "آدرس سرور Supabase یافت نشد یا اینترنت قطع است. اتصال اینترنت خود را بررسی کنید."
        "failed to connect" in combined || "timeout" in combined || "sockettimeout" in combined || "sslhandshake" in combined ->
            "اتصال شبکه به سرور Supabase برقرار نشد. اینترنت خود را بررسی کرده و دوباره تلاش کنید."
        raw.isNotBlank() && raw.any { it in '\u0600'..'\u06FF' } ->
            throwable.message ?: "خطا در انجام عملیات."
        else -> {
            val detail = raw.take(140).ifBlank { "نامشخص" }
            "خطای سرور Supabase: $detail"
        }
    }
}
