package com.abutorab.routine

import android.app.Application
import android.content.Context

class RoutineApplication : Application() {
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        CrashReporter.install(base)
    }
}
