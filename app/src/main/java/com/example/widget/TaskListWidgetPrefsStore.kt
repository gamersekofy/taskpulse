package com.example.widget

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.taskListWidgetPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "taskpulse_task_list_widget_prefs"
)

enum class TaskListWidgetFilter(
    val title: String,
    val subtitle: String,
    val emptyHint: String
) {
    INBOX(
        title = "Inbox",
        subtitle = "Unfiled tasks without a project",
        emptyHint = "Inbox is clear — tap + to capture a task"
    ),
    TODAY(
        title = "Today",
        subtitle = "Today's agenda & overdue items",
        emptyHint = "Nothing left for Today — enjoy your focus"
    ),
    SCHEDULE(
        title = "Schedule",
        subtitle = "Upcoming tasks in exact Schedule order",
        emptyHint = "No upcoming tasks scheduled"
    );

    companion object {
        fun safeValueOf(raw: String?): TaskListWidgetFilter =
            entries.firstOrNull { it.name == raw } ?: TODAY
    }
}

object TaskListWidgetPrefsStore {

    private fun keyFor(appWidgetId: Int) = stringPreferencesKey("widget_filter_$appWidgetId")

    fun observeFilter(context: Context, appWidgetId: Int): Flow<TaskListWidgetFilter> =
        context.applicationContext.taskListWidgetPrefsDataStore.data.map { prefs ->
            TaskListWidgetFilter.safeValueOf(prefs[keyFor(appWidgetId)])
        }

    suspend fun readFilter(context: Context, appWidgetId: Int): TaskListWidgetFilter {
        val prefs = context.applicationContext.taskListWidgetPrefsDataStore.data.first()
        return TaskListWidgetFilter.safeValueOf(prefs[keyFor(appWidgetId)])
    }

    suspend fun setFilter(
        context: Context,
        appWidgetId: Int,
        filter: TaskListWidgetFilter
    ) {
        context.applicationContext.taskListWidgetPrefsDataStore.edit { prefs ->
            prefs[keyFor(appWidgetId)] = filter.name
        }
    }

    suspend fun clearFilter(context: Context, appWidgetId: Int) {
        context.applicationContext.taskListWidgetPrefsDataStore.edit { prefs ->
            prefs.remove(keyFor(appWidgetId))
        }
    }
}
