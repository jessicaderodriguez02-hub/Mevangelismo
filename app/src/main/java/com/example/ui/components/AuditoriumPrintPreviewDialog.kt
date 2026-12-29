package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.AuditoriumConfig
import com.example.model.AuditoriumSide
import com.example.model.AuditoriumSummary
import com.example.model.SeatStatus
import com.example.model.WaitingGuest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val PaperBg = Color(0xFFFFFFFF)
private val PaperInk = Color(0xFF0F172A)
private val PaperMuted = Color(0xFF475569)
private val PaperBorder = Color(0xFFCBD5E1)
private val PrintBlueFill = Color(0xFFDBEAFE)
private val PrintBlueStroke = Color(0xFF1E40AF)
private val PrintRedFill = Color(0xFFEF4444)
private val PrintRedStroke = Color(0xFF991B1B)
private val PrintGreenFill = Color(0xFF16A34A)
private val PrintGreenStroke = Color(0xFF166534)
private val PrintPurpleFill = Color(0xFF8B5CF6)
private val PrintPurpleStroke = Color(0xFF5B21B6)

/**
 * Vista previa limpia en fondo blanco del Mapa de Sillas - Auditorio antes de imprimir o compartir PDF.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AuditoriumPrintPreviewDialog(
    seatStatuses: Map<String, SeatStatus>,
    seatNames: Map<String, String> = emptyMap(),
    waitingGuests: List<WaitingGuest> = emptyList(),
    summary: AuditoriumSummary,
    onPrintOrSavePdf: () -> Unit,
    onSharePdf: () -> Unit,
    onDismiss: () -> Unit
) {
    val sideARows = remember(seatStatuses, seatNames) {
        AuditoriumConfig.buildRows(AuditoriumSide.A, seatStatuses, seatNames)
    }
    val sideBRows = remember(seatStatuses, seatNames) {
        AuditoriumConfig.buildRows(AuditoriumSide.B, seatStatuses, seatNames)
    }
    val namedFriends = remember(seatStatuses, seatNames) {
        AuditoriumConfig.namedFriendsList(seatStatuses, seatNames)
    }
    val namedVisits = remember(seatStatuses, seatNames) {
        AuditoriumConfig.namedVisitsList(seatStatuses, seatNames)
    }
    val dateLabel = remember {
        SimpleDateFormat("d 'de' MMMM yyyy · h:mm a", Locale.forLanguageTag("es")).format(Date())
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = PaperBg,
            shape = RoundedCornerShape(20.dp),
            tonalElevation = 0.dp,
            border = BorderStroke(1.dp, PaperBorder),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 820.dp)
                .padding(vertical = 16.dp)
                .testTag("auditorium_print_preview_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Vista de impresión / PDF",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = PaperInk
                        )
                        Text(
                            text = "CAPES JUDA · $dateLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = PaperMuted
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cerrar vista previa",
                            tint = PaperMuted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Summary bar on white sheet (all 4 states + Total subtitle)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Total del auditorio: ${summary.total} butacas",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = PaperMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        WhiteStatBox("Disponibles", summary.available.toString(), PrintBlueStroke, Color(0xFFEFF6FF), Modifier.weight(1f))
                        WhiteStatBox("Ocupadas", summary.occupied.toString(), PrintRedStroke, Color(0xFFFEF2F2), Modifier.weight(1f))
                        WhiteStatBox("Amigos", summary.reservedFriends.toString(), PrintGreenStroke, Color(0xFFF0FDF4), Modifier.weight(1f))
                        WhiteStatBox("Visitas", summary.visits.toString(), PrintPurpleStroke, Color(0xFFF5F3FF), Modifier.weight(1f))
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Scrollable white preview sheet
                Surface(
                    color = PaperBg,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, PaperBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .horizontalScroll(rememberScrollState())
                            .padding(12.dp)
                    ) {
                        Surface(
                            color = Color(0xFFF8FAFC),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, Color(0xFF64748B)),
                            modifier = Modifier.width(560.dp)
                        ) {
                            Text(
                                text = "ESCENARIO / ALTAR",
                                color = PaperInk,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 6.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(24.dp),
                            modifier = Modifier.width(620.dp)
                        ) {
                            Text(
                                text = "LADO A (${AuditoriumConfig.SIDE_A_SEATS})",
                                color = PaperInk,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "PASILLO",
                                color = PaperMuted,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.width(42.dp)
                            )
                            Text(
                                text = "LADO B (${AuditoriumConfig.SIDE_B_SEATS})",
                                color = PaperInk,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        val maxRows = maxOf(sideARows.size, sideBRows.size)
                        for (i in 0 until maxRows) {
                            val rowA = sideARows.getOrNull(i)
                            val rowB = sideBRows.getOrNull(i)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .width(620.dp)
                                    .padding(vertical = 2.dp)
                            ) {
                                if (rowA != null) {
                                    Text(
                                        text = rowA.label,
                                        color = PaperInk,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.width(34.dp)
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        rowA.seats.forEach { seat ->
                                            PrintPreviewSeatGlyph(
                                                status = seat.status,
                                                friendName = seat.friendName,
                                                modifier = Modifier.weight(1f).height(18.dp)
                                            )
                                        }
                                    }
                                } else {
                                    Spacer(modifier = Modifier.width(34.dp))
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                                Box(
                                    modifier = Modifier
                                        .width(42.dp)
                                        .height(18.dp)
                                        .background(Color(0xFFF1F5F9))
                                )
                                if (rowB != null) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        rowB.seats.forEach { seat ->
                                            PrintPreviewSeatGlyph(
                                                status = seat.status,
                                                friendName = seat.friendName,
                                                modifier = Modifier.weight(1f).height(18.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = rowB.label,
                                        color = PaperInk,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.width(34.dp)
                                    )
                                } else {
                                    Spacer(modifier = Modifier.weight(1f))
                                    Spacer(modifier = Modifier.width(34.dp))
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PrintLegendItem("Disponible", PrintBlueFill, PrintBlueStroke)
                            PrintLegendItem("Ocupada", PrintRedFill, PrintRedStroke)
                            PrintLegendItem("Amigos", PrintGreenFill, PrintGreenStroke)
                            PrintLegendItem("Visita", PrintPurpleFill, PrintPurpleStroke)
                        }

                        if (namedFriends.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            PrintNamedGuestsStrip(
                                title = "Amigos identificados (${namedFriends.size}) — incluidos en página 2 del PDF",
                                guests = namedFriends,
                                containerColor = Color(0xFFF0FDF4),
                                accentColor = PrintGreenStroke
                            )
                        }
                        if (namedVisits.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            PrintNamedGuestsStrip(
                                title = "Visitas identificadas (${namedVisits.size}) — incluidas en página 2 del PDF",
                                guests = namedVisits,
                                containerColor = Color(0xFFF5F3FF),
                                accentColor = PrintPurpleStroke
                            )
                        }
                        if (waitingGuests.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                color = Color(0xFFFFFBEB),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, Color(0xFFD97706).copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .width(620.dp)
                                    .testTag("print_preview_unassigned_strip")
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(10.dp)
                                ) {
                                    Text(
                                        text = "Sin asiento asignado (${waitingGuests.size}) — incluidos en página 2 del PDF",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFB45309)
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        waitingGuests.forEach { guest ->
                                            val typeText = if (guest.status == SeatStatus.VISIT) "Visita" else "Amigo"
                                            Surface(
                                                color = Color.White,
                                                shape = RoundedCornerShape(6.dp),
                                                border = BorderStroke(1.dp, Color(0xFFD97706).copy(alpha = 0.4f))
                                            ) {
                                                Text(
                                                    text = "Sin asignar · $typeText · ${guest.name}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color(0xFF78350F),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        if (maxWidth < 340.dp) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedButton(
                                    onClick = onSharePdf,
                                    border = BorderStroke(1.dp, Color(0xFF15803D)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF15803D)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("auditorium_preview_share_pdf_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Share,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Compartir PDF", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Button(
                                    onClick = onPrintOrSavePdf,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF1D4ED8),
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("auditorium_confirm_print_pdf_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Print,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Imprimir / PDF", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        } else {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedButton(
                                    onClick = onSharePdf,
                                    border = BorderStroke(1.dp, Color(0xFF15803D)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF15803D)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("auditorium_preview_share_pdf_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Share,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Compartir PDF", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Button(
                                    onClick = onPrintOrSavePdf,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF1D4ED8),
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("auditorium_confirm_print_pdf_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Print,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Imprimir / PDF", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.End,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text("Cancelar", color = PaperMuted)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WhiteStatBox(
    label: String,
    value: String,
    accent: Color,
    background: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = background,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp)
        ) {
            Text(
                text = label,
                fontSize = 9.sp,
                fontWeight = FontWeight.SemiBold,
                color = PaperMuted,
                maxLines = 1
            )
            Text(
                text = value,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
    }
}

@Composable
private fun PrintPreviewSeatGlyph(
    status: SeatStatus,
    friendName: String? = null,
    modifier: Modifier = Modifier
) {
    val (fill, stroke) = when (status) {
        SeatStatus.AVAILABLE -> PrintBlueFill to PrintBlueStroke
        SeatStatus.OCCUPIED -> PrintRedFill to PrintRedStroke
        SeatStatus.FRIENDS -> PrintGreenFill to PrintGreenStroke
        SeatStatus.VISIT -> PrintPurpleFill to PrintPurpleStroke
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            drawRoundRect(
                color = fill,
                topLeft = Offset(w * 0.1f, 0f),
                size = Size(w * 0.8f, h * 0.42f),
                cornerRadius = CornerRadius(3f, 3f)
            )
            drawRoundRect(
                color = stroke,
                topLeft = Offset(w * 0.1f, 0f),
                size = Size(w * 0.8f, h * 0.42f),
                cornerRadius = CornerRadius(3f, 3f),
                style = Stroke(width = 1.1f)
            )
            drawRoundRect(
                color = fill,
                topLeft = Offset(0f, h * 0.3f),
                size = Size(w, h * 0.7f),
                cornerRadius = CornerRadius(3.5f, 3.5f)
            )
            drawRoundRect(
                color = stroke,
                topLeft = Offset(0f, h * 0.3f),
                size = Size(w, h * 0.7f),
                cornerRadius = CornerRadius(3.5f, 3.5f),
                style = Stroke(width = 1.1f)
            )
        }
        if (status.supportsGuestName && !friendName.isNullOrBlank()) {
            Text(
                text = AuditoriumConfig.shortFriendLabel(friendName, 6),
                color = Color.White,
                fontSize = 5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(top = 4.dp, start = 1.dp, end = 1.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PrintNamedGuestsStrip(
    title: String,
    guests: List<com.example.model.NamedFriendSeat>,
    containerColor: Color,
    accentColor: Color
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
        modifier = Modifier.width(620.dp)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(10.dp)
        ) {
            Text(
                text = title,
                color = accentColor,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                guests.forEach { guest ->
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(0.8.dp, accentColor.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = "${guest.rowLabel}-${guest.seatNumber} · ${guest.name}",
                            color = accentColor,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PrintLegendItem(label: String, fill: Color, stroke: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .background(fill, RoundedCornerShape(3.dp))
                .padding(0.5.dp)
        ) {
            Canvas(modifier = Modifier.size(12.dp)) {
                drawRoundRect(
                    color = stroke,
                    cornerRadius = CornerRadius(3f, 3f),
                    style = Stroke(width = 1.5f)
                )
            }
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(text = label, color = PaperMuted, fontSize = 10.sp, fontWeight = FontWeight.Medium)
    }
}
