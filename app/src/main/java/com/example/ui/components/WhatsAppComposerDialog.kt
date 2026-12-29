package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import com.example.model.Decision
import com.example.ui.theme.OliveSage
import com.example.util.WhatsAppHelper
import com.example.util.WhatsAppTemplate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WhatsAppComposerDialog(
    decision: Decision,
    onDismiss: () -> Unit,
    onError: (String) -> Unit = {},
    semillaAddress: String? = null
) {
    val context = LocalContext.current
    var selectedTemplate by remember(decision.id) { mutableStateOf(WhatsAppTemplate.WELCOME) }
    var messageText by remember(decision.id, semillaAddress) {
        mutableStateOf(
            WhatsAppHelper.buildTemplateMessage(
                template = WhatsAppTemplate.WELCOME,
                fullName = decision.fullName,
                eventOrService = decision.eventOrService,
                semillaName = decision.semillaName,
                semillaAddress = semillaAddress
            )
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Chat,
                contentDescription = null,
                tint = OliveSage
            )
        },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Enviar WhatsApp",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${decision.fullName} · ${decision.phone}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Elige una plantilla rápida o edita el mensaje antes de abrir WhatsApp:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    WhatsAppTemplate.entries.forEach { template ->
                        FilterChip(
                            selected = selectedTemplate == template,
                            onClick = {
                                selectedTemplate = template
                                messageText = WhatsAppHelper.buildTemplateMessage(
                                    template = template,
                                    fullName = decision.fullName,
                                    eventOrService = decision.eventOrService,
                                    semillaName = decision.semillaName,
                                    semillaAddress = semillaAddress
                                )
                            },
                            label = { Text(template.label) },
                            modifier = Modifier.testTag("whatsapp_template_${template.name.lowercase()}")
                        )
                    }
                }

                OutlinedTextField(
                    value = messageText,
                    onValueChange = { messageText = it },
                    label = { Text("Mensaje para enviar") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("whatsapp_message_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val result = WhatsAppHelper.openWhatsAppChat(
                        context = context,
                        rawPhone = decision.phone,
                        message = messageText
                    )
                    result.onSuccess {
                        onDismiss()
                    }.onFailure { error ->
                        val msg = error.localizedMessage ?: "No se pudo abrir WhatsApp."
                        onError(msg)
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = OliveSage,
                    contentColor = MaterialTheme.colorScheme.onTertiary
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("confirm_send_whatsapp_button")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Abrir WhatsApp")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        },
        modifier = Modifier.testTag("whatsapp_composer_dialog")
    )
}
