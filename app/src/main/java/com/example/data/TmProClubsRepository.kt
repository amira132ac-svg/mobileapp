package com.example.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

class TmProClubsRepository {

    fun requireUserId(): String {
        return SupabaseClientManager.currentUser.value?.uid
            ?: throw IllegalStateException("کاربر باید ابتدا وارد حساب خود شود.")
    }

    private fun <T> pollSupabaseFlow(fetcher: suspend () -> T): Flow<UiState<T>> = channelFlow {
        suspend fun fetchAndEmit() {
            if (!SupabaseClientManager.isConfigured()) {
                send(UiState.Error("کلیدهای اتصال Supabase هنوز تنظیم نشده‌اند."))
                return
            }
            try {
                val result = fetcher()
                send(UiState.Success(result))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                send(UiState.Error(toPersianErrorMessage(e)))
            }
        }

        // Initial fetch
        fetchAndEmit()

        // React immediately to any local mutation or credential update
        val triggerJob = launch {
            SupabaseClientManager.refreshTrigger.collect {
                fetchAndEmit()
            }
        }

        // Periodic background sync every 8 seconds across devices
        try {
            while (true) {
                delay(8_000L)
                fetchAndEmit()
            }
        } finally {
            triggerJob.cancel()
        }
    }

    private fun <T> JSONArray.mapObjects(mapper: (JSONObject) -> T): List<T> {
        val list = ArrayList<T>(length())
        for (i in 0 until length()) {
            val obj = optJSONObject(i) ?: continue
            list.add(mapper(obj))
        }
        return list
    }

    // --- JSON MAPPERS ---

    private fun parseUserProfile(obj: JSONObject): UserProfile = UserProfile(
        id = obj.optString("user_id", ""),
        userId = obj.optString("user_id", ""),
        username = obj.optString("username", ""),
        phone = obj.optString("phone", ""),
        displayName = obj.optString("display_name", ""),
        email = obj.optString("email", ""),
        eaId = obj.optString("ea_id", ""),
        contactHandle = obj.optString("contact_handle", "").takeIf { it.isNotBlank() && it != "null" },
        createdAt = SupabaseClientManager.parseIsoTimestampMillis(obj.optString("created_at")),
        updatedAt = SupabaseClientManager.parseIsoTimestampMillis(obj.optString("updated_at"))
    )

    private fun parseSeason(obj: JSONObject): Season = Season(
        id = obj.optString("id", ""),
        name = obj.optString("name", ""),
        code = obj.optString("code", ""),
        status = obj.optString("status", SeasonStatus.REGISTRATION_OPEN.name),
        registrationStart = obj.optString("registration_start", ""),
        registrationEnd = obj.optString("registration_end", ""),
        maxTeams = obj.optLong("max_teams", 16L),
        description = obj.optString("description", "").takeIf { it.isNotBlank() && it != "null" },
        visibility = obj.optString("visibility", "PUBLIC"),
        createdBy = obj.optString("created_by", ""),
        createdAt = SupabaseClientManager.parseIsoTimestampMillis(obj.optString("created_at")),
        updatedAt = SupabaseClientManager.parseIsoTimestampMillis(obj.optString("updated_at"))
    )

    private fun parseGroup(obj: JSONObject): LeagueGroup = LeagueGroup(
        id = obj.optString("id", ""),
        seasonId = obj.optString("season_id", ""),
        name = obj.optString("name", ""),
        orderIndex = obj.optLong("order_index", 0L),
        maxTeams = obj.optLong("max_teams", 8L),
        visibility = obj.optString("visibility", "PUBLIC"),
        createdAt = SupabaseClientManager.parseIsoTimestampMillis(obj.optString("created_at")),
        updatedAt = SupabaseClientManager.parseIsoTimestampMillis(obj.optString("updated_at"))
    )

    private fun parseTeam(obj: JSONObject): Team = Team(
        id = obj.optString("id", ""),
        seasonId = obj.optString("season_id", ""),
        managerId = obj.optString("manager_id", ""),
        managerName = obj.optString("manager_name", ""),
        name = obj.optString("name", ""),
        shortTag = obj.optString("short_tag", ""),
        normalizedName = obj.optString("normalized_name", ""),
        logoBase64 = obj.optString("logo_base64", "").takeIf { it.isNotBlank() && it != "null" },
        accentColorHex = obj.optString("accent_color_hex", "#1D6BFF"),
        clubBio = obj.optString("club_bio", "").takeIf { it.isNotBlank() && it != "null" },
        platform = obj.optString("platform", PlatformType.CROSSPLAY.name),
        status = obj.optString("status", TeamStatus.PENDING.name),
        reviewNote = obj.optString("review_note", "").takeIf { it.isNotBlank() && it != "null" },
        groupId = obj.optString("group_id", "").takeIf { it.isNotBlank() && it != "null" },
        playerCount = obj.optLong("player_count", 0L),
        visibility = obj.optString("visibility", "PUBLIC"),
        createdAt = SupabaseClientManager.parseIsoTimestampMillis(obj.optString("created_at")),
        updatedAt = SupabaseClientManager.parseIsoTimestampMillis(obj.optString("updated_at"))
    )

    private fun parsePlayer(obj: JSONObject): Player = Player(
        id = obj.optString("id", ""),
        teamId = obj.optString("team_id", ""),
        seasonId = obj.optString("season_id", ""),
        managerId = obj.optString("manager_id", ""),
        fullName = obj.optString("full_name", ""),
        gamertag = obj.optString("gamertag", ""),
        position = obj.optString("position", PlayerPosition.MID.name),
        jerseyNumber = obj.optLong("jersey_number", 10L),
        role = obj.optString("role", PlayerRole.PLAYER.name),
        visibility = obj.optString("visibility", "PUBLIC"),
        createdAt = SupabaseClientManager.parseIsoTimestampMillis(obj.optString("created_at")),
        updatedAt = SupabaseClientManager.parseIsoTimestampMillis(obj.optString("updated_at"))
    )

    private fun parseMatch(obj: JSONObject): Match = Match(
        id = obj.optString("id", ""),
        seasonId = obj.optString("season_id", ""),
        groupId = obj.optString("group_id", ""),
        matchweek = obj.optLong("matchweek", 1L),
        homeTeamId = obj.optString("home_team_id", ""),
        homeTeamName = obj.optString("home_team_name", ""),
        homeTeamTag = obj.optString("home_team_tag", ""),
        awayTeamId = obj.optString("away_team_id", ""),
        awayTeamName = obj.optString("away_team_name", ""),
        awayTeamTag = obj.optString("away_team_tag", ""),
        scheduledDateText = obj.optString("scheduled_date_text", ""),
        scheduledTimeText = obj.optString("scheduled_time_text", ""),
        status = obj.optString("status", MatchStatus.SCHEDULED.name),
        homeScore = obj.optLong("home_score", 0L),
        awayScore = obj.optLong("away_score", 0L),
        confirmedBy = obj.optString("confirmed_by", "").takeIf { it.isNotBlank() && it != "null" },
        notes = obj.optString("notes", "").takeIf { it.isNotBlank() && it != "null" },
        visibility = obj.optString("visibility", "PUBLIC"),
        createdAt = SupabaseClientManager.parseIsoTimestampMillis(obj.optString("created_at")),
        updatedAt = SupabaseClientManager.parseIsoTimestampMillis(obj.optString("updated_at"))
    )

    private fun parseAuditLog(obj: JSONObject): ResultAuditLog = ResultAuditLog(
        id = obj.optString("id", ""),
        matchId = obj.optString("match_id", ""),
        seasonId = obj.optString("season_id", ""),
        matchLabel = obj.optString("match_label", ""),
        previousHomeScore = obj.optLong("previous_home_score", 0L),
        previousAwayScore = obj.optLong("previous_away_score", 0L),
        previousStatus = obj.optString("previous_status", MatchStatus.SCHEDULED.name),
        newHomeScore = obj.optLong("new_home_score", 0L),
        newAwayScore = obj.optLong("new_away_score", 0L),
        newStatus = obj.optString("new_status", MatchStatus.COMPLETED.name),
        changedByUid = obj.optString("changed_by_uid", ""),
        changedByEmail = obj.optString("changed_by_email", ""),
        reason = obj.optString("reason", "").takeIf { it.isNotBlank() && it != "null" },
        createdAt = SupabaseClientManager.parseIsoTimestampMillis(obj.optString("created_at"))
    )

    private fun parseAnnouncement(obj: JSONObject): Announcement = Announcement(
        id = obj.optString("id", ""),
        title = obj.optString("title", ""),
        description = obj.optString("description", ""),
        category = obj.optString("category", AnnouncementCategory.GENERAL.name),
        imageBase64 = obj.optString("image_base64", "").takeIf { it.isNotBlank() && it != "null" },
        pinned = obj.optBoolean("pinned", false),
        seasonId = obj.optString("season_id", "").takeIf { it.isNotBlank() && it != "null" },
        authorId = obj.optString("author_id", ""),
        authorName = obj.optString("author_name", ""),
        visibility = obj.optString("visibility", "PUBLIC"),
        createdAt = SupabaseClientManager.parseIsoTimestampMillis(obj.optString("created_at")),
        updatedAt = SupabaseClientManager.parseIsoTimestampMillis(obj.optString("updated_at"))
    )

    private fun parseNotification(obj: JSONObject): NotificationItem = NotificationItem(
        id = obj.optString("id", ""),
        title = obj.optString("title", ""),
        body = obj.optString("body", ""),
        type = obj.optString("type", NotificationType.ANNOUNCEMENT.name),
        relatedId = obj.optString("related_id", "").takeIf { it.isNotBlank() && it != "null" },
        seen = obj.optBoolean("seen", false),
        createdAt = SupabaseClientManager.parseIsoTimestampMillis(obj.optString("created_at"))
    )

    // --- REALTIME POLLING STREAMS ---

    fun observeUserProfile(uid: String): Flow<UiState<UserProfile?>> = pollSupabaseFlow {
        val arr = SupabaseClientManager.selectRows("users", mapOf("user_id" to "eq.$uid"))
        if (arr.length() > 0) parseUserProfile(arr.getJSONObject(0)) else null
    }

    fun observeIsExplicitAdmin(uid: String): Flow<UiState<Boolean>> = pollSupabaseFlow {
        val arr = SupabaseClientManager.selectRows("admins", mapOf("uid" to "eq.$uid"))
        arr.length() > 0
    }

    fun observeSeasons(uid: String): Flow<UiState<List<Season>>> = pollSupabaseFlow {
        SupabaseClientManager.selectRows("seasons", mapOf("order" to "created_at.desc"))
            .mapObjects(::parseSeason)
    }

    fun observeGroups(uid: String): Flow<UiState<List<LeagueGroup>>> = pollSupabaseFlow {
        SupabaseClientManager.selectRows("groups", mapOf("order" to "order_index.asc"))
            .mapObjects(::parseGroup)
    }

    fun observeApprovedTeams(uid: String): Flow<UiState<List<Team>>> = pollSupabaseFlow {
        SupabaseClientManager.selectRows(
            "teams",
            mapOf("status" to "eq.${TeamStatus.APPROVED.name}", "order" to "name.asc")
        ).mapObjects(::parseTeam)
    }

    fun observeMyTeams(uid: String): Flow<UiState<List<Team>>> = pollSupabaseFlow {
        SupabaseClientManager.selectRows(
            "teams",
            mapOf("manager_id" to "eq.$uid", "order" to "created_at.desc")
        ).mapObjects(::parseTeam)
    }

    fun observeAllTeamsForAdmin(uid: String): Flow<UiState<List<Team>>> = pollSupabaseFlow {
        SupabaseClientManager.selectRows("teams", mapOf("order" to "created_at.desc"))
            .mapObjects(::parseTeam)
    }

    fun observePlayers(uid: String): Flow<UiState<List<Player>>> = pollSupabaseFlow {
        SupabaseClientManager.selectRows("players", mapOf("order" to "jersey_number.asc"))
            .mapObjects(::parsePlayer)
    }

    fun observeMatches(uid: String): Flow<UiState<List<Match>>> = pollSupabaseFlow {
        SupabaseClientManager.selectRows("matches", mapOf("order" to "matchweek.asc"))
            .mapObjects(::parseMatch)
    }

    fun observeAnnouncements(uid: String): Flow<UiState<List<Announcement>>> = pollSupabaseFlow {
        SupabaseClientManager.selectRows("announcements", mapOf("order" to "created_at.desc"))
            .mapObjects(::parseAnnouncement)
            .sortedWith(compareByDescending<Announcement> { it.pinned }.thenByDescending { it.createdAt ?: 0L })
    }

    fun observeNotifications(uid: String): Flow<UiState<List<NotificationItem>>> = pollSupabaseFlow {
        SupabaseClientManager.selectRows(
            "notifications",
            mapOf("user_id" to "eq.$uid", "order" to "created_at.desc")
        ).mapObjects(::parseNotification)
    }

    fun observeResultAuditLogs(uid: String): Flow<UiState<List<ResultAuditLog>>> = pollSupabaseFlow {
        SupabaseClientManager.selectRows("result_audit_logs", mapOf("order" to "created_at.desc"))
            .mapObjects(::parseAuditLog)
    }

    // --- USER PROFILE MUTATIONS ---

    suspend fun ensureUserProfile(
        displayName: String,
        email: String,
        username: String = "",
        phone: String = ""
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            val arr = SupabaseClientManager.selectRows("users", mapOf("user_id" to "eq.$uid"))
            if (arr.length() == 0) {
                val safeName = displayName.trim().ifBlank {
                    username.ifBlank { phone.ifBlank { "مدیر تیم" } }
                }.take(60)
                val payload = JSONObject().apply {
                    put("user_id", uid)
                    put("username", username)
                    put("phone", phone)
                    put("display_name", if (safeName.length < 2) "مدیر تیم" else safeName)
                    put("email", email.ifBlank { "user@tmproclubs.ir" })
                    put("ea_id", "")
                }
                SupabaseClientManager.insertRow("users", payload, upsert = true)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateUserProfile(
        displayName: String,
        eaId: String,
        contactHandle: String?
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim()
            require(cleanName.length in 2..60) { "نام نمایشی باید بین ۲ تا ۶۰ کاراکتر باشد." }
            val cleanEa = eaId.trim()
            require(cleanEa.length <= 50) { "شناسه EA نباید بیش از ۵۰ کاراکتر باشد." }
            val cleanContact = contactHandle?.trim()?.takeIf { it.isNotEmpty() }

            val payload = JSONObject().apply {
                put("display_name", cleanName)
                put("ea_id", cleanEa)
                put("contact_handle", cleanContact ?: JSONObject.NULL)
            }
            SupabaseClientManager.updateRows("users", mapOf("user_id" to "eq.$uid"), payload)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- TEAM REGISTRATION & MANAGER MUTATIONS ---

    fun normalizeTeamName(rawName: String): String {
        return rawName.trim().lowercase().replace(Regex("\\s+"), " ")
    }

    suspend fun registerTeam(
        seasonId: String,
        managerName: String,
        name: String,
        shortTag: String,
        platform: PlatformType,
        accentColorHex: String,
        clubBio: String?,
        logoBase64: String?
    ): Result<String> {
        return try {
            val uid = requireUserId()
            val cleanName = name.trim()
            val cleanTag = shortTag.trim().uppercase()
            val cleanManager = managerName.trim().ifBlank { "مدیر تیم" }.take(60)
            val cleanBio = clubBio?.trim()?.takeIf { it.isNotEmpty() }
            val cleanLogo = logoBase64?.takeIf { it.isNotBlank() }

            require(seasonId.isNotBlank()) { "لطفاً فصل مورد نظر را انتخاب کنید." }
            require(cleanName.length in 2..50) { "نام تیم باید بین ۲ تا ۵۰ کاراکتر باشد." }
            require(cleanTag.length in 2..5) { "کد اختصاری تیم باید بین ۲ تا ۵ حرف باشد." }

            val currentSession = SupabaseClientManager.currentUser.value
            ensureUserProfile(
                displayName = cleanManager,
                email = currentSession?.email.orEmpty(),
                username = currentSession?.username.orEmpty(),
                phone = currentSession?.phone.orEmpty()
            )

            val normalized = normalizeTeamName(cleanName)
            val payload = JSONObject().apply {
                put("season_id", seasonId)
                put("manager_id", uid)
                put("manager_name", cleanManager)
                put("name", cleanName)
                put("short_tag", cleanTag)
                put("normalized_name", normalized)
                if (cleanLogo != null) put("logo_base64", cleanLogo)
                put("accent_color_hex", accentColorHex)
                if (cleanBio != null) put("club_bio", cleanBio)
                put("platform", platform.name)
                put("status", TeamStatus.PENDING.name)
                put("player_count", 0)
                put("visibility", "PUBLIC")
            }

            val inserted = SupabaseClientManager.insertRow("teams", payload)
            val newId = if (inserted.length() > 0) inserted.getJSONObject(0).optString("id", "") else ""
            Result.success(newId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateTeamByManager(
        team: Team,
        newName: String,
        newShortTag: String,
        newPlatform: PlatformType,
        newAccentColorHex: String,
        newClubBio: String?,
        newLogoBase64: String?,
        resubmitForReview: Boolean
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            require(team.id.isNotBlank())
            require(team.managerId == uid) { "شما فقط مجاز به ویرایش تیم‌های خود هستید." }
            require(team.statusEnum != TeamStatus.REJECTED) { "تیم رد شده قابل ویرایش نیست." }

            val cleanName = newName.trim()
            val cleanTag = newShortTag.trim().uppercase()
            val cleanBio = newClubBio?.trim()?.takeIf { it.isNotEmpty() }
            val cleanLogo = newLogoBase64?.takeIf { it.isNotBlank() }

            require(cleanName.length in 2..50) { "نام تیم باید بین ۲ تا ۵۰ کاراکتر باشد." }
            require(cleanTag.length in 2..5) { "کد اختصاری تیم باید بین ۲ تا ۵ حرف باشد." }

            val payload = JSONObject().apply {
                put("name", cleanName)
                put("short_tag", cleanTag)
                put("normalized_name", normalizeTeamName(cleanName))
                put("accent_color_hex", newAccentColorHex)
                put("platform", newPlatform.name)
                put("club_bio", cleanBio ?: JSONObject.NULL)
                put("logo_base64", cleanLogo ?: JSONObject.NULL)
                if (resubmitForReview && team.statusEnum == TeamStatus.NEEDS_CORRECTION) {
                    put("status", TeamStatus.PENDING.name)
                    put("review_note", JSONObject.NULL)
                }
            }

            SupabaseClientManager.updateRows("teams", mapOf("id" to "eq.${team.id}"), payload)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteTeamWithLock(team: Team): Result<Unit> {
        return try {
            requireUserId()
            SupabaseClientManager.deleteRows("teams", mapOf("id" to "eq.${team.id}"))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- PLAYER ROSTER MUTATIONS ---

    suspend fun addPlayer(
        team: Team,
        fullName: String,
        gamertag: String,
        position: PlayerPosition,
        jerseyNumber: Int,
        role: PlayerRole,
        existingTeamPlayers: List<Player>
    ): Result<Unit> {
        return try {
            requireUserId()
            val cleanName = fullName.trim()
            val cleanGamer = gamertag.trim()
            require(cleanName.length in 2..60) { "نام بازیکن باید بین ۲ تا ۶۰ کاراکتر باشد." }
            require(cleanGamer.length in 2..40) { "شناسه بازیکن باید بین ۲ تا ۴۰ کاراکتر باشد." }
            require(jerseyNumber in 1..99) { "شماره پیراهن باید بین ۱ تا ۹۹ باشد." }
            require(existingTeamPlayers.none { it.jerseyNumber.toInt() == jerseyNumber }) {
                "شماره پیراهن $jerseyNumber قبلاً به بازیکن دیگری اختصاص یافته است."
            }
            require(existingTeamPlayers.none { it.gamertag.equals(cleanGamer, ignoreCase = true) }) {
                "بازیکنی با این شناسه در تیم ثبت شده است."
            }

            val payload = JSONObject().apply {
                put("team_id", team.id)
                put("season_id", team.seasonId)
                put("manager_id", team.managerId)
                put("full_name", cleanName)
                put("gamertag", cleanGamer)
                put("position", position.name)
                put("jersey_number", jerseyNumber)
                put("role", role.name)
                put("visibility", "PUBLIC")
            }
            SupabaseClientManager.insertRow("players", payload)
            SupabaseClientManager.updateRows(
                "teams",
                mapOf("id" to "eq.${team.id}"),
                JSONObject().put("player_count", existingTeamPlayers.size + 1)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updatePlayer(
        player: Player,
        fullName: String,
        gamertag: String,
        position: PlayerPosition,
        jerseyNumber: Int,
        role: PlayerRole,
        existingTeamPlayers: List<Player>
    ): Result<Unit> {
        return try {
            requireUserId()
            val cleanName = fullName.trim()
            val cleanGamer = gamertag.trim()
            require(cleanName.length in 2..60) { "نام بازیکن باید بین ۲ تا ۶۰ کاراکتر باشد." }
            require(cleanGamer.length in 2..40) { "شناسه بازیکن باید بین ۲ تا ۴۰ کاراکتر باشد." }
            require(jerseyNumber in 1..99) { "شماره پیراهن باید بین ۱ تا ۹۹ باشد." }
            require(existingTeamPlayers.none { it.id != player.id && it.jerseyNumber.toInt() == jerseyNumber }) {
                "شماره پیراهن $jerseyNumber قبلاً استفاده شده است."
            }

            val payload = JSONObject().apply {
                put("full_name", cleanName)
                put("gamertag", cleanGamer)
                put("position", position.name)
                put("jersey_number", jerseyNumber)
                put("role", role.name)
            }
            SupabaseClientManager.updateRows("players", mapOf("id" to "eq.${player.id}"), payload)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun removePlayer(team: Team, player: Player, currentPlayerCount: Int): Result<Unit> {
        return try {
            requireUserId()
            val newCount = (currentPlayerCount - 1).coerceAtLeast(0)
            SupabaseClientManager.deleteRows("players", mapOf("id" to "eq.${player.id}"))
            SupabaseClientManager.updateRows(
                "teams",
                mapOf("id" to "eq.${team.id}"),
                JSONObject().put("player_count", newCount)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- NOTIFICATIONS ---

    suspend fun markNotificationSeen(notificationId: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            SupabaseClientManager.updateRows(
                "notifications",
                mapOf("id" to "eq.$notificationId", "user_id" to "eq.$uid"),
                JSONObject().put("seen", true)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun markAllNotificationsSeen(unreadIds: List<String>): Result<Unit> {
        return try {
            val uid = requireUserId()
            if (unreadIds.isEmpty()) return Result.success(Unit)
            SupabaseClientManager.updateRows(
                "notifications",
                mapOf("user_id" to "eq.$uid", "seen" to "eq.false"),
                JSONObject().put("seen", true)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
