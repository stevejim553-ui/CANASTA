package com.example.data.update

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.coroutineContext

sealed interface ApkDownloadProgress {
    data class InProgress(val bytesDownloaded: Long, val totalBytes: Long) : ApkDownloadProgress
    data class Completed(val file: File) : ApkDownloadProgress
}

class ApkUpdateDownloader(private val context: Context) {

    suspend fun downloadApk(
        downloadUrl: String,
        onProgress: (bytesDownloaded: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            val tempFile = File(updatesDir, "Canasta-update.apk.part")
            val targetFile = File(updatesDir, "Canasta-update.apk")

            if (tempFile.exists()) tempFile.delete()
            if (targetFile.exists()) targetFile.delete()

            val connection = openConnectionFollowingRedirects(downloadUrl)
            try {
                val totalBytes = connection.contentLengthLong
                var downloaded = 0L
                onProgress(0L, totalBytes)

                connection.inputStream.use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var lastEmitTime = 0L
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read

                            val now = System.currentTimeMillis()
                            if (now - lastEmitTime >= 80L || (totalBytes > 0L && downloaded >= totalBytes)) {
                                lastEmitTime = now
                                onProgress(downloaded, totalBytes)
                            }
                        }
                        output.flush()
                    }
                }

                if (!isValidApkZip(tempFile)) {
                    tempFile.delete()
                    throw IllegalStateException("El archivo descargado no es un paquete APK válido.")
                }

                if (!tempFile.renameTo(targetFile)) {
                    tempFile.copyTo(targetFile, overwrite = true)
                    tempFile.delete()
                }
                targetFile
            } catch (t: Throwable) {
                tempFile.delete()
                throw t
            } finally {
                connection.disconnect()
            }
        }
    }

    private suspend fun openConnectionFollowingRedirects(initialUrl: String): HttpURLConnection {
        var currentUrl = initialUrl.trim()
        repeat(6) {
            coroutineContext.ensureActive()
            val connection = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 30_000
                useCaches = false
                setRequestProperty("User-Agent", "Canasta-Android-App")
                setRequestProperty("Accept", "application/vnd.android.package-archive, application/octet-stream, */*")
            }

            val code = connection.responseCode
            if (code in 300..399) {
                val location = connection.getHeaderField("Location")
                connection.disconnect()
                if (location.isNullOrBlank()) {
                    throw IllegalStateException("Redirección inválida al descargar el paquete.")
                }
                currentUrl = URL(URL(currentUrl), location).toString()
            } else if (code in 200..299) {
                return connection
            } else {
                connection.disconnect()
                throw IllegalStateException("No se pudo descargar el paquete (HTTP $code).")
            }
        }
        throw IllegalStateException("Demasiadas redirecciones al descargar el paquete.")
    }

    private fun isValidApkZip(file: File): Boolean {
        if (!file.exists() || file.length() < 4L) return false
        val header = ByteArray(4)
        file.inputStream().use { stream ->
            if (stream.read(header) < 4) return false
        }
        // APK files are ZIP archives starting with PK\x03\x04
        return header[0] == 0x50.toByte() &&
            header[1] == 0x4B.toByte() &&
            header[2] == 0x03.toByte() &&
            header[3] == 0x04.toByte()
    }
}
