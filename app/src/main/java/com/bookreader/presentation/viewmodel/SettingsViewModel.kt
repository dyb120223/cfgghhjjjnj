package com.bookreader.presentation.viewmodel

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

data class SettingsUiState(
    val fontSize: Int = 16,
    val backgroundMode: BackgroundMode = BackgroundMode.WHITE,
    val lineSpacing: Float = 1.25f
)

@HiltViewModel
class SettingsViewModel @Inject constructor() : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    fun setFontSize(size: Int) {
        _uiState.update { it.copy(fontSize = size.coerceIn(12, 32)) }
    }

    fun setBackgroundMode(mode: BackgroundMode) {
        _uiState.update { it.copy(backgroundMode = mode) }
    }

    fun setLineSpacing(spacing: Float) {
        _uiState.update { it.copy(lineSpacing = spacing.coerceIn(1.0f, 2.0f)) }
    }
}
