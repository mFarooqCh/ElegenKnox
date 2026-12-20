package com.elegen.elegencashbook.data.sync

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import com.elegen.elegencashbook.data.sync.WorkManagerSyncScheduler.Companion.PULL_WORK_NAME
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A pull stuck waiting (no network, or retry backoff after a failure) must not make later
 * refreshes queue behind it — each new request replaces it, so at most one pull is pending. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class RequestPullQueueTest {

    private lateinit var context: Application
    private lateinit var scheduler: WorkManagerSyncScheduler

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context,
            Configuration.Builder().setExecutor(SynchronousExecutor()).build(),
        )
        scheduler = WorkManagerSyncScheduler(context)
    }

    @Test
    fun `repeated pull requests while one is waiting leave a single pending pull`() {
        // Test WorkManager never reports network, so each pull stays waiting on its constraint.
        repeat(3) { scheduler.requestPull() }

        val pending = WorkManager.getInstance(context)
            .getWorkInfosForUniqueWork(PULL_WORK_NAME).get()
            .filterNot { it.state.isFinished }
        assertEquals(1, pending.size)
    }
}
