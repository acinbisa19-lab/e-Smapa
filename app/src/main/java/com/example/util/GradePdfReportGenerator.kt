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
import com.example.data.local.entity.GradeDetailRecord
import com.example.data.local.entity.GradeSummary
import com.example.data.local.entity.GradeType
import com.example.data.local.entity.StudentGradeRecapRow

enum class GradeExportScope(val label: String, val fileTag: String) {
    PER_SISWA("Siswa", "Siswa"),
    PER_KELAS("Kelas", "Kelas"),
    SEMUA("Semua", "Semua")
}

data class GradePdfReportPayload(
    val title: String,
    val periodLabel: String,
    val classLabel: String,
    val subjectLabel: String,
    val teacherLabel: String,
    val typeFilterLabel: String,
    val summary: GradeSummary,
    val rows: List<StudentGradeRecapRow>,
    val settings: AppSettings,
    val scope: GradeExportScope = GradeExportScope.SEMUA,
    val studentLabel: String = "Semua Siswa",
    val detailRecords: List<GradeDetailRecord> = emptyList()
)

/**
 * Generates clean, print-ready A4 PDF reports for student grades (T / UH / Ujian / Akhir).
 * Supports distinct export scopes: Per Siswa (detailed breakdown), Per Kelas, and Semuanya.
 */
object GradePdfReportGenerator {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_X = 36f
    private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN_X * 2

    private val colWidths = floatArrayOf(28f, 76f, 165f, 66f, 46f, 46f, 46f, 50f)
    private val colHeaders = arrayOf("No", "NISN/NIS", "Nama Siswa", "Kelas", "T", "UH", "Ujian", "Akhir")

    private val detailColWidths = floatArrayOf(26f, 68f, 44f, 118f, 112f, 45f, 110f)
    private val detailColHeaders = arrayOf("No", "Tanggal", "Kode", "Nama Penilaian", "Mata Pelajaran", "Nilai", "Catatan")

    fun suggestedFileName(
        periodLabel: String,
        scope: GradeExportScope = GradeExportScope.SEMUA,
        scopeDetail: String = ""
    ): String {
        val cleanDetail = scopeDetail.replace(Regex("[^a-zA-Z0-9]+"), "_").trim('_').take(20)
        val cleanPeriod = periodLabel.replace(Regex("[^a-zA-Z0-9]+"), "_").trim('_').take(18)
        val detailPart = if (cleanDetail.isNotEmpty() && scope != GradeExportScope.SEMUA) "_$cleanDetail" else ""
        return "Rekap_Penilaian_${scope.fileTag}${detailPart}_${cleanPeriod}_${DateUtils.fileTimestamp()}.pdf"
    }

    fun exportToUri(
        context: Context,
        uri: Uri,
        payload: GradePdfReportPayload
    ): Result<Unit> = runCatching {
        val pdfDocument = PdfDocument()
        val logoBitmap = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.logo_smapa_shield)
        }.getOrNull()

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 0.8f
            style = Paint.Style.STROKE
        }

        if (payload.scope == GradeExportScope.PER_SISWA) {
            renderPerStudentPages(pdfDocument, logoBitmap, paint, linePaint, payload)
        } else {
            val firstCount = 16
            val nextCount = 26
            val chunks = mutableListOf<List<StudentGradeRecapRow>>()
            if (payload.rows.isEmpty()) {
                chunks.add(emptyList())
            } else {
                chunks.add(payload.rows.take(firstCount))
                var idx = firstCount
                while (idx < payload.rows.size) {
                    chunks.add(payload.rows.subList(idx, minOf(idx + nextCount, payload.rows.size)))
                    idx += nextCount
                }
            }

            var counter = 1
            chunks.forEachIndexed { pageIndex, pageRows ->
                val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageIndex + 1).create()
                val page = pdfDocument.startPage(info)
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
                    canvas.drawLine(MARGIN_X, y + 18f, PAGE_WIDTH - MARGIN_X, y + 18f, linePaint)
                    y += 30f
                }

                y = drawTableHeader(canvas, paint, y)
                if (pageRows.isEmpty()) {
                    paint.color = Color.parseColor("#64748B")
                    paint.textSize = 10f
                    paint.typeface = Typeface.DEFAULT
                    canvas.drawText("Tidak ada data penilaian pada filter yang dipilih.", MARGIN_X + 12f, y + 24f, paint)
                    y += 40f
                } else {
                    pageRows.forEachIndexed { rowIdx, row ->
                        y = drawTableRow(canvas, paint, linePaint, counter++, row, y, rowIdx % 2 == 1)
                    }
                }

                if (pageIndex == chunks.lastIndex) {
                    val sigY = maxOf(y + 26f, PAGE_HEIGHT - 120f)
                    if (sigY + 86f < PAGE_HEIGHT - 24f) {
                        drawSignature(canvas, paint, payload, sigY)
                    }
                }

                drawFooter(canvas, paint, pageIndex + 1, chunks.size)
                pdfDocument.finishPage(page)
            }
        }

        val out = context.contentResolver.openOutputStream(uri)
            ?: error("Tidak dapat membuka lokasi tujuan untuk menyimpan PDF nilai.")
        out.use { pdfDocument.writeTo(it) }
        pdfDocument.close()
        logoBitmap?.recycle()
    }

    private fun renderPerStudentPages(
        pdfDocument: PdfDocument,
        logoBitmap: Bitmap?,
        paint: Paint,
        linePaint: Paint,
        payload: GradePdfReportPayload
    ) {
        val sortedDetails = payload.detailRecords.sortedWith(
            compareByDescending<GradeDetailRecord> { it.date }.thenBy { it.type }.thenBy { it.title }
        )
        val firstCount = 16
        val nextCount = 26
        val chunks = mutableListOf<List<GradeDetailRecord>>()
        if (sortedDetails.isEmpty()) {
            chunks.add(emptyList())
        } else {
            chunks.add(sortedDetails.take(firstCount))
            var idx = firstCount
            while (idx < sortedDetails.size) {
                chunks.add(sortedDetails.subList(idx, minOf(idx + nextCount, sortedDetails.size)))
                idx += nextCount
            }
        }

        var counter = 1
        chunks.forEachIndexed { pageIndex, pageRows ->
            val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageIndex + 1).create()
            val page = pdfDocument.startPage(info)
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
                canvas.drawLine(MARGIN_X, y + 18f, PAGE_WIDTH - MARGIN_X, y + 18f, linePaint)
                y += 30f
            }

            y = drawDetailTableHeader(canvas, paint, y)
            if (pageRows.isEmpty()) {
                paint.color = Color.parseColor("#64748B")
                paint.textSize = 10f
                paint.typeface = Typeface.DEFAULT
                canvas.drawText("Belum ada rincian nilai untuk siswa ini pada filter yang dipilih.", MARGIN_X + 12f, y + 24f, paint)
                y += 40f
            } else {
                pageRows.forEachIndexed { rowIdx, rec ->
                    y = drawDetailTableRow(canvas, paint, linePaint, counter++, rec, y, rowIdx % 2 == 1)
                }
            }

            if (pageIndex == chunks.lastIndex) {
                val sigY = maxOf(y + 26f, PAGE_HEIGHT - 120f)
                if (sigY + 86f < PAGE_HEIGHT - 24f) {
                    drawSignature(canvas, paint, payload, sigY)
                }
            }

            drawFooter(canvas, paint, pageIndex + 1, chunks.size)
            pdfDocument.finishPage(page)
        }
    }

    private fun drawDetailTableHeader(canvas: Canvas, paint: Paint, startY: Float): Float {
        val h = 24f
        paint.color = Color.parseColor("#154D96")
        paint.style = Paint.Style.FILL
        canvas.drawRect(MARGIN_X, startY, PAGE_WIDTH - MARGIN_X, startY + h, paint)

        paint.color = Color.WHITE
        paint.textSize = 8.4f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        var x = MARGIN_X
        detailColWidths.forEachIndexed { idx, w ->
            val text = detailColHeaders[idx]
            val tx = if (idx in listOf(3, 4, 6)) x + 5f else x + (w - paint.measureText(text)) / 2f
            canvas.drawText(text, tx, startY + 15.5f, paint)
            x += w
        }
        return startY + h
    }

    private fun drawDetailTableRow(
        canvas: Canvas,
        paint: Paint,
        linePaint: Paint,
        no: Int,
        rec: GradeDetailRecord,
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

        val gType = GradeType.fromNameOrCode(rec.type)
        val cells = arrayOf(
            no.toString(),
            DateUtils.isoToDisplayShort(rec.date),
            gType.code,
            truncate(rec.title, 22),
            truncate(rec.subjectName, 20),
            GradeCsvTemplateManager.formatScore(rec.score),
            truncate(rec.note.ifBlank { "-" }, 20)
        )

        paint.textSize = 8.2f
        var x = MARGIN_X
        detailColWidths.forEachIndexed { idx, w ->
            val text = cells[idx]
            if (idx == 5) {
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                paint.color = if (rec.score < 78.0) Color.parseColor("#DC2626") else Color.parseColor("#15803D")
            } else {
                paint.typeface = Typeface.DEFAULT
                paint.color = if (idx == 3) Color.parseColor("#0F172A") else Color.parseColor("#334155")
            }
            val tx = if (idx in listOf(3, 4, 6)) x + 5f else x + (w - paint.measureText(text)) / 2f
            canvas.drawText(text, tx, startY + 14f, paint)
            x += w
        }
        return startY + h
    }

    private fun drawHeader(
        canvas: Canvas,
        paint: Paint,
        linePaint: Paint,
        logo: Bitmap?,
        payload: GradePdfReportPayload,
        startY: Float
    ): Float {
        val logoSize = 54f
        if (logo != null) {
            canvas.drawBitmap(logo, null, RectF(MARGIN_X, startY, MARGIN_X + logoSize, startY + logoSize), paint)
        }
        val textX = MARGIN_X + if (logo != null) logoSize + 14f else 0f
        paint.color = Color.parseColor("#154D96")
        paint.textSize = 11f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("e-SMAPA • REKAP PENILAIAN SISWA", textX, startY + 13f, paint)

        paint.color = Color.parseColor("#0F172A")
        paint.textSize = 16f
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
        val tw = paint.measureText(payload.title.uppercase())
        canvas.drawText(payload.title.uppercase(), (PAGE_WIDTH - tw) / 2f, ruleY + 24f, paint)
        return ruleY + 30f
    }

    private fun drawMetaBlock(
        canvas: Canvas,
        paint: Paint,
        linePaint: Paint,
        payload: GradePdfReportPayload,
        startY: Float
    ): Float {
        val h = 62f
        val rect = RectF(MARGIN_X, startY, PAGE_WIDTH - MARGIN_X, startY + h)
        paint.color = Color.parseColor("#F4F7FB")
        paint.style = Paint.Style.FILL
        canvas.drawRoundRect(rect, 6f, 6f, paint)
        canvas.drawRoundRect(rect, 6f, 6f, linePaint)

        fun pair(lx: Float, vx: Float, y: Float, label: String, valText: String) {
            paint.color = Color.parseColor("#64748B")
            paint.textSize = 9.2f
            paint.typeface = Typeface.DEFAULT
            canvas.drawText(label, lx, y, paint)
            paint.color = Color.parseColor("#0F172A")
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText(": ${truncate(valText, 27)}", vx, y, paint)
        }

        val l1 = MARGIN_X + 12f
        val v1 = MARGIN_X + 90f
        val l2 = PAGE_WIDTH / 2f + 10f
        val v2 = PAGE_WIDTH / 2f + 92f

        pair(l1, v1, startY + 20f, "Cakupan", payload.scope.label)
        pair(l1, v1, startY + 36f, if (payload.scope == GradeExportScope.PER_SISWA) "Siswa" else "Kelas", if (payload.scope == GradeExportScope.PER_SISWA) payload.studentLabel else payload.classLabel)
        pair(l1, v1, startY + 52f, "Periode", payload.periodLabel)

        pair(l2, v2, startY + 20f, "Mata Pelajaran", payload.subjectLabel)
        pair(l2, v2, startY + 36f, "Guru Pengampu", payload.teacherLabel)
        pair(l2, v2, startY + 52f, "Jenis Nilai", payload.typeFilterLabel)

        return startY + h
    }

    private fun drawSummaryCards(
        canvas: Canvas,
        paint: Paint,
        summary: GradeSummary,
        startY: Float
    ): Float {
        val items = listOf(
            Triple("RATA-RATA T", GradeCsvTemplateManager.formatScore(summary.avgTugas), "#0284C7" to "#E0F2FE"),
            Triple("RATA-RATA UH", GradeCsvTemplateManager.formatScore(summary.avgUH), "#D97706" to "#FEF3C7"),
            Triple("RATA-RATA UJIAN", GradeCsvTemplateManager.formatScore(summary.avgUjian), "#4F46E5" to "#E0E7FF"),
            Triple(
                "RATA-RATA AKHIR",
                GradeCsvTemplateManager.formatScore(summary.avgOverall),
                summary.avgOverall.let { avg ->
                    if (avg != null && avg < 78.0) "#DC2626" to "#FEE2E2" else "#154D96" to "#DCE9FC"
                }
            )
        )
        val gap = 10f
        val cardW = (CONTENT_WIDTH - gap * (items.size - 1)) / items.size
        val cardH = 46f

        items.forEachIndexed { idx, (label, value, colors) ->
            val left = MARGIN_X + idx * (cardW + gap)
            val rect = RectF(left, startY, left + cardW, startY + cardH)
            paint.color = Color.parseColor(colors.second)
            paint.style = Paint.Style.FILL
            canvas.drawRoundRect(rect, 6f, 6f, paint)

            paint.color = Color.parseColor(colors.first)
            paint.textSize = 16f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText(value, left + (cardW - paint.measureText(value)) / 2f, startY + 25f, paint)

            paint.textSize = 7.8f
            canvas.drawText(label, left + (cardW - paint.measureText(label)) / 2f, startY + 38f, paint)
        }
        return startY + cardH
    }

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
        no: Int,
        row: StudentGradeRecapRow,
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
            no.toString(),
            truncate(row.nisn, 12),
            truncate(row.fullName, 29),
            truncate(row.className, 11),
            GradeCsvTemplateManager.formatScore(row.avgTugas),
            GradeCsvTemplateManager.formatScore(row.avgUH),
            GradeCsvTemplateManager.formatScore(row.avgUjian),
            GradeCsvTemplateManager.formatScore(row.finalScore)
        )

        paint.textSize = 8.5f
        var x = MARGIN_X
        colWidths.forEachIndexed { idx, w ->
            val text = cells[idx]
            if (idx == 7) {
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                val finalScore = row.finalScore
                paint.color = when {
                    finalScore == null -> Color.parseColor("#64748B")
                    finalScore < 78.0 -> Color.parseColor("#DC2626")
                    else -> Color.parseColor("#15803D")
                }
            } else {
                paint.typeface = Typeface.DEFAULT
                paint.color = if (idx == 2) Color.parseColor("#0F172A") else Color.parseColor("#334155")
            }
            val tx = if (idx == 2) x + 6f else x + (w - paint.measureText(text)) / 2f
            canvas.drawText(text, tx, startY + 14f, paint)
            x += w
        }
        return startY + h
    }

    private fun drawSignature(
        canvas: Canvas,
        paint: Paint,
        payload: GradePdfReportPayload,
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

    private fun truncate(text: String, maxLen: Int): String {
        return if (text.length <= maxLen) text else text.take(maxLen - 1) + "…"
    }
}
