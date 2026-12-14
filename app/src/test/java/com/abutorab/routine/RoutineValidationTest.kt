package com.abutorab.routine

import android.content.SharedPreferences
import com.abutorab.routine.data.DatabaseResponse
import com.abutorab.routine.data.FetchFailure
import com.abutorab.routine.data.RetrofitClient
import com.abutorab.routine.data.RoutineRepository
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

class RoutineValidationTest {

    private class FakeSharedPreferences : SharedPreferences {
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

    private fun jsonResponse(teachers: List<String>, masterGrid: List<List<String>>): String {
        val adapter = RetrofitClient.moshi.adapter(DatabaseResponse::class.java)
        return adapter.toJson(DatabaseResponse(teachers = teachers, masterGrid = masterGrid))
    }

    private fun buildPayload(lessonCount: Int, teacherPrefix: String = "Teacher", invalidCells: Int = 0): String {
        val teachers = listOf("${teacherPrefix}A", "${teacherPrefix}B")
        val row0 = MutableList(8) { "" }
        val validCols = listOf(0, 1, 2, 3, 5, 6, 7)
        var remaining = lessonCount
        var idx = 0
        while (remaining > 0 && idx < validCols.size) {
            val col = validCols[idx]
            val lines = mutableListOf<String>()
            val take = if (idx == validCols.lastIndex) remaining else minOf(remaining, 2)
            repeat(take) { step ->
                val day = 2 + ((idx + step) % 5)
                lines += "Math X-A ($day)"
            }
            row0[col] = lines.joinToString("\n")
            remaining -= take
            idx++
        }
        val row1 = MutableList(8) { "" }
        repeat(invalidCells.coerceAtMost(3)) { c ->
            row1[c] = "InvalidTokenWithoutClass (2)"
        }
        return jsonResponse(teachers, listOf(row0, row1))
    }

    private fun okHttpJson(json: String): Response<okhttp3.ResponseBody> =
        Response.success(json.toResponseBody("application/json".toMediaType()))

    @Test
    fun rejectedOnFirstSightingAndPreservesSideInfoAndCache() = runBlocking {
        val prefs = FakeSharedPreferences()
        var now = 1_000_000L
        var online = true
        val baselineJson = buildPayload(lessonCount = 10, teacherPrefix = "Base", invalidCells = 1)
        val smallJson = buildPayload(lessonCount = 4, teacherPrefix = "Small", invalidCells = 2)
        var nextResponse: () -> Response<okhttp3.ResponseBody> = { okHttpJson(baselineJson) }

        val repo = RoutineRepository(
            prefs = prefs,
            fetchRoutine = { nextResponse() },
            isOnline = { online },
            nowMillis = { now },
            logWarning = { _, _ -> }
        )

        val baselineEntries = repo.fetchFreshData()
        assertNotNull(baselineEntries)
        assertEquals(10, baselineEntries!!.size)
        assertEquals(listOf("BaseA", "BaseB"), repo.allTeachers)
        assertEquals(1, repo.parseProblems.size)
        assertEquals(10, prefs.getInt(RoutineRepository.KEY_LAST_ENTRY_COUNT, -1))
        assertNull(repo.lastFailure)

        // Small payload (< 50% of 10) rejected on first sighting
        now += 60_000L
        nextResponse = { okHttpJson(smallJson) }
        val rejectedResult = repo.fetchFreshData()
        assertNull(rejectedResult)
        assertTrue(repo.lastFailure is FetchFailure.Rejected)

        // Side information & cached routine must remain untouched
        assertEquals(listOf("BaseA", "BaseB"), repo.allTeachers)
        assertEquals(1, repo.parseProblems.size)
        assertEquals("BaseB", repo.parseProblems.first().teacher)
        assertEquals(10, prefs.getInt(RoutineRepository.KEY_LAST_ENTRY_COUNT, -1))
        assertEquals(baselineJson, prefs.getString(RoutineRepository.KEY_CACHED_RESPONSE, null))
        assertEquals(1, prefs.getInt(RoutineRepository.KEY_SUSPECT_COUNT, 0))
        assertEquals(now, prefs.getLong(RoutineRepository.KEY_SUSPECT_FIRST_MILLIS, 0L))
    }

    @Test
    fun acceptedAfterThirdSightingAndTenMinutesAndResetsSuspectState() = runBlocking {
        val prefs = FakeSharedPreferences()
        var now = 1_000_000L
        val baselineJson = buildPayload(lessonCount = 10, teacherPrefix = "Base", invalidCells = 1)
        val smallJson = buildPayload(lessonCount = 4, teacherPrefix = "Small", invalidCells = 2)
        var nextResponse: () -> Response<okhttp3.ResponseBody> = { okHttpJson(baselineJson) }

        val repo = RoutineRepository(
            prefs = prefs,
            fetchRoutine = { nextResponse() },
            isOnline = { true },
            nowMillis = { now },
            logWarning = { _, _ -> }
        )

        assertNotNull(repo.fetchFreshData())

        // Sighting 1 at t = 2_000_000
        val firstSighting = 2_000_000L
        now = firstSighting
        nextResponse = { okHttpJson(smallJson) }
        assertNull(repo.fetchFreshData())
        assertTrue(repo.lastFailure is FetchFailure.Rejected)
        assertEquals(1, prefs.getInt(RoutineRepository.KEY_SUSPECT_COUNT, 0))

        // Sighting 2 after 11 minutes: still rejected because count < 3
        now = firstSighting + 11L * 60_000L
        assertNull(repo.fetchFreshData())
        assertTrue(repo.lastFailure is FetchFailure.Rejected)
        assertEquals(2, prefs.getInt(RoutineRepository.KEY_SUSPECT_COUNT, 0))
        assertEquals(listOf("BaseA", "BaseB"), repo.allTeachers)

        // Sighting 3 (count == 3 and >= 10 minutes elapsed): accepted!
        now += 1_000L
        val acceptedEntries = repo.fetchFreshData()
        assertNotNull(acceptedEntries)
        assertEquals(4, acceptedEntries!!.size)
        assertNull(repo.lastFailure)
        assertEquals(listOf("SmallA", "SmallB"), repo.allTeachers)
        assertEquals(2, repo.parseProblems.size)
        assertEquals(4, prefs.getInt(RoutineRepository.KEY_LAST_ENTRY_COUNT, -1))
        assertEquals(smallJson, prefs.getString(RoutineRepository.KEY_CACHED_RESPONSE, null))

        // Suspect keys must be cleared after acceptance
        assertFalse(prefs.contains(RoutineRepository.KEY_SUSPECT_HASH))
        assertFalse(prefs.contains(RoutineRepository.KEY_SUSPECT_COUNT))
        assertFalse(prefs.contains(RoutineRepository.KEY_SUSPECT_FIRST_MILLIS))
    }

    @Test
    fun thirdSightingBeforeTenMinutesIsStillRejected() = runBlocking {
        val prefs = FakeSharedPreferences()
        var now = 1_000_000L
        val baselineJson = buildPayload(lessonCount = 10, teacherPrefix = "Base")
        val smallJson = buildPayload(lessonCount = 4, teacherPrefix = "Small")
        var nextResponse: () -> Response<okhttp3.ResponseBody> = { okHttpJson(baselineJson) }

        val repo = RoutineRepository(
            prefs = prefs,
            fetchRoutine = { nextResponse() },
            isOnline = { true },
            nowMillis = { now },
            logWarning = { _, _ -> }
        )
        assertNotNull(repo.fetchFreshData())

        nextResponse = { okHttpJson(smallJson) }
        val t0 = 5_000_000L
        now = t0
        assertNull(repo.fetchFreshData())
        now = t0 + 4L * 60_000L
        assertNull(repo.fetchFreshData())
        now = t0 + 9L * 60_000L + 59_000L
        assertNull(repo.fetchFreshData())
        assertTrue(repo.lastFailure is FetchFailure.Rejected)
        assertEquals(3, prefs.getInt(RoutineRepository.KEY_SUSPECT_COUNT, 0))

        // Now cross 10 minutes on 4th sighting -> accepted
        now = t0 + 10L * 60_000L
        val accepted = repo.fetchFreshData()
        assertNotNull(accepted)
        assertEquals(4, accepted!!.size)
    }

    @Test
    fun differentSuspectPayloadResetsSightingCountAndTimestamp() = runBlocking {
        val prefs = FakeSharedPreferences()
        var now = 1_000_000L
        val baselineJson = buildPayload(lessonCount = 10, teacherPrefix = "Base")
        val smallJsonA = buildPayload(lessonCount = 4, teacherPrefix = "SmallA")
        val smallJsonB = buildPayload(lessonCount = 4, teacherPrefix = "SmallB")
        var nextResponse: () -> Response<okhttp3.ResponseBody> = { okHttpJson(baselineJson) }

        val repo = RoutineRepository(
            prefs = prefs,
            fetchRoutine = { nextResponse() },
            isOnline = { true },
            nowMillis = { now },
            logWarning = { _, _ -> }
        )
        assertNotNull(repo.fetchFreshData())

        now = 2_000_000L
        nextResponse = { okHttpJson(smallJsonA) }
        assertNull(repo.fetchFreshData())
        now = 2_300_000L
        assertNull(repo.fetchFreshData())
        assertEquals(2, prefs.getInt(RoutineRepository.KEY_SUSPECT_COUNT, 0))

        // Different payload even past 10 minutes must reset count to 1 and first_millis to now
        now = 3_000_000L
        nextResponse = { okHttpJson(smallJsonB) }
        assertNull(repo.fetchFreshData())
        assertTrue(repo.lastFailure is FetchFailure.Rejected)
        assertEquals(1, prefs.getInt(RoutineRepository.KEY_SUSPECT_COUNT, 0))
        assertEquals(3_000_000L, prefs.getLong(RoutineRepository.KEY_SUSPECT_FIRST_MILLIS, 0L))
        assertEquals(
            RoutineRepository.sha256Hex(smallJsonB),
            prefs.getString(RoutineRepository.KEY_SUSPECT_HASH, null)
        )
    }

    @Test
    fun classifiesNoNetworkServerAndBadDataTruthfullyWithoutTouchingSideInfo() = runBlocking {
        val prefs = FakeSharedPreferences()
        var now = 1_000_000L
        var online = true
        val baselineJson = buildPayload(lessonCount = 10, teacherPrefix = "Base", invalidCells = 1)
        var nextResponse: () -> Response<okhttp3.ResponseBody> = { okHttpJson(baselineJson) }

        val repo = RoutineRepository(
            prefs = prefs,
            fetchRoutine = { nextResponse() },
            isOnline = { online },
            nowMillis = { now },
            logWarning = { _, _ -> }
        )
        assertNotNull(repo.fetchFreshData())

        // NoNetwork
        online = false
        assertNull(repo.fetchFreshData())
        assertEquals(FetchFailure.NoNetwork, repo.lastFailure)

        // Server 503
        online = true
        nextResponse = { Response.error(503, "Service Unavailable".toResponseBody("text/plain".toMediaType())) }
        assertNull(repo.fetchFreshData())
        assertEquals(FetchFailure.Server(503), repo.lastFailure)

        // BadData (malformed JSON)
        nextResponse = { okHttpJson("{not valid json") }
        assertNull(repo.fetchFreshData())
        assertTrue(repo.lastFailure is FetchFailure.BadData)

        // Side info preserved
        assertEquals(listOf("BaseA", "BaseB"), repo.allTeachers)
        assertEquals(1, repo.parseProblems.size)
    }
}
