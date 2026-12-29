package com.example.data

import com.example.model.AccessStatus
import com.example.model.AuthorizedEmail
import com.example.model.Decision
import com.example.model.DecisionDraft
import com.example.model.FollowUpNote
import com.example.model.FollowUpStatus
import com.example.model.LiveDocState
import com.example.model.SyncedCollection
import com.example.model.UserProfile
import com.example.model.UserRole
import com.google.android.gms.tasks.Task
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

/**
 * Repositorio principal del Ministerio de Evangelismo con control estricto por lista blanca Gmail,
 * flujos en tiempo real y soporte offline mediante Cloud Firestore.
 */
class EvangelismRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Debes iniciar sesión con Google para continuar.")
    }

    private suspend fun <T> Task<T>.awaitWithTimeout(
        timeoutMs: Long,
        operationType: OperationType,
        path: String
    ) {
        addOnFailureListener { error ->
            handleFirestoreError(error, operationType, path)
        }
        withTimeoutOrNull(timeoutMs) {
            await()
        }
        if (isComplete && !isSuccessful) {
            throw (exception ?: IllegalStateException("Operación fallida en $path"))
        }
    }

    private suspend fun DocumentReference.getFreshPreferServer(): DocumentSnapshot {
        return try {
            get(Source.SERVER).await()
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
                e.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED
            ) {
                get(Source.DEFAULT).await()
            } else {
                throw e
            }
        }
    }

    /**
     * Verifica que la cuenta Gmail autenticada sea el Super Administrador (`wilfredorb@gmail.com`)
     * o esté autorizada en `/authorized_emails/{emailLower}`. Solo entonces crea/sincroniza `/users/{uid}`.
     */
    suspend fun ensureUserProfile(user: FirebaseUser): Result<AccessStatus> {
        val emailLower = (user.email ?: "").trim().lowercase()
        val userPath = "$USERS_COLLECTION/${user.uid}"
        return try {
            if (emailLower.isBlank() || !user.isEmailVerified) {
                return Result.success(
                    AccessStatus.Unauthorized(
                        email = emailLower.ifBlank { "Sin correo" },
                        reason = "Se requiere una cuenta Gmail verificada y autorizada por el administrador."
                    )
                )
            }

            val isSuperAdmin = emailLower == SUPER_ADMIN_EMAIL

            var expectedRole: UserRole
            var preferredName = (user.displayName ?: emailLower.substringBefore('@')).trim()
                .ifBlank { "Integrante" }
                .take(100)
            var invitePhone: String? = null
            var inviteWhatsapp: String? = null
            var invitePhoto: String? = null
            var inviteCanRegisterInSemilla = false
            var inviteCanEditAuditorium = false
            var inviteCanAccessDoorMode = false

            if (isSuperAdmin) {
                expectedRole = UserRole.SUPER_ADMIN
                inviteCanRegisterInSemilla = true
                inviteCanEditAuditorium = true
                inviteCanAccessDoorMode = true
                // Mantener oculto al Super Administrador: no dejar registro en authorized_emails
                runCatching {
                    db.collection(AUTHORIZED_EMAILS_COLLECTION).document(emailLower).delete().await()
                }
            } else {
                val inviteSnap = db.collection(AUTHORIZED_EMAILS_COLLECTION)
                    .document(emailLower)
                    .getFreshPreferServer()

                if (!inviteSnap.exists()) {
                    return Result.success(
                        AccessStatus.Unauthorized(
                            email = emailLower,
                            reason = "Esta cuenta Gmail no forma parte del equipo autorizado. Pide al Super Administrador o Administrador que registre tu correo."
                        )
                    )
                }

                val inviteActive = inviteSnap.getBoolean("active") == true
                if (!inviteActive) {
                    return Result.success(
                        AccessStatus.Unauthorized(
                            email = emailLower,
                            reason = "Tu acceso al equipo de evangelismo está suspendido temporalmente. Contacta al Administrador."
                        )
                    )
                }

                val inviteRoleRaw = inviteSnap.getString("role")
                expectedRole = when (UserRole.fromRaw(inviteRoleRaw)) {
                    UserRole.LEADER -> UserRole.LEADER
                    UserRole.SEMILLA_LEADER -> UserRole.SEMILLA_LEADER
                    UserRole.DOOR_SERVER -> UserRole.DOOR_SERVER
                    else -> UserRole.MEMBER
                }
                inviteCanRegisterInSemilla = inviteSnap.getBoolean("canRegisterInSemilla") == true
                inviteCanEditAuditorium = inviteSnap.getBoolean("canEditAuditorium") == true
                inviteCanAccessDoorMode = inviteSnap.getBoolean("canAccessDoorMode") == true
                val invitedName = inviteSnap.getString("name")?.trim()
                if (!invitedName.isNullOrBlank() && user.displayName.isNullOrBlank()) {
                    preferredName = invitedName.take(100)
                }
                invitePhone = inviteSnap.getString("phone")?.trim()?.takeIf { it.isNotEmpty() }
                inviteWhatsapp = inviteSnap.getString("whatsapp")?.trim()?.takeIf { it.isNotEmpty() }
                invitePhoto = inviteSnap.getString("photoBase64")?.trim()?.takeIf { it.isNotEmpty() }
            }

            val docRef = db.collection(USERS_COLLECTION).document(user.uid)
            val snapshot = docRef.getFreshPreferServer()

            if (!snapshot.exists()) {
                val payload = mutableMapOf<String, Any?>(
                    "name" to preferredName,
                    "email" to emailLower,
                    "role" to expectedRole.value,
                    "active" to true,
                    "canRegisterInSemilla" to inviteCanRegisterInSemilla,
                    "canEditAuditorium" to inviteCanEditAuditorium,
                    "canAccessDoorMode" to inviteCanAccessDoorMode,
                    "phone" to invitePhone,
                    "whatsapp" to inviteWhatsapp,
                    "photoBase64" to invitePhoto,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).awaitWithTimeout(8000L, OperationType.CREATE, userPath)

                return Result.success(
                    AccessStatus.Authorized(
                        UserProfile(
                            id = user.uid,
                            name = preferredName,
                            email = emailLower,
                            role = expectedRole.value,
                            active = true,
                            canRegisterInSemilla = inviteCanRegisterInSemilla,
                            canEditAuditorium = inviteCanEditAuditorium,
                            canAccessDoorMode = inviteCanAccessDoorMode,
                            phone = invitePhone,
                            whatsapp = inviteWhatsapp,
                            photoBase64 = invitePhoto,
                            createdAt = Timestamp.now(),
                            updatedAt = Timestamp.now()
                        )
                    )
                )
            }

            val existing = snapshot.toObject(
                UserProfile::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: UserProfile(
                id = user.uid,
                name = preferredName,
                email = emailLower,
                role = expectedRole.value,
                active = true,
                phone = invitePhone,
                whatsapp = inviteWhatsapp,
                photoBase64 = invitePhoto
            )

            val resolvedPhone = existing.phone ?: invitePhone
            val resolvedWhatsapp = existing.whatsapp ?: inviteWhatsapp
            val resolvedPhoto = existing.photoBase64 ?: invitePhoto
            val needsSync = existing.role != expectedRole.value ||
                !existing.active ||
                (!isSuperAdmin && existing.canRegisterInSemilla != inviteCanRegisterInSemilla) ||
                (!isSuperAdmin && existing.canEditAuditorium != inviteCanEditAuditorium) ||
                (!isSuperAdmin && existing.canAccessDoorMode != inviteCanAccessDoorMode) ||
                (existing.phone == null && invitePhone != null) ||
                (existing.whatsapp == null && inviteWhatsapp != null) ||
                (existing.photoBase64 == null && invitePhoto != null)

            if (needsSync) {
                val updates = mutableMapOf<String, Any>(
                    "role" to expectedRole.value,
                    "active" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!isSuperAdmin && existing.canRegisterInSemilla != inviteCanRegisterInSemilla) {
                    updates["canRegisterInSemilla"] = inviteCanRegisterInSemilla
                }
                if (!isSuperAdmin && existing.canEditAuditorium != inviteCanEditAuditorium) {
                    updates["canEditAuditorium"] = inviteCanEditAuditorium
                }
                if (!isSuperAdmin && existing.canAccessDoorMode != inviteCanAccessDoorMode) {
                    updates["canAccessDoorMode"] = inviteCanAccessDoorMode
                }
                if (existing.phone == null && invitePhone != null) updates["phone"] = invitePhone
                if (existing.whatsapp == null && inviteWhatsapp != null) updates["whatsapp"] = inviteWhatsapp
                if (existing.photoBase64 == null && invitePhoto != null) updates["photoBase64"] = invitePhoto

                docRef.update(updates).awaitWithTimeout(8000L, OperationType.UPDATE, userPath)

                return Result.success(
                    AccessStatus.Authorized(
                        existing.copy(
                            role = expectedRole.value,
                            active = true,
                            canRegisterInSemilla = if (isSuperAdmin) true else inviteCanRegisterInSemilla,
                            canEditAuditorium = if (isSuperAdmin) true else inviteCanEditAuditorium,
                            canAccessDoorMode = if (isSuperAdmin) true else inviteCanAccessDoorMode,
                            phone = resolvedPhone,
                            whatsapp = resolvedWhatsapp,
                            photoBase64 = resolvedPhoto
                        )
                    )
                )
            }

            Result.success(AccessStatus.Authorized(existing))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, userPath)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<LiveDocState<UserProfile>> = flow {
        if (userId.isBlank()) {
            emit(LiveDocState.Missing)
            return@flow
        }
        val path = "$USERS_COLLECTION/$userId"
        emitAll(
            db.collection(USERS_COLLECTION).document(userId)
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    if (!snapshot.exists()) {
                        LiveDocState.Missing
                    } else {
                        val profile = snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                        if (profile != null) LiveDocState.Exists(profile) else LiveDocState.Missing
                    }
                }
                .catch { error ->
                    logStreamErrorIfActive(userId, error, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observeOwnInvite(
        emailLower: String,
        expectedUid: String
    ): Flow<LiveDocState<AuthorizedEmail>> = flow {
        val cleanEmail = emailLower.trim().lowercase()
        if (cleanEmail.isBlank() || expectedUid.isBlank()) {
            emit(LiveDocState.Missing)
            return@flow
        }
        val path = "$AUTHORIZED_EMAILS_COLLECTION/$cleanEmail"
        emitAll(
            db.collection(AUTHORIZED_EMAILS_COLLECTION).document(cleanEmail)
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    if (!snapshot.exists()) {
                        LiveDocState.Missing
                    } else {
                        val invite = snapshot.toObject(
                            AuthorizedEmail::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                        if (invite != null) LiveDocState.Exists(invite) else LiveDocState.Missing
                    }
                }
                .catch { error ->
                    logStreamErrorIfActive(expectedUid, error, OperationType.GET, path)
                    throw error
                }
        )
    }

    /**
     * Solo para Super Administrador / Administradores: observa la lista blanca de correos Gmail.
     * Los Administradores estándar solo consultan roles `leader` y `member` para ocultar al Super Admin.
     */
    fun observeAuthorizedEmails(
        currentUserId: String,
        isSuperAdmin: Boolean
    ): Flow<List<AuthorizedEmail>> = flow {
        if (currentUserId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val query: Query = if (isSuperAdmin) {
            db.collection(AUTHORIZED_EMAILS_COLLECTION)
        } else {
            db.collection(AUTHORIZED_EMAILS_COLLECTION)
                .whereIn(
                    "role",
                    listOf(
                        UserRole.LEADER.value,
                        UserRole.SEMILLA_LEADER.value,
                        UserRole.DOOR_SERVER.value,
                        UserRole.MEMBER.value
                    )
                )
        }
        emitAll(
            query
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    snapshot.toObjects(
                        AuthorizedEmail::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareBy<AuthorizedEmail> { it.parsedRole.ordinal }
                            .thenBy { it.name.lowercase() }
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(
                        currentUserId,
                        error,
                        OperationType.LIST,
                        AUTHORIZED_EMAILS_COLLECTION
                    )
                    throw error
                }
        )
    }

    /**
     * Solo para Super Administrador / Administradores: observa los perfiles ya registrados en `/users`.
     * Los Administradores estándar solo consultan roles `leader` y `member` para ocultar al Super Admin.
     */
    fun observeTeamMembers(
        currentUserId: String,
        isSuperAdmin: Boolean
    ): Flow<List<UserProfile>> = flow {
        if (currentUserId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val query: Query = if (isSuperAdmin) {
            db.collection(USERS_COLLECTION)
        } else {
            db.collection(USERS_COLLECTION)
                .whereIn(
                    "role",
                    listOf(
                        UserRole.LEADER.value,
                        UserRole.SEMILLA_LEADER.value,
                        UserRole.DOOR_SERVER.value,
                        UserRole.MEMBER.value
                    )
                )
        }
        emitAll(
            query
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    snapshot.toObjects(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.name.lowercase() }
                }
                .catch { error ->
                    logStreamErrorIfActive(currentUserId, error, OperationType.LIST, USERS_COLLECTION)
                    throw error
                }
        )
    }

    /**
     * Solo para Administradores: observa todas las decisiones de fe del ministerio en tiempo real.
     */
    fun observeAllDecisions(currentUserId: String): Flow<SyncedCollection<Decision>> = flow {
        if (currentUserId.isBlank()) {
            emit(SyncedCollection(emptyList()))
            return@flow
        }
        emitAll(
            db.collection(DECISIONS_COLLECTION)
                .toSyncedFlow(currentUserId, DECISIONS_COLLECTION)
        )
    }

    fun observeMyRegisteredDecisions(userId: String): Flow<SyncedCollection<Decision>> = flow {
        if (userId.isBlank()) {
            emit(SyncedCollection(emptyList()))
            return@flow
        }
        emitAll(
            db.collection(DECISIONS_COLLECTION)
                .whereEqualTo("registeredByUid", userId)
                .toSyncedFlow(userId, "$DECISIONS_COLLECTION?registeredByUid=$userId")
        )
    }

    fun observeMyAssignedDecisions(userId: String): Flow<SyncedCollection<Decision>> = flow {
        if (userId.isBlank()) {
            emit(SyncedCollection(emptyList()))
            return@flow
        }
        emitAll(
            db.collection(DECISIONS_COLLECTION)
                .whereEqualTo("assignedToUid", userId)
                .toSyncedFlow(userId, "$DECISIONS_COLLECTION?assignedToUid=$userId")
        )
    }

    fun observeDecisionById(decisionId: String, currentUserId: String): Flow<Decision?> = flow {
        if (decisionId.isBlank() || currentUserId.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "$DECISIONS_COLLECTION/$decisionId"
        emitAll(
            db.collection(DECISIONS_COLLECTION).document(decisionId)
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        Decision::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(currentUserId, error, OperationType.GET, path)
                    throw error
                }
        )
    }

    private fun Query.toSyncedFlow(
        expectedUid: String,
        pathLabel: String
    ): Flow<SyncedCollection<Decision>> =
        snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                val list = snapshot.toObjects(
                    Decision::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.registrationDate?.time ?: 0L }
                SyncedCollection(
                    items = list,
                    isFromCache = snapshot.metadata.isFromCache,
                    hasPendingWrites = snapshot.metadata.hasPendingWrites()
                )
            }
            .catch { error ->
                logStreamErrorIfActive(expectedUid, error, OperationType.LIST, pathLabel)
                throw error
            }

    private fun logStreamErrorIfActive(
        expectedUid: String,
        error: Throwable,
        operationType: OperationType,
        path: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }

    /**
     * Crea o actualiza un integrante autorizado por cuenta Gmail (solo Administrador / Super Admin).
     */
    suspend fun inviteTeamMember(
        name: String,
        gmail: String,
        role: UserRole,
        invitedByName: String,
        existingUserUid: String?,
        phone: String? = null,
        whatsapp: String? = null,
        photoBase64: String? = null
    ): Result<Unit> {
        val emailLower = gmail.trim().lowercase()
        val invitePath = "$AUTHORIZED_EMAILS_COLLECTION/$emailLower"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim()
            require(cleanName.length in 2..100) {
                "El nombre debe tener entre 2 y 100 caracteres."
            }
            require(GMAIL_REGEX.matches(emailLower)) {
                "Ingresa una cuenta de correo Gmail válida (ej. nombre@gmail.com)."
            }
            require(emailLower != SUPER_ADMIN_EMAIL) {
                "No es posible registrar este correo."
            }
            val cleanPhone = phone?.trim()?.takeIf { it.isNotEmpty() }
            val cleanWhatsapp = whatsapp?.trim()?.takeIf { it.isNotEmpty() }
            val cleanPhoto = photoBase64?.trim()?.takeIf { it.isNotEmpty() }
            require(cleanPhone == null || cleanPhone.length in 5..30) {
                "El teléfono debe tener entre 5 y 30 caracteres."
            }
            require(cleanWhatsapp == null || cleanWhatsapp.length in 5..30) {
                "El WhatsApp debe tener entre 5 y 30 caracteres."
            }
            require(cleanPhoto == null || cleanPhoto.length <= MAX_PHOTO_BASE64_LENGTH) {
                "La foto seleccionada supera el tamaño máximo permitido."
            }

            val safeRole = when (role) {
                UserRole.LEADER -> UserRole.LEADER
                UserRole.SEMILLA_LEADER -> UserRole.SEMILLA_LEADER
                UserRole.DOOR_SERVER -> UserRole.DOOR_SERVER
                else -> UserRole.MEMBER
            }
            val cleanAuthor = invitedByName.trim().ifBlank { "Administrador" }.take(100)

            val actorEmail = auth.currentUser?.email?.trim()?.lowercase()
            val isSelf = !actorEmail.isNullOrBlank() && emailLower == actorEmail && actorEmail != SUPER_ADMIN_EMAIL

            val docRef = db.collection(AUTHORIZED_EMAILS_COLLECTION).document(emailLower)
            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                val currentStoredRole = UserRole.fromRaw(existingSnap.getString("role"))
                require(!isSelf || safeRole == currentStoredRole) {
                    "Por seguridad no puedes cambiar tu propio rol."
                }
                val updates = mutableMapOf<String, Any>(
                    "name" to cleanName,
                    "role" to safeRole.value,
                    "active" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanPhone != null) updates["phone"] = cleanPhone
                if (cleanWhatsapp != null) updates["whatsapp"] = cleanWhatsapp
                if (cleanPhoto != null) updates["photoBase64"] = cleanPhoto

                docRef.update(updates).awaitWithTimeout(2500L, OperationType.UPDATE, invitePath)
            } else {
                val payload = mutableMapOf<String, Any?>(
                    "email" to emailLower,
                    "name" to cleanName,
                    "role" to safeRole.value,
                    "active" to true,
                    "phone" to cleanPhone,
                    "whatsapp" to cleanWhatsapp,
                    "photoBase64" to cleanPhoto,
                    "invitedByUid" to uid,
                    "invitedByName" to cleanAuthor,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).awaitWithTimeout(2500L, OperationType.CREATE, invitePath)
            }

            if (!existingUserUid.isNullOrBlank()) {
                val userUpdates = mutableMapOf<String, Any>(
                    "name" to cleanName,
                    "role" to safeRole.value,
                    "active" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanPhone != null) userUpdates["phone"] = cleanPhone
                if (cleanWhatsapp != null) userUpdates["whatsapp"] = cleanWhatsapp
                if (cleanPhoto != null) userUpdates["photoBase64"] = cleanPhoto

                db.collection(USERS_COLLECTION).document(existingUserUid)
                    .update(userUpdates)
                    .awaitWithTimeout(2500L, OperationType.UPDATE, "$USERS_COLLECTION/$existingUserUid")
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, invitePath)
            Result.failure(e)
        }
    }

    /**
     * Actualiza nombre, foto de perfil, teléfono y WhatsApp de un integrante o administrador.
     */
    suspend fun updateTeamMemberProfile(
        emailKey: String,
        name: String,
        phone: String?,
        whatsapp: String?,
        photoBase64: String?,
        existingUserUid: String?,
        isSuperAdminSelf: Boolean = false
    ): Result<Unit> {
        val emailLower = emailKey.trim().lowercase()
        val invitePath = "$AUTHORIZED_EMAILS_COLLECTION/$emailLower"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim()
            require(cleanName.length in 2..100) {
                "El nombre debe tener entre 2 y 100 caracteres."
            }
            val cleanPhone = phone?.trim()?.takeIf { it.isNotEmpty() }
            val cleanWhatsapp = whatsapp?.trim()?.takeIf { it.isNotEmpty() }
            val cleanPhoto = photoBase64?.trim()?.takeIf { it.isNotEmpty() }
            require(cleanPhone == null || cleanPhone.length in 5..30) {
                "El teléfono debe tener entre 5 y 30 caracteres."
            }
            require(cleanWhatsapp == null || cleanWhatsapp.length in 5..30) {
                "El WhatsApp debe tener entre 5 y 30 caracteres."
            }
            require(cleanPhoto == null || cleanPhoto.length <= MAX_PHOTO_BASE64_LENGTH) {
                "La foto seleccionada supera el tamaño máximo permitido."
            }

            val updates = mapOf(
                "name" to cleanName,
                "phone" to (cleanPhone ?: FieldValue.delete()),
                "whatsapp" to (cleanWhatsapp ?: FieldValue.delete()),
                "photoBase64" to (cleanPhoto ?: FieldValue.delete()),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            if (isSuperAdminSelf) {
                val actorEmail = auth.currentUser?.email?.trim()?.lowercase()
                require(actorEmail == SUPER_ADMIN_EMAIL && emailLower == SUPER_ADMIN_EMAIL) {
                    "No es posible modificar este perfil."
                }
                db.collection(USERS_COLLECTION).document(uid)
                    .update(updates)
                    .awaitWithTimeout(2500L, OperationType.UPDATE, "$USERS_COLLECTION/$uid")
            } else {
                require(emailLower != SUPER_ADMIN_EMAIL) {
                    "No es posible modificar este acceso."
                }
                if (!existingUserUid.isNullOrBlank()) {
                    val batch = db.batch()
                    batch.update(db.collection(AUTHORIZED_EMAILS_COLLECTION).document(emailLower), updates)
                    batch.update(db.collection(USERS_COLLECTION).document(existingUserUid), updates)
                    batch.commit().awaitWithTimeout(2500L, OperationType.UPDATE, invitePath)
                } else {
                    db.collection(AUTHORIZED_EMAILS_COLLECTION).document(emailLower)
                        .update(updates)
                        .awaitWithTimeout(2500L, OperationType.UPDATE, invitePath)
                }
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, invitePath)
            Result.failure(e)
        }
    }

    /**
     * Actualiza rol o estado activo de una cuenta Gmail autorizada y su perfil si ya ingresó.
     */
    suspend fun updateAuthorizedAccess(
        invite: AuthorizedEmail,
        newRole: UserRole,
        active: Boolean,
        existingUserUid: String?
    ): Result<Unit> {
        val emailLower = invite.email.trim().lowercase()
        val invitePath = "$AUTHORIZED_EMAILS_COLLECTION/$emailLower"
        return try {
            requireUserId()
            require(emailLower != SUPER_ADMIN_EMAIL) {
                "No es posible modificar este acceso."
            }
            val actorEmail = auth.currentUser?.email?.trim()?.lowercase()
            val safeRole = when (newRole) {
                UserRole.LEADER -> UserRole.LEADER
                UserRole.SEMILLA_LEADER -> UserRole.SEMILLA_LEADER
                UserRole.DOOR_SERVER -> UserRole.DOOR_SERVER
                else -> UserRole.MEMBER
            }
            val isSelf = !actorEmail.isNullOrBlank() && emailLower == actorEmail && actorEmail != SUPER_ADMIN_EMAIL
            require(!isSelf || safeRole == invite.parsedRole) {
                "Por seguridad no puedes cambiar tu propio rol."
            }

            if (!existingUserUid.isNullOrBlank()) {
                val batch = db.batch()
                batch.update(
                    db.collection(AUTHORIZED_EMAILS_COLLECTION).document(emailLower),
                    mapOf(
                        "role" to safeRole.value,
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    db.collection(USERS_COLLECTION).document(existingUserUid),
                    mapOf(
                        "role" to safeRole.value,
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.commit().awaitWithTimeout(2500L, OperationType.UPDATE, invitePath)
            } else {
                db.collection(AUTHORIZED_EMAILS_COLLECTION).document(emailLower)
                    .update(
                        mapOf(
                            "role" to safeRole.value,
                            "active" to active,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    .awaitWithTimeout(2500L, OperationType.UPDATE, invitePath)
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, invitePath)
            Result.failure(e)
        }
    }

    /**
     * Concede o revoca el permiso especial para que un Colaborador pueda registrar en Semilla / Hogar.
     */
    suspend fun updateSemillaRegistrationPermission(
        invite: AuthorizedEmail,
        allowed: Boolean,
        existingUserUid: String?
    ): Result<Unit> {
        val emailLower = invite.email.trim().lowercase()
        val invitePath = "$AUTHORIZED_EMAILS_COLLECTION/$emailLower"
        return try {
            requireUserId()
            require(emailLower != SUPER_ADMIN_EMAIL) {
                "No es posible modificar este acceso."
            }
            val payload = mapOf(
                "canRegisterInSemilla" to allowed,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!existingUserUid.isNullOrBlank()) {
                val batch = db.batch()
                batch.update(db.collection(AUTHORIZED_EMAILS_COLLECTION).document(emailLower), payload)
                batch.update(db.collection(USERS_COLLECTION).document(existingUserUid), payload)
                batch.commit().awaitWithTimeout(2500L, OperationType.UPDATE, invitePath)
            } else {
                db.collection(AUTHORIZED_EMAILS_COLLECTION).document(emailLower)
                    .update(payload)
                    .awaitWithTimeout(2500L, OperationType.UPDATE, invitePath)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, invitePath)
            Result.failure(e)
        }
    }

    /**
     * Concede o revoca el permiso para que un Líder de Semilla o Colaborador edite el Mapa de Sillas - Auditorio.
     */
    suspend fun updateAuditoriumEditPermission(
        invite: AuthorizedEmail,
        allowed: Boolean,
        existingUserUid: String?
    ): Result<Unit> {
        val emailLower = invite.email.trim().lowercase()
        val invitePath = "$AUTHORIZED_EMAILS_COLLECTION/$emailLower"
        return try {
            requireUserId()
            require(emailLower != SUPER_ADMIN_EMAIL) {
                "No es posible modificar este acceso."
            }
            val payload = mapOf(
                "canEditAuditorium" to allowed,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!existingUserUid.isNullOrBlank()) {
                val batch = db.batch()
                batch.update(db.collection(AUTHORIZED_EMAILS_COLLECTION).document(emailLower), payload)
                batch.update(db.collection(USERS_COLLECTION).document(existingUserUid), payload)
                batch.commit().awaitWithTimeout(2500L, OperationType.UPDATE, invitePath)
            } else {
                db.collection(AUTHORIZED_EMAILS_COLLECTION).document(emailLower)
                    .update(payload)
                    .awaitWithTimeout(2500L, OperationType.UPDATE, invitePath)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, invitePath)
            Result.failure(e)
        }
    }

    /**
     * Concede o revoca el permiso para que un Líder de Semilla o Colaborador use el Modo recepción en puerta.
     */
    suspend fun updateDoorModePermission(
        invite: AuthorizedEmail,
        allowed: Boolean,
        existingUserUid: String?
    ): Result<Unit> {
        val emailLower = invite.email.trim().lowercase()
        val invitePath = "$AUTHORIZED_EMAILS_COLLECTION/$emailLower"
        return try {
            requireUserId()
            require(emailLower != SUPER_ADMIN_EMAIL) {
                "No es posible modificar este acceso."
            }
            val payload = mapOf(
                "canAccessDoorMode" to allowed,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!existingUserUid.isNullOrBlank()) {
                val batch = db.batch()
                batch.update(db.collection(AUTHORIZED_EMAILS_COLLECTION).document(emailLower), payload)
                batch.update(db.collection(USERS_COLLECTION).document(existingUserUid), payload)
                batch.commit().awaitWithTimeout(2500L, OperationType.UPDATE, invitePath)
            } else {
                db.collection(AUTHORIZED_EMAILS_COLLECTION).document(emailLower)
                    .update(payload)
                    .awaitWithTimeout(2500L, OperationType.UPDATE, invitePath)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, invitePath)
            Result.failure(e)
        }
    }

    /**
     * Revoca definitivamente el acceso de una cuenta Gmail del equipo.
     */
    suspend fun removeAuthorizedAccess(
        emailKey: String,
        existingUserUid: String?
    ): Result<Unit> {
        val cleanEmail = emailKey.trim().lowercase()
        val invitePath = "$AUTHORIZED_EMAILS_COLLECTION/$cleanEmail"
        return try {
            requireUserId()
            require(cleanEmail != SUPER_ADMIN_EMAIL) {
                "No es posible eliminar este acceso."
            }
            if (!existingUserUid.isNullOrBlank()) {
                val batch = db.batch()
                batch.delete(db.collection(AUTHORIZED_EMAILS_COLLECTION).document(cleanEmail))
                batch.delete(db.collection(USERS_COLLECTION).document(existingUserUid))
                batch.commit().awaitWithTimeout(2500L, OperationType.DELETE, invitePath)
            } else {
                db.collection(AUTHORIZED_EMAILS_COLLECTION).document(cleanEmail)
                    .delete()
                    .awaitWithTimeout(2500L, OperationType.DELETE, invitePath)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, invitePath)
            Result.failure(e)
        }
    }

    suspend fun registerDecision(
        draft: DecisionDraft,
        registeredByName: String
    ): Result<String> {
        var docPath = DECISIONS_COLLECTION
        return try {
            val uid = requireUserId()
            val cleanName = draft.fullName.trim()
            val cleanPhone = draft.phone.trim()
            val cleanEvent = draft.eventOrService.trim()
            require(cleanName.length in 2..120) {
                "El nombre completo debe tener entre 2 y 120 caracteres."
            }
            require(cleanPhone.length in 5..30) {
                "El teléfono debe tener entre 5 y 30 caracteres."
            }
            require(cleanEvent.length in 2..100) {
                "Indica el culto, conferencia o actividad (2 a 100 caracteres)."
            }

            val cleanAuthor = registeredByName.trim().ifBlank { "Integrante" }.take(100)
            val cleanEmail = draft.email?.trim()?.takeIf { it.isNotEmpty() }?.take(160)
            val cleanAddress = draft.address?.trim()?.takeIf { it.isNotEmpty() }?.take(240)
            val cleanAge = draft.ageRange?.trim()?.takeIf { it.isNotEmpty() }?.take(50)
            val cleanPrayer = draft.prayerRequest?.trim()?.takeIf { it.isNotEmpty() }?.take(500)

            val docRef = db.collection(DECISIONS_COLLECTION).document()
            docPath = docRef.path

            val recordedMillis = draft.registeredAtMillis.takeIf { it > 0L } ?: System.currentTimeMillis()
            val cleanSemillaId = draft.semillaId?.trim()?.takeIf { it.isNotEmpty() }
            val cleanSemillaName = draft.semillaName?.trim()?.takeIf { it.isNotEmpty() }?.take(100)
            val linkSemilla = cleanSemillaId != null && cleanSemillaName != null
            val hasValidCoords = linkSemilla &&
                com.example.model.SemillaGeo.isValidCoordinates(draft.semillaLatitude, draft.semillaLongitude)

            val payload = mutableMapOf<String, Any?>(
                "fullName" to cleanName,
                "phone" to cleanPhone,
                "email" to cleanEmail,
                "address" to cleanAddress,
                "ageRange" to cleanAge,
                "decisionType" to draft.decisionType.value,
                "eventOrService" to cleanEvent,
                "prayerRequest" to cleanPrayer,
                "registeredByUid" to uid,
                "registeredByName" to cleanAuthor,
                "assignedToUid" to if (draft.selfAssign) uid else null,
                "assignedToName" to if (draft.selfAssign) cleanAuthor else null,
                "semillaId" to if (linkSemilla) cleanSemillaId else null,
                "semillaName" to if (linkSemilla) cleanSemillaName else null,
                "semillaLatitude" to if (hasValidCoords) draft.semillaLatitude else null,
                "semillaLongitude" to if (hasValidCoords) draft.semillaLongitude else null,
                "followUpStatus" to FollowUpStatus.NEW.value,
                "followUpNotes" to emptyList<Map<String, Any>>(),
                "registeredAtMillis" to recordedMillis,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            if (linkSemilla) {
                val batch = db.batch()
                batch.set(docRef, payload)
                val counterField = if (draft.decisionType == com.example.model.DecisionType.ACCEPTANCE) {
                    "acceptancesCount"
                } else {
                    "reconciliationsCount"
                }
                batch.update(
                    db.collection(SEMILLAS_COLLECTION).document(cleanSemillaId),
                    mapOf(
                        counterField to FieldValue.increment(1L),
                        "totalDecisionsCount" to FieldValue.increment(1L),
                        "lastDecisionAtMillis" to recordedMillis,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.commit().awaitWithTimeout(3000L, OperationType.CREATE, docPath)
            } else {
                docRef.set(payload).awaitWithTimeout(2500L, OperationType.CREATE, docPath)
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateFollowUpStatus(
        decisionId: String,
        newStatus: FollowUpStatus
    ): Result<Unit> {
        val docPath = "$DECISIONS_COLLECTION/$decisionId"
        return try {
            requireUserId()
            require(decisionId.isNotBlank()) { "ID de decisión inválido." }
            db.collection(DECISIONS_COLLECTION).document(decisionId)
                .update(
                    mapOf(
                        "followUpStatus" to newStatus.value,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .awaitWithTimeout(2500L, OperationType.UPDATE, docPath)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addFollowUpNote(
        decision: Decision,
        authorName: String,
        comment: String
    ): Result<Unit> {
        val docPath = "$DECISIONS_COLLECTION/${decision.id}"
        return try {
            val uid = requireUserId()
            require(decision.id.isNotBlank()) { "ID de decisión inválido." }
            val cleanComment = comment.trim()
            require(cleanComment.length in 2..400) {
                "La nota debe tener entre 2 y 400 caracteres."
            }
            require(decision.followUpNotes.size < 30) {
                "Se alcanzó el límite de 30 notas de seguimiento por registro."
            }

            val newNote = FollowUpNote(
                id = UUID.randomUUID().toString().take(12),
                authorUid = uid,
                authorName = authorName.trim().ifBlank { "Integrante" }.take(100),
                comment = cleanComment,
                createdAtMillis = System.currentTimeMillis()
            )
            val updatedNotes = (decision.followUpNotes + newNote).map { it.toMap() }

            db.collection(DECISIONS_COLLECTION).document(decision.id)
                .update(
                    mapOf(
                        "followUpNotes" to updatedNotes,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .awaitWithTimeout(2500L, OperationType.UPDATE, docPath)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun assignDecision(
        decisionId: String,
        assignee: UserProfile?
    ): Result<Unit> {
        val docPath = "$DECISIONS_COLLECTION/$decisionId"
        return try {
            requireUserId()
            require(decisionId.isNotBlank()) { "ID de decisión inválido." }
            val updates = if (assignee != null) {
                mapOf(
                    "assignedToUid" to assignee.id,
                    "assignedToName" to assignee.name.trim().ifBlank { assignee.email }.take(100),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            } else {
                mapOf(
                    "assignedToUid" to FieldValue.delete(),
                    "assignedToName" to FieldValue.delete(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            db.collection(DECISIONS_COLLECTION).document(decisionId)
                .update(updates)
                .awaitWithTimeout(2500L, OperationType.UPDATE, docPath)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateDecisionDetails(
        decisionId: String,
        fullName: String,
        phone: String,
        email: String?,
        address: String?,
        ageRange: String?,
        decisionType: com.example.model.DecisionType,
        eventOrService: String,
        prayerRequest: String?,
        semillaId: String? = null,
        semillaName: String? = null,
        semillaLatitude: Double? = null,
        semillaLongitude: Double? = null,
        previousDecisionType: com.example.model.DecisionType? = null,
        previousSemillaId: String? = null
    ): Result<Unit> {
        val docPath = "$DECISIONS_COLLECTION/$decisionId"
        return try {
            requireUserId()
            require(decisionId.isNotBlank()) { "ID de decisión inválido." }
            val cleanName = fullName.trim()
            val cleanPhone = phone.trim()
            val cleanEvent = eventOrService.trim()
            require(cleanName.length in 2..120) {
                "El nombre completo debe tener entre 2 y 120 caracteres."
            }
            require(cleanPhone.length in 5..30) {
                "El teléfono debe tener entre 5 y 30 caracteres."
            }
            require(cleanEvent.length in 2..100) {
                "Indica el culto, conferencia o actividad (2 a 100 caracteres)."
            }

            val cleanEmail = email?.trim()?.takeIf { it.isNotEmpty() }?.take(160)
            val cleanAddress = address?.trim()?.takeIf { it.isNotEmpty() }?.take(240)
            val cleanAge = ageRange?.trim()?.takeIf { it.isNotEmpty() }?.take(50)
            val cleanPrayer = prayerRequest?.trim()?.takeIf { it.isNotEmpty() }?.take(500)
            val cleanSemillaId = semillaId?.trim()?.takeIf { it.isNotEmpty() }
            val cleanSemillaName = semillaName?.trim()?.takeIf { it.isNotEmpty() }?.take(100)
            val linkSemilla = cleanSemillaId != null && cleanSemillaName != null
            val hasValidCoords = linkSemilla &&
                com.example.model.SemillaGeo.isValidCoordinates(semillaLatitude, semillaLongitude)

            val updates = mutableMapOf<String, Any>(
                "fullName" to cleanName,
                "phone" to cleanPhone,
                "email" to (cleanEmail ?: FieldValue.delete()),
                "address" to (cleanAddress ?: FieldValue.delete()),
                "ageRange" to (cleanAge ?: FieldValue.delete()),
                "decisionType" to decisionType.value,
                "eventOrService" to cleanEvent,
                "prayerRequest" to (cleanPrayer ?: FieldValue.delete()),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            // Solo actualiza vínculo/snapshot histórico cuando cambia de semilla (o se elimina el vínculo).
            // Si permanece en la misma semilla, conserva siempre el nombre y coordenadas originales.
            val semillaLinkChanged = previousSemillaId != (if (linkSemilla) cleanSemillaId else null)
            if (semillaLinkChanged) {
                updates["semillaId"] = if (linkSemilla) cleanSemillaId else FieldValue.delete()
                updates["semillaName"] = if (linkSemilla) cleanSemillaName else FieldValue.delete()
                updates["semillaLatitude"] = if (hasValidCoords) semillaLatitude!! else FieldValue.delete()
                updates["semillaLongitude"] = if (hasValidCoords) semillaLongitude!! else FieldValue.delete()
            }

            val docRef = db.collection(DECISIONS_COLLECTION).document(decisionId)
            val newSemillaId = if (linkSemilla) cleanSemillaId else null
            val countersChanged = previousDecisionType != null &&
                (previousSemillaId != newSemillaId || (newSemillaId != null && previousDecisionType != decisionType))

            if (countersChanged && previousDecisionType != null) {
                val batch = db.batch()
                batch.update(docRef, updates)
                if (previousSemillaId == newSemillaId && newSemillaId != null) {
                    val oldField = if (previousDecisionType == com.example.model.DecisionType.ACCEPTANCE) {
                        "acceptancesCount"
                    } else {
                        "reconciliationsCount"
                    }
                    val newField = if (decisionType == com.example.model.DecisionType.ACCEPTANCE) {
                        "acceptancesCount"
                    } else {
                        "reconciliationsCount"
                    }
                    batch.update(
                        db.collection(SEMILLAS_COLLECTION).document(newSemillaId),
                        mapOf(
                            oldField to FieldValue.increment(-1L),
                            newField to FieldValue.increment(1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    if (!previousSemillaId.isNullOrBlank()) {
                        val oldField = if (previousDecisionType == com.example.model.DecisionType.ACCEPTANCE) {
                            "acceptancesCount"
                        } else {
                            "reconciliationsCount"
                        }
                        batch.update(
                            db.collection(SEMILLAS_COLLECTION).document(previousSemillaId),
                            mapOf(
                                oldField to FieldValue.increment(-1L),
                                "totalDecisionsCount" to FieldValue.increment(-1L),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    if (!newSemillaId.isNullOrBlank()) {
                        val newField = if (decisionType == com.example.model.DecisionType.ACCEPTANCE) {
                            "acceptancesCount"
                        } else {
                            "reconciliationsCount"
                        }
                        batch.update(
                            db.collection(SEMILLAS_COLLECTION).document(newSemillaId),
                            mapOf(
                                newField to FieldValue.increment(1L),
                                "totalDecisionsCount" to FieldValue.increment(1L),
                                "lastDecisionAtMillis" to System.currentTimeMillis(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
                batch.commit().awaitWithTimeout(3000L, OperationType.UPDATE, docPath)
            } else {
                docRef.update(updates).awaitWithTimeout(2500L, OperationType.UPDATE, docPath)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteFollowUpNote(
        decision: Decision,
        noteId: String
    ): Result<Unit> {
        val docPath = "$DECISIONS_COLLECTION/${decision.id}"
        return try {
            requireUserId()
            require(decision.id.isNotBlank()) { "ID de decisión inválido." }
            val updatedNotes = decision.followUpNotes
                .filterNot { it.id == noteId }
                .map { it.toMap() }

            db.collection(DECISIONS_COLLECTION).document(decision.id)
                .update(
                    mapOf(
                        "followUpNotes" to updatedNotes,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .awaitWithTimeout(2500L, OperationType.UPDATE, docPath)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteDecision(
        decisionId: String,
        linkedSemillaId: String? = null,
        decisionType: com.example.model.DecisionType? = null
    ): Result<Unit> {
        val docPath = "$DECISIONS_COLLECTION/$decisionId"
        return try {
            requireUserId()
            require(decisionId.isNotBlank()) { "ID de decisión inválido." }
            val docRef = db.collection(DECISIONS_COLLECTION).document(decisionId)
            if (!linkedSemillaId.isNullOrBlank() && decisionType != null) {
                val field = if (decisionType == com.example.model.DecisionType.ACCEPTANCE) {
                    "acceptancesCount"
                } else {
                    "reconciliationsCount"
                }
                val batch = db.batch()
                batch.delete(docRef)
                batch.update(
                    db.collection(SEMILLAS_COLLECTION).document(linkedSemillaId),
                    mapOf(
                        field to FieldValue.increment(-1L),
                        "totalDecisionsCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.commit().awaitWithTimeout(3000L, OperationType.DELETE, docPath)
            } else {
                docRef.delete().awaitWithTimeout(2500L, OperationType.DELETE, docPath)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Elimina el perfil del usuario actual, su invitación de acceso y su cuenta de Firebase Auth
     * (cumplimiento de política de eliminación de cuenta en Google Play).
     */
    suspend fun deleteOwnAccount(): Result<Unit> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("No hay sesión activa."))
        val emailLower = (user.email ?: "").trim().lowercase()
        if (emailLower == SUPER_ADMIN_EMAIL) {
            return Result.failure(
                IllegalStateException(
                    "La cuenta del Administrador principal no puede eliminarse desde la app para evitar dejar el ministerio sin administración."
                )
            )
        }
        return try {
            db.collection(USERS_COLLECTION).document(user.uid)
                .delete()
                .awaitWithTimeout(4000L, OperationType.DELETE, "$USERS_COLLECTION/${user.uid}")

            if (emailLower.isNotBlank()) {
                runCatching {
                    db.collection(AUTHORIZED_EMAILS_COLLECTION).document(emailLower)
                        .delete()
                        .awaitWithTimeout(4000L, OperationType.DELETE, "$AUTHORIZED_EMAILS_COLLECTION/$emailLower")
                }
            }

            runCatching { user.delete().await() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "$USERS_COLLECTION/${user.uid}")
            Result.failure(e)
        }
    }

    companion object {
        const val USERS_COLLECTION = "users"
        const val DECISIONS_COLLECTION = "decisions"
        const val AUTHORIZED_EMAILS_COLLECTION = "authorized_emails"
        const val SEMILLAS_COLLECTION = "semillas"
        const val SUPER_ADMIN_EMAIL = "wilfredorb@gmail.com"
        const val MAX_PHOTO_BASE64_LENGTH = 100_000
        private val GMAIL_REGEX = Regex("^[a-z0-9._%+\\-]+@gmail\\.com$")
    }

    internal fun createSemillaRepository(): SemillaRepository = SemillaRepository(db, auth)

    internal fun createAnnouncementRepository(): AnnouncementRepository = AnnouncementRepository(db, auth)

    internal fun createAuditoriumRepository(): AuditoriumRepository = AuditoriumRepository(db, auth)
}
