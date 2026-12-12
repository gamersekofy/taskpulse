package com.example.wear

import android.app.Application
import androidx.appfunctions.service.AppFunctionConfiguration
import com.example.wear.appfunctions.WatchTaskPulseAppFunctions

class TaskPulseWearApplication : Application(), AppFunctionConfiguration.Provider {
    override val appFunctionConfiguration: AppFunctionConfiguration
        get() = AppFunctionConfiguration.Builder()
            .addEnclosingClassFactory(WatchTaskPulseAppFunctions::class.java) {
                WatchTaskPulseAppFunctions()
            }
            .build()
}
