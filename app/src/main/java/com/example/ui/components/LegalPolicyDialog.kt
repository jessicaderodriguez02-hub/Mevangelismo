package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
            icon = {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("¿Eliminar tu cuenta de acceso?") },
            text = {
                Text(
                    "Advertencia: Si eliminas tu cuenta, perderás el acceso a Red Evangelismo de inmediato y tu perfil será borrado. " +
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
            tonalElevation = 6.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.42f)),
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .widthIn(max = 580.dp)
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .testTag("legal_policy_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Encabezado con degradado editorial
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                    MaterialTheme.colorScheme.surface
                                )
                            )
                        )
                        .padding(start = 20.dp, end = 10.dp, top = 16.dp, bottom = 12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.primary,
                                shape = CircleShape,
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                                ),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = when (selectedTab) {
                                            LegalDocumentTab.TERMS -> Icons.Rounded.Description
                                            LegalDocumentTab.PRIVACY -> Icons.Rounded.PrivacyTip
                                            LegalDocumentTab.DELETION -> Icons.Rounded.VerifiedUser
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = when (selectedTab) {
                                        LegalDocumentTab.TERMS -> "Términos y Condiciones"
                                        LegalDocumentTab.PRIVACY -> "Política de Privacidad y Uso"
                                        LegalDocumentTab.DELETION -> "Gestión y Eliminación de Datos"
                                    },
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Red Evangelismo · Vigente dic. 2026",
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
                }

                // Selector de pestaña tipo píldora segmentada
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp)
                    ) {
                        LegalDocumentTab.entries.forEach { tab ->
                            val isSelected = selectedTab == tab
                            val tabIcon: ImageVector = when (tab) {
                                LegalDocumentTab.TERMS -> Icons.Rounded.Description
                                LegalDocumentTab.PRIVACY -> Icons.Rounded.PrivacyTip
                                LegalDocumentTab.DELETION -> Icons.Rounded.VerifiedUser
                            }
                            Surface(
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surface.copy(alpha = 0f)
                                },
                                contentColor = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = if (isSelected) {
                                    BorderStroke(
                                        1.dp,
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                                    )
                                } else {
                                    null
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { selectedTab = tab }
                                    .testTag("legal_tab_${tab.name.lowercase()}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = tabIcon,
                                        contentDescription = null,
                                        tint = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                    modifier = Modifier.padding(top = 12.dp)
                )

                // Contenido desplazable
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                ) {
                    when (selectedTab) {
                        LegalDocumentTab.TERMS -> {
                            LegalSummaryHighlights(
                                title = "Compromiso ministerial",
                                highlights = listOf(
                                    "Uso pastoral sin fines de lucro ni publicidad",
                                    "Acceso exclusivo por lista blanca de equipo autorizado",
                                    "Respeto absoluto a la confidencialidad de cada ficha"
                                )
                            )
                            LegalSectionCard(
                                number = "01",
                                title = "Objeto de la aplicación",
                                body = "Red Evangelismo es una herramienta pastoral sin fines de lucro diseñada para registrar decisiones de fe y coordinar el seguimiento espiritual de nuevos convertidos en actividades, cultos y campañas evangelísticas."
                            )
                            LegalSectionCard(
                                number = "02",
                                title = "Acceso exclusivo y cuentas autorizadas",
                                body = "El acceso mediante Google Sign-In está restringido exclusivamente a integrantes previamente autorizados por el Administrador del ministerio (roles Administrador y Colaborador). Queda prohibido ceder el acceso a terceros o intentar vulnerar los controles de seguridad."
                            )
                            LegalSectionCard(
                                number = "03",
                                title = "Consentimiento previo al registro",
                                body = "Al capturar los datos de una persona (nombre, teléfono, correo, dirección, edad aproximada o petición de oración), el integrante declara haberle informado claramente que sus datos se usarán únicamente para brindarle seguimiento y oración pastoral, contando con su consentimiento voluntario."
                            )
                            LegalSectionCard(
                                number = "04",
                                title = "Uso permitido, ética y prohibiciones",
                                body = "El Administrador podrá revocar de inmediato el acceso de cualquier integrante que incumpla las siguientes normas:",
                                bullets = listOf(
                                    "Prohibido divulgar, copiar o compartir información de las fichas fuera del equipo pastoral autorizado.",
                                    "Prohibido utilizar teléfonos, correos o direcciones para fines comerciales, publicidad, proselitismo ajeno al ministerio o acoso.",
                                    "Prohibido registrar información falsa, inexacta con mala fe o difamatoria."
                                )
                            )
                            LegalSectionCard(
                                number = "05",
                                title = "Sincronización y disponibilidad",
                                body = "La aplicación permite capturar registros sin señal guardándolos de forma segura en el dispositivo hasta sincronizar con la nube. El ministerio realiza esfuerzos razonables de disponibilidad y respaldo, sin que esto constituya garantía comercial ininterrumpida."
                            )
                        }

                        LegalDocumentTab.PRIVACY -> {
                            LegalSummaryHighlights(
                                title = "Garantía de privacidad",
                                highlights = listOf(
                                    "No vendemos datos ni mostramos anuncios de terceros",
                                    "Cifrado HTTPS/TLS y aislamiento por rol en la nube",
                                    "Solo solicita acceso a red; nunca cámara ni ubicación"
                                )
                            )
                            LegalSectionCard(
                                number = "01",
                                title = "Responsable y finalidad de los datos",
                                body = "Los datos ingresados en Red Evangelismo son administrados exclusivamente por el equipo del Ministerio de Evangelismo con fines pastorales, de oración y discipulado cristiano. No utilizamos publicidad ni vendemos información."
                            )
                            LegalSectionCard(
                                number = "02",
                                title = "Datos que se recopilan",
                                body = "Recopilamos únicamente la información indispensable para operar el seguimiento:",
                                bullets = listOf(
                                    "Del equipo autorizado: nombre, correo Gmail autorizado, rol asignado e identificador de autenticación Google.",
                                    "De decisiones de fe: nombre completo, teléfono o WhatsApp, correo electrónico (opcional), dirección (opcional), rango de edad (opcional), culto o actividad, fecha y hora de registro, petición de oración y bitácora de seguimiento."
                                )
                            )
                            LegalSectionCard(
                                number = "03",
                                title = "Almacenamiento y seguridad",
                                body = "La información viaja cifrada mediante HTTPS/TLS hacia Google Cloud Firestore con reglas estrictas basadas en lista blanca Gmail y control de roles. Los colaboradores solo visualizan las fichas que registraron o que tienen asignadas."
                            )
                            LegalSectionCard(
                                number = "04",
                                title = "Permisos del dispositivo",
                                body = "Red Evangelismo solicita únicamente permisos estándar de red (Internet y estado de conexión) para autenticar y sincronizar registros. No accedemos a cámara, micrófono, ubicación en segundo plano, contactos ni archivos personales. Al pulsar 'Llamar' o 'WhatsApp', se abre la aplicación externa de llamadas o mensajería elegida por acción directa del usuario."
                            )
                            LegalSectionCard(
                                number = "05",
                                title = "Terceros y retención",
                                body = "No compartimos ni transferimos datos con anunciantes, intermediarios ni herramientas de rastreo comercial. Los datos se conservan únicamente mientras sean necesarios para el seguimiento pastoral o hasta que se solicite su eliminación."
                            )
                        }

                        LegalDocumentTab.DELETION -> {
                            LegalSummaryHighlights(
                                title = "Control sobre tu información",
                                highlights = listOf(
                                    "Puedes revocar tu perfil y acceso directo en la app",
                                    "Solicitudes de corrección o baja atendidas por administración"
                                )
                            )
                            LegalSectionCard(
                                number = "01",
                                title = "Eliminación de fichas de nuevos convertidos",
                                body = "Cualquier persona registrada puede solicitar la modificación o eliminación definitiva de su ficha comunicándose con el equipo pastoral. Los Administradores pueden editar campos o eliminar una ficha completa en un toque desde el detalle del registro."
                            )
                            LegalSectionCard(
                                number = "02",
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
                                    border = BorderStroke(
                                        1.dp,
                                        MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
                                    ),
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

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))

                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = "Uso pastoral · Sin fines comerciales",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("legal_dialog_accept_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Entendido")
                    }
                }
            }
        }
    }
}

@Composable
private fun LegalSummaryHighlights(
    title: String,
    highlights: List<String>
) {
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.52f),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onTertiaryContainer
            )
            highlights.forEach { item ->
                Row(
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = item,
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun LegalSectionCard(
    number: String,
    title: String,
    body: String,
    bullets: List<String> = emptyList()
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f)
        ),
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
        ),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = number,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp
                ),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f)
            )
            if (bullets.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    bullets.forEach { bullet ->
                        Row(
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 7.dp)
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = bullet,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f)
                            )
                        }
                    }
                }
            }
        }
    }
}
