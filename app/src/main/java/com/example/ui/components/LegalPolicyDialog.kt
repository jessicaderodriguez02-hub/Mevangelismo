package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

enum class LegalDocumentTab(val label: String) {
    TERMS("Términos"),
    PRIVACY("Privacidad"),
    DELETION("Datos")
}

@Composable
fun LegalPolicyDialog(
    initialTab: LegalDocumentTab = LegalDocumentTab.TERMS,
    canDeleteAccountInApp: Boolean = false,
    isSuperAdmin: Boolean = false,
    isSaving: Boolean = false,
    onDeleteMyAccount: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    var selectedTab by remember(initialTab) { mutableStateOf(initialTab) }
    var showConfirmDeleteAccount by remember { mutableStateOf(false) }

    if (showConfirmDeleteAccount) {
        AlertDialog(
            onDismissRequest = { if (!isSaving) showConfirmDeleteAccount = false },
            title = { Text("Eliminar mi cuenta de acceso") },
            text = {
                Text(
                    "Se eliminará tu perfil y se revocará tu acceso de la aplicación Red Evangelismo. " +
                        "Las fichas ministeriales que hayas registrado permanecerán bajo resguardo del Administrador del ministerio. ¿Deseas continuar?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmDeleteAccount = false
                        onDeleteMyAccount?.invoke()
                    },
                    enabled = !isSaving,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.testTag("confirm_delete_own_account_button")
                ) {
                    Text("Sí, eliminar mi cuenta")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showConfirmDeleteAccount = false },
                    enabled = !isSaving
                ) {
                    Text("Cancelar")
                }
            }
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .widthIn(max = 580.dp)
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .testTag("legal_policy_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Encabezado
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = when (selectedTab) {
                                LegalDocumentTab.TERMS -> Icons.Rounded.Description
                                LegalDocumentTab.PRIVACY -> Icons.Rounded.PrivacyTip
                                LegalDocumentTab.DELETION -> Icons.Rounded.VerifiedUser
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = when (selectedTab) {
                                    LegalDocumentTab.TERMS -> "Términos y Condiciones"
                                    LegalDocumentTab.PRIVACY -> "Política de Privacidad y Uso"
                                    LegalDocumentTab.DELETION -> "Gestión y Eliminación de Datos"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Red Evangelismo · Última actualización: dic. 2026",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("legal_dialog_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cerrar"
                        )
                    }
                }

                // Selector de pestaña
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp)
                ) {
                    LegalDocumentTab.entries.forEach { tab ->
                        FilterChip(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            label = { Text(tab.label) },
                            modifier = Modifier.testTag("legal_tab_${tab.name.lowercase()}")
                        )
                    }
                }

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                    modifier = Modifier.padding(top = 6.dp)
                )

                // Contenido desplazable
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                ) {
                    when (selectedTab) {
                        LegalDocumentTab.TERMS -> {
                            LegalSectionCard(
                                title = "1. Objeto de la aplicación",
                                body = "Red Evangelismo es una herramienta pastoral sin fines de lucro diseñada para registrar decisiones de fe y coordinar el seguimiento espiritual de nuevos convertidos en actividades, cultos y campañas evangelísticas."
                            )
                            LegalSectionCard(
                                title = "2. Acceso exclusivo y cuentas autorizadas",
                                body = "El acceso mediante Google Sign-In está restringido exclusivamente a integrantes previamente autorizados por el Administrador del ministerio (roles Administrador y Colaborador). Queda prohibido ceder el acceso a terceros o intentar vulnerar los controles de seguridad."
                            )
                            LegalSectionCard(
                                title = "3. Consentimiento previo al registro",
                                body = "Al capturar los datos de una persona (nombre, teléfono, correo, dirección, edad aproximada o petición de oración), el integrante declara haberle informado claramente que sus datos se usarán únicamente para brindarle seguimiento y oración pastoral, contando con su consentimiento voluntario."
                            )
                            LegalSectionCard(
                                title = "4. Uso permitido, ética y prohibiciones",
                                body = "Queda estrictamente prohibido:\n• Divulgar, copiar o compartir información de las fichas fuera del equipo pastoral autorizado.\n• Utilizar teléfonos, correos o direcciones para fines comerciales, publicidad, proselitismo ajeno al ministerio o acoso.\n• Registrar información falsa o difamatoria.\nEl Administrador podrá revocar de inmediato el acceso de cualquier integrante que incumpla estas normas."
                            )
                            LegalSectionCard(
                                title = "5. Sincronización y disponibilidad",
                                body = "La aplicación permite capturar registros sin señal guardándolos de forma segura en el dispositivo hasta sincronizar con la nube. El ministerio realiza esfuerzos razonables de disponibilidad y respaldo, sin que esto constituya garantía comercial ininterrumpida."
                            )
                        }

                        LegalDocumentTab.PRIVACY -> {
                            LegalSectionCard(
                                title = "1. Responsable y finalidad de los datos",
                                body = "Los datos ingresados en Red Evangelismo son administrados exclusivamente por el equipo del Ministerio de Evangelismo con fines pastorales, de oración y discipulado cristiano. No utilizamos publicidad ni vendemos información."
                            )
                            LegalSectionCard(
                                title = "2. Datos que se recopilan",
                                body = "• De integrantes del equipo: nombre, correo Gmail autorizado, rol asignado e identificador de acceso (autenticación vía Google).\n• De personas que toman una decisión de fe: nombre completo, teléfono o WhatsApp, correo electrónico (opcional), dirección (opcional), rango de edad (opcional), culto o actividad, fecha/hora de registro, petición de oración y bitácora de seguimiento."
                            )
                            LegalSectionCard(
                                title = "3. Almacenamiento y seguridad",
                                body = "La información viaja cifrada mediante HTTPS/TLS hacia Google Cloud Firestore con reglas estrictas basadas en lista blanca Gmail y control de roles. Los colaboradores solo visualizan las fichas que registraron o que tienen asignadas."
                            )
                            LegalSectionCard(
                                title = "4. Permisos del dispositivo",
                                body = "Red Evangelismo solicita únicamente permisos estándar de red (Internet y estado de conexión) para autenticar y sincronizar registros. No accedemos a cámara, micrófono, ubicación en segundo plano, contactos ni archivos personales. Al pulsar 'Llamar', se abre la aplicación de llamadas nativa del teléfono por acción directa del usuario."
                            )
                            LegalSectionCard(
                                title = "5. Terceros y retención",
                                body = "No compartimos ni transferimos datos con anunciantes, intermediarios ni herramientas de rastreo comercial. Los datos se conservan únicamente mientras sean necesarios para el seguimiento pastoral o hasta que se solicite su eliminación."
                            )
                        }

                        LegalDocumentTab.DELETION -> {
                            LegalSectionCard(
                                title = "Eliminación de fichas de nuevos convertidos",
                                body = "Cualquier persona registrada puede solicitar la modificación o eliminación definitiva de su ficha comunicándose con el equipo pastoral. Los Administradores pueden editar campos o eliminar una ficha completa en un toque desde el detalle del registro."
                            )
                            LegalSectionCard(
                                title = "Eliminación de cuenta de integrante",
                                body = if (isSuperAdmin) {
                                    "Los colaboradores y administradores pueden eliminar su propio perfil y acceso desde esta sección, o solicitar la revocación al Administrador. La cuenta de administración principal requiere transferir o contactar soporte del proyecto para evitar dejar el equipo sin administración."
                                } else {
                                    "Puedes eliminar tu perfil y revocar tu acceso a Red Evangelismo en cualquier momento desde el botón inferior o solicitándolo al Administrador del ministerio."
                                }
                            )

                            if (canDeleteAccountInApp && !isSuperAdmin && onDeleteMyAccount != null) {
                                OutlinedButton(
                                    onClick = { showConfirmDeleteAccount = true },
                                    enabled = !isSaving,
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.error
                                    ),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("delete_own_account_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteForever,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Eliminar mi cuenta y perfil de acceso")
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                ) {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("legal_dialog_accept_button")
                    ) {
                        Text("Entendido")
                    }
                }
            }
        }
    }
}

@Composable
private fun LegalSectionCard(
    title: String,
    body: String
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        ),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
