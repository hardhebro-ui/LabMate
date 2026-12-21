package com.example.update

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

class ApkDownloader(
    private val appVersionName: String,
) {
    sealed interface DownloadResult {
        data class Success(val apkFile: File) : DownloadResult
        data object Cancelled : DownloadResult
        data class Failure(val message: String) : DownloadResult
    }

    suspend fun downloadReleaseApk(
        context: Context,
        release: ReleaseInfo,
        onProgress: (DownloadProgress) -> Unit,
    ): DownloadResult = withContext(Dispatchers.IO) {
        if (!isAllowedHttpsGitHubUrl(release.apkDownloadUrl)) {
            return@withContext DownloadResult.Failure("Blocked untrusted download URL")
        }

        val updatesDir = File(context.cacheDir, UpdateConstants.UPDATES_CACHE_SUBDIR).apply {
            if (!exists()) mkdirs()
        }
        val partFile = confinedFile(updatesDir, UpdateConstants.TEMP_APK_NAME)
            ?: return@withContext DownloadResult.Failure("Invalid update cache path")
        val finalFile = confinedFile(updatesDir, UpdateConstants.VERIFIED_APK_NAME)
            ?: return@withContext DownloadResult.Failure("Invalid update cache path")

        partFile.delete()
        finalFile.delete()

        var connection: HttpURLConnection? = null
        try {
            connection = openValidatedConnection(release.apkDownloadUrl)
            val statusCode = connection.responseCode
            if (statusCode !in 200..299) {
                return@withContext DownloadResult.Failure("Server returned HTTP $statusCode")
            }

            val contentLength = connection.contentLengthLong
            val expectedTotal = when {
                contentLength > 0L -> contentLength
                release.apkSizeBytes > 0L -> release.apkSizeBytes
                else -> -1L
            }

            if (expectedTotal > UpdateConstants.MAX_APK_BYTES) {
                return@withContext DownloadResult.Failure("APK exceeds allowed size limit")
            }

            var totalRead = 0L
            var lastReportedPercent = -1

            connection.inputStream.use { input ->
                FileOutputStream(partFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        totalRead += read
                        if (totalRead > UpdateConstants.MAX_APK_BYTES) {
                            throw IOException("Downloaded file exceeds allowed size limit")
                        }
                        output.write(buffer, 0, read)

                        val percent = if (expectedTotal > 0L) {
                            ((totalRead * 100L) / expectedTotal).toInt().coerceIn(0, 100)
                        } else {
                            -1
                        }
                        if (percent != lastReportedPercent || totalRead == expectedTotal) {
                            lastReportedPercent = percent
                            onProgress(DownloadProgress(totalRead, expectedTotal))
                        }
                    }
                    output.flush()
                }
            }

            if (totalRead <= 0L) {
                partFile.delete()
                return@withContext DownloadResult.Failure("Downloaded APK file was empty")
            }

            if (!partFile.renameTo(finalFile)) {
                partFile.copyTo(finalFile, overwrite = true)
                partFile.delete()
            }

            onProgress(DownloadProgress(totalRead, totalRead))
            DownloadResult.Success(finalFile)
        } catch (_: CancellationException) {
            partFile.delete()
            finalFile.delete()
            DownloadResult.Cancelled
        } catch (e: Exception) {
            partFile.delete()
            finalFile.delete()
            DownloadResult.Failure(e.message ?: "Interrupted or failed download")
        } finally {
            connection?.disconnect()
        }
    }

    private fun openValidatedConnection(startUrl: String): HttpURLConnection {
        var currentUrl = startUrl
        repeat(UpdateConstants.MAX_REDIRECTS + 1) {
            if (!isAllowedHttpsGitHubUrl(currentUrl)) {
                throw SecurityException("Redirect blocked: untrusted host or non-HTTPS URL")
            }
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = 20_000
                readTimeout = 30_000
                setRequestProperty("Accept", "application/octet-stream")
                setRequestProperty("User-Agent", "LabMate-Android/$appVersionName")
            }
            val code = conn.responseCode
            if (code in 301..303 || code == 307 || code == 308) {
                val nextLocation = conn.getHeaderField("Location").orEmpty()
                conn.disconnect()
                if (nextLocation.isBlank()) {
                    throw IOException("Empty redirect location")
                }
                currentUrl = nextLocation
            } else {
                return conn
            }
        }
        throw IOException("Too many redirects while downloading APK")
    }

    private fun confinedFile(baseDir: File, fileName: String): File? {
        val baseCanonical = baseDir.canonicalPath + File.separator
        val candidate = File(baseDir, fileName)
        return if (candidate.canonicalPath.startsWith(baseCanonical)) candidate else null
    }

    fun clearCachedApks(context: Context) {
        val updatesDir = File(context.cacheDir, UpdateConstants.UPDATES_CACHE_SUBDIR)
        if (updatesDir.exists()) {
            updatesDir.listFiles()?.forEach { it.delete() }
        }
    }
}
