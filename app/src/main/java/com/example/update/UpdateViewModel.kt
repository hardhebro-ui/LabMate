package com.example.update

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.R
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class UpdateStatusBanner {
    NONE,
    UP_TO_DATE,
    NO_PUBLISHED_RELEASE,
    NO_NETWORK,
    RATE_LIMITED,
    COOLDOWN,
    UPDATE_FOUND,
    ERROR,
}

data class UpdateUiState(
    val installedVersionName: String = "1.0",
    val installedVersionCode: Long = 1L,
    val autoUpdateEnabled: Boolean = true,
    val lastSuccessfulCheckMs: Long = 0L,
    val latestRelease: ReleaseInfo? = null,
    val dismissedVersionCode: Long = 0L,
    val isChecking: Boolean = false,
    val statusBanner: UpdateStatusBanner = UpdateStatusBanner.NONE,
    val statusMessage: String? = null,
    val showSettingsSheet: Boolean = false,
    val dialogPhase: UpdateDialogPhase = UpdateDialogPhase.Hidden,
    val pendingAutoPromptRelease: ReleaseInfo? = null,
) {
    val isUpdateAvailable: Boolean
        get() = latestRelease != null && latestRelease.versionCode > installedVersionCode
}

class UpdateViewModel(
    application: Application,
    private val preferencesStore: UpdatePreferencesStore,
    private val nowProvider: () -> Long = { System.currentTimeMillis() },
) : AndroidViewModel(application) {

    private val appContext: Context = application.applicationContext
    private val installedVersionPair: Pair<Long, String> =
        UpdateCheckWorker.readInstalledVersion(appContext)
    private val client = GitHubReleaseClient(
        installedVersionCode = installedVersionPair.first,
        installedVersionName = installedVersionPair.second,
    )
    private val downloader = ApkDownloader(installedVersionPair.second)
    private val verifier = ApkVerifier()

    private var downloadJob: Job? = null
    private var startupCheckAttempted = false

    private val _uiState = MutableStateFlow(
        UpdateUiState(
            installedVersionName = installedVersionPair.second,
            installedVersionCode = installedVersionPair.first,
        )
    )
    val uiState: StateFlow<UpdateUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val saved = preferencesStore.readInitial()
            _uiState.update {
                it.copy(
                    autoUpdateEnabled = saved.autoUpdateEnabled,
                    lastSuccessfulCheckMs = saved.lastSuccessfulCheckMs,
                    latestRelease = saved.cachedLatestRelease,
                    dismissedVersionCode = saved.dismissedVersionCode,
                )
            }
            UpdateScheduler.syncSchedule(appContext, saved.autoUpdateEnabled)
            if (saved.autoUpdateEnabled && !startupCheckAttempted) {
                startupCheckAttempted = true
                val elapsedSinceLast = nowProvider() - saved.lastAttemptCheckMs
                if (saved.lastAttemptCheckMs == 0L || elapsedSinceLast >= UpdateConstants.STARTUP_CHECK_INTERVAL_MS) {
                    performCheck(isManual = false, allowAutoDialogWhenIdle = true)
                }
            }
        }
    }

    fun setSettingsSheetVisible(visible: Boolean) {
        _uiState.update {
            it.copy(
                showSettingsSheet = visible,
                statusBanner = if (visible) it.statusBanner else UpdateStatusBanner.NONE,
                statusMessage = if (visible) it.statusMessage else null,
            )
        }
    }

    fun setAutoUpdateEnabled(enabled: Boolean) {
        _uiState.update { it.copy(autoUpdateEnabled = enabled) }
        UpdateScheduler.syncSchedule(appContext, enabled)
        viewModelScope.launch {
            preferencesStore.setAutoUpdateEnabled(enabled)
        }
    }

    fun checkForUpdatesManually() {
        performCheck(isManual = true, allowAutoDialogWhenIdle = true)
    }

    /**
     * Called when the user opened the app from an update notification.
     * Respects an active stopwatch or test result by queueing instead of interrupting.
     */
    fun handleNotificationOpenRequest(isTestIdle: Boolean) {
        val release = _uiState.value.latestRelease
        if (release != null && release.versionCode > _uiState.value.installedVersionCode) {
            if (isTestIdle) {
                _uiState.update {
                    it.copy(
                        dialogPhase = UpdateDialogPhase.Available(release),
                        pendingAutoPromptRelease = null,
                    )
                }
            } else {
                _uiState.update { it.copy(pendingAutoPromptRelease = release) }
            }
        } else {
            performCheck(isManual = true, allowAutoDialogWhenIdle = isTestIdle)
        }
    }

    /**
     * Surfaces any queued update prompt once the stopwatch returns to idle.
     */
    fun onStopwatchIdleChanged(isIdle: Boolean) {
        if (!isIdle) return
        val current = _uiState.value
        val queued = current.pendingAutoPromptRelease ?: return
        if (current.dialogPhase is UpdateDialogPhase.Hidden &&
            queued.versionCode > current.installedVersionCode &&
            !current.showSettingsSheet
        ) {
            _uiState.update {
                it.copy(
                    dialogPhase = UpdateDialogPhase.Available(queued),
                    pendingAutoPromptRelease = null,
                )
            }
        }
    }

    fun openUpdateDialogForLatest() {
        val latest = _uiState.value.latestRelease ?: return
        if (latest.versionCode > _uiState.value.installedVersionCode) {
            _uiState.update {
                it.copy(
                    showSettingsSheet = false,
                    dialogPhase = UpdateDialogPhase.Available(latest),
                    pendingAutoPromptRelease = null,
                )
            }
        }
    }

    fun dismissUpdateDialogLater() {
        val phase = _uiState.value.dialogPhase
        val versionToDismiss = when (phase) {
            is UpdateDialogPhase.Available -> phase.release.versionCode
            is UpdateDialogPhase.ReadyToInstall -> phase.release.versionCode
            else -> 0L
        }
        downloadJob?.cancel()
        downloadJob = null
        _uiState.update {
            it.copy(
                dialogPhase = UpdateDialogPhase.Hidden,
                pendingAutoPromptRelease = null,
                dismissedVersionCode = if (versionToDismiss > 0L) versionToDismiss else it.dismissedVersionCode,
            )
        }
        if (versionToDismiss > 0L) {
            viewModelScope.launch {
                preferencesStore.setDismissedVersionCode(versionToDismiss)
            }
        }
    }

    fun startDownloadAndVerify(release: ReleaseInfo) {
        if (downloadJob?.isActive == true) return
        _uiState.update {
            it.copy(
                showSettingsSheet = false,
                dialogPhase = UpdateDialogPhase.Downloading(
                    release = release,
                    progress = DownloadProgress(0L, release.apkSizeBytes),
                ),
            )
        }

        downloadJob = viewModelScope.launch {
            val downloadResult = downloader.downloadReleaseApk(
                context = appContext,
                release = release,
                onProgress = { progress ->
                    _uiState.update { state ->
                        if (state.dialogPhase is UpdateDialogPhase.Downloading) {
                            state.copy(dialogPhase = UpdateDialogPhase.Downloading(release, progress))
                        } else {
                            state
                        }
                    }
                },
            )

            when (downloadResult) {
                is ApkDownloader.DownloadResult.Cancelled -> {
                    _uiState.update {
                        it.copy(
                            dialogPhase = UpdateDialogPhase.Failed(
                                release = release,
                                errorMessage = appContext.getString(R.string.update_download_cancelled),
                            )
                        )
                    }
                }

                is ApkDownloader.DownloadResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            dialogPhase = UpdateDialogPhase.Failed(
                                release = release,
                                errorMessage = appContext.getString(
                                    R.string.update_download_failed,
                                    downloadResult.message,
                                ),
                            )
                        )
                    }
                }

                is ApkDownloader.DownloadResult.Success -> {
                    _uiState.update {
                        it.copy(dialogPhase = UpdateDialogPhase.Verifying(release))
                    }
                    when (
                        val verification = verifier.verifyDownloadedApk(
                            context = appContext,
                            apkFile = downloadResult.apkFile,
                            expectedRelease = release,
                            installedVersionCode = installedVersionPair.first,
                        )
                    ) {
                        is VerificationResult.Verified -> {
                            val needsPermission = !ApkInstaller.canRequestPackageInstalls(appContext)
                            _uiState.update {
                                it.copy(
                                    dialogPhase = UpdateDialogPhase.ReadyToInstall(
                                        release = release,
                                        apkPath = verification.apkPath,
                                        needsInstallPermission = needsPermission,
                                    )
                                )
                            }
                            if (!needsPermission) {
                                ApkInstaller.launchSystemInstaller(appContext, verification.apkPath)
                            }
                        }

                        is VerificationResult.Failed -> {
                            val msgRes = when (verification.reason) {
                                VerificationFailure.ChecksumMismatch -> R.string.update_verify_checksum_failed
                                VerificationFailure.PackageMismatch -> R.string.update_verify_package_failed
                                VerificationFailure.VersionInvalid -> R.string.update_verify_version_failed
                                VerificationFailure.SignatureMismatch -> R.string.update_verify_signature_failed
                                VerificationFailure.CorruptArchive -> R.string.update_verify_corrupt_failed
                            }
                            _uiState.update {
                                it.copy(
                                    dialogPhase = UpdateDialogPhase.Failed(
                                        release = release,
                                        errorMessage = appContext.getString(msgRes),
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    fun cancelActiveDownload() {
        downloadJob?.cancel()
        downloadJob = null
        downloader.clearCachedApks(appContext)
        _uiState.update { it.copy(dialogPhase = UpdateDialogPhase.Hidden) }
    }

    fun refreshInstallPermissionState() {
        val phase = _uiState.value.dialogPhase
        if (phase is UpdateDialogPhase.ReadyToInstall) {
            val needsPermission = !ApkInstaller.canRequestPackageInstalls(appContext)
            if (needsPermission != phase.needsInstallPermission) {
                _uiState.update {
                    it.copy(dialogPhase = phase.copy(needsInstallPermission = needsPermission))
                }
            }
        }
    }

    fun proceedToInstall(): Boolean {
        val phase = _uiState.value.dialogPhase as? UpdateDialogPhase.ReadyToInstall ?: return false
        if (!ApkInstaller.canRequestPackageInstalls(appContext)) {
            _uiState.update {
                it.copy(dialogPhase = phase.copy(needsInstallPermission = true))
            }
            ApkInstaller.openInstallUnknownAppsSettings(appContext)
            return false
        }
        val launched = ApkInstaller.launchSystemInstaller(appContext, phase.apkPath)
        if (!launched) {
            _uiState.update {
                it.copy(
                    dialogPhase = UpdateDialogPhase.Failed(
                        release = phase.release,
                        errorMessage = appContext.getString(R.string.update_installer_error),
                    )
                )
            }
        }
        return launched
    }

    private fun performCheck(isManual: Boolean, allowAutoDialogWhenIdle: Boolean) {
        if (_uiState.value.isChecking) return
        viewModelScope.launch {
            val prefs = preferencesStore.readInitial()
            val now = nowProvider()

            // Rate-limit guard for manual taps & automatic startup checks
            if (isManual && prefs.lastAttemptCheckMs > 0L &&
                now - prefs.lastAttemptCheckMs < UpdateConstants.MANUAL_CHECK_COOLDOWN_MS &&
                _uiState.value.statusBanner != UpdateStatusBanner.NO_NETWORK
            ) {
                _uiState.update {
                    it.copy(
                        statusBanner = UpdateStatusBanner.COOLDOWN,
                        statusMessage = appContext.getString(R.string.settings_cooldown_hint),
                    )
                }
                return@launch
            }

            _uiState.update {
                it.copy(
                    isChecking = true,
                    statusBanner = UpdateStatusBanner.NONE,
                    statusMessage = null,
                )
            }

            preferencesStore.recordCheckAttempt(now)

            when (val result = client.checkLatestRelease(appContext)) {
                is ReleaseCheckResult.UpdateAvailable -> {
                    preferencesStore.recordCheckSuccess(now, result.release)
                    val shouldQueuePrompt = allowAutoDialogWhenIdle &&
                        (isManual || result.release.versionCode > prefs.dismissedVersionCode)
                    _uiState.update { state ->
                        state.copy(
                            isChecking = false,
                            lastSuccessfulCheckMs = now,
                            latestRelease = result.release,
                            statusBanner = UpdateStatusBanner.UPDATE_FOUND,
                            statusMessage = appContext.getString(
                                R.string.settings_release_available,
                                result.release.versionName,
                                result.release.versionCode,
                            ),
                            dialogPhase = if (isManual && !state.showSettingsSheet) {
                                UpdateDialogPhase.Available(result.release)
                            } else {
                                state.dialogPhase
                            },
                            pendingAutoPromptRelease = if (!isManual && shouldQueuePrompt) {
                                result.release
                            } else {
                                state.pendingAutoPromptRelease
                            },
                        )
                    }
                }

                is ReleaseCheckResult.UpToDate -> {
                    preferencesStore.recordCheckSuccess(now, result.latestRelease)
                    _uiState.update {
                        it.copy(
                            isChecking = false,
                            lastSuccessfulCheckMs = now,
                            latestRelease = result.latestRelease,
                            statusBanner = UpdateStatusBanner.UP_TO_DATE,
                            statusMessage = appContext.getString(R.string.settings_release_up_to_date),
                        )
                    }
                }

                is ReleaseCheckResult.NoPublishedRelease -> {
                    preferencesStore.recordCheckSuccess(now, null)
                    _uiState.update {
                        it.copy(
                            isChecking = false,
                            lastSuccessfulCheckMs = now,
                            latestRelease = null,
                            statusBanner = UpdateStatusBanner.NO_PUBLISHED_RELEASE,
                            statusMessage = appContext.getString(R.string.settings_no_release_yet),
                        )
                    }
                }

                is ReleaseCheckResult.NoNetwork -> {
                    _uiState.update {
                        it.copy(
                            isChecking = false,
                            statusBanner = UpdateStatusBanner.NO_NETWORK,
                            statusMessage = appContext.getString(R.string.settings_no_network),
                        )
                    }
                }

                is ReleaseCheckResult.RateLimited -> {
                    _uiState.update {
                        it.copy(
                            isChecking = false,
                            statusBanner = UpdateStatusBanner.RATE_LIMITED,
                            statusMessage = appContext.getString(R.string.settings_rate_limited),
                        )
                    }
                }

                is ReleaseCheckResult.InvalidRelease -> {
                    _uiState.update {
                        it.copy(
                            isChecking = false,
                            statusBanner = UpdateStatusBanner.ERROR,
                            statusMessage = appContext.getString(
                                R.string.settings_check_failed,
                                result.reason,
                            ),
                        )
                    }
                }

                is ReleaseCheckResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isChecking = false,
                            statusBanner = UpdateStatusBanner.ERROR,
                            statusMessage = appContext.getString(
                                R.string.settings_check_failed,
                                result.message,
                            ),
                        )
                    }
                }

                is ReleaseCheckResult.CooldownActive -> {
                    _uiState.update {
                        it.copy(
                            isChecking = false,
                            statusBanner = UpdateStatusBanner.COOLDOWN,
                            statusMessage = appContext.getString(R.string.settings_cooldown_hint),
                        )
                    }
                }
            }
        }
    }

    companion object {
        fun factory(
            application: Application,
            preferencesStore: UpdatePreferencesStore,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return UpdateViewModel(
                    application = application,
                    preferencesStore = preferencesStore,
                ) as T
            }
        }
    }
}
