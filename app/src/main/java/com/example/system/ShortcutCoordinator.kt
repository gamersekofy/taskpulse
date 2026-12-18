package com.example.system

import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.MainActivity
import com.example.R
import com.example.data.Project
import com.example.data.WorkItem
import com.example.data.WorkStatus

data class DynamicShortcutSpec(
    val id: String,
    val shortLabel: String,
    val longLabel: String,
    val itemId: String,
    val autoStart: Boolean,
    val rank: Int
)

/**
 * Pure priority/cap builder for reactive dynamic launcher shortcuts.
 * Keeps at most [maxCount] entries (default 3) so combined with the 3 static shortcuts
 * the launcher always surfaces the active/paused session and top queued task.
 */
fun buildDynamicShortcutSpecs(
    activeItem: WorkItem?,
    pausedItem: WorkItem?,
    queuedItems: List<WorkItem>,
    maxCount: Int = 2
): List<DynamicShortcutSpec> {
    if (maxCount <= 0) return emptyList()
    val seen = LinkedHashSet<String>()
    val result = ArrayList<DynamicShortcutSpec>(maxCount)

    fun tryAdd(item: WorkItem?, prefix: String, autoStart: Boolean) {
        if (item == null || item.id.isBlank() || item.statusEnum == WorkStatus.DONE) return
        if (result.size >= maxCount || !seen.add(item.id)) return
        val title = item.title.trim().ifEmpty { "Task" }
        val short = title.take(18)
        val long = "$prefix: $title".take(36)
        result.add(
            DynamicShortcutSpec(
                id = "dyn_item_${item.id}",
                shortLabel = short,
                longLabel = long,
                itemId = item.id,
                autoStart = autoStart,
                rank = result.size
            )
        )
    }

    tryAdd(activeItem, prefix = "Resume view", autoStart = false)
    tryAdd(pausedItem, prefix = "Resume", autoStart = true)
    for (queued in queuedItems) {
        if (result.size >= maxCount) break
        tryAdd(queued, prefix = "Focus", autoStart = false)
    }
    return result
}

object ShortcutCoordinator {

    private var lastSignature: String? = null

    fun syncDynamicShortcuts(
        context: Context,
        activeItem: WorkItem?,
        pausedItem: WorkItem?,
        queuedItems: List<WorkItem>
    ) {
        val specs = buildDynamicShortcutSpecs(
            activeItem = activeItem,
            pausedItem = pausedItem,
            queuedItems = queuedItems,
            maxCount = 2
        )
        val signature = specs.joinToString("|") { "${it.id}:${it.shortLabel}:${it.autoStart}" }
        if (signature == lastSignature) return
        lastSignature = signature

        runCatching {
            val appContext = context.applicationContext
            val icon = IconCompat.createWithResource(appContext, R.drawable.ic_shortcut_focus)
            val shortcuts = specs.map { spec ->
                val intent = Intent(appContext, MainActivity::class.java).apply {
                    action = MainActivity.ACTION_FOCUS_ITEM
                    putExtra(MainActivity.EXTRA_ITEM_ID, spec.itemId)
                    putExtra(MainActivity.EXTRA_AUTO_START, spec.autoStart)
                }
                ShortcutInfoCompat.Builder(appContext, spec.id)
                    .setShortLabel(spec.shortLabel)
                    .setLongLabel(spec.longLabel)
                    .setIcon(icon)
                    .setRank(spec.rank)
                    .setIntent(intent)
                    .build()
            }
            ShortcutManagerCompat.setDynamicShortcuts(appContext, shortcuts)
        }
    }

    fun clearDynamicShortcuts(context: Context) {
        lastSignature = null
        runCatching {
            ShortcutManagerCompat.removeAllDynamicShortcuts(context.applicationContext)
        }
    }

    fun canPinShortcuts(context: Context): Boolean = runCatching {
        ShortcutManagerCompat.isRequestPinShortcutSupported(context.applicationContext)
    }.getOrDefault(false)

    fun requestPinWorkItemShortcut(context: Context, item: WorkItem): Boolean {
        if (item.id.isBlank()) return false
        return runCatching {
            val appContext = context.applicationContext
            if (!ShortcutManagerCompat.isRequestPinShortcutSupported(appContext)) return false
            val title = item.title.trim().ifEmpty { "Task" }
            val intent = Intent(appContext, MainActivity::class.java).apply {
                action = MainActivity.ACTION_FOCUS_ITEM
                putExtra(MainActivity.EXTRA_ITEM_ID, item.id)
                putExtra(MainActivity.EXTRA_AUTO_START, false)
            }
            val info = ShortcutInfoCompat.Builder(appContext, "pin_item_${item.id}")
                .setShortLabel(title.take(18))
                .setLongLabel("Focus: $title".take(36))
                .setIcon(IconCompat.createWithResource(appContext, R.drawable.ic_shortcut_focus))
                .setIntent(intent)
                .build()
            ShortcutManagerCompat.requestPinShortcut(appContext, info, null)
        }.getOrDefault(false)
    }

    fun requestPinProjectShortcut(context: Context, project: Project): Boolean {
        if (project.id.isBlank()) return false
        return runCatching {
            val appContext = context.applicationContext
            if (!ShortcutManagerCompat.isRequestPinShortcutSupported(appContext)) return false
            val name = project.name.trim().ifEmpty { "Project" }
            val intent = Intent(appContext, MainActivity::class.java).apply {
                action = MainActivity.ACTION_OPEN_PROJECT
                putExtra(MainActivity.EXTRA_PROJECT_ID, project.id)
            }
            val info = ShortcutInfoCompat.Builder(appContext, "pin_project_${project.id}")
                .setShortLabel(name.take(18))
                .setLongLabel("Open $name".take(36))
                .setIcon(IconCompat.createWithResource(appContext, R.drawable.ic_shortcut_project))
                .setIntent(intent)
                .build()
            ShortcutManagerCompat.requestPinShortcut(appContext, info, null)
        }.getOrDefault(false)
    }
}
