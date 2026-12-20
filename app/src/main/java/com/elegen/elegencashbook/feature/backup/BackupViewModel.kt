package com.elegen.elegencashbook.feature.backup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.elegen.elegencashbook.domain.model.BackupRequestResult
import com.elegen.elegencashbook.domain.model.BackupRunState
import com.elegen.elegencashbook.domain.usecase.ObserveBackupStatus
import com.elegen.elegencashbook.domain.usecase.RequestBackup
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BackupUiState(
    val signedIn: Boolean = true,
    val lastBackupAt: Long? = null,
    val pendingChanges: Int = 0,
    val run: BackupRunState = BackupRunState.IDLE,
    /** Set when the last tap found no network; cleared by the next tap. */
    val offline: Boolean = false,
) {
    val backUpEnabled: Boolean get() = signedIn && run != BackupRunState.RUNNING
}

sealed interface BackupUiEvent {
    data object BackUpNow : BackupUiEvent
}

@HiltViewModel
class BackupViewModel @Inject constructor(
    observeBackupStatus: ObserveBackupStatus,
    private val requestBackup: RequestBackup,
) : ViewModel() {

    private val offline = MutableStateFlow(false)

    val state: StateFlow<BackupUiState> = combine(observeBackupStatus(), offline) { status, isOffline ->
        BackupUiState(
            signedIn = status.signedIn,
            lastBackupAt = status.lastSyncSucceededAt,
            pendingChanges = status.pendingChanges,
            run = status.run,
            offline = isOffline,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BackupUiState())

    fun onEvent(event: BackupUiEvent) {
        when (event) {
            BackupUiEvent.BackUpNow -> viewModelScope.launch {
                offline.value = requestBackup() == BackupRequestResult.OFFLINE
            }
        }
    }
}
