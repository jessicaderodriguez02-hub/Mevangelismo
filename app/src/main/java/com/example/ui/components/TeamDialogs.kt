package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.EvangelismRepository
import com.example.model.UserRole
import com.example.util.MemberAvatar
import com.example.util.ProfilePhotoHelper
import kotlinx.coroutines.launch

@Composable
fun CreateTeamMemberDialog(
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (
        name: String,
        gmail: String,
        role: UserRole,
        phone: String?,
        whatsapp: String?,
        photoBase64: String?
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var name by remember { mutableStateOf("") }
    var gmail by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var whatsapp by remember { mutableStateOf("") }
    var photoBase64 by remember { mutableStateOf<String?>(null) }
    var isProcessingPhoto by remember { mutableStateOf(false) }
    var selectedRole by remember { mutableStateOf(UserRole.MEMBER) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val gmailRegex = remember { Regex("^[a-z0-9._%+\\-]+@gmail\\.com$") }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isProcessingPhoto = true
                errorMsg = null
                ProfilePhotoHelper.encodeUriToThumbnailBase64(context, uri)
                    .onSuccess { photoBase64 = it }
                    .onFailure { err ->
                        errorMsg = err.localizedMessage ?: "No se pudo cargar la foto."
                    }
                isProcessingPhoto = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isSaving && !isProcessingPhoto) onDismiss() },
        title = { Text("Crear integrante del equipo") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Autoriza una cuenta @gmail.com y opcionalmente agrega foto, teléfono y WhatsApp para comunicación del equipo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                PhotoPickerRow(
                    name = name.ifBlank { "Integrante" },
                    photoBase64 = photoBase64,
                    isProcessingPhoto = isProcessingPhoto,
                    onPickPhoto = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onRemovePhoto = { photoBase64 = null },
                    pickButtonTag = "invite_pick_photo_button"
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
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("invite_gmail_input")
                )

                OutlinedTextField(
                    value = phone,
                    onValueChange = {
                        phone = it
                        errorMsg = null
                    },
                    label = { Text("Teléfono (opcional)") },
                    placeholder = { Text("Ej. +52 55 1234 5678") },
                    leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Phone,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("invite_phone_input")
                )

                OutlinedTextField(
                    value = whatsapp,
                    onValueChange = {
                        whatsapp = it
                        errorMsg = null
                    },
                    label = { Text("WhatsApp (opcional)") },
                    placeholder = { Text("Si es distinto al teléfono") },
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Phone,
                        imeAction = ImeAction.Done
                    ),
                    trailingIcon = {
                        if (phone.isNotBlank() && whatsapp != phone) {
                            TextButton(
                                onClick = {
                                    whatsapp = phone
                                    errorMsg = null
                                }
                            ) {
                                Text("Igual")
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("invite_whatsapp_input")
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
                    title = "Líder de Semilla",
                    description = "Ve informes de crecimiento de su semilla; edita y elimina solo los registros que él agregó.",
                    selected = selectedRole == UserRole.SEMILLA_LEADER,
                    onClick = { selectedRole = UserRole.SEMILLA_LEADER },
                    modifier = Modifier.testTag("role_option_semilla_leader")
                )

                RoleOptionCard(
                    title = "Servidor en puerta",
                    description = "Abre directamente en Modo recepción para anotar amigos o visitas al llegar y asignar sillas.",
                    selected = selectedRole == UserRole.DOOR_SERVER,
                    onClick = { selectedRole = UserRole.DOOR_SERVER },
                    modifier = Modifier.testTag("role_option_door_server")
                )

                RoleOptionCard(
                    title = "Administrador",
                    description = "Acceso total: métricas, semillas, asignación de equipo, CSV y crear usuarios.",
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
                    val cleanPhone = phone.trim().takeIf { it.isNotEmpty() }
                    val cleanWhatsapp = whatsapp.trim().takeIf { it.isNotEmpty() }
                    when {
                        cleanName.length < 2 ->
                            errorMsg = "Ingresa el nombre completo (mínimo 2 caracteres)."
                        !gmailRegex.matches(cleanMail) ->
                            errorMsg = "Debe ser una cuenta @gmail.com válida."
                        cleanMail == EvangelismRepository.SUPER_ADMIN_EMAIL ->
                            errorMsg = "No es posible registrar este correo."
                        cleanPhone != null && cleanPhone.length !in 5..30 ->
                            errorMsg = "El teléfono debe tener entre 5 y 30 caracteres."
                        cleanWhatsapp != null && cleanWhatsapp.length !in 5..30 ->
                            errorMsg = "El WhatsApp debe tener entre 5 y 30 caracteres."
                        else -> onConfirm(cleanName, cleanMail, selectedRole, cleanPhone, cleanWhatsapp, photoBase64)
                    }
                },
                enabled = !isSaving && !isProcessingPhoto,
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
                enabled = !isSaving && !isProcessingPhoto
            ) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
fun EditTeamContactDialog(
    email: String,
    initialName: String,
    initialPhone: String?,
    initialWhatsapp: String?,
    initialPhotoBase64: String?,
    roleLabel: String,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (name: String, phone: String?, whatsapp: String?, photoBase64: String?) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var name by remember(initialName) { mutableStateOf(initialName) }
    var phone by remember(initialPhone) { mutableStateOf(initialPhone.orEmpty()) }
    var whatsapp by remember(initialWhatsapp) { mutableStateOf(initialWhatsapp.orEmpty()) }
    var photoBase64 by remember(initialPhotoBase64) { mutableStateOf(initialPhotoBase64) }
    var isProcessingPhoto by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isProcessingPhoto = true
                errorMsg = null
                ProfilePhotoHelper.encodeUriToThumbnailBase64(context, uri)
                    .onSuccess { photoBase64 = it }
                    .onFailure { err ->
                        errorMsg = err.localizedMessage ?: "No se pudo procesar la foto."
                    }
                isProcessingPhoto = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isSaving && !isProcessingPhoto) onDismiss() },
        title = { Text("Foto y contacto") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "$roleLabel · $email",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                PhotoPickerRow(
                    name = name.ifBlank { initialName },
                    photoBase64 = photoBase64,
                    isProcessingPhoto = isProcessingPhoto,
                    onPickPhoto = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onRemovePhoto = { photoBase64 = null },
                    pickButtonTag = "edit_member_pick_photo_button"
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        errorMsg = null
                    },
                    label = { Text("Nombre completo *") },
                    leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_member_name_input")
                )

                OutlinedTextField(
                    value = phone,
                    onValueChange = {
                        phone = it
                        errorMsg = null
                    },
                    label = { Text("Número de teléfono") },
                    placeholder = { Text("Ej. +52 55 1234 5678") },
                    leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Phone,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_member_phone_input")
                )

                OutlinedTextField(
                    value = whatsapp,
                    onValueChange = {
                        whatsapp = it
                        errorMsg = null
                    },
                    label = { Text("Número de WhatsApp") },
                    placeholder = { Text("Ej. +52 55 1234 5678") },
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Phone,
                        imeAction = ImeAction.Done
                    ),
                    trailingIcon = {
                        if (phone.isNotBlank() && whatsapp != phone) {
                            TextButton(
                                onClick = {
                                    whatsapp = phone
                                    errorMsg = null
                                },
                                modifier = Modifier.testTag("copy_phone_to_whatsapp_button")
                            ) {
                                Text("Igual")
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_member_whatsapp_input")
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
                    val cleanPhone = phone.trim().takeIf { it.isNotEmpty() }
                    val cleanWhatsapp = whatsapp.trim().takeIf { it.isNotEmpty() }
                    when {
                        cleanName.length !in 2..100 ->
                            errorMsg = "El nombre debe tener entre 2 y 100 caracteres."
                        cleanPhone != null && cleanPhone.length !in 5..30 ->
                            errorMsg = "El teléfono debe tener entre 5 y 30 caracteres."
                        cleanWhatsapp != null && cleanWhatsapp.length !in 5..30 ->
                            errorMsg = "El WhatsApp debe tener entre 5 y 30 caracteres."
                        else -> onConfirm(cleanName, cleanPhone, cleanWhatsapp, photoBase64)
                    }
                },
                enabled = !isSaving && !isProcessingPhoto,
                modifier = Modifier.testTag("confirm_edit_member_contact_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSaving && !isProcessingPhoto
            ) {
                Text("Cancelar")
            }
        },
        modifier = Modifier.testTag("edit_member_contact_dialog")
    )
}

@Composable
private fun PhotoPickerRow(
    name: String,
    photoBase64: String?,
    isProcessingPhoto: Boolean,
    onPickPhoto: () -> Unit,
    onRemovePhoto: () -> Unit,
    pickButtonTag: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        MemberAvatar(
            name = name,
            photoBase64 = photoBase64,
            accentColor = MaterialTheme.colorScheme.primary,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            size = 64.dp,
            showCameraBadge = true,
            onClick = if (isProcessingPhoto) null else onPickPhoto
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.weight(1f)
        ) {
            OutlinedButton(
                onClick = onPickPhoto,
                enabled = !isProcessingPhoto,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag(pickButtonTag)
            ) {
                if (isProcessingPhoto) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Procesando...")
                } else {
                    Icon(
                        imageVector = Icons.Rounded.PhotoCamera,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (photoBase64 == null) "Agregar foto" else "Cambiar foto")
                }
            }
            if (photoBase64 != null && !isProcessingPhoto) {
                TextButton(
                    onClick = onRemovePhoto,
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Quitar foto",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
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
