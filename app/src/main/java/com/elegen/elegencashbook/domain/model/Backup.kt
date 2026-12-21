package com.elegen.elegencashbook.domain.model

/** State of the manual "Back up now" run (push then pull). */
enum class BackupRunState { IDLE, RUNNING, SUCCEEDED, FAILED }

enum class BackupRequestResult { STARTED, OFFLINE, SIGN_IN_REQUIRED }

data class BackupStatus(
    val signedIn: Boolean,
    /** Wall-clock time of the last successful pull; null = never synced on this install. */
    val lastSyncSucceededAt: Long?,
    /** Local changes not yet uploaded (outbox rows still PENDING). */
    val pendingChanges: Int,
    val run: BackupRunState,
)
