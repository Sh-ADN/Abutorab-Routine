package com.abutorab.routine

import android.content.SharedPreferences
import com.abutorab.routine.data.FetchFailure
import com.abutorab.routine.data.ParseProblem
import com.abutorab.routine.data.RoutineDataSource
import com.abutorab.routine.data.RoutineEntry
import com.abutorab.routine.ui.RoutineUiState
import com.abutorab.routine.ui.RoutineViewModel
import com.abutorab.routine.ui.SearchMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RoutineViewModelTest {

    private class InMemorySharedPreferences : SharedPreferences {
        private val data = linkedMapOf<String, Any?>()

        override fun getAll(): MutableMap<String, *> = data.toMutableMap()
        override fun getString(key: String?, defValue: String?): String? =
            (data[key] as? String) ?: defValue
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
            @Suppress("UNCHECKED_CAST")
            ((data[key] as? Set<String>)?.toMutableSet() ?: defValues)
        override fun getInt(key: String?, defValue: Int): Int =
            (data[key] as? Int) ?: defValue
        override fun getLong(key: String?, defValue: Long): Long =
            (data[key] as? Long) ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float =
            (data[key] as? Float) ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean =
            (data[key] as? Boolean) ?: defValue
        override fun contains(key: String?): Boolean = data.containsKey(key)

        override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
            private val pending = linkedMapOf<String, Any?>()
            private val removals = linkedSetOf<String>()
            private var clearAll = false

            override fun putString(key: String?, value: String?): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }
            override fun putStringSet(key: String?, values: MutableSet<String>?): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = values?.toSet()
            }
            override fun putInt(key: String?, value: Int): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }
            override fun putLong(key: String?, value: Long): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }
            override fun putFloat(key: String?, value: Float): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }
            override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }
            override fun remove(key: String?): SharedPreferences.Editor = apply {
                if (key != null) removals.add(key)
            }
            override fun clear(): SharedPreferences.Editor = apply { clearAll = true }

            override fun commit(): Boolean {
                apply()
                return true
            }

            override fun apply() {
                if (clearAll) data.clear()
                removals.forEach { data.remove(it) }
                pending.forEach { (k, v) ->
                    if (v == null) data.remove(k) else data[k] = v
                }
            }
        }

        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
    }

    private class FakeRoutineDataSource(
        var cachedEntries: List<RoutineEntry>? = null,
        var cachedTeachers: List<String> = emptyList(),
        var initialLastSuccessMillis: Long = 0L
    ) : RoutineDataSource {
        override val allClasses: List<String> = listOf(
            "VI-A", "VI-B", "VII-A", "VII-B",
            "VIII-A", "VIII-B", "IX-A", "IX-B",
            "X-A", "X-B"
        )
        override var allTeachers: List<String> = cachedTeachers
        override var lastFailure: FetchFailure? = null
        override var lastFetchError: String? = null
        override var parseProblems: List<ParseProblem> = emptyList()

        var successMillis: Long = initialLastSuccessMillis
        var fetchCalls: Int = 0
        var nextFetchHandler: () -> List<RoutineEntry>? = { null }

        override fun lastSuccessMillis(): Long = successMillis

        override suspend fun readCache(): List<RoutineEntry>? {
            val cached = cachedEntries ?: return null
            allTeachers = cachedTeachers
            return cached
        }

        override suspend fun fetchFreshData(): List<RoutineEntry>? {
            fetchCalls++
            return nextFetchHandler()
        }
    }

    private fun sampleEntries(teacher: String = "A.D.N."): List<RoutineEntry> = listOf(
        RoutineEntry(day = 2, className = "IX-A", period = 1, subject = "Math", teacher = teacher),
        RoutineEntry(day = 3, className = "X-B", period = 2, subject = "Physics", teacher = teacher)
    )

    @Test
    fun a_onAppEnteredWithSuccessfulFetchGivesSuccessSetsLastUpdatedAndStopsJob() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val fresh = sampleEntries("A.D.N.")
            val repo = FakeRoutineDataSource().apply {
                nextFetchHandler = {
                    allTeachers = listOf("A.D.N.")
                    successMillis = 987_654L
                    lastFailure = null
                    lastFetchError = null
                    fresh
                }
            }
            val vm = RoutineViewModel(
                repository = repo,
                appPrefs = InMemorySharedPreferences(),
                nowMillis = { 10_000L }
            )
            runCurrent()
            assertTrue(vm.uiState.value is RoutineUiState.Loading)

            vm.onAppEntered()
            runCurrent()

            assertEquals(RoutineUiState.Success(fresh), vm.uiState.value)
            assertEquals(987_654L, vm.refreshStatus.value.lastUpdatedMillis)
            assertFalse(vm.refreshStatus.value.lastRefreshFailed)
            assertEquals(1, repo.fetchCalls)

            // Sync job has completed and does not schedule further fetches
            advanceTimeBy(120_000L)
            runCurrent()
            assertEquals(1, repo.fetchCalls)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun b_failureSetsLastRefreshFailedAndRetriesWith3_6_12_24_30SecondsInVirtualTime() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val repo = FakeRoutineDataSource().apply {
                nextFetchHandler = {
                    lastFailure = FetchFailure.Server(500)
                    lastFetchError = "Server error (500)"
                    null
                }
            }
            val vm = RoutineViewModel(
                repository = repo,
                appPrefs = InMemorySharedPreferences(),
                nowMillis = { 1_000L },
                isNetworkConnected = { true }
            )
            runCurrent()

            vm.onAppEntered()
            runCurrent()

            assertEquals(1, repo.fetchCalls)
            assertTrue(vm.refreshStatus.value.lastRefreshFailed)
            assertEquals(FetchFailure.Server(500), vm.refreshStatus.value.failure)

            val expectedWaits = longArrayOf(3_000L, 6_000L, 12_000L, 24_000L, 30_000L, 30_000L)
            var expectedCalls = 1
            for (waitMs in expectedWaits) {
                advanceTimeBy(waitMs - 1L)
                runCurrent()
                assertEquals(expectedCalls, repo.fetchCalls)

                advanceTimeBy(1L)
                runCurrent()
                expectedCalls++
                assertEquals(expectedCalls, repo.fetchCalls)
            }

            vm.onAppLeft()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun c_twoOnAppEnteredCallsWithin15SecondsStartOnlyOneSync() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            var clock = 100_000L
            val entries = sampleEntries("A.D.N.")
            val repo = FakeRoutineDataSource().apply {
                nextFetchHandler = {
                    allTeachers = listOf("A.D.N.")
                    successMillis = clock
                    entries
                }
            }
            val vm = RoutineViewModel(
                repository = repo,
                appPrefs = InMemorySharedPreferences(),
                nowMillis = { clock }
            )
            runCurrent()

            vm.onAppEntered()
            runCurrent()
            assertEquals(1, repo.fetchCalls)

            // Second call 14.999s later is debounced
            clock += 14_999L
            vm.onAppEntered()
            runCurrent()
            assertEquals(1, repo.fetchCalls)

            // Call at 15.000s starts a new sync
            clock += 1L
            vm.onAppEntered()
            runCurrent()
            assertEquals(2, repo.fetchCalls)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun d_onAppLeftCancelsSyncJob() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val repo = FakeRoutineDataSource().apply {
                nextFetchHandler = {
                    lastFailure = FetchFailure.Server(503)
                    lastFetchError = "Server error (503)"
                    null
                }
            }
            val vm = RoutineViewModel(
                repository = repo,
                appPrefs = InMemorySharedPreferences(),
                nowMillis = { 1_000L },
                isNetworkConnected = { true }
            )
            runCurrent()

            vm.onAppEntered()
            runCurrent()
            assertEquals(1, repo.fetchCalls)

            vm.onAppLeft()
            runCurrent()

            advanceTimeBy(120_000L)
            runCurrent()
            assertEquals(1, repo.fetchCalls)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun e_savedModeAndQueryAreRestoredFromPreferences() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val entries = sampleEntries("A.D.N.")
            val prefs = InMemorySharedPreferences().apply {
                edit()
                    .putString(RoutineViewModel.KEY_LAST_MODE, SearchMode.BY_TEACHER.name)
                    .putString(RoutineViewModel.KEY_LAST_QUERY, "A.D.N.")
                    .apply()
            }
            val repo = FakeRoutineDataSource(
                cachedEntries = entries,
                cachedTeachers = listOf("A.D.N.", "M.R.K.")
            )
            val vm = RoutineViewModel(
                repository = repo,
                appPrefs = prefs
            )
            runCurrent()

            assertEquals(SearchMode.BY_TEACHER, vm.searchMode.value)
            assertEquals("A.D.N.", vm.selectedQuery.value)
            assertEquals(RoutineUiState.Success(entries), vm.uiState.value)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun f_savedQueryMissingFromTeacherListIsCleared() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val entries = sampleEntries("A.D.N.")
            val prefs = InMemorySharedPreferences().apply {
                edit()
                    .putString(RoutineViewModel.KEY_LAST_MODE, SearchMode.BY_TEACHER.name)
                    .putString(RoutineViewModel.KEY_LAST_QUERY, "MISSING_TEACHER")
                    .apply()
            }
            val repo = FakeRoutineDataSource(
                cachedEntries = entries,
                cachedTeachers = listOf("A.D.N.", "M.R.K.")
            )
            val vm = RoutineViewModel(
                repository = repo,
                appPrefs = prefs
            )
            runCurrent()

            assertEquals(SearchMode.BY_TEACHER, vm.searchMode.value)
            assertNull(vm.selectedQuery.value)
            assertNull(prefs.getString(RoutineViewModel.KEY_LAST_QUERY, null))
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun g_rejectedResponseKeepsOldRoutineOnScreen() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val oldEntries = sampleEntries("A.D.N.")
            val repo = FakeRoutineDataSource(
                cachedEntries = oldEntries,
                cachedTeachers = listOf("A.D.N."),
                initialLastSuccessMillis = 50_000L
            ).apply {
                nextFetchHandler = {
                    lastFailure = FetchFailure.Rejected("Validation failed: too few entries")
                    lastFetchError = "Validation failed: too few entries"
                    null
                }
            }
            val vm = RoutineViewModel(
                repository = repo,
                appPrefs = InMemorySharedPreferences(),
                nowMillis = { 100_000L },
                isNetworkConnected = { true }
            )
            runCurrent()
            assertEquals(RoutineUiState.Success(oldEntries), vm.uiState.value)

            vm.onAppEntered()
            runCurrent()

            assertEquals(RoutineUiState.Success(oldEntries), vm.uiState.value)
            assertTrue(vm.refreshStatus.value.lastRefreshFailed)
            assertTrue(vm.refreshStatus.value.failure is FetchFailure.Rejected)
            assertEquals(50_000L, vm.refreshStatus.value.lastUpdatedMillis)

            vm.onAppLeft()
        } finally {
            Dispatchers.resetMain()
        }
    }
}
