package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.ui.theme.DawnAmber
import com.example.ui.theme.DawnAmberContainer
import com.example.util.MemberAvatar

/**
 * Diálogo para que cualquier integrante (Colaborador, Líder de Semilla, Administrador o
 * Super Administrador) pueda ver y editar su propio perfil: foto, nombre, teléfono y WhatsApp.
 */
@Composable
fun MyProfileDialog(
    profile: UserProfile,
    ledSemillaNames: List<String> = emptyList(),
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onUpdateProfile: (
        name: String,
        phone: String?,
        whatsapp: String?,
        photoBase64: String?,
        onSuccess: () -> Unit
    ) -> Unit
) {
    var isEditing by remember { mutableStateOf(false) }
    val role = profile.parsedRole
    val accentColor = when (role) {
        UserRole.SUPER_ADMIN -> DawnAmber
        else -> MaterialTheme.colorScheme.primary
    }
    val containerColor = when (role) {
        UserRole.SUPER_ADMIN -> DawnAmberContainer
        else -> MaterialTheme.colorScheme.primaryContainer
    }

    if (isEditing) {
        EditTeamContactDialog(
            email = profile.email,
            initialName = profile.name,
            initialPhone = profile.phone,
            initialWhatsapp = profile.whatsapp,
            initialPhotoBase64 = profile.photoBase64,
            roleLabel = role.labelEs,
            isSaving = isSaving,
            onDismiss = { if (!isSaving) isEditing = false },
            onConfirm = { newName, newPhone, newWhatsapp, newPhoto ->
                onUpdateProfile(newName, newPhone, newWhatsapp, newPhoto) {
                    isEditing = false
                }
            }
        )
        return
    }

    val cleanPhone = profile.phone?.trim()?.takeIf { it.isNotEmpty() }
    val cleanWhatsapp = profile.whatsapp?.trim()?.takeIf { it.isNotEmpty() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Mi perfil") },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                MemberAvatar(
                    name = profile.name.ifBlank { role.labelEs },
                    photoBase64 = profile.photoBase64,
                    accentColor = accentColor,
                    containerColor = containerColor,
                    size = 76.dp,
                    showCameraBadge = true,
                    onClick = { isEditing = true },
                    modifier = Modifier.testTag("my_profile_avatar_edit_button")
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = profile.name.ifBlank { "Sin nombre" },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Surface(
                        color = containerColor.copy(alpha = 0.85f),
                        contentColor = accentColor,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = role.labelEs,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        ProfileInfoRow(
                            icon = Icons.Rounded.Email,
                            label = "Correo Gmail",
                            value = profile.email.ifBlank { "No disponible" }
                        )
                        ProfileInfoRow(
                            icon = Icons.Rounded.Phone,
                            label = "Teléfono",
                            value = cleanPhone ?: "No registrado"
                        )
                        ProfileInfoRow(
                            icon = Icons.AutoMirrored.Rounded.Chat,
                            label = "WhatsApp",
                            value = cleanWhatsapp ?: cleanPhone?.let { "$it (igual al teléfono)" } ?: "No registrado"
                        )
                        if (ledSemillaNames.isNotEmpty()) {
                            ProfileInfoRow(
                                icon = Icons.Rounded.LocationOn,
                                label = if (ledSemillaNames.size == 1) "Semilla a cargo" else "Semillas a cargo",
                                value = ledSemillaNames.joinToString(", ")
                            )
                        }
                    }
                }

                Text(
                    text = "Puedes modificar tu nombre, foto, teléfono y WhatsApp. El correo y rol son administrados por liderazgo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { isEditing = true },
                modifier = Modifier.testTag("edit_my_profile_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Editar perfil")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cerrar")
            }
        },
        modifier = Modifier.testTag("my_profile_dialog")
    )
}

@Composable
private fun ProfileInfoRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
            contentColor = MaterialTheme.colorScheme.primary,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.size(34.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
