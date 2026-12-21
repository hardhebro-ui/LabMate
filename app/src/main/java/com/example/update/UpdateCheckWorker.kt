package com.example.update

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

class UpdateCheckWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefsRepo = UpdatePreferencesRepository(applicationContext)
        val prefs = prefsRepo.readInitial()
        if (!prefs.autoUpdateEnabled) {
            return Result.success()
        }

        val (installedCode, installedName) = readInstalledVersion(applicationContext)
        val now = System.currentTimeMillis()
        prefsRepo.recordCheckAttempt(now)

        val client = GitHubReleaseClient(
            installedVersionCode = installedCode,
            installedVersionName = installedName,
        )

        return when (val outcome = client.checkLatestRelease(applicationContext)) {
            is ReleaseCheckResult.UpdateAvailable -> {
                prefsRepo.recordCheckSuccess(now, outcome.release)
                if (outcome.release.versionCode > prefs.lastNotifiedVersionCode) {
                    val posted = UpdateNotifier.postUpdateAvailableNotification(
                        context = applicationContext,
                        release = outcome.release,
                    )
                    if (posted) {
                        prefsRepo.setLastNotifiedVersionCode(outcome.release.versionCode)
                    }
                }
                Result.success()
            }

            is ReleaseCheckResult.UpToDate -> {
                prefsRepo.recordCheckSuccess(now, outcome.latestRelease)
                Result.success()
            }

            is ReleaseCheckResult.NoPublishedRelease -> {
                prefsRepo.recordCheckSuccess(now, null)
                Result.success()
            }

            is ReleaseCheckResult.NoNetwork -> {
                if (runAttemptCount < 3) Result.retry() else Result.success()
            }

            is ReleaseCheckResult.RateLimited,
            is ReleaseCheckResult.InvalidRelease,
            is ReleaseCheckResult.CooldownActive -> Result.success()

            is ReleaseCheckResult.Error -> {
                if (runAttemptCount < 2) Result.retry() else Result.success()
            }
        }
    }

    companion object {
        @Suppress("DEPRECATION")
        fun readInstalledVersion(context: Context): Pair<Long, String> {
            return runCatching {
                val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    context.packageManager.getPackageInfo(
                        context.packageName,
                        PackageManager.PackageInfoFlags.of(0L),
                    )
                } else {
                    context.packageManager.getPackageInfo(context.packageName, 0)
                }
                val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    info.longVersionCode
                } else {
                    info.versionCode.toLong()
                }
                val name = info.versionName ?: "1.0"
                code to name
            }.getOrDefault(1L to "1.0")
        }
    }
}

object UpdateScheduler {

    fun syncSchedule(context: Context, enabled: Boolean) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        if (enabled) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(24, TimeUnit.HOURS)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.MINUTES)
                .build()

            workManager.enqueueUniquePeriodicWork(
                UpdateConstants.PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        } else {
            workManager.cancelUniqueWork(UpdateConstants.PERIODIC_WORK_NAME)
        }
    }
}
