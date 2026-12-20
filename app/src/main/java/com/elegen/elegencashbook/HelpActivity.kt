package com.elegen.elegencashbook

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.elegen.elegencashbook.core.ui.setPrimaryEnabled
import com.elegen.elegencashbook.feature.help.HelpUiEvent
import com.elegen.elegencashbook.feature.help.HelpUiState
import com.elegen.elegencashbook.feature.help.HelpViewModel
import com.elegen.elegencashbook.feature.help.SupportCategory
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.textfield.TextInputEditText
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class HelpActivity : AppCompatActivity() {

    private val viewModel: HelpViewModel by viewModels()
    private lateinit var sendButton: MaterialButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        enableEdgeToEdge()
        setContentView(R.layout.activity_help)

        val rootView = findViewById<View>(R.id.help_root)
        ViewCompat.setOnApplyWindowInsetsListener(rootView) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            view.setPadding(0, bars.top, 0, bars.bottom)
            insets
        }

        findViewById<BottomNavigationView>(R.id.help_bottom_navigation).apply {
            selectedItemId = R.id.nav_help
            setOnItemSelectedListener { item ->
                when (item.itemId) {
                    R.id.nav_cashbook -> { finish(); false }
                    R.id.nav_settings -> { startActivity(Intent(this@HelpActivity, SettingsActivity::class.java)); false }
                    else -> true
                }
            }
        }

        setUpForm()

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect(::render)
            }
        }
    }

    private fun setUpForm() {
        val group = findViewById<ChipGroup>(R.id.help_category_group)
        SupportCategory.entries.forEach { category ->
            group.addView(
                (layoutInflater.inflate(R.layout.item_help_category_chip, group, false) as Chip).apply {
                    id = View.generateViewId()
                    text = category.label
                    tag = category
                }
            )
        }
        group.setOnCheckedStateChangeListener { g, checkedIds ->
            val category = checkedIds.firstOrNull()?.let { g.findViewById<Chip>(it).tag as SupportCategory }
            viewModel.onEvent(HelpUiEvent.CategorySelected(category))
        }

        findViewById<TextInputEditText>(R.id.help_description).doAfterTextChanged {
            viewModel.onEvent(HelpUiEvent.DescriptionChanged(it?.toString().orEmpty()))
        }

        sendButton = findViewById(R.id.help_send_button)
        sendButton.setOnClickListener { viewModel.onEvent(HelpUiEvent.Submit) }
    }

    private fun render(state: HelpUiState) {
        sendButton.setPrimaryEnabled(state.canSubmit)
        state.whatsAppUrl?.let { url ->
            viewModel.onEvent(HelpUiEvent.WhatsAppOpened)
            // wa.me falls back to the browser when WhatsApp isn't installed.
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(this, "No app found to open WhatsApp", Toast.LENGTH_LONG).show()
            }
        }
    }
}
