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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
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

class RoutineRepository internal constructor(
    private val prefs: SharedPreferences,
    private val fetchRoutine: suspend () -> Response<ResponseBody> = { RetrofitClient.api.getRoutine() },
    private val isOnline: () -> Boolean = { true },
    private val nowMillis: () -> Long = { System.currentTimeMillis() },
    private val logWarning: (String, Throwable?) -> Unit = { _, _ -> }
) {
    constructor(context: Context) : this(
        prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
        fetchRoutine = { RetrofitClient.api.getRoutine() },
        isOnline = { isDeviceOnline(context.applicationContext) },
        nowMillis = { System.currentTimeMillis() },
        logWarning = { msg, err ->
            if (err != null) Log.w(TAG, msg, err) else Log.w(TAG, msg)
        }
    )

    val allClasses: List<String> = listOf(
        "VI-A", "VI-B", "VII-A", "VII-B",
        "VIII-A", "VIII-B", "IX-A", "IX-B",
        "X-A", "X-B"
    )

    // Store ordered teachers derived directly from network response
    @Volatile
    var allTeachers: List<String> = emptyList()
        private set

    @Volatile
    var lastFailure: FetchFailure? = null
        private set

    @Volatile
    var lastFetchError: String? = null
        private set

    private val fetchMutex = Mutex()

    private val _parseProblems = mutableListOf<ParseProblem>()
    val parseProblems: List<ParseProblem>
        get() = synchronized(_parseProblems) { _parseProblems.toList() }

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

    internal suspend fun fetchValidateAndStore(): Result<List<RoutineEntry>> = fetchMutex.withLock {
        if (!isOnline()) {
            return@withLock failFetch(FetchFailure.NoNetwork)
        }

        try {
            val httpResponse = fetchRoutine()
            if (!httpResponse.isSuccessful) {
                return@withLock failFetch(FetchFailure.Server(httpResponse.code()))
            }

            val rawJson = httpResponse.body()?.string()
            if (rawJson.isNullOrBlank()) {
                clearSuspectState()
                return@withLock failFetch(FetchFailure.BadData("Response body is empty"))
            }

            val response = try {
                val adapter = RetrofitClient.moshi.adapter(DatabaseResponse::class.java)
                adapter.fromJson(rawJson)
            } catch (e: JsonDataException) {
                clearSuspectState()
                return@withLock failFetch(
                    FetchFailure.BadData(e.message?.takeIf { it.isNotBlank() } ?: "Invalid JSON structure"),
                    e
                )
            } catch (e: JsonEncodingException) {
                clearSuspectState()
                return@withLock failFetch(
                    FetchFailure.BadData(e.message?.takeIf { it.isNotBlank() } ?: "Malformed JSON"),
                    e
                )
            } catch (e: IOException) {
                clearSuspectState()
                return@withLock failFetch(
                    FetchFailure.BadData(e.message?.takeIf { it.isNotBlank() } ?: "Unreadable JSON"),
                    e
                )
            }

            if (response == null) {
                clearSuspectState()
                return@withLock failFetch(FetchFailure.BadData("Parsed response is null"))
            }

            // Parse into temporary variables; only commit side info after validation passes
            val parseResult = parseResponse(response)
            val validationFailure = validateResponse(response, parseResult.entries, rawJson)
            if (validationFailure != null) {
                return@withLock failFetch(validationFailure)
            }

            prefs.edit()
                .putString(KEY_CACHED_RESPONSE, rawJson)
                .putLong(KEY_LAST_SUCCESS_MILLIS, nowMillis())
                .putInt(KEY_LAST_ENTRY_COUNT, parseResult.entries.size)
                .remove(KEY_SUSPECT_HASH)
                .remove(KEY_SUSPECT_COUNT)
                .remove(KEY_SUSPECT_FIRST_MILLIS)
                .apply()

            allTeachers = response.teachers
            commitParseProblems(parseResult.problems)
            lastFailure = null
            lastFetchError = null
            Result.success(parseResult.entries)
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            failFetch(FetchFailure.Server(e.code()), e)
        } catch (e: JsonDataException) {
            clearSuspectState()
            failFetch(FetchFailure.BadData(e.message?.takeIf { it.isNotBlank() } ?: "Invalid JSON structure"), e)
        } catch (e: JsonEncodingException) {
            clearSuspectState()
            failFetch(FetchFailure.BadData(e.message?.takeIf { it.isNotBlank() } ?: "Malformed JSON"), e)
        } catch (e: IOException) {
            val failure = if (!isOnline() || e is UnknownHostException || e is NoRouteToHostException) {
                FetchFailure.NoNetwork
            } else {
                FetchFailure.Server(0)
            }
            failFetch(failure, e)
        } catch (e: Exception) {
            failFetch(FetchFailure.Server(0), e)
        }
    }

    fun lastSuccessMillis(): Long = prefs.getLong(KEY_LAST_SUCCESS_MILLIS, 0L)

    suspend fun readCache(): List<RoutineEntry>? = withContext(Dispatchers.IO) {
        val cacheJson = prefs.getString(KEY_CACHED_RESPONSE, null) ?: return@withContext null
        try {
            val adapter = RetrofitClient.moshi.adapter(DatabaseResponse::class.java)
            val response = adapter.fromJson(cacheJson) ?: return@withContext null
            val parseResult = parseResponse(response)
            allTeachers = response.teachers
            commitParseProblems(parseResult.problems)
            parseResult.entries
        } catch (e: Exception) {
            logWarning("Failed to parse cached routine", e)
            null
        }
    }

    suspend fun fetchFreshData(): List<RoutineEntry>? = withContext(Dispatchers.IO) {
        fetchValidateAndStore().getOrNull()
    }

    fun getRoutine(): Flow<List<RoutineEntry>> = flow {
        var hasCache = false
        val cacheJson = prefs.getString(KEY_CACHED_RESPONSE, null)
        if (cacheJson != null) {
            try {
                val adapter = RetrofitClient.moshi.adapter(DatabaseResponse::class.java)
                val response = adapter.fromJson(cacheJson)
                if (response != null) {
                    val parseResult = parseResponse(response)
                    allTeachers = response.teachers
                    commitParseProblems(parseResult.problems)
                    emit(parseResult.entries)
                    hasCache = true
                }
            } catch (e: Exception) {
                logWarning("Failed to parse cached routine", e)
            }
        }

        fetchValidateAndStore()
            .onSuccess { parsedEntries ->
                emit(parsedEntries)
            }
            .onFailure { error ->
                if (!hasCache) {
                    throw error
                }
            }
    }.flowOn(Dispatchers.IO)

    companion object {
        private const val TAG = "RoutineRepository"
        internal const val PREFS_NAME = "routine_cache"
        internal const val KEY_CACHED_RESPONSE = "cached_response"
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
