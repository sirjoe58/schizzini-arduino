package com.arduinobeach.app

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ExcelExporter {
    // Genera un report CSV UTF-8 con separatore ';' compatibile direttamente con Excel
    // (senza dipendenze pesanti come Apache POI, cosi' il build su GitHub e' rapido e leggero).
    fun generateExcel(
        context: Context,
        logs: List<AuditLogEntry>,
        eventiCsv: String,
        giorniCsv: String
    ): File {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, "arduino_beach_report.csv")
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ITALY)

        val sb = StringBuilder()
        sb.appendLine("=== REGISTRO APP ===")
        sb.appendLine("DataOra;Operatore;Modalita;Azione;Dettagli;Stato")
        logs.forEach { entry ->
            val dateStr = fmt.format(Date(entry.timestamp))
            sb.appendLine("$dateStr;${clean(entry.operator)};${clean(entry.mode)};${clean(entry.action)};${clean(entry.details)};${clean(entry.state)}")
        }

        if (eventiCsv.isNotBlank()) {
            sb.appendLine()
            sb.appendLine("=== EVENTI CENTRALINA ===")
            sb.appendLine(eventiCsv.trim())
        }

        if (giorniCsv.isNotBlank()) {
            sb.appendLine()
            sb.appendLine("=== GIORNI CENTRALINA ===")
            sb.appendLine(giorniCsv.trim())
        }

        file.writeText(sb.toString(), Charsets.UTF_8)
        return file
    }

    private fun clean(value: String): String = value.replace(";", ",").replace("\n", " ")

    fun shareOrPrintExcel(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Condividi o apri report Excel").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }
}
