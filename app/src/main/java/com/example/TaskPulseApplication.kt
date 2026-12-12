package com.example

import android.app.Application
import androidx.appfunctions.service.AppFunctionConfiguration
import com.example.appfunctions.TaskPulseAppFunctions

class TaskPulseApplication : Application(), AppFunctionConfiguration.Provider {
    override val appFunctionConfiguration: AppFunctionConfiguration
        get() = AppFunctionConfiguration.Builder()
            .addEnclosingClassFactory(TaskPulseAppFunctions::class.java) {
                TaskPulseAppFunctions()
            }
            .build()
}
