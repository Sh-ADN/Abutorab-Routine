package com.abutorab.routine.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.abutorab.routine.data.RoutineEntry
import com.abutorab.routine.data.RoutineRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed class RoutineUiState {
    object Loading : RoutineUiState()
    data class Success(val entries: List<RoutineEntry>) : RoutineUiState()
    data class Error(val message: String) : RoutineUiState()
}

data class RefreshStatus(
    val lastUpdatedMillis: Long = 0L,
    val isRefreshing: Boolean = false,
    val lastRefreshFailed: Boolean = false
)

sealed interface RefreshOutcome {
    object Updated : RefreshOutcome
    object UpToDate : RefreshOutcome
    object NoNetwork : RefreshOutcome
    data class Failed(val reason: String?) : RefreshOutcome
}

enum class SearchMode {
    BY_CLASS, BY_TEACHER, BY_PERIOD
}

class RoutineViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = RoutineRepository(application)

    private val _uiState = MutableStateFlow<RoutineUiState>(RoutineUiState.Loading)
    val uiState: StateFlow<RoutineUiState> = _uiState.asStateFlow()

    private val _refreshStatus = MutableStateFlow(
        RefreshStatus(lastUpdatedMillis = repository.lastSuccessMillis())
    )
    val refreshStatus: StateFlow<RefreshStatus> = _refreshStatus.asStateFlow()

    private val _refreshOutcomes = MutableSharedFlow<RefreshOutcome>(extraBufferCapacity = 1)
    val refreshOutcomes = _refreshOutcomes.asSharedFlow()

    private val _searchMode = MutableStateFlow(SearchMode.BY_TEACHER)
    val searchMode = _searchMode.asStateFlow()

    private val _selectedQuery = MutableStateFlow<String?>(null)
    val selectedQuery = _selectedQuery.asStateFlow()

    val classes = repository.allClasses
    var teachers = emptyList<String>()
        private set

    init {
        loadData()
    }

    private fun isNetworkConnected(): Boolean {
        val cm = getApplication<Application>().getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
        val actNw = cm.activeNetworkInfo
        return actNw != null && actNw.isConnected
    }

    fun loadData() {
        _uiState.value = RoutineUiState.Loading
        _refreshStatus.update { it.copy(isRefreshing = true) }
        viewModelScope.launch {
            repository.getRoutine()
                .catch { e ->
                    // Show a clear error message if data fails to load
                    _uiState.value = RoutineUiState.Error("Failed to load schedule. Please try again.")
                }
                .onCompletion {
                    _refreshStatus.update {
                        it.copy(
                            lastUpdatedMillis = repository.lastSuccessMillis(),
                            isRefreshing = false,
                            lastRefreshFailed = repository.lastFetchError != null
                        )
                    }
                }
                .collect { data ->
                    teachers = repository.allTeachers
                    // Stop polling loop once data loads (we only collect once from a cold flow here)
                    _uiState.value = RoutineUiState.Success(data)
                }
        }
    }

    fun refreshRoutine() {
        if (_refreshStatus.value.isRefreshing) return
        viewModelScope.launch {
            _refreshStatus.update { it.copy(isRefreshing = true) }
            val freshData = repository.fetchFreshData()
            if (freshData != null) {
                teachers = repository.allTeachers
                val currentState = _uiState.value
                val changed = currentState !is RoutineUiState.Success || currentState.entries != freshData
                if (changed) {
                    _uiState.value = RoutineUiState.Success(freshData)
                }
                _refreshStatus.update {
                    it.copy(
                        lastUpdatedMillis = repository.lastSuccessMillis(),
                        isRefreshing = false,
                        lastRefreshFailed = false
                    )
                }
                _refreshOutcomes.tryEmit(
                    if (changed) RefreshOutcome.Updated else RefreshOutcome.UpToDate
                )
            } else {
                _refreshStatus.update {
                    it.copy(
                        lastUpdatedMillis = repository.lastSuccessMillis(),
                        isRefreshing = false,
                        lastRefreshFailed = true
                    )
                }
                if (!isNetworkConnected()) {
                    _refreshOutcomes.tryEmit(RefreshOutcome.NoNetwork)
                } else {
                    _refreshOutcomes.tryEmit(RefreshOutcome.Failed(repository.lastFetchError))
                }
            }
        }
    }

    suspend fun pollDataUpdates() {
        while (true) {
            kotlinx.coroutines.delay(5000L)
            if (isNetworkConnected()) {
                val freshData = repository.fetchFreshData()
                if (freshData != null) {
                    teachers = repository.allTeachers
                    val currentState = _uiState.value
                    if (currentState is RoutineUiState.Success) {
                        if (currentState.entries != freshData) {
                            _uiState.value = RoutineUiState.Success(freshData)
                        }
                    } else {
                        // If it was Error or Loading, just update to Success
                        _uiState.value = RoutineUiState.Success(freshData)
                    }
                    _refreshStatus.update {
                        it.copy(
                            lastUpdatedMillis = repository.lastSuccessMillis(),
                            lastRefreshFailed = false
                        )
                    }
                } else {
                    _refreshStatus.update {
                        it.copy(
                            lastUpdatedMillis = repository.lastSuccessMillis(),
                            lastRefreshFailed = true
                        )
                    }
                }
            } else {
                _refreshStatus.update {
                    it.copy(lastRefreshFailed = true)
                }
            }
        }
    }

    fun setMode(mode: SearchMode) {
        _searchMode.value = mode
        _selectedQuery.value = null
    }

    fun setQuery(query: String) {
        _selectedQuery.value = query
    }
}
