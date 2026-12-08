package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.EvangelismRepository
import com.example.data.toFriendlySpanishError
import com.example.model.AccessStatus
import com.example.model.AuthorizedEmail
import com.example.model.Decision
import com.example.model.DecisionDraft
import com.example.model.DecisionType
import com.example.model.FollowUpStatus
import com.example.model.MinistryMetrics
import com.example.model.SyncedCollection
import com.example.model.UiState
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class MemberDecisionTab(val labelEs: String) {
    ASSIGNED("Mis asignados"),
    REGISTERED("Registrados por mí")
}

data class DecisionFilters(
    val searchQuery: String = "",
    val decisionType: DecisionType? = null,
    val followUpStatus: FollowUpStatus? = null,
    val volunteerUid: String? = null,
    val memberTab: MemberDecisionTab = MemberDecisionTab.ASSIGNED
)

@OptIn(ExperimentalCoroutinesApi::class)
class MinistryViewModel(
    private val repository: EvangelismRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _accessStatus = MutableStateFlow<AccessStatus>(AccessStatus.Loading)
    val accessStatus: StateFlow<AccessStatus> = _accessStatus.asStateFlow()

    private val _filters = MutableStateFlow(DecisionFilters())
    val filters: StateFlow<DecisionFilters> = _filters.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    init {
        verifyAccessAndProfile()
    }

    fun verifyAccessAndProfile() {
        val firebaseUser = Firebase.auth.currentUser
        if (firebaseUser == null || firebaseUser.uid != currentUserId) {
            _accessStatus.value = AccessStatus.Error("Sesión no válida.")
            return
        }
        viewModelScope.launch {
            _accessStatus.value = AccessStatus.Loading
            repository.ensureUserProfile(firebaseUser)
                .onSuccess { status ->
                    _accessStatus.value = status
                }
                .onFailure { error ->
                    _accessStatus.value = AccessStatus.Error(error.toFriendlySpanishError())
                }
        }
    }

    /**
     * Observa cambios en tiempo real al perfil autorizado (por ej. si un admin cambia su rol o lo desactiva).
     */
    val liveProfileState: StateFlow<UserProfile?> =
        _accessStatus.flatMapLatest { status ->
            if (status is AccessStatus.Authorized) {
                repository.observeUserProfile(currentUserId)
                    .catch { emit(status.profile) }
            } else {
                flowOf(null)
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null
        )

    private val activeProfileFlow: Flow<UserProfile?> =
        combine(_accessStatus, liveProfileState) { status, live ->
            when (status) {
                is AccessStatus.Authorized -> live ?: status.profile
                else -> null
            }
        }

    /**
     * Lista blanca de correos Gmail del equipo (solo Super Administrador y Administradores).
     */
    val authorizedEmailsState: StateFlow<UiState<List<AuthorizedEmail>>> =
        activeProfileFlow.flatMapLatest { profile ->
            if (profile != null && profile.active && profile.parsedRole.isAdminOrAbove) {
                val isSuper = profile.parsedRole == com.example.model.UserRole.SUPER_ADMIN
                repository.observeAuthorizedEmails(currentUserId, isSuper)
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
                repository.observeTeamMembers(currentUserId, isSuper)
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
                    repository.observeAllDecisions(currentUserId)
                        .toUiStateFlow("Error observando decisiones")
                tab == MemberDecisionTab.ASSIGNED ->
                    repository.observeMyAssignedDecisions(currentUserId)
                        .toUiStateFlow("Error observando tus asignados")
                else ->
                    repository.observeMyRegisteredDecisions(currentUserId)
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
                    val query = f.searchQuery.trim().lowercase()
                    val filtered = state.data.items.filter { d ->
                        val matchesQuery = query.isEmpty() ||
                            d.fullName.lowercase().contains(query) ||
                            d.phone.lowercase().contains(query) ||
                            d.address.orEmpty().lowercase().contains(query) ||
                            d.eventOrService.lowercase().contains(query)
                        val matchesType = f.decisionType == null ||
                            d.parsedDecisionType == f.decisionType
                        val matchesStatus = f.followUpStatus == null ||
                            d.parsedStatus == f.followUpStatus
                        val matchesVolunteer = f.volunteerUid == null ||
                            d.registeredByUid == f.volunteerUid
                        matchesQuery && matchesType && matchesStatus && matchesVolunteer
                    }
                    UiState.Success(state.data.copy(items = filtered))
                }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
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
        repository.observeDecisionById(decisionId, currentUserId)
            .toUiStateFlow("Error cargando detalle del registro")

    fun updateSearchQuery(query: String) {
        _filters.value = _filters.value.copy(searchQuery = query)
    }

    fun updateTypeFilter(type: DecisionType?) {
        _filters.value = _filters.value.copy(decisionType = type)
    }

    fun updateStatusFilter(status: FollowUpStatus?) {
        _filters.value = _filters.value.copy(followUpStatus = status)
    }

    fun updateVolunteerFilter(uid: String?) {
        _filters.value = _filters.value.copy(volunteerUid = uid)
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
        viewModelScope.launch {
            _isSaving.value = true
            val currentRole = (liveProfileState.value ?: (accessStatus.value as? AccessStatus.Authorized)?.profile)?.parsedRole
            val authorLabel = if (currentRole == com.example.model.UserRole.SUPER_ADMIN) {
                "Administración"
            } else {
                currentActorName()
            }
            val result = repository.inviteTeamMember(
                name = name,
                gmail = gmail,
                role = role,
                invitedByName = authorLabel,
                existingUserUid = existingUserUid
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

    fun updateAuthorizedAccess(
        invite: AuthorizedEmail,
        newRole: com.example.model.UserRole,
        active: Boolean,
        existingUserUid: String?
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.updateAuthorizedAccess(invite, newRole, active, existingUserUid)
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = "Permisos de ${invite.name} actualizados"
            }.onFailure { error ->
                _feedbackMessage.value = error.localizedMessage ?: error.toFriendlySpanishError()
            }
        }
    }

    fun removeAuthorizedAccess(invite: AuthorizedEmail, existingUserUid: String?) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.removeAuthorizedAccess(invite.email, existingUserUid)
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = "Acceso revocado para ${invite.email}"
            }.onFailure { error ->
                _feedbackMessage.value = error.localizedMessage ?: error.toFriendlySpanishError()
            }
        }
    }

    fun registerDecision(
        draft: DecisionDraft,
        onSuccess: (decisionId: String) -> Unit
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.registerDecision(draft, currentActorName())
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
            val result = repository.updateFollowUpStatus(decisionId, newStatus)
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
            val result = repository.addFollowUpNote(decision, currentActorName(), comment)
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
            val result = repository.assignDecision(decisionId, assignee)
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
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.updateDecisionDetails(
                decisionId = decisionId,
                fullName = fullName,
                phone = phone,
                email = email,
                address = address,
                ageRange = ageRange,
                decisionType = decisionType,
                eventOrService = eventOrService,
                prayerRequest = prayerRequest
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
            val result = repository.deleteFollowUpNote(decision, noteId)
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = "Nota eliminada"
            }.onFailure { error ->
                _feedbackMessage.value = error.toFriendlySpanishError()
            }
        }
    }

    fun deleteDecision(decisionId: String, onDeleted: () -> Unit) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteDecision(decisionId)
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = "Registro eliminado"
                onDeleted()
            }.onFailure { error ->
                _feedbackMessage.value = error.toFriendlySpanishError()
            }
        }
    }

    fun deleteOwnAccount(onDeleted: () -> Unit) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteOwnAccount()
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = "Tu perfil y acceso han sido eliminados"
                onDeleted()
            }.onFailure { error ->
                _feedbackMessage.value = error.localizedMessage ?: error.toFriendlySpanishError()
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
