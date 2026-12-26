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

sealed interface UpdateUiState {
    data object Hidden : UpdateUiState
    data class Available(val release: UpdateReleaseInfo) : UpdateUiState
}

class UpdateViewModel(
    private val appContext: Context,
    private val checker: UpdateChecker = UpdateChecker(appContext)
) : ViewModel() {

    private val _uiState = MutableStateFlow<UpdateUiState>(UpdateUiState.Hidden)
    val uiState: StateFlow<UpdateUiState> = _uiState.asStateFlow()

    private var baselineInitialized = false
    private var lastHandledSyncMillis = 0L
    private var checkJob: Job? = null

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
        if (checkJob?.isActive == true) return
        checkJob = viewModelScope.launch {
            if (!checker.canCheckNow()) return@launch
            val release = checker.checkForUpdate(respectCadence = true) ?: return@launch
            _uiState.value = UpdateUiState.Available(release)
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
