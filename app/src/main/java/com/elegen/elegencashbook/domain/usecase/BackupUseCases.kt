package com.elegen.elegencashbook.domain.usecase

import com.elegen.elegencashbook.domain.model.BackupRequestResult
import com.elegen.elegencashbook.domain.model.BackupStatus
import com.elegen.elegencashbook.domain.model.SessionState
import com.elegen.elegencashbook.domain.repository.AuthRepository
import com.elegen.elegencashbook.domain.repository.BackupRepository
import com.elegen.elegencashbook.domain.repository.SyncScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import javax.inject.Inject

class ObserveBackupStatus @Inject constructor(
    private val auth: AuthRepository,
    private val backup: BackupRepository,
    private val scheduler: SyncScheduler,
) {
    operator fun invoke(): Flow<BackupStatus> = combine(
        auth.sessionState,
        backup.lastSyncSucceededAt,
        backup.pendingChangeCount,
        scheduler.observeBackupState(),
    ) { session, lastSync, pending, run ->
        BackupStatus(session is SessionState.LoggedIn, lastSync, pending, run)
    }
}

/** Only enqueues when it can actually run now: a guest has no cloud bucket, and offline the work
 * would just sit waiting on its network constraint while the user stares at a spinner. */
class RequestBackup @Inject constructor(
    private val auth: AuthRepository,
    private val backup: BackupRepository,
    private val scheduler: SyncScheduler,
) {
    suspend operator fun invoke(): BackupRequestResult = when {
        auth.sessionState.first() !is SessionState.LoggedIn -> BackupRequestResult.SIGN_IN_REQUIRED
        !backup.isOnline() -> BackupRequestResult.OFFLINE
        else -> {
            scheduler.requestBackup()
            BackupRequestResult.STARTED
        }
    }
}
