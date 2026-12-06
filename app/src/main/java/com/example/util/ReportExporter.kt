package com.example.util

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.data.model.AttendanceRecord
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ReportExporter {

    private val dateFormatter = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)

    fun writeAttendanceCsv(
        context: Context,
        uri: Uri,
        records: List<AttendanceRecord>,
    ): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { writer ->
            writer.appendLine("Matric Number,Student Name,Course,Classroom,Method,Status,Risk Level,Risk Score,BLE Detected,Biometric Verified,Timestamp")
            records.forEach { rec ->
                val ts = rec.createdAt?.toDate()?.let { dateFormatter.format(it) } ?: "Pending"
                val safeName = "\"${rec.studentName.replace("\"", "\"\"")}\""
                writer.appendLine(
                    "${rec.studentMatric},$safeName,${rec.courseCode},${rec.classroomCode},${rec.verificationMethod},${rec.status},${rec.riskLevel},${rec.riskScore},${rec.bleDetected},${rec.biometricVerified},$ts",
                )
            }
        } ?: error("Unable to open destination file for CSV export.")
    }

    fun writeAttendancePdf(
        context: Context,
        uri: Uri,
        reportTitle: String,
        subtitle: String,
        records: List<AttendanceRecord>,
    ): Result<Unit> = runCatching {
        val pdf = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val emeraldPaint = Paint().apply { color = Color.rgb(0, 91, 43) }
        val goldPaint = Paint().apply {
            color = Color.rgb(214, 162, 58)
            strokeWidth = 2f
        }
        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 15f
            isFakeBoldText = true
        }
        val subTitlePaint = Paint().apply {
            color = Color.rgb(248, 245, 237)
            textSize = 10f
        }
        val bodyPaint = Paint().apply {
            color = Color.rgb(23, 23, 23)
            textSize = 9.5f
        }
        val headerPaint = Paint().apply {
            color = Color.rgb(0, 91, 43)
            textSize = 10f
            isFakeBoldText = true
        }

        var pageNumber = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = page.canvas

        fun drawHeader() {
            canvas.drawRect(0f, 0f, pageWidth.toFloat(), 76f, emeraldPaint)
            canvas.drawText("FEDERAL UNIVERSITY DUTSE — SMART ATTENDANCE REPORT", 32f, 32f, titlePaint)
            canvas.drawText("$reportTitle • $subtitle", 32f, 52f, subTitlePaint)
            canvas.drawLine(0f, 76f, pageWidth.toFloat(), 76f, goldPaint)
            canvas.drawText("Matric No.", 32f, 102f, headerPaint)
            canvas.drawText("Student Name", 145f, 102f, headerPaint)
            canvas.drawText("Course", 295f, 102f, headerPaint)
            canvas.drawText("Status", 365f, 102f, headerPaint)
            canvas.drawText("Risk", 460f, 102f, headerPaint)
            canvas.drawText("Time", 510f, 102f, headerPaint)
        }

        drawHeader()
        var y = 122f
        val timeFmt = SimpleDateFormat("HH:mm", Locale.US)

        records.forEach { rec ->
            if (y > pageHeight - 50) {
                pdf.finishPage(page)
                pageNumber++
                page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                canvas = page.canvas
                drawHeader()
                y = 122f
            }
            val timeStr = rec.createdAt?.toDate()?.let { timeFmt.format(it) } ?: "--:--"
            canvas.drawText(rec.studentMatric.take(18), 32f, y, bodyPaint)
            canvas.drawText(rec.studentName.take(24), 145f, y, bodyPaint)
            canvas.drawText(rec.courseCode.take(10), 295f, y, bodyPaint)
            canvas.drawText(rec.status.take(15), 365f, y, bodyPaint)
            canvas.drawText(rec.riskLevel, 460f, y, bodyPaint)
            canvas.drawText(timeStr, 510f, y, bodyPaint)
            y += 18f
        }

        canvas.drawText(
            "Generated ${dateFormatter.format(Date())} • Total Records: ${records.size} • Dept. of Cyber Security, FUD",
            32f,
            (pageHeight - 24).toFloat(),
            bodyPaint,
        )
        pdf.finishPage(page)

        context.contentResolver.openOutputStream(uri)?.use { out ->
            pdf.writeTo(out)
        } ?: error("Unable to open destination file for PDF export.")
        pdf.close()
    }

    fun printAttendanceSheet(
        context: Context,
        jobName: String,
        title: String,
        records: List<AttendanceRecord>,
    ) {
        val rowsHtml = records.joinToString("") { rec ->
            val ts = rec.createdAt?.toDate()?.let { dateFormatter.format(it) } ?: "Pending"
            "<tr><td>${escapeHtml(rec.studentMatric)}</td><td>${escapeHtml(rec.studentName)}</td>" +
                "<td>${escapeHtml(rec.courseCode)}</td><td>${escapeHtml(rec.status)}</td>" +
                "<td>${escapeHtml(rec.riskLevel)}</td><td>$ts</td></tr>"
        }
        val html = """
            <html><head><style>
              body { font-family: sans-serif; color: #171717; padding: 24px; }
              h1 { color: #005B2B; font-size: 18px; margin-bottom: 4px; }
              p { color: #555; font-size: 12px; border-bottom: 2px solid #D6A23A; padding-bottom: 8px; }
              table { width: 100%; border-collapse: collapse; font-size: 11px; margin-top: 12px; }
              th { background: #005B2B; color: #FFFFFF; text-align: left; padding: 6px; }
              td { border-bottom: 1px solid #DDD; padding: 6px; }
            </style></head><body>
              <h1>Federal University Dutse — Official Attendance Sheet</h1>
              <p>${escapeHtml(title)} • Generated ${dateFormatter.format(Date())}</p>
              <table>
                <tr><th>Matric No.</th><th>Student</th><th>Course</th><th>Status</th><th>Risk</th><th>Time</th></tr>
                $rowsHtml
              </table>
            </body></html>
        """.trimIndent()

        val webView = WebView(context)
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String) {
                val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
                val adapter = view.createPrintDocumentAdapter(jobName)
                printManager.print(jobName, adapter, PrintAttributes.Builder().build())
            }
        }
        webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
    }

    private fun escapeHtml(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
}
