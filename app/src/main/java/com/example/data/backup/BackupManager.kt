package com.example.data.backup

import android.content.Context
import android.net.Uri
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class BackupManager(private val context: Context) {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val adapter = moshi.adapter(CanastaBackupPayload::class.java).indent("  ")

    fun getAutoBackupFile(): File = File(context.filesDir, AUTO_BACKUP_FILENAME)

    suspend fun writeAutoBackup(payload: CanastaBackupPayload): Result<BackupSummary> =
        withContext(Dispatchers.IO) {
            runCatching {
                val json = adapter.toJson(payload)
                val targetFile = getAutoBackupFile()
                val tempFile = File(context.filesDir, "$AUTO_BACKUP_FILENAME.tmp")
                tempFile.writeText(json, Charsets.UTF_8)
                if (targetFile.exists()) {
                    targetFile.delete()
                }
                if (!tempFile.renameTo(targetFile)) {
                    targetFile.writeText(json, Charsets.UTF_8)
                    tempFile.delete()
                }
                payload.toSummary(targetFile.length())
            }
        }

    suspend fun readAutoBackup(): Result<Pair<CanastaBackupPayload, BackupSummary>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val file = getAutoBackupFile()
                require(file.exists()) { "No existe un respaldo automático local todavía." }
                val json = file.readText(Charsets.UTF_8)
                val payload = adapter.fromJson(json)
                    ?: throw IllegalStateException("El archivo de respaldo local está vacío o dañado.")
                payload to payload.toSummary(file.length())
            }
        }

    suspend fun inspectAutoBackup(): BackupSummary? = withContext(Dispatchers.IO) {
        val file = getAutoBackupFile()
        if (!file.exists()) return@withContext null
        runCatching {
            val json = file.readText(Charsets.UTF_8)
            val payload = adapter.fromJson(json) ?: return@withContext null
            payload.toSummary(file.length())
        }.getOrNull()
    }

    suspend fun exportToUri(uri: Uri, payload: CanastaBackupPayload): Result<BackupSummary> =
        withContext(Dispatchers.IO) {
            runCatching {
                val json = adapter.toJson(payload)
                val bytes = json.toByteArray(Charsets.UTF_8)
                val outputStream = context.contentResolver.openOutputStream(uri, "wt")
                    ?: throw IllegalStateException("No se pudo abrir la ubicación seleccionada para guardar.")
                outputStream.use { stream ->
                    stream.write(bytes)
                    stream.flush()
                }
                payload.toSummary(bytes.size.toLong())
            }
        }

    suspend fun readFromUri(uri: Uri): Result<Pair<CanastaBackupPayload, BackupSummary>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val inputStream = context.contentResolver.openInputStream(uri)
                    ?: throw IllegalStateException("No se pudo leer el archivo seleccionado.")
                val json = inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val payload = adapter.fromJson(json)
                    ?: throw IllegalArgumentException("El archivo seleccionado no es un respaldo válido de Canasta.")
                payload to payload.toSummary(json.toByteArray(Charsets.UTF_8).size.toLong())
            }
        }

    private fun CanastaBackupPayload.toSummary(sizeBytes: Long): BackupSummary {
        return BackupSummary(
            exportedAt = exportedAt,
            listCount = lists.size,
            itemCount = items.size,
            categoryCount = categories.size,
            deletedCount = deletedItems.size,
            fileSizeBytes = sizeBytes
        )
    }

    companion object {
        const val AUTO_BACKUP_FILENAME = "canasta_respaldo_auto.json"
    }
}
