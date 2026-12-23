package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.example.R
import com.example.data.local.AppSettings
import com.example.data.local.entity.AttendanceSummary
import com.example.data.local.entity.StudentRecapRow

data class PdfReportPayload(
    val title: String,
    val periodLabel: String,
    val classLabel: String,
    val subjectLabel: String,
    val teacherLabel: String,
    val summary: AttendanceSummary,
    val rows: List<StudentRecapRow>,
    val settings: AppSettings
)

/**
 * Generates clean, print-ready A4 PDF attendance reports using Android PdfDocument API.
 */
object PdfReportGenerator {
    private const val PAGE_WIDTH = 595 // A4 width in pt
    private const val PAGE_HEIGHT = 842 // A4 height in pt
    private const val MARGIN_X = 36f
    private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN_X * 2

    fun suggestedFileName(periodLabel: String): String {
        val clean = periodLabel.replace(Regex("[^a-zA-Z0-9]+"), "_").take(24)
        return "Laporan_Absensi_eSmapa_${clean}_${DateUtils.fileTimestamp()}.pdf"
    }

    fun exportToUri(
        context: Context,
        uri: Uri,
        payload: PdfReportPayload
    ): Result<Unit> = runCatching {
        val pdfDocument = PdfDocument()
        val logoBitmap = loadSchoolLogo(context, payload.settings.logoPath)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 0.8f
            style = Paint.Style.STROKE
        }

        val rowsPerFirstPage = 16
        val rowsPerNextPage = 26

        val chunks = mutableListOf<List<StudentRecapRow>>()
        if (payload.rows.isEmpty()) {
            chunks.add(emptyList())
        } else {
            val first = payload.rows.take(rowsPerFirstPage)
            chunks.add(first)
            var index = rowsPerFirstPage
            while (index < payload.rows.size) {
                chunks.add(payload.rows.subList(index, minOf(index + rowsPerNextPage, payload.rows.size)))
                index += rowsPerNextPage
            }
        }

        var rowCounter = 1
        chunks.forEachIndexed { pageIndex, pageRows ->
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageIndex + 1).create()
            val page = pdfDocument.startPage(pageInfo)
            val canvas = page.canvas

            var y = 34f
            if (pageIndex == 0) {
                y = drawHeader(canvas, paint, linePaint, logoBitmap, payload, y)
                y = drawMetaBlock(canvas, paint, linePaint, payload, y + 12f)
                y = drawSummaryCards(canvas, paint, payload.summary, y + 14f)
                y += 16f
            } else {
                paint.color = Color.parseColor("#154D96")
                paint.textSize = 11f
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                canvas.drawText("e-Smapa • ${payload.title} (Lanjutan)", MARGIN_X, y + 10f, paint)
                paint.color = Color.parseColor("#64748B")
                paint.textSize = 9f
                paint.typeface = Typeface.DEFAULT
                canvas.drawText(payload.settings.schoolName, PAGE_WIDTH - MARGIN_X - paint.measureText(payload.settings.schoolName), y + 10f, paint)
                canvas.drawLine(MARGIN_X, y + 18f, PAGE_WIDTH - MARGIN_X, y + 18f, linePaint)
                y += 30f
            }

            y = drawTableHeader(canvas, paint, y)
            if (pageRows.isEmpty()) {
                paint.color = Color.parseColor("#64748B")
                paint.textSize = 10f
                paint.typeface = Typeface.DEFAULT
                canvas.drawText(
                    "Tidak ada data absensi pada filter yang dipilih.",
                    MARGIN_X + 12f,
                    y + 24f,
                    paint
                )
                y += 40f
            } else {
                pageRows.forEachIndexed { idx, row ->
                    val isStripe = idx % 2 == 1
                    y = drawTableRow(canvas, paint, linePaint, rowCounter++, row, y, isStripe)
                }
            }

            if (pageIndex == chunks.lastIndex) {
                val signatureY = maxOf(y + 26f, PAGE_HEIGHT - 120f)
                if (signatureY + 86f < PAGE_HEIGHT - 24f) {
                    drawSignatureBlock(canvas, paint, payload, signatureY)
                }
            }

            drawFooter(canvas, paint, pageIndex + 1, chunks.size)
            pdfDocument.finishPage(page)
        }

        val outputStream = context.contentResolver.openOutputStream(uri)
            ?: error("Tidak dapat membuka lokasi tujuan untuk menyimpan PDF.")
        outputStream.use { pdfDocument.writeTo(it) }
        pdfDocument.close()
        logoBitmap?.recycle()
    }

    private fun drawHeader(
        canvas: Canvas,
        paint: Paint,
        linePaint: Paint,
        logo: Bitmap?,
        payload: PdfReportPayload,
        startY: Float
    ): Float {
        val logoSize = 54f
        if (logo != null) {
            val dest = RectF(MARGIN_X, startY, MARGIN_X + logoSize, startY + logoSize)
            canvas.drawBitmap(logo, null, dest, paint)
        }

        val textX = MARGIN_X + if (logo != null) logoSize + 14f else 0f
        paint.color = Color.parseColor("#154D96")
        paint.textSize = 11f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("e-SMAPA • SISTEM ABSENSI SISWA DIGITAL", textX, startY + 13f, paint)

        paint.color = Color.parseColor("#0F172A")
        paint.textSize = 16f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText(payload.settings.schoolName.uppercase(), textX, startY + 32f, paint)

        paint.color = Color.parseColor("#475569")
        paint.textSize = 9.5f
        paint.typeface = Typeface.DEFAULT
        canvas.drawText(payload.settings.schoolAddress, textX, startY + 46f, paint)

        val ruleY = startY + logoSize + 10f
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#154D96")
            strokeWidth = 2.4f
        }
        canvas.drawLine(MARGIN_X, ruleY, PAGE_WIDTH - MARGIN_X, ruleY, accentPaint)
        canvas.drawLine(MARGIN_X, ruleY + 3f, PAGE_WIDTH - MARGIN_X, ruleY + 3f, linePaint)

        paint.color = Color.parseColor("#0F172A")
        paint.textSize = 13.5f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        val titleWidth = paint.measureText(payload.title.uppercase())
        canvas.drawText(
            payload.title.uppercase(),
            (PAGE_WIDTH - titleWidth) / 2f,
            ruleY + 24f,
            paint
        )
        return ruleY + 30f
    }

    private fun drawMetaBlock(
        canvas: Canvas,
        paint: Paint,
        linePaint: Paint,
        payload: PdfReportPayload,
        startY: Float
    ): Float {
        val boxHeight = 62f
        val bgRect = RectF(MARGIN_X, startY, PAGE_WIDTH - MARGIN_X, startY + boxHeight)
        paint.color = Color.parseColor("#F4F7FB")
        paint.style = Paint.Style.FILL
        canvas.drawRoundRect(bgRect, 6f, 6f, paint)
        canvas.drawRoundRect(bgRect, 6f, 6f, linePaint)

        val col1Label = MARGIN_X + 12f
        val col1Val = MARGIN_X + 94f
        val col2Label = PAGE_WIDTH / 2f + 10f
        val col2Val = PAGE_WIDTH / 2f + 88f

        fun drawPair(lx: Float, vx: Float, rowY: Float, label: String, value: String) {
            paint.color = Color.parseColor("#64748B")
            paint.textSize = 9.2f
            paint.typeface = Typeface.DEFAULT
            canvas.drawText(label, lx, rowY, paint)
            paint.color = Color.parseColor("#0F172A")
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText(": ${truncate(value, 28)}", vx, rowY, paint)
        }

        drawPair(col1Label, col1Val, startY + 20f, "Periode", payload.periodLabel)
        drawPair(col1Label, col1Val, startY + 36f, "Kelas", payload.classLabel)
        drawPair(col1Label, col1Val, startY + 52f, "Tahun Ajaran", payload.settings.academicYear)

        drawPair(col2Label, col2Val, startY + 20f, "Mata Pelajaran", payload.subjectLabel)
        drawPair(col2Label, col2Val, startY + 36f, "Guru Pengampu", payload.teacherLabel)
        drawPair(col2Label, col2Val, startY + 52f, "Dicetak", DateUtils.formatTimestamp())

        return startY + boxHeight
    }

    private fun drawSummaryCards(
        canvas: Canvas,
        paint: Paint,
        summary: AttendanceSummary,
        startY: Float
    ): Float {
        val items = listOf(
            Triple("HADIR", summary.hadir.toString(), "#16A34A" to "#DCFCE7"),
            Triple("IZIN", summary.izin.toString(), "#0284C7" to "#E0F2FE"),
            Triple("SAKIT", summary.sakit.toString(), "#D97706" to "#FEF3C7"),
            Triple("ALPA", summary.alpa.toString(), "#DC2626" to "#FEE2E2"),
            Triple("KEHADIRAN", DateUtils.formatPercent(summary.percentage), "#154D96" to "#DCE9FC")
        )
        val gap = 8f
        val cardWidth = (CONTENT_WIDTH - gap * (items.size - 1)) / items.size
        val cardHeight = 46f

        items.forEachIndexed { idx, (label, value, colors) ->
            val left = MARGIN_X + idx * (cardWidth + gap)
            val rect = RectF(left, startY, left + cardWidth, startY + cardHeight)
            paint.color = Color.parseColor(colors.second)
            paint.style = Paint.Style.FILL
            canvas.drawRoundRect(rect, 6f, 6f, paint)

            paint.color = Color.parseColor(colors.first)
            paint.textSize = 15f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            val vw = paint.measureText(value)
            canvas.drawText(value, left + (cardWidth - vw) / 2f, startY + 25f, paint)

            paint.textSize = 7.8f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            val lw = paint.measureText(label)
            canvas.drawText(label, left + (cardWidth - lw) / 2f, startY + 38f, paint)
        }
        return startY + cardHeight
    }

    // Column widths sum to 523pt
    private val colWidths = floatArrayOf(28f, 76f, 165f, 66f, 34f, 34f, 34f, 34f, 52f)
    private val colHeaders = arrayOf("No", "NISN/NIS", "Nama Siswa", "Kelas", "H", "I", "S", "A", "%")

    private fun drawTableHeader(canvas: Canvas, paint: Paint, startY: Float): Float {
        val h = 24f
        paint.color = Color.parseColor("#154D96")
        paint.style = Paint.Style.FILL
        canvas.drawRect(MARGIN_X, startY, PAGE_WIDTH - MARGIN_X, startY + h, paint)

        paint.color = Color.WHITE
        paint.textSize = 8.8f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        var x = MARGIN_X
        colWidths.forEachIndexed { idx, w ->
            val text = colHeaders[idx]
            val tx = if (idx == 2) x + 6f else x + (w - paint.measureText(text)) / 2f
            canvas.drawText(text, tx, startY + 15.5f, paint)
            x += w
        }
        return startY + h
    }

    private fun drawTableRow(
        canvas: Canvas,
        paint: Paint,
        linePaint: Paint,
        index: Int,
        row: StudentRecapRow,
        startY: Float,
        striped: Boolean
    ): Float {
        val h = 21f
        if (striped) {
            paint.color = Color.parseColor("#F8FAFE")
            paint.style = Paint.Style.FILL
            canvas.drawRect(MARGIN_X, startY, PAGE_WIDTH - MARGIN_X, startY + h, paint)
        }
        canvas.drawLine(MARGIN_X, startY + h, PAGE_WIDTH - MARGIN_X, startY + h, linePaint)

        val cells = arrayOf(
            index.toString(),
            truncate(row.nisn, 12),
            truncate(row.fullName, 29),
            truncate(row.className, 11),
            row.hadir.toString(),
            row.izin.toString(),
            row.sakit.toString(),
            row.alpa.toString(),
            DateUtils.formatPercent(row.percentage)
        )

        paint.color = Color.parseColor("#0F172A")
        paint.textSize = 8.5f
        paint.typeface = Typeface.DEFAULT
        var x = MARGIN_X
        colWidths.forEachIndexed { idx, w ->
            val text = cells[idx]
            if (idx == 8) {
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                paint.color = if (row.percentage >= 85f) Color.parseColor("#15803D") else Color.parseColor("#B45309")
            } else if (idx == 2) {
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                paint.color = Color.parseColor("#0F172A")
            } else {
                paint.typeface = Typeface.DEFAULT
                paint.color = Color.parseColor("#334155")
            }
            val tx = if (idx == 2) x + 6f else x + (w - paint.measureText(text)) / 2f
            canvas.drawText(text, tx, startY + 14f, paint)
            x += w
        }
        return startY + h
    }

    private fun drawSignatureBlock(
        canvas: Canvas,
        paint: Paint,
        payload: PdfReportPayload,
        startY: Float
    ) {
        val x = PAGE_WIDTH - MARGIN_X - 180f
        paint.color = Color.parseColor("#334155")
        paint.textSize = 9.5f
        paint.typeface = Typeface.DEFAULT
        canvas.drawText("Semarang, ${DateUtils.isoToDisplayShort(DateUtils.todayIso())}", x, startY, paint)
        canvas.drawText("Guru Pengampu / Pencetak,", x, startY + 14f, paint)

        paint.color = Color.parseColor("#0F172A")
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        val signer = payload.teacherLabel.takeIf { it != "Semua Guru" } ?: payload.settings.teacherName
        canvas.drawText(signer, x, startY + 60f, paint)
    }

    private fun drawFooter(canvas: Canvas, paint: Paint, pageNum: Int, totalPages: Int) {
        paint.color = Color.parseColor("#94A3B8")
        paint.textSize = 8f
        paint.typeface = Typeface.DEFAULT
        canvas.drawText("Dokumen dibuat otomatis oleh aplikasi e-Smapa (Offline Room Database)", MARGIN_X, PAGE_HEIGHT - 18f, paint)
        val pText = "Halaman $pageNum / $totalPages"
        canvas.drawText(pText, PAGE_WIDTH - MARGIN_X - paint.measureText(pText), PAGE_HEIGHT - 18f, paint)
    }

    private fun loadSchoolLogo(context: Context, @Suppress("UNUSED_PARAMETER") logoPath: String): Bitmap? {
        return runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.logo_smapa_shield)
        }.getOrNull()
    }

    private fun truncate(text: String, maxLen: Int): String {
        return if (text.length <= maxLen) text else text.take(maxLen - 1) + "…"
    }
}
