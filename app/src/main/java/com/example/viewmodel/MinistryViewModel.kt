package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AuditoriumRemoteState
import com.example.data.EvangelismRepository
import com.example.data.toFriendlySpanishError
import com.example.model.AccessStatus
import com.example.model.AnnouncementMessage
import com.example.model.AnnouncementUnreadCounter
import com.example.model.AssigneeFilterMode
import com.example.model.AuthorizedEmail
import com.example.model.Decision
import com.example.model.DecisionDraft
import com.example.model.DecisionFiltering
import com.example.model.DecisionFilters
import com.example.model.DecisionType
import com.example.model.FollowUpReport
import com.example.model.FollowUpStatus
import com.example.model.LiveDocState
import com.example.model.MemberDecisionTab
import com.example.model.MinistryMetrics
import com.example.model.SeatStatus
import com.example.model.Semilla
import com.example.model.SemillaAnalytics
import com.example.model.SemillaDraft
import com.example.model.SemillaLogoStyle
import com.example.model.SemillaRankingItem
import com.example.model.SyncedCollection
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.UserRole
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class MinistryViewModel(
    private val repositoryProvider: suspend () -> EvangelismRepository,
    private val currentUserId: String
) : ViewModel() {

    constructor(
        repository: EvangelismRepository,
        currentUserId: String
    ) : this({ repository }, currentUserId)

    private val repositoryDeferred = viewModelScope.async(Dispatchers.IO) {
        repositoryProvider()
    }

    private suspend fun getRepository(): EvangelismRepository = repositoryDeferred.await()

    private val _accessStatus = MutableStateFlow<AccessStatus>(AccessStatus.Loading)
    val accessStatus: StateFlow<AccessStatus> = _accessStatus.asStateFlow()

    private val _filters = MutableStateFlow(DecisionFilters())
    val filters: StateFlow<DecisionFilters> = _filters.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _localChatReadAtMillis = MutableStateFlow(0L)
    val localChatReadAtMillis: StateFlow<Long> = _localChatReadAtMillis.asStateFlow()

    private val _isChatScreenVisible = MutableStateFlow(false)
    private var auditoriumSaveJob: Job? = null

    init {
        verifyAccessAndProfile()
    }

    fun verifyAccessAndProfile() {
        viewModelScope.launch {
            _accessStatus.value = AccessStatus.Loading
            val firebaseUser = kotlinx.coroutines.withContext(Dispatchers.IO) { Firebase.auth.currentUser }
            if (firebaseUser == null || firebaseUser.uid != currentUserId) {
                _accessStatus.value = AccessStatus.Error("Sesión no válida.")
                return@launch
            }
            getRepository().ensureUserProfile(firebaseUser)
                .onSuccess { status ->
                    _accessStatus.value = status
                }
                .onFailure { error ->
                    _accessStatus.value = AccessStatus.Error(error.toFriendlySpanishError())
                }
        }
    }

    private val liveUserDocState: StateFlow<LiveDocState<UserProfile>> =
        _accessStatus.flatMapLatest { status ->
            if (status is AccessStatus.Authorized) {
                flow { emitAll(getRepository().observeUserProfile(currentUserId)) }
                    .catch { error ->
                        val fsError = error as? FirebaseFirestoreException
                        if (fsError?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                            emit(LiveDocState.Missing)
                        } else {
                            emit(LiveDocState.Pending)
                        }
                    }
            } else {
                flowOf(LiveDocState.Pending)
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = LiveDocState.Pending
        )

    private val liveInviteDocState: StateFlow<LiveDocState<AuthorizedEmail>> =
        _accessStatus.flatMapLatest { status ->
            if (status is AccessStatus.Authorized &&
                !status.profile.email.equals(EvangelismRepository.SUPER_ADMIN_EMAIL, ignoreCase = true)
            ) {
                flow { emitAll(getRepository().observeOwnInvite(status.profile.email, currentUserId)) }
                    .catch { error ->
                        val fsError = error as? FirebaseFirestoreException
                        if (fsError?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                            emit(LiveDocState.Missing)
                        } else {
                            emit(LiveDocState.Pending)
                        }
                    }
            } else {
                flowOf(LiveDocState.Pending)
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = LiveDocState.Pending
        )

    /**
     * Observa cambios en tiempo real al perfil autorizado (por ej. si un admin cambia su rol o lo desactiva).
     */
    val liveProfileState: StateFlow<UserProfile?> =
        liveUserDocState.map { doc -> (doc as? LiveDocState.Exists)?.data }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = null
            )

    private val activeProfileFlow: StateFlow<UserProfile?> =
        combine(_accessStatus, liveUserDocState, liveInviteDocState) { status, userDoc, inviteDoc ->
            if (status !is AccessStatus.Authorized) return@combine null
            val isSuper = status.profile.email.equals(
                EvangelismRepository.SUPER_ADMIN_EMAIL,
                ignoreCase = true
            )
            if (userDoc is LiveDocState.Missing) {
                _accessStatus.value = AccessStatus.Unauthorized(
                    email = status.profile.email,
                    reason = "Tu perfil de acceso fue eliminado. Solicita una nueva invitación al Administrador si lo necesitas."
                )
                return@combine null
            }
            if (!isSuper) {
                when (inviteDoc) {
                    is LiveDocState.Missing -> {
                        _accessStatus.value = AccessStatus.Unauthorized(
                            email = status.profile.email,
                            reason = "Esta cuenta Gmail ya no forma parte del equipo autorizado."
                        )
                        return@combine null
                    }
                    is LiveDocState.Exists -> {
                        if (!inviteDoc.data.active) {
                            _accessStatus.value = AccessStatus.Unauthorized(
                                email = status.profile.email,
                                reason = "Tu acceso al equipo de evangelismo fue deshabilitado por el Administrador."
                            )
                            return@combine null
                        }
                    }
                    LiveDocState.Pending -> Unit
                }
            }
            when (userDoc) {
                is LiveDocState.Exists -> {
                    val inviteData = (inviteDoc as? LiveDocState.Exists)?.data
                    val inviteRole = inviteData?.role
                    val inviteCanSemilla = inviteData?.canRegisterInSemilla
                    val inviteCanAuditorium = inviteData?.canEditAuditorium
                    val inviteCanDoorMode = inviteData?.canAccessDoorMode
                    var resolved = userDoc.data
                    if (!isSuper && inviteRole != null && resolved.role != inviteRole) {
                        resolved = resolved.copy(role = inviteRole)
                    }
                    if (!isSuper && inviteCanSemilla != null && resolved.canRegisterInSemilla != inviteCanSemilla) {
                        resolved = resolved.copy(canRegisterInSemilla = inviteCanSemilla)
                    }
                    if (!isSuper && inviteCanAuditorium != null && resolved.canEditAuditorium != inviteCanAuditorium) {
                        resolved = resolved.copy(canEditAuditorium = inviteCanAuditorium)
                    }
                    if (!isSuper && inviteCanDoorMode != null && resolved.canAccessDoorMode != inviteCanDoorMode) {
                        resolved = resolved.copy(canAccessDoorMode = inviteCanDoorMode)
                    }
                    resolved
                }
                LiveDocState.Pending -> status.profile
                LiveDocState.Missing -> null
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null
        )

    /**
     * Lista blanca de correos Gmail del equipo (solo Super Administrador y Administradores).
     */
    val authorizedEmailsState: StateFlow<UiState<List<AuthorizedEmail>>> =
        activeProfileFlow.flatMapLatest { profile ->
            if (profile != null && profile.active && profile.parsedRole.isAdminOrAbove) {
                val isSuper = profile.parsedRole == com.example.model.UserRole.SUPER_ADMIN
                flow { emitAll(getRepository().observeAuthorizedEmails(currentUserId, isSuper)) }
                    .toUiStateFlow("Error cargando cuentas autorizadas")
            } else {
                flowOf(UiState.Success(emptyList()))
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Success(emptyList())
        )

    /**
     * Lista de perfiles en `/users` que ya ingresaron (solo Administradores, para asignar seguimientos).
     */
    val teamMembersState: StateFlow<UiState<List<UserProfile>>> =
        activeProfileFlow.flatMapLatest { profile ->
            if (profile != null && profile.active && profile.parsedRole.isAdminOrAbove) {
                val isSuper = profile.parsedRole == com.example.model.UserRole.SUPER_ADMIN
                flow { emitAll(getRepository().observeTeamMembers(currentUserId, isSuper)) }
                    .toUiStateFlow("Error cargando equipo")
            } else {
                flowOf(UiState.Success(emptyList()))
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Success(emptyList())
        )

    val decisionsState: StateFlow<UiState<SyncedCollection<Decision>>> =
        combine(activeProfileFlow, _filters) { profile, currentFilters ->
            profile to currentFilters.memberTab
        }.flatMapLatest { (profile, tab) ->
            when {
                profile == null -> flowOf(UiState.Loading)
                !profile.active -> flowOf(
                    UiState.Error("Tu cuenta se encuentra desactivada. Contacta al Administrador.")
                )
                profile.parsedRole.isAdminOrAbove ->
                    flow { emitAll(getRepository().observeAllDecisions(currentUserId)) }
                        .toUiStateFlow("Error observando decisiones")
                tab == MemberDecisionTab.ASSIGNED ->
                    flow { emitAll(getRepository().observeMyAssignedDecisions(currentUserId)) }
                        .toUiStateFlow("Error observando tus asignados")
                else ->
                    flow { emitAll(getRepository().observeMyRegisteredDecisions(currentUserId)) }
                        .toUiStateFlow("Error observando tus registros")
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val filteredDecisionsState: StateFlow<UiState<SyncedCollection<Decision>>> =
        combine(decisionsState, _filters) { state, f ->
            when (state) {
                is UiState.Loading -> UiState.Loading
                is UiState.Error -> state
                is UiState.Success -> {
                    val filtered = DecisionFiltering.filterAndSort(state.data.items, f)
                    UiState.Success(state.data.copy(items = filtered))
                }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val totalDecisionsCountState: StateFlow<Int> =
        decisionsState.map { state ->
            (state as? UiState.Success)?.data?.items?.size ?: 0
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = 0
        )

    val availableEventsState: StateFlow<List<String>> =
        decisionsState.map { state ->
            val observed = (state as? UiState.Success)?.data?.items
                ?.mapNotNull { it.eventOrService.trim().takeIf(String::isNotEmpty) }
                .orEmpty()
            (com.example.model.STANDARD_EVENT_ACTIVITIES + observed).distinct()
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val followUpReportState: StateFlow<FollowUpReport> =
        combine(filteredDecisionsState, _filters, teamMembersState) { filteredState, f, membersState ->
            val filteredItems = (filteredState as? UiState.Success)?.data?.items.orEmpty()
            val members = (membersState as? UiState.Success)?.data.orEmpty()
            DecisionFiltering.buildReport(filteredItems, f, members)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = DecisionFiltering.buildReport(emptyList(), DecisionFilters(), emptyList())
        )

    val semillasState: StateFlow<UiState<SyncedCollection<Semilla>>> =
        activeProfileFlow.flatMapLatest { profile ->
            if (profile != null && profile.active) {
                flow { emitAll(getRepository().createSemillaRepository().observeSemillas(currentUserId)) }
                    .toUiStateFlow("Error cargando semillas")
            } else {
                flowOf(UiState.Loading)
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val semillaRankingState: StateFlow<List<SemillaRankingItem>> =
        combine(semillasState, decisionsState) { semState, decState ->
            val semillas = (semState as? UiState.Success)?.data?.items.orEmpty()
            val decisions = (decState as? UiState.Success)?.data?.items.orEmpty()
            SemillaAnalytics.buildRanking(semillas, decisions)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val semillaLogoStyleState: StateFlow<SemillaLogoStyle> =
        activeProfileFlow.flatMapLatest { profile ->
            if (profile != null && profile.active) {
                flow { emitAll(getRepository().createSemillaRepository().observeSemillaLogoStyle(currentUserId)) }
            } else {
                flowOf(SemillaLogoStyle.SEMILLA)
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = SemillaLogoStyle.SEMILLA
        )

    /**
     * Estado compartido en tiempo real del Mapa de Sillas - Auditorio (visible para todos los roles).
     */
    val auditoriumRemoteState: StateFlow<AuditoriumRemoteState> =
        activeProfileFlow.flatMapLatest { profile ->
            if (profile != null && profile.active) {
                flow { emitAll(getRepository().createAuditoriumRepository().observeAuditoriumMap(currentUserId)) }
                    .catch { emit(AuditoriumRemoteState()) }
            } else {
                flowOf(AuditoriumRemoteState())
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = AuditoriumRemoteState()
        )

    /**
     * Flujo en tiempo real de mensajes/anuncios (solo Super Admin, Administradores y Líderes de Semilla).
     */
    val announcementsState: StateFlow<UiState<SyncedCollection<AnnouncementMessage>>> =
        activeProfileFlow.flatMapLatest { profile ->
            if (profile != null && profile.active && profile.parsedRole != UserRole.MEMBER && profile.parsedRole != UserRole.DOOR_SERVER) {
                flow { emitAll(getRepository().createAnnouncementRepository().observeAnnouncements(currentUserId)) }
                    .toUiStateFlow("Error cargando anuncios")
            } else {
                flowOf(UiState.Success(SyncedCollection(emptyList())))
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = UiState.Success(SyncedCollection(emptyList()))
        )

    val effectiveChatReadAtMillisState: StateFlow<Long> =
        combine(activeProfileFlow, _localChatReadAtMillis) { profile, localMillis ->
            maxOf(profile?.lastChatReadAtMillis ?: 0L, localMillis)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = 0L
        )

    val unreadChatCountState: StateFlow<Int> =
        combine(announcementsState, effectiveChatReadAtMillisState, _isChatScreenVisible) { state, lastRead, isVisible ->
            if (isVisible) 0
            else {
                val items = (state as? UiState.Success)?.data?.items.orEmpty()
                AnnouncementUnreadCounter.countUnread(items, currentUserId, lastRead)
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = 0
        )

    val metricsState: StateFlow<MinistryMetrics> =
        decisionsState.map { state ->
            val list = (state as? UiState.Success)?.data?.items.orEmpty()
            MinistryMetrics(
                totalDecisions = list.size,
                totalAcceptances = list.count { it.parsedDecisionType == DecisionType.ACCEPTANCE },
                totalReconciliations = list.count { it.parsedDecisionType == DecisionType.RECONCILIATION },
                pendingContact = list.count { it.parsedStatus == FollowUpStatus.NEW },
                inProgressCount = list.count {
                    it.parsedStatus == FollowUpStatus.CONTACTED || it.parsedStatus == FollowUpStatus.VISITED
                },
                connectedCount = list.count { it.parsedStatus == FollowUpStatus.CONNECTED },
                noResponseCount = list.count { it.parsedStatus == FollowUpStatus.NO_RESPONSE },
                unassignedCount = list.count { it.assignedToUid.isNullOrBlank() },
                byEvent = list.groupingBy { it.eventOrService.ifBlank { "Sin especificar" } }
                    .eachCount()
                    .entries
                    .sortedByDescending { it.value }
                    .map { it.key to it.value },
                byVolunteer = list.groupingBy { it.registeredByName.ifBlank { "Integrante" } }
                    .eachCount()
                    .entries
                    .sortedByDescending { it.value }
                    .map { it.key to it.value }
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = MinistryMetrics()
        )

    fun observeDecisionDetail(decisionId: String): Flow<UiState<Decision?>> =
        flow { emitAll(getRepository().observeDecisionById(decisionId, currentUserId)) }
            .toUiStateFlow("Error cargando detalle del registro")

    fun updateSearchQuery(query: String) {
        _filters.value = _filters.value.copy(searchQuery = query)
    }

    fun updateFilters(newFilters: DecisionFilters) {
        _filters.value = newFilters.copy(memberTab = _filters.value.memberTab)
    }

    fun updateTypeFilter(type: DecisionType?) {
        _filters.value = _filters.value.copy(
            selectedTypes = if (type == null) emptySet() else setOf(type)
        )
    }

    fun updateStatusFilter(status: FollowUpStatus?) {
        _filters.value = _filters.value.copy(
            selectedStatuses = if (status == null) emptySet() else setOf(status)
        )
    }

    fun updateVolunteerFilter(uid: String?) {
        _filters.value = _filters.value.copy(
            assigneeMode = if (uid.isNullOrBlank()) AssigneeFilterMode.ALL else AssigneeFilterMode.SPECIFIC,
            assigneeUid = uid
        )
    }

    fun selectMemberTab(tab: MemberDecisionTab) {
        _filters.value = _filters.value.copy(memberTab = tab)
    }

    fun clearFilters() {
        _filters.value = DecisionFilters(memberTab = _filters.value.memberTab)
    }

    fun showFeedback(message: String) {
        _feedbackMessage.value = message
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    private fun currentActorName(): String {
        val fromLive = liveProfileState.value?.name?.takeIf { it.isNotBlank() }
        val fromAuth = (accessStatus.value as? AccessStatus.Authorized)?.profile?.name?.takeIf { it.isNotBlank() }
        return fromLive ?: fromAuth ?: Firebase.auth.currentUser?.displayName ?: "Integrante"
    }

    fun inviteTeamMember(
        name: String,
        gmail: String,
        role: com.example.model.UserRole,
        existingUserUid: String?,
        onSuccess: () -> Unit
    ) {
        inviteTeamMember(
            name = name,
            gmail = gmail,
            role = role,
            existingUserUid = existingUserUid,
            phone = null,
            whatsapp = null,
            photoBase64 = null,
            onSuccess = onSuccess
        )
    }

    fun inviteTeamMember(
        name: String,
        gmail: String,
        role: com.example.model.UserRole,
        existingUserUid: String?,
        phone: String?,
        whatsapp: String?,
        photoBase64: String?,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            val activeProfile = liveProfileState.value ?: (accessStatus.value as? AccessStatus.Authorized)?.profile
            val currentRole = activeProfile?.parsedRole
            val currentEmail = activeProfile?.email?.trim()?.lowercase()
            if (!currentEmail.isNullOrBlank() &&
                gmail.trim().lowercase() == currentEmail &&
                currentRole != com.example.model.UserRole.SUPER_ADMIN &&
                role != currentRole
            ) {
                _feedbackMessage.value = "Por seguridad no puedes cambiar tu propio rol."
                return@launch
            }
            _isSaving.value = true
            val authorLabel = if (currentRole == com.example.model.UserRole.SUPER_ADMIN) {
                "Administración"
            } else {
                currentActorName()
            }
            val result = getRepository().inviteTeamMember(
                name = name,
                gmail = gmail,
                role = role,
                invitedByName = authorLabel,
                existingUserUid = existingUserUid,
                phone = phone,
                whatsapp = whatsapp,
                photoBase64 = photoBase64
            )
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = "Integrante agregado: ${gmail.trim().lowercase()}"
                onSuccess()
            }.onFailure { error ->
                _feedbackMessage.value = error.localizedMessage ?: error.toFriendlySpanishError()
            }
        }
    }

    fun updateTeamMemberProfile(
        emailKey: String,
        name: String,
        phone: String?,
        whatsapp: String?,
        photoBase64: String?,
        existingUserUid: String?,
        isSuperAdminSelf: Boolean = false,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = getRepository().updateTeamMemberProfile(
                emailKey = emailKey,
                name = name,
                phone = phone,
                whatsapp = whatsapp,
                photoBase64 = photoBase64,
                existingUserUid = existingUserUid,
                isSuperAdminSelf = isSuperAdminSelf
            )
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = "Perfil y contacto actualizados"
                onSuccess()
            }.onFailure { error ->
                _feedbackMessage.value = error.localizedMessage ?: error.toFriendlySpanishError()
            }
        }
    }

    fun updateOwnProfile(
        name: String,
        phone: String?,
        whatsapp: String?,
        photoBase64: String?,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val activeProfile = liveProfileState.value
                ?: (accessStatus.value as? AccessStatus.Authorized)?.profile
            val email = activeProfile?.email?.trim().orEmpty()
            if (email.isBlank()) {
                _feedbackMessage.value = "No se encontró el perfil actual para actualizar."
                return@launch
            }
            val isSuper = activeProfile?.parsedRole == UserRole.SUPER_ADMIN ||
                email.equals(EvangelismRepository.SUPER_ADMIN_EMAIL, ignoreCase = true)
            _isSaving.value = true
            val result = getRepository().updateTeamMemberProfile(
                emailKey = email,
                name = name,
                phone = phone,
                whatsapp = whatsapp,
                photoBase64 = photoBase64,
                existingUserUid = currentUserId,
                isSuperAdminSelf = isSuper
            )
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = "Tu perfil se actualizó correctamente"
                onSuccess()
            }.onFailure { error ->
                _feedbackMessage.value = error.localizedMessage ?: error.toFriendlySpanishError()
            }
        }
    }

    fun updateAuthorizedAccess(
        invite: AuthorizedEmail,
        newRole: com.example.model.UserRole,
        active: Boolean,
        existingUserUid: String?
    ) {
        viewModelScope.launch {
            val activeProfile = liveProfileState.value ?: (accessStatus.value as? AccessStatus.Authorized)?.profile
            val currentEmail = activeProfile?.email
            val currentRole = activeProfile?.parsedRole
            if (!currentEmail.isNullOrBlank() &&
                invite.email.equals(currentEmail, ignoreCase = true) &&
                currentRole != com.example.model.UserRole.SUPER_ADMIN &&
                newRole != invite.parsedRole
            ) {
                _feedbackMessage.value = "Por seguridad no puedes cambiar tu propio rol."
                return@launch
            }
            _isSaving.value = true
            val isSelfDeactivating = !active &&
                !currentEmail.isNullOrBlank() &&
                invite.email.equals(currentEmail, ignoreCase = true)
            if (isSelfDeactivating) {
                _accessStatus.value = AccessStatus.Loading
                kotlinx.coroutines.delay(100L)
            }
            val result = getRepository().updateAuthorizedAccess(invite, newRole, active, existingUserUid)
            _isSaving.value = false
            result.onSuccess {
                if (isSelfDeactivating) {
                    _accessStatus.value = AccessStatus.Unauthorized(
                        email = invite.email,
                        reason = "Desactivaste tu propia cuenta de acceso. Otro Administrador deberá reactivarla."
                    )
                } else {
                    _feedbackMessage.value = "Permisos de ${invite.name} actualizados"
                }
            }.onFailure { error ->
                _feedbackMessage.value = error.localizedMessage ?: error.toFriendlySpanishError()
                if (isSelfDeactivating) verifyAccessAndProfile()
            }
        }
    }

    fun updateMemberSemillaPermission(
        invite: AuthorizedEmail,
        allowed: Boolean,
        existingUserUid: String?
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = getRepository().updateSemillaRegistrationPermission(
                invite = invite,
                allowed = allowed,
                existingUserUid = existingUserUid
            )
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = if (allowed) {
                    "Permiso de registro en Semilla / Hogar otorgado a ${invite.name}"
                } else {
                    "Permiso de registro en Semilla / Hogar revocado a ${invite.name}"
                }
            }.onFailure { error ->
                _feedbackMessage.value = error.localizedMessage ?: error.toFriendlySpanishError()
            }
        }
    }

    fun updateMemberAuditoriumPermission(
        invite: AuthorizedEmail,
        allowed: Boolean,
        existingUserUid: String?
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = getRepository().updateAuditoriumEditPermission(
                invite = invite,
                allowed = allowed,
                existingUserUid = existingUserUid
            )
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = if (allowed) {
                    "Permiso para editar el Auditorio otorgado a ${invite.name}"
                } else {
                    "Permiso para editar el Auditorio revocado a ${invite.name}"
                }
            }.onFailure { error ->
                _feedbackMessage.value = error.localizedMessage ?: error.toFriendlySpanishError()
            }
        }
    }

    fun updateMemberDoorModePermission(
        invite: AuthorizedEmail,
        allowed: Boolean,
        existingUserUid: String?
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = getRepository().updateDoorModePermission(
                invite = invite,
                allowed = allowed,
                existingUserUid = existingUserUid
            )
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = if (allowed) {
                    "Modo recepción en puerta otorgado a ${invite.name}"
                } else {
                    "Modo recepción en puerta revocado a ${invite.name}"
                }
            }.onFailure { error ->
                _feedbackMessage.value = error.localizedMessage ?: error.toFriendlySpanishError()
            }
        }
    }

    fun saveAuditoriumSeats(
        seatStatuses: Map<String, SeatStatus>,
        immediate: Boolean = false,
        seatNames: Map<String, String> = emptyMap(),
        waitingGuests: List<com.example.model.WaitingGuest> = emptyList(),
        seatGroups: Map<String, com.example.model.SeatGroupInfo> = emptyMap()
    ) {
        val profile = liveProfileState.value ?: (accessStatus.value as? AccessStatus.Authorized)?.profile ?: return
        val canEdit = profile.parsedRole.isAdminOrAbove || profile.canEditAuditorium
        if (!canEdit) {
            _feedbackMessage.value = "Solo Administradores o usuarios con permiso del Auditorio pueden modificar las sillas."
            return
        }
        val statusSnapshot = seatStatuses.toMap()
        val namesSnapshot = seatNames.toMap()
        val queueSnapshot = waitingGuests.toList()
        val groupsSnapshot = seatGroups.toMap()
        val editorName = profile.name.ifBlank { profile.parsedRole.labelEs }
        auditoriumSaveJob?.cancel()
        auditoriumSaveJob = viewModelScope.launch {
            if (!immediate) {
                delay(250L)
            }
            getRepository().createAuditoriumRepository()
                .saveAuditoriumSeats(statusSnapshot, editorName, namesSnapshot, queueSnapshot, groupsSnapshot)
                .onFailure { error ->
                    _feedbackMessage.value = error.localizedMessage ?: error.toFriendlySpanishError()
                }
        }
    }

    fun saveDoorQueue(
        waitingGuests: List<com.example.model.WaitingGuest>
    ) {
        val profile = liveProfileState.value ?: (accessStatus.value as? AccessStatus.Authorized)?.profile ?: return
        val canRegisterQueue = profile.parsedRole.isAdminOrAbove ||
            profile.parsedRole == UserRole.DOOR_SERVER ||
            profile.canAccessDoorMode ||
            profile.canEditAuditorium
        if (!canRegisterQueue) {
            _feedbackMessage.value = "Solo el Servidor en puerta o usuarios autorizados pueden registrar amigos y visitas en puerta."
            return
        }
        val queueSnapshot = waitingGuests.toList()
        val editorName = profile.name.ifBlank { profile.parsedRole.labelEs }
        viewModelScope.launch {
            getRepository().createAuditoriumRepository()
                .saveDoorQueue(queueSnapshot, editorName)
                .onFailure { error ->
                    _feedbackMessage.value = error.localizedMessage ?: error.toFriendlySpanishError()
                }
        }
    }

    fun removeAuthorizedAccess(invite: AuthorizedEmail, existingUserUid: String?) {
        viewModelScope.launch {
            _isSaving.value = true
            val currentEmail = (liveProfileState.value ?: (accessStatus.value as? AccessStatus.Authorized)?.profile)?.email
            val isSelfRemoving = !currentEmail.isNullOrBlank() &&
                invite.email.equals(currentEmail, ignoreCase = true)
            if (isSelfRemoving) {
                _accessStatus.value = AccessStatus.Loading
                kotlinx.coroutines.delay(100L)
            }
            val result = getRepository().removeAuthorizedAccess(invite.email, existingUserUid)
            _isSaving.value = false
            result.onSuccess {
                if (isSelfRemoving) {
                    _accessStatus.value = AccessStatus.Unauthorized(
                        email = invite.email,
                        reason = "Eliminaste tu acceso del equipo autorizado. Necesitas una nueva invitación para volver a entrar."
                    )
                } else {
                    _feedbackMessage.value = "Acceso revocado para ${invite.email}"
                }
            }.onFailure { error ->
                _feedbackMessage.value = error.localizedMessage ?: error.toFriendlySpanishError()
                if (isSelfRemoving) verifyAccessAndProfile()
            }
        }
    }

    fun registerDecision(
        draft: DecisionDraft,
        onSuccess: (decisionId: String) -> Unit
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = getRepository().registerDecision(draft, currentActorName())
            _isSaving.value = false
            result.onSuccess { decisionId ->
                onSuccess(decisionId)
            }.onFailure { error ->
                _feedbackMessage.value = error.toFriendlySpanishError()
            }
        }
    }

    fun updateFollowUpStatus(decisionId: String, newStatus: FollowUpStatus) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = getRepository().updateFollowUpStatus(decisionId, newStatus)
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = "Estado actualizado a: ${newStatus.labelEs}"
            }.onFailure { error ->
                _feedbackMessage.value = error.toFriendlySpanishError()
            }
        }
    }

    fun addFollowUpNote(decision: Decision, comment: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = getRepository().addFollowUpNote(decision, currentActorName(), comment)
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = "Nota de seguimiento guardada"
                onSuccess()
            }.onFailure { error ->
                _feedbackMessage.value = error.toFriendlySpanishError()
            }
        }
    }

    fun assignDecision(decisionId: String, assignee: UserProfile?) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = getRepository().assignDecision(decisionId, assignee)
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = if (assignee != null) {
                    "Asignado a ${assignee.name}"
                } else {
                    "Asignación removida"
                }
            }.onFailure { error ->
                _feedbackMessage.value = error.toFriendlySpanishError()
            }
        }
    }

    fun updateDecisionDetails(
        decisionId: String,
        fullName: String,
        phone: String,
        email: String?,
        address: String?,
        ageRange: String?,
        decisionType: DecisionType,
        eventOrService: String,
        prayerRequest: String?,
        semillaId: String? = null,
        semillaName: String? = null,
        semillaLatitude: Double? = null,
        semillaLongitude: Double? = null,
        previousDecisionType: DecisionType? = null,
        previousSemillaId: String? = null,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = getRepository().updateDecisionDetails(
                decisionId = decisionId,
                fullName = fullName,
                phone = phone,
                email = email,
                address = address,
                ageRange = ageRange,
                decisionType = decisionType,
                eventOrService = eventOrService,
                prayerRequest = prayerRequest,
                semillaId = semillaId,
                semillaName = semillaName,
                semillaLatitude = semillaLatitude,
                semillaLongitude = semillaLongitude,
                previousDecisionType = previousDecisionType,
                previousSemillaId = previousSemillaId
            )
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = "Ficha actualizada correctamente"
                onSuccess()
            }.onFailure { error ->
                _feedbackMessage.value = error.localizedMessage ?: error.toFriendlySpanishError()
            }
        }
    }

    fun deleteFollowUpNote(decision: Decision, noteId: String) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = getRepository().deleteFollowUpNote(decision, noteId)
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = "Nota eliminada"
            }.onFailure { error ->
                _feedbackMessage.value = error.toFriendlySpanishError()
            }
        }
    }

    fun deleteDecision(
        decisionId: String,
        linkedSemillaId: String? = null,
        decisionType: DecisionType? = null,
        onDeleted: () -> Unit
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = getRepository().deleteDecision(decisionId, linkedSemillaId, decisionType)
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = "Registro eliminado"
                onDeleted()
            }.onFailure { error ->
                _feedbackMessage.value = error.toFriendlySpanishError()
            }
        }
    }

    fun saveSemilla(draft: SemillaDraft, onSuccess: (String) -> Unit = {}) {
        viewModelScope.launch {
            val activeProfile = liveProfileState.value ?: (accessStatus.value as? AccessStatus.Authorized)?.profile
            val isAdmin = activeProfile?.parsedRole?.isAdminOrAbove == true
            _isSaving.value = true
            val result = getRepository().createSemillaRepository().saveSemilla(draft, isAdmin)
            _isSaving.value = false
            result.onSuccess { id ->
                _feedbackMessage.value = if (draft.id.isNullOrBlank()) {
                    "Semilla creada en ${draft.zone}"
                } else {
                    "Semilla actualizada"
                }
                onSuccess(id)
            }.onFailure { error ->
                _feedbackMessage.value = error.localizedMessage ?: error.toFriendlySpanishError()
            }
        }
    }

    fun deleteSemilla(semillaId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = getRepository().createSemillaRepository().deleteSemilla(semillaId)
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = "Semilla eliminada"
                onDeleted()
            }.onFailure { error ->
                _feedbackMessage.value = error.localizedMessage ?: error.toFriendlySpanishError()
            }
        }
    }

    fun recalculateSemillaStats() {
        viewModelScope.launch {
            val semillas = (semillasState.value as? UiState.Success)?.data?.items.orEmpty()
            val decisions = (decisionsState.value as? UiState.Success)?.data?.items.orEmpty()
            if (semillas.isEmpty()) return@launch
            _isSaving.value = true
            val result = getRepository().createSemillaRepository().recalculateCounters(semillas, decisions)
            _isSaving.value = false
            result.onSuccess { count ->
                _feedbackMessage.value = if (count == 0) {
                    "Las estadísticas ya están actualizadas"
                } else {
                    "Estadísticas sincronizadas ($count semillas)"
                }
            }.onFailure { error ->
                _feedbackMessage.value = error.localizedMessage ?: error.toFriendlySpanishError()
            }
        }
    }

    fun updateSemillaLogoStyle(style: SemillaLogoStyle) {
        viewModelScope.launch {
            val currentRole = (liveProfileState.value ?: (accessStatus.value as? AccessStatus.Authorized)?.profile)?.parsedRole
            if (currentRole != UserRole.SUPER_ADMIN) {
                _feedbackMessage.value = "Solo el Super Administrador puede cambiar el logo del mapa."
                return@launch
            }
            _isSaving.value = true
            val result = getRepository().createSemillaRepository().updateSemillaLogoStyle(style)
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = "Logo del mapa actualizado: ${style.labelEs}"
            }.onFailure { error ->
                _feedbackMessage.value = error.localizedMessage ?: error.toFriendlySpanishError()
            }
        }
    }

    fun seedLocalChatReadMillis(millis: Long) {
        if (millis > _localChatReadAtMillis.value) {
            _localChatReadAtMillis.value = millis
        }
    }

    fun setChatScreenVisible(visible: Boolean) {
        _isChatScreenVisible.value = visible
    }

    fun markChatAsRead(onPersisted: (Long) -> Unit = {}) {
        val items = (announcementsState.value as? UiState.Success)?.data?.items.orEmpty()
        val latestMillis = maxOf(
            AnnouncementUnreadCounter.latestTimestampMillis(items),
            System.currentTimeMillis()
        )
        if (latestMillis <= effectiveChatReadAtMillisState.value) return
        _localChatReadAtMillis.value = latestMillis
        onPersisted(latestMillis)
        viewModelScope.launch {
            getRepository().createAnnouncementRepository().markChatRead(currentUserId, latestMillis)
        }
    }

    fun sendAnnouncement(
        text: String,
        important: Boolean,
        onSent: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val activeProfile = liveProfileState.value
                ?: (accessStatus.value as? AccessStatus.Authorized)?.profile
            val role = activeProfile?.parsedRole ?: UserRole.MEMBER
            if (role == UserRole.MEMBER || role == UserRole.DOOR_SERVER) {
                _feedbackMessage.value = "Solo Líderes de Semilla y Administradores pueden escribir anuncios."
                return@launch
            }
            _isSaving.value = true
            val result = getRepository().createAnnouncementRepository().sendAnnouncement(
                text = text,
                important = important,
                senderName = currentActorName(),
                senderRole = role
            )
            _isSaving.value = false
            result.onSuccess {
                val now = System.currentTimeMillis()
                if (now > _localChatReadAtMillis.value) {
                    _localChatReadAtMillis.value = now
                }
                onSent()
            }.onFailure { error ->
                _feedbackMessage.value = error.localizedMessage ?: error.toFriendlySpanishError()
            }
        }
    }

    fun deleteAnnouncement(messageId: String) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = getRepository().createAnnouncementRepository().deleteAnnouncement(messageId)
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = "Mensaje eliminado"
            }.onFailure { error ->
                _feedbackMessage.value = error.localizedMessage ?: error.toFriendlySpanishError()
            }
        }
    }

    fun deleteAnnouncementsBulk(messageIds: List<String>) {
        if (messageIds.isEmpty()) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = getRepository().createAnnouncementRepository().deleteAnnouncementsBatch(messageIds)
            _isSaving.value = false
            result.onSuccess { count ->
                _feedbackMessage.value = "Se eliminaron $count mensaje(s) del chat"
            }.onFailure { error ->
                _feedbackMessage.value = error.localizedMessage ?: error.toFriendlySpanishError()
            }
        }
    }

    fun deleteOwnAccount(onDeleted: () -> Unit) {
        viewModelScope.launch {
            _isSaving.value = true
            // Detener listeners de Firestore antes de borrar el perfil y la invitación
            _accessStatus.value = AccessStatus.Loading
            kotlinx.coroutines.delay(100L)
            val result = getRepository().deleteOwnAccount()
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = "Tu perfil y acceso han sido eliminados"
                onDeleted()
            }.onFailure { error ->
                _feedbackMessage.value = error.localizedMessage ?: error.toFriendlySpanishError()
                verifyAccessAndProfile()
            }
        }
    }

    private fun <T> Flow<T>.toUiStateFlow(logPrefix: String): Flow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, logPrefix, rootError)
                emit(UiState.Error(rootError.toFriendlySpanishError()))
            }

    private companion object {
        const val TAG = "MinistryVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
