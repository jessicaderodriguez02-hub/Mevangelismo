package com.example.ui.screens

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.EvangelismRepository
import com.example.model.AuthorizedEmail
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.ui.components.EmptyMinistryState
import com.example.ui.theme.DawnAmber
import com.example.ui.theme.DawnAmberContainer
import com.example.ui.theme.DawnAmberContent
import com.example.ui.theme.OliveSage
import com.example.ui.theme.OliveSageContainer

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
    modifier: Modifier = Modifier
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var inviteToDeactivate by remember { mutableStateOf<AuthorizedEmail?>(null) }
    var inviteToDelete by remember { mutableStateOf<AuthorizedEmail?>(null) }

    val registeredUsers = (teamUsersState as? UiState.Success)?.data.orEmpty()
    val usersByEmail = remember(registeredUsers) {
        registeredUsers.associateBy { it.email.trim().lowercase() }
    }

    if (showCreateDialog) {
        CreateTeamMemberDialog(
            isSaving = isSaving,
            onDismiss = { showCreateDialog = false },
            onConfirm = { name, gmail, role ->
                val existingUid = usersByEmail[gmail.trim().lowercase()]?.id
                onInviteMember(name, gmail, role, existingUid) {
                    showCreateDialog = false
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
                            "Si desactivas a ${target.name} (${target.email}), perderá el acceso a Red Evangelismo hasta que vuelvas a activarlo."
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
                    text = "Solo las cuentas Gmail registradas aquí podrán iniciar sesión y capturar datos.",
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
                        // Solo el propio Super Administrador ve su tarjeta; otros roles no saben ni ven su acceso
                        if (isViewerSuperAdmin) {
                            item(key = "super_admin_banner") {
                                SuperAdminCard()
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

                                AuthorizedMemberCard(
                                    invite = invite,
                                    isSuperAdmin = isSuper,
                                    isCurrentUser = isCurrentUser,
                                    isLinkedAccount = linkedUser != null,
                                    isSaving = isSaving,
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
private fun SuperAdminCard() {
    Card(
        colors = CardDefaults.cardColors(containerColor = DawnAmberContainer.copy(alpha = 0.55f)),
        border = BorderStroke(1.dp, DawnAmber),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(16.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = null,
                tint = DawnAmber,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "Super Administrador",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = EvangelismRepository.SUPER_ADMIN_EMAIL,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AuthorizedMemberCard(
    invite: AuthorizedEmail,
    isSuperAdmin: Boolean,
    isCurrentUser: Boolean,
    isLinkedAccount: Boolean,
    isSaving: Boolean,
    onRoleChange: (UserRole) -> Unit,
    onActiveToggle: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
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
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (isCurrentUser) "${invite.name} (Tú)" else invite.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            color = if (isLinkedAccount || isSuperAdmin) OliveSageContainer else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (isLinkedAccount || isSuperAdmin) OliveSage else MaterialTheme.colorScheme.onSurfaceVariant,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = if (isLinkedAccount || isSuperAdmin) "Cuenta vinculada" else "Pendiente de ingreso",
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
                        color = MaterialTheme.colorScheme.onSurfaceVariant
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

@Composable
private fun CreateTeamMemberDialog(
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (name: String, gmail: String, role: UserRole) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var gmail by remember { mutableStateOf("") }
    var selectedRole by remember { mutableStateOf(UserRole.MEMBER) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val gmailRegex = remember { Regex("^[a-z0-9._%+\\-]+@gmail\\.com$") }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = { Text("Crear integrante del equipo") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Autoriza una cuenta @gmail.com para que pueda entrar y registrar decisiones.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        errorMsg = null
                    },
                    label = { Text("Nombre completo *") },
                    placeholder = { Text("Ej. Sofía Mendoza") },
                    leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("invite_name_input")
                )

                OutlinedTextField(
                    value = gmail,
                    onValueChange = {
                        gmail = it
                        errorMsg = null
                    },
                    label = { Text("Cuenta Gmail *") },
                    placeholder = { Text("ejemplo@gmail.com") },
                    leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Done
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("invite_gmail_input")
                )

                Text(
                    text = "Selecciona el rol",
                    style = MaterialTheme.typography.labelLarge
                )

                RoleOptionCard(
                    title = "Colaborador",
                    description = "Registra decisiones y da seguimiento a las propias o asignadas.",
                    selected = selectedRole == UserRole.MEMBER,
                    onClick = { selectedRole = UserRole.MEMBER },
                    modifier = Modifier.testTag("role_option_member")
                )

                RoleOptionCard(
                    title = "Administrador",
                    description = "Acceso total: métricas, asignación de equipo, CSV y crear usuarios.",
                    selected = selectedRole == UserRole.LEADER,
                    onClick = { selectedRole = UserRole.LEADER },
                    modifier = Modifier.testTag("role_option_admin")
                )

                if (errorMsg != null) {
                    Text(
                        text = errorMsg ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = name.trim()
                    val cleanMail = gmail.trim().lowercase()
                    when {
                        cleanName.length < 2 ->
                            errorMsg = "Ingresa el nombre completo (mínimo 2 caracteres)."
                        !gmailRegex.matches(cleanMail) ->
                            errorMsg = "Debe ser una cuenta @gmail.com válida."
                        cleanMail == EvangelismRepository.SUPER_ADMIN_EMAIL ->
                            errorMsg = "No es posible registrar este correo."
                        else -> onConfirm(cleanName, cleanMail, selectedRole)
                    }
                },
                enabled = !isSaving,
                modifier = Modifier.testTag("confirm_create_member_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text("Autorizar acceso")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSaving
            ) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
private fun RoleOptionCard(
    title: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        ),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
