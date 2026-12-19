package com.abutorab.routine.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.updateAll
import com.abutorab.routine.CrashReporter
import com.abutorab.routine.SchoolClock
import com.abutorab.routine.parseToMinutesHelper
import com.abutorab.routine.periodsConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Calendar

class NowWidgetUpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val appContext = context.applicationContext ?: context
        val pendingResult = try {
            goAsync()
        } catch (t: Throwable) {
            CrashReporter.recordNonFatal(appContext, "NowWidgetUpdateReceiver.goAsync", t)
            return
        }
        val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
            CrashReporter.recordNonFatal(appContext, "NowWidgetUpdateReceiver", throwable)
        }
        try {
            CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler).launch {
                try {
                    WidgetUpdater.updateAll(appContext)
                } catch (t: CancellationException) {
                    throw t
                } catch (t: Throwable) {
                    CrashReporter.recordNonFatal(appContext, "NowWidgetUpdateReceiver.updateAll", t)
                } finally {
                    runCatching { pendingResult.finish() }
                }
            }
        } catch (t: Throwable) {
            CrashReporter.recordNonFatal(appContext, "NowWidgetUpdateReceiver.onReceive", t)
            runCatching { pendingResult.finish() }
        }
    }
}

object WidgetUpdater {
    const val ACTION_PERIOD_ALARM = "com.abutorab.routine.widget.ACTION_PERIOD_ALARM"
    private const val ALARM_REQUEST_CODE = 4201

    @Volatile
    private var lastAppContext: Context? = null

    private val updaterExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        CrashReporter.recordNonFatal(lastAppContext, "WidgetUpdater.updaterScope", throwable)
    }

    private val updaterScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + updaterExceptionHandler)

    private val periodBoundaryMinutes: List<Int> by lazy {
        periodsConfig.flatMap { period ->
            val parts = period.time.split("-")
            if (parts.size == 2) {
                listOf(parseToMinutesHelper(parts[0]), parseToMinutesHelper(parts[1]))
            } else {
                emptyList()
            }
        }.distinct().sorted()
    }

    internal fun nextPeriodBoundaryMillis(now: Calendar = SchoolClock.now()): Long {
        val target = SchoolClock.calendarAt(now.timeInMillis)
        val day = SchoolClock.dayNumber(target)
        val nowMinutes = SchoolClock.minutesSinceMidnight(target)

        if (day != null) {
            val nextBoundaryMin = periodBoundaryMinutes.firstOrNull { it > nowMinutes }
            if (nextBoundaryMin != null) {
                target.set(Calendar.HOUR_OF_DAY, nextBoundaryMin / 60)
                target.set(Calendar.MINUTE, nextBoundaryMin % 60)
                target.set(Calendar.SECOND, 0)
                target.set(Calendar.MILLISECOND, 0)
                if (target.timeInMillis > now.timeInMillis) {
                    return target.timeInMillis
                }
            }
        }

        // Next boundary is tomorrow 00:00:00.000 in Bangladesh time
        target.add(Calendar.DAY_OF_MONTH, 1)
        target.set(Calendar.HOUR_OF_DAY, 0)
        target.set(Calendar.MINUTE, 0)
        target.set(Calendar.SECOND, 0)
        target.set(Calendar.MILLISECOND, 0)
        return target.timeInMillis
    }

    private fun alarmPendingIntent(context: Context): PendingIntent {
        val appContext = context.applicationContext ?: context
        val intent = Intent(appContext, NowWidgetUpdateReceiver::class.java).apply {
            action = ACTION_PERIOD_ALARM
        }
        return PendingIntent.getBroadcast(
            appContext,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun hasAnyPlacedWidgets(context: Context): Boolean {
        return try {
            val manager = AppWidgetManager.getInstance(context)
            val nowIds = manager.getAppWidgetIds(ComponentName(context, NowWidgetReceiver::class.java))
            val nowNextIds = manager.getAppWidgetIds(ComponentName(context, NowNextWidgetReceiver::class.java))
            val todayIds = manager.getAppWidgetIds(ComponentName(context, TodayWidgetReceiver::class.java))
            nowIds.isNotEmpty() || nowNextIds.isNotEmpty() || todayIds.isNotEmpty()
        } catch (t: Throwable) {
            CrashReporter.recordNonFatal(context, "WidgetUpdater.hasAnyPlacedWidgets", t)
            false
        }
    }

    fun scheduleNext(context: Context) {
        val appContext = context.applicationContext ?: context
        lastAppContext = appContext
        try {
            if (!hasAnyPlacedWidgets(appContext)) {
                cancelScheduled(appContext)
                return
            }

            val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val triggerAtMillis = nextPeriodBoundaryMillis(SchoolClock.now())
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                alarmPendingIntent(appContext)
            )
        } catch (t: Throwable) {
            CrashReporter.recordNonFatal(appContext, "WidgetUpdater.scheduleNext", t)
        }
    }

    fun cancelScheduled(context: Context) {
        val appContext = context.applicationContext ?: context
        lastAppContext = appContext
        try {
            if (hasAnyPlacedWidgets(appContext)) return
            val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            alarmManager.cancel(alarmPendingIntent(appContext))
        } catch (t: Throwable) {
            CrashReporter.recordNonFatal(appContext, "WidgetUpdater.cancelScheduled", t)
        }
    }

    suspend fun updateWidget(context: Context, appWidgetId: Int) {
        val appContext = context.applicationContext ?: context
        lastAppContext = appContext
        try {
            val glanceId = runCatching {
                GlanceAppWidgetManager(appContext).getGlanceIdBy(appWidgetId)
            }.getOrNull()

            val providerClassName = AppWidgetManager.getInstance(appContext)
                .getAppWidgetInfo(appWidgetId)?.provider?.className

            when (providerClassName) {
                TodayWidgetReceiver::class.java.name -> {
                    if (glanceId != null) {
                        TodayWidget().update(appContext, glanceId)
                    } else {
                        TodayWidget().updateAll(appContext)
                    }
                }
                NowNextWidgetReceiver::class.java.name -> {
                    if (glanceId != null) {
                        NowNextWidget().update(appContext, glanceId)
                    } else {
                        NowNextWidget().updateAll(appContext)
                    }
                }
                NowWidgetReceiver::class.java.name -> {
                    if (glanceId != null) {
                        NowWidget().update(appContext, glanceId)
                    } else {
                        NowWidget().updateAll(appContext)
                    }
                }
                else -> {
                    NowWidget().updateAll(appContext)
                    NowNextWidget().updateAll(appContext)
                    TodayWidget().updateAll(appContext)
                }
            }
            scheduleNext(appContext)
        } catch (t: CancellationException) {
            throw t
        } catch (t: Throwable) {
            CrashReporter.recordNonFatal(appContext, "WidgetUpdater.updateWidget", t)
        }
    }

    suspend fun updateAll(context: Context) {
        val appContext = context.applicationContext ?: context
        lastAppContext = appContext
        try {
            NowWidget().updateAll(appContext)
            NowNextWidget().updateAll(appContext)
            TodayWidget().updateAll(appContext)
            scheduleNext(appContext)
        } catch (t: CancellationException) {
            throw t
        } catch (t: Throwable) {
            CrashReporter.recordNonFatal(appContext, "WidgetUpdater.updateAll", t)
        }
    }

    fun launchUpdateAll(context: Context) {
        val appContext = context.applicationContext ?: context
        lastAppContext = appContext
        try {
            if (!hasAnyPlacedWidgets(appContext)) return
            updaterScope.launch {
                updateAll(appContext)
            }
        } catch (t: Throwable) {
            CrashReporter.recordNonFatal(appContext, "WidgetUpdater.launchUpdateAll", t)
        }
    }
}
