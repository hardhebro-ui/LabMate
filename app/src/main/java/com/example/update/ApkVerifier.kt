package com.example.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ApkVerifier {

    suspend fun verifyDownloadedApk(
        context: Context,
        apkFile: File,
        expectedRelease: ReleaseInfo,
        installedVersionCode: Long,
    ): VerificationResult = withContext(Dispatchers.IO) {
        if (!apkFile.exists() || apkFile.length() <= 0L) {
            return@withContext VerificationResult.Failed(VerificationFailure.CorruptArchive)
        }

        // 1. Verify SHA-256 checksum (constant-time byte comparison)
        val expectedBytes = hexToBytes(expectedRelease.sha256Checksum)
            ?: return@withContext rejectAndDelete(apkFile, VerificationFailure.ChecksumMismatch)
        val actualBytes = computeSha256Bytes(apkFile)
        if (!MessageDigest.isEqual(expectedBytes, actualBytes)) {
            return@withContext rejectAndDelete(apkFile, VerificationFailure.ChecksumMismatch)
        }

        // 2. Inspect APK archive metadata (package name, versionCode, signing certs)
        val pm = context.packageManager
        val archiveInfo = getArchivePackageInfo(pm, apkFile.absolutePath)
            ?: return@withContext rejectAndDelete(apkFile, VerificationFailure.CorruptArchive)

        val expectedPackage = context.packageName
        if (archiveInfo.packageName != expectedPackage ||
            archiveInfo.packageName != UpdateConstants.EXPECTED_PACKAGE_NAME
        ) {
            return@withContext rejectAndDelete(apkFile, VerificationFailure.PackageMismatch)
        }

        val archiveVersionCode = extractVersionCode(archiveInfo)
        if (archiveVersionCode <= installedVersionCode || archiveVersionCode != expectedRelease.versionCode) {
            return@withContext rejectAndDelete(apkFile, VerificationFailure.VersionInvalid)
        }

        // 3. Verify signing certificate compatibility with currently installed app
        val installedInfo = getInstalledPackageInfo(pm, expectedPackage)
            ?: return@withContext rejectAndDelete(apkFile, VerificationFailure.SignatureMismatch)

        val installedCertDigests = extractSignerDigests(installedInfo)
        val archiveCertDigests = extractSignerDigests(archiveInfo)

        if (!areSignaturesCompatible(installedCertDigests, archiveCertDigests)) {
            return@withContext rejectAndDelete(apkFile, VerificationFailure.SignatureMismatch)
        }

        VerificationResult.Verified(
            apkPath = apkFile.absolutePath,
            versionCode = archiveVersionCode,
            versionName = archiveInfo.versionName ?: expectedRelease.versionName,
        )
    }

    private fun rejectAndDelete(file: File, reason: VerificationFailure): VerificationResult.Failed {
        file.delete()
        return VerificationResult.Failed(reason)
    }

    @Suppress("DEPRECATION")
    private fun getArchivePackageInfo(pm: PackageManager, apkPath: String): PackageInfo? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(
                apkPath,
                PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong()),
            )
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pm.getPackageArchiveInfo(apkPath, PackageManager.GET_SIGNING_CERTIFICATES)
        } else {
            pm.getPackageArchiveInfo(apkPath, PackageManager.GET_SIGNATURES)
        }
    }

    @Suppress("DEPRECATION")
    private fun getInstalledPackageInfo(pm: PackageManager, packageName: String): PackageInfo? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong()),
                )
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pm.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            } else {
                pm.getPackageInfo(packageName, PackageManager.GET_SIGNATURES)
            }
        }.getOrNull()
    }

    @Suppress("DEPRECATION")
    private fun extractVersionCode(info: PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else info.versionCode.toLong()

    @Suppress("DEPRECATION")
    private fun extractSignerDigests(info: PackageInfo): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = info.signingInfo ?: return emptySet()
            if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo.signingCertificateHistory ?: signingInfo.apkContentsSigners
            }
        } else {
            info.signatures
        } ?: return emptySet()

        return signatures.mapTo(mutableSetOf()) { sig ->
            sha256Hex(sig.toByteArray())
        }
    }

    companion object {
        fun areSignaturesCompatible(installedDigests: Set<String>, candidateDigests: Set<String>): Boolean {
            if (installedDigests.isEmpty() || candidateDigests.isEmpty()) return false
            return installedDigests.intersect(candidateDigests).isNotEmpty()
        }

        fun computeSha256Bytes(file: File): ByteArray {
            val digest = MessageDigest.getInstance("SHA-256")
            FileInputStream(file).use { input ->
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    digest.update(buffer, 0, read)
                }
            }
            return digest.digest()
        }

        fun sha256Hex(bytes: ByteArray): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            return digest.joinToString("") { "%02x".format(it) }
        }

        fun hexToBytes(hex: String): ByteArray? {
            if (!isValidSha256Hex(hex)) return null
            val out = ByteArray(hex.length / 2)
            for (i in out.indices) {
                val hi = Character.digit(hex[i * 2], 16)
                val lo = Character.digit(hex[i * 2 + 1], 16)
                if (hi == -1 || lo == -1) return null
                out[i] = ((hi shl 4) or lo).toByte()
            }
            return out
        }
    }
}
