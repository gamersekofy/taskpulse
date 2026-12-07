package com.example.wear

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Guards the `WatchSyncCoordinator` field-declaration ordering requirement.
 *
 * `_dashboardData` is a field initializer that immediately calls `buildDashboardFromSnapshot()`,
 * which reads `cachedQueueCount` and `phoneNodeIds`. Kotlin runs field initializers top-to-bottom,
 * so any field read by that call must be declared *before* `_dashboardData` or it will still be
 * uninitialized — which crashed both Activity startup and the WearableListenerService with an NPE.
 *
 * This is a source-level check because constructing the real coordinator needs Android + Play
 * Services, but the invariant is purely about declaration order in the file.
 */
class CoordinatorFieldOrderTest {

    private val source: String by lazy {
        // Walk up from the test working directory to the module root.
        val candidates = listOf(
            File("src/main/java/com/example/wear/data/WatchSyncCoordinator.kt"),
            File("wear/src/main/java/com/example/wear/data/WatchSyncCoordinator.kt")
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("WatchSyncCoordinator.kt not found from ${File(".").absolutePath}")
        file.readText()
    }

    private fun indexOfDeclaration(field: String): Int =
        source.lines().indexOfFirst { it.contains("private val $field") || it.contains("private var $field") }

    @Test
    fun fieldsReadByDashboardInitAreDeclaredBeforeDashboardData() {
        val dashboardIdx = indexOfDeclaration("_dashboardData")
        assertTrue("expected _dashboardData declaration", dashboardIdx >= 0)

        // Every field touched by buildDashboardFromSnapshot() must be declared first.
        listOf("phoneNodeIds", "lastPhoneSnapshot", "lastCloudSnapshot", "isDirectCloudActive", "cachedQueueCount")
            .forEach { field ->
                val idx = indexOfDeclaration(field)
                assertTrue("expected declaration of $field", idx >= 0)
                assertTrue(
                    "$field must be declared before _dashboardData " +
                        "(found at line ${idx + 1}, _dashboardData at line ${dashboardIdx + 1}) — " +
                        "otherwise it is uninitialized when the dashboard is first built",
                    idx < dashboardIdx
                )
            }
    }
}
