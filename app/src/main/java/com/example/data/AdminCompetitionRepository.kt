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

    // --- SEASONS ---

    suspend fun createSeason(
        name: String,
        code: String,
        registrationStart: String,
        registrationEnd: String,
        maxTeams: Int,
        description: String?
    ): Result<String> {
        return try {
            val uid = requireAdminUid()
            val cleanName = name.trim()
            val cleanCode = code.trim().uppercase()
            val cleanStart = registrationStart.trim()
            val cleanEnd = registrationEnd.trim()
            val cleanDesc = description?.trim()?.takeIf { it.isNotEmpty() }

            require(cleanName.length in 2..80) { "نام فصل باید بین ۲ تا ۸۰ کاراکتر باشد." }
            require(cleanCode.length in 1..16) { "کد فصل باید بین ۱ تا ۱۶ کاراکتر باشد." }

            val payload = JSONObject().apply {
                put("name", cleanName)
                put("code", cleanCode)
                put("status", SeasonStatus.REGISTRATION_OPEN.name)
                put("registration_start", cleanStart)
                put("registration_end", cleanEnd)
                put("max_teams", maxTeams)
                if (cleanDesc != null) put("description", cleanDesc)
                put("visibility", "PUBLIC")
                put("created_by", uid)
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

    suspend fun deleteSeason(seasonId: String): Result<Unit> {
        return try {
            requireAdminUid()
            SupabaseClientManager.deleteRows("seasons", mapOf("id" to "eq.$seasonId"))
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
            require(seasonId.isNotBlank()) { "فصل انتخاب نشده است." }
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
                    "تبریک! ثبت‌نام تیم ${team.name} در سوپرلیگ تأیید شد.${cleanNote?.let { " توضیحات: $it" } ?: ""}",
                    NotificationType.REGISTRATION_APPROVED
                )
                TeamStatus.REJECTED -> Triple(
                    "رد ثبت‌نام تیم ${team.name}",
                    "متأسفانه درخواست ثبت‌نام تیم ${team.name} تأیید نشد.${cleanNote?.let { " دلیل: $it" } ?: ""}",
                    NotificationType.REGISTRATION_REJECTED
                )
                TeamStatus.NEEDS_CORRECTION -> Triple(
                    "نیاز به اصلاح اطلاعات تیم ${team.name}",
                    "مدیر مسابقات درخواست اصلاح اطلاعات تیم ${team.name} را ثبت کرده است.${cleanNote?.let { " موارد اصلاحی: $it" } ?: ""}",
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
            val cleanAuthor = authorName.trim().ifBlank { "مدیریت سوپرلیگ" }.take(60)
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
