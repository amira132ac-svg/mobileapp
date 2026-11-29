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
    val currentUserDisplayName: String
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
        _snackbarMessage.tryEmit("اطلاعات و وضعیت جداول Supabase بروزرسانی شد.")
    }

    val activeOrSelectedSeason: StateFlow<Season?> = combine(seasonsState, selectedSeasonId) { state, selectedId ->
        val list = (state as? UiState.Success)?.data.orEmpty()
        list.firstOrNull { it.id == selectedId }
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
                phone = currentUserPhone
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

    fun updateProfile(displayName: String, eaId: String, contactHandle: String?, onDone: () -> Unit = {}) {
        launchAction("اطلاعات حساب کاربری با موفقیت ذخیره شد.", onDone) {
            repository.updateUserProfile(displayName, eaId, contactHandle)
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
        val managerName = (userProfileState.value as? UiState.Success)?.data?.displayName
            ?.takeIf { it.isNotBlank() } ?: currentUserDisplayName.ifBlank { "مدیر تیم" }
        launchAction("درخواست ثبت تیم با موفقیت در Supabase ثبت و به دست ادمین رسید.", onDone) {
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

    // --- ADMIN COMPETITION ACTIONS ---

    fun createSeason(
        name: String,
        code: String,
        registrationStart: String,
        registrationEnd: String,
        maxTeams: Int,
        description: String?,
        onDone: () -> Unit = {}
    ) {
        launchAction("فصل جدید با موفقیت ایجاد شد.", onDone) {
            adminRepository.createSeason(name, code, registrationStart, registrationEnd, maxTeams, description)
        }
    }

    fun updateSeasonStatus(seasonId: String, newStatus: SeasonStatus) {
        launchAction("وضعیت فصل به «${newStatus.labelFa}» تغییر یافت.") {
            adminRepository.updateSeasonStatus(seasonId, newStatus)
        }
    }

    fun deleteSeason(seasonId: String) {
        launchAction("فصل از دیتابیس حذف شد.") {
            adminRepository.deleteSeason(seasonId)
        }
    }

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
        val authorName = (userProfileState.value as? UiState.Success)?.data?.displayName
            ?.takeIf { it.isNotBlank() } ?: "مدیریت سوپرلیگ"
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
