package com.proptit.mad.ui.main.auth.forgot

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.proptit.mad.domain.repository.AuthRepository
import com.proptit.mad.ultis.AuthEmailValidator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class ForgotPasswordUserError {
    INVALID_EMAIL,
}

data class ForgotPasswordUiState(
    val isLoading: Boolean = false,
    /** >0: đang chờ gửi lại (chống spam / demo resend). */
    val cooldownSecondsRemaining: Int = 0,
    val showSuccessBanner: Boolean = false,
    val userError: ForgotPasswordUserError? = null,
    /** Một lần: thông báo từ Firebase hoặc tin gửi thành công (hiển thị Snackbar). */
    val transientMessage: String? = null,
    val transientIsError: Boolean = false,
)

@HiltViewModel
class ForgotPasswordViewModel @Inject constructor(
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ForgotPasswordUiState())
    val uiState: StateFlow<ForgotPasswordUiState> = _uiState.asStateFlow()

    private var cooldownJob: Job? = null

    companion object {
        const val RESEND_COOLDOWN_SECONDS = 30
    }

    fun sendResetLink(email: String, successMessageForSnackbar: String) {
        val trimmed = email.trim()
        if (!AuthEmailValidator.isValid(trimmed)) {
            _uiState.update {
                it.copy(
                    userError = ForgotPasswordUserError.INVALID_EMAIL,
                    transientMessage = null,
                    transientIsError = false,
                )
            }
            return
        }
        val state = _uiState.value
        if (state.isLoading || state.cooldownSecondsRemaining > 0) return

        _uiState.update {
            it.copy(
                isLoading = true,
                userError = null,
                transientMessage = null,
                transientIsError = false,
            )
        }

        authRepository.sendPasswordResetEmail(
            email = trimmed,
            onSuccess = {
                _uiState.update { s ->
                    s.copy(
                        isLoading = false,
                        showSuccessBanner = true,
                        transientMessage = successMessageForSnackbar,
                        transientIsError = false,
                    )
                }
                startCooldown(RESEND_COOLDOWN_SECONDS)
            },
            onError = { message ->
                _uiState.update { s ->
                    s.copy(
                        isLoading = false,
                        transientMessage = message,
                        transientIsError = true,
                    )
                }
            },
        )
    }

    fun acknowledgeTransientMessage() {
        _uiState.update { it.copy(transientMessage = null) }
    }

    fun acknowledgeUserError() {
        _uiState.update { it.copy(userError = null) }
    }

    override fun onCleared() {
        super.onCleared()
        cooldownJob?.cancel()
    }

    private fun startCooldown(seconds: Int) {
        cooldownJob?.cancel()
        cooldownJob = viewModelScope.launch {
            for (remaining in seconds downTo 1) {
                _uiState.update { it.copy(cooldownSecondsRemaining = remaining) }
                delay(1_000L)
            }
            _uiState.update { it.copy(cooldownSecondsRemaining = 0) }
        }
    }
}
