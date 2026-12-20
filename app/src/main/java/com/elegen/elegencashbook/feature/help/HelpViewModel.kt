package com.elegen.elegencashbook.feature.help

import android.os.Build
import androidx.lifecycle.ViewModel
import com.elegen.elegencashbook.BuildConfig
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

data class HelpUiState(
    val category: SupportCategory? = null,
    val description: String = "",
    val canSubmit: Boolean = false,
    /** Set on submit; the Activity opens it once, then sends [HelpUiEvent.WhatsAppOpened]. */
    val whatsAppUrl: String? = null,
)

sealed interface HelpUiEvent {
    data class CategorySelected(val category: SupportCategory?) : HelpUiEvent
    data class DescriptionChanged(val text: String) : HelpUiEvent
    data object Submit : HelpUiEvent
    data object WhatsAppOpened : HelpUiEvent
}

@HiltViewModel
class HelpViewModel @Inject constructor() : ViewModel() {

    private val _state = MutableStateFlow(HelpUiState())
    val state: StateFlow<HelpUiState> = _state.asStateFlow()

    fun onEvent(event: HelpUiEvent) {
        when (event) {
            is HelpUiEvent.CategorySelected -> _state.update { it.copy(category = event.category).validated() }
            is HelpUiEvent.DescriptionChanged -> _state.update { it.copy(description = event.text).validated() }
            HelpUiEvent.Submit -> _state.update { s ->
                val category = s.category
                if (category == null || !s.canSubmit) return@update s
                s.copy(whatsAppUrl = supportWhatsAppUrl(buildSupportMessage(category, s.description, deviceInfo())))
            }
            // Form is kept: if the user backs out of WhatsApp they can resend without retyping.
            HelpUiEvent.WhatsAppOpened -> _state.update { it.copy(whatsAppUrl = null) }
        }
    }

    private fun HelpUiState.validated() = copy(canSubmit = canSubmitSupport(category, description))

    private fun deviceInfo() = DeviceInfo(
        appVersion = BuildConfig.VERSION_NAME,
        androidVersion = Build.VERSION.RELEASE,
        deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}",
    )
}
