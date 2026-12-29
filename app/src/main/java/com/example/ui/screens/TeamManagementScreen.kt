package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoorFront
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventSeat
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.EvangelismRepository
import com.example.model.AuthorizedEmail
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.ui.components.CreateTeamMemberDialog
import com.example.ui.components.EditTeamContactDialog
import com.example.ui.components.EmptyMinistryState
import com.example.ui.theme.DawnAmber
import com.example.ui.theme.DawnAmberContainer
import com.example.ui.theme.DawnAmberContent
import com.example.ui.theme.OliveSage
import com.example.ui.theme.OliveSageContainer
import com.example.util.MemberAvatar
import com.example.util.WhatsAppHelper

private data class EditContactTarget(
    val email: String,
    val name: String,
    val phone: String?,
    val whatsapp: String?,
    val photoBase64: String?,
    val roleLabel: String,
    val existingUid: String?,
    val isSuperAdminSelf: Boolean
)

@Composable
fun TeamManagementScreen(
    currentRole: UserRole,
    currentUserEmail: String = "",
    authorizedEmailsState: UiState<List<AuthorizedEmail>>,
    teamUsersState: UiState<List<UserProfile>>,
    isSaving: Boolean,
    onInviteMember: (name: String, gmail: String, role: UserRole, existingUid: String?, onDone: () -> Unit) -> Unit,
    onUpdateAccess: (invite: AuthorizedEmail, role: UserRole, active: Boolean, existingUid: String?) -> Unit,
    onRemoveAccess: (invite: AuthorizedEmail, existingUid: String?) -> Unit,
    modifier: Modifier = Modifier,
    currentUserProfile: UserProfile? = null,
    onInviteMemberWithContact: ((
        name: String,
        gmail: String,
        role: UserRole,
        existingUid: String?,
        phone: String?,
        whatsapp: String?,
        photoBase64: String?,
        onDone: () -> Unit
    ) -> Unit)? = null,
    onUpdateMemberProfile: ((
        emailKey: String,
        name: String,
        phone: String?,
        whatsapp: String?,
        photoBase64: String?,
        existingUid: String?,
        isSuperAdminSelf: Boolean,
        onDone: () -> Unit
    ) -> Unit)? = null,
    onUpdateSemillaPermission: ((invite: AuthorizedEmail, allowed: Boolean, existingUid: String?) -> Unit)? = null,
    onUpdateAuditoriumPermission: ((invite: AuthorizedEmail, allowed: Boolean, existingUid: String?) -> Unit)? = null,
    onUpdateDoorModePermission: ((invite: AuthorizedEmail, allowed: Boolean, existingUid: String?) -> Unit)? = null,
    onShowFeedback: (String) -> Unit = {}
) {
    val context = LocalContext.current
    var showCreateDialog by remember { mutableStateOf(false) }
    var inviteToDeactivate by remember { mutableStateOf<AuthorizedEmail?>(null) }
    var inviteToDelete by remember { mutableStateOf<AuthorizedEmail?>(null) }
    var contactToEdit by remember { mutableStateOf<EditContactTarget?>(null) }

    val registeredUsers = (teamUsersState as? UiState.Success)?.data.orEmpty()
    val usersByEmail = remember(registeredUsers) {
        registeredUsers.associateBy { it.email.trim().lowercase() }
    }

    if (showCreateDialog) {
        CreateTeamMemberDialog(
            isSaving = isSaving,
            onDismiss = { showCreateDialog = false },
            onConfirm = { name, gmail, role, phone, whatsapp, photoBase64 ->
                val existingUid = usersByEmail[gmail.trim().lowercase()]?.id
                if (onInviteMemberWithContact != null) {
                    onInviteMemberWithContact(name, gmail, role, existingUid, phone, whatsapp, photoBase64) {
                        showCreateDialog = false
                    }
                } else {
                    onInviteMember(name, gmail, role, existingUid) {
                        showCreateDialog = false
                    }
                }
            }
        )
    }

    contactToEdit?.let { target ->
        EditTeamContactDialog(
            email = target.email,
            initialName = target.name,
            initialPhone = target.phone,
            initialWhatsapp = target.whatsapp,
            initialPhotoBase64 = target.photoBase64,
            roleLabel = target.roleLabel,
            isSaving = isSaving,
            onDismiss = { contactToEdit = null },
            onConfirm = { updatedName, updatedPhone, updatedWhatsapp, updatedPhoto ->
                onUpdateMemberProfile?.invoke(
                    target.email,
                    updatedName,
                    updatedPhone,
                    updatedWhatsapp,
                    updatedPhoto,
                    target.existingUid,
                    target.isSuperAdminSelf
                ) {
                    contactToEdit = null
                }
            }
        )
    }

    inviteToDeactivate?.let { target ->
        val isSelf = currentUserEmail.isNotBlank() &&
            target.email.equals(currentUserEmail.trim(), ignoreCase = true)
        val isTargetAdmin = target.parsedRole.isAdminOrAbove
        AlertDialog(
            onDismissRequest = { if (!isSaving) inviteToDeactivate = null },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = {
                Text(
                    text = when {
                        isSelf -> "¿Desactivar tu cuenta de Administrador?"
                        isTargetAdmin -> "¿Desactivar cuenta de Administrador?"
                        else -> "Desactivar acceso del integrante"
                    }
                )
            },
            text = {
                Text(
                    text = when {
                        isSelf ->
                            "Advertencia: Si desactivas tu propia cuenta de Administrador (${target.email}), perderás el acceso a la aplicación de inmediato y solo otro Administrador podrá reactivarla."
                        isTargetAdmin ->
                            "Advertencia: Si desactivas la cuenta de Administrador de ${target.name} (${target.email}), perderá el acceso a la aplicación de inmediato."
                        else ->
                            "Si desactivas a ${target.name} (${target.email}), perderá el acceso a CAPES JUDA hasta que vuelvas a activarlo."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val existingUid = usersByEmail[target.email.trim().lowercase()]?.id
                        onUpdateAccess(target, target.parsedRole, false, existingUid)
                        inviteToDeactivate = null
                    },
                    enabled = !isSaving,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.testTag("confirm_deactivate_button")
                ) {
                    Text("Sí, desactivar")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { inviteToDeactivate = null },
                    enabled = !isSaving
                ) {
                    Text("Cancelar")
                }
            },
            modifier = Modifier.testTag("confirm_deactivate_dialog")
        )
    }

    inviteToDelete?.let { target ->
        val isSelf = currentUserEmail.isNotBlank() &&
            target.email.equals(currentUserEmail.trim(), ignoreCase = true)
        val isTargetAdmin = target.parsedRole.isAdminOrAbove
        AlertDialog(
            onDismissRequest = { if (!isSaving) inviteToDelete = null },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = {
                Text(
                    text = when {
                        isSelf -> "¿Eliminar tu cuenta de Administrador?"
                        isTargetAdmin -> "¿Eliminar cuenta de Administrador?"
                        else -> "Revocar acceso al equipo"
                    }
                )
            },
            text = {
                Text(
                    text = when {
                        isSelf ->
                            "Advertencia: Si eliminas tu propia cuenta de Administrador (${target.email}), perderás el acceso a la aplicación de inmediato y necesitarás una nueva invitación para volver a entrar."
                        isTargetAdmin ->
                            "Advertencia: Si eliminas la cuenta de Administrador de ${target.name} (${target.email}), perderá el acceso a la aplicación de inmediato."
                        else ->
                            "¿Seguro que deseas eliminar a ${target.name} (${target.email})? Si lo eliminas, perderá el acceso a la aplicación con su cuenta Gmail."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val existingUid = usersByEmail[target.email.trim().lowercase()]?.id
                        onRemoveAccess(target, existingUid)
                        inviteToDelete = null
                    },
                    enabled = !isSaving,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.testTag("confirm_delete_member_button")
                ) {
                    Text("Sí, eliminar")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { inviteToDelete = null },
                    enabled = !isSaving
                ) {
                    Text("Cancelar")
                }
            },
            modifier = Modifier.testTag("confirm_delete_member_dialog")
        )
    }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(
                    text = "Equipo de trabajo",
                    style = MaterialTheme.typography.headlineMedium
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Gestiona accesos Gmail, agrega fotos de perfil y números de teléfono o WhatsApp para comunicarte entre administradores.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = { showCreateDialog = true },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("open_create_member_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PersonAdd,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Agregar integrante por Gmail")
                }
            }

            when (authorizedEmailsState) {
                is UiState.Loading -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        CircularProgressIndicator()
                    }
                }

                is UiState.Error -> {
                    EmptyMinistryState(
                        icon = Icons.Rounded.Group,
                        title = "Error al cargar el equipo",
                        subtitle = authorizedEmailsState.message,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                is UiState.Success -> {
                    val isViewerSuperAdmin = currentRole == UserRole.SUPER_ADMIN
                    val invites = authorizedEmailsState.data.filter {
                        isViewerSuperAdmin || (
                            it.parsedRole != UserRole.SUPER_ADMIN &&
                                !it.email.equals(EvangelismRepository.SUPER_ADMIN_EMAIL, ignoreCase = true)
                            )
                    }
                    LazyColumn(
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 4.dp,
                            bottom = 24.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (isViewerSuperAdmin) {
                            item(key = "super_admin_banner") {
                                SuperAdminCard(
                                    profile = currentUserProfile,
                                    onEditContact = if (onUpdateMemberProfile != null) {
                                        {
                                            contactToEdit = EditContactTarget(
                                                email = EvangelismRepository.SUPER_ADMIN_EMAIL,
                                                name = currentUserProfile?.name?.takeIf { it.isNotBlank() }
                                                    ?: "Super Administrador",
                                                phone = currentUserProfile?.phone,
                                                whatsapp = currentUserProfile?.whatsapp,
                                                photoBase64 = currentUserProfile?.photoBase64,
                                                roleLabel = UserRole.SUPER_ADMIN.labelEs,
                                                existingUid = currentUserProfile?.id,
                                                isSuperAdminSelf = true
                                            )
                                        }
                                    } else null,
                                    onCallClick = { phone -> openPhoneDialer(context, phone, onShowFeedback) },
                                    onWhatsAppClick = { name, number ->
                                        openTeamWhatsApp(context, name, number, onShowFeedback)
                                    }
                                )
                            }
                        }

                        if (invites.isEmpty()) {
                            item {
                                EmptyMinistryState(
                                    icon = Icons.Rounded.Group,
                                    title = "Aún no has agregado colaboradores",
                                    subtitle = "Usa el botón superior para autorizar cuentas @gmail.com como Administrador o Colaborador."
                                )
                            }
                        } else {
                            items(invites, key = { it.email }) { invite ->
                                val emailLower = invite.email.trim().lowercase()
                                val isSuper = emailLower == EvangelismRepository.SUPER_ADMIN_EMAIL
                                val isCurrentUser = currentUserEmail.isNotBlank() &&
                                    emailLower == currentUserEmail.trim().lowercase()
                                val linkedUser = usersByEmail[emailLower]
                                val effectivePhoto = invite.photoBase64?.takeIf { it.isNotBlank() }
                                    ?: linkedUser?.photoBase64?.takeIf { it.isNotBlank() }
                                val effectivePhone = invite.phone?.takeIf { it.isNotBlank() }
                                    ?: linkedUser?.phone?.takeIf { it.isNotBlank() }
                                val effectiveWhatsappRaw = invite.whatsapp?.takeIf { it.isNotBlank() }
                                    ?: linkedUser?.whatsapp?.takeIf { it.isNotBlank() }
                                val effectiveWhatsapp = effectiveWhatsappRaw ?: effectivePhone

                                AuthorizedMemberCard(
                                    invite = invite,
                                    photoBase64 = effectivePhoto,
                                    phone = effectivePhone,
                                    whatsapp = effectiveWhatsapp,
                                    isSuperAdmin = isSuper,
                                    isCurrentUser = isCurrentUser,
                                    isLinkedAccount = linkedUser != null,
                                    isSaving = isSaving,
                                    onEditContact = if (!isSuper && onUpdateMemberProfile != null) {
                                        {
                                            contactToEdit = EditContactTarget(
                                                email = invite.email,
                                                name = invite.name,
                                                phone = effectivePhone,
                                                whatsapp = effectiveWhatsappRaw,
                                                photoBase64 = effectivePhoto,
                                                roleLabel = invite.parsedRole.labelEs,
                                                existingUid = linkedUser?.id,
                                                isSuperAdminSelf = false
                                            )
                                        }
                                    } else null,
                                    onCallClick = effectivePhone?.let { number ->
                                        { openPhoneDialer(context, number, onShowFeedback) }
                                    },
                                    onWhatsAppClick = effectiveWhatsapp?.let { number ->
                                        { openTeamWhatsApp(context, invite.name, number, onShowFeedback) }
                                    },
                                    onRoleChange = { newRole ->
                                        onUpdateAccess(invite, newRole, invite.active, linkedUser?.id)
                                    },
                                    onActiveToggle = { newActive ->
                                        if (newActive) {
                                            onUpdateAccess(invite, invite.parsedRole, true, linkedUser?.id)
                                        } else {
                                            inviteToDeactivate = invite
                                        }
                                    },
                                    onSemillaPermissionToggle = if (onUpdateSemillaPermission != null) {
                                        { allowed ->
                                            onUpdateSemillaPermission(invite, allowed, linkedUser?.id)
                                        }
                                    } else null,
                                    onAuditoriumPermissionToggle = if (onUpdateAuditoriumPermission != null) {
                                        { allowed ->
                                            onUpdateAuditoriumPermission(invite, allowed, linkedUser?.id)
                                        }
                                    } else null,
                                    onDoorModePermissionToggle = if (onUpdateDoorModePermission != null) {
                                        { allowed ->
                                            onUpdateDoorModePermission(invite, allowed, linkedUser?.id)
                                        }
                                    } else null,
                                    onDelete = { inviteToDelete = invite }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SuperAdminCard(
    profile: UserProfile?,
    onEditContact: (() -> Unit)?,
    onCallClick: (String) -> Unit,
    onWhatsAppClick: (String, String) -> Unit
) {
    val displayName = profile?.name?.takeIf { it.isNotBlank() } ?: "Super Administrador"
    val phone = profile?.phone?.takeIf { it.isNotBlank() }
    val whatsapp = profile?.effectiveWhatsApp

    Card(
        colors = CardDefaults.cardColors(containerColor = DawnAmberContainer.copy(alpha = 0.55f)),
        border = BorderStroke(1.dp, DawnAmber),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                MemberAvatar(
                    name = displayName,
                    photoBase64 = profile?.photoBase64,
                    accentColor = DawnAmber,
                    containerColor = DawnAmberContainer,
                    size = 54.dp,
                    showCameraBadge = onEditContact != null,
                    onClick = onEditContact
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = DawnAmber,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Super Administrador",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = EvangelismRepository.SUPER_ADMIN_EMAIL,
                        style = MaterialTheme.typography.bodySmall,
                        color = DawnAmberContent
                    )
                }
                if (onEditContact != null) {
                    IconButton(
                        onClick = onEditContact,
                        modifier = Modifier.testTag("edit_super_admin_contact_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Editar foto y contacto",
                            tint = DawnAmber
                        )
                    }
                }
            }

            if (phone != null || whatsapp != null) {
                MemberContactActionBar(
                    email = EvangelismRepository.SUPER_ADMIN_EMAIL,
                    phone = phone,
                    whatsapp = whatsapp,
                    onCallClick = phone?.let { p -> { onCallClick(p) } },
                    onWhatsAppClick = whatsapp?.let { w -> { onWhatsAppClick(displayName, w) } },
                    onEditClick = null
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AuthorizedMemberCard(
    invite: AuthorizedEmail,
    photoBase64: String?,
    phone: String?,
    whatsapp: String?,
    isSuperAdmin: Boolean,
    isCurrentUser: Boolean,
    isLinkedAccount: Boolean,
    isSaving: Boolean,
    onEditContact: (() -> Unit)?,
    onCallClick: (() -> Unit)?,
    onWhatsAppClick: (() -> Unit)?,
    onRoleChange: (UserRole) -> Unit,
    onActiveToggle: (Boolean) -> Unit,
    onSemillaPermissionToggle: ((Boolean) -> Unit)? = null,
    onAuditoriumPermissionToggle: ((Boolean) -> Unit)? = null,
    onDoorModePermissionToggle: ((Boolean) -> Unit)? = null,
    onDelete: () -> Unit
) {
    val isLeaderRole = invite.parsedRole.isAdminOrAbove
    val isSemillaLeaderRole = invite.parsedRole.isSemillaLeader
    val isDoorServerRole = invite.parsedRole.isDoorServer
    val avatarAccent = when {
        isLeaderRole -> DawnAmber
        isSemillaLeaderRole -> OliveSage
        isDoorServerRole -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.primary
    }
    val avatarContainer = when {
        isLeaderRole -> DawnAmberContainer
        isSemillaLeaderRole -> OliveSageContainer
        isDoorServerRole -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.primaryContainer
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isSuperAdmin) {
                DawnAmberContainer.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = if (isSuperAdmin) BorderStroke(1.dp, DawnAmber) else null,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("authorized_member_card_${invite.email}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                MemberAvatar(
                    name = invite.name,
                    photoBase64 = photoBase64,
                    accentColor = avatarAccent,
                    containerColor = avatarContainer,
                    size = 54.dp,
                    showCameraBadge = onEditContact != null,
                    onClick = onEditContact,
                    modifier = Modifier.testTag("member_avatar_${invite.email}")
                )

                Column(modifier = Modifier.weight(1f)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (isCurrentUser) "${invite.name} (Tú)" else invite.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            color = if (isLinkedAccount || isSuperAdmin) OliveSageContainer else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (isLinkedAccount || isSuperAdmin) OliveSage else MaterialTheme.colorScheme.onSurfaceVariant,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = if (isLinkedAccount || isSuperAdmin) "Vinculada" else "Pendiente",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = invite.email,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!isSuperAdmin) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(
                            checked = invite.active,
                            enabled = !isSaving,
                            onCheckedChange = onActiveToggle,
                            modifier = Modifier.testTag("toggle_member_active_${invite.email}")
                        )
                        IconButton(
                            onClick = onDelete,
                            enabled = !isSaving,
                            modifier = Modifier.testTag("delete_member_${invite.email}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Revocar acceso",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Verified,
                        contentDescription = "Super Administrador",
                        tint = DawnAmber
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            MemberContactActionBar(
                email = invite.email,
                phone = phone,
                whatsapp = whatsapp,
                onCallClick = onCallClick,
                onWhatsAppClick = onWhatsAppClick,
                onEditClick = onEditContact
            )

            Spacer(modifier = Modifier.height(10.dp))

            if (isSuperAdmin) {
                Surface(
                    color = DawnAmberContainer,
                    contentColor = DawnAmberContent,
                    shape = RoundedCornerShape(50)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Super Administrador (Acceso permanente)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = invite.parsedRole == UserRole.MEMBER,
                        enabled = !isSaving && !isCurrentUser,
                        onClick = {
                            if (!isCurrentUser && invite.parsedRole != UserRole.MEMBER) {
                                onRoleChange(UserRole.MEMBER)
                            }
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.Badge, contentDescription = null)
                        },
                        label = { Text("Colaborador") },
                        modifier = Modifier.testTag("role_chip_member_${invite.email}")
                    )
                    FilterChip(
                        selected = invite.parsedRole == UserRole.SEMILLA_LEADER,
                        enabled = !isSaving && !isCurrentUser,
                        onClick = {
                            if (!isCurrentUser && invite.parsedRole != UserRole.SEMILLA_LEADER) {
                                onRoleChange(UserRole.SEMILLA_LEADER)
                            }
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.Home, contentDescription = null)
                        },
                        label = { Text("Líder de Semilla") },
                        modifier = Modifier.testTag("role_chip_semilla_leader_${invite.email}")
                    )
                    FilterChip(
                        selected = invite.parsedRole == UserRole.DOOR_SERVER,
                        enabled = !isSaving && !isCurrentUser,
                        onClick = {
                            if (!isCurrentUser && invite.parsedRole != UserRole.DOOR_SERVER) {
                                onRoleChange(UserRole.DOOR_SERVER)
                            }
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.DoorFront, contentDescription = null)
                        },
                        label = { Text("Servidor en puerta") },
                        modifier = Modifier.testTag("role_chip_door_server_${invite.email}")
                    )
                    FilterChip(
                        selected = invite.parsedRole == UserRole.LEADER,
                        enabled = !isSaving && !isCurrentUser,
                        onClick = {
                            if (!isCurrentUser && invite.parsedRole != UserRole.LEADER) {
                                onRoleChange(UserRole.LEADER)
                            }
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null)
                        },
                        label = { Text("Administrador") },
                        modifier = Modifier.testTag("role_chip_leader_${invite.email}")
                    )
                }
                if (invite.parsedRole == UserRole.MEMBER && onSemillaPermissionToggle != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Home,
                                contentDescription = null,
                                tint = if (invite.canRegisterInSemilla) OliveSage else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Permiso para Semilla / Hogar",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Permite registrar nuevos creyentes en Semilla / Hogar",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = invite.canRegisterInSemilla,
                                enabled = !isSaving,
                                onCheckedChange = onSemillaPermissionToggle,
                                modifier = Modifier.testTag("toggle_semilla_permission_${invite.email}")
                            )
                        }
                    }
                }
                if (!invite.parsedRole.isAdminOrAbove && onAuditoriumPermissionToggle != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EventSeat,
                                contentDescription = null,
                                tint = if (invite.canEditAuditorium) OliveSage else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Permiso para editar Auditorio",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Permite marcar, asignar o reiniciar sillas en el Mapa",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = invite.canEditAuditorium,
                                enabled = !isSaving,
                                onCheckedChange = onAuditoriumPermissionToggle,
                                modifier = Modifier.testTag("toggle_auditorium_permission_${invite.email}")
                            )
                        }
                    }
                }
                if (!invite.parsedRole.isAdminOrAbove && !invite.parsedRole.isDoorServer && onDoorModePermissionToggle != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DoorFront,
                                contentDescription = null,
                                tint = if (invite.canAccessDoorMode) OliveSage else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Modo recepción en puerta",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Habilita el Modo recepción para anotar llegadas y familias",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = invite.canAccessDoorMode,
                                enabled = !isSaving,
                                onCheckedChange = onDoorModePermissionToggle,
                                modifier = Modifier.testTag("toggle_door_mode_permission_${invite.email}")
                            )
                        }
                    }
                }
                if (invite.parsedRole.isDoorServer) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DoorFront,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Inicia en Modo recepción para registrar amigos y visitas. Activa el permiso superior si también puede modificar sillas.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                }
                if (isCurrentUser) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Por seguridad no puedes cambiar tu propio rol.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MemberContactActionBar(
    email: String,
    phone: String?,
    whatsapp: String?,
    onCallClick: (() -> Unit)?,
    onWhatsAppClick: (() -> Unit)?,
    onEditClick: (() -> Unit)?
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (phone != null || whatsapp != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Phone,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp)
                )
                val infoText = buildString {
                    if (phone != null) append("Tel: $phone")
                    if (whatsapp != null && whatsapp != phone) {
                        if (isNotEmpty()) append(" · ")
                        append("WhatsApp: $whatsapp")
                    } else if (phone == null && whatsapp != null) {
                        append("WhatsApp: $whatsapp")
                    }
                }
                Text(
                    text = infoText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (onCallClick != null) {
                OutlinedButton(
                    onClick = onCallClick,
                    shape = MaterialTheme.shapes.small,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("call_member_$email")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Call,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Llamar")
                }
            }

            if (onWhatsAppClick != null) {
                FilledTonalButton(
                    onClick = onWhatsAppClick,
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = OliveSageContainer,
                        contentColor = OliveSage
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("whatsapp_member_$email")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Chat,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("WhatsApp")
                }
            }

            if (onEditClick != null) {
                OutlinedButton(
                    onClick = onEditClick,
                    shape = MaterialTheme.shapes.small,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("edit_member_contact_$email")
                ) {
                    Icon(
                        imageVector = if (phone == null && whatsapp == null) {
                            Icons.Rounded.AddAPhoto
                        } else {
                            Icons.Rounded.Edit
                        },
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        if (phone == null && whatsapp == null) "Foto y contacto" else "Editar"
                    )
                }
            }
        }
    }
}

private fun openPhoneDialer(
    context: Context,
    rawPhone: String,
    onShowFeedback: (String) -> Unit
) {
    val cleanTel = rawPhone.trim().filter { it.isDigit() || it == '+' }
    if (cleanTel.length < 5) {
        onShowFeedback("El número de teléfono no es válido para llamar.")
        return
    }
    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleanTel")).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        onShowFeedback("No se encontró una aplicación de teléfono disponible.")
    }
}

private fun openTeamWhatsApp(
    context: Context,
    memberName: String,
    rawNumber: String,
    onShowFeedback: (String) -> Unit
) {
    val firstName = memberName.trim().substringBefore(" ").ifBlank { "equipo" }
    WhatsAppHelper.openWhatsAppChat(
        context = context,
        rawPhone = rawNumber,
        message = "¡Hola $firstName! Te escribo desde CAPES JUDA."
    ).onFailure { err ->
        onShowFeedback(err.localizedMessage ?: "No se pudo abrir WhatsApp.")
    }
}
