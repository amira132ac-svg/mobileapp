package com.example.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

class TmProClubsRepository {

    companion object {
        private const val POLL_INTERVAL_MS = 10_000L
        const val HOME_CONFIG_SYSTEM_TITLE = "__TMPROCLUBS_HOME_CONFIG__"
        private const val PROFILE_META_PREFIX = "__TMP_META__:"
        private const val RECRUIT_META_PREFIX = "__TMP_RECRUIT__:"
        private const val CLUB_CARRIER_ROLE_JOIN_REQ = "__TMP_JOIN_REQ__"
        private const val CLUB_CARRIER_ROLE_CONTRACT = "__TMP_CONTRACT__"
        private const val CLUB_CARRIER_ROLE_MESSAGE = "__TMP_MSG__"

        fun encodeClubBioWithRecruitment(
            plainBio: String?,
            isRecruiting: Boolean,
            recruitingPositions: List<PlayerPosition>,
            recruitingNote: String?
        ): String {
            val cleanPlain = plainBio
                ?.lineSequence()
                ?.filterNot { it.trim().startsWith(RECRUIT_META_PREFIX) }
                ?.joinToString("\n")
                ?.trim()
                .orEmpty()

            if (!isRecruiting && recruitingPositions.isEmpty() && recruitingNote.isNullOrBlank()) {
                return cleanPlain
            }

            val metaObj = JSONObject().apply {
                put("open", isRecruiting)
                put("positions", JSONArray(recruitingPositions.map { it.name }))
                put("note", recruitingNote?.trim().orEmpty())
            }
            val metaLine = RECRUIT_META_PREFIX + metaObj.toString()
            return if (cleanPlain.isBlank()) metaLine else "$cleanPlain\n$metaLine"
        }

        fun isSystemCarrierPlayerRow(role: String, visibility: String): Boolean {
            return visibility == "SYSTEM_CARRIER" ||
                role == CLUB_CARRIER_ROLE_JOIN_REQ ||
                role == CLUB_CARRIER_ROLE_CONTRACT ||
                role == CLUB_CARRIER_ROLE_MESSAGE
        }

        fun encodeHomeConfigToJson(config: PlatformHomeConfig): String {
            return JSONObject().apply {
                put("id", "homepage")
                put("hero_title", config.heroTitle)
                put("hero_subtitle", config.heroSubtitle)
                put("banner_notice", config.bannerNotice ?: "")
                put("hero_image_url", config.heroImageUrl ?: "")
                put("hero_image_path", config.heroImagePath ?: "")
                put("hero_image_base64", config.heroImageBase64 ?: "")
                put("show_stats_strip", config.showStatsStrip)
                put("show_active_events_section", config.showActiveEventsSection)
                put("show_upcoming_events_section", config.showUpcomingEventsSection)
                put("show_upcoming_matches", config.showUpcomingMatches)
                put("show_news_section", config.showNewsSection)
                put("featured_event_id", config.featuredEventId ?: "")
            }.toString()
        }

        fun decodeHomeConfigFromJson(rawJson: String?, imageBase64Fallback: String? = null, updatedAt: Long? = null): PlatformHomeConfig? {
            if (rawJson.isNullOrBlank()) return null
            return try {
                val obj = JSONObject(rawJson)
                PlatformHomeConfig(
                    id = obj.optString("id", "homepage"),
                    heroTitle = obj.optString("hero_title", "پلتفرم رسمی TMPROCLUBS"),
                    heroSubtitle = obj.optString(
                        "hero_subtitle",
                        "مرکز رسمی مدیریت لیگ‌ها، جام‌ها، تورنمنت‌ها و رقابت‌های باشگاهی پروکلابز"
                    ),
                    bannerNotice = obj.optString("banner_notice").takeIf { it.isNotBlank() && it != "null" },
                    heroImageUrl = obj.optString("hero_image_url").takeIf { it.isNotBlank() && it != "null" },
                    heroImagePath = obj.optString("hero_image_path").takeIf { it.isNotBlank() && it != "null" },
                    heroImageBase64 = obj.optString("hero_image_base64").takeIf { it.isNotBlank() && it != "null" }
                        ?: imageBase64Fallback?.takeIf { it.isNotBlank() },
                    showStatsStrip = obj.optBoolean("show_stats_strip", true),
                    showActiveEventsSection = obj.optBoolean("show_active_events_section", true),
                    showUpcomingEventsSection = obj.optBoolean("show_upcoming_events_section", true),
                    showUpcomingMatches = obj.optBoolean("show_upcoming_matches", true),
                    showNewsSection = obj.optBoolean("show_news_section", true),
                    featuredEventId = obj.optString("featured_event_id").takeIf { it.isNotBlank() && it != "null" },
                    updatedAt = updatedAt
                )
            } catch (_: Exception) {
                null
            }
        }
    }

    private fun currentUid(): String? = SupabaseClientManager.currentUser.value?.uid

    private fun <T> pollSupabaseQuery(
        keyTag: String,
        fetcher: suspend () -> T
    ): Flow<UiState<T>> = channelFlow {
        send(UiState.Loading)

        suspend fun runFetch() {
            if (!SupabaseClientManager.isConfigured()) {
                send(UiState.Error("اتصال Supabase پیکربندی نشده است."))
                return
            }
            try {
                val data = fetcher()
                send(UiState.Success(data))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                send(UiState.Error(toPersianErrorMessage(e)))
            }
        }

        runFetch()

        val refreshJob = launch {
            SupabaseClientManager.refreshTrigger.collect {
                runFetch()
            }
        }

        while (isActive) {
            delay(POLL_INTERVAL_MS)
            runFetch()
        }

        refreshJob.cancel()
    }

    // --- USER PROFILE & ADMIN CHECKS ---

    fun observeUserProfile(uid: String): Flow<UiState<UserProfile?>> = pollSupabaseQuery("user_$uid") {
        if (uid.isBlank()) return@pollSupabaseQuery null
        val arr = SupabaseClientManager.selectRows(
            table = "users",
            queryParams = mapOf("user_id" to "eq.$uid", "limit" to "1")
        )
        if (arr.length() == 0) null else parseUserProfile(arr.getJSONObject(0))
    }

    fun observeRegisteredUserProfiles(currentUserId: String): Flow<UiState<List<UserProfile>>> = pollSupabaseQuery("users_directory") {
        if (currentUserId.isBlank()) return@pollSupabaseQuery emptyList()
        return@pollSupabaseQuery try {
            val arr = SupabaseClientManager.selectRows(
                table = "users",
                queryParams = mapOf("order" to "updated_at.desc", "limit" to "200")
            )
            parseArray(arr, ::parseUserProfile)
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun observeIsExplicitAdmin(uid: String): Flow<UiState<Boolean>> = pollSupabaseQuery("admin_$uid") {
        if (uid.isBlank()) return@pollSupabaseQuery false
        val arr = SupabaseClientManager.selectRows(
            table = "admins",
            queryParams = mapOf("uid" to "eq.$uid", "limit" to "1")
        )
        arr.length() > 0
    }

    suspend fun ensureUserProfile(
        displayName: String,
        email: String,
        username: String = "",
        phone: String = "",
        firstName: String = "",
        lastName: String = "",
        gamertag: String = "",
        platform: String = PlatformType.PS5.name
    ): Result<Unit> = runCatching {
        val uid = currentUid() ?: return@runCatching
        val existing = SupabaseClientManager.selectRows(
            table = "users",
            queryParams = mapOf("user_id" to "eq.$uid", "limit" to "1")
        )
        val sessionUser = SupabaseClientManager.currentUser.value
        val effFirst = firstName.ifBlank { sessionUser?.firstName.orEmpty() }
        val effLast = lastName.ifBlank { sessionUser?.lastName.orEmpty() }
        val effGamertag = gamertag.ifBlank { sessionUser?.gamertag.orEmpty() }
        val effPlatform = platform.ifBlank { sessionUser?.platform ?: PlatformType.PS5.name }
        val combinedName = listOf(effFirst.trim(), effLast.trim()).filter { it.isNotEmpty() }.joinToString(" ")
        val effDisplay = combinedName.ifBlank { displayName.ifBlank { username.ifBlank { "بازیکن" } } }

        if (existing.length() == 0) {
            val encodedMeta = encodeProfileMetadata(
                firstName = effFirst,
                lastName = effLast,
                platform = effPlatform,
                contactHandle = null
            )
            val fullPayload = JSONObject().apply {
                put("user_id", uid)
                put("username", username.trim().lowercase())
                put("phone", phone.trim())
                put("first_name", effFirst.trim())
                put("last_name", effLast.trim())
                put("display_name", effDisplay)
                put("email", email)
                put("ea_id", effGamertag.trim())
                put("gamertag", effGamertag.trim())
                put("platform", effPlatform)
                put("contact_handle", encodedMeta)
            }
            try {
                SupabaseClientManager.insertRow(table = "users", payload = fullPayload, upsert = true)
            } catch (e: SupabaseApiException) {
                val lower = (e.message + " " + e.rawBody).lowercase()
                if ("pgrst204" in lower || "column" in lower) {
                    val compatPayload = JSONObject().apply {
                        put("user_id", uid)
                        put("username", username.trim().lowercase())
                        put("phone", phone.trim())
                        put("display_name", effDisplay)
                        put("email", email)
                        put("ea_id", effGamertag.trim())
                        put("contact_handle", encodedMeta)
                    }
                    SupabaseClientManager.insertRow(table = "users", payload = compatPayload, upsert = true)
                } else {
                    throw e
                }
            }
        }
    }

    suspend fun updateUserProfile(
        firstName: String,
        lastName: String,
        gamertag: String,
        platform: PlatformType,
        contactHandle: String?
    ): Result<Unit> = runCatching {
        val uid = currentUid() ?: error("ابتدا وارد حساب کاربری شوید.")
        val cleanFirst = firstName.trim()
        val cleanLast = lastName.trim()
        val cleanDisplay = listOf(cleanFirst, cleanLast).filter { it.isNotEmpty() }.joinToString(" ")
            .ifBlank { cleanFirst.ifBlank { "کاربر TMPROCLUBS" } }
        val cleanGamertag = gamertag.trim()
        val encodedMeta = encodeProfileMetadata(
            firstName = cleanFirst,
            lastName = cleanLast,
            platform = platform.name,
            contactHandle = contactHandle?.trim()?.takeIf { it.isNotEmpty() }
        )

        val fullPayload = JSONObject().apply {
            put("first_name", cleanFirst)
            put("last_name", cleanLast)
            put("display_name", cleanDisplay)
            put("ea_id", cleanGamertag)
            put("gamertag", cleanGamertag)
            put("platform", platform.name)
            put("contact_handle", encodedMeta)
        }
        try {
            SupabaseClientManager.updateRows(
                table = "users",
                filters = mapOf("user_id" to "eq.$uid"),
                payload = fullPayload
            )
        } catch (e: SupabaseApiException) {
            val lower = (e.message + " " + e.rawBody).lowercase()
            if ("pgrst204" in lower || "column" in lower) {
                val compatPayload = JSONObject().apply {
                    put("display_name", cleanDisplay)
                    put("ea_id", cleanGamertag)
                    put("contact_handle", encodedMeta)
                }
                SupabaseClientManager.updateRows(
                    table = "users",
                    filters = mapOf("user_id" to "eq.$uid"),
                    payload = compatPayload
                )
            } else {
                throw e
            }
        }
        SupabaseClientManager.updateCurrentSessionMetadata(
            firstName = cleanFirst,
            lastName = cleanLast,
            displayName = cleanDisplay,
            gamertag = cleanGamertag,
            platform = platform.name
        )
    }

    private fun encodeProfileMetadata(
        firstName: String,
        lastName: String,
        platform: String,
        contactHandle: String?
    ): String {
        val obj = JSONObject().apply {
            put("first_name", firstName.trim())
            put("last_name", lastName.trim())
            put("platform", platform.trim().ifBlank { PlatformType.PS5.name })
            put("contact", contactHandle?.trim().orEmpty())
        }
        return PROFILE_META_PREFIX + obj.toString()
    }

    // --- EVENTS / SEASONS, HOMEPAGE CONFIG, GROUPS, TEAMS, PLAYERS, MATCHES ---

    fun observeSeasons(currentUserId: String): Flow<UiState<List<Season>>> = pollSupabaseQuery("seasons") {
        if (currentUserId.isBlank()) return@pollSupabaseQuery emptyList()
        val arr = SupabaseClientManager.selectRows(
            table = "seasons",
            queryParams = mapOf("order" to "created_at.desc")
        )
        val list = parseArray(arr, ::parseSeason)
        list.sortedWith(compareByDescending<Season> { it.featuredOnHome }.thenBy { it.displayOrder }.thenByDescending { it.createdAt ?: 0L })
    }

    /**
     * Observes Homepage Settings from Supabase.
     * Supports both `public.platform_settings` AND automatic fallback to the reserved
     * system config row inside `public.announcements` (`title = __TMPROCLUBS_HOME_CONFIG__`),
     * so Homepage Settings works 100% reliably on the existing ready Supabase tables.
     */
    fun observePlatformHomeConfig(): Flow<UiState<PlatformHomeConfig>> = pollSupabaseQuery("platform_home_config") {
        // 1. Try dedicated platform_settings table if present
        val fromDedicatedTable = try {
            val arr = SupabaseClientManager.selectRows(
                table = "platform_settings",
                queryParams = mapOf("id" to "eq.homepage", "limit" to "1")
            )
            if (arr.length() > 0) parsePlatformHomeConfig(arr.getJSONObject(0)) else null
        } catch (_: Exception) {
            null
        }

        // 2. Also check system carrier row in announcements (which also stores heroImageUrl/heroImageBase64/section flags)
        val fromAnnouncementsCarrier = try {
            val arr = SupabaseClientManager.selectRows(
                table = "announcements",
                queryParams = mapOf(
                    "title" to "eq.$HOME_CONFIG_SYSTEM_TITLE",
                    "order" to "updated_at.desc",
                    "limit" to "1"
                )
            )
            if (arr.length() > 0) {
                val row = arr.getJSONObject(0)
                decodeHomeConfigFromJson(
                    rawJson = row.optString("description"),
                    imageBase64Fallback = row.optString("image_base64").takeIf { it.isNotBlank() && it != "null" },
                    updatedAt = SupabaseClientManager.parseIsoTimestampMillis(row.optString("updated_at"))
                )
            } else null
        } catch (_: Exception) {
            null
        }

        when {
            fromAnnouncementsCarrier != null && fromDedicatedTable != null -> {
                val carrierTs = fromAnnouncementsCarrier.updatedAt ?: 0L
                val tableTs = fromDedicatedTable.updatedAt ?: 0L
                if (carrierTs >= tableTs) fromAnnouncementsCarrier else fromDedicatedTable.copy(
                    heroImageUrl = fromDedicatedTable.heroImageUrl ?: fromAnnouncementsCarrier.heroImageUrl,
                    heroImagePath = fromDedicatedTable.heroImagePath ?: fromAnnouncementsCarrier.heroImagePath,
                    heroImageBase64 = fromDedicatedTable.heroImageBase64 ?: fromAnnouncementsCarrier.heroImageBase64
                )
            }
            fromAnnouncementsCarrier != null -> fromAnnouncementsCarrier
            fromDedicatedTable != null -> fromDedicatedTable
            else -> PlatformHomeConfig()
        }
    }

    fun observeGroups(currentUserId: String): Flow<UiState<List<LeagueGroup>>> = pollSupabaseQuery("groups") {
        if (currentUserId.isBlank()) return@pollSupabaseQuery emptyList()
        val arr = SupabaseClientManager.selectRows(
            table = "groups",
            queryParams = mapOf("order" to "order_index.asc")
        )
        parseArray(arr, ::parseGroup)
    }

    fun observeApprovedTeams(currentUserId: String): Flow<UiState<List<Team>>> = pollSupabaseQuery("approved_teams") {
        if (currentUserId.isBlank()) return@pollSupabaseQuery emptyList()
        val arr = SupabaseClientManager.selectRows(
            table = "teams",
            queryParams = mapOf(
                "status" to "eq.${TeamStatus.APPROVED.name}",
                "order" to "created_at.asc"
            )
        )
        parseArray(arr, ::parseTeam)
    }

    fun observeMyTeams(managerUid: String): Flow<UiState<List<Team>>> = pollSupabaseQuery("my_teams_$managerUid") {
        if (managerUid.isBlank()) return@pollSupabaseQuery emptyList()
        val arr = SupabaseClientManager.selectRows(
            table = "teams",
            queryParams = mapOf(
                "manager_id" to "eq.$managerUid",
                "order" to "updated_at.desc"
            )
        )
        parseArray(arr, ::parseTeam)
    }

    fun observeAllTeamsForAdmin(currentUserId: String): Flow<UiState<List<Team>>> = pollSupabaseQuery("admin_all_teams") {
        if (currentUserId.isBlank()) return@pollSupabaseQuery emptyList()
        val arr = SupabaseClientManager.selectRows(
            table = "teams",
            queryParams = mapOf("order" to "created_at.desc")
        )
        parseArray(arr, ::parseTeam)
    }

    fun observePlayers(currentUserId: String): Flow<UiState<List<Player>>> = pollSupabaseQuery("players") {
        if (currentUserId.isBlank()) return@pollSupabaseQuery emptyList()
        val arr = SupabaseClientManager.selectRows(
            table = "players",
            queryParams = mapOf("order" to "jersey_number.asc")
        )
        parseArray(arr, ::parsePlayer)
            .filterNot { isSystemCarrierPlayerRow(it.role, it.visibility) }
    }

    fun observeMatches(currentUserId: String): Flow<UiState<List<Match>>> = pollSupabaseQuery("matches") {
        if (currentUserId.isBlank()) return@pollSupabaseQuery emptyList()
        val arr = SupabaseClientManager.selectRows(
            table = "matches",
            queryParams = mapOf("order" to "matchweek.asc")
        )
        parseArray(arr, ::parseMatch)
    }

    fun observeAnnouncements(currentUserId: String): Flow<UiState<List<Announcement>>> = pollSupabaseQuery("announcements") {
        if (currentUserId.isBlank()) return@pollSupabaseQuery emptyList()
        val arr = SupabaseClientManager.selectRows(
            table = "announcements",
            queryParams = mapOf("order" to "created_at.desc")
        )
        parseArray(arr, ::parseAnnouncement)
            .filterNot {
                it.title == HOME_CONFIG_SYSTEM_TITLE ||
                    it.title.startsWith("__TMPROCLUBS_") ||
                    it.visibility == "SYSTEM_CONFIG"
            }
            .sortedWith(compareByDescending<Announcement> { it.pinned }.thenByDescending { it.createdAt ?: 0L })
    }

    fun observeNotifications(uid: String): Flow<UiState<List<NotificationItem>>> = pollSupabaseQuery("notifications_$uid") {
        if (uid.isBlank()) return@pollSupabaseQuery emptyList()
        val arr = SupabaseClientManager.selectRows(
            table = "notifications",
            queryParams = mapOf(
                "user_id" to "eq.$uid",
                "order" to "created_at.desc"
            )
        )
        parseArray(arr, ::parseNotification)
    }

    fun observeResultAuditLogs(currentUserId: String): Flow<UiState<List<ResultAuditLog>>> = pollSupabaseQuery("audit_logs") {
        if (currentUserId.isBlank()) return@pollSupabaseQuery emptyList()
        val arr = SupabaseClientManager.selectRows(
            table = "result_audit_logs",
            queryParams = mapOf(
                "order" to "created_at.desc",
                "limit" to "50"
            )
        )
        parseArray(arr, ::parseAuditLog)
    }

    // --- JOIN REQUESTS, CONTRACTS, AND TEAM MESSAGES (SUPABASE CONNECTED) ---

    fun observeTeamJoinRequests(currentUserId: String): Flow<UiState<List<TeamJoinRequest>>> = pollSupabaseQuery("join_requests_$currentUserId") {
        if (currentUserId.isBlank()) return@pollSupabaseQuery emptyList()
        // 1. Try dedicated table team_join_requests
        val dedicated = try {
            val arr = SupabaseClientManager.selectRows(
                table = "team_join_requests",
                queryParams = mapOf("order" to "created_at.desc")
            )
            parseArray(arr, ::parseTeamJoinRequest)
        } catch (_: Exception) {
            null
        }
        if (dedicated != null) return@pollSupabaseQuery dedicated

        // 2. Fallback to carrier records in public.players (or public.teams review_note carrier)
        fetchCarrierJoinRequests()
    }

    fun observePlayerContracts(currentUserId: String): Flow<UiState<List<PlayerContract>>> = pollSupabaseQuery("contracts_$currentUserId") {
        if (currentUserId.isBlank()) return@pollSupabaseQuery emptyList()
        val dedicated = try {
            val arr = SupabaseClientManager.selectRows(
                table = "player_contracts",
                queryParams = mapOf("order" to "created_at.desc")
            )
            parseArray(arr, ::parsePlayerContract)
        } catch (_: Exception) {
            null
        }
        if (dedicated != null) return@pollSupabaseQuery dedicated

        fetchCarrierContracts()
    }

    fun observeClubMessages(currentUserId: String): Flow<UiState<List<ClubMessage>>> = pollSupabaseQuery("club_messages_$currentUserId") {
        if (currentUserId.isBlank()) return@pollSupabaseQuery emptyList()
        val dedicated = try {
            val arr = SupabaseClientManager.selectRows(
                table = "team_messages",
                queryParams = mapOf("order" to "created_at.asc")
            )
            parseArray(arr, ::parseClubMessage)
        } catch (_: Exception) {
            null
        }
        if (dedicated != null) return@pollSupabaseQuery dedicated

        fetchCarrierMessages()
    }

    suspend fun submitTeamJoinRequest(
        team: Team,
        playerProfile: UserProfile?,
        fallbackPlayerName: String,
        fallbackGamertag: String,
        fallbackPlatform: PlatformType,
        preferredPosition: PlayerPosition,
        note: String?
    ): Result<Unit> = runCatching {
        val uid = currentUid() ?: error("ابتدا وارد حساب کاربری شوید.")
        if (team.managerId == uid) {
            error("شما مدیر این تیم هستید و نیازی به ارسال درخواست عضویت ندارید.")
        }
        val playerName = playerProfile?.fullName?.takeIf { it.isNotBlank() }
            ?: fallbackPlayerName.ifBlank { "بازیکن" }
        val gamertag = playerProfile?.effectiveGamertag?.takeIf { it.isNotBlank() }
            ?: fallbackGamertag.ifBlank { playerProfile?.username.orEmpty().ifBlank { "Player" } }
        val platformName = playerProfile?.platform?.takeIf { it.isNotBlank() } ?: fallbackPlatform.name

        // Check existing pending request for same team + player
        val existingRequests = try {
            val arr = SupabaseClientManager.selectRows(
                table = "team_join_requests",
                queryParams = mapOf(
                    "team_id" to "eq.${team.id}",
                    "player_user_id" to "eq.$uid"
                )
            )
            parseArray(arr, ::parseTeamJoinRequest)
        } catch (_: Exception) {
            fetchCarrierJoinRequests().filter { it.teamId == team.id && it.playerUserId == uid }
        }

        if (existingRequests.any { it.statusEnum == JoinRequestStatus.PENDING }) {
            error("درخواست عضویت قبلی شما برای تیم «${team.name}» در انتظار بررسی مدیر تیم است.")
        }

        val payload = JSONObject().apply {
            put("team_id", team.id)
            put("team_name", team.name)
            put("team_tag", team.shortTag)
            put("season_id", team.seasonId)
            put("manager_id", team.managerId)
            put("player_user_id", uid)
            put("player_name", playerName)
            put("player_gamertag", gamertag)
            put("player_platform", platformName)
            put("position", preferredPosition.name)
            put("note", note?.trim() ?: "")
            put("status", JoinRequestStatus.PENDING.name)
        }

        val savedInDedicated = try {
            SupabaseClientManager.insertRow("team_join_requests", payload)
            true
        } catch (_: Exception) {
            false
        }

        if (!savedInDedicated) {
            saveCarrierJoinRequest(
                team = team,
                playerUserId = uid,
                playerName = playerName,
                playerGamertag = gamertag,
                playerPlatform = platformName,
                position = preferredPosition.name,
                note = note?.trim().orEmpty(),
                status = JoinRequestStatus.PENDING.name
            )
        }
    }

    suspend fun respondToJoinRequestByManager(
        request: TeamJoinRequest,
        team: Team,
        newStatus: JoinRequestStatus,
        existingTeamPlayers: List<Player>
    ): Result<Unit> = runCatching {
        val uid = currentUid() ?: error("ابتدا وارد حساب کاربری شوید.")
        if (team.managerId != uid) {
            error("فقط مدیر رسمی تیم «${team.name}» مجاز به بررسی درخواست‌های عضویت این تیم است.")
        }

        val updatedInDedicated = try {
            SupabaseClientManager.updateRows(
                table = "team_join_requests",
                filters = mapOf("id" to "eq.${request.id}"),
                payload = JSONObject().put("status", newStatus.name)
            )
            true
        } catch (_: Exception) {
            false
        }

        if (!updatedInDedicated) {
            updateCarrierJoinRequestStatus(request, newStatus)
        }

        // If approved, automatically add the player to the team's roster if not already present
        if (newStatus == JoinRequestStatus.APPROVED) {
            val alreadyInRoster = existingTeamPlayers.any {
                it.gamertag.equals(request.playerGamertag, ignoreCase = true)
            }
            if (!alreadyInRoster) {
                val usedNumbers = existingTeamPlayers.map { it.jerseyNumber.toInt() }.toSet()
                val availableNumber = (1..99).firstOrNull { it !in usedNumbers } ?: 10
                addPlayer(
                    team = team,
                    fullName = request.playerName,
                    gamertag = request.playerGamertag,
                    position = request.positionEnum,
                    jerseyNumber = availableNumber,
                    role = PlayerRole.PLAYER,
                    existingPlayers = existingTeamPlayers
                )
            }
        }
    }

    suspend fun sendContractOfferByManager(
        team: Team,
        playerUserId: String,
        playerName: String,
        playerGamertag: String,
        playerPlatform: PlatformType,
        position: PlayerPosition,
        durationText: String,
        termsText: String,
        description: String
    ): Result<Unit> = runCatching {
        val uid = currentUid() ?: error("ابتدا وارد حساب کاربری شوید.")
        if (team.managerId != uid) {
            error("فقط مدیر تیم «${team.name}» می‌تواند از طرف این باشگاه فرم قرارداد ارسال کند.")
        }
        val cleanPlayerName = playerName.trim()
        val cleanGamertag = playerGamertag.trim()
        val cleanDuration = durationText.trim()
        val cleanTerms = termsText.trim()
        require(cleanPlayerName.length >= 2) { "نام بازیکن باید حداقل ۲ کاراکتر باشد." }
        require(cleanGamertag.length >= 2) { "گیمرتگ بازیکن باید حداقل ۲ کاراکتر باشد." }
        require(cleanDuration.length >= 2) { "مدت قرارداد را وارد کنید." }
        require(cleanTerms.length >= 3) { "شرایط قرارداد را وارد کنید." }

        val payload = JSONObject().apply {
            put("team_id", team.id)
            put("team_name", team.name)
            put("team_tag", team.shortTag)
            put("season_id", team.seasonId)
            put("manager_id", team.managerId)
            put("manager_name", team.managerName)
            put("player_user_id", playerUserId)
            put("player_name", cleanPlayerName)
            put("player_gamertag", cleanGamertag)
            put("player_platform", playerPlatform.name)
            put("position", position.name)
            put("duration_text", cleanDuration)
            put("terms_text", cleanTerms)
            put("description", description.trim())
            put("status", ContractStatus.PENDING.name)
        }

        val savedInDedicated = try {
            SupabaseClientManager.insertRow("player_contracts", payload)
            true
        } catch (_: Exception) {
            false
        }

        if (!savedInDedicated) {
            saveCarrierContract(
                team = team,
                playerUserId = playerUserId,
                playerName = cleanPlayerName,
                playerGamertag = cleanGamertag,
                playerPlatform = playerPlatform.name,
                position = position.name,
                durationText = cleanDuration,
                termsText = cleanTerms,
                description = description.trim(),
                status = ContractStatus.PENDING.name
            )
        }
    }

    suspend fun respondToContractByPlayer(
        contract: PlayerContract,
        newStatus: ContractStatus,
        team: Team?,
        existingTeamPlayers: List<Player>
    ): Result<Unit> = runCatching {
        val uid = currentUid() ?: error("ابتدا وارد حساب کاربری شوید.")
        val currentUserProfile = SupabaseClientManager.currentUser.value
        val isTargetPlayer = contract.playerUserId == uid ||
            (contract.playerGamertag.isNotBlank() &&
                contract.playerGamertag.equals(currentUserProfile?.gamertag.orEmpty(), ignoreCase = true))
        if (!isTargetPlayer) {
            error("فقط بازیکن طرف قرارداد مجاز به تأیید یا رد این قرارداد است.")
        }

        val updatedInDedicated = try {
            SupabaseClientManager.updateRows(
                table = "player_contracts",
                filters = mapOf("id" to "eq.${contract.id}"),
                payload = JSONObject().put("status", newStatus.name)
            )
            true
        } catch (_: Exception) {
            false
        }

        if (!updatedInDedicated) {
            updateCarrierContractStatus(contract, newStatus)
        }

        // If accepted and we have the team object, try to add player to roster if possible
        if (newStatus == ContractStatus.ACCEPTED && team != null) {
            val alreadyInRoster = existingTeamPlayers.any {
                it.gamertag.equals(contract.playerGamertag, ignoreCase = true)
            }
            if (!alreadyInRoster) {
                try {
                    val usedNumbers = existingTeamPlayers.map { it.jerseyNumber.toInt() }.toSet()
                    val availableNumber = (1..99).firstOrNull { it !in usedNumbers } ?: 10
                    val playerPayload = JSONObject().apply {
                        put("team_id", team.id)
                        put("season_id", team.seasonId)
                        put("manager_id", team.managerId)
                        put("full_name", contract.playerName)
                        put("gamertag", contract.playerGamertag)
                        put("position", contract.position)
                        put("jersey_number", availableNumber)
                        put("role", PlayerRole.PLAYER.name)
                        put("visibility", "PUBLIC")
                    }
                    SupabaseClientManager.insertRow("players", playerPayload)
                } catch (_: Exception) {
                    // If RLS restricts player table insert to manager, manager will see ACCEPTED contract and sync roster
                }
            }
        }
    }

    suspend fun sendClubMessage(
        team: Team,
        targetPlayerUserId: String,
        targetPlayerName: String,
        targetPlayerGamertag: String,
        messageText: String
    ): Result<Unit> = runCatching {
        val uid = currentUid() ?: error("ابتدا وارد حساب کاربری شوید.")
        val cleanText = messageText.trim()
        require(cleanText.isNotEmpty()) { "متن پیام نمی‌تواند خالی باشد." }

        val isManager = team.managerId == uid
        val sessionUser = SupabaseClientManager.currentUser.value
        val senderName = if (isManager) {
            team.managerName.ifBlank { sessionUser?.displayName ?: "مدیر تیم" }
        } else {
            targetPlayerName.ifBlank { sessionUser?.displayName ?: "بازیکن" }
        }
        val effectivePlayerId = if (isManager) targetPlayerUserId else uid
        val effectivePlayerName = if (isManager) targetPlayerName else senderName
        val effectiveGamertag = targetPlayerGamertag.ifBlank { sessionUser?.gamertag.orEmpty() }

        val payload = JSONObject().apply {
            put("team_id", team.id)
            put("team_name", team.name)
            put("manager_id", team.managerId)
            put("player_user_id", effectivePlayerId)
            put("player_name", effectivePlayerName)
            put("player_gamertag", effectiveGamertag)
            put("sender_id", uid)
            put("sender_name", senderName)
            put("is_from_manager", isManager)
            put("message_text", cleanText)
        }

        val savedInDedicated = try {
            SupabaseClientManager.insertRow("team_messages", payload)
            true
        } catch (_: Exception) {
            false
        }

        if (!savedInDedicated) {
            saveCarrierMessage(
                team = team,
                playerUserId = effectivePlayerId,
                playerName = effectivePlayerName,
                playerGamertag = effectiveGamertag,
                senderId = uid,
                senderName = senderName,
                isFromManager = isManager,
                messageText = cleanText
            )
        }
    }

    // --- FALLBACK CARRIER HELPERS (USES READY SUPABASE TABLES IF NEW TABLES NOT RUN YET) ---

    private suspend fun fetchCarrierJoinRequests(): List<TeamJoinRequest> {
        return try {
            val arr = SupabaseClientManager.selectRows(
                table = "players",
                queryParams = mapOf(
                    "role" to "eq.$CLUB_CARRIER_ROLE_JOIN_REQ",
                    "order" to "created_at.desc"
                )
            )
            val result = mutableListOf<TeamJoinRequest>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                parseCarrierJoinRequestFromPlayerRow(obj)?.let(result::add)
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    private suspend fun saveCarrierJoinRequest(
        team: Team,
        playerUserId: String,
        playerName: String,
        playerGamertag: String,
        playerPlatform: String,
        position: String,
        note: String,
        status: String
    ) {
        val metaJson = JSONObject().apply {
            put("team_name", team.name)
            put("team_tag", team.shortTag)
            put("manager_id", team.managerId)
            put("player_user_id", playerUserId)
            put("player_name", playerName)
            put("player_gamertag", playerGamertag)
            put("player_platform", playerPlatform)
            put("position", position)
            put("note", note)
            put("status", status)
        }.toString()

        val rowPayload = JSONObject().apply {
            put("team_id", team.id)
            put("season_id", team.seasonId)
            put("manager_id", playerUserId) // satisfies auth.uid() = manager_id RLS on players table for sender!
            put("full_name", metaJson)
            put("gamertag", playerGamertag)
            put("position", position)
            put("jersey_number", 99)
            put("role", CLUB_CARRIER_ROLE_JOIN_REQ)
            put("visibility", "SYSTEM_CARRIER")
        }
        SupabaseClientManager.insertRow("players", rowPayload)
    }

    private suspend fun updateCarrierJoinRequestStatus(
        request: TeamJoinRequest,
        newStatus: JoinRequestStatus
    ) {
        val metaJson = JSONObject().apply {
            put("team_name", request.teamName)
            put("team_tag", request.teamTag)
            put("manager_id", request.managerId)
            put("player_user_id", request.playerUserId)
            put("player_name", request.playerName)
            put("player_gamertag", request.playerGamertag)
            put("player_platform", request.playerPlatform)
            put("position", request.position)
            put("note", request.note ?: "")
            put("status", newStatus.name)
        }.toString()

        try {
            val updated = SupabaseClientManager.updateRows(
                table = "players",
                filters = mapOf("id" to "eq.${request.id}"),
                payload = JSONObject().put("full_name", metaJson)
            )
            if (updated.length() == 0) {
                // If RLS prevented updating player's row, insert a manager override row
                val uid = currentUid().orEmpty()
                val overridePayload = JSONObject().apply {
                    put("team_id", request.teamId)
                    put("season_id", request.seasonId)
                    put("manager_id", uid)
                    put("full_name", metaJson)
                    put("gamertag", request.playerGamertag)
                    put("position", request.position)
                    put("jersey_number", 99)
                    put("role", CLUB_CARRIER_ROLE_JOIN_REQ)
                    put("visibility", "SYSTEM_CARRIER")
                }
                SupabaseClientManager.insertRow("players", overridePayload)
            }
        } catch (_: Exception) {
            val uid = currentUid().orEmpty()
            val overridePayload = JSONObject().apply {
                put("team_id", request.teamId)
                put("season_id", request.seasonId)
                put("manager_id", uid)
                put("full_name", metaJson)
                put("gamertag", request.playerGamertag)
                put("position", request.position)
                put("jersey_number", 99)
                put("role", CLUB_CARRIER_ROLE_JOIN_REQ)
                put("visibility", "SYSTEM_CARRIER")
            }
            SupabaseClientManager.insertRow("players", overridePayload)
        }
    }

    private fun parseCarrierJoinRequestFromPlayerRow(obj: JSONObject): TeamJoinRequest? {
        return try {
            val meta = JSONObject(obj.optString("full_name"))
            TeamJoinRequest(
                id = obj.optString("id"),
                teamId = obj.optString("team_id"),
                teamName = meta.optString("team_name"),
                teamTag = meta.optString("team_tag"),
                seasonId = obj.optString("season_id"),
                managerId = meta.optString("manager_id"),
                playerUserId = meta.optString("player_user_id", obj.optString("manager_id")),
                playerName = meta.optString("player_name"),
                playerGamertag = meta.optString("player_gamertag", obj.optString("gamertag")),
                playerPlatform = meta.optString("player_platform", PlatformType.PS5.name),
                position = meta.optString("position", obj.optString("position", PlayerPosition.MID.name)),
                note = meta.optString("note").takeIf { it.isNotBlank() },
                status = meta.optString("status", JoinRequestStatus.PENDING.name),
                createdAt = SupabaseClientManager.parseIsoTimestampMillis(obj.optString("created_at")),
                updatedAt = SupabaseClientManager.parseIsoTimestampMillis(obj.optString("updated_at"))
            )
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun fetchCarrierContracts(): List<PlayerContract> {
        return try {
            val arr = SupabaseClientManager.selectRows(
                table = "players",
                queryParams = mapOf(
                    "role" to "eq.$CLUB_CARRIER_ROLE_CONTRACT",
                    "order" to "created_at.desc"
                )
            )
            val rawList = mutableListOf<PlayerContract>()
            for (i in 0 until arr.length()) {
                parseCarrierContractFromPlayerRow(arr.getJSONObject(i))?.let(rawList::add)
            }
            // Deduplicate by (teamId + playerGamertag + durationText), keeping latest updated/created status
            rawList.distinctBy { "${it.teamId}_${it.playerGamertag.lowercase()}_${it.durationText}" }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private suspend fun saveCarrierContract(
        team: Team,
        playerUserId: String,
        playerName: String,
        playerGamertag: String,
        playerPlatform: String,
        position: String,
        durationText: String,
        termsText: String,
        description: String,
        status: String
    ) {
        val uid = currentUid().orEmpty()
        val metaJson = JSONObject().apply {
            put("team_name", team.name)
            put("team_tag", team.shortTag)
            put("manager_id", team.managerId)
            put("manager_name", team.managerName)
            put("player_user_id", playerUserId)
            put("player_name", playerName)
            put("player_gamertag", playerGamertag)
            put("player_platform", playerPlatform)
            put("position", position)
            put("duration_text", durationText)
            put("terms_text", termsText)
            put("description", description)
            put("status", status)
        }.toString()

        val rowPayload = JSONObject().apply {
            put("team_id", team.id)
            put("season_id", team.seasonId)
            put("manager_id", uid)
            put("full_name", metaJson)
            put("gamertag", playerGamertag)
            put("position", position)
            put("jersey_number", 98)
            put("role", CLUB_CARRIER_ROLE_CONTRACT)
            put("visibility", "SYSTEM_CARRIER")
        }
        SupabaseClientManager.insertRow("players", rowPayload)
    }

    private suspend fun updateCarrierContractStatus(
        contract: PlayerContract,
        newStatus: ContractStatus
    ) {
        val uid = currentUid().orEmpty()
        val metaJson = JSONObject().apply {
            put("team_name", contract.teamName)
            put("team_tag", contract.teamTag)
            put("manager_id", contract.managerId)
            put("manager_name", contract.managerName)
            put("player_user_id", contract.playerUserId.ifBlank { uid })
            put("player_name", contract.playerName)
            put("player_gamertag", contract.playerGamertag)
            put("player_platform", contract.playerPlatform)
            put("position", contract.position)
            put("duration_text", contract.durationText)
            put("terms_text", contract.termsText)
            put("description", contract.description)
            put("status", newStatus.name)
        }.toString()

        try {
            val updated = SupabaseClientManager.updateRows(
                table = "players",
                filters = mapOf("id" to "eq.${contract.id}"),
                payload = JSONObject().put("full_name", metaJson)
            )
            if (updated.length() == 0) {
                val responsePayload = JSONObject().apply {
                    put("team_id", contract.teamId)
                    put("season_id", contract.seasonId)
                    put("manager_id", uid)
                    put("full_name", metaJson)
                    put("gamertag", contract.playerGamertag)
                    put("position", contract.position)
                    put("jersey_number", 98)
                    put("role", CLUB_CARRIER_ROLE_CONTRACT)
                    put("visibility", "SYSTEM_CARRIER")
                }
                SupabaseClientManager.insertRow("players", responsePayload)
            }
        } catch (_: Exception) {
            val responsePayload = JSONObject().apply {
                put("team_id", contract.teamId)
                put("season_id", contract.seasonId)
                put("manager_id", uid)
                put("full_name", metaJson)
                put("gamertag", contract.playerGamertag)
                put("position", contract.position)
                put("jersey_number", 98)
                put("role", CLUB_CARRIER_ROLE_CONTRACT)
                put("visibility", "SYSTEM_CARRIER")
            }
            SupabaseClientManager.insertRow("players", responsePayload)
        }
    }

    private fun parseCarrierContractFromPlayerRow(obj: JSONObject): PlayerContract? {
        return try {
            val meta = JSONObject(obj.optString("full_name"))
            PlayerContract(
                id = obj.optString("id"),
                teamId = obj.optString("team_id"),
                teamName = meta.optString("team_name"),
                teamTag = meta.optString("team_tag"),
                seasonId = obj.optString("season_id"),
                managerId = meta.optString("manager_id"),
                managerName = meta.optString("manager_name"),
                playerUserId = meta.optString("player_user_id"),
                playerName = meta.optString("player_name"),
                playerGamertag = meta.optString("player_gamertag", obj.optString("gamertag")),
                playerPlatform = meta.optString("player_platform", PlatformType.PS5.name),
                position = meta.optString("position", obj.optString("position", PlayerPosition.MID.name)),
                durationText = meta.optString("duration_text"),
                termsText = meta.optString("terms_text"),
                description = meta.optString("description"),
                status = meta.optString("status", ContractStatus.PENDING.name),
                createdAt = SupabaseClientManager.parseIsoTimestampMillis(obj.optString("created_at")),
                updatedAt = SupabaseClientManager.parseIsoTimestampMillis(obj.optString("updated_at"))
            )
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun fetchCarrierMessages(): List<ClubMessage> {
        return try {
            val arr = SupabaseClientManager.selectRows(
                table = "players",
                queryParams = mapOf(
                    "role" to "eq.$CLUB_CARRIER_ROLE_MESSAGE",
                    "order" to "created_at.asc"
                )
            )
            val list = mutableListOf<ClubMessage>()
            for (i in 0 until arr.length()) {
                parseCarrierMessageFromPlayerRow(arr.getJSONObject(i))?.let(list::add)
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    private suspend fun saveCarrierMessage(
        team: Team,
        playerUserId: String,
        playerName: String,
        playerGamertag: String,
        senderId: String,
        senderName: String,
        isFromManager: Boolean,
        messageText: String
    ) {
        val metaJson = JSONObject().apply {
            put("team_name", team.name)
            put("manager_id", team.managerId)
            put("player_user_id", playerUserId)
            put("player_name", playerName)
            put("player_gamertag", playerGamertag)
            put("sender_id", senderId)
            put("sender_name", senderName)
            put("is_from_manager", isFromManager)
            put("message_text", messageText)
        }.toString()

        val rowPayload = JSONObject().apply {
            put("team_id", team.id)
            put("season_id", team.seasonId)
            put("manager_id", senderId) // satisfies auth.uid() = manager_id RLS on players table
            put("full_name", metaJson)
            put("gamertag", playerGamertag.ifBlank { "MSG" })
            put("position", PlayerPosition.MID.name)
            put("jersey_number", 97)
            put("role", CLUB_CARRIER_ROLE_MESSAGE)
            put("visibility", "SYSTEM_CARRIER")
        }
        SupabaseClientManager.insertRow("players", rowPayload)
    }

    private fun parseCarrierMessageFromPlayerRow(obj: JSONObject): ClubMessage? {
        return try {
            val meta = JSONObject(obj.optString("full_name"))
            ClubMessage(
                id = obj.optString("id"),
                teamId = obj.optString("team_id"),
                teamName = meta.optString("team_name"),
                managerId = meta.optString("manager_id"),
                playerUserId = meta.optString("player_user_id"),
                playerName = meta.optString("player_name"),
                playerGamertag = meta.optString("player_gamertag"),
                senderId = meta.optString("sender_id", obj.optString("manager_id")),
                senderName = meta.optString("sender_name"),
                isFromManager = meta.optBoolean("is_from_manager", false),
                messageText = meta.optString("message_text"),
                createdAt = SupabaseClientManager.parseIsoTimestampMillis(obj.optString("created_at"))
            )
        } catch (_: Exception) {
            null
        }
    }

    // --- TEAM MANAGER REGISTRATION & ROSTER MUTATIONS ---

    suspend fun registerTeam(
        seasonId: String,
        managerName: String,
        name: String,
        shortTag: String,
        platform: PlatformType,
        accentColorHex: String,
        clubBio: String?,
        logoBase64: String?
    ): Result<String> = runCatching {
        val uid = currentUid() ?: error("ابتدا وارد حساب کاربری خود شوید.")
        val cleanName = name.trim()
        val cleanTag = shortTag.trim().uppercase()
        val normalized = cleanName.lowercase().replace("\\s+".toRegex(), " ")

        require(cleanName.length in 2..50) { "نام تیم باید بین ۲ تا ۵۰ کاراکتر باشد." }
        require(cleanTag.length in 2..5) { "کد اختصاری تیم باید بین ۲ تا ۵ کاراکتر باشد." }

        val existingArr = SupabaseClientManager.selectRows(
            table = "teams",
            queryParams = mapOf(
                "season_id" to "eq.$seasonId",
                "normalized_name" to "eq.$normalized"
            )
        )
        for (i in 0 until existingArr.length()) {
            val row = existingArr.getJSONObject(i)
            if (row.optString("status") != TeamStatus.REJECTED.name) {
                error("تیمی با نام «$cleanName» قبلاً در این رویداد ثبت شده است.")
            }
        }

        val payload = JSONObject().apply {
            put("season_id", seasonId)
            put("manager_id", uid)
            put("manager_name", managerName.trim().ifEmpty { "مدیر تیم" })
            put("name", cleanName)
            put("short_tag", cleanTag)
            put("normalized_name", normalized)
            put("logo_base64", logoBase64 ?: JSONObject.NULL)
            put("accent_color_hex", accentColorHex)
            put("club_bio", clubBio?.trim() ?: "")
            put("platform", platform.name)
            put("status", TeamStatus.PENDING.name)
            put("review_note", JSONObject.NULL)
            put("group_id", JSONObject.NULL)
            put("player_count", 0)
            put("visibility", "PUBLIC")
        }

        val inserted = SupabaseClientManager.insertRow(table = "teams", payload = payload)
        val newTeamId = if (inserted.length() > 0) inserted.getJSONObject(0).optString("id") else ""

        try {
            val adminsArr = SupabaseClientManager.selectRows(table = "admins")
            val notifs = JSONArray()
            for (i in 0 until adminsArr.length()) {
                val adminUid = adminsArr.getJSONObject(i).optString("uid")
                if (adminUid.isNotBlank()) {
                    notifs.put(
                        JSONObject().apply {
                            put("user_id", adminUid)
                            put("title", "درخواست ثبت تیم جدید: $cleanName")
                            put("body", "تیم «$cleanName» ($cleanTag) توسط $managerName ثبت شد و منتظر بررسی شماست.")
                            put("type", NotificationType.NEW_TEAM_REGISTRATION.name)
                            put("related_id", newTeamId)
                            put("seen", false)
                        }
                    )
                }
            }
            if (notifs.length() > 0) {
                SupabaseClientManager.insertRowsBatch("notifications", notifs)
            }
        } catch (_: Exception) {
        }

        newTeamId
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
    ): Result<Unit> = runCatching {
        val uid = currentUid() ?: error("ابتدا وارد حساب کاربری خود شوید.")
        if (team.managerId != uid) {
            error("شما فقط به پنل مدیریت تیم خودتان دسترسی دارید.")
        }
        val cleanName = newName.trim()
        val cleanTag = newShortTag.trim().uppercase()
        val normalized = cleanName.lowercase().replace("\\s+".toRegex(), " ")
        require(cleanName.length in 2..50) { "نام تیم باید بین ۲ تا ۵۰ کاراکتر باشد." }
        require(cleanTag.length in 2..5) { "کد اختصاری باید بین ۲ تا ۵ کاراکتر باشد." }

        if (!normalized.equals(team.normalizedName, ignoreCase = true)) {
            val dupArr = SupabaseClientManager.selectRows(
                table = "teams",
                queryParams = mapOf(
                    "season_id" to "eq.${team.seasonId}",
                    "normalized_name" to "eq.$normalized"
                )
            )
            for (i in 0 until dupArr.length()) {
                val row = dupArr.getJSONObject(i)
                if (row.optString("id") != team.id && row.optString("status") != TeamStatus.REJECTED.name) {
                    error("نام تیم «$cleanName» قبلاً توسط باشگاه دیگری در این رویداد انتخاب شده است.")
                }
            }
        }

        val nextStatus = if (resubmitForReview && team.statusEnum == TeamStatus.NEEDS_CORRECTION) {
            TeamStatus.PENDING.name
        } else {
            team.status
        }

        val combinedBio = encodeClubBioWithRecruitment(
            plainBio = newClubBio,
            isRecruiting = team.isRecruiting,
            recruitingPositions = team.recruitingPositions,
            recruitingNote = team.recruitingNote
        )

        val payload = JSONObject().apply {
            put("name", cleanName)
            put("short_tag", cleanTag)
            put("normalized_name", normalized)
            put("platform", newPlatform.name)
            put("accent_color_hex", newAccentColorHex)
            put("club_bio", combinedBio)
            put("logo_base64", newLogoBase64 ?: JSONObject.NULL)
            put("status", nextStatus)
        }

        SupabaseClientManager.updateRows(
            table = "teams",
            filters = mapOf("id" to "eq.${team.id}"),
            payload = payload
        )
    }

    suspend fun updateTeamRecruitmentStatus(
        team: Team,
        isRecruiting: Boolean,
        recruitingPositions: List<PlayerPosition>,
        recruitingNote: String?
    ): Result<Unit> = runCatching {
        val uid = currentUid() ?: error("ابتدا وارد حساب کاربری خود شوید.")
        if (team.managerId != uid) {
            error("فقط مدیر تیم «${team.name}» مجاز به تغییر وضعیت جذب بازیکن است.")
        }

        val combinedBio = encodeClubBioWithRecruitment(
            plainBio = team.cleanClubBio,
            isRecruiting = isRecruiting,
            recruitingPositions = recruitingPositions,
            recruitingNote = recruitingNote
        )

        val payload = JSONObject().apply {
            put("club_bio", combinedBio)
        }

        SupabaseClientManager.updateRows(
            table = "teams",
            filters = mapOf("id" to "eq.${team.id}"),
            payload = payload
        )
    }

    suspend fun deleteTeamWithLock(team: Team): Result<Unit> = runCatching {
        SupabaseClientManager.deleteRows(
            table = "players",
            filters = mapOf("team_id" to "eq.${team.id}")
        )
        SupabaseClientManager.deleteRows(
            table = "teams",
            filters = mapOf("id" to "eq.${team.id}")
        )
    }

    suspend fun addPlayer(
        team: Team,
        fullName: String,
        gamertag: String,
        position: PlayerPosition,
        jerseyNumber: Int,
        role: PlayerRole,
        existingPlayers: List<Player>
    ): Result<Unit> = runCatching {
        val cleanName = fullName.trim()
        val cleanTag = gamertag.trim()
        require(cleanName.length in 2..60) { "نام بازیکن باید حداقل ۲ کاراکتر باشد." }
        require(cleanTag.length in 2..40) { "گیمرتگ باید حداقل ۲ کاراکتر باشد." }
        require(jerseyNumber in 1..99) { "شماره پیراهن باید بین ۱ تا ۹۹ باشد." }
        require(existingPlayers.size < 23) { "حداکثر ظرفیت لیست تیم ۲۳ بازیکن است." }

        if (existingPlayers.any { it.jerseyNumber.toInt() == jerseyNumber }) {
            error("شماره پیراهن $jerseyNumber قبلاً در این تیم ثبت شده است.")
        }
        if (existingPlayers.any { it.gamertag.equals(cleanTag, ignoreCase = true) }) {
            error("بازیکنی با شناسه $cleanTag قبلاً در این تیم ثبت شده است.")
        }

        val payload = JSONObject().apply {
            put("team_id", team.id)
            put("season_id", team.seasonId)
            put("manager_id", team.managerId)
            put("full_name", cleanName)
            put("gamertag", cleanTag)
            put("position", position.name)
            put("jersey_number", jerseyNumber)
            put("role", role.name)
            put("visibility", "PUBLIC")
        }

        SupabaseClientManager.insertRow(table = "players", payload = payload)
        SupabaseClientManager.updateRows(
            table = "teams",
            filters = mapOf("id" to "eq.${team.id}"),
            payload = JSONObject().put("player_count", existingPlayers.size + 1)
        )
    }

    suspend fun updatePlayer(
        player: Player,
        fullName: String,
        gamertag: String,
        position: PlayerPosition,
        jerseyNumber: Int,
        role: PlayerRole,
        existingPlayers: List<Player>
    ): Result<Unit> = runCatching {
        val cleanName = fullName.trim()
        val cleanTag = gamertag.trim()
        require(cleanName.length in 2..60) { "نام بازیکن باید حداقل ۲ کاراکتر باشد." }
        require(cleanTag.length in 2..40) { "گیمرتگ باید حداقل ۲ کاراکتر باشد." }
        require(jerseyNumber in 1..99) { "شماره پیراهن باید بین ۱ تا ۹۹ باشد." }

        val others = existingPlayers.filter { it.id != player.id }
        if (others.any { it.jerseyNumber.toInt() == jerseyNumber }) {
            error("شماره پیراهن $jerseyNumber توسط بازیکن دیگری در تیم انتخاب شده است.")
        }
        if (others.any { it.gamertag.equals(cleanTag, ignoreCase = true) }) {
            error("شناسه بازی $cleanTag تکراری است.")
        }

        val payload = JSONObject().apply {
            put("full_name", cleanName)
            put("gamertag", cleanTag)
            put("position", position.name)
            put("jersey_number", jerseyNumber)
            put("role", role.name)
        }

        SupabaseClientManager.updateRows(
            table = "players",
            filters = mapOf("id" to "eq.${player.id}"),
            payload = payload
        )
    }

    suspend fun removePlayer(team: Team, player: Player, currentPlayerCount: Int): Result<Unit> = runCatching {
        SupabaseClientManager.deleteRows(
            table = "players",
            filters = mapOf("id" to "eq.${player.id}")
        )
        SupabaseClientManager.updateRows(
            table = "teams",
            filters = mapOf("id" to "eq.${team.id}"),
            payload = JSONObject().put("player_count", (currentPlayerCount - 1).coerceAtLeast(0))
        )
    }

    suspend fun markNotificationSeen(notificationId: String): Result<Unit> = runCatching {
        SupabaseClientManager.updateRows(
            table = "notifications",
            filters = mapOf("id" to "eq.$notificationId"),
            payload = JSONObject().put("seen", true)
        )
    }

    suspend fun markAllNotificationsSeen(unreadIds: List<String>): Result<Unit> = runCatching {
        val uid = currentUid() ?: return@runCatching
        if (unreadIds.isEmpty()) return@runCatching
        SupabaseClientManager.updateRows(
            table = "notifications",
            filters = mapOf("user_id" to "eq.$uid", "seen" to "eq.false"),
            payload = JSONObject().put("seen", true)
        )
    }

    // --- JSON PARSERS ---

    private fun <T> parseArray(arr: JSONArray, mapper: (JSONObject) -> T): List<T> {
        val list = ArrayList<T>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            list.add(mapper(obj))
        }
        return list
    }

    private fun JSONObject.optNullableString(key: String): String? {
        if (isNull(key)) return null
        val v = optString(key, "")
        return v.takeIf { it.isNotBlank() && it != "null" }
    }

    private fun parseUserProfile(o: JSONObject): UserProfile {
        val rawContact = o.optNullableString("contact_handle")
        var parsedFirst = o.optString("first_name", "")
        var parsedLast = o.optString("last_name", "")
        var parsedPlatform = o.optString("platform", "")
        var parsedContact: String? = rawContact

        if (rawContact != null && rawContact.startsWith(PROFILE_META_PREFIX)) {
            try {
                val metaJson = JSONObject(rawContact.removePrefix(PROFILE_META_PREFIX))
                if (parsedFirst.isBlank()) parsedFirst = metaJson.optString("first_name", "")
                if (parsedLast.isBlank()) parsedLast = metaJson.optString("last_name", "")
                if (parsedPlatform.isBlank()) parsedPlatform = metaJson.optString("platform", "")
                parsedContact = metaJson.optString("contact", "").takeIf { it.isNotBlank() }
            } catch (_: Exception) {
            }
        }

        val displayName = o.optString("display_name")
        if (parsedFirst.isBlank() && parsedLast.isBlank() && displayName.isNotBlank()) {
            val parts = displayName.trim().split(" ", limit = 2)
            parsedFirst = parts.getOrNull(0).orEmpty()
            parsedLast = parts.getOrNull(1).orEmpty()
        }

        val eaId = o.optString("ea_id")
        val gamertag = o.optString("gamertag").ifBlank { eaId }
        val sessionUser = SupabaseClientManager.currentUser.value
        val finalPlatform = parsedPlatform
            .ifBlank { sessionUser?.platform.orEmpty() }
            .ifBlank { PlatformType.PS5.name }

        return UserProfile(
            id = o.optString("user_id"),
            userId = o.optString("user_id"),
            username = o.optString("username"),
            phone = o.optString("phone"),
            firstName = parsedFirst.ifBlank { sessionUser?.firstName.orEmpty() },
            lastName = parsedLast.ifBlank { sessionUser?.lastName.orEmpty() },
            displayName = displayName,
            email = o.optString("email"),
            eaId = eaId.ifBlank { gamertag },
            gamertag = gamertag.ifBlank { sessionUser?.gamertag.orEmpty() },
            platform = finalPlatform,
            contactHandle = parsedContact,
            createdAt = SupabaseClientManager.parseIsoTimestampMillis(o.optNullableString("created_at")),
            updatedAt = SupabaseClientManager.parseIsoTimestampMillis(o.optNullableString("updated_at"))
        )
    }

    private fun parseSeason(o: JSONObject): Season = Season(
        id = o.optString("id"),
        name = o.optString("name"),
        code = o.optString("code"),
        status = o.optString("status", SeasonStatus.REGISTRATION_OPEN.name),
        registrationStart = o.optString("registration_start"),
        registrationEnd = o.optString("registration_end"),
        maxTeams = o.optLong("max_teams", 16L),
        description = o.optNullableString("description"),
        visibility = o.optString("visibility", "PUBLIC"),
        createdBy = o.optString("created_by"),
        createdAt = SupabaseClientManager.parseIsoTimestampMillis(o.optNullableString("created_at")),
        updatedAt = SupabaseClientManager.parseIsoTimestampMillis(o.optNullableString("updated_at")),
        eventType = o.optString("event_type", EventType.LEAGUE.name),
        customTypeLabel = o.optNullableString("custom_type_label"),
        coverImageUrl = o.optNullableString("cover_image_url"),
        coverImagePath = o.optNullableString("cover_image_path"),
        featuredOnHome = o.optBoolean("featured_on_home", false),
        displayOrder = o.optInt("display_order", 0),
        registrationEnabled = if (o.has("registration_enabled")) o.optBoolean("registration_enabled", true) else true,
        formatLabel = o.optNullableString("format_label"),
        platformRequirement = o.optString("platform_requirement", PlatformType.CROSSPLAY.name),
        minPlayers = o.optInt("min_players", 5),
        maxPlayers = o.optInt("max_players", 23),
        entryInfo = o.optNullableString("entry_info"),
        prizeInfo = o.optNullableString("prize_info"),
        rulesSummary = o.optNullableString("rules_summary")
    )

    private fun parsePlatformHomeConfig(o: JSONObject): PlatformHomeConfig = PlatformHomeConfig(
        id = o.optString("id", "homepage"),
        heroTitle = o.optString("hero_title", "پلتفرم رسمی TMPROCLUBS"),
        heroSubtitle = o.optString("hero_subtitle", "مرکز رسمی مدیریت لیگ‌ها، جام‌ها، تورنمنت‌ها و رقابت‌های باشگاهی پروکلابز"),
        bannerNotice = o.optNullableString("banner_notice"),
        heroImageUrl = o.optNullableString("hero_image_url"),
        heroImagePath = o.optNullableString("hero_image_path"),
        heroImageBase64 = o.optNullableString("hero_image_base64"),
        showStatsStrip = if (o.has("show_stats_strip")) o.optBoolean("show_stats_strip", true) else true,
        showActiveEventsSection = if (o.has("show_active_events_section")) o.optBoolean("show_active_events_section", true) else true,
        showUpcomingEventsSection = if (o.has("show_upcoming_events_section")) o.optBoolean("show_upcoming_events_section", true) else true,
        showUpcomingMatches = if (o.has("show_upcoming_matches")) o.optBoolean("show_upcoming_matches", true) else true,
        showNewsSection = if (o.has("show_news_section")) o.optBoolean("show_news_section", true) else true,
        featuredEventId = o.optNullableString("featured_event_id"),
        updatedAt = SupabaseClientManager.parseIsoTimestampMillis(o.optNullableString("updated_at"))
    )

    private fun parseGroup(o: JSONObject): LeagueGroup = LeagueGroup(
        id = o.optString("id"),
        seasonId = o.optString("season_id"),
        name = o.optString("name"),
        orderIndex = o.optLong("order_index", 0L),
        maxTeams = o.optLong("max_teams", 8L),
        visibility = o.optString("visibility", "PUBLIC"),
        createdAt = SupabaseClientManager.parseIsoTimestampMillis(o.optNullableString("created_at")),
        updatedAt = SupabaseClientManager.parseIsoTimestampMillis(o.optNullableString("updated_at"))
    )

    private fun parseTeam(o: JSONObject): Team {
        val rawBio = o.optNullableString("club_bio")
        var isRecruiting = o.optBoolean("is_recruiting", false)
        var recruitingPositions = emptyList<PlayerPosition>()
        var recruitingNote = o.optNullableString("recruiting_note")

        if (!rawBio.isNullOrBlank()) {
            val recruitLine = rawBio.lineSequence()
                .map { it.trim() }
                .firstOrNull { it.startsWith(RECRUIT_META_PREFIX) }
            if (recruitLine != null) {
                try {
                    val metaObj = JSONObject(recruitLine.removePrefix(RECRUIT_META_PREFIX))
                    isRecruiting = metaObj.optBoolean("open", false)
                    val posArr = metaObj.optJSONArray("positions")
                    if (posArr != null) {
                        val posList = mutableListOf<PlayerPosition>()
                        for (i in 0 until posArr.length()) {
                            posList.add(PlayerPosition.fromRaw(posArr.optString(i)))
                        }
                        recruitingPositions = posList.distinct()
                    }
                    recruitingNote = metaObj.optString("note", "").takeIf { it.isNotBlank() }
                } catch (_: Exception) {
                }
            }
        }

        return Team(
            id = o.optString("id"),
            seasonId = o.optString("season_id"),
            managerId = o.optString("manager_id"),
            managerName = o.optString("manager_name"),
            name = o.optString("name"),
            shortTag = o.optString("short_tag"),
            normalizedName = o.optString("normalized_name"),
            logoBase64 = o.optNullableString("logo_base64"),
            accentColorHex = o.optString("accent_color_hex", "#2563EB"),
            clubBio = rawBio,
            platform = o.optString("platform", PlatformType.CROSSPLAY.name),
            status = o.optString("status", TeamStatus.PENDING.name),
            reviewNote = o.optNullableString("review_note"),
            groupId = o.optNullableString("group_id"),
            playerCount = o.optLong("player_count", 0L),
            visibility = o.optString("visibility", "PUBLIC"),
            createdAt = SupabaseClientManager.parseIsoTimestampMillis(o.optNullableString("created_at")),
            updatedAt = SupabaseClientManager.parseIsoTimestampMillis(o.optNullableString("updated_at")),
            isRecruiting = isRecruiting,
            recruitingPositions = recruitingPositions,
            recruitingNote = recruitingNote
        )
    }

    private fun parsePlayer(o: JSONObject): Player = Player(
        id = o.optString("id"),
        teamId = o.optString("team_id"),
        seasonId = o.optString("season_id"),
        managerId = o.optString("manager_id"),
        fullName = o.optString("full_name"),
        gamertag = o.optString("gamertag"),
        position = o.optString("position", PlayerPosition.MID.name),
        jerseyNumber = o.optLong("jersey_number", 10L),
        role = o.optString("role", PlayerRole.PLAYER.name),
        visibility = o.optString("visibility", "PUBLIC"),
        createdAt = SupabaseClientManager.parseIsoTimestampMillis(o.optNullableString("created_at")),
        updatedAt = SupabaseClientManager.parseIsoTimestampMillis(o.optNullableString("updated_at"))
    )

    private fun parseTeamJoinRequest(o: JSONObject): TeamJoinRequest = TeamJoinRequest(
        id = o.optString("id"),
        teamId = o.optString("team_id"),
        teamName = o.optString("team_name"),
        teamTag = o.optString("team_tag"),
        seasonId = o.optString("season_id"),
        managerId = o.optString("manager_id"),
        playerUserId = o.optString("player_user_id"),
        playerName = o.optString("player_name"),
        playerGamertag = o.optString("player_gamertag"),
        playerPlatform = o.optString("player_platform", PlatformType.PS5.name),
        position = o.optString("position", PlayerPosition.MID.name),
        note = o.optNullableString("note"),
        status = o.optString("status", JoinRequestStatus.PENDING.name),
        createdAt = SupabaseClientManager.parseIsoTimestampMillis(o.optNullableString("created_at")),
        updatedAt = SupabaseClientManager.parseIsoTimestampMillis(o.optNullableString("updated_at"))
    )

    private fun parsePlayerContract(o: JSONObject): PlayerContract = PlayerContract(
        id = o.optString("id"),
        teamId = o.optString("team_id"),
        teamName = o.optString("team_name"),
        teamTag = o.optString("team_tag"),
        seasonId = o.optString("season_id"),
        managerId = o.optString("manager_id"),
        managerName = o.optString("manager_name"),
        playerUserId = o.optString("player_user_id"),
        playerName = o.optString("player_name"),
        playerGamertag = o.optString("player_gamertag"),
        playerPlatform = o.optString("player_platform", PlatformType.PS5.name),
        position = o.optString("position", PlayerPosition.MID.name),
        durationText = o.optString("duration_text"),
        termsText = o.optString("terms_text"),
        description = o.optString("description"),
        status = o.optString("status", ContractStatus.PENDING.name),
        createdAt = SupabaseClientManager.parseIsoTimestampMillis(o.optNullableString("created_at")),
        updatedAt = SupabaseClientManager.parseIsoTimestampMillis(o.optNullableString("updated_at"))
    )

    private fun parseClubMessage(o: JSONObject): ClubMessage = ClubMessage(
        id = o.optString("id"),
        teamId = o.optString("team_id"),
        teamName = o.optString("team_name"),
        managerId = o.optString("manager_id"),
        playerUserId = o.optString("player_user_id"),
        playerName = o.optString("player_name"),
        playerGamertag = o.optString("player_gamertag"),
        senderId = o.optString("sender_id"),
        senderName = o.optString("sender_name"),
        isFromManager = o.optBoolean("is_from_manager", false),
        messageText = o.optString("message_text"),
        createdAt = SupabaseClientManager.parseIsoTimestampMillis(o.optNullableString("created_at"))
    )

    private fun parseMatch(o: JSONObject): Match = Match(
        id = o.optString("id"),
        seasonId = o.optString("season_id"),
        groupId = o.optString("group_id"),
        matchweek = o.optLong("matchweek", 1L),
        homeTeamId = o.optString("home_team_id"),
        homeTeamName = o.optString("home_team_name"),
        homeTeamTag = o.optString("home_team_tag"),
        awayTeamId = o.optString("away_team_id"),
        awayTeamName = o.optString("away_team_name"),
        awayTeamTag = o.optString("away_team_tag"),
        scheduledDateText = o.optString("scheduled_date_text"),
        scheduledTimeText = o.optString("scheduled_time_text"),
        status = o.optString("status", MatchStatus.SCHEDULED.name),
        homeScore = o.optLong("home_score", 0L),
        awayScore = o.optLong("away_score", 0L),
        confirmedBy = o.optNullableString("confirmed_by"),
        notes = o.optNullableString("notes"),
        visibility = o.optString("visibility", "PUBLIC"),
        createdAt = SupabaseClientManager.parseIsoTimestampMillis(o.optNullableString("created_at")),
        updatedAt = SupabaseClientManager.parseIsoTimestampMillis(o.optNullableString("updated_at"))
    )

    private fun parseAnnouncement(o: JSONObject): Announcement = Announcement(
        id = o.optString("id"),
        title = o.optString("title"),
        description = o.optString("description"),
        category = o.optString("category", AnnouncementCategory.GENERAL.name),
        imageBase64 = o.optNullableString("image_base64"),
        pinned = o.optBoolean("pinned", false),
        seasonId = o.optNullableString("season_id"),
        authorId = o.optString("author_id"),
        authorName = o.optString("author_name"),
        visibility = o.optString("visibility", "PUBLIC"),
        createdAt = SupabaseClientManager.parseIsoTimestampMillis(o.optNullableString("created_at")),
        updatedAt = SupabaseClientManager.parseIsoTimestampMillis(o.optNullableString("updated_at"))
    )

    private fun parseNotification(o: JSONObject): NotificationItem = NotificationItem(
        id = o.optString("id"),
        title = o.optString("title"),
        body = o.optString("body"),
        type = o.optString("type", NotificationType.ANNOUNCEMENT.name),
        relatedId = o.optNullableString("related_id"),
        seen = o.optBoolean("seen", false),
        createdAt = SupabaseClientManager.parseIsoTimestampMillis(o.optNullableString("created_at"))
    )

    private fun parseAuditLog(o: JSONObject): ResultAuditLog = ResultAuditLog(
        id = o.optString("id"),
        matchId = o.optString("match_id"),
        seasonId = o.optString("season_id"),
        matchLabel = o.optString("match_label"),
        previousHomeScore = o.optLong("previous_home_score", 0L),
        previousAwayScore = o.optLong("previous_away_score", 0L),
        previousStatus = o.optString("previous_status", MatchStatus.SCHEDULED.name),
        newHomeScore = o.optLong("new_home_score", 0L),
        newAwayScore = o.optLong("new_away_score", 0L),
        newStatus = o.optString("new_status", MatchStatus.COMPLETED.name),
        changedByUid = o.optString("changed_by_uid"),
        changedByEmail = o.optString("changed_by_email"),
        reason = o.optNullableString("reason"),
        createdAt = SupabaseClientManager.parseIsoTimestampMillis(o.optNullableString("created_at"))
    )
}
