package ro.solarcasa.ui

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import java.io.File

/** Grouped bars for the PDF report: the same data as the chart on the screen. */
data class PdfChart(val labels: List<String>, val first: Pair<String, List<Double>>, val second: Pair<String, List<Double>>)

/**
 * Writes a report (A4 PDF or CSV) and opens the Android share sheet (download, e-mail, Drive …).
 * In the PDF, a tab in a line starts a new table column, and long lines continue on the next line.
 * Every PDF has the same parts: title, lines with a table, and a chart of the same data (Etapa 8, problema 4.5).
 * With [emailTo], e-mail apps get the recipient and the body (26_common_intents: ACTION_SEND).
 */
object ReportExport {
    private const val WIDTH = 595
    private const val HEIGHT = 842
    private const val MARGIN = 40f
    private const val COLUMN = 170f
    private const val LINE = 17f
    private const val CHART = 170f

    fun sharePdf(
        context: Context,
        fileName: String,
        title: String,
        lines: List<String>,
        chart: PdfChart,
        emailTo: String? = null,
        body: String? = null,
    ) {
        val doc = PdfDocument()
        val text = Paint().apply { textSize = 11f; isAntiAlias = true }
        val heading = Paint().apply { textSize = 16f; isFakeBoldText = true; isAntiAlias = true }
        var number = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(WIDTH, HEIGHT, number).create())
        page.canvas.drawText(title, MARGIN, 60f, heading)
        var y = 92f
        fun space(needed: Float) {
            if (y + needed <= HEIGHT - MARGIN) return
            doc.finishPage(page)
            page = doc.startPage(PdfDocument.PageInfo.Builder(WIDTH, HEIGHT, ++number).create())
            y = 60f
        }
        lines.flatMap { if ('\t' in it) listOf(it) else wrap(it, WIDTH - 2 * MARGIN, text::measureText) }.forEach { line ->
            space(LINE)
            line.split('\t').forEachIndexed { i, cell -> page.canvas.drawText(cell, MARGIN + i * COLUMN, y, text) }
            y += LINE
        }
        space(CHART + 50)
        drawChart(page.canvas, chart, y + 10, text)
        doc.finishPage(page)
        val file = reportFile(context, fileName)
        file.outputStream().use(doc::writeTo)
        doc.close()
        share(context, file, "application/pdf", title, emailTo, body)
    }

    fun shareCsv(context: Context, fileName: String, title: String, rows: List<List<String>>) {
        val file = reportFile(context, fileName)
        // The byte order mark tells spreadsheet programs that the text is UTF-8 (Romanian letters).
        file.writeText("\uFEFF" + csv(rows))
        share(context, file, "text/csv", title, null, null)
    }

    /** Semicolons, because the decimal separator in Romanian files is a comma. */
    fun csv(rows: List<List<String>>): String = rows.joinToString("\r\n", postfix = "\r\n") { row ->
        row.joinToString(";") { cell ->
            if (cell.any { it == ';' || it == '"' || it == '\n' }) "\"" + cell.replace("\"", "\"\"") + "\"" else cell
        }
    }

    /** Splits a line at spaces so that each part is at most [maxWidth] wide. */
    fun wrap(line: String, maxWidth: Float, measure: (String) -> Float): List<String> {
        val result = mutableListOf<String>()
        var current = ""
        line.split(' ').forEach { word ->
            val next = if (current.isEmpty()) word else "$current $word"
            if (current.isNotEmpty() && measure(next) > maxWidth) {
                result += current
                current = word
            } else {
                current = next
            }
        }
        return result + current
    }

    private fun drawChart(canvas: Canvas, chart: PdfChart, top: Float, text: Paint) {
        val series = listOf(chart.first to Color.rgb(0x7A, 0x59, 0x00), chart.second to Color.rgb(0x1E, 0x5B, 0x3A))
        val max = series.maxOf { it.first.second.max() }.coerceAtLeast(1.0)
        val bottom = top + CHART
        val group = (WIDTH - 2 * MARGIN) / chart.labels.size
        val fill = Paint()
        chart.labels.forEachIndexed { i, label ->
            val left = MARGIN + i * group
            series.forEachIndexed { s, (serie, color) ->
                val x = left + group * 0.1f + s * group * 0.4f
                fill.color = color
                canvas.drawRect(x, bottom - (serie.second[i] / max * (CHART - 20)).toFloat(), x + group * 0.36f, bottom, fill)
            }
            canvas.drawText(label, left + group * 0.15f, bottom + 14f, text)
        }
        canvas.drawLine(MARGIN, bottom, WIDTH - MARGIN, bottom, text)
        series.forEachIndexed { s, (serie, color) ->
            val x = MARGIN + s * 180f
            fill.color = color
            canvas.drawRect(x, bottom + 26f, x + 10f, bottom + 36f, fill)
            canvas.drawText(serie.first, x + 16f, bottom + 35f, text)
        }
    }

    private fun reportFile(context: Context, name: String) = File(File(context.cacheDir, "reports").apply { mkdirs() }, name)

    private fun share(context: Context, file: File, type: String, title: String, emailTo: String?, body: String?) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND)
            .setType(type)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_SUBJECT, title)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        if (emailTo != null) send.putExtra(Intent.EXTRA_EMAIL, arrayOf(emailTo)).putExtra(Intent.EXTRA_TEXT, body)
        context.startActivity(Intent.createChooser(send, title))
    }
}
