package com.example.util

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.model.AuditoriumConfig
import com.example.model.AuditoriumSide
import com.example.model.NamedFriendSeat
import com.example.model.SeatStatus
import com.example.model.WaitingGuest
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Genera e imprime (o guarda como PDF mediante el sistema nativo de Android)
 * una vista limpia en fondo blanco del Mapa de Sillas - Auditorio (270 butacas).
 * No requiere permisos de almacenamiento.
 */
object AuditoriumPdfPrinter {
    private const val PAGE_WIDTH_PT = 792 // Letter landscape (11 in * 72 pt)
    private const val PAGE_HEIGHT_PT = 612 // Letter landscape (8.5 in * 72 pt)

    private const val FRIENDS_ROWS_PER_COLUMN = 22
    private const val FRIENDS_COLUMNS = 3
    private const val FRIENDS_PER_PAGE = FRIENDS_ROWS_PER_COLUMN * FRIENDS_COLUMNS

    internal fun friendsPageCount(namedCount: Int): Int =
        if (namedCount <= 0) 0 else (namedCount + FRIENDS_PER_PAGE - 1) / FRIENDS_PER_PAGE

    fun printOrSavePdf(
        context: Context,
        seatStatuses: Map<String, SeatStatus>,
        churchName: String = "CAPES JUDA",
        seatNames: Map<String, String> = emptyMap(),
        waitingGuests: List<WaitingGuest> = emptyList()
    ) {
        val printManager = context.getSystemService(PrintManager::class.java) ?: return
        val jobName = "$churchName - Mapa de Sillas Auditorio"
        val attributes = PrintAttributes.Builder()
            .setMediaSize(PrintAttributes.MediaSize.NA_LETTER.asLandscape())
            .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
            .build()

        printManager.print(
            jobName,
            AuditoriumPrintAdapter(
                churchName = churchName,
                seatStatuses = seatStatuses.toMap(),
                seatNames = seatNames.toMap(),
                waitingGuests = waitingGuests.toList()
            ),
            attributes
        )
    }

    /**
     * Genera el archivo PDF en caché privada para poder compartirlo vía WhatsApp, correo u otras apps.
     */
    fun generatePdfFile(
        context: Context,
        seatStatuses: Map<String, SeatStatus>,
        churchName: String = "CAPES JUDA",
        seatNames: Map<String, String> = emptyMap(),
        waitingGuests: List<WaitingGuest> = emptyList()
    ): File {
        val outDir = File(context.cacheDir, SHARED_PDF_DIR).apply { mkdirs() }
        val file = File(outDir, SHARED_PDF_FILENAME)
        val document = PdfDocument()
        try {
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH_PT, PAGE_HEIGHT_PT, 1).create()
            val page = document.startPage(pageInfo)
            drawWhiteReportPage(page.canvas, churchName, seatStatuses, seatNames)
            document.finishPage(page)

            val namedGuests = AuditoriumConfig.namedGuestsList(seatStatuses, seatNames)
            drawFriendsDirectoryPages(document, churchName, namedGuests, waitingGuests)

            FileOutputStream(file).use { out ->
                document.writeTo(out)
            }
        } finally {
            document.close()
        }
        return file
    }

    /**
     * Construye el Intent nativo para compartir el archivo PDF usando FileProvider (sin permisos de almacenamiento).
     */
    internal fun buildSharePdfIntent(
        context: Context,
        pdfFile: File,
        seatStatuses: Map<String, SeatStatus>,
        churchName: String = "CAPES JUDA",
        seatNames: Map<String, String> = emptyMap(),
        waitingGuests: List<WaitingGuest> = emptyList()
    ): Intent {
        val summary = AuditoriumConfig.calculateSummary(seatStatuses)
        val namedFriends = AuditoriumConfig.namedFriendsList(seatStatuses, seatNames)
        val namedVisits = AuditoriumConfig.namedVisitsList(seatStatuses, seatNames)
        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, pdfFile)
        val shareText = buildString {
            append("$churchName · Mapa de Sillas - Auditorio\n")
            append("Total: ${summary.total} · Disponibles: ${summary.available} · ")
            append("Ocupadas: ${summary.occupied} · Amigos: ${summary.reservedFriends} · Visitas: ${summary.visits}")
            var remainingBudget = 15
            if (namedFriends.isNotEmpty()) {
                append("\n\nAmigos identificados (${namedFriends.size}):")
                val shown = namedFriends.take(remainingBudget)
                shown.forEach { friend ->
                    append("\n• ${friend.rowLabel}-${friend.seatNumber}: ${friend.name}")
                }
                remainingBudget = (remainingBudget - shown.size).coerceAtLeast(0)
                val extra = namedFriends.size - shown.size
                if (extra > 0) {
                    append("\n• ... y $extra más en el PDF")
                }
            }
            if (namedVisits.isNotEmpty()) {
                append("\n\nVisitas identificadas (${namedVisits.size}):")
                val shown = namedVisits.take(remainingBudget)
                shown.forEach { visit ->
                    append("\n• ${visit.rowLabel}-${visit.seatNumber}: ${visit.name}")
                }
                remainingBudget = (remainingBudget - shown.size).coerceAtLeast(0)
                val extra = namedVisits.size - shown.size
                if (extra > 0) {
                    append("\n• ... y $extra más en el PDF")
                }
            }
            if (waitingGuests.isNotEmpty()) {
                append("\n\nEn espera en puerta (${waitingGuests.size}):")
                val shown = waitingGuests.take(remainingBudget.coerceAtLeast(5))
                shown.forEach { guest ->
                    val typeLabel = if (guest.status == SeatStatus.VISIT) "Visita" else "Amigo"
                    append("\n• [$typeLabel] ${guest.name}")
                }
                val extra = waitingGuests.size - shown.size
                if (extra > 0) {
                    append("\n• ... y $extra más")
                }
            }
        }
        return Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "$churchName - Mapa de Sillas Auditorio")
            putExtra(Intent.EXTRA_TEXT, shareText)
            clipData = ClipData.newRawUri("Mapa de Sillas - Auditorio", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    /**
     * Lanza el selector nativo de Android para compartir el PDF generado del mapa de sillas.
     */
    fun sharePdfFile(
        context: Context,
        pdfFile: File,
        seatStatuses: Map<String, SeatStatus>,
        churchName: String = "CAPES JUDA",
        seatNames: Map<String, String> = emptyMap(),
        waitingGuests: List<WaitingGuest> = emptyList()
    ) {
        val sendIntent = buildSharePdfIntent(context, pdfFile, seatStatuses, churchName, seatNames, waitingGuests)
        val chooser = Intent.createChooser(sendIntent, "Compartir Mapa de Sillas (PDF)").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
    }

    internal const val SHARED_PDF_DIR = "shared_pdfs"
    internal const val SHARED_PDF_FILENAME = "mapa_sillas_auditorio.pdf"

    private class AuditoriumPrintAdapter(
        private val churchName: String,
        private val seatStatuses: Map<String, SeatStatus>,
        private val seatNames: Map<String, String>,
        private val waitingGuests: List<WaitingGuest> = emptyList()
    ) : PrintDocumentAdapter() {

        private val namedGuests = AuditoriumConfig.namedGuestsList(seatStatuses, seatNames)
        private val totalPages = 1 + friendsPageCount(namedGuests.size + waitingGuests.size)

        override fun onLayout(
            oldAttributes: PrintAttributes?,
            newAttributes: PrintAttributes,
            cancellationSignal: CancellationSignal,
            callback: LayoutResultCallback,
            extras: Bundle?
        ) {
            if (cancellationSignal.isCanceled) {
                callback.onLayoutCancelled()
                return
            }
            val info = PrintDocumentInfo.Builder("mapa_sillas_auditorio.pdf")
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(totalPages)
                .build()
            callback.onLayoutFinished(info, true)
        }

        override fun onWrite(
            pages: Array<out PageRange>,
            destination: ParcelFileDescriptor,
            cancellationSignal: CancellationSignal,
            callback: WriteResultCallback
        ) {
            val document = PdfDocument()
            try {
                if (cancellationSignal.isCanceled) {
                    callback.onWriteCancelled()
                    return
                }
                val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH_PT, PAGE_HEIGHT_PT, 1).create()
                val page = document.startPage(pageInfo)
                drawWhiteReportPage(page.canvas, churchName, seatStatuses, seatNames)
                document.finishPage(page)

                drawFriendsDirectoryPages(document, churchName, namedGuests, waitingGuests)

                FileOutputStream(destination.fileDescriptor).use { out ->
                    document.writeTo(out)
                }
                callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            } catch (e: Exception) {
                callback.onWriteFailed(e.localizedMessage ?: "Error al generar PDF")
            } finally {
                document.close()
            }
        }
    }

    private fun drawWhiteReportPage(
        canvas: Canvas,
        churchName: String,
        seatStatuses: Map<String, SeatStatus>,
        seatNames: Map<String, String> = emptyMap()
    ) {
        val summary = AuditoriumConfig.calculateSummary(seatStatuses)
        val dateStr = SimpleDateFormat("d 'de' MMMM yyyy · h:mm a", Locale.forLanguageTag("es"))
            .format(Date())

        // Clean white background
        canvas.drawColor(Color.WHITE)

        val marginX = 34f
        val contentWidth = PAGE_WIDTH_PT - marginX * 2f

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 10f
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        // Header
        canvas.drawText("$churchName · Mapa de Sillas - Auditorio", marginX, 38f, titlePaint)
        subtitlePaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("Generado: $dateStr", PAGE_WIDTH_PT - marginX, 38f, subtitlePaint)
        subtitlePaint.textAlign = Paint.Align.LEFT

        // Summary chips row (5 chips: Total, Disponibles, Ocupadas, Amigos, Visitas)
        val chipTop = 50f
        val chipHeight = 36f
        val chipGap = 8f
        val summaryItems = listOf(
            Triple("TOTAL", "${summary.total}", "#F1F5F9" to "#0F172A"),
            Triple("DISPONIBLES", "${summary.available}", "#EFF6FF" to "#1D4ED8"),
            Triple("OCUPADAS", "${summary.occupied}", "#FEF2F2" to "#DC2626"),
            Triple("AMIGOS", "${summary.reservedFriends}", "#F0FDF4" to "#15803D"),
            Triple("VISITAS", "${summary.visits}", "#F5F3FF" to "#6D28D9")
        )
        val chipWidth = (contentWidth - chipGap * (summaryItems.size - 1)) / summaryItems.size
        summaryItems.forEachIndexed { idx, (label, value, colors) ->
            val left = marginX + idx * (chipWidth + chipGap)
            val rect = RectF(left, chipTop, left + chipWidth, chipTop + chipHeight)
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(colors.first) }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1f
                color = Color.parseColor(colors.second)
                alpha = 90
            }
            canvas.drawRoundRect(rect, 6f, 6f, bgPaint)
            canvas.drawRoundRect(rect, 6f, 6f, borderPaint)

            val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor(colors.second)
                textSize = 14f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val captionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#475569")
                textSize = 7f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(label, rect.centerX(), rect.top + 13f, captionPaint)
            canvas.drawText(value, rect.centerX(), rect.top + 29f, valuePaint)
        }

        // Stage / Altar banner (clean print style)
        val stageRect = RectF(marginX + 60f, 100f, PAGE_WIDTH_PT - marginX - 60f, 128f)
        val stageBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F8FAFC") }
        val stageBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
            color = Color.parseColor("#64748B")
        }
        canvas.drawRoundRect(stageRect, 10f, 10f, stageBg)
        canvas.drawRoundRect(stageRect, 10f, 10f, stageBorder)
        canvas.drawText("ESCENARIO / ALTAR", stageRect.centerX(), stageRect.centerY() + 3.5f, labelPaint)

        // Side headings
        val rowLabelWidth = 34f
        val aisleWidth = 44f
        val blockWidth = (contentWidth - aisleWidth - rowLabelWidth * 2f) / 2f
        val seatGap = 4f
        val seatWidth = (blockWidth - seatGap * 9f) / 10f
        val sideARows = AuditoriumConfig.buildRows(AuditoriumSide.A, seatStatuses, seatNames)
        val sideBRows = AuditoriumConfig.buildRows(AuditoriumSide.B, seatStatuses, seatNames)
        val maxRows = maxOf(sideARows.size, sideBRows.size)

        val seatHeight = 19f
        val rowGap = 7.5f
        val gridTop = 160f

        val sideAStart = marginX + rowLabelWidth
        val aisleLeft = sideAStart + blockWidth
        val sideBStart = aisleLeft + aisleWidth

        labelPaint.textSize = 10f
        canvas.drawText("LADO A (${AuditoriumConfig.SIDE_A_SEATS} sillas)", sideAStart + blockWidth / 2f, 148f, labelPaint)
        canvas.drawText("LADO B (${AuditoriumConfig.SIDE_B_SEATS} sillas)", sideBStart + blockWidth / 2f, 148f, labelPaint)

        // Central aisle strip
        val aisleRect = RectF(
            aisleLeft + 6f,
            gridTop - 6f,
            aisleLeft + aisleWidth - 6f,
            gridTop + maxRows * (seatHeight + rowGap) - rowGap + 6f
        )
        val aisleBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F1F5F9") }
        canvas.drawRoundRect(aisleRect, 4f, 4f, aisleBg)
        canvas.save()
        canvas.rotate(-90f, aisleRect.centerX(), aisleRect.centerY())
        val aislePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.25f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("PASILLO CENTRAL", aisleRect.centerX(), aisleRect.centerY() + 3f, aislePaint)
        canvas.restore()

        val rowLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        for (i in 0 until maxRows) {
            val y = gridTop + i * (seatHeight + rowGap)
            val rowA = sideARows.getOrNull(i)
            val rowB = sideBRows.getOrNull(i)

            if (rowA != null) {
                canvas.drawText(rowA.label, marginX + rowLabelWidth / 2f, y + seatHeight / 2f + 3f, rowLabelPaint)
                rowA.seats.forEachIndexed { idx, seat ->
                    val x = sideAStart + idx * (seatWidth + seatGap)
                    drawPrintSeat(
                        canvas = canvas,
                        x = x,
                        y = y,
                        width = seatWidth,
                        height = seatHeight,
                        label = seat.seatNumber.toString(),
                        status = seat.status,
                        friendName = seat.friendName
                    )
                }
            }

            if (rowB != null) {
                rowB.seats.forEachIndexed { idx, seat ->
                    val x = sideBStart + idx * (seatWidth + seatGap)
                    drawPrintSeat(
                        canvas = canvas,
                        x = x,
                        y = y,
                        width = seatWidth,
                        height = seatHeight,
                        label = seat.seatNumber.toString(),
                        status = seat.status,
                        friendName = seat.friendName
                    )
                }
                canvas.drawText(
                    rowB.label,
                    sideBStart + blockWidth + rowLabelWidth / 2f,
                    y + seatHeight / 2f + 3f,
                    rowLabelPaint
                )
            }
        }

        // Legend at bottom
        val legendY = PAGE_HEIGHT_PT - 26f
        val legendItems = listOf(
            Triple("Disponible", "#DBEAFE", "#1E3A8A"),
            Triple("Ocupada", "#FEE2E2", "#B91C1C"),
            Triple("Amigos", "#DCFCE7", "#15803D"),
            Triple("Visita", "#EDE9FE", "#6D28D9")
        )
        var cursorX = marginX
        val legendTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = 9f
        }
        legendItems.forEach { (text, fill, stroke) ->
            val swatch = RectF(cursorX, legendY - 9f, cursorX + 14f, legendY + 2f)
            canvas.drawRoundRect(
                swatch,
                3f,
                3f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(fill) }
            )
            canvas.drawRoundRect(
                swatch,
                3f,
                3f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 1f
                    color = Color.parseColor(stroke)
                }
            )
            canvas.drawText(text, cursorX + 20f, legendY, legendTextPaint)
            cursorX += legendTextPaint.measureText(text) + 46f
        }

        val footerRight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 8.5f
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(
            "Total: ${summary.total} sillas (${AuditoriumConfig.SIDE_A_SEATS} Lado A · ${AuditoriumConfig.SIDE_B_SEATS} Lado B)",
            PAGE_WIDTH_PT - marginX,
            legendY,
            footerRight
        )
    }

    private data class DirectoryRow(
        val seatLabel: String,
        val name: String,
        val status: SeatStatus,
        val isUnassigned: Boolean
    )

    private fun drawFriendsDirectoryPages(
        document: PdfDocument,
        churchName: String,
        namedFriends: List<NamedFriendSeat>,
        waitingGuests: List<WaitingGuest> = emptyList()
    ) {
        val entries = buildList {
            namedFriends.forEach { g ->
                add(DirectoryRow("${g.rowLabel}-${g.seatNumber}", g.name, g.status, isUnassigned = false))
            }
            waitingGuests.forEach { w ->
                add(DirectoryRow("Sin asignar", w.name, w.status, isUnassigned = true))
            }
        }
        if (entries.isEmpty()) return
        val chunks = entries.chunked(FRIENDS_PER_PAGE)
        val dateStr = SimpleDateFormat("d 'de' MMMM yyyy · h:mm a", Locale.forLanguageTag("es"))
            .format(Date())

        val marginX = 34f
        val contentWidth = PAGE_WIDTH_PT - marginX * 2f
        val colGap = 16f
        val colWidth = (contentWidth - colGap * (FRIENDS_COLUMNS - 1)) / FRIENDS_COLUMNS

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 9.5f
        }
        val headerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DCFCE7")
        }
        val headerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#166534")
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val seatBadgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#15803D")
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val unassignedBadgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B45309")
            textSize = 7.4f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 8.8f
        }
        val sidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 7.8f
            textAlign = Paint.Align.RIGHT
        }
        val zebraPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F8FAFC")
        }
        val unassignedBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFFBEB")
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.7f
            color = Color.parseColor("#CBD5E1")
        }

        val hasFriends = entries.any { it.status == SeatStatus.FRIENDS }
        val hasVisits = entries.any { it.status == SeatStatus.VISIT }
        val hasOccupied = entries.any { it.status == SeatStatus.OCCUPIED }
        val unassignedCount = waitingGuests.size
        val headingLabel = when {
            hasOccupied && (hasFriends || hasVisits) -> "Lista de Personas Identificadas"
            hasOccupied -> "Lista de Sillas Ocupadas Identificadas"
            hasFriends && hasVisits -> "Lista de Amigos y Visitas Identificados"
            hasVisits -> "Lista de Visitas Identificadas"
            else -> "Lista de Amigos Identificados"
        }
        val subtitleLabel = buildString {
            append(
                when {
                    hasOccupied && (hasFriends || hasVisits) -> "Asignación de nombres para sillas rojas (Ocupada), verdes (Amigos) y moradas (Visitas)."
                    hasOccupied -> "Asignación de nombres para sillas marcadas en rojo (Ocupada)."
                    hasFriends && hasVisits -> "Asignación de nombres para sillas verdes (Amigos) y moradas (Visitas)."
                    hasVisits -> "Asignación de nombres para sillas marcadas en morado (Visita)."
                    else -> "Asignación de nombres para sillas marcadas en verde (Amigos)."
                }
            )
            if (unassignedCount > 0) {
                append(" Incluye $unassignedCount sin asiento asignado.")
            }
        }
        val visitBadgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6D28D9")
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val occupiedBadgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B91C1C")
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        chunks.forEachIndexed { pageIdx, pageFriends ->
            val pageNumber = pageIdx + 2
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH_PT, PAGE_HEIGHT_PT, pageNumber).create()
            val page = document.startPage(pageInfo)
            val canvas = page.canvas

            canvas.drawColor(Color.WHITE)
            val suffix = if (chunks.size > 1) " (parte ${pageIdx + 1}/${chunks.size})" else ""
            canvas.drawText(
                "$churchName · $headingLabel (${entries.size})$suffix",
                marginX,
                38f,
                titlePaint
            )
            subtitlePaint.textAlign = Paint.Align.RIGHT
            canvas.drawText("Generado: $dateStr", PAGE_WIDTH_PT - marginX, 38f, subtitlePaint)
            subtitlePaint.textAlign = Paint.Align.LEFT
            canvas.drawText(
                subtitleLabel,
                marginX,
                55f,
                subtitlePaint
            )

            val tableTop = 70f
            val headerHeight = 22f
            val rowHeight = 21.5f
            val usedColumns = ((pageFriends.size + FRIENDS_ROWS_PER_COLUMN - 1) / FRIENDS_ROWS_PER_COLUMN)
                .coerceIn(1, FRIENDS_COLUMNS)

            for (col in 0 until usedColumns) {
                val colLeft = marginX + col * (colWidth + colGap)
                val colRight = colLeft + colWidth
                val headerRect = RectF(colLeft, tableTop, colRight, tableTop + headerHeight)
                canvas.drawRoundRect(headerRect, 4f, 4f, headerBgPaint)
                canvas.drawText("SILLA", colLeft + 8f, tableTop + 14f, headerTextPaint)
                canvas.drawText("NOMBRE", colLeft + 58f, tableTop + 14f, headerTextPaint)
                headerTextPaint.textAlign = Paint.Align.RIGHT
                canvas.drawText("TIPO", colRight - 8f, tableTop + 14f, headerTextPaint)
                headerTextPaint.textAlign = Paint.Align.LEFT

                val start = col * FRIENDS_ROWS_PER_COLUMN
                val end = (start + FRIENDS_ROWS_PER_COLUMN).coerceAtMost(pageFriends.size)
                for (i in start until end) {
                    val rowIdx = i - start
                    val guest = pageFriends[i]
                    val isVisit = guest.status == SeatStatus.VISIT
                    val isOccupied = guest.status == SeatStatus.OCCUPIED
                    val yTop = tableTop + headerHeight + rowIdx * rowHeight
                    val rowRect = RectF(colLeft, yTop, colRight, yTop + rowHeight)
                    if (guest.isUnassigned) {
                        canvas.drawRect(rowRect, unassignedBgPaint)
                    } else if (rowIdx % 2 == 1) {
                        canvas.drawRect(rowRect, zebraPaint)
                    }
                    canvas.drawLine(colLeft, yTop + rowHeight, colRight, yTop + rowHeight, borderPaint)

                    val baselineY = yTop + 14f
                    val badgePaint = when {
                        guest.isUnassigned -> unassignedBadgePaint
                        isVisit -> visitBadgePaint
                        isOccupied -> occupiedBadgePaint
                        else -> seatBadgePaint
                    }
                    canvas.drawText(guest.seatLabel, colLeft + 8f, baselineY, badgePaint)
                    val maxNameWidth = (colWidth - 108f).coerceAtLeast(40f)
                    val displayName = truncateToWidth(guest.name, namePaint, maxNameWidth)
                    canvas.drawText(displayName, colLeft + 58f, baselineY, namePaint)
                    val typeLabel = when {
                        isVisit -> "Visita"
                        isOccupied -> "Ocupada"
                        else -> "Amigos"
                    }
                    sidePaint.color = Color.parseColor(
                        when {
                            isVisit -> "#6D28D9"
                            isOccupied -> "#B91C1C"
                            else -> "#15803D"
                        }
                    )
                    canvas.drawText(typeLabel, colRight - 8f, baselineY, sidePaint)
                }

                val tableHeight = headerHeight + (end - start) * rowHeight
                canvas.drawRoundRect(
                    RectF(colLeft, tableTop, colRight, tableTop + tableHeight),
                    4f,
                    4f,
                    borderPaint
                )
            }

            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#64748B")
                textSize = 8.5f
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText("Página $pageNumber de ${1 + chunks.size}", PAGE_WIDTH_PT - marginX, PAGE_HEIGHT_PT - 22f, footerPaint)
            document.finishPage(page)
        }
    }

    private fun truncateToWidth(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var trimmed = text
        while (trimmed.length > 1 && paint.measureText("$trimmed…") > maxWidth) {
            trimmed = trimmed.dropLast(1)
        }
        return "$trimmed…"
    }

    private fun drawPrintSeat(
        canvas: Canvas,
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        label: String,
        status: SeatStatus,
        friendName: String? = null
    ) {
        val (fillHex, strokeHex, textHex) = when (status) {
            SeatStatus.AVAILABLE -> Triple("#DBEAFE", "#1E40AF", "#1E3A8A")
            SeatStatus.OCCUPIED -> Triple("#EF4444", "#991B1B", "#FFFFFF")
            SeatStatus.FRIENDS -> Triple("#16A34A", "#166534", "#FFFFFF")
            SeatStatus.VISIT -> Triple("#8B5CF6", "#5B21B6", "#FFFFFF")
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(fillHex) }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.9f
            color = Color.parseColor(strokeHex)
        }
        val backrest = RectF(x + width * 0.1f, y, x + width * 0.9f, y + height * 0.42f)
        val body = RectF(x, y + height * 0.30f, x + width, y + height)

        canvas.drawRoundRect(backrest, 3f, 3f, fillPaint)
        canvas.drawRoundRect(backrest, 3f, 3f, strokePaint)
        canvas.drawRoundRect(body, 3.5f, 3.5f, fillPaint)
        canvas.drawRoundRect(body, 3.5f, 3.5f, strokePaint)

        val cleanFriendName = friendName?.takeIf { status.supportsGuestName && it.isNotBlank() }
        if (cleanFriendName != null) {
            val numberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor(
                    when (status) {
                        SeatStatus.VISIT -> "#EDE9FE"
                        SeatStatus.OCCUPIED -> "#FEE2E2"
                        else -> "#DCFCE7"
                    }
                )
                textSize = 4.6f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(label, x + width / 2f, backrest.centerY() + 1.4f, numberPaint)

            val shortName = AuditoriumConfig.shortFriendLabel(cleanFriendName, 6)
            val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor(textHex)
                textSize = 5.4f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val maxNameW = (width - 2.5f).coerceAtLeast(8f)
            if (namePaint.measureText(shortName) > maxNameW) {
                namePaint.textSize = 4.6f
            }
            canvas.drawText(truncateToWidth(shortName, namePaint, maxNameW), x + width / 2f, body.centerY() + 2.1f, namePaint)
        } else {
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor(textHex)
                textSize = 7.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(label, x + width / 2f, body.centerY() + 2.8f, textPaint)
        }
    }
}
