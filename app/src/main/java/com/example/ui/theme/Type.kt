package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import com.example.R

val EstedadFontFamily = FontFamily(
    Font(resId = R.font.estedad_regular, weight = FontWeight.Light),
    Font(resId = R.font.estedad_regular, weight = FontWeight.Normal),
    Font(resId = R.font.estedad_medium, weight = FontWeight.Medium),
    Font(resId = R.font.estedad_semibold, weight = FontWeight.SemiBold),
    Font(resId = R.font.estedad_bold, weight = FontWeight.Bold),
    Font(resId = R.font.estedad_extrabold, weight = FontWeight.ExtraBold),
    Font(resId = R.font.estedad_extrabold, weight = FontWeight.Black)
)

// Alias kept so any existing reference uses the complete Persian Estedad family
val VazirmatnFontFamily = EstedadFontFamily

val RajdhaniFontFamily = FontFamily(
    Font(resId = R.font.rajdhani, weight = FontWeight.Normal),
    Font(resId = R.font.rajdhani, weight = FontWeight.Medium),
    Font(resId = R.font.rajdhani, weight = FontWeight.Bold)
)

private val PersianPlatformStyle = PlatformTextStyle(
    includeFontPadding = false
)

private val PersianLineHeightStyle = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.None
)

val Typography = Typography(
    displayLarge = TextStyle(
        fontFamily = EstedadFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 34.sp,
        lineHeight = 50.sp,
        letterSpacing = 0.sp,
        platformStyle = PersianPlatformStyle,
        lineHeightStyle = PersianLineHeightStyle
    ),
    displayMedium = TextStyle(
        fontFamily = EstedadFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 29.sp,
        lineHeight = 44.sp,
        letterSpacing = 0.sp,
        platformStyle = PersianPlatformStyle,
        lineHeightStyle = PersianLineHeightStyle
    ),
    displaySmall = TextStyle(
        fontFamily = EstedadFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 25.sp,
        lineHeight = 38.sp,
        letterSpacing = 0.sp,
        platformStyle = PersianPlatformStyle,
        lineHeightStyle = PersianLineHeightStyle
    ),
    headlineLarge = TextStyle(
        fontFamily = EstedadFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 23.sp,
        lineHeight = 35.sp,
        letterSpacing = 0.sp,
        platformStyle = PersianPlatformStyle,
        lineHeightStyle = PersianLineHeightStyle
    ),
    headlineMedium = TextStyle(
        fontFamily = EstedadFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 31.sp,
        letterSpacing = 0.sp,
        platformStyle = PersianPlatformStyle,
        lineHeightStyle = PersianLineHeightStyle
    ),
    headlineSmall = TextStyle(
        fontFamily = EstedadFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.sp,
        platformStyle = PersianPlatformStyle,
        lineHeightStyle = PersianLineHeightStyle
    ),
    titleLarge = TextStyle(
        fontFamily = EstedadFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 17.sp,
        lineHeight = 27.sp,
        letterSpacing = 0.sp,
        platformStyle = PersianPlatformStyle,
        lineHeightStyle = PersianLineHeightStyle
    ),
    titleMedium = TextStyle(
        fontFamily = EstedadFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.sp,
        platformStyle = PersianPlatformStyle,
        lineHeightStyle = PersianLineHeightStyle
    ),
    titleSmall = TextStyle(
        fontFamily = EstedadFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.5.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.sp,
        platformStyle = PersianPlatformStyle,
        lineHeightStyle = PersianLineHeightStyle
    ),
    bodyLarge = TextStyle(
        fontFamily = EstedadFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.5.sp,
        lineHeight = 25.sp,
        letterSpacing = 0.sp,
        platformStyle = PersianPlatformStyle,
        lineHeightStyle = PersianLineHeightStyle
    ),
    bodyMedium = TextStyle(
        fontFamily = EstedadFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp,
        platformStyle = PersianPlatformStyle,
        lineHeightStyle = PersianLineHeightStyle
    ),
    bodySmall = TextStyle(
        fontFamily = EstedadFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.5.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.sp,
        platformStyle = PersianPlatformStyle,
        lineHeightStyle = PersianLineHeightStyle
    ),
    labelLarge = TextStyle(
        fontFamily = EstedadFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.5.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp,
        platformStyle = PersianPlatformStyle,
        lineHeightStyle = PersianLineHeightStyle
    ),
    labelMedium = TextStyle(
        fontFamily = EstedadFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.sp,
        platformStyle = PersianPlatformStyle,
        lineHeightStyle = PersianLineHeightStyle
    ),
    labelSmall = TextStyle(
        fontFamily = EstedadFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 10.5.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.sp,
        platformStyle = PersianPlatformStyle,
        lineHeightStyle = PersianLineHeightStyle
    )
)
