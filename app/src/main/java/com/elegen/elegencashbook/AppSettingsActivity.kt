package com.elegen.elegencashbook

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.provider.Settings
import android.text.format.DateFormat
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatDelegate
import androidx.appcompat.app.AppCompatActivity
import com.elegen.elegencashbook.data.local.prefs.CalculatorStyle
import com.elegen.elegencashbook.data.local.prefs.ThemeMode
import com.elegen.elegencashbook.feature.auth.ChangePasswordUiEvent
import com.elegen.elegencashbook.feature.auth.ChangePasswordViewModel
import com.elegen.elegencashbook.ui.PickTargetDialog
import androidx.appcompat.widget.SwitchCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.elegen.elegencashbook.core.applock.DeviceLock
import com.elegen.elegencashbook.data.local.prefs.AppPreferences
import com.elegen.elegencashbook.data.notification.AppNotifications
import com.elegen.elegencashbook.data.reminder.DailyReminderScheduler
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class AppSettingsActivity : AppCompatActivity() {

    @Inject lateinit var appPreferences: AppPreferences
    @Inject lateinit var appNotifications: AppNotifications
    @Inject lateinit var dailyReminderScheduler: DailyReminderScheduler
    private val changePasswordViewModel: ChangePasswordViewModel by viewModels()

    private val requestNotificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        Toast.makeText(this, if (granted) "Notifications enabled" else "Notifications denied", Toast.LENGTH_SHORT).show()
        refreshDailyReminderSwitch()
        refreshGroupActivitySwitch()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        enableEdgeToEdge()
        setContentView(R.layout.activity_app_settings)

        val rootView = findViewById<View>(R.id.app_settings_root)
        ViewCompat.setOnApplyWindowInsetsListener(rootView) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(0, bars.top, 0, bars.bottom)
            insets
        }

        findViewById<ImageButton>(R.id.app_settings_back).setOnClickListener { finish() }

        val comingSoon = { Toast.makeText(this, "Coming soon", Toast.LENGTH_SHORT).show() }
        findViewById<LinearLayout>(R.id.row_data_backup).setOnClickListener {
            startActivity(android.content.Intent(this, BackupActivity::class.java))
        }
        findViewById<LinearLayout>(R.id.row_language).setOnClickListener { comingSoon() }
        findViewById<LinearLayout>(R.id.row_change_password).setOnClickListener { showChangePasswordDialog() }

        findViewById<MaterialButton>(R.id.btn_enable_notifications).setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
                if (granted) Toast.makeText(this, "Notifications already enabled", Toast.LENGTH_SHORT).show()
                else requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                comingSoon()
            }
        }


        setupDailyReminder()
        setupGroupActivityNotifications()
        setUpCalculatorRows()
        setupAppLockRow()

        val themeValue = findViewById<TextView>(R.id.theme_value)
        findViewById<LinearLayout>(R.id.row_theme).setOnClickListener { showThemePicker() }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                appPreferences.themeMode.collect { themeValue.text = it.label }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Notifications may have been allowed or blocked in system settings meanwhile.
        refreshDailyReminderSwitch()
        refreshGroupActivitySwitch()
    }

    // --- Daily reminder (9.4) ---

    private var dailyReminderEnabled = true
    private var dailyReminderMinute = 0

    private fun setupDailyReminder() {
        val switch = findViewById<SwitchCompat>(R.id.switch_daily_reminder)
        val timeText = findViewById<TextView>(R.id.daily_reminder_time)
        switch.setOnCheckedChangeListener { view, checked ->
            if (!view.isPressed) return@setOnCheckedChangeListener
            lifecycleScope.launch {
                appPreferences.setDailyReminderEnabled(checked)
                dailyReminderScheduler.reschedule()
            }
            if (checked && !appNotifications.canPost()) requestNotificationsOrOpenSettings()
        }
        findViewById<LinearLayout>(R.id.row_daily_reminder).setOnClickListener { showReminderTimePicker() }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                appPreferences.dailyReminder.collect { setting ->
                    dailyReminderEnabled = setting.enabled
                    dailyReminderMinute = setting.minuteOfDay
                    val time = LocalTime.of(setting.minuteOfDay / 60, setting.minuteOfDay % 60)
                    val pattern = if (DateFormat.is24HourFormat(this@AppSettingsActivity)) "HH:mm" else "h:mm a"
                    timeText.text = "Every day at ${time.format(DateTimeFormatter.ofPattern(pattern))}, if no entry is dated today"
                    refreshDailyReminderSwitch()
                }
            }
        }
    }

    // --- Group Activity Notifications (9.7) ---

    private var groupActivityEnabled = true

    private fun setupGroupActivityNotifications() {
        findViewById<SwitchCompat>(R.id.switch_group_book_notifications).setOnCheckedChangeListener { view, checked ->
            if (!view.isPressed) return@setOnCheckedChangeListener
            lifecycleScope.launch { appPreferences.setGroupActivityNotifications(checked) }
            if (checked && !appNotifications.canPost()) requestNotificationsOrOpenSettings()
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                appPreferences.groupActivityNotifications.collect {
                    groupActivityEnabled = it
                    refreshGroupActivitySwitch()
                }
            }
        }
    }

    private fun refreshGroupActivitySwitch() {
        findViewById<SwitchCompat>(R.id.switch_group_book_notifications).isChecked =
            groupActivityEnabled && appNotifications.canPost()
    }

    /** Shown on only when it can actually fire: turned on AND notifications allowed. */
    private fun refreshDailyReminderSwitch() {
        findViewById<SwitchCompat>(R.id.switch_daily_reminder).isChecked =
            dailyReminderEnabled && appNotifications.canPost()
    }

    private fun requestNotificationsOrOpenSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            // Permission held but notifications blocked in system settings: only the user can unblock.
            startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            )
        }
    }

    private fun showReminderTimePicker() {
        TimePickerDialog(
            this,
            { _, hour, minute ->
                lifecycleScope.launch {
                    appPreferences.setDailyReminderMinuteOfDay(hour * 60 + minute)
                    appPreferences.setDailyReminderEnabled(true)
                    dailyReminderScheduler.reschedule()
                }
                if (!appNotifications.canPost()) requestNotificationsOrOpenSettings()
            },
            dailyReminderMinute / 60,
            dailyReminderMinute % 60,
            DateFormat.is24HourFormat(this),
        ).show()
    }

    private fun showChangePasswordDialog() {
        val padding = (20 * resources.displayMetrics.density).toInt()
        val newPasswordInput = TextInputEditText(this).apply {
            hint = "New password"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val confirmPasswordInput = TextInputEditText(this).apply {
            hint = "Confirm new password"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padding, padding / 2, padding, 0)
            addView(newPasswordInput)
            addView(
                confirmPasswordInput,
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                    .apply { topMargin = padding / 2 }
            )
        }

        changePasswordViewModel.onEvent(ChangePasswordUiEvent.Reset)
        val dialog = AlertDialog.Builder(this)
            .setTitle("Change password")
            .setMessage("At least 6 characters.")
            .setView(container)
            .setPositiveButton("Update", null)
            .setNegativeButton("Cancel", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                changePasswordViewModel.onEvent(
                    ChangePasswordUiEvent.Submit(
                        newPassword = newPasswordInput.text?.toString().orEmpty(),
                        confirmPassword = confirmPasswordInput.text?.toString().orEmpty(),
                    )
                )
            }
        }

        val job = lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                changePasswordViewModel.state.collect { state ->
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.isEnabled = !state.loading
                    state.error?.let { Toast.makeText(this@AppSettingsActivity, it, Toast.LENGTH_SHORT).show() }
                    if (state.done) {
                        Toast.makeText(this@AppSettingsActivity, "Password updated", Toast.LENGTH_SHORT).show()
                        dialog.dismiss()
                    }
                }
            }
        }
        dialog.setOnDismissListener {
            job.cancel()
            changePasswordViewModel.onEvent(ChangePasswordUiEvent.Reset)
        }
        dialog.show()
    }

    private fun showThemePicker() {
        val current = ThemeMode.entries.firstOrNull { it.nightMode == AppCompatDelegate.getDefaultNightMode() }
            ?: ThemeMode.SYSTEM
        PickTargetDialog.show(
            context = this,
            iconRes = R.drawable.ic_moon,
            headerTitle = "Theme",
            headerSubtitle = "Choose how the app looks",
            items = ThemeMode.entries.map {
                val icon = when (it) {
                    ThemeMode.SYSTEM -> R.drawable.ic_theme_system
                    ThemeMode.LIGHT -> R.drawable.ic_sun
                    ThemeMode.DARK -> R.drawable.ic_moon
                }
                PickTargetDialog.Item(it.key, it.label, it.desc, icon)
            },
            selectedId = current.key,
        ) { item ->
            val mode = ThemeMode.fromKey(item.id)
            lifecycleScope.launch { appPreferences.setThemeMode(mode) }
            AppCompatDelegate.setDefaultNightMode(mode.nightMode)
        }
    }

    // ── 9.5 Amount Field Calculator ──
    private fun setUpCalculatorRows() {
        val switch = findViewById<SwitchCompat>(R.id.switch_amount_field_calculator)
        val styleRow = findViewById<LinearLayout>(R.id.row_calculator_style)
        val styleValue = findViewById<TextView>(R.id.calculator_style_value)
        // Writing back the value the collector just set is a no-op (DataStore skips equal data).
        switch.setOnCheckedChangeListener { _, checked ->
            styleRow.visibility = if (checked) View.VISIBLE else View.GONE
            lifecycleScope.launch { appPreferences.setCalculatorEnabled(checked) }
        }
        styleRow.setOnClickListener {
            lifecycleScope.launch {
                val current = appPreferences.calculatorStyle.first()
                PickTargetDialog.show(
                    context = this@AppSettingsActivity,
                    iconRes = R.drawable.ic_calculator,
                    headerTitle = "Calculator style",
                    headerSubtitle = "How the amount field helps you add up",
                    items = CalculatorStyle.entries.map { PickTargetDialog.Item(it.key, it.label, it.desc, R.drawable.ic_calculator) },
                    selectedId = current.key,
                ) { item ->
                    lifecycleScope.launch { appPreferences.setCalculatorStyle(CalculatorStyle.fromKey(item.id)) }
                }
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { appPreferences.calculatorEnabled.collect { switch.isChecked = it } }
                launch { appPreferences.calculatorStyle.collect { styleValue.text = it.label } }
            }
        }
    }

    // --- App Lock (9.6) ---
    private fun setupAppLockRow() {
        val lockSwitch = findViewById<SwitchCompat>(R.id.switch_app_lock)
        val subtitle = findViewById<TextView>(R.id.app_lock_subtitle)
        val defaultSubtitle = subtitle.text
        // Turning it on needs one successful unlock first, so nobody locks themselves out blind.
        val prompt = DeviceLock.prompt(
            this,
            onSuccess = { lifecycleScope.launch { appPreferences.setAppLockEnabled(true) } },
            onFailed = {},
        )
        // The pref drives the switch; a tap only asks for the change.
        lockSwitch.setOnClickListener {
            val wantOn = lockSwitch.isChecked
            lockSwitch.isChecked = !wantOn
            if (wantOn) prompt.show("Turn on App Lock")
            else lifecycleScope.launch { appPreferences.setAppLockEnabled(false) }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                // Re-checked on every return: the user may have just set a screen lock in system settings.
                val available = DeviceLock.isAvailable(this@AppSettingsActivity)
                lockSwitch.isEnabled = available
                subtitle.text = if (available) defaultSubtitle else "Set a screen lock first"
                appPreferences.appLockEnabled.collect { lockSwitch.isChecked = it && available }
            }
        }
    }
}
