package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class TmProClubsViewModel(
    private val repository: TmProClubsRepository,
    private val adminRepository: AdminCompetitionRepository,
    val currentUserId: String,
    val currentUserEmail: String,
    val currentUserUsername: String,
    val currentUserPhone: String,
    val currentUserDisplayName: String,
    val currentUserFirstName: String = "",
    val currentUserLastName: String = "",
    val currentUserGamertag: String = "",
    val currentUserPlatform: String = PlatformType.PS5.name
) : ViewModel() {

    private companion object {
        const val TAG = "TmProClubsVM"
        const val STOP_TIMEOUT_MS = 5000L
        const val BOOTSTRAP_ADMIN_EMAIL = "amir.a132ac@gmail.com"
        const val BOOTSTRAP_ADMIN_SYNTHETIC_EMAIL = "admin@tmproclubs.ir"
    }

    val isBootstrapAdmin: Boolean =
        currentUserUsername.equals("admin", ignoreCase = true) ||
            currentUserEmail.equals(BOOTSTRAP_ADMIN_EMAIL, ignoreCase = true) ||
            currentUserEmail.equals(BOOTSTRAP_ADMIN_SYNTHETIC_EMAIL, ignoreCase = true)

    private val _selectedSeasonId = MutableStateFlow<String?>(null)
    val selectedSeasonId: StateFlow<String?> = _selectedSeasonId.asStateFlow()

    private val _selectedGroupId = MutableStateFlow<String?>(null)
    val selectedGroupId: StateFlow<String?> = _selectedGroupId.asStateFlow()

    private val _snackbarMessage = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessage: SharedFlow<String> = _snackbarMessage.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _tableHealth = MutableStateFlow<List<SupabaseClientManager.TableHealthItem>>(emptyList())
    val tableHealth: StateFlow<List<SupabaseClientManager.TableHealthItem>> = _tableHealth.asStateFlow()

    private val _isCheckingTables = MutableStateFlow(false)
    val isCheckingTables: StateFlow<Boolean> = _isCheckingTables.asStateFlow()

    private fun <T> Flow<UiState<T>>.toSafeStateFlow(label: String): StateFlow<UiState<T>> =
        catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing $label", error)
            emit(UiState.Error(toPersianErrorMessage(error)))
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId).toSafeStateFlow("userProfile")

    private val explicitAdminFlow: StateFlow<Boolean> =
        repository.observeIsExplicitAdmin(currentUserId)
            .map { (it as? UiState.Success)?.data ?: false }
            .catch { error ->
                if (error is CancellationException) throw error
                emit(false)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    val isAdmin: StateFlow<Boolean> = explicitAdminFlow
        .map { isExplicit -> isBootstrapAdmin || isExplicit }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), isBootstrapAdmin)

    val seasonsState: StateFlow<UiState<List<Season>>> =
        repository.observeSeasons(currentUserId).toSafeStateFlow("seasons")

    val platformHomeConfigState: StateFlow<UiState<PlatformHomeConfig>> =
        repository.observePlatformHomeConfig().toSafeStateFlow("platformHomeConfig")

    val platformHomeConfig: StateFlow<PlatformHomeConfig> = platformHomeConfigState
        .map { (it as? UiState.Success)?.data ?: PlatformHomeConfig() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), PlatformHomeConfig())

    val groupsState: StateFlow<UiState<List<LeagueGroup>>> =
        repository.observeGroups(currentUserId).toSafeStateFlow("groups")

    val approvedTeamsState: StateFlow<UiState<List<Team>>> =
        repository.observeApprovedTeams(currentUserId).toSafeStateFlow("approvedTeams")

    val myTeamsState: StateFlow<UiState<List<Team>>> =
        repository.observeMyTeams(currentUserId).toSafeStateFlow("myTeams")

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val adminAllTeamsState: StateFlow<UiState<List<Team>>> =
        isAdmin.flatMapLatest { adminFlag ->
            if (adminFlag) {
                repository.observeAllTeamsForAdmin(currentUserId)
            } else {
                flowOf(UiState.Success(emptyList()))
            }
        }.toSafeStateFlow("adminAllTeams")

    val playersState: StateFlow<UiState<List<Player>>> =
        repository.observePlayers(currentUserId).toSafeStateFlow("players")

    val matchesState: StateFlow<UiState<List<Match>>> =
        repository.observeMatches(currentUserId).toSafeStateFlow("matches")

    val announcementsState: StateFlow<UiState<List<Announcement>>> =
        repository.observeAnnouncements(currentUserId).toSafeStateFlow("announcements")

    val notificationsState: StateFlow<UiState<List<NotificationItem>>> =
        repository.observeNotifications(currentUserId).toSafeStateFlow("notifications")

    val joinRequestsState: StateFlow<UiState<List<TeamJoinRequest>>> =
        repository.observeTeamJoinRequests(currentUserId).toSafeStateFlow("joinRequests")

    val playerContractsState: StateFlow<UiState<List<PlayerContract>>> =
        repository.observePlayerContracts(currentUserId).toSafeStateFlow("playerContracts")

    val clubMessagesState: StateFlow<UiState<List<ClubMessage>>> =
        repository.observeClubMessages(currentUserId).toSafeStateFlow("clubMessages")

    val registeredUsersState: StateFlow<UiState<List<UserProfile>>> =
        repository.observeRegisteredUserProfiles(currentUserId).toSafeStateFlow("registeredUsers")

    val playerAccountsDirectory: StateFlow<List<PlayerAccountDirectoryItem>> = combine(
        registeredUsersState,
        playersState,
        joinRequestsState,
        playerContractsState,
        approvedTeamsState
    ) { usersUi, playersUi, requestsUi, contractsUi, teamsUi ->
        val users = (usersUi as? UiState.Success)?.data.orEmpty()
        val players = (playersUi as? UiState.Success)?.data.orEmpty()
        val requests = (requestsUi as? UiState.Success)?.data.orEmpty()
        val contracts = (contractsUi as? UiState.Success)?.data.orEmpty()
        val teamsById = (teamsUi as? UiState.Success)?.data.orEmpty().associateBy { it.id }

        val byKey = linkedMapOf<String, PlayerAccountDirectoryItem>()

        // 1. Registered user accounts
        users.forEach { u ->
            val tag = u.effectiveGamertag.ifBlank { u.username }
            val name = u.fullName.ifBlank { u.displayName }
            if (name.isNotBlank() || tag.isNotBlank()) {
                val key = (tag.ifBlank { u.userId }).lowercase()
                byKey[key] = PlayerAccountDirectoryItem(
                    userId = u.userId,
                    fullName = name.ifBlank { tag },
                    gamertag = tag,
                    username = u.username,
                    platform = u.platformEnum.let { if (it == PlatformType.CROSSPLAY) PlatformType.PS5 else it },
                    preferredPosition = PlayerPosition.MID,
                    currentTeamName = null
                )
            }
        }

        // 2. Join request applicants (always include userId, platform, position)
        requests.forEach { req ->
            val key = (req.playerGamertag.ifBlank { req.playerUserId }).lowercase()
            val existing = byKey[key]
            byKey[key] = PlayerAccountDirectoryItem(
                userId = req.playerUserId.ifBlank { existing?.userId.orEmpty() },
                fullName = req.playerName.ifBlank { existing?.fullName.orEmpty() },
                gamertag = req.playerGamertag.ifBlank { existing?.gamertag.orEmpty() },
                username = existing?.username.orEmpty(),
                platform = req.platformEnum.let { if (it == PlatformType.CROSSPLAY) PlatformType.PS5 else it },
                preferredPosition = req.positionEnum,
                currentTeamName = existing?.currentTeamName
            )
        }

        // 3. Squad players across teams
        players.forEach { p ->
            val key = p.gamertag.lowercase().ifBlank { p.id }
            val existing = byKey[key]
            val teamName = teamsById[p.teamId]?.name
            byKey[key] = PlayerAccountDirectoryItem(
                userId = existing?.userId.orEmpty(),
                fullName = p.fullName.ifBlank { existing?.fullName.orEmpty() },
                gamertag = p.gamertag.ifBlank { existing?.gamertag.orEmpty() },
                username = existing?.username.orEmpty(),
                platform = existing?.platform ?: teamsById[p.teamId]?.platformEnum?.let {
                    if (it == PlatformType.CROSSPLAY) PlatformType.PS5 else it
                } ?: PlatformType.PS5,
                preferredPosition = p.positionEnum,
                currentTeamName = teamName ?: existing?.currentTeamName
            )
        }

        // 4. Past contract recipients
        contracts.forEach { c ->
            val key = (c.playerGamertag.ifBlank { c.playerUserId }).lowercase()
            if (key.isNotBlank() && !byKey.containsKey(key)) {
                byKey[key] = PlayerAccountDirectoryItem(
                    userId = c.playerUserId,
                    fullName = c.playerName,
                    gamertag = c.playerGamertag,
                    username = "",
                    platform = c.platformEnum.let { if (it == PlatformType.CROSSPLAY) PlatformType.PS5 else it },
                    preferredPosition = c.positionEnum,
                    currentTeamName = c.teamName.takeIf { c.statusEnum == ContractStatus.ACCEPTED }
                )
            }
        }

        byKey.values.sortedBy { it.fullName.lowercase() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val auditLogsState: StateFlow<UiState<List<ResultAuditLog>>> =
        isAdmin.flatMapLatest { adminFlag ->
            if (adminFlag) {
                repository.observeResultAuditLogs(currentUserId)
            } else {
                flowOf(UiState.Success(emptyList()))
            }
        }.toSafeStateFlow("auditLogs")

    val databaseErrorMessage: StateFlow<String?> = combine(
        seasonsState,
        groupsState,
        adminAllTeamsState,
        matchesState,
        announcementsState
    ) { s, g, t, m, a ->
        listOf(s, g, t, m, a)
            .filterIsInstance<UiState.Error>()
            .firstOrNull()
            ?.message
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val unreadNotificationsCount: StateFlow<Int> = notificationsState
        .map { state -> (state as? UiState.Success)?.data?.count { !it.seen } ?: 0 }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0)

    val pendingTeamsCount: StateFlow<Int> = adminAllTeamsState
        .map { state -> (state as? UiState.Success)?.data?.count { it.statusEnum == TeamStatus.PENDING } ?: 0 }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0)

    fun checkDatabaseHealth() {
        viewModelScope.launch {
            _isCheckingTables.value = true
            try {
                _tableHealth.value = SupabaseClientManager.checkAllTablesHealth()
            } finally {
                _isCheckingTables.value = false
            }
        }
    }

    fun refreshData() {
        SupabaseClientManager.notifyDataChanged()
        checkDatabaseHealth()
        _snackbarMessage.tryEmit("اطلاعات و وضعیت سرور Supabase بروزرسانی شد.")
    }

    val activeOrSelectedSeason: StateFlow<Season?> = combine(
        seasonsState,
        selectedSeasonId,
        platformHomeConfig
    ) { state, selectedId, homeConfig ->
        val list = (state as? UiState.Success)?.data.orEmpty()
        list.firstOrNull { it.id == selectedId }
            ?: list.firstOrNull { it.id == homeConfig.featuredEventId }
            ?: list.firstOrNull { it.featuredOnHome }
            ?: list.firstOrNull { it.statusEnum == SeasonStatus.ACTIVE }
            ?: list.firstOrNull { it.statusEnum == SeasonStatus.REGISTRATION_OPEN }
            ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(
                displayName = currentUserDisplayName,
                email = currentUserEmail,
                username = currentUserUsername,
                phone = currentUserPhone,
                firstName = currentUserFirstName,
                lastName = currentUserLastName,
                gamertag = currentUserGamertag,
                platform = currentUserPlatform
            )
        }
    }

    fun selectSeason(seasonId: String?) {
        _selectedSeasonId.value = seasonId
        _selectedGroupId.value = null
    }

    fun selectGroup(groupId: String?) {
        _selectedGroupId.value = groupId
    }

    fun notifyMessage(message: String) {
        _snackbarMessage.tryEmit(message)
    }

    private fun launchAction(
        successMessage: String,
        onSuccess: (() -> Unit)? = null,
        block: suspend () -> Result<Any?>
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = block()
                res.onSuccess {
                    if (successMessage.isNotBlank()) _snackbarMessage.tryEmit(successMessage)
                    onSuccess?.invoke()
                }.onFailure { err ->
                    _snackbarMessage.tryEmit(toPersianErrorMessage(err))
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    // --- PROFILE ACTIONS ---

    fun updateProfile(
        firstName: String,
        lastName: String,
        gamertag: String,
        platform: PlatformType,
        contactHandle: String?,
        onDone: () -> Unit = {}
    ) {
        launchAction("اطلاعات پروفایل شما در Supabase با موفقیت ذخیره شد.", onDone) {
            repository.updateUserProfile(
                firstName = firstName,
                lastName = lastName,
                gamertag = gamertag,
                platform = platform,
                contactHandle = contactHandle
            )
        }
    }

    // --- USER & TEAM MANAGER INTERACTIONS (JOIN REQUESTS, CONTRACTS, MESSAGES) ---

    fun submitTeamJoinRequest(
        team: Team,
        preferredPosition: PlayerPosition,
        note: String?,
        onDone: () -> Unit = {}
    ) {
        val profile = (userProfileState.value as? UiState.Success)?.data
        val fallbackName = listOf(currentUserFirstName, currentUserLastName)
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .ifBlank { currentUserDisplayName }
        launchAction("درخواست عضویت در تیم «${team.name}» در Supabase ثبت شد.", onDone) {
            repository.submitTeamJoinRequest(
                team = team,
                playerProfile = profile,
                fallbackPlayerName = fallbackName,
                fallbackGamertag = currentUserGamertag.ifBlank { currentUserUsername },
                fallbackPlatform = PlatformType.fromRaw(currentUserPlatform),
                preferredPosition = preferredPosition,
                note = note
            )
        }
    }

    fun respondToJoinRequestByManager(
        request: TeamJoinRequest,
        team: Team,
        newStatus: JoinRequestStatus,
        existingTeamPlayers: List<Player>,
        onDone: () -> Unit = {}
    ) {
        val label = newStatus.labelFa
        launchAction("وضعیت درخواست عضویت ${request.playerName} به «$label» تغییر یافت.", onDone) {
            repository.respondToJoinRequestByManager(
                request = request,
                team = team,
                newStatus = newStatus,
                existingTeamPlayers = existingTeamPlayers
            )
        }
    }

    fun sendContractOfferByManager(
        team: Team,
        playerUserId: String,
        playerName: String,
        playerGamertag: String,
        playerPlatform: PlatformType,
        position: PlayerPosition,
        durationText: String,
        termsText: String,
        description: String,
        onDone: () -> Unit = {}
    ) {
        launchAction("فرم قرارداد رسمی برای «$playerName» ارسال شد.", onDone) {
            repository.sendContractOfferByManager(
                team = team,
                playerUserId = playerUserId,
                playerName = playerName,
                playerGamertag = playerGamertag,
                playerPlatform = playerPlatform,
                position = position,
                durationText = durationText,
                termsText = termsText,
                description = description
            )
        }
    }

    fun respondToContractByPlayer(
        contract: PlayerContract,
        newStatus: ContractStatus,
        team: Team?,
        existingTeamPlayers: List<Player>,
        onDone: () -> Unit = {}
    ) {
        val msg = if (newStatus == ContractStatus.ACCEPTED) {
            "قرارداد شما با تیم «${contract.teamName}» با موفقیت تأیید و امضا شد."
        } else {
            "قرارداد ارسالی از تیم «${contract.teamName}» رد شد."
        }
        launchAction(msg, onDone) {
            repository.respondToContractByPlayer(
                contract = contract,
                newStatus = newStatus,
                team = team,
                existingTeamPlayers = existingTeamPlayers
            )
        }
    }

    fun sendClubMessage(
        team: Team,
        targetPlayerUserId: String,
        targetPlayerName: String,
        targetPlayerGamertag: String,
        messageText: String,
        onDone: () -> Unit = {}
    ) {
        launchAction("پیام شما ارسال شد.", onDone) {
            repository.sendClubMessage(
                team = team,
                targetPlayerUserId = targetPlayerUserId,
                targetPlayerName = targetPlayerName,
                targetPlayerGamertag = targetPlayerGamertag,
                messageText = messageText
            )
        }
    }

    // --- MANAGER TEAM & PLAYER ACTIONS ---

    fun registerTeam(
        seasonId: String,
        name: String,
        shortTag: String,
        platform: PlatformType,
        accentColorHex: String,
        clubBio: String?,
        logoBase64: String?,
        onDone: () -> Unit = {}
    ) {
        val managerName = (userProfileState.value as? UiState.Success)?.data?.fullName
            ?.takeIf { it.isNotBlank() } ?: currentUserDisplayName.ifBlank { "مدیر تیم" }
        launchAction("درخواست ثبت تیم با موفقیت در Supabase ثبت و برای بررسی ادمین ارسال شد.", onDone) {
            repository.registerTeam(
                seasonId = seasonId,
                managerName = managerName,
                name = name,
                shortTag = shortTag,
                platform = platform,
                accentColorHex = accentColorHex,
                clubBio = clubBio,
                logoBase64 = logoBase64
            )
        }
    }

    fun updateTeamByManager(
        team: Team,
        newName: String,
        newShortTag: String,
        newPlatform: PlatformType,
        newAccentColorHex: String,
        newClubBio: String?,
        newLogoBase64: String?,
        resubmitForReview: Boolean,
        onDone: () -> Unit = {}
    ) {
        val msg = if (resubmitForReview) "تغییرات ذخیره و درخواست مجدداً برای بررسی ارسال شد."
        else "اطلاعات تیم با موفقیت بروزرسانی شد."
        launchAction(msg, onDone) {
            repository.updateTeamByManager(
                team = team,
                newName = newName,
                newShortTag = newShortTag,
                newPlatform = newPlatform,
                newAccentColorHex = newAccentColorHex,
                newClubBio = newClubBio,
                newLogoBase64 = newLogoBase64,
                resubmitForReview = resubmitForReview
            )
        }
    }

    fun updateTeamRecruitmentStatus(
        team: Team,
        isRecruiting: Boolean,
        recruitingPositions: List<PlayerPosition>,
        recruitingNote: String?,
        onDone: () -> Unit = {}
    ) {
        val msg = if (isRecruiting) {
            "وضعیت «درخواست جذب بازیکن» برای تیم ${team.name} فعال شد و بازیکنان می‌توانند پیام و درخواست عضویت ارسال کنند."
        } else {
            "وضعیت جذب بازیکن برای تیم ${team.name} بسته شد."
        }
        launchAction(msg, onDone) {
            repository.updateTeamRecruitmentStatus(
                team = team,
                isRecruiting = isRecruiting,
                recruitingPositions = recruitingPositions,
                recruitingNote = recruitingNote
            )
        }
    }

    fun deleteTeam(team: Team, onDone: () -> Unit = {}) {
        launchAction("تیم با موفقیت حذف شد.", onDone) {
            repository.deleteTeamWithLock(team)
        }
    }

    fun addPlayer(
        team: Team,
        fullName: String,
        gamertag: String,
        position: PlayerPosition,
        jerseyNumber: Int,
        role: PlayerRole,
        existingPlayers: List<Player>,
        onDone: () -> Unit = {}
    ) {
        launchAction("بازیکن جدید به لیست تیم اضافه شد.", onDone) {
            repository.addPlayer(team, fullName, gamertag, position, jerseyNumber, role, existingPlayers)
        }
    }

    fun updatePlayer(
        player: Player,
        fullName: String,
        gamertag: String,
        position: PlayerPosition,
        jerseyNumber: Int,
        role: PlayerRole,
        existingPlayers: List<Player>,
        onDone: () -> Unit = {}
    ) {
        launchAction("اطلاعات بازیکن بروزرسانی شد.", onDone) {
            repository.updatePlayer(player, fullName, gamertag, position, jerseyNumber, role, existingPlayers)
        }
    }

    fun removePlayer(team: Team, player: Player, currentPlayerCount: Int) {
        launchAction("بازیکن از لیست تیم حذف شد.") {
            repository.removePlayer(team, player, currentPlayerCount)
        }
    }

    // --- NOTIFICATIONS ---

    fun markNotificationSeen(id: String) {
        viewModelScope.launch {
            repository.markNotificationSeen(id)
        }
    }

    fun markAllNotificationsSeen() {
        val unreadIds = (notificationsState.value as? UiState.Success)?.data
            ?.filter { !it.seen }?.map { it.id }.orEmpty()
        if (unreadIds.isEmpty()) return
        launchAction("همه اعلان‌ها خوانده شدند.") {
            repository.markAllNotificationsSeen(unreadIds)
        }
    }

    // --- ADMIN EVENT & HOMEPAGE MANAGEMENT ---

    fun createEvent(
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
        coverImageBytes: ByteArray?,
        onDone: () -> Unit = {}
    ) {
        launchAction("رویداد جدید با موفقیت ایجاد و منتشر شد.", onDone) {
            adminRepository.createEvent(
                name = name,
                code = code,
                eventType = eventType,
                customTypeLabel = customTypeLabel,
                status = status,
                registrationEnabled = registrationEnabled,
                registrationStart = registrationStart,
                registrationEnd = registrationEnd,
                maxTeams = maxTeams,
                minPlayers = minPlayers,
                maxPlayers = maxPlayers,
                platformRequirement = platformRequirement,
                formatLabel = formatLabel,
                entryInfo = entryInfo,
                prizeInfo = prizeInfo,
                rulesSummary = rulesSummary,
                description = description,
                featuredOnHome = featuredOnHome,
                displayOrder = displayOrder,
                coverImageBytes = coverImageBytes
            )
        }
    }

    fun updateEvent(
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
        removeCoverImage: Boolean,
        onDone: () -> Unit = {}
    ) {
        launchAction("تغییرات رویداد با موفقیت ذخیره شد.", onDone) {
            adminRepository.updateEvent(
                existing = existing,
                name = name,
                code = code,
                eventType = eventType,
                customTypeLabel = customTypeLabel,
                status = status,
                registrationEnabled = registrationEnabled,
                registrationStart = registrationStart,
                registrationEnd = registrationEnd,
                maxTeams = maxTeams,
                minPlayers = minPlayers,
                maxPlayers = maxPlayers,
                platformRequirement = platformRequirement,
                formatLabel = formatLabel,
                entryInfo = entryInfo,
                prizeInfo = prizeInfo,
                rulesSummary = rulesSummary,
                description = description,
                featuredOnHome = featuredOnHome,
                displayOrder = displayOrder,
                newCoverImageBytes = newCoverImageBytes,
                removeCoverImage = removeCoverImage
            )
        }
    }

    fun updateSeasonStatus(seasonId: String, newStatus: SeasonStatus) {
        launchAction("وضعیت رویداد به «${newStatus.labelFa}» تغییر یافت.") {
            adminRepository.updateSeasonStatus(seasonId, newStatus)
        }
    }

    fun updateEventRegistrationEnabled(eventId: String, enabled: Boolean) {
        val msg = if (enabled) "ثبت‌نام تیم‌ها برای این رویداد باز شد." else "ثبت‌نام تیم‌ها برای این رویداد بسته شد."
        launchAction(msg) {
            adminRepository.updateEventRegistrationEnabled(eventId, enabled)
        }
    }

    fun updateEventFeatured(eventId: String, featured: Boolean) {
        val msg = if (featured) "رویداد در بخش ویژه صفحه اصلی قرار گرفت." else "رویداد از بخش ویژه برداشته شد."
        launchAction(msg) {
            adminRepository.updateEventFeatured(eventId, featured)
        }
    }

    fun deleteSeason(season: Season) {
        launchAction("رویداد از دیتابیس حذف شد.") {
            adminRepository.deleteSeason(season)
        }
    }

    fun updatePlatformHomeConfig(
        heroTitle: String,
        heroSubtitle: String,
        bannerNotice: String?,
        showStatsStrip: Boolean,
        showActiveEventsSection: Boolean,
        showUpcomingEventsSection: Boolean,
        showUpcomingMatches: Boolean,
        showNewsSection: Boolean,
        featuredEventId: String?,
        newHeroBannerBytes: ByteArray? = null,
        newHeroBannerBase64: String? = null,
        removeHeroBanner: Boolean = false,
        onDone: () -> Unit = {}
    ) {
        val currentConfig = platformHomeConfig.value
        launchAction("تنظیمات صفحه اصلی پلتفرم در Supabase ذخیره و اعمال شد.", onDone) {
            adminRepository.updatePlatformHomeConfig(
                existing = currentConfig,
                heroTitle = heroTitle,
                heroSubtitle = heroSubtitle,
                bannerNotice = bannerNotice,
                showStatsStrip = showStatsStrip,
                showActiveEventsSection = showActiveEventsSection,
                showUpcomingEventsSection = showUpcomingEventsSection,
                showUpcomingMatches = showUpcomingMatches,
                showNewsSection = showNewsSection,
                featuredEventId = featuredEventId,
                newHeroBannerBytes = newHeroBannerBytes,
                newHeroBannerBase64 = newHeroBannerBase64,
                removeHeroBanner = removeHeroBanner
            )
        }
    }

    // --- ADMIN COMPETITION ACTIONS ---

    fun createGroup(seasonId: String, name: String, orderIndex: Int, maxTeams: Int, onDone: () -> Unit = {}) {
        launchAction("گروه «$name» ایجاد شد.", onDone) {
            adminRepository.createGroup(seasonId, name, orderIndex, maxTeams)
        }
    }

    fun deleteGroup(groupId: String) {
        launchAction("گروه حذف شد.") {
            adminRepository.deleteGroup(groupId)
        }
    }

    fun reviewTeam(team: Team, status: TeamStatus, note: String?, onDone: () -> Unit = {}) {
        val label = status.labelFa
        launchAction("وضعیت تیم ${team.name} به «$label» تغییر یافت و اعلان ارسال شد.", onDone) {
            adminRepository.reviewTeam(team, status, note)
        }
    }

    fun assignTeamToGroup(team: Team, groupId: String?, groupName: String?) {
        val msg = if (groupName != null) "تیم ${team.name} در گروه «$groupName» قرار گرفت."
        else "تخصیص گروه تیم ${team.name} حذف شد."
        launchAction(msg) {
            adminRepository.assignTeamToGroup(team, groupId, groupName)
        }
    }

    fun createMatch(
        seasonId: String,
        groupId: String,
        matchweek: Int,
        homeTeam: Team,
        awayTeam: Team,
        dateText: String,
        timeText: String,
        notes: String?,
        onDone: () -> Unit = {}
    ) {
        launchAction("مسابقه جدید ثبت و اعلان آن برای مدیران تیم ارسال شد.", onDone) {
            adminRepository.createMatch(seasonId, groupId, matchweek, homeTeam, awayTeam, dateText, timeText, notes)
        }
    }

    fun generateRoundRobin(
        seasonId: String,
        groupId: String,
        groupTeams: List<Team>,
        defaultDate: String,
        defaultTime: String,
        doubleRoundRobin: Boolean,
        onDone: () -> Unit = {}
    ) {
        launchAction("برنامه کامل مسابقات گروه با موفقیت تولید و منتشر شد.", onDone) {
            adminRepository.generateRoundRobinFixtures(
                seasonId, groupId, groupTeams, defaultDate, defaultTime, doubleRoundRobin
            )
        }
    }

    fun updateMatchSchedule(
        match: Match,
        newDate: String,
        newTime: String,
        newWeek: Int,
        newStatus: MatchStatus,
        notes: String?,
        onDone: () -> Unit = {}
    ) {
        val allTeams = (adminAllTeamsState.value as? UiState.Success)?.data
            ?.ifEmpty { (approvedTeamsState.value as? UiState.Success)?.data.orEmpty() }.orEmpty()
        val homeManager = allTeams.firstOrNull { it.id == match.homeTeamId }?.managerId
        val awayManager = allTeams.firstOrNull { it.id == match.awayTeamId }?.managerId
        launchAction("زمان‌بندی مسابقه بروزرسانی شد.", onDone) {
            adminRepository.updateMatchSchedule(
                match, newDate, newTime, newWeek, newStatus, notes, homeManager, awayManager
            )
        }
    }

    fun confirmOfficialMatchResult(
        match: Match,
        homeScore: Int,
        awayScore: Int,
        newStatus: MatchStatus,
        reason: String?,
        onDone: () -> Unit = {}
    ) {
        val allTeams = (adminAllTeamsState.value as? UiState.Success)?.data
            ?.ifEmpty { (approvedTeamsState.value as? UiState.Success)?.data.orEmpty() }.orEmpty()
        val homeManager = allTeams.firstOrNull { it.id == match.homeTeamId }?.managerId
        val awayManager = allTeams.firstOrNull { it.id == match.awayTeamId }?.managerId
        launchAction("نتیجه رسمی ثبت، در تاریخچه ذخیره و جدول بروزرسانی شد.", onDone) {
            adminRepository.confirmOfficialMatchResult(
                match, homeScore, awayScore, newStatus, reason, homeManager, awayManager
            )
        }
    }

    fun deleteMatch(matchId: String) {
        launchAction("مسابقه حذف شد.") {
            adminRepository.deleteMatch(matchId)
        }
    }

    fun publishAnnouncement(
        title: String,
        description: String,
        category: AnnouncementCategory,
        pinned: Boolean,
        seasonId: String?,
        imageBase64: String?,
        broadcastNotification: Boolean,
        onDone: () -> Unit = {}
    ) {
        val authorName = (userProfileState.value as? UiState.Success)?.data?.fullName
            ?.takeIf { it.isNotBlank() } ?: "مدیریت TMPROCLUBS"
        val managerIds = if (broadcastNotification) {
            (adminAllTeamsState.value as? UiState.Success)?.data
                ?.map { it.managerId }?.distinct().orEmpty()
        } else emptyList()
        launchAction("اطلاعیه جدید با موفقیت منتشر شد.", onDone) {
            adminRepository.publishAnnouncement(
                title = title,
                description = description,
                category = category,
                pinned = pinned,
                seasonId = seasonId,
                imageBase64 = imageBase64,
                authorName = authorName,
                notifyManagerIds = managerIds
            )
        }
    }

    fun deleteAnnouncement(id: String) {
        launchAction("اطلاعیه حذف شد.") {
            adminRepository.deleteAnnouncement(id)
        }
    }
}
