package com.example.data

import androidx.annotation.Keep

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class EventType(val labelFa: String) {
    LEAGUE("لیگ"),
    CUP("جام حذفی"),
    TOURNAMENT("تورنمنت"),
    NATIONS_LEAGUE("لیگ ملت‌ها"),
    REGISTRATION("رویداد ثبت‌نام"),
    CUSTOM("رقابت سفارشی");

    companion object {
        fun fromRaw(raw: String?): EventType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: LEAGUE
    }
}

enum class SeasonStatus(val labelFa: String) {
    REGISTRATION_OPEN("ثبت‌نام باز"),
    UPCOMING("پیش‌رو"),
    ACTIVE("در حال برگزاری"),
    COMPLETED("پایان یافته"),
    ARCHIVED("آرشیو شده");

    companion object {
        fun fromRaw(raw: String): SeasonStatus =
            entries.firstOrNull { it.name == raw } ?: REGISTRATION_OPEN
    }
}

enum class TeamStatus(val labelFa: String) {
    PENDING("در انتظار بررسی"),
    APPROVED("تأیید شده"),
    NEEDS_CORRECTION("نیاز به اصلاح"),
    REJECTED("رد شده");

    companion object {
        fun fromRaw(raw: String): TeamStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class PlatformType(val labelFa: String, val shortLabel: String) {
    PS5("پلی‌استیشن ۵ (PS5)", "PS5"),
    PS4("پلی‌استیشن ۴ (PS4)", "PS4"),
    XBOX("ایکس‌باکس (Xbox)", "Xbox"),
    PC("کامپیوتر (PC)", "PC"),
    CROSSPLAY("کراس‌پلی", "Crossplay");

    companion object {
        val playerSelectablePlatforms: List<PlatformType>
            get() = listOf(PS5, PS4, XBOX, PC)

        fun fromRaw(raw: String?): PlatformType =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: PS5
    }
}

enum class PlayerPosition(val labelFa: String, val shortCode: String) {
    GK("دروازه‌بان", "GK"),
    DEF("مدافع", "DEF"),
    MID("هافبک", "MID"),
    FWD("مهاجم", "FWD");

    companion object {
        fun fromRaw(raw: String): PlayerPosition =
            entries.firstOrNull { it.name == raw } ?: MID
    }
}

enum class PlayerRole(val labelFa: String) {
    CAPTAIN("کاپیتان"),
    VICE_CAPTAIN("نایب کاپیتان"),
    PLAYER("بازیکن");

    companion object {
        fun fromRaw(raw: String): PlayerRole =
            entries.firstOrNull { it.name == raw } ?: PLAYER
    }
}

enum class MatchStatus(val labelFa: String) {
    SCHEDULED("برنامه‌ریزی شده"),
    LIVE("در حال برگزاری"),
    COMPLETED("تأیید نهایی"),
    POSTPONED("معوقه");

    companion object {
        fun fromRaw(raw: String): MatchStatus =
            entries.firstOrNull { it.name == raw } ?: SCHEDULED
    }
}

enum class AnnouncementCategory(val labelFa: String) {
    GENERAL("عمومی"),
    TOURNAMENT("رویدادها"),
    SCHEDULE("برنامه بازی‌ها"),
    RULES("قوانین و مقررات"),
    URGENT("فوری");

    companion object {
        fun fromRaw(raw: String): AnnouncementCategory =
            entries.firstOrNull { it.name == raw } ?: GENERAL
    }
}

enum class NotificationType(val labelFa: String) {
    NEW_TEAM_REGISTRATION("درخواست ثبت تیم جدید"),
    REGISTRATION_APPROVED("تأیید ثبت‌نام"),
    REGISTRATION_REJECTED("رد ثبت‌نام"),
    CORRECTION_REQUIRED("نیاز به اصلاح"),
    MATCH_SCHEDULED("برنامه مسابقه جدید"),
    MATCH_TIME_CHANGED("تغییر زمان مسابقه"),
    RESULT_CONFIRMED("ثبت نتیجه رسمی"),
    ANNOUNCEMENT("اطلاعیه مهم"),
    JOIN_REQUEST("درخواست عضویت در تیم"),
    CONTRACT_OFFER("پیشنهاد قرارداد رسمی"),
    TEAM_MESSAGE("پیام باشگاهی");

    companion object {
        fun fromRaw(raw: String): NotificationType =
            entries.firstOrNull { it.name == raw } ?: ANNOUNCEMENT
    }
}

enum class JoinRequestStatus(val labelFa: String) {
    PENDING("در انتظار بررسی"),
    APPROVED("تأیید شده"),
    REJECTED("رد شده");

    companion object {
        fun fromRaw(raw: String?): JoinRequestStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class ContractStatus(val labelFa: String) {
    PENDING("در انتظار امضای بازیکن"),
    ACCEPTED("تأیید و امضا شده"),
    REJECTED("رد شده");

    companion object {
        fun fromRaw(raw: String?): ContractStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

@Keep
data class UserProfile(
    val id: String = "",
    val userId: String = "",
    val username: String = "",
    val phone: String = "",
    val firstName: String = "",
    val lastName: String = "",
    val displayName: String = "",
    val email: String = "",
    val eaId: String = "",
    val gamertag: String = "",
    val platform: String = PlatformType.PS5.name,
    val contactHandle: String? = null,
    val createdAt: Long? = null,
    val updatedAt: Long? = null
) {
    val platformEnum: PlatformType get() = PlatformType.fromRaw(platform)
    val effectiveGamertag: String get() = gamertag.ifBlank { eaId }
    val fullName: String
        get() = listOf(firstName.trim(), lastName.trim())
            .filter { it.isNotEmpty() }
            .joinToString(" ")
            .ifBlank { displayName }
}

@Keep
data class AdminRecord(
    val id: String = "",
    val uid: String = "",
    val email: String = "",
    val addedBy: String = "",
    val createdAt: Long? = null
)

/**
 * Represents any platform event/competition (League, Cup, Tournament, Nations League,
 * Registration Event, or Custom Competition) stored in public.seasons for full compatibility.
 */
@Keep
data class Season(
    val id: String = "",
    val name: String = "",
    val code: String = "",
    val status: String = SeasonStatus.REGISTRATION_OPEN.name,
    val registrationStart: String = "",
    val registrationEnd: String = "",
    val maxTeams: Long = 16L,
    val description: String? = null,
    val visibility: String = "PUBLIC",
    val createdBy: String = "",
    val createdAt: Long? = null,
    val updatedAt: Long? = null,
    // Flexible platform event fields
    val eventType: String = EventType.LEAGUE.name,
    val customTypeLabel: String? = null,
    val coverImageUrl: String? = null,
    val coverImagePath: String? = null,
    val featuredOnHome: Boolean = false,
    val displayOrder: Int = 0,
    val registrationEnabled: Boolean = true,
    val formatLabel: String? = null,
    val platformRequirement: String = PlatformType.CROSSPLAY.name,
    val minPlayers: Int = 5,
    val maxPlayers: Int = 23,
    val entryInfo: String? = null,
    val prizeInfo: String? = null,
    val rulesSummary: String? = null
) {
    val statusEnum: SeasonStatus get() = SeasonStatus.fromRaw(status)
    val eventTypeEnum: EventType get() = EventType.fromRaw(eventType)
    val platformEnum: PlatformType get() = PlatformType.fromRaw(platformRequirement)
    val displayTypeLabel: String
        get() = if (eventTypeEnum == EventType.CUSTOM && !customTypeLabel.isNullOrBlank()) {
            customTypeLabel
        } else {
            eventTypeEnum.labelFa
        }
    val isRegistrationAvailable: Boolean
        get() = registrationEnabled && statusEnum == SeasonStatus.REGISTRATION_OPEN
}

@Keep
data class PlatformHomeConfig(
    val id: String = "homepage",
    val heroTitle: String = "پلتفرم رسمی TMPROCLUBS",
    val heroSubtitle: String = "مرکز رسمی مدیریت لیگ‌ها، جام‌ها، تورنمنت‌ها و رقابت‌های باشگاهی پروکلابز",
    val bannerNotice: String? = null,
    val heroImageUrl: String? = null,
    val heroImagePath: String? = null,
    val heroImageBase64: String? = null,
    val showStatsStrip: Boolean = true,
    val showActiveEventsSection: Boolean = true,
    val showUpcomingEventsSection: Boolean = true,
    val showUpcomingMatches: Boolean = true,
    val showNewsSection: Boolean = true,
    val featuredEventId: String? = null,
    val updatedAt: Long? = null
)

@Keep
data class LeagueGroup(
    val id: String = "",
    val seasonId: String = "",
    val name: String = "",
    val orderIndex: Long = 0L,
    val maxTeams: Long = 8L,
    val visibility: String = "PUBLIC",
    val createdAt: Long? = null,
    val updatedAt: Long? = null
)

@Keep
data class Team(
    val id: String = "",
    val seasonId: String = "",
    val managerId: String = "",
    val managerName: String = "",
    val name: String = "",
    val shortTag: String = "",
    val normalizedName: String = "",
    val logoBase64: String? = null,
    val accentColorHex: String = "#2563EB",
    val clubBio: String? = null,
    val platform: String = PlatformType.CROSSPLAY.name,
    val status: String = TeamStatus.PENDING.name,
    val reviewNote: String? = null,
    val groupId: String? = null,
    val playerCount: Long = 0L,
    val visibility: String = "PUBLIC",
    val createdAt: Long? = null,
    val updatedAt: Long? = null,
    val isRecruiting: Boolean = false,
    val recruitingPositions: List<PlayerPosition> = emptyList(),
    val recruitingNote: String? = null
) {
    val statusEnum: TeamStatus get() = TeamStatus.fromRaw(status)
    val platformEnum: PlatformType get() = PlatformType.fromRaw(platform)

    val cleanClubBio: String?
        get() = clubBio
            ?.lineSequence()
            ?.filterNot { it.trim().startsWith("__TMP_RECRUIT__:") }
            ?.joinToString("\n")
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
}

@Keep
data class PlayerAccountDirectoryItem(
    val userId: String = "",
    val fullName: String = "",
    val gamertag: String = "",
    val username: String = "",
    val platform: PlatformType = PlatformType.PS5,
    val preferredPosition: PlayerPosition = PlayerPosition.MID,
    val currentTeamName: String? = null
) {
    val displayLabel: String
        get() = buildString {
            append(fullName.ifBlank { gamertag })
            if (gamertag.isNotBlank()) append(" (@$gamertag)")
        }
}

@Keep
data class Player(
    val id: String = "",
    val teamId: String = "",
    val seasonId: String = "",
    val managerId: String = "",
    val fullName: String = "",
    val gamertag: String = "",
    val position: String = PlayerPosition.MID.name,
    val jerseyNumber: Long = 10L,
    val role: String = PlayerRole.PLAYER.name,
    val visibility: String = "PUBLIC",
    val createdAt: Long? = null,
    val updatedAt: Long? = null
) {
    val positionEnum: PlayerPosition get() = PlayerPosition.fromRaw(position)
    val roleEnum: PlayerRole get() = PlayerRole.fromRaw(role)
}

@Keep
data class TeamJoinRequest(
    val id: String = "",
    val teamId: String = "",
    val teamName: String = "",
    val teamTag: String = "",
    val seasonId: String = "",
    val managerId: String = "",
    val playerUserId: String = "",
    val playerName: String = "",
    val playerGamertag: String = "",
    val playerPlatform: String = PlatformType.PS5.name,
    val position: String = PlayerPosition.MID.name,
    val note: String? = null,
    val status: String = JoinRequestStatus.PENDING.name,
    val createdAt: Long? = null,
    val updatedAt: Long? = null
) {
    val statusEnum: JoinRequestStatus get() = JoinRequestStatus.fromRaw(status)
    val platformEnum: PlatformType get() = PlatformType.fromRaw(playerPlatform)
    val positionEnum: PlayerPosition get() = PlayerPosition.fromRaw(position)
}

@Keep
data class PlayerContract(
    val id: String = "",
    val teamId: String = "",
    val teamName: String = "",
    val teamTag: String = "",
    val seasonId: String = "",
    val managerId: String = "",
    val managerName: String = "",
    val playerUserId: String = "",
    val playerName: String = "",
    val playerGamertag: String = "",
    val playerPlatform: String = PlatformType.PS5.name,
    val position: String = PlayerPosition.MID.name,
    val durationText: String = "",
    val termsText: String = "",
    val description: String = "",
    val status: String = ContractStatus.PENDING.name,
    val createdAt: Long? = null,
    val updatedAt: Long? = null
) {
    val statusEnum: ContractStatus get() = ContractStatus.fromRaw(status)
    val platformEnum: PlatformType get() = PlatformType.fromRaw(playerPlatform)
    val positionEnum: PlayerPosition get() = PlayerPosition.fromRaw(position)
}

@Keep
data class ClubMessage(
    val id: String = "",
    val teamId: String = "",
    val teamName: String = "",
    val managerId: String = "",
    val playerUserId: String = "",
    val playerName: String = "",
    val playerGamertag: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val isFromManager: Boolean = false,
    val messageText: String = "",
    val createdAt: Long? = null
)

@Keep
data class Match(
    val id: String = "",
    val seasonId: String = "",
    val groupId: String = "",
    val matchweek: Long = 1L,
    val homeTeamId: String = "",
    val homeTeamName: String = "",
    val homeTeamTag: String = "",
    val awayTeamId: String = "",
    val awayTeamName: String = "",
    val awayTeamTag: String = "",
    val scheduledDateText: String = "",
    val scheduledTimeText: String = "",
    val status: String = MatchStatus.SCHEDULED.name,
    val homeScore: Long = 0L,
    val awayScore: Long = 0L,
    val confirmedBy: String? = null,
    val notes: String? = null,
    val visibility: String = "PUBLIC",
    val createdAt: Long? = null,
    val updatedAt: Long? = null
) {
    val statusEnum: MatchStatus get() = MatchStatus.fromRaw(status)
}

@Keep
data class ResultAuditLog(
    val id: String = "",
    val matchId: String = "",
    val seasonId: String = "",
    val matchLabel: String = "",
    val previousHomeScore: Long = 0L,
    val previousAwayScore: Long = 0L,
    val previousStatus: String = MatchStatus.SCHEDULED.name,
    val newHomeScore: Long = 0L,
    val newAwayScore: Long = 0L,
    val newStatus: String = MatchStatus.COMPLETED.name,
    val changedByUid: String = "",
    val changedByEmail: String = "",
    val reason: String? = null,
    val createdAt: Long? = null
)

@Keep
data class Announcement(
    val id: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = AnnouncementCategory.GENERAL.name,
    val imageBase64: String? = null,
    val pinned: Boolean = false,
    val seasonId: String? = null,
    val authorId: String = "",
    val authorName: String = "",
    val visibility: String = "PUBLIC",
    val createdAt: Long? = null,
    val updatedAt: Long? = null
) {
    val categoryEnum: AnnouncementCategory get() = AnnouncementCategory.fromRaw(category)
}

@Keep
data class NotificationItem(
    val id: String = "",
    val title: String = "",
    val body: String = "",
    val type: String = NotificationType.ANNOUNCEMENT.name,
    val relatedId: String? = null,
    val seen: Boolean = false,
    val createdAt: Long? = null
) {
    val typeEnum: NotificationType get() = NotificationType.fromRaw(type)
}

data class StandingRow(
    val rank: Int,
    val teamId: String,
    val teamName: String,
    val teamTag: String,
    val accentColorHex: String,
    val logoBase64: String?,
    val played: Int,
    val won: Int,
    val drawn: Int,
    val lost: Int,
    val goalsFor: Int,
    val goalsAgainst: Int,
    val goalDifference: Int,
    val points: Int,
    val form: List<Char>
)

data class SeasonHistoricalSummary(
    val season: Season,
    val approvedTeamsCount: Int,
    val completedMatchesCount: Int,
    val totalGoals: Int,
    val leaderName: String?
)
