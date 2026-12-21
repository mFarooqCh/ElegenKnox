package com.elegen.elegencashbook.domain.usecase

import com.elegen.elegencashbook.domain.model.AuthUser
import com.elegen.elegencashbook.domain.model.BackupRequestResult
import com.elegen.elegencashbook.domain.model.BackupRunState
import com.elegen.elegencashbook.domain.model.SessionState
import com.elegen.elegencashbook.domain.repository.AuthRepository
import com.elegen.elegencashbook.domain.repository.BackupRepository
import com.elegen.elegencashbook.domain.repository.SyncScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

private class FakeAuth(session: SessionState) : AuthRepository {
    override val sessionState: Flow<SessionState> = flowOf(session)
    override val isConfigured = true
    override suspend fun signIn(email: String, password: String) = error("unused")
    override suspend fun register(email: String, password: String, displayName: String?, phone: String?) = error("unused")
    override suspend fun signOut() = error("unused")
    override suspend fun requestPasswordReset(email: String) = error("unused")
    override suspend fun resetPasswordWithCode(email: String, code: String, newPassword: String) = error("unused")
    override suspend fun updatePassword(newPassword: String) = error("unused")
    override suspend fun signInWithGoogle(idToken: String, nonce: String) = error("unused")
}

private class FakeBackup(private val online: Boolean) : BackupRepository {
    override val pendingChangeCount: Flow<Int> = flowOf(0)
    override val lastSyncSucceededAt: Flow<Long?> = flowOf(null)
    override fun isOnline() = online
}

private class CountingScheduler : SyncScheduler {
    var backups = 0
    override fun requestPush() = Unit
    override fun requestPull() = Unit
    override fun schedulePeriodicPull() = Unit
    override fun scheduleCleanup() = Unit
    override fun observePullActive() = flowOf(false)
    override fun requestBackup() { backups++ }
    override fun observeBackupState() = flowOf(BackupRunState.IDLE)
}

class BackupUseCasesTest {

    private val scheduler = CountingScheduler()
    private val loggedIn = SessionState.LoggedIn(AuthUser("u1", null, null, null))

    private fun requestBackup(session: SessionState, online: Boolean) =
        RequestBackup(FakeAuth(session), FakeBackup(online), scheduler)

    @Test
    fun `signed in and online enqueues backup`() = runTest {
        assertEquals(BackupRequestResult.STARTED, requestBackup(loggedIn, online = true)())
        assertEquals(1, scheduler.backups)
    }

    @Test
    fun `offline returns immediately with nothing queued`() = runTest {
        assertEquals(BackupRequestResult.OFFLINE, requestBackup(loggedIn, online = false)())
        assertEquals(0, scheduler.backups)
    }

    @Test
    fun `guest is asked to sign in, nothing queued`() = runTest {
        assertEquals(BackupRequestResult.SIGN_IN_REQUIRED, requestBackup(SessionState.Guest, online = true)())
        assertEquals(0, scheduler.backups)
    }
}
