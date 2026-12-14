package com.abutorab.routine.ui

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.abutorab.routine.data.FetchFailure
import com.abutorab.routine.data.RoutineEntry
import com.abutorab.routine.data.RoutineRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

sealed class RoutineUiState {
    object Loading : RoutineUiState()
    data class Success(val entries: List<RoutineEntry>) : RoutineUiState()
    data class Error(val message: String) : RoutineUiState()
}

data class RefreshStatus(
    val lastUpdatedMillis: Long = 0L,
    val isRefreshing: Boolean = false,
    val lastRefreshFailed: Boolean = false,
    val isOffline: Boolean = false,
    val lastErrorReason: String? = null,
    val failure: FetchFailure? = null
)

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

    private val appPrefs = application.getSharedPreferences(APP_PREFS_NAME, Context.MODE_PRIVATE)

    private val _searchMode = MutableStateFlow(SearchMode.BY_TEACHER)
    val searchMode = _searchMode.asStateFlow()

    private val _selectedQuery = MutableStateFlow<String?>(null)
    val selectedQuery = _selectedQuery.asStateFlow()

    val classes = repository.allClasses
    var teachers = emptyList<String>()
        private set

    private var syncJob: Job? = null
    private var lastSyncStartedAtMillis: Long = 0L
    private var lastSyncSucceeded: Boolean = false

    init {
        val savedModeName = appPrefs.getString(KEY_LAST_MODE, null)
        val restoredMode = SearchMode.entries.firstOrNull { it.name == savedModeName } ?: SearchMode.BY_TEACHER
        _searchMode.value = restoredMode
        _selectedQuery.value = if (restoredMode == SearchMode.BY_PERIOD) {
            null
        } else {
            appPrefs.getString(KEY_LAST_QUERY, null)
        }

        viewModelScope.launch {
            val cached = repository.readCache()
            if (cached != null && _uiState.value !is RoutineUiState.Success) {
                teachers = repository.allTeachers
                validateSavedSelection()
                _uiState.value = RoutineUiState.Success(cached)
            }
        }
    }

    private fun validateSavedSelection() {
        val currentQuery = _selectedQuery.value ?: return
        val isValid = when (_searchMode.value) {
            SearchMode.BY_TEACHER -> currentQuery in teachers
            SearchMode.BY_CLASS -> currentQuery in classes
            SearchMode.BY_PERIOD -> false
        }
        if (!isValid) {
            _selectedQuery.value = null
            appPrefs.edit().remove(KEY_LAST_QUERY).apply()
        }
    }

    private fun isNetworkConnected(): Boolean {
        val cm = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun networkAvailableFlow(): Flow<Unit> = callbackFlow {
        val cm = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(Unit)
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                if (networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
                    trySend(Unit)
                }
            }
        }
        cm.registerDefaultNetworkCallback(callback)
        awaitClose {
            try {
                cm.unregisterNetworkCallback(callback)
            } catch (_: Exception) {
            }
        }
    }

    fun onAppEntered() {
        val now = System.currentTimeMillis()
        if (syncJob?.isActive == true) return
        if (lastSyncSucceeded && lastSyncStartedAtMillis > 0L && (now - lastSyncStartedAtMillis) < 15_000L) {
            return
        }

        lastSyncStartedAtMillis = now
        lastSyncSucceeded = false
        Log.d(SYNC_TAG, "sync started")

        syncJob = viewModelScope.launch {
            val serverRetryDelaysMs = longArrayOf(3_000L, 6_000L, 12_000L, 24_000L, 30_000L)
            var serverAttemptIndex = 0

            while (currentCoroutineContext().isActive) {
                _refreshStatus.update { it.copy(isRefreshing = true) }
                val freshData = repository.fetchFreshData()
                if (freshData != null) {
                    teachers = repository.allTeachers
                    validateSavedSelection()
                    val currentState = _uiState.value
                    if (currentState !is RoutineUiState.Success || currentState.entries != freshData) {
                        _uiState.value = RoutineUiState.Success(freshData)
                    }
                    lastSyncSucceeded = true
                    _refreshStatus.update {
                        it.copy(
                            lastUpdatedMillis = repository.lastSuccessMillis(),
                            isRefreshing = false,
                            lastRefreshFailed = false,
                            isOffline = false,
                            lastErrorReason = null,
                            failure = null
                        )
                    }
                    Log.d(SYNC_TAG, "sync succeeded")
                    break
                }

                val connected = isNetworkConnected()
                val failure = repository.lastFailure ?: if (!connected) {
                    FetchFailure.NoNetwork
                } else {
                    FetchFailure.Server(0)
                }
                val reason = repository.lastFetchError ?: "Unknown error"
                val isNoNetwork = failure is FetchFailure.NoNetwork || !connected
                Log.d(SYNC_TAG, "attempt failed ($failure): $reason")
                _refreshStatus.update {
                    it.copy(
                        lastUpdatedMillis = repository.lastSuccessMillis(),
                        isRefreshing = false,
                        lastRefreshFailed = true,
                        isOffline = failure is FetchFailure.NoNetwork,
                        lastErrorReason = if (failure is FetchFailure.NoNetwork) null else reason,
                        failure = failure
                    )
                }

                if (isNoNetwork) {
                    withTimeoutOrNull(60_000L) {
                        networkAvailableFlow().first()
                    }
                } else {
                    val waitMs = serverRetryDelaysMs[minOf(serverAttemptIndex, serverRetryDelaysMs.lastIndex)]
                    serverAttemptIndex++
                    delay(waitMs)
                }
            }
        }
    }

    fun onAppLeft() {
        syncJob?.cancel()
        syncJob = null
        _refreshStatus.update { it.copy(isRefreshing = false) }
    }

    fun setMode(mode: SearchMode) {
        _searchMode.value = mode
        _selectedQuery.value = null
        appPrefs.edit()
            .putString(KEY_LAST_MODE, mode.name)
            .remove(KEY_LAST_QUERY)
            .apply()
    }

    fun setQuery(query: String) {
        _selectedQuery.value = query
        appPrefs.edit()
            .putString(KEY_LAST_QUERY, query)
            .apply()
    }

    companion object {
        private const val SYNC_TAG = "RoutineSync"
        private const val APP_PREFS_NAME = "app_prefs"
        private const val KEY_LAST_MODE = "last_mode"
        private const val KEY_LAST_QUERY = "last_query"
    }
}
