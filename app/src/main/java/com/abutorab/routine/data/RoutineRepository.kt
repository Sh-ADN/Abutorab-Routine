package com.abutorab.routine.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import com.squareup.moshi.Moshi
import com.squareup.moshi.JsonClass
import okhttp3.OkHttpClient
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

interface RoutineApi {
    @GET(ApiConfig.DATABASE_PATH)
    suspend fun getRoutine(): DatabaseResponse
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

class RoutineRepository(private val context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("routine_cache", Context.MODE_PRIVATE)

    val allClasses: List<String> = listOf(
        "VI-A", "VI-B", "VII-A", "VII-B", 
        "VIII-A", "VIII-B", "IX-A", "IX-B", 
        "X-A", "X-B"
    )

    // Store ordered teachers derived directly from network response
    var allTeachers: List<String> = emptyList()
        private set

    @Volatile
    var lastFetchError: String? = null
        private set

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

    private fun processResponse(response: DatabaseResponse): List<RoutineEntry> {
        val result = parseResponse(response)
        synchronized(_parseProblems) {
            _parseProblems.clear()
            _parseProblems.addAll(result.problems)
        }
        for (problem in result.problems) {
            Log.w(
                TAG,
                "Parse problem [${problem.teacher}, P${problem.period}] '${problem.originalText}': ${problem.reason}"
            )
        }
        return result.entries
    }

    private fun getCachedEntryCount(): Int? {
        val cacheJson = prefs.getString("cached_response", null) ?: return null
        return try {
            val adapter = RetrofitClient.moshi.adapter(DatabaseResponse::class.java)
            val cachedResponse = adapter.fromJson(cacheJson) ?: return null
            parseResponse(cachedResponse).entries.size
        } catch (e: Exception) {
            Log.w(TAG, "Failed to parse existing cache for validation", e)
            null
        }
    }

    private fun validateResponse(response: DatabaseResponse, parsedEntries: List<RoutineEntry>): String? {
        if (response.teachers.isEmpty()) {
            return "Validation failed: teachers list is empty"
        }
        if (response.masterGrid.size < response.teachers.size) {
            return "Validation failed: masterGrid rows (${response.masterGrid.size}) < teachers (${response.teachers.size})"
        }
        if (response.masterGrid.any { it.size < 8 }) {
            return "Validation failed: masterGrid row has fewer than 8 cells"
        }
        if (parsedEntries.isEmpty()) {
            return "Validation failed: parsed entry list is empty"
        }
        val oldCount = getCachedEntryCount()
        if (oldCount != null && oldCount > 0 && parsedEntries.size * 2 < oldCount) {
            return "Validation failed: new entry count (${parsedEntries.size}) is less than 50% of cached count ($oldCount)"
        }
        return null
    }

    private suspend fun fetchValidateAndStore(): Result<List<RoutineEntry>> {
        return try {
            val response = RetrofitClient.api.getRoutine()
            val parsedEntries = processResponse(response)

            val validationError = validateResponse(response, parsedEntries)
            if (validationError != null) {
                throw IllegalStateException(validationError)
            }

            val adapter = RetrofitClient.moshi.adapter(DatabaseResponse::class.java)
            val json = adapter.toJson(response)
            prefs.edit()
                .putString("cached_response", json)
                .putLong("last_success_millis", System.currentTimeMillis())
                .apply()

            allTeachers = response.teachers
            lastFetchError = null
            Result.success(parsedEntries)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            val reason = e.message?.takeIf { it.isNotBlank() } ?: e::class.java.simpleName
            lastFetchError = reason
            Log.w(TAG, reason, e)
            Result.failure(e)
        }
    }

    fun lastSuccessMillis(): Long = prefs.getLong("last_success_millis", 0L)

    suspend fun fetchFreshData(): List<RoutineEntry>? = withContext(Dispatchers.IO) {
        fetchValidateAndStore().getOrNull()
    }

    fun getRoutine(): Flow<List<RoutineEntry>> = flow {
        var hasCache = false
        val cacheJson = prefs.getString("cached_response", null)
        if (cacheJson != null) {
            try {
                val adapter = RetrofitClient.moshi.adapter(DatabaseResponse::class.java)
                val response = adapter.fromJson(cacheJson)
                if (response != null) {
                    val parsedEntries = processResponse(response)
                    allTeachers = response.teachers
                    emit(parsedEntries)
                    hasCache = true
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to parse cached routine", e)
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
    }
}
