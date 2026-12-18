package com.abutorab.routine.ui

import android.content.Context
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.abutorab.routine.data.FetchFailure
import com.abutorab.routine.data.RoutineDataSource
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
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

sealed class RoutineUiState {
    object Loading : RoutineUiState()
    data class Success(val entries: List<RoutineEntry>) : RoutineUiState()
}

data class RefreshStatus(
    val lastUpdatedMillis: Long = 0L,
    val lastRefreshFailed: Boolean = false,
    val isOffline: Boolean = false,
    val lastErrorReason: String? = null,
    val failure: FetchFailure? = null
)

enum class SearchMode {
    BY_CLASS, BY_TEACHER, BY_PERIOD
}

private val RETRY_DELAYS_MS = longArrayOf(3_000L, 6_000L, 12_000L, 24_000L, 30_000L)

fun nextRetryDelayMillis(attemptIndex: Int): Long {
    val idx = attemptIndex.coerceAtLeast(0).coerceAtMost(RETRY_DELAYS_MS.lastIndex)
    return RETRY_DELAYS_MS[idx]
}

class RoutineViewModel(
    private val repository: RoutineDataSource,
    private val appPrefs: SharedPreferences,
    private val nowMillis: () -> Long = { System.currentTimeMillis() },
    private val isNetworkConnected: () -> Boolean = { true },
    private val networkAvailableFlow: () -> Flow<Unit> = { emptyFlow() },
    private val waitRetry: suspend (Long) -> Unit = { delay(it) },
    private val waitForNetwork: suspend (Long) -> Unit = { timeoutMs ->
        withTimeoutOrNull(timeoutMs) {
            networkAvailableFlow().first()
        }
    },
    private val logDebug: (String) -> Unit = {}
) : ViewModel() {

    private val _uiState = MutableStateFlow<RoutineUiState>(RoutineUiState.Loading)
    val uiState: StateFlow<RoutineUiState> = _uiState.asStateFlow()

    private val _refreshStatus = MutableStateFlow(
        RefreshStatus(lastUpdatedMillis = repository.lastSuccessMillis())
    )
    val refreshStatus: StateFlow<RefreshStatus> = _refreshStatus.asStateFlow()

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

    fun onAppEntered() {
        val now = nowMillis()
        if (syncJob?.isActive == true) return
        if (lastSyncSucceeded && lastSyncStartedAtMillis > 0L && (now - lastSyncStartedAtMillis) < 15_000L) {
            return
        }

        lastSyncStartedAtMillis = now
        lastSyncSucceeded = false
        logDebug("sync started")

        syncJob = viewModelScope.launch {
            var serverAttemptIndex = 0

            while (currentCoroutineContext().isActive) {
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
                            lastRefreshFailed = false,
                            isOffline = false,
                            lastErrorReason = null,
                            failure = null
                        )
                    }
                    logDebug("sync succeeded")
                    break
                }

                val connected = isNetworkConnected()
                val failure = repository.lastFailure ?: if (!connected) {
                    FetchFailure.NoNetwork
                } else {
                    FetchFailure.Server(0)
                }
                val reason = repository.lastFetchError ?: "Unknown error"
                logDebug("attempt failed ($failure): $reason")
                _refreshStatus.update {
                    it.copy(
                        lastUpdatedMillis = repository.lastSuccessMillis(),
                        lastRefreshFailed = true,
                        isOffline = failure is FetchFailure.NoNetwork,
                        lastErrorReason = if (failure is FetchFailure.NoNetwork) null else reason,
                        failure = failure
                    )
                }

                if (!connected) {
                    waitForNetwork(60_000L)
                    waitRetry(3_000L)
                } else {
                    val waitMs = nextRetryDelayMillis(serverAttemptIndex)
                    serverAttemptIndex++
                    waitRetry(waitMs)
                }
            }
        }
    }

    fun onAppLeft() {
        syncJob?.cancel()
        syncJob = null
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

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val appContext = context.applicationContext
            return RoutineViewModel(
                repository = RoutineRepository(appContext),
                appPrefs = appContext.getSharedPreferences(APP_PREFS_NAME, Context.MODE_PRIVATE),
                nowMillis = { System.currentTimeMillis() },
                isNetworkConnected = { isDeviceNetworkConnected(appContext) },
                networkAvailableFlow = { createNetworkAvailableFlow(appContext) },
                logDebug = { msg -> Log.d(SYNC_TAG, msg) }
            ) as T
        }
    }

    companion object {
        private const val SYNC_TAG = "RoutineSync"
        private const val APP_PREFS_NAME = "app_prefs"
        internal const val KEY_LAST_MODE = "last_mode"
        internal const val KEY_LAST_QUERY = "last_query"

        private fun isDeviceNetworkConnected(context: Context): Boolean {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }

        private fun createNetworkAvailableFlow(context: Context): Flow<Unit> = callbackFlow {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            if (cm == null) {
                close()
                return@callbackFlow
            }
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
    }
}
