package com.example.wear

import com.example.shared.SharedProject
import com.example.shared.SharedWorkItem
import com.example.shared.WearSyncSnapshot
import com.example.wear.data.WatchSnapshotSelector
import org.junit.Assert.assertSame
import org.junit.Test

class WatchUpdate145Test {

    private fun snapshotWithTitle(id: String, title: String, publishedAt: Long): WearSyncSnapshot =
        WearSyncSnapshot(
            userId = "user_1",
            publishedAtMillis = publishedAt,
            projects = listOf(SharedProject(id = "p1", name = "Inbox")),
            workItems = listOf(SharedWorkItem(id = id, projectId = "p1", title = title))
        )

    @Test
    fun selectActiveSnapshot_phoneOvertakesCloudWhenNewerThanCloudAndLocalMutation() {
        val cloud = snapshotWithTitle(id = "t1", title = "Cloud title", publishedAt = 1000L)
        val phone = snapshotWithTitle(id = "t1", title = "Phone updated", publishedAt = 2000L)

        val chosen = WatchSnapshotSelector.selectActiveSnapshot(
            isDirectCloudActive = true,
            cloudSnapshot = cloud,
            phoneSnapshot = phone,
            cloudReceivedAtLocalMillis = 1000L,
            phoneReceivedAtLocalMillis = 2500L,
            lastLocalMutationMillis = 1500L
        )

        assertSame(phone, chosen)
    }

    @Test
    fun selectActiveSnapshot_stalePhoneEchoDoesNotRevertOptimisticLocalMutation() {
        val cloud = snapshotWithTitle(id = "t1", title = "Optimistic running", publishedAt = 3000L)
        val phone = snapshotWithTitle(id = "t1", title = "Older paused", publishedAt = 2000L)

        val chosen = WatchSnapshotSelector.selectActiveSnapshot(
            isDirectCloudActive = true,
            cloudSnapshot = cloud,
            phoneSnapshot = phone,
            cloudReceivedAtLocalMillis = 1000L,
            phoneReceivedAtLocalMillis = 2200L,
            lastLocalMutationMillis = 2600L
        )

        assertSame(cloud, chosen)
    }

    @Test
    fun selectActiveSnapshot_keepsCloudWhenPhoneIsEmptyOrOlderThanCloud() {
        val cloud = snapshotWithTitle(id = "t1", title = "Cloud fresh", publishedAt = 3000L)
        val emptyPhone = WearSyncSnapshot()
        val olderPhone = snapshotWithTitle(id = "t1", title = "Phone stale", publishedAt = 1000L)

        assertSame(
            cloud,
            WatchSnapshotSelector.selectActiveSnapshot(
                isDirectCloudActive = true,
                cloudSnapshot = cloud,
                phoneSnapshot = emptyPhone,
                cloudReceivedAtLocalMillis = 1000L,
                phoneReceivedAtLocalMillis = 5000L,
                lastLocalMutationMillis = 0L
            )
        )

        assertSame(
            cloud,
            WatchSnapshotSelector.selectActiveSnapshot(
                isDirectCloudActive = true,
                cloudSnapshot = cloud,
                phoneSnapshot = olderPhone,
                cloudReceivedAtLocalMillis = 3000L,
                phoneReceivedAtLocalMillis = 2900L,
                lastLocalMutationMillis = 0L
            )
        )
    }

    @Test
    fun selectActiveSnapshot_fallsBackToPhoneWhenDirectCloudInactiveOrNull() {
        val cloud = snapshotWithTitle(id = "t1", title = "Cloud", publishedAt = 1000L)
        val phone = snapshotWithTitle(id = "t1", title = "Phone bridge", publishedAt = 2000L)

        assertSame(
            phone,
            WatchSnapshotSelector.selectActiveSnapshot(
                isDirectCloudActive = false,
                cloudSnapshot = cloud,
                phoneSnapshot = phone,
                cloudReceivedAtLocalMillis = 5000L,
                phoneReceivedAtLocalMillis = 1000L,
                lastLocalMutationMillis = 9000L
            )
        )

        assertSame(
            phone,
            WatchSnapshotSelector.selectActiveSnapshot(
                isDirectCloudActive = true,
                cloudSnapshot = null,
                phoneSnapshot = phone,
                cloudReceivedAtLocalMillis = 0L,
                phoneReceivedAtLocalMillis = 1000L,
                lastLocalMutationMillis = 0L
            )
        )
    }
}
