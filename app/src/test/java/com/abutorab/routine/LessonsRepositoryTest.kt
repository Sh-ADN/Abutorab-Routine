package com.abutorab.routine

import android.content.SharedPreferences
import com.abutorab.routine.data.ApiConfig
import com.abutorab.routine.data.DatabaseResponse
import com.abutorab.routine.data.FetchFailure
import com.abutorab.routine.data.RetrofitClient
import com.abutorab.routine.data.RoutineEntry
import com.abutorab.routine.data.RoutineRepository
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.io.IOException
import java.net.UnknownHostException

class LessonsRepositoryTest {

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

    private fun okHttpJson(json: String): Response<ResponseBody> =
        Response.success(json.toResponseBody("application/json".toMediaType()))

    private fun legacyPayload(teacher: String = "LegacyT"): String {
        val row = listOf("Math X-A (2)", "", "", "", "", "", "", "")
        return RetrofitClient.moshi.adapter(DatabaseResponse::class.java)
            .toJson(DatabaseResponse(teachers = listOf(teacher), masterGrid = listOf(row)))
    }

    @Test
    fun apiConfigLessonsPathUsesSameScriptPathWithGetLessonsAction() {
        assertEquals(
            ApiConfig.DATABASE_PATH.replace("action=getFullDatabase", "action=getLessons"),
            ApiConfig.LESSONS_PATH
        )
    }

    @Test
    fun mapsValidGetLessonsJsonAndCachesWithoutDeletingLegacyCache() = runBlocking {
        val prefs = FakeSharedPreferences().apply {
            edit().putString(RoutineRepository.KEY_CACHED_RESPONSE, "{\"legacy\":true}").apply()
        }
        val json = """
            {
              "schema": 1,
              "version": "ver-42",
              "updatedAt": 1765800000000,
              "teachers": ["H.M.", "A.D.N."],
              "lessons": [
                [0, 3, 2, "X-B", "Eng-2"],
                [1, 6, 7, "IX-A", "Math"]
              ],
              "problems": [
                {"teacher": "H.M.", "period": 3, "severity": "warning", "message": "Duplicate slot"}
              ]
            }
        """.trimIndent()

        var legacyCalls = 0
        val repo = RoutineRepository(
            prefs = prefs,
            fetchRoutine = {
                legacyCalls++
                okHttpJson(legacyPayload())
            },
            fetchLessons = { okHttpJson(json) },
            isOnline = { true },
            nowMillis = { 555_000L }
        )

        val entries = repo.fetchFreshData()
        assertNotNull(entries)
        assertEquals(
            listOf(
                RoutineEntry(day = 3, className = "X-B", period = 2, subject = "Eng-2", teacher = "H.M."),
                RoutineEntry(day = 6, className = "IX-A", period = 7, subject = "Math", teacher = "A.D.N.")
            ),
            entries
        )
        assertEquals(0, legacyCalls)
        assertEquals(listOf("H.M.", "A.D.N."), repo.allTeachers)
        assertEquals(1, repo.parseProblems.size)
        assertEquals("H.M.", repo.parseProblems[0].teacher)
        assertEquals(3, repo.parseProblems[0].period)
        assertEquals("Duplicate slot", repo.parseProblems[0].reason)
        assertNull(repo.lastFailure)

        assertEquals(json, prefs.getString(RoutineRepository.KEY_CACHED_LESSONS, null))
        assertEquals(RoutineRepository.SOURCE_LESSONS, prefs.getString(RoutineRepository.KEY_CACHED_SOURCE, null))
        assertEquals("ver-42", prefs.getString(RoutineRepository.KEY_CACHED_VERSION, null))
        assertEquals("{\"legacy\":true}", prefs.getString(RoutineRepository.KEY_CACHED_RESPONSE, null))
        assertEquals(2, prefs.getInt(RoutineRepository.KEY_LAST_ENTRY_COUNT, -1))
        assertEquals(555_000L, prefs.getLong(RoutineRepository.KEY_LAST_SUCCESS_MILLIS, 0L))

        val freshInstance = RoutineRepository(prefs = prefs)
        val cachedEntries = freshInstance.readCache()
        assertEquals(entries, cachedEntries)
        assertEquals(listOf("H.M.", "A.D.N."), freshInstance.allTeachers)
    }

    @Test
    fun skipsInvalidLessonRowsAndCountsThemAsParseProblems() = runBlocking {
        val prefs = FakeSharedPreferences()
        val json = """
            {
              "schema": 1,
              "version": "ver-invalid-rows",
              "teachers": ["H.M.", "A.D.N."],
              "lessons": [
                [0, 2, 1, "X-A", "Bangla"],
                [0, 3, 2, "X-B"],
                ["0", 3, 2, "X-B", "Eng"],
                [99, 3, 2, "X-B", "Eng"],
                [0, 1, 2, "X-B", "Eng"],
                [0, 7, 2, "X-B", "Eng"],
                [0, 2.5, 2, "X-B", "Eng"],
                [0, 3, 0, "X-B", "Eng"],
                [0, 3, 8, "X-B", "Eng"],
                [0, 3, 2, 123, "Eng"],
                [0, 3, 2, "   ", "Eng"],
                [0, 3, 2, "X-B", ""],
                [1, 5, 4, "VIII-A", "Science"]
              ],
              "problems": [
                {"teacher": "H.M.", "period": 1, "severity": "error", "message": "Server warning"}
              ]
            }
        """.trimIndent()

        val repo = RoutineRepository(
            prefs = prefs,
            fetchLessons = { okHttpJson(json) },
            fetchRoutine = { okHttpJson(legacyPayload()) },
            isOnline = { true }
        )

        val entries = repo.fetchFreshData()
        assertNotNull(entries)
        assertEquals(
            listOf(
                RoutineEntry(day = 2, className = "X-A", period = 1, subject = "Bangla", teacher = "H.M."),
                RoutineEntry(day = 5, className = "VIII-A", period = 4, subject = "Science", teacher = "A.D.N.")
            ),
            entries
        )
        // 1 server problem + 11 invalid rows skipped = 12 problems
        assertEquals(12, repo.parseProblems.size)
        assertEquals("Server warning", repo.parseProblems.first().reason)
    }

    @Test
    fun serverErrorPayloadTriggersFallbackToLegacyGetFullDatabase() = runBlocking {
        val prefs = FakeSharedPreferences()
        var legacyCalls = 0
        val repo = RoutineRepository(
            prefs = prefs,
            fetchLessons = { okHttpJson("""{"error":"Sheet temporarily unavailable"}""") },
            fetchRoutine = {
                legacyCalls++
                okHttpJson(legacyPayload(teacher = "FallbackTeacher"))
            },
            isOnline = { true },
            nowMillis = { 222_000L }
        )

        val entries = repo.fetchFreshData()
        assertNotNull(entries)
        assertEquals(1, legacyCalls)
        assertEquals(
            listOf(RoutineEntry(day = 2, className = "X-A", period = 1, subject = "Math", teacher = "FallbackTeacher")),
            entries
        )
        assertEquals(listOf("FallbackTeacher"), repo.allTeachers)
        assertEquals(RoutineRepository.SOURCE_LEGACY, prefs.getString(RoutineRepository.KEY_CACHED_SOURCE, null))
        assertNull(repo.lastFailure)
    }

    @Test
    fun schemaOtherThanOneTriggersFallbackToLegacyGetFullDatabase() = runBlocking {
        val prefs = FakeSharedPreferences()
        var legacyCalls = 0
        val schemaTwoJson = """
            {
              "schema": 2,
              "version": "ver-2",
              "teachers": ["H.M."],
              "lessons": [[0, 2, 1, "X-A", "Math"]]
            }
        """.trimIndent()

        val repo = RoutineRepository(
            prefs = prefs,
            fetchLessons = { okHttpJson(schemaTwoJson) },
            fetchRoutine = {
                legacyCalls++
                okHttpJson(legacyPayload(teacher = "LegacySchemaFallback"))
            },
            isOnline = { true }
        )

        val entries = repo.fetchFreshData()
        assertNotNull(entries)
        assertEquals(1, legacyCalls)
        assertEquals("LegacySchemaFallback", entries!!.single().teacher)
    }

    @Test
    fun networkErrorDoesNotTriggerFallbackToLegacy() = runBlocking {
        val prefs = FakeSharedPreferences()
        var legacyCalls = 0
        val repo = RoutineRepository(
            prefs = prefs,
            fetchLessons = { throw UnknownHostException("script.google.com") },
            fetchRoutine = {
                legacyCalls++
                okHttpJson(legacyPayload())
            },
            isOnline = { true }
        )

        val entries = repo.fetchFreshData()
        assertNull(entries)
        assertEquals(0, legacyCalls)
        assertEquals(FetchFailure.NoNetwork, repo.lastFailure)

        // General IOException when online also stays failed without fallback
        val socketDropRepo = RoutineRepository(
            prefs = prefs,
            fetchLessons = { throw IOException("Connection reset") },
            fetchRoutine = {
                legacyCalls++
                okHttpJson(legacyPayload())
            },
            isOnline = { true }
        )
        assertNull(socketDropRepo.fetchFreshData())
        assertEquals(0, legacyCalls)
        assertEquals(FetchFailure.Server(0), socketDropRepo.lastFailure)
    }

    @Test
    fun sameVersionSkipsReparsingAndKeepsCachedRoutine() = runBlocking {
        val prefs = FakeSharedPreferences()
        var now = 100_000L
        val firstJson = """
            {
              "schema": 1,
              "version": "v-2026-01",
              "teachers": ["H.M."],
              "lessons": [[0, 2, 1, "X-A", "Physics"]],
              "problems": [{"teacher": "H.M.", "period": 1, "severity": "warning", "message": "Initial note"}]
            }
        """.trimIndent()
        // Same version; invalid/different lessons prove re-parsing of lessons is skipped
        val secondSameVersionJson = """
            {
              "schema": 1,
              "version": "v-2026-01",
              "teachers": ["OTHER"],
              "lessons": [[99, 9, 9, "", ""]],
              "problems": []
            }
        """.trimIndent()

        var nextJson = firstJson
        val repo = RoutineRepository(
            prefs = prefs,
            fetchLessons = { okHttpJson(nextJson) },
            fetchRoutine = { okHttpJson(legacyPayload()) },
            isOnline = { true },
            nowMillis = { now }
        )

        val firstEntries = repo.fetchFreshData()
        assertEquals(
            listOf(RoutineEntry(day = 2, className = "X-A", period = 1, subject = "Physics", teacher = "H.M.")),
            firstEntries
        )

        now = 200_000L
        nextJson = secondSameVersionJson
        val secondEntries = repo.fetchFreshData()

        assertEquals(firstEntries, secondEntries)
        assertEquals(listOf("H.M."), repo.allTeachers)
        assertEquals(1, repo.parseProblems.size)
        assertEquals("Initial note", repo.parseProblems.single().reason)
        assertEquals(firstJson, prefs.getString(RoutineRepository.KEY_CACHED_LESSONS, null))
        assertEquals(200_000L, repo.lastSuccessMillis())
        assertFalse(prefs.contains(RoutineRepository.KEY_SUSPECT_HASH))
    }

    @Test
    fun fiftyPercentDropValidationAlsoProtectsGetLessonsWithoutFallback() = runBlocking {
        val prefs = FakeSharedPreferences()
        var now = 1_000_000L
        val largeJson = """
            {
              "schema": 1,
              "version": "v1",
              "teachers": ["H.M."],
              "lessons": [
                [0, 2, 1, "X-A", "Sub1"],
                [0, 2, 2, "X-A", "Sub2"],
                [0, 2, 3, "X-A", "Sub3"],
                [0, 2, 4, "X-A", "Sub4"],
                [0, 3, 1, "X-A", "Sub5"],
                [0, 3, 2, "X-A", "Sub6"]
              ]
            }
        """.trimIndent()
        val smallJson = """
            {
              "schema": 1,
              "version": "v2",
              "teachers": ["Small"],
              "lessons": [
                [0, 2, 1, "X-A", "OnlyOne"]
              ]
            }
        """.trimIndent()

        var nextJson = largeJson
        var legacyCalls = 0
        val repo = RoutineRepository(
            prefs = prefs,
            fetchLessons = { okHttpJson(nextJson) },
            fetchRoutine = {
                legacyCalls++
                okHttpJson(legacyPayload())
            },
            isOnline = { true },
            nowMillis = { now }
        )

        val baseline = repo.fetchFreshData()
        assertEquals(6, baseline!!.size)

        now += 60_000L
        nextJson = smallJson
        val rejected = repo.fetchFreshData()
        assertNull(rejected)
        assertEquals(0, legacyCalls)
        assertTrue(repo.lastFailure is FetchFailure.Rejected)
        assertEquals(listOf("H.M."), repo.allTeachers)
        assertEquals(largeJson, prefs.getString(RoutineRepository.KEY_CACHED_LESSONS, null))
        assertEquals("v1", prefs.getString(RoutineRepository.KEY_CACHED_VERSION, null))
    }
}
