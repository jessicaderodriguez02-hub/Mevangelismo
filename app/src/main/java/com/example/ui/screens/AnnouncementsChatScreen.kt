package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AnnouncementRepository
import com.example.model.AnnouncementMessage
import com.example.model.SyncedCollection
import com.example.model.UiState
import com.example.model.UserRole
import com.example.ui.components.EmptyMinistryState
import com.example.ui.components.OfflineSyncBanner
import com.example.ui.theme.DawnAmber
import com.example.ui.theme.DawnAmberContainer
import com.example.ui.theme.DawnAmberContent
import com.example.ui.theme.OliveSage
import com.example.ui.theme.OliveSageContainer
import com.example.ui.theme.SapphireAccent
import com.example.ui.theme.SapphireContainer
import com.example.ui.theme.TerracottaContainer
import com.example.ui.theme.TerracottaContent
import com.example.ui.theme.TerracottaRose
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class BulkDeleteOption(val label: String, val olderThanDays: Int?) {
    OLDER_THAN_7_DAYS("Borrar mayores a 7 días", 7),
    OLDER_THAN_30_DAYS("Borrar mayores a 30 días", 30),
    ALL("Vaciar todo el chat", null)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnnouncementsChatScreen(
    role: UserRole,
    currentUserId: String,
    messagesState: UiState<SyncedCollection<AnnouncementMessage>>,
    isSaving: Boolean,
    lastReadAtBeforeOpenMillis: Long,
    showNotificationBanner: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onBack: () -> Unit,
    onSendMessage: (text: String, important: Boolean, onSent: () -> Unit) -> Unit,
    onDeleteMessage: (messageId: String) -> Unit,
    onDeleteMessagesBulk: (messageIds: List<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    val isAdmin = role.isAdminOrAbove
    var draftText by remember { mutableStateOf("") }
    var markAsAnnouncement by remember { mutableStateOf(false) }
    var showCleanupMenu by remember { mutableStateOf(false) }
    var messageToDelete by remember { mutableStateOf<AnnouncementMessage?>(null) }
    var pendingBulkDelete by remember { mutableStateOf<BulkDeleteOption?>(null) }

    val listState = rememberLazyListState()
    val messages = (messagesState as? UiState.Success)?.data?.items.orEmpty()
    val isFromCache = (messagesState as? UiState.Success)?.data?.isFromCache == true
    val hasPendingWrites = (messagesState as? UiState.Success)?.data?.hasPendingWrites == true

    // Auto-scroll to newest message when messages change
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val firstUnreadId = remember(messages, lastReadAtBeforeOpenMillis, currentUserId) {
        if (lastReadAtBeforeOpenMillis <= 0L) null
        else messages.firstOrNull {
            it.senderUid != currentUserId && it.effectiveMillis > lastReadAtBeforeOpenMillis
        }?.id
    }

    val timeFormat = remember { SimpleDateFormat("h:mm a", Locale.forLanguageTag("es")) }
    val dateFormat = remember { SimpleDateFormat("d 'de' MMMM yyyy", Locale.forLanguageTag("es")) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
    ) {
        TopAppBar(
            windowInsets = WindowInsets(0, 0, 0, 0),
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface,
                titleContentColor = MaterialTheme.colorScheme.onSurface
            ),
            navigationIcon = {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("chat_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Volver"
                    )
                }
            },
            title = {
                Column {
                    Text(
                        text = "Anuncios y Líderes",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Líderes de Semilla y Administradores · ${messages.size} mensajes",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            },
            actions = {
                if (isAdmin && messages.isNotEmpty()) {
                    Box {
                        IconButton(
                            onClick = { showCleanupMenu = true },
                            modifier = Modifier.testTag("chat_cleanup_menu_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = "Limpiar mensajes antiguos o vaciar chat",
                                tint = TerracottaRose
                            )
                        }
                        DropdownMenu(
                            expanded = showCleanupMenu,
                            onDismissRequest = { showCleanupMenu = false }
                        ) {
                            BulkDeleteOption.entries.forEach { option ->
                                val tag = when (option) {
                                    BulkDeleteOption.OLDER_THAN_7_DAYS -> "chat_cleanup_7d"
                                    BulkDeleteOption.OLDER_THAN_30_DAYS -> "chat_cleanup_30d"
                                    BulkDeleteOption.ALL -> "chat_cleanup_all"
                                }
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = option.label,
                                            color = if (option == BulkDeleteOption.ALL) TerracottaRose else MaterialTheme.colorScheme.onSurface
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (option == BulkDeleteOption.ALL) Icons.Rounded.DeleteSweep else Icons.Rounded.DeleteOutline,
                                            contentDescription = null,
                                            tint = if (option == BulkDeleteOption.ALL) TerracottaRose else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    },
                                    onClick = {
                                        showCleanupMenu = false
                                        pendingBulkDelete = option
                                    },
                                    modifier = Modifier.testTag(tag)
                                )
                            }
                        }
                    }
                }
            }
        )

        OfflineSyncBanner(
            isFromCache = isFromCache,
            hasPendingWrites = hasPendingWrites
        )

        AnimatedVisibility(visible = showNotificationBanner) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    color = SapphireContainer,
                    border = BorderStroke(1.dp, SapphireAccent.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .widthIn(max = 780.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("chat_notification_permission_banner")
                ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = SapphireAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Activa notificaciones para ver el número de mensajes no leídos en el icono.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = onRequestNotificationPermission,
                        modifier = Modifier.testTag("chat_enable_notifications_button")
                    ) {
                        Text("Activar")
                    }
                }
            }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (messagesState) {
                is UiState.Loading -> {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        CircularProgressIndicator()
                    }
                }

                is UiState.Error -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp)
                    ) {
                        EmptyMinistryState(
                            icon = Icons.Rounded.Forum,
                            title = "No se pudo cargar el chat",
                            subtitle = messagesState.message
                        )
                    }
                }

                is UiState.Success -> {
                    if (messages.isEmpty()) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp)
                        ) {
                            EmptyMinistryState(
                                icon = Icons.Rounded.Campaign,
                                title = "Sin anuncios todavía",
                                subtitle = "Comparte avisos de reuniones, cultos o coordinación con los Líderes de Semilla y Administradores."
                            )
                        }
                    } else {
                        Box(
                            contentAlignment = Alignment.TopCenter,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            LazyColumn(
                                state = listState,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .widthIn(max = 780.dp)
                                    .fillMaxSize()
                                    .testTag("chat_messages_list")
                            ) {
                            itemsIndexed(messages, key = { _, msg -> msg.id }) { index, msg ->
                                val prevDateKey = messages.getOrNull(index - 1)?.let { dayKey(it.effectiveMillis) }
                                val thisDateKey = dayKey(msg.effectiveMillis)
                                val showDateHeader = index == 0 || prevDateKey != thisDateKey

                                if (showDateHeader) {
                                    DateSeparatorChip(
                                        label = formatDayHeader(msg.effectiveMillis, dateFormat)
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                }

                                if (firstUnreadId == msg.id) {
                                    UnreadDivider()
                                    Spacer(modifier = Modifier.height(6.dp))
                                }

                                AnnouncementBubble(
                                    message = msg,
                                    isOwn = msg.senderUid == currentUserId,
                                    canDelete = isAdmin,
                                    timeLabel = msg.sentDate?.let { timeFormat.format(it) } ?: "Ahora",
                                    onDeleteClick = { messageToDelete = msg }
                                )
                            }
                        }
                        }
                    }
                }
            }
        }

        // Composer bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 780.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FilterChip(
                        selected = markAsAnnouncement,
                        onClick = { markAsAnnouncement = !markAsAnnouncement },
                        label = {
                            Text(
                                text = if (markAsAnnouncement) "Anuncio destacado" else "Marcar como anuncio",
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Campaign,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = DawnAmberContainer,
                            selectedLabelColor = DawnAmberContent,
                            selectedLeadingIconColor = DawnAmber
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = markAsAnnouncement,
                            selectedBorderColor = DawnAmber
                        ),
                        modifier = Modifier.testTag("chat_toggle_announcement_chip")
                    )

                    if (draftText.length >= 800) {
                        Text(
                            text = "${draftText.length}/${AnnouncementRepository.MAX_MESSAGE_LENGTH}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (draftText.length > AnnouncementRepository.MAX_MESSAGE_LENGTH) {
                                TerracottaRose
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = draftText,
                        onValueChange = {
                            if (it.length <= AnnouncementRepository.MAX_MESSAGE_LENGTH) {
                                draftText = it
                            }
                        },
                        placeholder = {
                            Text(
                                text = if (markAsAnnouncement) {
                                    "Escribe un anuncio importante..."
                                } else {
                                    "Escribe un mensaje para el equipo..."
                                }
                            )
                        },
                        maxLines = 4,
                        shape = RoundedCornerShape(22.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = if (markAsAnnouncement) DawnAmber else MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_message_input")
                    )

                    val canSend = draftText.trim().isNotEmpty() && !isSaving
                    FilledIconButton(
                        onClick = {
                            val textToSend = draftText.trim()
                            val importantFlag = markAsAnnouncement
                            if (textToSend.isNotEmpty()) {
                                onSendMessage(textToSend, importantFlag) {
                                    draftText = ""
                                    markAsAnnouncement = false
                                }
                            }
                        },
                        enabled = canSend,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = if (markAsAnnouncement) DawnAmber else MaterialTheme.colorScheme.primary,
                            contentColor = if (markAsAnnouncement) DawnAmberContainer else MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("chat_send_button")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Enviar mensaje"
                            )
                        }
                    }
                }
            }
            }
        }
    }

    // Confirm single message delete (Admin only)
    messageToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { if (!isSaving) messageToDelete = null },
            title = { Text("Eliminar mensaje") },
            text = {
                Text(
                    "¿Deseas eliminar este mensaje de ${target.senderName} para todos? Esta acción no se puede deshacer."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteMessage(target.id)
                        messageToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TerracottaRose,
                        contentColor = TerracottaContainer
                    ),
                    modifier = Modifier.testTag("confirm_delete_chat_message_button")
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = { messageToDelete = null }) {
                    Text("Cancelar")
                }
            },
            modifier = Modifier.testTag("delete_chat_message_dialog")
        )
    }

    // Confirm bulk delete (Admin only)
    pendingBulkDelete?.let { option ->
        val idsToDelete = remember(option, messages) {
            when (val days = option.olderThanDays) {
                null -> messages.map { it.id }
                else -> {
                    val cutoff = System.currentTimeMillis() - days * 86_400_000L
                    messages.filter { it.effectiveMillis in 1..cutoff }.map { it.id }
                }
            }
        }
        AlertDialog(
            onDismissRequest = { if (!isSaving) pendingBulkDelete = null },
            title = { Text(option.label) },
            text = {
                Text(
                    if (idsToDelete.isEmpty()) {
                        "No hay mensajes que coincidan con este criterio."
                    } else {
                        "Se eliminarán ${idsToDelete.size} mensaje(s) del chat para todos los líderes y administradores."
                    }
                )
            },
            confirmButton = {
                if (idsToDelete.isNotEmpty()) {
                    Button(
                        onClick = {
                            onDeleteMessagesBulk(idsToDelete)
                            pendingBulkDelete = null
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TerracottaRose,
                            contentColor = TerracottaContainer
                        ),
                        modifier = Modifier.testTag("confirm_bulk_delete_chat_button")
                    ) {
                        Text("Confirmar")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingBulkDelete = null }) {
                    Text(if (idsToDelete.isEmpty()) "Cerrar" else "Cancelar")
                }
            }
        )
    }
}

@Composable
private fun AnnouncementBubble(
    message: AnnouncementMessage,
    isOwn: Boolean,
    canDelete: Boolean,
    timeLabel: String,
    onDeleteClick: () -> Unit
) {
    val roleColor = when (message.parsedSenderRole) {
        UserRole.SUPER_ADMIN -> DawnAmber
        UserRole.LEADER -> SapphireAccent
        else -> OliveSage
    }
    val roleContainer = when (message.parsedSenderRole) {
        UserRole.SUPER_ADMIN -> DawnAmberContainer
        UserRole.LEADER -> SapphireContainer
        else -> OliveSageContainer
    }
    val bubbleContainer = when {
        message.important -> DawnAmberContainer
        isOwn -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surface
    }
    val bubbleBorder = when {
        message.important -> BorderStroke(1.2.dp, DawnAmber.copy(alpha = 0.75f))
        isOwn -> BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
        else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val bubbleMaxWidth = (maxWidth * 0.80f).coerceIn(240.dp, 480.dp)
        Row(
            horizontalArrangement = when {
                message.important -> Arrangement.Center
                isOwn -> Arrangement.End
                else -> Arrangement.Start
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Surface(
                color = bubbleContainer,
                border = bubbleBorder,
                shape = RoundedCornerShape(
                    topStart = 16.dp,
                    topEnd = 16.dp,
                    bottomStart = if (!isOwn && !message.important) 4.dp else 16.dp,
                    bottomEnd = if (isOwn && !message.important) 4.dp else 16.dp
                ),
                modifier = Modifier
                    .then(
                        if (message.important) Modifier.fillMaxWidth()
                        else Modifier.widthIn(max = bubbleMaxWidth)
                    )
                    .testTag("chat_message_${message.id}")
            ) {
            Column(
                modifier = Modifier.padding(
                    start = 12.dp,
                    end = if (canDelete) 4.dp else 12.dp,
                    top = 8.dp,
                    bottom = 8.dp
                )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (message.important) {
                            Surface(
                                color = DawnAmber,
                                shape = CircleShape
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Campaign,
                                    contentDescription = "Anuncio importante",
                                    tint = DawnAmberContainer,
                                    modifier = Modifier
                                        .padding(4.dp)
                                        .size(14.dp)
                                )
                            }
                        }
                        Text(
                            text = if (isOwn) "Tú · ${message.senderName}" else message.senderName,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (message.important) DawnAmberContent else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            color = roleContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = when (message.parsedSenderRole) {
                                    UserRole.SUPER_ADMIN -> "Super Admin"
                                    UserRole.LEADER -> "Admin"
                                    else -> "Líder"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = roleColor,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    if (canDelete) {
                        IconButton(
                            onClick = onDeleteClick,
                            modifier = Modifier.testTag("delete_chat_message_${message.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Eliminar mensaje",
                                tint = TerracottaContent.copy(alpha = 0.85f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                if (message.important) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "ANUNCIO IMPORTANTE",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = DawnAmber
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(end = if (canDelete) 8.dp else 0.dp)
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = if (canDelete) 8.dp else 0.dp)
                ) {
                    Text(
                        text = timeLabel,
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
private fun DateSeparatorChip(label: String) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(999.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun UnreadDivider() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .testTag("chat_unread_divider")
    ) {
        HorizontalDivider(
            color = SapphireAccent.copy(alpha = 0.6f),
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "Mensajes nuevos",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = SapphireAccent
        )
        HorizontalDivider(
            color = SapphireAccent.copy(alpha = 0.6f),
            modifier = Modifier.weight(1f)
        )
    }
}

private fun dayKey(millis: Long): String {
    if (millis <= 0L) return "today"
    val cal = Calendar.getInstance().apply { timeInMillis = millis }
    return "${cal.get(Calendar.YEAR)}-${cal.get(Calendar.DAY_OF_YEAR)}"
}

private fun formatDayHeader(millis: Long, fallback: SimpleDateFormat): String {
    if (millis <= 0L) return "Hoy"
    val now = Calendar.getInstance()
    val target = Calendar.getInstance().apply { timeInMillis = millis }
    return when {
        now.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR) -> "Hoy"
        now.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) - target.get(Calendar.DAY_OF_YEAR) == 1 -> "Ayer"
        else -> fallback.format(Date(millis))
    }
}
