package com.elegen.elegencashbook

import android.content.Intent
import android.os.Bundle
import android.text.format.DateUtils
import android.view.View
import android.widget.ImageButton
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.elegen.elegencashbook.core.ui.setPrimaryEnabled
import com.elegen.elegencashbook.domain.model.BackupRunState
import com.elegen.elegencashbook.feature.backup.BackupUiEvent
import com.elegen.elegencashbook.feature.backup.BackupUiState
import com.elegen.elegencashbook.feature.backup.BackupViewModel
import com.google.android.material.button.MaterialButton
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class BackupActivity : AppCompatActivity() {

    private val viewModel: BackupViewModel by viewModels()

    private lateinit var lastTime: TextView
    private lateinit var pendingCount: TextView
    private lateinit var backUpButton: MaterialButton
    private lateinit var progress: ProgressBar
    private lateinit var status: TextView
    private lateinit var signInGroup: View

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        enableEdgeToEdge()
        setContentView(R.layout.activity_backup)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.backup_root)) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(0, bars.top, 0, bars.bottom)
            insets
        }

        findViewById<ImageButton>(R.id.backup_back).setOnClickListener { finish() }
        lastTime = findViewById(R.id.backup_last_time)
        pendingCount = findViewById(R.id.backup_pending_count)
        backUpButton = findViewById(R.id.backup_now_button)
        progress = findViewById(R.id.backup_progress)
        status = findViewById(R.id.backup_status)
        signInGroup = findViewById(R.id.backup_sign_in_group)

        backUpButton.setOnClickListener { viewModel.onEvent(BackupUiEvent.BackUpNow) }
        findViewById<MaterialButton>(R.id.backup_sign_in_button).setOnClickListener {
            startActivity(Intent(this, LoginActivity::class.java))
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect(::render)
            }
        }
    }

    private fun render(state: BackupUiState) {
        lastTime.text = state.lastBackupAt?.let {
            DateUtils.getRelativeDateTimeString(this, it, DateUtils.MINUTE_IN_MILLIS, DateUtils.WEEK_IN_MILLIS, 0)
        } ?: "Never"
        pendingCount.text = when (state.pendingChanges) {
            0 -> "None, all backed up"
            1 -> "1 change"
            else -> "${state.pendingChanges} changes"
        }
        backUpButton.setPrimaryEnabled(state.backUpEnabled)
        signInGroup.visibility = if (state.signedIn) View.GONE else View.VISIBLE

        val running = state.signedIn && !state.offline && state.run == BackupRunState.RUNNING
        progress.visibility = if (running) View.VISIBLE else View.GONE
        val message = when {
            !state.signedIn -> null
            state.offline -> "No internet. Connect and try again."
            else -> when (state.run) {
                BackupRunState.IDLE -> null
                BackupRunState.RUNNING -> "Backing up…"
                BackupRunState.SUCCEEDED -> "Backup complete"
                BackupRunState.FAILED -> "Backup didn't finish. It will retry automatically."
            }
        }
        status.text = message
        status.visibility = if (message == null) View.GONE else View.VISIBLE
    }
}
