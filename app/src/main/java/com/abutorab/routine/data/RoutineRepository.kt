package com.abutorab.routine.data

import android.content.Context
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.squareup.moshi.JsonClass
import com.squareup.moshi.JsonDataException
import com.squareup.moshi.JsonEncodingException
import com.squareup.moshi.Moshi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import retrofit2.HttpException
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import java.io.IOException
import java.net.NoRouteToHostException
import java.net.UnknownHostException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class DatabaseResponse(
    val teachers: List<String>,
    val masterGrid: List<List<String>>
)

@JsonClass(generateAdapter = true)
data class ServerProblem(
    val teacher: String? = null,
    val period: Int? = null,
    val severity: String? = null,
    val message: String? = null
)

@JsonClass(generateAdapter = true)
data class LessonsResponse(
    val schema: Int? = null,
    val version: String? = null,
    val updatedAt: Long? = null,
    val teachers: List<String>? = null,
    val lessons: List<List<Any?>>? = null,
    val problems: List<ServerProblem>? = null,
    val error: String? = null
)

data class RoutineEntry(
    val day: Int,
    val className: String,
    val period: Int,
    val subject: String,
    val teacher: String
)

sealed interface FetchFailure {
    data object NoNetwork : FetchFailure
    data class Server(val code: Int) : FetchFailure
    data class BadData(val reason: String) : FetchFailure
    data class Rejected(val reason: String) : FetchFailure
}

interface RoutineApi {
    @GET(ApiConfig.DATABASE_PATH)
    suspend fun getRoutine(): Response<ResponseBody>

    @GET(ApiConfig.LESSONS_PATH)
    suspend fun getLessons(): Response<ResponseBody>
}

object RetrofitClient {
    val moshi = Moshi.Builder()
        .build()

    private val okHttpClient = OkHttpClient.Builder()
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    val api: RoutineApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://script.google.com/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(RoutineApi::class.java)
    }
}

private fun isDeviceOnline(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        ?: return false
    val network = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(network) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}

interface RoutineDataSource {
    val allClasses: List<String>
    val allTeachers: List<String>
    val lastFailure: FetchFailure?
    val lastFetchError: String?
    val parseProblems: List<ParseProblem>

    fun lastSuccessMillis(): Long
    suspend fun readCache(): List<RoutineEntry>?
    suspend fun fetchFreshData(): List<RoutineEntry>?
}

class RoutineRepository internal constructor(
    private val prefs: SharedPreferences,
    private val fetchRoutine: suspend () -> Response<ResponseBody> = { RetrofitClient.api.getRoutine() },
    private val isOnline: () -> Boolean = { true },
    private val nowMillis: () -> Long = { System.currentTimeMillis() },
    private val logWarning: (String, Throwable?) -> Unit = { _, _ -> },
    private val fetchLessons: (suspend () -> Response<ResponseBody>)? = null
) : RoutineDataSource {
    constructor(context: Context) : this(
        prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
        fetchRoutine = { RetrofitClient.api.getRoutine() },
        isOnline = { isDeviceOnline(context.applicationContext) },
        nowMillis = { System.currentTimeMillis() },
        logWarning = { msg, err ->
            if (err != null) Log.w(TAG, msg, err) else Log.w(TAG, msg)
        },
        fetchLessons = { RetrofitClient.api.getLessons() }
    )

    override val allClasses: List<String> = listOf(
        "VI-A", "VI-B", "VII-A", "VII-B",
        "VIII-A", "VIII-B", "IX-A", "IX-B",
        "X-A", "X-B"
    )

    // Store ordered teachers derived directly from network response
    @Volatile
    override var allTeachers: List<String> = emptyList()
        private set

    @Volatile
    override var lastFailure: FetchFailure? = null
        private set

    @Volatile
    override var lastFetchError: String? = null
        private set

    private val fetchMutex = Mutex()

    private val _parseProblems = mutableListOf<ParseProblem>()
    override val parseProblems: List<ParseProblem>
        get() = synchronized(_parseProblems) { _parseProblems.toList() }

    private data class CachedLessonsSnapshot(
        val version: String?,
        val teachers: List<String>,
        val parseResult: ParseResult
    )

    private sealed interface LessonsAttemptResult {
        data class Success(val entries: List<RoutineEntry>) : LessonsAttemptResult
        data class TerminalFailure(val failure: FetchFailure, val error: Throwable? = null) : LessonsAttemptResult
        data class FallbackToLegacy(val reason: String, val error: Throwable? = null) : LessonsAttemptResult
    }

    @Volatile
    private var cachedLessonsSnapshot: CachedLessonsSnapshot? = null

    private fun parseStrictInt(value: Any?): Int? = when (value) {
        is Int -> value
        is Long -> if (value in Int.MIN_VALUE..Int.MAX_VALUE) value.toInt() else null
        is Double -> if (value.isFinite() && value % 1.0 == 0.0 && value >= Int.MIN_VALUE && value <= Int.MAX_VALUE) {
            value.toInt()
        } else {
            null
        }
        is Float -> if (value.isFinite() && value % 1f == 0f && value >= Int.MIN_VALUE && value <= Int.MAX_VALUE) {
            value.toInt()
        } else {
            null
        }
        else -> null
    }

    internal fun parseLessonsResponse(response: LessonsResponse): ParseResult {
        val teachers = response.teachers.orEmpty()
        val lessons = response.lessons.orEmpty()
        val entries = mutableListOf<RoutineEntry>()
        val problems = mutableListOf<ParseProblem>()

        for (problem in response.problems.orEmpty()) {
            problems.add(
                ParseProblem(
                    teacher = problem.teacher.orEmpty(),
                    period = problem.period ?: 0,
                    originalText = problem.severity.orEmpty(),
                    reason = problem.message?.takeIf { it.isNotBlank() } ?: "Server parse problem"
                )
            )
        }

        for (row in lessons) {
            if (row.size != 5) {
                problems.add(
                    ParseProblem(
                        teacher = "",
                        period = 0,
                        originalText = row.toString(),
                        reason = "Invalid lesson row length (${row.size}, expected 5)"
                    )
                )
                continue
            }

            val teacherIndex = parseStrictInt(row[0])
            val day = parseStrictInt(row[1])
            val period = parseStrictInt(row[2])
            val rawClassName = row[3] as? String
            val rawSubject = row[4] as? String

            val teacher = if (teacherIndex != null && teacherIndex in teachers.indices) {
                teachers[teacherIndex].takeIf { it.isNotBlank() }
            } else {
                null
            }

            val errorReason = when {
                teacher == null -> "Invalid teacherIndex '${row[0]}'"
                day == null || day !in MIN_VALID_DAY..MAX_VALID_DAY -> "Invalid day '${row[1]}'"
                period == null || period !in 1..7 -> "Invalid period '${row[2]}'"
                rawClassName == null || rawClassName.isBlank() -> "Invalid className '${row[3]}'"
                rawSubject == null || rawSubject.isBlank() -> "Invalid subject '${row[4]}'"
                else -> null
            }

            if (errorReason != null) {
                problems.add(
                    ParseProblem(
                        teacher = teacher.orEmpty(),
                        period = period ?: 0,
                        originalText = row.toString(),
                        reason = errorReason
                    )
                )
                continue
            }

            entries.add(
                RoutineEntry(
                    day = day!!,
                    className = rawClassName!!.trim(),
                    period = period!!,
                    subject = rawSubject!!.trim(),
                    teacher = teacher!!
                )
            )
        }

        return ParseResult(entries, problems)
    }

    private fun parseResponse(response: DatabaseResponse): ParseResult {
        val parsedEntries = mutableListOf<RoutineEntry>()
        val problems = mutableListOf<ParseProblem>()
        for (tIndex in response.teachers.indices) {
            val teacher = response.teachers[tIndex]
            val gridRow = response.masterGrid.getOrNull(tIndex) ?: continue

            for (colIndex in gridRow.indices) {
                if (colIndex == 4) continue // Break
                val period = if (colIndex < 4) colIndex + 1 else colIndex
                val cellStr = gridRow[colIndex]

                val cellResult = parseCell(cellStr, period, teacher)
                parsedEntries.addAll(cellResult.entries)
                problems.addAll(cellResult.problems)
            }
        }
        return ParseResult(parsedEntries, problems)
    }

    private fun commitParseProblems(problems: List<ParseProblem>) {
        synchronized(_parseProblems) {
            _parseProblems.clear()
            _parseProblems.addAll(problems)
        }
        for (problem in problems) {
            logWarning(
                "Parse problem [${problem.teacher}, P${problem.period}] '${problem.originalText}': ${problem.reason}",
                null
            )
        }
    }

    private fun getCachedEntryCount(): Int? {
        val savedCount = prefs.getInt(KEY_LAST_ENTRY_COUNT, -1)
        if (savedCount >= 0) return savedCount

        val cachedSource = prefs.getString(KEY_CACHED_SOURCE, null)
        if (cachedSource != SOURCE_LEGACY) {
            val lessonsJson = prefs.getString(KEY_CACHED_LESSONS, null)
            if (lessonsJson != null) {
                try {
                    val adapter = RetrofitClient.moshi.adapter(LessonsResponse::class.java)
                    val cachedResponse = adapter.fromJson(lessonsJson)
                    if (cachedResponse != null &&
                        cachedResponse.error == null &&
                        cachedResponse.schema == LESSONS_SCHEMA_VERSION &&
                        cachedResponse.teachers != null &&
                        cachedResponse.lessons != null
                    ) {
                        return parseLessonsResponse(cachedResponse).entries.size
                    }
                } catch (e: Exception) {
                    logWarning("Failed to parse existing lessons cache for validation", e)
                }
            }
        }

        val cacheJson = prefs.getString(KEY_CACHED_RESPONSE, null) ?: return null
        return try {
            val adapter = RetrofitClient.moshi.adapter(DatabaseResponse::class.java)
            val cachedResponse = adapter.fromJson(cacheJson) ?: return null
            parseResponse(cachedResponse).entries.size
        } catch (e: Exception) {
            logWarning("Failed to parse existing cache for validation", e)
            null
        }
    }

    private fun clearSuspectState() {
        if (prefs.contains(KEY_SUSPECT_HASH) ||
            prefs.contains(KEY_SUSPECT_COUNT) ||
            prefs.contains(KEY_SUSPECT_FIRST_MILLIS)
        ) {
            prefs.edit()
                .remove(KEY_SUSPECT_HASH)
                .remove(KEY_SUSPECT_COUNT)
                .remove(KEY_SUSPECT_FIRST_MILLIS)
                .apply()
        }
    }

    private fun validateTeachersAndEntries(
        teachers: List<String>,
        parsedEntries: List<RoutineEntry>,
        rawJson: String
    ): FetchFailure? {
        if (teachers.isEmpty()) {
            clearSuspectState()
            return FetchFailure.BadData("Validation failed: teachers list is empty")
        }
        if (parsedEntries.isEmpty()) {
            clearSuspectState()
            return FetchFailure.BadData("Validation failed: parsed entry list is empty")
        }

        val oldCount = getCachedEntryCount()
        if (oldCount != null && oldCount > 0 && parsedEntries.size * 2 < oldCount) {
            val now = nowMillis()
            val fingerprint = sha256Hex(rawJson)
            val storedHash = prefs.getString(KEY_SUSPECT_HASH, null)

            val count: Int
            val firstMillis: Long
            if (storedHash == fingerprint) {
                count = prefs.getInt(KEY_SUSPECT_COUNT, 0) + 1
                val savedFirst = prefs.getLong(KEY_SUSPECT_FIRST_MILLIS, 0L)
                firstMillis = if (savedFirst > 0L) savedFirst else now
                prefs.edit()
                    .putInt(KEY_SUSPECT_COUNT, count)
                    .putLong(KEY_SUSPECT_FIRST_MILLIS, firstMillis)
                    .apply()
            } else {
                count = 1
                firstMillis = now
                prefs.edit()
                    .putString(KEY_SUSPECT_HASH, fingerprint)
                    .putInt(KEY_SUSPECT_COUNT, count)
                    .putLong(KEY_SUSPECT_FIRST_MILLIS, firstMillis)
                    .apply()
            }

            if (count >= SUSPECT_MIN_SIGHTINGS && (now - firstMillis) >= SUSPECT_MIN_AGE_MILLIS) {
                clearSuspectState()
                return null
            }

            return FetchFailure.Rejected(
                "Validation failed: new entry count (${parsedEntries.size}) is less than 50% of cached count ($oldCount)"
            )
        }

        clearSuspectState()
        return null
    }

    internal fun validateResponse(
        response: DatabaseResponse,
        parsedEntries: List<RoutineEntry>,
        rawJson: String
    ): FetchFailure? {
        if (response.teachers.isEmpty()) {
            clearSuspectState()
            return FetchFailure.BadData("Validation failed: teachers list is empty")
        }
        if (response.masterGrid.size < response.teachers.size) {
            clearSuspectState()
            return FetchFailure.BadData(
                "Validation failed: masterGrid rows (${response.masterGrid.size}) < teachers (${response.teachers.size})"
            )
        }
        if (response.masterGrid.any { it.size < 8 }) {
            clearSuspectState()
            return FetchFailure.BadData("Validation failed: masterGrid row has fewer than 8 cells")
        }
        return validateTeachersAndEntries(response.teachers, parsedEntries, rawJson)
    }

    private fun failureReason(failure: FetchFailure): String = when (failure) {
        is FetchFailure.NoNetwork -> "No network connection"
        is FetchFailure.Server -> if (failure.code > 0) "Server error (${failure.code})" else "Server error"
        is FetchFailure.BadData -> failure.reason
        is FetchFailure.Rejected -> failure.reason
    }

    private fun failFetch(failure: FetchFailure, error: Throwable? = null): Result<List<RoutineEntry>> {
        val reason = failureReason(failure)
        lastFailure = failure
        lastFetchError = reason
        logWarning(reason, error)
        return Result.failure(error ?: IllegalStateException(reason))
    }

    private fun networkFailureFor(e: IOException): FetchFailure =
        if (!isOnline() || e is UnknownHostException || e is NoRouteToHostException) {
            FetchFailure.NoNetwork
        } else {
            FetchFailure.Server(0)
        }

    private fun loadLessonsSnapshotFromPrefs(expectedVersion: String): CachedLessonsSnapshot? {
        val inMemory = cachedLessonsSnapshot
        if (inMemory != null && inMemory.version == expectedVersion) {
            return inMemory
        }
        val lessonsJson = prefs.getString(KEY_CACHED_LESSONS, null) ?: return null
        return try {
            val adapter = RetrofitClient.moshi.adapter(LessonsResponse::class.java)
            val cached = adapter.fromJson(lessonsJson) ?: return null
            if (cached.error != null || cached.schema != LESSONS_SCHEMA_VERSION) return null
            val teachers = cached.teachers ?: return null
            if (teachers.isEmpty() || cached.lessons == null) return null
            val parseResult = parseLessonsResponse(cached)
            if (parseResult.entries.isEmpty()) return null
            val snapshot = CachedLessonsSnapshot(
                version = cached.version?.takeIf { it.isNotBlank() } ?: expectedVersion,
                teachers = teachers,
                parseResult = parseResult
            )
            cachedLessonsSnapshot = snapshot
            snapshot
        } catch (e: Exception) {
            logWarning("Failed to parse cached lessons for version check", e)
            null
        }
    }

    private suspend fun tryFetchLessons(): LessonsAttemptResult {
        val rawJson = try {
            val httpResponse = fetchLessons!!()
            if (!httpResponse.isSuccessful) {
                return LessonsAttemptResult.FallbackToLegacy("HTTP error (${httpResponse.code()})")
            }
            httpResponse.body()?.string()
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            return LessonsAttemptResult.FallbackToLegacy("HTTP error (${e.code()})", e)
        } catch (e: IOException) {
            return LessonsAttemptResult.TerminalFailure(networkFailureFor(e), e)
        } catch (e: Exception) {
            return LessonsAttemptResult.FallbackToLegacy(e.message ?: "Unexpected getLessons error", e)
        }

        if (rawJson.isNullOrBlank()) {
            return LessonsAttemptResult.FallbackToLegacy("Response body is empty")
        }

        val response = try {
            val adapter = RetrofitClient.moshi.adapter(LessonsResponse::class.java)
            adapter.fromJson(rawJson)
        } catch (e: JsonDataException) {
            return LessonsAttemptResult.FallbackToLegacy(
                e.message?.takeIf { it.isNotBlank() } ?: "Invalid JSON structure",
                e
            )
        } catch (e: JsonEncodingException) {
            return LessonsAttemptResult.FallbackToLegacy(
                e.message?.takeIf { it.isNotBlank() } ?: "Malformed JSON",
                e
            )
        } catch (e: IOException) {
            return LessonsAttemptResult.FallbackToLegacy(
                e.message?.takeIf { it.isNotBlank() } ?: "Unreadable JSON",
                e
            )
        }

        if (response == null) {
            return LessonsAttemptResult.FallbackToLegacy("Parsed response is null")
        }
        if (response.error != null) {
            return LessonsAttemptResult.FallbackToLegacy("Server returned error: ${response.error}")
        }
        if (response.schema != LESSONS_SCHEMA_VERSION) {
            return LessonsAttemptResult.FallbackToLegacy("Unsupported schema: ${response.schema}")
        }

        val version = response.version?.takeIf { it.isNotBlank() }
        val cachedVersion = prefs.getString(KEY_CACHED_VERSION, null)
        val cachedSource = prefs.getString(KEY_CACHED_SOURCE, null)
        if (version != null && version == cachedVersion && cachedSource == SOURCE_LESSONS) {
            val cachedSnapshot = loadLessonsSnapshotFromPrefs(version)
            if (cachedSnapshot != null) {
                prefs.edit()
                    .putLong(KEY_LAST_SUCCESS_MILLIS, nowMillis())
                    .remove(KEY_SUSPECT_HASH)
                    .remove(KEY_SUSPECT_COUNT)
                    .remove(KEY_SUSPECT_FIRST_MILLIS)
                    .apply()
                allTeachers = cachedSnapshot.teachers
                commitParseProblems(cachedSnapshot.parseResult.problems)
                lastFailure = null
                lastFetchError = null
                return LessonsAttemptResult.Success(cachedSnapshot.parseResult.entries)
            }
        }

        val teachers = response.teachers
            ?: return LessonsAttemptResult.FallbackToLegacy("Missing teachers list")
        if (response.lessons == null) {
            return LessonsAttemptResult.FallbackToLegacy("Missing lessons list")
        }

        val parseResult = parseLessonsResponse(response)
        val validationFailure = validateTeachersAndEntries(teachers, parseResult.entries, rawJson)
        if (validationFailure != null) {
            return LessonsAttemptResult.TerminalFailure(validationFailure)
        }

        val editor = prefs.edit()
            .putString(KEY_CACHED_LESSONS, rawJson)
            .putString(KEY_CACHED_SOURCE, SOURCE_LESSONS)
            .putLong(KEY_LAST_SUCCESS_MILLIS, nowMillis())
            .putInt(KEY_LAST_ENTRY_COUNT, parseResult.entries.size)
            .remove(KEY_SUSPECT_HASH)
            .remove(KEY_SUSPECT_COUNT)
            .remove(KEY_SUSPECT_FIRST_MILLIS)
        if (version != null) {
            editor.putString(KEY_CACHED_VERSION, version)
        } else {
            editor.remove(KEY_CACHED_VERSION)
        }
        editor.apply()

        cachedLessonsSnapshot = CachedLessonsSnapshot(version, teachers, parseResult)
        allTeachers = teachers
        commitParseProblems(parseResult.problems)
        lastFailure = null
        lastFetchError = null
        return LessonsAttemptResult.Success(parseResult.entries)
    }

    private suspend fun fetchLegacyRoutine(): Result<List<RoutineEntry>> {
        try {
            val httpResponse = fetchRoutine()
            if (!httpResponse.isSuccessful) {
                return failFetch(FetchFailure.Server(httpResponse.code()))
            }

            val rawJson = httpResponse.body()?.string()
            if (rawJson.isNullOrBlank()) {
                clearSuspectState()
                return failFetch(FetchFailure.BadData("Response body is empty"))
            }

            val response = try {
                val adapter = RetrofitClient.moshi.adapter(DatabaseResponse::class.java)
                adapter.fromJson(rawJson)
            } catch (e: JsonDataException) {
                clearSuspectState()
                return failFetch(
                    FetchFailure.BadData(e.message?.takeIf { it.isNotBlank() } ?: "Invalid JSON structure"),
                    e
                )
            } catch (e: JsonEncodingException) {
                clearSuspectState()
                return failFetch(
                    FetchFailure.BadData(e.message?.takeIf { it.isNotBlank() } ?: "Malformed JSON"),
                    e
                )
            } catch (e: IOException) {
                clearSuspectState()
                return failFetch(
                    FetchFailure.BadData(e.message?.takeIf { it.isNotBlank() } ?: "Unreadable JSON"),
                    e
                )
            }

            if (response == null) {
                clearSuspectState()
                return failFetch(FetchFailure.BadData("Parsed response is null"))
            }

            // Parse into temporary variables; only commit side info after validation passes
            val parseResult = parseResponse(response)
            val validationFailure = validateResponse(response, parseResult.entries, rawJson)
            if (validationFailure != null) {
                return failFetch(validationFailure)
            }

            prefs.edit()
                .putString(KEY_CACHED_RESPONSE, rawJson)
                .putString(KEY_CACHED_SOURCE, SOURCE_LEGACY)
                .putLong(KEY_LAST_SUCCESS_MILLIS, nowMillis())
                .putInt(KEY_LAST_ENTRY_COUNT, parseResult.entries.size)
                .remove(KEY_SUSPECT_HASH)
                .remove(KEY_SUSPECT_COUNT)
                .remove(KEY_SUSPECT_FIRST_MILLIS)
                .apply()

            cachedLessonsSnapshot = null
            allTeachers = response.teachers
            commitParseProblems(parseResult.problems)
            lastFailure = null
            lastFetchError = null
            return Result.success(parseResult.entries)
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            return failFetch(FetchFailure.Server(e.code()), e)
        } catch (e: JsonDataException) {
            clearSuspectState()
            return failFetch(FetchFailure.BadData(e.message?.takeIf { it.isNotBlank() } ?: "Invalid JSON structure"), e)
        } catch (e: JsonEncodingException) {
            clearSuspectState()
            return failFetch(FetchFailure.BadData(e.message?.takeIf { it.isNotBlank() } ?: "Malformed JSON"), e)
        } catch (e: IOException) {
            return failFetch(networkFailureFor(e), e)
        } catch (e: Exception) {
            return failFetch(FetchFailure.Server(0), e)
        }
    }

    internal suspend fun fetchValidateAndStore(): Result<List<RoutineEntry>> = fetchMutex.withLock {
        if (!isOnline()) {
            return@withLock failFetch(FetchFailure.NoNetwork)
        }

        if (fetchLessons != null) {
            when (val attempt = tryFetchLessons()) {
                is LessonsAttemptResult.Success -> return@withLock Result.success(attempt.entries)
                is LessonsAttemptResult.TerminalFailure -> {
                    return@withLock failFetch(attempt.failure, attempt.error)
                }
                is LessonsAttemptResult.FallbackToLegacy -> {
                    logWarning(
                        "getLessons unavailable (${attempt.reason}), falling back to getFullDatabase",
                        attempt.error
                    )
                }
            }
        }

        fetchLegacyRoutine()
    }

    override fun lastSuccessMillis(): Long = prefs.getLong(KEY_LAST_SUCCESS_MILLIS, 0L)

    private fun readLessonsCache(lessonsJson: String): List<RoutineEntry>? {
        return try {
            val adapter = RetrofitClient.moshi.adapter(LessonsResponse::class.java)
            val response = adapter.fromJson(lessonsJson) ?: return null
            if (response.error != null || response.schema != LESSONS_SCHEMA_VERSION) return null
            val teachers = response.teachers ?: return null
            if (response.lessons == null) return null
            val parseResult = parseLessonsResponse(response)
            cachedLessonsSnapshot = CachedLessonsSnapshot(
                version = response.version?.takeIf { it.isNotBlank() },
                teachers = teachers,
                parseResult = parseResult
            )
            allTeachers = teachers
            commitParseProblems(parseResult.problems)
            parseResult.entries
        } catch (e: Exception) {
            logWarning("Failed to parse cached lessons routine", e)
            null
        }
    }

    private fun readLegacyCache(): List<RoutineEntry>? {
        val cacheJson = prefs.getString(KEY_CACHED_RESPONSE, null) ?: return null
        return try {
            val adapter = RetrofitClient.moshi.adapter(DatabaseResponse::class.java)
            val response = adapter.fromJson(cacheJson) ?: return null
            val parseResult = parseResponse(response)
            allTeachers = response.teachers
            commitParseProblems(parseResult.problems)
            parseResult.entries
        } catch (e: Exception) {
            logWarning("Failed to parse cached routine", e)
            null
        }
    }

    override suspend fun readCache(): List<RoutineEntry>? = withContext(Dispatchers.IO) {
        val cachedSource = prefs.getString(KEY_CACHED_SOURCE, null)
        if (cachedSource == SOURCE_LEGACY) {
            return@withContext readLegacyCache()
        }

        val lessonsJson = prefs.getString(KEY_CACHED_LESSONS, null)
        if (lessonsJson != null) {
            val cachedLessons = readLessonsCache(lessonsJson)
            if (cachedLessons != null) {
                return@withContext cachedLessons
            }
        }

        readLegacyCache()
    }

    override suspend fun fetchFreshData(): List<RoutineEntry>? = withContext(Dispatchers.IO) {
        fetchValidateAndStore().getOrNull()
    }

    companion object {
        private const val TAG = "RoutineRepository"
        internal const val PREFS_NAME = "routine_cache"
        internal const val KEY_CACHED_RESPONSE = "cached_response"
        internal const val KEY_CACHED_LESSONS = "cached_lessons"
        internal const val KEY_CACHED_SOURCE = "cached_source"
        internal const val KEY_CACHED_VERSION = "cached_version"
        internal const val SOURCE_LESSONS = "lessons"
        internal const val SOURCE_LEGACY = "legacy"
        internal const val LESSONS_SCHEMA_VERSION = 1
        internal const val KEY_LAST_SUCCESS_MILLIS = "last_success_millis"
        internal const val KEY_LAST_ENTRY_COUNT = "last_entry_count"
        internal const val KEY_SUSPECT_HASH = "suspect_hash"
        internal const val KEY_SUSPECT_COUNT = "suspect_count"
        internal const val KEY_SUSPECT_FIRST_MILLIS = "suspect_first_millis"
        internal const val SUSPECT_MIN_SIGHTINGS = 3
        internal const val SUSPECT_MIN_AGE_MILLIS = 10L * 60L * 1000L

        internal fun sha256Hex(input: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }
    }
}
