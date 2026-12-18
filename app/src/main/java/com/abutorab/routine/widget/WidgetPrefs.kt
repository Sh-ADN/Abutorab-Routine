package com.abutorab.routine.widget

import android.content.Context
import android.content.SharedPreferences

object WidgetPrefs {
    const val PREFS_NAME = "widget_prefs"
    private const val KEY_TEACHER_PREFIX = "teacher_"

    private fun keyFor(appWidgetId: Int): String = "$KEY_TEACHER_PREFIX$appWidgetId"

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getTeacher(context: Context, appWidgetId: Int): String? =
        getTeacher(prefs(context), appWidgetId)

    fun getTeacher(prefs: SharedPreferences, appWidgetId: Int): String? =
        prefs.getString(keyFor(appWidgetId), null)?.takeIf { it.isNotBlank() }

    fun setTeacher(context: Context, appWidgetId: Int, teacher: String) {
        setTeacher(prefs(context), appWidgetId, teacher)
    }

    fun setTeacher(prefs: SharedPreferences, appWidgetId: Int, teacher: String) {
        prefs.edit().putString(keyFor(appWidgetId), teacher).apply()
    }

    fun removeTeacher(context: Context, appWidgetId: Int) {
        removeTeacher(prefs(context), appWidgetId)
    }

    fun removeTeacher(prefs: SharedPreferences, appWidgetId: Int) {
        prefs.edit().remove(keyFor(appWidgetId)).apply()
    }

    fun removeTeachers(context: Context, appWidgetIds: IntArray) {
        removeTeachers(prefs(context), appWidgetIds)
    }

    fun removeTeachers(prefs: SharedPreferences, appWidgetIds: IntArray) {
        if (appWidgetIds.isEmpty()) return
        val editor = prefs.edit()
        for (appWidgetId in appWidgetIds) {
            editor.remove(keyFor(appWidgetId))
        }
        editor.apply()
    }
}
