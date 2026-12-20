package com.abutorab.routine.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle
import com.abutorab.routine.CrashReporter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

abstract class BaseRoutineWidgetReceiver(
    private val tag: String
) : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val appContext = context.applicationContext ?: context
        val pendingResult = try {
            goAsync()
        } catch (t: Throwable) {
            CrashReporter.recordNonFatal(appContext, "$tag.onUpdate.goAsync", t)
            return
        }
        val handler = CoroutineExceptionHandler { _, throwable ->
            CrashReporter.recordNonFatal(appContext, "$tag.onUpdate", throwable)
        }
        try {
            CoroutineScope(SupervisorJob() + Dispatchers.IO + handler).launch {
                try {
                    WidgetUpdater.updateWidgets(appContext, appWidgetIds)
                    WidgetUpdater.scheduleNext(appContext)
                } catch (t: CancellationException) {
                    throw t
                } catch (t: Throwable) {
                    CrashReporter.recordNonFatal(appContext, "$tag.onUpdate.work", t)
                } finally {
                    runCatching { pendingResult?.finish() }
                }
            }
        } catch (t: Throwable) {
            CrashReporter.recordNonFatal(appContext, "$tag.onUpdate.launch", t)
            runCatching { pendingResult?.finish() }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        val appContext = context.applicationContext ?: context
        val pendingResult = try {
            goAsync()
        } catch (t: Throwable) {
            CrashReporter.recordNonFatal(appContext, "$tag.onOptionsChanged.goAsync", t)
            return
        }
        val handler = CoroutineExceptionHandler { _, throwable ->
            CrashReporter.recordNonFatal(appContext, "$tag.onOptionsChanged", throwable)
        }
        try {
            CoroutineScope(SupervisorJob() + Dispatchers.IO + handler).launch {
                try {
                    WidgetUpdater.updateWidget(appContext, appWidgetId)
                } catch (t: CancellationException) {
                    throw t
                } catch (t: Throwable) {
                    CrashReporter.recordNonFatal(appContext, "$tag.onOptionsChanged.work", t)
                } finally {
                    runCatching { pendingResult?.finish() }
                }
            }
        } catch (t: Throwable) {
            CrashReporter.recordNonFatal(appContext, "$tag.onOptionsChanged.launch", t)
            runCatching { pendingResult?.finish() }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val appContext = context.applicationContext ?: context
        try {
            WidgetPrefs.removeTeachers(appContext, appWidgetIds)
            WidgetUpdater.cancelScheduled(appContext)
            WidgetUpdater.scheduleNext(appContext)
        } catch (t: Throwable) {
            CrashReporter.recordNonFatal(appContext, "$tag.onDeleted", t)
        }
    }

    override fun onEnabled(context: Context) {
        val appContext = context.applicationContext ?: context
        try {
            WidgetUpdater.scheduleNext(appContext)
        } catch (t: Throwable) {
            CrashReporter.recordNonFatal(appContext, "$tag.onEnabled", t)
        }
    }

    override fun onDisabled(context: Context) {
        val appContext = context.applicationContext ?: context
        try {
            WidgetUpdater.cancelScheduled(appContext)
        } catch (t: Throwable) {
            CrashReporter.recordNonFatal(appContext, "$tag.onDisabled", t)
        }
    }
}

class NowWidgetReceiver : BaseRoutineWidgetReceiver("NowWidgetReceiver")

class NowNextWidgetReceiver : BaseRoutineWidgetReceiver("NowNextWidgetReceiver")

class TodayWidgetReceiver : BaseRoutineWidgetReceiver("TodayWidgetReceiver")
