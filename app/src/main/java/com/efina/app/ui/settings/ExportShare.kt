package com.efina.app.ui.settings

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.efina.app.data.remote.dto.ExportTransactionDto
import com.efina.app.data.remote.dto.UserExportDto
import kotlinx.serialization.json.Json
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Export sharing, mirroring web Settings.
 *
 * JSON: the full `GET user/export` dump. The repository already encodes it to
 * a String (RepositoryImpl.getUserExport), so share that verbatim.
 * CSV: transactions only, with the web export's columns
 * (Date, Time, Description, Type, Amount, Account, Parent Category, Category).
 * The endpoint returns raw rows, so CSV is built here by decoding the JSON
 * string once — no new repository call, no DTO widening.
 *
 * Writes to cacheDir/exports (the declared file_paths `cache-path`) and
 * shares through FileProvider — now declared in the manifest.
 */
object ExportShare {

    private val json = Json { ignoreUnknownKeys = true }

    /** Filename date stamp, web-compatible: `efina_export_2026-12-13.json`. */
    fun stamp(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    /** Decode the repository's JSON string into transactions for the CSV. */
    fun transactionsFrom(jsonText: String): List<ExportTransactionDto> =
        runCatching { json.decodeFromString(UserExportDto.serializer(), jsonText).transactions }
            .getOrDefault(emptyList())

    /** Web-compatible CSV: header + one row per transaction, quoted text fields. */
    fun transactionsCsv(rows: List<ExportTransactionDto>): String {
        // Quote-wrap, doubling embedded quotes. Written without a quote literal
        // so tools/check-kotlin.mjs's string stripper stays in sync.
        fun quoted(value: String?) =
            "\"" + (value ?: "").replace('"'.toString(), "\"\"") + "\""
        val lines = mutableListOf("Date,Time,Description,Type,Amount,Account,Parent Category,Category")
        for (tx in rows) {
            // tx.date is an ISO timestamp; split date/time without a timezone
            // shift, keeping the stored wall-clock the user entered.
            val datePart = tx.date?.substringBefore('T')?.substringBefore(' ') ?: ""
            val timePart = tx.date?.substringAfter('T', "")?.substringBefore(' ')?.take(5) ?: ""
            lines += listOf(
                datePart, timePart, quoted(tx.description), tx.type.orEmpty(),
                tx.amount.toString(), quoted(tx.account_name),
                quoted(tx.parent_category_name), quoted(tx.category_name)
            ).joinToString(",")
        }
        return lines.joinToString("\n")
    }

    /** Write [content] to cache and open the share sheet. Returns false if no app can take it. */
    fun share(context: Context, fileName: String, mimeType: String, content: String): Boolean {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, fileName)
        file.writeText(content)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Efina export")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Share export")
        chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return runCatching {
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }
}
