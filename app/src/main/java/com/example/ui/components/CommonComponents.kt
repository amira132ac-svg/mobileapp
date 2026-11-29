package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun String.toPersianDigits(): String {
    val persian = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')
    val sb = StringBuilder(length)
    for (c in this) {
        if (c in '0'..'9') sb.append(persian[c - '0']) else sb.append(c)
    }
    return sb.toString()
}

fun Int.toFa(): String = this.toString().toPersianDigits()
fun Long.toFa(): String = this.toString().toPersianDigits()

fun formatTimestampFa(tsMillis: Long?): String {
    val date = Date(tsMillis ?: System.currentTimeMillis())
    val sdf = SimpleDateFormat("yyyy/MM/dd - HH:mm", Locale.US)
    return sdf.format(date).toPersianDigits()
}

fun parseHexColor(hex: String, fallback: Color = TmRoyalBlue): Color {
    return try {
        val cleaned = hex.trim().removePrefix("#")
        val colorInt = cleaned.toLong(16)
        when (cleaned.length) {
            6 -> Color(0xFF000000L or colorInt)
            8 -> Color(colorInt)
            else -> fallback
        }
    } catch (_: Exception) {
        fallback
    }
}

val TEAM_ACCENT_PRESETS = listOf(
    "#1D6BFF",
    "#8B5CF6",
    "#10B981",
    "#F59E0B",
    "#EF4444",
    "#06B6D4",
    "#EC4899",
    "#6366F1"
)

@Composable
fun CosmicCard(
    modifier: Modifier = Modifier,
    accentBorder: Color = CosmicBorder.copy(alpha = 0.7f),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            color = CosmicSurface.copy(alpha = 0.92f),
            border = BorderStroke(1.dp, accentBorder),
            tonalElevation = 2.dp
        ) {
            Column(modifier = Modifier.padding(16.dp), content = content)
        }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = CosmicSurface.copy(alpha = 0.92f),
            border = BorderStroke(1.dp, accentBorder),
            tonalElevation = 2.dp
        ) {
            Column(modifier = Modifier.padding(16.dp), content = content)
        }
    }
}

@Composable
fun TeamCrest(
    shortTag: String,
    accentColorHex: String,
    logoBase64: String?,
    size: Dp = 46.dp,
    modifier: Modifier = Modifier
) {
    val accent = remember(accentColorHex) { parseHexColor(accentColorHex) }
    val bitmap = remember(logoBase64) { ImageUtils.decodeBase64ToImageBitmap(logoBase64) }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.linearGradient(
                    listOf(accent.copy(alpha = 0.95f), accent.copy(alpha = 0.45f), CosmicNavy)
                )
            )
            .border(1.2.dp, accent.copy(alpha = 0.85f), RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = shortTag,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = shortTag.ifBlank { "TM" }.take(4).uppercase(),
                fontFamily = RajdhaniFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.34f).sp,
                color = Color.White,
                maxLines = 1
            )
        }
    }
}

@Composable
fun StatusBadge(
    text: String,
    color: Color,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = color,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

fun teamStatusColor(status: TeamStatus): Color = when (status) {
    TeamStatus.APPROVED -> PitchEmerald
    TeamStatus.PENDING -> WarningAmber
    TeamStatus.NEEDS_CORRECTION -> InfinityCyan
    TeamStatus.REJECTED -> AlertCrimson
}

fun seasonStatusColor(status: SeasonStatus): Color = when (status) {
    SeasonStatus.REGISTRATION_OPEN -> PitchEmerald
    SeasonStatus.ACTIVE -> TmRoyalBlue
    SeasonStatus.COMPLETED -> ChampionGold
    SeasonStatus.ARCHIVED -> TextMuted
}

fun matchStatusColor(status: MatchStatus): Color = when (status) {
    MatchStatus.SCHEDULED -> InfinityCyan
    MatchStatus.LIVE -> AlertCrimson
    MatchStatus.COMPLETED -> PitchEmerald
    MatchStatus.POSTPONED -> WarningAmber
}

fun positionColor(pos: PlayerPosition): Color = when (pos) {
    PlayerPosition.GK -> ChampionGold
    PlayerPosition.DEF -> TmRoyalBlue
    PlayerPosition.MID -> PitchEmerald
    PlayerPosition.FWD -> AlertCrimson
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }
        if (actionText != null && onActionClick != null) {
            TextButton(onClick = onActionClick) {
                Text(
                    text = actionText,
                    style = MaterialTheme.typography.labelLarge,
                    color = InfinityCyan
                )
            }
        }
    }
}

@Composable
fun EmptyStatePanel(
    icon: ImageVector,
    title: String,
    message: String,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    CosmicCard(
        modifier = modifier.fillMaxWidth(),
        accentBorder = CosmicBorder.copy(alpha = 0.5f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(InfinityViolet.copy(alpha = 0.14f))
                    .border(1.dp, InfinityViolet.copy(alpha = 0.35f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = InfinityCyan,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onActionClick != null) {
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onActionClick,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
fun ErrorBanner(message: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = AlertCrimson.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, AlertCrimson.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = "خطا",
                tint = AlertCrimson
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary
            )
        }
    }
}

@Composable
fun FormDot(result: Char) {
    val color = when (result) {
        'W' -> PitchEmerald
        'D' -> WarningAmber
        else -> AlertCrimson
    }
    Box(
        modifier = Modifier
            .size(16.dp)
            .clip(CircleShape)
            .background(color.copy(alpha = 0.22f))
            .border(1.dp, color, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = when (result) {
                'W' -> "ب"
                'D' -> "م"
                else -> "ش"
            },
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = color
        )
    }
}
