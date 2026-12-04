package com.example.data

import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

class AdminCompetitionRepository {

    private fun requireAdminUid(): String =
        SupabaseClientManager.currentUser.value?.uid
            ?: throw IllegalStateException("دسترسی مدیر تایید نشد.")

    private fun currentAdminIdentifier(): String {
        val u = SupabaseClientManager.currentUser.value
        return u?.username?.takeIf { it.isNotBlank() }
            ?: u?.phone?.takeIf { it.isNotBlank() }
            ?: u?.email?.takeIf { it.isNotBlank() }
            ?: "admin@tmproclubs.ir"
    }

    private suspend fun sendNotificationToUser(
        targetUserId: String,
        title: String,
        body: String,
        type: NotificationType,
        relatedId: String? = null
    ) {
        if (targetUserId.isBlank()) return
        val payload = JSONObject().apply {
            put("user_id", targetUserId)
            put("title", title.take(120))
            put("body", body.take(500))
            put("type", type.name)
            if (!relatedId.isNullOrBlank()) put("related_id", relatedId)
            put("seen", false)
        }
        try {
            SupabaseClientManager.insertRow("notifications", payload)
        } catch (_: Exception) {
        }
    }

    // --- FLEXIBLE PLATFORM EVENTS (stored in public.seasons) ---

    suspend fun createEvent(
        name: String,
        code: String,
        eventType: EventType,
        customTypeLabel: String?,
        status: SeasonStatus,
        registrationEnabled: Boolean,
        registrationStart: String,
        registrationEnd: String,
        maxTeams: Int,
        minPlayers: Int,
        maxPlayers: Int,
        platformRequirement: PlatformType,
        formatLabel: String?,
        entryInfo: String?,
        prizeInfo: String?,
        rulesSummary: String?,
        description: String?,
        featuredOnHome: Boolean,
        displayOrder: Int,
        coverImageBytes: ByteArray?
    ): Result<String> {
        return try {
            val uid = requireAdminUid()
            val cleanName = name.trim()
            val cleanCode = code.trim().uppercase()
            val cleanStart = registrationStart.trim()
            val cleanEnd = registrationEnd.trim()
            val cleanDesc = description?.trim()?.takeIf { it.isNotEmpty() }
            val cleanCustomType = customTypeLabel?.trim()?.takeIf { it.isNotEmpty() }
            val cleanFormat = formatLabel?.trim()?.takeIf { it.isNotEmpty() }
            val cleanEntry = entryInfo?.trim()?.takeIf { it.isNotEmpty() }
            val cleanPrize = prizeInfo?.trim()?.takeIf { it.isNotEmpty() }
            val cleanRules = rulesSummary?.trim()?.takeIf { it.isNotEmpty() }

            require(cleanName.length in 2..80) { "عنوان رویداد باید بین ۲ تا ۸۰ کاراکتر باشد." }
            require(cleanCode.length in 1..16) { "کد رویداد باید بین ۱ تا ۱۶ کاراکتر باشد." }
            require(maxTeams in 2..256) { "حداکثر تیم‌ها باید بین ۲ تا ۲۵۶ باشد." }

            var uploadedUrl: String? = null
            var uploadedPath: String? = null
            if (coverImageBytes != null && coverImageBytes.isNotEmpty()) {
                val (url, path) = SupabaseClientManager.uploadEventCoverImage(coverImageBytes, cleanCode)
                uploadedUrl = url
                uploadedPath = path
            }

            val payload = JSONObject().apply {
                put("name", cleanName)
                put("code", cleanCode)
                put("status", status.name)
                put("registration_start", cleanStart)
                put("registration_end", cleanEnd)
                put("max_teams", maxTeams)
                put("description", cleanDesc ?: JSONObject.NULL)
                put("visibility", "PUBLIC")
                put("created_by", uid)
                put("event_type", eventType.name)
                put("custom_type_label", cleanCustomType ?: JSONObject.NULL)
                put("cover_image_url", uploadedUrl ?: JSONObject.NULL)
                put("cover_image_path", uploadedPath ?: JSONObject.NULL)
                put("featured_on_home", featuredOnHome)
                put("display_order", displayOrder)
                put("registration_enabled", registrationEnabled)
                put("format_label", cleanFormat ?: JSONObject.NULL)
                put("platform_requirement", platformRequirement.name)
                put("min_players", minPlayers.coerceIn(1, 50))
                put("max_players", maxPlayers.coerceIn(minPlayers.coerceIn(1, 50), 60))
                put("entry_info", cleanEntry ?: JSONObject.NULL)
                put("prize_info", cleanPrize ?: JSONObject.NULL)
                put("rules_summary", cleanRules ?: JSONObject.NULL)
            }
            val arr = SupabaseClientManager.insertRow("seasons", payload)
            val id = if (arr.length() > 0) arr.getJSONObject(0).optString("id", "") else ""
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateEvent(
        existing: Season,
        name: String,
        code: String,
        eventType: EventType,
        customTypeLabel: String?,
        status: SeasonStatus,
        registrationEnabled: Boolean,
        registrationStart: String,
        registrationEnd: String,
        maxTeams: Int,
        minPlayers: Int,
        maxPlayers: Int,
        platformRequirement: PlatformType,
        formatLabel: String?,
        entryInfo: String?,
        prizeInfo: String?,
        rulesSummary: String?,
        description: String?,
        featuredOnHome: Boolean,
        displayOrder: Int,
        newCoverImageBytes: ByteArray?,
        removeCoverImage: Boolean
    ): Result<Unit> {
        return try {
            requireAdminUid()
            val cleanName = name.trim()
            val cleanCode = code.trim().uppercase()
            val cleanStart = registrationStart.trim()
            val cleanEnd = registrationEnd.trim()
            val cleanDesc = description?.trim()?.takeIf { it.isNotEmpty() }
            val cleanCustomType = customTypeLabel?.trim()?.takeIf { it.isNotEmpty() }
            val cleanFormat = formatLabel?.trim()?.takeIf { it.isNotEmpty() }
            val cleanEntry = entryInfo?.trim()?.takeIf { it.isNotEmpty() }
            val cleanPrize = prizeInfo?.trim()?.takeIf { it.isNotEmpty() }
            val cleanRules = rulesSummary?.trim()?.takeIf { it.isNotEmpty() }

            require(cleanName.length in 2..80) { "عنوان رویداد باید بین ۲ تا ۸۰ کاراکتر باشد." }
            require(cleanCode.length in 1..16) { "کد رویداد باید بین ۱ تا ۱۶ کاراکتر باشد." }
            require(maxTeams in 2..256) { "حداکثر تیم‌ها باید بین ۲ تا ۲۵۶ باشد." }

            var finalCoverUrl: String? = existing.coverImageUrl
            var finalCoverPath: String? = existing.coverImagePath
            val oldPath = existing.coverImagePath

            if (newCoverImageBytes != null && newCoverImageBytes.isNotEmpty()) {
                val (url, path) = SupabaseClientManager.uploadEventCoverImage(newCoverImageBytes, cleanCode)
                finalCoverUrl = url
                finalCoverPath = path
                if (!oldPath.isNullOrBlank() && oldPath != path) {
                    SupabaseClientManager.deleteEventCoverImage(oldPath)
                }
            } else if (removeCoverImage) {
                finalCoverUrl = null
                finalCoverPath = null
                if (!oldPath.isNullOrBlank()) {
                    SupabaseClientManager.deleteEventCoverImage(oldPath)
                }
            }

            val payload = JSONObject().apply {
                put("name", cleanName)
                put("code", cleanCode)
                put("status", status.name)
                put("registration_start", cleanStart)
                put("registration_end", cleanEnd)
                put("max_teams", maxTeams)
                put("description", cleanDesc ?: JSONObject.NULL)
                put("event_type", eventType.name)
                put("custom_type_label", cleanCustomType ?: JSONObject.NULL)
                put("cover_image_url", finalCoverUrl ?: JSONObject.NULL)
                put("cover_image_path", finalCoverPath ?: JSONObject.NULL)
                put("featured_on_home", featuredOnHome)
                put("display_order", displayOrder)
                put("registration_enabled", registrationEnabled)
                put("format_label", cleanFormat ?: JSONObject.NULL)
                put("platform_requirement", platformRequirement.name)
                put("min_players", minPlayers.coerceIn(1, 50))
                put("max_players", maxPlayers.coerceIn(minPlayers.coerceIn(1, 50), 60))
                put("entry_info", cleanEntry ?: JSONObject.NULL)
                put("prize_info", cleanPrize ?: JSONObject.NULL)
                put("rules_summary", cleanRules ?: JSONObject.NULL)
            }
            SupabaseClientManager.updateRows("seasons", mapOf("id" to "eq.${existing.id}"), payload)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateSeasonStatus(seasonId: String, newStatus: SeasonStatus): Result<Unit> {
        return try {
            requireAdminUid()
            SupabaseClientManager.updateRows(
                "seasons",
                mapOf("id" to "eq.$seasonId"),
                JSONObject().put("status", newStatus.name)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateEventRegistrationEnabled(eventId: String, enabled: Boolean): Result<Unit> {
        return try {
            requireAdminUid()
            SupabaseClientManager.updateRows(
                "seasons",
                mapOf("id" to "eq.$eventId"),
                JSONObject().put("registration_enabled", enabled)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateEventFeatured(eventId: String, featured: Boolean): Result<Unit> {
        return try {
            requireAdminUid()
            SupabaseClientManager.updateRows(
                "seasons",
                mapOf("id" to "eq.$eventId"),
                JSONObject().put("featured_on_home", featured)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteSeason(season: Season): Result<Unit> {
        return try {
            requireAdminUid()
            SupabaseClientManager.deleteRows("seasons", mapOf("id" to "eq.${season.id}"))
            if (!season.coverImagePath.isNullOrBlank()) {
                SupabaseClientManager.deleteEventCoverImage(season.coverImagePath)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- HOMEPAGE CONTENT SETTINGS (public.platform_settings + synchronized Supabase carrier) ---

    suspend fun updatePlatformHomeConfig(
        existing: PlatformHomeConfig,
        heroTitle: String,
        heroSubtitle: String,
        bannerNotice: String?,
        showStatsStrip: Boolean,
        showActiveEventsSection: Boolean,
        showUpcomingEventsSection: Boolean,
        showUpcomingMatches: Boolean,
        showNewsSection: Boolean,
        featuredEventId: String?,
        newHeroBannerBytes: ByteArray?,
        newHeroBannerBase64: String?,
        removeHeroBanner: Boolean
    ): Result<Unit> {
        return try {
            val adminUid = requireAdminUid()
            val cleanTitle = heroTitle.trim()
            val cleanSubtitle = heroSubtitle.trim()
            val cleanNotice = bannerNotice?.trim()?.takeIf { it.isNotEmpty() }
            require(cleanTitle.length in 2..120) { "عنوان صفحه اصلی باید بین ۲ تا ۱۲۰ کاراکتر باشد." }
            require(cleanSubtitle.length in 2..240) { "زیرعنوان صفحه اصلی باید بین ۲ تا ۲۴۰ کاراکتر باشد." }

            var finalHeroImageUrl = existing.heroImageUrl
            var finalHeroImagePath = existing.heroImagePath
            var finalHeroImageBase64 = existing.heroImageBase64

            if (removeHeroBanner) {
                SupabaseClientManager.deleteEventCoverImage(existing.heroImagePath)
                finalHeroImageUrl = null
                finalHeroImagePath = null
                finalHeroImageBase64 = null
            } else if (newHeroBannerBytes != null && newHeroBannerBytes.isNotEmpty()) {
                try {
                    val (uploadedUrl, uploadedPath) = SupabaseClientManager.uploadEventCoverImage(
                        imageBytes = newHeroBannerBytes,
                        eventKeyHint = "homepage_banner"
                    )
                    if (!existing.heroImagePath.isNullOrBlank() && existing.heroImagePath != uploadedPath) {
                        SupabaseClientManager.deleteEventCoverImage(existing.heroImagePath)
                    }
                    finalHeroImageUrl = uploadedUrl
                    finalHeroImagePath = uploadedPath
                } catch (_: Exception) {
                }
                if (!newHeroBannerBase64.isNullOrBlank()) {
                    finalHeroImageBase64 = newHeroBannerBase64
                }
            }

            val updatedConfig = PlatformHomeConfig(
                id = "homepage",
                heroTitle = cleanTitle,
                heroSubtitle = cleanSubtitle,
                bannerNotice = cleanNotice,
                heroImageUrl = finalHeroImageUrl,
                heroImagePath = finalHeroImagePath,
                heroImageBase64 = finalHeroImageBase64,
                showStatsStrip = showStatsStrip,
                showActiveEventsSection = showActiveEventsSection,
                showUpcomingEventsSection = showUpcomingEventsSection,
                showUpcomingMatches = showUpcomingMatches,
                showNewsSection = showNewsSection,
                featuredEventId = featuredEventId?.takeIf { it.isNotBlank() }
            )

            var savedToDedicated = false
            val fullPayload = JSONObject().apply {
                put("id", "homepage")
                put("hero_title", updatedConfig.heroTitle)
                put("hero_subtitle", updatedConfig.heroSubtitle)
                put("banner_notice", updatedConfig.bannerNotice ?: JSONObject.NULL)
                put("hero_image_url", updatedConfig.heroImageUrl ?: JSONObject.NULL)
                put("hero_image_path", updatedConfig.heroImagePath ?: JSONObject.NULL)
                put("show_stats_strip", updatedConfig.showStatsStrip)
                put("show_active_events_section", updatedConfig.showActiveEventsSection)
                put("show_upcoming_events_section", updatedConfig.showUpcomingEventsSection)
                put("show_upcoming_matches", updatedConfig.showUpcomingMatches)
                put("show_news_section", updatedConfig.showNewsSection)
                put("featured_event_id", updatedConfig.featuredEventId ?: JSONObject.NULL)
            }
            try {
                SupabaseClientManager.insertRow("platform_settings", fullPayload, upsert = true)
                savedToDedicated = true
            } catch (e: SupabaseApiException) {
                val lower = (e.message + " " + e.rawBody).lowercase()
                if ("pgrst204" in lower || "column" in lower) {
                    try {
                        val compatPayload = JSONObject().apply {
                            put("id", "homepage")
                            put("hero_title", updatedConfig.heroTitle)
                            put("hero_subtitle", updatedConfig.heroSubtitle)
                            put("banner_notice", updatedConfig.bannerNotice ?: JSONObject.NULL)
                            put("show_stats_strip", updatedConfig.showStatsStrip)
                            put("show_upcoming_matches", updatedConfig.showUpcomingMatches)
                            put("show_news_section", updatedConfig.showNewsSection)
                            put("featured_event_id", updatedConfig.featuredEventId ?: JSONObject.NULL)
                        }
                        SupabaseClientManager.insertRow("platform_settings", compatPayload, upsert = true)
                        savedToDedicated = true
                    } catch (_: Exception) {
                    }
                }
            } catch (_: Exception) {
            }

            var savedToCarrier = false
            try {
                val configJsonStr = TmProClubsRepository.encodeHomeConfigToJson(updatedConfig)
                val existingCarrier = SupabaseClientManager.selectRows(
                    table = "announcements",
                    queryParams = mapOf(
                        "title" to "eq.${TmProClubsRepository.HOME_CONFIG_SYSTEM_TITLE}",
                        "limit" to "1"
                    )
                )
                if (existingCarrier.length() > 0) {
                    val carrierId = existingCarrier.getJSONObject(0).optString("id")
                    val patchObj = JSONObject().apply {
                        put("description", configJsonStr)
                        put("image_base64", updatedConfig.heroImageBase64 ?: JSONObject.NULL)
                        put("visibility", "SYSTEM_CONFIG")
                    }
                    SupabaseClientManager.updateRows(
                        table = "announcements",
                        filters = mapOf("id" to "eq.$carrierId"),
                        payload = patchObj
                    )
                } else {
                    val insertObj = JSONObject().apply {
                        put("title", TmProClubsRepository.HOME_CONFIG_SYSTEM_TITLE)
                        put("description", configJsonStr)
                        put("category", AnnouncementCategory.GENERAL.name)
                        put("image_base64", updatedConfig.heroImageBase64 ?: JSONObject.NULL)
                        put("pinned", false)
                        put("season_id", JSONObject.NULL)
                        put("author_id", adminUid)
                        put("author_name", "SYSTEM")
                        put("visibility", "SYSTEM_CONFIG")
                    }
                    SupabaseClientManager.insertRow(table = "announcements", payload = insertObj)
                }
                savedToCarrier = true
            } catch (e: Exception) {
                if (!savedToDedicated) throw e
            }

            if (!savedToDedicated && !savedToCarrier) {
                error("خطا در ذخیره تنظیمات صفحه اصلی در Supabase.")
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- GROUPS ---

    suspend fun createGroup(
        seasonId: String,
        name: String,
        orderIndex: Int,
        maxTeams: Int
    ): Result<String> {
        return try {
            requireAdminUid()
            val cleanName = name.trim()
            require(seasonId.isNotBlank()) { "رویداد انتخاب نشده است." }
            require(cleanName.length in 1..60) { "نام گروه باید بین ۱ تا ۶۰ کاراکتر باشد." }

            val payload = JSONObject().apply {
                put("season_id", seasonId)
                put("name", cleanName)
                put("order_index", orderIndex.coerceIn(0, 100))
                put("max_teams", maxTeams)
                put("visibility", "PUBLIC")
            }
            val arr = SupabaseClientManager.insertRow("groups", payload)
            val id = if (arr.length() > 0) arr.getJSONObject(0).optString("id", "") else ""
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteGroup(groupId: String): Result<Unit> {
        return try {
            requireAdminUid()
            SupabaseClientManager.deleteRows("groups", mapOf("id" to "eq.$groupId"))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- TEAM REVIEW & GROUP ASSIGNMENT ---

    suspend fun reviewTeam(
        team: Team,
        newStatus: TeamStatus,
        reviewNote: String?
    ): Result<Unit> {
        return try {
            requireAdminUid()
            val cleanNote = reviewNote?.trim()?.takeIf { it.isNotEmpty() }
            val payload = JSONObject().apply {
                put("status", newStatus.name)
                put("review_note", cleanNote ?: JSONObject.NULL)
            }
            SupabaseClientManager.updateRows("teams", mapOf("id" to "eq.${team.id}"), payload)

            val (notifTitle, notifBody, notifType) = when (newStatus) {
                TeamStatus.APPROVED -> Triple(
                    "تأیید ثبت‌نام تیم ${team.name}",
                    "تبریک! ثبت‌نام تیم ${team.name} در رویداد TMPROCLUBS تأیید شد.${cleanNote?.let { " توضیحات: $it" } ?: ""}",
                    NotificationType.REGISTRATION_APPROVED
                )
                TeamStatus.REJECTED -> Triple(
                    "رد ثبت‌نام تیم ${team.name}",
                    "متأسفانه درخواست ثبت‌نام تیم ${team.name} تأیید نشد.${cleanNote?.let { " دلیل: $it" } ?: ""}",
                    NotificationType.REGISTRATION_REJECTED
                )
                TeamStatus.NEEDS_CORRECTION -> Triple(
                    "نیاز به اصلاح اطلاعات تیم ${team.name}",
                    "مدیریت مسابقات درخواست اصلاح اطلاعات تیم ${team.name} را ثبت کرده است.${cleanNote?.let { " موارد اصلاحی: $it" } ?: ""}",
                    NotificationType.CORRECTION_REQUIRED
                )
                TeamStatus.PENDING -> Triple(
                    "بروزرسانی وضعیت تیم ${team.name}",
                    "وضعیت تیم ${team.name} مجدداً به در انتظار بررسی تغییر یافت.",
                    NotificationType.ANNOUNCEMENT
                )
            }
            sendNotificationToUser(team.managerId, notifTitle, notifBody, notifType, team.id)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun assignTeamToGroup(team: Team, groupId: String?, groupName: String?): Result<Unit> {
        return try {
            requireAdminUid()
            val payload = JSONObject().apply {
                put("group_id", if (!groupId.isNullOrBlank()) groupId else JSONObject.NULL)
            }
            SupabaseClientManager.updateRows("teams", mapOf("id" to "eq.${team.id}"), payload)
            if (!groupName.isNullOrBlank()) {
                sendNotificationToUser(
                    targetUserId = team.managerId,
                    title = "قرعه‌کشی گروه تیم ${team.name}",
                    body = "تیم ${team.name} در گروه «$groupName» قرار گرفت.",
                    type = NotificationType.ANNOUNCEMENT,
                    relatedId = team.id
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- MATCHES, AUTO FIXTURES & OFFICIAL RESULT CONFIRMATION ---

    suspend fun createMatch(
        seasonId: String,
        groupId: String,
        matchweek: Int,
        homeTeam: Team,
        awayTeam: Team,
        scheduledDateText: String,
        scheduledTimeText: String,
        notes: String?
    ): Result<String> {
        return try {
            requireAdminUid()
            require(homeTeam.id != awayTeam.id) { "تیم میزبان و میهمان نمی‌توانند یکسان باشند." }
            val cleanDate = scheduledDateText.trim()
            val cleanTime = scheduledTimeText.trim()
            val cleanNotes = notes?.trim()?.takeIf { it.isNotEmpty() }

            val payload = JSONObject().apply {
                put("season_id", seasonId)
                put("group_id", groupId)
                put("matchweek", matchweek)
                put("home_team_id", homeTeam.id)
                put("home_team_name", homeTeam.name)
                put("home_team_tag", homeTeam.shortTag)
                put("away_team_id", awayTeam.id)
                put("away_team_name", awayTeam.name)
                put("away_team_tag", awayTeam.shortTag)
                put("scheduled_date_text", cleanDate)
                put("scheduled_time_text", cleanTime)
                put("status", MatchStatus.SCHEDULED.name)
                put("home_score", 0)
                put("away_score", 0)
                if (cleanNotes != null) put("notes", cleanNotes)
                put("visibility", "PUBLIC")
            }
            val arr = SupabaseClientManager.insertRow("matches", payload)
            val id = if (arr.length() > 0) arr.getJSONObject(0).optString("id", "") else ""

            val body = "هفته $matchweek: ${homeTeam.name} مقابل ${awayTeam.name} — تاریخ $cleanDate ساعت $cleanTime"
            sendNotificationToUser(homeTeam.managerId, "برنامه مسابقه جدید", body, NotificationType.MATCH_SCHEDULED, id)
            if (awayTeam.managerId != homeTeam.managerId) {
                sendNotificationToUser(awayTeam.managerId, "برنامه مسابقه جدید", body, NotificationType.MATCH_SCHEDULED, id)
            }
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun generateRoundRobinFixtures(
        seasonId: String,
        groupId: String,
        groupTeams: List<Team>,
        defaultDateText: String,
        defaultTimeText: String,
        doubleRoundRobin: Boolean
    ): Result<Int> {
        return try {
            requireAdminUid()
            require(groupTeams.size >= 2) { "برای تولید برنامه مسابقات حداقل ۲ تیم در گروه لازم است." }
            val cleanDate = defaultDateText.trim().ifBlank { "تعیین‌شده توسط مدیر" }
            val cleanTime = defaultTimeText.trim().ifBlank { "۲۲:۰۰" }

            val list: MutableList<Team?> = groupTeams.toMutableList()
            if (list.size % 2 != 0) list.add(null)
            val n = list.size
            val roundsCount = n - 1
            val half = n / 2

            val fixtures = mutableListOf<Triple<Int, Team, Team>>()
            val rotating = list.toMutableList()

            for (round in 0 until roundsCount) {
                val week = round + 1
                for (i in 0 until half) {
                    val t1 = rotating[i]
                    val t2 = rotating[n - 1 - i]
                    if (t1 != null && t2 != null) {
                        if (round % 2 == 0) fixtures.add(Triple(week, t1, t2))
                        else fixtures.add(Triple(week, t2, t1))
                    }
                }
                val last = rotating.removeAt(n - 1)
                rotating.add(1, last)
            }

            if (doubleRoundRobin) {
                val firstLeg = fixtures.toList()
                firstLeg.forEach { (week, home, away) ->
                    fixtures.add(Triple(week + roundsCount, away, home))
                }
            }

            val batchArray = JSONArray()
            fixtures.forEach { (week, home, away) ->
                val obj = JSONObject().apply {
                    put("season_id", seasonId)
                    put("group_id", groupId)
                    put("matchweek", week)
                    put("home_team_id", home.id)
                    put("home_team_name", home.name)
                    put("home_team_tag", home.shortTag)
                    put("away_team_id", away.id)
                    put("away_team_name", away.name)
                    put("away_team_tag", away.shortTag)
                    put("scheduled_date_text", cleanDate)
                    put("scheduled_time_text", cleanTime)
                    put("status", MatchStatus.SCHEDULED.name)
                    put("home_score", 0)
                    put("away_score", 0)
                    put("visibility", "PUBLIC")
                }
                batchArray.put(obj)
            }
            SupabaseClientManager.insertRowsBatch("matches", batchArray)

            groupTeams.map { it.managerId }.distinct().forEach { managerUid ->
                sendNotificationToUser(
                    targetUserId = managerUid,
                    title = "انتشار برنامه کامل مسابقات گروه",
                    body = "تعداد ${fixtures.size} مسابقه جدید برای گروه شما زمان‌بندی و منتشر شد.",
                    type = NotificationType.MATCH_SCHEDULED,
                    relatedId = groupId
                )
            }
            Result.success(fixtures.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateMatchSchedule(
        match: Match,
        newDateText: String,
        newTimeText: String,
        newMatchweek: Int,
        newStatus: MatchStatus,
        notes: String?,
        homeManagerId: String?,
        awayManagerId: String?
    ): Result<Unit> {
        return try {
            requireAdminUid()
            val cleanDate = newDateText.trim()
            val cleanTime = newTimeText.trim()
            val cleanNotes = notes?.trim()?.takeIf { it.isNotEmpty() }

            val payload = JSONObject().apply {
                put("scheduled_date_text", cleanDate)
                put("scheduled_time_text", cleanTime)
                put("matchweek", newMatchweek)
                put("status", newStatus.name)
                put("notes", cleanNotes ?: JSONObject.NULL)
            }
            SupabaseClientManager.updateRows("matches", mapOf("id" to "eq.${match.id}"), payload)

            val timeChanged = cleanDate != match.scheduledDateText || cleanTime != match.scheduledTimeText
            if (timeChanged) {
                val body = "زمان بازی ${match.homeTeamName} و ${match.awayTeamName} به تاریخ $cleanDate ساعت $cleanTime تغییر یافت."
                homeManagerId?.let { sendNotificationToUser(it, "تغییر زمان مسابقه", body, NotificationType.MATCH_TIME_CHANGED, match.id) }
                if (awayManagerId != null && awayManagerId != homeManagerId) {
                    sendNotificationToUser(awayManagerId, "تغییر زمان مسابقه", body, NotificationType.MATCH_TIME_CHANGED, match.id)
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun confirmOfficialMatchResult(
        match: Match,
        homeScore: Int,
        awayScore: Int,
        newStatus: MatchStatus,
        reason: String?,
        homeManagerId: String?,
        awayManagerId: String?
    ): Result<Unit> {
        return try {
            val adminUid = requireAdminUid()
            val cleanReason = reason?.trim()?.takeIf { it.isNotEmpty() }

            val matchUpdates = JSONObject().apply {
                put("home_score", homeScore)
                put("away_score", awayScore)
                put("status", newStatus.name)
                put("confirmed_by", adminUid)
            }
            SupabaseClientManager.updateRows("matches", mapOf("id" to "eq.${match.id}"), matchUpdates)

            val auditPayload = JSONObject().apply {
                put("match_id", match.id)
                put("season_id", match.seasonId)
                put("match_label", "${match.homeTeamName} - ${match.awayTeamName}".take(120))
                put("previous_home_score", match.homeScore)
                put("previous_away_score", match.awayScore)
                put("previous_status", match.status)
                put("new_home_score", homeScore)
                put("new_away_score", awayScore)
                put("new_status", newStatus.name)
                put("changed_by_uid", adminUid)
                put("changed_by_email", currentAdminIdentifier())
                if (cleanReason != null) put("reason", cleanReason)
            }
            SupabaseClientManager.insertRow("result_audit_logs", auditPayload)

            val body = "نتیجه رسمی بازی ${match.homeTeamName} $homeScore - $awayScore ${match.awayTeamName} ثبت و جدول بروزرسانی شد."
            homeManagerId?.let { sendNotificationToUser(it, "تأیید نتیجه رسمی مسابقه", body, NotificationType.RESULT_CONFIRMED, match.id) }
            if (awayManagerId != null && awayManagerId != homeManagerId) {
                sendNotificationToUser(awayManagerId, "تأیید نتیجه رسمی مسابقه", body, NotificationType.RESULT_CONFIRMED, match.id)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteMatch(matchId: String): Result<Unit> {
        return try {
            requireAdminUid()
            SupabaseClientManager.deleteRows("matches", mapOf("id" to "eq.$matchId"))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- ANNOUNCEMENTS ---

    suspend fun publishAnnouncement(
        title: String,
        description: String,
        category: AnnouncementCategory,
        pinned: Boolean,
        seasonId: String?,
        imageBase64: String?,
        authorName: String,
        notifyManagerIds: List<String>
    ): Result<String> {
        return try {
            val uid = requireAdminUid()
            val cleanTitle = title.trim()
            val cleanDesc = description.trim()
            val cleanAuthor = authorName.trim().ifBlank { "مدیریت TMPROCLUBS" }.take(60)
            val cleanImg = imageBase64?.takeIf { it.isNotBlank() }

            val payload = JSONObject().apply {
                put("title", cleanTitle)
                put("description", cleanDesc)
                put("category", category.name)
                if (cleanImg != null) put("image_base64", cleanImg)
                put("pinned", pinned)
                if (!seasonId.isNullOrBlank()) put("season_id", seasonId)
                put("author_id", uid)
                put("author_name", cleanAuthor)
                put("visibility", "PUBLIC")
            }
            val arr = SupabaseClientManager.insertRow("announcements", payload)
            val id = if (arr.length() > 0) arr.getJSONObject(0).optString("id", "") else ""

            notifyManagerIds.distinct().forEach { managerUid ->
                sendNotificationToUser(
                    targetUserId = managerUid,
                    title = "اطلاعیه جدید: $cleanTitle",
                    body = cleanDesc.take(220),
                    type = NotificationType.ANNOUNCEMENT,
                    relatedId = id
                )
            }
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteAnnouncement(announcementId: String): Result<Unit> {
        return try {
            requireAdminUid()
            SupabaseClientManager.deleteRows("announcements", mapOf("id" to "eq.$announcementId"))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
