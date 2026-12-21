package com.elegen.elegencashbook

import android.os.Bundle
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import com.elegen.elegencashbook.core.applock.AppLockController
import com.elegen.elegencashbook.core.applock.DeviceLock
import com.google.android.material.button.MaterialButton
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/** Covers the app until the phone's own lock is passed. Cancelling leaves it here, never on the content. */
@AndroidEntryPoint
class AppLockActivity : AppCompatActivity() {

    @Inject lateinit var appLock: AppLockController

    private lateinit var prompt: DeviceLock.Prompt
    // Survives rotation: the BiometricPrompt fragment restores itself, so don't ask a second time.
    private var prompted = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_app_lock)
        prompted = savedInstanceState?.getBoolean(KEY_PROMPTED) ?: false

        prompt = DeviceLock.prompt(
            this,
            onSuccess = {
                appLock.unlock()
                finish()
                @Suppress("DEPRECATION") overridePendingTransition(0, 0)
            },
            onFailed = { /* stay locked; the Unlock button retries */ },
        )
        findViewById<MaterialButton>(R.id.app_lock_unlock).setOnClickListener { showPrompt() }

        // Back must not fall through to the content underneath.
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                moveTaskToBack(true)
            }
        })
    }

    override fun onResume() {
        super.onResume()
        if (!appLock.isLocked) {
            finish()
            return
        }
        if (!prompted) showPrompt()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_PROMPTED, prompted)
    }

    private fun showPrompt() {
        prompted = true
        prompt.show("Unlock ElegenCashBook")
    }

    private companion object {
        const val KEY_PROMPTED = "prompted"
    }
}
