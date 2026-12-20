package com.elegen.elegencashbook.data.sync

import androidx.work.WorkInfo.State
import com.elegen.elegencashbook.data.sync.WorkManagerSyncScheduler.Companion.isPullActive
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Drives the pull-to-refresh spinners: a failing pull sits ENQUEUED in backoff for minutes (and
 * offline it waits on the network constraint), so only a RUNNING pull may show the spinner. */
class PullActiveTest {

    @Test
    fun `running pull shows spinner`() {
        assertTrue(isPullActive(listOf(State.RUNNING)))
    }

    @Test
    fun `pull waiting in retry backoff or for network does not show spinner`() {
        assertFalse(isPullActive(listOf(State.ENQUEUED)))
    }

    @Test
    fun `settled or absent pull does not show spinner`() {
        assertFalse(isPullActive(emptyList()))
        assertFalse(isPullActive(listOf(State.SUCCEEDED, State.FAILED, State.CANCELLED)))
    }
}
