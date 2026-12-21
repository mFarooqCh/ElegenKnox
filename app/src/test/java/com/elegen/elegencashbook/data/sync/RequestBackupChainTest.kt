package com.elegen.elegencashbook.data.sync

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import com.elegen.elegencashbook.data.sync.WorkManagerSyncScheduler.Companion.BACKUP_WORK_NAME
import com.elegen.elegencashbook.data.sync.WorkManagerSyncScheduler.Companion.backupState
import com.elegen.elegencashbook.domain.model.BackupRunState
import com.elegen.elegencashbook.worker.SyncPullWorker
import com.elegen.elegencashbook.worker.SyncPushWorker
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** "Back up now" = push then pull under one unique name, so a second tap replaces a pending run
 * instead of stacking another one behind it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class RequestBackupChainTest {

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

    private fun backupWork(): List<WorkInfo> =
        WorkManager.getInstance(context).getWorkInfosForUniqueWork(BACKUP_WORK_NAME).get()

    @Test
    fun `backup enqueues push then pull as one unique chain`() {
        scheduler.requestBackup()

        // Test WorkManager never reports network, so the push waits on its constraint and the pull
        // stays BLOCKED behind it — that blocking is what proves the order.
        val infos = backupWork()
        assertEquals(2, infos.size)
        val push = infos.single { SyncPushWorker::class.java.name in it.tags }
        val pull = infos.single { SyncPullWorker::class.java.name in it.tags }
        assertEquals(WorkInfo.State.ENQUEUED, push.state)
        assertEquals(WorkInfo.State.BLOCKED, pull.state)
    }

    @Test
    fun `second backup request replaces the pending one`() {
        scheduler.requestBackup()
        val firstIds = backupWork().map { it.id }.toSet()

        scheduler.requestBackup()

        val infos = backupWork()
        val pending = infos.filterNot { it.state.isFinished }
        assertEquals(2, pending.size)
        assertEquals(emptySet<Any>(), pending.map { it.id }.toSet() intersect firstIds)
    }

    @Test
    fun `run state maps chain progress`() {
        assertEquals(BackupRunState.IDLE, backupState(emptyList()))
        assertEquals(BackupRunState.RUNNING, backupState(listOf(WorkInfo.State.ENQUEUED to 0, WorkInfo.State.BLOCKED to 0)))
        assertEquals(BackupRunState.RUNNING, backupState(listOf(WorkInfo.State.SUCCEEDED to 1, WorkInfo.State.RUNNING to 1)))
        assertEquals(BackupRunState.SUCCEEDED, backupState(listOf(WorkInfo.State.SUCCEEDED to 1, WorkInfo.State.SUCCEEDED to 1)))
        // Worker returned Result.retry(): back to ENQUEUED with an attempt behind it.
        assertEquals(BackupRunState.FAILED, backupState(listOf(WorkInfo.State.ENQUEUED to 1, WorkInfo.State.BLOCKED to 0)))
    }
}
