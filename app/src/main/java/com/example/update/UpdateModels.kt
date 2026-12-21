package com.example.update

import org.json.JSONObject

object UpdateConstants {
    const val GITHUB_OWNER = "hardhebro-ui"
    const val GITHUB_REPO = "LabMate"
    const val EXPECTED_PACKAGE_NAME = "com.aistudio.labmetric.nzqptk"
    const val LATEST_RELEASE_API_URL =
        "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"

    const val STARTUP_CHECK_INTERVAL_MS = 6L * 60L * 60L * 1000L   // 6 hours
    const val MANUAL_CHECK_COOLDOWN_MS = 60L * 1000L               // 1 minute
    const val PERIODIC_WORK_NAME = "labmate_daily_update_check"
    const val UPDATES_CACHE_SUBDIR = "updates"
    const val TEMP_APK_NAME = "labmate-update.apk.part"
    const val VERIFIED_APK_NAME = "labmate-update.apk"
    const val MAX_APK_BYTES = 150L * 1024L * 1024L                 // 150 MB safety cap
    const val MAX_METADATA_BYTES = 64 * 1024                       // 64 KB cap
    const val MAX_REDIRECTS = 5

    const val EXTRA_OPEN_UPDATE_DIALOG = "com.example.EXTRA_OPEN_UPDATE_DIALOG"
    const val NOTIFICATION_CHANNEL_ID = "labmate_updates"
    const val NOTIFICATION_ID = 4102

    val ALLOWED_GITHUB_HOSTS: Set<String> = setOf(
        "github.com",
        "api.github.com",
        "objects.githubusercontent.com",
        "github-releases.githubusercontent.com",
        "release-assets.githubusercontent.com",
    )
}

data class ReleaseInfo(
    val tagName: String,
    val versionName: String,
    val versionCode: Long,
    val releaseNotes: String,
    val apkFileName: String,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long,
    val sha256Checksum: String,
    val publishedAt: String,
    val htmlUrl: String,
) {
    fun toJsonString(): String = JSONObject().apply {
        put("tagName", tagName)
        put("versionName", versionName)
        put("versionCode", versionCode)
        put("releaseNotes", releaseNotes)
        put("apkFileName", apkFileName)
        put("apkDownloadUrl", apkDownloadUrl)
        put("apkSizeBytes", apkSizeBytes)
        put("sha256Checksum", sha256Checksum)
        put("publishedAt", publishedAt)
        put("htmlUrl", htmlUrl)
    }.toString()

    companion object {
        fun fromJsonString(raw: String?): ReleaseInfo? {
            if (raw.isNullOrBlank()) return null
            return runCatching {
                val obj = JSONObject(raw)
                val apkUrl = obj.getString("apkDownloadUrl")
                val sha = obj.getString("sha256Checksum").lowercase()
                val versionCode = obj.getLong("versionCode")
                if (versionCode <= 0L || !isValidSha256Hex(sha)) return null
                if (!isAllowedHttpsGitHubUrl(apkUrl)) return null
                ReleaseInfo(
                    tagName = obj.optString("tagName", ""),
                    versionName = obj.optString("versionName", ""),
                    versionCode = versionCode,
                    releaseNotes = obj.optString("releaseNotes", ""),
                    apkFileName = obj.optString("apkFileName", ""),
                    apkDownloadUrl = apkUrl,
                    apkSizeBytes = obj.optLong("apkSizeBytes", -1L),
                    sha256Checksum = sha,
                    publishedAt = obj.optString("publishedAt", ""),
                    htmlUrl = obj.optString("htmlUrl", ""),
                )
            }.getOrNull()
        }
    }
}

sealed interface ReleaseCheckResult {
    data class UpdateAvailable(val release: ReleaseInfo) : ReleaseCheckResult
    data class UpToDate(val latestRelease: ReleaseInfo?) : ReleaseCheckResult
    data object NoPublishedRelease : ReleaseCheckResult
    data object NoNetwork : ReleaseCheckResult
    data object RateLimited : ReleaseCheckResult
    data object CooldownActive : ReleaseCheckResult
    data class InvalidRelease(val reason: String) : ReleaseCheckResult
    data class Error(val message: String) : ReleaseCheckResult
}

data class DownloadProgress(
    val bytesDownloaded: Long,
    val totalBytes: Long,
) {
    val fraction: Float?
        get() = if (totalBytes > 0L) {
            (bytesDownloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        } else {
            null
        }
}

sealed interface VerificationFailure {
    data object ChecksumMismatch : VerificationFailure
    data object CorruptArchive : VerificationFailure
    data object PackageMismatch : VerificationFailure
    data object VersionInvalid : VerificationFailure
    data object SignatureMismatch : VerificationFailure
}

sealed interface VerificationResult {
    data class Verified(val apkPath: String, val versionCode: Long, val versionName: String) : VerificationResult
    data class Failed(val reason: VerificationFailure) : VerificationResult
}

sealed interface UpdateDialogPhase {
    data object Hidden : UpdateDialogPhase
    data class Available(val release: ReleaseInfo) : UpdateDialogPhase
    data class Downloading(val release: ReleaseInfo, val progress: DownloadProgress) : UpdateDialogPhase
    data class Verifying(val release: ReleaseInfo) : UpdateDialogPhase
    data class ReadyToInstall(
        val release: ReleaseInfo,
        val apkPath: String,
        val needsInstallPermission: Boolean,
    ) : UpdateDialogPhase
    data class Failed(
        val release: ReleaseInfo,
        val errorMessage: String,
    ) : UpdateDialogPhase
}

fun isValidSha256Hex(value: String): Boolean =
    value.length == 64 && value.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }

fun isAllowedHttpsGitHubUrl(rawUrl: String): Boolean {
    return runCatching {
        val uri = java.net.URI(rawUrl.trim())
        val scheme = uri.scheme?.lowercase() ?: return false
        val host = uri.host?.lowercase() ?: return false
        scheme == "https" && host in UpdateConstants.ALLOWED_GITHUB_HOSTS
    }.getOrDefault(false)
}
