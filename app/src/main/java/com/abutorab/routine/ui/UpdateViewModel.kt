package com.abutorab.routine.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.abutorab.routine.data.UpdateChecker
import com.abutorab.routine.data.UpdateReleaseInfo
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

sealed interface UpdateUiState {
    data object Hidden : UpdateUiState
    data class Available(val release: UpdateReleaseInfo) : UpdateUiState
    data class Downloading(val release: UpdateReleaseInfo, val progress: Float?) : UpdateUiState
    data class Ready(val release: UpdateReleaseInfo, val apkFile: File) : UpdateUiState
}

class UpdateViewModel(
    private val appContext: Context,
    private val checker: UpdateChecker = UpdateChecker(appContext)
) : ViewModel() {

    private val _uiState = MutableStateFlow<UpdateUiState>(UpdateUiState.Hidden)
    val uiState: StateFlow<UpdateUiState> = _uiState.asStateFlow()

    private val _showPermissionRationale = MutableStateFlow(false)
    val showPermissionRationale: StateFlow<Boolean> = _showPermissionRationale.asStateFlow()

    private var baselineInitialized = false
    private var lastHandledSyncMillis = 0L
    private var pendingInstallAfterPermission = false

    private var restoreJob: Job? = null
    private var checkJob: Job? = null
    private var downloadJob: Job? = null

    init {
        restoreJob = viewModelScope.launch {
            val restored = checker.restoreReadyUpdate()
            if (restored != null && _uiState.value is UpdateUiState.Hidden) {
                _uiState.value = UpdateUiState.Ready(restored.first, restored.second)
            }
        }
    }

    fun ensureSyncBaseline(currentLastUpdatedMillis: Long) {
        if (!baselineInitialized) {
            baselineInitialized = true
            lastHandledSyncMillis = currentLastUpdatedMillis
        }
    }

    fun onRefreshStatus(status: RefreshStatus) {
        if (!baselineInitialized) return
        if (status.lastUpdatedMillis <= 0L || status.lastRefreshFailed) return
        if (status.lastUpdatedMillis == lastHandledSyncMillis) return

        lastHandledSyncMillis = status.lastUpdatedMillis
        triggerUpdateCheckAfterSync()
    }

    private fun triggerUpdateCheckAfterSync() {
        if (checkJob?.isActive == true || downloadJob?.isActive == true) return
        checkJob = viewModelScope.launch {
            restoreJob?.join()
            if (!checker.canCheckNow()) return@launch

            val release = checker.checkForUpdate(respectCadence = true) ?: return@launch
            val current = _uiState.value
            if (current is UpdateUiState.Ready &&
                current.release.versionCode >= release.versionCode &&
                current.apkFile.isFile
            ) {
                return@launch
            }

            val existingApk = checker.getDownloadedApkIfValid(release.versionCode, release.sha256)
            if (existingApk != null) {
                _uiState.value = UpdateUiState.Ready(release, existingApk)
                return@launch
            }

            if (checker.isUnmeteredConnection()) {
                startDownloadInternal(release)
            } else {
                _uiState.value = UpdateUiState.Available(release)
            }
        }
    }

    fun onDownloadClicked() {
        val current = _uiState.value as? UpdateUiState.Available ?: return
        if (downloadJob?.isActive == true) return
        viewModelScope.launch {
            startDownloadInternal(current.release)
        }
    }

    private suspend fun startDownloadInternal(release: UpdateReleaseInfo) {
        val job = viewModelScope.launch {
            _uiState.value = UpdateUiState.Downloading(release, progress = 0f)
            val downloaded = checker.downloadUpdate(release) { progress ->
                _uiState.value = UpdateUiState.Downloading(release, progress)
            }
            _uiState.value = if (downloaded != null) {
                UpdateUiState.Ready(release, downloaded)
            } else {
                UpdateUiState.Hidden
            }
        }
        downloadJob = job
        job.join()
    }

    fun onInstallClicked(): Boolean {
        val ready = _uiState.value as? UpdateUiState.Ready ?: return false
        if (!ready.apkFile.isFile) {
            _uiState.value = UpdateUiState.Hidden
            return false
        }

        if (appContext.packageManager.canRequestPackageInstalls()) {
            launchInstaller(ready.apkFile)
            return true
        }

        _showPermissionRationale.value = true
        return false
    }

    fun dismissPermissionRationale() {
        _showPermissionRationale.value = false
        pendingInstallAfterPermission = false
    }

    fun markOpeningInstallSettings() {
        _showPermissionRationale.value = false
        pendingInstallAfterPermission = true
    }

    fun onReturnedFromInstallSettings() {
        if (!pendingInstallAfterPermission) return
        pendingInstallAfterPermission = false
        if (!appContext.packageManager.canRequestPackageInstalls()) return

        val ready = _uiState.value as? UpdateUiState.Ready ?: return
        if (ready.apkFile.isFile) {
            launchInstaller(ready.apkFile)
        }
    }

    private fun launchInstaller(apkFile: File) {
        viewModelScope.launch {
            UpdateChecker.installApk(appContext, apkFile)
        }
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val appContext = context.applicationContext
            return UpdateViewModel(appContext = appContext) as T
        }
    }
}
